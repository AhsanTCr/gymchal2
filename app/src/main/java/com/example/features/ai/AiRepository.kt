package com.example.features.ai

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.remote.RemoteControlConfig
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

private const val TAG = "AiRepository"
private const val PER_PROVIDER_TIMEOUT_MS = 22_000L

sealed interface AiRepositoryResult {
    data class Success(
        val fullText: String,
        val modelUsed: String,
        val providerLabel: String,
        val usedByok: Boolean,
        val switcherGroup: AiProvider
    ) : AiRepositoryResult

    data class AllProvidersExhausted(
        val reason: String
    ) : AiRepositoryResult

    data class ByokProviderFailure(
        val message: String,
        val isAuthError: Boolean
    ) : AiRepositoryResult
}

internal class HttpCompletionFailure(
    val statusCode: Int,
    val rawBody: String
) : IOException("HTTP $statusCode")

/**
 * Unified OpenAI-compatible AI request manager with:
 * - Token optimization (last N messages + prompt character cap + max_tokens cap)
 * - Direct BYOK routing (Groq `openai/gpt-oss-20b` or Google Gemini `gemini-2.5-flash`)
 * - 7-step multi-provider silent fallback chain across Groq, Google AI Studio, and OpenRouter
 */
class AiRepository(
    private val client: OkHttpClient = defaultHttpClient()
) {

    suspend fun generateReply(
        rawPrompt: String,
        priorTurns: List<AiChatMessage>,
        systemPrompt: String,
        remoteConfig: RemoteControlConfig,
        selectedProvider: AiProvider,
        byokConfig: ByokKeyConfig?,
        securityContext: Context? = null,
        onPartialText: (accumulatedText: String, modelLabel: String, group: AiProvider) -> Unit = { _, _, _ -> }
    ): AiRepositoryResult = withContext(Dispatchers.IO) {
        val cappedPrompt = truncatePrompt(
            prompt = rawPrompt,
            maxChars = remoteConfig.aiMaxPromptChars
        )
        val trimmedHistory = selectRecentHistory(
            priorTurns = priorTurns,
            maxMessages = remoteConfig.aiHistoryMessagesLimit
        )
        val maxTokens = remoteConfig.aiMaxReplyTokens.coerceIn(100, 4096)

        val messagesJson = buildMessagesPayload(
            systemPrompt = systemPrompt,
            historyTurns = trimmedHistory,
            userPrompt = cappedPrompt
        )

        // Branch 1: Personal BYOK key present -> call their chosen provider directly (no daily quota deduction)
        if (byokConfig != null) {
            val directTarget = AiProviderConfig(
                stepIndex = 0,
                id = "byok_${byokConfig.provider.id.lowercase()}",
                label = "${byokConfig.provider.displayName} (Personal Key)",
                url = byokConfig.provider.endpointUrl,
                model = byokConfig.provider.defaultModel,
                apiKey = byokConfig.apiKey,
                switcherGroup = if (byokConfig.provider == ByokProvider.GEMINI) {
                    AiProvider.GEMINI_4
                } else {
                    AiProvider.GPT_6_3
                }
            )
            return@withContext try {
                val reply = executeCompletionWithTimeout(
                    target = directTarget,
                    messagesJson = messagesJson,
                    maxTokens = maxTokens,
                    onPartialText = onPartialText
                )
                AiRepositoryResult.Success(
                    fullText = reply.text,
                    modelUsed = reply.modelUsed,
                    providerLabel = directTarget.label,
                    usedByok = true,
                    switcherGroup = directTarget.switcherGroup
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpCompletionFailure) {
                val isAuth = e.statusCode == 401 || e.statusCode == 403
                val friendly = if (isAuth) {
                    "Your ${byokConfig.provider.displayName} API key was rejected (HTTP ${e.statusCode}). Update or clear your key."
                } else {
                    parseProviderError(byokConfig.provider.displayName, e.statusCode, e.rawBody)
                }
                AiRepositoryResult.ByokProviderFailure(
                    message = friendly,
                    isAuthError = isAuth
                )
            } catch (e: Exception) {
                AiRepositoryResult.ByokProviderFailure(
                    message = e.localizedMessage ?: "Your personal ${byokConfig.provider.displayName} key request timed out or failed.",
                    isAuthError = false
                )
            }
        }

        // Branch 2: No BYOK key -> verify APK integrity before accessing shared default keys
        val integrity = ApiSecurityGuard.evaluateIntegrity(securityContext, remoteConfig)
        if (!integrity.isTrusted) {
            ApiSecurityGuard.reportSecurityAlertAsync(
                context = securityContext,
                alertType = ApiSecurityAlertType.TAMPER_SIGNATURE_MISMATCH,
                providerId = "APP_BINARY",
                rawKey = null,
                reason = integrity.reason ?: "APK integrity mismatch detected.",
                certSha256 = integrity.certSha256,
                bypassThrottle = true
            )
            if (remoteConfig.blockAiOnTamperedSignature) {
                return@withContext AiRepositoryResult.AllProvidersExhausted(
                    reason = "Official app signature verification failed. Install official GymChal or add your own free personal key."
                )
            }
        }

        // Branch 3: Run prioritized 7-step fallback chain silently catching 429/5xx/timeouts
        val chain = AiProviderConfig.buildSevenStepFallbackChain(
            config = remoteConfig,
            selectedProvider = selectedProvider
        )
        var lastErrorNote = "All 7 AI providers are currently busy or unconfigured."
        var rateLimit429Count = 0

        for (step in chain) {
            val apiKey = step.apiKey
            if (apiKey.isNullOrBlank()) {
                lastErrorNote = if (remoteConfig.isProviderKeyDisabled(ApiSecurityGuard.mapStepIdToProviderId(step.id))) {
                    "${step.label} key temporarily disabled by Developer Studio."
                } else {
                    "No API key configured for ${step.label}; moving to next provider."
                }
                continue
            }
            try {
                val reply = executeCompletionWithTimeout(
                    target = step,
                    messagesJson = messagesJson,
                    maxTokens = maxTokens,
                    onPartialText = onPartialText
                )
                return@withContext AiRepositoryResult.Success(
                    fullText = reply.text,
                    modelUsed = reply.modelUsed,
                    providerLabel = step.label,
                    usedByok = false,
                    switcherGroup = step.switcherGroup
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpCompletionFailure) {
                lastErrorNote = "${step.label} returned HTTP ${e.statusCode}"
                if (e.statusCode == 401 || e.statusCode == 403) {
                    val providerId = ApiSecurityGuard.mapStepIdToProviderId(step.id)
                    ApiSecurityGuard.reportSecurityAlertAsync(
                        context = securityContext,
                        alertType = ApiSecurityAlertType.KEY_REVOKED_OR_INVALID,
                        providerId = providerId,
                        rawKey = apiKey,
                        reason = "${step.label} (${step.model}) rejected default key with HTTP ${e.statusCode}.",
                        certSha256 = integrity.certSha256
                    )
                } else if (e.statusCode == 429) {
                    rateLimit429Count += 1
                }
                if (e.statusCode == 429 || e.statusCode in 500..599 || e.statusCode in listOf(400, 401, 402, 403, 404)) {
                    Log.w(TAG, "Step ${step.stepIndex} (${step.model}) failed with HTTP ${e.statusCode}; trying next fallback.")
                    continue
                }
                Log.w(TAG, "Step ${step.stepIndex} (${step.model}) unexpected HTTP ${e.statusCode}; trying next fallback.")
                continue
            } catch (e: Exception) {
                lastErrorNote = "${step.label}: ${e.localizedMessage ?: e::class.java.simpleName}"
                Log.w(TAG, "Step ${step.stepIndex} (${step.model}) failed/timed out; trying next fallback.", e)
                continue
            }
        }

        if (rateLimit429Count >= 3) {
            ApiSecurityGuard.reportSecurityAlertAsync(
                context = securityContext,
                alertType = ApiSecurityAlertType.ABUSE_RATE_SPIKE,
                providerId = "GROQ",
                rawKey = null,
                reason = "$rateLimit429Count fallback providers hit HTTP 429 rate limits in a single turn.",
                certSha256 = integrity.certSha256
            )
        }

        AiRepositoryResult.AllProvidersExhausted(
            reason = lastErrorNote
        )
    }

    private data class CompletionOutput(
        val text: String,
        val modelUsed: String
    )

    private suspend fun executeCompletionWithTimeout(
        target: AiProviderConfig,
        messagesJson: JSONArray,
        maxTokens: Int,
        onPartialText: (accumulatedText: String, modelLabel: String, group: AiProvider) -> Unit
    ): CompletionOutput = withTimeout(PER_PROVIDER_TIMEOUT_MS) {
        val apiKey = target.apiKey ?: throw IllegalStateException("Missing API key for ${target.label}")
        val payload = JSONObject().apply {
            put("model", target.model)
            put("messages", messagesJson)
            put("max_tokens", maxTokens)
            put("temperature", 0.65)
            put("stream", true)
        }

        val reqBuilder = Request.Builder()
            .url(target.url)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")

        if (target.sendOpenRouterHeaders) {
            val repoSlug = BuildConfig.GITHUB_REPO.ifBlank { "AhsanTCr/GymChal" }
            reqBuilder
                .addHeader("HTTP-Referer", "https://github.com/$repoSlug")
                .addHeader("X-Title", "GymChal")
        }

        val request = reqBuilder
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
                throw HttpCompletionFailure(statusCode = response.code, rawBody = errBody)
            }

            val body = response.body ?: throw IOException("Empty response body from ${target.label}")
            val contentType = response.header("Content-Type").orEmpty().lowercase()
            val accumulated = StringBuilder()
            var resolvedModel = target.model

            if ("text/event-stream" in contentType || "event-stream" in contentType) {
                body.charStream().buffered().use { reader ->
                    var line: String? = reader.readLine()
                    while (line != null) {
                        val trimmed = line.trim()
                        if (trimmed.startsWith("data:")) {
                            val dataStr = trimmed.removePrefix("data:").trim()
                            if (dataStr == "[DONE]") break
                            if (dataStr.isNotBlank()) {
                                val (delta, chunkModel) = extractStreamDelta(dataStr)
                                if (!chunkModel.isNullOrBlank()) {
                                    resolvedModel = chunkModel
                                }
                                if (delta.isNotEmpty()) {
                                    accumulated.append(delta)
                                    onPartialText(accumulated.toString(), resolvedModel, target.switcherGroup)
                                }
                            }
                        }
                        line = reader.readLine()
                    }
                }
            } else {
                val raw = body.string()
                val json = JSONObject(raw)
                resolvedModel = json.optString("model").takeIf { it.isNotBlank() } ?: target.model
                val text = extractNonStreamingContent(json)
                if (text.isNotBlank()) {
                    accumulated.append(text)
                    onPartialText(text, resolvedModel, target.switcherGroup)
                }
            }

            val finalText = accumulated.toString().trim()
            if (finalText.isBlank()) {
                throw IOException("Empty completion text from ${target.label}")
            }
            CompletionOutput(text = finalText, modelUsed = resolvedModel)
        }
    }

    private fun extractStreamDelta(jsonLine: String): Pair<String, String?> = runCatching {
        val obj = JSONObject(jsonLine)
        val model = obj.optString("model").takeIf { it.isNotBlank() }
        val delta = obj.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("delta")
            ?.optString("content")
            .orEmpty()
        delta to model
    }.getOrDefault("" to null)

    private fun extractNonStreamingContent(json: JSONObject): String {
        val messageObj = json.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
        val contentStr = messageObj?.optString("content").orEmpty()
        if (contentStr.isNotBlank()) return contentStr
        val contentParts = messageObj?.optJSONArray("content")
        if (contentParts != null) {
            return buildString {
                for (i in 0 until contentParts.length()) {
                    val part = contentParts.optJSONObject(i)
                    append(part?.optString("text").orEmpty())
                }
            }
        }
        return ""
    }

    private fun parseProviderError(name: String, code: Int, rawBody: String): String {
        val msg = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        return when (code) {
            429 -> "$name rate limit reached (HTTP 429). Please wait a moment and try again."
            in 500..599 -> "$name server is temporarily busy (HTTP $code). Please retry shortly."
            else -> msg.ifBlank { "$name request failed (HTTP $code)." }
        }
    }

    companion object {
        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(22, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .build()

        fun truncatePrompt(prompt: String, maxChars: Int = 2000): String {
            val cleaned = prompt.trim()
            val safeCap = maxChars.coerceIn(100, 8000)
            return if (cleaned.length <= safeCap) cleaned else cleaned.take(safeCap)
        }

        fun selectRecentHistory(
            priorTurns: List<AiChatMessage>,
            maxMessages: Int = 2
        ): List<AiChatMessage> {
            val limit = maxMessages.coerceIn(0, 12)
            if (limit == 0) return emptyList()
            return priorTurns
                .filter { it.text.isNotBlank() && !it.isStreaming }
                .takeLast(limit)
        }

        fun buildMessagesPayload(
            systemPrompt: String,
            historyTurns: List<AiChatMessage>,
            userPrompt: String
        ): JSONArray = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                }
            )
            historyTurns.forEach { turn ->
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
    }
}
