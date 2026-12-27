package com.example.control

import android.content.Intent
import com.example.ai.CompanionMood
import com.example.ai.ConversationAIEngine
import com.example.comms.CallLookupOutcome
import com.example.comms.MessagingAppTarget
import com.example.comms.NotificationVault
import com.example.comms.PendingMessageDraft
import com.example.comms.SmartCallingEngine
import com.example.comms.SmartMessagingEngine
import com.example.media.LocalMusicPlayerEngine
import com.example.media.LocalSong
import com.example.security.CyberSecurityEngine
import com.example.security.DeviceSecurityReport
import com.example.weather.WeatherRepository
import com.example.weather.WeatherResult

sealed interface PendingConfirmation {
    data class CallConfirmation(val displayName: String, val phoneNumber: String) : PendingConfirmation
    data class MessageConfirmation(val draft: PendingMessageDraft) : PendingConfirmation
    data class CallDisambiguation(val query: String, val options: List<Pair<String, String>>) : PendingConfirmation
    data class SongDisambiguation(val query: String, val songs: List<LocalSong>) : PendingConfirmation
}

data class CommandExecutionReport(
    val spokenReply: String,
    val mood: CompanionMood = CompanionMood.WARM,
    val executedSteps: List<String> = emptyList(),
    val pendingConfirmation: PendingConfirmation? = null,
    val specialSettingsIntent: Intent? = null,
    val triggerScreenshotConsent: Boolean = false,
    val latestSecurityReport: DeviceSecurityReport? = null,
    val isCriticalSecurityAlert: Boolean = false,
    val isPlaceholderCloudNotice: Boolean = false
)

