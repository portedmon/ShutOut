// 実行方法：node --test apple/tests/*.test.js
// Android 版 BlockRuleEngineTest / TargetDetectorTest と同じ挙動を確認する。
"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const path = require("node:path");

const R = path.join(__dirname, "..", "Shared", "Extension", "Resources");
globalThis.ShutOutTargets = require(path.join(R, "targets.js"));
const E = require(path.join(R, "engine.js"));
const T = globalThis.ShutOutTargets;

const HOUR = 3600 * 1000;
const NOW = new Date(2026, 11, 10, 12, 0, 0).getTime();
const TODAY = E.todayDateKey(NOW);

function rule(changes) {
  return Object.assign(E.newRule("YOUTUBE_SHORTS"), changes || {});
}

test("turning a limit on applies immediately", () => {
  const out = E.requestLimitChange(rule(), 15, NOW);
  assert.equal(out.updatedRule.dailyLimitMinutes, 15);
  assert.equal(out.updatedRule.status, "ACTIVE");
  assert.equal(out.event.eventType, "ENABLED");
});

test("tightening applies immediately", () => {
  const out = E.requestLimitChange(rule({ dailyLimitMinutes: 30, status: "ACTIVE" }), 0, NOW);
  assert.equal(out.updatedRule.dailyLimitMinutes, 0);
  assert.equal(out.event.eventType, "LIMIT_TIGHTENED");
});

test("loosening waits at least 24 hours, even if a shorter wait is asked for", () => {
  const out = E.requestLimitChange(rule({ dailyLimitMinutes: 0, status: "ACTIVE" }), -1, NOW, 2);
  assert.equal(out.updatedRule.dailyLimitMinutes, 0);
  assert.equal(out.updatedRule.pendingLimitMinutes, -1);
  assert.equal(out.updatedRule.status, "COOLDOWN");
  assert.equal(out.updatedRule.cooldownEndsAtMillis, NOW + 24 * HOUR);
});

test("cooldown completes after the wait", () => {
  const pending = E.requestLimitChange(rule({ dailyLimitMinutes: 0, status: "ACTIVE" }), 30, NOW).updatedRule;
  assert.equal(E.resolveIfExpired(pending, NOW + 23 * HOUR).event, null);
  const done = E.resolveIfExpired(pending, NOW + 24 * HOUR);
  assert.equal(done.updatedRule.dailyLimitMinutes, 30);
  assert.equal(done.updatedRule.pendingLimitMinutes, null);
  assert.equal(done.event.eventType, "COOLDOWN_COMPLETED");
});

test("a looser second request restarts the timer; a stricter one keeps it", () => {
  const first = E.requestLimitChange(rule({ dailyLimitMinutes: 0, status: "ACTIVE" }), 15, NOW).updatedRule;
  const looser = E.requestLimitChange(first, 60, NOW + HOUR).updatedRule;
  assert.equal(looser.cooldownEndsAtMillis, NOW + HOUR + 24 * HOUR);
  const stricter = E.requestLimitChange(first, 10, NOW + HOUR).updatedRule;
  assert.equal(stricter.cooldownEndsAtMillis, NOW + 24 * HOUR);
  assert.equal(stricter.pendingLimitMinutes, 10);
});

test("asking for the current limit cancels a pending loosening", () => {
  const pending = E.requestLimitChange(rule({ dailyLimitMinutes: 0, status: "ACTIVE" }), -1, NOW).updatedRule;
  const out = E.requestLimitChange(pending, 0, NOW + HOUR);
  assert.equal(out.updatedRule.pendingLimitMinutes, null);
  assert.equal(out.updatedRule.status, "ACTIVE");
  assert.equal(out.event.eventType, "COOLDOWN_CANCELLED");
});

test("usage counts up to the limit, then blocks", () => {
  let r = rule({ dailyLimitMinutes: 1, status: "ACTIVE" });
  let out;
  for (let i = 0; i < 59; i++) {
    out = E.addUsageMillis(r, 1000, NOW + i * 1000, TODAY);
    assert.equal(out.shouldBlock, false);
    r = out.updatedRule;
  }
  out = E.addUsageMillis(r, 1000, NOW + 60000, TODAY);
  assert.equal(out.shouldBlock, true);
  assert.equal(out.event.eventType, "BLOCKED");
  assert.equal(out.updatedRule.blockedCount, 1);
});

