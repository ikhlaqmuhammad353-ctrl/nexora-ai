package com.example.data.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.domain.model.AgentDepartment
import com.example.domain.model.AgentModelConfig
import com.example.domain.model.SpecialistAgent
import java.util.Calendar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class TaskRecurrence(val label: String) {
    NONE("One-time"),
    DAILY("Daily"),
    WEEKDAYS("Weekdays"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly");

    companion object {
        fun safeParse(raw: String): TaskRecurrence =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: NONE
    }
}

data class ChecklistSubItem(
    val done: Boolean,
    val label: String
)

class LocalDataRepository(private val dao: NexoraDao) {

    fun observeCachedTasks(userId: String): Flow<List<CachedTaskEntity>> =
        dao.observeCachedTasks(userId)

    fun observeCachedProjects(userId: String): Flow<List<CachedProjectEntity>> =
        dao.observeCachedProjects(userId)

    fun observeCachedKnowledge(userId: String): Flow<List<CachedKnowledgeEntity>> =
        dao.observeCachedKnowledge(userId)

    fun searchCachedKnowledge(userId: String, query: String): Flow<List<CachedKnowledgeEntity>> =
        dao.searchCachedKnowledge(userId, query)

    fun observeOfflineCommands(userId: String): Flow<List<OfflineCommandEntity>> =
        dao.observeOfflineCommands(userId)

    fun observeScheduledTasks(userId: String): Flow<List<ScheduledTaskEntity>> =
        dao.observeScheduledTasks(userId)

    suspend fun upsertScheduledTask(task: ScheduledTaskEntity): Long =
        dao.upsertScheduledTask(task.copy(updatedAtMillis = System.currentTimeMillis()))

    suspend fun deleteScheduledTask(taskId: Long) {
        dao.deleteScheduledTask(taskId)
    }

    fun observeCustomAgents(userId: String): Flow<List<SpecialistAgent>> =
        dao.observeCustomAgents(userId).map { list ->
            list.map { it.toSpecialistAgent() }
        }

    suspend fun upsertCustomAgent(userId: String, agent: SpecialistAgent) {
        dao.upsertCustomAgent(
            CustomAgentEntity(
                id = agent.id,
                userId = userId,
                name = agent.name.trim(),
                roleTitle = agent.roleTitle.trim(),
                departmentName = agent.department.name,
                instructions = agent.instructions.trim(),
                capabilitiesCsv = agent.capabilities.joinToString(","),
                toolsCsv = agent.tools.joinToString(","),
                preferredModel = agent.preferredModel,
                requiresApprovalForExternal = agent.requiresApprovalForExternal
            )
        )
    }

    suspend fun deleteCustomAgent(agentId: String) {
        dao.deleteCustomAgent(agentId)
    }

    suspend fun cacheTasks(items: List<CachedTaskEntity>) {
        if (items.isNotEmpty()) {
            dao.upsertTasks(items)
        }
    }

    suspend fun cacheProjects(items: List<CachedProjectEntity>) {
        if (items.isNotEmpty()) {
            dao.upsertProjects(items)
        }
    }

    suspend fun cacheKnowledge(items: List<CachedKnowledgeEntity>) {
        if (items.isNotEmpty()) {
            dao.upsertKnowledge(items)
        }
    }

    suspend fun enqueueOfflineCommand(
        userId: String,
        commandText: String,
        modelName: String
    ): Long = dao.insertOfflineCommand(
        OfflineCommandEntity(
            userId = userId,
            commandText = commandText.trim(),
            modelName = modelName,
            syncStatus = "PENDING",
            createdAtMillis = System.currentTimeMillis()
        )
    )

    suspend fun deleteOfflineCommand(localId: Long) {
        dao.deleteOfflineCommand(localId)
    }

    fun observeAiCacheCount(): Flow<Int> =
        dao.observeAiCacheCount()

    suspend fun clearAiResponseCache() {
        dao.clearAllAiCache()
    }

    suspend fun clearAllUserLocalCache(userId: String) {
        dao.clearAllUserLocalData(userId)
    }

    companion object {
        fun isNetworkAvailable(context: Context): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        fun computeNextOccurrenceMillis(currentMillis: Long, recurrenceRaw: String): Long? {
            val recurrence = TaskRecurrence.safeParse(recurrenceRaw)
            if (recurrence == TaskRecurrence.NONE) return null
            val cal = Calendar.getInstance().apply { timeInMillis = currentMillis }
            when (recurrence) {
                TaskRecurrence.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
                TaskRecurrence.WEEKDAYS -> {
                    do {
                        cal.add(Calendar.DAY_OF_YEAR, 1)
                    } while (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY ||
                        cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
                    )
                }
                TaskRecurrence.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                TaskRecurrence.MONTHLY -> cal.add(Calendar.MONTH, 1)
                TaskRecurrence.NONE -> return null
            }
            return cal.timeInMillis
        }

        fun parseChecklist(serialized: String): List<ChecklistSubItem> {
            if (serialized.isBlank()) return emptyList()
            return serialized.lines()
                .mapNotNull { line ->
                    val trimmed = line.trim()
                    when {
                        trimmed.startsWith("[x] ", ignoreCase = true) ->
                            ChecklistSubItem(done = true, label = trimmed.drop(4).trim())
                        trimmed.startsWith("[ ] ") ->
                            ChecklistSubItem(done = false, label = trimmed.drop(4).trim())
                        trimmed.isNotBlank() ->
                            ChecklistSubItem(done = false, label = trimmed)
                        else -> null
                    }
                }
                .filter { it.label.isNotBlank() }
        }

        fun serializeChecklist(items: List<ChecklistSubItem>): String =
            items.filter { it.label.isNotBlank() }
                .joinToString("\n") { item ->
                    val prefix = if (item.done) "[x]" else "[ ]"
                    "$prefix ${item.label.trim()}"
                }
    }
}

private fun CustomAgentEntity.toSpecialistAgent(): SpecialistAgent {
    val dept = AgentDepartment.entries.firstOrNull { it.name == departmentName } ?: AgentDepartment.ADVISORY
    val caps = capabilitiesCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
        .ifEmpty { listOf("Custom Task Execution") }
    val tools = toolsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
        .ifEmpty { listOf("Nexora Brain") }
    return SpecialistAgent(
        id = id,
        name = name,
        roleTitle = roleTitle.ifBlank { "Custom Specialist" },
        department = dept,
        instructions = instructions,
        capabilities = caps,
        tools = tools,
        preferredModel = preferredModel,
        requiresApprovalForExternal = requiresApprovalForExternal,
        isCustom = true,
        modelConfig = AgentModelConfig(primaryModel = preferredModel)
    )
}
