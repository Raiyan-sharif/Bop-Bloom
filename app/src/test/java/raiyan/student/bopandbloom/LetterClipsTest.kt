package raiyan.student.bopandbloom

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.model.Alphabets
import raiyan.student.bopandbloom.model.DisplayMode
import raiyan.student.bopandbloom.model.VoiceGender
import raiyan.student.bopandbloom.model.WorldType
import raiyan.student.bopandbloom.speech.BengaliPronunciationHelper
import raiyan.student.bopandbloom.speech.LetterClips
import raiyan.student.bopandbloom.speech.UnicodeLetters
import java.io.File

class LetterClipsTest {

    private val keyPattern = Regex("^u[0-9a-f]{4,6}(_u[0-9a-f]{4,6})*$")

    @Test
    fun testKeysAreTheLettersUnicodeCodePoints() {
        assertEquals("u0995", LetterClips.key("ক"))
        assertEquals("u0985", LetterClips.key("অ"))
        assertEquals("u0628", LetterClips.key("ب"))
        assertEquals("u0627", LetterClips.key("ا"))
        assertEquals("u0041", LetterClips.key("A"))
        assertEquals("u0985_u0982", LetterClips.key("অং"))
    }

    @Test
    fun testOneLetterHasOneKeyHoweverItIsEncoded() {
        // Bengali ড় precomposed (U+09DC) and decomposed (U+09A1 U+09BC)
        assertEquals("u09a1_u09bc", LetterClips.key("\u09DC"))
        assertEquals("u09a1_u09bc", LetterClips.key("\u09A1\u09BC"))
        // Arabic ب as isolated, initial, medial and final presentation forms
        for (form in listOf("\uFE8F", "\uFE91", "\uFE92", "\uFE90")) {
            assertEquals("u0628", LetterClips.key(form))
        }
        // Invisible joiners, direction marks, tatweel, the dotted circle and spaces are ignored
        assertEquals("u0983", LetterClips.key("\u25CC\u0983"))
        assertEquals("u0981", LetterClips.key("\u0981\u200D"))
        assertEquals("u0628", LetterClips.key("\u200F\u0640\u0628\u0640 "))
        assertEquals("u0995", LetterClips.key("\uFEFF ক\u200C"))
    }

    @Test
    fun testNormalizationLeavesOrdinaryLettersAlone() {
        for (letter in Alphabets.english + Alphabets.arabic) {
            assertEquals(letter.glyph, UnicodeLetters.normalize(letter.glyph))
        }
        assertEquals("ক", UnicodeLetters.normalize("ক"))
    }

    @Test
    fun testEveryAlphabetLetterHasItsOwnValidFileName() {
        for (alphabet in listOf(Alphabets.english, Alphabets.bengali, Alphabets.arabic)) {
            val keys = alphabet.map { LetterClips.key(it.glyph) }
            for (key in keys) assertTrue("'$key' is a valid file name", keyPattern.matches(key))
            assertEquals("File names are unique", alphabet.size, keys.toSet().size)
        }
    }

    @Test
    fun testRequestedVoiceRecordingIsPlayedAsRecorded() {
        val available = setOf("letters/bn/female/u0995.mp3", "letters/bn/male/u0995.mp3", "letters/bn/u0995.mp3")

        val female = LetterClips.resolve(available, "bn", "ক", VoiceGender.FEMALE)!!
        assertEquals("letters/bn/female/u0995.mp3", female.path)
        assertEquals(1f, female.pitch, 0f)

        val male = LetterClips.resolve(available, "bn", "ক", VoiceGender.MALE)!!
        assertEquals("letters/bn/male/u0995.mp3", male.path)
        assertEquals(1f, male.pitch, 0f)
    }

    @Test
    fun testSharedRecordingServesBothVoicesAndIsLoweredForMale() {
        val available = setOf("letters/ar/u0628.ogg")

        val female = LetterClips.resolve(available, "ar", "ب", VoiceGender.FEMALE)!!
        assertEquals("letters/ar/u0628.ogg", female.path)
        assertEquals(1f, female.pitch, 0f)

        val male = LetterClips.resolve(available, "ar", "ب", VoiceGender.MALE)!!
        assertEquals("letters/ar/u0628.ogg", male.path)
        assertTrue("Male is lower", male.pitch < 1f)
    }

