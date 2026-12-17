package raiyan.student.bopandbloom.speech

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale

/**
 * Speaks traditional Bengali letter names (standard Bangladeshi Bengali, Dhaka accent).
 *
 * Order of preference when speaking a letter:
 *  1. A bundled audio clip in res/raw (most reliable: exact pronunciation every time).
 *  2. A Bengali TTS voice (bn-BD, then bn-IN) reading a phonetic respelling.
 *  3. An English TTS voice reading an English respelling (last resort).
 *
 * Note: Android's built-in TTS engines (Google, Samsung) generally ignore SSML <phoneme> tags,
 * so [getSsmlPhonemeText] is only useful for cloud engines (Google Cloud TTS, Azure, etc.).
 */
object BengaliPronunciationHelper {

    data class BengaliLetterEntry(
        val letter: String,
        val traditionalName: String,
        val ipa: String,
        val bnTtsRespelling: String,
        val enTtsRespelling: String,
        /** File name (without extension) of an optional clip in res/raw, e.g. res/raw/khondo_to.mp3 */
        val audioRes: String
    )

    private const val TAG = "BengaliTTS"

    /**
     * Cleans a letter before lookup with the app-wide [UnicodeLetters] normalization, which also
     * removes characters that UIs often add around signs like ঃ and ঁ so they display (dotted
     * circle ◌, zero-width joiners, BOM, spaces). Without this, "◌ঃ" or "ঁ‍" would not match,
     * and TTS would be handed a bare sign, which it reads as silence.
     */
    private fun norm(s: String): String = UnicodeLetters.normalize(s)

    private fun codePoints(s: String): String =
        s.codePoints().toArray().joinToString(" ") { "U+%04X".format(it) }

