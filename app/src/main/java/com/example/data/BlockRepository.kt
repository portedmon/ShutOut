package com.example.data

import android.content.Context
import com.example.domain.AppLanguage
import com.example.domain.AttemptDetectionOutcome
import com.example.domain.BlockRuleEngine
import com.example.domain.BlockStatus
import com.example.domain.BlockTarget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class BlockRepository(private val dao: ShutoutDao) {
    private val ruleMutex = Mutex()

    val rulesFlow: Flow<List<BlockRuleEntity>> = dao.observeAllRules().map { list ->
        val byId = list.associateBy { it.targetId }
        val todayKey = BlockRuleEngine.todayDateKey()
        BlockTarget.entries.map { target ->
            val entity = byId[target.id] ?: BlockRuleEntity(
                targetId = target.id,
                status = BlockStatus.OFF.name,
                dailyLimitMinutes = BlockRuleEngine.LIMIT_UNLIMITED,
            )
            BlockRuleEngine.normalizeUsageForDate(entity, todayKey)
        }
    }

    val eventsFlow: Flow<List<BlockEventEntity>> = dao.observeRecentEvents()

    val settingsFlow: Flow<AppSettingsEntity> = dao.observeSettings().map {
        it ?: AppSettingsEntity()
    }

    suspend fun ensureInitialized() {
        ruleMutex.withLock {
            val defaults = BlockTarget.entries.map { target ->
                BlockRuleEntity(
                    targetId = target.id,
                    status = BlockStatus.OFF.name,
                    dailyLimitMinutes = BlockRuleEngine.LIMIT_UNLIMITED,
                )
            }
            dao.insertRulesIfAbsent(defaults)
            dao.insertSettingsIfAbsent(AppSettingsEntity())
        }
    }

    suspend fun requestLimitChange(
        target: BlockTarget,
        targetLimitMinutes: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        ruleMutex.withLock {
            val current = getOrCreateRule(target)
            val settings = dao.getSettingsOnce() ?: AppSettingsEntity()
            val result = BlockRuleEngine.requestLimitChange(
                rule = current,
                targetLimitMinutes = targetLimitMinutes,
                nowMillis = nowMillis,
                cooldownHours = settings.cooldownHours,
                language = settings.language,
            )
            dao.upsertRule(result.updatedRule)
            result.event?.let { dao.insertEvent(it) }
        }
    }

    suspend fun cancelCooldown(target: BlockTarget, nowMillis: Long = System.currentTimeMillis()) {
        ruleMutex.withLock {
            val current = getOrCreateRule(target)
            val settings = dao.getSettingsOnce() ?: AppSettingsEntity()
            val result = BlockRuleEngine.cancelCooldown(current, nowMillis, settings.language)
            dao.upsertRule(result.updatedRule)
            result.event?.let { dao.insertEvent(it) }
        }
    }

    suspend fun resolveExpiredCooldowns(nowMillis: Long = System.currentTimeMillis()) {
        ruleMutex.withLock {
            val rules = dao.getAllRulesOnce()
            val settings = dao.getSettingsOnce() ?: AppSettingsEntity()
            for (rule in rules) {
                val result = BlockRuleEngine.resolveIfExpired(rule, nowMillis, settings.language)
                if (result.event != null) {
                    dao.upsertRule(result.updatedRule)
                    dao.insertEvent(result.event)
                }
            }
        }
    }

    suspend fun recordAttemptDetected(
        target: BlockTarget,
        nowMillis: Long = System.currentTimeMillis(),
    ): AttemptDetectionOutcome {
        return ruleMutex.withLock {
            val current = getOrCreateRule(target)
            val settings = dao.getSettingsOnce() ?: AppSettingsEntity()
            val outcome = BlockRuleEngine.onAttemptDetected(current, nowMillis, language = settings.language)
            if (outcome.updatedRule != current) {
                dao.upsertRule(outcome.updatedRule)
            }
            outcome.event?.let { dao.insertEvent(it) }
            outcome
        }
    }

    suspend fun recordUsageTick(
        target: BlockTarget,
        deltaMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): AttemptDetectionOutcome {
        return ruleMutex.withLock {
            val current = getOrCreateRule(target)
            val settings = dao.getSettingsOnce() ?: AppSettingsEntity()
            val outcome = BlockRuleEngine.addUsageMillis(current, deltaMillis, nowMillis, language = settings.language)
            if (outcome.updatedRule != current) {
                dao.upsertRule(outcome.updatedRule)
            }
            outcome.event?.let { dao.insertEvent(it) }
            outcome
        }
    }

    suspend fun updateCooldownHours(hours: Int) {
        ruleMutex.withLock {
            val current = dao.getSettingsOnce() ?: AppSettingsEntity()
            dao.upsertSettings(
                current.copy(cooldownHours = maxOf(hours, BlockRuleEngine.MIN_COOLDOWN_HOURS))
            )
        }
    }

    suspend fun updateOverlayEnabled(enabled: Boolean) {
        ruleMutex.withLock {
            val current = dao.getSettingsOnce() ?: AppSettingsEntity()
            dao.upsertSettings(current.copy(showInterceptionOverlay = enabled))
        }
    }

    suspend fun updateGoHomeOnBlock(goHome: Boolean) {
        ruleMutex.withLock {
            val current = dao.getSettingsOnce() ?: AppSettingsEntity()
            dao.upsertSettings(current.copy(goHomeOnBlock = goHome))
        }
    }

    suspend fun updateInstagramPartialBlackout(enabled: Boolean) {
        ruleMutex.withLock {
            val current = dao.getSettingsOnce() ?: AppSettingsEntity()
            dao.upsertSettings(current.copy(useInstagramPartialBlackout = enabled))
        }
    }

    suspend fun updateLanguage(language: AppLanguage) {
        ruleMutex.withLock {
            val current = dao.getSettingsOnce() ?: AppSettingsEntity()
            dao.upsertSettings(current.copy(languageCode = language.code))
        }
    }

    suspend fun clearLogs() {
        ruleMutex.withLock {
            dao.clearEvents()
        }
    }

    private suspend fun getOrCreateRule(target: BlockTarget): BlockRuleEntity {
        return dao.getRuleById(target.id) ?: BlockRuleEntity(
            targetId = target.id,
            status = BlockStatus.OFF.name,
            dailyLimitMinutes = BlockRuleEngine.LIMIT_UNLIMITED,
        ).also { dao.insertRulesIfAbsent(listOf(it)) }
    }

    companion object {
        @Volatile
        private var INSTANCE: BlockRepository? = null

        fun getInstance(context: Context): BlockRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: BlockRepository(ShutoutDatabase.getInstance(context).shutoutDao())
                    .also { INSTANCE = it }
            }
        }
    }
}
