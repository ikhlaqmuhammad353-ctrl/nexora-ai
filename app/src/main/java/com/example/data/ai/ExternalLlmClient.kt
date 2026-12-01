package com.example.data.ai

import android.util.Log
import com.example.core.TokenAndQuotaManager
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "ExternalLlmClient"
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

class QuotaExceededException(message: String) : IOException(message)

/**
 * Executes real HTTPS inference & health checks against external user-configured LLM providers
 * (OpenAI / OpenRouter / Groq / DeepSeek, Anthropic Claude, and Gemini Direct REST key pools)
 * with automatic key rotation & cooldown on HTTP 429 / quota exhaustion.
 */
class ExternalLlmClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) {

    suspend fun testEndpoint(
        providerId: String,
        endpointUrl: String,
        apiKeyPool: List<String>
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (!endpointUrl.startsWith("https://") && !endpointUrl.startsWith("http://")) {
                return@withContext Result.failure(
                    IllegalArgumentException("Endpoint URL must start with https:// or http://")
                )
            }
            val key = apiKeyPool.firstOrNull()
            val builder = Request.Builder().url(endpointUrl).get()
            when {
                providerId.contains("anthropic") || endpointUrl.contains("anthropic.com") -> {
                    if (!key.isNullOrBlank()) {
                        builder.addHeader("x-api-key", key)
                    }
                    builder.addHeader("anthropic-version", "2023-06-01")
                }
                endpointUrl.contains("generativelanguage.googleapis.com") -> {
                    if (!key.isNullOrBlank()) {
                        builder.addHeader("x-goog-api-key", key)
                    }
                }
                else -> {
                    if (!key.isNullOrBlank()) {
                        builder.addHeader("Authorization", "Bearer $key")
                    }
                }
            }
            httpClient.newCall(builder.build()).execute().use { resp ->
                if (resp.isSuccessful) {
                    val poolNote = if (apiKeyPool.size > 1) " • ${apiKeyPool.size} keys in rotation pool" else ""
                    Result.success("HTTP ${resp.code} Reachable$poolNote")
                } else {
                    Result.failure(IllegalStateException("HTTP ${resp.code}: ${resp.message}"))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Endpoint test failed for $endpointUrl", e)
            Result.failure(e)
        }
    }

    suspend fun executeWithKeyRotation(
        providerId: String,
        endpointUrl: String,
        modelName: String,
        systemInstruction: String,
        prompt: String,
        keyPool: List<String>,
        tokenManager: TokenAndQuotaManager
    ): String = withContext(Dispatchers.IO) {
        if (keyPool.isEmpty()) {
            throw IllegalStateException("No API keys configured for $providerId.")
        }
        var lastError: Throwable? = null
        val maxAttempts = keyPool.size.coerceAtLeast(1)

        for (attempt in 0 until maxAttempts) {
            val apiKey = tokenManager.pickAvailableKey(providerId, keyPool)
                ?: throw IllegalStateException("No API key available for $providerId.")
            try {
                return@withContext executeSingleCall(
                    providerId = providerId,
                    endpointUrl = endpointUrl,
                    modelName = modelName,
                    systemInstruction = systemInstruction,
                    prompt = prompt,
                    apiKey = apiKey
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (e is QuotaExceededException || tokenManager.isQuotaOrRateLimitError(e)) {
                    tokenManager.markKeyCooldown(providerId, apiKey)
                    Log.w(TAG, "Key rotation triggered for $providerId (attempt ${attempt + 1}/$maxAttempts)")
                } else {
                    throw e
                }
            }
        }
        throw lastError ?: QuotaExceededException("All keys in $providerId pool hit rate/quota limits.")
    }

    private fun executeSingleCall(
        providerId: String,
        endpointUrl: String,
        modelName: String,
        systemInstruction: String,
        prompt: String,
        apiKey: String
    ): String {
        val lowerEndpoint = endpointUrl.lowercase()
        val isAnthropic = providerId.contains("anthropic") || lowerEndpoint.contains("anthropic.com")
        val isGeminiRest = providerId.contains("gemini") || lowerEndpoint.contains("generativelanguage.googleapis.com")

        return when {
            isAnthropic -> callAnthropicMessages(
                url = resolveAnthropicMessagesUrl(endpointUrl),
                model = modelName.ifBlank { "claude-sonnet-4-20250514" },
                systemInstruction = systemInstruction,
                prompt = prompt,
                apiKey = apiKey
            )
            isGeminiRest -> callGeminiRest(
                model = modelName.ifBlank { "gemini-3.8-flash" },
                systemInstruction = systemInstruction,
                prompt = prompt,
                apiKey = apiKey
            )
            else -> callOpenAiCompatible(
                url = resolveOpenAiChatUrl(endpointUrl),
                model = modelName.ifBlank { "gpt-4o" },
                systemInstruction = systemInstruction,
                prompt = prompt,
                apiKey = apiKey
            )
        }
    }

    private fun callOpenAiCompatible(
        url: String,
        model: String,
        systemInstruction: String,
        prompt: String,
        apiKey: String
    ): String {
        val messages = JSONArray().apply {
            if (systemInstruction.isNotBlank()) {
                put(JSONObject().put("role", "system").put("content", systemInstruction))
            }
            put(JSONObject().put("role", "user").put("content", prompt))
        }
        val bodyJson = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("temperature", 0.6)
            .toString()

        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (resp.code == 429 || raw.contains("insufficient_quota", ignoreCase = true) || raw.contains("rate_limit", ignoreCase = true)) {
                throw QuotaExceededException("HTTP ${resp.code}: Quota/rate limit reached on OpenAI-compatible key.")
            }
            if (!resp.isSuccessful) {
                throw IOException("Provider HTTP ${resp.code}: ${raw.take(280)}")
            }
            val parsed = JSONObject(raw)
            val text = parsed.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                .orEmpty()
            if (text.isBlank()) throw IOException("Provider returned empty message content.")
            return text
        }
    }

    private fun callAnthropicMessages(
        url: String,
        model: String,
        systemInstruction: String,
        prompt: String,
        apiKey: String
    ): String {
        val messages = JSONArray().put(
            JSONObject().put("role", "user").put("content", prompt)
        )
        val bodyJson = JSONObject()
            .put("model", model)
            .put("max_tokens", 2048)
            .apply {
                if (systemInstruction.isNotBlank()) put("system", systemInstruction)
            }
            .put("messages", messages)
            .toString()

        val request = Request.Builder()
            .url(url)
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (resp.code == 429 || resp.code == 529 || raw.contains("rate_limit", ignoreCase = true)) {
                throw QuotaExceededException("HTTP ${resp.code}: Anthropic rate limit reached on key.")
            }
            if (!resp.isSuccessful) {
                throw IOException("Anthropic HTTP ${resp.code}: ${raw.take(280)}")
            }
            val parsed = JSONObject(raw)
            val contentArr = parsed.optJSONArray("content")
            val text = buildString {
                if (contentArr != null) {
                    for (i in 0 until contentArr.length()) {
                        val block = contentArr.optJSONObject(i) ?: continue
                        if (block.optString("type") == "text") {
                            append(block.optString("text"))
                        }
                    }
                }
            }
            if (text.isBlank()) throw IOException("Anthropic returned empty content.")
            return text
        }
    }

