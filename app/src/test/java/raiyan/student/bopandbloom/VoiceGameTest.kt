package raiyan.student.bopandbloom

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.engine.SessionPhase
import raiyan.student.bopandbloom.engine.TutorialStage
import raiyan.student.bopandbloom.engine.VoiceInputStatus
import raiyan.student.bopandbloom.model.AgeMode
import raiyan.student.bopandbloom.model.Alphabets
import raiyan.student.bopandbloom.model.DisplayMode
import raiyan.student.bopandbloom.model.WorldType

class VoiceGameTest {

    private lateinit var notePlayer: FakeNotePlayer
    private lateinit var wordSpeaker: FakeWordSpeaker
    private lateinit var clock: FakeGameClock
    private lateinit var sim: GameSimulation
    private var nextPointer = 1L

    @Before
    fun setUp() {
        notePlayer = FakeNotePlayer()
        wordSpeaker = FakeWordSpeaker()
        clock = FakeGameClock()
        sim = GameSimulation(notePlayer, wordSpeaker, clock)
        sim.canvasWidth = 2400f
        sim.canvasHeight = 1080f
        sim.density = 2.625f
        sim.ageMode = AgeMode.PRESCHOOL_2_PLUS
    }

    private fun play(world: WorldType) {
        sim.worldType = world
        sim.update(0.016f)
    }

    private fun run(seconds: Float) {
        repeat((seconds / 0.05f).toInt()) { sim.update(0.05f) }
    }

    private fun tap(x: Float, y: Float) {
        clock.advanceMillis(100)
        val pointer = nextPointer++
        sim.onPointerDown(pointer, Offset(x, y))
        sim.onPointerUp(pointer)
    }

    private fun tapTile(index: Int) = tap(sim.staticTileCenterX(index), sim.staticTileCenterY(index))

    private fun greenTiles(): List<Int> = (0 until sim.staticItemCount).filter { sim.voiceMatched[it] }

    @Test
    fun testVoiceGameIsOnlyForAgeTwoPlusInAlphabetsAndNumbers() {
        val voiceWorlds = setOf(
            WorldType.ENGLISH_ALPHABET, WorldType.BENGALI_ALPHABET,
            WorldType.ARABIC_ALPHABET, WorldType.BUBBLE_COUNT
        )
        for (world in WorldType.entries) {
            sim.worldType = world
            assertEquals("$world", world in voiceWorlds, sim.isVoiceGame)
            assertEquals("$world", world in voiceWorlds, sim.wantsMicrophone)
        }
        for (mode in listOf(AgeMode.INFANT_6_12M, AgeMode.TODDLER_12_24M)) {
            sim.ageMode = mode
            for (world in WorldType.entries) {
                sim.worldType = world
                assertFalse("$mode $world", sim.isVoiceGame)
                assertFalse("$mode $world", sim.wantsMicrophone)
            }
        }
    }

    @Test
    fun testEveryLetterOrNumberIsShownAsAChartAndNothingFloats() {
        assertEquals(DisplayMode.FLOATING, sim.displayMode)
        val expected = mapOf(
            WorldType.ENGLISH_ALPHABET to 26, WorldType.BENGALI_ALPHABET to 50,
            WorldType.ARABIC_ALPHABET to 28, WorldType.BUBBLE_COUNT to 10
        )
        for ((world, count) in expected) {
            play(world)
            run(10f)
            assertTrue("$world", sim.isStaticDisplay)
            assertEquals("$world", count, sim.staticItemCount)
            assertTrue("$world has no bubbles", sim.bubbles.none { it.active })
        }
        assertEquals((0..9).map { it.toString() }, (0 until 10).map { sim.staticGlyph(it) })

        play(WorldType.COLOR_RAIN)
        assertFalse("Colors keep the parent's display choice", sim.isStaticDisplay)
    }

