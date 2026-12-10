// 実行方法：node --test apple/tests/*.test.js
"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const path = require("node:path");

const R = path.join(__dirname, "..", "Shared", "Extension", "Resources");
globalThis.ShutOutTargets = require(path.join(R, "targets.js"));
globalThis.ShutOutEngine = require(path.join(R, "engine.js"));
const S = require(path.join(R, "store.js"));

// 本物と同様に応答に時間がかかるストレージ。更新の消失を検出するため。
function slowStorage() {
  const data = {};
  const later = (v) => new Promise((r) => setTimeout(() => r(v), Math.random() * 5));
  return {
    data,
    get: (k) => later({ [k]: data[k] ? JSON.parse(JSON.stringify(data[k])) : undefined }),
    set: (o) => later(Object.assign(data, JSON.parse(JSON.stringify(o)))),
  };
}

test("changes sent at the same time all survive", async () => {
  const storage = slowStorage();
  const store = S.create(storage);
  await store.handle({ type: "setLimit", targetId: "YOUTUBE_SHORTS", limit: 1 });
  await Promise.all([
    store.handle({ type: "setLimit", targetId: "X_TIMELINE", limit: 0 }),
    store.handle({ type: "setLimit", targetId: "INSTAGRAM_REELS", limit: 15 }),
    ...Array.from({ length: 10 }, () => store.handle({ type: "usage", targetId: "YOUTUBE_SHORTS", deltaMillis: 1000 })),
  ]);
  const rules = storage.data.shutout.rules;
  assert.equal(rules.X_TIMELINE.dailyLimitMinutes, 0);
  assert.equal(rules.INSTAGRAM_REELS.dailyLimitMinutes, 15);
  assert.equal(rules.YOUTUBE_SHORTS.usedTodayMillis, 10000);
});

test("bad messages are ignored, and one tick can't add more than 5 seconds", async () => {
  const storage = slowStorage();
  const store = S.create(storage);
  assert.equal(await store.handle({ type: "setLimit", targetId: "NOPE", limit: 0 }), null);
  assert.equal(await store.handle({ type: "setLimit", targetId: "X_TIMELINE", limit: -5 }), null);
  assert.equal(await store.handle(null), null);
  await store.handle({ type: "setLimit", targetId: "X_TIMELINE", limit: 10 });
  await store.handle({ type: "usage", targetId: "X_TIMELINE", deltaMillis: 9e9 });
  assert.equal(storage.data.shutout.rules.X_TIMELINE.usedTodayMillis, 5000);
});

test("the waiting period setting can't go under 24 hours", async () => {
  const storage = slowStorage();
  const store = S.create(storage);
  await store.handle({ type: "setCooldownHours", hours: 2 });
  assert.equal(storage.data.shutout.settings.cooldownHours, 24);
  await store.handle({ type: "setCooldownHours", hours: 72 });
  assert.equal(storage.data.shutout.settings.cooldownHours, 72);
});

test("usage that hits the limit reports a block", async () => {
  const storage = slowStorage();
  const store = S.create(storage);
  await store.handle({ type: "setLimit", targetId: "YOUTUBE_SHORTS", limit: 0 });
  const out = await store.handle({ type: "attempt", targetId: "YOUTUBE_SHORTS" });
  assert.deepEqual(out, { shouldBlock: true, wasRelapseReset: false });
});
