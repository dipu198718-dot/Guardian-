package com.example

import android.Manifest
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.CommsScreen
import com.example.ui.screens.CompanionScreen
import com.example.ui.screens.MemoryAndSettingsScreen
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.SecurityScreen
import com.example.ui.theme.AiraCompanionTheme
import com.example.voice.AssistantEventBus
import com.example.voice.AssistantSystemEvent
import kotlinx.coroutines.launch

sealed class AiraRoute(val route: String, val label: String, val icon: ImageVector) {
    data object Companion : AiraRoute("companion", "Assistant", Icons.Default.AutoAwesome)
    data object Music : AiraRoute("music", "Music", Icons.Default.MusicNote)
    data object Security : AiraRoute("security", "Security", Icons.Default.Security)
    data object Comms : AiraRoute("comms", "Calls & Chat", Icons.Default.PhoneInTalk)
    data object Memory : AiraRoute("memory", "Memory", Icons.Default.Psychology)
}

private val ALL_ROUTES = listOf(
    AiraRoute.Companion,
    AiraRoute.Music,
    AiraRoute.Security,
    AiraRoute.Comms,
    AiraRoute.Memory
)

class MainActivity : ComponentActivity() {

    private val viewModel: AiraViewModel by viewModels {
        AiraViewModel.Factory(application as AiraApplication)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            AiraCompanionTheme(
                darkTheme = prefs.darkTheme,
                nightMode = prefs.isEffectiveNightMode()
            ) {
                AiraAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissionsAndLibraries()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            if (shared.isNotBlank()) {
                AssistantEventBus.emitEvent(AssistantSystemEvent.SharedTextImported(shared))
            }
        }
        if (intent.getBooleanExtra("resume_assistant", false)) {
            viewModel.startBackgroundService()
        }
    }
}