    @Test
    fun testSayingALetterTurnsItGreenAndScoresOnce() {
        play(WorldType.ENGLISH_ALPHABET)
        assertEquals(0, sim.voiceScore)

        assertEquals(1, sim.onSpeechHeard(listOf("bee")))
        assertEquals(listOf(1), greenTiles())
        assertEquals(1, sim.voiceScore)
        assertEquals("B", sim.activeBannerWord)

        assertEquals("Saying it again scores nothing", 0, sim.onSpeechHeard(listOf("B")))
        assertEquals(1, sim.voiceScore)

        assertEquals(0, sim.onSpeechHeard(listOf("what a lovely day today")))
        assertEquals(1, sim.voiceScore)
    }

    @Test
    fun testSeveralLettersInOneBreathAllTurnGreen() {
        play(WorldType.ENGLISH_ALPHABET)
        assertEquals(3, sim.onSpeechHeard(listOf("A B C")))
        assertEquals(listOf(0, 1, 2), greenTiles())
        assertEquals("One new letter among known ones", 1, sim.onSpeechHeard(listOf("ABCD")))
        assertEquals(4, sim.voiceScore)
    }

    @Test
    fun testSayingNumbersTurnsThemGreen() {
        play(WorldType.BUBBLE_COUNT)
        assertEquals(1, sim.onSpeechHeard(listOf("three")))
        assertEquals(2, sim.onSpeechHeard(listOf("1 2")))
        assertEquals(listOf(1, 2, 3), greenTiles())
        assertEquals(0, sim.onSpeechHeard(listOf("bee")))
    }

    @Test
    fun testBengaliAndArabicLettersAreHeardInTheirOwnLanguage() {
        play(WorldType.BENGALI_ALPHABET)
        assertEquals("bn-BD", sim.voiceLanguageTag)
        assertEquals(1, sim.onSpeechHeard(listOf("ক")))
        assertEquals(listOf(Alphabets.bengali.indexOfFirst { it.glyph == "ক" }), greenTiles())
        assertEquals(0, sim.onSpeechHeard(listOf("bee")))

        play(WorldType.ARABIC_ALPHABET)
        assertEquals("ar-SA", sim.voiceLanguageTag)
        assertEquals(1, sim.onSpeechHeard(listOf("باء")))
        assertEquals(listOf(1), greenTiles())

        play(WorldType.ENGLISH_ALPHABET)
        assertEquals("en-US", sim.voiceLanguageTag)
        play(WorldType.BUBBLE_COUNT)
        assertEquals("en-US", sim.voiceLanguageTag)
    }

    @Test
    fun testTappingATileSaysItButDoesNotScore() {
        play(WorldType.ENGLISH_ALPHABET)
        tapTile(2)
        assertEquals(listOf("C"), wordSpeaker.spokenGlyphs)
        assertEquals(0, sim.voiceScore)
        assertTrue(greenTiles().isEmpty())

        play(WorldType.BUBBLE_COUNT)
        tapTile(3)
        assertTrue(wordSpeaker.spokenWords.contains("Three!"))
        assertEquals(0, sim.voiceScore)
    }

    @Test
    fun testARoundStartsBySayingWhatToDo() {
        play(WorldType.ENGLISH_ALPHABET)
        assertEquals("Say the letters!", wordSpeaker.spokenWords.last())
        assertEquals(listOf("en-US"), wordSpeaker.spokenLanguageTags.last())

        play(WorldType.BUBBLE_COUNT)
        assertEquals("Say the numbers!", wordSpeaker.spokenWords.last())
        assertEquals("Say the numbers!", sim.activeBannerWord)
    }

    @Test
    fun testTimeLimitEndsTheRoundAndReportsTheScore() {
        sim.voiceTimeLimitSeconds = 60
        play(WorldType.ENGLISH_ALPHABET)
        assertEquals(60f, sim.voiceTimeLeft, 0.1f)
        sim.onSpeechHeard(listOf("A"))

        run(58f)
        assertFalse(sim.isVoiceRoundOver)
        assertTrue(sim.voiceTimeLeft in 0.5f..3f)

        run(3f)
        assertTrue(sim.isVoiceRoundOver)
        assertFalse("The microphone is released", sim.wantsMicrophone)
        assertEquals("Great job! 1 out of 26.", wordSpeaker.spokenWords.last())
        assertEquals("Nothing more is scored after the round", 0, sim.onSpeechHeard(listOf("B")))
        assertEquals(1, sim.voiceScore)
    }

