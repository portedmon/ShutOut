// ShutOut ルールエンジン：Android 版 BlockRuleEngine.kt をそのまま移植したもの。
//
// ルール：
// - 上限は1日あたりの分数：-1 = 制限なし（OFF）、0 = 完全遮断、N = 1日N分。
// - 制限の強化（短縮・新規有効化）は即時適用。
// - 制限の緩和（延長・OFF）は最低24時間の猶予期間に入る。
// - 猶予期間中にブロック対象を見ようとすると緩和予約は取り消される
//  （再発リセット）。元の上限が維持され、もう一度申請し直す必要がある。
(function (root) {
  "use strict";

  const LIMIT_UNLIMITED = -1;
  const LIMIT_COMPLETE_SHUTOUT = 0;
  const MIN_COOLDOWN_HOURS = 24;
  const MILLIS_PER_HOUR = 60 * 60 * 1000;
  const MAX_EVENTS = 200;

  const STATUS = { OFF: "OFF", ACTIVE: "ACTIVE", COOLDOWN: "COOLDOWN" };
  const EVENT = {
    ENABLED: "ENABLED",
    LIMIT_TIGHTENED: "LIMIT_TIGHTENED",
    LOOSEN_REQUESTED: "LOOSEN_REQUESTED",
    COOLDOWN_CANCELLED: "COOLDOWN_CANCELLED",
    COOLDOWN_COMPLETED: "COOLDOWN_COMPLETED",
    BLOCKED: "BLOCKED",
    RELAPSE_RESET: "RELAPSE_RESET",
  };

  function pad(n) {
    return n < 10 ? "0" + n : "" + n;
  }

  // 端末のローカル時刻での日付キー（Android の SimpleDateFormat("yyyy-MM-dd") と同じ）。
  function todayDateKey(nowMillis) {
    const d = new Date(nowMillis);
    return d.getFullYear() + "-" + pad(d.getMonth() + 1) + "-" + pad(d.getDate());
  }

  function newRule(targetId) {
    return {
      targetId: targetId,
      status: STATUS.OFF,
      dailyLimitMinutes: LIMIT_UNLIMITED,
      pendingLimitMinutes: null,
      enabledAtMillis: null,
      cooldownStartedAtMillis: null,
      cooldownEndsAtMillis: null,
      usedTodayMillis: 0,
      usageDateKey: "",
      blockedCount: 0,
      relapseCount: 0,
      lastBlockedAtMillis: null,
      lastRelapseAtMillis: null,
    };
  }

  function copy(rule, changes) {
    return Object.assign({}, rule, changes);
  }

  function effectiveCooldownMillis(requestedHours) {
    return Math.max(requestedHours, MIN_COOLDOWN_HOURS) * MILLIS_PER_HOUR;
  }

  function limitRank(limit) {
    return limit < 0 ? Number.MAX_SAFE_INTEGER : limit;
  }

  function isStricter(newLimit, currentLimit) {
    return limitRank(newLimit) < limitRank(currentLimit);
  }

  function isLooser(newLimit, currentLimit) {
    return limitRank(newLimit) > limitRank(currentLimit);
  }

  function formatLimitLabel(limit) {
    if (limit < 0) return "No limit (OFF)";
    if (limit === 0) return "0 min (complete shutout)";
    return limit + " min a day";
  }

  function nameOf(targetId) {
    const targets = root.ShutOutTargets;
    const t = targets && targets.byId ? targets.byId(targetId) : null;
    return t ? t.name : targetId;
  }

  function event(targetId, type, timestampMillis, detail) {
    return { targetId: targetId, eventType: type, timestampMillis: timestampMillis, detail: detail };
  }

  function normalizeUsageForDate(rule, todayKey) {
    return rule.usageDateKey === todayKey ? rule : copy(rule, { usedTodayMillis: 0, usageDateKey: todayKey });
  }

  function isCurrentlyAtOrOverLimit(rule, todayKey) {
    const limit = rule.dailyLimitMinutes;
    if (limit < 0) return false;
    if (limit === 0) return true;
    const used = rule.usageDateKey === todayKey ? rule.usedTodayMillis : 0;
    return used >= limit * 60000;
  }

  function remainingAllowanceMillis(rule, todayKey) {
    const limit = rule.dailyLimitMinutes;
    if (limit < 0) return null;
    if (limit === 0) return 0;
    const used = rule.usageDateKey === todayKey ? rule.usedTodayMillis : 0;
    return Math.max(limit * 60000 - used, 0);
  }

  function resolveIfExpired(rule, nowMillis) {
    const endsAt = rule.cooldownEndsAtMillis;
    const pending = rule.pendingLimitMinutes;
    if (pending !== null && pending !== undefined && endsAt !== null && endsAt !== undefined && nowMillis >= endsAt) {
      const updated = copy(rule, {
        status: pending < 0 ? STATUS.OFF : STATUS.ACTIVE,
        dailyLimitMinutes: pending,
        pendingLimitMinutes: null,
        cooldownStartedAtMillis: null,
        cooldownEndsAtMillis: null,
      });
      return {
        updatedRule: updated,
        event: event(rule.targetId, EVENT.COOLDOWN_COMPLETED, endsAt,
          "Cooldown finished: " + nameOf(rule.targetId) + " is now “" + formatLimitLabel(pending) + "”"),
      };
    }
    return { updatedRule: rule, event: null };
  }

  function cancelCooldown(rule, nowMillis) {
    if (rule.pendingLimitMinutes === null && rule.status !== STATUS.COOLDOWN) {
      return { updatedRule: rule, event: null };
    }
    const updated = copy(rule, {
      status: rule.dailyLimitMinutes < 0 ? STATUS.OFF : STATUS.ACTIVE,
      pendingLimitMinutes: null,
      cooldownStartedAtMillis: null,
      cooldownEndsAtMillis: null,
    });
    return {
      updatedRule: updated,
      event: event(rule.targetId, EVENT.COOLDOWN_CANCELLED, nowMillis,
        "Cancelled the loosening request for " + nameOf(rule.targetId) + "; kept “" +
        formatLimitLabel(rule.dailyLimitMinutes) + "”"),
    };
  }

  function requestLimitChange(rule, targetLimit, nowMillis, cooldownHours) {
    if (cooldownHours === undefined) cooldownHours = MIN_COOLDOWN_HOURS;
    const settled = resolveIfExpired(rule, nowMillis).updatedRule;
    const currentLimit = settled.dailyLimitMinutes;
    const name = nameOf(settled.targetId);

    if (targetLimit === currentLimit) {
      if (settled.pendingLimitMinutes !== null) return cancelCooldown(settled, nowMillis);
      return { updatedRule: settled, event: null };
    }

    if (isStricter(targetLimit, currentLimit)) {
      const updated = copy(settled, {
        status: STATUS.ACTIVE,
        dailyLimitMinutes: targetLimit,
        pendingLimitMinutes: null,
        enabledAtMillis: settled.enabledAtMillis !== null ? settled.enabledAtMillis : nowMillis,
        cooldownStartedAtMillis: null,
        cooldownEndsAtMillis: null,
      });
      return {
        updatedRule: updated,
        event: event(settled.targetId, currentLimit < 0 ? EVENT.ENABLED : EVENT.LIMIT_TIGHTENED, nowMillis,
          "Set " + name + " to “" + formatLimitLabel(targetLimit) + "” (applied immediately)"),
      };
    }

    // 緩和：最低24時間の猶予期間が必要。
    const durationMillis = effectiveCooldownMillis(cooldownHours);
    const hours = Math.max(cooldownHours, MIN_COOLDOWN_HOURS);
    const alreadyPending = settled.pendingLimitMinutes;
    const freshTimer = alreadyPending === null || isLooser(targetLimit, alreadyPending);
    const startedAt = freshTimer ? nowMillis : (settled.cooldownStartedAtMillis !== null ? settled.cooldownStartedAtMillis : nowMillis);
    const endsAt = freshTimer ? nowMillis + durationMillis : (settled.cooldownEndsAtMillis !== null ? settled.cooldownEndsAtMillis : nowMillis + durationMillis);

    const updated = copy(settled, {
      status: STATUS.COOLDOWN,
      pendingLimitMinutes: targetLimit,
      cooldownStartedAtMillis: startedAt,
      cooldownEndsAtMillis: endsAt,
    });
    return {
      updatedRule: updated,
      event: event(settled.targetId, EVENT.LOOSEN_REQUESTED, nowMillis,
        "Requested loosening " + name + " to “" + formatLimitLabel(targetLimit) + "”. Opening it during the " +
        hours + "-hour wait resets the request."),
    };
  }

  function triggerBlockedOutcome(rule, nowMillis) {
    const name = nameOf(rule.targetId);
    const wasInCooldown = rule.pendingLimitMinutes !== null || rule.status === STATUS.COOLDOWN;
    if (wasInCooldown) {
      const updated = copy(rule, {
        status: STATUS.ACTIVE,
        pendingLimitMinutes: null,
        cooldownStartedAtMillis: null,
        cooldownEndsAtMillis: null,
        blockedCount: rule.blockedCount + 1,
        relapseCount: rule.relapseCount + 1,
        lastBlockedAtMillis: nowMillis,
        lastRelapseAtMillis: nowMillis,
      });
      return {
        updatedRule: updated,
        event: event(rule.targetId, EVENT.RELAPSE_RESET, nowMillis,
          "Tried to open " + name + " during the wait, so the loosening request was reset to “" +
          formatLimitLabel(rule.dailyLimitMinutes) + "”"),
        shouldBlock: true,
        wasRelapseReset: true,
      };
    }
    const updated = copy(rule, {
      status: STATUS.ACTIVE,
      blockedCount: rule.blockedCount + 1,
      lastBlockedAtMillis: nowMillis,
    });
    const detail = rule.dailyLimitMinutes > 0
      ? "Shut out " + name + ": today's limit (" + rule.dailyLimitMinutes + " min) is used up"
      : "Shut out access to " + name;
    return {
      updatedRule: updated,
      event: event(rule.targetId, EVENT.BLOCKED, nowMillis, detail),
      shouldBlock: true,
      wasRelapseReset: false,
    };
  }

  function addUsageMillis(rule, deltaMillis, nowMillis, todayKey) {
    if (todayKey === undefined) todayKey = todayDateKey(nowMillis);
    const expired = resolveIfExpired(rule, nowMillis);
    const normalized = normalizeUsageForDate(expired.updatedRule, todayKey);

    if (normalized.dailyLimitMinutes < 0) {
      return { updatedRule: normalized, event: expired.event, shouldBlock: false, wasRelapseReset: false };
    }
    if (normalized.dailyLimitMinutes === 0) {
      return triggerBlockedOutcome(normalized, nowMillis);
    }
    const withUsage = copy(normalized, { usedTodayMillis: normalized.usedTodayMillis + Math.max(deltaMillis, 0) });
    if (isCurrentlyAtOrOverLimit(withUsage, todayKey)) {
      return triggerBlockedOutcome(withUsage, nowMillis);
    }
    return { updatedRule: withUsage, event: expired.event, shouldBlock: false, wasRelapseReset: false };
  }

  function onAttemptDetected(rule, nowMillis, todayKey) {
    if (todayKey === undefined) todayKey = todayDateKey(nowMillis);
    const expired = resolveIfExpired(rule, nowMillis);
    if (expired.event !== null && expired.updatedRule.dailyLimitMinutes < 0) {
      return {
        updatedRule: normalizeUsageForDate(expired.updatedRule, todayKey),
        event: expired.event,
        shouldBlock: false,
        wasRelapseReset: false,
      };
    }
    const current = normalizeUsageForDate(expired.updatedRule, todayKey);
    if (!isCurrentlyAtOrOverLimit(current, todayKey)) {
      return { updatedRule: current, event: expired.event, shouldBlock: false, wasRelapseReset: false };
    }
    return triggerBlockedOutcome(current, nowMillis);
  }

  // ---- 保存状態のヘルパー（browser.storage.local のキー "shutout"） ----

  function defaultState(targetIds) {
    const rules = {};
    for (const id of targetIds) rules[id] = newRule(id);
    return { rules: rules, events: [], settings: { cooldownHours: MIN_COOLDOWN_HOURS } };
  }

  function normalizeState(raw, targetIds) {
    const state = defaultState(targetIds);
    if (raw && typeof raw === "object") {
      if (raw.rules) {
        for (const id of targetIds) {
          if (raw.rules[id]) state.rules[id] = Object.assign(newRule(id), raw.rules[id]);
        }
      }
      if (Array.isArray(raw.events)) state.events = raw.events.slice(0, MAX_EVENTS);
      if (raw.settings) state.settings = Object.assign(state.settings, raw.settings);
    }
    state.settings.cooldownHours = Math.max(Number(state.settings.cooldownHours) || MIN_COOLDOWN_HOURS, MIN_COOLDOWN_HOURS);
    return state;
  }

  // 遷移結果を状態に反映する（イベントは新しい順）。
  function applyResult(state, result) {
    state.rules[result.updatedRule.targetId] = result.updatedRule;
    if (result.event) {
      state.events.unshift(result.event);
      if (state.events.length > MAX_EVENTS) state.events.length = MAX_EVENTS;
    }
    return state;
  }

  const api = {
    LIMIT_UNLIMITED, LIMIT_COMPLETE_SHUTOUT, MIN_COOLDOWN_HOURS, MILLIS_PER_HOUR, STATUS, EVENT,
    todayDateKey, newRule, effectiveCooldownMillis, isStricter, isLooser, formatLimitLabel,
    normalizeUsageForDate, isCurrentlyAtOrOverLimit, remainingAllowanceMillis,
    resolveIfExpired, cancelCooldown, requestLimitChange, addUsageMillis, onAttemptDetected,
    defaultState, normalizeState, applyResult,
  };

  if (typeof module !== "undefined" && module.exports) module.exports = api;
  else root.ShutOutEngine = api;
})(typeof globalThis !== "undefined" ? globalThis : this);
