package raiyan.student.bopandbloom

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import raiyan.student.bopandbloom.audio.SynthTimbre
import raiyan.student.bopandbloom.engine.GameClock
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.engine.NotePlayer
import raiyan.student.bopandbloom.engine.SessionPhase
import raiyan.student.bopandbloom.engine.WordSpeaker
import raiyan.student.bopandbloom.model.AgeMode
import raiyan.student.bopandbloom.model.WorldType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FakeNotePlayer : NotePlayer {
    val playedNotes = mutableListOf<String>()
    var currentStep = 0
    var musicSuspended = false

    override fun playFrequency(freqHz: Float, timbre: SynthTimbre, volume: Float, durationSeconds: Float) {
        playedNotes.add("freq:$freqHz,$timbre")
    }

    override fun playPentatonicAt(normalizedX: Float, timbre: SynthTimbre, volume: Float, durationSeconds: Float) {
        playedNotes.add("pentatonic:$normalizedX,$timbre")
    }

    override fun getBeatStep(): Int = currentStep

    override fun setBackgroundMusicSuspended(suspended: Boolean) {
        musicSuspended = suspended
    }
}

class FakeWordSpeaker : WordSpeaker {
    val spokenWords = mutableListOf<String>()
    val spokenLanguageTags = mutableListOf<List<String>>()
    val spokenGlyphs = mutableListOf<String>()

    override fun speak(word: String): Boolean {
        spokenWords.add(word)
        return true
    }

    override fun speak(word: String, languageTags: List<String>): Boolean {
        spokenLanguageTags.add(languageTags)
        return speak(word)
    }

