package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.AppLanguage
import com.example.domain.BlockRuleEngine

@Entity(tableName = "block_rules")
data class BlockRuleEntity(
    @PrimaryKey val targetId: String,
    val status: String,
    val dailyLimitMinutes: Int = BlockRuleEngine.LIMIT_UNLIMITED,
    val pendingLimitMinutes: Int? = null,
    val enabledAtMillis: Long? = null,
    val cooldownStartedAtMillis: Long? = null,
    val cooldownEndsAtMillis: Long? = null,
    val usedTodayMillis: Long = 0L,
    val usageDateKey: String = "",
    val blockedCount: Int = 0,
    val relapseCount: Int = 0,
    val lastBlockedAtMillis: Long? = null,
    val lastRelapseAtMillis: Long? = null,
)

@Entity(tableName = "block_events")
data class BlockEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val targetId: String,
    val eventType: String,
    val timestampMillis: Long,
    val detail: String,
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val cooldownHours: Int = 24,
    val showInterceptionOverlay: Boolean = true,
    val goHomeOnBlock: Boolean = false,
    val useInstagramPartialBlackout: Boolean = true,
    val languageCode: String = AppLanguage.JAPANESE.code,
) {
    val language: AppLanguage
        get() = AppLanguage.fromCode(languageCode)
}
