package raiyan.student.bopandbloom.speech

import android.content.res.AssetManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import raiyan.student.bopandbloom.model.VoiceGender
import java.io.IOException

/**
 * Plays recorded letter clips from the app's assets (see [LetterClips]).
 * Must be created and used on the main thread. [onPlayingChanged] reports when a clip starts
 * and when it ends, so game sounds can duck while the letter is spoken.
 */
class LetterClipPlayer(
    private val assets: AssetManager,
    private val onPlayingChanged: (Boolean) -> Unit
) {
    private var available: Set<String>? = null
    private var player: MediaPlayer? = null
    private var requestId = 0
    private var isActive = false

    /** True from the moment a clip is requested until it ends or is cut off. */
    val isPlaying: Boolean
        get() = isActive

    /** Asset paths of every bundled clip, listed once on first use. */
    private fun index(): Set<String> {
        available?.let { return it }
        val found = HashSet<String>()
        fun walk(dir: String, depth: Int) {
            val children = try {
                assets.list(dir)
            } catch (_: IOException) {
                null
            } ?: return
            for (child in children) {
                val path = "$dir/$child"
                if (LetterClips.isClipFile(child)) found.add(path) else if (depth < 2) walk(path, depth + 1)
            }
        }
        walk(LetterClips.ROOT, 0)
        available = found
        return found
    }

    fun has(language: String, glyph: String): Boolean =
        LetterClips.resolve(index(), language, glyph, VoiceGender.FEMALE) != null

    /** Starts the clip for [glyph] and returns true, or returns false when the app has no clip for it. */
    fun play(language: String, glyph: String, gender: VoiceGender): Boolean {
        val choice = LetterClips.resolve(index(), language, glyph, gender) ?: return false
        val id = ++requestId
        return try {
            val mediaPlayer = player ?: MediaPlayer().also {
                it.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                player = it
            }
            mediaPlayer.reset()
            assets.openFd(choice.path).use { fd ->
                mediaPlayer.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
            }
            mediaPlayer.setOnPreparedListener { prepared ->
                // A newer letter may have been requested while this one was loading
                if (id == requestId) {
                    if (choice.pitch != 1f) {
                        prepared.playbackParams = PlaybackParams().setSpeed(1f).setPitch(choice.pitch)
                    }
                    onPlayingChanged(true)
                    prepared.start()
                }
            }
            mediaPlayer.setOnCompletionListener { if (id == requestId) finish() }
            mediaPlayer.setOnErrorListener { _, _, _ ->
                if (id == requestId) finish()
                true
            }
            mediaPlayer.prepareAsync()
            isActive = true
            true
        } catch (_: Exception) {
            finish()
            false
        }
    }

    private fun finish() {
        isActive = false
        onPlayingChanged(false)
    }

    /** Cuts off a clip that is loading or playing; does nothing when idle. */
    fun stop() {
        if (!isActive) return
        requestId++
        try {
            player?.reset()
        } catch (_: Exception) {
        }
        finish()
    }

    fun release() {
        requestId++
        isActive = false
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }
}
