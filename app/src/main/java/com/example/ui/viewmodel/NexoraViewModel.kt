package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.DataStorePrefs
import com.example.core.NetworkMonitor
import com.example.core.QuotaShieldMetrics
import com.example.core.TaskReminderScheduler
import com.example.core.TokenAndQuotaManager
import com.example.data.ai.NexoraAiService
import com.example.data.local.CachedKnowledgeEntity
import com.example.data.local.CachedProjectEntity
import com.example.data.local.CachedTaskEntity
import com.example.data.local.ChecklistSubItem
import com.example.data.local.LocalDataRepository
import com.example.data.local.OfflineCommandEntity
import com.example.data.local.ScheduledTaskEntity
import com.example.data.remote.NexoraFirestoreRepository
import com.example.domain.agent.SpecialistAgentFactory
import com.example.domain.model.AgentCatalogue
import com.example.domain.model.AgentDepartment
import com.example.domain.model.AgentExecutionRequest
import com.example.domain.model.AgentModelConfig
import com.example.domain.model.AgentTask
import com.example.domain.model.AutonomousEditPlan
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.domain.model.KnowledgeEntry
import com.example.domain.model.NexoraProject
import com.example.domain.model.OrchestrationPlan
import com.example.domain.model.ProjectStatus
import com.example.domain.model.ProviderConfig
import com.example.domain.model.ProviderConnectionStatus
import com.example.domain.model.QuizQuestion
import com.example.domain.model.SpecialistAgent
import com.example.domain.model.StoryboardResult
import com.example.domain.model.TaskStatus
import com.example.domain.model.UiState
import com.example.domain.model.UserProfile
import com.example.domain.model.VideoAspectPreset
import com.example.domain.model.VideoClipSegment
import com.example.domain.model.VideoColorGrade
import com.example.domain.model.VideoExportState
import com.example.domain.model.VideoSourceMetadata
import com.example.domain.model.Workflow
import com.example.domain.model.WorkflowStatus
import com.example.domain.orchestrator.CEOOrchestratorAgent
import com.example.domain.orchestrator.OrchestrationQueueSnapshot
import com.example.domain.orchestrator.SubTaskStatus
import com.example.domain.video.NexoraVideoEngine
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.firestore.FirebaseFirestoreException
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "NexoraViewModel"
private const val STOP_TIMEOUT_MS = 5000L

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = NexoraViewModel.Factory::class)
class NexoraViewModel @AssistedInject constructor(
    private val repository: NexoraFirestoreRepository,
    private val aiService: NexoraAiService,
    private val agentFactory: SpecialistAgentFactory,
    private val ceoOrchestrator: CEOOrchestratorAgent,
    private val prefs: DataStorePrefs,
    private val networkMonitor: NetworkMonitor,
    private val reminderScheduler: TaskReminderScheduler,
    private val tokenManager: TokenAndQuotaManager,
    private val videoEngine: NexoraVideoEngine,
    @Assisted("userId") private val currentUserId: String,
    @Assisted("displayName") private val initialDisplayName: String,
    @Assisted("email") private val initialEmail: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing $label", root)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow("user profile")

    val tasksState: StateFlow<UiState<List<AgentTask>>> =
        repository.observeTasks(currentUserId).toUiStateFlow("tasks")

    val cachedTasks: StateFlow<List<CachedTaskEntity>> =
        repository.observeCachedTasks(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val projectsState: StateFlow<UiState<List<NexoraProject>>> =
        repository.observeProjects(currentUserId).toUiStateFlow("projects")

    val cachedProjects: StateFlow<List<CachedProjectEntity>> =
        repository.observeCachedProjects(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val offlineCommands: StateFlow<List<OfflineCommandEntity>> =
        repository.observeOfflineCommands(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val scheduledTasks: StateFlow<List<ScheduledTaskEntity>> =
        repository.observeScheduledTasks(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val customAgents: StateFlow<List<SpecialistAgent>> =
        repository.observeCustomAgents(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val allAgents: StateFlow<List<SpecialistAgent>> =
        customAgents
            .map { extras -> AgentCatalogue.specialistAgents + extras }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                AgentCatalogue.specialistAgents
            )

    val ceoQueueSnapshot: StateFlow<OrchestrationQueueSnapshot?> =
        ceoOrchestrator.queueState

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId).toUiStateFlow("conversations")

    val workflowsState: StateFlow<UiState<List<Workflow>>> =
        repository.observeWorkflows(currentUserId).toUiStateFlow("workflows")

    val knowledgeState: StateFlow<UiState<List<KnowledgeEntry>>> =
        repository.observeKnowledge(currentUserId).toUiStateFlow("knowledge")

    val cachedKnowledge: StateFlow<List<CachedKnowledgeEntity>> =
        repository.observeCachedKnowledge(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val providersState: StateFlow<UiState<List<ProviderConfig>>> =
        repository.observeProviders(currentUserId).toUiStateFlow("providers")

    val isDarkTheme: StateFlow<Boolean> =
        prefs.isDarkTheme.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val activeModel: StateFlow<String> =
        prefs.activeModel.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "gemini-3.8-flash")

    val preferNavigationRail: StateFlow<Boolean> =
        prefs.preferNavigationRail.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val smartTokenSaverEnabled: StateFlow<Boolean> =
        prefs.smartTokenSaverEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val responseCacheEnabled: StateFlow<Boolean> =
        prefs.responseCacheEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val activeLlmProviderId: StateFlow<String> =
        prefs.activeLlmProviderId.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "gemini_ai_logic")

    val quotaShieldMetrics: StateFlow<QuotaShieldMetrics> = tokenManager.metrics

    val aiCacheCount: StateFlow<Int> =
        repository.observeAiCacheCount()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    private val _selectedAgent = MutableStateFlow(AgentCatalogue.ceoAgent)
    val selectedAgent: StateFlow<SpecialistAgent> = _selectedAgent.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(currentUserId, convId)
        }
        .toUiStateFlow("messages")

    private val _brainExecutionState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val brainExecutionState: StateFlow<UiState<String>> = _brainExecutionState.asStateFlow()

    private val _activePlan = MutableStateFlow<OrchestrationPlan?>(null)
    val activePlan: StateFlow<OrchestrationPlan?> = _activePlan.asStateFlow()

    private val _assistantStreamState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val assistantStreamState: StateFlow<UiState<String>> = _assistantStreamState.asStateFlow()

    private val _imageStudioState = MutableStateFlow<UiState<Bitmap>>(UiState.Idle)
    val imageStudioState: StateFlow<UiState<Bitmap>> = _imageStudioState.asStateFlow()

    private val _videoStoryboardState = MutableStateFlow<UiState<StoryboardResult>>(UiState.Idle)
    val videoStoryboardState: StateFlow<UiState<StoryboardResult>> = _videoStoryboardState.asStateFlow()

    private val _videoSourceState = MutableStateFlow<UiState<VideoSourceMetadata>>(UiState.Idle)
    val videoSourceState: StateFlow<UiState<VideoSourceMetadata>> = _videoSourceState.asStateFlow()

    private val _autonomousEditPlanState = MutableStateFlow<UiState<AutonomousEditPlan>>(UiState.Idle)
    val autonomousEditPlanState: StateFlow<UiState<AutonomousEditPlan>> = _autonomousEditPlanState.asStateFlow()

    private val _editableClips = MutableStateFlow<List<VideoClipSegment>>(emptyList())
    val editableClips: StateFlow<List<VideoClipSegment>> = _editableClips.asStateFlow()

    private val _selectedColorGrade = MutableStateFlow(VideoColorGrade.CINEMATIC_TEAL_ORANGE)
    val selectedColorGrade: StateFlow<VideoColorGrade> = _selectedColorGrade.asStateFlow()

    private val _selectedAspectPreset = MutableStateFlow(VideoAspectPreset.VERTICAL_9_16)
    val selectedAspectPreset: StateFlow<VideoAspectPreset> = _selectedAspectPreset.asStateFlow()

    private val _removeVideoAudio = MutableStateFlow(false)
    val removeVideoAudio: StateFlow<Boolean> = _removeVideoAudio.asStateFlow()

    private val _videoExportState = MutableStateFlow<VideoExportState>(VideoExportState.Idle)
    val videoExportState: StateFlow<VideoExportState> = _videoExportState.asStateFlow()

    private val _departmentOutputState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val departmentOutputState: StateFlow<UiState<String>> = _departmentOutputState.asStateFlow()

    private val _quizState = MutableStateFlow<UiState<List<QuizQuestion>>>(UiState.Idle)
    val quizState: StateFlow<UiState<List<QuizQuestion>>> = _quizState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var activeBrainJob: Job? = null
    private var activeWorkflowJob: Job? = null
    private var activeVideoExportJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, initialDisplayName, initialEmail)
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun selectAgent(agent: SpecialistAgent) {
        _selectedAgent.value = agent
    }

    fun selectConversation(conversationId: String?) {
        _activeConversationId.value = conversationId
    }

    fun toggleTheme(dark: Boolean) {
        viewModelScope.launch { prefs.setDarkTheme(dark) }
    }

    fun toggleNavigationRail(enabled: Boolean) {
        viewModelScope.launch { prefs.setPreferNavigationRail(enabled) }
    }

    fun setActiveModel(model: String) {
        viewModelScope.launch {
            prefs.setActiveModel(model)
            val profile = (userProfile.value as? UiState.Success)?.data
            if (profile != null) {
                repository.updateGovernanceSettings(
                    dailyTokenLimit = profile.dailyTokenLimit,
                    monthlyBudgetUsd = profile.monthlyBudgetUsd,
                    emergencyStop = profile.emergencyStop,
                    preferredModel = model
                )
            }
        }
    }

    private fun checkGovernanceGate(): String? {
        val profile = (userProfile.value as? UiState.Success)?.data ?: return null
        if (profile.emergencyStop) {
            return "Emergency Stop is active. Resume agents in Dashboard or Settings to run AI tasks."
        }
        if (profile.tokensUsedToday >= profile.dailyTokenLimit) {
            return "Daily token limit reached (${profile.tokensUsedToday}/${profile.dailyTokenLimit}). Increase your limit in Settings."
        }
        return null
    }

    private fun buildKnowledgeContext(query: String): String {
        val items = (knowledgeState.value as? UiState.Success)?.data.orEmpty()
        if (items.isEmpty()) return ""
        val terms = query.lowercase().split(" ").filter { it.length > 3 }
        val relevant = items.filter { entry ->
            terms.any { term ->
                entry.title.lowercase().contains(term) || entry.content.lowercase().contains(term)
            }
        }.ifEmpty { items.take(2) }.take(3)
        return relevant.joinToString("\n") { "[${it.category}] ${it.title}: ${it.content.take(400)}" }
    }

    fun executeUniversalCommand(command: String, attachedImage: Bitmap? = null) {
        val trimmed = command.trim()
        if (trimmed.isBlank()) return
        checkGovernanceGate()?.let { blocked ->
            _brainExecutionState.value = UiState.Error(blocked)
            return
        }
        if (!networkMonitor.isOnline()) {
            viewModelScope.launch {
                repository.enqueueOfflineCommand(currentUserId, trimmed, activeModel.value)
                _statusBanner.value = "Offline mode: Command saved to Room queue."
                _brainExecutionState.value = UiState.Error(
                    "No internet connection. Your command was saved in Room's offline queue and can be launched once online."
                )
            }
            return
        }

        activeBrainJob?.cancel()
        activeBrainJob = viewModelScope.launch {
            _brainExecutionState.value = UiState.Loading
            _activePlan.value = null
            try {
                val memoryContext = buildKnowledgeContext(trimmed)
                val queueSnapshot = ceoOrchestrator.planAndEnqueue(
                    userInput = trimmed,
                    knowledgeContext = memoryContext,
                    customAgents = customAgents.value
                )
                val legacyPlan = queueSnapshot.toLegacyPlan()
                _activePlan.value = legacyPlan

                val needsImmediateApproval = queueSnapshot.subTasks.all { it.requiresApproval }
                val initialStatus = if (needsImmediateApproval) {
                    TaskStatus.WAITING_APPROVAL
                } else {
                    TaskStatus.RUNNING
                }

                val task = AgentTask(
                    userId = currentUserId,
                    title = queueSnapshot.planTitle,
                    prompt = trimmed,
                    category = queueSnapshot.category,
                    assignedAgentId = queueSnapshot.leadAgent.id,
                    assignedAgentName = queueSnapshot.leadAgent.name,
                    modelUsed = legacyPlan.recommendedModel,
                    status = initialStatus.name,
                    planSteps = legacyPlan.steps,
                    resultContent = if (needsImmediateApproval) {
                        "Awaiting user confirmation before executing external/sensitive sub-tasks."
                    } else "",
                    requiresApproval = needsImmediateApproval,
                    tokensEstimated = 0L
                )

                val taskId = repository.createTask(task).getOrElse { err ->
                    _brainExecutionState.value = UiState.Error(err.localizedMessage ?: "Failed to create task.")
                    return@launch
                }

                if (needsImmediateApproval) {
                    ceoOrchestrator.executeQueue(memoryContext = memoryContext, attachedImage = attachedImage)
                    _brainExecutionState.value = UiState.Success(
                        "CEO Orchestrator created ${queueSnapshot.totalCount} sub-tasks. Approval required before execution."
                    )
                    return@launch
                }

                runOrchestratedQueueTask(
                    taskId = taskId,
                    prompt = trimmed,
                    memoryContext = memoryContext,
                    attachedImage = attachedImage,
                    category = queueSnapshot.category,
                    title = queueSnapshot.planTitle,
                    leadAgentName = queueSnapshot.leadAgent.name
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "CEO Orchestration timed out", e)
                _brainExecutionState.value = UiState.Error("Nexora Brain timed out after 60s. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "CEO Orchestration failed", e)
                _brainExecutionState.value = UiState.Error(e.localizedMessage ?: "Orchestration failed.")
            }
        }
    }

    private suspend fun runOrchestratedQueueTask(
        taskId: String,
        prompt: String,
        memoryContext: String,
        attachedImage: Bitmap?,
        category: String,
        title: String,
        leadAgentName: String
    ) {
        var latestPartial = ""
        try {
            val resultSnapshot = ceoOrchestrator.executeQueue(
                memoryContext = memoryContext,
                attachedImage = attachedImage,
                onStreamingProgress = { partial ->
                    latestPartial = partial
                    _brainExecutionState.value = UiState.Streaming(partial)
                }
            )
            val waitingApproval = resultSnapshot.subTasks.any { it.status == SubTaskStatus.WAITING_APPROVAL }
            val finalOutput = resultSnapshot.synthesizedResult.ifBlank { latestPartial }
            val estTokens = ((prompt.length + finalOutput.length) / 4L).coerceAtLeast(80L)
            repository.updateTaskExecution(
                taskId = taskId,
                status = if (waitingApproval) TaskStatus.WAITING_APPROVAL else TaskStatus.COMPLETED,
                resultContent = if (waitingApproval) {
                    "$finalOutput\n\n[Some sub-tasks are waiting for approval in Task Manager.]".trim()
                } else finalOutput,
                tokensEstimated = estTokens,
                requiresApproval = waitingApproval
            )
            if (!waitingApproval && finalOutput.isNotBlank()) {
                repository.createProject(
                    NexoraProject(
                        title = title,
                        department = category,
                        summary = finalOutput.take(600),
                        agentName = leadAgentName,
                        status = ProjectStatus.COMPLETED.name
                    )
                )
            }
            repository.recordAiUsage(tokensAdded = estTokens)
            _brainExecutionState.value = UiState.Success(
                finalOutput.ifBlank { "Queued sub-tasks updated. Review details in Task Manager." }
            )
        } catch (e: CancellationException) {
            repository.updateTaskExecution(
                taskId = taskId,
                status = TaskStatus.CANCELLED,
                resultContent = latestPartial.ifBlank { "Task cancelled by user." },
                tokensEstimated = 0L
            )
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Queue execution failed", e)
            repository.updateTaskExecution(
                taskId = taskId,
                status = TaskStatus.FAILED,
                resultContent = e.localizedMessage ?: "Execution error",
                tokensEstimated = 0L
            )
            _brainExecutionState.value = UiState.Error(e.localizedMessage ?: "Queue execution failed.")
        }
    }

    private suspend fun runPlannedTask(
        taskId: String,
        agent: SpecialistAgent,
        prompt: String,
        modelName: String,
        memoryContext: String,
        attachedImage: Bitmap?,
        category: String,
        title: String
    ) {
        var latestText = ""
        try {
            aiService.executeAgentStream(
                agent = agent,
                prompt = prompt,
                modelName = modelName,
                memoryContext = memoryContext,
                attachedImage = attachedImage
            ).collect { partial ->
                latestText = partial
                _brainExecutionState.value = UiState.Streaming(partial)
            }
            val estTokens = ((prompt.length + latestText.length) / 4L).coerceAtLeast(50L)
            repository.updateTaskExecution(
                taskId = taskId,
                status = TaskStatus.COMPLETED,
                resultContent = latestText,
                tokensEstimated = estTokens,
                requiresApproval = false
            )
            repository.createProject(
                NexoraProject(
                    title = title,
                    department = category,
                    summary = latestText.take(600),
                    agentName = agent.name,
                    status = ProjectStatus.COMPLETED.name
                )
            )
            repository.recordAiUsage(tokensAdded = estTokens)
            _brainExecutionState.value = UiState.Success(latestText)
        } catch (e: CancellationException) {
            repository.updateTaskExecution(
                taskId = taskId,
                status = TaskStatus.CANCELLED,
                resultContent = latestText.ifBlank { "Task cancelled by user." },
                tokensEstimated = 0L
            )
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Task execution failed", e)
            repository.updateTaskExecution(
                taskId = taskId,
                status = TaskStatus.FAILED,
                resultContent = e.localizedMessage ?: "Execution error",
                tokensEstimated = 0L
            )
            _brainExecutionState.value = UiState.Error(e.localizedMessage ?: "Task execution failed.")
        }
    }

    fun approveTask(task: AgentTask) {
        checkGovernanceGate()?.let { blocked ->
            _statusBanner.value = blocked
            return
        }
        viewModelScope.launch {
            repository.updateTaskExecution(
                taskId = task.id,
                status = TaskStatus.RUNNING,
                resultContent = "Approved. Executing...",
                tokensEstimated = task.tokensEstimated,
                requiresApproval = false
            )
            val agent = AgentCatalogue.findById(task.assignedAgentId, customAgents.value)
            runPlannedTask(
                taskId = task.id,
                agent = agent,
                prompt = task.prompt,
                modelName = task.modelUsed,
                memoryContext = buildKnowledgeContext(task.prompt),
                attachedImage = null,
                category = task.category,
                title = task.title
            )
        }
    }

    fun cancelTask(task: AgentTask) {
        activeBrainJob?.cancel()
        viewModelScope.launch {
            repository.updateTaskExecution(
                taskId = task.id,
                status = TaskStatus.CANCELLED,
                resultContent = task.resultContent.ifBlank { "Cancelled by user." },
                tokensEstimated = task.tokensEstimated
            )
        }
    }

    fun retryTask(task: AgentTask) {
        if (task.status == TaskStatus.CANCELLED.name) {
            executeUniversalCommand(task.prompt)
            return
        }
        approveTask(task)
    }

    fun toggleEmergencyStop() {
        val profile = (userProfile.value as? UiState.Success)?.data ?: return
        val nextStop = !profile.emergencyStop
        if (nextStop) {
            activeBrainJob?.cancel()
            activeWorkflowJob?.cancel()
        }
        viewModelScope.launch {
            repository.updateGovernanceSettings(
                dailyTokenLimit = profile.dailyTokenLimit,
                monthlyBudgetUsd = profile.monthlyBudgetUsd,
                emergencyStop = nextStop,
                preferredModel = profile.preferredModel
            )
            _statusBanner.value = if (nextStop) "Emergency Stop activated. All AI execution paused." else "Agents resumed."
        }
    }

    fun updateBudget(dailyTokenLimit: Long, monthlyBudgetUsd: Double) {
        val profile = (userProfile.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.updateGovernanceSettings(
                dailyTokenLimit = dailyTokenLimit,
                monthlyBudgetUsd = monthlyBudgetUsd,
                emergencyStop = profile.emergencyStop,
                preferredModel = profile.preferredModel
            ).onSuccess {
                _statusBanner.value = "Governance limits saved."
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to update budget."
            }
        }
    }

    fun sendAssistantMessage(prompt: String, attachedImage: Bitmap? = null) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) return
        checkGovernanceGate()?.let { blocked ->
            _assistantStreamState.value = UiState.Error(blocked)
            return
        }

        val agent = _selectedAgent.value
        val model = activeModel.value
        viewModelScope.launch {
            _assistantStreamState.value = UiState.Loading
            try {
                val convId = repository.createOrGetConversation(
                    existingId = _activeConversationId.value,
                    title = trimmed.take(45),
                    agentId = agent.id,
                    agentName = agent.name,
                    lastMessage = trimmed
                ).getOrThrow()
                _activeConversationId.value = convId

                repository.addMessage(
                    convId,
                    ChatMessage(
                        role = "user",
                        agentName = "You",
                        content = if (attachedImage != null) "[Image Attached]\n$trimmed" else trimmed,
                        modelUsed = model
                    )
                )

                val mem = buildKnowledgeContext(trimmed)
                val executableAgent = agentFactory.create(agent)
                var reply = ""
                var modelUsed = model
                var failureMsg: String? = null
                executableAgent.executeStream(
                    AgentExecutionRequest(
                        prompt = trimmed,
                        memoryContext = mem,
                        modelOverride = model,
                        attachedImage = attachedImage
                    )
                ).collect { result ->
                    modelUsed = result.modelUsed
                    if (result.content.isNotBlank()) {
                        reply = result.content
                        _assistantStreamState.value = UiState.Streaming(reply)
                    }
                    if (!result.isSuccess) {
                        failureMsg = result.errorMessage
                    }
                }
                if (failureMsg != null && reply.isBlank()) {
                    throw IllegalStateException(failureMsg)
                }

                repository.addMessage(
                    convId,
                    ChatMessage(
                        role = "model",
                        agentName = agent.name,
                        content = reply,
                        modelUsed = modelUsed
                    )
                )
                repository.createOrGetConversation(
                    existingId = convId,
                    title = trimmed.take(45),
                    agentId = agent.id,
                    agentName = agent.name,
                    lastMessage = reply.take(120)
                )
                val estTokens = ((trimmed.length + reply.length) / 4L).coerceAtLeast(40L)
                repository.recordAiUsage(tokensAdded = estTokens)
                _assistantStreamState.value = UiState.Success(reply)
            } catch (e: TimeoutCancellationException) {
                _assistantStreamState.value = UiState.Error("Assistant response timed out after 60s.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Assistant stream failed", e)
                _assistantStreamState.value = UiState.Error(e.localizedMessage ?: "Assistant request failed.")
            }
        }
    }

    fun generateStudioImage(prompt: String, aspectRatio: AspectRatio, referenceImage: Bitmap? = null) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) return
        checkGovernanceGate()?.let { blocked ->
            _imageStudioState.value = UiState.Error(blocked)
            return
        }
        viewModelScope.launch {
            _imageStudioState.value = UiState.Loading
            try {
                val bitmap = aiService.generateImage(trimmed, aspectRatio, referenceImage)
                repository.recordAiUsage(tokensAdded = 800L, imagesAdded = 1L)
                repository.createProject(
                    NexoraProject(
                        title = trimmed.take(50),
                        department = "Image Studio",
                        summary = "Generated with Nano Banana 2.1",
                        agentName = "Image Designer",
                        status = ProjectStatus.COMPLETED.name
                    )
                )
                _imageStudioState.value = UiState.Success(bitmap)
            } catch (e: TimeoutCancellationException) {
                _imageStudioState.value = UiState.Error("Image generation timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _imageStudioState.value = UiState.Error(e.localizedMessage ?: "Image generation failed.")
            }
        }
    }

    fun generateVideoStoryboard(topic: String, formatLabel: String, aspectRatio: String) {
        val trimmed = topic.trim()
        if (trimmed.isBlank()) return
        checkGovernanceGate()?.let { blocked ->
            _videoStoryboardState.value = UiState.Error(blocked)
            return
        }
        viewModelScope.launch {
            _videoStoryboardState.value = UiState.Loading
            try {
                val result = aiService.generateStoryboard(trimmed, formatLabel, aspectRatio)
                repository.recordAiUsage(tokensAdded = 900L)
                repository.createProject(
                    NexoraProject(
                        title = result.title,
                        department = "Video Studio",
                        summary = "$formatLabel ($aspectRatio) • ${result.scenes.size} scenes",
                        agentName = "Video Director",
                        status = ProjectStatus.COMPLETED.name
                    )
                )
                _videoStoryboardState.value = UiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                _videoStoryboardState.value = UiState.Error("Storyboard generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Storyboard failed", e)
                _videoStoryboardState.value = UiState.Error(e.localizedMessage ?: "Storyboard generation failed.")
            }
        }
    }

    fun runDepartmentPrompt(agentId: String, departmentTitle: String, prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) return
        checkGovernanceGate()?.let { blocked ->
            _departmentOutputState.value = UiState.Error(blocked)
            return
        }
        val agent = AgentCatalogue.findById(agentId, customAgents.value)
        viewModelScope.launch {
            _departmentOutputState.value = UiState.Loading
            try {
                var result = ""
                aiService.executeAgentStream(
                    agent = agent,
                    prompt = trimmed,
                    modelName = activeModel.value,
                    memoryContext = buildKnowledgeContext(trimmed)
                ).collect { partial ->
                    result = partial
                    _departmentOutputState.value = UiState.Streaming(partial)
                }
                val estTokens = ((trimmed.length + result.length) / 4L).coerceAtLeast(60L)
                repository.recordAiUsage(tokensAdded = estTokens)
                repository.createProject(
                    NexoraProject(
                        title = trimmed.take(50),
                        department = departmentTitle,
                        summary = result.take(500),
                        agentName = agent.name,
                        status = ProjectStatus.COMPLETED.name
                    )
                )
                _departmentOutputState.value = UiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                _departmentOutputState.value = UiState.Error("Request timed out after 60s.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Department execution failed", e)
                _departmentOutputState.value = UiState.Error(e.localizedMessage ?: "Execution failed.")
            }
        }
    }

    fun generateEducationQuiz(topic: String, difficulty: String) {
        val trimmed = topic.trim()
        if (trimmed.isBlank()) return
        checkGovernanceGate()?.let { blocked ->
            _quizState.value = UiState.Error(blocked)
            return
        }
        viewModelScope.launch {
            _quizState.value = UiState.Loading
            try {
                val questions = aiService.generateQuiz(trimmed, difficulty)
                repository.recordAiUsage(tokensAdded = 500L)
                _quizState.value = UiState.Success(questions)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _quizState.value = UiState.Error(e.localizedMessage ?: "Quiz generation failed.")
            }
        }
    }

    fun createWorkflowFromNaturalLanguage(instruction: String) {
        val trimmed = instruction.trim()
        if (trimmed.isBlank()) return
        checkGovernanceGate()?.let { blocked ->
            _statusBanner.value = blocked
            return
        }
        viewModelScope.launch {
            _statusBanner.value = "Compiling natural-language workflow..."
            try {
                val (name, trigger, steps) = aiService.generateWorkflowFromPrompt(trimmed)
                repository.createWorkflow(
                    Workflow(
                        name = name,
                        description = trimmed,
                        triggerType = trigger,
                        steps = steps,
                        status = WorkflowStatus.IDLE.name,
                        runCount = 0L,
                        lastRunLog = "Ready to execute"
                    )
                ).onSuccess {
                    _statusBanner.value = "Workflow '$name' created."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "Failed to build workflow."
            }
        }
    }

    fun createTemplateWorkflow(name: String, trigger: String, description: String, steps: List<String>) {
        viewModelScope.launch {
            repository.createWorkflow(
                Workflow(
                    name = name,
                    description = description,
                    triggerType = trigger,
                    steps = steps,
                    status = WorkflowStatus.IDLE.name,
                    runCount = 0L,
                    lastRunLog = "Template ready"
                )
            ).onSuccess { _statusBanner.value = "Template '$name' added." }
        }
    }

    fun runWorkflow(workflow: Workflow) {
        checkGovernanceGate()?.let { blocked ->
            _statusBanner.value = blocked
            return
        }
        activeWorkflowJob?.cancel()
        activeWorkflowJob = viewModelScope.launch {
            val logs = StringBuilder()
            try {
                repository.updateWorkflowRun(workflow.id, WorkflowStatus.RUNNING, "Starting workflow...", false)
                workflow.steps.forEachIndexed { index, step ->
                    logs.appendLine("Step ${index + 1}/${workflow.steps.size}: $step")
                    repository.updateWorkflowRun(workflow.id, WorkflowStatus.RUNNING, logs.toString(), false)
                    if (step.contains("Agent", ignoreCase = true) || step.contains("Summarize", ignoreCase = true) || step.contains("Generate", ignoreCase = true)) {
                        var stepResult = ""
                        aiService.executeAgentStream(
                            agent = AgentCatalogue.findById("automation_engineer"),
                            prompt = "Execute workflow step: $step\nContext: ${workflow.description}"
                        ).collect { stepResult = it }
                        logs.appendLine(" -> Output: ${stepResult.take(220)}")
                    } else {
                        delay(450)
                        logs.appendLine(" -> Completed")
                    }
                }
                repository.updateWorkflowRun(workflow.id, WorkflowStatus.COMPLETED, logs.toString(), true)
                repository.recordAiUsage(tokensAdded = 250L)
            } catch (e: CancellationException) {
                repository.updateWorkflowRun(workflow.id, WorkflowStatus.PAUSED, logs.appendLine("Paused.").toString(), false)
                throw e
            } catch (e: Exception) {
                repository.updateWorkflowRun(
                    workflow.id,
                    WorkflowStatus.FAILED,
                    logs.appendLine("Error: ${e.localizedMessage}").toString(),
                    false
                )
            }
        }
    }

    fun pauseWorkflow(workflow: Workflow) {
        activeWorkflowJob?.cancel()
        viewModelScope.launch {
            repository.updateWorkflowRun(workflow.id, WorkflowStatus.PAUSED, "${workflow.lastRunLog}\nPaused by user.", false)
        }
    }

    fun deleteWorkflow(workflowId: String) {
        viewModelScope.launch { repository.deleteWorkflow(workflowId) }
    }

    fun saveKnowledge(title: String, category: String, content: String, tagsRaw: String) {
        if (title.isBlank() || content.isBlank()) return
        val tags = tagsRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(10)
        viewModelScope.launch {
            repository.saveKnowledgeEntry(
                KnowledgeEntry(
                    title = title.trim(),
                    category = category.ifBlank { "General" },
                    content = content.trim(),
                    tags = tags
                )
            ).onSuccess { _statusBanner.value = "Saved to Personal Knowledge Base." }
        }
    }

    fun deleteKnowledge(entryId: String) {
        viewModelScope.launch { repository.deleteKnowledgeEntry(entryId) }
    }

    fun setSmartTokenSaver(enabled: Boolean) {
        viewModelScope.launch { prefs.setSmartTokenSaverEnabled(enabled) }
    }

    fun setResponseCacheEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setResponseCacheEnabled(enabled) }
    }

    fun setActiveLlmProvider(providerId: String) {
        viewModelScope.launch {
            prefs.setActiveLlmProviderId(providerId)
            _statusBanner.value = "Active AI Brain switched to $providerId."
        }
    }

    fun clearAiResponseCache() {
        viewModelScope.launch {
            repository.clearAiResponseCache()
            tokenManager.resetMetrics()
            _statusBanner.value = "Semantic AI response cache cleared."
        }
    }

    fun enhancePrompt(rawPrompt: String, onEnhanced: (String) -> Unit) {
        if (rawPrompt.isBlank()) return
        viewModelScope.launch {
            try {
                val boosted = aiService.enhancePrompt(rawPrompt)
                onEnhanced(boosted)
                _statusBanner.value = "Prompt enhanced for sharper results."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "Could not enhance prompt."
            }
        }
    }

    fun loadAndAnalyzeLocalVideo(uri: Uri, editingGoal: String) {
        viewModelScope.launch {
            _videoSourceState.value = UiState.Loading
            _autonomousEditPlanState.value = UiState.Loading
            _videoExportState.value = VideoExportState.Idle
            try {
                val meta = videoEngine.inspectLocalVideo(uri)
                _videoSourceState.value = UiState.Success(meta)
                val plan = aiService.generateAutonomousVideoEditPlan(meta, editingGoal)
                _editableClips.value = plan.clips
                _selectedColorGrade.value = plan.recommendedGrade
                _selectedAspectPreset.value = plan.recommendedAspect
                _removeVideoAudio.value = plan.removeAudio
                _autonomousEditPlanState.value = UiState.Success(plan)
                repository.recordAiUsage(tokensAdded = 650L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Local video inspection/analysis failed", e)
                val msg = e.localizedMessage ?: "Failed to analyze video."
                if (_videoSourceState.value is UiState.Loading) {
                    _videoSourceState.value = UiState.Error(msg)
                }
                _autonomousEditPlanState.value = UiState.Error(msg)
            }
        }
    }

    fun loadAndAnalyzeVideoLink(url: String, editingGoal: String) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            _videoSourceState.value = UiState.Loading
            _autonomousEditPlanState.value = UiState.Loading
            _videoExportState.value = VideoExportState.Idle
            try {
                val meta = videoEngine.inspectVideoLink(trimmed)
                _videoSourceState.value = UiState.Success(meta)
                val plan = aiService.generateAutonomousVideoEditPlan(meta, editingGoal)
                _editableClips.value = plan.clips
                _selectedColorGrade.value = plan.recommendedGrade
                _selectedAspectPreset.value = plan.recommendedAspect
                _removeVideoAudio.value = plan.removeAudio
                _autonomousEditPlanState.value = UiState.Success(plan)
                repository.recordAiUsage(tokensAdded = 500L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Link video analysis failed", e)
                val msg = e.localizedMessage ?: "Failed to analyze video link."
                _videoSourceState.value = UiState.Error(msg)
                _autonomousEditPlanState.value = UiState.Error(msg)
            }
        }
    }

    fun regenerateEditPlan(editingGoal: String) {
        val meta = (_videoSourceState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _autonomousEditPlanState.value = UiState.Loading
            try {
                val plan = aiService.generateAutonomousVideoEditPlan(meta, editingGoal)
                _editableClips.value = plan.clips
                _selectedColorGrade.value = plan.recommendedGrade
                _selectedAspectPreset.value = plan.recommendedAspect
                _removeVideoAudio.value = plan.removeAudio
                _autonomousEditPlanState.value = UiState.Success(plan)
                repository.recordAiUsage(tokensAdded = 450L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _autonomousEditPlanState.value = UiState.Error(e.localizedMessage ?: "Failed to regenerate edit plan.")
            }
        }
    }

    fun toggleClipSelected(clipId: String) {
        _editableClips.value = _editableClips.value.map { clip ->
            if (clip.id == clipId) clip.copy(selected = !clip.selected) else clip
        }
    }

    fun updateClipBounds(clipId: String, startMs: Long, endMs: Long) {
        _editableClips.value = _editableClips.value.map { clip ->
            if (clip.id == clipId && endMs > startMs) {
                clip.copy(startMs = startMs, endMs = endMs)
            } else clip
        }
    }

    fun setVideoColorGrade(grade: VideoColorGrade) {
        _selectedColorGrade.value = grade
    }

    fun setVideoAspectPreset(aspect: VideoAspectPreset) {
        _selectedAspectPreset.value = aspect
    }

    fun setRemoveVideoAudio(remove: Boolean) {
        _removeVideoAudio.value = remove
    }

    fun renderAndExportEditedVideo() {
        val meta = (_videoSourceState.value as? UiState.Success)?.data ?: return
        if (!meta.isDirectPlayable || meta.uriString.isBlank()) {
            _videoExportState.value = VideoExportState.Error(
                "Direct rendering requires a picked device video or direct .mp4 stream. Use Export .SRT or Export .EDL for web page links."
            )
            return
        }
        val uri = Uri.parse(meta.uriString)
        val clips = _editableClips.value
        val grade = _selectedColorGrade.value
        val aspect = _selectedAspectPreset.value
        val mute = _removeVideoAudio.value

        activeVideoExportJob?.cancel()
        activeVideoExportJob = viewModelScope.launch {
            videoEngine.renderEditedVideo(
                sourceUri = uri,
                clips = clips,
                colorGrade = grade,
                aspectPreset = aspect,
                removeAudio = mute,
                outputPrefix = meta.title
            ).collect { exportState ->
                _videoExportState.value = exportState
                if (exportState is VideoExportState.Completed) {
                    _statusBanner.value = "Edited MP4 rendered (${exportState.fileSizeBytes / 1024} KB)."
                }
            }
        }
    }

    fun resetVideoExportState() {
        activeVideoExportJob?.cancel()
        _videoExportState.value = VideoExportState.Idle
    }

    fun configureAndTestProvider(
        provider: ProviderConfig,
        endpointUrl: String,
        selectedModel: String,
        apiToken: String
    ) {
        viewModelScope.launch {
            val cleanedToken = apiToken.trim()
            if (cleanedToken.isNotBlank()) {
                prefs.saveProviderToken(provider.id, cleanedToken)
            }
            val keyPool = prefs.getProviderKeyPool(provider.id)
            if (provider.endpointUrl.startsWith("firebase://")) {
                val poolSuffix = if (keyPool.isNotEmpty()) " + ${keyPool.size} backup key(s) in rotation pool" else ""
                repository.updateProviderConfig(
                    providerId = provider.id,
                    endpointUrl = provider.endpointUrl,
                    selectedModel = selectedModel.ifBlank { provider.selectedModel },
                    status = ProviderConnectionStatus.CONNECTED,
                    note = "Active via Firebase AI Logic & App Check$poolSuffix"
                )
                _statusBanner.value = "${provider.name} verified$poolSuffix."
                return@launch
            }
            if (endpointUrl.isBlank()) {
                repository.updateProviderConfig(
                    providerId = provider.id,
                    endpointUrl = "",
                    selectedModel = selectedModel,
                    status = ProviderConnectionStatus.DISCONNECTED,
                    note = "Endpoint cleared; provider disconnected."
                )
                return@launch
            }
            val result = aiService.testExternalEndpoint(provider.id, endpointUrl.trim(), keyPool)
            result.onSuccess { msg ->
                repository.updateProviderConfig(
                    providerId = provider.id,
                    endpointUrl = endpointUrl.trim(),
                    selectedModel = selectedModel,
                    status = ProviderConnectionStatus.CONNECTED,
                    note = msg
                )
                _statusBanner.value = "${provider.name}: $msg"
            }.onFailure { err ->
                repository.updateProviderConfig(
                    providerId = provider.id,
                    endpointUrl = endpointUrl.trim(),
                    selectedModel = selectedModel,
                    status = ProviderConnectionStatus.ERROR,
                    note = err.localizedMessage ?: "Connection failed"
                )
                _statusBanner.value = "${provider.name} test failed: ${err.localizedMessage}"
            }
        }
    }

    fun runOfflineCommand(item: OfflineCommandEntity) {
        viewModelScope.launch {
            if (!networkMonitor.isOnline()) {
                _statusBanner.value = "Still offline. Waiting for internet to run queued command."
                return@launch
            }
            repository.deleteOfflineCommand(item.localId)
            executeUniversalCommand(item.commandText)
        }
    }

    fun deleteOfflineCommand(localId: Long) {
        viewModelScope.launch {
            repository.deleteOfflineCommand(localId)
            _statusBanner.value = "Removed queued command from Room."
        }
    }

    fun clearLocalRoomCache() {
        viewModelScope.launch {
            repository.clearAllLocalCache(currentUserId)
            _statusBanner.value = "Local Room offline cache cleared."
        }
    }

    fun isNetworkOnline(): Boolean = networkMonitor.isOnline()

    fun approveCeoSubTask(subTaskId: String) {
        checkGovernanceGate()?.let { blocked ->
            _statusBanner.value = blocked
            return
        }
        viewModelScope.launch {
            try {
                val snapshot = ceoOrchestrator.approveSubTaskAndResume(
                    subTaskId = subTaskId,
                    onStreamingProgress = { partial ->
                        _brainExecutionState.value = UiState.Streaming(partial)
                    }
                )
                if (snapshot.synthesizedResult.isNotBlank()) {
                    _brainExecutionState.value = UiState.Success(snapshot.synthesizedResult)
                }
                _statusBanner.value = "Sub-task approved and executed."
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "Failed to resume sub-task."
            }
        }
    }

    fun retryCeoSubTask(subTaskId: String) {
        checkGovernanceGate()?.let { blocked ->
            _statusBanner.value = blocked
            return
        }
        viewModelScope.launch {
            try {
                val snapshot = ceoOrchestrator.retrySubTaskAndResume(
                    subTaskId = subTaskId,
                    onStreamingProgress = { partial ->
                        _brainExecutionState.value = UiState.Streaming(partial)
                    }
                )
                if (snapshot.synthesizedResult.isNotBlank()) {
                    _brainExecutionState.value = UiState.Success(snapshot.synthesizedResult)
                }
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "Retry failed."
            }
        }
    }

    fun cancelCeoQueue() {
        activeBrainJob?.cancel()
        viewModelScope.launch {
            ceoOrchestrator.cancelQueue()
            _statusBanner.value = "CEO Orchestrator queue cancelled."
        }
    }

    fun saveScheduledTask(
        existingId: Long = 0L,
        title: String,
        notes: String,
        category: String,
        assignedAgentId: String,
        priority: String,
        scheduledAtMillis: Long,
        recurrence: String,
        autoRunWithAi: Boolean,
        reminderEnabled: Boolean,
        checklistItems: List<ChecklistSubItem>
    ) {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isBlank()) return
        viewModelScope.launch {
            val serialized = LocalDataRepository.serializeChecklist(checklistItems)
            val entity = ScheduledTaskEntity(
                id = existingId,
                userId = currentUserId,
                title = trimmedTitle,
                notes = notes.trim(),
                category = category.ifBlank { "Productivity" },
                assignedAgentId = assignedAgentId.ifBlank { "ceo_orchestrator" },
                priority = priority.ifBlank { "MEDIUM" },
                scheduledAtMillis = scheduledAtMillis,
                recurrence = recurrence.ifBlank { "NONE" },
                status = "PENDING",
                autoRunWithAi = autoRunWithAi,
                reminderEnabled = reminderEnabled,
                subtasksSerialized = serialized
            )
            val savedId = repository.upsertScheduledTask(entity)
            val agent = AgentCatalogue.findById(entity.assignedAgentId)
            if (reminderEnabled && scheduledAtMillis > System.currentTimeMillis()) {
                reminderScheduler.scheduleReminder(
                    taskId = savedId,
                    title = trimmedTitle,
                    agentName = agent.name,
                    triggerAtMillis = scheduledAtMillis
                )
            } else {
                reminderScheduler.cancelReminder(savedId)
            }
            _statusBanner.value = if (existingId == 0L) "Task scheduled." else "Schedule updated."
        }
    }

    fun toggleScheduledTaskComplete(task: ScheduledTaskEntity) {
        viewModelScope.launch {
            val markingDone = task.status != "COMPLETED"
            val nextMillis = if (markingDone) {
                LocalDataRepository.computeNextOccurrenceMillis(task.scheduledAtMillis, task.recurrence)
            } else null

            if (markingDone && nextMillis != null) {
                val resetChecklist = LocalDataRepository.serializeChecklist(
                    LocalDataRepository.parseChecklist(task.subtasksSerialized)
                        .map { it.copy(done = false) }
                )
                repository.upsertScheduledTask(
                    task.copy(
                        scheduledAtMillis = nextMillis,
                        status = "PENDING",
                        subtasksSerialized = resetChecklist
                    )
                )
                if (task.reminderEnabled) {
                    val agent = AgentCatalogue.findById(task.assignedAgentId)
                    reminderScheduler.scheduleReminder(task.id, task.title, agent.name, nextMillis)
                }
                _statusBanner.value = "Completed! Next occurrence scheduled (${task.recurrence.lowercase()})."
            } else {
                val nextStatus = if (markingDone) "COMPLETED" else "PENDING"
                repository.upsertScheduledTask(task.copy(status = nextStatus))
                if (markingDone) {
                    reminderScheduler.cancelReminder(task.id)
                } else if (task.reminderEnabled && task.scheduledAtMillis > System.currentTimeMillis()) {
                    val agent = AgentCatalogue.findById(task.assignedAgentId)
                    reminderScheduler.scheduleReminder(task.id, task.title, agent.name, task.scheduledAtMillis)
                }
            }
        }
    }

    fun toggleScheduledSubItem(task: ScheduledTaskEntity, index: Int) {
        viewModelScope.launch {
            val items = LocalDataRepository.parseChecklist(task.subtasksSerialized).toMutableList()
            if (index !in items.indices) return@launch
            items[index] = items[index].copy(done = !items[index].done)
            repository.upsertScheduledTask(
                task.copy(subtasksSerialized = LocalDataRepository.serializeChecklist(items))
            )
        }
    }

    fun rescheduleTaskByHours(task: ScheduledTaskEntity, hours: Int) {
        viewModelScope.launch {
            val base = maxOf(task.scheduledAtMillis, System.currentTimeMillis())
            val nextMillis = base + hours * 3_600_000L
            repository.upsertScheduledTask(
                task.copy(scheduledAtMillis = nextMillis, status = "PENDING")
            )
            if (task.reminderEnabled) {
                val agent = AgentCatalogue.findById(task.assignedAgentId)
                reminderScheduler.scheduleReminder(task.id, task.title, agent.name, nextMillis)
            }
            _statusBanner.value = "Rescheduled +${hours}h."
        }
    }

    fun deleteScheduledTask(taskId: Long) {
        viewModelScope.launch {
            reminderScheduler.cancelReminder(taskId)
            repository.deleteScheduledTask(taskId)
            _statusBanner.value = "Scheduled task deleted."
        }
    }

    fun delegateScheduledTaskToAi(task: ScheduledTaskEntity) {
        val agent = AgentCatalogue.findById(task.assignedAgentId, customAgents.value)
        val prompt = buildString {
            appendLine("Execute scheduled task: ${task.title}")
            if (task.notes.isNotBlank()) appendLine("Details: ${task.notes}")
            val checklist = LocalDataRepository.parseChecklist(task.subtasksSerialized)
            if (checklist.isNotEmpty()) {
                appendLine("Checklist items:")
                checklist.forEach { appendLine("- ${it.label}") }
            }
            appendLine("Preferred Specialist: ${agent.name} (${agent.id})")
        }
        viewModelScope.launch {
            repository.upsertScheduledTask(task.copy(status = "IN_PROGRESS"))
        }
        executeUniversalCommand(prompt)
    }

    fun saveCustomAgent(
        name: String,
        roleTitle: String,
        department: AgentDepartment,
        instructions: String,
        capabilitiesRaw: String,
        toolsRaw: String,
        preferredModel: String,
        requiresApprovalForExternal: Boolean
    ) {
        val cleanName = name.trim()
        val cleanInstructions = instructions.trim()
        if (cleanName.isBlank() || cleanInstructions.isBlank()) return
        val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "custom" }
        val agentId = "custom_${slug}_${System.currentTimeMillis() % 10000}"
        val caps = capabilitiesRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }
            .ifEmpty { listOf("Specialized Guidance", "Structured Analysis") }
        val tools = toolsRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }
            .ifEmpty { listOf("Nexora Brain", "Knowledge Retriever") }

        viewModelScope.launch {
            repository.upsertCustomAgent(
                uid = currentUserId,
                agent = SpecialistAgent(
                    id = agentId,
                    name = cleanName,
                    roleTitle = roleTitle.trim().ifBlank { "Custom Specialist" },
                    department = department,
                    instructions = cleanInstructions,
                    capabilities = caps,
                    tools = tools,
                    preferredModel = preferredModel.ifBlank { "gemini-3.8-flash" },
                    requiresApprovalForExternal = requiresApprovalForExternal,
                    isCustom = true,
                    modelConfig = AgentModelConfig(primaryModel = preferredModel.ifBlank { "gemini-3.8-flash" })
                )
            )
            _statusBanner.value = "Custom specialist '$cleanName' added."
        }
    }

    fun deleteCustomAgent(agentId: String) {
        viewModelScope.launch {
            repository.deleteCustomAgent(agentId)
            if (_selectedAgent.value.id == agentId) {
                _selectedAgent.value = AgentCatalogue.ceoAgent
            }
            _statusBanner.value = "Custom specialist removed."
        }
    }

    fun scheduleQuickFollowUp(
        title: String,
        notes: String,
        category: String,
        agentId: String,
        delayHours: Int = 24
    ) {
        saveScheduledTask(
            existingId = 0L,
            title = title.take(80),
            notes = notes.take(1500),
            category = category,
            assignedAgentId = agentId,
            priority = "MEDIUM",
            scheduledAtMillis = System.currentTimeMillis() + delayHours * 3_600_000L,
            recurrence = "NONE",
            autoRunWithAi = true,
            reminderEnabled = false,
            checklistItems = emptyList()
        )
    }

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("userId") userId: String,
            @Assisted("displayName") displayName: String,
            @Assisted("email") email: String
        ): NexoraViewModel
    }
}