    @Test
    fun testWithoutATimeLimitTheRoundLastsUntilEverythingIsSaid() {
        play(WorldType.BUBBLE_COUNT)
        run(600f)
        assertFalse(sim.isVoiceRoundOver)

        assertEquals(9, sim.onSpeechHeard(listOf("0 1 2 3 4 5 6 7 8")))
        assertFalse(sim.isVoiceRoundOver)
        assertEquals(1, sim.onSpeechHeard(listOf("nine")))
        assertTrue(sim.isVoiceRoundOver)
        assertEquals(10, sim.voiceScore)
        assertEquals("Wonderful! You said all 10!", wordSpeaker.spokenWords.last())
    }

    @Test
    fun testTimeUpWithNothingSaidInvitesAnotherTry() {
        sim.voiceTimeLimitSeconds = 60
        play(WorldType.ENGLISH_ALPHABET)
        run(61f)
        assertTrue(sim.isVoiceRoundOver)
        assertEquals("Time is up. Let's try again!", wordSpeaker.spokenWords.last())
    }

    @Test
    fun testATapStartsANewRoundButNotStraightAway() {
        sim.voiceTimeLimitSeconds = 60
        play(WorldType.ENGLISH_ALPHABET)
        sim.onSpeechHeard(listOf("A B"))
        var steps = 0
        while (!sim.isVoiceRoundOver && steps++ < 2000) sim.update(0.05f)
        assertTrue(sim.isVoiceRoundOver)
        val spokenBefore = wordSpeaker.spokenGlyphs.size

        // A hand still on the screen as the round ends must not wipe the score
        run(0.5f)
        tapTile(5)
        assertTrue(sim.isVoiceRoundOver)
        assertEquals(2, sim.voiceScore)
        assertEquals("The tap does not speak a tile", spokenBefore, wordSpeaker.spokenGlyphs.size)

        run(GameSimulation.VOICE_RESTART_DELAY_SECONDS)
        tapTile(5)
        assertFalse(sim.isVoiceRoundOver)
        assertEquals(0, sim.voiceScore)
        assertTrue(greenTiles().isEmpty())
        assertEquals(60f, sim.voiceTimeLeft, 0.1f)
        assertTrue(sim.wantsMicrophone)
        assertEquals("Say the letters!", wordSpeaker.spokenWords.last())
    }

    @Test
    fun testTheTimerWaitsWhileTheGameCannotHear() {
        sim.voiceTimeLimitSeconds = 60
        play(WorldType.ENGLISH_ALPHABET)
        for (status in VoiceInputStatus.entries.filter { !it.canHear }) {
            sim.voiceStatus = status
            run(120f)
            assertFalse("$status", sim.isVoiceRoundOver)
            assertEquals("$status", 60f, sim.voiceTimeLeft, 0.1f)
        }

        sim.voiceStatus = VoiceInputStatus.LISTENING
        run(61f)
        assertTrue(sim.isVoiceRoundOver)
    }

    @Test
    fun testChangingTheTimeLimitStartsAFreshRound() {
        play(WorldType.ENGLISH_ALPHABET)
        sim.onSpeechHeard(listOf("A"))
        sim.voiceTimeLimitSeconds = 120
        assertEquals(0, sim.voiceScore)
        assertEquals(120f, sim.voiceTimeLeft, 0.1f)
    }

    @Test
    fun testEachWorldHasItsOwnRound() {
        play(WorldType.ENGLISH_ALPHABET)
        sim.onSpeechHeard(listOf("A B C"))
        play(WorldType.BUBBLE_COUNT)
        assertEquals(0, sim.voiceScore)
        assertTrue(greenTiles().isEmpty())
        play(WorldType.ENGLISH_ALPHABET)
        assertEquals(0, sim.voiceScore)
    }

