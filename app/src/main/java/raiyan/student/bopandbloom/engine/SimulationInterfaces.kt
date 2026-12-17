package raiyan.student.bopandbloom.engine

import raiyan.student.bopandbloom.audio.BabyAudioEngine
import raiyan.student.bopandbloom.audio.SynthTimbre
import raiyan.student.bopandbloom.speech.BabySpeechManager

interface NotePlayer {
    fun playFrequency(freqHz: Float, timbre: SynthTimbre, volume: Float, durationSeconds: Float)
    fun playPentatonicAt(normalizedX: Float, timbre: SynthTimbre, volume: Float, durationSeconds: Float)
    fun getBeatStep(): Int

    /** Fades background music out/in (e.g. when the wind-down screen takes over). */
    fun setBackgroundMusicSuspended(suspended: Boolean) {}
}

interface WordSpeaker {
    fun speak(word: String): Boolean

    /** Speaks [word] with a voice for one of [languageTags] (best first). Defaults to [speak]. */
    fun speak(word: String, languageTags: List<String>): Boolean = speak(word)

    /**
     * Speaks one alphabet letter: a recorded clip for [glyph] when the app has one,
     * otherwise [spoken] by voice. Defaults to the voice.
     */
    fun speakLetter(glyph: String, spoken: String, languageTags: List<String>): Boolean =
        speak(spoken, languageTags)
}

interface GameClock {
    fun getNanos(): Long
}

class AudioEngineNotePlayer(private val engine: BabyAudioEngine) : NotePlayer {
    override fun playFrequency(freqHz: Float, timbre: SynthTimbre, volume: Float, durationSeconds: Float) {
        engine.playFrequency(freqHz, timbre, volume, durationSeconds)
    }

    override fun playPentatonicAt(normalizedX: Float, timbre: SynthTimbre, volume: Float, durationSeconds: Float) {
        engine.playPentatonicAt(normalizedX, timbre, volume, durationSeconds)
    }

    override fun getBeatStep(): Int = engine.currentBeatStep

    override fun setBackgroundMusicSuspended(suspended: Boolean) {
        engine.isMusicSuspended = suspended
    }
}

class SpeechManagerWordSpeaker(private val speechManager: BabySpeechManager) : WordSpeaker {
    override fun speak(word: String): Boolean {
        return speechManager.speak(word)
    }

    override fun speak(word: String, languageTags: List<String>): Boolean {
        return speechManager.speak(word, languageTags)
    }

    override fun speakLetter(glyph: String, spoken: String, languageTags: List<String>): Boolean {
        return speechManager.speakLetter(glyph, spoken, languageTags)
    }
}

class SystemGameClock : GameClock {
    override fun getNanos(): Long = System.nanoTime()
}
