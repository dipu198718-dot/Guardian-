package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.CompanionMood
import com.example.control.PendingConfirmation
import com.example.data.local.AssistantPreferences
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ListeningMode
import com.example.voice.BackgroundServiceStatus
import com.example.voice.SpeechRecognitionState

@Composable
fun CompanionScreen(
    preferences: AssistantPreferences,
    mood: CompanionMood,
    messages: List<ChatMessageEntity>,
    speechState: SpeechRecognitionState,
    isTtsSpeaking: Boolean,
    weatherStatus: String,
    backgroundStatus: BackgroundServiceStatus,
    pendingConfirmation: PendingConfirmation?,
    lastExecutedSteps: List<String>,
    isBusy: Boolean,
    isNightMode: Boolean,
    recognizedOwnerName: String?,
    onMicTap: () -> Unit,
    onStopMic: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSendText: (String) -> Unit,
    onRefreshWeather: () -> Unit,
    onConfirmAction: () -> Unit,
    onCancelAction: () -> Unit,
    onSelectCallOption: (String, String) -> Unit,
    onSelectSongOption: (com.example.media.LocalSong) -> Unit,
    onSwitchListeningMode: (ListeningMode) -> Unit,
    onToggleNightMode: (Boolean) -> Unit,
    onRecognizeOwnerTap: () -> Unit,
    onUpdateAiName: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    var showNameDialog by remember { mutableStateOf(false) }
    var aiNameDraft by remember(preferences.aiName) { mutableStateOf(preferences.aiName) }
    val displayAiName = preferences.aiName.trim()
    val spokenSubject = displayAiName.ifEmpty { "AI" }
    val listState = rememberLazyListState()
    val previewPainterAvatar = if (LocalInspectionMode.current) painterResource(R.drawable.img_guardian_logo) else null
    val previewPainterBackdrop = if (LocalInspectionMode.current) painterResource(R.drawable.img_aira_backdrop_1798385601032) else null

    if (showNameDialog) {
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("Name Your AI") },
            text = {
                Column {
                    Text(
                        "Apni AI companion ka naam khud rakhein (ya khali chhod dein):",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = aiNameDraft,
                        onValueChange = { aiNameDraft = it },
                        label = { Text("AI Name (e.g. Maya, Kiara...)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_name_dialog_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateAiName(aiNameDraft)
                        showNameDialog = false
                    },
                    modifier = Modifier.testTag("save_ai_name_dialog_button")
                ) {
                    Text("Save Name")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        // Hero Companion Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
        ) {
            AsyncImage(
                model = R.drawable.img_aira_backdrop_1798385601032,
                contentDescription = "Guardian AI companion backdrop",
                placeholder = previewPainterBackdrop,
                error = previewPainterBackdrop,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.background.copy(alpha = 0.42f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GuardianDynamicBrandEmblem(
                        logoRes = R.drawable.img_guardian_logo,
                        appName = stringResource(R.string.app_name),
                        previewPainter = previewPainterAvatar,
                        isListening = speechState.isListening,
                        isSpeaking = isTtsSpeaking,
                        rmsDb = speechState.rmsDb
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("edit_ai_name_button")
                                    .clickable {
                                        aiNameDraft = preferences.aiName
                                        showNameDialog = true
                                    }
                            ) {
                                Text(
                                    text = displayAiName.ifEmpty { "Name Your AI" },
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Set or change your AI name",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = mood.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = when {
                                backgroundStatus.isPausedForCall -> "Sleep Mode: Call active"
                                backgroundStatus.isPausedForVideoOrMedia -> "Sleep Mode: Video/Media playing"
                                speechState.isListening -> "Sun rahi hoon... ${speechState.partialText}"
                                isTtsSpeaking -> "$spokenSubject bol rahi hai..."
                                else -> "Guardian 24/7 • Wake: \"${preferences.wakeWord}\""
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onToggleNightMode(!isNightMode) },
                        modifier = Modifier.testTag("night_mode_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isNightMode) Icons.Default.WbSunny else Icons.Default.NightsStay,
                            contentDescription = if (isNightMode) "Switch to Day Mode" else "Enable Night Mode",
                            tint = if (isNightMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isTtsSpeaking) {
                        IconButton(
                            onClick = onStopSpeaking,
                            modifier = Modifier.testTag("stop_speaking_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = "Stop AI speaking",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // 100% Offline Status + Owner Recognition Pill Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.OfflineBolt,
                                contentDescription = "100% Offline Brain active",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.firebase_required_notice),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        color = if (recognizedOwnerName != null) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("recognize_owner_button")
                            .clickable { onRecognizeOwnerTap() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = "Recognize Owner and Activate Guardian",
                                tint = if (recognizedOwnerName != null) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (recognizedOwnerName != null) "Active: $recognizedOwnerName" else "Unlock AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (recognizedOwnerName != null) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Listening Mode + Weather Compact Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ListeningMode.entries.forEach { mode ->
                val selected = preferences.listeningMode == mode
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .testTag("mode_${mode.name.lowercase()}")
                        .clickable { onSwitchListeningMode(mode) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when (mode) {
                                ListeningMode.MANUAL -> Icons.Default.Mic
                                ListeningMode.AUTO_WAKE -> Icons.Default.GraphicEq
                                ListeningMode.PAUSED -> Icons.Default.MicOff
                            },
                            contentDescription = mode.label,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .testTag("weather_refresh_chip")
                    .clickable { onRefreshWeather() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.WbSunny,
                        contentDescription = "Weather",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = weatherStatus,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 220.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh weather",
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        // Pending Confirmation Card (Calling / Messaging / Disambiguation)
        AnimatedVisibility(visible = pendingConfirmation != null) {
            pendingConfirmation?.let { pending ->
                PendingConfirmationCard(
                    pending = pending,
                    onConfirm = onConfirmAction,
                    onCancel = onCancelAction,
                    onSelectCall = onSelectCallOption,
                    onSelectSong = onSelectSongOption
                )
            }
        }

        // Multi-step execution verification pills
        AnimatedVisibility(visible = lastExecutedSteps.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                lastExecutedSteps.forEach { step ->
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "✓ $step",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Chat List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                ChatBubbleItem(msg)
            }
        }

        // Quick Voice/Command Suggestions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val suggestions = listOf(
                "Aaj mausam kaisa hai?",
                "Phone ki security check karo",
                "Romantic songs chalao",
                "Music chalao aur volume 40 percent rakho",
                "Kal subah 7 baje alarm laga do",
                "Battery status batao"
            )
            suggestions.forEach { prompt ->
                AssistChip(
                    onClick = { onSendText(prompt) },
                    label = { Text(prompt, style = MaterialTheme.typography.bodyMedium) }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Voice + Text Input Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        "Bolo ya likho (Hindi / Hinglish / English)...",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (inputText.isNotBlank()) {
                            onSendText(inputText)
                            inputText = ""
                        }
                    }
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input_field")
            )
            Spacer(Modifier.width(8.dp))
            if (inputText.isNotBlank()) {
                FilledIconButton(
                    onClick = {
                        onSendText(inputText)
                        inputText = ""
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("send_text_button"),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send command or message"
                    )
                }
            } else {
                FilledIconButton(
                    onClick = {
                        if (speechState.isListening) onStopMic() else onMicTap()
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("voice_mic_button"),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (speechState.isListening) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                ) {
                    Icon(
                        imageVector = if (speechState.isListening) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = if (speechState.isListening) "Stop listening" else "Speak to $spokenSubject"
                    )
                }
            }
        }
    }
}

@Composable
private fun GuardianDynamicBrandEmblem(
    logoRes: Int,
    appName: String,
    previewPainter: androidx.compose.ui.graphics.painter.Painter?,
    isListening: Boolean,
    isSpeaking: Boolean,
    rmsDb: Float
) {
    val transition = rememberInfiniteTransition(label = "guardian_dynamic_emblem")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening || isSpeaking) 1.18f else 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val orbitAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )
    val shimmerShift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 220f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmer_shift"
    )

    val ringColor = when {
        isListening -> MaterialTheme.colorScheme.secondary
        isSpeaking -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f)
    }
    val accentColor = MaterialTheme.colorScheme.primary

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .widthIn(min = 76.dp)
            .testTag("guardian_dynamic_brand_view")
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(72.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dynamicBoost = if (isListening) (rmsDb / 14f).coerceIn(0f, 0.2f) else 0f
                drawCircle(
                    color = ringColor.copy(alpha = 0.22f),
                    radius = (size.minDimension / 2.25f) * (pulse + dynamicBoost)
                )
                rotate(orbitAngle) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            listOf(
                                Color.Transparent,
                                ringColor,
                                accentColor,
                                Color.Transparent
                            )
                        ),
                        startAngle = 0f,
                        sweepAngle = 250f,
                        useCenter = false,
                        style = Stroke(width = 2.6.dp.toPx())
                    )
                }
            }
            AsyncImage(
                model = logoRes,
                contentDescription = "Guardian App Logo",
                placeholder = previewPainter,
                error = previewPainter,
                modifier = Modifier
                    .size(62.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Fit
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = appName.uppercase(),
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.4.sp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.secondary,
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.tertiary
                    ),
                    start = Offset(shimmerShift - 80f, 0f),
                    end = Offset(shimmerShift + 100f, 28f)
                )
            ),
            maxLines = 1,
            modifier = Modifier.testTag("guardian_dynamic_app_name")
        )
    }
}

@Composable
private fun ChatBubbleItem(msg: ChatMessageEntity) {
    val isUser = msg.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isUser) 20.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 20.dp
            ),
            modifier = Modifier.widthIn(max = 316.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (!isUser) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = msg.sourceBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (msg.isPlaceholderCloudNotice) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isUser) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }
    }
}

