package raiyan.student.bopandbloom.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * Calm, instrument-free "nasheed-style" ambience generated entirely in code (no recordings,
 * no lyrics, no Quran recitation used as background audio):
 *
 *  - a sung "hum" drone (voice only) on C and G with a slow, breathing swell,
 *  - a very slow wordless vocal phrase (hum) that stays inside the game's own C-pentatonic scale,
 *    so it never clashes with the notes a child taps,
 *  - a soft duff (frame drum) pattern at 60 BPM.
 *
 * It is compatible with Halal Audio Mode because it uses only voice and duff percussion.
 *
 * Real-time invariants (same as [SynthCore]): no allocation, no locks, deterministic, NaN-safe.
 * All state is touched from the audio thread only.
 */
class IslamicAmbientLayer(private val sampleRate: Int) {

    companion object {
        const val TEMPO_BPM = 60f

        /** One duff step is an eighth note at [TEMPO_BPM]. */
        const val STEP_SECONDS = 0.5f
        const val STEPS_PER_BAR = 8
        const val MELODY_NOTE_SECONDS = 4f

        private const val TABLE_SIZE = 2048
        private const val TABLE_MASK = TABLE_SIZE - 1
        private const val TWO_PI = (2.0 * PI).toFloat()
        private const val GAIN_SMOOTH_SECONDS = 0.35f
        private const val SILENCE_LEVEL = 1e-4f

        private const val NONE = 0
        private const val DUM = 1
        private const val TAK = 2

        // Dum . . tak Dum . tak .  (a gentle maqsum-inspired frame-drum pattern)
        private val PATTERN = intArrayOf(DUM, NONE, NONE, TAK, DUM, NONE, TAK, NONE)
        private val PATTERN_VELOCITY = floatArrayOf(1.0f, 0f, 0f, 0.45f, 0.7f, 0f, 0.4f, 0f)

        // C pentatonic hum phrase: G A G E D E D C (matches SynthCore.PENTATONIC_FREQS)
        private val MELODY_HZ = floatArrayOf(392.00f, 440.00f, 392.00f, 329.63f, 293.66f, 329.63f, 293.66f, 261.63f)

        private const val DRONE_C3 = 130.81f
        private const val DRONE_G3 = 196.00f
        private const val DRONE_C4 = 261.63f
        private const val DETUNE = 0.0023f // about 4 cents either way: choir-like shimmer

        private const val DUFF_SLOTS = 3
    }

    // Single-cycle "hum" wavetable: warm fundamental with softly decaying harmonics.
    private val humTable = FloatArray(TABLE_SIZE).also { table ->
        val harmonics = floatArrayOf(1.0f, 0.45f, 0.25f, 0.12f, 0.06f, 0.03f)
        var peak = 0f
        for (i in 0 until TABLE_SIZE) {
            var s = 0f
            for (h in harmonics.indices) {
                s += harmonics[h] * sin(TWO_PI * (h + 1) * i / TABLE_SIZE)
            }
            table[i] = s
            if (abs(s) > peak) peak = abs(s)
        }
        for (i in 0 until TABLE_SIZE) table[i] /= peak
    }

    private val smoothCoef = 1f - exp(-1f / (sampleRate * GAIN_SMOOTH_SECONDS))
    private val glideCoef = 1f - exp(-1f / (sampleRate * 0.35f))
    private val samplesPerStep = (STEP_SECONDS * sampleRate).toInt()
    private val samplesPerMelodyNote = (MELODY_NOTE_SECONDS * sampleRate).toInt()

    var level = 0f
        private set

    val isIdle: Boolean get() = idle

    private var idle = true

    // Drone oscillator phases (cycles, 0..1) and breathing LFO phases
    private var phC3a = 0f
    private var phC3b = 0.31f
    private var phG3 = 0.57f
    private var phC4 = 0.12f
    private var breathPhase = 0f
    private var breathPhase2 = 0.37f

    // Melody hum
    private var melodyIndex = 0
    private var melodySample = 0
    private var melodyHz = MELODY_HZ[0]
    private var melodyPhase = 0f
    private var vibratoPhase = 0f

    // Duff
    private var stepIndex = 0
    private var stepSample = 0
    private val duffActive = BooleanArray(DUFF_SLOTS)
    private val duffType = IntArray(DUFF_SLOTS)
    private val duffAge = IntArray(DUFF_SLOTS)
    private val duffVelocity = FloatArray(DUFF_SLOTS)
    private val duffPhase = FloatArray(DUFF_SLOTS)
    private var nextDuffSlot = 0
    private var rng = 0x2545F491
    private var noiseLow = 0f
    private var lastNoise = 0f

