package raiyan.student.bopandbloom.speech

import android.content.Context
import android.content.Intent
import android.content.res.AssetManager
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import raiyan.student.bopandbloom.audio.BabyAudioEngine
import raiyan.student.bopandbloom.model.Alphabets
import raiyan.student.bopandbloom.model.VoiceGender
import raiyan.student.bopandbloom.model.WorldType
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

/**
 * Child-paced speech: recorded letter clips when the app bundles them, otherwise Text-to-Speech
 * with async initialization, audio ducking, a parent-selectable female (soft, default) or male
 * native voice (Bengali / Arabic / English), phonetic respellings for Bengali vowels and
 * consonants, and graceful fallbacks.
 */
class BabySpeechManager(
    context: Context,
    @Volatile private var audioEngine: BabyAudioEngine? = null,
    /** Where recorded letter clips are read from; the app's own assets unless a test supplies others. */
    clipAssets: AssetManager = context.applicationContext.assets
) {
    companion object {
        val DEFAULT_LANGUAGE_TAGS = listOf("bn-BD", "bn-IN", "en-US")
        private const val DEFAULT_SPEECH_RATE = 0.85f
        private const val NATIVE_LETTER_SPEECH_RATE = 0.82f
        // If the voice engine never reports the end of an utterance, stop waiting for it
        private const val MAX_UTTERANCE_MS = 8000L
    }

    /**
     * What the phone's speech service calls back into. The service keeps its binder to these for a
     * while after [shutdown], and Android's TextToSpeech keeps them too, so they must not hold the
     * manager (and through it the audio engine): [shutdown] clears [owner] to let go of it.
     */
    private class TtsCallbacks(owner: BabySpeechManager) : UtteranceProgressListener(), TextToSpeech.OnInitListener {
        @Volatile
        private var owner: BabySpeechManager? = owner

        fun release() {
            owner = null
        }

        override fun onInit(status: Int) {
            owner?.onTtsInit(status)
        }

        override fun onStart(utteranceId: String?) {
            owner?.onUtteranceStarted()
        }

        override fun onDone(utteranceId: String?) {
            owner?.onUtteranceEnded(utteranceId)
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun onError(utteranceId: String?) {
            owner?.onUtteranceEnded(utteranceId)
        }

        override fun onStop(utteranceId: String?, interrupted: Boolean) {
            owner?.onUtteranceStopped(utteranceId)
        }
    }

    private val ttsCallbacks = TtsCallbacks(this)
    private var tts: TextToSpeech? = null
    private var appliedLocale: Locale? = null
    private var appliedGender: VoiceGender? = null
    private val clipPlayer = LetterClipPlayer(clipAssets) { playing ->
        audioEngine?.isDuckedBySpeech = playing
    }

    // The utterance the phone's voice is speaking now; cleared from the engine's callback thread
    private val speakingUtterance = AtomicReference<String?>(null)
    @Volatile
    private var speakingSince = 0L
    private var utteranceCounter = 0

    /** True while a recorded letter clip (not the phone's voice) is speaking. Main thread only. */
    val isClipPlaying: Boolean
        get() = clipPlayer.isPlaying

    /**
     * True while the app itself is talking, by voice or by clip. The "say it" game does not
     * listen during this, so the microphone never scores the app's own words. Main thread only.
     */
    val isSpeaking: Boolean
        get() = clipPlayer.isPlaying ||
            (speakingUtterance.get() != null && SystemClock.elapsedRealtime() - speakingSince < MAX_UTTERANCE_MS)

    @Volatile
    var isReady = false
        private set

    @Volatile
    var isMuted: Boolean = false

    /** Parent's choice; applied to the next spoken word. */
    @Volatile
    var voiceGender: VoiceGender = VoiceGender.FEMALE

    init {
        tts = TextToSpeech(context.applicationContext, ttsCallbacks)
    }

    /** The voice engine finished connecting (or failed to). Called on the main thread. */
    private fun onTtsInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            isReady = false
            return
        }
        val defaultTargetTags = listOf("bn-BD", "bn-IN", "en-US")
        val locale = resolveLocale(defaultTargetTags) ?: Locale.US
        val result = tts?.setLanguage(locale)
        if (isUsable(result)) {
            val gender = voiceGender
            appliedLocale = locale
            appliedGender = gender
            tts?.let { applyVoiceAndPitch(it, locale, gender) }
            tts?.setSpeechRate(
                if (locale.language == Locale.ENGLISH.language) DEFAULT_SPEECH_RATE else NATIVE_LETTER_SPEECH_RATE
            )
            tts?.setOnUtteranceProgressListener(ttsCallbacks)
            isReady = true
        } else {
            isReady = false
        }
    }

    fun attachAudioEngine(engine: BabyAudioEngine) {
        this.audioEngine = engine
    }

    private fun isUsable(code: Int?): Boolean =
        code == TextToSpeech.LANG_AVAILABLE ||
            code == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
            code == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE

    // The three below run on the voice engine's callback thread
    private fun onUtteranceStarted() {
        audioEngine?.isDuckedBySpeech = true
    }

    private fun onUtteranceEnded(utteranceId: String?) {
        audioEngine?.isDuckedBySpeech = false
        speakingUtterance.compareAndSet(utteranceId, null)
    }

    private fun onUtteranceStopped(utteranceId: String?) {
        speakingUtterance.compareAndSet(utteranceId, null)
    }

    /** First installed locale from [tags] (best first), or null when no voice data is installed. */
    private fun resolveLocale(tags: List<String>): Locale? {
        val engine = tts ?: return null
        return try {
            tags.map { Locale.forLanguageTag(it) }
                .firstOrNull { isUsable(engine.isLanguageAvailable(it)) }
        } catch (_: Exception) {
            null
        }
    }

    /** True when a voice for one of [tags] is installed (parent UI uses this to offer voice install). */
    fun isLanguageAvailable(tags: List<String>): Boolean = isReady && resolveLocale(tags) != null

    private fun applyLanguage(tags: List<String>): Boolean {
        val locale = resolveLocale(tags) ?: return false
        val gender = voiceGender
        if (appliedLocale == locale && appliedGender == gender) return true
        val engine = tts ?: return false
        if (!isUsable(engine.setLanguage(locale))) return false
        applyVoiceAndPitch(engine, locale, gender)
        engine.setSpeechRate(
            if (locale.language == Locale.ENGLISH.language) DEFAULT_SPEECH_RATE else NATIVE_LETTER_SPEECH_RATE
        )
        appliedLocale = locale
        appliedGender = gender
        return true
    }

    private fun applyVoiceAndPitch(engine: TextToSpeech, locale: Locale, gender: VoiceGender) {
        val voiceName = preferNativeVoice(engine, locale, gender)
        engine.setPitch(VoiceGenderMatcher.pitchFor(gender, voiceName))
    }

    /**
     * Prefers an installed native voice matching [gender] over the engine default.
     * Returns the applied voice name, or null when the engine default voice stays in use.
     */
    private fun preferNativeVoice(engine: TextToSpeech, locale: Locale, gender: VoiceGender): String? {
        return try {
            val best: Voice? = engine.voices
                ?.filter { voice ->
                    voice.locale.language == locale.language &&
                        voice.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
                }
                ?.sortedWith(
                    compareByDescending<Voice> { VoiceGenderMatcher.matchScore(it.name, gender) }
                        .thenByDescending { it.locale == locale }
                        .thenBy { it.isNetworkConnectionRequired }
                        .thenByDescending { it.quality }
                )
                ?.firstOrNull()
            if (best != null && engine.setVoice(best) == TextToSpeech.SUCCESS) best.name else null
        } catch (_: Exception) {
            // Some engines throw from getVoices(); the default voice is used with the gender's pitch.
            null
        }
    }

    fun createInstallVoiceDataIntent(): Intent =
        Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun speak(word: String): Boolean = speak(word, DEFAULT_LANGUAGE_TAGS)

    fun speak(word: String, languageTags: List<String>): Boolean {
        if (!isReady || isMuted || word.isBlank()) return false
        clipPlayer.stop()
        if (!applyLanguage(languageTags)) return false

        val targetLocale = appliedLocale ?: Locale.US
        val speechText = BengaliPronunciationHelper.getSpeechText(word, targetLocale)

        val utteranceId = "bop_${utteranceCounter++}"
        speakingUtterance.set(utteranceId)
        speakingSince = SystemClock.elapsedRealtime()
        val res = tts?.speak(speechText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (res != TextToSpeech.SUCCESS) speakingUtterance.compareAndSet(utteranceId, null)
        return res == TextToSpeech.SUCCESS
    }

    private fun clipLanguage(languageTags: List<String>): String =
        Locale.forLanguageTag(languageTags.firstOrNull() ?: "en").language

    /**
     * Speaks one alphabet letter. A recorded clip for [glyph] is played when the app bundles one
     * (it needs no installed voice); otherwise [spoken] is read by the phone's voice.
     */
    fun speakLetter(glyph: String, spoken: String, languageTags: List<String>): Boolean {
        if (isMuted) return false
        if (clipPlayer.play(clipLanguage(languageTags), glyph, voiceGender)) {
            try {
                tts?.stop()
            } catch (_: Exception) {
            }
            return true
        }
        return speak(spoken, languageTags)
    }

    /** True when every letter of [world]'s alphabet has a recorded clip. */
    fun hasClipsForAllLetters(world: WorldType): Boolean {
        val letters = Alphabets.forWorld(world) ?: return false
        val language = clipLanguage(world.speechLanguageTags)
        return letters.all { clipPlayer.has(language, it.glyph) }
    }

    fun shutdown() {
        // Before anything else: the speech service may keep its callbacks for a while yet
        ttsCallbacks.release()
        clipPlayer.release()
        speakingUtterance.set(null)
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
