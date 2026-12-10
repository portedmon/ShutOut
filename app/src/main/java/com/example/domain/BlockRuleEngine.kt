package com.example.domain

import com.example.data.BlockEventEntity
import com.example.data.BlockRuleEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RuleTransitionResult(
    val updatedRule: BlockRuleEntity,
    val event: BlockEventEntity? = null,
)

data class AttemptDetectionOutcome(
    val updatedRule: BlockRuleEntity,
    val event: BlockEventEntity?,
    val shouldBlock: Boolean,
    val wasRelapseReset: Boolean,
)

object BlockRuleEngine {
    const val LIMIT_UNLIMITED: Int = -1
    const val LIMIT_COMPLETE_SHUTOUT: Int = 0
    const val MIN_COOLDOWN_HOURS: Int = 24
    const val MILLIS_PER_HOUR: Long = 60L * 60L * 1000L
    const val MIN_COOLDOWN_MILLIS: Long = MIN_COOLDOWN_HOURS * MILLIS_PER_HOUR

    fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
    }

    fun effectiveCooldownMillis(requestedHours: Int): Long {
        val safeHours = maxOf(requestedHours, MIN_COOLDOWN_HOURS)
        return safeHours * MILLIS_PER_HOUR
    }

    fun limitRank(limitMinutes: Int): Int {
        return if (limitMinutes < 0) Int.MAX_VALUE else limitMinutes
    }

    fun isStricter(newLimitMinutes: Int, currentLimitMinutes: Int): Boolean {
        return limitRank(newLimitMinutes) < limitRank(currentLimitMinutes)
    }

    fun isLooser(newLimitMinutes: Int, currentLimitMinutes: Int): Boolean {
        return limitRank(newLimitMinutes) > limitRank(currentLimitMinutes)
    }

    fun formatLimitLabel(
        limitMinutes: Int,
        language: AppLanguage = AppLanguage.JAPANESE,
    ): String {
        return when {
            limitMinutes < 0 -> when (language) {
                AppLanguage.JAPANESE -> "制限なし (OFF)"
                AppLanguage.KOREAN -> "제한 없음 (OFF)"
            }
            limitMinutes == 0 -> when (language) {
                AppLanguage.JAPANESE -> "0分 (完全遮断)"
                AppLanguage.KOREAN -> "0분 (완전 차단)"
            }
            else -> when (language) {
                AppLanguage.JAPANESE -> "1日 ${limitMinutes}分"
                AppLanguage.KOREAN -> "하루 ${limitMinutes}분"
            }
        }
    }

    private fun localizedTargetName(targetId: String, language: AppLanguage): String {
        val target = BlockTarget.fromId(targetId) ?: return targetId
        return when (language) {
            AppLanguage.JAPANESE -> target.displayName
            AppLanguage.KOREAN -> when (target) {
                BlockTarget.YOUTUBE_SHORTS -> "YouTube 쇼츠"
                BlockTarget.INSTAGRAM_REELS -> "Instagram 릴스"
                BlockTarget.INSTAGRAM_STORIES -> "Instagram 스토리"
                BlockTarget.INSTAGRAM_PHOTOS -> "Instagram 사진 게시물"
                BlockTarget.X_TIMELINE -> "X (Twitter) 전체"
                BlockTarget.GOOGLE_DISCOVER -> "Google Discover"
            }
        }
    }

    fun normalizeUsageForDate(rule: BlockRuleEntity, todayKey: String): BlockRuleEntity {
        return if (rule.usageDateKey == todayKey) {
            rule
        } else {
            rule.copy(usedTodayMillis = 0L, usageDateKey = todayKey)
        }
    }

    fun isCurrentlyAtOrOverLimit(rule: BlockRuleEntity, todayKey: String): Boolean {
        val limit = rule.dailyLimitMinutes
        if (limit < 0) return false
        if (limit == 0) return true
        val used = if (rule.usageDateKey == todayKey) rule.usedTodayMillis else 0L
        return used >= limit * 60_000L
    }

    fun remainingAllowanceMillis(rule: BlockRuleEntity, todayKey: String): Long? {
        val limit = rule.dailyLimitMinutes
        if (limit < 0) return null
        if (limit == 0) return 0L
        val used = if (rule.usageDateKey == todayKey) rule.usedTodayMillis else 0L
        return (limit * 60_000L - used).coerceAtLeast(0L)
    }

    /**
     * Request changing [rule.dailyLimitMinutes] to [targetLimitMinutes].
     * - Tightening (shorter time or 0 min): applied IMMEDIATELY.
     * - Loosening (longer time or LIMIT_UNLIMITED / OFF): enters a >=24h COOLDOWN.
     */
    fun requestLimitChange(
        rule: BlockRuleEntity,
        targetLimitMinutes: Int,
        nowMillis: Long,
        cooldownHours: Int = MIN_COOLDOWN_HOURS,
        language: AppLanguage = AppLanguage.JAPANESE,
    ): RuleTransitionResult {
        val settled = resolveIfExpired(rule, nowMillis, language).updatedRule
        val currentLimit = settled.dailyLimitMinutes
        val targetName = localizedTargetName(settled.targetId, language)

        if (targetLimitMinutes == currentLimit) {
            if (settled.pendingLimitMinutes != null) {
                return cancelCooldown(settled, nowMillis, language)
            }
            return RuleTransitionResult(settled, null)
        }

        if (isStricter(targetLimitMinutes, currentLimit)) {
            val eventType = if (currentLimit < 0) {
                BlockEventType.ENABLED
            } else {
                BlockEventType.LIMIT_TIGHTENED
            }
            val updated = settled.copy(
                status = BlockStatus.ACTIVE.name,
                dailyLimitMinutes = targetLimitMinutes,
                pendingLimitMinutes = null,
                enabledAtMillis = settled.enabledAtMillis ?: nowMillis,
                cooldownStartedAtMillis = null,
                cooldownEndsAtMillis = null,
            )
            val limitLabel = formatLimitLabel(targetLimitMinutes, language)
            val detail = when (language) {
                AppLanguage.JAPANESE -> "${targetName}を「${limitLabel}」に設定しました（即時適用）"
                AppLanguage.KOREAN -> "${targetName}을(를) 「${limitLabel}」(으)로 설정했습니다 (즉시 적용)"
            }
            val event = BlockEventEntity(
                targetId = settled.targetId,
                eventType = eventType.name,
                timestampMillis = nowMillis,
                detail = detail,
            )
            return RuleTransitionResult(updated, event)
        }

        val durationMillis = effectiveCooldownMillis(cooldownHours)
        val hours = maxOf(cooldownHours, MIN_COOLDOWN_HOURS)
        val alreadyPending = settled.pendingLimitMinutes

        val shouldStartFreshTimer = alreadyPending == null ||
            isLooser(targetLimitMinutes, alreadyPending)

        val startedAt = if (shouldStartFreshTimer) nowMillis else (settled.cooldownStartedAtMillis ?: nowMillis)
        val endsAt = if (shouldStartFreshTimer) nowMillis + durationMillis else (settled.cooldownEndsAtMillis ?: (nowMillis + durationMillis))

        val updated = settled.copy(
            status = BlockStatus.COOLDOWN.name,
            pendingLimitMinutes = targetLimitMinutes,
            cooldownStartedAtMillis = startedAt,
            cooldownEndsAtMillis = endsAt,
        )
        val limitLabel = formatLimitLabel(targetLimitMinutes, language)
        val detail = when (language) {
            AppLanguage.JAPANESE -> "${targetName}を「${limitLabel}」へ緩和予約しました（${hours}時間の猶予中にブロック対象を見ようとするとリセットされます）"
            AppLanguage.KOREAN -> "${targetName}을(를) 「${limitLabel}」(으)로 완화 예약했습니다 (${hours}시간 유예 중 차단 대상을 보려고 하면 초기화됩니다)"
        }
        val event = BlockEventEntity(
            targetId = settled.targetId,
            eventType = BlockEventType.LOOSEN_REQUESTED.name,
            timestampMillis = nowMillis,
            detail = detail,
        )
        return RuleTransitionResult(updated, event)
    }

    fun cancelCooldown(
        rule: BlockRuleEntity,
        nowMillis: Long,
        language: AppLanguage = AppLanguage.JAPANESE,
    ): RuleTransitionResult {
        if (rule.pendingLimitMinutes == null && rule.status != BlockStatus.COOLDOWN.name) {
            return RuleTransitionResult(rule, null)
        }
        val targetName = localizedTargetName(rule.targetId, language)
        val nextStatus = if (rule.dailyLimitMinutes < 0) BlockStatus.OFF else BlockStatus.ACTIVE
        val updated = rule.copy(
            status = nextStatus.name,
            pendingLimitMinutes = null,
            cooldownStartedAtMillis = null,
            cooldownEndsAtMillis = null,
        )
        val limitLabel = formatLimitLabel(rule.dailyLimitMinutes, language)
        val detail = when (language) {
            AppLanguage.JAPANESE -> "${targetName}の緩和・解除予約を取り消し、「${limitLabel}」を維持しました"
            AppLanguage.KOREAN -> "${targetName}의 완화・해제 예약을 취소하고 「${limitLabel}」 상태를 유지했습니다"
        }
        val event = BlockEventEntity(
            targetId = rule.targetId,
            eventType = BlockEventType.COOLDOWN_CANCELLED.name,
            timestampMillis = nowMillis,
            detail = detail,
        )
        return RuleTransitionResult(updated, event)
    }

    fun resolveIfExpired(
        rule: BlockRuleEntity,
        nowMillis: Long,
        language: AppLanguage = AppLanguage.JAPANESE,
    ): RuleTransitionResult {
        val endsAt = rule.cooldownEndsAtMillis
        val pending = rule.pendingLimitMinutes
        if (pending != null && endsAt != null && nowMillis >= endsAt) {
            val targetName = localizedTargetName(rule.targetId, language)
            val nextStatus = if (pending < 0) BlockStatus.OFF else BlockStatus.ACTIVE
            val updated = rule.copy(
                status = nextStatus.name,
                dailyLimitMinutes = pending,
                pendingLimitMinutes = null,
                cooldownStartedAtMillis = null,
                cooldownEndsAtMillis = null,
            )
            val limitLabel = formatLimitLabel(pending, language)
            val detail = when (language) {
                AppLanguage.JAPANESE -> "${targetName}の猶予期間が完了し、「${limitLabel}」へ移行しました"
                AppLanguage.KOREAN -> "${targetName}의 유예 기간이 완료되어 「${limitLabel}」(으)로 전환되었습니다"
            }
            val event = BlockEventEntity(
                targetId = rule.targetId,
                eventType = BlockEventType.COOLDOWN_COMPLETED.name,
                timestampMillis = endsAt,
                detail = detail,
            )
            return RuleTransitionResult(updated, event)
        }
        return RuleTransitionResult(rule, null)
    }

    fun addUsageMillis(
        rule: BlockRuleEntity,
        deltaMillis: Long,
        nowMillis: Long,
        todayKey: String = todayDateKey(nowMillis),
        language: AppLanguage = AppLanguage.JAPANESE,
    ): AttemptDetectionOutcome {
        val expiredCheck = resolveIfExpired(rule, nowMillis, language)
        val normalized = normalizeUsageForDate(expiredCheck.updatedRule, todayKey)

        if (normalized.dailyLimitMinutes < 0) {
            return AttemptDetectionOutcome(
                updatedRule = normalized,
                event = expiredCheck.event,
                shouldBlock = false,
                wasRelapseReset = false,
            )
        }

        if (normalized.dailyLimitMinutes == 0) {
            return triggerBlockedOutcome(normalized, nowMillis, language)
        }

        val updatedWithUsage = normalized.copy(
            usedTodayMillis = (normalized.usedTodayMillis + deltaMillis.coerceAtLeast(0L)),
        )
        return if (isCurrentlyAtOrOverLimit(updatedWithUsage, todayKey)) {
            triggerBlockedOutcome(updatedWithUsage, nowMillis, language)
        } else {
            AttemptDetectionOutcome(
                updatedRule = updatedWithUsage,
                event = expiredCheck.event,
                shouldBlock = false,
                wasRelapseReset = false,
            )
        }
    }

    fun onAttemptDetected(
        rule: BlockRuleEntity,
        nowMillis: Long,
        todayKey: String = todayDateKey(nowMillis),
        language: AppLanguage = AppLanguage.JAPANESE,
    ): AttemptDetectionOutcome {
        val expiredCheck = resolveIfExpired(rule, nowMillis, language)
        if (expiredCheck.event != null && expiredCheck.updatedRule.dailyLimitMinutes < 0) {
            return AttemptDetectionOutcome(
                updatedRule = normalizeUsageForDate(expiredCheck.updatedRule, todayKey),
                event = expiredCheck.event,
                shouldBlock = false,
                wasRelapseReset = false,
            )
        }

        val current = normalizeUsageForDate(expiredCheck.updatedRule, todayKey)
        if (!isCurrentlyAtOrOverLimit(current, todayKey)) {
            return AttemptDetectionOutcome(
                updatedRule = current,
                event = expiredCheck.event,
                shouldBlock = false,
                wasRelapseReset = false,
            )
        }

        return triggerBlockedOutcome(current, nowMillis, language)
    }

    private fun triggerBlockedOutcome(
        rule: BlockRuleEntity,
        nowMillis: Long,
        language: AppLanguage,
    ): AttemptDetectionOutcome {
        val targetName = localizedTargetName(rule.targetId, language)
        val wasInCooldown = rule.pendingLimitMinutes != null || rule.status == BlockStatus.COOLDOWN.name

        return if (wasInCooldown) {
            val updated = rule.copy(
                status = BlockStatus.ACTIVE.name,
                pendingLimitMinutes = null,
                cooldownStartedAtMillis = null,
                cooldownEndsAtMillis = null,
                blockedCount = rule.blockedCount + 1,
                relapseCount = rule.relapseCount + 1,
                lastBlockedAtMillis = nowMillis,
                lastRelapseAtMillis = nowMillis,
            )
            val limitLabel = formatLimitLabel(rule.dailyLimitMinutes, language)
            val detail = when (language) {
                AppLanguage.JAPANESE -> "猶予期間中に${targetName}を見ようとしたため緩和予約がリセットされ、「${limitLabel}」へ戻りました"
                AppLanguage.KOREAN -> "유예 기간 중 ${targetName}을(를) 보려고 하여 완화 예약이 초기화되고 「${limitLabel}」(으)로 돌아갔습니다"
            }
            val event = BlockEventEntity(
                targetId = rule.targetId,
                eventType = BlockEventType.RELAPSE_RESET.name,
                timestampMillis = nowMillis,
                detail = detail,
            )
            AttemptDetectionOutcome(
                updatedRule = updated,
                event = event,
                shouldBlock = true,
                wasRelapseReset = true,
            )
        } else {
            val updated = rule.copy(
                status = BlockStatus.ACTIVE.name,
                blockedCount = rule.blockedCount + 1,
                lastBlockedAtMillis = nowMillis,
            )
            val limitMsg = if (rule.dailyLimitMinutes > 0) {
                when (language) {
                    AppLanguage.JAPANESE -> "本日の上限（${rule.dailyLimitMinutes}分）に達したため${targetName}をシャットアウトしました"
                    AppLanguage.KOREAN -> "오늘 사용 한도(${rule.dailyLimitMinutes}분)에 도달하여 ${targetName}을(를) 차단했습니다"
                }
            } else {
                when (language) {
                    AppLanguage.JAPANESE -> "${targetName}へのアクセスをシャットアウトしました"
                    AppLanguage.KOREAN -> "${targetName} 접근을 차단했습니다"
                }
            }
            val event = BlockEventEntity(
                targetId = rule.targetId,
                eventType = BlockEventType.BLOCKED.name,
                timestampMillis = nowMillis,
                detail = limitMsg,
            )
            AttemptDetectionOutcome(
                updatedRule = updated,
                event = event,
                shouldBlock = true,
                wasRelapseReset = false,
            )
        }
    }
}
