package raiyan.student.bopandbloom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import raiyan.student.bopandbloom.model.Alphabets
import raiyan.student.bopandbloom.model.WorldType
import raiyan.student.bopandbloom.speech.BengaliPronunciationHelper
import raiyan.student.bopandbloom.speech.SpokenForms
import raiyan.student.bopandbloom.speech.SpokenMatcher
import java.util.Locale

class SpokenMatcherTest {

    private val english = SpokenMatcher(SpokenForms.english)
    private val digits = SpokenMatcher(SpokenForms.digits)
    private val bengali = SpokenMatcher(SpokenForms.bengali)
    private val arabic = SpokenMatcher(SpokenForms.arabic)

    private fun englishHeard(vararg alternatives: String): String =
        english.match(alternatives.toList()).joinToString("") { Alphabets.english[it].glyph }

    private fun bengaliIndex(glyph: String) = Alphabets.bengali.indexOfFirst { it.glyph == glyph }
    private fun arabicIndex(glyph: String) = Alphabets.arabic.indexOfFirst { it.glyph == glyph }

    @Test
    fun testFormsCoverEveryItemOfEveryVoiceWorld() {
        assertEquals(26, SpokenForms.english.size)
        assertEquals(10, SpokenForms.digits.size)
        assertEquals(Alphabets.bengali.size, SpokenForms.bengali.size)
        assertEquals(Alphabets.arabic.size, SpokenForms.arabic.size)
        for (world in WorldType.entries) {
            assertEquals("$world", world.supportsVoiceGame, SpokenForms.forWorld(world) != null)
        }
    }

    @Test
    fun testEveryEnglishLetterIsMatchedByItsGlyphAndByTheNameTheAppSpeaks() {
        Alphabets.english.forEachIndexed { index, letter ->
            assertEquals(letter.glyph, listOf(index), english.match(listOf(letter.glyph)))
            assertEquals(letter.spoken, listOf(index), english.match(listOf(letter.spoken)))
        }
    }

    @Test
    fun testEnglishAndDigitFormsNeverPointAtTwoItems() {
        for ((matcher, forms) in listOf(english to SpokenForms.english, digits to SpokenForms.digits)) {
            forms.forEachIndexed { index, itemForms ->
                for (form in itemForms) {
                    assertEquals("'$form' must only mean item $index", listOf(index), matcher.itemsFor(form))
                }
            }
        }
    }

    @Test
    fun testWordsThatSoundLikeALetterCount() {
        assertEquals("B", englishHeard("bee"))
        assertEquals("C", englishHeard("see"))
        assertEquals("R", englishHeard("are"))
        assertEquals("U", englishHeard("you"))
        assertEquals("Y", englishHeard("Why?"))
        assertEquals("Z", englishHeard("zed"))
        assertEquals("W", englishHeard("double u"))
        assertEquals("W", englishHeard("Double-you."))
    }

    @Test
    fun testSeveralLettersInOneBreathAllCount() {
        assertEquals("ABC", englishHeard("A B C"))
        assertEquals("ABC", englishHeard("a, b, c."))
        assertEquals("ABC", englishHeard("ABC"))
        assertEquals("XYZ", englishHeard("ex why zee"))
        assertEquals("A", englishHeard("a a a"))
    }

    @Test
    fun testOneExtraWordIsAllowedButSentencesAreIgnored() {
        assertEquals("B", englishHeard("letter B"))
        assertEquals("B", englishHeard("B please"))

        assertEquals("", englishHeard("you are in the room"))
        assertEquals("", englishHeard("what a nice day"))
        assertEquals("", englishHeard("hello"))
        assertEquals("", englishHeard(""))
        assertEquals("", englishHeard("   "))
        assertEquals("Lower-case words are not spelled out", "", englishHeard("bad"))
    }

    @Test
    fun testARowOfNamesSurvivesOneMisheardWord() {
        assertEquals("ABC", englishHeard("a b see dog"))
        assertEquals(listOf(1, 2, 3), digits.match(listOf("one two hello three")))
        // Written by Google's recognizer for "ذال، راء، زاي، سين"
        assertEquals(
            listOf(arabicIndex("ر"), arabicIndex("ز"), arabicIndex("س")),
            arabic.match(listOf("بل راء زاي س", "بل راء زاي سين"))
        )

        assertEquals("Two names around a stray word could be talk", "", englishHeard("do you see"))
        assertEquals("Two stray words", "", englishHeard("a b see my dog"))
    }

    @Test
    fun testTheFirstGuessThatCountsIsUsedAndLaterGuessesAreNot() {
        assertEquals("B", englishHeard("hello there friend", "bee", "pea"))
        assertEquals("P", englishHeard("P", "B"))
        assertEquals("", englishHeard("hello there", "good morning everyone"))
    }

