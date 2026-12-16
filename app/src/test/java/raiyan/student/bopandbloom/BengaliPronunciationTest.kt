package raiyan.student.bopandbloom

import raiyan.student.bopandbloom.speech.BengaliPronunciationHelper
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class BengaliPronunciationTest {

    @Test
    fun testBengaliTtsVowelRespellings() {
        val bnLocale = Locale.forLanguageTag("bn-BD")

        assertEquals("শোরে অ", BengaliPronunciationHelper.getSpeechText("অ", bnLocale))
        assertEquals("শোরে আ", BengaliPronunciationHelper.getSpeechText("আ", bnLocale))
        assertEquals("রোশ্‌শো ই", BengaliPronunciationHelper.getSpeechText("ই", bnLocale))
        assertEquals("দির্ঘো ঈ", BengaliPronunciationHelper.getSpeechText("ঈ", bnLocale))
        assertEquals("রোশ্‌শো উ", BengaliPronunciationHelper.getSpeechText("উ", bnLocale))
        assertEquals("দির্ঘো ঊ", BengaliPronunciationHelper.getSpeechText("ঊ", bnLocale))
        assertEquals("রি", BengaliPronunciationHelper.getSpeechText("ঋ", bnLocale))
        assertEquals("এটি হলো এ", BengaliPronunciationHelper.getSpeechText("এ", bnLocale))
        assertEquals("ওই", BengaliPronunciationHelper.getSpeechText("ঐ", bnLocale))
        assertEquals("ও", BengaliPronunciationHelper.getSpeechText("ও", bnLocale))
        assertEquals("ওউ", BengaliPronunciationHelper.getSpeechText("ঔ", bnLocale))
    }

    @Test
    fun testBengaliTtsConsonantRespellingsStandardDhakaAccent() {
        val bnLocale = Locale.forLanguageTag("bn-BD")

        assertEquals("দোন্তো নো", BengaliPronunciationHelper.getSpeechText("ন", bnLocale))
        assertEquals("মুর্ধোন্নো নো", BengaliPronunciationHelper.getSpeechText("ণ", bnLocale))
        assertEquals("তালোব্বো শো", BengaliPronunciationHelper.getSpeechText("শ", bnLocale))
        assertEquals("মুর্ধোন্নো শো", BengaliPronunciationHelper.getSpeechText("ষ", bnLocale))
        assertEquals("দোন্তো শো", BengaliPronunciationHelper.getSpeechText("স", bnLocale))
        assertEquals("বোর্গিয়ো জো", BengaliPronunciationHelper.getSpeechText("জ", bnLocale))
        assertEquals("ওন্তোস্থো জো", BengaliPronunciationHelper.getSpeechText("য", bnLocale))
        assertEquals("ডয়ে শুন্নো ড়", BengaliPronunciationHelper.getSpeechText("ড়", bnLocale))
        assertEquals("ঢয়ে শুন্নো ঢ়", BengaliPronunciationHelper.getSpeechText("ঢ", bnLocale))
        assertEquals("খোন্‌ডো তো", BengaliPronunciationHelper.getSpeechText("ৎ", bnLocale))
        assertEquals("ওনুশ্‌শার", BengaliPronunciationHelper.getSpeechText("ং", bnLocale))
        assertEquals("বিশোর্‌গো", BengaliPronunciationHelper.getSpeechText("ঃ", bnLocale))
        assertEquals("চোন্‌দ্রোবিন্‌দু", BengaliPronunciationHelper.getSpeechText("ঁ", bnLocale))
    }

    @Test
    fun testEnglishTtsStressedPhoneticRespellings() {
        val enLocale = Locale.US

        assertEquals("shaw-ray aw", BengaliPronunciationHelper.getSpeechText("অ", enLocale))
        assertEquals("rosh-shaw ee", BengaliPronunciationHelper.getSpeechText("ই", enLocale))
        assertEquals("deer-gho ee", BengaliPronunciationHelper.getSpeechText("ঈ", enLocale))
        assertEquals("khon-do to", BengaliPronunciationHelper.getSpeechText("ৎ", enLocale))
        assertEquals("o-nush-shar", BengaliPronunciationHelper.getSpeechText("ং", enLocale))
        assertEquals("bi-shor-go", BengaliPronunciationHelper.getSpeechText("ঃ", enLocale))
        assertEquals("chon-dro-bin-du", BengaliPronunciationHelper.getSpeechText("ঁ", enLocale))
        assertEquals("OH", BengaliPronunciationHelper.getSpeechText("ও", enLocale))
        assertEquals("OH-oo", BengaliPronunciationHelper.getSpeechText("ঔ", enLocale))
    }

    @Test
    fun testSsmlPhonemeIpaTags() {
        val ssmlAw = BengaliPronunciationHelper.getSsmlPhonemeText("অ")
        assertEquals("<speak><phoneme alphabet=\"ipa\" ph=\"ʃɔɾe ɔ\">স্বরে অ</phoneme></speak>", ssmlAw)

        val ssmlNaw = BengaliPronunciationHelper.getSsmlPhonemeText("ন")
        assertEquals("<speak><phoneme alphabet=\"ipa\" ph=\"d̪ɔnt̪o nɔ\">দন্ত্য ন</phoneme></speak>", ssmlNaw)
    }
}
