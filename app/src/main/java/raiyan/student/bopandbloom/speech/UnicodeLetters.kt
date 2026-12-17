package raiyan.student.bopandbloom.speech

import java.text.Normalizer

/**
 * One Unicode normalization for every script the app teaches, so a letter matches however it was
 * typed or pasted: composed or decomposed Bengali (ড় as U+09DC or as U+09A1 U+09BC), Arabic
 * presentation forms (ﺏ U+FE8F for ب U+0628), and with or without invisible joiners.
 */
object UnicodeLetters {
    // Dotted circle, zero-width and direction marks, Arabic tatweel, BOM, whitespace
    private val IGNORABLE = Regex("[\\u25CC\\u200B-\\u200F\\u061C\\u0640\\uFEFF\\s]")

    fun normalize(text: String): String =
        Normalizer.normalize(text.replace(IGNORABLE, ""), Normalizer.Form.NFKC)
}
