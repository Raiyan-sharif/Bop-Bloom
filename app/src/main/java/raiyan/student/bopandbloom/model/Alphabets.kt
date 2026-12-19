package raiyan.student.bopandbloom.model

/**
 * One alphabet bubble: [glyph] is drawn on the bubble, [spoken] is the native-language text
 * sent to the matching text-to-speech voice (letter name or syllable, never the bare glyph
 * read by an English voice).
 */
data class AlphabetLetter(val glyph: String, val spoken: String = glyph)

object Alphabets {

    // "Ei" and not "Ay": Google's voice reads "Ay" like the letter I
    val english: List<AlphabetLetter> = listOf(
        "A" to "Ei", "B" to "Bee", "C" to "Cee", "D" to "Dee", "E" to "Ee", "F" to "Eff",
        "G" to "Gee", "H" to "Aitch", "I" to "Eye", "J" to "Jay", "K" to "Kay", "L" to "El",
        "M" to "Em", "N" to "En", "O" to "Oh", "P" to "Pee", "Q" to "Cue", "R" to "Are",
        "S" to "Ess", "T" to "Tee", "U" to "You", "V" to "Vee", "W" to "Double you",
        "X" to "Ex", "Y" to "Why", "Z" to "Zee"
    ).map { (glyph, spoken) -> AlphabetLetter(glyph, spoken) }

    /** 11 vowels + 39 consonants and signs (50 letters). */
    val bengali: List<AlphabetLetter> = listOf(
        "অ", "আ", "ই", "ঈ", "উ", "ঊ", "ঋ", "এ", "ঐ", "ও", "ঔ",
        "ক", "খ", "গ", "ঘ", "ঙ", "চ", "ছ", "জ", "ঝ", "ঞ",
        "ট", "ঠ", "ড", "ঢ", "ণ", "ত", "থ", "দ", "ধ", "ন",
        "প", "ফ", "ব", "ভ", "ম", "য", "র", "ল", "শ", "ষ", "স", "হ",
        "ড়", "ঢ়", "য়"
    ).map { AlphabetLetter(it) } + listOf(
        AlphabetLetter("ৎ", "খণ্ড ত"),
        AlphabetLetter("অং"),
        AlphabetLetter("অঃ"),
        AlphabetLetter("অঁ")
    )

    /** 28 letters, spoken by their Arabic names (alif, baa, taa, ...). */
    val arabic: List<AlphabetLetter> = listOf(
        "ا" to "ألف", "ب" to "باء", "ت" to "تاء", "ث" to "ثاء", "ج" to "جيم", "ح" to "حاء",
        "خ" to "خاء", "د" to "دال", "ذ" to "ذال", "ر" to "راء", "ز" to "زاي", "س" to "سين",
        "ش" to "شين", "ص" to "صاد", "ض" to "ضاد", "ط" to "طاء", "ظ" to "ظاء", "ع" to "عين",
        "غ" to "غين", "ف" to "فاء", "ق" to "قاف", "ك" to "كاف", "ل" to "لام", "م" to "ميم",
        "ن" to "نون", "ه" to "هاء", "و" to "واو", "ي" to "ياء"
    ).map { (glyph, spoken) -> AlphabetLetter(glyph, spoken) }

    fun forWorld(world: WorldType): List<AlphabetLetter>? = when (world) {
        WorldType.ENGLISH_ALPHABET -> english
        WorldType.BENGALI_ALPHABET -> bengali
        WorldType.ARABIC_ALPHABET -> arabic
        else -> null
    }
}
