package com.example.domain.agent

import com.example.data.ai.NexoraAiService
import com.example.domain.model.AgentExecutionRequest
import com.example.domain.model.AgentExecutionResult
import com.example.domain.model.SpecialistAgent
import com.example.domain.model.SpecializedAgent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.lastOrNull

/**
 * Executable extension of [SpecializedAgent] defining the streaming & single-shot execution contract
 * for all specialized agents in NEXORA AI.
 */
interface ExecutableSpecialistAgent : SpecializedAgent {
    val spec: SpecialistAgent

    fun executeStream(request: AgentExecutionRequest): Flow<AgentExecutionResult>

    suspend fun execute(request: AgentExecutionRequest): AgentExecutionResult {
        val last = executeStream(request).lastOrNull()
        return last ?: AgentExecutionResult(
            agentId = id,
            agentName = name,
            modelUsed = request.modelOverride ?: preferredModel,
            content = "",
            isStreaming = false,
            isSuccess = false,
            errorMessage = "Agent produced no output."
        )
    }
}

/**
 * Base abstract class for specialized agents delegating metadata/capability methods to [spec].
 */
abstract class BaseSpecialistAgent(
    override val spec: SpecialistAgent
) : ExecutableSpecialistAgent, SpecializedAgent by spec {

    protected fun resolveModelName(request: AgentExecutionRequest): String =
        request.modelOverride?.takeIf { it.isNotBlank() } ?: spec.preferredModel

    protected fun estimateTokens(prompt: String, output: String): Long =
        ((prompt.length + output.length) / 4L).coerceAtLeast(30L)
}

/**
 * Concrete Firebase AI Logic-backed specialized agent with automatic fallback model recovery.
 */
class GeminiSpecialistAgent(
    spec: SpecialistAgent,
    private val aiService: NexoraAiService
) : BaseSpecialistAgent(spec) {

    override fun executeStream(request: AgentExecutionRequest): Flow<AgentExecutionResult> = flow {
        val primaryModel = resolveModelName(request)
        val combinedPrompt = if (request.upstreamContext.isNotBlank()) {
            buildString {
                appendLine(request.prompt)
                appendLine("\nCompleted Upstream Sub-Task Outputs:")
                appendLine(request.upstreamContext.take(2500))
            }
        } else {
            request.prompt
        }

        var latestText = ""
        emitAll(
            flow {
                aiService.executeAgentStream(
                    agent = spec,
                    prompt = combinedPrompt,
                    modelName = primaryModel,
                    memoryContext = request.memoryContext,
                    attachedImage = request.attachedImage
                ).collect { partial ->
                    latestText = partial
                    emit(
                        AgentExecutionResult(
                            agentId = id,
                            agentName = name,
                            modelUsed = primaryModel,
                            content = partial,
                            isStreaming = true,
                            isSuccess = true,
                            estimatedTokens = estimateTokens(combinedPrompt, partial)
                        )
                    )
                }
                emit(
                    AgentExecutionResult(
                        agentId = id,
                        agentName = name,
                        modelUsed = primaryModel,
                        content = latestText,
                        isStreaming = false,
                        isSuccess = true,
                        estimatedTokens = estimateTokens(combinedPrompt, latestText)
                    )
                )
            }.catch { err ->
                if (err is CancellationException) throw err
                val fallback = spec.modelConfig.fallbackModel
                if (fallback.isNotBlank() && fallback != primaryModel && latestText.isBlank()) {
                    var fallbackText = ""
                    try {
                        aiService.executeAgentStream(
                            agent = spec,
                            prompt = combinedPrompt,
                            modelName = fallback,
                            memoryContext = request.memoryContext,
                            attachedImage = request.attachedImage
                        ).collect { partial ->
                            fallbackText = partial
                            emit(
                                AgentExecutionResult(
                                    agentId = id,
                                    agentName = name,
                                    modelUsed = fallback,
                                    content = partial,
                                    isStreaming = true,
                                    isSuccess = true,
                                    estimatedTokens = estimateTokens(combinedPrompt, partial)
                                )
                            )
                        }
                        emit(
                            AgentExecutionResult(
                                agentId = id,
                                agentName = name,
                                modelUsed = fallback,
                                content = fallbackText,
                                isStreaming = false,
                                isSuccess = true,
                                estimatedTokens = estimateTokens(combinedPrompt, fallbackText)
                            )
                        )
                    } catch (fallbackErr: Exception) {
                        if (fallbackErr is CancellationException) throw fallbackErr
                        emit(
                            AgentExecutionResult(
                                agentId = id,
                                agentName = name,
                                modelUsed = fallback,
                                content = fallbackText,
                                isStreaming = false,
                                isSuccess = false,
                                errorMessage = fallbackErr.localizedMessage ?: "Agent execution failed"
                            )
                        )
                    }
                } else {
                    emit(
                        AgentExecutionResult(
                            agentId = id,
                            agentName = name,
                            modelUsed = primaryModel,
                            content = latestText,
                            isStreaming = false,
                            isSuccess = false,
                            errorMessage = err.localizedMessage ?: "Agent execution failed"
                        )
                    )
                }
            }
        )
    }
}

/**
 * Factory creating [ExecutableSpecialistAgent] instances for built-in and custom specialist specs.
 */
class SpecialistAgentFactory(
    private val aiService: NexoraAiService
) {
    fun create(spec: SpecialistAgent): ExecutableSpecialistAgent =
        GeminiSpecialistAgent(spec = spec, aiService = aiService)
}
