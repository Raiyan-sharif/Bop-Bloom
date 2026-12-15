package raiyan.student.bopandbloom

import raiyan.student.bopandbloom.audio.SynthCore
import raiyan.student.bopandbloom.audio.SynthTimbre
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SynthCoreTest {

    @Test
    fun testVoiceStealingNoDroppedNotesAndNoClickJumps() {
        val synth = SynthCore(sampleRate = 48000)
        synth.masterVolume = 0.8f

        val chunkFrames = 256
        val mixBuffer = FloatArray(chunkFrames)

        // 1. Fill all 16 voices at standard play volume 0.35f
        repeat(16) { i ->
            val freq = SynthCore.PENTATONIC_FREQS[i % SynthCore.PENTATONIC_FREQS.size]
            assertTrue(synth.offerNote(freq, SynthTimbre.MARIMBA, volume = 0.35f, durationSeconds = 1.0f))
        }

        // Render 10 chunks to establish steady state
        repeat(10) { synth.render(mixBuffer, chunkFrames) }
        val startedBeforeSteal = synth.startedNotesCounter.get()
        assertEquals(16, startedBeforeSteal)

        // 2. Offer 4 extra notes (forcing voice stealing on 4 active voices)
        repeat(4) { i ->
            val freq = SynthCore.PENTATONIC_FREQS[i % SynthCore.PENTATONIC_FREQS.size]
            assertTrue(synth.offerNote(freq, SynthTimbre.MARIMBA, volume = 0.35f, durationSeconds = 1.0f))
        }

        // Render through the steal transition and verify single-step jump <= 0.10f
        repeat(50) {
            synth.render(mixBuffer, chunkFrames)
            for (j in 1 until chunkFrames) {
                val stepJump = abs(mixBuffer[j] - mixBuffer[j - 1])
                assertTrue(
                    "Sample-to-sample step jump $stepJump must be <= 0.10 during voice steals",
                    stepJump <= 0.10f
                )
            }
        }

        // All 20 notes must have started (zero dropped notes)
        assertEquals("All 20 notes offered must start without dropping", 20, synth.startedNotesCounter.get())
    }

    @Test
    fun testMaxVoicesPeakLimiterBoundAndNoNanOrInf() {
        val synth = SynthCore(sampleRate = 48000)
        synth.masterVolume = 1.0f

        val chunkFrames = 512
        val mixBuffer = FloatArray(chunkFrames)
        val totalSecondsToTest = 5f
        val totalChunks = ((totalSecondsToTest * 48000) / chunkFrames).toInt()

        for (timbre in SynthTimbre.entries) {
            repeat(16) { i ->
                val freq = SynthCore.PENTATONIC_FREQS[i % SynthCore.PENTATONIC_FREQS.size]
                synth.offerNote(freq, timbre, volume = 0.65f, durationSeconds = 1.5f)
            }

            for (c in 0 until totalChunks) {
                synth.render(mixBuffer, chunkFrames)
                for (frame in 0 until chunkFrames) {
                    val s = mixBuffer[frame]
                    assertFalse("Sample cannot be NaN for timbre $timbre", s.isNaN())
                    assertFalse("Sample cannot be Infinite for timbre $timbre", s.isInfinite())
                    assertTrue(
                        "Sample peak $s must be <= MAX_PEAK_CEILING (${SynthCore.MAX_PEAK_CEILING})",
                        abs(s) <= SynthCore.MAX_PEAK_CEILING + 0.0001f
                    )
                }
            }
        }
    }

    @Test
    fun testClickFreeEnvelopesOnNoteStart() {
        val synth = SynthCore(sampleRate = 48000)
        synth.masterVolume = 0.8f
        val chunk = FloatArray(256)

        synth.offerNote(440f, SynthTimbre.MARIMBA, 0.5f, 0.5f)
        synth.render(chunk, 256)

        assertTrue("First sample must be near zero to avoid attack click", abs(chunk[0]) < 0.05f)

        for (i in 1 until 256) {
            val delta = abs(chunk[i] - chunk[i - 1])
            assertTrue("Sample delta $delta must be small to prevent click transient", delta < 0.25f)
        }
    }

    @Test
    fun testSampleAccurateBeatClockAlignment() {
        val sampleRate = 48000
        val synth = SynthCore(sampleRate = sampleRate)
        synth.bpm = 120f // 120 BPM => 6000 samples per 16th note

        val chunk = FloatArray(100)
        val initialStep = synth.beatStepCounter.get()

        repeat(59) {
            synth.render(chunk, 100)
        }

        assertEquals(initialStep, synth.beatStepCounter.get())

        synth.render(chunk, 100)

        assertEquals((initialStep + 1) % 16, synth.beatStepCounter.get())
    }
}
