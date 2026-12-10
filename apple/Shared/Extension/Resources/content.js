// Safari（iPhone・iPad・Mac）の YouTube / Instagram / X のページ上で動作する。
// 1秒ごとに閲覧中の対象を判定し、1日の上限に対して利用時間を加算し、
// 上限に達したらページを覆い隠す。Android 版のユーザー補助サービスに相当する。
(function () {
  "use strict";

  const E = globalThis.ShutOutEngine;
  const T = globalThis.ShutOutTargets;
  const ext = globalThis.browser || globalThis.chrome;
  if (!E || !T || !ext || !ext.storage) return;

  const STORAGE_KEY = "shutout";
  const TICK_MS = 1000;
  const ATTEMPT_DEBOUNCE_MS = 5000;
  const OVERLAY_ID = "shutout-curtain";
  const STYLE_ID = "shutout-hide-style";

  let state = E.defaultState(T.ids());
  let loaded = false;
  let inFlight = false;
  const lastAttempt = {};

  function load() {
    return ext.storage.local.get(STORAGE_KEY).then(function (got) {
      state = E.normalizeState(got && got[STORAGE_KEY], T.ids());
      loaded = true;
    });
  }

  // 変更はすべてバックグラウンドスクリプト経由で行い、タブとポップアップが
  // 互いの変更を上書きしないようにする。新しい状態は storage.onChanged で届く。
  function send(msg) {
    return Promise.resolve(ext.runtime.sendMessage(msg)).catch(function () { return null; });
  }

  ext.storage.onChanged.addListener(function (changes, area) {
    if (area === "local" && changes[STORAGE_KEY]) {
      state = E.normalizeState(changes[STORAGE_KEY].newValue, T.ids());
      render();
    }
  });

  function isBlockedNow(rule, now) {
    const settled = E.resolveIfExpired(rule, now).updatedRule;
    return E.isCurrentlyAtOrOverLimit(settled, E.todayDateKey(now));
  }

  function pageIsInUse() {
    return document.visibilityState === "visible" && (!document.hasFocus || document.hasFocus());
  }

  // ---- ブロック中の対象（ショート棚・リールへのリンク等）を非表示にする ----

  function updateHideStyle(now) {
    const selectors = [];
    for (const t of T.onSameSite(location.href)) {
      const rule = state.rules[t.id];
      if (rule && rule.dailyLimitMinutes >= 0 && isBlockedNow(rule, now)) {
        for (const s of t.hideSelectors) selectors.push(s);
      }
    }
    let style = document.getElementById(STYLE_ID);
    if (!selectors.length) {
      if (style) style.remove();
      return;
    }
    const css = selectors.join(",\n") + " { display: none !important; }";
    if (!style) {
      style = document.createElement("style");
      style.id = STYLE_ID;
      (document.head || document.documentElement).appendChild(style);
    }
    if (style.textContent !== css) style.textContent = css;
  }

  // ---- 画面全体を覆う「カーテン」 ----

  function pauseMedia() {
    for (const v of document.querySelectorAll("video, audio")) {
      try {
        v.pause();
        v.muted = true;
      } catch (_) { /* 無視する */ }
    }
  }

  function showCurtain(target, rule, wasRelapseReset) {
    let curtain = document.getElementById(OVERLAY_ID);
    if (!curtain) {
      curtain = document.createElement("div");
      curtain.id = OVERLAY_ID;
      curtain.setAttribute("role", "alertdialog");
      curtain.setAttribute("aria-modal", "true");
      curtain.style.cssText = [
        "position:fixed", "inset:0", "z-index:2147483647", "display:flex",
        "align-items:center", "justify-content:center", "padding:24px",
        "background:#070B14", "color:#F1F5F9", "overscroll-behavior:contain",
        "font:16px/1.45 -apple-system,BlinkMacSystemFont,'SF Pro Text',system-ui,sans-serif",
      ].join(";");
      // スクロールとタップを吸収し、下のページを操作できないようにする。
      for (const type of ["wheel", "touchmove"]) {
        curtain.addEventListener(type, function (e) { e.preventDefault(); }, { passive: false });
      }
      document.documentElement.appendChild(curtain);
    }

    const key = target.id + "|" + rule.dailyLimitMinutes + "|" + (wasRelapseReset ? 1 : 0);
    if (curtain.dataset.key === key) return;
    curtain.dataset.key = key;

    const limitText = rule.dailyLimitMinutes > 0
      ? "You've used today's " + rule.dailyLimitMinutes + " minutes."
      : "This is set to a complete shutout.";
    const relapseText = wasRelapseReset
      ? "<p style='margin:0 0 16px;padding:10px 12px;border-radius:10px;background:#451A03;color:#FBBF24;font-size:14px'>" +
        "You opened it during the waiting period, so your request to loosen the limit was reset.</p>"
      : "";

    curtain.innerHTML =
      "<div style='max-width:380px;width:100%;text-align:center'>" +
      "<div style='font-size:13px;letter-spacing:.12em;text-transform:uppercase;color:#2DD4BF;margin-bottom:12px'>ShutOut</div>" +
      "<h1 style='font-size:26px;line-height:1.2;margin:0 0 10px;color:#F8FAFC'></h1>" +
      "<p style='margin:0 0 6px;color:#CBD5E1'></p>" +
      "<p style='margin:0 0 20px;color:#94A3B8;font-size:14px'></p>" +
      relapseText +
      "<button type='button' style='appearance:none;border:0;border-radius:12px;padding:14px 22px;width:100%;" +
      "font:600 16px -apple-system,system-ui,sans-serif;background:#14B8A6;color:#062925;cursor:pointer'>Leave</button>" +
      "</div>";
    curtain.querySelector("h1").textContent = target.name + " is shut out";
    const ps = curtain.querySelectorAll("p");
    ps[0].textContent = limitText;
    ps[1].textContent = target.allowed + ".";
    curtain.querySelector("button").addEventListener("click", function () {
      if (target.exitUrl === "about:blank" || location.href.startsWith(target.exitUrl)) {
        if (history.length > 1) history.back();
        else location.href = "about:blank";
      } else {
        location.href = target.exitUrl;
      }
    });
  }

  function hideCurtain() {
    const curtain = document.getElementById(OVERLAY_ID);
    if (curtain) curtain.remove();
  }

  // ---- メインループ ----

  let curtainFor = null;

  function render() {
    const now = Date.now();
    updateHideStyle(now);
    const target = T.detect(location.href);
    const rule = target && state.rules[target.id];
    const soft = target && target.softBlock && target.softBlock(new URL(location.href));
    if (target && rule && !soft && rule.dailyLimitMinutes >= 0 && isBlockedNow(rule, now)) {
      showCurtain(target, rule, curtainFor && curtainFor.relapse && curtainFor.id === target.id);
      pauseMedia();
    } else {
      curtainFor = null;
      hideCurtain();
    }
  }

  function tick() {
    if (!loaded) return;
    const now = Date.now();
    const target = T.detect(location.href);
    const rule = target && state.rules[target.id];

    if (!target || !rule || rule.dailyLimitMinutes < 0 || !pageIsInUse()) {
      render();
      return;
    }

    if (isBlockedNow(rule, now)) {
      // ブロック中の対象を開こうとした：記録する（緩和予約があればリセット）。
      // 記録は数秒に1回まで。
      if (now - (lastAttempt[target.id] || 0) >= ATTEMPT_DEBOUNCE_MS) {
        lastAttempt[target.id] = now;
        send({ type: "attempt", targetId: target.id }).then(function (out) {
          if (out && out.wasRelapseReset) curtainFor = { id: target.id, relapse: true };
          render();
        });
      }
      render();
      return;
    }

    // バックグラウンドの応答が遅いときは、溜め込まずにこの回をスキップする。
    if (inFlight) return;
    inFlight = true;
    send({ type: "usage", targetId: target.id, deltaMillis: TICK_MS }).then(function (out) {
      inFlight = false;
      if (out && out.shouldBlock) {
        lastAttempt[target.id] = now;
        if (out.wasRelapseReset) curtainFor = { id: target.id, relapse: true };
      }
      render();
    });
  }

  load().then(function () {
    render();
    setInterval(tick, TICK_MS);
  });

  // SPA はリロードせずに URL が変わるため、すぐに再判定する。
  for (const type of ["popstate", "visibilitychange", "focus"]) {
    window.addEventListener(type, function () { if (loaded) render(); });
  }
})();
