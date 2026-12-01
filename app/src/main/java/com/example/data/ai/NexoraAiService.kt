package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.core.DataStorePrefs
import com.example.core.TokenAndQuotaManager
import com.example.data.local.CachedAiResponseEntity
import com.example.data.local.NexoraDao
import com.example.domain.model.AgentCatalogue
import com.example.domain.model.AutonomousEditPlan
import com.example.domain.model.OrchestrationPlan
import com.example.domain.model.QuizQuestion
import com.example.domain.model.SpecialistAgent
import com.example.domain.model.StoryboardResult
import com.example.domain.model.StoryboardScene
import com.example.domain.model.VideoAspectPreset
import com.example.domain.model.VideoClipSegment
import com.example.domain.model.VideoColorGrade
import com.example.domain.model.VideoSourceMetadata
import com.example.domain.orchestrator.CeoDecompositionPlan
import com.example.domain.orchestrator.PlannedSubTaskSpec
import com.example.domain.orchestrator.TaskPriority
import com.example.domain.video.NexoraVideoEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "NexoraAiService"

class NexoraAiService {

    @Volatile
    private var tokenManager: TokenAndQuotaManager? = null

    @Volatile
    private var nexoraDao: NexoraDao? = null

    @Volatile
    private var dataStorePrefs: DataStorePrefs? = null

    private val externalClient by lazy { ExternalLlmClient() }

    fun attachOptimizationShield(
        manager: TokenAndQuotaManager,
        dao: NexoraDao,
        prefs: DataStorePrefs
    ) {
        this.tokenManager = manager
        this.nexoraDao = dao
        this.dataStorePrefs = prefs
    }

