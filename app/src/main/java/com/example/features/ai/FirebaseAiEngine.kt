package com.example.features.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiEngine"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class GeminiModelResult(
    val fullText: String,
    val modelUsed: String
)

/**
 * Gemini inference engine powered strictly by Firebase AI Logic (`Firebase.ai`) and App Check.
 * Uses `gemini-4-hydrogen` (`ThinkingLevel.LOW`) with split-timeout transient failover to
 * `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`).
 */
class FirebaseAiEngine {

    private var cachedSignature: String? = null
    private var cachedPair: Pair<GenerativeModel, GenerativeModel>? = null

    private fun resolveModels(
        systemPrompt: String,
        maxReplyTokens: Int
    ): Pair<GenerativeModel, GenerativeModel> {
        val clampedTokens = maxReplyTokens.coerceIn(100, 4096)
        val signature = "${systemPrompt.hashCode()}_$clampedTokens"
        val existing = cachedPair
        if (existing != null && cachedSignature == signature) {
            return existing
        }

        val instructionContent = content { text(systemPrompt) }
        val primary = Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = generationConfig {
                maxOutputTokens = clampedTokens
                temperature = 0.7f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = instructionContent
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = generationConfig {
                maxOutputTokens = clampedTokens
                temperature = 0.7f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = instructionContent
        )
        val created = primary to fallback
        cachedSignature = signature
        cachedPair = created
        return created
    }

    suspend fun streamReply(
        userPrompt: String,
        priorTurns: List<AiChatMessage>,
        systemPrompt: String,
        maxReplyTokens: Int,
        onPartialText: (accumulatedText: String, activeModelName: String) -> Unit
    ): GeminiModelResult {
        val (primaryModel, fallbackModel) = resolveModels(systemPrompt, maxReplyTokens)
        val history: List<Content> = priorTurns
            .filter { it.text.isNotBlank() && !it.isStreaming }
            .takeLast(8)
            .map { turn ->
                content(role = if (turn.isUser) "user" else "model") {
                    text(turn.text)
                }
            }

        suspend fun executeOnModel(model: GenerativeModel, modelLabel: String): GeminiModelResult {
            val accumulated = StringBuilder()
            val stream = if (history.isEmpty()) {
                model.generateContentStream(userPrompt)
            } else {
                model.startChat(history = history).sendMessageStream(userPrompt)
            }
            stream.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartialText(accumulated.toString(), modelLabel)
                }
            }
            val finalText = accumulated.toString().trim()
            if (finalText.isBlank()) {
                throw IllegalStateException("Gemini returned an empty response.")
            }
            return GeminiModelResult(fullText = finalText, modelUsed = modelLabel)
        }

        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                executeOnModel(primaryModel, PRIMARY_MODEL_NAME)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                executeOnModel(fallbackModel, FALLBACK_MODEL_NAME)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                Log.e(TAG, "Non-transient Gemini failure", e)
                throw e
            }
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini hit transient error; failing over to $FALLBACK_MODEL_NAME", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                executeOnModel(fallbackModel, FALLBACK_MODEL_NAME)
            }
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    fun toFriendlyErrorMessage(error: Throwable): String {
        val raw = error.localizedMessage.orEmpty()
        val lower = raw.lowercase()
        val diag = com.example.services.lastAppCheckInitDiagnostic
        val detail = raw.replace(Regex("\\s+"), " ").trim().take(160)
        return when {
            error is TimeoutCancellationException ->
                "Sonnet 5.5 took too long to respond. You can switch to GPT Astra 6.3 and retry."
            "app check" in lower || "403" in lower -> {
                val detailSuffix = if (detail.isNotBlank()) " ($detail)" else ""
                "Sonnet 5.5 attestation failed (403 • $diag)$detailSuffix. Ensure Google Services & reCAPTCHA site key match this signed build, or switch to GPT Astra 6.3."
            }
            "quota" in lower || "429" in lower || error is QuotaExceededException ->
                "Sonnet 5.5 rate limit reached right now. Switch to GPT Astra 6.3 and retry."
            raw.isNotBlank() -> raw
            else -> "Sonnet 5.5 could not complete this reply."
        }
    }
}
