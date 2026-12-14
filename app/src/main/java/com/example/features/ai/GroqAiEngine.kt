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

private const val TAG = "GroqAiEngine"
private const val GROQ_CHAT_COMPLETIONS_URL = "https://api.groq.com/openai/v1/chat/completions"
private const val GROQ_TIMEOUT_MS = 35_000L

data class GroqModelResult(
    val fullText: String,
    val modelUsed: String
)

/**
 * Direct Groq OpenAI-compatible Chat Completions client using OkHttp + SSE streaming.
 * Uses `groqApiKeyOverride` when published via Developer Studio, otherwise `BuildConfig.GROQ_API_KEY`.
 */
class GroqAiEngine {

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun resolveApiKey(remoteOverride: String): String? =
        sanitizeGroqKey(remoteOverride) ?: sanitizeGroqKey(BuildConfig.GROQ_API_KEY)

    suspend fun streamReply(
        userPrompt: String,
        priorTurns: List<AiChatMessage>,
        systemPrompt: String,
        modelId: String,
        maxReplyTokens: Int,
        remoteApiKeyOverride: String,
        onPartialText: (accumulatedText: String) -> Unit
    ): GroqModelResult {
        val apiKey = resolveApiKey(remoteApiKeyOverride)
            ?: throw IllegalStateException("Groq API key is missing. Add GROQ_API_KEY in AI Studio Secrets.")
        val targetModel = modelId.trim().ifBlank { "llama-3.3-70b-versatile" }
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

        val requestPayload = JSONObject().apply {
            put("model", targetModel)
            put("messages", messagesJson)
            put("max_tokens", clampedTokens)
            put("temperature", 0.65)
            put("stream", true)
        }

        return withTimeout(GROQ_TIMEOUT_MS) {
            withContext(Dispatchers.IO) {
                val request = Request.Builder()
                    .url(GROQ_CHAT_COMPLETIONS_URL)
                    .addHeader("Authorization", "Bearer $apiKey")
                    .addHeader("Content-Type", "application/json")
                    .post(requestPayload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                try {
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            val errBody = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
                            val parsedMsg = parseGroqErrorMessage(errBody, response.code)
                            throw IOException(parsedMsg)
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
                                                onPartialText(accumulated.toString())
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
                                onPartialText(text)
                            }
                        }

                        val finalReply = accumulated.toString().trim()
                        if (finalReply.isBlank()) {
                            throw IllegalStateException("Groq returned an empty response.")
                        }
                        GroqModelResult(fullText = finalReply, modelUsed = targetModel)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Groq inference error", e)
                    throw e
                }
            }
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
            429 -> "GPT Astra 6.3 rate limit reached (HTTP 429). Try switching to Sonnet 5.5 and retry."
            in 500..599 -> "GPT Astra 6.3 is temporarily busy (HTTP $code). Try switching to Sonnet 5.5."
            else -> apiMessage.ifBlank { "GPT Astra 6.3 request failed (HTTP $code)." }
        }
    }

    fun toFriendlyErrorMessage(error: Throwable): String {
        val raw = error.localizedMessage.orEmpty()
        return raw.ifBlank { "GPT Astra 6.3 could not complete this reply. Try switching to Sonnet 5.5." }
    }
}
