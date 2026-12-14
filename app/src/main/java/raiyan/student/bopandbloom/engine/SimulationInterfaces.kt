package raiyan.student.bopandbloom.engine

import raiyan.student.bopandbloom.audio.BabyAudioEngine
import raiyan.student.bopandbloom.audio.SynthTimbre
import raiyan.student.bopandbloom.speech.BabySpeechManager

interface NotePlayer {
    fun playFrequency(freqHz: Float, timbre: SynthTimbre, volume: Float, durationSeconds: Float)
    fun playPentatonicAt(normalizedX: Float, timbre: SynthTimbre, volume: Float, durationSeconds: Float)
    fun getBeatStep(): Int
}

interface WordSpeaker {
    fun speak(word: String): Boolean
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
}

class SpeechManagerWordSpeaker(private val speechManager: BabySpeechManager) : WordSpeaker {
    override fun speak(word: String): Boolean {
        return speechManager.speak(word)
    }
}

class SystemGameClock : GameClock {
    override fun getNanos(): Long = System.nanoTime()
}
