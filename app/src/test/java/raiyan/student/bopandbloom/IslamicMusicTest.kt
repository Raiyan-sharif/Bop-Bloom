package raiyan.student.bopandbloom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import raiyan.student.bopandbloom.audio.IslamicAmbientLayer
import raiyan.student.bopandbloom.audio.SynthCore
import raiyan.student.bopandbloom.audio.SynthTimbre
import kotlin.math.abs
import kotlin.math.sqrt

class IslamicMusicTest {

    private val sampleRate = 48000

    private fun render(core: SynthCore, seconds: Float): FloatArray {
        val total = (seconds * sampleRate).toInt()
        val out = FloatArray(total)
        val chunk = FloatArray(512)
        var written = 0
        while (written < total) {
            val n = minOf(512, total - written)
            core.render(chunk, n)
            System.arraycopy(chunk, 0, out, written, n)
            written += n
        }
        return out
    }

    private fun rms(buf: FloatArray, from: Int = 0, to: Int = buf.size): Float {
        var sum = 0.0
        for (i in from until to) sum += buf[i] * buf[i]
        return sqrt(sum / (to - from)).toFloat()
    }

    private fun newCore(): SynthCore = SynthCore(sampleRate).apply { masterVolume = 0.8f }

    @Test
    fun testMusicIsOffByDefaultAndPerfectlySilent() {
        val out = render(newCore(), 2f)
        assertTrue("No music and no notes must render exact silence", out.all { it == 0f })
    }

    @Test
    fun testEnabledMusicIsAudibleBoundedAndFinite() {
        val core = newCore().apply {
            isIslamicMusicEnabled = true
            musicVolume = 1.0f
        }
        val out = render(core, 12f) // spans several duff hits and melody notes

        assertTrue("Music must be audible", rms(out, 5 * sampleRate, out.size) > 0.01f)
        for (s in out) {
            assertFalse(s.isNaN() || s.isInfinite())
            assertTrue("Peak $s above ceiling", abs(s) <= SynthCore.MAX_PEAK_CEILING + 0.0001f)
        }
    }

    @Test
    fun testFadeInIsClickFree() {
        val core = newCore().apply { isIslamicMusicEnabled = true }
        val out = render(core, 3f)

        assertTrue("First sample must start from silence", abs(out[0]) < 0.001f)
        var maxStep = 0f
        for (i in 1 until out.size) maxStep = maxOf(maxStep, abs(out[i] - out[i - 1]))
        assertTrue("Sample step $maxStep must stay click-free (<= 0.05)", maxStep <= 0.05f)
    }

    @Test
    fun testTogglingOffFadesToExactSilenceWithoutClick() {
        val core = newCore().apply { isIslamicMusicEnabled = true }
        render(core, 3f)

        core.isIslamicMusicEnabled = false
        val out = render(core, 5f)
        var maxStep = 0f
        for (i in 1 until out.size) maxStep = maxOf(maxStep, abs(out[i] - out[i - 1]))
        assertTrue("Fade-out step $maxStep must be click-free", maxStep <= 0.05f)
        assertTrue("Music must end in exact silence", out.takeLast(sampleRate).all { it == 0f })
    }

    @Test
    fun testMuteSuspendAndVolumeControlTheMusic() {
        val core = newCore().apply { isIslamicMusicEnabled = true }
        val normal = rms(render(core, 6f), 3 * sampleRate, 6 * sampleRate)

        core.musicVolume = 0.2f
        val quiet = rms(render(core, 6f), 3 * sampleRate, 6 * sampleRate)
        assertTrue("Lower music volume must be quieter ($quiet vs $normal)", quiet < normal * 0.6f)

        core.isMusicSuspended = true
        assertTrue(render(core, 5f).takeLast(sampleRate).all { it == 0f })
        core.isMusicSuspended = false

        core.isMuted = true
        assertTrue("Mute silences music", render(core, 5f).takeLast(sampleRate).all { it == 0f })
    }

    @Test
    fun testMusicDucksHardWhileAWordIsSpoken() {
        val core = newCore().apply { isIslamicMusicEnabled = true }
        val normal = rms(render(core, 6f), 3 * sampleRate, 6 * sampleRate)

        core.speechGain = 0.35f
        val ducked = rms(render(core, 6f), 3 * sampleRate, 6 * sampleRate)
        assertTrue("Music must duck below 25% while speaking ($ducked vs $normal)", ducked < normal * 0.25f)
    }

    @Test
    fun testGameNotesStillPlayOverMusicWithinPeakCeiling() {
        val core = newCore().apply {
            isIslamicMusicEnabled = true
            musicVolume = 1f
        }
        render(core, 2f)
        repeat(16) { i ->
            core.offerNote(SynthCore.PENTATONIC_FREQS[i % 10], SynthTimbre.MARIMBA, 0.65f, 1.5f)
        }
        val out = render(core, 3f)
        assertTrue(rms(out) > 0.05f)
        assertTrue(out.all { abs(it) <= SynthCore.MAX_PEAK_CEILING + 0.0001f && !it.isNaN() })
    }

    @Test
    fun testLayerIsDeterministicAndRestartsCleanlyAfterSilence() {
        fun capture(): FloatArray {
            val layer = IslamicAmbientLayer(sampleRate)
            return FloatArray(sampleRate * 2) { layer.nextSample(0.5f) }
        }
        assertTrue(capture().contentEquals(capture()))

        val layer = IslamicAmbientLayer(sampleRate)
        repeat(sampleRate) { layer.nextSample(0.5f) }
        repeat(sampleRate * 6) { layer.nextSample(0f) }
        assertTrue(layer.isIdle)
        assertEquals(0f, layer.nextSample(0f), 0f)
        assertTrue(abs(layer.nextSample(0.5f)) < 0.001f)
    }

    @Test
    fun testTempoIsCalmSixtyBeatsPerMinute() {
        assertEquals(60f, IslamicAmbientLayer.TEMPO_BPM, 0f)
        assertEquals(0.5f, IslamicAmbientLayer.STEP_SECONDS, 0f)
        assertEquals(4f, IslamicAmbientLayer.STEPS_PER_BAR * IslamicAmbientLayer.STEP_SECONDS, 0f)
    }
}
