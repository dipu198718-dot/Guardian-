package com.example.comms

import com.example.data.local.AuthorizedConversationDao
import com.example.data.local.AuthorizedConversationEntity
import kotlinx.coroutines.flow.Flow

class MessageAnalysisEngine(
    private val dao: AuthorizedConversationDao
) {
    val analyzedConversations: Flow<List<AuthorizedConversationEntity>> = dao.observeAll()

    suspend fun analyzeAndSaveAuthorizedChat(
        contactName: String,
        appName: String,
        rawConversationText: String
    ): AuthorizedConversationEntity {
        val lines = rawConversationText
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .takeLast(40)

        val recentSnippet = lines.takeLast(5).joinToString(" | ")
        val unansweredQuestion = lines.lastOrNull {
            it.contains("?") ||
                it.lowercase().contains("kab") ||
                it.lowercase().contains("kahan") ||
                it.lowercase().contains("please") ||
                it.lowercase().contains("batao")
        } ?: "None detected"

        val commitment = lines.lastOrNull {
            val l = it.lowercase()
            l.contains("kal") || l.contains("tomorrow") || l.contains("bhej") ||
                l.contains("milte") || l.contains("call") || l.contains("promise") ||
                l.contains("done") || l.contains("pahunch")
        } ?: "No explicit commitment detected"

        val topicSummary = when {
            lines.any { it.lowercase().contains("ghar") || it.lowercase().contains("reach") || it.lowercase().contains("pahunch") } ->
                "Check-in / reaching safely"
            lines.any { it.lowercase().contains("meeting") || it.lowercase().contains("office") || it.lowercase().contains("project") } ->
                "Work / schedule coordination"
            lines.any { it.lowercase().contains("birthday") || it.lowercase().contains("party") } ->
                "Celebration / wishes"
            else -> recentSnippet.take(120).ifBlank { "General personal conversation" }
        }

        val entity = AuthorizedConversationEntity(
            contactName = contactName.trim().ifEmpty { "Shared Contact" },
            appName = appName.trim().ifEmpty { "Messaging App" },
            rawExcerpt = lines.takeLast(12).joinToString("\n"),
            topicSummary = topicSummary,
            unansweredQuestion = unansweredQuestion,
            commitments = commitment
        )
        val id = dao.insert(entity)
        return entity.copy(id = id)
    }

    suspend fun findAnalyzedContext(contactQuery: String): AuthorizedConversationEntity? {
        return dao.findByContact(contactQuery.trim())
    }

    suspend fun deleteAnalyzedChat(id: Long) {
        dao.deleteById(id)
    }

    suspend fun clearAllAnalyzedChats() {
        dao.clearAll()
    }
}
