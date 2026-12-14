package raiyan.student.bopandbloom.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import raiyan.student.bopandbloom.audio.BabyAudioEngine
import java.util.Locale

/**
 * Child-paced Text-to-Speech manager with async initialization, audio ducking,
 * and graceful fallback to visual word pills when TTS is unavailable.
 */
class BabySpeechManager(
    context: Context,
    private var audioEngine: BabyAudioEngine? = null
) {
    private var tts: TextToSpeech? = null

    @Volatile
    var isReady = false
        private set

    @Volatile
    var isMuted: Boolean = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale.US)
                if (result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setPitch(1.15f)
                    tts?.setSpeechRate(0.88f)
                    setupUtteranceListener()
                    isReady = true
                } else {
                    isReady = false
                }
            } else {
                isReady = false
            }
        }
    }

    fun attachAudioEngine(engine: BabyAudioEngine) {
        this.audioEngine = engine
    }

    private fun setupUtteranceListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                audioEngine?.isDuckedBySpeech = true
            }

            override fun onDone(utteranceId: String?) {
                audioEngine?.isDuckedBySpeech = false
            }

            @Suppress("DEPRECATION")
            override fun onError(utteranceId: String?) {
                audioEngine?.isDuckedBySpeech = false
            }
        })
    }

    fun speak(word: String): Boolean {
        if (!isReady || isMuted || word.isBlank()) return false
        val utteranceId = "bop_${System.currentTimeMillis()}"
        val res = tts?.speak(word, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        return res == TextToSpeech.SUCCESS
    }

    fun shutdown() {
        if (!isReady && tts == null) return
        isReady = false
        audioEngine?.isDuckedBySpeech = false
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}