    // Bengali respellings use plain conjuncts (no ZWNJ), which some engines mishandle.
    // English respellings are lowercase: engines may spell out ALL-CAPS words letter by letter.
    private val BASE_ENTRIES: List<BengaliLetterEntry> = listOf(
        // Vowels (স্বরবর্ণ)
        BengaliLetterEntry("অ", "স্বরে অ", "ʃɔɾe ɔ", "শোরে অ", "shaw-ray aw", "shore_o"),
        BengaliLetterEntry("আ", "স্বরে আ", "ʃɔɾe a", "শোরে আ", "shaw-ray ah", "shore_a"),
        BengaliLetterEntry("ই", "হ্রস্ব ই", "ɾɔʃːo i", "রোশশো ই", "rosh-shaw ee", "roshsho_i"),
        BengaliLetterEntry("ঈ", "দীর্ঘ ঈ", "d̪iɾgʱo i", "দির্ঘো ঈ", "deer-gho ee", "dirgho_i"),
        BengaliLetterEntry("উ", "হ্রস্ব উ", "ɾɔʃːo u", "রোশশো উ", "rosh-shaw oo", "roshsho_u"),
        BengaliLetterEntry("ঊ", "দীর্ঘ ঊ", "d̪iɾgʱo u", "দির্ঘো ঊ", "deer-gho oo", "dirgho_u"),
        BengaliLetterEntry("ঋ", "ঋ", "ɾi", "রি", "ree", "ri"),
        BengaliLetterEntry("এ", "এ", "e", "এটি হলো এ", "eh", "e"),
        BengaliLetterEntry("ঐ", "ঐ", "oi̯", "ওই", "oy", "oi"),
        BengaliLetterEntry("ও", "ও", "o", "ও", "oo", "o"),
        BengaliLetterEntry("ঔ", "ঔ", "ou̯", "এটি হলো ওউ", "ow", "ou"),

        // Consonants whose names are commonly mispronounced
        BengaliLetterEntry("ঙ", "উঙো", "uŋo", "উম্মো", "ummoo", "ungo"),
        BengaliLetterEntry("ঞ", "ইঞ", "ino", "নিয়ো", "nee-yo", "niyo"),
        BengaliLetterEntry("ন", "দন্ত্য ন", "d̪ɔnt̪o nɔ", "দোন্তো নো", "dawn-toh naw", "donto_no"),
        BengaliLetterEntry("ণ", "মূর্ধন্য ণ", "muɾd̪ʱonːo nɔ", "মুর্ধোন্নো নো", "moor-dhon-noh naw", "murdhonno_no"),
        BengaliLetterEntry("শ", "তালব্য শ", "t̪alobːo ʃɔ", "তালোব্বো শো", "tah-lob-boh shaw", "talobbo_sho"),
        BengaliLetterEntry("ষ", "মূর্ধন্য ষ", "muɾd̪ʱonːo ʃɔ", "মুর্ধোন্নো শো", "moor-dhon-noh shaw", "murdhonno_sho"),
        BengaliLetterEntry("স", "দন্ত্য স", "d̪ɔnt̪o ʃɔ", "দোন্তো শো", "dawn-toh shaw", "donto_sho"),
        BengaliLetterEntry("জ", "বর্গীয় জ", "bɔɾgio dʒɔ", "বোর্গিয়ো জো", "bor-gee-oh jaw", "borgio_jo"),
        BengaliLetterEntry("য", "অন্তঃস্থ য", "ɔnt̪ostʰo dʒɔ", "ওন্তোস্থো জো", "on-tos-thoh jaw", "ontostho_jo"),
        BengaliLetterEntry("ড়", "ড-য়ে শূন্য ড়", "ɖɔe ʃunːo ɽɔ", "ডয়ে শুন্নো ড়", "daw-ay shoon-noh raw", "doe_shunno_ro"),
        BengaliLetterEntry("ঢ়", "ঢ-য়ে শূন্য ঢ়", "ɖʱɔe ʃunːo ɽʱɔ", "ঢয়ে শুন্নো ঢ়", "dhaw-ay shoon-noh rhaw", "dhoe_shunno_rho"),
        BengaliLetterEntry("ৎ", "খণ্ড ত", "kʰɔnɖo t̪ɔ", "খোন্ডো তো", "khon-doh taw", "khondo_to"),
        BengaliLetterEntry("ং", "অনুস্বার", "onuʃːaɾ", "ওনুশশার", "oh-noosh-shar", "onushshar"),
        BengaliLetterEntry("ঃ", "বিসর্গ", "biʃɔɾgo", "বিশোর্গো", "bee-shor-goh", "bishorgo"),
        BengaliLetterEntry("ঁ", "চন্দ্রবিন্দু", "tʃɔnd̪robind̪u", "চোন্দ্রোবিন্দু", "chon-droh-bin-doo", "chondrobindu"),

        // Combined forms as displayed in alphabet sets (e.g. অং, অঃ, অঁ, অৎ)
        BengaliLetterEntry("অৎ", "খণ্ড ত", "kʰɔnɖo t̪ɔ", "খোন্ডো তো", "khon-doh taw", "khondo_to"),
        BengaliLetterEntry("অং", "অনুস্বার", "onuʃːaɾ", "ওনুশশার", "oh-noosh-shar", "onushshar"),
        BengaliLetterEntry("অঃ", "বিসর্গ", "biʃɔɾgo", "বিশোর্গো", "bee-shor-goh", "bishorgo"),
        BengaliLetterEntry("অঁ", "চন্দ্রবিন্দু", "tʃɔnd̪robind̪u", "চোন্দ্রোবিন্দু", "chon-droh-bin-doo", "chondrobindu")
    )

    private val LETTER_MAP: Map<String, BengaliLetterEntry> = BASE_ENTRIES.associateBy { norm(it.letter) }

    fun getEntry(letter: String): BengaliLetterEntry? = LETTER_MAP[norm(letter)]

