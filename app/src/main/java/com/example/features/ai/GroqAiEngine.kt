package com.example.features.ai

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private const val TAG = "GroqAiEngine"
private const val GROQ_CHAT_COMPLETIONS_URL = "https://api.groq.com/openai/v1/chat/completions"
private const val GROQ_MODELS_URL = "https://api.groq.com/openai/v1/models"
private const val GROQ_TIMEOUT_MS = 35_000L

data class GroqModelResult(
    val fullText: String,
    val modelUsed: String
)

private data class GroqHttpAttemptFailure(
    val statusCode: Int,
    val rawBody: String,
    val friendlyMessage: String
) : IOException(friendlyMessage)

/**
 * Direct Groq OpenAI-compatible Chat Completions client using OkHttp + SSE streaming.
 * Uses `groqApiKeyOverride` when published via Developer Studio, otherwise `BuildConfig.GROQ_API_KEY`.
 * Automatically discovers permitted active chat models from `/openai/v1/models` if the configured
 * model ID returns a 400/404 model-access or deprecation error.
 */
class GroqAiEngine {

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val resolvedModelCache = ConcurrentHashMap<String, String>()

    fun resolveApiKey(remoteOverride: String): String? =
        sanitizeGroqKey(remoteOverride) ?: sanitizeGroqKey(BuildConfig.GROQ_API_KEY)