    private val defaultModel by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    private val fastLiteModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite")
    }

    private val plannerModel by lazy {
        val planSchema = Schema.obj(
            properties = mapOf(
                "category" to Schema.string(description = "Department category such as Research, Coding, Video, Image, Audio, Automation, SEO, Marketing, Documents, Analytics, Business, Education, Productivity"),
                "selectedAgentId" to Schema.string(description = "Best matching agent ID from the provided agent directory"),
                "selectedAgentName" to Schema.string(description = "Display name of the selected specialist agent"),
                "title" to Schema.string(description = "Concise 3-7 word title for the task"),
                "steps" to Schema.array(items = Schema.string(), description = "3 to 6 concrete execution steps"),
                "requiresApproval" to Schema.boolean(description = "True only if task involves external publishing, sending emails/messages, financial actions, or deletion"),
                "recommendedModel" to Schema.enumeration(
                    values = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-4-argon"),
                    description = "Recommended Gemini model ID"
                ),
                "reasoning" to Schema.string(description = "Brief 1-2 sentence explanation of why this specialist and plan were chosen")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = planSchema
            }
        )
    }

    private val storyboardModel by lazy {
        val sceneSchema = Schema.obj(
            properties = mapOf(
                "sceneNumber" to Schema.integer(),
                "durationSeconds" to Schema.integer(),
                "visualPrompt" to Schema.string(),
                "voiceoverLine" to Schema.string(),
                "cameraDirection" to Schema.string()
            )
        )
        val storyboardSchema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string(),
                "hook" to Schema.string(),
                "scenes" to Schema.array(items = sceneSchema),
                "srtSubtitles" to Schema.string(description = "Complete valid SRT formatted subtitles for the scenes")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = storyboardSchema
            }
        )
    }

    private val videoEditPlanModel by lazy {
        val clipSchema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Punchy clip title"),
                "startSeconds" to Schema.integer(description = "Start timestamp in integer seconds"),
                "endSeconds" to Schema.integer(description = "End timestamp in integer seconds"),
                "viralityScore" to Schema.integer(description = "Score from 60 to 99"),
                "hookReason" to Schema.string(description = "Why this segment hooks viewers"),
                "captionText" to Schema.string(description = "Bold CapCut-style on-screen hook caption"),
                "effectPreset" to Schema.string(description = "Transition or visual pace preset e.g. Zoom Punch, Whip Pan, J-Cut")
            )
        )
        val editPlanSchema = Schema.obj(
            properties = mapOf(
                "projectTitle" to Schema.string(),
                "styleSummary" to Schema.string(),
                "recommendedGrade" to Schema.enumeration(
                    values = VideoColorGrade.entries.map { it.name }
                ),
                "recommendedAspect" to Schema.enumeration(
                    values = VideoAspectPreset.entries.map { it.name }
                ),
                "recommendedSpeed" to Schema.double(description = "Playback pace multiplier such as 1.0 or 1.25"),
                "clips" to Schema.array(items = clipSchema, description = "3 to 5 best highlight clip cuts"),
                "srtSubtitles" to Schema.string(description = "Valid SRT subtitles covering the viral clips"),
                "directorNotes" to Schema.string(description = "DaVinci Resolve / CapCut editing rationale & pacing cues")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = editPlanSchema
            }
        )
    }

    private val workflowModel by lazy {
        val wfSchema = Schema.obj(
            properties = mapOf(
                "name" to Schema.string(),
                "triggerType" to Schema.enumeration(
                    values = listOf("MANUAL", "SCHEDULE", "WEBHOOK", "EVENT")
                ),
                "description" to Schema.string(),
                "steps" to Schema.array(items = Schema.string(), description = "3 to 8 concrete workflow steps formatted like [Trigger] ..., [Condition] ..., [Action] ...")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = wfSchema
            }
        )
    }

    private val quizModel by lazy {
        val questionSchema = Schema.obj(
            properties = mapOf(
                "question" to Schema.string(),
                "options" to Schema.array(items = Schema.string()),
                "correctIndex" to Schema.integer(),
                "explanation" to Schema.string()
            )
        )
        val quizSchema = Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(items = questionSchema)
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizSchema
            }
        )
    }

    private val decompositionModel by lazy {
        val subTaskSchema = Schema.obj(
            properties = mapOf(
                "orderIndex" to Schema.integer(description = "1-based step index"),
                "title" to Schema.string(description = "Short actionable sub-task title"),
                "instruction" to Schema.string(description = "Detailed specialist prompt for this sub-task"),
                "assignedAgentId" to Schema.string(description = "Best matching agent ID from the directory"),
                "priority" to Schema.enumeration(
                    values = listOf("URGENT", "HIGH", "MEDIUM", "LOW"),
                    description = "Execution priority"
                ),
                "canRunInParallel" to Schema.boolean(description = "True if independent and safe to run concurrently with other steps at the same stage"),
                "dependsOnOrders" to Schema.array(
                    items = Schema.integer(),
                    description = "Step orderIndex numbers that must finish before this sub-task runs; empty if independent"
                ),
                "requiresApproval" to Schema.boolean(description = "True only if this step publishes externally, sends emails/messages, deletes data, or makes financial actions"),
                "recommendedModel" to Schema.enumeration(
                    values = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-4-argon")
                )
            )
        )
        val decompositionSchema = Schema.obj(
            properties = mapOf(
                "planTitle" to Schema.string(description = "Concise 3-7 word overarching mission title"),
                "category" to Schema.string(description = "Primary department category"),
                "leadAgentId" to Schema.string(description = "Primary specialist agent ID"),
                "reasoning" to Schema.string(description = "Brief 1-2 sentence orchestration strategy"),
                "subTasks" to Schema.array(
                    items = subTaskSchema,
                    description = "2 to 5 structured sub-tasks when complex, or 1-2 focused sub-tasks for simple requests"
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = decompositionSchema
            }
        )
    }

    suspend fun enhancePrompt(rawPrompt: String): String {
        val cleaned = rawPrompt.trim()
        if (cleaned.isBlank()) return ""
        val cacheMgr = tokenManager
        val dao = nexoraDao
        val cacheKey = cacheMgr?.buildCacheKey("prompt_enhancer", "gemini-3.5-flash-lite", cleaned, false)
        if (cacheKey != null && dao != null) {
            val hit = withContext(Dispatchers.IO) {
                dao.getValidCachedAiResponse(cacheKey, System.currentTimeMillis())
            }
            if (hit != null) {
                cacheMgr.recordCacheHit(hit.estimatedTokensSaved)
                return hit.responseText
            }
        }
        val response = withTimeout(30_000L) {
            fastLiteModel.generateContent(
                "Rewrite this user prompt into a crisp, high-signal expert prompt (under 90 words) with clear format & goal. Return ONLY the enhanced prompt text:\n$cleaned"
            )
        }
        val enhanced = response.text?.trim()?.takeIf { it.isNotBlank() } ?: cleaned
        if (cacheKey != null && dao != null) {
            withContext(Dispatchers.IO) {
                dao.upsertCachedAiResponse(
                    CachedAiResponseEntity(
                        cacheKey = cacheKey,
                        agentId = "prompt_enhancer",
                        modelName = "gemini-3.5-flash-lite",
                        promptPreview = cleaned.take(80),
                        responseText = enhanced,
                        estimatedTokensSaved = ((cleaned.length + enhanced.length) / 4L).coerceAtLeast(30L)
                    )
                )
            }
        }
        return enhanced
    }

    suspend fun planWithCeoOrchestrator(
        userCommand: String,
        knowledgeContext: String = ""
    ): OrchestrationPlan {
        val directorySummary = AgentCatalogue.specialistAgents.joinToString("\n") {
            "- ${it.id}: ${it.name} (${it.department.label}) — ${it.roleTitle}"
        }
        val prompt = buildString {
            appendLine("You are the CEO Orchestrator of NEXORA AI.")
            appendLine("Route the user's natural language command to the single best specialist agent and create a structured execution plan.")
            appendLine("Available Specialist Agents:")
            appendLine(directorySummary)
            if (knowledgeContext.isNotBlank()) {
                appendLine("\nRelevant Personal Memory Context:")
                appendLine(knowledgeContext.take(1200))
            }
            appendLine("\nUser Command: $userCommand")
        }

        val response = withTimeout(45_000L) {
            plannerModel.generateContent(prompt)
        }
        val jsonStr = response.text ?: throw IllegalStateException("Planner returned empty JSON.")
        val json = JSONObject(jsonStr)
        val agentId = json.optString("selectedAgentId", "personal_assistant")
        val matched = AgentCatalogue.findById(agentId)
        val stepsArr = json.optJSONArray("steps")
        val steps = if (stepsArr != null) {
            (0 until stepsArr.length()).map { stepsArr.optString(it) }.filter { it.isNotBlank() }
        } else {
            listOf("Analyze request", "Synthesize specialist output", "Verify and deliver")
        }

        return OrchestrationPlan(
            category = json.optString("category", matched.department.label),
            selectedAgentId = matched.id,
            selectedAgentName = matched.name,
            title = json.optString("title", userCommand.take(50)),
            steps = steps,
            requiresApproval = json.optBoolean("requiresApproval", matched.requiresApprovalForExternal),
            recommendedModel = json.optString("recommendedModel", matched.preferredModel),
            reasoning = json.optString("reasoning", "Routed to ${matched.name} for specialized execution.")
        )
    }

    fun executeAgentStream(
        agent: SpecialistAgent,
        prompt: String,
        modelName: String = agent.preferredModel,
        memoryContext: String = "",
        attachedImage: Bitmap? = null,
        bypassCache: Boolean = false
    ): Flow<String> = flow {
        val shield = tokenManager
        val dao = nexoraDao
        val prefs = dataStorePrefs

        val smartSaver = prefs?.smartTokenSaverEnabled?.first() ?: true
        val cacheEnabled = prefs?.responseCacheEnabled?.first() ?: true
        val activeProviderId = prefs?.activeLlmProviderId?.first() ?: "gemini_ai_logic"

        val opt = shield?.optimizeRequest(
            agentId = agent.id,
            requestedModel = modelName,
            rawPrompt = prompt,
            rawMemoryContext = memoryContext,
            smartTokenSaver = smartSaver,
            hasMedia = attachedImage != null
        )
        val finalPrompt = opt?.optimizedPrompt ?: prompt
        val finalMemory = opt?.optimizedMemory ?: memoryContext
        val optimalModel = opt?.selectedModel ?: modelName
        val cacheKey = opt?.cacheKey

        // 1. Semantic Zero-Token Cache Check
        if (!bypassCache && cacheEnabled && attachedImage == null && cacheKey != null && dao != null) {
            val cached = withContext(Dispatchers.IO) {
                dao.getValidCachedAiResponse(cacheKey, System.currentTimeMillis())
            }
            if (cached != null && cached.responseText.isNotBlank()) {
                withContext(Dispatchers.IO) { dao.incrementAiCacheHit(cacheKey) }
                shield?.recordCacheHit(cached.estimatedTokensSaved)
                emit(cached.responseText)
                return@flow
            }
        }

        val systemText = agent.buildSystemInstruction(memoryContext = finalMemory)

        // 2. External Multi-Key Pool Execution (OpenAI / Anthropic / OpenRouter) if selected by user
        if (attachedImage == null && activeProviderId != "gemini_ai_logic" && prefs != null && shield != null) {
            val keyPool = prefs.getProviderKeyPool(activeProviderId)
            if (keyPool.isNotEmpty()) {
                val (endpoint, extModel) = when (activeProviderId) {
                    "anthropic_claude" -> "https://api.anthropic.com/v1/messages" to "claude-sonnet-4-20250514"
                    else -> "https://api.openai.com/v1/chat/completions" to "gpt-4o-mini"
                }
                try {
                    val resultText = externalClient.executeWithKeyRotation(
                        providerId = activeProviderId,
                        endpointUrl = endpoint,
                        modelName = extModel,
                        systemInstruction = systemText,
                        prompt = finalPrompt,
                        keyPool = keyPool,
                        tokenManager = shield
                    )
                    cacheResponseIfEligible(dao, cacheKey, agent.id, extModel, finalPrompt, resultText)
                    emit(resultText)
                    return@flow
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "External provider $activeProviderId failed, failing over to Firebase Gemini", e)
                    shield.recordQuotaFailover(activeProviderId, optimalModel)
                }
            }
        }

        // 3. Firebase AI Logic Execution with Automatic Model-Tier Quota Failover
        val candidateModels = (shield?.fallbackModelChain(optimalModel) ?: listOf(optimalModel))
            .map {
                when (it) {
                    "gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-4-argon" -> it
                    else -> "gemini-3.8-flash"
                }
            }
            .distinct()

        var lastError: Throwable? = null
        for ((idx, candidateModel) in candidateModels.withIndex()) {
            val accumulated = StringBuilder()
            try {
                val model = Firebase.ai.generativeModel(
                    modelName = candidateModel,
                    systemInstruction = content { text(systemText) }
                )
                val inputContent = content {
                    if (attachedImage != null) {
                        image(attachedImage)
                    }
                    text(finalPrompt)
                }
                withTimeout(60_000L) {
                    model.generateContentStream(inputContent).collect { chunk ->
                        val piece = chunk.text.orEmpty()
                        if (piece.isNotEmpty()) {
                            accumulated.append(piece)
                            emit(accumulated.toString())
                        }
                    }
                }
                val finalOutput = accumulated.toString()
                if (finalOutput.isBlank()) {
                    throw IllegalStateException("Model returned an empty response.")
                }
                if (attachedImage == null) {
                    cacheResponseIfEligible(dao, cacheKey, agent.id, candidateModel, finalPrompt, finalOutput)
                }
                return@flow
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                val isQuota = shield?.isQuotaOrRateLimitError(e) == true
                if (isQuota && idx < candidateModels.lastIndex && accumulated.isBlank()) {
                    val nextModel = candidateModels[idx + 1]
                    shield?.recordQuotaFailover(candidateModel, nextModel)
                    Log.w(TAG, "Quota hit on $candidateModel; falling back to $nextModel")
                    continue
                }
                break
            }
        }

        // 4. Backup Gemini Direct API Key Pool Failover if Firebase AI Logic hit quota
        if (attachedImage == null && prefs != null && shield != null && lastError != null && shield.isQuotaOrRateLimitError(lastError)) {
            val geminiBackupKeys = prefs.getProviderKeyPool("gemini_ai_logic")
            if (geminiBackupKeys.isNotEmpty()) {
                shield.recordQuotaFailover("firebase_ai_logic", "gemini_key_pool")
                val backupText = externalClient.executeWithKeyRotation(
                    providerId = "gemini_ai_logic",
                    endpointUrl = "https://generativelanguage.googleapis.com",
                    modelName = "gemini-3.5-flash-lite",
                    systemInstruction = systemText,
                    prompt = finalPrompt,
                    keyPool = geminiBackupKeys,
                    tokenManager = shield
                )
                cacheResponseIfEligible(dao, cacheKey, agent.id, "gemini-3.5-flash-lite", finalPrompt, backupText)
                emit(backupText)
                return@flow
            }
        }

        throw lastError ?: IllegalStateException("AI generation failed.")
    }

    private suspend fun cacheResponseIfEligible(
        dao: NexoraDao?,
        cacheKey: String?,
        agentId: String,
        modelName: String,
        prompt: String,
        responseText: String
    ) {
        if (dao == null || cacheKey == null || responseText.isBlank()) return
        withContext(Dispatchers.IO) {
            dao.upsertCachedAiResponse(
                CachedAiResponseEntity(
                    cacheKey = cacheKey,
                    agentId = agentId,
                    modelName = modelName,
                    promptPreview = prompt.take(80),
                    responseText = responseText,
                    estimatedTokensSaved = ((prompt.length + responseText.length) / 4L).coerceAtLeast(40L)
                )
            )
        }
    }

    suspend fun generateImage(
        prompt: String,
        aspectRatio: AspectRatio = AspectRatio.SQUARE_1x1,
        inputBitmap: Bitmap? = null
    ): Bitmap {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(aspectRatio)
                .setImageSize(ImageSize.SIZE_1K)
                .build()
        }
        val model = Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config
        )

        val response = withTimeout(60_000L) {
            if (inputBitmap != null) {
                model.generateContent(
                    content {
                        image(inputBitmap)
                        text(prompt)
                    }
                )
            } else {
                model.generateContent(prompt)
            }
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
        return imagePart?.image
            ?: throw IllegalStateException("No image was returned by Nano Banana 2.1.")
    }

    suspend fun generateStoryboard(
        topic: String,
        formatLabel: String,
        aspectRatio: String
    ): StoryboardResult {
        val prompt = """
            Create a complete production storyboard for: "$topic"
            Format: $formatLabel
            Aspect Ratio: $aspectRatio
            Include 4 to 5 vivid scenes with exact camera direction, cinematic visual prompt (for Veo / Higgsfield AI video generators), spoken voiceover lines, and valid SRT subtitles.
        """.trimIndent()
        val response = withTimeout(60_000L) {
            storyboardModel.generateContent(prompt)
        }
        val json = JSONObject(response.text ?: throw IllegalStateException("Empty storyboard response."))
        val scenesJson = json.optJSONArray("scenes")
        val scenes = if (scenesJson != null) {
            (0 until scenesJson.length()).map { idx ->
                val s = scenesJson.getJSONObject(idx)
                StoryboardScene(
                    sceneNumber = s.optInt("sceneNumber", idx + 1),
                    durationSeconds = s.optInt("durationSeconds", 6),
                    visualPrompt = s.optString("visualPrompt", ""),
                    voiceoverLine = s.optString("voiceoverLine", ""),
                    cameraDirection = s.optString("cameraDirection", "")
                )
            }
        } else emptyList()

        return StoryboardResult(
            title = json.optString("title", topic.take(60)),
            aspectRatio = aspectRatio,
            hook = json.optString("hook", ""),
            scenes = scenes,
            srtSubtitles = json.optString("srtSubtitles", "")
        )
    }

    suspend fun generateAutonomousVideoEditPlan(
        meta: VideoSourceMetadata,
        editingGoal: String
    ): AutonomousEditPlan {
        val totalSec = (meta.durationMs / 1000L).coerceAtLeast(10L)
        val promptText = buildString {
            appendLine("You are an elite DaVinci Resolve, Adobe Premiere Pro & CapCut AI Film Editor.")
            appendLine("Analyze this video source and generate an autonomous viral clipping & editing plan.")
            appendLine("Video Title: ${meta.title}")
            if (meta.authorOrChannel.isNotBlank()) appendLine("Channel/Author: ${meta.authorOrChannel}")
            if (meta.description.isNotBlank()) appendLine("Description: ${meta.description.take(400)}")
            if (meta.linkUrl.isNotBlank()) appendLine("Source Link: ${meta.linkUrl}")
            appendLine("Duration: ${totalSec}s (${meta.width}x${meta.height})")
            appendLine("User Editing Goal: ${editingGoal.ifBlank { "Auto-cut high-retention viral clips with cinematic color grade and punchy captions" }}")
            appendLine("Constraints: Every clip's startSeconds and endSeconds MUST be strictly within 0..$totalSec and endSeconds > startSeconds.")
        }

        val input = content {
            meta.keyframes.take(5).forEach { bmp -> image(bmp) }
            text(promptText)
        }

        val response = withTimeout(60_000L) {
            videoEditPlanModel.generateContent(input)
        }
        val json = JSONObject(response.text ?: throw IllegalStateException("Empty video edit plan response."))
        val clipsJson = json.optJSONArray("clips")
        val maxMs = meta.durationMs.coerceAtLeast(10_000L)

        val parsedClips = if (clipsJson != null && clipsJson.length() > 0) {
            (0 until clipsJson.length()).map { idx ->
                val c = clipsJson.getJSONObject(idx)
                val rawStartMs = (c.optLong("startSeconds", idx * (totalSec / 3)) * 1000L).coerceIn(0L, maxMs - 1500L)
                val rawEndMs = (c.optLong("endSeconds", (rawStartMs / 1000L) + 8) * 1000L).coerceIn(rawStartMs + 1500L, maxMs)
                VideoClipSegment(
                    id = "clip_${idx + 1}",
                    index = idx + 1,
                    title = c.optString("title", "Highlight Clip ${idx + 1}").ifBlank { "Highlight Clip ${idx + 1}" },
                    startMs = rawStartMs,
                    endMs = rawEndMs,
                    viralityScore = c.optInt("viralityScore", 88).coerceIn(50, 99),
                    hookReason = c.optString("hookReason", "Strong visual & narrative hook"),
                    captionText = c.optString("captionText", "WATCH THIS"),
                    effectPreset = c.optString("effectPreset", "Dynamic Cut"),
                    speedMultiplier = json.optDouble("recommendedSpeed", 1.0).toFloat().coerceIn(0.75f, 2.0f),
                    selected = true
                )
            }
        } else {
            val seg = (maxMs / 3L).coerceAtLeast(2000L)
            listOf(
                VideoClipSegment("clip_1", 1, "Opening Hook", 0L, seg.coerceAtMost(maxMs), 92, "Strongest opening beat", "DON'T MISS THIS", "Zoom Punch"),
                VideoClipSegment("clip_2", 2, "Core Climax", seg, (seg * 2).coerceAtMost(maxMs), 89, "Peak action segment", "KEY MOMENT", "Whip Cut")
            )
        }

        val recGrade = VideoColorGrade.entries.firstOrNull {
            it.name == json.optString("recommendedGrade", VideoColorGrade.CINEMATIC_TEAL_ORANGE.name)
        } ?: VideoColorGrade.CINEMATIC_TEAL_ORANGE

        val recAspect = VideoAspectPreset.entries.firstOrNull {
            it.name == json.optString("recommendedAspect", VideoAspectPreset.VERTICAL_9_16.name)
        } ?: VideoAspectPreset.VERTICAL_9_16

        val title = json.optString("projectTitle", meta.title).ifBlank { meta.title }
        return AutonomousEditPlan(
            projectTitle = title,
            styleSummary = json.optString("styleSummary", "High-retention AI edit"),
            recommendedGrade = recGrade,
            recommendedAspect = recAspect,
            recommendedSpeed = json.optDouble("recommendedSpeed", 1.0).toFloat().coerceIn(0.75f, 2.0f),
            removeAudio = false,
            clips = parsedClips,
            srtSubtitles = json.optString("srtSubtitles", ""),
            edlScript = NexoraVideoEngine.buildEdlScript(title, parsedClips),
            directorNotes = json.optString("directorNotes", "")
        )
    }

    suspend fun generateWorkflowFromPrompt(instruction: String): Triple<String, String, List<String>> {
        val prompt = """
            Convert this natural-language automation instruction into a structured executable workflow:
            "$instruction"
        """.trimIndent()
        val response = withTimeout(45_000L) {
            workflowModel.generateContent(prompt)
        }
        val json = JSONObject(response.text ?: throw IllegalStateException("Empty workflow response."))
        val name = json.optString("name", "AI Workflow")
        val trigger = json.optString("triggerType", "MANUAL")
        val arr = json.optJSONArray("steps")
        val steps = if (arr != null) {
            (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        } else listOf("[Trigger] Manual Launch", "[Action] Execute Agent", "[Action] Save Result")
        return Triple(name, trigger, steps)
    }

    suspend fun generateQuiz(topic: String, difficulty: String): List<QuizQuestion> {
        val prompt = "Create 4 multiple-choice practice questions on \"$topic\" at $difficulty difficulty. Provide 4 options per question, zero-based correctIndex (0-3), and a clear explanation."
        val response = withTimeout(45_000L) {
            quizModel.generateContent(prompt)
        }
        val json = JSONObject(response.text ?: throw IllegalStateException("Empty quiz response."))
        val arr = json.optJSONArray("questions") ?: return emptyList()
        return (0 until arr.length()).map { idx ->
            val q = arr.getJSONObject(idx)
            val optsArr = q.optJSONArray("options")
            val opts = if (optsArr != null) (0 until optsArr.length()).map { optsArr.optString(it) } else emptyList()
            QuizQuestion(
                question = q.optString("question", ""),
                options = opts,
                correctIndex = q.optInt("correctIndex", 0).coerceIn(0, (opts.size - 1).coerceAtLeast(0)),
                explanation = q.optString("explanation", "")
            )
        }
    }

    suspend fun decomposeGoalForQueue(
        userCommand: String,
        knowledgeContext: String = ""
    ): CeoDecompositionPlan {
        val directorySummary = AgentCatalogue.specialistAgents.joinToString("\n") {
            "- ${it.id}: ${it.name} (${it.department.label}) — ${it.roleTitle}"
        }
        val prompt = buildString {
            appendLine("You are the CEOOrchestratorAgent of NEXORA AI.")
            appendLine("Break the user's natural-language request into an actionable structured task queue of sub-tasks.")
            appendLine("Assign the most qualified specialist agent ID to each sub-task.")
            appendLine("Mark independent sub-tasks with canRunInParallel=true and empty dependsOnOrders, and dependent synthesis/follow-up steps with dependsOnOrders referencing prior step orderIndex values.")
            appendLine("Specialist Directory:")
            appendLine(directorySummary)
            if (knowledgeContext.isNotBlank()) {
                appendLine("\nPersonal Memory Context:")
                appendLine(knowledgeContext.take(1200))
            }
            appendLine("\nUser Request: $userCommand")
        }

        val response = withTimeout(45_000L) {
            decompositionModel.generateContent(prompt)
        }
        val json = JSONObject(response.text ?: throw IllegalStateException("CEO decomposition returned empty JSON."))
        val leadId = json.optString("leadAgentId", "ceo_orchestrator")
        val leadAgent = AgentCatalogue.findById(leadId)
        val rawSubs = json.optJSONArray("subTasks")
        val subSpecs = if (rawSubs != null && rawSubs.length() > 0) {
            (0 until rawSubs.length()).map { idx ->
                val item = rawSubs.getJSONObject(idx)
                val order = item.optInt("orderIndex", idx + 1).coerceAtLeast(1)
                val agentId = item.optString("assignedAgentId", leadAgent.id)
                val agent = AgentCatalogue.findById(agentId)
                val depsArr = item.optJSONArray("dependsOnOrders")
                val deps = if (depsArr != null) {
                    (0 until depsArr.length())
                        .map { depsArr.optInt(it) }
                        .filter { it in 1 until order }
                } else emptyList()
                PlannedSubTaskSpec(
                    orderIndex = order,
                    title = item.optString("title", "Sub-task $order").ifBlank { "Sub-task $order" },
                    instruction = item.optString("instruction", userCommand).ifBlank { userCommand },
                    assignedAgentId = agent.id,
                    priority = TaskPriority.safeParse(item.optString("priority", "MEDIUM")),
                    canRunInParallel = item.optBoolean("canRunInParallel", deps.isEmpty()),
                    dependsOnOrders = deps,
                    requiresApproval = item.optBoolean("requiresApproval", agent.requiresApprovalForExternal),
                    recommendedModel = item.optString("recommendedModel", agent.preferredModel)
                )
            }
        } else {
            listOf(
                PlannedSubTaskSpec(
                    orderIndex = 1,
                    title = userCommand.take(50),
                    instruction = userCommand,
                    assignedAgentId = leadAgent.id,
                    priority = TaskPriority.HIGH,
                    canRunInParallel = false,
                    dependsOnOrders = emptyList(),
                    requiresApproval = leadAgent.requiresApprovalForExternal,
                    recommendedModel = leadAgent.preferredModel
                )
            )
        }

        return CeoDecompositionPlan(
            planTitle = json.optString("planTitle", userCommand.take(50)).ifBlank { userCommand.take(50) },
            category = json.optString("category", leadAgent.department.label).ifBlank { leadAgent.department.label },
            leadAgentId = leadAgent.id,
            reasoning = json.optString("reasoning", "Decomposed into ${subSpecs.size} specialist sub-tasks."),
            subTasks = subSpecs
        )
    }

    suspend fun synthesizeMultiAgentOutputs(
        rootGoal: String,
        completedOutputs: List<Pair<String, String>>
    ): String {
        if (completedOutputs.isEmpty()) return ""
        if (completedOutputs.size == 1) return completedOutputs.first().second
        val compiled = completedOutputs.joinToString("\n\n---\n\n") { (title, output) ->
            "### $title\n${output.take(2500)}"
        }
        val prompt = """
            You are the CEO Orchestrator of NEXORA AI.
            Synthesize the following specialist sub-task deliverables into one cohesive, executive-ready final response for the user's request: "$rootGoal".
            Preserve key concrete details, code, or action items without duplicating headings unnecessarily.

            Specialist Outputs:
            $compiled
        """.trimIndent()
        val response = withTimeout(45_000L) {
            defaultModel.generateContent(prompt)
        }
        return response.text?.takeIf { it.isNotBlank() } ?: compiled
    }

    suspend fun testExternalEndpoint(
        providerId: String,
        endpointUrl: String,
        keyPool: List<String>
    ): Result<String> = externalClient.testEndpoint(providerId, endpointUrl, keyPool)

    suspend fun testExternalEndpoint(endpointUrl: String, bearerToken: String?): Result<String> =
        externalClient.testEndpoint(
            providerId = if (endpointUrl.contains("anthropic")) "anthropic_claude" else "custom",
            endpointUrl = endpointUrl,
            apiKeyPool = DataStorePrefs.parseKeyList(bearerToken.orEmpty())
        )
}