@Composable
private fun PendingConfirmationCard(
    pending: PendingConfirmation,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onSelectCall: (String, String) -> Unit,
    onSelectSong: (com.example.media.LocalSong) -> Unit
) {
    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            when (pending) {
                is PendingConfirmation.CallConfirmation -> {
                    Text("Confirm Call", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${pending.displayName} (${pending.phoneNumber})", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onConfirm, modifier = Modifier.testTag("confirm_call_button")) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Call Now")
                        }
                        OutlinedButton(onClick = onCancel) {
                            Icon(Icons.Default.Close, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Cancel")
                        }
                    }
                }
                is PendingConfirmation.MessageConfirmation -> {
                    Text(
                        "Confirm ${pending.draft.targetApp.displayName} Message",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text("To: ${pending.draft.contactName}", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    Text("\"${pending.draft.messageBody}\"", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onConfirm, modifier = Modifier.testTag("confirm_message_button")) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Open & Send")
                        }
                        OutlinedButton(onClick = onCancel) {
                            Text("Cancel")
                        }
                    }
                }
                is PendingConfirmation.CallDisambiguation -> {
                    Text("Multiple Contacts Found", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    pending.options.forEach { (name, num) ->
                        OutlinedButton(
                            onClick = { onSelectCall(name, num) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        ) {
                            Text("$name • $num")
                        }
                    }
                }
                is PendingConfirmation.SongDisambiguation -> {
                    Text("Multiple Saved Songs Found", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    pending.songs.take(4).forEach { song ->
                        OutlinedButton(
                            onClick = { onSelectSong(song) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        ) {
                            Text("${song.title} — ${song.artist}")
                        }
                    }
                }
            }
        }
    }
}
