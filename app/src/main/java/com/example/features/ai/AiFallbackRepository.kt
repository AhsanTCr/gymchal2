package com.example.features.ai

import android.util.Log
import com.example.BuildConfig
import com.example.remote.RemoteControlConfig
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

private const val TAG = "AiFallbackRepository"
private const val REQUEST_TIMEOUT_MS = 35_000L

data class AiModelStep(
    val providerName: String,
    val apiUrl: String,
    val modelId: String,
    val apiKey: String?
)

data class AiEngineResult(
    val fullText: String,
    val modelUsed: String
)

class AiFallbackRepository {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun getCompletion(
        userPrompt: String,
        priorTurns: List<AiChatMessage>,
        systemPrompt: String,
        config: RemoteControlConfig
    ): AiEngineResult = withContext(Dispatchers.IO) {
        // Token Optimization: truncate prompt to ~2000 chars (~500 tokens)
        val truncatedPrompt = if (userPrompt.length > 2000) userPrompt.take(2000) else userPrompt

        // Token Optimization: take only last 2 messages of chat history
        val recentTurns = priorTurns.filter { it.text.isNotBlank() && !it.isStreaming }.takeLast(2)

        val groqKey = sanitizeApiKey(config.groqApiKeyOverride) ?: sanitizeApiKey(BuildConfig.GROQ_API_KEY) ?: "gsk_placeholder"
        val openRouterKey = sanitizeApiKey(config.openRouterApiKeyOverride) ?: sanitizeApiKey(BuildConfig.OPENROUTER_API_KEY) ?: "sk-or-placeholder"

        val fallbackSteps = listOf(
            // 1. Primary (Groq - Model 1)
            AiModelStep("Groq Model 1", "https://api.groq.com/openai/v1/chat/completions", "openai/gpt-oss-20b", groqKey),
            // 2. Fallback 1 (Groq - Model 2)
            AiModelStep("Groq Model 2", "https://api.groq.com/openai/v1/chat/completions", "openai/gpt-oss-120b", groqKey),
            // 3. Fallback 2 (Groq - Model 3)
            AiModelStep("Groq Model 3", "https://api.groq.com/openai/v1/chat/completions", "qwen/qwen3.8-27b", groqKey),
            // 4. Fallback 3 (Google AI Studio - Gemini Flash)
            AiModelStep("Gemini Flash", "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions", "gemini-2.5-flash", openRouterKey),
            // 5. Fallback 4 (Google AI Studio - Gemini Flash Lite)
            AiModelStep("Gemini Flash Lite", "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions", "gemini-2.5-flash-lite", openRouterKey),
            // 6. Fallback 5 (OpenRouter - Llama Free)
            AiModelStep("OpenRouter Llama", "https://openrouter.ai/api/v1/chat/completions", "meta-llama/llama-3.3-70b-instruct:free", openRouterKey),
            // 7. Fallback 6 (OpenRouter - Auto Free)
            AiModelStep("OpenRouter Auto", "https://openrouter.ai/api/v1/chat/completions", "openrouter/free", openRouterKey)
        )

        var lastException: Exception = IOException("All AI fallback providers exhausted.")

        for (step in fallbackSteps) {
            try {
                val result = executeStep(
                    step = step,
                    userPrompt = truncatedPrompt,
                    priorTurns = recentTurns,
                    systemPrompt = systemPrompt,
                    maxTokens = 400
                )
                Log.i(TAG, "AI fallback succeeded using ${step.providerName} (${step.modelId})")
                return@withContext result
            } catch (e: Exception) {
                Log.w(TAG, "AI provider ${step.providerName} (${step.modelId}) failed: ${e.message}. Trying next...", e)
                lastException = e
            }
        }

        throw lastException
    }

    private suspend fun executeStep(
        step: AiModelStep,
        userPrompt: String,
        priorTurns: List<AiChatMessage>,
        systemPrompt: String,
        maxTokens: Int
    ): AiEngineResult = withTimeout(REQUEST_TIMEOUT_MS) {
        val messagesArray = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                }
            )
            priorTurns.forEach { turn ->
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

        val requestJson = JSONObject().apply {
            put("model", step.modelId)
            put("messages", messagesArray)
            put("max_tokens", maxTokens)
            put("temperature", 0.7)
        }

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val requestBody = requestJson.toString().toRequestBody(mediaType)

        val reqBuilder = Request.Builder()
            .url(step.apiUrl)
            .post(requestBody)
            .addHeader("Content-Type", "application/json")

        if (!step.apiKey.isNullOrBlank()) {
            reqBuilder.addHeader("Authorization", "Bearer ${step.apiKey}")
        }
        if (step.apiUrl.contains("openrouter.ai") || step.apiUrl.contains("generativelanguage.googleapis.com")) {
            reqBuilder.addHeader("HTTP-Referer", "https://gymchal.app")
            reqBuilder.addHeader("X-Title", "GymChal")
        }

        val request = reqBuilder.build()

        httpClient.newCall(request).execute().use { response ->
            val code = response.code
            val bodyString = response.body?.string().orEmpty()

            if (code == 429 || code in 500..599) {
                throw IOException("Rate limit or server error ($code): $bodyString")
            }
            if (!response.isSuccessful) {
                throw IOException("AI HTTP error ($code): $bodyString")
            }

            val json = JSONObject(bodyString)
            val choices = json.optJSONArray("choices")
            if (choices != null && choices.length() > 0) {
                val firstChoice = choices.getJSONObject(0)
                val messageObj = firstChoice.optJSONObject("message")
                val content = messageObj?.optString("content")?.trim()
                if (!content.isNullOrBlank()) {
                    return@withTimeout AiEngineResult(
                        fullText = content,
                        modelUsed = "${step.providerName} (${step.modelId})"
                    )
                }
            }
            throw IOException("Invalid or empty response structure from AI provider.")
        }
    }
}
