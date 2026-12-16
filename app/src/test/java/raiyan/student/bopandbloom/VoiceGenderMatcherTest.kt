package raiyan.student.bopandbloom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import raiyan.student.bopandbloom.model.VoiceGender
import raiyan.student.bopandbloom.speech.VoiceGenderMatcher

class VoiceGenderMatcherTest {

    private val labelledMale = "en-us-x-sfg#male_1-local"
    private val labelledFemale = "en-us-x-sfg#female_1-local"
    private val unlabelled = listOf("en-us-x-sfg-local", "bn-bd-x-ban-local", "en-US-language")

    // The en-US voices Google TTS exposes (local and network variants share a prefix)
    private val googleMaleUs = listOf("en-us-x-iol-local", "en-us-x-iom-local", "en-us-x-tpd-local", "en-us-x-iom-network")
    private val googleOtherUs = listOf(
        "en-us-x-iob-local", "en-us-x-iog-local", "en-us-x-sfg-local",
        "en-us-x-tpc-local", "en-us-x-tpf-local", "en-US-language"
    )

    private fun rank(names: List<String>, gender: VoiceGender): List<String> =
        names.sortedByDescending { VoiceGenderMatcher.matchScore(it, gender) }

    @Test
    fun testMeasuredGoogleMaleVoicesWinForMaleAndAreNeverChosenForFemale() {
        val all = (googleOtherUs + googleMaleUs).shuffled(java.util.Random(7))

        assertTrue(rank(all, VoiceGender.MALE).first() in googleMaleUs)
        assertEquals(googleMaleUs.toSet(), rank(all, VoiceGender.MALE).take(googleMaleUs.size).toSet())
        assertEquals(googleMaleUs.toSet(), rank(all, VoiceGender.FEMALE).takeLast(googleMaleUs.size).toSet())

        for (name in googleMaleUs) {
            assertEquals(1.0f, VoiceGenderMatcher.pitchFor(VoiceGender.MALE, name), 0f)
        }
        for (name in googleOtherUs) {
            assertFalse("$name is not a measured male voice", VoiceGenderMatcher.isMaleVoiceName(name))
        }
    }

    @Test
    fun testMaleIsOnlyDetectedFromAnExplicitLabel() {
        assertTrue(VoiceGenderMatcher.isMaleVoiceName(labelledMale))
        assertTrue(VoiceGenderMatcher.isMaleVoiceName("en-US-SMTm00"))
        assertTrue(VoiceGenderMatcher.isMaleVoiceName("Deep Man Voice"))

        assertFalse("'female' must never count as male", VoiceGenderMatcher.isMaleVoiceName(labelledFemale))
        assertFalse("'woman' must never count as male", VoiceGenderMatcher.isMaleVoiceName("Soft Woman Voice"))
        assertFalse(VoiceGenderMatcher.isMaleVoiceName("en-US-SMTf00"))
        for (name in unlabelled) {
            assertFalse("$name carries no gender label", VoiceGenderMatcher.isMaleVoiceName(name))
        }
    }

    @Test
    fun testMaleChoiceRanksLabelledMaleThenUnlabelledThenLabelledFemale() {
        val ranked = rank(listOf(labelledFemale, "bn-bd-x-ban-local", labelledMale), VoiceGender.MALE)
        assertEquals(listOf(labelledMale, "bn-bd-x-ban-local", labelledFemale), ranked)
    }

    @Test
    fun testFemaleChoiceRanksFemaleFirstAndLabelledMaleLast() {
        val ranked = rank(listOf(labelledMale, "bn-bd-x-ban-local", labelledFemale), VoiceGender.FEMALE)
        assertEquals(listOf(labelledFemale, "bn-bd-x-ban-local", labelledMale), ranked)
    }

    @Test
    fun testLabelledMaleVoiceIsNeverPreferredForFemaleEvenInAnAustralianLocale() {
        // "en-au" contains "-a", which the soft-female preference would otherwise accept
        val maleAu = "en-au-x-aub#male_1-local"
        assertEquals(0, VoiceGenderMatcher.matchScore(maleAu, VoiceGender.FEMALE))
        assertEquals(2, VoiceGenderMatcher.matchScore(maleAu, VoiceGender.MALE))
    }

    @Test
    fun testFemaleKeepsItsSoftPitchForEveryVoice() {
        for (name in unlabelled + labelledFemale + labelledMale) {
            assertEquals(1.22f, VoiceGenderMatcher.pitchFor(VoiceGender.FEMALE, name), 0f)
        }
        assertEquals(1.22f, VoiceGenderMatcher.pitchFor(VoiceGender.FEMALE, null), 0f)
    }

    @Test
    fun testMaleUsesNaturalPitchForARealMaleVoiceAndLowerPitchOtherwise() {
        assertEquals(1.0f, VoiceGenderMatcher.pitchFor(VoiceGender.MALE, labelledMale), 0f)

        for (name in unlabelled + labelledFemale) {
            assertEquals(0.85f, VoiceGenderMatcher.pitchFor(VoiceGender.MALE, name), 0f)
        }
        assertEquals("Engine default voice", 0.85f, VoiceGenderMatcher.pitchFor(VoiceGender.MALE, null), 0f)
    }

    @Test
    fun testMaleAlwaysSoundsLowerThanFemaleOnTheSameVoice() {
        for (name in unlabelled + labelledFemale + labelledMale) {
            assertTrue(
                VoiceGenderMatcher.pitchFor(VoiceGender.MALE, name) <
                    VoiceGenderMatcher.pitchFor(VoiceGender.FEMALE, name)
            )
        }
    }
}