    @Test
    fun testBackgroundMusicStopsWhileTheMicrophoneListens() {
        assertFalse(notePlayer.musicSuspended)
        play(WorldType.ENGLISH_ALPHABET)
        assertTrue(notePlayer.musicSuspended)

        play(WorldType.ANIMAL_CHOIR)
        assertFalse(notePlayer.musicSuspended)

        play(WorldType.BUBBLE_COUNT)
        assertTrue(notePlayer.musicSuspended)
        sim.ageMode = AgeMode.TODDLER_12_24M
        assertFalse(notePlayer.musicSuspended)

        sim.sessionPhase = SessionPhase.COMPLETED
        assertTrue(notePlayer.musicSuspended)
    }

    @Test
    fun testTheMicrophoneIsReleasedWhenTheSessionEnds() {
        play(WorldType.ENGLISH_ALPHABET)
        assertTrue(sim.wantsMicrophone)
        sim.sessionPhase = SessionPhase.COMPLETED
        assertFalse(sim.wantsMicrophone)
        assertEquals(0, sim.onSpeechHeard(listOf("A")))
    }

    @Test
    fun testSwitchingAgeModeSwapsBetweenBubblesAndTheSayItChart() {
        sim.ageMode = AgeMode.TODDLER_12_24M
        play(WorldType.ENGLISH_ALPHABET)
        run(5f)
        assertTrue(sim.bubbles.any { it.active })
        assertFalse(sim.isStaticDisplay)

        sim.ageMode = AgeMode.PRESCHOOL_2_PLUS
        assertTrue(sim.isStaticDisplay)
        assertTrue(sim.bubbles.none { it.active })
        assertEquals(0, sim.onSpeechHeard(listOf("hello")))
        assertEquals(1, sim.onSpeechHeard(listOf("A")))

        sim.ageMode = AgeMode.TODDLER_12_24M
        assertFalse(sim.isStaticDisplay)
        assertEquals("Speech does nothing outside the say-it game", 0, sim.onSpeechHeard(listOf("B")))
        run(5f)
        assertTrue(sim.bubbles.any { it.active })
        assertEquals("A", sim.bubbles.first { it.active }.label)
    }

    @Test
    fun testAutoRotateWaitsForTheRoundToEnd() {
        sim.isAutoRotateEnabled = true
        sim.voiceTimeLimitSeconds = 60
        play(WorldType.ENGLISH_ALPHABET)

        run(59f)
        assertEquals(WorldType.ENGLISH_ALPHABET, sim.worldType)
        run(2f)
        assertTrue(sim.isVoiceRoundOver)
        run(40f)
        assertEquals("The score stays up for a while", WorldType.ENGLISH_ALPHABET, sim.worldType)
        run(6f)
        assertEquals(WorldType.BENGALI_ALPHABET, sim.worldType)
    }

    @Test
    fun testFirstRunTutorialAsksTheChildToSpeakAndASpokenLetterCompletesIt() {
        sim.isTutorialEnabled = true
        play(WorldType.ENGLISH_ALPHABET)
        sim.configureTutorial(emptySet())
        run(2f)
        assertTrue(sim.isTutorialActive)
        assertTrue(wordSpeaker.spokenWords.contains("Say the letters!"))

        sim.onSpeechHeard(listOf("A"))
        assertEquals(TutorialStage.CELEBRATING, sim.tutorialStage)
    }

    @Test
    fun testAgeTwoPlusSpeaksVocabularyLikeTheToddlerMode() {
        play(WorldType.ANIMAL_CHOIR)
        tap(sim.animals[0].normX * sim.canvasWidth, sim.animals[0].normY * sim.canvasHeight)
        assertTrue(wordSpeaker.spokenWords.contains("Cow"))
    }
}
