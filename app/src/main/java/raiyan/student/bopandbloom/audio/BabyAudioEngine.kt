package raiyan.student.bopandbloom.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import androidx.annotation.VisibleForTesting
import kotlin.math.max

/**
 * Android AudioTrack wrapper delegating all digital signal processing (DSP) to [SynthCore].
 *
 * Enforces strict thread isolation, audio focus management, route gain handling for headphone
 * unplugs, and multi-call lifecycle safety.
 *
 * [start], [stop] and the audio focus callbacks run on the main thread. Each [start] makes a new
 * [Session] (a track and the thread feeding it), so a thread that is slow to finish can never mix
 * with the next one: it only ever looks at its own session.
 */
class BabyAudioEngine(private val context: Context) : AudioManager.OnAudioFocusChangeListener {

    companion object {
        val PENTATONIC_FREQS: FloatArray get() = SynthCore.PENTATONIC_FREQS

        private const val RENDER_THREAD_NAME = "BopAndBloomAudio"

        // A paused or full track accepts no audio (write returns 0): look again soon instead of spinning
        private const val NOT_ACCEPTING_POLL_MS = 10L
        private const val STOP_JOIN_MS = 150L

        // The audio server can restart under us; bring the sound back a few times, then wait for the next start()
        private const val MAX_AUTO_RESTARTS = 3
    }

    /** One run of the audio. Replaced by every [start]. */
    private class Session(val track: AudioTrack) {
        /** Cleared when the session ends, which is what stops its render thread. */
        @Volatile
        var isActive = true
        var thread: Thread? = null
    }

    val synthCore: SynthCore
    val sampleRate: Int
    val framesPerBuffer: Int

    private var session: Session? = null
    private var wantsAudio = false
    private var autoRestarts = 0
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var focusRequest: AudioFocusRequest? = null

    /** The track being played now, if any. For tests that need to make it fail. */
    @get:VisibleForTesting
    internal val activeTrack: AudioTrack?
        get() = session?.track

    var masterVolume: Float
        get() = synthCore.masterVolume
        set(value) {
            synthCore.masterVolume = value
        }

    var isMuted: Boolean
        get() = synthCore.isMuted
        set(value) {
            synthCore.isMuted = value
        }

    var isDuckedBySpeech: Boolean
        get() = synthCore.speechGain < 0.99f
        set(value) {
            synthCore.speechGain = if (value) 0.35f else 1.0f
        }

    var isIslamicMusicEnabled: Boolean
        get() = synthCore.isIslamicMusicEnabled
        set(value) {
            synthCore.isIslamicMusicEnabled = value
        }

    var isMusicSuspended: Boolean
        get() = synthCore.isMusicSuspended
        set(value) {
            synthCore.isMusicSuspended = value
        }

    var musicVolume: Float
        get() = synthCore.musicVolume
        set(value) {
            synthCore.musicVolume = value
        }

    var bpm: Float
        get() = synthCore.bpm
        set(value) {
            synthCore.bpm = value
        }

