package raiyan.student.bopandbloom

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import raiyan.student.bopandbloom.audio.BabyAudioEngine
import raiyan.student.bopandbloom.speech.BabySpeechManager
import java.io.File
import java.lang.ref.WeakReference

/**
 * Lifecycle checks found by a heap-dump audit: leaks of the speech manager and audio engine, and
 * the audio engine's start/stop handling when the render thread or the audio focus misbehaves.
 */
@RunWith(AndroidJUnit4::class)
class LifecycleLeakAndRaceTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val engines = ArrayList<BabyAudioEngine>()

    @After
    fun tearDown() {
        onMain { engines.forEach { it.stop() } }
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private fun newEngine(): BabyAudioEngine = onMain { BabyAudioEngine(context) }.also { engines.add(it) }

    private fun renderThreads(): Int = Thread.getAllStackTraces().keys.count {
        it.isAlive && it.name == RENDER_THREAD_NAME
    }

    private fun waitFor(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(25)
        }
        return condition()
    }

    private fun survivorsAfterGc(refs: List<WeakReference<*>>, timeoutMs: Long): Int {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            Runtime.getRuntime().gc()
            System.runFinalization()
            if (refs.none { it.get() != null }) return 0
            Thread.sleep(150)
        }
        return refs.count { it.get() != null }
    }

    // ---- speech manager ------------------------------------------------------------------

    /**
     * The phone's speech service keeps its binder to our TextToSpeech callbacks for a while after
     * shutdown(). Those callbacks must not keep the speech manager, and through it the whole audio
     * engine, alive for that time.
     */
    @Test
    fun aShutDownSpeechManagerAndItsAudioEngineCanBeGarbageCollected() {
        val managers = ArrayList<WeakReference<BabySpeechManager>>()
        val audio = ArrayList<WeakReference<BabyAudioEngine>>()
        var anyReady = false
        repeat(6) {
            var engine: BabyAudioEngine? = onMain { BabyAudioEngine(context) }
            var manager: BabySpeechManager? = onMain { BabySpeechManager(context, engine) }
            // Let the connection to the speech service finish, as it has in the app by the time it is closed
            if (waitFor(8000) { manager!!.isReady }) anyReady = true
            onMain { manager!!.shutdown() }
            managers.add(WeakReference(manager))
            audio.add(WeakReference(engine))
            manager = null
            engine = null
        }
        assumeTrue("Needs a working text-to-speech engine on the device", anyReady)

        val leakedManagers = survivorsAfterGc(managers, 8000)
        val leakedEngines = survivorsAfterGc(audio, 2000)
        assertEquals("Speech managers kept alive after shutdown()", 0, leakedManagers)
        assertEquals("Audio engines kept alive after shutdown()", 0, leakedEngines)
    }

    // ---- audio engine --------------------------------------------------------------------

    @Test
    fun startAndStopLeaveNoRenderThreadBehind() {
        val engine = newEngine()
        onMain { engine.start() }
        assertTrue("render thread should be running", waitFor(2000) { renderThreads() == 1 })
        onMain { engine.start() }
        assertEquals("a second start() must not add a thread", 1, renderThreads())
        onMain { engine.stop() }
        assertTrue("render thread should be gone", waitFor(2000) { renderThreads() == 0 })
        onMain { engine.stop() }
        assertEquals(0, renderThreads())
    }

    @Test
    fun rapidStartStopCyclesNeverLeaveMoreThanOneRenderThread() {
        val engine = newEngine()
        repeat(40) {
            onMain { engine.start() }
            assertTrue("more than one render thread at cycle $it", renderThreads() <= 1)
            onMain { engine.stop() }
        }
        assertTrue("render threads left behind", waitFor(2000) { renderThreads() == 0 })
    }

    @Test
    fun stopReturnsPromptlyEvenWhenAudioFocusWasLostAndTheTrackIsPaused() {
        val engine = newEngine()
        onMain { engine.start() }
        assumeTrue("Needs audio output", waitFor(2000) { renderThreads() == 1 })
        // A phone call or another app takes the audio: the track is paused and its writer blocks
        onMain { engine.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) }
        Thread.sleep(400)

        val startedAt = SystemClock.elapsedRealtime()
        onMain { engine.stop() }
        val tookMs = SystemClock.elapsedRealtime() - startedAt

        assertTrue("stop() blocked the main thread for $tookMs ms", tookMs < 150)
        assertTrue("render thread should be gone", waitFor(2000) { renderThreads() == 0 })
    }

    @Test
    fun audioRestartsByItselfWhenTheAudioTrackFailsWhilePlaying() {
        val engine = newEngine()
        onMain { engine.start() }
        assumeTrue("Needs audio output", waitFor(2000) { renderThreads() == 1 })

        // The audio server dies or the route is lost: writes to the track start to fail
        val failedTrack = engine.activeTrack!!
        failedTrack.release()

        // The screen is still open, so nothing will call start() again: the engine has to recover
        assertTrue(
            "sound did not come back after the track failed",
            waitFor(4000) { engine.activeTrack.let { it != null && it !== failedTrack } && renderThreads() == 1 }
        )
    }

    /** CPU time the render thread has used so far, in ms, or -1 when it is not running. */
    private fun renderThreadCpuMs(): Long {
        val tasks = File("/proc/self/task").listFiles() ?: return -1
        for (task in tasks) {
            // The kernel cuts thread names to 15 characters
            if (!File(task, "comm").readText().trim().startsWith(RENDER_THREAD_NAME.take(14))) continue
            val fields = File(task, "stat").readText().substringAfterLast(')').trim().split(' ')
            return (fields[11].toLong() + fields[12].toLong()) * 10 // utime + stime, in 10 ms ticks
        }
        return -1
    }

    // While focus is lost the track is paused and accepts no audio. The thread used to spin on that,
    // using a whole CPU core for as long as the call or the other app's audio lasted.
    @Test
    fun theRenderThreadDoesNotBurnCpuWhileAudioFocusIsLost() {
        val engine = newEngine()
        onMain { engine.start() }
        assumeTrue("Needs audio output", waitFor(2000) { renderThreads() == 1 })

        onMain { engine.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) }
        Thread.sleep(500)
        val before = renderThreadCpuMs()
        Thread.sleep(2000)
        val usedMs = renderThreadCpuMs() - before

        assertTrue("render thread used $usedMs ms of CPU in 2 s with nothing to play", usedMs in 0..300)

        // ...and it picks up again when the audio comes back
        onMain { engine.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN) }
        val resumedFrom = renderThreadCpuMs()
        assertTrue("render thread did not carry on after focus returned", waitFor(2000) { renderThreadCpuMs() > resumedFrom })
    }

    private companion object {
        const val RENDER_THREAD_NAME = "BopAndBloomAudio"
    }
}
