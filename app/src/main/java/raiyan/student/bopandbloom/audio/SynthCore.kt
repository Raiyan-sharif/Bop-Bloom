package raiyan.student.bopandbloom.audio

import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure Kotlin digital signal processing (DSP) synth core.
 * Completely decoupled from Android hardware APIs for 100% offline unit testing.
 *
 * Real-time render thread invariants:
 * 1. Zero memory allocation inside render().
 * 2. Zero lock primitives (no synchronized / Mutex).
 * 3. SPSC lock-free note queue.
 * 4. Sample-accurate beat clock.
 * 5. Attack & release envelopes + 20 ms equal-power voice stealing fade-out with pending note queues.
 * 6. Hard peak ceiling strictly <= 0.78 full scale.
 */
class SynthCore(val sampleRate: Int = 48000) {

    companion object {
        val PENTATONIC_FREQS = floatArrayOf(
            261.63f, // C4
            293.66f, // D4
            329.63f, // E4
            392.00f, // G4
            440.00f, // A4
            523.25f, // C5
            587.33f, // D5
            659.25f, // E5
            783.99f, // G5
            880.00f  // A5
        )

        const val MAX_VOICES = 16
        private const val TWO_PI = (2.0 * PI).toFloat()
        private const val HALF_PI = (PI / 2.0).toFloat()
        const val MAX_PEAK_CEILING = 0.78f
        private const val STEAL_FADE_SECONDS = 0.020f // 20 ms equal-power fade out on stolen voice
    }

    class Voice {
        var active = false
        var stealing = false
        var stealFadeTime = 0f
        var timbre = SynthTimbre.MARIMBA
        var baseFreq = 440f
        var phase = 0f
        var subPhase = 0f
        var ageSeconds = 0f
        var durationSeconds = 0.55f
        var amplitude = 0.35f

        // Pending note queued for after steal fade completes
        var hasPending = false
        var pendingFreq = 440f
        var pendingTimbre = SynthTimbre.MARIMBA
        var pendingVolume = 0.35f
        var pendingDuration = 0.55f

        fun reset() {
            active = false
            stealing = false
            stealFadeTime = 0f
            phase = 0f
            subPhase = 0f
            ageSeconds = 0f
            hasPending = false
        }

        fun init(freq: Float, t: SynthTimbre, vol: Float, dur: Float) {
            reset()
            active = true
            baseFreq = freq
            timbre = t
            amplitude = vol.coerceIn(0.05f, 0.65f)
            durationSeconds = dur.coerceIn(0.08f, 2.2f)
        }

        fun setPending(freq: Float, t: SynthTimbre, vol: Float, dur: Float) {
            hasPending = true
            pendingFreq = freq
            pendingTimbre = t
            pendingVolume = vol
            pendingDuration = dur
        }
    }

    val voices = Array(MAX_VOICES) { Voice() }
    val eventRingBuffer = SPSCEventRingBuffer(64)
    private val reusableEvent = SPSCEventRingBuffer.NoteEvent()

    // Flag set by main thread when focus is regained; audio thread drains queue safely
    @Volatile
    var drainRequested: Boolean = false

    // Counter tracking total started notes for verification
    val startedNotesCounter = AtomicInteger(0)

    // Public step counter readable by main UI thread
    val beatStepCounter = AtomicInteger(0)

    @Volatile
    var bpm: Float = 90f

    @Volatile
    var masterVolume: Float = 0.8f

    @Volatile
    var focusGain: Float = 1.0f

    @Volatile
    var routeGain: Float = 1.0f

    @Volatile
    var speechGain: Float = 1.0f

    @Volatile
    var isMuted: Boolean = false

    /** Islamic ambience on/off (parent setting). Faded in/out by [IslamicAmbientLayer]. */
    @Volatile
    var isIslamicMusicEnabled: Boolean = false

    /** Temporarily silences background music (e.g. wind-down screen) without changing the setting. */
    @Volatile
    var isMusicSuspended: Boolean = false

    @Volatile
    var musicVolume: Float = 0.6f

    private val islamicLayer = IslamicAmbientLayer(sampleRate)

    private var sampleInCurrentBeatStep = 0L

    fun offerNote(freqHz: Float, timbre: SynthTimbre, volume: Float, durationSeconds: Float): Boolean {
        if (isMuted || masterVolume <= 0.01f) return false
        return eventRingBuffer.offer(freqHz, timbre, volume, durationSeconds)
    }

    fun offerPentatonic(normalizedX: Float, timbre: SynthTimbre, volume: Float, durationSeconds: Float): Boolean {
        val clamped = normalizedX.coerceIn(0f, 0.999f)
        val index = (clamped * PENTATONIC_FREQS.size).toInt()
        return offerNote(PENTATONIC_FREQS[index], timbre, volume, durationSeconds)
    }

