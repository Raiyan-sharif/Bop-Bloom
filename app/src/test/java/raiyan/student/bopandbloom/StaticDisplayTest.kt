package raiyan.student.bopandbloom

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.model.AgeMode
import raiyan.student.bopandbloom.model.Alphabets
import raiyan.student.bopandbloom.model.DisplayMode
import raiyan.student.bopandbloom.model.DropColor
import raiyan.student.bopandbloom.model.WorldType

class StaticDisplayTest {

    private lateinit var notePlayer: FakeNotePlayer
    private lateinit var wordSpeaker: FakeWordSpeaker
    private lateinit var clock: FakeGameClock
    private lateinit var sim: GameSimulation
    private var nextPointer = 1L

    private val staticWorlds = mapOf(
        WorldType.ENGLISH_ALPHABET to 26,
        WorldType.BENGALI_ALPHABET to 50,
        WorldType.ARABIC_ALPHABET to 28,
        WorldType.COLOR_RAIN to DropColor.entries.size
    )

    @Before
    fun setUp() {
        notePlayer = FakeNotePlayer()
        wordSpeaker = FakeWordSpeaker()
        clock = FakeGameClock()
        sim = GameSimulation(notePlayer, wordSpeaker, clock)
        // A phone in landscape: 914 x 411 dp at density 2.625
        sim.canvasWidth = 2400f
        sim.canvasHeight = 1080f
        sim.density = 2.625f
    }

    private fun showAll(world: WorldType) {
        sim.displayMode = DisplayMode.STATIC
        sim.worldType = world
        sim.update(0.016f)
    }

    private fun tapTile(index: Int) {
        clock.advanceMillis(100)
        val pointer = nextPointer++
        sim.onPointerDown(pointer, Offset(sim.staticTileCenterX(index), sim.staticTileCenterY(index)))
        sim.onPointerUp(pointer)
    }

    @Test
    fun testShowAllOnlyAppliesToAlphabetsAndColors() {
        sim.displayMode = DisplayMode.STATIC
        for (world in WorldType.entries) {
            sim.worldType = world
            assertEquals("$world", world in staticWorlds.keys, sim.isStaticDisplay)
        }

        sim.displayMode = DisplayMode.FLOATING
        for (world in WorldType.entries) {
            sim.worldType = world
            assertFalse("$world must float in Floating mode", sim.isStaticDisplay)
        }
    }

    @Test
    fun testEveryItemFitsOnOneScreenBelowTheBannerWithoutOverlap() {
        for ((world, expectedCount) in staticWorlds) {
            showAll(world)
            assertEquals("$world item count", expectedCount, sim.staticItemCount)
            assertTrue("$world grid holds all items", sim.staticCols * sim.staticRows >= expectedCount)

            val centers = HashSet<Pair<Int, Int>>()
            for (i in 0 until expectedCount) {
                val cx = sim.staticTileCenterX(i)
                val cy = sim.staticTileCenterY(i)
                val halfW = sim.staticCellWidth / 2f
                val halfH = sim.staticCellHeight / 2f
                assertTrue("$world tile $i left edge", cx - halfW >= 0f)
                assertTrue("$world tile $i right edge", cx + halfW <= sim.canvasWidth)
                assertTrue("$world tile $i below banner band", cy - halfH >= sim.canvasHeight * 0.19f)
                assertTrue("$world tile $i bottom edge", cy + halfH <= sim.canvasHeight)
                assertTrue("$world tile $i has its own cell", centers.add(cx.toInt() to cy.toInt()))
                assertEquals("$world tile $i is hit at its center", i, sim.staticTileIndexAt(cx, cy))
            }
        }
    }

    @Test
    fun testTilesStayComfortablyTappableOnAPhone() {
        // Even the 50-letter Bengali chart keeps tiles at least 56 dp on a 914 x 411 dp phone
        for (world in staticWorlds.keys) {
            showAll(world)
            val minSideDp = minOf(sim.staticCellWidth, sim.staticCellHeight) / sim.density
            assertTrue("$world tile side $minSideDp dp", minSideDp >= 56f)
        }
    }

    @Test
    fun testTappingEachEnglishLetterSpeaksThatLetter() {
        showAll(WorldType.ENGLISH_ALPHABET)
        for (i in Alphabets.english.indices) tapTile(i)

        assertEquals(Alphabets.english.map { it.spoken }, wordSpeaker.spokenWords)
        assertTrue(wordSpeaker.spokenLanguageTags.all { it == listOf("en-US") })
    }

