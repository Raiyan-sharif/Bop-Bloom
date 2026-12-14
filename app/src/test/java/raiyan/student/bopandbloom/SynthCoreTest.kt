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
    fun testMaxVoicesPeakLimiterBoundAndNoNanOrInf() {
        val synth = SynthCore(sampleRate = 48000)
        synth.masterVolume = 1.0f

        val chunkFrames = 512
        val mixBuffer = FloatArray(chunkFrames)
        val totalSecondsToTest = 5f
        val totalChunks = ((totalSecondsToTest * 48000) / chunkFrames).toInt()

        for (timbre in SynthTimbre.entries) {
            // Trigger 16 voices simultaneously at full volume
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

        // Trigger note
        synth.offerNote(440f, SynthTimbre.MARIMBA, 0.5f, 0.5f)
        synth.render(chunk, 256)

        // First sample must start smooth near 0 (attack ramp starting at sample 0)
        assertTrue("First sample must be near zero to avoid attack click", abs(chunk[0]) < 0.05f)

        // Verify no sample-to-sample delta exceeds 0.25f (no pop/step discontinuity)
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

        // Render 59 chunks = 5900 samples (before 6000 threshold)
        repeat(59) {
            synth.render(chunk, 100)
        }

        // Beat step should not have advanced before 6000 samples
        assertEquals(initialStep, synth.beatStepCounter.get())

        // Render 1 more chunk of 100 frames (total 6000 samples)
        synth.render(chunk, 100)

        // Beat step counter must have incremented by exactly 1 at exact sample 6000 boundary
        assertEquals((initialStep + 1) % 16, synth.beatStepCounter.get())
    }
}