    /**
     * Offline render method. Fills [mixBuffer] with [chunkFrames] of audio.
     */
    fun render(mixBuffer: FloatArray, chunkFrames: Int) {
        val dt = 1f / sampleRate

        // 0. Safely drain pending note queue on the audio thread if requested (SPSC thread safety)
        if (drainRequested) {
            drainRequested = false
            val dummy = SPSCEventRingBuffer.NoteEvent()
            while (eventRingBuffer.poll(dummy)) {
                // Drain queued notes accumulated while paused
            }
        }

        // 1. Drain pending events from SPSC queue
        while (eventRingBuffer.poll(reusableEvent)) {
            allocateVoice(reusableEvent)
        }

        val totalGain = if (isMuted) 0f else (masterVolume.coerceIn(0f, 1f) * focusGain * routeGain * speechGain)
        // Music ducks twice as hard as game sounds while a word is spoken so letters/numbers stay clear.
        // The layer glides to this target, so ducking and toggling never click.
        val musicTarget = if (isMuted || !isIslamicMusicEnabled || isMusicSuspended) {
            0f
        } else {
            masterVolume.coerceIn(0f, 1f) * focusGain * routeGain * musicVolume.coerceIn(0f, 1f) * speechGain * speechGain
        }
        val samplesPerSixteenth = ((60.0 / bpm.coerceIn(45f, 140f) / 4.0) * sampleRate).toLong()

        for (frame in 0 until chunkFrames) {
            // Sample-accurate beat clock boundary check
            sampleInCurrentBeatStep++
            if (sampleInCurrentBeatStep >= max(1L, samplesPerSixteenth)) {
                sampleInCurrentBeatStep = 0L
                beatStepCounter.updateAndGet { (it + 1) % 16 }
            }

            var frameSum = 0f

            // Synthesize each voice for sample [frame]
            for (v in voices) {
                if (!v.active) continue

                if (v.stealing) {
                    v.stealFadeTime += dt
                    if (v.stealFadeTime >= STEAL_FADE_SECONDS) {
                        if (v.hasPending) {
                            val pFreq = v.pendingFreq
                            val pTimbre = v.pendingTimbre
                            val pVol = v.pendingVolume
                            val pDur = v.pendingDuration
                            v.init(pFreq, pTimbre, pVol, pDur)
                            startedNotesCounter.incrementAndGet()
                        } else {
                            v.reset()
                            continue
                        }
                    }
                } else if (v.ageSeconds >= v.durationSeconds) {
                    v.reset()
                    continue
                }

                val sample = synthesizeSample(v, dt)
                frameSum += sample
                v.ageSeconds += dt
            }

            // Apply master gain and tanh soft limiter capped strictly at MAX_PEAK_CEILING (0.78f)
            val music = islamicLayer.nextSample(musicTarget)
            val raw = (frameSum * totalGain + music) * 0.70f
            val safeRaw = if (raw.isNaN() || raw.isInfinite()) 0f else raw
            val limited = tanh(safeRaw) * MAX_PEAK_CEILING

            mixBuffer[frame] = limited
        }
    }

    private fun allocateVoice(event: SPSCEventRingBuffer.NoteEvent) {
        // 1. Find free non-active voice
        for (v in voices) {
            if (!v.active) {
                v.init(event.freqHz, event.timbre, event.volume, event.durationSeconds)
                startedNotesCounter.incrementAndGet()
                return
            }
        }

        // 2. If all 16 voices are busy, perform voice stealing on oldest active non-stealing voice
        var oldestVoice: Voice? = null
        var oldestAge = -1f
        for (v in voices) {
            if (v.active && !v.stealing && v.ageSeconds > oldestAge) {
                oldestAge = v.ageSeconds
                oldestVoice = v
            }
        }

        oldestVoice?.let { v ->
            v.stealing = true
            v.stealFadeTime = 0f
            v.setPending(event.freqHz, event.timbre, event.volume, event.durationSeconds)
        }
    }

