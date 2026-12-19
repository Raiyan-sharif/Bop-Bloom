package raiyan.student.bopandbloom.engine

/** What the microphone is doing in the "say it" game; [message] is shown to the parent when it cannot listen. */
enum class VoiceInputStatus(val message: String) {
    LISTENING(""),
    PAUSED(""),
    NO_PERMISSION("Microphone is off"),
    UNAVAILABLE("Voice is not available on this phone"),
    NO_NETWORK("Voice needs internet"),
    LANGUAGE_UNAVAILABLE("Voice is not available for this language");

    /** False when the game cannot hear the child at all, so the round timer waits. */
    val canHear: Boolean
        get() = this == LISTENING || this == PAUSED
}