    @Test
    fun testBengaliAndArabicTilesSpeakInTheirNativeVoice() {
        showAll(WorldType.BENGALI_ALPHABET)
        for (i in Alphabets.bengali.indices) tapTile(i)
        assertEquals(Alphabets.bengali.map { it.spoken }, wordSpeaker.spokenWords)
        assertTrue(wordSpeaker.spokenLanguageTags.all { it.first() == "bn-BD" })

        wordSpeaker.spokenWords.clear()
        wordSpeaker.spokenLanguageTags.clear()
        showAll(WorldType.ARABIC_ALPHABET)
        for (i in Alphabets.arabic.indices) tapTile(i)
        assertEquals(Alphabets.arabic.map { it.spoken }, wordSpeaker.spokenWords)
        assertTrue(wordSpeaker.spokenLanguageTags.all { it.first() == "ar-SA" })
        assertTrue("Banner shows the glyph", sim.activeBannerWord.contains(Alphabets.arabic.last().glyph))
    }

    @Test
    fun testArabicChartReadsRightToLeftAndTheOthersLeftToRight() {
        showAll(WorldType.ARABIC_ALPHABET)
        assertTrue(sim.staticTileCenterX(0) > sim.staticTileCenterX(1))
        assertTrue("Alif starts on the right half", sim.staticTileCenterX(0) > sim.canvasWidth / 2f)

        showAll(WorldType.ENGLISH_ALPHABET)
        assertTrue(sim.staticTileCenterX(0) < sim.staticTileCenterX(1))
        showAll(WorldType.BENGALI_ALPHABET)
        assertTrue(sim.staticTileCenterX(0) < sim.staticTileCenterX(1))
    }

    @Test
    fun testEveryColorTileSpeaksItsNameEvenInInfantMode() {
        sim.ageMode = AgeMode.INFANT_6_12M
        showAll(WorldType.COLOR_RAIN)
        for (color in DropColor.entries) tapTile(color.ordinal)

        assertEquals(DropColor.entries.map { it.label }, wordSpeaker.spokenWords)
        assertEquals("Crimson", sim.activeBannerWord)
    }

    @Test
    fun testNothingFloatsWhileShowingAll() {
        for (world in staticWorlds.keys) {
            showAll(world)
            repeat(200) { sim.update(0.05f) }
            assertTrue("$world has no bubbles", sim.bubbles.none { it.active })
            assertTrue("$world has no raindrops", sim.raindrops.none { it.active })
        }
    }

    @Test
    fun testSwitchingDisplayModeClearsFloatingThingsAndFloatingStillWorks() {
        sim.worldType = WorldType.ENGLISH_ALPHABET
        repeat(60) { sim.update(0.05f) }
        assertTrue("Bubbles float in Floating mode", sim.bubbles.any { it.active })

        sim.displayMode = DisplayMode.STATIC
        assertTrue(sim.bubbles.none { it.active })

        sim.displayMode = DisplayMode.FLOATING
        repeat(60) { sim.update(0.05f) }
        assertTrue("Bubbles return in Floating mode", sim.bubbles.any { it.active })
        assertEquals("The alphabet restarts from A", "A", sim.bubbles.first { it.active }.label)
    }

    @Test
    fun testSlidingAFingerSpeaksEachTileOnceAsItIsEntered() {
        showAll(WorldType.ENGLISH_ALPHABET)
        val y = sim.staticTileCenterY(0)
        sim.onPointerDown(7L, Offset(sim.staticTileCenterX(0), y))

        clock.advanceMillis(100)
        sim.onPointerMove(7L, Offset(sim.staticTileCenterX(0) + 5f, y + 5f))
        assertEquals("Moving inside the same tile stays quiet", listOf("Ay"), wordSpeaker.spokenWords)

        clock.advanceMillis(100)
        sim.onPointerMove(7L, Offset(sim.staticTileCenterX(1), y))
        clock.advanceMillis(100)
        sim.onPointerMove(7L, Offset(sim.staticTileCenterX(2), y))
        assertEquals(listOf("Ay", "Bee", "Cee"), wordSpeaker.spokenWords)

        clock.advanceMillis(100)
        sim.onPointerUp(7L)
        sim.onPointerDown(7L, Offset(sim.staticTileCenterX(2), y))
        assertEquals("A new tap repeats the tile", listOf("Ay", "Bee", "Cee", "Cee"), wordSpeaker.spokenWords)
    }

