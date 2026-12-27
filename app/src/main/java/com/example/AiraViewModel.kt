package com.example

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.CompanionMood
import com.example.ai.DeviceHardwareProfile
import com.example.comms.AiCallBridge
import com.example.comms.AiCallSessionState
import com.example.comms.MessagingAppTarget
import com.example.comms.NotificationVault
import com.example.comms.PendingMessageDraft
import com.example.comms.PermissionStatusItem
import com.example.comms.SafeNotificationSummary
import com.example.control.PendingConfirmation
import com.example.data.local.AssistantPreferences
import com.example.data.local.AuthorizedConversationEntity
import com.example.data.local.AutomationRuleEntity
import com.example.data.local.CallAutoRuleEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ListeningMode
import com.example.data.local.MemoryEntry
import com.example.data.local.SecurityReportEntity
import com.example.data.local.VoiceProfileEntity
import com.example.data.local.WeatherCacheEntity
import com.example.media.LocalSong
import com.example.media.MusicMood
import com.example.media.MusicPlaybackState
import com.example.security.DeviceSecurityReport
import com.example.voice.AssistantEventBus
import com.example.voice.AssistantSystemEvent
import com.example.voice.BackgroundAssistantService
import com.example.voice.BackgroundServiceStatus
import com.example.voice.SpeechRecognitionState
import com.example.voice.VoiceMatchResult
import com.example.weather.WeatherResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ViewEffect {
    data class LaunchSettingsIntent(val intent: Intent) : ViewEffect
    data object RequestScreenshotConsent : ViewEffect
    data class ShowBanner(val message: String) : ViewEffect
}

