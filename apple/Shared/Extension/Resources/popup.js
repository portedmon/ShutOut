// Safari のツールバー（iPhone ではアドレスバー左のメニュー）から開く設定ポップアップ。
(function () {
  "use strict";

  const E = globalThis.ShutOutEngine;
  const T = globalThis.ShutOutTargets;
  const ext = globalThis.browser || globalThis.chrome;
  const STORAGE_KEY = "shutout";
  const COOLDOWN_CHOICES = [24, 36, 48, 72, 96, 168];

  let state = E.defaultState(T.ids());

  function read() {
    return ext.storage.local.get(STORAGE_KEY).then(function (got) {
      state = E.normalizeState(got && got[STORAGE_KEY], T.ids());
    });
  }

  // 変更はバックグラウンドスクリプト（store.js）経由で1件ずつ反映し、
  // 開いているタブが加算中の利用時間を上書きしないようにする。その後、再読込して再描画する。
  function change(msg) {
    return Promise.resolve(ext.runtime.sendMessage(msg))
      .catch(function () { return null; })
      .then(read)
      .then(render);
  }

  // 何も開いていない間に完了した猶予期間を反映してから表示する。
  function load() {
    return Promise.resolve(ext.runtime.sendMessage({ type: "settle" }))
      .catch(function () { return null; })
      .then(read);
  }

  function minutes(ms) {
    const m = Math.floor(ms / 60000);
    const s = Math.floor((ms % 60000) / 1000);
    return m + ":" + (s < 10 ? "0" : "") + s;
  }

  function untilText(endsAt, now) {
    const totalMin = Math.ceil(Math.max(endsAt - now, 0) / 60000);
    const h = Math.floor(totalMin / 60);
    const m = totalMin % 60;
    if (h === 0) return m + " min";
    return m === 0 ? h + " h" : h + " h " + m + " min";
  }

  function limitOption(value) {
    const o = document.createElement("option");
    o.value = String(value);
    o.textContent = E.formatLimitLabel(value);
    return o;
  }

  function renderShields() {
    const now = Date.now();
    const today = E.todayDateKey(now);
    const host = document.getElementById("shields");
    const tpl = document.getElementById("shield-card");
    host.textContent = "";

    for (const target of T.TARGETS) {
      const rule = E.resolveIfExpired(state.rules[target.id], now).updatedRule;
      const card = tpl.content.firstElementChild.cloneNode(true);
      card.querySelector(".platform").textContent = target.platform;
      card.querySelector("h2").textContent = target.name;
      card.querySelector(".subtitle").textContent = target.subtitle;
      card.querySelector(".allowed").textContent = target.allowed + ".";

      const badge = card.querySelector(".badge");
      const blocked = E.isCurrentlyAtOrOverLimit(rule, today);
      if (rule.dailyLimitMinutes < 0) {
        badge.textContent = "Off";
        badge.className = "badge off";
      } else if (blocked) {
        badge.textContent = "Blocked";
        badge.className = "badge blocked";
      } else {
        badge.textContent = "On";
        badge.className = "badge on";
      }

      const used = rule.usageDateKey === today ? rule.usedTodayMillis : 0;
      const usage = card.querySelector(".usage");
      if (rule.dailyLimitMinutes > 0) {
        usage.textContent = "Used today: " + minutes(used) + " of " + rule.dailyLimitMinutes + ":00";
        const bar = document.createElement("div");
        bar.className = "bar";
        const fill = document.createElement("span");
        fill.style.width = Math.min(100, (used / (rule.dailyLimitMinutes * 60000)) * 100) + "%";
        bar.appendChild(fill);
        usage.appendChild(bar);
      } else if (rule.dailyLimitMinutes === 0) {
        usage.textContent = "Blocked all day.";
      } else {
        usage.textContent = used > 0 ? "Used today: " + minutes(used) : "Not limited.";
      }
      if (rule.blockedCount > 0) {
        usage.appendChild(document.createElement("br"));
        usage.appendChild(document.createTextNode("Blocked " + rule.blockedCount + "× · resets " + rule.relapseCount + "×"));
      }

      const select = card.querySelector(".limit");
      const choices = T.LIMIT_CHOICES.slice();
      if (choices.indexOf(rule.dailyLimitMinutes) < 0) choices.push(rule.dailyLimitMinutes);
      choices.sort(function (a, b) { return (a < 0 ? 1e9 : a) - (b < 0 ? 1e9 : b); });
      for (const v of choices) select.appendChild(limitOption(v));
      select.value = String(rule.dailyLimitMinutes);
      const confirmBox = card.querySelector(".confirm");
      function apply(wanted) {
        change({ type: "setLimit", targetId: target.id, limit: wanted });
      }
      select.addEventListener("change", function () {
        const wanted = Number(select.value);
        const current = rule.dailyLimitMinutes;
        if (!E.isLooser(wanted, current)) {
          apply(wanted);
          return;
        }
        // 緩和の場合はまず確認する（iPhone の Safari 拡張ポップアップでは alert() が当てにならない）。
        confirmBox.hidden = false;
        confirmBox.querySelector(".confirm-text").textContent =
          "Loosen to “" + E.formatLimitLabel(wanted) + "”? It takes effect in " +
          state.settings.cooldownHours + " hours. Opening " + target.name +
          " while it's blocked during the wait cancels the request.";
        confirmBox.querySelector(".yes").onclick = function () { apply(wanted); };
        confirmBox.querySelector(".no").onclick = function () {
          confirmBox.hidden = true;
          select.value = String(current);
        };
      });

      if (rule.pendingLimitMinutes !== null && rule.cooldownEndsAtMillis !== null) {
        const pending = card.querySelector(".waiting");
        pending.hidden = false;
        pending.querySelector(".pending-text").textContent =
          "Changing to “" + E.formatLimitLabel(rule.pendingLimitMinutes) + "” in " +
          untilText(rule.cooldownEndsAtMillis, now) + ".";
        pending.querySelector(".cancel").addEventListener("click", function () {
          change({ type: "cancel", targetId: target.id });
        });
      }

      host.appendChild(card);
    }
  }

  function renderLogs() {
    const list = document.getElementById("logs");
    list.textContent = "";
    const events = state.events.slice(0, 100);
    document.getElementById("logs-empty").hidden = events.length > 0;
    for (const ev of events) {
      const li = document.createElement("li");
      li.className = "log " + ev.eventType.toLowerCase();
      const when = document.createElement("time");
      when.textContent = new Date(ev.timestampMillis).toLocaleString([], {
        month: "short", day: "numeric", hour: "numeric", minute: "2-digit",
      });
      const text = document.createElement("div");
      text.textContent = ev.detail;
      li.appendChild(when);
      li.appendChild(text);
      list.appendChild(li);
    }
  }

  function renderSettings() {
    const select = document.getElementById("cooldown-hours");
    if (!select.options.length) {
      for (const h of COOLDOWN_CHOICES) {
        const o = document.createElement("option");
        o.value = String(h);
        o.textContent = h === 168 ? "1 week" : h % 24 === 0 ? (h / 24) + (h === 24 ? " day" : " days") : h + " hours";
        select.appendChild(o);
      }
      select.addEventListener("change", function () {
        const hours = Math.max(Number(select.value), E.MIN_COOLDOWN_HOURS);
        change({ type: "setCooldownHours", hours: hours });
      });
    }
    select.value = String(state.settings.cooldownHours);
  }

  function render() {
    renderShields();
    renderLogs();
    renderSettings();
  }

  for (const tab of document.querySelectorAll(".tab")) {
    tab.addEventListener("click", function () {
      for (const t of document.querySelectorAll(".tab")) t.classList.toggle("is-on", t === tab);
      for (const v of document.querySelectorAll(".view")) v.hidden = v.id !== "view-" + tab.dataset.view;
    });
  }

  ext.storage.onChanged.addListener(function (changes, area) {
    if (area === "local" && changes[STORAGE_KEY]) {
      state = E.normalizeState(changes[STORAGE_KEY].newValue, T.ids());
      // プルダウンを開いている間は再描画しない。
      if (!(document.activeElement && document.activeElement.tagName === "SELECT")) render();
    }
  });

  load().then(render);
})();