    @Test
    fun testOtherVoiceRecordingIsUsedPitchShiftedWhenItIsTheOnlyOne() {
        val onlyFemale = setOf("letters/bn/female/u0995.wav")
        val male = LetterClips.resolve(onlyFemale, "bn", "ক", VoiceGender.MALE)!!
        assertEquals("letters/bn/female/u0995.wav", male.path)
        assertTrue(male.pitch < 1f)

        val onlyMale = setOf("letters/bn/male/u0995.wav")
        val female = LetterClips.resolve(onlyMale, "bn", "ক", VoiceGender.FEMALE)!!
        assertEquals("letters/bn/male/u0995.wav", female.path)
        assertTrue(female.pitch > 1f)
    }

    @Test
    fun testLetterWithoutAClipFallsBackToTheVoice() {
        val available = setOf("letters/bn/female/u0995.mp3")
        assertNull(LetterClips.resolve(available, "bn", "খ", VoiceGender.FEMALE))
        assertNull("Another language's clip is not used", LetterClips.resolve(available, "ar", "ক", VoiceGender.FEMALE))
        assertNull(LetterClips.resolve(emptySet(), "bn", "ক", VoiceGender.FEMALE))
        assertNull(LetterClips.resolve(available, "bn", " ", VoiceGender.FEMALE))
    }

    @Test
    fun testSupportedAudioFormats() {
        for (name in listOf("u0995.mp3", "u0995.ogg", "u0995.m4a", "u0995.wav", "U0995.MP3")) {
            assertTrue(name, LetterClips.isClipFile(name))
        }
        for (name in listOf("female", "u0995.txt", "u0995.flac", "README.md", "u0995")) {
            assertFalse(name, LetterClips.isClipFile(name))
        }
        val encoded = "ড়"
        val available = setOf("letters/bn/${LetterClips.key(encoded)}.m4a")
        assertEquals("letters/bn/u09a1_u09bc.m4a", LetterClips.resolve(available, "bn", "\u09DC", VoiceGender.FEMALE)?.path)
    }

    @Test
    fun testBubblesAndChartTilesSpeakThroughTheLetterClipPath() {
        val speaker = FakeWordSpeaker()
        val clock = FakeGameClock()
        val sim = GameSimulation(FakeNotePlayer(), speaker, clock)
        sim.canvasWidth = 2400f
        sim.canvasHeight = 1080f

        sim.worldType = WorldType.ARABIC_ALPHABET
        sim.bubbles[0].resetLabel(500f, 300f, 50f, 100f, 2, "ب", Color.Cyan, 0f)
        sim.onPointerDown(1L, Offset(500f, 300f))
        assertEquals(listOf("ب"), speaker.spokenGlyphs)

        sim.displayMode = DisplayMode.STATIC
        sim.worldType = WorldType.BENGALI_ALPHABET
        sim.update(0.016f)
        clock.advanceMillis(100)
        sim.onPointerDown(2L, Offset(sim.staticTileCenterX(11), sim.staticTileCenterY(11)))
        assertEquals(listOf("ب", "ক"), speaker.spokenGlyphs)
        assertEquals(listOf("bn-BD", "bn-IN", "bn"), speaker.spokenLanguageTags.last())
        assertEquals("ক", sim.activeBannerWord)
    }

    @Test
    fun testBengaliHelperSharesTheSameNormalization() {
        val precomposed = BengaliPronunciationHelper.getEntry("\u09DC")
        assertTrue("ড় is known to the helper", precomposed != null)
        assertEquals(precomposed, BengaliPronunciationHelper.getEntry("\u09A1\u09BC"))
        assertEquals("বিসর্গ", BengaliPronunciationHelper.getEntry("\u25CC\u0983")?.traditionalName)
    }

    @Test
    fun testFileListDocumentNamesEveryBengaliAndArabicClip() {
        val doc = File("../LETTER_CLIPS.md")
        assertTrue("LETTER_CLIPS.md must exist at the repository root", doc.exists())
        val text = doc.readText()
        for (letter in Alphabets.bengali + Alphabets.arabic) {
            val key = LetterClips.key(letter.glyph)
            assertTrue("LETTER_CLIPS.md must list ${letter.glyph} as $key", text.contains("`$key`"))
        }
    }
}
