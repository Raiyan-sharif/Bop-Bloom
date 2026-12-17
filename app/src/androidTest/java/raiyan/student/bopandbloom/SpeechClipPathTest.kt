package raiyan.student.bopandbloom

import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import raiyan.student.bopandbloom.audio.BabyAudioEngine
import raiyan.student.bopandbloom.engine.AudioEngineNotePlayer
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.engine.SpeechManagerWordSpeaker
import raiyan.student.bopandbloom.engine.SystemGameClock
import raiyan.student.bopandbloom.model.DisplayMode
import raiyan.student.bopandbloom.model.VoiceGender
import raiyan.student.bopandbloom.model.WorldType
import raiyan.student.bopandbloom.speech.BabySpeechManager

/**
 * The whole letter-speech path on a device: game -> speech manager -> recorded clip or phone voice.
 * The real [BabySpeechManager] reads clips from the test APK's assets, which hold short tones as
 * stand-in recordings: ক (letters/bn/female and letters/zz), খ (letters/bn, shared). গ has none.
 */
@RunWith(AndroidJUnit4::class)
class SpeechClipPathTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var audioEngine: BabyAudioEngine
    private lateinit var speech: BabySpeechManager

    // No TTS engine has a voice for this language, so only a recording can make a sound
    private val noVoiceLanguage = listOf("zz")

    @Before
    fun setUp() {
        instrumentation.runOnMainSync {
            audioEngine = BabyAudioEngine(instrumentation.targetContext)
            speech = BabySpeechManager(instrumentation.targetContext, audioEngine, instrumentation.context.assets)
        }
    }

    @After
    fun tearDown() {
        instrumentation.runOnMainSync { speech.shutdown() }
    }

    private fun onMain(block: () -> Boolean): Boolean {
        var result = false
        instrumentation.runOnMainSync { result = block() }
        return result
    }

    private fun waitUntil(timeoutMs: Long = 5000, condition: () -> Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(15)
        }
        return condition()
    }

    private fun clipIsPlayingAndGameSoundsAreLowered() =
        onMain { speech.isClipPlaying && audioEngine.isDuckedBySpeech }

    private fun clipHasEndedAndGameSoundsAreBack() =
        onMain { !speech.isClipPlaying && !audioEngine.isDuckedBySpeech }

    @Test
    fun aRecordedLetterPlaysEvenWhenThePhoneHasNoVoiceForItsLanguage() {
        assertTrue(onMain { speech.speakLetter("ক", "ক", noVoiceLanguage) })

        assertTrue("The recording plays and game sounds lower", waitUntil { clipIsPlayingAndGameSoundsAreLowered() })
        assertTrue("It ends and game sounds return", waitUntil { clipHasEndedAndGameSoundsAreBack() })
    }

    @Test
    fun aLetterWithoutARecordingIsLeftToThePhoneVoice() {
        // Neither a recording nor a voice for this language: nothing can speak
        assertFalse(onMain { speech.speakLetter("গ", "গ", noVoiceLanguage) })
        assertFalse(onMain { speech.isClipPlaying })

        // No recording, but an English voice: the voice speaks and the clip player stays idle
        assumeTrue("Needs an installed English TTS voice", waitUntil(20000) { speech.isReady })
        assertTrue(onMain { speech.speakLetter("B", "Bee", listOf("en-US")) })
        assertFalse(onMain { speech.isClipPlaying })
    }

    @Test
    fun muteSilencesRecordingsToo() {
        speech.isMuted = true

        assertFalse(onMain { speech.speakLetter("ক", "ক", noVoiceLanguage) })
        assertFalse(onMain { speech.isClipPlaying })
    }

    @Test
    fun aSpokenWordCutsOffARecordingStillPlaying() {
        assumeTrue("Needs an installed English TTS voice", waitUntil(20000) { speech.isReady })
        var playingBefore = false
        var playingAfter = true
        instrumentation.runOnMainSync {
            speech.speakLetter("ক", "ক", noVoiceLanguage)
            playingBefore = speech.isClipPlaying
            speech.speak("Great job!", listOf("en-US"))
            playingAfter = speech.isClipPlaying
        }

        assertTrue(playingBefore)
        assertFalse(playingAfter)
    }

    @Test
    fun tappingAChartTilePlaysItsRecordingThroughTheWholeGame() {
        val sim = GameSimulation(
            AudioEngineNotePlayer(audioEngine),
            SpeechManagerWordSpeaker(speech),
            SystemGameClock()
        )
        onMain {
            sim.canvasWidth = 2400f
            sim.canvasHeight = 1080f
            sim.density = 2.625f
            sim.displayMode = DisplayMode.STATIC
            sim.worldType = WorldType.BENGALI_ALPHABET
            sim.update(0.016f)
            // ক is the 12th Bengali letter and has a recording
            sim.onPointerDown(1L, Offset(sim.staticTileCenterX(11), sim.staticTileCenterY(11)))
            true
        }

        assertEquals("ক", sim.activeBannerWord)
        assertTrue("The recording plays and game sounds lower", waitUntil { clipIsPlayingAndGameSoundsAreLowered() })
        assertTrue("It ends and game sounds return", waitUntil { clipHasEndedAndGameSoundsAreBack() })

        // গ, the 14th letter, has no recording: the game hands it to the phone's voice instead
        onMain {
            sim.onPointerDown(2L, Offset(sim.staticTileCenterX(13), sim.staticTileCenterY(13)))
            true
        }
        assertEquals("গ", sim.activeBannerWord)
        assertFalse(onMain { speech.isClipPlaying })
    }

    @Test
    fun poppingABubbleSpeaksTheSharedRecordingInBothVoices() {
        val sim = GameSimulation(
            AudioEngineNotePlayer(audioEngine),
            SpeechManagerWordSpeaker(speech),
            SystemGameClock()
        )
        for ((pointer, gender) in listOf(1L to VoiceGender.FEMALE, 2L to VoiceGender.MALE)) {
            onMain {
                speech.voiceGender = gender
                sim.canvasWidth = 2400f
                sim.canvasHeight = 1080f
                sim.worldType = WorldType.BENGALI_ALPHABET
                // খ is the 13th Bengali letter; its one shared recording serves both voices
                sim.bubbles[0].resetLabel(500f, 300f, 60f, 0f, 13, "খ", Color.Cyan, 0f)
                sim.onPointerDown(pointer, Offset(500f, 300f))
                true
            }
            assertTrue("$gender: the recording plays", waitUntil { clipIsPlayingAndGameSoundsAreLowered() })
            assertTrue("$gender: it ends", waitUntil { clipHasEndedAndGameSoundsAreBack() })
        }
    }
}
