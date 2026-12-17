package com.example.features.ai

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

enum class VoiceCoachStatus {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR
}

private val FENCED_CODE_REGEX = Regex("```[\\s\\S]*?```")
private val MD_LINK_REGEX = Regex("\\[([^\\]]+)]\\(([^)]+)\\)")
private val MD_HEADER_REGEX = Regex("(?m)^#{1,6}\\s*")
private val MD_BULLET_REGEX = Regex("(?m)^\\s*[-*•+]\\s+")
private val MD_QUOTE_REGEX = Regex("(?m)^\\s*>+\\s*")
private val MULTI_SPACE_REGEX = Regex("\\s+")
private val SENTENCE_BOUNDARY_REGEX = Regex("(?<=[.!?])\\s+")

fun sanitizeMarkdownForSpeech(rawMarkdown: String): String {
    if (rawMarkdown.isBlank()) return ""
    var cleaned = rawMarkdown
    cleaned = FENCED_CODE_REGEX.replace(cleaned, " Code snippet. ")
    cleaned = MD_LINK_REGEX.replace(cleaned) { match -> match.groupValues[1] }
    cleaned = MD_HEADER_REGEX.replace(cleaned, "")
    cleaned = MD_BULLET_REGEX.replace(cleaned, "")
    cleaned = MD_QUOTE_REGEX.replace(cleaned, "")
    cleaned = cleaned
        .replace("**", "")
        .replace("__", "")
        .replace("~~", "")
        .replace("`", "")
        .replace('*', ' ')
    return MULTI_SPACE_REGEX.replace(cleaned, " ").trim()
}

fun splitIntoSpeechChunks(cleanText: String, maxChunkChars: Int = 220): List<String> {
    val normalized = cleanText.trim()
    if (normalized.isEmpty()) return emptyList()
    val safeLimit = maxChunkChars.coerceIn(60, 1000)
    val sentences = SENTENCE_BOUNDARY_REGEX.split(normalized)
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    val result = mutableListOf<String>()
    var buffer = StringBuilder()

    fun flushBuffer() {
        val text = buffer.toString().trim()
        if (text.isNotEmpty()) result.add(text)
        buffer = StringBuilder()
    }

    for (sentence in sentences) {
        if (sentence.length <= safeLimit) {
            val combinedLen = if (buffer.isEmpty()) sentence.length else buffer.length + 1 + sentence.length
            if (combinedLen <= safeLimit) {
                if (buffer.isNotEmpty()) buffer.append(' ')
                buffer.append(sentence)
            } else {
                flushBuffer()
                buffer.append(sentence)
            }
        } else {
            flushBuffer()
            var cursor = 0
            while (cursor < sentence.length) {
                val hardEnd = (cursor + safeLimit).coerceAtMost(sentence.length)
                val splitAt = if (hardEnd == sentence.length) {
                    hardEnd
                } else {
                    val lastSpace = sentence.lastIndexOf(' ', hardEnd)
                    if (lastSpace > cursor) lastSpace else hardEnd
                }
                val slice = sentence.substring(cursor, splitAt).trim()
                if (slice.isNotEmpty()) result.add(slice)
                cursor = if (splitAt < sentence.length && sentence[splitAt] == ' ') splitAt + 1 else splitAt
            }
        }
    }
    flushBuffer()
    return result
}

/**
 * Fully on-device voice controller combining Android [SpeechRecognizer] (mic -> text)
 * and Android [TextToSpeech] (reply text -> low-latency chunked spoken audio) without external servers.
 */
