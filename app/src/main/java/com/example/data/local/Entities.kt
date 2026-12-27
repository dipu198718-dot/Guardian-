package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "memories")
data class MemoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // PREFERENCE, FAVORITE_SONG, FAVORITE_CONTACT, CONTEXT, INSTRUCTION, RULE
    val title: String,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "automation_rules")
data class AutomationRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val triggerPhrase: String,
    val actionDescription: String,
    val requireConfirmation: Boolean = true,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "weather_cache")
data class WeatherCacheEntity(
    @PrimaryKey val id: Int = 1,
    val latitude: Double,
    val longitude: Double,
    val locationLabel: String,
    val temperatureC: Double,
    val conditionText: String,
    val rainProbabilityPercent: Int,
    val windKph: Double,
    val tomorrowRainChancePercent: Int,
    val tomorrowSummary: String,
    val cachedAtMillis: Long
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user" or "aira" or "system"
    val text: String,
    val moodTag: String = "WARM",
    val sourceBadge: String = "Offline Brain",
    val isPlaceholderCloudNotice: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "authorized_conversations")
data class AuthorizedConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactName: String,
    val appName: String,
    val rawExcerpt: String,
    val topicSummary: String,
    val unansweredQuestion: String,
    val commitments: String,
    val analyzedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "voice_profiles")
data class VoiceProfileEntity(
    @PrimaryKey val id: Int = 1,
    val ownerName: String,
    val avgPitchHz: Float,
    val rmsEnergy: Float,
    val zeroCrossingRate: Float,
    val enrolledAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "security_reports")
data class SecurityReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val riskScore: Int,
    val riskLevel: String,
    val summary: String,
    val findingsDetails: String,
    val scannedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "call_rules")
data class CallAutoRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val callerQuery: String,
    val instruction: String,
    val enabled: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)
