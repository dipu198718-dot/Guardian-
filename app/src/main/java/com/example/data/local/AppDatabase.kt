package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MemoryEntry::class,
        AutomationRuleEntity::class,
        WeatherCacheEntity::class,
        ChatMessageEntity::class,
        AuthorizedConversationEntity::class,
        VoiceProfileEntity::class,
        SecurityReportEntity::class,
        CallAutoRuleEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao
    abstract fun automationRuleDao(): AutomationRuleDao
    abstract fun weatherCacheDao(): WeatherCacheDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun authorizedConversationDao(): AuthorizedConversationDao
    abstract fun voiceProfileDao(): VoiceProfileDao
    abstract fun securityReportDao(): SecurityReportDao
    abstract fun callAutoRuleDao(): CallAutoRuleDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "aira_companion.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