@Composable
fun AiraAppRoot(viewModel: AiraViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val mood by viewModel.currentMood.collectAsStateWithLifecycle()
    val messages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val speechState by viewModel.speechState.collectAsStateWithLifecycle()
    val isTtsSpeaking by viewModel.isTtsSpeaking.collectAsStateWithLifecycle()
    val ttsVoiceLabel by viewModel.ttsVoiceLabel.collectAsStateWithLifecycle()
    val weatherStatus by viewModel.weatherStatusText.collectAsStateWithLifecycle()
    val backgroundStatus by viewModel.backgroundStatus.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val lastExecutedSteps by viewModel.lastExecutedSteps.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val recognizedOwnerName by viewModel.recognizedOwnerName.collectAsStateWithLifecycle()

    val musicLibrary by viewModel.musicLibrary.collectAsStateWithLifecycle()
    val musicPlayback by viewModel.musicPlayback.collectAsStateWithLifecycle()
    val selectedMusicMood by viewModel.selectedMusicMood.collectAsStateWithLifecycle()

    val securityReport by viewModel.securityReport.collectAsStateWithLifecycle()
    val securityHistory by viewModel.securityHistory.collectAsStateWithLifecycle()

    val aiCallSession by viewModel.aiCallSession.collectAsStateWithLifecycle()
    val callAutoRules by viewModel.callAutoRules.collectAsStateWithLifecycle()
    val analyzedConversations by viewModel.analyzedConversations.collectAsStateWithLifecycle()
    val pendingDraft by viewModel.pendingDraftPreview.collectAsStateWithLifecycle()
    val latestNotification by viewModel.latestNotification.collectAsStateWithLifecycle()

    val hardwareProfile by viewModel.hardwareProfile.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val automationRules by viewModel.automationRules.collectAsStateWithLifecycle()
    val voiceProfile by viewModel.voiceProfile.collectAsStateWithLifecycle()
    val voiceMatchResult by viewModel.voiceMatchResult.collectAsStateWithLifecycle()
    val permissionStatuses by viewModel.permissionStatuses.collectAsStateWithLifecycle()

    val audioPermGranted = permissionStatuses.firstOrNull { it.id == "audio" }?.isGranted == true
    val isDefaultDialerHeld = permissionStatuses.firstOrNull { it.id == "dialer_role" }?.isGranted == true

    val multiPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionsAndLibraries()
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissionsAndLibraries()
        if (granted) {
            viewModel.startVoiceCommandCapture()
        } else {
            scope.launch { snackbarHostState.showSnackbar("Microphone permission denied.") }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissionsAndLibraries()
        if (!granted) {
            scope.launch { snackbarHostState.showSnackbar("Audio permission required to scan device songs.") }
        }
    }

    val openChatDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull().orEmpty()
            if (content.isNotBlank()) {
                viewModel.analyzeAuthorizedChat("Imported File", "Exported Chat", content)
            }
        }
    }

    val screenshotConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val msg = if (result.resultCode == android.app.Activity.RESULT_OK && result.data != null) {
            "Screen capture consent granted by Android OS."
        } else {
            "Screen capture consent was cancelled by user."
        }
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ViewEffect.LaunchSettingsIntent -> {
                    runCatching { context.startActivity(effect.intent) }
                }
                is ViewEffect.RequestScreenshotConsent -> {
                    val mpm = context.getSystemService(MediaProjectionManager::class.java)
                    if (mpm != null) {
                        screenshotConsentLauncher.launch(mpm.createScreenCaptureIntent())
                    }
                }
                is ViewEffect.ShowBanner -> {
                    snackbarHostState.showSnackbar(effect.message)
                }
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        ALL_ROUTES.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag("nav_${item.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail {
                        ALL_ROUTES.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag("rail_${item.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = AiraRoute.Companion.route
                    ) {
                        composable(AiraRoute.Companion.route) {
                            CompanionScreen(
                                preferences = prefs,
                                mood = mood,
                                messages = messages,
                                speechState = speechState,
                                isTtsSpeaking = isTtsSpeaking,
                                weatherStatus = weatherStatus,
                                backgroundStatus = backgroundStatus,
                                pendingConfirmation = pendingConfirmation,
                                lastExecutedSteps = lastExecutedSteps,
                                isBusy = isBusy,
                                isNightMode = prefs.isEffectiveNightMode(),
                                recognizedOwnerName = recognizedOwnerName,
                                onMicTap = {
                                    val micGranted = permissionStatuses.firstOrNull { it.id == "mic" }?.isGranted == true
                                    if (micGranted) {
                                        viewModel.startVoiceCommandCapture()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                onStopMic = viewModel::stopVoiceCapture,
                                onStopSpeaking = viewModel::stopSpeaking,
                                onSendText = { viewModel.submitUserInput(it, fromVoice = false) },
                                onRefreshWeather = viewModel::refreshWeather,
                                onConfirmAction = viewModel::confirmPendingAction,
                                onCancelAction = viewModel::cancelPendingAction,
                                onSelectCallOption = viewModel::selectDisambiguatedCall,
                                onSelectSongOption = viewModel::selectDisambiguatedSong,
                                onSwitchListeningMode = viewModel::updateListeningMode,
                                onToggleNightMode = viewModel::toggleNightMode,
                                onRecognizeOwnerTap = viewModel::recognizeOwnerAndActivate,
                                onUpdateAiName = viewModel::updateAiName
                            )
                        }

                        composable(AiraRoute.Music.route) {
                            MusicScreen(
                                library = musicLibrary,
                                playbackState = musicPlayback,
                                selectedMood = selectedMusicMood,
                                hasAudioPermission = audioPermGranted,
                                onRequestAudioPermission = {
                                    val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        Manifest.permission.READ_MEDIA_AUDIO
                                    } else {
                                        Manifest.permission.READ_EXTERNAL_STORAGE
                                    }
                                    audioPermissionLauncher.launch(perm)
                                },
                                onRefreshLibrary = viewModel::refreshPermissionsAndLibraries,
                                onSelectMood = viewModel::selectMusicMood,
                                onPlaySong = viewModel::playLocalSong,
                                onTogglePlayPause = viewModel::toggleMusicPlayPause,
                                onNext = { viewModel.nextMusicTrack() },
                                onPrevious = { viewModel.prevMusicTrack() },
                                onStop = { viewModel.stopMusic() },
                                onToggleFavorite = viewModel::toggleFavoriteSong
                            )
                        }

                        composable(AiraRoute.Security.route) {
                            SecurityScreen(
                                report = securityReport,
                                history = securityHistory,
                                isBusy = isBusy,
                                onRunAudit = viewModel::runSecurityScan,
                                onOpenAppPermissions = viewModel::openAppPermissions,
                                onOpenDeviceSecuritySettings = viewModel::openSecuritySettings
                            )
                        }

                        composable(AiraRoute.Comms.route) {
                            CommsScreen(
                                preferences = prefs,
                                isDefaultDialerHeld = isDefaultDialerHeld,
                                aiCallSession = aiCallSession,
                                callAutoRules = callAutoRules,
                                analyzedConversations = analyzedConversations,
                                pendingDraft = pendingDraft,
                                latestNotification = latestNotification,
                                onRequestDialerRole = { viewModel.openSpecialPermission("dialer_role") },
                                onToggleAiCallAutoAnswer = viewModel::toggleAiCallAutoAnswer,
                                onAddCallAutoRule = viewModel::addCallAutoRule,
                                onDeleteCallAutoRule = viewModel::deleteCallAutoRule,
                                onImportChatFile = { openChatDocLauncher.launch(arrayOf("text/plain")) },
                                onAnalyzePastedChat = viewModel::analyzeAuthorizedChat,
                                onDeleteAnalyzedChat = viewModel::deleteAnalyzedChat,
                                onPrepareDraft = viewModel::draftMessageForContact,
                                onSendConfirmedDraft = viewModel::sendDraftNow,
                                onCancelDraft = viewModel::cancelPendingAction
                            )
                        }

                        composable(AiraRoute.Memory.route) {
                            MemoryAndSettingsScreen(
                                preferences = prefs,
                                hardwareProfile = hardwareProfile,
                                backgroundStatus = backgroundStatus,
                                ttsVoiceLabel = ttsVoiceLabel,
                                memories = memories,
                                automationRules = automationRules,
                                voiceProfile = voiceProfile,
                                voiceMatchResult = voiceMatchResult,
                                permissionStatuses = permissionStatuses,
                                onUpdateAiName = viewModel::updateAiName,
                                onUpdateWakeWord = viewModel::updateWakeWord,
                                onStartBackgroundService = viewModel::startBackgroundService,
                                onStopBackgroundService = viewModel::stopBackgroundService,
                                onUpdateTtsSettings = viewModel::updateTtsSettings,
                                onToggleVoiceAutoReply = viewModel::toggleVoiceAutoReply,
                                onToggleCallAnnouncement = viewModel::toggleCallAnnouncement,
                                onToggleNotificationAnnouncement = viewModel::toggleNotificationAnnouncement,
                                onToggleDarkTheme = viewModel::toggleDarkTheme,
                                onToggleNightMode = viewModel::toggleNightMode,
                                onToggleAutoNightSchedule = viewModel::toggleAutoNightSchedule,
                                onToggleOfflineSpeechPreferred = viewModel::toggleOfflineSpeechPreferred,
                                onAddMemory = viewModel::addMemory,
                                onDeleteMemory = viewModel::deleteMemory,
                                onAddAutomationRule = viewModel::addAutomationRule,
                                onToggleAutomationRule = viewModel::toggleAutomationRule,
                                onDeleteAutomationRule = viewModel::deleteAutomationRule,
                                onEnrollVoice = viewModel::enrollOwnerVoice,
                                onTestVoiceMatch = viewModel::testOwnerVoiceMatch,
                                onDeleteVoiceProfile = viewModel::deleteOwnerVoiceProfile,
                                onTestBiometric = {
                                    viewModel.authenticateWithBiometric {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Owner identity verified via PIN / Biometric.")
                                        }
                                    }
                                },
                                onRequestRuntimePermissions = {
                                    multiPermissionLauncher.launch(viewModel.getRuntimePermissions().toTypedArray())
                                },
                                onOpenSpecialSetting = viewModel::openSpecialPermission
                            )
                        }
                    }
                }
            }
        }
    }
}
