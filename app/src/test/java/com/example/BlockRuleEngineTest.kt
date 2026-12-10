package com.example

import com.example.data.BlockRuleEntity
import com.example.domain.BlockEventType
import com.example.domain.BlockRuleEngine
import com.example.domain.BlockStatus
import com.example.domain.BlockTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockRuleEngineTest {

    private fun baseRule(limitMinutes: Int = BlockRuleEngine.LIMIT_UNLIMITED): BlockRuleEntity {
        return BlockRuleEntity(
            targetId = BlockTarget.YOUTUBE_SHORTS.id,
            status = if (limitMinutes < 0) BlockStatus.OFF.name else BlockStatus.ACTIVE.name,
            dailyLimitMinutes = limitMinutes,
        )
    }

    @Test
    fun tighteningLimitOrEnablingAppliesImmediately() {
        val now = 1_000_000L
        val res30 = BlockRuleEngine.requestLimitChange(baseRule(), 30, now)
        assertEquals(BlockStatus.ACTIVE.name, res30.updatedRule.status)
        assertEquals(30, res30.updatedRule.dailyLimitMinutes)
        assertNull(res30.updatedRule.pendingLimitMinutes)

        // Tightening from 30 -> 10 -> 0 applies immediately
        val res10 = BlockRuleEngine.requestLimitChange(res30.updatedRule, 10, now + 100L)
        assertEquals(10, res10.updatedRule.dailyLimitMinutes)
        assertEquals(BlockEventType.LIMIT_TIGHTENED.name, res10.event?.eventType)

        val res0 = BlockRuleEngine.requestLimitChange(res10.updatedRule, 0, now + 200L)
        assertEquals(0, res0.updatedRule.dailyLimitMinutes)
    }

    @Test
    fun looseningOrRemovingRequiresAtLeast24HoursCooldown() {
        val now = 10_000L
        val shutout = BlockRuleEngine.requestLimitChange(baseRule(), 0, now).updatedRule

        // Step-up 0 -> 15 min/day requires >=24h cooldown (even if caller passes 1 hour)
        val stepUp = BlockRuleEngine.requestLimitChange(shutout, 15, now + 500L, cooldownHours = 1)
        assertEquals(BlockStatus.COOLDOWN.name, stepUp.updatedRule.status)
        assertEquals(0, stepUp.updatedRule.dailyLimitMinutes)
        assertEquals(15, stepUp.updatedRule.pendingLimitMinutes)
        assertEquals(
            now + 500L + BlockRuleEngine.MIN_COOLDOWN_MILLIS,
            stepUp.updatedRule.cooldownEndsAtMillis,
        )
        assertEquals(BlockEventType.LOOSEN_REQUESTED.name, stepUp.event?.eventType)
    }

    @Test
    fun blockedAttemptDuringCooldownResetsPendingLoosening() {
        val start = 1_000_000L
        val shutout = BlockRuleEngine.requestLimitChange(baseRule(), 0, start).updatedRule
        val cooldown = BlockRuleEngine.requestLimitChange(shutout, 15, start + 1_000L, 24).updatedRule

        // Attempt 12 hours into the 24-hour cooldown
        val attemptTime = start + 1_000L + (12L * 60L * 60L * 1000L)
        val outcome = BlockRuleEngine.onAttemptDetected(cooldown, attemptTime, "2026-12-07")

        assertTrue(outcome.shouldBlock)
        assertTrue(outcome.wasRelapseReset)
        assertEquals(BlockStatus.ACTIVE.name, outcome.updatedRule.status)
        assertEquals(0, outcome.updatedRule.dailyLimitMinutes)
        assertNull(outcome.updatedRule.pendingLimitMinutes)
        assertNull(outcome.updatedRule.cooldownEndsAtMillis)
        assertEquals(1, outcome.updatedRule.relapseCount)
        assertEquals(BlockEventType.RELAPSE_RESET.name, outcome.event?.eventType)
    }

    @Test
    fun cleanCooldownTransitionsToSteppedLimitAndTracksDailyUsage() {
        val start = 1_000_000L
        val shutout = BlockRuleEngine.requestLimitChange(baseRule(), 0, start).updatedRule
        val cooldown = BlockRuleEngine.requestLimitChange(shutout, 5, start, 24).updatedRule

        // 24h passes cleanly -> becomes 5 min/day
        val afterDay = start + BlockRuleEngine.MIN_COOLDOWN_MILLIS
        val resolved = BlockRuleEngine.resolveIfExpired(cooldown, afterDay)
        assertEquals(5, resolved.updatedRule.dailyLimitMinutes)
        assertEquals(BlockStatus.ACTIVE.name, resolved.updatedRule.status)
        assertNull(resolved.updatedRule.pendingLimitMinutes)

        // Request loosening 5 -> UNLIMITED (-1)
        val pendingUnlock = BlockRuleEngine.requestLimitChange(
            resolved.updatedRule,
            BlockRuleEngine.LIMIT_UNLIMITED,
            afterDay + 1000L,
            24,
        ).updatedRule

        // 4 minutes of usage is allowed without triggering relapse reset
        val tick4m = BlockRuleEngine.addUsageMillis(
            pendingUnlock,
            4L * 60_000L,
            afterDay + 5000L,
            "2026-12-08",
        )
        assertFalse(tick4m.shouldBlock)
        assertFalse(tick4m.wasRelapseReset)
        assertEquals(BlockRuleEngine.LIMIT_UNLIMITED, tick4m.updatedRule.pendingLimitMinutes)

        // Crossing 5 minutes triggers block AND resets the loosening cooldown!
        val tickOver = BlockRuleEngine.addUsageMillis(
            tick4m.updatedRule,
            60_000L,
            afterDay + 6000L,
            "2026-12-08",
        )
        assertTrue(tickOver.shouldBlock)
        assertTrue(tickOver.wasRelapseReset)
        assertNull(tickOver.updatedRule.pendingLimitMinutes)
        assertEquals(5, tickOver.updatedRule.dailyLimitMinutes)
    }

    @Test
    fun supportsKoreanLabelsAndEventMessages() {
        assertEquals(
            "제한 없음 (OFF)",
            BlockRuleEngine.formatLimitLabel(BlockRuleEngine.LIMIT_UNLIMITED, com.example.domain.AppLanguage.KOREAN),
        )
        assertEquals(
            "0분 (완전 차단)",
            BlockRuleEngine.formatLimitLabel(0, com.example.domain.AppLanguage.KOREAN),
        )
        assertEquals(
            "하루 15분",
            BlockRuleEngine.formatLimitLabel(15, com.example.domain.AppLanguage.KOREAN),
        )

        val now = 2_000_000L
        val enabled = BlockRuleEngine.requestLimitChange(
            baseRule(),
            0,
            now,
            language = com.example.domain.AppLanguage.KOREAN,
        )
        assertTrue(enabled.event?.detail?.contains("YouTube 쇼츠") == true)
        assertTrue(enabled.event?.detail?.contains("완전 차단") == true)

        val cooldown = BlockRuleEngine.requestLimitChange(
            enabled.updatedRule,
            10,
            now + 100L,
            cooldownHours = 24,
            language = com.example.domain.AppLanguage.KOREAN,
        )
        assertTrue(cooldown.event?.detail?.contains("완화 예약") == true)

        val relapse = BlockRuleEngine.onAttemptDetected(
            cooldown.updatedRule,
            now + 200L,
            todayKey = "2026-12-08",
            language = com.example.domain.AppLanguage.KOREAN,
        )
        assertTrue(relapse.wasRelapseReset)
        assertTrue(relapse.event?.detail?.contains("초기화") == true)
    }
}
