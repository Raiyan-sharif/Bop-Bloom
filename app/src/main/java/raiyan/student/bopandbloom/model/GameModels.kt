package raiyan.student.bopandbloom.model

import androidx.compose.ui.graphics.Color
import raiyan.student.bopandbloom.audio.SynthCore
import raiyan.student.bopandbloom.audio.SynthTimbre

enum class WorldType(val title: String, val subtitle: String, val emoji: String) {
    ANIMAL_CHOIR("Animal Choir", "Tap animals to build a joyful musical band", "🐮"),
    COLOR_RAIN("Color Rain", "Catch falling raindrops to grow colorful flowers", "🌈"),
    PEEK_A_BOO("Peek-a-Boo Grove", "Tap wiggling hiding spots to discover friends", "🙈"),
    STARLIGHT_LULLABY("Starlight Lullaby", "Trace glowing constellations at a calm 60 BPM", "⭐"),
    SHAPE_MATCH("Shape & Pattern Bloom", "Tap glowing shapes to bloom & learn shape names", "🔷"),
    BUBBLE_COUNT("Bubble Pop & Count", "Pop floating bubbles to count the digits 0 to 9 with chimes", "🔢"),
    ENGLISH_ALPHABET("English Alphabet", "Pop every bubble to learn A to Z", "🔤"),
    BENGALI_ALPHABET("Bengali Alphabet", "Pop every bubble to hear the Bengali letters in a native voice", "অ"),
    ARABIC_ALPHABET("Arabic Alphabet", "Pop every bubble to hear the Arabic letter names in a native voice", "ع");

    val isAlphabet: Boolean
        get() = this == ENGLISH_ALPHABET || this == BENGALI_ALPHABET || this == ARABIC_ALPHABET

    val isBubbleWorld: Boolean
        get() = this == BUBBLE_COUNT || isAlphabet

    /** Worlds that can show every letter or color at once instead of floating ones. */
    val supportsStaticDisplay: Boolean
        get() = isAlphabet || this == COLOR_RAIN

    /** Worlds with the "say it" game for ages 2+: the alphabets and the digits 0 to 9. */
    val supportsVoiceGame: Boolean
        get() = isAlphabet || this == BUBBLE_COUNT

    /** Language the speech recognizer listens for in this world. */
    val voiceLanguageTag: String
        get() = speechLanguageTags.first()

    /** Preferred TTS locales for this world's words, best first. */
    val speechLanguageTags: List<String>
        get() = when (this) {
            BENGALI_ALPHABET -> listOf("bn-BD", "bn-IN", "bn")
            ARABIC_ALPHABET -> listOf("ar-SA", "ar", "ar-EG")
            else -> listOf("en-US")
        }

    /** True when the world needs a non-English voice to sound right. */
    val needsNativeVoice: Boolean
        get() = this == BENGALI_ALPHABET || this == ARABIC_ALPHABET
}

enum class AgeMode(val label: String, val description: String) {
    INFANT_6_12M("6–12 Months", "High-contrast bold colors & oversized targets"),
    TODDLER_12_24M("12–24 Months", "Pastel worlds, particles & spoken vocabulary"),
    PRESCHOOL_2_PLUS("2+ Years", "Say letters and numbers aloud to turn them green and score points")
}

enum class VoiceGender(val label: String) {
    FEMALE("Female"),
    MALE("Male")
}

/** Parent choice for the alphabet and color worlds. */
enum class DisplayMode(val label: String, val description: String) {
    FLOATING("Floating", "Letters float up in bubbles and colors fall as raindrops to catch."),
    STATIC("Show All", "Every letter or color stays on screen. Tap or slide a finger to hear each one.")
}

