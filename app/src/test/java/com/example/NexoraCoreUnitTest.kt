package com.example

import android.graphics.Bitmap
import com.example.MainActivity
import com.example.NexoraApplication
import com.example.core.AnalyticsAndExportHelper
import com.example.core.NetworkMonitor
import com.example.core.TokenAndQuotaManager
import com.example.data.ai.ExternalLlmClient
import com.example.data.ai.QuotaExceededException
import com.example.data.local.ChecklistSubItem
import com.example.data.local.LocalDataRepository
import com.example.di.DatabaseModule
import com.example.di.FirebaseModule
import com.example.di.RepositoryModule
import com.example.domain.video.NexoraVideoEngine
import com.example.domain.model.VideoClipSegment
import com.example.domain.agent.BaseSpecialistAgent
import com.example.domain.agent.ExecutableSpecialistAgent
import com.example.domain.model.AgentCatalogue
import com.example.domain.model.AgentExecutionRequest
import com.example.domain.model.AgentExecutionResult
import com.example.domain.model.AgentTask
import com.example.domain.model.NexoraProject
import com.example.domain.model.SpecializedAgent
import com.example.domain.model.StudioDepartment
import com.example.domain.model.UserProfile
import com.example.domain.orchestrator.CEOOrchestratorAgent
import com.example.domain.orchestrator.CeoDecompositionPlan
import com.example.domain.orchestrator.OrchestratedSubTask
import com.example.domain.orchestrator.PlannedSubTaskSpec
import com.example.domain.orchestrator.SubTaskStatus
import com.example.domain.orchestrator.TaskPriority
import com.example.ui.viewmodel.NexoraViewModel
import java.util.Calendar
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraCoreUnitTest {

    @Test
    fun agentCatalogue_hasCeoAnd40UniqueSpecialists() {
        val agents = AgentCatalogue.specialistAgents
        assertEquals(41, agents.size)
        val uniqueIds = agents.map { it.id }.toSet()
        assertEquals(41, uniqueIds.size)
        assertTrue(agents.all {
            it is SpecializedAgent &&
                it.id.isNotBlank() &&
                it.name.isNotBlank() &&
                it.instructions.isNotBlank() &&
                it.capabilities.isNotEmpty() &&
                it.preferredModel.isNotBlank()
        })
    }

    @Test
    fun studioDepartments_mapToValidAgents() {
        val ids = AgentCatalogue.specialistAgents.map { it.id }.toSet()
        StudioDepartment.entries.forEach { dept ->
            assertTrue("Missing agent ${dept.agentId} for ${dept.id}", dept.agentId in ids)
        }
    }

    @Test
    fun csvParser_computesAccurateStatistics() {
        val csv = """
            Month,Revenue,Users
            Jan,100,10
            Feb,200,20
            Mar,300,30
        """.trimIndent()
        val summary = AnalyticsAndExportHelper.parseCsv(csv)
        assertNotNull(summary)
        summary!!
        assertEquals(3, summary.rowCount)
        assertEquals("Revenue", summary.metricColumn)
        assertEquals(100.0, summary.min, 0.001)
        assertEquals(300.0, summary.max, 0.001)
        assertEquals(200.0, summary.average, 0.001)
        assertEquals(600.0, summary.sum, 0.001)
    }

    @Test
    fun firestoreCreateMaps_neverContainIdKey() {
        val uid = "user_123"
        val profileMap = UserProfile(id = "doc_id", userId = uid).toCreateMap(uid)
        val projectMap = NexoraProject(id = "p_id", title = "Test").toCreateMap(uid)
        val taskMap = AgentTask(id = "t_id", title = "Task", prompt = "Run").toCreateMap(uid)

        assertFalse(profileMap.containsKey("id"))
        assertFalse(projectMap.containsKey("id"))
        assertFalse(taskMap.containsKey("id"))
    }

    @Test
    fun hiltModules_provideSingletonScopedDependencies() {
        assertTrue(android.app.Application::class.java.isAssignableFrom(NexoraApplication::class.java))
        assertTrue(androidx.activity.ComponentActivity::class.java.isAssignableFrom(MainActivity::class.java))

        val dbMethods = DatabaseModule::class.java.declaredMethods.associateBy { it.name }
        val firebaseMethods = FirebaseModule::class.java.declaredMethods.associateBy { it.name }
        val repoMethods = RepositoryModule::class.java.declaredMethods.associateBy { it.name }

        listOf(
            dbMethods["provideNexoraDatabase"],
            dbMethods["provideNexoraDao"],
            dbMethods["provideLocalDataRepository"],
            dbMethods["provideDataStorePrefs"],
            firebaseMethods["provideFirebaseAuth"],
            firebaseMethods["provideFirebaseFirestore"],
            firebaseMethods["provideNexoraAiService"],
            repoMethods["provideNetworkMonitor"],
            repoMethods["provideTokenAndQuotaManager"],
            repoMethods["provideNexoraVideoEngine"],
            repoMethods["provideNexoraFirestoreRepository"],
            repoMethods["provideTaskReminderScheduler"],
            repoMethods["provideSpecialistAgentFactory"],
            repoMethods["provideOrchestratorBackend"],
            repoMethods["provideCeoOrchestratorAgent"]
        ).forEach { method ->
            assertNotNull("Expected Hilt provider method missing", method)
            assertTrue("${method!!.name} must be @Singleton", method.isAnnotationPresent(Singleton::class.java))
        }

        val factoryCreate = NexoraViewModel.Factory::class.java.declaredMethods
            .firstOrNull { it.name == "create" }
        assertNotNull(factoryCreate)
        assertEquals(3, factoryCreate!!.parameterCount)
    }

    @Test
    fun networkMonitor_supportsFakeInjectionForTests() {
        val offlineMonitor = NetworkMonitor { false }
        val onlineMonitor = NetworkMonitor { true }
        assertFalse(offlineMonitor.isOnline())
        assertTrue(onlineMonitor.isOnline())
        assertNotNull(FirebaseModule.provideNexoraAiService())
    }

    @Test
    fun ceoOrchestrator_decomposesRunsParallelAndPropagatesContext() = runTest {
        val capturedContexts = mutableMapOf<Int, String>()
        val backend = object : CEOOrchestratorAgent.OrchestratorBackend {
            override suspend fun decomposeGoal(userInput: String, knowledgeContext: String): CeoDecompositionPlan =
                CeoDecompositionPlan(
                    planTitle = "Product Launch Package",
                    category = "Business & Strategy",
                    leadAgentId = "startup_advisor",
                    reasoning = "Research and copywriting run first in parallel, then presentation synthesizes.",
                    subTasks = listOf(
                        PlannedSubTaskSpec(
                            orderIndex = 1,
                            title = "Market Research",
                            instruction = "Analyze target audience",
                            assignedAgentId = "research_expert",
                            priority = TaskPriority.HIGH,
                            canRunInParallel = true
                        ),
                        PlannedSubTaskSpec(
                            orderIndex = 2,
                            title = "Launch Copy",
                            instruction = "Draft launch messaging",
                            assignedAgentId = "content_writer",
                            priority = TaskPriority.MEDIUM,
                            canRunInParallel = true
                        ),
                        PlannedSubTaskSpec(
                            orderIndex = 3,
                            title = "Executive Deck",
                            instruction = "Build final pitch summary",
                            assignedAgentId = "presentation_designer",
                            priority = TaskPriority.URGENT,
                            canRunInParallel = false,
                            dependsOnOrders = listOf(1, 2)
                        )
                    )
                )

            override suspend fun executeSubTask(
                subTask: OrchestratedSubTask,
                priorContext: String,
                memoryContext: String,
                attachedImage: Bitmap?,
                onPartial: (String) -> Unit
            ): String {
                capturedContexts[subTask.orderIndex] = priorContext
                delay(10)
                val out = "Output for ${subTask.title} by ${subTask.assignedAgent.id}"
                onPartial(out)
                return out
            }

            override suspend fun synthesizeOutputs(rootGoal: String, completedSubTasks: List<OrchestratedSubTask>): String =
                "Synthesized ${completedSubTasks.size} outputs for: $rootGoal"
        }

        val ceo = CEOOrchestratorAgent(backend = backend, maxTransientRetries = 1)
        val initial = ceo.planAndEnqueue("Launch our Android productivity app")
        assertEquals(3, initial.totalCount)
        assertEquals("startup_advisor", initial.leadAgent.id)
        assertTrue(initial.subTasks.all { it.status == SubTaskStatus.QUEUED })

        val finished = ceo.executeQueue()
        assertEquals(3, finished.completedCount)
        assertEquals(0, finished.pendingCount)
        assertEquals("Synthesized 3 outputs for: Launch our Android productivity app", finished.synthesizedResult)
        assertTrue(capturedContexts[3].orEmpty().contains("Output for Market Research"))
        assertTrue(capturedContexts[3].orEmpty().contains("Output for Launch Copy"))
    }

    @Test
    fun ceoOrchestrator_enforcesApprovalGateAndRetriesTransientErrors() = runTest {
        var step1Calls = 0
        val backend = object : CEOOrchestratorAgent.OrchestratorBackend {
            override suspend fun decomposeGoal(userInput: String, knowledgeContext: String): CeoDecompositionPlan =
                CeoDecompositionPlan(
                    planTitle = "Guarded Automation",
                    category = "Automation",
                    leadAgentId = "automation_engineer",
                    reasoning = "Step 1 retries once; Step 2 requires approval.",
                    subTasks = listOf(
                        PlannedSubTaskSpec(
                            orderIndex = 1,
                            title = "Prepare Payload",
                            instruction = "Build webhook payload",
                            assignedAgentId = "coding_expert",
                            priority = TaskPriority.HIGH,
                            requiresApproval = false
                        ),
                        PlannedSubTaskSpec(
                            orderIndex = 2,
                            title = "Dispatch Campaign",
                            instruction = "Send external webhook",
                            assignedAgentId = "automation_engineer",
                            priority = TaskPriority.MEDIUM,
                            dependsOnOrders = listOf(1),
                            requiresApproval = true
                        )
                    )
                )

            override suspend fun executeSubTask(
                subTask: OrchestratedSubTask,
                priorContext: String,
                memoryContext: String,
                attachedImage: Bitmap?,
                onPartial: (String) -> Unit
            ): String {
                if (subTask.orderIndex == 1) {
                    step1Calls += 1
                    if (step1Calls == 1) throw IllegalStateException("Transient network glitch")
                }
                return "Done ${subTask.orderIndex}"
            }

            override suspend fun synthesizeOutputs(rootGoal: String, completedSubTasks: List<OrchestratedSubTask>): String =
                "Final OK (${completedSubTasks.size})"
        }

        val ceo = CEOOrchestratorAgent(backend = backend, maxTransientRetries = 1)
        ceo.planAndEnqueue("Deploy webhook automation")
        val pausedSnapshot = ceo.executeQueue()

        assertEquals(2, step1Calls)
        assertEquals(SubTaskStatus.COMPLETED, pausedSnapshot.subTasks[0].status)
        assertEquals(SubTaskStatus.WAITING_APPROVAL, pausedSnapshot.subTasks[1].status)

        val approvedSnapshot = ceo.approveSubTaskAndResume(pausedSnapshot.subTasks[1].id)
        assertEquals(2, approvedSnapshot.completedCount)
        assertEquals(SubTaskStatus.COMPLETED, approvedSnapshot.subTasks[1].status)
        assertEquals("Final OK (2)", approvedSnapshot.synthesizedResult)
    }

    @Test
    fun scheduledTaskUtilities_recurrenceAndChecklistRoundTripCorrectly() {
        val checklist = listOf(
            ChecklistSubItem(done = true, label = "Review PR"),
            ChecklistSubItem(done = false, label = "Publish APK")
        )
        val serialized = LocalDataRepository.serializeChecklist(checklist)
        val parsed = LocalDataRepository.parseChecklist(serialized)
        assertEquals(checklist, parsed)

        // Friday Nov 27, 2026 -> WEEKDAYS next occurrence should jump to Monday Nov 30, 2026
        val fridayCal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 27, 9, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nextWeekdayMillis = LocalDataRepository.computeNextOccurrenceMillis(fridayCal.timeInMillis, "WEEKDAYS")
        assertNotNull(nextWeekdayMillis)
        val nextCal = Calendar.getInstance().apply { timeInMillis = nextWeekdayMillis!! }
        assertEquals(Calendar.MONDAY, nextCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(30, nextCal.get(Calendar.DAY_OF_MONTH))

        assertNull(LocalDataRepository.computeNextOccurrenceMillis(fridayCal.timeInMillis, "NONE"))
    }

    @Test
    fun specializedAgent_capabilityMatchingAndSystemInstructionBuildAccurately() {
        val androidMatches = AgentCatalogue.rankSpecialists("Kotlin Compose Android")
        assertTrue(androidMatches.isNotEmpty())
        assertEquals("android_developer", androidMatches.first().agent.id)

        val videoMatches = AgentCatalogue.rankSpecialists("YouTube Shorts storyboard")
        assertTrue(videoMatches.isNotEmpty())
        assertEquals("video_director", videoMatches.first().agent.id)

        val agent: SpecializedAgent = AgentCatalogue.findById("android_developer")
        val prompt = agent.buildSystemInstruction(
            memoryContext = "Target minSdk 24",
            upstreamContext = "Product brief ready"
        )
        assertTrue(prompt.contains(agent.instructions))
        assertTrue(prompt.contains(agent.capabilities.first()))
        assertTrue(prompt.contains("Target minSdk 24"))
        assertTrue(prompt.contains("Product brief ready"))
    }

    @Test
    fun baseSpecialistAgent_executesStreamingRequestToCompletion() = runTest {
        val spec = AgentCatalogue.findById("coding_expert")
        val agent: ExecutableSpecialistAgent = object : BaseSpecialistAgent(spec) {
            override fun executeStream(request: AgentExecutionRequest): Flow<AgentExecutionResult> = flow {
                val resolvedModel = resolveModelName(request)
                emit(
                    AgentExecutionResult(
                        agentId = id,
                        agentName = name,
                        modelUsed = resolvedModel,
                        content = "Partial",
                        isStreaming = true,
                        isSuccess = true
                    )
                )
                emit(
                    AgentExecutionResult(
                        agentId = id,
                        agentName = name,
                        modelUsed = resolvedModel,
                        content = "Final answer for: ${request.prompt}",
                        isStreaming = false,
                        isSuccess = true,
                        estimatedTokens = estimateTokens(request.prompt, "Final answer")
                    )
                )
            }
        }

        val result = agent.execute(AgentExecutionRequest(prompt = "Write clean Flow"))
        assertTrue(result.isSuccess)
        assertFalse(result.isStreaming)
        assertEquals("coding_expert", result.agentId)
        assertEquals(spec.preferredModel, result.modelUsed)
        assertEquals("Final answer for: Write clean Flow", result.content)
        assertTrue(result.estimatedTokens >= 30L)
    }

    @Test
    fun tokenAndQuotaManager_compressesRoutesAndRotatesKeysSafely() {
        val manager = TokenAndQuotaManager()
        val optimized = manager.optimizeRequest(
            agentId = "research_expert",
            requestedModel = "gemini-3.8-flash",
            rawPrompt = "Hello   how   are   you   today?",
            rawMemoryContext = "Note A\nNote A\nNote B",
            smartTokenSaver = true,
            hasMedia = false
        )
        assertEquals("gemini-3.5-flash-lite", optimized.selectedModel)
        assertTrue(optimized.charsSaved > 0)
        assertFalse(optimized.optimizedPrompt.contains("   "))

        val key1 = manager.buildCacheKey("a", "m", "Hello   World", false)
        val key2 = manager.buildCacheKey("a", "m", "hello world", false)
        assertEquals(key1, key2)

        val pool = listOf("key_alpha", "key_beta")
        val firstPick = manager.pickAvailableKey("openai", pool, nowMillis = 1000L)
        assertEquals("key_alpha", firstPick)
        manager.markKeyCooldown("openai", "key_alpha", cooldownMillis = 60_000L, nowMillis = 1000L)
        val rotatedPick = manager.pickAvailableKey("openai", pool, nowMillis = 2000L)
        assertEquals("key_beta", rotatedPick)
        assertTrue(manager.isQuotaOrRateLimitError(QuotaExceededException("HTTP 429 rate limit")))
    }

    @Test
    fun externalLlmClient_resolvesEndpointsAccurately() {
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            ExternalLlmClient.resolveOpenAiChatUrl("https://api.openai.com/v1/models")
        )
        assertEquals(
            "https://openrouter.ai/api/v1/chat/completions",
            ExternalLlmClient.resolveOpenAiChatUrl("https://openrouter.ai/api/v1")
        )
        assertEquals(
            "https://api.anthropic.com/v1/messages",
            ExternalLlmClient.resolveAnthropicMessagesUrl("https://api.anthropic.com/v1/messages")
        )
        assertEquals(
            "https://api.anthropic.com/v1/messages",
            ExternalLlmClient.resolveAnthropicMessagesUrl("https://api.anthropic.com")
        )
    }

    @Test
    fun nexoraVideoEngine_buildsValidCmx3600EdlScript() {
        val clips = listOf(
            VideoClipSegment(
                id = "c1",
                index = 1,
                title = "Opening Hook",
                startMs = 2_000L,
                endMs = 10_000L,
                viralityScore = 95,
                hookReason = "Strong hook",
                captionText = "Hook",
                effectPreset = "Cinematic",
                selected = true
            ),
            VideoClipSegment(
                id = "c2",
                index = 2,
                title = "Skipped Filler",
                startMs = 11_000L,
                endMs = 15_000L,
                viralityScore = 30,
                hookReason = "Slow",
                captionText = "Filler",
                effectPreset = "Natural",
                selected = false
            )
        )
        val edl = NexoraVideoEngine.buildEdlScript("Viral Launch", clips)
        assertTrue(edl.contains("TITLE: VIRAL LAUNCH"))
        assertTrue(edl.contains("001  AX       V     C        00:00:02:00 00:00:10:00 00:00:00:00 00:00:08:00"))
        assertFalse(edl.contains("Skipped Filler"))
        assertEquals("01:05", NexoraVideoEngine.formatMmSs(65_000L))
    }
}
