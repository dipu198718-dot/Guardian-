package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.comms.AiCallBridge
import com.example.comms.AiCallSessionState
import com.example.comms.MessagingAppTarget
import com.example.comms.PendingMessageDraft
import com.example.comms.SafeNotificationSummary
import com.example.data.local.AssistantPreferences
import com.example.data.local.AuthorizedConversationEntity
import com.example.data.local.CallAutoRuleEntity

@Composable
fun CommsScreen(
    preferences: AssistantPreferences,
    isDefaultDialerHeld: Boolean,
    aiCallSession: AiCallSessionState,
    callAutoRules: List<CallAutoRuleEntity>,
    analyzedConversations: List<AuthorizedConversationEntity>,
    pendingDraft: PendingMessageDraft?,
    latestNotification: SafeNotificationSummary?,
    onRequestDialerRole: () -> Unit,
    onToggleAiCallAutoAnswer: (Boolean) -> Unit,
    onAddCallAutoRule: (String, String) -> Unit,
    onDeleteCallAutoRule: (Long) -> Unit,
    onImportChatFile: () -> Unit,
    onAnalyzePastedChat: (String, String, String) -> Unit,
    onDeleteAnalyzedChat: (Long) -> Unit,
    onPrepareDraft: (String, MessagingAppTarget, String, String) -> Unit,
    onSendConfirmedDraft: (PendingMessageDraft) -> Unit,
    onCancelDraft: () -> Unit,
    modifier: Modifier = Modifier
) {
    var ruleCaller by remember { mutableStateOf("") }
    var ruleInstruction by remember { mutableStateOf("Explain I am the owner's AI Assistant and note message") }

    var chatContact by remember { mutableStateOf("") }
    var chatApp by remember { mutableStateOf("WhatsApp") }
    var chatText by remember { mutableStateOf("") }

    var msgContact by remember { mutableStateOf("") }
    var msgInstruction by remember { mutableStateOf("") }
    var selectedTarget by remember { mutableStateOf(MessagingAppTarget.WHATSAPP) }
    var selectedTone by remember { mutableStateOf("Friendly") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Smart Calls & Messaging AI", style = MaterialTheme.typography.headlineMedium)
            Text(
                "AI Call Conversation Mode, Call Sleep, Smart Notifications & Authorized Message Drafting.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Latest safe notification card
        latestNotification?.let { notif ->
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "Last Notification (${notif.appName})",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            "Auto-announced app name only. Say \"Message padho\" anytime to hear details.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        // AI Call Conversation Mode (InCallService + RoleManager)
        item {
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.PhoneInTalk, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("AI Call Conversation Mode", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (isDefaultDialerHeld) {
                                        "Default Dialer Role Active — InCallService ready"
                                    } else {
                                        "Requires Android Default Dialer Role for auto-answering"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = preferences.aiCallAutoAnswerEnabled,
                            onCheckedChange = onToggleAiCallAutoAnswer,
                            modifier = Modifier.testTag("ai_call_mode_switch")
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    if (!isDefaultDialerHeld) {
                        OutlinedButton(
                            onClick = onRequestDialerRole,
                            modifier = Modifier.testTag("request_dialer_role_button")
                        ) {
                            Text("Set Default Dialer Role (Android OS)")
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Note: On Android, third-party apps cannot answer or inject audio into calls of WhatsApp/system dialer unless granted Default Dialer Role. Your AI introduces itself with your chosen AI name and never shares OTPs/passwords.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (aiCallSession.isCallActive) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    "Active Call: ${aiCallSession.callerLabel}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                aiCallSession.transcriptLog.forEach { line ->
                                    Text("• $line", style = MaterialTheme.typography.bodyMedium)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { AiCallBridge.handOverToOwner() }) {
                                        Text("Transfer to Owner")
                                    }
                                    OutlinedButton(onClick = { AiCallBridge.disconnectActiveCall() }) {
                                        Text("End Call")
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("Add Call Auto-Answer Rule", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = ruleCaller,
                            onValueChange = { ruleCaller = it },
                            placeholder = { Text("Caller (e.g. Mummy)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (ruleCaller.isNotBlank()) {
                                    onAddCallAutoRule(ruleCaller, ruleInstruction)
                                    ruleCaller = ""
                                }
                            },
                            modifier = Modifier.testTag("add_call_rule_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add call rule")
                        }
                    }
                    callAutoRules.forEach { rule ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Rule: \"${rule.callerQuery}\" → ${rule.instruction}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteCallAutoRule(rule.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete rule")
                            }
                        }
                    }
                }
            }
        }

        // Smart Personal Messaging Composer
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Sms, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text("Smart Personal Messaging AI", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = msgContact,
                        onValueChange = { msgContact = it },
                        label = { Text("Contact Name (e.g. Rahul, Mummy)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("msg_contact_input")
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = msgInstruction,
                        onValueChange = { msgInstruction = it },
                        label = { Text("Message intent (e.g. Main ghar pahunch gaya)") },
                        modifier = Modifier.fillMaxWidth().testTag("msg_instruction_input")
                    )
                    Spacer(Modifier.height(8.dp))

                    Text("App Target", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MessagingAppTarget.entries.forEach { target ->
                            FilterChip(
                                selected = selectedTarget == target,
                                onClick = { selectedTarget = target },
                                label = { Text(target.displayName) }
                            )
                        }
                    }

                    Text("Tone", style = MaterialTheme.typography.labelLarge)
                    val tones = listOf("Friendly", "Formal", "Casual", "Birthday", "Apology", "ThankYou", "FollowUp")
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        tones.forEach { tone ->
                            FilterChip(
                                selected = selectedTone == tone,
                                onClick = { selectedTone = tone },
                                label = { Text(tone) }
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (msgContact.isNotBlank()) {
                                onPrepareDraft(msgContact, selectedTarget, selectedTone, msgInstruction)
                            }
                        },
                        modifier = Modifier.testTag("prepare_message_draft_button")
                    ) {
                        Text("Prepare & Speak Draft")
                    }

                    pendingDraft?.let { draft ->
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Preview (${draft.targetApp.displayName} → ${draft.contactName})", style = MaterialTheme.typography.labelLarge)
                                Text(draft.contextUsed, style = MaterialTheme.typography.labelSmall)
                                Spacer(Modifier.height(4.dp))
                                Text(draft.messageBody, style = MaterialTheme.typography.bodyLarge)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onSendConfirmedDraft(draft) }) {
                                        Text("Confirm & Open App")
                                    }
                                    OutlinedButton(onClick = onCancelDraft) {
                                        Text("Discard")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Authorized Past Message Context Analysis
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Authorized Chat Analysis", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(
                            onClick = onImportChatFile,
                            modifier = Modifier.testTag("import_chat_file_button")
                        ) {
                            Icon(Icons.Default.FileOpen, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Import .txt")
                        }
                    }
                    Text(
                        "Only chats you explicitly share or import are analyzed locally. Private app databases are never scraped.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = chatContact,
                            onValueChange = { chatContact = it },
                            label = { Text("Contact") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = chatApp,
                            onValueChange = { chatApp = it },
                            label = { Text("App") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = chatText,
                        onValueChange = { chatText = it },
                        label = { Text("Paste authorized conversation lines...") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (chatContact.isNotBlank() && chatText.isNotBlank()) {
                                onAnalyzePastedChat(chatContact, chatApp, chatText)
                                chatText = ""
                            }
                        },
                        modifier = Modifier.testTag("analyze_chat_button")
                    ) {
                        Text("Analyze & Store Context")
                    }
                }
            }
        }

        items(analyzedConversations, key = { it.id }) { item ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${item.contactName} (${item.appName})", style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = { onDeleteAnalyzedChat(item.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete analyzed history")
                        }
                    }
                    Text("Topic: ${item.topicSummary}", style = MaterialTheme.typography.bodyMedium)
                    Text("Unanswered: ${item.unansweredQuestion}", style = MaterialTheme.typography.bodyMedium)
                    Text("Commitments: ${item.commitments}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