    suspend fun streamReply(
        userPrompt: String,
        priorTurns: List<AiChatMessage>,
        systemPrompt: String,
        modelId: String,
        maxReplyTokens: Int,
        remoteApiKeyOverride: String,
        onPartialText: (accumulatedText: String, activeModelName: String) -> Unit
    ): GroqModelResult {
        val apiKey = resolveApiKey(remoteApiKeyOverride)
            ?: throw IllegalStateException("Groq API key is missing. Add GROQ_API_KEY in AI Studio or GitHub Secrets.")
        val requestedModel = modelId.trim().ifBlank { DEFAULT_GROQ_MODEL }
        val cacheKey = "${apiKey.hashCode()}_$requestedModel"
        val initialModel = resolvedModelCache[cacheKey] ?: requestedModel
        val clampedTokens = maxReplyTokens.coerceIn(100, 4096)

        val messagesJson = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                }
            )
            priorTurns
                .filter { it.text.isNotBlank() && !it.isStreaming }
                .takeLast(8)
                .forEach { turn ->
                    put(
                        JSONObject().apply {
                            put("role", if (turn.isUser) "user" else "assistant")
                            put("content", turn.text)
                        }
                    )
                }
            put(
                JSONObject().apply {
                    put("role", "user")
                    put("content", userPrompt)
                }
            )
        }

        return withTimeout(GROQ_TIMEOUT_MS) {
            withContext(Dispatchers.IO) {
                try {
                    executeChatWithModel(
                        apiKey = apiKey,
                        targetModel = initialModel,
                        messagesJson = messagesJson,
                        maxTokens = clampedTokens,
                        onPartialText = onPartialText
                    )
                } catch (attemptErr: GroqHttpAttemptFailure) {
                    if (!isModelAccessOrMissingError(attemptErr.statusCode, attemptErr.rawBody)) {
                        throw attemptErr
                    }

                    Log.w(
                        TAG,
                        "Groq model '$initialModel' unavailable (${attemptErr.statusCode}); discovering permitted models",
                        attemptErr
                    )

                    val catalogResult = fetchPermittedCatalogModels(apiKey, excluded = initialModel)
                    if (catalogResult.catalogFetched && catalogResult.candidates.isEmpty()) {
                        throw IOException(
                            "No chat models are currently enabled for this Groq API key. " +
                                "Enable a model (e.g. llama-3.3-70b-versatile or openai/gpt-oss-20b) " +
                                "in console.groq.com -> Settings -> Limits."
                        )
                    }

                    val candidates = catalogResult.candidates
                        .ifEmpty {
                            PREFERRED_FALLBACK_MODELS.filterNot { it.equals(initialModel, ignoreCase = true) }
                        }
                        .take(4)

                    var lastFailure: Exception = attemptErr
                    for (candidate in candidates) {
                        try {
                            val result = executeChatWithModel(
                                apiKey = apiKey,
                                targetModel = candidate,
                                messagesJson = messagesJson,
                                maxTokens = clampedTokens,
                                onPartialText = onPartialText
                            )
                            resolvedModelCache[cacheKey] = candidate
                            Log.i(TAG, "Groq auto-failover succeeded using model '$candidate'")
                            return@withContext result
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: GroqHttpAttemptFailure) {
                            lastFailure = e
                            if (!isModelAccessOrMissingError(e.statusCode, e.rawBody)) {
                                throw e
                            }
                        } catch (e: Exception) {
                            lastFailure = e
                        }
                    }
                    throw lastFailure
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Groq inference error", e)
                    throw e
                }
            }
        }
    }

    private fun executeChatWithModel(
        apiKey: String,
        targetModel: String,
        messagesJson: JSONArray,
        maxTokens: Int,
        onPartialText: (accumulatedText: String, activeModelName: String) -> Unit
    ): GroqModelResult {
        val requestPayload = JSONObject().apply {
            put("model", targetModel)
            put("messages", messagesJson)
            put("max_tokens", maxTokens)
            put("temperature", 0.65)
            put("stream", true)
        }

        val request = Request.Builder()
            .url(GROQ_CHAT_COMPLETIONS_URL)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(requestPayload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
                val parsedMsg = parseGroqErrorMessage(errBody, response.code)
                throw GroqHttpAttemptFailure(
                    statusCode = response.code,
                    rawBody = errBody,
                    friendlyMessage = parsedMsg
                )
            }

            val body = response.body ?: throw IOException("Empty response stream from Groq.")
            val contentType = response.header("Content-Type").orEmpty().lowercase()
            val accumulated = StringBuilder()

            if ("text/event-stream" in contentType || "event-stream" in contentType) {
                body.charStream().buffered().use { reader ->
                    var line: String? = reader.readLine()
                    while (line != null) {
                        val trimmed = line.trim()
                        if (trimmed.startsWith("data:")) {
                            val dataStr = trimmed.removePrefix("data:").trim()
                            if (dataStr == "[DONE]") break
                            if (dataStr.isNotBlank()) {
                                val delta = extractDeltaText(dataStr)
                                if (delta.isNotEmpty()) {
                                    accumulated.append(delta)
                                    onPartialText(accumulated.toString(), targetModel)
                                }
                            }
                        }
                        line = reader.readLine()
                    }
                }
            } else {
                val raw = body.string()
                val json = JSONObject(raw)
                val text = json.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    .orEmpty()
                if (text.isNotBlank()) {
                    accumulated.append(text)
                    onPartialText(text, targetModel)
                }
            }

            val finalReply = accumulated.toString().trim()
            if (finalReply.isBlank()) {
                throw IllegalStateException("Groq returned an empty response.")
            }
            return GroqModelResult(fullText = finalReply, modelUsed = targetModel)
        }
    }

    private data class CatalogLookupResult(
        val catalogFetched: Boolean,
        val candidates: List<String>
    )

    private fun fetchPermittedCatalogModels(apiKey: String, excluded: String): CatalogLookupResult {
        return runCatching {
            val request = Request.Builder()
                .url(GROQ_MODELS_URL)
                .addHeader("Authorization", "Bearer $apiKey")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return CatalogLookupResult(catalogFetched = false, candidates = emptyList())
                }
                val raw = response.body?.string().orEmpty()
                CatalogLookupResult(
                    catalogFetched = true,
                    candidates = selectCandidateModelsFromCatalog(raw, excludedModel = excluded)
                )
            }
        }.getOrElse {
            CatalogLookupResult(catalogFetched = false, candidates = emptyList())
        }
    }

    private fun extractDeltaText(jsonLine: String): String = runCatching {
        val obj = JSONObject(jsonLine)
        obj.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("delta")
            ?.optString("content")
            .orEmpty()
    }.getOrDefault("")

    private fun parseGroqErrorMessage(rawBody: String, code: Int): String {
        val apiMessage = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        return when (code) {
            401, 403 -> "GPT Astra 6.3 authentication failed (HTTP $code). Check GROQ_API_KEY in build secrets or Developer Studio."
            429 -> "GPT Astra 6.3 rate limit reached (HTTP 429). Try switching to OpenRouter AI and retry."
            in 500..599 -> "GPT Astra 6.3 is temporarily busy (HTTP $code). Try switching to OpenRouter AI."
            else -> apiMessage.ifBlank { "GPT Astra 6.3 request failed (HTTP $code)." }
        }
    }

    fun toFriendlyErrorMessage(error: Throwable): String {
        val raw = error.localizedMessage.orEmpty()
        return raw.ifBlank { "GPT Astra 6.3 could not complete this reply. Try switching to OpenRouter AI." }
    }

    companion object {
        const val DEFAULT_GROQ_MODEL = "llama-3.3-70b-versatile"

        val PREFERRED_FALLBACK_MODELS: List<String> = listOf(
            "llama-3.3-70b-versatile",
            "openai/gpt-oss-120b",
            "openai/gpt-oss-20b",
            "llama-3.1-8b-instant",
            "qwen/qwen3-32b",
            "meta-llama/llama-4-scout-17b-16e-instruct",
            "meta-llama/llama-4-maverick-17b-128e-instruct"
        )

        private val NON_CHAT_MODEL_TOKENS = listOf(
            "whisper",
            "tts",
            "orpheus",
            "guard",
            "safeguard",
            "embed",
            "rerank",
            "compound"
        )

        fun isModelAccessOrMissingError(statusCode: Int, rawBody: String): Boolean {
            if (statusCode != 400 && statusCode != 404) return false
            val lower = rawBody.lowercase()
            return "does not exist" in lower ||
                "do not have access" in lower ||
                "model_not_found" in lower ||
                "decommissioned" in lower ||
                "model_pending_decommission" in lower ||
                "not_found_error" in lower ||
                ("model" in lower && ("not found" in lower || "not supported" in lower))
        }

        fun prioritizeCandidateChatModels(
            availableIds: List<String>,
            excludedModel: String = ""
        ): List<String> {
            val excludedLower = excludedModel.trim().lowercase()
            val available = availableIds
                .asSequence()
                .map { it.trim() }
                .filter { id ->
                    id.isNotBlank() &&
                        id.lowercase() != excludedLower &&
                        NON_CHAT_MODEL_TOKENS.none { token -> token in id.lowercase() }
                }
                .distinct()
                .toList()

            if (available.isEmpty()) return emptyList()

            val prioritized = mutableListOf<String>()
            PREFERRED_FALLBACK_MODELS.forEach { preferred ->
                val match = available.firstOrNull { it.equals(preferred, ignoreCase = true) }
                if (match != null && match !in prioritized) {
                    prioritized.add(match)
                }
            }
            available.forEach { id ->
                if (id !in prioritized) {
                    prioritized.add(id)
                }
            }
            return prioritized
        }

        fun selectCandidateModelsFromCatalog(
            rawCatalogJson: String,
            excludedModel: String = ""
        ): List<String> = runCatching {
            val data = JSONObject(rawCatalogJson).optJSONArray("data") ?: return emptyList()
            val available = buildList {
                for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    val id = item.optString("id").trim()
                    if (id.isBlank()) continue
                    val isActive = if (item.has("active")) item.optBoolean("active", true) else true
                    if (isActive) add(id)
                }
            }
            prioritizeCandidateChatModels(available, excludedModel)
        }.getOrDefault(emptyList())
    }
}
