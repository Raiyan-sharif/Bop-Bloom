package raiyan.student.bopandbloom.speech

import raiyan.student.bopandbloom.model.VoiceGender

/** A recorded clip to play and the pitch to play it at (1 = as recorded). */
data class ClipChoice(val path: String, val pitch: Float)

/**
 * Finds the recorded clip for an alphabet letter. Clips live in the app's assets:
 *
 *     letters/<language>/<female|male>/<key>.<ext>   one recording per voice
 *     letters/<language>/<key>.<ext>                 one shared recording
 *
 * where <language> is "bn", "ar" or "en" and <key> comes from [key]. See LETTER_CLIPS.md.
 */
object LetterClips {
    const val ROOT = "letters"
    const val SHIFTED_FEMALE_PITCH = 1.18f

    // Formats Android stores uncompressed in the APK, which playback from assets requires
    private val EXTENSIONS = listOf("ogg", "mp3", "m4a", "wav")

    fun isClipFile(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in EXTENSIONS

    /**
     * File name (without extension) for a letter: its normalized Unicode code points in hex,
     * e.g. ক -> "u0995", ب -> "u0628", ড় -> "u09a1_u09bc". Works for any script.
     */
    fun key(glyph: String): String =
        UnicodeLetters.normalize(glyph).codePoints().toArray()
            .joinToString("_") { "u" + Integer.toHexString(it).padStart(4, '0') }

    /**
     * Picks the clip for [glyph] from the [available] asset paths, or null when there is none
     * (the caller then uses the phone's voice). Order: the requested voice's recording, then a
     * shared recording, then the other voice's recording pitch-shifted toward the request.
     */
    fun resolve(available: Set<String>, language: String, glyph: String, gender: VoiceGender): ClipChoice? {
        val key = key(glyph)
        if (key.isEmpty()) return null
        val base = "$ROOT/${language.lowercase()}"
        val isMale = gender == VoiceGender.MALE
        val own = if (isMale) "male" else "female"
        val other = if (isMale) "female" else "male"

        find(available, "$base/$own/$key")?.let { return ClipChoice(it, 1f) }
        find(available, "$base/$key")?.let {
            return ClipChoice(it, if (isMale) VoiceGenderMatcher.MALE_FALLBACK_PITCH else 1f)
        }
        find(available, "$base/$other/$key")?.let {
            return ClipChoice(it, if (isMale) VoiceGenderMatcher.MALE_FALLBACK_PITCH else SHIFTED_FEMALE_PITCH)
        }
        return null
    }

    private fun find(available: Set<String>, pathWithoutExtension: String): String? =
        EXTENSIONS.firstNotNullOfOrNull { ext -> "$pathWithoutExtension.$ext".takeIf { it in available } }
}