    @Test
    fun testDigitsBySpokenNameDigitAndSoundAlike() {
        assertEquals(listOf(5), digits.match(listOf("five")))
        assertEquals(listOf(5), digits.match(listOf("5")))
        assertEquals(listOf(0), digits.match(listOf("Zero!")))
        assertEquals(listOf(2), digits.match(listOf("too")))
        assertEquals(listOf(4), digits.match(listOf("for")))
        assertEquals(listOf(8), digits.match(listOf("ate")))
        assertEquals(listOf(7), digits.match(listOf("number seven")))
        assertEquals(listOf(1, 2, 3), digits.match(listOf("one two three")))
        assertEquals(listOf(1, 2, 3), digits.match(listOf("1 2 3")))
        assertEquals(listOf(1, 2, 3), digits.match(listOf("123")))
        assertEquals("Digits of any script", listOf(3), digits.match(listOf("٣")))
        assertEquals(listOf(3), digits.match(listOf("৩")))

        assertEquals(emptyList<Int>(), digits.match(listOf("seventy")))
        assertEquals(emptyList<Int>(), digits.match(listOf("bee")))
    }

    @Test
    fun testEveryBengaliLetterIsMatchedByItsGlyphAndByWhatTheAppSays() {
        val bengaliLocale = Locale.forLanguageTag("bn-BD")
        Alphabets.bengali.forEachIndexed { index, letter ->
            assertTrue("${letter.glyph} by glyph", index in bengali.itemsFor(letter.glyph))
            assertTrue("${letter.glyph} by spoken name", index in bengali.itemsFor(letter.spoken))
            if (BengaliPronunciationHelper.getEntry(letter.glyph) != null) {
                val said = BengaliPronunciationHelper.getSpeechText(letter.glyph, bengaliLocale)
                assertTrue("${letter.glyph} by '$said'", index in bengali.itemsFor(said))
            }
        }
    }

    @Test
    fun testBengaliNamesPickTheExactLetterAmongSoundAlikes() {
        assertEquals(listOf(bengaliIndex("অ")), bengali.match(listOf("স্বরে অ")))
        assertEquals(listOf(bengaliIndex("ই")), bengali.match(listOf("হ্রস্ব ই")))
        assertEquals(listOf(bengaliIndex("ঈ")), bengali.match(listOf("দীর্ঘ ঈ")))
        assertEquals(listOf(bengaliIndex("ন")), bengali.match(listOf("দন্ত্য ন")))
        assertEquals(listOf(bengaliIndex("ণ")), bengali.match(listOf("মূর্ধন্য ণ")))
        assertEquals(listOf(bengaliIndex("স")), bengali.match(listOf("দন্ত্য স।")))
        assertEquals(listOf(bengaliIndex("ৎ")), bengali.match(listOf("খণ্ড ত")))
    }

    @Test
    fun testBengaliLettersThatSoundAlikeAreAwardedInChartOrder() {
        val short = bengaliIndex("ই")
        val long = bengaliIndex("ঈ")
        assertEquals(listOf(short, long), bengali.itemsFor("ঈ"))

        assertEquals(listOf(short), bengali.match(listOf("ই")))
        assertEquals("The long one is said the same way", listOf(short), bengali.match(listOf("ঈ")))
        assertEquals(listOf(long), bengali.match(listOf("ই")) { it == short })
        assertEquals("Both already green", listOf(short), bengali.match(listOf("ই")) { true })
        assertEquals("Twice in one breath", listOf(short, long), bengali.match(listOf("ই ই")))

        val sha = listOf(bengaliIndex("শ"), bengaliIndex("ষ"), bengaliIndex("স"))
        assertEquals(sha, bengali.match(listOf("শ ষ স")))
        assertEquals(sha, bengali.match(listOf("শো শো শো")))
    }

    @Test
    fun testBengaliLettersMatchHoweverTheyAreEncoded() {
        val ka = bengaliIndex("ক")
        assertEquals(listOf(ka), bengali.match(listOf("ক।")))
        assertEquals(listOf(ka), bengali.match(listOf("\u200Cক\u200D")))
        assertEquals(listOf(ka, bengaliIndex("খ"), bengaliIndex("গ")), bengali.match(listOf("ক খ গ")))
        val ra = bengaliIndex("ড়")
        assertTrue(ra in bengali.itemsFor("\u09DC"))
        assertTrue(ra in bengali.itemsFor("\u09A1\u09BC"))
    }

    @Test
    fun testEveryArabicLetterIsMatchedByItsGlyphAndItsNameOnly() {
        Alphabets.arabic.forEachIndexed { index, letter ->
            assertEquals(letter.glyph, listOf(index), arabic.match(listOf(letter.glyph)))
            assertEquals(letter.spoken, listOf(index), arabic.match(listOf(letter.spoken)))
        }
        SpokenForms.arabic.forEachIndexed { index, forms ->
            for (form in forms) assertEquals("'$form'", listOf(index), arabic.itemsFor(form))
        }
    }

