package com.example.data.local

import kotlinx.coroutines.flow.Flow

object MemoryCategory {
    const val PREFERENCE = "PREFERENCE"
    const val FAVORITE_SONG = "FAVORITE_SONG"
    const val FAVORITE_CONTACT = "FAVORITE_CONTACT"
    const val CONTEXT = "CONTEXT"
    const val INSTRUCTION = "INSTRUCTION"
    const val RULE = "RULE"
}

class SmartMemoryManager(
    private val memoryDao: MemoryDao,
    private val automationRuleDao: AutomationRuleDao
) {
    val allMemories: Flow<List<MemoryEntry>> = memoryDao.observeAll()
    val allAutomationRules: Flow<List<AutomationRuleEntity>> = automationRuleDao.observeAll()

    suspend fun rememberFact(category: String, title: String, content: String): Long {
        val existing = memoryDao.getAllOnce().firstOrNull {
            it.category == category && it.title.equals(title.trim(), ignoreCase = true)
        }
        return if (existing != null) {
            val updated = existing.copy(content = content.trim(), updatedAt = System.currentTimeMillis())
            memoryDao.update(updated)
            existing.id
        } else {
            memoryDao.insert(
                MemoryEntry(
                    category = category,
                    title = title.trim(),
                    content = content.trim(),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun updateMemory(entry: MemoryEntry) {
        memoryDao.update(entry.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteMemory(id: Long) {
        memoryDao.deleteById(id)
    }

    suspend fun clearAllMemories() {
        memoryDao.clearAll()
    }

    suspend fun getAllMemoriesOnce(): List<MemoryEntry> = memoryDao.getAllOnce()

    suspend fun getFavoriteSongs(): List<MemoryEntry> =
        memoryDao.getByCategory(MemoryCategory.FAVORITE_SONG)

    suspend fun addAutomationRule(
        triggerPhrase: String,
        actionDescription: String,
        requireConfirmation: Boolean = true
    ): Long {
        return automationRuleDao.insert(
            AutomationRuleEntity(
                triggerPhrase = triggerPhrase.trim(),
                actionDescription = actionDescription.trim(),
                requireConfirmation = requireConfirmation
            )
        )
    }

    suspend fun toggleAutomationRule(rule: AutomationRuleEntity) {
        automationRuleDao.update(rule.copy(enabled = !rule.enabled))
    }

    suspend fun deleteAutomationRule(id: Long) {
        automationRuleDao.deleteById(id)
    }

    suspend fun getMemorySummaryForContext(): String {
        val items = memoryDao.getAllOnce().take(12)
        if (items.isEmpty()) return "No saved personal memories yet."
        return items.joinToString("\n") { "- [${it.category}] ${it.title}: ${it.content}" }
    }
}
