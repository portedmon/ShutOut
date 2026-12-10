package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettingsEntity
import com.example.data.BlockEventEntity
import com.example.data.BlockRepository
import com.example.data.BlockRuleEntity
import com.example.domain.AppLanguage
import com.example.domain.BlockRuleEngine
import com.example.domain.BlockStatus
import com.example.domain.BlockTarget
import com.example.service.AccessibilityStatusHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class BlockRuleUiModel(
    val target: BlockTarget,
    val status: BlockStatus,
    val dailyLimitMinutes: Int,
    val pendingLimitMinutes: Int?,
    val usedTodayMillis: Long,
    val isAppInstalled: Boolean,
    val cooldownStartedAtMillis: Long?,
    val cooldownEndsAtMillis: Long?,
    val remainingMillis: Long,
    val cooldownProgress: Float,
    val blockedCount: Int,
    val relapseCount: Int,
) {
    val isRestricted: Boolean
        get() = dailyLimitMinutes >= 0

    val usageProgress: Float
        get() = if (dailyLimitMinutes > 0) {
            (usedTodayMillis.toFloat() / (dailyLimitMinutes * 60_000f)).coerceIn(0f, 1f)
        } else {
            0f
        }
}

data class TestInterceptionPreview(
    val target: BlockTarget,
    val shouldBlock: Boolean,
    val wasRelapseReset: Boolean,
)

