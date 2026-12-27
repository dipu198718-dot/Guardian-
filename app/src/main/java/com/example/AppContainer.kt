package com.example

import android.content.Context
import com.example.ai.AiRepository
import com.example.ai.ConversationAIEngine
import com.example.ai.OfflineFirstAiRepository
import com.example.ai.OfflineLLMEngine
import com.example.ai.VoicePersonalityEngine
import com.example.comms.AndroidPermissionManager
import com.example.comms.CallStateMonitor
import com.example.comms.MessageAnalysisEngine
import com.example.comms.SmartCallingEngine
import com.example.comms.SmartMessagingEngine
import com.example.control.DeviceControlEngine
import com.example.control.VoiceCommandRouter
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.local.SmartMemoryManager
import com.example.media.LocalMusicPlayerEngine
import com.example.media.MediaAwarenessManager
import com.example.media.MusicLibraryManager
import com.example.security.CyberSecurityEngine
import com.example.voice.OwnerVoiceProfileManager
import com.example.voice.SpeechRecognitionEngine
import com.example.voice.TextToSpeechEngine
import com.example.weather.WeatherRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy { AppDatabase.getInstance(appContext) }
    val settingsStore: SettingsDataStore by lazy { SettingsDataStore(appContext) }
    val memoryManager: SmartMemoryManager by lazy {
        SmartMemoryManager(database.memoryDao(), database.automationRuleDao())
    }

    val personalityEngine: VoicePersonalityEngine by lazy { VoicePersonalityEngine() }
    val offlineLLMEngine: OfflineLLMEngine by lazy { OfflineLLMEngine(appContext) }
    val aiRepository: AiRepository by lazy {
        OfflineFirstAiRepository(offlineLLMEngine, personalityEngine)
    }
    val conversationEngine: ConversationAIEngine by lazy {
        ConversationAIEngine(aiRepository, database.chatMessageDao(), memoryManager)
    }

    val mediaAwareness: MediaAwarenessManager by lazy { MediaAwarenessManager(appContext) }
    val ttsEngine: TextToSpeechEngine by lazy { TextToSpeechEngine(appContext, personalityEngine) }
    val speechEngine: SpeechRecognitionEngine by lazy { SpeechRecognitionEngine(appContext) }
    val ownerVoiceManager: OwnerVoiceProfileManager by lazy {
        OwnerVoiceProfileManager(appContext, database.voiceProfileDao())
    }

    val musicLibraryManager: MusicLibraryManager by lazy { MusicLibraryManager(appContext) }
    val musicPlayerEngine: LocalMusicPlayerEngine by lazy {
        LocalMusicPlayerEngine(appContext, musicLibraryManager, memoryManager)
    }

    val securityEngine: CyberSecurityEngine by lazy {
        CyberSecurityEngine(appContext, database.securityReportDao())
    }
    val weatherRepository: WeatherRepository by lazy {
        WeatherRepository(appContext, database.weatherCacheDao())
    }

    val permissionManager: AndroidPermissionManager by lazy { AndroidPermissionManager(appContext) }
    val callingEngine: SmartCallingEngine by lazy { SmartCallingEngine(appContext) }
    val callStateMonitor: CallStateMonitor by lazy { CallStateMonitor(appContext, callingEngine) }
    val messageAnalysisEngine: MessageAnalysisEngine by lazy {
        MessageAnalysisEngine(database.authorizedConversationDao())
    }
    val messagingEngine: SmartMessagingEngine by lazy {
        SmartMessagingEngine(appContext, callingEngine, messageAnalysisEngine, aiRepository)
    }
    val deviceControlEngine: DeviceControlEngine by lazy { DeviceControlEngine(appContext) }

    val voiceCommandRouter: VoiceCommandRouter by lazy {
        VoiceCommandRouter(
            deviceControl = deviceControlEngine,
            musicEngine = musicPlayerEngine,
            securityEngine = securityEngine,
            weatherRepository = weatherRepository,
            callingEngine = callingEngine,
            messagingEngine = messagingEngine,
            conversationEngine = conversationEngine
        )
    }
}
