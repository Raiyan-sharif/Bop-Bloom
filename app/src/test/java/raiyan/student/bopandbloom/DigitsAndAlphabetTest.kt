package raiyan.student.bopandbloom

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.model.AgeMode
import raiyan.student.bopandbloom.model.Alphabets
import raiyan.student.bopandbloom.model.WorldType

class DigitsAndAlphabetTest {

    private lateinit var wordSpeaker: FakeWordSpeaker
    private lateinit var clock: FakeGameClock
    private lateinit var sim: GameSimulation

    @Before
    fun setUp() {
        wordSpeaker = FakeWordSpeaker()
        clock = FakeGameClock()
        sim = GameSimulation(FakeNotePlayer(), wordSpeaker, clock)
        sim.canvasWidth = 1000f
        sim.canvasHeight = 600f
    }

    private fun collectSpawnedLabels(world: WorldType, spawns: Int): List<String> {
        sim.worldType = world
        val labels = mutableListOf<String>()
        val wasActive = BooleanArray(sim.bubbles.size)
        var guard = 0
        while (labels.size < spawns && guard++ < 100_000) {
            sim.update(0.05f)
            sim.bubbles.forEachIndexed { i, b ->
                if (b.active && !wasActive[i]) labels.add(b.label)
                wasActive[i] = b.active
            }
        }
        return labels
    }

    @Test
    fun testBubbleCountSpawnsEveryDigitFromZeroToNine() {
        val labels = collectSpawnedLabels(WorldType.BUBBLE_COUNT, 20)
        assertEquals((0..9).map { it.toString() }, labels.take(10))
        assertEquals("Digits wrap back to 0 after 9", "0", labels[10])
    }

    @Test
    fun testPoppingZeroAndNineSpeaksTheirNames() {
        sim.worldType = WorldType.BUBBLE_COUNT
        sim.bubbles[0].reset(500f, 300f, 50f, 100f, 0, Color.Cyan, 0f)
        sim.onPointerDown(1L, Offset(500f, 300f))
        clock.advanceMillis(100)
        sim.bubbles[1].reset(300f, 300f, 50f, 100f, 9, Color.Cyan, 0f)
        sim.onPointerDown(2L, Offset(300f, 300f))

        assertTrue(wordSpeaker.spokenWords.contains("Zero!"))
        assertTrue(wordSpeaker.spokenWords.contains("Nine!"))
    }

    @Test
    fun testAlphabetsAreComplete() {
        assertEquals(26, Alphabets.english.size)
        assertEquals(50, Alphabets.bengali.size)
        assertEquals(28, Alphabets.arabic.size)
        assertEquals("ا", Alphabets.arabic.first().glyph)
        assertEquals("ي", Alphabets.arabic.last().glyph)
        for (list in listOf(Alphabets.english, Alphabets.bengali, Alphabets.arabic)) {
            assertEquals("Glyphs must be unique", list.size, list.map { it.glyph }.toSet().size)
            assertTrue(list.all { it.glyph.isNotBlank() && it.spoken.isNotBlank() })
        }
    }

    @Test
    fun testEachAlphabetWorldCyclesThroughEveryLetter() {
        for (world in listOf(WorldType.ENGLISH_ALPHABET, WorldType.BENGALI_ALPHABET, WorldType.ARABIC_ALPHABET)) {
            val letters = Alphabets.forWorld(world)!!
            val labels = collectSpawnedLabels(world, letters.size)
            assertEquals("$world must spawn every letter in order", letters.map { it.glyph }, labels)
        }
    }

    @Test
    fun testArabicLetterIsSpokenByNameWithNativeVoiceEvenForInfants() {
        sim.ageMode = AgeMode.INFANT_6_12M
        sim.worldType = WorldType.ARABIC_ALPHABET
        sim.bubbles[0].resetLabel(500f, 300f, 50f, 100f, 2, "ب", Color.Cyan, 0f)
        sim.onPointerDown(1L, Offset(500f, 300f))

        assertEquals(listOf("باء"), wordSpeaker.spokenWords)
        assertEquals(listOf("ar-SA", "ar", "ar-EG"), wordSpeaker.spokenLanguageTags.single())
        assertTrue("Banner shows glyph and name", sim.activeBannerWord.contains("ب"))
    }

    @Test
    fun testBengaliLetterUsesBengaliVoice() {
        sim.worldType = WorldType.BENGALI_ALPHABET
        sim.bubbles[0].resetLabel(500f, 300f, 50f, 100f, 12, "ক", Color.Cyan, 0f)
        sim.onPointerDown(1L, Offset(500f, 300f))

        assertEquals(listOf("ক"), wordSpeaker.spokenWords)
        assertEquals("bn-BD", wordSpeaker.spokenLanguageTags.single().first())
    }

    @Test
    fun testEnglishLetterAndDigitsUseEnglishVoice() {
        sim.worldType = WorldType.ENGLISH_ALPHABET
        sim.bubbles[0].resetLabel(500f, 300f, 50f, 100f, 2, "B", Color.Cyan, 0f)
        sim.onPointerDown(1L, Offset(500f, 300f))
        assertEquals(listOf("Bee"), wordSpeaker.spokenWords)
        assertEquals(listOf("en-US"), wordSpeaker.spokenLanguageTags.single())
    }

    @Test
    fun testSettingSameWorldKeepsBubblesAndNewWorldClearsThem() {
        sim.worldType = WorldType.BUBBLE_COUNT
        sim.bubbles[0].reset(500f, 300f, 50f, 100f, 4, Color.Cyan, 0f)

        sim.worldType = WorldType.BUBBLE_COUNT
        assertTrue("Re-applying the same world must not clear bubbles", sim.bubbles[0].active)

        sim.worldType = WorldType.ARABIC_ALPHABET
        assertFalse("Switching world clears leftover bubbles", sim.bubbles[0].active)
    }
}
