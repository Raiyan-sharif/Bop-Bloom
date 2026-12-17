package raiyan.student.bopandbloom

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import raiyan.student.bopandbloom.model.VoiceGender
import raiyan.student.bopandbloom.speech.LetterClipPlayer
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Plays real clips on a device. The test APK's assets hold two short tones:
 * letters/bn/female/u0995.wav (ক, a female recording) and letters/bn/u0996.wav (খ, a shared one).
 */
@RunWith(AndroidJUnit4::class)
class LetterClipPlayerTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val events = CopyOnWriteArrayList<Boolean>()
    private lateinit var player: LetterClipPlayer

    @Before
    fun setUp() {
        instrumentation.runOnMainSync {
            player = LetterClipPlayer(instrumentation.context.assets) { events.add(it) }
        }
    }

    @After
    fun tearDown() {
        instrumentation.runOnMainSync { player.release() }
    }

    private fun awaitEvents(count: Int) {
        val deadline = SystemClock.uptimeMillis() + 5000
        while (events.size < count && SystemClock.uptimeMillis() < deadline) Thread.sleep(20)
    }

    @Test
    fun recordedClipPlaysAndReportsStartThenFinish() {
        var started = false
        instrumentation.runOnMainSync { started = player.play("bn", "ক", VoiceGender.FEMALE) }

        assertTrue(started)
        awaitEvents(2)
        assertEquals(listOf(true, false), events.toList())
    }

    @Test
    fun sharedClipPlaysPitchShiftedForTheMaleVoice() {
        var started = false
        instrumentation.runOnMainSync { started = player.play("bn", "খ", VoiceGender.MALE) }

        assertTrue(started)
        awaitEvents(2)
        assertEquals(listOf(true, false), events.toList())
    }

    @Test
    fun letterWithoutAClipIsLeftToThePhoneVoice() {
        var missingLetter = true
        var otherLanguage = true
        instrumentation.runOnMainSync {
            missingLetter = player.play("bn", "গ", VoiceGender.FEMALE)
            otherLanguage = player.play("ar", "ক", VoiceGender.FEMALE)
        }

        assertFalse(missingLetter)
        assertFalse(otherLanguage)
        assertTrue(events.isEmpty())
    }

    @Test
    fun aNewLetterCutsOffTheOneBeforeIt() {
        instrumentation.runOnMainSync {
            player.play("bn", "ক", VoiceGender.FEMALE)
            player.play("bn", "খ", VoiceGender.FEMALE)
        }

        awaitEvents(2)
        Thread.sleep(600)
        assertEquals("Only the second clip starts and finishes", listOf(true, false), events.toList())
    }

    @Test
    fun stopCancelsAClipAndReportsFinish() {
        instrumentation.runOnMainSync {
            player.play("bn", "ক", VoiceGender.FEMALE)
            player.stop()
            player.stop()
        }

        Thread.sleep(600)
        assertEquals(listOf(false), events.toList())
    }

    @Test
    fun hasReportsWhichLettersHaveAClip() {
        instrumentation.runOnMainSync {
            assertTrue(player.has("bn", "ক"))
            assertTrue(player.has("bn", "খ"))
            assertFalse(player.has("bn", "গ"))
            assertFalse(player.has("ar", "ب"))
        }
    }
}
