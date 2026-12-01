package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class TaskStatus {
    QUEUED, RUNNING, WAITING_APPROVAL, COMPLETED, FAILED, CANCELLED;

    companion object {
        fun safeParse(raw: String): TaskStatus =
            entries.firstOrNull { it.name == raw } ?: QUEUED
    }
}

enum class ProjectStatus {
    ACTIVE, COMPLETED, ARCHIVED;

    companion object {
        fun safeParse(raw: String): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class WorkflowStatus {
    IDLE, RUNNING, PAUSED, COMPLETED, FAILED;

    companion object {
        fun safeParse(raw: String): WorkflowStatus =
            entries.firstOrNull { it.name == raw } ?: IDLE
    }
}

enum class ProviderCategory {
    LLM, IMAGE, VIDEO, AUDIO, SEARCH, AUTOMATION, SOCIAL;

    companion object {
        fun safeParse(raw: String): ProviderCategory =
            entries.firstOrNull { it.name == raw } ?: LLM
    }
}

enum class ProviderConnectionStatus {
    CONNECTED, CONFIGURED, DISCONNECTED, ERROR;

    companion object {
        fun safeParse(raw: String): ProviderConnectionStatus =
            entries.firstOrNull { it.name == raw } ?: DISCONNECTED
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val dailyTokenLimit: Long = 100_000L,
    val monthlyBudgetUsd: Double = 25.0,
    val tokensUsedToday: Long = 0L,
    val totalRequests: Long = 0L,
    val imagesGenerated: Long = 0L,
    val emergencyStop: Boolean = false,
    val preferredModel: String = "gemini-3.8-flash",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "displayName" to displayName.ifBlank { "Nexora User" }.take(120),
        "email" to email.take(200),
        "dailyTokenLimit" to dailyTokenLimit.coerceIn(1000L, 10_000_000L),
        "monthlyBudgetUsd" to monthlyBudgetUsd.coerceIn(0.0, 100_000.0),
        "tokensUsedToday" to tokensUsedToday.coerceAtLeast(0L),
        "totalRequests" to totalRequests.coerceAtLeast(0L),
        "imagesGenerated" to imagesGenerated.coerceAtLeast(0L),
        "emergencyStop" to emergencyStop,
        "preferredModel" to preferredModel.ifBlank { "gemini-3.8-flash" }.take(80),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class NexoraProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val department: String = "",
    val summary: String = "",
    val agentName: String = "",
    val status: String = ProjectStatus.ACTIVE.name,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "title" to title.ifBlank { "Untitled Project" }.take(160),
        "department" to department.ifBlank { "General" }.take(80),
        "summary" to summary.take(4000),
        "agentName" to agentName.ifBlank { "CEO Orchestrator" }.take(100),
        "status" to ProjectStatus.safeParse(status).name,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AgentTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val prompt: String = "",
    val category: String = "",
    val assignedAgentId: String = "",
    val assignedAgentName: String = "",
    val modelUsed: String = "gemini-3.8-flash",
    val status: String = TaskStatus.QUEUED.name,
    val planSteps: List<String> = emptyList(),
    val resultContent: String = "",
    val requiresApproval: Boolean = false,
    val tokensEstimated: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "title" to title.ifBlank { "AI Task" }.take(200),
        "prompt" to prompt.ifBlank { "Execute task" }.take(8000),
        "category" to category.ifBlank { "General" }.take(80),
        "assignedAgentId" to assignedAgentId.ifBlank { "ceo_orchestrator" }.take(80),
        "assignedAgentName" to assignedAgentName.ifBlank { "CEO Orchestrator" }.take(120),
        "modelUsed" to modelUsed.ifBlank { "gemini-3.8-flash" }.take(80),
        "status" to TaskStatus.safeParse(status).name,
        "planSteps" to planSteps.take(15).map { it.take(500) },
        "resultContent" to resultContent.take(60000),
        "requiresApproval" to requiresApproval,
        "tokensEstimated" to tokensEstimated.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val agentId: String = "ceo_orchestrator",
    val agentName: String = "CEO Orchestrator",
    val lastMessage: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "title" to title.ifBlank { "New Conversation" }.take(160),
        "agentId" to agentId.ifBlank { "ceo_orchestrator" }.take(80),
        "agentName" to agentName.ifBlank { "CEO Orchestrator" }.take(120),
        "lastMessage" to lastMessage.take(2000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val agentName: String = "CEO Orchestrator",
    val content: String = "",
    val modelUsed: String = "gemini-3.8-flash",
    val createdAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "role" to if (role in listOf("user", "model", "system")) role else "user",
        "agentName" to agentName.ifBlank { "CEO Orchestrator" }.take(120),
        "content" to content.ifBlank { " " }.take(40000),
        "modelUsed" to modelUsed.ifBlank { "gemini-3.8-flash" }.take(80),
        "createdAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Workflow(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val triggerType: String = "MANUAL",
    val steps: List<String> = emptyList(),
    val status: String = WorkflowStatus.IDLE.name,
    val runCount: Long = 0L,
    val lastRunLog: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.ifBlank { "Untitled Workflow" }.take(160),
        "description" to description.take(2000),
        "triggerType" to triggerType.ifBlank { "MANUAL" }.take(80),
        "steps" to steps.take(20).map { it.take(500) },
        "status" to WorkflowStatus.safeParse(status).name,
        "runCount" to runCount.coerceAtLeast(0L),
        "lastRunLog" to lastRunLog.take(8000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class KnowledgeEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "General",
    val content: String = "",
    val tags: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "title" to title.ifBlank { "Untitled Note" }.take(180),
        "category" to category.ifBlank { "General" }.take(80),
        "content" to content.ifBlank { " " }.take(30000),
        "tags" to tags.take(10).map { it.take(60) },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ProviderConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = ProviderCategory.LLM.name,
    val endpointUrl: String = "",
    val selectedModel: String = "",
    val status: String = ProviderConnectionStatus.DISCONNECTED.name,
    val lastCheckedNote: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.ifBlank { "Provider" }.take(120),
        "category" to ProviderCategory.safeParse(category).name,
        "endpointUrl" to endpointUrl.take(500),
        "selectedModel" to selectedModel.take(120),
        "status" to ProviderConnectionStatus.safeParse(status).name,
        "lastCheckedNote" to lastCheckedNote.take(1000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
