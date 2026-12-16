package raiyan.student.bopandbloom

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.engine.SessionPhase
import raiyan.student.bopandbloom.engine.TutorialStage
import raiyan.student.bopandbloom.model.WorldType

class TutorialTest {

    private lateinit var notePlayer: FakeNotePlayer
    private lateinit var wordSpeaker: FakeWordSpeaker
    private lateinit var clock: FakeGameClock
    private lateinit var sim: GameSimulation
    private val finished = mutableListOf<WorldType>()

    @Before
    fun setUp() {
        notePlayer = FakeNotePlayer()
        wordSpeaker = FakeWordSpeaker()
        clock = FakeGameClock()
        sim = GameSimulation(notePlayer, wordSpeaker, clock)
        sim.canvasWidth = 1000f
        sim.canvasHeight = 600f
        sim.onTutorialFinished = { finished.add(it) }
    }

    private fun run(seconds: Float) {
        repeat((seconds / 0.05f).toInt()) { sim.update(0.05f) }
    }

    @Test
    fun testTutorialIsOffUnlessEnabled() {
        sim.configureTutorial(emptySet())
        run(3f)
        assertFalse(sim.isTutorialActive)
    }

    @Test
    fun testFirstRunTutorialPointsAtCowAndSpeaksPrompt() {
        sim.isTutorialEnabled = true
        sim.configureTutorial(emptySet())
        assertTrue(sim.isTutorialActive)

        run(2f)
        assertTrue(sim.hasTutorialTarget)
        assertEquals(sim.animals[0].normX * 1000f, sim.tutorialTargetX, 0.01f)
        assertEquals(sim.animals[0].normY * 600f, sim.tutorialTargetY, 0.01f)
        assertTrue(wordSpeaker.spokenWords.contains("Tap the cow!"))
        assertEquals(listOf("en-US"), wordSpeaker.spokenLanguageTags.first())
    }

    @Test
    fun testTappingTheTargetCelebratesThenFinishesOnceAndPersists() {
        sim.isTutorialEnabled = true
        sim.configureTutorial(emptySet())
        run(1.5f)

        sim.onPointerDown(1L, Offset(sim.tutorialTargetX, sim.tutorialTargetY))
        assertEquals(TutorialStage.CELEBRATING, sim.tutorialStage)
        assertTrue(finished.isEmpty())

        run(GameSimulation.TUTORIAL_CELEBRATE_SECONDS + 0.5f)
        assertFalse(sim.isTutorialActive)
        assertEquals(listOf(WorldType.ANIMAL_CHOIR), finished)
        assertTrue("Praise is spoken", wordSpeaker.spokenWords.contains("Great job!"))

        // Stale prefs (not yet persisted) must not restart a tutorial finished this session
        sim.configureTutorial(emptySet())
        assertFalse(sim.isTutorialActive)
    }

    @Test
    fun testThreeTapsAnywhereAlsoCountAsLearned() {
        sim.isTutorialEnabled = true
        sim.configureTutorial(emptySet())
        run(1.5f)

        repeat(3) { i ->
            clock.advanceMillis(100)
            sim.onPointerDown(10L + i, Offset(990f, 590f))
        }
        assertEquals(TutorialStage.CELEBRATING, sim.tutorialStage)
    }

    @Test
    fun testSeenWorldDoesNotShowTutorialAndNewWorldDoes() {
        sim.isTutorialEnabled = true
        sim.configureTutorial(setOf(WorldType.ANIMAL_CHOIR))
        assertFalse(sim.isTutorialActive)

        sim.worldType = WorldType.SHAPE_MATCH
        assertTrue("A world the baby has not seen shows its own tutorial", sim.isTutorialActive)
        run(1.5f)
        assertEquals(sim.shapes[0].normX * 1000f, sim.tutorialTargetX, 0.01f)
        assertTrue(wordSpeaker.spokenWords.contains("Tap the circle!"))
    }

    @Test
    fun testEveryWorldHasATutorialTarget() {
        sim.isTutorialEnabled = true
        for (world in WorldType.entries) {
            sim.configureTutorial(emptySet())
            sim.restartTutorials()
            sim.worldType = world
            run(2f)
            assertTrue("$world tutorial is active", sim.isTutorialActive)
            assertTrue("$world tutorial must find a target within 2s", sim.hasTutorialTarget)
        }
    }

    @Test
    fun testTutorialPromptIsSpokenInEveryBubbleWorld() {
        sim.isTutorialEnabled = true
        sim.worldType = WorldType.BUBBLE_COUNT
        sim.configureTutorial(emptySet())
        run(6f)
        assertTrue(wordSpeaker.spokenWords.contains("Pop the bubble!"))
    }

    @Test
    fun testReplayRestartsTutorialForCurrentWorld() {
        sim.isTutorialEnabled = true
        sim.configureTutorial(setOf(WorldType.ANIMAL_CHOIR))
        assertFalse(sim.isTutorialActive)

        sim.restartTutorials()
        assertTrue(sim.isTutorialActive)
    }

    @Test
    fun testUnfinishedTutorialTimesOutWithoutMarkingSeen() {
        sim.isTutorialEnabled = true
        sim.configureTutorial(emptySet())
        run(45f)

        assertFalse(sim.isTutorialActive)
        assertTrue("Timed-out tutorial must not be persisted as seen", finished.isEmpty())
    }

    @Test
    fun testAutoRotatePausesWhileTutorialIsTeaching() {
        sim.isTutorialEnabled = true
        sim.isAutoRotateEnabled = true
        sim.configureTutorial(emptySet())

        run(30f)
        assertEquals(WorldType.ANIMAL_CHOIR, sim.worldType)
    }

    @Test
    fun testTutorialDoesNotBlockNormalPlay() {
        sim.isTutorialEnabled = true
        sim.configureTutorial(emptySet())
        run(1.5f)

        sim.onPointerDown(1L, Offset(sim.tutorialTargetX, sim.tutorialTargetY))
        assertTrue("The tapped animal still reacts", sim.animals[0].isLooping)
        assertTrue(notePlayer.playedNotes.isNotEmpty())
    }

    @Test
    fun testWindDownSuspendsBackgroundMusicAndRestartResumesIt() {
        sim.sessionPhase = SessionPhase.COMPLETED
        assertTrue(notePlayer.musicSuspended)

        sim.resetSession()
        assertFalse(notePlayer.musicSuspended)
    }

    @Test
    fun testTutorialAnimationsStayUnderPhotosensitivityLimit() {
        val tapHz = 1f / GameSimulation.TUTORIAL_TAP_PERIOD_SECONDS
        assertTrue("Tap loop $tapHz Hz must be < 3 Hz", tapHz < 3f)
        assertTrue("Halo breathing must be < 3 Hz", GameSimulation.TUTORIAL_BREATH_HZ < 3f)
    }

    @Test
    fun testBubbleTutorialTracksAVisibleBubble() {
        sim.isTutorialEnabled = true
        sim.worldType = WorldType.ENGLISH_ALPHABET
        sim.configureTutorial(emptySet())
        sim.bubbles[0].resetLabel(400f, 350f, 40f, 0f, 1, "A", Color.Cyan, 0f)
        run(1.5f)

        assertTrue(sim.hasTutorialTarget)
        assertEquals(sim.bubbles[0].x, sim.tutorialTargetX, 0.5f)
    }
}
