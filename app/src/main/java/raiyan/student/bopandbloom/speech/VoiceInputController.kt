package raiyan.student.bopandbloom.speech

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import raiyan.student.bopandbloom.engine.VoiceInputStatus

/**
 * Listens for the child's voice with the phone's speech recognition service and reports what it
 * heard. The service recognizes one utterance at a time, so listening is started again after
 * every result, silence or error. Create and use on the main thread.
 *
 * [onHeard] receives the recognizer's guesses for an utterance, best first. [onStatus] reports
 * whether the microphone is listening and, when it cannot, why. [onLevel] reports loudness, 0 to 1.
 */
class VoiceInputController(
    context: Context,
    private val onHeard: (List<String>) -> Unit,
    private val onStatus: (VoiceInputStatus) -> Unit,
    private val onLevel: (Float) -> Unit = {},
    private val isMicrophoneAllowed: (Context) -> Boolean = { appContext ->
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    },
    // Lets a test feed recorded audio in place of the microphone
    private val configureIntent: (Intent) -> Unit = {}
) {
    companion object {
        private const val RESTART_DELAY_MS = 120L
        private const val BUSY_RETRY_MS = 600L
        private const val FAILURE_RETRY_MS = 3000L
        private const val WATCHDOG_MS = 20_000L
        private const val AVAILABILITY_CHECK_MS = 5000L
        private const val MAX_GUESSES = 5

        // Set by Google's service on the partial result that carries the finished text
        private const val KEY_FINAL_RESULT = "final_result"

        // SpeechRecognizer error codes added in API 31, named here because minSdk is lower
        private const val ERROR_TOO_MANY_REQUESTS = 10
        private const val ERROR_SERVER_DISCONNECTED = 11
        private const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
        private const val ERROR_LANGUAGE_UNAVAILABLE = 13
    }

    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null
    private var session = 0
    private var isListening = false
    private var listeningLanguage = ""
    private var listeningSince = 0L
    private var nextStartAt = 0L
    private var status = VoiceInputStatus.PAUSED
    private var isServiceAvailable = true
    private var serviceCheckedAt = -AVAILABILITY_CHECK_MS

    fun hasPermission(): Boolean = isMicrophoneAllowed(appContext)

    /**
     * Call a few times a second. Starts, keeps or stops listening so that it matches [wanted],
     * in the language of [languageTag] (for example "bn-BD").
     */
    fun update(wanted: Boolean, languageTag: String) {
        val now = SystemClock.elapsedRealtime()
        val blocked = blockingStatus(now)
        if (!wanted || blocked != null) {
            stopListening()
            // A failed connection or missing language stays on screen until listening works again
            val idle = when (status) {
                VoiceInputStatus.NO_NETWORK, VoiceInputStatus.LANGUAGE_UNAVAILABLE -> status
                else -> VoiceInputStatus.PAUSED
            }
            setStatus(blocked ?: idle)
            return
        }
        if (isListening) {
            val isStale = listeningLanguage != languageTag || now - listeningSince > WATCHDOG_MS
            if (!isStale) return
            stopListening()
            nextStartAt = now + RESTART_DELAY_MS
        }
        if (now >= nextStartAt) start(languageTag, now)
    }

    /** Stops listening and frees the speech service. Listening can be started again with [update]. */
    fun release() {
        stopListening()
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
        setStatus(VoiceInputStatus.PAUSED)
    }

    private fun blockingStatus(now: Long): VoiceInputStatus? {
        if (!hasPermission()) return VoiceInputStatus.NO_PERMISSION
        if (now - serviceCheckedAt >= AVAILABILITY_CHECK_MS) {
            serviceCheckedAt = now
            isServiceAvailable = try {
                SpeechRecognizer.isRecognitionAvailable(appContext)
            } catch (_: Exception) {
                false
            }
        }
        return if (isServiceAvailable) null else VoiceInputStatus.UNAVAILABLE
    }

    private fun setStatus(value: VoiceInputStatus) {
        if (status == value) return
        status = value
        onStatus(value)
    }

    private fun start(languageTag: String, now: Long) {
        try {
            val speechRecognizer = recognizer
                ?: SpeechRecognizer.createSpeechRecognizer(appContext).also { recognizer = it }
            val id = ++session
            speechRecognizer.setRecognitionListener(Listener(id))
            speechRecognizer.startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, MAX_GUESSES)
                    .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                    .also(configureIntent)
            )
            isListening = true
            listeningLanguage = languageTag
            listeningSince = now
        } catch (_: Exception) {
            isListening = false
            nextStartAt = now + FAILURE_RETRY_MS
            setStatus(VoiceInputStatus.UNAVAILABLE)
        }
    }

    private fun stopListening() {
        if (!isListening) return
        // Results of a cancelled session are no longer wanted
        session++
        isListening = false
        try {
            recognizer?.cancel()
        } catch (_: Exception) {
        }
        onLevel(0f)
    }

    private fun endSession(retryAfterMs: Long) {
        isListening = false
        nextStartAt = SystemClock.elapsedRealtime() + retryAfterMs
        onLevel(0f)
    }

    private inner class Listener(private val id: Int) : RecognitionListener {
        private val isCurrent: Boolean
            get() = id == session

        override fun onReadyForSpeech(params: Bundle?) {
            if (isCurrent) setStatus(VoiceInputStatus.LISTENING)
        }

        override fun onRmsChanged(rmsdB: Float) {
            // The service reports roughly -2 dB (quiet) to 10 dB (loud)
            if (isCurrent) onLevel(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
        }

        // Google's service can deliver the finished text as a partial result marked final and
        // then an empty final result, so the last partial text is kept as a fallback.
        private var pending: List<String> = emptyList()
        private var isDelivered = false

        private fun deliver(guesses: List<String>) {
            if (isDelivered || guesses.isEmpty()) return
            isDelivered = true
            onHeard(guesses)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (!isCurrent) return
            val guesses = guessesIn(partialResults)
            if (guesses.isEmpty()) return
            if (partialResults?.getBoolean(KEY_FINAL_RESULT, false) == true) deliver(guesses) else pending = guesses
        }

        override fun onResults(results: Bundle?) {
            if (!isCurrent) return
            endSession(RESTART_DELAY_MS)
            deliver(guessesIn(results).ifEmpty { pending })
        }

        // The codes added in API 31 are named in this file, so lint does not know them
        @SuppressLint("SwitchIntDef")
        override fun onError(error: Int) {
            if (!isCurrent) return
            when (error) {
                // Silence, or speech the service could not make out: simply listen again
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    endSession(RESTART_DELAY_MS)
                    deliver(pending)
                }

                SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT, ERROR_TOO_MANY_REQUESTS -> {
                    try {
                        recognizer?.cancel()
                    } catch (_: Exception) {
                    }
                    endSession(BUSY_RETRY_MS)
                }

                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                SpeechRecognizer.ERROR_SERVER, ERROR_SERVER_DISCONNECTED -> {
                    setStatus(VoiceInputStatus.NO_NETWORK)
                    endSession(FAILURE_RETRY_MS)
                }

                ERROR_LANGUAGE_NOT_SUPPORTED, ERROR_LANGUAGE_UNAVAILABLE -> {
                    setStatus(VoiceInputStatus.LANGUAGE_UNAVAILABLE)
                    endSession(FAILURE_RETRY_MS)
                }

                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    setStatus(VoiceInputStatus.NO_PERMISSION)
                    endSession(FAILURE_RETRY_MS)
                }

                else -> endSession(BUSY_RETRY_MS)
            }
        }

        override fun onBeginningOfSpeech() {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        private fun guessesIn(bundle: Bundle?): List<String> =
            bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }
    }
}
