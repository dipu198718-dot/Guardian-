package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "aira_settings")

enum class ListeningMode(val label: String) {
    MANUAL("Manual Tap"),
    AUTO_WAKE("24/7 Auto Wake"),
    PAUSED("Paused")
}

data class AssistantPreferences(
    val aiName: String = "",
    val wakeWord: String = "Hello Jaan",
    val listeningMode: ListeningMode = ListeningMode.AUTO_WAKE,
    val ttsSpeed: Float = 1.0f,
    val ttsPitch: Float = 1.08f,
    val voiceAutoReplyEnabled: Boolean = true,
    val backgroundServiceEnabled: Boolean = true,
    val callAnnouncementEnabled: Boolean = true,
    val notificationAnnouncementEnabled: Boolean = true,
    val aiCallAutoAnswerEnabled: Boolean = false,
    val darkTheme: Boolean = true,
    val nightModeEnabled: Boolean = false,
    val autoNightScheduleEnabled: Boolean = true,
    val ownerVoiceGateEnabled: Boolean = true,
    val preferredLanguageTag: String = "hi-IN",
    val offlineSpeechPreferred: Boolean = true,
    val speakOnDeviceUnlockEnabled: Boolean = true,
    val scheduledWeatherEnabled: Boolean = true,
    val weatherMorningHour: Int = 8,
    val weatherEveningHour: Int = 18,
    val lastMorningWeatherDayKey: String = "",
    val lastEveningWeatherDayKey: String = ""
) {
    fun effectiveAiName(): String = aiName.trim().ifEmpty { "My AI" }

    fun isEffectiveNightMode(): Boolean {
        if (nightModeEnabled) return true
        if (!autoNightScheduleEnabled) return false
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return hour >= 22 || hour < 6
    }
}

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val AI_NAME = stringPreferencesKey("ai_name")
        val WAKE_WORD = stringPreferencesKey("wake_word")
        val LISTENING_MODE = stringPreferencesKey("listening_mode")
        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")
        val VOICE_AUTO_REPLY = booleanPreferencesKey("voice_auto_reply")
        val BACKGROUND_SERVICE = booleanPreferencesKey("background_service")
        val CALL_ANNOUNCEMENT = booleanPreferencesKey("call_announcement")
        val NOTIFICATION_ANNOUNCEMENT = booleanPreferencesKey("notification_announcement")
        val AI_CALL_AUTO_ANSWER = booleanPreferencesKey("ai_call_auto_answer")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val NIGHT_MODE = booleanPreferencesKey("night_mode")
        val AUTO_NIGHT_SCHEDULE = booleanPreferencesKey("auto_night_schedule")
        val OWNER_VOICE_GATE = booleanPreferencesKey("owner_voice_gate")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val OFFLINE_SPEECH_PREFERRED = booleanPreferencesKey("offline_speech_preferred")
        val SPEAK_ON_DEVICE_UNLOCK = booleanPreferencesKey("speak_on_device_unlock")
        val SCHEDULED_WEATHER_ENABLED = booleanPreferencesKey("scheduled_weather_enabled")
        val WEATHER_MORNING_HOUR = intPreferencesKey("weather_morning_hour")
        val WEATHER_EVENING_HOUR = intPreferencesKey("weather_evening_hour")
        val LAST_MORNING_WEATHER_DAY = stringPreferencesKey("last_morning_weather_day")
        val LAST_EVENING_WEATHER_DAY = stringPreferencesKey("last_evening_weather_day")
    }

    val preferencesFlow: Flow<AssistantPreferences> = context.dataStore.data.map { prefs ->
        val modeName = prefs[Keys.LISTENING_MODE] ?: ListeningMode.AUTO_WAKE.name
        val mode = runCatching { ListeningMode.valueOf(modeName) }.getOrDefault(ListeningMode.AUTO_WAKE)
        AssistantPreferences(
            aiName = prefs[Keys.AI_NAME] ?: "",
            wakeWord = prefs[Keys.WAKE_WORD] ?: "Hello Jaan",
            listeningMode = mode,
            ttsSpeed = prefs[Keys.TTS_SPEED] ?: 1.0f,
            ttsPitch = prefs[Keys.TTS_PITCH] ?: 1.08f,
            voiceAutoReplyEnabled = prefs[Keys.VOICE_AUTO_REPLY] ?: true,
            backgroundServiceEnabled = prefs[Keys.BACKGROUND_SERVICE] ?: true,
            callAnnouncementEnabled = prefs[Keys.CALL_ANNOUNCEMENT] ?: true,
            notificationAnnouncementEnabled = prefs[Keys.NOTIFICATION_ANNOUNCEMENT] ?: true,
            aiCallAutoAnswerEnabled = prefs[Keys.AI_CALL_AUTO_ANSWER] ?: false,
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            nightModeEnabled = prefs[Keys.NIGHT_MODE] ?: false,
            autoNightScheduleEnabled = prefs[Keys.AUTO_NIGHT_SCHEDULE] ?: true,
            ownerVoiceGateEnabled = prefs[Keys.OWNER_VOICE_GATE] ?: true,
            preferredLanguageTag = prefs[Keys.PREFERRED_LANGUAGE] ?: "hi-IN",
            offlineSpeechPreferred = prefs[Keys.OFFLINE_SPEECH_PREFERRED] ?: true,
            speakOnDeviceUnlockEnabled = prefs[Keys.SPEAK_ON_DEVICE_UNLOCK] ?: true,
            scheduledWeatherEnabled = prefs[Keys.SCHEDULED_WEATHER_ENABLED] ?: true,
            weatherMorningHour = (prefs[Keys.WEATHER_MORNING_HOUR] ?: 8).coerceIn(5, 11),
            weatherEveningHour = (prefs[Keys.WEATHER_EVENING_HOUR] ?: 18).coerceIn(16, 22),
            lastMorningWeatherDayKey = prefs[Keys.LAST_MORNING_WEATHER_DAY] ?: "",
            lastEveningWeatherDayKey = prefs[Keys.LAST_EVENING_WEATHER_DAY] ?: ""
        )
    }

    suspend fun updateAiName(name: String) {
        val cleaned = name.trim().take(28)
        context.dataStore.edit { it[Keys.AI_NAME] = cleaned }
    }

    suspend fun updateWakeWord(wakeWord: String) {
        val cleaned = wakeWord.trim().ifEmpty { "Hello Jaan" }
        context.dataStore.edit { it[Keys.WAKE_WORD] = cleaned }
    }

    suspend fun updateListeningMode(mode: ListeningMode) {
        context.dataStore.edit { it[Keys.LISTENING_MODE] = mode.name }
    }

    suspend fun updateTtsSettings(speed: Float, pitch: Float) {
        context.dataStore.edit {
            it[Keys.TTS_SPEED] = speed.coerceIn(0.6f, 1.6f)
            it[Keys.TTS_PITCH] = pitch.coerceIn(0.7f, 1.5f)
        }
    }

    suspend fun updateVoiceAutoReply(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VOICE_AUTO_REPLY] = enabled }
    }

    suspend fun updateBackgroundService(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BACKGROUND_SERVICE] = enabled }
    }

    suspend fun updateCallAnnouncement(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CALL_ANNOUNCEMENT] = enabled }
    }

    suspend fun updateNotificationAnnouncement(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATION_ANNOUNCEMENT] = enabled }
    }

    suspend fun updateAiCallAutoAnswer(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AI_CALL_AUTO_ANSWER] = enabled }
    }

    suspend fun updateDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun updateNightMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NIGHT_MODE] = enabled }
    }

    suspend fun updateAutoNightSchedule(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_NIGHT_SCHEDULE] = enabled }
    }

    suspend fun updateOwnerVoiceGate(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OWNER_VOICE_GATE] = enabled }
    }

    suspend fun updatePreferredLanguage(tag: String) {
        context.dataStore.edit { it[Keys.PREFERRED_LANGUAGE] = tag }
    }

    suspend fun updateOfflineSpeechPreferred(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OFFLINE_SPEECH_PREFERRED] = enabled }
    }

    suspend fun updateSpeakOnDeviceUnlock(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SPEAK_ON_DEVICE_UNLOCK] = enabled }
    }

    suspend fun updateScheduledWeatherEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SCHEDULED_WEATHER_ENABLED] = enabled }
    }

    suspend fun updateWeatherMorningHour(hour: Int) {
        context.dataStore.edit { it[Keys.WEATHER_MORNING_HOUR] = hour.coerceIn(5, 11) }
    }

    suspend fun updateWeatherEveningHour(hour: Int) {
        context.dataStore.edit { it[Keys.WEATHER_EVENING_HOUR] = hour.coerceIn(16, 22) }
    }

    suspend fun markWeatherBriefingSpoken(isMorning: Boolean, dayKey: String) {
        context.dataStore.edit {
            if (isMorning) {
                it[Keys.LAST_MORNING_WEATHER_DAY] = dayKey
            } else {
                it[Keys.LAST_EVENING_WEATHER_DAY] = dayKey
            }
        }
    }
}