    /**
     * Alternative Bengali spellings for letters that TTS engines often get wrong.
     * The FIRST item in each list is what the app speaks. To choose the best one for your
     * device's voice, call [testCandidates] for a letter, listen, and move the one that
     * sounds right to the front of its list.
     *
     * - Real dictionary words (অনুস্বার, বিসর্গ, চন্দ্রবিন্দু) are tried first, because the
     *   engine already knows how to say them; respellings are invented words it has to guess.
     * - No spaces, hyphens or ্‌ inside a word: each of those can make the engine pause mid-word.
     */
    private val BN_CANDIDATES: Map<String, List<String>> = mapOf(
        "ং" to listOf("অনুস্বার", "ওনুশশার", "ওনুশশর", "অনুশ্বার"),
        "অং" to listOf("অনুস্বার", "ওনুশশার", "ওনুশশর", "অনুশ্বার"),
        "ঃ" to listOf("বিসর্গ", "বিশর্গো", "বিসর্গো", "বিশোরগো"),
        "অঃ" to listOf("বিসর্গ", "বিশর্গো", "বিসর্গো", "বিশোরগো"),
        "ঁ" to listOf("চন্দ্রবিন্দু", "চন্দ্রোবিন্দু", "চোন্দ্রোবিন্দু", "চনদ্রোবিনদু"),
        "অঁ" to listOf("চন্দ্রবিন্দু", "চন্দ্রোবিন্দু", "চোন্দ্রোবিন্দু", "চনদ্রোবিনদু"),
        "ৎ" to listOf("খণ্ড ত", "খোন্ডো তো", "খন্ড ত"),
        "অৎ" to listOf("খণ্ড ত", "খোন্ডো তো", "খন্ড ত"),
        "এ" to listOf("এএ", "এটি হলো এ", "এএ", "এহ"),
        "ও" to listOf("ওও", "এটি হলো ও"),
        "ঔ" to listOf("ওউ", "এটি হলো ঔ", "ঔউ", "ওউ"),
        "ঙ" to listOf("উম্মো", "উম্মা", "উঙ", "উম্মো"),
        "ঞ" to listOf("নিয়ো", "নিও", "ইয়ো", "ইঞ")
    ).mapKeys { norm(it.key) }

    /**
     * Text to hand to TTS for [letterOrText]. Bengali locales get the Bengali spelling
     * (ending in a danda so the engine treats it as a complete utterance); anything else gets
     * the English respelling. Unknown input is returned unchanged.
     */
    fun getSpeechText(letterOrText: String, locale: Locale): String {
        val entry = getEntry(letterOrText)
        if (entry == null) {
            Log.w(TAG, "No entry for '$letterOrText' [${codePoints(letterOrText)}]; speaking it unchanged")
            return letterOrText
        }
        return if (locale.language.lowercase() == "bn") {
            val text = BN_CANDIDATES[norm(entry.letter)]?.first() ?: entry.bnTtsRespelling
            "$text।"
        } else entry.enTtsRespelling
    }

    /**
     * Debug helper: speaks every candidate spelling for [letter], each preceded by its number
     * ("এক", "দুই", ...) with a short silence between, so you can hear which one is right.
     * Call after [configureBengaliVoice] has returned a non-null locale.
     */
    fun testCandidates(tts: TextToSpeech, letter: String) {
        val candidates = BN_CANDIDATES[norm(letter)] ?: return
        val numbers = listOf("এক", "দুই", "তিন", "চার", "পাঁচ", "ছয়")
        tts.setSpeechRate(1.1f)
        tts.stop()
        candidates.forEachIndexed { i, text ->
            tts.speak("${numbers.getOrElse(i) { "${i + 1}" }}।", TextToSpeech.QUEUE_ADD, null, "num_$i")
            tts.playSilentUtterance(400, TextToSpeech.QUEUE_ADD, "gap_a_$i")
            tts.speak("$text।", TextToSpeech.QUEUE_ADD, null, "cand_$i")
            tts.playSilentUtterance(1000, TextToSpeech.QUEUE_ADD, "gap_b_$i")
        }
    }

    /** SSML for cloud engines only; Android on-device engines usually ignore <phoneme>. */
    fun getSsmlPhonemeText(letterOrText: String): String {
        val entry = getEntry(letterOrText) ?: return letterOrText
        return "<speak><phoneme alphabet=\"ipa\" ph=\"${entry.ipa}\">${entry.traditionalName}</phoneme></speak>"
    }

