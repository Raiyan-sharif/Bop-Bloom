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
import android.os.Process
import kotlin.math.max

/**
 * Android AudioTrack wrapper delegating all digital signal processing (DSP) to [SynthCore].
 *
 * Enforces strict thread isolation, audio focus management, route gain handling for headphone
 * unplugs, and multi-call lifecycle safety.
 */
class BabyAudioEngine(private val context: Context) : AudioManager.OnAudioFocusChangeListener {

    companion object {
        val PENTATONIC_FREQS: FloatArray get() = SynthCore.PENTATONIC_FREQS
    }

    val synthCore: SynthCore
    val sampleRate: Int
    val framesPerBuffer: Int

    private var audioTrack: AudioTrack? = null
    private var renderThread: Thread? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var focusRequest: AudioFocusRequest? = null

    @Volatile
    private var isRunning = false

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
        if (isRunning) return

        // 1. Request Audio Focus & check result before playing
        val focusGranted = requestAudioFocus()
        if (!focusGranted) return

        registerNoisyReceiver()
        registerDeviceCallback()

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

        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(targetBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()

        audioTrack = track
        isRunning = true
        track.play()

        renderThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            renderAudioLoop(track)
        }, "BopAndBloomAudio").apply { start() }
    }

    fun stop() {
        if (!isRunning && audioTrack == null) return
        isRunning = false

        unregisterNoisyReceiver()
        unregisterDeviceCallback()
        abandonAudioFocus()

        try {
            renderThread?.join(300)
        } catch (_: InterruptedException) {
        }
        renderThread = null

        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: IllegalStateException) {
        } catch (_: Exception) {
        }
        audioTrack = null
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

    private fun renderAudioLoop(track: AudioTrack) {
        val chunkFrames = framesPerBuffer.coerceIn(64, 1024)
        val mixBuffer = FloatArray(chunkFrames)
        val pcmBuffer = ShortArray(chunkFrames)

        while (isRunning) {
            synthCore.render(mixBuffer, chunkFrames)

            for (i in 0 until chunkFrames) {
                val floatSample = mixBuffer[i]
                val intSample = (floatSample * 32767f).toInt().coerceIn(-32767, 32767)
                pcmBuffer[i] = intSample.toShort()
            }

            val written = track.write(pcmBuffer, 0, chunkFrames)
            if (written < 0) break
        }
    }

    override fun onAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                synthCore.focusGain = 0f
                try {
                    audioTrack?.pause()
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
                if (isRunning && audioTrack != null && audioTrack?.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    try {
                        audioTrack?.play()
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