test("usage resets on a new day", () => {
  const r = rule({ dailyLimitMinutes: 1, status: "ACTIVE", usedTodayMillis: 60000, usageDateKey: "2026-12-09" });
  assert.equal(E.isCurrentlyAtOrOverLimit(r, TODAY), false);
  const out = E.addUsageMillis(r, 1000, NOW, TODAY);
  assert.equal(out.shouldBlock, false);
  assert.equal(out.updatedRule.usedTodayMillis, 1000);
});

test("opening a blocked target during the wait resets the loosening (relapse)", () => {
  const pending = E.requestLimitChange(rule({ dailyLimitMinutes: 0, status: "ACTIVE" }), -1, NOW).updatedRule;
  const out = E.onAttemptDetected(pending, NOW + 3 * HOUR, TODAY);
  assert.equal(out.shouldBlock, true);
  assert.equal(out.wasRelapseReset, true);
  assert.equal(out.updatedRule.pendingLimitMinutes, null);
  assert.equal(out.updatedRule.dailyLimitMinutes, 0);
  assert.equal(out.updatedRule.relapseCount, 1);
  assert.equal(out.event.eventType, "RELAPSE_RESET");
});

test("opening it with allowance left during the wait doesn't reset anything", () => {
  const r = rule({ dailyLimitMinutes: 10, status: "ACTIVE", usageDateKey: TODAY });
  const pending = E.requestLimitChange(r, 30, NOW).updatedRule;
  const out = E.onAttemptDetected(pending, NOW + HOUR, TODAY);
  assert.equal(out.shouldBlock, false);
  assert.equal(out.updatedRule.pendingLimitMinutes, 30);
});

test("OFF never blocks", () => {
  const out = E.addUsageMillis(rule(), 10 * HOUR, NOW, TODAY);
  assert.equal(out.shouldBlock, false);
  assert.equal(E.onAttemptDetected(rule(), NOW, TODAY).shouldBlock, false);
});

test("stored state is repaired and the wait can't be set under 24h", () => {
  const s = E.normalizeState({ rules: { X_TIMELINE: { dailyLimitMinutes: 0 } }, settings: { cooldownHours: 1 } }, T.ids());
  assert.equal(s.settings.cooldownHours, 24);
  assert.equal(s.rules.X_TIMELINE.dailyLimitMinutes, 0);
  assert.equal(s.rules.YOUTUBE_SHORTS.dailyLimitMinutes, -1);
  assert.deepEqual(E.normalizeState(null, T.ids()).events, []);
});

test("URL detection", () => {
  const id = (u) => (T.detect(u) || {}).id || null;
  assert.equal(id("https://www.youtube.com/shorts/abc123"), "YOUTUBE_SHORTS");
  assert.equal(id("https://m.youtube.com/shorts/abc123"), "YOUTUBE_SHORTS");
  assert.equal(id("https://www.youtube.com/watch?v=abc"), null);
  assert.equal(id("https://www.instagram.com/reels/xyz/"), "INSTAGRAM_REELS");
  assert.equal(id("https://www.instagram.com/reel/xyz/"), "INSTAGRAM_REELS");
  assert.equal(id("https://www.instagram.com/stories/someone/123/"), "INSTAGRAM_STORIES");
  assert.equal(id("https://www.instagram.com/"), "INSTAGRAM_PHOTOS");
  assert.equal(id("https://www.instagram.com/explore/"), "INSTAGRAM_PHOTOS");
  assert.equal(id("https://www.instagram.com/p/abc/"), "INSTAGRAM_PHOTOS");
  assert.equal(id("https://www.instagram.com/direct/inbox/"), null);
  assert.equal(id("https://x.com/home"), "X_TIMELINE");
  assert.equal(id("https://mobile.twitter.com/someone"), "X_TIMELINE");
  assert.equal(id("https://notyoutube.com/shorts/1"), null);
  assert.equal(id("https://box.com/"), null);
});

test("Instagram home feed is a soft block (hide posts), Explore is a full block", () => {
  const photos = T.byId("INSTAGRAM_PHOTOS");
  assert.equal(photos.softBlock(new URL("https://www.instagram.com/")), true);
  assert.equal(photos.softBlock(new URL("https://www.instagram.com/explore/")), false);
});
