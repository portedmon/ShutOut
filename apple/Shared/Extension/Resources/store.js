// ShutOut の保存状態を書き込む唯一の場所。拡張機能のバックグラウンドスクリプトで
// 動作するため、ポップアップや各タブからの変更は1件ずつ処理され、
// 互いに上書きされることがない。
(function (root) {
  "use strict";

  const E = root.ShutOutEngine;
  const T = root.ShutOutTargets;
  const STORAGE_KEY = "shutout";

  function create(storage) {
    let queue = Promise.resolve();

    function mutate(fn) {
      const run = queue.then(function () {
        return storage.get(STORAGE_KEY).then(function (got) {
          const state = E.normalizeState(got && got[STORAGE_KEY], T.ids());
          const result = fn(state);
          const out = {};
          out[STORAGE_KEY] = state;
          return storage.set(out).then(function () { return result || null; });
        });
      });
      // 1件の書き込みが失敗してもキューを止めない。
      queue = run.catch(function () {});
      return run;
    }

    function knownTarget(id) {
      return typeof id === "string" && T.byId(id) !== null;
    }

    function summary(out) {
      return out ? { shouldBlock: !!out.shouldBlock, wasRelapseReset: !!out.wasRelapseReset } : null;
    }

    // コンテンツスクリプトとポップアップからのメッセージ。
    function handle(msg) {
      if (!msg || typeof msg !== "object") return Promise.resolve(null);
      const now = Date.now();
      switch (msg.type) {
        case "usage":
          if (!knownTarget(msg.targetId)) return Promise.resolve(null);
          return mutate(function (s) {
            // ページ側が何を送ってきても、1回の加算は数秒までに抑える。
            const delta = Math.min(Math.max(Number(msg.deltaMillis) || 0, 0), 5000);
            const out = E.addUsageMillis(s.rules[msg.targetId], delta, now);
            E.applyResult(s, out);
            return summary(out);
          });
        case "attempt":
          if (!knownTarget(msg.targetId)) return Promise.resolve(null);
          return mutate(function (s) {
            const out = E.onAttemptDetected(s.rules[msg.targetId], now);
            E.applyResult(s, out);
            return summary(out);
          });
        case "setLimit":
          if (!knownTarget(msg.targetId) || !Number.isInteger(msg.limit) || msg.limit < -1) return Promise.resolve(null);
          return mutate(function (s) {
            E.applyResult(s, E.requestLimitChange(s.rules[msg.targetId], msg.limit, now, s.settings.cooldownHours));
          });
        case "cancel":
          if (!knownTarget(msg.targetId)) return Promise.resolve(null);
          return mutate(function (s) {
            E.applyResult(s, E.cancelCooldown(s.rules[msg.targetId], now));
          });
        case "setCooldownHours":
          return mutate(function (s) {
            s.settings.cooldownHours = Math.max(Number(msg.hours) || E.MIN_COOLDOWN_HOURS, E.MIN_COOLDOWN_HOURS);
          });
        case "settle":
          // 何も開いていない間に完了した猶予期間を反映する。
          return mutate(function (s) {
            for (const id of T.ids()) {
              const out = E.resolveIfExpired(s.rules[id], now);
              if (out.event) E.applyResult(s, out);
            }
          });
        default:
          return Promise.resolve(null);
      }
    }

    return { handle: handle };
  }

  const api = { STORAGE_KEY: STORAGE_KEY, create: create };
  if (typeof module !== "undefined" && module.exports) module.exports = api;
  else root.ShutOutStore = api;
})(typeof globalThis !== "undefined" ? globalThis : this);