    override fun speakLetter(glyph: String, spoken: String, languageTags: List<String>): Boolean {
        spokenGlyphs.add(glyph)
        return speak(spoken, languageTags)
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
    fun testHalalAudioModeRemapsWindAndHornsToSoftDuffKnock() {
        simulation.isHalalModeEnabled = true

        assertEquals(SynthTimbre.SOFT_KNOCK, simulation.getResolvedTimbre(SynthTimbre.ANIMAL_HORN))
        assertEquals(SynthTimbre.SOFT_KNOCK, simulation.getResolvedTimbre(SynthTimbre.KALIMBA))
        assertEquals(SynthTimbre.SOFT_KNOCK, simulation.getResolvedTimbre(SynthTimbre.MUSIC_BOX))
        assertEquals(SynthTimbre.SOFT_KNOCK, simulation.getResolvedTimbre(SynthTimbre.SOFT_KNOCK))
        assertEquals(SynthTimbre.MARIMBA, simulation.getResolvedTimbre(SynthTimbre.MARIMBA))
    }

    @Test
    fun testMultiStepBeatClockProcessingWithWrapAround() {
        simulation.worldType = WorldType.ANIMAL_CHOIR

        // Initialize simulation first frame so lastProcessedBeatStep is set to 0
        simulation.update(0.016f)

        // Enable Cow (loop steps 0, 8) and Duck (loop steps 4, 12)
        simulation.animals[0].isLooping = true // Cow (ANIMAL_HORN)
        simulation.animals[1].isLooping = true // Duck (ANIMAL_QUACK)

        notePlayer.playedNotes.clear()

        // Jump from step 0 to step 5 in a single frame update (processing steps 1, 2, 3, 4, 5)
        notePlayer.currentStep = 5
        simulation.update(0.016f)

        // Step 4 should have triggered Duck (ANIMAL_QUACK)
        assertTrue("Duck on step 4 should have triggered", notePlayer.playedNotes.any { it.contains("ANIMAL_QUACK") })

        // Jump across step 15 wrap-around to step 2 (processing steps 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 0, 1, 2)
        notePlayer.playedNotes.clear()
        notePlayer.currentStep = 2
        simulation.update(0.016f)

        // Steps 8, 12, 0 should have triggered Cow (ANIMAL_HORN) & Duck (ANIMAL_QUACK)
        assertTrue("Wrap-around beat processing triggered Cow loop notes", notePlayer.playedNotes.any { it.contains("ANIMAL_HORN") })
        assertTrue("Wrap-around beat processing triggered Duck loop notes", notePlayer.playedNotes.any { it.contains("ANIMAL_QUACK") })
    }

    @Test
    fun testDensityScaledInfantTouchTargetsMinimum96dpDiameter() {
        simulation.ageMode = AgeMode.INFANT_6_12M

        simulation.density = 1.0f
        val animalHitDiameterDensity1 = simulation.getAnimalHitRadiusPx() * 2f
        val rainHitDiameterDensity1 = simulation.getRaindropHitMarginPx() * 2f
        val hidingHitDiameterDensity1 = simulation.getHidingSpotHitRadiusPx() * 2f
        val shapeHitDiameterDensity1 = simulation.getShapeHitRadiusPx() * 2f
        val bubbleHitDiameterDensity1 = simulation.getBubbleHitMarginPx() * 2f

        assertTrue("Animal hit diameter at density 1.0 must be >= 96 px (96 dp)", animalHitDiameterDensity1 >= 96f)
        assertTrue("Rain hit diameter at density 1.0 must be >= 96 px (96 dp)", rainHitDiameterDensity1 >= 96f)
        assertTrue("Hiding spot hit diameter at density 1.0 must be >= 96 px (96 dp)", hidingHitDiameterDensity1 >= 96f)
        assertTrue("Shape hit diameter at density 1.0 must be >= 96 px (96 dp)", shapeHitDiameterDensity1 >= 96f)
        assertTrue("Bubble hit diameter at density 1.0 must be >= 96 px (96 dp)", bubbleHitDiameterDensity1 >= 96f)

        simulation.density = 3.0f
        val animalHitDiameterDensity3 = simulation.getAnimalHitRadiusPx() * 2f
        val rainHitDiameterDensity3 = simulation.getRaindropHitMarginPx() * 2f
        val hidingHitDiameterDensity3 = simulation.getHidingSpotHitRadiusPx() * 2f
        val shapeHitDiameterDensity3 = simulation.getShapeHitRadiusPx() * 2f
        val bubbleHitDiameterDensity3 = simulation.getBubbleHitMarginPx() * 2f

        assertTrue("Animal hit diameter at density 3.0 must be >= 288 px (96 dp)", animalHitDiameterDensity3 >= 288f)
        assertTrue("Rain hit diameter at density 3.0 must be >= 288 px (96 dp)", rainHitDiameterDensity3 >= 288f)
        assertTrue("Hiding spot hit diameter at density 3.0 must be >= 288 px (96 dp)", hidingHitDiameterDensity3 >= 288f)
        assertTrue("Shape hit diameter at density 3.0 must be >= 288 px (96 dp)", shapeHitDiameterDensity3 >= 288f)
        assertTrue("Bubble hit diameter at density 3.0 must be >= 288 px (96 dp)", bubbleHitDiameterDensity3 >= 288f)
    }

    @Test
    fun testRealSimulationTapsAcrossAllWorlds() {
        // 1. Animal Choir
        simulation.worldType = WorldType.ANIMAL_CHOIR
        val animalX = simulation.animals[0].normX * 1000f
        val animalY = simulation.animals[0].normY * 600f
        simulation.onPointerDown(1L, Offset(animalX, animalY))

        assertTrue("Note played on animal tap", notePlayer.playedNotes.isNotEmpty())
        assertTrue("Animal set to looping", simulation.animals[0].isLooping)

        // 2. Color Rain
        clock.advanceMillis(100)
        simulation.worldType = WorldType.COLOR_RAIN
        simulation.onPointerDown(2L, Offset(300f, 300f))
        assertTrue("Note played on rain background tap", notePlayer.playedNotes.size > 1)

        // 3. Peek-a-Boo
        clock.advanceMillis(100)
        simulation.worldType = WorldType.PEEK_A_BOO
        val spotX = simulation.hidingSpots[0].normX * 1000f
        val spotY = simulation.hidingSpots[0].normY * 600f
        simulation.onPointerDown(3L, Offset(spotX, spotY))

        assertTrue("Hiding spot opened on tap", simulation.hidingSpots[0].isOpen)
        assertTrue("Word spoken on reveal", wordSpeaker.spokenWords.contains("Peek-a-boo, Bunny!"))

        // 4. Starlight Lullaby
        clock.advanceMillis(100)
        simulation.worldType = WorldType.STARLIGHT_LULLABY
        simulation.onPointerDown(4L, Offset(400f, 200f))
        assertTrue("Starlight note played", notePlayer.playedNotes.size > 3)

        // 5. Shape Match
        clock.advanceMillis(100)
        simulation.worldType = WorldType.SHAPE_MATCH
        val shapeX = simulation.shapes[0].normX * 1000f
        val shapeY = simulation.shapes[0].normY * 600f
        simulation.onPointerDown(5L, Offset(shapeX, shapeY))

        assertTrue("Shape bloom triggered", simulation.shapes[0].bloomProgress > 0f)
        assertTrue("Shape name spoken", wordSpeaker.spokenWords.contains("Circle"))

        // 6. Bubble Count
        clock.advanceMillis(100)
        simulation.worldType = WorldType.BUBBLE_COUNT
        simulation.bubbles[0].reset(500f, 300f, 50f, 100f, 1, Color.Cyan, 0f)
        simulation.onPointerDown(6L, Offset(500f, 300f))

        assertTrue("Bubble popped on tap", !simulation.bubbles[0].active)
        assertTrue("Number count spoken", wordSpeaker.spokenWords.contains("One!"))
    }

    @Test
    fun testPointerRateLimiting() {
        simulation.worldType = WorldType.ANIMAL_CHOIR
        notePlayer.playedNotes.clear()

        simulation.onPointerDown(10L, Offset(500f, 300f))
        val notesAfterFirst = notePlayer.playedNotes.size
        assertEquals(1, notesAfterFirst)

        clock.advanceMillis(20)
        simulation.onPointerDown(10L, Offset(505f, 305f))
        assertEquals("Second tap within 66ms must be rate-limited", 1, notePlayer.playedNotes.size)

        clock.advanceMillis(80)
        simulation.onPointerDown(10L, Offset(510f, 310f))
        assertEquals("Third tap after 66ms must succeed", 2, notePlayer.playedNotes.size)
    }

    @Test
    fun testSessionWindDownPhaseTransitions() {
        simulation.sessionTimerMinutes = 5 // 300 seconds
        assertEquals(SessionPhase.PLAYING, simulation.sessionPhase)

        repeat(4800) { simulation.update(0.05f) }
        assertEquals(SessionPhase.PLAYING, simulation.sessionPhase)

        repeat(400) { simulation.update(0.05f) }
        assertEquals(SessionPhase.WINDING_DOWN, simulation.sessionPhase)
        assertTrue("Screen dimming active during wind down", simulation.screenDimAlpha > 0f)

        repeat(800) { simulation.update(0.05f) }
        assertEquals(SessionPhase.COMPLETED, simulation.sessionPhase)
        assertTrue(simulation.isWindDownComplete)

        notePlayer.playedNotes.clear()
        simulation.onPointerDown(99L, Offset(500f, 300f))
        assertTrue("Taps disabled on completed session", notePlayer.playedNotes.isEmpty())
    }

    @Test
    fun testAutoRotateWorldTimer() {
        simulation.worldType = WorldType.ANIMAL_CHOIR
        simulation.isAutoRotateEnabled = true

        repeat(880) { simulation.update(0.05f) }
        assertEquals(WorldType.ANIMAL_CHOIR, simulation.worldType)

        repeat(40) { simulation.update(0.05f) }
        assertEquals("World auto-rotated to Color Rain", WorldType.COLOR_RAIN, simulation.worldType)
    }
}