enum class AnimalSpecies(
    val displayName: String,
    val baseFreq: Float,
    val timbre: SynthTimbre,
    val pastelColor: Color,
    val highContrastColor: Color,
    val loopSteps: Set<Int>
) {
    COW(
        displayName = "Cow",
        baseFreq = 130.81f, // C3 bass
        timbre = SynthTimbre.ANIMAL_HORN,
        pastelColor = Color(0xFFFFB5A7),
        highContrastColor = Color(0xFFFFFFFF),
        loopSteps = setOf(0, 8)
    ),
    DUCK(
        displayName = "Duck",
        baseFreq = 329.63f, // E4
        timbre = SynthTimbre.ANIMAL_QUACK,
        pastelColor = Color(0xFFFFE066),
        highContrastColor = Color(0xFFFFD600),
        loopSteps = setOf(4, 12)
    ),
    BIRD(
        displayName = "Bird",
        baseFreq = 659.25f, // E5
        timbre = SynthTimbre.ANIMAL_CHIRP,
        pastelColor = Color(0xFF9BF6FF),
        highContrastColor = Color(0xFF00E5FF),
        loopSteps = setOf(2, 6, 10, 14)
    ),
    FROG(
        displayName = "Frog",
        baseFreq = 196.00f, // G3
        timbre = SynthTimbre.ANIMAL_RIBBIT,
        pastelColor = Color(0xFFCAFFBF),
        highContrastColor = Color(0xFF00E676),
        loopSteps = setOf(3, 11)
    ),
    CAT(
        displayName = "Cat",
        baseFreq = 440.00f, // A4
        timbre = SynthTimbre.ANIMAL_MEOW,
        pastelColor = Color(0xFFBDB2FF),
        highContrastColor = Color(0xFFFF1744),
        loopSteps = setOf(6, 14)
    )
}

data class AnimalActor(
    val species: AnimalSpecies,
    val normX: Float,
    val normY: Float,
    var isLooping: Boolean = false,
    var scale: Float = 1f,
    var scaleVelocity: Float = 0f,
    var beatPulse: Float = 0f
)

/**
 * Named colors at their standard sRGB values (the CSS named colors), so the color on screen is
 * the color that is spoken. Brown is CSS "saddlebrown": CSS "brown" (#A52A2A) is a red-brown.
 */
enum class DropColor(val label: String, val color: Color) {
    RED("Red", Color(0xFFFF0000)),
    ORANGE("Orange", Color(0xFFFFA500)),
    YELLOW("Yellow", Color(0xFFFFFF00)),
    GREEN("Green", Color(0xFF008000)),
    BLUE("Blue", Color(0xFF0000FF)),
    PURPLE("Purple", Color(0xFF800080)),
    PINK("Pink", Color(0xFFFFC0CB)),
    BROWN("Brown", Color(0xFF8B4513)),
    BLACK("Black", Color(0xFF000000)),
    WHITE("White", Color(0xFFFFFFFF)),
    GRAY("Gray", Color(0xFF808080)),
    CYAN("Cyan", Color(0xFF00FFFF)),
    MAGENTA("Magenta", Color(0xFFFF00FF)),
    LIME("Lime", Color(0xFF00FF00)),
    MAROON("Maroon", Color(0xFF800000)),
    NAVY("Navy", Color(0xFF000080)),
    OLIVE("Olive", Color(0xFF808000)),
    TEAL("Teal", Color(0xFF008080)),
    VIOLET("Violet", Color(0xFFEE82EE)),
    INDIGO("Indigo", Color(0xFF4B0082)),
    TURQUOISE("Turquoise", Color(0xFF40E0D0)),
    GOLD("Gold", Color(0xFFFFD700)),
    SILVER("Silver", Color(0xFFC0C0C0)),
    BEIGE("Beige", Color(0xFFF5F5DC)),
    SKY_BLUE("Sky Blue", Color(0xFF87CEEB)),
    CORAL("Coral", Color(0xFFFF7F50)),
    SALMON("Salmon", Color(0xFFFA8072)),
    LAVENDER("Lavender", Color(0xFFE6E6FA)),
    TAN("Tan", Color(0xFFD2B48C)),
    CRIMSON("Crimson", Color(0xFFDC143C));

    /** Each color chimes on its own pentatonic note. */
    val freqHz: Float
        get() = SynthCore.PENTATONIC_FREQS[ordinal % SynthCore.PENTATONIC_FREQS.size]
}

