package com.example.domain.orchestrator

import android.graphics.Bitmap
import com.example.data.ai.NexoraAiService
import com.example.domain.agent.SpecialistAgentFactory
import com.example.domain.model.AgentCatalogue
import com.example.domain.model.AgentExecutionRequest
import com.example.domain.model.OrchestrationPlan
import com.example.domain.model.SpecialistAgent
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class TaskPriority(val weight: Int, val label: String) {
    URGENT(4, "Urgent"),
    HIGH(3, "High"),
    MEDIUM(2, "Medium"),
    LOW(1, "Low");

    companion object {
        fun safeParse(raw: String): TaskPriority =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: MEDIUM
    }
}

enum class SubTaskStatus {
    QUEUED,
    RUNNING,
    WAITING_APPROVAL,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class PlannedSubTaskSpec(
    val orderIndex: Int,
    val title: String,
    val instruction: String,
    val assignedAgentId: String,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val canRunInParallel: Boolean = false,
    val dependsOnOrders: List<Int> = emptyList(),
    val requiresApproval: Boolean = false,
    val recommendedModel: String = "gemini-3.8-flash"
)

data class CeoDecompositionPlan(
    val planTitle: String,
    val category: String,
    val leadAgentId: String,
    val reasoning: String,
    val subTasks: List<PlannedSubTaskSpec>
)

data class OrchestratedSubTask(
    val id: String = UUID.randomUUID().toString(),
    val orderIndex: Int,
    val title: String,
    val instruction: String,
    val assignedAgent: SpecialistAgent,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val canRunInParallel: Boolean = false,
    val dependsOnOrders: List<Int> = emptyList(),
    val recommendedModel: String = assignedAgent.preferredModel,
    val requiresApproval: Boolean = false,
    val status: SubTaskStatus = SubTaskStatus.QUEUED,
    val output: String = "",
    val errorMessage: String? = null,
    val attempts: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class OrchestrationQueueSnapshot(
    val rootRequest: String,
    val planTitle: String,
    val category: String,
    val leadAgent: SpecialistAgent,
    val reasoning: String,
    val subTasks: List<OrchestratedSubTask>,
    val synthesizedResult: String = "",
    val isRunning: Boolean = false
) {
    val totalCount: Int get() = subTasks.size
    val completedCount: Int get() = subTasks.count { it.status == SubTaskStatus.COMPLETED }
    val pendingCount: Int
        get() = subTasks.count {
            it.status == SubTaskStatus.QUEUED ||
                it.status == SubTaskStatus.RUNNING ||
                it.status == SubTaskStatus.WAITING_APPROVAL
        }

    fun toLegacyPlan(): OrchestrationPlan = OrchestrationPlan(
        category = category,
        selectedAgentId = leadAgent.id,
        selectedAgentName = leadAgent.name,
        title = planTitle,
        steps = subTasks.map { "[${it.assignedAgent.name} • ${it.priority.label}] ${it.title}" },
        requiresApproval = subTasks.any { it.requiresApproval && it.status == SubTaskStatus.WAITING_APPROVAL },
        recommendedModel = subTasks.firstOrNull()?.recommendedModel ?: leadAgent.preferredModel,
        reasoning = reasoning
    )
}

/**
 * Thread-safe priority & dependency-aware structured task queue used by [CEOOrchestratorAgent].
 */
class StructuredTaskQueue {
    private val mutex = Mutex()
    private val _snapshot = MutableStateFlow<OrchestrationQueueSnapshot?>(null)
    val snapshot: StateFlow<OrchestrationQueueSnapshot?> = _snapshot.asStateFlow()

    suspend fun initialize(
        rootRequest: String,
        planTitle: String,
        category: String,
        leadAgent: SpecialistAgent,
        reasoning: String,
        items: List<OrchestratedSubTask>
    ): OrchestrationQueueSnapshot = mutex.withLock {
        val sorted = items.sortedWith(
            compareBy<OrchestratedSubTask> { it.orderIndex }
                .thenByDescending { it.priority.weight }
        )
        val next = OrchestrationQueueSnapshot(
            rootRequest = rootRequest,
            planTitle = planTitle,
            category = category,
            leadAgent = leadAgent,
            reasoning = reasoning,
            subTasks = sorted,
            synthesizedResult = "",
            isRunning = false
        )
        _snapshot.value = next
        next
    }

    suspend fun nextReadyBatch(): List<OrchestratedSubTask> = mutex.withLock {
        val current = _snapshot.value ?: return@withLock emptyList()
        val completedOrders = current.subTasks
            .filter { it.status == SubTaskStatus.COMPLETED }
            .map { it.orderIndex }
            .toSet()

        val blockedOrders = current.subTasks
            .filter {
                it.status == SubTaskStatus.FAILED ||
                    it.status == SubTaskStatus.CANCELLED ||
                    it.status == SubTaskStatus.WAITING_APPROVAL
            }
            .map { it.orderIndex }
            .toSet()

        val ready = current.subTasks
            .filter { sub ->
                sub.status == SubTaskStatus.QUEUED &&
                    sub.dependsOnOrders.none { it in blockedOrders } &&
                    sub.dependsOnOrders.all { it in completedOrders }
            }
            .sortedWith(
                compareByDescending<OrchestratedSubTask> { it.priority.weight }
                    .thenBy { it.orderIndex }
            )

        if (ready.isEmpty()) return@withLock emptyList()

        // Any approval-gated step is returned individually so it transitions cleanly to WAITING_APPROVAL
        val approvalItem = ready.firstOrNull { it.requiresApproval }
        if (approvalItem != null && ready.first().id == approvalItem.id) {
            return@withLock listOf(approvalItem)
        }

        val parallelReady = ready.filter { it.canRunInParallel && !it.requiresApproval }
        return@withLock if (parallelReady.size > 1 && ready.first().canRunInParallel) {
            parallelReady
        } else {
            listOf(ready.first())
        }
    }

    suspend fun updateSubTask(
        subTaskId: String,
        transform: (OrchestratedSubTask) -> OrchestratedSubTask
    ): OrchestrationQueueSnapshot? = mutex.withLock {
        val current = _snapshot.value ?: return@withLock null
        val updated = current.copy(
            subTasks = current.subTasks.map { if (it.id == subTaskId) transform(it) else it }
        )
        _snapshot.value = updated
        updated
    }

    suspend fun setRunning(running: Boolean): OrchestrationQueueSnapshot? = mutex.withLock {
        val current = _snapshot.value ?: return@withLock null
        val updated = current.copy(isRunning = running)
        _snapshot.value = updated
        updated
    }

    suspend fun setSynthesizedResult(result: String): OrchestrationQueueSnapshot? = mutex.withLock {
        val current = _snapshot.value ?: return@withLock null
        val updated = current.copy(synthesizedResult = result, isRunning = false)
        _snapshot.value = updated
        updated
    }

    suspend fun cancelPending(): OrchestrationQueueSnapshot? = mutex.withLock {
        val current = _snapshot.value ?: return@withLock null
        val updated = current.copy(
            isRunning = false,
            subTasks = current.subTasks.map { sub ->
                if (sub.status == SubTaskStatus.QUEUED ||
                    sub.status == SubTaskStatus.RUNNING ||
                    sub.status == SubTaskStatus.WAITING_APPROVAL
                ) {
                    sub.copy(status = SubTaskStatus.CANCELLED, errorMessage = "Cancelled by user.")
                } else sub
            }
        )
        _snapshot.value = updated
        updated
    }

    fun currentSnapshot(): OrchestrationQueueSnapshot? = _snapshot.value
}

/**
 * Central CEO Orchestrator Agent that receives natural-language requests, decomposes them into
 * structured sub-tasks, assigns the best specialist agents from [AgentCatalogue], and executes
 * them through a dependency- and priority-aware [StructuredTaskQueue].
 */
class CEOOrchestratorAgent(
    private val backend: OrchestratorBackend,
    private val maxTransientRetries: Int = 1
) {
    interface OrchestratorBackend {
        suspend fun decomposeGoal(userInput: String, knowledgeContext: String): CeoDecompositionPlan
        suspend fun executeSubTask(
            subTask: OrchestratedSubTask,
            priorContext: String,
            memoryContext: String,
            attachedImage: Bitmap?,
            onPartial: (String) -> Unit
        ): String
        suspend fun synthesizeOutputs(rootGoal: String, completedSubTasks: List<OrchestratedSubTask>): String
    }

    private val queue = StructuredTaskQueue()
    val queueState: StateFlow<OrchestrationQueueSnapshot?> = queue.snapshot

    suspend fun planAndEnqueue(
        userInput: String,
        knowledgeContext: String = "",
        customAgents: List<SpecialistAgent> = emptyList()
    ): OrchestrationQueueSnapshot {
        val trimmed = userInput.trim()
        require(trimmed.isNotEmpty()) { "User input cannot be blank." }

        val plan = backend.decomposeGoal(trimmed, knowledgeContext)
        val leadAgent = AgentCatalogue.findById(plan.leadAgentId, customAgents)
        val orderedSpecs = plan.subTasks
            .sortedBy { it.orderIndex }
            .distinctBy { it.orderIndex }

        val subTasks = orderedSpecs.map { spec ->
            val specialist = AgentCatalogue.findById(spec.assignedAgentId, customAgents)
            OrchestratedSubTask(
                orderIndex = spec.orderIndex,
                title = spec.title.trim().ifBlank { "Step ${spec.orderIndex}" },
                instruction = spec.instruction.trim().ifBlank { trimmed },
                assignedAgent = specialist,
                priority = spec.priority,
                canRunInParallel = spec.canRunInParallel,
                dependsOnOrders = spec.dependsOnOrders.filter { it < spec.orderIndex },
                recommendedModel = spec.recommendedModel.ifBlank { specialist.preferredModel },
                requiresApproval = spec.requiresApproval || specialist.requiresApprovalForExternal,
                status = SubTaskStatus.QUEUED
            )
        }

        return queue.initialize(
            rootRequest = trimmed,
            planTitle = plan.planTitle.ifBlank { trimmed.take(50) },
            category = plan.category.ifBlank { leadAgent.department.label },
            leadAgent = leadAgent,
            reasoning = plan.reasoning,
            items = subTasks
        )
    }

    suspend fun executeQueue(
        memoryContext: String = "",
        attachedImage: Bitmap? = null,
        onStreamingProgress: (String) -> Unit = {},
        onSubTaskFinished: suspend (OrchestratedSubTask) -> Unit = {}
    ): OrchestrationQueueSnapshot {
        queue.setRunning(true)
        try {
            while (true) {
                val batch = queue.nextReadyBatch()
                if (batch.isEmpty()) break

                // Approval-gated items pause at WAITING_APPROVAL until explicitly approved
                val approvalItems = batch.filter { it.requiresApproval }
                if (approvalItems.isNotEmpty()) {
                    approvalItems.forEach { item ->
                        queue.updateSubTask(item.id) {
                            it.copy(
                                status = SubTaskStatus.WAITING_APPROVAL,
                                output = "Awaiting commander confirmation before ${it.assignedAgent.name} executes this step."
                            )
                        }
                    }
                    continue
                }

                val currentSnapshot = queue.currentSnapshot() ?: break
                val priorContext = buildDependencyContext(currentSnapshot.subTasks)

                coroutineScope {
                    batch.map { subTask ->
                        async {
                            runSubTaskWithRetry(
                                subTask = subTask,
                                priorContext = priorContext,
                                memoryContext = memoryContext,
                                attachedImage = if (subTask.orderIndex == 1) attachedImage else null,
                                onStreamingProgress = onStreamingProgress,
                                onSubTaskFinished = onSubTaskFinished
                            )
                        }
                    }.awaitAll()
                }
            }

            val finalSnapshot = queue.currentSnapshot()
                ?: throw IllegalStateException("Queue snapshot unavailable.")
            val completed = finalSnapshot.subTasks.filter { it.status == SubTaskStatus.COMPLETED }
            val synthesized = if (completed.isNotEmpty() && finalSnapshot.subTasks.none { it.status == SubTaskStatus.WAITING_APPROVAL }) {
                backend.synthesizeOutputs(finalSnapshot.rootRequest, completed)
            } else {
                completed.joinToString("\n\n") { "### ${it.title} (${it.assignedAgent.name})\n${it.output}" }
            }
            return queue.setSynthesizedResult(synthesized) ?: finalSnapshot
        } catch (e: CancellationException) {
            queue.cancelPending()
            throw e
        } finally {
            queue.setRunning(false)
        }
    }

    private suspend fun runSubTaskWithRetry(
        subTask: OrchestratedSubTask,
        priorContext: String,
        memoryContext: String,
        attachedImage: Bitmap?,
        onStreamingProgress: (String) -> Unit,
        onSubTaskFinished: suspend (OrchestratedSubTask) -> Unit
    ) {
        var attempt = 0
        while (attempt <= maxTransientRetries) {
            attempt += 1
            queue.updateSubTask(subTask.id) {
                it.copy(status = SubTaskStatus.RUNNING, attempts = attempt, errorMessage = null)
            }
            try {
                val result = backend.executeSubTask(
                    subTask = subTask,
                    priorContext = priorContext,
                    memoryContext = memoryContext,
                    attachedImage = attachedImage,
                    onPartial = { partial ->
                        onStreamingProgress("[${subTask.assignedAgent.name} • ${subTask.title}]\n$partial")
                    }
                )
                val updatedSnapshot = queue.updateSubTask(subTask.id) {
                    it.copy(status = SubTaskStatus.COMPLETED, output = result, errorMessage = null)
                }
                val finished = updatedSnapshot?.subTasks?.firstOrNull { it.id == subTask.id }
                if (finished != null) onSubTaskFinished(finished)
                return
            } catch (e: CancellationException) {
                queue.updateSubTask(subTask.id) {
                    it.copy(status = SubTaskStatus.CANCELLED, errorMessage = "Cancelled")
                }
                throw e
            } catch (e: Exception) {
                if (attempt > maxTransientRetries) {
                    val updatedSnapshot = queue.updateSubTask(subTask.id) {
                        it.copy(
                            status = SubTaskStatus.FAILED,
                            errorMessage = e.localizedMessage ?: "Execution error"
                        )
                    }
                    val failed = updatedSnapshot?.subTasks?.firstOrNull { it.id == subTask.id }
                    if (failed != null) onSubTaskFinished(failed)
                    return
                }
            }
        }
    }

    suspend fun approveSubTaskAndResume(
        subTaskId: String,
        memoryContext: String = "",
        onStreamingProgress: (String) -> Unit = {},
        onSubTaskFinished: suspend (OrchestratedSubTask) -> Unit = {}
    ): OrchestrationQueueSnapshot {
        queue.updateSubTask(subTaskId) {
            if (it.status == SubTaskStatus.WAITING_APPROVAL) {
                it.copy(requiresApproval = false, status = SubTaskStatus.QUEUED, output = "")
            } else it
        }
        return executeQueue(
            memoryContext = memoryContext,
            attachedImage = null,
            onStreamingProgress = onStreamingProgress,
            onSubTaskFinished = onSubTaskFinished
        )
    }

    suspend fun retrySubTaskAndResume(
        subTaskId: String,
        memoryContext: String = "",
        onStreamingProgress: (String) -> Unit = {},
        onSubTaskFinished: suspend (OrchestratedSubTask) -> Unit = {}
    ): OrchestrationQueueSnapshot {
        queue.updateSubTask(subTaskId) {
            if (it.status == SubTaskStatus.FAILED || it.status == SubTaskStatus.CANCELLED) {
                it.copy(status = SubTaskStatus.QUEUED, errorMessage = null)
            } else it
        }
        return executeQueue(
            memoryContext = memoryContext,
            attachedImage = null,
            onStreamingProgress = onStreamingProgress,
            onSubTaskFinished = onSubTaskFinished
        )
    }

    suspend fun cancelQueue() {
        queue.cancelPending()
    }

    private fun buildDependencyContext(subTasks: List<OrchestratedSubTask>): String {
        val completed = subTasks.filter { it.status == SubTaskStatus.COMPLETED && it.output.isNotBlank() }
        if (completed.isEmpty()) return ""
        return completed.joinToString("\n\n") { sub ->
            "[Step ${sub.orderIndex} • ${sub.assignedAgent.name} — ${sub.title}]\n${sub.output.take(1500)}"
        }
    }
}

class FirebaseCeoOrchestratorBackend(
    private val aiService: NexoraAiService,
    private val agentFactory: SpecialistAgentFactory = SpecialistAgentFactory(aiService)
) : CEOOrchestratorAgent.OrchestratorBackend {

    override suspend fun decomposeGoal(userInput: String, knowledgeContext: String): CeoDecompositionPlan =
        aiService.decomposeGoalForQueue(userInput, knowledgeContext)

    override suspend fun executeSubTask(
        subTask: OrchestratedSubTask,
        priorContext: String,
        memoryContext: String,
        attachedImage: Bitmap?,
        onPartial: (String) -> Unit
    ): String {
        val executableAgent = agentFactory.create(subTask.assignedAgent)
        val request = AgentExecutionRequest(
            taskId = subTask.id,
            prompt = subTask.instruction,
            memoryContext = memoryContext,
            upstreamContext = priorContext,
            modelOverride = subTask.recommendedModel,
            attachedImage = attachedImage
        )
        var latest = ""
        var failureMessage: String? = null
        executableAgent.executeStream(request).collect { result ->
            if (result.content.isNotBlank()) {
                latest = result.content
                onPartial(latest)
            }
            if (!result.isSuccess) {
                failureMessage = result.errorMessage ?: "Specialist execution failed."
            }
        }
        if (failureMessage != null && latest.isBlank()) {
            throw IllegalStateException(failureMessage)
        }
        return latest
    }

    override suspend fun synthesizeOutputs(rootGoal: String, completedSubTasks: List<OrchestratedSubTask>): String =
        aiService.synthesizeMultiAgentOutputs(
            rootGoal = rootGoal,
            completedOutputs = completedSubTasks.map { "${it.title} (${it.assignedAgent.name})" to it.output }
        )
}
