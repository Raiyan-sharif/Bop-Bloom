package raiyan.student.bopandbloom.speech

import java.text.Normalizer
import java.util.Locale

/**
 * Matches what the speech recognizer heard against the items on screen (letters or digits).
 *
 * [itemForms] holds, for each item in chart order, every way it may be transcribed: the glyph,
 * its name, and words that sound the same ("B", "bee", "be"). Forms shared by several items mark
 * letters that sound alike (Bengali ই and ঈ); they are awarded in chart order, one per utterance.
 *
 * An utterance counts when every word in it names an item ("A", "A B C", "double u"), when it
 * is at most [MAX_WORDS_WITH_EXTRA] words and one of them does ("letter B"), or when a row of
 * names has a single misheard word in it ("bell R Z S"). Other sentences are ignored so that
 * talk in the room does not light up tiles.
 */
class SpokenMatcher(itemForms: List<Collection<String>>) {

    companion object {
        const val MAX_WORDS_WITH_EXTRA = 2
        private const val MIN_NAMES_AROUND_A_MISHEARD_WORD = 3
        private const val MAX_SPELLED_RUN = 8

        // Arabic vowel marks, zero-width and direction marks, tatweel, BOM, dotted circle, hamza
        private val DROPPED = Regex("[\\u064B-\\u065F\\u0670\\u200B-\\u200F\\u061C\\u0640\\uFEFF\\u25CC\\u0621]")
        private val SPACES = Regex("\\s+")

        /** Lower-cased, punctuation-free text with one space between words, comparable across scripts. */
        fun normalize(text: String): String {
            val composed = Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
            val out = StringBuilder(composed.length)
            for (ch in DROPPED.replace(composed, "")) {
                val mapped = when (ch) {
                    'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                    'ى', 'ئ' -> 'ي'
                    'ؤ' -> 'و'
                    'ة' -> 'ه'
                    else -> ch
                }
                when {
                    Character.isDigit(mapped) -> out.append(Character.digit(mapped, 10))
                    Character.isLetter(mapped) || isCombiningMark(mapped) -> out.append(mapped)
                    else -> out.append(' ')
                }
            }
            return SPACES.replace(out, " ").trim()
        }

        private fun isCombiningMark(ch: Char): Boolean = when (Character.getType(ch).toByte()) {
            Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK, Character.ENCLOSING_MARK -> true
            else -> false
        }
    }

    val itemCount: Int = itemForms.size

    private val itemsByForm: Map<String, List<Int>>
    private val maxFormWords: Int

    init {
        val map = LinkedHashMap<String, MutableList<Int>>()
        fun put(key: String, index: Int) {
            val items = map.getOrPut(key) { ArrayList() }
            if (index !in items) items.add(index)
        }
        itemForms.forEachIndexed { index, forms ->
            for (form in forms) {
                val key = normalize(form)
                if (key.isEmpty()) continue
                put(key, index)
                // Recognizers also write a name of several words as one ("তালব্যশ")
                if (' ' in key) put(key.replace(" ", ""), index)
            }
        }
        itemsByForm = map
        maxFormWords = map.keys.maxOfOrNull { it.count { ch -> ch == ' ' } + 1 } ?: 1
    }

    /** Items sharing a form with [form], in chart order (more than one for letters that sound alike). */
    fun itemsFor(form: String): List<Int> = itemsByForm[normalize(form)].orEmpty()

    /**
     * Items named in what was heard. [alternatives] are the recognizer's guesses, best first;
     * the first guess that counts is used. [isTaken] tells which items are already green, so a
     * sound shared by several letters goes to the next one that is not.
     */
    fun match(alternatives: List<String>, isTaken: (Int) -> Boolean = { false }): List<Int> {
        for (alternative in alternatives) {
            val found = matchOne(alternative, isTaken)
            if (found.isNotEmpty()) return found
        }
        return emptyList()
    }

    private fun matchOne(text: String, isTaken: (Int) -> Boolean): List<Int> {
        val words = wordsOf(text)
        if (words.isEmpty()) return emptyList()

        val picked = ArrayList<Int>()
        var named = 0
        var unmatched = 0
        var i = 0
        while (i < words.size) {
            var length = minOf(maxFormWords, words.size - i)
            var items: List<Int>? = null
            while (length >= 1) {
                items = itemsByForm[joinWords(words, i, length)]
                if (items != null) break
                length--
            }
            if (items == null) {
                unmatched++
                i++
                continue
            }
            named++
            val choice = items.firstOrNull { it !in picked && !isTaken(it) }
                ?: items.firstOrNull { it !in picked }
            if (choice != null) picked.add(choice)
            i += length
        }
        val counts = unmatched == 0 || words.size <= MAX_WORDS_WITH_EXTRA ||
            (unmatched == 1 && named >= MIN_NAMES_AROUND_A_MISHEARD_WORD)
        return if (counts) picked else emptyList()
    }

    private fun joinWords(words: List<String>, start: Int, length: Int): String =
        if (length == 1) words[start] else words.subList(start, start + length).joinToString(" ")

    /**
     * Normalized words of [text]. Recognizers write letters spelled aloud as one upper-case run
     * ("ABC") and spoken digits as one number ("123"); such a run is split into its characters
     * when each of them is an item.
     */
    private fun wordsOf(text: String): List<String> {
        val words = ArrayList<String>()
        for (piece in text.trim().split(SPACES)) {
            val bare = piece.trim { !Character.isLetterOrDigit(it) }
            if (isSpelledRun(bare)) {
                for (ch in bare) words.add(normalize(ch.toString()))
            } else {
                val normalized = normalize(piece)
                if (normalized.isNotEmpty()) words.addAll(normalized.split(' '))
            }
        }
        return words
    }

    private fun isSpelledRun(piece: String): Boolean {
        if (piece.length !in 2..MAX_SPELLED_RUN) return false
        val allDigits = piece.all { Character.isDigit(it) }
        val allUpperCase = piece.all { Character.isUpperCase(it) }
        if (!allDigits && !allUpperCase) return false
        if (itemsByForm.containsKey(normalize(piece))) return false
        return piece.all { itemsByForm.containsKey(normalize(it.toString())) }
    }
}
