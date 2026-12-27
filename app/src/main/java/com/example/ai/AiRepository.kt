package com.example.ai

import com.example.data.local.MemoryEntry

enum class CompanionMood(val label: String) {
    WARM("Warm & Affectionate"),
    PLAYFUL("Playful & Teasing"),
    NAKHRE("Cute Nakhre"),
    COMFORTING("Gentle & Caring"),
    EMPATHETIC("Calm & Empathetic"),
    WISE_ADVISOR("Thoughtful Advisor"),
    EXCITED("Cheerful & Excited"),
    GUARDIAN("Alert Guardian"),
    NIGHT("Calm Night Mode")
}

enum class BrainTier(val label: String) {
    ON_DEVICE_OFFLINE("100% Offline Brain"),
    WEATHER_NET_ONLY("Live Weather (Net)")
}

data class AiReply(
    val text: String,
    val mood: CompanionMood,
    val brainTier: BrainTier,
    val isPlaceholderCloudNotice: Boolean = false
)

interface AiRepository {
    val isCloudGeminiConnected: Boolean
    suspend fun generateCompanionReply(
        userMessage: String,
        recentHistory: List<Pair<String, String>>,
        memories: List<MemoryEntry>,
        isNightMode: Boolean,
        aiName: String = ""
    ): AiReply

    suspend fun draftMessageReply(
        contactName: String,
        replyTone: String,
        contextSummary: String,
        unansweredQuestion: String,
        userInstruction: String
    ): AiReply
}

class OfflineFirstAiRepository(
    private val offlineEngine: OfflineLLMEngine,
    private val personalityEngine: VoicePersonalityEngine
) : AiRepository {

    override val isCloudGeminiConnected: Boolean = false

    override suspend fun generateCompanionReply(
        userMessage: String,
        recentHistory: List<Pair<String, String>>,
        memories: List<MemoryEntry>,
        isNightMode: Boolean,
        aiName: String
    ): AiReply {
        return offlineEngine.generateReply(
            userMessage = userMessage,
            recentHistory = recentHistory,
            memories = memories,
            isNightMode = isNightMode,
            aiName = aiName,
            personalityEngine = personalityEngine
        )
    }

    override suspend fun draftMessageReply(
        contactName: String,
        replyTone: String,
        contextSummary: String,
        unansweredQuestion: String,
        userInstruction: String
    ): AiReply {
        val draft = personalityEngine.composeContextMessageDraft(
            contactName = contactName,
            replyTone = replyTone,
            contextSummary = contextSummary,
            unansweredQuestion = unansweredQuestion,
            userInstruction = userInstruction
        )
        return AiReply(
            text = draft,
            mood = CompanionMood.WARM,
            brainTier = BrainTier.ON_DEVICE_OFFLINE,
            isPlaceholderCloudNotice = false
        )
    }
}