    /**
     * Returns the next mono sample. [targetGain] is the already-combined output gain
     * (master * focus * route * music volume * speech ducking); the layer glides to it so toggling,
     * speech ducking and mute never click. Returns exactly 0 when silent.
     */
    fun nextSample(targetGain: Float): Float {
        val target = if (targetGain.isNaN() || targetGain < 0f) 0f else targetGain
        level += (target - level) * smoothCoef

        if (target <= 0f && level < SILENCE_LEVEL) {
            level = 0f
            idle = true
            return 0f
        }
        if (idle) {
            restart()
            idle = false
        }

        val dt = 1f / sampleRate
        val breath = 0.80f + 0.20f * sin(TWO_PI * breathPhase)
        val breath2 = 0.80f + 0.20f * sin(TWO_PI * breathPhase2)
        breathPhase = advance(breathPhase, 0.125f * dt)
        breathPhase2 = advance(breathPhase2, 0.09f * dt)

        val drone =
            0.14f * breath * readTable(phC3a) +
                0.14f * breath * readTable(phC3b) +
                0.12f * breath2 * readTable(phG3) +
                0.06f * breath2 * readTable(phC4)
        phC3a = advance(phC3a, DRONE_C3 * (1f + DETUNE) * dt)
        phC3b = advance(phC3b, DRONE_C3 * (1f - DETUNE) * dt)
        phG3 = advance(phG3, DRONE_G3 * dt)
        phC4 = advance(phC4, DRONE_C4 * dt)

        val melody = nextMelodySample(dt)
        val duff = nextDuffSample()

        val mixed = drone + melody + duff
        return if (mixed.isNaN() || mixed.isInfinite()) 0f else mixed * level
    }

    private fun restart() {
        melodyIndex = 0
        melodySample = 0
        melodyHz = MELODY_HZ[0]
        stepIndex = 0
        stepSample = 0 // first duff hit lands half a second after the fade-in starts
        for (i in 0 until DUFF_SLOTS) duffActive[i] = false
    }

    private fun nextMelodySample(dt: Float): Float {
        melodySample++
        if (melodySample >= samplesPerMelodyNote) {
            melodySample = 0
            melodyIndex = (melodyIndex + 1) % MELODY_HZ.size
        }
        melodyHz += (MELODY_HZ[melodyIndex] - melodyHz) * glideCoef
        val progress = melodySample.toFloat() / samplesPerMelodyNote
        val swell = sin(PI.toFloat() * progress)
        val breath = 0.30f + 0.70f * swell * swell
        val vibratoDepth = 0.0035f * swell
        val vibrato = 1f + vibratoDepth * sin(TWO_PI * vibratoPhase)
        vibratoPhase = advance(vibratoPhase, 5.2f * dt)
        val sample = readTable(melodyPhase) * breath * 0.12f
        melodyPhase = advance(melodyPhase, melodyHz * vibrato * dt)
        return sample
    }

    private fun nextDuffSample(): Float {
        if (stepSample >= samplesPerStep) {
            stepSample = 0
            val type = PATTERN[stepIndex]
            if (type != NONE) triggerDuff(type, PATTERN_VELOCITY[stepIndex])
            stepIndex = (stepIndex + 1) % STEPS_PER_BAR
        }
        stepSample++

        var sum = 0f
        for (i in 0 until DUFF_SLOTS) {
            if (!duffActive[i]) continue
            val t = duffAge[i].toFloat() / sampleRate
            val attack = if (t < 0.002f) t / 0.002f else 1f
            val noise = nextNoise()
            val voice: Float
            if (duffType[i] == DUM) {
                if (t > 0.6f) {
                    duffActive[i] = false
                    continue
                }
                val freq = 88f * (1f + 1.1f * exp(-22f * t))
                duffPhase[i] = advance(duffPhase[i], freq / sampleRate)
                noiseLow += (noise - noiseLow) * 0.12f
                voice = sin(TWO_PI * duffPhase[i]) * exp(-9f * t) * 0.55f + noiseLow * exp(-45f * t) * 0.35f
            } else {
                if (t > 0.2f) {
                    duffActive[i] = false
                    continue
                }
                duffPhase[i] = advance(duffPhase[i], 310f / sampleRate)
                val air = noise - lastNoise
                voice = sin(TWO_PI * duffPhase[i]) * exp(-30f * t) * 0.20f + air * exp(-60f * t) * 0.12f
            }
            lastNoise = noise
            sum += voice * attack * duffVelocity[i]
            duffAge[i]++
        }
        return sum
    }

    private fun triggerDuff(type: Int, velocity: Float) {
        val slot = nextDuffSlot
        nextDuffSlot = (nextDuffSlot + 1) % DUFF_SLOTS
        duffActive[slot] = true
        duffType[slot] = type
        duffAge[slot] = 0
        duffVelocity[slot] = velocity
        duffPhase[slot] = 0f
    }

    private fun nextNoise(): Float {
        var x = rng
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rng = x
        return x / 2147483648f
    }

    private fun readTable(phase: Float): Float {
        val pos = phase * TABLE_SIZE
        val i = pos.toInt() and TABLE_MASK
        val frac = pos - pos.toInt()
        return humTable[i] * (1f - frac) + humTable[(i + 1) and TABLE_MASK] * frac
    }

    private fun advance(phase: Float, increment: Float): Float {
        val p = phase + increment
        return if (p >= 1f) p - 1f else p
    }
}
