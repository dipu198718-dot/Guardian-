package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<MemoryEntry>>

    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<MemoryEntry>

    @Query("SELECT * FROM memories WHERE category = :category ORDER BY updatedAt DESC")
    suspend fun getByCategory(category: String): List<MemoryEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: MemoryEntry): Long

    @Update
    suspend fun update(entry: MemoryEntry)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM memories")
    suspend fun clearAll()
}

@Dao
interface AutomationRuleDao {
    @Query("SELECT * FROM automation_rules ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AutomationRuleEntity>>

    @Query("SELECT * FROM automation_rules WHERE enabled = 1")
    suspend fun getEnabledOnce(): List<AutomationRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: AutomationRuleEntity): Long

    @Update
    suspend fun update(rule: AutomationRuleEntity)

    @Query("DELETE FROM automation_rules WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface WeatherCacheDao {
    @Query("SELECT * FROM weather_cache WHERE id = 1")
    fun observeLatest(): Flow<WeatherCacheEntity?>

    @Query("SELECT * FROM weather_cache WHERE id = 1")
    suspend fun getLatestOnce(): WeatherCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(cache: WeatherCacheEntity)
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentOnce(limit: Int = 16): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}

@Dao
interface AuthorizedConversationDao {
    @Query("SELECT * FROM authorized_conversations ORDER BY analyzedAtMillis DESC")
    fun observeAll(): Flow<List<AuthorizedConversationEntity>>

    @Query("SELECT * FROM authorized_conversations WHERE LOWER(contactName) LIKE '%' || LOWER(:query) || '%' ORDER BY analyzedAtMillis DESC LIMIT 1")
    suspend fun findByContact(query: String): AuthorizedConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: AuthorizedConversationEntity): Long

    @Query("DELETE FROM authorized_conversations WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM authorized_conversations")
    suspend fun clearAll()
}

@Dao
interface VoiceProfileDao {
    @Query("SELECT * FROM voice_profiles WHERE id = 1")
    fun observeProfile(): Flow<VoiceProfileEntity?>

    @Query("SELECT * FROM voice_profiles WHERE id = 1")
    suspend fun getProfileOnce(): VoiceProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: VoiceProfileEntity)

    @Query("DELETE FROM voice_profiles")
    suspend fun clear()
}

@Dao
interface SecurityReportDao {
    @Query("SELECT * FROM security_reports ORDER BY scannedAtMillis DESC LIMIT 10")
    fun observeRecent(): Flow<List<SecurityReportEntity>>

    @Query("SELECT * FROM security_reports ORDER BY scannedAtMillis DESC LIMIT 1")
    suspend fun getLatestOnce(): SecurityReportEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(report: SecurityReportEntity): Long
}

@Dao
interface CallAutoRuleDao {
    @Query("SELECT * FROM call_rules ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<CallAutoRuleEntity>>

    @Query("SELECT * FROM call_rules WHERE enabled = 1")
    suspend fun getEnabledOnce(): List<CallAutoRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: CallAutoRuleEntity): Long

    @Update
    suspend fun update(rule: CallAutoRuleEntity)

    @Query("DELETE FROM call_rules WHERE id = :id")
    suspend fun deleteById(id: Long)
}
