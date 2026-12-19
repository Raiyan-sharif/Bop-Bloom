package raiyan.student.bopandbloom

import android.Manifest
import android.content.Intent
import android.media.AudioFormat
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import raiyan.student.bopandbloom.engine.VoiceInputStatus
import raiyan.student.bopandbloom.speech.SpokenForms
import raiyan.student.bopandbloom.speech.SpokenMatcher
import raiyan.student.bopandbloom.speech.VoiceInputController
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** The microphone controller against the phone's real speech recognition service. */
@RunWith(AndroidJUnit4::class)
class VoiceInputControllerTest {

    private companion object {
        const val RECOGNIZER_RATE = 16000
    }

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val statuses = CopyOnWriteArrayList<VoiceInputStatus>()
    private var controller: VoiceInputController? = null

    private fun createController(isMicrophoneAllowed: Boolean?): VoiceInputController {
        lateinit var created: VoiceInputController
        instrumentation.runOnMainSync {
            created = if (isMicrophoneAllowed == null) {
                VoiceInputController(instrumentation.targetContext, onHeard = {}, onStatus = { statuses.add(it) })
            } else {
                VoiceInputController(
                    context = instrumentation.targetContext,
                    onHeard = {},
                    onStatus = { statuses.add(it) },
                    isMicrophoneAllowed = { isMicrophoneAllowed }
                )
            }
        }
        controller = created
        return created
    }

    private val openedAudio = CopyOnWriteArrayList<ParcelFileDescriptor>()
    private val audioFiles = ArrayList<File>()

    @After
    fun tearDown() {
        instrumentation.runOnMainSync { controller?.release() }
        for (audio in openedAudio) {
            try {
                audio.close()
            } catch (_: Exception) {
            }
        }
        audioFiles.forEach { it.delete() }
    }