class LocalVoiceCoachController(
    context: Context
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val isRobolectric = Build.FINGERPRINT.contains("robolectric", ignoreCase = true)

    private val _status = MutableStateFlow(VoiceCoachStatus.IDLE)
    val status: StateFlow<VoiceCoachStatus> = _status.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<String?>(null)
    val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

    private val _isTtsReady = MutableStateFlow(false)
    val isTtsReady: StateFlow<Boolean> = _isTtsReady.asStateFlow()

    private var tts: TextToSpeech? = null
    private var recognizer: SpeechRecognizer? = null
    private val utteranceSeq = AtomicInteger(0)
    private var pendingUtteranceCount = 0
    private var activeBatchPrefix: String = ""
    private var activeSpeechFinishCallback: (() -> Unit)? = null
    private var deferredSpeechRequest: Triple<String?, String, (() -> Unit)>? = null
    private var isReleased = false

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun ensureTtsInitialized() {
        if (isReleased || isRobolectric || tts != null) return
        runCatching {
            tts = TextToSpeech(appContext) { initCode ->
                runOnMain {
                    if (isReleased) return@runOnMain
                    if (initCode == TextToSpeech.SUCCESS) {
                        val engine = tts
                        if (engine != null) {
                            val defaultLangResult = engine.setLanguage(Locale.getDefault())
                            if (defaultLangResult == TextToSpeech.LANG_MISSING_DATA ||
                                defaultLangResult == TextToSpeech.LANG_NOT_SUPPORTED
                            ) {
                                engine.setLanguage(Locale.US)
                            }
                            engine.setSpeechRate(1.02f)
                            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                override fun onStart(utteranceId: String?) = Unit

                                override fun onDone(utteranceId: String?) {
                                    handleUtteranceSettled(utteranceId)
                                }

                                @Deprecated("Deprecated in API 21")
                                override fun onError(utteranceId: String?) {
                                    handleUtteranceSettled(utteranceId)
                                }

                                override fun onError(utteranceId: String?, errorCode: Int) {
                                    handleUtteranceSettled(utteranceId)
                                }
                            })
                        }
                        _isTtsReady.value = true
                        deferredSpeechRequest?.let { (msgId, rawText, cb) ->
                            deferredSpeechRequest = null
                            speakTextInternal(msgId, rawText, cb)
                        }
                    } else {
                        _isTtsReady.value = false
                        _errorMessage.value = "Phone text-to-speech engine could not start."
                    }
                }
            }
        }
    }

    private fun handleUtteranceSettled(utteranceId: String?) {
        runOnMain {
            if (isReleased || utteranceId == null) return@runOnMain
            if (!utteranceId.startsWith(activeBatchPrefix)) return@runOnMain
            pendingUtteranceCount = (pendingUtteranceCount - 1).coerceAtLeast(0)
            if (pendingUtteranceCount == 0) {
                _speakingMessageId.value = null
                if (_status.value == VoiceCoachStatus.SPEAKING) {
                    _status.value = VoiceCoachStatus.IDLE
                }
                val callback = activeSpeechFinishCallback
                activeSpeechFinishCallback = null
                callback?.invoke()
            }
        }
    }

    fun startListening(onFinalResult: (String) -> Unit) {
        runOnMain {
            if (isReleased) return@runOnMain
            stopSpeakingInternal()
            _errorMessage.value = null
            _partialTranscript.value = ""

            if (isRobolectric || !SpeechRecognizer.isRecognitionAvailable(appContext)) {
                _status.value = VoiceCoachStatus.ERROR
                _errorMessage.value = "On-device voice input is unavailable here. Type a question or tap Listen on replies."
                return@runOnMain
            }

            runCatching {
                recognizer?.destroy()
                val created = SpeechRecognizer.createSpeechRecognizer(appContext)
                created.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _status.value = VoiceCoachStatus.LISTENING
                    }

                    override fun onBeginningOfSpeech() = Unit

                    override fun onRmsChanged(rmsdB: Float) {
                        _rmsLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        _rmsLevel.value = 0f
                    }

                    override fun onError(error: Int) {
                        _rmsLevel.value = 0f
                        _status.value = VoiceCoachStatus.ERROR
                        _errorMessage.value = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error. Please try again."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for Live Voice."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Voice recognition timed out. Try speaking clearly closer to the mic."
                            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                "Didn't catch that. Tap the orb and speak again."
                            else -> "Voice input paused. Tap the orb to retry."
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        _rmsLevel.value = 0f
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val spoken = matches?.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
                        _partialTranscript.value = ""
                        if (spoken.isEmpty()) {
                            _status.value = VoiceCoachStatus.ERROR
                            _errorMessage.value = "Didn't catch any speech. Tap the orb to try again."
                        } else {
                            _status.value = VoiceCoachStatus.THINKING
                            onFinalResult(spoken)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull { it.isNotBlank() }
                            ?.trim()
                        if (!partial.isNullOrEmpty()) {
                            _partialTranscript.value = partial
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
                recognizer = created
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                _status.value = VoiceCoachStatus.LISTENING
                created.startListening(intent)
            }.onFailure {
                _status.value = VoiceCoachStatus.ERROR
                _errorMessage.value = "Could not start microphone listener."
            }
        }
    }

    fun stopListening() {
        runOnMain {
            runCatching { recognizer?.stopListening() }
            runCatching { recognizer?.cancel() }
            _rmsLevel.value = 0f
            if (_status.value == VoiceCoachStatus.LISTENING) {
                _status.value = VoiceCoachStatus.IDLE
            }
        }
    }

    fun markThinking() {
        runOnMain {
            _errorMessage.value = null
            _status.value = VoiceCoachStatus.THINKING
        }
    }

    fun clearThinkingOrErrorToIdle(errorNote: String? = null) {
        runOnMain {
            _errorMessage.value = errorNote
            _status.value = if (errorNote.isNullOrBlank()) VoiceCoachStatus.IDLE else VoiceCoachStatus.ERROR
        }
    }

    fun speakText(
        messageId: String?,
        rawMarkdown: String,
        onFinished: () -> Unit = {}
    ) {
        runOnMain {
            speakTextInternal(messageId, rawMarkdown, onFinished)
        }
    }

    private fun speakTextInternal(
        messageId: String?,
        rawMarkdown: String,
        onFinished: () -> Unit
    ) {
        if (isReleased) return
        ensureTtsInitialized()
        val speechText = sanitizeMarkdownForSpeech(rawMarkdown)
        if (speechText.isBlank()) {
            onFinished()
            return
        }
        val chunks = splitIntoSpeechChunks(speechText)
        if (chunks.isEmpty()) {
            onFinished()
            return
        }
        val engine = tts
        if (engine == null || !_isTtsReady.value) {
            deferredSpeechRequest = Triple(messageId, speechText, onFinished)
            _speakingMessageId.value = messageId
            _status.value = VoiceCoachStatus.SPEAKING
            return
        }

        val batchId = "gym_tts_${utteranceSeq.incrementAndGet()}_"
        activeBatchPrefix = batchId
        pendingUtteranceCount = chunks.size
        activeSpeechFinishCallback = onFinished
        _speakingMessageId.value = messageId
        _errorMessage.value = null
        _status.value = VoiceCoachStatus.SPEAKING

        chunks.forEachIndexed { index, chunk ->
            val mode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(chunk, mode, null, "$batchId$index")
        }
    }

    fun stopSpeaking() {
        runOnMain {
            stopSpeakingInternal()
        }
    }

    private fun stopSpeakingInternal() {
        deferredSpeechRequest = null
        activeSpeechFinishCallback = null
        pendingUtteranceCount = 0
        runCatching { tts?.stop() }
        _speakingMessageId.value = null
        if (_status.value == VoiceCoachStatus.SPEAKING) {
            _status.value = VoiceCoachStatus.IDLE
        }
    }

    fun release() {
        runOnMain {
            isReleased = true
            stopSpeakingInternal()
            runCatching {
                recognizer?.cancel()
                recognizer?.destroy()
            }
            recognizer = null
            runCatching { tts?.shutdown() }
            tts = null
        }
    }
}