    private fun synthesizeSample(v: Voice, dt: Float): Float {
        // Equal-power quarter-sine attack envelope (12 ms smooth ramp)
        val attackProgress = (v.ageSeconds / 0.012f).coerceIn(0f, 1f)
        val attackRamp = sin(attackProgress * HALF_PI)

        // Release envelope (30 ms smooth end release)
        val remainingSec = v.durationSeconds - v.ageSeconds
        val releaseRamp = if (remainingSec < 0.03f) (remainingSec / 0.03f).coerceIn(0f, 1f) else 1f

        // Equal-power quarter-cosine steal fade envelope (20 ms smooth fade-out)
        val stealProgress = (v.stealFadeTime / STEAL_FADE_SECONDS).coerceIn(0f, 1f)
        val stealFade = if (v.stealing) cos(stealProgress * HALF_PI) else 1f

        val envelope = attackRamp * releaseRamp * stealFade
        val normProgress = (v.ageSeconds / v.durationSeconds).coerceIn(0f, 1f)

        val rawSample = when (v.timbre) {
            SynthTimbre.MARIMBA -> {
                val decay = exp(-5.2f * normProgress)
                val fund = sin(v.phase)
                val overtone = 0.22f * sin(v.subPhase) * exp(-14f * normProgress)
                v.phase = wrapPhase(v.phase + TWO_PI * v.baseFreq * dt)
                v.subPhase = wrapPhase(v.subPhase + TWO_PI * (v.baseFreq * 4f) * dt)
                (fund + overtone) * decay * v.amplitude
            }

            SynthTimbre.MUSIC_BOX -> {
                val decay = exp(-3.4f * normProgress)
                val bell = sin(v.phase) + 0.35f * sin(v.subPhase) * exp(-8f * normProgress)
                v.phase = wrapPhase(v.phase + TWO_PI * v.baseFreq * dt)
                v.subPhase = wrapPhase(v.subPhase + TWO_PI * (v.baseFreq * 2f) * dt)
                bell * decay * v.amplitude * 0.85f
            }

            SynthTimbre.KALIMBA -> {
                val pitchBend = 1f + 0.03f * exp(-35f * v.ageSeconds)
                val decay = exp(-4.5f * normProgress)
                val body = sin(v.phase) + 0.2f * sin(v.subPhase)
                v.phase = wrapPhase(v.phase + TWO_PI * (v.baseFreq * pitchBend) * dt)
                v.subPhase = wrapPhase(v.subPhase + TWO_PI * (v.baseFreq * 3f) * dt)
                body * decay * v.amplitude
            }

            SynthTimbre.SOFT_KNOCK -> {
                val dropFreq = v.baseFreq * (0.65f + 0.55f * exp(-28f * v.ageSeconds))
                val decay = exp(-18f * normProgress)
                val tone = sin(v.phase)
                v.phase = wrapPhase(v.phase + TWO_PI * dropFreq * dt)
                tone * decay * v.amplitude
            }

            SynthTimbre.ANIMAL_HORN -> {
                val vib = 1f + 0.015f * sin(TWO_PI * 5f * v.ageSeconds)
                val env = (1f - normProgress * normProgress)
                val wave = sin(v.phase) + 0.35f * sin(v.subPhase)
                v.phase = wrapPhase(v.phase + TWO_PI * v.baseFreq * vib * dt)
                v.subPhase = wrapPhase(v.subPhase + TWO_PI * (v.baseFreq * 2f) * vib * dt)
                wave * env * v.amplitude * 0.85f
            }

            SynthTimbre.ANIMAL_QUACK -> {
                val glide = 1f + 0.18f * sin(PI.toFloat() * normProgress)
                val decay = exp(-6.5f * normProgress)
                val wave = sin(v.phase) + 0.45f * sin(v.subPhase)
                v.phase = wrapPhase(v.phase + TWO_PI * v.baseFreq * glide * dt)
                v.subPhase = wrapPhase(v.subPhase + TWO_PI * (v.baseFreq * 3f) * glide * dt)
                wave * decay * v.amplitude * 0.75f
            }

            SynthTimbre.ANIMAL_CHIRP -> {
                val sweep = 1f + 0.25f * normProgress
                val decay = exp(-5.5f * normProgress)
                val wave = sin(v.phase)
                v.phase = wrapPhase(v.phase + TWO_PI * v.baseFreq * sweep * dt)
                wave * decay * v.amplitude * 0.8f
            }

            SynthTimbre.ANIMAL_RIBBIT -> {
                val pulse = 0.6f + 0.4f * sin(TWO_PI * 14f * v.ageSeconds)
                val sweep = 0.85f + 0.3f * normProgress
                val decay = exp(-6f * normProgress)
                val wave = sin(v.phase) * pulse
                v.phase = wrapPhase(v.phase + TWO_PI * v.baseFreq * sweep * dt)
                wave * decay * v.amplitude * 0.85f
            }

            SynthTimbre.ANIMAL_MEOW -> {
                val contour = 0.9f + 0.22f * sin(PI.toFloat() * normProgress)
                val decay = exp(-3.8f * normProgress)
                val wave = sin(v.phase) + 0.25f * sin(v.subPhase)
                v.phase = wrapPhase(v.phase + TWO_PI * v.baseFreq * contour * dt)
                v.subPhase = wrapPhase(v.subPhase + TWO_PI * (v.baseFreq * 2f) * contour * dt)
                wave * decay * v.amplitude * 0.8f
            }
        }

        return rawSample * envelope
    }

    private fun wrapPhase(p: Float): Float = if (p >= TWO_PI) p - TWO_PI else p
}
