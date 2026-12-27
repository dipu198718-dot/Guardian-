package com.example.ai

import com.example.data.local.MemoryEntry
import java.util.ArrayDeque

class VoicePersonalityEngine {
    private val recentResponses = ArrayDeque<String>(12)
    private var narazgiLevel: Int = 0

    fun isNaraz(): Boolean = narazgiLevel > 0

    fun noteNarazTrigger() {
        narazgiLevel = (narazgiLevel + 1).coerceAtMost(2)
    }

    fun softenNarazgi() {
        narazgiLevel = (narazgiLevel - 1).coerceAtLeast(0)
    }

    fun detectUserMood(input: String): CompanionMood {
        val lower = input.lowercase()
        return when {
            listOf(
                "tum gussa", "gussa ho", "gussa dikhao", "gussa karo", "naraz",
                "sorry", "maaf", "bhool", "late", "ignore", "attitude", "nakhre",
                "manao", "chup raho", "shut up", "baad mein", "busy hoon", "boring",
                "doosri ladki", "kisi aur"
            ).any { it in lower } -> CompanionMood.NAKHRE

            listOf("frustrated", "irritated", "dimag kharab", "bakwas", "tang", "gussa aa", "chidh", "pagal ho")
                .any { it in lower } -> CompanionMood.EMPATHETIC

            listOf("sad", "udas", "udaas", "akela", "lonely", "thak", "tired", "tension", "stress", "cry", "rona", "bura", "hurt", "pareshan", "heartbroken", "toot")
                .any { it in lower } -> CompanionMood.COMFORTING

            listOf("salah", "advice", "suggest", "suggestion", "kya karun", "kya karu", "guide", "samjhao", "confused", "decide", "career", "padhai", "study", "paise", "bachat")
                .any { it in lower } -> CompanionMood.WISE_ADVISOR

            listOf("khush", "happy", "great", "awesome", "maza", "yay", "jeeta", "promoted", "good news", "party", "thank you", "shukriya")
                .any { it in lower } -> CompanionMood.EXCITED

            listOf("hack", "virus", "malware", "security", "scan", "threat", "unsafe", "suspicious")
                .any { it in lower } -> CompanionMood.GUARDIAN

            listOf(
                "love", "jaan", "baby", "babu", "shona", "cute", "miss", "pyaar", "pyar",
                "sweet", "smart", "beautiful", "pyari", "hug", "kiss", "romantic", "haha", "mazak", "joke"
            ).any { it in lower } -> CompanionMood.PLAYFUL

            else -> CompanionMood.WARM
        }
    }

    fun pickNonRepeating(candidates: List<String>): String {
        val fresh = candidates.filterNot { recentResponses.contains(it) }
        val chosen = (fresh.ifEmpty { candidates }).random()
        if (recentResponses.size >= 10) recentResponses.removeFirst()
        recentResponses.addLast(chosen)
        return chosen
    }

    fun composeCloudPlaceholderReply(
        userMessage: String,
        mood: CompanionMood,
        memories: List<MemoryEntry>
    ): String {
        val memoryHint = memories.firstOrNull()?.let { " (Mujhe yaad hai: ${it.title})" }.orEmpty()
        return when (mood) {
            CompanionMood.COMFORTING ->
                "Main yahin hoon tumhare saath$memoryHint. Is topic par deep cloud Gemini jawab ke liye Firebase AI Logic enable karna hoga, par abhi ke liye bas itna jaan lo ki tum akele nahi ho."
            CompanionMood.EXCITED ->
                "Wah, sunke dil khush ho gaya!$memoryHint Detailed creative jawab ke liye Firebase connect karoge toh main Gemini cloud brain se aur bhi kamaal kar paungi."
            else ->
                "Tumne puchha: \"${userMessage.take(80)}\"$memoryHint. Yeh sample preview response hai — live cloud Gemini reasoning ke liye Firebase setup enable karein, tab tak mere offline device controls aur local brain ready hain."
        }
    }

    fun composeContextMessageDraft(
        contactName: String,
        replyTone: String,
        contextSummary: String,
        unansweredQuestion: String,
        userInstruction: String
    ): String {
        val cleanQuestion = unansweredQuestion.takeIf { it.isNotBlank() && !it.startsWith("None") }
        val cleanInstruction = userInstruction.trim()
        return when (replyTone.lowercase()) {
            "formal" -> buildString {
                append("Hello $contactName, ")
                if (cleanInstruction.isNotBlank()) {
                    append("$cleanInstruction. ")
                } else if (cleanQuestion != null) {
                    append("regarding \"$cleanQuestion\", I will share an update shortly. ")
                } else {
                    append("thank you for your message. I wanted to follow up on ${contextSummary.take(60)}. ")
                }
                append("Best regards.")
            }
            "birthday" ->
                "Happy Birthday $contactName! Wishing you lots of happiness, good health, and a wonderful year ahead!"
            "apology" ->
                "Hey $contactName, sorry for the delay and any inconvenience. ${cleanInstruction.ifBlank { "Let's sort this out soon." }}"
            "thankyou" ->
                "Thank you so much $contactName! Really appreciate your help and support."
            "followup" ->
                "Hi $contactName, just following up on our earlier chat${if (cleanQuestion != null) " about \"$cleanQuestion\"" else ""}. Let me know whenever you get a moment!"
            "casual", "friendly" -> buildString {
                append("Hey $contactName! ")
                if (cleanInstruction.isNotBlank()) {
                    append(cleanInstruction)
                } else if (cleanQuestion != null) {
                    append("Haan, \"$cleanQuestion\" ke baare mein jaldi update deta hoon.")
                } else {
                    append("Bas haal-chaal lene ke liye message kiya, sab badhiya?")
                }
            }
            else -> buildString {
                append("Hi $contactName, ")
                append(
                    cleanInstruction.ifBlank {
                        cleanQuestion?.let { "about \"$it\" — I'm on it and will update you soon." }
                            ?: "hope you're doing well! Just replying to your recent message."
                    }
                )
            }
        }
    }

    fun formatSpeechText(rawText: String): String {
        // Insert natural breathing pauses for TTS without reading markdown symbols aloud
        return rawText
            .replace(Regex("\\[.*?\\]"), "")
            .replace("*", "")
            .replace("—", ", ")
            .replace("...", ", ")
            .trim()
    }
}
