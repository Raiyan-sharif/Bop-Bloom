package raiyan.student.bopandbloom.speech

import raiyan.student.bopandbloom.model.VoiceGender
import java.util.Locale

/**
 * Android's TTS Voice has no gender field, so gender is inferred from the voice name.
 * A voice only counts as male when its name says so (e.g. "en-us-x-sfg#male_1-local") or it is
 * one of the measured Google voices below. Any other voice is spoken at a lower pitch ([pitchFor]).
 */
object VoiceGenderMatcher {
    const val FEMALE_SOFT_PITCH = 1.22f
    const val MALE_VOICE_PITCH = 1.0f
    const val MALE_FALLBACK_PITCH = 0.85f

    // "male" must not be the tail of "female", nor "man" the tail of "woman"
    private val MALE_MARKER = Regex("(?<![a-z])(male|man|boy)(?![a-z])|m[0-3]")
    private val FEMALE_MARKER = Regex("female|woman|wmn|girl|f[0-3]")

    // Google TTS voice names carry no gender label. These en-US voices measured as male speakers
    // (median pitch 131-138 Hz, against 201-240 Hz for the female en-US voices).
    private val MEASURED_MALE_PREFIXES = listOf("en-us-x-iol-", "en-us-x-iom-", "en-us-x-tpd-")

    fun isMaleVoiceName(name: String): Boolean {
        val n = name.lowercase(Locale.ROOT)
        return MALE_MARKER.containsMatchIn(n) || MEASURED_MALE_PREFIXES.any { n.startsWith(it) }
    }

    /** Soft-female preference used for the default voice (broader than the explicit markers). */
    fun isFemaleVoiceName(name: String): Boolean {
        val n = name.lowercase(Locale.ROOT)
        return FEMALE_MARKER.containsMatchIn(n) ||
            n.contains("-a") || n.contains("-c") ||
            n.contains("soft")
    }

    /** Higher is better for [gender]: a matching voice, then an unlabelled one, then the labelled opposite. */
    fun matchScore(name: String, gender: VoiceGender): Int = when (gender) {
        VoiceGender.FEMALE -> when {
            isMaleVoiceName(name) -> 0
            isFemaleVoiceName(name) -> 2
            else -> 1
        }
        VoiceGender.MALE -> when {
            isMaleVoiceName(name) -> 2
            FEMALE_MARKER.containsMatchIn(name.lowercase(Locale.ROOT)) -> 0
            else -> 1
        }
    }

    /** [selectedVoiceName] is the voice actually applied, or null when the engine default is in use. */
    fun pitchFor(gender: VoiceGender, selectedVoiceName: String?): Float = when (gender) {
        VoiceGender.FEMALE -> FEMALE_SOFT_PITCH
        VoiceGender.MALE ->
            if (selectedVoiceName != null && isMaleVoiceName(selectedVoiceName)) MALE_VOICE_PITCH
            else MALE_FALLBACK_PITCH
    }
}
