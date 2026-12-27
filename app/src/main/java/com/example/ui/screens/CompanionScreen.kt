package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.voice.BackgroundServiceStatus
import com.example.voice.SpeechRecognitionState

@Composable
fun CompanionScreen(
    preferences: AssistantPreferences,
    speechState: SpeechRecognitionState,
    isTtsSpeaking: Boolean,
    backgroundStatus: BackgroundServiceStatus,
    pendingConfirmation: PendingConfirmation?,
    isBusy: Boolean,
    isNightMode: Boolean,
    currentMood: CompanionMood = CompanionMood.WARM,
    recognizedOwnerName: String?,
    onMicTap: () -> Unit,
    onStopMic: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSendText: (String) -> Unit,
    onConfirmAction: () -> Unit,
    onCancelAction: () -> Unit,
    onSelectCallOption: (String, String) -> Unit,
    onSelectSongOption: (com.example.media.LocalSong) -> Unit,
    onToggleNightMode: (Boolean) -> Unit,
    onRecognizeOwnerTap: () -> Unit,
    onUpdateAiName: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    var showTextBar by remember { mutableStateOf(false) }
    var showNameDialog by remember { mutableStateOf(false) }
    var aiNameDraft by remember(preferences.aiName) { mutableStateOf(preferences.aiName) }
    val displayAiName = preferences.aiName.trim()
    val spokenSubject = displayAiName.ifEmpty { "AI" }
    val previewPainterLogo = if (LocalInspectionMode.current) painterResource(R.drawable.img_guardian_logo) else null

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Minimal top controls (Custom AI name, Night Mode, Stop Speaking, Owner Unlock)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("edit_ai_name_button")
                    .clickable {
                        aiNameDraft = preferences.aiName
                        showNameDialog = true
                    }
            ) {
                Text(
                    text = displayAiName.ifEmpty { "Name Your AI" },
                    style = MaterialTheme.typography.titleMedium,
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

            Row(verticalAlignment = Alignment.CenterVertically) {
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
                Surface(
                    color = if (recognizedOwnerName != null) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(14.dp),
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
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (recognizedOwnerName != null) recognizedOwnerName else "Unlock",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (recognizedOwnerName != null) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Open, empty canvas keeping conversation completely hidden on Home screen
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                GuardianDynamicBrandEmblem(
                    logoRes = R.drawable.img_guardian_logo,
                    appName = stringResource(R.string.app_name),
                    previewPainter = previewPainterLogo,
                    isListening = speechState.isListening,
                    isSpeaking = isTtsSpeaking,
                    rmsDb = speechState.rmsDb,
                    currentMood = currentMood
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = when {
                        backgroundStatus.isPausedForCall -> "Sleep Mode • Call active"
                        backgroundStatus.isPausedForVideoOrMedia -> "Sleep Mode • Video/Media active"
                        speechState.isListening -> "Sun rahi hoon..."
                        isTtsSpeaking -> "$spokenSubject bol rahi hai..."
                        else -> "24/7 Offline Standby • Wake: \"${preferences.wakeWord}\""
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Pending action confirmation appears only when explicit user confirmation is required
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

        // Collapsible silent command input (hidden by default to keep Home screen clean & empty)
        AnimatedVisibility(visible = showTextBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            "Silent command...",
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
                FilledIconButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onSendText(inputText)
                            inputText = ""
                        }
                    },
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("send_text_button"),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send silent command"
                    )
                }
            }
        }

        // Minimal Voice Mic primary control
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.width(48.dp))
            FilledIconButton(
                onClick = {
                    if (speechState.isListening) onStopMic() else onMicTap()
                },
                enabled = !isBusy,
                modifier = Modifier
                    .size(62.dp)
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
                    contentDescription = if (speechState.isListening) "Stop listening" else "Speak to $spokenSubject",
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            IconButton(
                onClick = { showTextBar = !showTextBar },
                modifier = Modifier.testTag("toggle_text_input_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Keyboard,
                    contentDescription = if (showTextBar) "Hide command keyboard" else "Show silent command keyboard",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
    rmsDb: Float,
    currentMood: CompanionMood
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
        targetValue = 280f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmer_shift"
    )

    val moodAuraColor = when (currentMood) {
        CompanionMood.EXCITED -> Color(0xFFFFB74D)
        CompanionMood.PLAYFUL -> Color(0xFFFF80AB)
        CompanionMood.NAKHRE -> Color(0xFFCE93D8)
        CompanionMood.COMFORTING, CompanionMood.EMPATHETIC -> Color(0xFF80CBC4)
        CompanionMood.WISE_ADVISOR -> Color(0xFF64B5F6)
        CompanionMood.GUARDIAN -> Color(0xFFEF5350)
        CompanionMood.NIGHT -> Color(0xFF9FA8DA)
        CompanionMood.WARM -> MaterialTheme.colorScheme.secondary
    }
    val ringColor = when {
        isListening -> MaterialTheme.colorScheme.secondary
        isSpeaking -> moodAuraColor
        else -> moodAuraColor.copy(alpha = 0.85f)
    }
    val accentColor = MaterialTheme.colorScheme.primary

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.testTag("guardian_dynamic_brand_view")
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(164.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dynamicBoost = if (isListening) (rmsDb / 14f).coerceIn(0f, 0.2f) else 0f
                drawCircle(
                    color = ringColor.copy(alpha = 0.16f),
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
                        style = Stroke(width = 3.dp.toPx())
                    )
                }
            }
            AsyncImage(
                model = logoRes,
                contentDescription = "Guardian App Logo",
                placeholder = previewPainter,
                error = previewPainter,
                modifier = Modifier
                    .size(140.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Fit
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = appName.uppercase(),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.sp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.secondary,
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.tertiary
                    ),
                    start = Offset(shimmerShift - 100f, 0f),
                    end = Offset(shimmerShift + 140f, 40f)
                )
            ),
            maxLines = 1,
            modifier = Modifier.testTag("guardian_dynamic_app_name")
        )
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
            .padding(vertical = 8.dp)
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
