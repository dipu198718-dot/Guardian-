package com.example.voice

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.AiraApplication
import com.example.MainActivity
import com.example.R
import com.example.ai.CompanionMood
import com.example.comms.NotificationVault
import com.example.data.local.AppDatabase
import com.example.data.local.ListeningMode
import com.example.data.local.SettingsDataStore
import com.example.media.MediaAwarenessManager
import com.example.media.MusicPlaybackBus
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

class BackgroundAssistantService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null
    private var isPaused = false
    private var isCallSleeping = false
    private var isVideoOrMediaSleeping = false
    private var currentWakeWord = "Hello Jaan"
    private var currentMode = ListeningMode.AUTO_WAKE
    private var lastUnlockSpokenAt = 0L

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_USER_PRESENT) {
                handleDeviceUnlocked()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        runCatching {
            ContextCompat.registerReceiver(
                this,
                unlockReceiver,
                IntentFilter(Intent.ACTION_USER_PRESENT),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForegroundServiceCleanly()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                isPaused = true
                publishStatus("Paused by user — microphone idle")
                return START_STICKY
            }
            ACTION_RESUME -> {
                isPaused = false
            }
            ACTION_LISTEN_NOW -> {
                AssistantEventBus.emitEvent(AssistantSystemEvent.TriggerListenFromService)
            }
        }

        if (!hasMicPermission()) {
            AssistantEventBus.updateServiceStatus(
                BackgroundServiceStatus(
                    isRunning = false,
                    statusDetail = "Microphone permission missing for 24/7 standby",
                    osRestrictionNote = "Grant Microphone permission to enable 24/7 voice standby."
                )
            )
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification(
            title = "Guardian 24/7 Offline AI",
            body = "Active standby • Sleeps only during calls or video playback"
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            AssistantEventBus.updateServiceStatus(
                BackgroundServiceStatus(
                    isRunning = false,
                    statusDetail = "Android OS blocked background microphone start",
                    osRestrictionNote = e.localizedMessage ?: "Android 14+ requires foreground launch for mic services."
                )
            )
            stopSelf()
            return START_NOT_STICKY
        }

        startMonitoringLoop()
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            val settingsStore = SettingsDataStore(applicationContext)
            val mediaAwareness = MediaAwarenessManager(applicationContext)
            val prefs = settingsStore.preferencesFlow.first()
            currentWakeWord = prefs.wakeWord
            currentMode = prefs.listeningMode

            launch {
                AssistantEventBus.events.collect { evt ->
                    when (evt) {
                        is AssistantSystemEvent.IncomingCallEvent -> {
                            isCallSleeping = true
                            publishStatus("Sleep Mode: Active Phone Call")
                        }
                        is AssistantSystemEvent.CallEndedEvent -> {
                            isCallSleeping = false
                            publishStatus("24/7 Offline Active (\"$currentWakeWord\")")
                        }
                        else -> Unit
                    }
                }
            }

            launch {
                settingsStore.preferencesFlow.collect { updated ->
                    currentWakeWord = updated.wakeWord
                    currentMode = updated.listeningMode
                    publishCurrentComputedStatus()
                }
            }

            // Watch external video/media playback continuously -> auto sleep when video plays, auto resume when stopped
            launch {
                while (isActive) {
                    val mediaStatus = mediaAwareness.inspectPlaybackState(MusicPlaybackBus.state.value.isPlaying)
                    val shouldSleepForMedia = mediaStatus.isLikelyVideoOrMediaActive
                    if (shouldSleepForMedia != isVideoOrMediaSleeping) {
                        isVideoOrMediaSleeping = shouldSleepForMedia
                        publishCurrentComputedStatus()
                    }
                    delay(1200L)
                }
            }

            // Scheduled timed weather voice briefing loop (morning & evening on time)
            launch {
                runScheduledWeatherLoop(settingsStore)
            }

            runEnergyWakeMonitor()
        }
    }

    private suspend fun runScheduledWeatherLoop(settingsStore: SettingsDataStore) {
        while (serviceScope.isActive) {
            runCatching {
                val prefs = settingsStore.preferencesFlow.first()
                if (prefs.scheduledWeatherEnabled &&
                    !isPaused &&
                    !isCallSleeping &&
                    !isVideoOrMediaSleeping &&
                    prefs.listeningMode != ListeningMode.PAUSED
                ) {
                    val cal = Calendar.getInstance()
                    val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                    val dayKey = "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"

                    val morningStart = prefs.weatherMorningHour * 60
                    val eveningStart = prefs.weatherEveningHour * 60

                    val slotToSpeak: Pair<Boolean, String>? = when {
                        dayKey != prefs.lastMorningWeatherDayKey && nowMinutes in morningStart..(morningStart + 20) ->
                            true to "Morning"
                        dayKey != prefs.lastEveningWeatherDayKey && nowMinutes in eveningStart..(eveningStart + 20) ->
                            false to "Evening"
                        else -> null
                    }

                    if (slotToSpeak != null) {
                        val (isMorning, slotLabel) = slotToSpeak
                        val container = (application as? AiraApplication)?.container
                        val reportText = container?.weatherRepository?.buildTimedSpokenBriefing(
                            slotLabel = slotLabel,
                            allowUnavailableMessage = false
                        )
                        if (!reportText.isNullOrBlank()) {
                            settingsStore.markWeatherBriefingSpoken(isMorning, dayKey)
                            val mood = if (prefs.isEffectiveNightMode()) CompanionMood.NIGHT else CompanionMood.WARM
                            container.ttsEngine.speak(
                                rawText = reportText,
                                mood = mood,
                                isExternalMediaActive = isVideoOrMediaSleeping
                            )
                        }
                    }
                }
            }
            delay(25_000L)
        }
    }

    private fun publishCurrentComputedStatus() {
        val detail = when {
            isCallSleeping -> "Sleep Mode: Call in progress (Auto-resumes after call)"
            isVideoOrMediaSleeping -> "Sleep Mode: Video/Media playing (Auto-resumes after media)"
            isPaused || currentMode == ListeningMode.PAUSED -> "Paused — microphone idle"
            currentMode == ListeningMode.AUTO_WAKE -> "24/7 Offline Active • Wake: \"$currentWakeWord\""
            else -> "Standby (Manual tap mode)"
        }
        publishStatus(detail)
    }

    private fun publishStatus(detail: String) {
        AssistantEventBus.updateServiceStatus(
            BackgroundServiceStatus(
                isRunning = true,
                isPausedForCall = isCallSleeping,
                isPausedForVideoOrMedia = isVideoOrMediaSleeping,
                statusDetail = detail,
                osRestrictionNote = checkBatteryRestrictionNote()
            )
        )
        updateNotification("Guardian 24/7 Offline AI", detail)
    }

    @SuppressLint("MissingPermission")
    private suspend fun runEnergyWakeMonitor() {
        val sampleRate = 16000
        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val db = AppDatabase.getInstance(applicationContext)
        val ownerManager = OwnerVoiceProfileManager(applicationContext, db.voiceProfileDao())

        while (serviceScope.isActive) {
            if (isPaused || isCallSleeping || isVideoOrMediaSleeping || currentMode != ListeningMode.AUTO_WAKE || !hasMicPermission()) {
                delay(700L)
                continue
            }

            var recorder: AudioRecord? = null
            try {
                val activeRecorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuffer
                )
                recorder = activeRecorder
                if (activeRecorder.state != AudioRecord.STATE_INITIALIZED) {
                    delay(1200L)
                    continue
                }
                activeRecorder.startRecording()
                val frame = ShortArray(1024)
                val capturedForVoiceId = ArrayList<Short>(8192)
                var consecutiveLoudFrames = 0

                while (serviceScope.isActive && !isPaused && !isCallSleeping && !isVideoOrMediaSleeping && currentMode == ListeningMode.AUTO_WAKE) {
                    val read = activeRecorder.read(frame, 0, frame.size)
                    if (read > 0) {
                        var sum = 0.0
                        for (i in 0 until read) {
                            val s = frame[i].toDouble()
                            sum += s * s
                        }
                        val rms = sqrt(sum / read)
                        if (rms > 1550.0) {
                            consecutiveLoudFrames++
                            for (i in 0 until read) {
                                if (capturedForVoiceId.size < 8192) capturedForVoiceId.add(frame[i])
                            }
                        } else {
                            consecutiveLoudFrames = 0
                            capturedForVoiceId.clear()
                        }

                        if (consecutiveLoudFrames >= 4) {
                            runCatching { activeRecorder.stop() }
                            activeRecorder.release()
                            recorder = null

                            val storedProfile = db.voiceProfileDao().getProfileOnce()
                            val recognizedOwner = if (storedProfile != null && capturedForVoiceId.size >= 1024) {
                                val match = ownerManager.matchRawSamplesAgainstStored(
                                    capturedForVoiceId,
                                    sampleRate,
                                    storedProfile
                                )
                                if (match.isMatch) storedProfile.ownerName else null
                            } else null

                            AssistantEventBus.emitEvent(
                                AssistantSystemEvent.WakeWordDetected(
                                    wakeWord = currentWakeWord,
                                    heardText = if (recognizedOwner != null) {
                                        "Owner voice recognized: $recognizedOwner"
                                    } else {
                                        "Voice activity triggered wake check"
                                    },
                                    ownerRecognizedName = recognizedOwner
                                )
                            )
                            delay(5000L)
                            break
                        }
                    }
                    delay(60L)
                }
            } catch (_: Exception) {
                delay(1500L)
            } finally {
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
            }
        }
    }

    private fun checkBatteryRestrictionNote(): String? {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val ignoring = pm.isIgnoringBatteryOptimizations(packageName)
        return if (!ignoring) {
            "Battery optimization is enabled by Android/OEM; allow Unrestricted Battery for best 24/7 standby."
        } else {
            null
        }
    }

    private fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun stopForegroundServiceCleanly() {
        monitorJob?.cancel()
        AssistantEventBus.updateServiceStatus(
            BackgroundServiceStatus(
                isRunning = false,
                statusDetail = "Background assistant stopped by user"
            )
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun handleDeviceUnlocked() {
        val now = System.currentTimeMillis()
        if (now - lastUnlockSpokenAt < 6000L) return

        serviceScope.launch {
            val prefs = SettingsDataStore(applicationContext).preferencesFlow.first()
            if (isPaused ||
                isCallSleeping ||
                isVideoOrMediaSleeping ||
                prefs.listeningMode == ListeningMode.PAUSED ||
                !prefs.speakOnDeviceUnlockEnabled
            ) {
                return@launch
            }

            lastUnlockSpokenAt = now
            val db = AppDatabase.getInstance(applicationContext)
            val ownerName = db.voiceProfileDao().getProfileOnce()?.ownerName?.takeIf { it.isNotBlank() }
            val aiLabel = prefs.aiName.trim()

            // Gather urgent/important device alerts locally (never reading notification text body aloud)
            val urgentNotes = mutableListOf<String>()
            val latestNotif = NotificationVault.latestNotification.value
            if (latestNotif != null && (now - latestNotif.timestamp) <= 30 * 60 * 1000L) {
                urgentNotes.add("${latestNotif.appName} par zaroori message aaya hai — 'Message padho' bolkar sun sakte ho")
            }

            val batteryStatus = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val plugged = batteryStatus?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
            val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
            if (batteryPct <= 20 && plugged == 0) {
                urgentNotes.add("Battery sirf $batteryPct% bachi hai, charger lagana zaroori hai")
            }

            val latestSecurity = db.securityReportDao().getLatestOnce()
            val isSecurityAlert = latestSecurity != null && latestSecurity.riskScore >= 65
            if (isSecurityAlert) {
                urgentNotes.add("Security risk score ${latestSecurity!!.riskScore}/100 hai — Security screen check zaroori hai")
            }

            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val timeGreeting = when (hour) {
                in 5..11 -> "Good morning"
                in 12..16 -> "Good afternoon"
                in 17..21 -> "Good evening"
                else -> "Hey"
            }
            val who = ownerName?.let { " $it" }.orEmpty()
            val selfIntro = if (aiLabel.isNotEmpty()) "Main $aiLabel hoon, " else ""
            val isNight = prefs.isEffectiveNightMode()

            val isUrgent = urgentNotes.isNotEmpty()
            val speech = if (isUrgent) {
                "$timeGreeting$who! ${selfIntro}phone unlock hote hi ek zaroori baat batani thi: ${urgentNotes.joinToString(". ")}. Bolo, kya karna hai?"
            } else if (isNight) {
                "$timeGreeting$who... ${selfIntro}raat ko sab shaant aur safe hai. Aaram se bolo, main sun rahi hoon."
            } else {
                "$timeGreeting$who! ${selfIntro}main yahin hoon — sab safe aur normal hai. Bolo, abhi kya karein?"
            }

            val mood = when {
                isSecurityAlert -> CompanionMood.GUARDIAN
                isNight -> CompanionMood.NIGHT
                isUrgent -> CompanionMood.WISE_ADVISOR
                else -> CompanionMood.WARM
            }

            AssistantEventBus.emitEvent(
                AssistantSystemEvent.DeviceUnlockedEvent(
                    summarySpeech = speech,
                    isUrgent = isUrgent
                )
            )

            val container = (application as? AiraApplication)?.container
            val tts = container?.ttsEngine
            if (tts != null) {
                val spoke = tts.speak(
                    rawText = speech,
                    mood = mood,
                    isCriticalSecurityAlert = isSecurityAlert,
                    isExternalMediaActive = isVideoOrMediaSleeping,
                    onDone = {
                        if (prefs.listeningMode == ListeningMode.AUTO_WAKE &&
                            !isCallSleeping &&
                            !isVideoOrMediaSleeping &&
                            hasMicPermission()
                        ) {
                            AssistantEventBus.emitEvent(AssistantSystemEvent.TriggerListenFromService)
                        }
                    }
                )
                if (!spoke && prefs.listeningMode == ListeningMode.AUTO_WAKE && hasMicPermission()) {
                    AssistantEventBus.emitEvent(AssistantSystemEvent.TriggerListenFromService)
                }
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(unlockReceiver) }
        monitorJob?.cancel()
        serviceScope.cancel()
        AssistantEventBus.updateServiceStatus(
            BackgroundServiceStatus(
                isRunning = false,
                statusDetail = "Background assistant stopped"
            )
        )
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Guardian 24/7 Offline AI",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active 24/7 standby; pauses automatically during calls and video playback"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(title: String, body: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(title, body))
    }

    private fun buildNotification(title: String, body: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BackgroundAssistantService::class.java).setAction(ACTION_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, BackgroundAssistantService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_media_pause, "Pause", pauseIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "aira_background_assistant"
        private const val NOTIFICATION_ID = 4101
        const val ACTION_START = "com.example.action.START_ASSISTANT"
        const val ACTION_STOP = "com.example.action.STOP_ASSISTANT"
        const val ACTION_PAUSE = "com.example.action.PAUSE_ASSISTANT"
        const val ACTION_RESUME = "com.example.action.RESUME_ASSISTANT"
        const val ACTION_LISTEN_NOW = "com.example.action.LISTEN_NOW"

        fun start(context: Context) {
            val intent = Intent(context, BackgroundAssistantService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, BackgroundAssistantService::class.java).setAction(ACTION_STOP)
            )
        }
    }
}