class Raindrop(
    var x: Float,
    var y: Float,
    var radius: Float,
    var speedY: Float,
    var colorType: DropColor,
    var wobblePhase: Float
) {
    var active: Boolean = true

    fun reset(px: Float, py: Float, rad: Float, spdY: Float, col: DropColor, wobble: Float) {
        active = true
        x = px
        y = py
        radius = rad
        speedY = spdY
        colorType = col
        wobblePhase = wobble
    }
}

class Flower(
    var x: Float,
    var colorType: DropColor,
    var bloomProgress: Float = 0.05f,
    var swayPhase: Float = 0f
) {
    var active: Boolean = true

    fun reset(px: Float, col: DropColor) {
        active = true
        x = px
        colorType = col
        bloomProgress = 0.05f
        swayPhase = 0f
    }
}

class SplashParticle {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var color: Color = Color.White
    var alpha: Float = 1f
    var radius: Float = 9f

    fun reset(px: Float, py: Float, velX: Float, velY: Float, col: Color, rad: Float) {
        active = true
        x = px
        y = py
        vx = velX
        vy = velY
        color = col
        alpha = 1f
        radius = rad
    }
}

enum class HidingSpotType(val critterName: String, val pastelAccent: Color, val hcAccent: Color) {
    BUSH("Bunny", Color(0xFF95D5B2), Color(0xFF00E676)),
    LOG("Bear", Color(0xFFDDB892), Color(0xFFFF9100)),
    BARN("Owl", Color(0xFFFF758F), Color(0xFFFF1744)),
    POT("Fox", Color(0xFFF4A261), Color(0xFFFFEA00))
}

class HidingSpot(
    val type: HidingSpotType,
    val normX: Float,
    val normY: Float,
    var openAmount: Float = 0f,
    var isOpen: Boolean = false,
    var openTimer: Float = 0f,
    var wigglePhase: Float = 0f,
    var isKnocking: Boolean = false
)

class StarNode(
    val id: Int,
    val normX: Float,
    val normY: Float,
    val baseRadiusDp: Float,
    var twinklePhase: Float,
    var litAmount: Float = 0.25f
) {
    fun getRadiusPx(density: Float): Float = baseRadiusDp * density
}

class ConstellationEdge(
    var fromId: Int,
    var toId: Int,
    var alpha: Float = 1f
) {
    var active: Boolean = true

    fun reset(fId: Int, tId: Int) {
        active = true
        fromId = fId
        toId = tId
        alpha = 1f
    }
}

enum class ShapeType(
    val displayName: String,
    val pastelColor: Color,
    val hcColor: Color,
    val freqHz: Float
) {
    CIRCLE("Circle", Color(0xFFFF8FA3), Color(0xFFFF1744), 261.63f),
    TRIANGLE("Triangle", Color(0xFF80ED99), Color(0xFF00E676), 329.63f),
    SQUARE("Square", Color(0xFF72EFDD), Color(0xFF00E5FF), 392.00f),
    STAR("Star", Color(0xFFFFD166), Color(0xFFFFEA00), 523.25f)
}

class ShapeActor(
    val type: ShapeType,
    val normX: Float,
    val normY: Float,
    var bloomProgress: Float = 0f,
    var pulsePhase: Float = 0f
)

class BubbleActor(
    var x: Float,
    var y: Float,
    var radius: Float,
    var speedY: Float,
    var number: Int,
    var wobblePhase: Float,
    var color: Color,
    var label: String = ""
) {
    var active: Boolean = true

    fun reset(px: Float, py: Float, rad: Float, spdY: Float, num: Int, col: Color, wobble: Float) {
        active = true
        x = px
        y = py
        radius = rad
        speedY = spdY
        number = num
        label = num.toString()
        color = col
        wobblePhase = wobble
    }

    fun resetLabel(px: Float, py: Float, rad: Float, spdY: Float, num: Int, text: String, col: Color, wobble: Float) {
        reset(px, py, rad, spdY, num, col, wobble)
        label = text
    }
}

class TouchRipple {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var color: Color = Color.White
    var progress: Float = 0f

    fun reset(px: Float, py: Float, col: Color) {
        active = true
        x = px
        y = py
        color = col
        progress = 0f
    }
}
