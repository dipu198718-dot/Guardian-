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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.DeviceHardwareProfile
import com.example.comms.PermissionStatusItem
import com.example.data.local.AssistantPreferences
import com.example.data.local.AutomationRuleEntity
import com.example.data.local.ListeningMode
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryEntry
import com.example.data.local.VoiceProfileEntity
import com.example.ui.theme.GuardianSafe
import com.example.ui.theme.GuardianWarning
import com.example.voice.BackgroundServiceStatus
import com.example.voice.VoiceMatchResult

@Composable
fun MemoryAndSettingsScreen(
    preferences: AssistantPreferences,
    hardwareProfile: DeviceHardwareProfile?,
    backgroundStatus: BackgroundServiceStatus,
    ttsVoiceLabel: String,
    memories: List<MemoryEntry>,
    automationRules: List<AutomationRuleEntity>,
    voiceProfile: VoiceProfileEntity?,
    voiceMatchResult: VoiceMatchResult?,
    permissionStatuses: List<PermissionStatusItem>,
    onUpdateAiName: (String) -> Unit,
    onUpdateWakeWord: (String) -> Unit,
    onSwitchListeningMode: (ListeningMode) -> Unit,
    onStartBackgroundService: () -> Unit,
    onStopBackgroundService: () -> Unit,
    onUpdateTtsSettings: (Float, Float, String) -> Unit,
    onToggleVoiceAutoReply: (Boolean) -> Unit,
    onToggleCallAnnouncement: (Boolean) -> Unit,
    onToggleNotificationAnnouncement: (Boolean) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleNightMode: (Boolean) -> Unit,
    onToggleAutoNightSchedule: (Boolean) -> Unit,
    onToggleOfflineSpeechPreferred: (Boolean) -> Unit,
    onToggleSpeakOnDeviceUnlock: (Boolean) -> Unit,
    onToggleScheduledWeather: (Boolean) -> Unit,
    onUpdateWeatherMorningHour: (Int) -> Unit,
    onUpdateWeatherEveningHour: (Int) -> Unit,
    onSpeakWeatherBriefingNow: () -> Unit,
    onAddMemory: (String, String, String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onAddAutomationRule: (String, String) -> Unit,
    onToggleAutomationRule: (AutomationRuleEntity) -> Unit,
    onDeleteAutomationRule: (Long) -> Unit,
    onEnrollVoice: (String) -> Unit,
    onTestVoiceMatch: () -> Unit,
    onDeleteVoiceProfile: () -> Unit,
    onTestBiometric: () -> Unit,
    onRequestRuntimePermissions: () -> Unit,
    onOpenSpecialSetting: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var aiNameInput by remember(preferences.aiName) { mutableStateOf(preferences.aiName) }
    var wakeWordInput by remember(preferences.wakeWord) { mutableStateOf(preferences.wakeWord) }
    var speedSlider by remember(preferences.ttsSpeed) { mutableFloatStateOf(preferences.ttsSpeed) }
    var pitchSlider by remember(preferences.ttsPitch) { mutableFloatStateOf(preferences.ttsPitch) }
    var ownerNameInput by remember { mutableStateOf("Owner") }

    var newMemTitle by remember { mutableStateOf("") }
    var newMemContent by remember { mutableStateOf("") }
    var selectedMemCat by remember { mutableStateOf(MemoryCategory.PREFERENCE) }

    var ruleTrigger by remember { mutableStateOf("") }
    var ruleAction by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Memory, Voice & Permissions", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Offline AI Hardware Profile, Wake Word, 24/7 Service Controls, Smart Memory & Permissions.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Hardware & Offline Brain Card
        hardwareProfile?.let { hw ->
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(8.dp))
                            Text("AI Brain & Hardware Inspector", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "RAM: ${"%.1f".format(hw.totalRamGb)} GB (${"%.1f".format(hw.availableRamGb)} GB free) • Storage: ${"%.1f".format(hw.freeStorageGb)} GB free • ${hw.cpuCores} cores (${hw.primaryAbi})",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("Recommended Offline Tier: ${hw.recommendedModelTier}", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "100% Offline-First Engine: All conversations, voice controls, local music, cyber security, calling, messaging, and memory run offline on your device. Internet is used only when fetching live weather.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // AI Identity, Wake Word & Background Service
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Your AI Name, Wake Word & 24/7 Service", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = aiNameInput,
                            onValueChange = { aiNameInput = it },
                            label = { Text("Custom AI Name (e.g. Maya, Kiara)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("ai_name_input")
                        )
                        Button(
                            onClick = { onUpdateAiName(aiNameInput) },
                            modifier = Modifier.testTag("save_ai_name_button")
                        ) {
                            Text("Save")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = wakeWordInput,
                            onValueChange = { wakeWordInput = it },
                            label = { Text("Wake Word (e.g. Hello Jaan)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("wake_word_input")
                        )
                        Button(
                            onClick = { onUpdateWakeWord(wakeWordInput) },
                            modifier = Modifier.testTag("save_wake_word_button")
                        ) {
                            Text("Save")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ListeningMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.listeningMode == mode,
                                onClick = { onSwitchListeningMode(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Service: ${backgroundStatus.statusDetail}", style = MaterialTheme.typography.bodyMedium)
                    backgroundStatus.osRestrictionNote?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = GuardianWarning)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onStartBackgroundService,
                            enabled = !backgroundStatus.isRunning,
                            modifier = Modifier.testTag("start_bg_service_button")
                        ) {
                            Text("Start Service")
                        }
                        OutlinedButton(
                            onClick = onStopBackgroundService,
                            enabled = backgroundStatus.isRunning,
                            modifier = Modifier.testTag("stop_bg_service_button")
                        ) {
                            Text("Stop Service")
                        }
                    }
                }
            }
        }

        // Voice Speed, Pitch & Toggles
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Natural Female Voice Tuner", style = MaterialTheme.typography.titleMedium)
                            Text(ttsVoiceLabel, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Speed: ${"%.2f".format(speedSlider)}x", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = speedSlider,
                        onValueChange = { speedSlider = it },
                        onValueChangeFinished = {
                            onUpdateTtsSettings(speedSlider, pitchSlider, preferences.preferredLanguageTag)
                        },
                        valueRange = 0.7f..1.5f
                    )
                    Text("Pitch: ${"%.2f".format(pitchSlider)}", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = pitchSlider,
                        onValueChange = { pitchSlider = it },
                        onValueChangeFinished = {
                            onUpdateTtsSettings(speedSlider, pitchSlider, preferences.preferredLanguageTag)
                        },
                        valueRange = 0.8f..1.4f
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = preferences.preferredLanguageTag == "hi-IN",
                            onClick = { onUpdateTtsSettings(speedSlider, pitchSlider, "hi-IN") },
                            label = { Text("Hindi / Hinglish") }
                        )
                        FilterChip(
                            selected = preferences.preferredLanguageTag == "en-IN",
                            onClick = { onUpdateTtsSettings(speedSlider, pitchSlider, "en-IN") },
                            label = { Text("English (India)") }
                        )
                    }
                    ToggleRow("Speak Replies Automatically", preferences.voiceAutoReplyEnabled, onToggleVoiceAutoReply)
                    ToggleRow("Announce Incoming Caller Once", preferences.callAnnouncementEnabled, onToggleCallAnnouncement)
                    ToggleRow("Announce Notification App Name", preferences.notificationAnnouncementEnabled, onToggleNotificationAnnouncement)
                    ToggleRow("Midnight Dark Theme", preferences.darkTheme, onToggleDarkTheme)
                    ToggleRow("Night Mode (Low-Glare & Soft Voice)", preferences.nightModeEnabled, onToggleNightMode)
                    ToggleRow("Auto Night Schedule (10 PM – 6 AM)", preferences.autoNightScheduleEnabled, onToggleAutoNightSchedule)
                    ToggleRow("Prefer Offline Speech Recognition", preferences.offlineSpeechPreferred, onToggleOfflineSpeechPreferred)
                    ToggleRow("Speak & Check Alerts on Device Unlock", preferences.speakOnDeviceUnlockEnabled, onToggleSpeakOnDeviceUnlock)
                    ToggleRow("Timed Weather Voice Briefing", preferences.scheduledWeatherEnabled, onToggleScheduledWeather)
                    if (preferences.scheduledWeatherEnabled) {
                        Spacer(Modifier.height(6.dp))
                        Text("Morning Weather Time", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(7, 8, 9).forEach { hr ->
                                FilterChip(
                                    selected = preferences.weatherMorningHour == hr,
                                    onClick = { onUpdateWeatherMorningHour(hr) },
                                    label = { Text("$hr:00 AM") },
                                    modifier = Modifier.testTag("weather_morning_${hr}am")
                                )
                            }
                        }
                        Text("Evening Weather Time", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(17 to "5:00 PM", 18 to "6:00 PM", 20 to "8:00 PM").forEach { (hr, lbl) ->
                                FilterChip(
                                    selected = preferences.weatherEveningHour == hr,
                                    onClick = { onUpdateWeatherEveningHour(hr) },
                                    label = { Text(lbl) },
                                    modifier = Modifier.testTag("weather_evening_${hr}")
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = onSpeakWeatherBriefingNow,
                            modifier = Modifier.testTag("speak_weather_briefing_now_button")
                        ) {
                            Text("Speak Weather Briefing Now")
                        }
                    }
                }
            }
        }

        // Owner Voice Recognition & Biometric Layer
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text("Owner Voice Profile & Biometric Lock", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Voice matching is an auxiliary convenience check. Sensitive operations stay protected by Biometric / Device PIN.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    if (voiceProfile != null) {
                        Text(
                            "Enrolled: ${voiceProfile.ownerName} • Pitch ~${voiceProfile.avgPitchHz.toInt()} Hz",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    voiceMatchResult?.let { res ->
                        Text(res.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = ownerNameInput,
                        onValueChange = { ownerNameInput = it },
                        label = { Text("Owner Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onEnrollVoice(ownerNameInput) }, modifier = Modifier.testTag("enroll_voice_button")) {
                            Text("Enroll Voice (2.4s)")
                        }
                        if (voiceProfile != null) {
                            OutlinedButton(onClick = onTestVoiceMatch) { Text("Verify Voice") }
                            IconButton(onClick = onDeleteVoiceProfile) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete voice profile")
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = onTestBiometric, modifier = Modifier.testTag("test_biometric_button")) {
                        Text("Verify PIN / Biometric Now")
                    }
                }
            }
        }

        // Smart Memory CRUD
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Local Smart Memory (${memories.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            MemoryCategory.PREFERENCE to "Preference",
                            MemoryCategory.FAVORITE_CONTACT to "Contact",
                            MemoryCategory.INSTRUCTION to "Instruction"
                        ).forEach { (cat, label) ->
                            FilterChip(
                                selected = selectedMemCat == cat,
                                onClick = { selectedMemCat = cat },
                                label = { Text(label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = newMemTitle,
                        onValueChange = { newMemTitle = it },
                        label = { Text("Title (e.g. Favorite Tea)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = newMemContent,
                        onValueChange = { newMemContent = it },
                        label = { Text("Detail (e.g. Ginger Chai without sugar)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (newMemTitle.isNotBlank() && newMemContent.isNotBlank()) {
                                onAddMemory(selectedMemCat, newMemTitle, newMemContent)
                                newMemTitle = ""
                                newMemContent = ""
                            }
                        },
                        modifier = Modifier.testTag("add_memory_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Save Locally")
                    }
                }
            }
        }

        items(memories, key = { it.id }) { mem ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("[${mem.category}] ${mem.title}", style = MaterialTheme.typography.labelLarge)
                        Text(mem.content, style = MaterialTheme.typography.bodyMedium)
                    }
                    IconButton(onClick = { onDeleteMemory(mem.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete memory")
                    }
                }
            }
        }

        // Automation Rules
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Automation Rules (${automationRules.size})", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = ruleTrigger,
                        onValueChange = { ruleTrigger = it },
                        label = { Text("When I say / trigger") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = ruleAction,
                        onValueChange = { ruleAction = it },
                        label = { Text("Action sequence") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (ruleTrigger.isNotBlank() && ruleAction.isNotBlank()) {
                                onAddAutomationRule(ruleTrigger, ruleAction)
                                ruleTrigger = ""
                                ruleAction = ""
                            }
                        }
                    ) {
                        Text("Add Automation Rule")
                    }
                    automationRules.forEach { rule ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rule.triggerPhrase, style = MaterialTheme.typography.labelLarge)
                                Text(rule.actionDescription, style = MaterialTheme.typography.bodyMedium)
                            }
                            Switch(checked = rule.enabled, onCheckedChange = { onToggleAutomationRule(rule) })
                            IconButton(onClick = { onDeleteAutomationRule(rule.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete automation rule")
                            }
                        }
                    }
                }
            }
        }

        // Automatic Permission Manager
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Permission Manager", style = MaterialTheme.typography.titleLarge)
                Button(
                    onClick = onRequestRuntimePermissions,
                    modifier = Modifier.testTag("grant_all_permissions_button")
                ) {
                    Text("Request Runtime")
                }
            }
        }

        items(permissionStatuses, key = { it.id }) { perm ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (perm.isGranted) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (perm.isGranted) GuardianSafe else GuardianWarning
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(perm.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            perm.purpose,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!perm.isGranted && perm.isSpecialSystemSetting) {
                        OutlinedButton(onClick = { onOpenSpecialSetting(perm.id) }) {
                            Text("Enable")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