class AiraViewModel(
    private val app: AiraApplication,
    private val container: AppContainer
) : ViewModel() {

    val preferences: StateFlow<AssistantPreferences> = container.settingsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AssistantPreferences())

    val chatMessages: StateFlow<List<ChatMessageEntity>> = container.conversationEngine.chatMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryEntry>> = container.memoryManager.allMemories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val automationRules: StateFlow<List<AutomationRuleEntity>> = container.memoryManager.allAutomationRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val callAutoRules: StateFlow<List<CallAutoRuleEntity>> = container.database.callAutoRuleDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val analyzedConversations: StateFlow<List<AuthorizedConversationEntity>> =
        container.messageAnalysisEngine.analyzedConversations
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val voiceProfile: StateFlow<VoiceProfileEntity?> = container.ownerVoiceManager.enrolledProfile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val weatherCache: StateFlow<WeatherCacheEntity?> = container.weatherRepository.cachedWeather
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val securityHistory: StateFlow<List<SecurityReportEntity>> = container.securityEngine.recentReports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val speechState: StateFlow<SpeechRecognitionState> = container.speechEngine.state
    val isTtsSpeaking: StateFlow<Boolean> = container.ttsEngine.isSpeaking
    val ttsVoiceLabel: StateFlow<String> = container.ttsEngine.voiceStatusLabel
    val musicLibrary: StateFlow<List<LocalSong>> = container.musicPlayerEngine.library
    val musicPlayback: StateFlow<MusicPlaybackState> = container.musicPlayerEngine.playbackState
    val backgroundStatus: StateFlow<BackgroundServiceStatus> = AssistantEventBus.serviceStatus
    val aiCallSession: StateFlow<AiCallSessionState> = AiCallBridge.session
    val latestNotification: StateFlow<SafeNotificationSummary?> = NotificationVault.latestNotification

    private val _currentMood = MutableStateFlow(CompanionMood.WARM)
    val currentMood: StateFlow<CompanionMood> = _currentMood.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _securityReport = MutableStateFlow<DeviceSecurityReport?>(null)
    val securityReport: StateFlow<DeviceSecurityReport?> = _securityReport.asStateFlow()

    private val _hardwareProfile = MutableStateFlow<DeviceHardwareProfile?>(null)
    val hardwareProfile: StateFlow<DeviceHardwareProfile?> = _hardwareProfile.asStateFlow()

    private val _permissionStatuses = MutableStateFlow<List<PermissionStatusItem>>(emptyList())
    val permissionStatuses: StateFlow<List<PermissionStatusItem>> = _permissionStatuses.asStateFlow()

    private val _weatherStatusText = MutableStateFlow("Tap refresh for local weather")
    val weatherStatusText: StateFlow<String> = _weatherStatusText.asStateFlow()

    private val _voiceMatchResult = MutableStateFlow<VoiceMatchResult?>(null)
    val voiceMatchResult: StateFlow<VoiceMatchResult?> = _voiceMatchResult.asStateFlow()

    private val _lastExecutedSteps = MutableStateFlow<List<String>>(emptyList())
    val lastExecutedSteps: StateFlow<List<String>> = _lastExecutedSteps.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _selectedMusicMood = MutableStateFlow(MusicMood.ALL)
    val selectedMusicMood: StateFlow<MusicMood> = _selectedMusicMood.asStateFlow()

    private val _pendingDraftPreview = MutableStateFlow<PendingMessageDraft?>(null)
    val pendingDraftPreview: StateFlow<PendingMessageDraft?> = _pendingDraftPreview.asStateFlow()

    private val _effects = MutableSharedFlow<ViewEffect>(extraBufferCapacity = 16)
    val effects: SharedFlow<ViewEffect> = _effects.asSharedFlow()

    private val _recognizedOwnerName = MutableStateFlow<String?>(null)
    val recognizedOwnerName: StateFlow<String?> = _recognizedOwnerName.asStateFlow()

    init {
        _hardwareProfile.value = container.offlineLLMEngine.inspectHardware()
        refreshPermissionsAndLibraries()

        viewModelScope.launch {
            preferences.collect { prefs ->
                val nightActive = prefs.isEffectiveNightMode()
                container.ttsEngine.updateSettings(
                    rate = prefs.ttsSpeed,
                    pitch = prefs.ttsPitch,
                    languageTag = prefs.preferredLanguageTag,
                    nightMode = nightActive
                )
                if (nightActive && _currentMood.value == CompanionMood.WARM) {
                    _currentMood.value = CompanionMood.NIGHT
                }
            }
        }

        viewModelScope.launch {
            AssistantEventBus.events.collect { event ->
                when (event) {
                    is AssistantSystemEvent.WakeWordDetected -> {
                        if (event.ownerRecognizedName != null) {
                            _recognizedOwnerName.value = event.ownerRecognizedName
                            val mediaStatus = container.mediaAwareness.inspectPlaybackState(musicPlayback.value.isPlaying)
                            if (!mediaStatus.isLikelyVideoOrMediaActive) {
                                container.ttsEngine.speak(
                                    "Haan ${event.ownerRecognizedName}, main active hoon! Bolo?",
                                    forceSpeak = true
                                )
                            }
                        }
                        if (preferences.value.listeningMode == ListeningMode.AUTO_WAKE) {
                            startVoiceCommandCapture()
                        }
                    }
                    is AssistantSystemEvent.TriggerListenFromService -> {
                        startVoiceCommandCapture()
                    }
                    is AssistantSystemEvent.IncomingCallEvent -> {
                        container.ttsEngine.setCallSleepMode(true)
                        if (preferences.value.callAnnouncementEnabled && event.callerLabel != "Active Call") {
                            container.ttsEngine.speak(
                                "${event.callerLabel} ka call aa raha hai.",
                                forceSpeak = true
                            )
                        }
                    }
                    is AssistantSystemEvent.CallEndedEvent -> {
                        container.ttsEngine.setCallSleepMode(false)
                    }
                    is AssistantSystemEvent.NotificationArrived -> {
                        if (preferences.value.notificationAnnouncementEnabled) {
                            val mediaStatus = container.mediaAwareness.inspectPlaybackState(
                                musicPlayback.value.isPlaying
                            )
                            container.ttsEngine.speak(
                                "${event.appName} par naya message aaya hai.",
                                isExternalMediaActive = mediaStatus.isLikelyVideoOrMediaActive
                            )
                        }
                    }
                    is AssistantSystemEvent.SharedTextImported -> {
                        analyzeAuthorizedChat("Shared Contact", "Imported Chat", event.text)
                    }
                    is AssistantSystemEvent.DeviceUnlockedEvent -> {
                        _currentMood.value = when {
                            event.isUrgent -> CompanionMood.GUARDIAN
                            preferences.value.isEffectiveNightMode() -> CompanionMood.NIGHT
                            else -> CompanionMood.WARM
                        }
                    }
                }
            }
        }

        viewModelScope.launch {
            if (container.conversationEngine.chatMessages.stateIn(viewModelScope).value.isEmpty()) {
                val customName = preferences.value.aiName.trim()
                val greetingText = if (customName.isNotEmpty()) {
                    "Namaste! Main $customName hoon — tumhari 100% offline AI companion aur Guardian assistant. Bolo, aaj kya madad karun?"
                } else {
                    "Namaste! Main Guardian app ki 100% offline AI companion hoon. Mera naam abhi blank hai — upar 'Name Your AI' par tap karke ya bolkar mera naam khud rakho!"
                }
                val greeting = com.example.ai.AiReply(
                    text = greetingText,
                    mood = CompanionMood.WARM,
                    brainTier = com.example.ai.BrainTier.ON_DEVICE_OFFLINE
                )
                container.conversationEngine.appendAiraReply(greeting)
            }
        }
    }

    fun refreshPermissionsAndLibraries() {
        val statuses = container.permissionManager.getAllPermissionStatuses()
        _permissionStatuses.value = statuses
        container.callStateMonitor.registerIfPermitted()
        val micGranted = statuses.firstOrNull { it.id == "mic" }?.isGranted == true
        val prefs = preferences.value
        if (micGranted && prefs.backgroundServiceEnabled && prefs.listeningMode == ListeningMode.AUTO_WAKE && !backgroundStatus.value.isRunning) {
            runCatching { BackgroundAssistantService.start(app) }
        }
        viewModelScope.launch {
            container.musicPlayerEngine.refreshLibrary()
        }
    }

    fun startVoiceCommandCapture() {
        container.ttsEngine.stopSpeaking()
        container.speechEngine.startListening(
            languageTag = preferences.value.preferredLanguageTag,
            preferOffline = preferences.value.offlineSpeechPreferred,
            onResult = { heard ->
                val wake = preferences.value.wakeWord.trim().lowercase()
                val cleaned = if (wake.isNotEmpty() && heard.lowercase().startsWith(wake)) {
                    heard.substring(wake.length).trim().ifEmpty { "Hello" }
                } else {
                    heard
                }
                submitUserInput(cleaned, fromVoice = true)
            },
            onFailure = { err ->
                _effects.tryEmit(ViewEffect.ShowBanner(err))
            }
        )
    }

    fun stopVoiceCapture() {
        container.speechEngine.stopListening()
    }

    fun stopSpeaking() {
        container.ttsEngine.stopSpeaking()
    }

    fun submitUserInput(rawText: String, fromVoice: Boolean = false) {
        val text = rawText.trim()
        if (text.isEmpty()) return

        viewModelScope.launch {
            _isBusy.value = true
            try {
                container.conversationEngine.appendUserMessage(text)
                val isNight = preferences.value.isEffectiveNightMode()
                val report = container.voiceCommandRouter.processInput(
                    rawInput = text,
                    pending = _pendingConfirmation.value,
                    isNightMode = isNight,
                    aiName = preferences.value.aiName,
                    onToggleNightMode = { enable -> toggleNightMode(enable) },
                    onUpdateAiName = { chosenName -> updateAiName(chosenName) },
                    onUpdateWeatherSchedule = { enabled, morningH, eveningH ->
                        enabled?.let { toggleScheduledWeather(it) }
                        morningH?.let { updateWeatherMorningHour(it) }
                        eveningH?.let { updateWeatherEveningHour(it) }
                    }
                )

                _currentMood.value = report.mood
                _pendingConfirmation.value = report.pendingConfirmation
                _lastExecutedSteps.value = report.executedSteps
                if (report.latestSecurityReport != null) {
                    _securityReport.value = report.latestSecurityReport
                }
                if (report.pendingConfirmation is PendingConfirmation.MessageConfirmation) {
                    _pendingDraftPreview.value = report.pendingConfirmation.draft
                }

                val lastMsg = chatMessages.value.lastOrNull()
                if (lastMsg?.role != "aira" || lastMsg.text != report.spokenReply) {
                    container.conversationEngine.appendAiraReply(
                        com.example.ai.AiReply(
                            text = report.spokenReply,
                            mood = report.mood,
                            brainTier = com.example.ai.BrainTier.ON_DEVICE_OFFLINE,
                            isPlaceholderCloudNotice = false
                        )
                    )
                }

                if (preferences.value.voiceAutoReplyEnabled || fromVoice || report.isCriticalSecurityAlert) {
                    val mediaStatus = container.mediaAwareness.inspectPlaybackState(musicPlayback.value.isPlaying)
                    container.ttsEngine.speak(
                        rawText = report.spokenReply,
                        mood = report.mood,
                        isCriticalSecurityAlert = report.isCriticalSecurityAlert,
                        isExternalMediaActive = mediaStatus.isLikelyVideoOrMediaActive,
                        forceSpeak = fromVoice
                    )
                }

                report.specialSettingsIntent?.let { _effects.tryEmit(ViewEffect.LaunchSettingsIntent(it)) }
                if (report.triggerScreenshotConsent) {
                    _effects.tryEmit(ViewEffect.RequestScreenshotConsent)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun confirmPendingAction() {
        val current = _pendingConfirmation.value ?: return
        when (current) {
            is PendingConfirmation.CallConfirmation -> {
                val (_, msg) = container.callingEngine.placeCall(current.phoneNumber)
                _pendingConfirmation.value = null
                appendSystemNote(msg)
            }
            is PendingConfirmation.MessageConfirmation -> {
                val (_, msg) = container.messagingEngine.dispatchConfirmedDraft(current.draft)
                _pendingConfirmation.value = null
                _pendingDraftPreview.value = null
                appendSystemNote(msg)
            }
            is PendingConfirmation.CallDisambiguation -> {
                current.options.firstOrNull()?.let { (name, num) ->
                    selectDisambiguatedCall(name, num)
                }
            }
            is PendingConfirmation.SongDisambiguation -> {
                current.songs.firstOrNull()?.let { selectDisambiguatedSong(it) }
            }
        }
    }

    fun selectDisambiguatedCall(name: String, number: String) {
        _pendingConfirmation.value = PendingConfirmation.CallConfirmation(name, number)
        appendSystemNote("$name ($number) selected. Tap Confirm to call.")
    }

    fun selectDisambiguatedSong(song: LocalSong) {
        _pendingConfirmation.value = null
        container.musicPlayerEngine.playSong(song)
        appendSystemNote("Playing saved track: ${song.title}")
    }

    fun cancelPendingAction() {
        _pendingConfirmation.value = null
        _pendingDraftPreview.value = null
        appendSystemNote("Action cancelled.")
    }

    fun runSecurityScan(speakAlert: Boolean = false) {
        viewModelScope.launch {
            _isBusy.value = true
            val report = container.securityEngine.runFullDeviceAudit()
            _securityReport.value = report
            _isBusy.value = false
            if (speakAlert || report.overallRiskScore >= 65) {
                val msg = "Security scan complete. Risk score ${report.overallRiskScore}/100 (${report.riskLevel})."
                container.ttsEngine.speak(
                    rawText = msg,
                    mood = CompanionMood.GUARDIAN,
                    isCriticalSecurityAlert = report.overallRiskScore >= 65,
                    forceSpeak = speakAlert
                )
            }
        }
    }

    fun openAppPermissions(packageName: String) {
        container.securityEngine.openAppPermissionReview(packageName)
    }

    fun openSecuritySettings() {
        container.securityEngine.openDeviceSecuritySettings()
    }

    fun refreshWeather() {
        viewModelScope.launch {
            when (val res = container.weatherRepository.fetchWeather()) {
                is WeatherResult.Live -> {
                    val w = res.weather
                    _weatherStatusText.value = "${w.locationLabel}: ${"%.0f".format(w.temperatureC)}°C • ${w.conditionText} • Rain ${w.rainProbabilityPercent}%"
                }
                is WeatherResult.OfflineCached -> {
                    val w = res.weather
                    _weatherStatusText.value = "Offline Cache (${res.formattedTime}): ${w.locationLabel} ${"%.0f".format(w.temperatureC)}°C"
                }
                is WeatherResult.Unavailable -> {
                    _weatherStatusText.value = res.reason
                }
            }
        }
    }

    fun selectMusicMood(mood: MusicMood) {
        _selectedMusicMood.value = mood
    }

    fun playLocalSong(song: LocalSong, queue: List<LocalSong>) {
        container.musicPlayerEngine.playSong(song, queue)
    }

    fun toggleMusicPlayPause() = container.musicPlayerEngine.togglePlayPause()
    fun nextMusicTrack() = container.musicPlayerEngine.next()
    fun prevMusicTrack() = container.musicPlayerEngine.previous()
    fun stopMusic() = container.musicPlayerEngine.stop()

    fun toggleFavoriteSong(song: LocalSong) {
        viewModelScope.launch { container.musicPlayerEngine.toggleFavorite(song) }
    }

    fun updateAiName(name: String) {
        viewModelScope.launch { container.settingsStore.updateAiName(name) }
    }

    fun updateWakeWord(word: String) {
        viewModelScope.launch { container.settingsStore.updateWakeWord(word) }
    }

    fun updateListeningMode(mode: ListeningMode) {
        viewModelScope.launch {
            container.settingsStore.updateListeningMode(mode)
            if (mode == ListeningMode.AUTO_WAKE && !backgroundStatus.value.isRunning) {
                startBackgroundService()
            }
        }
    }

    fun updateTtsSettings(speed: Float, pitch: Float, languageTag: String) {
        viewModelScope.launch {
            container.settingsStore.updateTtsSettings(speed, pitch)
            container.settingsStore.updatePreferredLanguage(languageTag)
        }
    }

    fun toggleVoiceAutoReply(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.updateVoiceAutoReply(enabled) }
    }

    fun toggleCallAnnouncement(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.updateCallAnnouncement(enabled) }
    }

    fun toggleNotificationAnnouncement(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.updateNotificationAnnouncement(enabled) }
    }

    fun toggleAiCallAutoAnswer(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.updateAiCallAutoAnswer(enabled) }
    }

    fun toggleDarkTheme(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.updateDarkTheme(enabled) }
    }

    fun toggleNightMode(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsStore.updateNightMode(enabled)
            _currentMood.value = if (enabled) CompanionMood.NIGHT else CompanionMood.WARM
        }
    }

    fun toggleAutoNightSchedule(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.updateAutoNightSchedule(enabled) }
    }

    fun toggleOfflineSpeechPreferred(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.updateOfflineSpeechPreferred(enabled) }
    }

    fun toggleSpeakOnDeviceUnlock(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.updateSpeakOnDeviceUnlock(enabled) }
    }

    fun toggleScheduledWeather(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.updateScheduledWeatherEnabled(enabled) }
    }

    fun updateWeatherMorningHour(hour: Int) {
        viewModelScope.launch { container.settingsStore.updateWeatherMorningHour(hour) }
    }

    fun updateWeatherEveningHour(hour: Int) {
        viewModelScope.launch { container.settingsStore.updateWeatherEveningHour(hour) }
    }

    fun speakTimedWeatherNow() {
        viewModelScope.launch {
            val cal = java.util.Calendar.getInstance()
            val slot = when (cal.get(java.util.Calendar.HOUR_OF_DAY)) {
                in 5..11 -> "Morning"
                in 12..16 -> "Afternoon"
                else -> "Evening"
            }
            val msg = container.weatherRepository.buildTimedSpokenBriefing(
                slotLabel = slot,
                allowUnavailableMessage = true
            ) ?: return@launch
            val mood = if (preferences.value.isEffectiveNightMode()) CompanionMood.NIGHT else CompanionMood.WARM
            container.ttsEngine.speak(
                rawText = msg,
                mood = mood,
                forceSpeak = true
            )
        }
    }

    fun recognizeOwnerAndActivate() {
        val profile = voiceProfile.value
        val ownerLabel = profile?.ownerName ?: "Boss"
        if (container.ownerVoiceManager.isDeviceCredentialSecure()) {
            container.ownerVoiceManager.requestBiometricOrPin(
                title = "Guardian Owner Recognition",
                subtitle = "Verify Face / Fingerprint / PIN to activate Guardian 24/7",
                onSuccess = {
                    activateForRecognizedOwner(ownerLabel)
                },
                onFailure = { msg ->
                    _effects.tryEmit(ViewEffect.ShowBanner(msg))
                }
            )
        } else {
            // Fallback to voice profile match if lock screen isn't set
            viewModelScope.launch {
                val res = container.ownerVoiceManager.verifyLiveVoiceSample()
                _voiceMatchResult.value = res
                if (res.isMatch) {
                    activateForRecognizedOwner(ownerLabel)
                } else {
                    _effects.tryEmit(ViewEffect.ShowBanner(res.detail))
                }
            }
        }
    }

    private fun activateForRecognizedOwner(ownerName: String) {
        _recognizedOwnerName.value = ownerName
        viewModelScope.launch {
            container.settingsStore.updateListeningMode(ListeningMode.AUTO_WAKE)
            container.settingsStore.updateBackgroundService(true)
        }
        val micGranted = permissionStatuses.value.firstOrNull { it.id == "mic" }?.isGranted == true
        if (micGranted) {
            runCatching { BackgroundAssistantService.start(app) }
        }
        val welcome = "Welcome back $ownerName! Tumhe pehchan liya — ab main 24/7 active hoon. Bolo kya madad karun?"
        appendSystemNote(welcome)
        if (micGranted) {
            startVoiceCommandCapture()
        }
    }

    fun startBackgroundService() {
        viewModelScope.launch { container.settingsStore.updateBackgroundService(true) }
        BackgroundAssistantService.start(app)
    }

    fun stopBackgroundService() {
        viewModelScope.launch { container.settingsStore.updateBackgroundService(false) }
        BackgroundAssistantService.stop(app)
    }

    fun addMemory(category: String, title: String, content: String) {
        viewModelScope.launch { container.memoryManager.rememberFact(category, title, content) }
    }

    fun updateMemory(entry: MemoryEntry) {
        viewModelScope.launch { container.memoryManager.updateMemory(entry) }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { container.memoryManager.deleteMemory(id) }
    }

    fun addAutomationRule(trigger: String, action: String) {
        viewModelScope.launch { container.memoryManager.addAutomationRule(trigger, action, true) }
    }

    fun toggleAutomationRule(rule: AutomationRuleEntity) {
        viewModelScope.launch { container.memoryManager.toggleAutomationRule(rule) }
    }

    fun deleteAutomationRule(id: Long) {
        viewModelScope.launch { container.memoryManager.deleteAutomationRule(id) }
    }

    fun addCallAutoRule(callerQuery: String, instruction: String) {
        viewModelScope.launch {
            container.database.callAutoRuleDao().insert(
                CallAutoRuleEntity(callerQuery = callerQuery.trim(), instruction = instruction.trim())
            )
        }
    }

    fun deleteCallAutoRule(id: Long) {
        viewModelScope.launch { container.database.callAutoRuleDao().deleteById(id) }
    }

    fun analyzeAuthorizedChat(contactName: String, appName: String, rawText: String) {
        viewModelScope.launch {
            container.messageAnalysisEngine.analyzeAndSaveAuthorizedChat(contactName, appName, rawText)
            _effects.tryEmit(ViewEffect.ShowBanner("Authorized chat analyzed & saved locally."))
        }
    }

    fun deleteAnalyzedChat(id: Long) {
        viewModelScope.launch { container.messageAnalysisEngine.deleteAnalyzedChat(id) }
    }

    fun draftMessageForContact(
        contactQuery: String,
        targetApp: MessagingAppTarget,
        tone: String,
        instruction: String
    ) {
        viewModelScope.launch {
            val draft = container.messagingEngine.prepareDraft(contactQuery, targetApp, tone, instruction)
            _pendingDraftPreview.value = draft
            _pendingConfirmation.value = PendingConfirmation.MessageConfirmation(draft)
            container.ttsEngine.speak("${draft.contactName} ke liye message taiyar hai: ${draft.messageBody}. Bhej doon?", forceSpeak = true)
        }
    }

    fun sendDraftNow(draft: PendingMessageDraft) {
        val (_, msg) = container.messagingEngine.dispatchConfirmedDraft(draft)
        _pendingDraftPreview.value = null
        _pendingConfirmation.value = null
        _effects.tryEmit(ViewEffect.ShowBanner(msg))
    }

    fun enrollOwnerVoice(ownerName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = container.ownerVoiceManager.enrollOwnerVoice(ownerName)
            _isBusy.value = false
            res.onSuccess {
                _effects.tryEmit(ViewEffect.ShowBanner("Owner voice profile enrolled (${it.ownerName})."))
            }.onFailure {
                _effects.tryEmit(ViewEffect.ShowBanner(it.localizedMessage ?: "Enrollment failed."))
            }
        }
    }

    fun testOwnerVoiceMatch() {
        viewModelScope.launch {
            _isBusy.value = true
            _voiceMatchResult.value = container.ownerVoiceManager.verifyLiveVoiceSample()
            _isBusy.value = false
        }
    }

    fun deleteOwnerVoiceProfile() {
        viewModelScope.launch {
            container.ownerVoiceManager.deleteVoiceProfile()
            _voiceMatchResult.value = null
        }
    }

    fun authenticateWithBiometric(onSuccess: () -> Unit) {
        container.ownerVoiceManager.requestBiometricOrPin(
            title = "Guardian Owner Verification",
            subtitle = "Confirm device PIN or Biometric for sensitive action",
            onSuccess = onSuccess,
            onFailure = { msg -> _effects.tryEmit(ViewEffect.ShowBanner(msg)) }
        )
    }

    fun openSpecialPermission(id: String) {
        container.permissionManager.createSpecialSettingsIntent(id)?.let {
            _effects.tryEmit(ViewEffect.LaunchSettingsIntent(it))
        }
    }

    fun getRuntimePermissions(): List<String> = container.permissionManager.getRuntimePermissionsToRequest()

    fun clearChatHistory() {
        viewModelScope.launch { container.conversationEngine.clearConversation() }
    }

    private fun appendSystemNote(text: String) {
        viewModelScope.launch {
            container.conversationEngine.appendAiraReply(
                com.example.ai.AiReply(
                    text = text,
                    mood = CompanionMood.WARM,
                    brainTier = com.example.ai.BrainTier.ON_DEVICE_OFFLINE
                )
            )
            container.ttsEngine.speak(text, forceSpeak = true)
        }
    }

    override fun onCleared() {
        container.callStateMonitor.unregister()
        container.speechEngine.destroy()
        container.ttsEngine.shutdown()
        super.onCleared()
    }

    class Factory(private val application: AiraApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AiraViewModel(application, application.container) as T
        }
    }
}