    val currentBeatStep: Int
        get() = synthCore.beatStepCounter.get()

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                // Lower route gain ONLY on ACTION_AUDIO_BECOMING_NOISY when headphones/Bluetooth unplugs
                synthCore.routeGain = 0.5f
            }
        }
    }
    private var isNoisyRegistered = false

    private val deviceCallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                // Restore route gain when a new output route is connected
                synthCore.routeGain = 1.0f
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                // Route gain halving is handled exclusively by ACTION_AUDIO_BECOMING_NOISY
            }
        }
    } else null

    init {
        val sr = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()
        sampleRate = sr ?: 48000
        val fpb = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull()
        framesPerBuffer = fpb ?: 192

        synthCore = SynthCore(sampleRate)
    }

    fun start() {
        wantsAudio = true
        autoRestarts = 0
        beginSession()
    }

    fun stop() {
        wantsAudio = false
        mainHandler.removeCallbacksAndMessages(null)
        endSession()
    }

    private fun beginSession() {
        if (session != null) return

        // 1. Request Audio Focus & check result before playing
        if (!requestAudioFocus()) return

        registerNoisyReceiver()
        registerDeviceCallback()

        val track = try {
            buildTrack()
        } catch (_: Exception) {
            null
        }
        val isPlaying = track != null && try {
            track.play()
            true
        } catch (_: Exception) {
            false
        }
        if (track == null || !isPlaying) {
            // No usable output right now: stay silent and leave nothing registered behind
            try {
                track?.release()
            } catch (_: Exception) {
            }
            releaseRegistrations()
            return
        }

        val newSession = Session(track)
        session = newSession
        newSession.thread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            renderAudioLoop(newSession)
        }, RENDER_THREAD_NAME).apply { start() }
    }

    private fun buildTrack(): AudioTrack {
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val targetBytes = max(minBufBytes, framesPerBuffer * 2 * 2)

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        return AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(targetBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()
    }

    /** Ends the current session, and releases focus and listeners even when no session got as far as starting. */
    private fun endSession() {
        val ended = session
        session = null
        releaseRegistrations()
        if (ended == null) return

        ended.isActive = false
        val thread = ended.thread
        try {
            // A playing track lets the thread see the flag within one buffer. A paused one may leave
            // it inside a write that only release() ends, so that is not waited for.
            if (ended.track.playState == AudioTrack.PLAYSTATE_PLAYING) thread?.join(STOP_JOIN_MS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        try {
            ended.track.release()
        } catch (_: Exception) {
        }
        try {
            thread?.join(STOP_JOIN_MS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun releaseRegistrations() {
        unregisterNoisyReceiver()
        unregisterDeviceCallback()
        abandonAudioFocus()
    }

    /** The render thread gave up because its track failed. Rebuild the audio if it is still wanted. */
    private fun onRenderLoopFailed(failed: Session) {
        if (session !== failed) return // stop() or a newer start() already dealt with it
        endSession()
        if (wantsAudio && autoRestarts < MAX_AUTO_RESTARTS) {
            autoRestarts++
            beginSession()
        }
    }

    fun playPentatonicAt(
        normalizedX: Float,
        timbre: SynthTimbre = SynthTimbre.MARIMBA,
        volume: Float = 0.35f,
        durationSeconds: Float = 0.55f
    ) {
        synthCore.offerPentatonic(normalizedX, timbre, volume, durationSeconds)
    }

    fun playFrequency(
        freqHz: Float,
        timbre: SynthTimbre = SynthTimbre.MARIMBA,
        volume: Float = 0.35f,
        durationSeconds: Float = 0.55f
    ) {
        synthCore.offerNote(freqHz, timbre, volume, durationSeconds)
    }

    private fun renderAudioLoop(current: Session) {
        val chunkFrames = framesPerBuffer.coerceIn(64, 1024)
        val mixBuffer = FloatArray(chunkFrames)
        val pcmBuffer = ShortArray(chunkFrames)
        var trackFailed = false

        try {
            while (current.isActive && !trackFailed) {
                synthCore.render(mixBuffer, chunkFrames)

                for (i in 0 until chunkFrames) {
                    val floatSample = mixBuffer[i]
                    val intSample = (floatSample * 32767f).toInt().coerceIn(-32767, 32767)
                    pcmBuffer[i] = intSample.toShort()
                }

                var offset = 0
                while (offset < chunkFrames && current.isActive) {
                    val written = current.track.write(pcmBuffer, offset, chunkFrames - offset)
                    when {
                        written < 0 -> {
                            trackFailed = true
                            break
                        }
                        // Paused (focus lost) or no room yet: wait instead of spinning on a 0 result
                        written == 0 -> Thread.sleep(NOT_ACCEPTING_POLL_MS)
                        else -> offset += written
                    }
                }
            }
        } catch (_: InterruptedException) {
        } catch (_: Exception) {
            trackFailed = true
        }

        // Only a failure of the track itself is reported; stop() ending the session is expected
        if (trackFailed && current.isActive) {
            mainHandler.post { onRenderLoopFailed(current) }
        }
    }

    override fun onAudioFocusChange(focusChange: Int) {
        val track = session?.track
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                synthCore.focusGain = 0f
                try {
                    track?.pause()
                } catch (_: Exception) {
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                synthCore.focusGain = 0.35f
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                // Request audio thread to safely drain any pending notes accumulated while focus was lost/paused
                synthCore.drainRequested = true
                synthCore.focusGain = 1.0f
                if (track != null && track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    try {
                        track.play()
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    private fun requestAudioFocus(): Boolean {
        val attr = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val res = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attr)
                .setOnAudioFocusChangeListener(this)
                .build()
            audioManager.requestAudioFocus(focusRequest!!)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
        return res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(this)
        }
    }

    private fun registerNoisyReceiver() {
        if (!isNoisyRegistered) {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            context.registerReceiver(noisyReceiver, filter)
            isNoisyRegistered = true
        }
    }

    private fun unregisterNoisyReceiver() {
        if (isNoisyRegistered) {
            try {
                context.unregisterReceiver(noisyReceiver)
            } catch (_: IllegalArgumentException) {
            }
            isNoisyRegistered = false
        }
    }

    private fun registerDeviceCallback() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && deviceCallback != null) {
            try {
                audioManager.registerAudioDeviceCallback(deviceCallback, null)
            } catch (_: Exception) {
            }
        }
    }

    private fun unregisterDeviceCallback() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && deviceCallback != null) {
            try {
                audioManager.unregisterAudioDeviceCallback(deviceCallback)
            } catch (_: Exception) {
            }
        }
    }
}
