package com.example.core

import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class QuotaShieldMetrics(
    val cacheHits: Long = 0L,
    val tokensSaved: Long = 0L,
    val compressedCharsSaved: Long = 0L,
    val keyRotations: Long = 0L,
    val quotaFailovers: Long = 0L,
    val lastOptimizationNote: String = "Token & Quota Shield Active"
)

data class PromptOptimizationResult(
    val optimizedPrompt: String,
    val optimizedMemory: String,
    val selectedModel: String,
    val charsSaved: Int,
    val cacheKey: String
)

/**
 * Protects API quotas and eliminates wasted tokens across all LLM providers:
 * 1. Deterministic prompt compression & memory deduplication
 * 2. Smart model-tier routing (routes short/simple queries to ultra-fast lite model)
 * 3. SHA-256 semantic cache key generation for 0-token instant repeat responses
 * 4. Multi-key pool rotation & automatic 429 cooldown failover
 */
class TokenAndQuotaManager {

    private val _metrics = MutableStateFlow(QuotaShieldMetrics())
    val metrics: StateFlow<QuotaShieldMetrics> = _metrics.asStateFlow()

    private val keyCooldownUntilMillis = ConcurrentHashMap<String, Long>()
    private val keyCursorByProvider = ConcurrentHashMap<String, Int>()

    fun optimizeRequest(
        agentId: String,
        requestedModel: String,
        rawPrompt: String,
        rawMemoryContext: String,
        smartTokenSaver: Boolean,
        hasMedia: Boolean
    ): PromptOptimizationResult {
        val compressedPrompt = compressText(rawPrompt, maxChars = if (smartTokenSaver) 6000 else 12000)
        val compressedMemory = compressMemory(rawMemoryContext, maxChars = if (smartTokenSaver) 1200 else 2200)
        val charsSaved = ((rawPrompt.length - compressedPrompt.length) +
            (rawMemoryContext.length - compressedMemory.length)).coerceAtLeast(0)

        val optimalModel = selectOptimalModel(
            requestedModel = requestedModel,
            prompt = compressedPrompt,
            smartTokenSaver = smartTokenSaver,
            hasMedia = hasMedia
        )

        if (charsSaved > 0) {
            _metrics.update {
                it.copy(
                    compressedCharsSaved = it.compressedCharsSaved + charsSaved,
                    tokensSaved = it.tokensSaved + (charsSaved / 4L).coerceAtLeast(1L),
                    lastOptimizationNote = "Compressed $charsSaved redundant chars (${optimalModel})"
                )
            }
        }

        val cacheKey = buildCacheKey(
            agentId = agentId,
            modelName = optimalModel,
            prompt = compressedPrompt,
            hasMedia = hasMedia
        )

        return PromptOptimizationResult(
            optimizedPrompt = compressedPrompt,
            optimizedMemory = compressedMemory,
            selectedModel = optimalModel,
            charsSaved = charsSaved,
            cacheKey = cacheKey
        )
    }

    fun selectOptimalModel(
        requestedModel: String,
        prompt: String,
        smartTokenSaver: Boolean,
        hasMedia: Boolean
    ): String {
        if (!smartTokenSaver) return requestedModel
        if (hasMedia) return requestedModel
        val lower = prompt.lowercase()
        val needsDeepReasoning = lower.contains("architecture") ||
            lower.contains("prove") ||
            lower.contains("theorem") ||
            lower.contains("refactor") ||
            lower.contains("security audit") ||
            lower.contains("full codebase") ||
            prompt.length > 900
        if (requestedModel == "gemini-4-argon" && !needsDeepReasoning && prompt.length < 400) {
            return "gemini-3.8-flash"
        }
        val isQuickQuery = prompt.length < 180 &&
            !lower.contains("code") &&
            !lower.contains("kotlin") &&
            !lower.contains("sql") &&
            !lower.contains("script") &&
            !lower.contains("storyboard")
        if (requestedModel == "gemini-3.8-flash" && isQuickQuery) {
            return "gemini-3.5-flash-lite"
        }
        return requestedModel
    }

    fun compressText(input: String, maxChars: Int = 6000): String {
        val cleaned = input
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
        return if (cleaned.length <= maxChars) cleaned else cleaned.take(maxChars)
    }

    fun compressMemory(memoryContext: String, maxChars: Int = 1200): String {
        if (memoryContext.isBlank()) return ""
        val uniqueLines = memoryContext.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        return compressText(uniqueLines.joinToString("\n"), maxChars = maxChars)
    }

    fun buildCacheKey(
        agentId: String,
        modelName: String,
        prompt: String,
        hasMedia: Boolean
    ): String {
        val normalized = "${agentId.trim().lowercase()}|${modelName.trim().lowercase()}|$hasMedia|" +
            prompt.trim().lowercase().replace(Regex("\\s+"), " ")
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun recordCacheHit(tokensSaved: Long) {
        _metrics.update {
            it.copy(
                cacheHits = it.cacheHits + 1L,
                tokensSaved = it.tokensSaved + tokensSaved.coerceAtLeast(40L),
                lastOptimizationNote = "Cache hit saved ~$tokensSaved tokens (0 API quota used)"
            )
        }
    }

    fun pickAvailableKey(
        providerId: String,
        keyPool: List<String>,
        nowMillis: Long = System.currentTimeMillis()
    ): String? {
        if (keyPool.isEmpty()) return null
        val startIdx = (keyCursorByProvider[providerId] ?: 0) % keyPool.size
        for (offset in keyPool.indices) {
            val idx = (startIdx + offset) % keyPool.size
            val candidate = keyPool[idx]
            val cooldownUntil = keyCooldownUntilMillis["$providerId:$candidate"] ?: 0L
            if (nowMillis >= cooldownUntil) {
                keyCursorByProvider[providerId] = (idx + 1) % keyPool.size
                return candidate
            }
        }
        // All keys are on cooldown; return least-recently-cooled key as emergency attempt
        return keyPool[startIdx]
    }

    fun markKeyCooldown(
        providerId: String,
        apiKey: String,
        cooldownMillis: Long = 60_000L,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        keyCooldownUntilMillis["$providerId:$apiKey"] = nowMillis + cooldownMillis
        _metrics.update {
            it.copy(
                keyRotations = it.keyRotations + 1L,
                lastOptimizationNote = "Quota shield rotated $providerId key (cooldown ${cooldownMillis / 1000}s)"
            )
        }
    }

    fun recordQuotaFailover(fromModel: String, toTarget: String) {
        _metrics.update {
            it.copy(
                quotaFailovers = it.quotaFailovers + 1L,
                lastOptimizationNote = "Auto-failover: $fromModel -> $toTarget"
            )
        }
    }

    fun fallbackModelChain(primaryModel: String): List<String> = when (primaryModel) {
        "gemini-4-argon" -> listOf("gemini-4-argon", "gemini-3.8-flash", "gemini-3.5-flash-lite")
        "gemini-3.8-flash" -> listOf("gemini-3.8-flash", "gemini-3.5-flash-lite")
        else -> listOf("gemini-3.5-flash-lite", "gemini-3.8-flash")
    }

    fun isQuotaOrRateLimitError(error: Throwable): Boolean {
        val msg = generateSequence(error) { it.cause }
            .mapNotNull { it.message }
            .joinToString(" ")
            .lowercase()
        return msg.contains("429") ||
            msg.contains("quota") ||
            msg.contains("resource_exhausted") ||
            msg.contains("rate limit") ||
            msg.contains("too many requests") ||
            msg.contains("insufficient_quota")
    }

    fun resetMetrics() {
        _metrics.value = QuotaShieldMetrics()
    }
}
