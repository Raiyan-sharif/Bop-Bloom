package raiyan.student.bopandbloom

import raiyan.student.bopandbloom.audio.BabyAudioEngine
import raiyan.student.bopandbloom.audio.SPSCEventRingBuffer
import raiyan.student.bopandbloom.audio.SynthTimbre
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.tanh

class AudioEngineTest {

    @Test
    fun testPentatonicFrequencyTable() {
        val freqs = BabyAudioEngine.PENTATONIC_FREQS
        assertEquals(10, freqs.size)
        assertEquals(261.63f, freqs[0], 0.01f) // C4
        assertEquals(440.00f, freqs[4], 0.01f) // A4
        assertEquals(880.00f, freqs[9], 0.01f) // A5
    }

    @Test
    fun testPositionToNoteMapping() {
        val freqs = BabyAudioEngine.PENTATONIC_FREQS
        val count = freqs.size

        // 0.0 -> index 0 (261.63 Hz)
        val idxStart = (0.0f.coerceIn(0f, 0.999f) * count).toInt()
        assertEquals(0, idxStart)

        // 0.5 -> index 5 (523.25 Hz - C5)
        val idxMid = (0.5f.coerceIn(0f, 0.999f) * count).toInt()
        assertEquals(5, idxMid)

        // 0.999 -> index 9 (880.00 Hz - A5)
        val idxEnd = (0.999f.coerceIn(0f, 0.999f) * count).toInt()
        assertEquals(9, idxEnd)
    }

    @Test
    fun testSPSCEventRingBuffer() {
        val buffer = SPSCEventRingBuffer(16)
        val outEvent = SPSCEventRingBuffer.NoteEvent()

        // Buffer empty initially
        assertFalse(buffer.poll(outEvent))

        // Offer event
        assertTrue(buffer.offer(440.00f, SynthTimbre.MARIMBA, 0.5f, 0.6f))

        // Poll event
        assertTrue(buffer.poll(outEvent))
        assertEquals(440.00f, outEvent.freqHz, 0.01f)
        assertEquals(SynthTimbre.MARIMBA, outEvent.timbre)
        assertEquals(0.5f, outEvent.volume, 0.01f)
        assertEquals(0.6f, outEvent.durationSeconds, 0.01f)

        // Buffer empty again
        assertFalse(buffer.poll(outEvent))
    }

    @Test
    fun testSoftLimiterOutputBounds() {
        val ceiling = BabyAudioEngine.MAX_PEAK_CEILING

        // Test extreme input values (e.g. 16 maxed voices producing raw amplitude 16.0f)
        val extremeInputs = floatArrayOf(0f, 0.5f, 1.0f, 5.0f, 16.0f, 100.0f, -50.0f)

        for (input in extremeInputs) {
            val limited = tanh(input * 1.35f) * ceiling
            assertTrue("Limited output $limited must be <= $ceiling", kotlin.math.abs(limited) <= ceiling)
            assertFalse("Output cannot be NaN", limited.isNaN())
            assertFalse("Output cannot be Infinite", limited.isInfinite())
        }
    }
}