    /** [text] spoken by the phone's English voice as 16 kHz mono PCM, or null without such a voice. */
    private fun speechAudio(text: String): File? {
        val context = instrumentation.targetContext
        val ready = CountDownLatch(1)
        var initStatus = TextToSpeech.ERROR
        lateinit var tts: TextToSpeech
        instrumentation.runOnMainSync {
            tts = TextToSpeech(context) { status ->
                initStatus = status
                ready.countDown()
            }
        }
        try {
            if (!ready.await(20, TimeUnit.SECONDS) || initStatus != TextToSpeech.SUCCESS) return null
            if (tts.setLanguage(Locale.US) < TextToSpeech.LANG_AVAILABLE) return null
            val done = CountDownLatch(1)
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) = done.countDown()

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = done.countDown()
            })
            val wav = File(context.cacheDir, "voice_test.wav").also { audioFiles.add(it) }
            wav.delete()
            if (tts.synthesizeToFile(text, null, wav, "voice-test") != TextToSpeech.SUCCESS) return null
            if (!done.await(20, TimeUnit.SECONDS)) return null
            Thread.sleep(200)
            if (wav.length() < 1000) return null
            return toRecognizerPcm(wav)
        } finally {
            tts.shutdown()
        }
    }

    /** Resamples a 16-bit WAV to 16 kHz mono, with a second of quiet before and two after. */
    private fun toRecognizerPcm(wav: File): File {
        val bytes = wav.readBytes()
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val channels = buffer.getShort(22).toInt().coerceAtLeast(1)
        val rate = buffer.getInt(24)
        var start = 44
        var length = bytes.size - 44
        var position = 12
        while (position + 8 <= bytes.size) {
            val size = buffer.getInt(position + 4)
            if (String(bytes, position, 4, Charsets.US_ASCII) == "data") {
                start = position + 8
                length = minOf(size, bytes.size - start)
                break
            }
            position += 8 + size + (size and 1)
        }
        val frames = length / 2 / channels
        val outFrames = (frames.toLong() * RECOGNIZER_RATE / rate).toInt()
        val lead = RECOGNIZER_RATE
        val tail = RECOGNIZER_RATE * 2
        val out = ByteBuffer.allocate((lead + outFrames + tail) * 2).order(ByteOrder.LITTLE_ENDIAN)
        out.position(lead * 2)
        for (i in 0 until outFrames) {
            val source = i.toDouble() * rate / RECOGNIZER_RATE
            val first = source.toInt().coerceAtMost(frames - 1)
            val second = (first + 1).coerceAtMost(frames - 1)
            val a = buffer.getShort(start + first * 2 * channels)
            val b = buffer.getShort(start + second * 2 * channels)
            out.putShort((a + (b - a) * (source - first)).toInt().toShort())
        }
        val pcm = File(instrumentation.targetContext.cacheDir, "voice_test.pcm").also { audioFiles.add(it) }
        pcm.writeBytes(out.array())
        return pcm
    }

    /** Calls update the way the game does, a few times a second, until [done] or the time is up. */
    private fun keepUpdating(wanted: Boolean, languageTag: String, timeoutMs: Long, done: () -> Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            instrumentation.runOnMainSync { controller?.update(wanted, languageTag) }
            if (done()) return true
            Thread.sleep(150)
        }
        return done()
    }

    @Test
    fun withoutTheMicrophonePermissionItReportsThatAndDoesNotListen() {
        val controller = createController(isMicrophoneAllowed = false)
        assertFalse(controller.hasPermission())

        keepUpdating(wanted = true, languageTag = "en-US", timeoutMs = 1200) { false }
        assertEquals(listOf(VoiceInputStatus.NO_PERMISSION), statuses.toList())

        keepUpdating(wanted = false, languageTag = "en-US", timeoutMs = 500) { false }
        assertEquals("The reason stays on screen", listOf(VoiceInputStatus.NO_PERMISSION), statuses.toList())
    }

    @Test
    fun withThePermissionItStartsListeningAndStopsWhenNoLongerWanted() {
        assumeTrue(
            "Needs a speech recognition service on the device",
            SpeechRecognizer.isRecognitionAvailable(instrumentation.targetContext)
        )
        // Granting is kept after the test: revoking it would end the app process under test
        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName,
            Manifest.permission.RECORD_AUDIO
        )
        val controller = createController(isMicrophoneAllowed = null)
        assertTrue(controller.hasPermission())

        val listening = keepUpdating(wanted = true, languageTag = "en-US", timeoutMs = 10_000) {
            statuses.lastOrNull() == VoiceInputStatus.LISTENING
        }
        assertTrue("Statuses seen: $statuses", listening)

        // Silence makes the service time out; listening must carry on without reporting a problem
        keepUpdating(wanted = true, languageTag = "en-US", timeoutMs = 8000) { false }
        assertEquals("Statuses seen: $statuses", VoiceInputStatus.LISTENING, statuses.last())

        keepUpdating(wanted = false, languageTag = "en-US", timeoutMs = 600) { false }
        assertEquals(VoiceInputStatus.PAUSED, statuses.last())
    }

    /**
     * The whole hearing path with a real recognition: the phone's own voice says four numbers,
     * the audio goes to the recognition service in place of the microphone, and what comes back
     * must name those numbers. Skipped where the service cannot take audio this way or cannot
     * be reached.
     */
    @Test
    fun numbersSpokenToTheRecognitionServiceComeBackAsThoseNumbers() {
        val context = instrumentation.targetContext
        assumeTrue("Feeding audio to the recognizer needs Android 13", Build.VERSION.SDK_INT >= 33)
        assumeTrue("Needs a speech recognition service", SpeechRecognizer.isRecognitionAvailable(context))
        val pcm = speechAudio("one, two, three, four")
        assumeTrue("Needs an English text-to-speech voice", pcm != null)
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.RECORD_AUDIO)

        val heard = CopyOnWriteArrayList<List<String>>()
        instrumentation.runOnMainSync {
            controller = VoiceInputController(
                context = context,
                onHeard = { heard.add(it) },
                onStatus = { statuses.add(it) },
                configureIntent = { intent: Intent ->
                    val audio = ParcelFileDescriptor.open(pcm, ParcelFileDescriptor.MODE_READ_ONLY)
                    openedAudio.add(audio)
                    intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, audio)
                        .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                        .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                        .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, RECOGNIZER_RATE)
                }
            )
        }
        keepUpdating(wanted = true, languageTag = "en-US", timeoutMs = 30_000) { heard.isNotEmpty() }
        instrumentation.runOnMainSync { controller?.release() }

        val unreachable = setOf(
            VoiceInputStatus.NO_NETWORK, VoiceInputStatus.LANGUAGE_UNAVAILABLE, VoiceInputStatus.UNAVAILABLE
        )
        assumeTrue("Recognition service could not be used: $statuses", heard.isNotEmpty() || statuses.none { it in unreachable })
        assertTrue("Nothing was heard. Statuses seen: $statuses", heard.isNotEmpty())
        assertEquals(
            "Heard: ${heard.first()}",
            listOf(1, 2, 3, 4),
            SpokenMatcher(SpokenForms.digits).match(heard.first())
        )
    }
}