class VoiceCommandRouter(
    private val deviceControl: DeviceControlEngine,
    private val musicEngine: LocalMusicPlayerEngine,
    private val securityEngine: CyberSecurityEngine,
    private val weatherRepository: WeatherRepository,
    private val callingEngine: SmartCallingEngine,
    private val messagingEngine: SmartMessagingEngine,
    private val conversationEngine: ConversationAIEngine
) {
    suspend fun processInput(
        rawInput: String,
        pending: PendingConfirmation?,
        isNightMode: Boolean = false,
        aiName: String = "",
        onToggleNightMode: (Boolean) -> Unit = {},
        onUpdateAiName: (String) -> Unit = {},
        onUpdateWeatherSchedule: (Boolean?, Int?, Int?) -> Unit = { _, _, _ -> }
    ): CommandExecutionReport {
        val text = rawInput.trim()
        val lower = text.lowercase()

        // 1. Handle active confirmation replies ("haan bhej do", "call karo", "cancel")
        if (pending != null) {
            if (isAffirmative(lower)) {
                return executeConfirmedAction(pending)
            } else if (isNegative(lower)) {
                return CommandExecutionReport(
                    spokenReply = "Theek hai, cancel kar diya. Bina tumhari marzi ke kuch nahi bhejungi ya call karungi.",
                    mood = if (isNightMode) CompanionMood.NIGHT else CompanionMood.WARM
                )
            }
        }

        // 1b. Night Mode voice controls
        if (lower.contains("night mode")) {
            val turnOff = lower.contains("off") || lower.contains("band")
            onToggleNightMode(!turnOff)
            return CommandExecutionReport(
                spokenReply = if (!turnOff) {
                    "Night Mode on kar diya hai. Screen soft ho gayi hai aur main dheere se baat karungi."
                } else {
                    "Night Mode band kar diya hai. Normal bright mode active hai."
                },
                mood = if (!turnOff) CompanionMood.NIGHT else CompanionMood.WARM,
                executedSteps = listOf(if (!turnOff) "Night Mode ON" else "Night Mode OFF")
            )
        }

        // 1c. Voice command to set/change AI companion name
        extractCustomAiName(text)?.let { chosenName ->
            onUpdateAiName(chosenName)
            return CommandExecutionReport(
                spokenReply = "Done! Ab se mera naam $chosenName hai. Tumne khud yeh naam diya hai — sunke bahut accha laga!",
                mood = if (isNightMode) CompanionMood.NIGHT else CompanionMood.EXCITED,
                executedSteps = listOf("AI Name set to $chosenName")
            )
        }

        // 1d. Timed Weather Briefing voice configuration ("subah 7 baje weather batana", "weather briefing band karo")
        if ((lower.contains("weather") || lower.contains("mausam")) &&
            (lower.contains("baje") || lower.contains("briefing") || lower.contains("schedule") || lower.contains("time par") || lower.contains("time pe"))
        ) {
            if (lower.contains("band") || lower.contains("off")) {
                onUpdateWeatherSchedule(false, null, null)
                return CommandExecutionReport(
                    spokenReply = "Theek hai, timed weather voice briefing band kar di hai.",
                    mood = if (isNightMode) CompanionMood.NIGHT else CompanionMood.WARM,
                    executedSteps = listOf("Timed Weather Briefing OFF")
                )
            }
            val parsedHour = Regex("(\\d{1,2})").find(lower)?.groupValues?.get(1)?.toIntOrNull()
            if (parsedHour != null && parsedHour in 1..23) {
                val isEvening = lower.contains("shaam") || lower.contains("evening") || lower.contains("raat") || lower.contains("pm") || parsedHour >= 13
                if (isEvening) {
                    val h24 = if (parsedHour < 12) parsedHour + 12 else parsedHour
                    val clamped = h24.coerceIn(16, 22)
                    onUpdateWeatherSchedule(true, null, clamped)
                    val display12 = if (clamped > 12) clamped - 12 else clamped
                    return CommandExecutionReport(
                        spokenReply = "Done! Ab roz shaam $display12 baje main khud bolkar weather report bataungi.",
                        mood = if (isNightMode) CompanionMood.NIGHT else CompanionMood.WARM,
                        executedSteps = listOf("Evening Weather Briefing set to $clamped:00")
                    )
                } else {
                    val clamped = parsedHour.coerceIn(5, 11)
                    onUpdateWeatherSchedule(true, clamped, null)
                    return CommandExecutionReport(
                        spokenReply = "Done! Ab roz subah $clamped baje main khud bolkar weather report sunaungi.",
                        mood = if (isNightMode) CompanionMood.NIGHT else CompanionMood.WARM,
                        executedSteps = listOf("Morning Weather Briefing set to $clamped:00 AM")
                    )
                }
            }
            if (lower.contains("on") || lower.contains("chalu")) {
                onUpdateWeatherSchedule(true, null, null)
                return CommandExecutionReport(
                    spokenReply = "Timed weather voice briefing chalu kar di hai! Main time par mausam bolkar bataungi.",
                    mood = if (isNightMode) CompanionMood.NIGHT else CompanionMood.WARM,
                    executedSteps = listOf("Timed Weather Briefing ON")
                )
            }
        }

        // 2. Check if user explicitly asks to read last notification content
        if (lower.contains("message padho") || lower.contains("notification padho") || lower.contains("read message")) {
            val latest = NotificationVault.latestNotification.value
            return if (latest != null) {
                CommandExecutionReport(
                    spokenReply = "${latest.appName} par ${latest.sender.ifBlank { "kisi" }} ka message hai: ${latest.bodyText.ifBlank { "Preview available nahi hai" }}.",
                    mood = if (isNightMode) CompanionMood.NIGHT else CompanionMood.WARM,
                    executedSteps = listOf("Read authorized notification on user command")
                )
            } else {
                CommandExecutionReport(
                    spokenReply = "Abhi koi naya unread message notification saved nahi hai.",
                    mood = if (isNightMode) CompanionMood.NIGHT else CompanionMood.WARM
                )
            }
        }

        // 3. Split multi-step compound commands so we understand BOTH conversational/emotional parts AND actions
        val clauses = splitCompoundClauses(text)
        if (clauses.size > 1) {
            val stepLogs = mutableListOf<String>()
            val replyParts = mutableListOf<String>()
            val unmatchedClauses = mutableListOf<String>()
            var pendingOut: PendingConfirmation? = null
            var intentOut: Intent? = null
            var screenshotOut = false
            var securityOut: DeviceSecurityReport? = null
            var criticalAlert = false

            for (clause in clauses) {
                val single = routeSingleClause(clause)
                if (single != null) {
                    stepLogs.addAll(single.executedSteps)
                    replyParts.add(single.spokenReply)
                    if (single.pendingConfirmation != null) pendingOut = single.pendingConfirmation
                    if (single.specialSettingsIntent != null) intentOut = single.specialSettingsIntent
                    if (single.triggerScreenshotConsent) screenshotOut = true
                    if (single.latestSecurityReport != null) securityOut = single.latestSecurityReport
                    if (single.isCriticalSecurityAlert) criticalAlert = true
                } else {
                    unmatchedClauses.add(clause)
                }
            }

            if (replyParts.isNotEmpty()) {
                val convReply = if (unmatchedClauses.isNotEmpty()) {
                    conversationEngine.respondConversationally(
                        userText = unmatchedClauses.joinToString(" aur "),
                        isNightMode = isNightMode,
                        aiName = aiName
                    )
                } else {
                    null
                }
                val combinedReply = if (convReply != null) {
                    "${convReply.text} ${replyParts.joinToString(" ")}"
                } else {
                    replyParts.joinToString(" ")
                }
                val resolvedMood = when {
                    criticalAlert -> CompanionMood.GUARDIAN
                    convReply != null -> convReply.mood
                    isNightMode -> CompanionMood.NIGHT
                    else -> CompanionMood.WARM
                }
                return CommandExecutionReport(
                    spokenReply = combinedReply,
                    mood = resolvedMood,
                    executedSteps = stepLogs,
                    pendingConfirmation = pendingOut,
                    specialSettingsIntent = intentOut,
                    triggerScreenshotConsent = screenshotOut,
                    latestSecurityReport = securityOut,
                    isCriticalSecurityAlert = criticalAlert
                )
            }
        }

        // 4. Single command routing
        val singleResult = routeSingleClause(text)
        if (singleResult != null) return singleResult

        // 5. 100% Offline Conversational fallback
        val aiReply = conversationEngine.respondConversationally(
            userText = text,
            isNightMode = isNightMode,
            aiName = aiName
        )
        return CommandExecutionReport(
            spokenReply = aiReply.text,
            mood = aiReply.mood,
            isPlaceholderCloudNotice = false
        )
    }

    private suspend fun routeSingleClause(clause: String): CommandExecutionReport? {
        val lower = clause.lowercase().trim()

        // --- SECURITY AUDIT ---
        if (lower.contains("security") || lower.contains("virus") || lower.contains("malware") || lower.contains("scan") || lower.contains("suraksha")) {
            val report = securityEngine.runFullDeviceAudit()
            val critical = report.overallRiskScore >= 65
            val reply = buildString {
                append("Device security audit complete. Risk Score ${report.overallRiskScore}/100 (${report.riskLevel}). ")
                append("${report.auditedAppsCount} apps check kiye, ${report.flaggedApps.size} apps mein high permissions mili. ")
                append(report.recommendations.firstOrNull().orEmpty())
            }
            return CommandExecutionReport(
                spokenReply = reply,
                mood = CompanionMood.GUARDIAN,
                executedSteps = listOf("Cyber Security scan: Risk ${report.overallRiskScore}/100"),
                latestSecurityReport = report,
                isCriticalSecurityAlert = critical
            )
        }

        // --- WEATHER ---
        if (lower.contains("mausam") || lower.contains("weather") || lower.contains("barish") || lower.contains("rain") || lower.contains("temperature")) {
            return when (val res = weatherRepository.fetchWeather()) {
                is WeatherResult.Live -> {
                    val w = res.weather
                    val text = if (lower.contains("kal") || lower.contains("tomorrow") || lower.contains("barish")) {
                        "${w.locationLabel} mein abhi ${"%.0f".format(w.temperatureC)}°C (${w.conditionText}) hai. ${w.tomorrowSummary}"
                    } else {
                        "${w.locationLabel} mein abhi temperature ${"%.0f".format(w.temperatureC)}°C hai, mausam ${w.conditionText} aur barish ke ${w.rainProbabilityPercent}% chances hain."
                    }
                    CommandExecutionReport(text, CompanionMood.WARM, listOf("Fetched live weather for ${w.locationLabel}"))
                }
                is WeatherResult.OfflineCached -> {
                    val w = res.weather
                    CommandExecutionReport(
                        "Internet offline hai, par ${res.formattedTime} ki cached report ke mutabik ${w.locationLabel} mein ${"%.0f".format(w.temperatureC)}°C (${w.conditionText}) aur ${w.rainProbabilityPercent}% rain chance tha.",
                        CompanionMood.WARM,
                        listOf("Returned cached offline weather (${res.formattedTime})")
                    )
                }
                is WeatherResult.Unavailable -> CommandExecutionReport(
                    res.reason,
                    CompanionMood.WARM,
                    listOf("Weather check blocked: ${res.reason}")
                )
            }
        }

        // --- LOCAL MUSIC PLAYER ---
        if (lower.contains("agla gaana") || lower.contains("next song")) {
            val msg = musicEngine.next()
            return CommandExecutionReport(msg, CompanionMood.PLAYFUL, listOf("Next local track"))
        }
        if (lower.contains("pichhla gaana") || lower.contains("previous song")) {
            val msg = musicEngine.previous()
            return CommandExecutionReport(msg, CompanionMood.WARM, listOf("Previous local track"))
        }
        if (lower.contains("music pause") || lower.contains("gaana roko")) {
            musicEngine.pause()
            return CommandExecutionReport("Music pause kar diya hai.", CompanionMood.WARM, listOf("Paused local music"))
        }
        if (lower.contains("music resume") || lower.contains("gaana dobara chalao")) {
            musicEngine.resume()
            return CommandExecutionReport("Music wapas chala diya!", CompanionMood.EXCITED, listOf("Resumed local music"))
        }
        if (lower.contains("music band") || lower.contains("stop music")) {
            val msg = musicEngine.stop()
            return CommandExecutionReport(msg, CompanionMood.WARM, listOf("Stopped local music"))
        }
        if (lower.contains("kitne gaane") || lower.contains("kaun-kaun se gaane") || lower.contains("kaun se gaane")) {
            val songs = musicEngine.refreshLibrary()
            val reply = if (songs.isEmpty()) {
                "Tumhare phone mein abhi koi local music file scan nahi hui (Audio permission check karein)."
            } else {
                val sample = songs.take(5).joinToString(", ") { it.title }
                "Tumhare phone mein total ${songs.size} offline songs saved hain. Kuch tracks: $sample."
            }
            return CommandExecutionReport(reply, CompanionMood.WARM, listOf("Scanned ${songs.size} local tracks"))
        }
        if (lower.contains("music chalao") || lower.contains("gaana chalao") || lower.contains("gaane chalao") || lower.contains("song chalao") || lower.contains("songs chalao") || lower.startsWith("play ")) {
            val query = lower
                .replace("mere phone mein saved", "")
                .replace("mere phone mein", "")
                .replace("ke gaane chalao", "")
                .replace("gaane chalao", "")
                .replace("gaana chalao", "")
                .replace("songs chalao", "")
                .replace("song chalao", "")
                .replace("music chalao", "")
                .replace("chalao", "")
                .replace("play ", "")
                .trim()
            val (reply, matches) = musicEngine.playByVoiceQuery(query)
            val disambig = if (reply.contains("Kaunsa wala chalana hai") && matches.size > 1) {
                PendingConfirmation.SongDisambiguation(query, matches)
            } else null
            return CommandExecutionReport(
                spokenReply = reply,
                mood = CompanionMood.PLAYFUL,
                executedSteps = listOf("Local music search: \"$query\""),
                pendingConfirmation = disambig
            )
        }

        // --- SMART CALLING ---
        if (lower.contains("call karo") || lower.contains("phone lagao") || lower.startsWith("call ")) {
            val targetName = extractTargetEntity(clause, listOf("ko call karo", "ko phone lagao", "call karo", "phone lagao", "call "))
            return when (val lookup = callingEngine.lookupContactOrNumber(targetName)) {
                is CallLookupOutcome.ContactsPermissionMissing -> CommandExecutionReport(
                    "Contacts padhne ki permission chahiye taaki main $targetName ko dhundh sakun.",
                    CompanionMood.WARM
                )
                is CallLookupOutcome.DirectNumber -> CommandExecutionReport(
                    spokenReply = "${lookup.number} par call lagane ke liye confirm karo — Haan bol do ya Confirm tap karo.",
                    pendingConfirmation = PendingConfirmation.CallConfirmation(lookup.number, lookup.number),
                    executedSteps = listOf("Prepared call to ${lookup.number} (awaiting confirmation)")
                )
                is CallLookupOutcome.SingleMatch -> CommandExecutionReport(
                    spokenReply = "${lookup.contact.displayName} (${lookup.contact.phoneNumber}) ko call lagane ke liye confirm karo?",
                    pendingConfirmation = PendingConfirmation.CallConfirmation(
                        lookup.contact.displayName,
                        lookup.contact.phoneNumber
                    ),
                    executedSteps = listOf("Found contact ${lookup.contact.displayName} (awaiting confirmation)")
                )
                is CallLookupOutcome.MultipleMatches -> {
                    val names = lookup.matches.joinToString(", ") { "${it.displayName} (${it.phoneNumber})" }
                    CommandExecutionReport(
                        spokenReply = "\"${lookup.query}\" naam se kai contacts hain: $names. Kisko call karna hai?",
                        pendingConfirmation = PendingConfirmation.CallDisambiguation(
                            lookup.query,
                            lookup.matches.map { it.displayName to it.phoneNumber }
                        )
                    )
                }
                is CallLookupOutcome.NotFound -> CommandExecutionReport(
                    "\"${lookup.query}\" naam ka koi contact nahi mila. Naam ya number dobara batao?",
                    CompanionMood.WARM
                )
            }
        }

        // --- SMART MESSAGING ---
        if (lower.contains("message bhejo") || lower.contains("reply kar") || lower.contains("reply taiyar") || lower.contains("bata do ki")) {
            val targetApp = when {
                lower.contains("whatsapp") -> MessagingAppTarget.WHATSAPP
                lower.contains("telegram") -> MessagingAppTarget.TELEGRAM
                lower.contains("sms") -> MessagingAppTarget.SMS
                else -> MessagingAppTarget.WHATSAPP
            }
            val contact = extractMessageContact(clause)
            val draft = messagingEngine.prepareDraft(
                contactQuery = contact,
                targetApp = targetApp,
                replyTone = "friendly",
                userInstruction = clause
            )
            return CommandExecutionReport(
                spokenReply = "${draft.contactName} ke liye ${targetApp.displayName} message ready hai: \"${draft.messageBody}\". Kya bhej doon?",
                mood = CompanionMood.WARM,
                executedSteps = listOf("Prepared ${targetApp.displayName} draft for ${draft.contactName}"),
                pendingConfirmation = PendingConfirmation.MessageConfirmation(draft)
            )
        }

        // --- DEVICE CONTROLS ---
        if (lower.contains("volume")) {
            val pct = Regex("(\\d{1,3})").find(lower)?.groupValues?.get(1)?.toIntOrNull()
            val res = when {
                pct != null -> deviceControl.adjustVolume(percent = pct)
                lower.contains("badha") || lower.contains("up") || lower.contains("zyada") ->
                    deviceControl.adjustVolume(deltaSteps = 2)
                lower.contains("kam") || lower.contains("down") || lower.contains("slow") ->
                    deviceControl.adjustVolume(deltaSteps = -2)
                else -> deviceControl.adjustVolume(deltaSteps = 0)
            }
            return CommandExecutionReport(res.message, CompanionMood.WARM, listOf(res.message))
        }

        if (lower.contains("brightness")) {
            val pct = Regex("(\\d{1,3})").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 50
            val res = deviceControl.setBrightnessPercent(pct)
            return CommandExecutionReport(
                spokenReply = res.message,
                executedSteps = listOf(res.message),
                specialSettingsIntent = res.requiresSpecialPermissionIntent
            )
        }

        if (lower.contains("flashlight") || lower.contains("torch")) {
            val turnOn = !lower.contains("off") && !lower.contains("band")
            val res = deviceControl.setFlashlight(turnOn)
            return CommandExecutionReport(res.message, CompanionMood.WARM, listOf(res.message))
        }

        if (lower.contains("screenshot")) {
            val res = deviceControl.requestScreenshotWithConsent()
            return CommandExecutionReport(
                spokenReply = res.message,
                executedSteps = listOf("Requested Android MediaProjection screenshot consent"),
                triggerScreenshotConsent = true
            )
        }

        if (lower.contains("wi-fi") || lower.contains("wifi")) {
            val res = deviceControl.openWifiSettings()
            return CommandExecutionReport(res.message, CompanionMood.WARM, listOf(res.message))
        }
        if (lower.contains("hotspot")) {
            val res = deviceControl.openHotspotSettings()
            return CommandExecutionReport(res.message, CompanionMood.WARM, listOf(res.message))
        }
        if (lower.contains("bluetooth")) {
            val res = deviceControl.openBluetoothSettings()
            return CommandExecutionReport(res.message, CompanionMood.WARM, listOf(res.message))
        }
        if (lower.contains("alarm")) {
            val parsedHour = Regex("(\\d{1,2})").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 7
            val isPm = lower.contains("shaam") || lower.contains("raat") || lower.contains("pm")
            val hour24 = if (isPm && parsedHour < 12) parsedHour + 12 else parsedHour
            val res = deviceControl.setAlarm(hour24, 0)
            return CommandExecutionReport(res.message, CompanionMood.WARM, listOf(res.message))
        }
        if (lower.contains("timer")) {
            val mins = Regex("(\\d{1,3})").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 5
            val res = deviceControl.setTimer(mins * 60)
            return CommandExecutionReport(res.message, CompanionMood.WARM, listOf(res.message))
        }
        if (lower.contains("battery")) {
            val msg = deviceControl.getBatteryReport()
            return CommandExecutionReport(msg, CompanionMood.WARM, listOf(msg))
        }
        if (lower.contains("date") || lower.contains("time") || lower.contains("tareekh") || lower.contains("samay") || lower.contains("kitne baje")) {
            val msg = deviceControl.getDateTimeReport()
            return CommandExecutionReport(msg, CompanionMood.WARM, listOf(msg))
        }
        if (lower.contains("settings kholo")) {
            val res = deviceControl.openMainSettings()
            return CommandExecutionReport(res.message, CompanionMood.WARM, listOf(res.message))
        }
        if (lower.contains("kholo") || lower.startsWith("open ")) {
            val appName = extractTargetEntity(clause, listOf("kholo", "open "))
            val res = deviceControl.openAppByName(appName)
            return CommandExecutionReport(res.message, CompanionMood.WARM, listOf(res.message))
        }

        return null
    }

    private fun executeConfirmedAction(pending: PendingConfirmation): CommandExecutionReport {
        return when (pending) {
            is PendingConfirmation.CallConfirmation -> {
                val (ok, msg) = callingEngine.placeCall(pending.phoneNumber)
                CommandExecutionReport(
                    spokenReply = msg,
                    executedSteps = listOf(if (ok) "Call initiated to ${pending.displayName}" else msg)
                )
            }
            is PendingConfirmation.MessageConfirmation -> {
                val (ok, msg) = messagingEngine.dispatchConfirmedDraft(pending.draft)
                CommandExecutionReport(
                    spokenReply = msg,
                    executedSteps = listOf(if (ok) "Message intent opened for ${pending.draft.contactName}" else msg)
                )
            }
            is PendingConfirmation.CallDisambiguation -> {
                val first = pending.options.firstOrNull()
                if (first != null) {
                    val (ok, msg) = callingEngine.placeCall(first.second)
                    CommandExecutionReport(msg, executedSteps = listOf(if (ok) "Called ${first.first}" else msg))
                } else {
                    CommandExecutionReport("Contact select nahi ho paya.")
                }
            }
            is PendingConfirmation.SongDisambiguation -> {
                val first = pending.songs.firstOrNull()
                if (first != null) {
                    musicEngine.playSong(first, pending.songs)
                    CommandExecutionReport("Chalo, \"${first.title}\" chala diya!", CompanionMood.EXCITED)
                } else {
                    CommandExecutionReport("Song select nahi ho paya.")
                }
            }
        }
    }

    private fun splitCompoundClauses(input: String): List<String> {
        val parts = input.split(Regex("\\s+(?:aur|and|then)\\s+|,\\s*", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        // Keep together if second half is just "problem ho to batao" following security check
        if (parts.size == 2 && parts[1].lowercase().contains("problem ho to batao")) {
            return listOf(parts[0])
        }
        return parts
    }

    private fun extractTargetEntity(clause: String, markers: List<String>): String {
        var result = clause
        for (m in markers) {
            result = result.replace(m, "", ignoreCase = true)
        }
        return result.trim()
    }

    private fun extractMessageContact(clause: String): String {
        val words = clause.trim().split(Regex("\\s+"))
        val koIndex = words.indexOfFirst { it.equals("ko", ignoreCase = true) || it.equals("ki", ignoreCase = true) }
        return if (koIndex > 0) words[koIndex - 1] else words.firstOrNull().orEmpty()
    }

    private fun isAffirmative(lower: String): Boolean {
        return listOf("haan", "ha", "yes", "bhej do", "kar do", "confirm", "ok", "theek hai", "bilkul")
            .any { lower == it || lower.startsWith("$it ") || lower.contains(" $it") }
    }

    private fun isNegative(lower: String): Boolean {
        return listOf("nahi", "na", "no", "cancel", "mat bhejo", "ruko", "stop")
            .any { lower == it || lower.startsWith("$it ") }
    }

    private fun extractCustomAiName(raw: String): String? {
        val patterns = listOf(
            Regex("(?:apna|tumhara|tera)\\s+(?:naam|name)\\s+([\\p{L}0-9 _.-]{2,24}?)(?:\\s+(?:rakh\\s*lo|rakho|rakhna|hai|hoga|rakhta|rakhti|kar\\s*do))?$", RegexOption.IGNORE_CASE),
            Regex("(?:name yourself|call yourself|your name is|set ai name(?: to)?)\\s+([\\p{L}0-9 _.-]{2,24})$", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val match = regex.find(raw.trim()) ?: continue
            val candidate = match.groupValues[1].trim()
                .replace(Regex("^(?:ko|to|as)\\s+", RegexOption.IGNORE_CASE), "")
                .trim()
            if (candidate.isNotBlank() && !candidate.equals("kya", ignoreCase = true) && !candidate.equals("what", ignoreCase = true)) {
                return candidate.replaceFirstChar { it.uppercase() }
            }
        }
        return null
    }
}
