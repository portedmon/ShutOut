package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ShutoutDao {
    @Query("SELECT * FROM block_rules")
    fun observeAllRules(): Flow<List<BlockRuleEntity>>

    @Query("SELECT * FROM block_rules")
    suspend fun getAllRulesOnce(): List<BlockRuleEntity>

    @Query("SELECT * FROM block_rules WHERE targetId = :targetId LIMIT 1")
    suspend fun getRuleById(targetId: String): BlockRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: BlockRuleEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRulesIfAbsent(rules: List<BlockRuleEntity>)

    @Query("SELECT * FROM block_events ORDER BY timestampMillis DESC LIMIT 200")
    fun observeRecentEvents(): Flow<List<BlockEventEntity>>

    @Insert
    suspend fun insertEvent(event: BlockEventEntity)

    @Query("DELETE FROM block_events")
    suspend fun clearEvents()

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettingsOnce(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: AppSettingsEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSettingsIfAbsent(settings: AppSettingsEntity)
}