    /**
     * Call once from TextToSpeech's OnInitListener (status == SUCCESS).
     * Returns the Bengali locale that is actually installed, or null if none is.
     * If this returns null, the device has no Bengali voice: Bengali text will be
     * skipped or garbled, which is the most common cause of "TTS misses the word".
     */
    fun configureBengaliVoice(tts: TextToSpeech): Locale? {
        val candidates = listOf("bn-BD", "bn-IN", "bn").map { Locale.forLanguageTag(it) }
        for (loc in candidates) {
            if (tts.isLanguageAvailable(loc) >= TextToSpeech.LANG_AVAILABLE &&
                tts.setLanguage(loc) >= TextToSpeech.LANG_AVAILABLE
            ) {
                currentLocale = loc
                bengaliVoice = selectBestBengaliVoice(tts)
                return loc
            }
        }
        Log.w(TAG, "No Bengali TTS language available on this device")
        return null
    }

    private var bengaliVoice: Voice? = null

    /**
     * Logs every Bengali voice on the device and switches to the best installed one.
     * The generic "bn-BD-language" voice is only a placeholder: if the actual voice data is not
     * downloaded, short words can be skipped or mispronounced. Prefers an installed bn-BD voice,
     * then an offline (local) one, then the highest quality.
     */
    fun selectBestBengaliVoice(tts: TextToSpeech): Voice? {
        val all = tts.voices?.filter { it.locale.language == "bn" }.orEmpty()
        all.forEach {
            Log.d(TAG, "Voice ${it.name} locale=${it.locale} quality=${it.quality} " +
                    "network=${it.isNetworkConnectionRequired} features=${it.features}")
        }
        val installed = all.filter {
            TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features && !it.name.endsWith("-language")
        }
        val best = installed.sortedWith(
            compareBy<Voice>({ it.locale.country != "BD" }, { it.isNetworkConnectionRequired }, { -it.quality })
        ).firstOrNull()
        if (best == null) {
            Log.w(TAG, "No installed Bengali voice data. Install it in Settings > Text-to-speech > " +
                    "Google engine settings > Install voice data > Bengali (Bangladesh)")
        } else {
            tts.voice = best
            Log.i(TAG, "Using Bengali voice ${best.name}")
        }
        return best
    }

    private var player: MediaPlayer? = null

    /**
     * Speaks a letter's traditional name: bundled clip first, then Bengali TTS, then English TTS.
     * [bengaliLocale] is the value returned by [configureBengaliVoice].
     */
    fun speakLetter(context: Context, tts: TextToSpeech, letter: String, bengaliLocale: Locale?) {
        val entry = getEntry(letter)

        // 1. Bundled recording, if present in res/raw
        if (entry != null) {
            @Suppress("DiscouragedApi")
            val resId = context.resources.getIdentifier(entry.audioRes, "raw", context.packageName)
            if (resId != 0) {
                Log.d(TAG, "'$letter' -> playing res/raw/${entry.audioRes}")
                tts.stop()
                player?.release()
                player = MediaPlayer.create(context, resId)?.apply {
                    setOnCompletionListener { it.release(); if (player === it) player = null }
                    start()
                }
                if (player != null) return
            }
        }

        // 2./3. TTS
        val locale = bengaliLocale ?: Locale.US
        // Only switch language when it changes: calling setLanguage right before speak()
        // can make some engines drop the first utterance while the voice loads.
        if (currentLocale != locale) {
            tts.language = locale
            currentLocale = locale
            // setLanguage picks the engine's default voice, so restore the chosen Bengali one
            if (locale == bengaliLocale) bengaliVoice?.let { tts.voice = it }
        }
        tts.setSpeechRate(0.9f) // slower rates make some voices split words into syllables
        val text = getSpeechText(letter, locale)
        Log.d(TAG, "'$letter' [${codePoints(letter)}] -> TTS($locale): '$text'")
        val result = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "letter_${entry?.audioRes ?: letter}")
        if (result != TextToSpeech.SUCCESS) Log.e(TAG, "tts.speak failed for '$letter' (code $result)")
    }

    private var currentLocale: Locale? = null
}