data class MainUiState(
    val rules: List<BlockRuleUiModel> = emptyList(),
    val events: List<BlockEventEntity> = emptyList(),
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val isAccessibilityEnabled: Boolean = false,
    val editingLimitTarget: BlockTarget? = null,
    val testPreview: TestInterceptionPreview? = null,
    val nowMillis: Long = System.currentTimeMillis(),
) {
    val activeShieldCount: Int
        get() = rules.count { it.isRestricted }

    val cooldownCount: Int
        get() = rules.count { it.status == BlockStatus.COOLDOWN }

    val totalBlocks: Int
        get() = rules.sumOf { it.blockedCount }

    val totalRelapses: Int
        get() = rules.sumOf { it.relapseCount }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = BlockRepository.getInstance(application)
    private val appContext = application.applicationContext

    private val nowFlow = MutableStateFlow(System.currentTimeMillis())
    private val accessibilityEnabledFlow = MutableStateFlow(
        AccessibilityStatusHelper.isAccessibilityServiceEnabled(appContext)
    )
    private val installedMapFlow = MutableStateFlow(loadInstalledMap())
    private val editingLimitTargetFlow = MutableStateFlow<BlockTarget?>(null)
    private val testPreviewFlow = MutableStateFlow<TestInterceptionPreview?>(null)

    val uiState: StateFlow<MainUiState> = combine(
        repository.rulesFlow,
        repository.eventsFlow,
        repository.settingsFlow,
        nowFlow,
        accessibilityEnabledFlow,
        installedMapFlow,
        editingLimitTargetFlow,
        testPreviewFlow,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val ruleEntities = values[0] as List<BlockRuleEntity>
        @Suppress("UNCHECKED_CAST")
        val events = values[1] as List<BlockEventEntity>
        val settings = values[2] as AppSettingsEntity
        val now = values[3] as Long
        val serviceEnabled = values[4] as Boolean
        @Suppress("UNCHECKED_CAST")
        val installedMap = values[5] as Map<BlockTarget, Boolean>
        val editingTarget = values[6] as BlockTarget?
        val testPreview = values[7] as TestInterceptionPreview?
        val todayKey = BlockRuleEngine.todayDateKey(now)

        val uiRules = ruleEntities.mapNotNull { entity ->
            val target = BlockTarget.fromId(entity.targetId) ?: return@mapNotNull null
            val settled = BlockRuleEngine.resolveIfExpired(entity, now).updatedRule
            val normalized = BlockRuleEngine.normalizeUsageForDate(settled, todayKey)
            val endsAt = normalized.cooldownEndsAtMillis
            val startedAt = normalized.cooldownStartedAtMillis

            val effectiveStatus = when {
                normalized.pendingLimitMinutes != null && endsAt != null && now < endsAt -> BlockStatus.COOLDOWN
                normalized.dailyLimitMinutes >= 0 -> BlockStatus.ACTIVE
                else -> BlockStatus.OFF
            }

            val remaining = if (effectiveStatus == BlockStatus.COOLDOWN && endsAt != null) {
                (endsAt - now).coerceAtLeast(0L)
            } else {
                0L
            }

            val progress = if (effectiveStatus == BlockStatus.COOLDOWN &&
                startedAt != null && endsAt != null && endsAt > startedAt
            ) {
                val total = (endsAt - startedAt).toFloat()
                val elapsed = (now - startedAt).toFloat().coerceIn(0f, total)
                elapsed / total
            } else {
                0f
            }

            BlockRuleUiModel(
                target = target,
                status = effectiveStatus,
                dailyLimitMinutes = normalized.dailyLimitMinutes,
                pendingLimitMinutes = normalized.pendingLimitMinutes,
                usedTodayMillis = normalized.usedTodayMillis,
                isAppInstalled = installedMap[target] ?: false,
                cooldownStartedAtMillis = startedAt,
                cooldownEndsAtMillis = endsAt,
                remainingMillis = remaining,
                cooldownProgress = progress,
                blockedCount = normalized.blockedCount,
                relapseCount = normalized.relapseCount,
            )
        }

        MainUiState(
            rules = uiRules,
            events = events,
            settings = settings,
            isAccessibilityEnabled = serviceEnabled,
            editingLimitTarget = editingTarget,
            testPreview = testPreview,
            nowMillis = now,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState(),
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
            repository.resolveExpiredCooldowns(System.currentTimeMillis())
        }
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                nowFlow.value = now
                val hasExpiredCooldown = uiState.value.rules.any {
                    it.status == BlockStatus.COOLDOWN && (it.cooldownEndsAtMillis ?: Long.MAX_VALUE) <= now
                }
                if (hasExpiredCooldown) {
                    repository.resolveExpiredCooldowns(now)
                }
                delay(1000L)
            }
        }
    }

    fun refreshSystemStatus() {
        accessibilityEnabledFlow.value = AccessibilityStatusHelper.isAccessibilityServiceEnabled(appContext)
        installedMapFlow.value = loadInstalledMap()
        viewModelScope.launch {
            repository.resolveExpiredCooldowns(System.currentTimeMillis())
        }
    }

    fun onRuleSwitchToggled(rule: BlockRuleUiModel) {
        if (!rule.isRestricted) {
            // OFF -> immediately enable complete shutout (0 min/day)
            viewModelScope.launch {
                repository.requestLimitChange(rule.target, BlockRuleEngine.LIMIT_COMPLETE_SHUTOUT)
            }
        } else {
            // Restricted -> open limit & stepped cooldown dialog
            editingLimitTargetFlow.value = rule.target
        }
    }

    fun openLimitEditor(target: BlockTarget) {
        editingLimitTargetFlow.value = target
    }

    fun dismissLimitEditor() {
        editingLimitTargetFlow.value = null
    }

    fun applyLimitChange(target: BlockTarget, targetLimitMinutes: Int) {
        editingLimitTargetFlow.value = null
        viewModelScope.launch {
            repository.requestLimitChange(target, targetLimitMinutes)
        }
    }

    fun cancelCooldown(target: BlockTarget) {
        viewModelScope.launch {
            repository.cancelCooldown(target)
        }
    }

    fun updateCooldownHours(hours: Int) {
        viewModelScope.launch {
            repository.updateCooldownHours(hours)
        }
    }

    fun updateOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateOverlayEnabled(enabled)
        }
    }

    fun updateGoHomeOnBlock(goHome: Boolean) {
        viewModelScope.launch {
            repository.updateGoHomeOnBlock(goHome)
        }
    }

    fun updateInstagramPartialBlackout(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateInstagramPartialBlackout(enabled)
        }
    }

    fun updateLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.updateLanguage(language)
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            repository.clearLogs()
        }
    }

    fun runInterceptionTest(target: BlockTarget) {
        viewModelScope.launch {
            val outcome = repository.recordAttemptDetected(target, System.currentTimeMillis())
            testPreviewFlow.value = TestInterceptionPreview(
                target = target,
                shouldBlock = outcome.shouldBlock,
                wasRelapseReset = outcome.wasRelapseReset,
            )
        }
    }

    fun dismissTestPreview() {
        testPreviewFlow.value = null
    }

    private fun loadInstalledMap(): Map<BlockTarget, Boolean> {
        return BlockTarget.entries.associateWith { target ->
            AccessibilityStatusHelper.isTargetAppInstalled(appContext, target)
        }
    }
}
