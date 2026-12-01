package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.local.CachedKnowledgeEntity
import com.example.data.local.CachedProjectEntity
import com.example.data.local.CachedTaskEntity
import com.example.data.local.LocalDataRepository
import com.example.data.local.NexoraDao
import com.example.data.local.OfflineCommandEntity
import com.example.data.local.ScheduledTaskEntity
import com.example.domain.model.AgentTask
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.domain.model.KnowledgeEntry
import com.example.domain.model.NexoraProject
import com.example.domain.model.ProviderCategory
import com.example.domain.model.ProviderConfig
import com.example.domain.model.ProviderConnectionStatus
import com.example.domain.model.SpecialistAgent
import com.example.domain.model.TaskStatus
import com.example.domain.model.UserProfile
import com.example.domain.model.Workflow
import com.example.domain.model.WorkflowStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NexoraFirestoreRepository(
    private val db: FirebaseFirestore,
    private val dao: NexoraDao,
    private val auth: FirebaseAuth = Firebase.auth,
    private val localRepo: LocalDataRepository = LocalDataRepository(dao)
) {
    constructor(context: Context, dao: NexoraDao) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        dao = dao
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> safeSnapshotFlow(
        path: String,
        uid: String,
        sourceFlow: Flow<T>
    ): Flow<T> = flow {
        emitAll(
            sourceFlow.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    suspend fun ensureUserProfile(uid: String, displayName: String, email: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Signed-in user mismatch." }
            val ref = userDoc(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val profile = UserProfile(
                    userId = uid,
                    displayName = displayName.ifBlank { "Nexora Commander" },
                    email = email
                )
                ref.set(profile.toCreateMap(uid)).await()
            }
            seedDefaultProvidersIfEmpty(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun seedDefaultProvidersIfEmpty(uid: String) {
        val col = userDoc(uid).collection("providers")
        val existing = col.limit(1).get().await()
        if (existing.isEmpty) {
            val defaults = listOf(
                "gemini_ai_logic" to ProviderConfig(
                    name = "Google Gemini (Firebase AI Logic)",
                    category = ProviderCategory.LLM.name,
                    endpointUrl = "firebase://ai-logic",
                    selectedModel = "gemini-3.8-flash",
                    status = ProviderConnectionStatus.CONNECTED.name,
                    lastCheckedNote = "Provisioned via Firebase App Check"
                ),
                "gemini_nano_banana" to ProviderConfig(
                    name = "Google Nano Banana 2.1",
                    category = ProviderCategory.IMAGE.name,
                    endpointUrl = "firebase://ai-logic/image",
                    selectedModel = "gemini-nano-banana-2.1",
                    status = ProviderConnectionStatus.CONNECTED.name,
                    lastCheckedNote = "Ready for text-to-image & editing"
                ),
                "openai_compatible" to ProviderConfig(
                    name = "OpenAI Compatible LLM",
                    category = ProviderCategory.LLM.name,
                    endpointUrl = "https://api.openai.com/v1/models",
                    selectedModel = "gpt-4o",
                    status = ProviderConnectionStatus.DISCONNECTED.name,
                    lastCheckedNote = "Add endpoint & key to test"
                ),
                "anthropic_claude" to ProviderConfig(
                    name = "Anthropic Claude",
                    category = ProviderCategory.LLM.name,
                    endpointUrl = "https://api.anthropic.com/v1/models",
                    selectedModel = "claude-sonnet-4-20250514",
                    status = ProviderConnectionStatus.DISCONNECTED.name,
                    lastCheckedNote = "Add endpoint & key to test"
                ),
                "google_veo_video" to ProviderConfig(
                    name = "Video Generation Endpoint (Veo)",
                    category = ProviderCategory.VIDEO.name,
                    endpointUrl = "",
                    selectedModel = "veo-3",
                    status = ProviderConnectionStatus.DISCONNECTED.name,
                    lastCheckedNote = "Connect custom backend URL for video rendering"
                ),
                "web_search_provider" to ProviderConfig(
                    name = "Web Search Intelligence API",
                    category = ProviderCategory.SEARCH.name,
                    endpointUrl = "",
                    selectedModel = "search-v1",
                    status = ProviderConnectionStatus.DISCONNECTED.name,
                    lastCheckedNote = "Configure search API endpoint to enable live web fetch"
                ),
                "webhook_automation" to ProviderConfig(
                    name = "Automation Webhook Bridge",
                    category = ProviderCategory.AUTOMATION.name,
                    endpointUrl = "",
                    selectedModel = "webhook-post",
                    status = ProviderConnectionStatus.DISCONNECTED.name,
                    lastCheckedNote = "Configure webhook target URL"
                )
            )
            defaults.forEach { (docId, config) ->
                col.document(docId).set(config.toCreateMap(uid)).await()
            }
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        safeSnapshotFlow(
            path = "users/$uid",
            uid = uid,
            sourceFlow = userDoc(uid).snapshots().map { snap ->
                if (!snap.exists()) null
                else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        )

    fun observeTasks(uid: String): Flow<List<AgentTask>> =
        safeSnapshotFlow(
            path = "users/$uid/tasks",
            uid = uid,
            sourceFlow = userDoc(uid).collection("tasks").snapshots().map { snapshot ->
                val list = snapshot.toObjects(
                    AgentTask::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                localRepo.cacheTasks(
                    list.map { task ->
                        CachedTaskEntity(
                            id = task.id,
                            userId = uid,
                            title = task.title,
                            assignedAgentName = task.assignedAgentName,
                            status = task.status,
                            resultContent = task.resultContent,
                            updatedAtMillis = (task.updatedAt ?: task.createdAt)?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
                )
                list
            }
        )

    fun observeCachedTasks(uid: String): Flow<List<CachedTaskEntity>> = localRepo.observeCachedTasks(uid)

    fun observeProjects(uid: String): Flow<List<NexoraProject>> =
        safeSnapshotFlow(
            path = "users/$uid/projects",
            uid = uid,
            sourceFlow = userDoc(uid).collection("projects").snapshots().map { snapshot ->
                val list = snapshot.toObjects(
                    NexoraProject::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                localRepo.cacheProjects(
                    list.map { proj ->
                        CachedProjectEntity(
                            id = proj.id,
                            userId = uid,
                            title = proj.title,
                            department = proj.department,
                            summary = proj.summary,
                            agentName = proj.agentName,
                            status = proj.status,
                            updatedAtMillis = (proj.updatedAt ?: proj.createdAt)?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
                )
                list
            }
        )

    fun observeCachedProjects(uid: String): Flow<List<CachedProjectEntity>> =
        localRepo.observeCachedProjects(uid)

    fun observeOfflineCommands(uid: String): Flow<List<OfflineCommandEntity>> =
        localRepo.observeOfflineCommands(uid)

    suspend fun enqueueOfflineCommand(uid: String, commandText: String, modelName: String): Long =
        localRepo.enqueueOfflineCommand(uid, commandText, modelName)

    suspend fun deleteOfflineCommand(localId: Long) =
        localRepo.deleteOfflineCommand(localId)

    fun observeScheduledTasks(uid: String): Flow<List<ScheduledTaskEntity>> =
        localRepo.observeScheduledTasks(uid)

    suspend fun upsertScheduledTask(task: ScheduledTaskEntity): Long =
        localRepo.upsertScheduledTask(task)

    suspend fun deleteScheduledTask(taskId: Long) =
        localRepo.deleteScheduledTask(taskId)

    suspend fun clearAllLocalCache(uid: String) =
        localRepo.clearAllUserLocalCache(uid)

    fun observeConversations(uid: String): Flow<List<Conversation>> =
        safeSnapshotFlow(
            path = "users/$uid/conversations",
            uid = uid,
            sourceFlow = userDoc(uid).collection("conversations").snapshots().map { snapshot ->
                snapshot.toObjects(
                    Conversation::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
        )

    fun observeMessages(uid: String, conversationId: String): Flow<List<ChatMessage>> =
        safeSnapshotFlow(
            path = "users/$uid/conversations/$conversationId/messages",
            uid = uid,
            sourceFlow = userDoc(uid).collection("conversations")
                .document(conversationId)
                .collection("messages")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
        )

    fun observeWorkflows(uid: String): Flow<List<Workflow>> =
        safeSnapshotFlow(
            path = "users/$uid/workflows",
            uid = uid,
            sourceFlow = userDoc(uid).collection("workflows").snapshots().map { snapshot ->
                snapshot.toObjects(
                    Workflow::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
        )

    fun observeKnowledge(uid: String): Flow<List<KnowledgeEntry>> =
        safeSnapshotFlow(
            path = "users/$uid/knowledge",
            uid = uid,
            sourceFlow = userDoc(uid).collection("knowledge").snapshots().map { snapshot ->
                val list = snapshot.toObjects(
                    KnowledgeEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                dao.upsertKnowledge(
                    list.map { item ->
                        CachedKnowledgeEntity(
                            id = item.id,
                            userId = uid,
                            title = item.title,
                            category = item.category,
                            content = item.content,
                            updatedAtMillis = (item.updatedAt ?: item.createdAt)?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
                )
                list
            }
        )

    fun observeCachedKnowledge(uid: String): Flow<List<CachedKnowledgeEntity>> =
        dao.observeCachedKnowledge(uid)

    fun observeProviders(uid: String): Flow<List<ProviderConfig>> =
        safeSnapshotFlow(
            path = "users/$uid/providers",
            uid = uid,
            sourceFlow = userDoc(uid).collection("providers").snapshots().map { snapshot ->
                snapshot.toObjects(
                    ProviderConfig::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.name }
            }
        )

    suspend fun createTask(task: AgentTask): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("tasks").document()
            path = ref.path
            ref.set(task.toCreateMap(uid)).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTaskExecution(
        taskId: String,
        status: TaskStatus,
        resultContent: String,
        tokensEstimated: Long,
        requiresApproval: Boolean? = null
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID cannot be blank" }
            val ref = userDoc(uid).collection("tasks").document(taskId)
            path = ref.path
            val payload = mutableMapOf<String, Any>(
                "status" to status.name,
                "resultContent" to resultContent.take(60000),
                "tokensEstimated" to tokensEstimated.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (requiresApproval != null) {
                payload["requiresApproval"] = requiresApproval
            }
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/$taskId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("tasks").document(taskId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createProject(project: NexoraProject): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("projects").document()
            path = ref.path
            ref.set(project.toCreateMap(uid)).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createOrGetConversation(
        existingId: String?,
        title: String,
        agentId: String,
        agentName: String,
        lastMessage: String
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("conversations")
            if (!existingId.isNullOrBlank()) {
                val ref = col.document(existingId)
                path = ref.path
                ref.update(
                    mapOf(
                        "agentId" to agentId.take(80),
                        "agentName" to agentName.take(120),
                        "lastMessage" to lastMessage.take(2000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(existingId)
            } else {
                val ref = col.document()
                path = ref.path
                val conv = Conversation(
                    title = title.ifBlank { "Nexora Command Session" },
                    agentId = agentId,
                    agentName = agentName,
                    lastMessage = lastMessage
                )
                ref.set(conv.toCreateMap(uid)).await()
                Result.success(ref.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addMessage(conversationId: String, message: ChatMessage): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document()
            path = ref.path
            ref.set(message.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createWorkflow(workflow: Workflow): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workflows"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("workflows").document()
            path = ref.path
            ref.set(workflow.toCreateMap(uid)).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkflowRun(
        workflowId: String,
        status: WorkflowStatus,
        lastRunLog: String,
        incrementRunCount: Boolean
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workflows/$workflowId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("workflows").document(workflowId)
            path = ref.path
            val updates = mutableMapOf<String, Any>(
                "status" to status.name,
                "lastRunLog" to lastRunLog.take(8000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (incrementRunCount) {
                updates["runCount"] = FieldValue.increment(1L)
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkflow(workflowId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workflows/$workflowId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("workflows").document(workflowId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveKnowledgeEntry(entry: KnowledgeEntry): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/knowledge"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("knowledge").document()
            path = ref.path
            ref.set(entry.toCreateMap(uid)).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteKnowledgeEntry(entryId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/knowledge/$entryId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("knowledge").document(entryId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProviderConfig(
        providerId: String,
        endpointUrl: String,
        selectedModel: String,
        status: ProviderConnectionStatus,
        note: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/providers/$providerId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("providers").document(providerId)
            path = ref.path
            ref.update(
                mapOf(
                    "endpointUrl" to endpointUrl.take(500),
                    "selectedModel" to selectedModel.take(120),
                    "status" to status.name,
                    "lastCheckedNote" to note.take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordAiUsage(tokensAdded: Long, imagesAdded: Long = 0L): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "tokensUsedToday" to FieldValue.increment(tokensAdded.coerceAtLeast(0L)),
                    "totalRequests" to FieldValue.increment(1L),
                    "imagesGenerated" to FieldValue.increment(imagesAdded.coerceAtLeast(0L)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGovernanceSettings(
        dailyTokenLimit: Long,
        monthlyBudgetUsd: Double,
        emergencyStop: Boolean,
        preferredModel: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "dailyTokenLimit" to dailyTokenLimit.coerceIn(1000L, 10_000_000L),
                    "monthlyBudgetUsd" to monthlyBudgetUsd.coerceIn(0.0, 100_000.0),
                    "emergencyStop" to emergencyStop,
                    "preferredModel" to preferredModel.take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeCustomAgents(uid: String): Flow<List<SpecialistAgent>> =
        localRepo.observeCustomAgents(uid)

    suspend fun upsertCustomAgent(uid: String, agent: SpecialistAgent) {
        localRepo.upsertCustomAgent(uid, agent)
    }

    suspend fun deleteCustomAgent(agentId: String) {
        localRepo.deleteCustomAgent(agentId)
    }

    fun observeAiCacheCount(): Flow<Int> =
        localRepo.observeAiCacheCount()

    suspend fun clearAiResponseCache() {
        localRepo.clearAiResponseCache()
    }
}
