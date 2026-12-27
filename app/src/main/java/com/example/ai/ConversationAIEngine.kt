package com.example.ai

import com.example.data.local.ChatMessageDao
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryCategory
import com.example.data.local.SmartMemoryManager
import kotlinx.coroutines.flow.Flow

class ConversationAIEngine(
    private val aiRepository: AiRepository,
    private val chatMessageDao: ChatMessageDao,
    private val memoryManager: SmartMemoryManager
) {
    val chatMessages: Flow<List<ChatMessageEntity>> = chatMessageDao.observeAll()

    suspend fun appendUserMessage(text: String) {
        chatMessageDao.insert(
            ChatMessageEntity(
                role = "user",
                text = text.trim(),
                moodTag = "USER",
                sourceBadge = "Voice/Text"
            )
        )
        extractMemoryIfInstructed(text)
    }

    suspend fun appendAiraReply(reply: AiReply) {
        chatMessageDao.insert(
            ChatMessageEntity(
                role = "aira",
                text = reply.text,
                moodTag = reply.mood.name,
                sourceBadge = reply.brainTier.label,
                isPlaceholderCloudNotice = reply.isPlaceholderCloudNotice
            )
        )
    }

    suspend fun respondConversationally(
        userText: String,
        isNightMode: Boolean,
        aiName: String = ""
    ): AiReply {
        val recent = chatMessageDao.getRecentOnce(10)
            .reversed()
            .map { it.role to it.text }
        val memories = memoryManager.getAllMemoriesOnce()
        val reply = aiRepository.generateCompanionReply(
            userMessage = userText,
            recentHistory = recent,
            memories = memories,
            isNightMode = isNightMode,
            aiName = aiName
        )
        appendAiraReply(reply)
        return reply
    }

    suspend fun clearConversation() {
        chatMessageDao.clearAll()
    }

    private suspend fun extractMemoryIfInstructed(text: String) {
        val lower = text.lowercase()
        when {
            lower.contains("yaad rakhna") || lower.contains("remember that") || lower.contains("mera favourite") -> {
                val category = when {
                    lower.contains("song") || lower.contains("gaana") -> MemoryCategory.FAVORITE_SONG
                    lower.contains("contact") || lower.contains("mummy") || lower.contains("papa") -> MemoryCategory.FAVORITE_CONTACT
                    else -> MemoryCategory.PREFERENCE
                }
                memoryManager.rememberFact(
                    category = category,
                    title = "User Note",
                    content = text.trim()
                )
            }
        }
    }
}
