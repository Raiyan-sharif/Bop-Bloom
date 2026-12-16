package raiyan.student.bopandbloom.speech

import java.util.Locale

/**
 * Phonetically corrected traditional names for Bengali Vowels (স্বরবর্ণ) and Consonants in standard
 * Bangladeshi Bengali (Dhaka accent), with syllable stress support for clear child-paced learning.
 *
 * Provides accurate phonetic respellings for Bengali TTS voices (bn-BD / bn-IN) to prevent common
 * mispronunciations (e.g. "স্বরে" spoken as "sbo-re", "হ্রস্ব" as "hro-sbo"), accurate English TTS
 * phonetic approximations with stressed syllables, and SSML <phoneme> tags with IPA specifications.
 */
object BengaliPronunciationHelper {

    data class BengaliLetterEntry(
        val letter: String,
        val traditionalName: String,
        val ipa: String,
        val bnTtsRespelling: String,
        val enTtsRespelling: String
    )

    private val LETTER_MAP: Map<String, BengaliLetterEntry> = listOf(
        // Vowels (স্বরবর্ণ)
        BengaliLetterEntry("অ", "স্বরে অ", "ʃɔɾe ɔ", "শোরে অ", "shaw-ray aw"),
        BengaliLetterEntry("আ", "স্বরে আ", "ʃɔɾe a", "শোরে আ", "shaw-ray ah"),
        BengaliLetterEntry("ই", "হ্রস্ব ই", "ɾɔʃːo i", "রোশ্‌শো ই", "rosh-shaw ee"),
        BengaliLetterEntry("ঈ", "দীর্ঘ ঈ", "d̪iɾgʱo i", "দির্ঘো ঈ", "deer-gho ee"),
        BengaliLetterEntry("উ", "হ্রস্ব উ", "ɾɔʃːo u", "রোশ্‌শো উ", "rosh-shaw oo"),
        BengaliLetterEntry("ঊ", "দীর্ঘ ঊ", "d̪iɾgʱo u", "দির্ঘো ঊ", "deer-gho oo"),
        BengaliLetterEntry("ঋ", "ঋ", "ɾi", "রি", "ree"),
        BengaliLetterEntry("এ", "এ", "e", "এ", "ay"),
        BengaliLetterEntry("ঐ", "ঐ", "oi̯", "ওই", "oy"),
        BengaliLetterEntry("ও", "ও", "o", "ও", "OH"),
        BengaliLetterEntry("ঔ", "ঔ", "ou̯", "ওউ", "OH-oo"),

        // Consonants with common mispronunciations (Standard Bangladeshi Dhaka Accent)
        BengaliLetterEntry("ন", "দন্ত্য ন", "d̪ɔnt̪o nɔ", "দোন্তো নো", "dawn-toh naw"),
        BengaliLetterEntry("ণ", "মূর্ধন্য ণ", "muɾd̪ʱonːo nɔ", "মুর্ধোন্নো নো", "moor-dhon-noh naw"),
        BengaliLetterEntry("শ", "তালব্য শ", "t̪alobːo ʃɔ", "তালোব্বো শো", "tah-lob-boh shaw"),
        BengaliLetterEntry("ষ", "মূর্ধন্য ষ", "muɾd̪ʱonːo ʃɔ", "মুর্ধোন্নো শো", "moor-dhon-noh shaw"),
        BengaliLetterEntry("স", "দন্ত্য স", "d̪ɔnt̪o ʃɔ", "দোন্তো শো", "dawn-toh shaw"),
        BengaliLetterEntry("জ", "বর্গীয় জ", "bɔɾgio dʒɔ", "বোর্গিয়ো জো", "bor-gee-oh jaw"),
        BengaliLetterEntry("য", "অন্তঃস্থ য", "ɔnt̪ostʰo dʒɔ", "ওন্তোস্থো জো", "on-tos-thoh jaw"),
        BengaliLetterEntry("ড়", "ড-য়ে শূন্য ড়", "ɖɔe ʃunːo ɽɔ", "ডয়ে শুন্নো ড়", "daw-ay shoon-noh raw"),
        BengaliLetterEntry("ঢ", "ঢ-য়ে শূন্য ঢ়", "ɖʱɔe ʃunːo ɽʱɔ", "ঢয়ে শুন্নো ঢ়", "dhaw-ay shoon-noh rhaw"),
        BengaliLetterEntry("ৎ", "খণ্ড ত", "kʰɔnɖo t̪ɔ", "খন্‌ডো তো", "KHON-doh TAW"),
        BengaliLetterEntry("ং", "অনুস্বার", "onuʃːaɾ", "ওনুশ্‌শার", "oh-NOOSH-shar"),
        BengaliLetterEntry("ঃ", "বিসর্গ", "biʃɔɾgo", "বিশোর্‌গো", "bee-SHOR-goh"),
        BengaliLetterEntry("ঁ", "চন্দ্রবিন্দু", "tʃɔnd̪robind̪u", "চন্‌দ্রোবিন্‌দু", "CHON-droh-bin-doo")
    ).associateBy { it.letter }

    /**
     * Resolves the phonetically accurate TTS text to speak for [letterOrText] based on target [locale].
     *
     * - For Bengali locales (bn, bn-BD, bn-IN): returns the Bangladeshi Bengali TTS respelling.
     * - For English locales (en-US, en-GB, etc.): returns the English phonetic respelling with stressed syllables.
     * - If [letterOrText] is not in the letter table, returns [letterOrText] unchanged.
     */
    fun getSpeechText(letterOrText: String, locale: Locale): String {
        val entry = LETTER_MAP[letterOrText.trim()] ?: return letterOrText
        val lang = locale.language.lowercase()
        return if (lang == "bn") {
            entry.bnTtsRespelling
        } else {
            entry.enTtsRespelling
        }
    }

    /**
     * Generates an SSML <speak> payload with an IPA <phoneme> tag for engines that support SSML.
     */
    fun getSsmlPhonemeText(letterOrText: String): String {
        val entry = LETTER_MAP[letterOrText.trim()] ?: return letterOrText
        return "<speak><phoneme alphabet=\"ipa\" ph=\"${entry.ipa}\">${entry.traditionalName}</phoneme></speak>"
    }

    /**
     * Retrieves the [BengaliLetterEntry] for a given Bengali letter symbol, or null if unknown.
     */
    fun getEntry(letter: String): BengaliLetterEntry? = LETTER_MAP[letter.trim()]
}