    @Test
    fun testArabicNamesMatchWithOrWithoutHamzaAndVowelMarks() {
        val baa = arabicIndex("ب")
        assertEquals(listOf(baa), arabic.match(listOf("با")))
        assertEquals(listOf(baa), arabic.match(listOf("بَاء")))
        assertEquals("Presentation form", listOf(baa), arabic.match(listOf("\uFE8F")))

        val alif = arabicIndex("ا")
        for (heard in listOf("ألف", "الف", "أَلِف", "أ")) {
            assertEquals(heard, listOf(alif), arabic.match(listOf(heard)))
        }
        assertEquals(listOf(arabicIndex("ز")), arabic.match(listOf("زين")))
        assertEquals(
            listOf(alif, baa, arabicIndex("ت")),
            arabic.match(listOf("ألف باء تاء"))
        )
    }

    /** Guesses written by Google's recognizer on the emulator for letters and numbers said aloud. */
    @Test
    fun testGuessesTheRecognizerActuallyWroteAreMatched() {
        assertEquals("ABCD", englishHeard("a b c d", "ABCD", "abcg"))
        assertEquals("IJKL", englishHeard("hi j k l", "i j k l"))
        assertEquals("B", englishHeard("b b", "b"))
        assertEquals("C", englishHeard("see see", "see", "c c", "cc"))
        assertEquals("K", englishHeard("cake cake", "k k", "cake", "k"))
        assertEquals("Q", englishHeard("q q", "QQ"))
        assertEquals("Y", englishHeard("why why"))

        assertEquals(listOf(1, 2, 3, 4), digits.match(listOf("1234", "123")))
        assertEquals(listOf(1), digits.match(listOf("11", "one one", "one")))
        assertEquals(listOf(0), digits.match(listOf("zero zero", "00", "zero")))
        assertEquals(listOf(3), digits.match(listOf("free free", "free")))
        assertEquals(listOf(6), digits.match(listOf("sex sex")))
        assertEquals(listOf(7), digits.match(listOf("7", "7 7", "77")))

        assertEquals(listOf(bengaliIndex("ক")), bengali.match(listOf("ক ক", "ক")))
        assertEquals(listOf(bengaliIndex("খ")), bengali.match(listOf("খো খো", "খোপ খোপ")))
        assertEquals(listOf(bengaliIndex("চ")), bengali.match(listOf("চক চক", "চক চ")))
        assertEquals(listOf(bengaliIndex("ম")), bengali.match(listOf("মৌ মৌ", "মৌ")))
        assertEquals(listOf(bengaliIndex("ব")), bengali.match(listOf("বউ বউ", "বউ")))

        assertEquals(listOf(arabicIndex("ا")), arabic.match(listOf("الف الف")))
        assertEquals(listOf(arabicIndex("ب")), arabic.match(listOf("ماء ماء", "باء ماء", "ماء باء")))
        assertEquals(listOf(arabicIndex("ز")), arabic.match(listOf("ازاي ازاي", "ازاي زي")))
        assertEquals(listOf(arabicIndex("ع")), arabic.match(listOf("عينه عينه", "عينه")))
        assertEquals(listOf(arabicIndex("ك")), arabic.match(listOf("كفن كف", "كفن كفن", "كف كف")))
        assertEquals(listOf(arabicIndex("ه")), arabic.match(listOf("ها ها")))
        assertEquals(listOf(arabicIndex("ي")), arabic.match(listOf("يا يا", "يا يا يا")))
    }

    @Test
    fun testANameOfSeveralWordsAlsoCountsWrittenAsOneWord() {
        assertEquals("W", englishHeard("doubleyou"))
        assertEquals("W", englishHeard("Double U"))
        for (glyph in listOf("শ", "ন", "ৎ")) {
            val names = SpokenForms.bengali[bengaliIndex(glyph)].map { SpokenMatcher.normalize(it) }.filter { ' ' in it }
            assertTrue("$glyph needs a name of several words", names.isNotEmpty())
            for (name in names) {
                val joined = name.replace(" ", "")
                assertTrue("$glyph as '$joined'", bengaliIndex(glyph) in bengali.itemsFor(joined))
            }
        }
    }

    @Test
    fun testNormalizeMakesTextComparable() {
        assertEquals("double u", SpokenMatcher.normalize("  Double-U!  "))
        assertEquals("الف", SpokenMatcher.normalize("أَلِف"))
        assertEquals("ক", SpokenMatcher.normalize("ক।"))
        assertEquals("123", SpokenMatcher.normalize("١٢٣"))
        assertEquals("", SpokenMatcher.normalize("?!"))
    }
}