    @Test
    fun testTouchingTheBannerBandAboveTheChartSpeaksNothing() {
        showAll(WorldType.ENGLISH_ALPHABET)
        sim.onPointerDown(1L, Offset(sim.canvasWidth / 2f, sim.canvasHeight * 0.05f))

        assertTrue(wordSpeaker.spokenWords.isEmpty())
        assertEquals("A free note still answers the touch", 1, notePlayer.playedNotes.size)
    }

    @Test
    fun testTouchBelowOrBesideTheChartSnapsToTheNearestTile() {
        showAll(WorldType.ENGLISH_ALPHABET)
        sim.onPointerDown(1L, Offset(1f, sim.staticTileCenterY(0)))
        assertEquals(listOf("Ay"), wordSpeaker.spokenWords)
    }

    @Test
    fun testTappedTilePopsThenSettles() {
        showAll(WorldType.ENGLISH_ALPHABET)
        tapTile(3)
        assertEquals(1f, sim.staticPress[3], 0f)
        assertEquals(0f, sim.staticPress[4], 0f)

        repeat(40) { sim.update(0.05f) }
        assertEquals(0f, sim.staticPress[3], 0f)
    }

    @Test
    fun testTutorialPointsAtTheFirstTileAndAsksForATap() {
        sim.isTutorialEnabled = true
        showAll(WorldType.ARABIC_ALPHABET)
        sim.configureTutorial(emptySet())
        repeat(40) { sim.update(0.05f) }

        assertTrue(sim.isTutorialActive && sim.hasTutorialTarget)
        assertEquals(sim.staticTileCenterX(0), sim.tutorialTargetX, 0.01f)
        assertEquals(sim.staticTileCenterY(0), sim.tutorialTargetY, 0.01f)
        assertTrue(wordSpeaker.spokenWords.contains("Tap a letter!"))

        sim.restartTutorials()
        sim.worldType = WorldType.COLOR_RAIN
        repeat(40) { sim.update(0.05f) }
        assertTrue(wordSpeaker.spokenWords.contains("Tap a color!"))
    }

    @Test
    fun testIdleTileAnimationIsPhotosensitivitySafe() {
        assertTrue(GameSimulation.STATIC_IDLE_WAVE_HZ < 3f)
    }

    @Test
    fun testColorsUseTheirStandardValuesAndAreAllDistinct() {
        val expected = mapOf(
            DropColor.RED to 0xFFFF0000, DropColor.ORANGE to 0xFFFFA500, DropColor.YELLOW to 0xFFFFFF00,
            DropColor.GREEN to 0xFF008000, DropColor.BLUE to 0xFF0000FF, DropColor.PURPLE to 0xFF800080,
            DropColor.PINK to 0xFFFFC0CB, DropColor.BLACK to 0xFF000000, DropColor.WHITE to 0xFFFFFFFF,
            DropColor.GRAY to 0xFF808080, DropColor.CYAN to 0xFF00FFFF, DropColor.MAGENTA to 0xFFFF00FF,
            DropColor.NAVY to 0xFF000080, DropColor.TEAL to 0xFF008080, DropColor.GOLD to 0xFFFFD700
        )
        for ((color, argb) in expected) {
            assertEquals("${color.label} value", argb.toInt(), color.color.toArgb())
        }

        assertTrue("At least 24 colors", DropColor.entries.size >= 24)
        assertEquals(DropColor.entries.size, DropColor.entries.map { it.label }.toSet().size)
        assertEquals(DropColor.entries.size, DropColor.entries.map { it.color.toArgb() }.toSet().size)
        assertTrue("Every color is fully opaque", DropColor.entries.all { it.color.alpha == 1f })
        assertTrue(DropColor.entries.size <= GameSimulation.MAX_STATIC_ITEMS)
        assertTrue(DropColor.entries.all { it.freqHz > 200f })
    }

    @Test
    fun testFloatingRaindropsUseTheFullColorSet() {
        sim.worldType = WorldType.COLOR_RAIN
        val seen = HashSet<DropColor>()
        repeat(6000) {
            sim.update(0.05f)
            sim.raindrops.filter { it.active }.forEach { seen.add(it.colorType) }
        }
        assertTrue("Saw ${seen.size} colors", seen.size > 20)
    }
}