    private fun callGeminiRest(
        model: String,
        systemInstruction: String,
        prompt: String,
        apiKey: String
    ): String {
        val safeModel = model.removePrefix("models/").ifBlank { "gemini-3.8-flash" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent"
        val contents = JSONArray().put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
        )
        val bodyJson = JSONObject()
            .put("contents", contents)
            .apply {
                if (systemInstruction.isNotBlank()) {
                    put(
                        "systemInstruction",
                        JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
                    )
                }
            }
            .toString()

        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (resp.code == 429 || raw.contains("RESOURCE_EXHAUSTED", ignoreCase = true)) {
                throw QuotaExceededException("HTTP ${resp.code}: Gemini API key quota exhausted.")
            }
            if (!resp.isSuccessful) {
                throw IOException("Gemini REST HTTP ${resp.code}: ${raw.take(280)}")
            }
            val parsed = JSONObject(raw)
            val parts = parsed.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
            val text = buildString {
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        append(parts.optJSONObject(i)?.optString("text").orEmpty())
                    }
                }
            }
            if (text.isBlank()) throw IOException("Gemini REST returned empty content.")
            return text
        }
    }

    companion object {
        fun resolveOpenAiChatUrl(endpointUrl: String): String {
            val trimmed = endpointUrl.trim().trimEnd('/')
            return when {
                trimmed.endsWith("/chat/completions") -> trimmed
                trimmed.endsWith("/models") -> trimmed.removeSuffix("/models") + "/chat/completions"
                trimmed.endsWith("/v1") -> "$trimmed/chat/completions"
                else -> "$trimmed/v1/chat/completions"
            }
        }

        fun resolveAnthropicMessagesUrl(endpointUrl: String): String {
            val trimmed = endpointUrl.trim().trimEnd('/')
            return when {
                trimmed.endsWith("/messages") -> trimmed
                trimmed.endsWith("/models") -> trimmed.removeSuffix("/models") + "/messages"
                trimmed.endsWith("/v1") -> "$trimmed/messages"
                else -> "$trimmed/v1/messages"
            }
        }
    }
}
