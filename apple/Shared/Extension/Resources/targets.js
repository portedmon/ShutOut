// Safari で ShutOut がブロックできる対象と、ページ URL からの判定方法。
// Android 版の BlockTarget に対応する。Google Discover は対象外：iPhone・Mac では
// Google アプリ内にしか存在せず、iPhone アプリは他アプリの中を見ることができないため。
(function (root) {
  "use strict";

  function onSite(host, domain) {
    return host === domain || host.endsWith("." + domain);
  }

  const TARGETS = [
    {
      id: "YOUTUBE_SHORTS",
      platform: "YouTube",
      name: "YouTube Shorts",
      subtitle: "The vertical Shorts player and Shorts shelves",
      allowed: "Normal videos, subscriptions and search still work",
      exitUrl: "https://www.youtube.com/",
      matches: function (u) {
        return onSite(u.hostname, "youtube.com") && u.pathname.startsWith("/shorts");
      },
      // ショートを隠すのは上限に達したとき（または0分設定のとき）のみ。
      hideSelectors: [
        "ytd-reel-shelf-renderer",
        "ytd-rich-shelf-renderer[is-shorts]",
        "ytd-rich-section-renderer:has(ytd-rich-shelf-renderer[is-shorts])",
        "grid-shelf-view-model:has(a[href^='/shorts'])",
        "ytm-reel-shelf-renderer",
        "ytm-shorts-lockup-view-model",
        "ytm-rich-section-renderer:has(a[href^='/shorts'])",
        "ytd-guide-entry-renderer:has(a[title='Shorts'])",
        "ytd-mini-guide-entry-renderer[aria-label='Shorts']",
        "ytm-pivot-bar-item-renderer:has(.pivot-shorts)",
      ],
    },
    {
      id: "INSTAGRAM_REELS",
      platform: "Instagram",
      name: "Instagram Reels",
      subtitle: "The Reels tab and Reels opened from anywhere",
      allowed: "DMs, settings and (if allowed) Stories and photos still work",
      exitUrl: "https://www.instagram.com/direct/inbox/",
      matches: function (u) {
        return onSite(u.hostname, "instagram.com") &&
          (u.pathname.startsWith("/reels") || u.pathname.startsWith("/reel/"));
      },
      hideSelectors: ["a[href='/reels/']", "a[href^='/reels/']"],
    },
    {
      id: "INSTAGRAM_STORIES",
      platform: "Instagram",
      name: "Instagram Stories",
      subtitle: "Full-screen Stories that disappear after 24 hours",
      allowed: "DMs, settings and (if allowed) the photo feed still work",
      exitUrl: "https://www.instagram.com/direct/inbox/",
      matches: function (u) {
        return onSite(u.hostname, "instagram.com") && u.pathname.startsWith("/stories/");
      },
      hideSelectors: [],
    },
    {
      id: "INSTAGRAM_PHOTOS",
      platform: "Instagram",
      name: "Instagram photo posts",
      subtitle: "The home feed, Explore and single posts",
      allowed: "DMs and profiles still work",
      exitUrl: "https://www.instagram.com/direct/inbox/",
      matches: function (u) {
        if (!onSite(u.hostname, "instagram.com")) return false;
        const p = u.pathname;
        return p === "/" || p === "" || p.startsWith("/explore") || p.startsWith("/p/");
      },
      // ホームフィードでは画面全体を覆わずに投稿だけを隠す（Android 版の部分黒塗りに相当）。
      // それ以外の画面では全体を覆う。
      softBlock: function (u) {
        return u.pathname === "/" || u.pathname === "";
      },
      hideSelectors: ["main article", "a[href='/explore/']"],
    },
    {
      id: "X_TIMELINE",
      platform: "X (Twitter)",
      name: "X (Twitter)",
      subtitle: "All of x.com and twitter.com",
      allowed: "Only usable inside your daily time; 0 min blocks it completely",
      exitUrl: "about:blank",
      matches: function (u) {
        return onSite(u.hostname, "x.com") || onSite(u.hostname, "twitter.com");
      },
      hideSelectors: [],
    },
  ];

  const LIMIT_CHOICES = [-1, 0, 5, 10, 15, 20, 30, 45, 60, 90, 120];

  function byId(id) {
    for (const t of TARGETS) if (t.id === id) return t;
    return null;
  }

  function ids() {
    return TARGETS.map(function (t) { return t.id; });
  }

  // 個別の対象（リール・ストーリー）を広い対象（写真）より先に並べ、
  // 最初に一致したものを採用する。
  function detect(urlString) {
    let u;
    try {
      u = new URL(urlString);
    } catch (_) {
      return null;
    }
    for (const t of TARGETS) if (t.matches(u)) return t;
    return null;
  }

  // この URL と同じサイトにある対象をすべて返す（リンクを隠すため）。
  function onSameSite(urlString) {
    let u;
    try {
      u = new URL(urlString);
    } catch (_) {
      return [];
    }
    const host = u.hostname;
    return TARGETS.filter(function (t) {
      if (t.platform === "YouTube") return onSite(host, "youtube.com");
      if (t.platform === "Instagram") return onSite(host, "instagram.com");
      return onSite(host, "x.com") || onSite(host, "twitter.com");
    });
  }

  const api = { TARGETS, LIMIT_CHOICES, byId, ids, detect, onSameSite };
  if (typeof module !== "undefined" && module.exports) module.exports = api;
  else root.ShutOutTargets = api;
})(typeof globalThis !== "undefined" ? globalThis : this);
