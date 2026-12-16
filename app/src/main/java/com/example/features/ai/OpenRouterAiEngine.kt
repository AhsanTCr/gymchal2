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
import java.util.concurrent.TimeUnit

private const val TAG = "OpenRouterAiEngine"
private const val OPENROUTER_CHAT_COMPLETIONS_URL = "https://openrouter.ai/api/v1/chat/completions"
private const val OPENROUTER_TIMEOUT_MS = 45_000L

data class OpenRouterModelResult(
    val fullText: String,
    val modelUsed: String
)

private data class OpenRouterHttpAttemptFailure(
    val statusCode: Int,
    val rawBody: String,
    val friendlyMessage: String
) : IOException(friendlyMessage)

/**
 * Direct OpenRouter OpenAI-compatible Chat Completions client using OkHttp + SSE streaming.
 * Supports Claude, DeepSeek, Qwen, and `openrouter/free` auto-routing via `OPENROUTER_API_KEY`
 * or an optional Developer Studio override key.
 */
class OpenRouterAiEngine {

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun resolveApiKey(remoteOverride: String): String? =
        sanitizeApiKey(remoteOverride) ?: sanitizeApiKey(BuildConfig.OPENROUTER_API_KEY)

    suspend fun streamReply(
        userPrompt: String,
        priorTurns: List<AiChatMessage>,
        systemPrompt: String,
        modelId: String,
        maxReplyTokens: Int,
        remoteApiKeyOverride: String,
        onPartialText: (accumulatedText: String, activeModelName: String) -> Unit
    ): OpenRouterModelResult {
        val apiKey = resolveApiKey(remoteApiKeyOverride)
            ?: throw IllegalStateException(
                "OpenRouter API key is missing. Add OPENROUTER_API_KEY in AI Studio Secrets, GitHub Secrets, or Developer Studio."
            )

        val requestedModel = modelId.trim().ifBlank { DEFAULT_OPENROUTER_MODEL }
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

        return withTimeout(OPENROUTER_TIMEOUT_MS) {
            withContext(Dispatchers.IO) {
                try {
                    executeChatWithModel(
                        apiKey = apiKey,
                        targetModel = requestedModel,
                        messagesJson = messagesJson,
                        maxTokens = clampedTokens,
                        onPartialText = onPartialText
                    )
                } catch (attemptErr: OpenRouterHttpAttemptFailure) {
                    val shouldFallbackToFree = requestedModel != DEFAULT_OPENROUTER_MODEL &&
                        isRecoverableModelOrCreditError(attemptErr.statusCode, attemptErr.rawBody)
                    if (!shouldFallbackToFree) {
                        throw attemptErr
                    }
                    Log.w(
                        TAG,
                        "OpenRouter model '$requestedModel' unavailable (${attemptErr.statusCode}); falling back to $DEFAULT_OPENROUTER_MODEL",
                        attemptErr
                    )
                    executeChatWithModel(
                        apiKey = apiKey,
                        targetModel = DEFAULT_OPENROUTER_MODEL,
                        messagesJson = messagesJson,
                        maxTokens = clampedTokens,
                        onPartialText = onPartialText
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "OpenRouter inference error", e)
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
    ): OpenRouterModelResult {
        val requestPayload = JSONObject().apply {
            put("model", targetModel)
            put("messages", messagesJson)
            put("max_tokens", maxTokens)
            put("temperature", 0.65)
            put("stream", true)
        }

        val repoSlug = BuildConfig.GITHUB_REPO.ifBlank { "AhsanTCr/GymChal" }
        val request = Request.Builder()
            .url(OPENROUTER_CHAT_COMPLETIONS_URL)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .addHeader("HTTP-Referer", "https://github.com/$repoSlug")
            .addHeader("X-Title", "GymChal")
            .post(requestPayload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
                val parsedMsg = parseOpenRouterErrorMessage(errBody, response.code)
                throw OpenRouterHttpAttemptFailure(
                    statusCode = response.code,
                    rawBody = errBody,
                    friendlyMessage = parsedMsg
                )
            }

            val body = response.body ?: throw IOException("Empty response stream from OpenRouter.")
            val contentType = response.header("Content-Type").orEmpty().lowercase()
            val accumulated = StringBuilder()
            var resolvedModel = targetModel

            if ("text/event-stream" in contentType || "event-stream" in contentType) {
                body.charStream().buffered().use { reader ->
                    var line: String? = reader.readLine()
                    while (line != null) {
                        val trimmed = line.trim()
                        if (trimmed.startsWith("data:")) {
                            val dataStr = trimmed.removePrefix("data:").trim()
                            if (dataStr == "[DONE]") break
                            if (dataStr.isNotBlank()) {
                                val parsedChunk = extractDeltaAndModel(dataStr)
                                if (!parsedChunk.model.isNullOrBlank()) {
                                    resolvedModel = parsedChunk.model
                                }
                                if (parsedChunk.delta.isNotEmpty()) {
                                    accumulated.append(parsedChunk.delta)
                                    onPartialText(accumulated.toString(), resolvedModel)
                                }
                            }
                        }
                        line = reader.readLine()
                    }
                }
            } else {
                val raw = body.string()
                val json = JSONObject(raw)
                resolvedModel = json.optString("model").takeIf { it.isNotBlank() } ?: targetModel
                val text = json.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    .orEmpty()
                if (text.isNotBlank()) {
                    accumulated.append(text)
                    onPartialText(text, resolvedModel)
                }
            }

            val finalReply = accumulated.toString().trim()
            if (finalReply.isBlank()) {
                throw IllegalStateException("OpenRouter returned an empty response.")
            }
            return OpenRouterModelResult(fullText = finalReply, modelUsed = resolvedModel)
        }
    }

    private data class StreamChunk(
        val delta: String,
        val model: String?
    )

    private fun extractDeltaAndModel(jsonLine: String): StreamChunk = runCatching {
        val obj = JSONObject(jsonLine)
        val model = obj.optString("model").takeIf { it.isNotBlank() }
        val delta = obj.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("delta")
            ?.optString("content")
            .orEmpty()
        StreamChunk(delta = delta, model = model)
    }.getOrDefault(StreamChunk(delta = "", model = null))

    private fun parseOpenRouterErrorMessage(rawBody: String, code: Int): String {
        val apiMessage = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        return when (code) {
            401, 403 -> "OpenRouter authentication failed (HTTP $code). Check OPENROUTER_API_KEY in build secrets or Developer Studio."
            402 -> "Selected OpenRouter model requires credits. Switch to openrouter/free or try GPT Astra 6.3."
            429 -> "OpenRouter rate limit reached (HTTP 429). Try switching to GPT Astra 6.3 and retry."
            in 500..599 -> "OpenRouter is temporarily busy (HTTP $code). Try switching to GPT Astra 6.3."
            else -> apiMessage.ifBlank { "OpenRouter request failed (HTTP $code)." }
        }
    }

    fun toFriendlyErrorMessage(error: Throwable): String {
        val raw = error.localizedMessage.orEmpty()
        return raw.ifBlank { "OpenRouter AI could not complete this reply. Try switching to GPT Astra 6.3." }
    }

    companion object {
        const val DEFAULT_OPENROUTER_MODEL = "openrouter/free"

        val CURATED_OPENROUTER_MODELS: List<String> = listOf(
            "openrouter/free",
            "deepseek/deepseek-chat",
            "deepseek/deepseek-r1",
            "anthropic/claude-3.5-sonnet",
            "qwen/qwen-2.5-72b-instruct"
        )

        fun isRecoverableModelOrCreditError(statusCode: Int, rawBody: String): Boolean {
            if (statusCode == 402 || statusCode == 404 || statusCode == 400) return true
            val lower = rawBody.lowercase()
            return "model" in lower && ("not found" in lower || "unavailable" in lower)
        }
    }
}
