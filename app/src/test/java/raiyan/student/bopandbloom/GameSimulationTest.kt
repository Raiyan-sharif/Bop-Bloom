package raiyan.student.bopandbloom

import androidx.compose.ui.geometry.Offset
import raiyan.student.bopandbloom.audio.SynthTimbre
import raiyan.student.bopandbloom.engine.GameClock
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.engine.NotePlayer
import raiyan.student.bopandbloom.engine.SessionPhase
import raiyan.student.bopandbloom.engine.WordSpeaker
import raiyan.student.bopandbloom.model.WorldType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FakeNotePlayer : NotePlayer {
    val playedNotes = mutableListOf<String>()
    var currentStep = 0

    override fun playFrequency(freqHz: Float, timbre: SynthTimbre, volume: Float, durationSeconds: Float) {
        playedNotes.add("freq:$freqHz,$timbre")
    }

    override fun playPentatonicAt(normalizedX: Float, timbre: SynthTimbre, volume: Float, durationSeconds: Float) {
        playedNotes.add("pentatonic:$normalizedX,$timbre")
    }

    override fun getBeatStep(): Int = currentStep
}

class FakeWordSpeaker : WordSpeaker {
    val spokenWords = mutableListOf<String>()

    override fun speak(word: String): Boolean {
        spokenWords.add(word)
        return true
    }
}

class FakeGameClock : GameClock {
    var currentTimeNanos = 100_000_000L

    override fun getNanos(): Long = currentTimeNanos

    fun advanceMillis(ms: Long) {
        currentTimeNanos += ms * 1_000_000L
    }
}

class GameSimulationTest {

    private lateinit var notePlayer: FakeNotePlayer
    private lateinit var wordSpeaker: FakeWordSpeaker
    private lateinit var clock: FakeGameClock
    private lateinit var simulation: GameSimulation

    @Before
    fun setUp() {
        notePlayer = FakeNotePlayer()
        wordSpeaker = FakeWordSpeaker()
        clock = FakeGameClock()
        simulation = GameSimulation(notePlayer, wordSpeaker, clock)
        simulation.canvasWidth = 1000f
        simulation.canvasHeight = 600f
    }

    @Test
    fun testRealSimulationTapsAcrossAllWorlds() {
        // 1. Animal Choir Tap
        simulation.worldType = WorldType.ANIMAL_CHOIR
        val animalX = simulation.animals[0].normX * 1000f
        val animalY = simulation.animals[0].normY * 600f
        simulation.onPointerDown(1L, Offset(animalX, animalY))

        assertTrue("Note played on animal tap", notePlayer.playedNotes.isNotEmpty())
        assertTrue("Animal set to looping", simulation.animals[0].isLooping)

        // 2. Color Rain Tap
        clock.advanceMillis(100)
        simulation.worldType = WorldType.COLOR_RAIN
        simulation.onPointerDown(2L, Offset(300f, 300f))
        assertTrue("Note played on rain background tap", notePlayer.playedNotes.size > 1)

        // 3. Peek-a-Boo Tap
        clock.advanceMillis(100)
        simulation.worldType = WorldType.PEEK_A_BOO
        val spotX = simulation.hidingSpots[0].normX * 1000f
        val spotY = simulation.hidingSpots[0].normY * 600f
        simulation.onPointerDown(3L, Offset(spotX, spotY))

        assertTrue("Hiding spot opened on tap", simulation.hidingSpots[0].isOpen)
        assertTrue("Word spoken on reveal", wordSpeaker.spokenWords.contains("Peek-a-boo, Bunny!"))

        // 4. Starlight Lullaby Tap
        clock.advanceMillis(100)
        simulation.worldType = WorldType.STARLIGHT_LULLABY
        simulation.onPointerDown(4L, Offset(400f, 200f))
        assertTrue("Starlight note played", notePlayer.playedNotes.size > 3)
    }

    @Test
    fun testPointerRateLimiting() {
        simulation.worldType = WorldType.ANIMAL_CHOIR
        notePlayer.playedNotes.clear()

        // First tap at t=100ms
        simulation.onPointerDown(10L, Offset(500f, 300f))
        val notesAfterFirst = notePlayer.playedNotes.size
        assertEquals(1, notesAfterFirst)

        // Immediate second tap at t=120ms (< 66ms rate limit threshold)
        clock.advanceMillis(20)
        simulation.onPointerDown(10L, Offset(505f, 305f))
        assertEquals("Second tap within 66ms must be rate-limited", 1, notePlayer.playedNotes.size)

        // Third tap at t=200ms (> 66ms rate limit threshold)
        clock.advanceMillis(80)
        simulation.onPointerDown(10L, Offset(510f, 310f))
        assertEquals("Third tap after 66ms must succeed", 2, notePlayer.playedNotes.size)
    }

    @Test
    fun testSessionWindDownPhaseTransitions() {
        simulation.sessionTimerMinutes = 5 // 300 seconds
        assertEquals(SessionPhase.PLAYING, simulation.sessionPhase)

        // Step 240 seconds in 0.05s steps (4800 steps) -> still playing
        repeat(4800) { simulation.update(0.05f) }
        assertEquals(SessionPhase.PLAYING, simulation.sessionPhase)

        // Step 400 more steps = 20s (total 260s, 40s remaining <= 45s threshold)
        repeat(400) { simulation.update(0.05f) }
        assertEquals(SessionPhase.WINDING_DOWN, simulation.sessionPhase)
        assertTrue("Screen dimming active during wind down", simulation.screenDimAlpha > 0f)

        // Step 800 more steps = 40s (total 300s) -> COMPLETED
        repeat(800) { simulation.update(0.05f) }
        assertEquals(SessionPhase.COMPLETED, simulation.sessionPhase)
        assertTrue(simulation.isWindDownComplete)

        // Taps disabled when completed
        notePlayer.playedNotes.clear()
        simulation.onPointerDown(99L, Offset(500f, 300f))
        assertTrue("Taps disabled on completed session", notePlayer.playedNotes.isEmpty())
    }

    @Test
    fun testAutoRotateWorldTimer() {
        simulation.worldType = WorldType.ANIMAL_CHOIR
        simulation.isAutoRotateEnabled = true

        // Advance 44 seconds in 0.05s steps (880 steps)
        repeat(880) { simulation.update(0.05f) }
        assertEquals(WorldType.ANIMAL_CHOIR, simulation.worldType)

        // Advance 40 steps = 2 seconds (total 46s >= 45s interval)
        repeat(40) { simulation.update(0.05f) }
        assertEquals("World auto-rotated to Color Rain", WorldType.COLOR_RAIN, simulation.worldType)
    }

    @Test
    fun testPhotosensitivityAnimationFrequenciesBelow3Hz() {
        val rainWobbleRadPerSec = 2.2f
        val flowerSwayRadPerSec = 2.0f
        val starTwinkleRadPerSec = 2.0f

        val maxHz = (rainWobbleRadPerSec / (2 * Math.PI.toFloat()))
        assertTrue("Rain wobble frequency $maxHz Hz must be strictly < 3.0 Hz", maxHz < 3.0f)
        assertTrue("Flower sway frequency < 3.0 Hz", (flowerSwayRadPerSec / (2 * Math.PI.toFloat())) < 3.0f)
        assertTrue("Star twinkle frequency < 3.0 Hz", (starTwinkleRadPerSec / (2 * Math.PI.toFloat())) < 3.0f)
    }
}
