package raiyan.student.bopandbloom.speech

import raiyan.student.bopandbloom.model.Alphabets
import raiyan.student.bopandbloom.model.WorldType
import java.util.Locale

/**
 * The ways each letter or digit may be said and transcribed, index-aligned with the chart of its
 * world. Every item accepts its glyph, the name the app itself speaks for it, and common
 * transcriptions of that sound.
 */
object SpokenForms {

    val DIGIT_NAMES = listOf("Zero", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine")

    // Words a recognizer commonly writes for an English letter said on its own
    private val ENGLISH_SOUND_ALIKES = mapOf(
        "A" to "ay eh ei hey", "B" to "be bee bi", "C" to "cee see sea si", "D" to "dee di",
        "E" to "ee", "F" to "ef eff", "G" to "gee jee ji", "H" to "aitch haitch eich each age",
        "I" to "eye aye ai hi", "J" to "jay jey", "K" to "kay kei cay", "L" to "el ell elle",
        "M" to "em", "N" to "en", "O" to "oh owe", "P" to "pee pea pi", "Q" to "cue queue kyu que",
        "R" to "are ar arr", "S" to "es ess", "T" to "tee tea ti", "U" to "you yu yoo",
        "V" to "vee vi", "X" to "ex eks ecks", "Y" to "why wye wy", "Z" to "zee zed"
    )
    private val ENGLISH_PHRASES = mapOf("W" to listOf("double u", "double you", "dubya"))

    private val DIGIT_SOUND_ALIKES = listOf(
        "", "won", "to too", "tree free", "for fore", "", "sex sicks", "", "ate", ""
    )

    // Bengali letters that sound the same when said on their own share their short forms
    private val BENGALI_SOUND_ALIKE_GROUPS = listOf(
        listOf("ই", "ঈ"), listOf("উ", "ঊ"), listOf("ন", "ণ"), listOf("শ", "ষ", "স"),
        listOf("জ", "য"), listOf("র", "ড়", "ঢ়"), listOf("ত", "ৎ")
    )
    private const val BENGALI_FIRST_CONSONANT = "ক"
    private const val BENGALI_LAST_CONSONANT = "য়"

    // What Google's recognizer wrote for a consonant said on its own: খো, মৌ, বউ, চক
    private val BENGALI_CONSONANT_ENDINGS = listOf("ো", "ও", "ৌ", "উ", "ক")

    // Other names, and the words Google's recognizer wrote for a letter name said on its own
    private val ARABIC_OTHER_NAMES = mapOf(
        "ز" to listOf("زين", "زاء", "ازاي", "زي"),
        "ع" to listOf("عينه"),
        "ق" to listOf("خاف"),
        "ك" to listOf("كف")
    )

    val english: List<Set<String>> = Alphabets.english.map { letter ->
        buildSet {
            add(letter.glyph)
            add(letter.spoken)
            addAll(ENGLISH_SOUND_ALIKES[letter.glyph].orEmpty().split(' ').filter { it.isNotEmpty() })
            addAll(ENGLISH_PHRASES[letter.glyph].orEmpty())
        }
    }

    val digits: List<Set<String>> = DIGIT_NAMES.mapIndexed { digit, name ->
        buildSet {
            add(digit.toString())
            add(name)
            addAll(DIGIT_SOUND_ALIKES[digit].split(' ').filter { it.isNotEmpty() })
        }
    }

    val bengali: List<Set<String>> = buildBengali()

    val arabic: List<Set<String>> = Alphabets.arabic.map { letter ->
        buildSet {
            add(letter.glyph)
            add(letter.spoken)
            addAll(ARABIC_OTHER_NAMES[letter.glyph].orEmpty())
        }
    }

    fun forWorld(world: WorldType): List<Set<String>>? = when (world) {
        WorldType.ENGLISH_ALPHABET -> english
        WorldType.BENGALI_ALPHABET -> bengali
        WorldType.ARABIC_ALPHABET -> arabic
        WorldType.BUBBLE_COUNT -> digits
        else -> null
    }

    private fun buildBengali(): List<Set<String>> {
        val letters = Alphabets.bengali
        val bengaliLocale = Locale.forLanguageTag("bn-BD")
        val firstConsonant = letters.indexOfFirst { it.glyph == BENGALI_FIRST_CONSONANT }
        val lastConsonant = letters.indexOfFirst { it.glyph == BENGALI_LAST_CONSONANT }

        // Short forms: the letter as it sounds on its own
        val shortForms = letters.mapIndexed { index, letter ->
            buildSet {
                add(letter.glyph)
                if (index in firstConsonant..lastConsonant) {
                    for (ending in BENGALI_CONSONANT_ENDINGS) add(letter.glyph + ending)
                }
            }
        }
        val groupOf = HashMap<String, List<String>>()
        for (group in BENGALI_SOUND_ALIKE_GROUPS) for (glyph in group) groupOf[glyph] = group
        val indexOf = letters.withIndex().associate { (index, letter) -> letter.glyph to index }

        return letters.mapIndexed { index, letter ->
            buildSet {
                addAll(shortForms[index])
                for (glyph in groupOf[letter.glyph].orEmpty()) {
                    indexOf[glyph]?.let { addAll(shortForms[it]) }
                }
                // Names that tell sound-alike letters apart stay with their own letter
                add(letter.spoken)
                BengaliPronunciationHelper.getEntry(letter.glyph)?.let { entry ->
                    add(entry.traditionalName)
                    add(entry.bnTtsRespelling)
                    // What the app itself says for this letter, which the child copies
                    add(BengaliPronunciationHelper.getSpeechText(letter.glyph, bengaliLocale))
                }
            }
        }
    }
}
