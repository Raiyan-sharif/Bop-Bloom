package raiyan.student.bopandbloom.engine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import raiyan.student.bopandbloom.audio.BabyAudioEngine
import raiyan.student.bopandbloom.audio.SynthTimbre
import raiyan.student.bopandbloom.model.*
import raiyan.student.bopandbloom.speech.SpokenForms
import raiyan.student.bopandbloom.speech.SpokenMatcher
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

enum class SessionPhase {
    PLAYING,
    WINDING_DOWN,
    COMPLETED
}

enum class TutorialStage {
    HINTING,
    CELEBRATING
}

/**
 * 60+ fps frame-rate-independent simulation engine managing all play worlds.
 * Decoupled via [NotePlayer], [WordSpeaker], and [GameClock] interfaces for 100% unit testability.
 */
class GameSimulation(
    private val notePlayer: NotePlayer,
    private val speechManager: WordSpeaker,
    private val clock: GameClock = SystemGameClock()
) {
    companion object {
        /** Tutorial hand tap loop; 1 / 1.4 s = 0.71 Hz, well under the 3 Hz photosensitivity limit. */
        const val TUTORIAL_TAP_PERIOD_SECONDS = 1.4f
        const val TUTORIAL_BREATH_HZ = 0.8f
        const val TUTORIAL_CELEBRATE_SECONDS = 2.6f
        private const val TUTORIAL_TIMEOUT_SECONDS = 40f
        private const val TUTORIAL_PROMPT_INTERVAL_SECONDS = 8f
        private const val TUTORIAL_MAX_PROMPTS = 4
        private const val TUTORIAL_TAPS_TO_PASS = 3
        private const val TUTORIAL_PRAISE_DELAY_SECONDS = 0.9f
        private val DIGIT_NAMES = SpokenForms.DIGIT_NAMES

        const val MAX_STATIC_ITEMS = 64
        /** Idle breathing of the chart tiles, far below the 3 Hz photosensitivity limit. */
        const val STATIC_IDLE_WAVE_HZ = 0.4f
        private const val STATIC_PRESS_DECAY_PER_SECOND = 2.4f
        private const val MAX_POINTER_SLOTS = 32

        /** A finished "say it" round ignores taps this long, so a resting hand does not restart it. */
        const val VOICE_RESTART_DELAY_SECONDS = 1.2f
        private val VOICE_GREEN = Color(0xFF22C55E)
    }

    private val englishTags = listOf("en-US")

    private var _worldType by mutableStateOf(WorldType.ANIMAL_CHOIR)
    var worldType: WorldType
        get() = _worldType
        set(value) {
            val changed = value != _worldType
            _worldType = value
            activeBannerWord = ""
            bannerAlpha = 0f
            autoRotateTimer = 0f
            if (changed) {
                bubbleSpawnTimer = 0f
                currentBubbleNumber = 0
                currentAlphabetIndex = 0
                for (bubble in bubbles) {
                    bubble.active = false
                }
                resetStaticTiles()
                stopTutorial()
                evaluateTutorial()
            }
            refreshVoiceGame()
        }

    /** Parent setting: letters and colors either float (bubbles, raindrops) or all stay on screen. */
    var displayMode: DisplayMode = DisplayMode.FLOATING
        set(value) {
            if (field == value) return
            field = value
            clearFloatingActors()
        }

    /** The chart is shown for "Show All" and always for the "say it" game. */
    val isStaticDisplay: Boolean
        get() = isVoiceGame || (displayMode == DisplayMode.STATIC && worldType.supportsStaticDisplay)

    val staticItemCount: Int
        get() = when {
            !isStaticDisplay -> 0
            worldType == WorldType.COLOR_RAIN -> DropColor.entries.size
            worldType == WorldType.BUBBLE_COUNT -> DIGIT_NAMES.size
            else -> Alphabets.forWorld(worldType)?.size ?: 0
        }

    /** What a chart tile shows: a letter, or a digit in Bubble Pop & Count. Null for color tiles. */
    fun staticGlyph(index: Int): String? = when (worldType) {
        WorldType.BUBBLE_COUNT -> index.toString()
        else -> Alphabets.forWorld(worldType)?.getOrNull(index)?.glyph
    }

    /** Arabic charts read right to left. */
    val isStaticRightToLeft: Boolean
        get() = worldType == WorldType.ARABIC_ALPHABET

    var staticCols = 1
        private set
    var staticRows = 1
        private set
    var staticCellWidth = 0f
        private set
    var staticCellHeight = 0f
        private set
    var staticLeft = 0f
        private set
    var staticTop = 0f
        private set

    /** Per-tile tap animation: 1 right after a tap, easing back to 0. */
    val staticPress = FloatArray(MAX_STATIC_ITEMS)
    private val lastStaticTileSlots = IntArray(MAX_POINTER_SLOTS) { -1 }

    private var _ageMode by mutableStateOf(AgeMode.TODDLER_12_24M)
    var ageMode: AgeMode
        get() = _ageMode
        set(value) {
            if (_ageMode == value) return
            val wasVoiceGame = isVoiceGame
            _ageMode = value
            if (wasVoiceGame != isVoiceGame) clearFloatingActors()
            refreshVoiceGame()
        }

    // "Say it" game for ages 2+: the child says a letter or number and its tile turns green.
    val isVoiceGame: Boolean
        get() = _ageMode == AgeMode.PRESCHOOL_2_PLUS && worldType.supportsVoiceGame

    /** Tiles the child has said in this round. */
    val voiceMatched = BooleanArray(MAX_STATIC_ITEMS)
    var voiceScore = 0
        private set
    var isVoiceRoundOver = false
        private set
    var voiceTimeLeft = 0f
        private set

    /** Parent setting: seconds allowed for a round, or 0 for no limit. Changing it starts a new round. */
    var voiceTimeLimitSeconds: Int = 0
        set(value) {
            if (field == value) return
            field = value
            if (isVoiceGame) startVoiceRound()
        }

    /** Set by the app from the speech recognizer. The round timer waits while the game cannot hear. */
    var voiceStatus: VoiceInputStatus by mutableStateOf(VoiceInputStatus.PAUSED)

    /** Loudness the microphone hears, 0 to 1, for the listening indicator. */
    var micLevel = 0f

    /** True while the game needs the microphone. */
    val wantsMicrophone: Boolean
        get() = isVoiceGame && !isVoiceRoundOver && sessionPhase != SessionPhase.COMPLETED

    val voiceLanguageTag: String
        get() = worldType.voiceLanguageTag

    private var voiceMatcher: SpokenMatcher? = null
    private var voiceRoundWorld: WorldType? = null
    private var voiceOverElapsed = 0f
    var defaultTimbre: SynthTimbre by mutableStateOf(SynthTimbre.MARIMBA)
    var isHalalModeEnabled: Boolean by mutableStateOf(false)

    var canvasWidth: Float = 1920f
    var canvasHeight: Float = 1080f
    var density: Float = 1.0f

    var activeBannerWord: String by mutableStateOf("")
    var bannerAlpha: Float by mutableFloatStateOf(0f)
    var elapsedTime: Float = 0f

    // Session Wind-Down Phase State (Compose Reactive State)
    private var _sessionPhase by mutableStateOf(SessionPhase.PLAYING)
    var sessionPhase: SessionPhase
        get() = _sessionPhase
        set(value) {
            if (_sessionPhase != value) {
                _sessionPhase = value
                refreshMusicSuspension()
            }
        }
    var sessionTimerMinutes: Int = 0 // 0 = off, 5, 10, 15
    var sessionElapsedSeconds: Float = 0f
    var screenDimAlpha: Float by mutableFloatStateOf(0f)

    val isWindDownComplete: Boolean
        get() = sessionPhase == SessionPhase.COMPLETED

    // Auto-Rotate World State
    var isAutoRotateEnabled: Boolean = false
    private var autoRotateTimer: Float = 0f

    // First-run tutorial: a gentle "tap here" hand plus a spoken prompt, shown once per world.
    var isTutorialEnabled: Boolean = false
    var onTutorialFinished: ((WorldType) -> Unit)? = null
    var isTutorialActive: Boolean = false
        private set
    var tutorialStage: TutorialStage = TutorialStage.HINTING
        private set
    var tutorialTime: Float = 0f
        private set
    var hasTutorialTarget: Boolean = false
        private set
    var tutorialTargetX: Float = 0f
        private set
    var tutorialTargetY: Float = 0f
        private set
    var tutorialTargetRadius: Float = 0f
        private set
    private var tutorialHitRadius: Float = 0f
    private var tutorialTapCount = 0
    private var tutorialPromptTimer = 0f
    private var tutorialPromptsSpoken = 0
    private var tutorialCelebrateTimer = 0f
    private var tutorialPraised = false
    private var tutorialTargetBubble: BubbleActor? = null
    private var tutorialTargetDrop: Raindrop? = null
    private var persistedSeenWorlds: Set<WorldType> = emptySet()
    private val tutorialDoneThisSession = mutableSetOf<WorldType>()

    val tutorialCelebrationProgress: Float
        get() = if (tutorialStage == TutorialStage.CELEBRATING) {
            (1f - tutorialCelebrateTimer / TUTORIAL_CELEBRATE_SECONDS).coerceIn(0f, 1f)
        } else {
            0f
        }

    // Preallocated object pools to prevent GC allocations during 60 fps play
    val ripplePool = Array(32) { TouchRipple() }
    val particlePool = Array(128) { SplashParticle() }

    // Preallocated pools for drops, flowers, edges
    val raindrops = Array(16) {
        Raindrop(0f, 0f, 42f, 200f, DropColor.RED, 0f).apply { active = false }
    }
    val flowers = Array(24) {
        Flower(0f, DropColor.RED).apply { active = false }
    }
    val stars = List(14) { idx ->
        val cols = 7
        val col = idx % cols
        val row = idx / cols
        StarNode(
            id = idx,
            normX = 0.12f + col * 0.125f + ((idx * 37) % 10 - 5) * 0.005f,
            normY = 0.24f + row * 0.34f + ((idx * 53) % 10 - 5) * 0.008f,
            baseRadiusDp = if (idx % 3 == 0) 24f else 18f,
            twinklePhase = idx * 0.9f
        )
    }
    val constellationEdges = Array(32) {
        ConstellationEdge(0, 0, 0f).apply { active = false }
    }

    // World 5: Shape & Pattern Bloom
    val shapes = listOf(
        ShapeActor(ShapeType.CIRCLE, 0.20f, 0.50f),
        ShapeActor(ShapeType.TRIANGLE, 0.40f, 0.50f),
        ShapeActor(ShapeType.SQUARE, 0.60f, 0.50f),
        ShapeActor(ShapeType.STAR, 0.80f, 0.50f)
    )

    // World 6: Bubble Pop & Count (digits 0-9) and the three alphabet worlds share the bubble engine
    val bubbles = Array(12) {
        BubbleActor(0f, 0f, 48f, 180f, 1, 0f, Color.White).apply { active = false }
    }
    private var bubbleSpawnTimer = 0f
    private var currentBubbleNumber = 0
    private var currentAlphabetIndex = 0

    // Pointer rate-limiting: max 15 Hz retrigger per PointerId (66 ms threshold)
    private val pointerIdSlots = LongArray(MAX_POINTER_SLOTS) { -1L }
    private val pointerLastNanosSlots = LongArray(MAX_POINTER_SLOTS) { 0L }
    private val lastConnectedStarSlots = IntArray(MAX_POINTER_SLOTS) { -1 }
    private val POINTER_RATE_LIMIT_NANOS = 66_000_000L

    // World 1: Animal Choir
    val animals = listOf(
        AnimalActor(AnimalSpecies.COW, 0.16f, 0.56f),
        AnimalActor(AnimalSpecies.DUCK, 0.33f, 0.64f),
        AnimalActor(AnimalSpecies.BIRD, 0.50f, 0.36f),
        AnimalActor(AnimalSpecies.FROG, 0.67f, 0.64f),
        AnimalActor(AnimalSpecies.CAT, 0.84f, 0.56f)
    )

    // World 3: Peek-a-Boo Grove
    val hidingSpots = listOf(
        HidingSpot(HidingSpotType.BUSH, 0.20f, 0.62f),
        HidingSpot(HidingSpotType.LOG, 0.40f, 0.66f),
        HidingSpot(HidingSpotType.BARN, 0.60f, 0.60f),
        HidingSpot(HidingSpotType.POT, 0.80f, 0.64f)
    )
    private var knockCooldown = 1.5f
    private var rainSpawnTimer = 0f
    private var lastProcessedBeatStep = -1

    fun resetSession() {
        sessionElapsedSeconds = 0f
        screenDimAlpha = 0f
        sessionPhase = SessionPhase.PLAYING
    }

    /** Removes bubbles, raindrops and flowers when a world switches between floating and chart. */
    private fun clearFloatingActors() {
        for (bubble in bubbles) bubble.active = false
        for (drop in raindrops) drop.active = false
        for (flower in flowers) flower.active = false
        bubbleSpawnTimer = 0f
        rainSpawnTimer = 0f
        currentBubbleNumber = 0
        currentAlphabetIndex = 0
        resetStaticTiles()
        tutorialTargetBubble = null
        tutorialTargetDrop = null
        hasTutorialTarget = false
    }

    /** Background music stops on the wind-down screen and while the microphone listens. */
    private fun refreshMusicSuspension() {
        notePlayer.setBackgroundMusicSuspended(sessionPhase == SessionPhase.COMPLETED || isVoiceGame)
    }

    private fun refreshVoiceGame() {
        refreshMusicSuspension()
        if (!isVoiceGame) {
            voiceRoundWorld = null
        } else if (voiceRoundWorld != worldType) {
            startVoiceRound()
        }
    }

    private fun startVoiceRound() {
        voiceRoundWorld = worldType
        voiceMatcher = SpokenForms.forWorld(worldType)?.let { SpokenMatcher(it) }
        voiceMatched.fill(false)
        voiceScore = 0
        isVoiceRoundOver = false
        voiceOverElapsed = 0f
        voiceTimeLeft = voiceTimeLimitSeconds.toFloat()
        resetStaticTiles()
        val prompt = voicePrompt()
        activeBannerWord = prompt
        bannerAlpha = 1f
        // A first-run tutorial speaks the same prompt itself
        if (!isTutorialActive) speechManager.speak(prompt, englishTags)
    }

    // "The letters", not "a letter": the phone hears a few said in a row far better than one alone
    private fun voicePrompt(): String =
        if (worldType == WorldType.BUBBLE_COUNT) "Say the numbers!" else "Say the letters!"

    private fun finishVoiceRound() {
        isVoiceRoundOver = true
        voiceOverElapsed = 0f
        val total = staticItemCount
        val timbre = getResolvedTimbre(SynthTimbre.MARIMBA)
        notePlayer.playFrequency(523.25f, timbre, 0.30f, 0.8f)
        notePlayer.playFrequency(659.25f, timbre, 0.26f, 0.8f)
        notePlayer.playFrequency(783.99f, timbre, 0.24f, 0.9f)
        val praise = when {
            voiceScore >= total -> "Wonderful! You said all $total!"
            voiceScore > 0 -> "Great job! $voiceScore out of $total."
            else -> "Time is up. Let's try again!"
        }
        activeBannerWord = praise
        bannerAlpha = 1f
        speechManager.speak(praise, englishTags)
    }

    private fun updateVoiceGame(dt: Float) {
        if (isVoiceRoundOver) {
            voiceOverElapsed += dt
            return
        }
        if (voiceTimeLimitSeconds > 0 && voiceStatus.canHear) {
            voiceTimeLeft = (voiceTimeLeft - dt).coerceAtLeast(0f)
            if (voiceTimeLeft <= 0f) finishVoiceRound()
        }
    }

    /**
     * Called with what the speech recognizer heard, best guess first. Tiles named for the first
     * time turn green and score a point each. Returns how many points were just scored.
     */
    fun onSpeechHeard(alternatives: List<String>): Int {
        if (!wantsMicrophone) return 0
        val matcher = voiceMatcher ?: return 0
        layoutStaticGrid()
        val named = matcher.match(alternatives) { voiceMatched[it] }
        if (named.isEmpty()) return 0

        var scored = 0
        val shown = StringBuilder()
        for (index in named) {
            if (index >= staticItemCount) continue
            if (shown.isNotEmpty()) shown.append("  ")
            shown.append(staticGlyph(index))
            staticPress[index] = 1f
            if (voiceMatched[index]) continue
            voiceMatched[index] = true
            voiceScore++
            scored++
            spawnParticleBurst(
                Offset(staticTileCenterX(index), staticTileCenterY(index)),
                VOICE_GREEN,
                count = 10,
                speed = 170f * density
            )
        }
        activeBannerWord = shown.toString()
        bannerAlpha = 1f

        val note = BabyAudioEngine.PENTATONIC_FREQS[named.first() % BabyAudioEngine.PENTATONIC_FREQS.size]
        if (scored > 0) {
            // A bright two-note chime for a new point; nothing is spoken, so the microphone stays open
            notePlayer.playFrequency(note, getResolvedTimbre(SynthTimbre.MUSIC_BOX), 0.38f, 0.6f)
            notePlayer.playFrequency(note * 1.5f, getResolvedTimbre(SynthTimbre.MUSIC_BOX), 0.28f, 0.7f)
            if (isTutorialActive && tutorialStage == TutorialStage.HINTING) onTutorialTap(hitTarget = true)
            if (voiceScore >= staticItemCount) finishVoiceRound()
        } else {
            notePlayer.playFrequency(note, getResolvedTimbre(SynthTimbre.MUSIC_BOX), 0.20f, 0.3f)
        }
        return scored
    }

    /** Fits every item on one screen, using the column count that gives the largest tiles. */
    fun layoutStaticGrid() {
        val count = staticItemCount
        if (count == 0) return
        val marginX = canvasWidth * 0.025f
        // Leaves the top band free for the spoken-word banner and the parent lock
        val top = maxOf(canvasHeight * 0.20f, canvasHeight * 0.04f + 64f * density)
        val areaWidth = (canvasWidth - marginX * 2f).coerceAtLeast(1f)
        val areaHeight = (canvasHeight - top - canvasHeight * 0.025f).coerceAtLeast(1f)

        var bestCols = 1
        var bestSide = 0f
        for (cols in 1..count) {
            val rows = (count + cols - 1) / cols
            val side = minOf(areaWidth / cols, areaHeight / rows)
            if (side > bestSide) {
                bestSide = side
                bestCols = cols
            }
        }
        staticCols = bestCols
        staticRows = (count + bestCols - 1) / bestCols
        staticCellWidth = areaWidth / staticCols
        staticCellHeight = areaHeight / staticRows
        staticLeft = marginX
        staticTop = top
    }

    private fun staticItemsInRow(row: Int): Int =
        if (row == staticRows - 1) staticItemCount - row * staticCols else staticCols

    /** A shorter last row is centered. */
    private fun staticRowInset(itemsInRow: Int): Float =
        (staticCols - itemsInRow) * staticCellWidth * 0.5f

    fun staticTileCenterX(index: Int): Float {
        val itemsInRow = staticItemsInRow(index / staticCols)
        val col = index % staticCols
        val visualCol = if (isStaticRightToLeft) itemsInRow - 1 - col else col
        return staticLeft + staticRowInset(itemsInRow) + (visualCol + 0.5f) * staticCellWidth
    }

    fun staticTileCenterY(index: Int): Float =
        staticTop + (index / staticCols + 0.5f) * staticCellHeight

    /** Tile under the point, or -1 above the chart. Points beside or below it snap to the nearest tile. */
    fun staticTileIndexAt(x: Float, y: Float): Int {
        if (staticItemCount == 0 || staticCellWidth <= 0f || staticCellHeight <= 0f) return -1
        if (y < staticTop - staticCellHeight * 0.1f) return -1
        val row = ((y - staticTop) / staticCellHeight).toInt().coerceIn(0, staticRows - 1)
        val itemsInRow = staticItemsInRow(row)
        val visualCol = ((x - staticLeft - staticRowInset(itemsInRow)) / staticCellWidth).toInt()
            .coerceIn(0, itemsInRow - 1)
        val col = if (isStaticRightToLeft) itemsInRow - 1 - visualCol else visualCol
        return row * staticCols + col
    }

    private fun resetStaticTiles() {
        staticPress.fill(0f)
        lastStaticTileSlots.fill(-1)
    }

    private fun updateStaticChart(dt: Float) {
        layoutStaticGrid()
        for (i in 0 until staticItemCount) {
            if (staticPress[i] > 0f) {
                staticPress[i] = (staticPress[i] - dt * STATIC_PRESS_DECAY_PER_SECOND).coerceAtLeast(0f)
            }
        }
    }

    private fun handleStaticTouch(pointerId: Long, pos: Offset, normX: Float, isDrag: Boolean) {
        layoutStaticGrid()
        val slot = getOrCreatePointerSlot(pointerId)
        val index = staticTileIndexAt(pos.x, pos.y)
        if (index < 0) {
            lastStaticTileSlots[slot] = -1
            if (!isDrag) {
                notePlayer.playPentatonicAt(normX, getResolvedTimbre(defaultTimbre), 0.24f, 0.45f)
            }
            return
        }
        // A sliding finger speaks each tile once, as it is entered
        if (isDrag && lastStaticTileSlots[slot] == index) return
        lastStaticTileSlots[slot] = index
        activateStaticTile(index)
    }

    private fun activateStaticTile(index: Int) {
        staticPress[index] = 1f
        val center = Offset(staticTileCenterX(index), staticTileCenterY(index))
        val burst = if (ageMode == AgeMode.INFANT_6_12M) 6 else 10
        // Density-scaled so the sparkles clear the tile quickly instead of covering the letter
        val burstSpeed = 170f * density
        if (worldType == WorldType.COLOR_RAIN) {
            val color = DropColor.entries[index]
            spawnParticleBurst(center, color.color, burst, burstSpeed)
            notePlayer.playFrequency(color.freqHz * 1.5f, getResolvedTimbre(SynthTimbre.MARIMBA), 0.36f, 0.5f)
            announceWord(color.label)
        } else if (worldType == WorldType.BUBBLE_COUNT) {
            spawnParticleBurst(center, Color(0xFFFFD166), burst, burstSpeed)
            val note = BabyAudioEngine.PENTATONIC_FREQS[index % BabyAudioEngine.PENTATONIC_FREQS.size]
            notePlayer.playFrequency(note, getResolvedTimbre(SynthTimbre.MUSIC_BOX), 0.38f, 0.6f)
            announceWord("${DIGIT_NAMES[index]}!")
        } else {
            val letter = Alphabets.forWorld(worldType)?.getOrNull(index) ?: return
            spawnParticleBurst(center, Color(0xFFFFD166), burst, burstSpeed)
            announceLetter(index, letter.glyph)
        }
    }

    /** Applies the persisted "tutorial already seen" set and starts/stops the current world's tutorial. */
    fun configureTutorial(seenWorlds: Set<WorldType>) {
        persistedSeenWorlds = seenWorlds
        evaluateTutorial()
    }

    /** Parent "Replay tutorial": forgets every seen tutorial and starts the current world's again. */
    fun restartTutorials() {
        tutorialDoneThisSession.clear()
        persistedSeenWorlds = emptySet()
        stopTutorial()
        evaluateTutorial()
    }

    private fun evaluateTutorial() {
        val needed = isTutorialEnabled &&
            worldType !in persistedSeenWorlds &&
            worldType !in tutorialDoneThisSession
        if (needed && !isTutorialActive) {
            startTutorial()
        } else if (!needed && isTutorialActive) {
            stopTutorial()
        }
    }

    private fun startTutorial() {
        isTutorialActive = true
        tutorialStage = TutorialStage.HINTING
        tutorialTime = 0f
        tutorialTapCount = 0
        tutorialPromptsSpoken = 0
        tutorialPromptTimer = 1.2f
        tutorialPraised = false
        hasTutorialTarget = false
        tutorialTargetBubble = null
        tutorialTargetDrop = null
    }

    private fun stopTutorial() {
        isTutorialActive = false
        hasTutorialTarget = false
        tutorialTargetBubble = null
        tutorialTargetDrop = null
    }

    private fun finishTutorial() {
        val world = worldType
        tutorialDoneThisSession.add(world)
        stopTutorial()
        onTutorialFinished?.invoke(world)
    }

    private fun updateTutorial(dt: Float) {
        if (!isTutorialActive) return
        tutorialTime += dt

        if (tutorialStage == TutorialStage.HINTING) {
            refreshTutorialTarget()
            tutorialPromptTimer -= dt
            if (hasTutorialTarget && tutorialPromptTimer <= 0f && tutorialPromptsSpoken < TUTORIAL_MAX_PROMPTS) {
                tutorialPromptsSpoken++
                tutorialPromptTimer = TUTORIAL_PROMPT_INTERVAL_SECONDS
                announceTutorial(tutorialPrompt())
            }
            if (tutorialTime >= TUTORIAL_TIMEOUT_SECONDS) {
                // Not marked as seen: the hint comes back next time this world opens.
                tutorialDoneThisSession.add(worldType)
                stopTutorial()
            }
        } else {
            tutorialCelebrateTimer -= dt
            if (!tutorialPraised && tutorialCelebrateTimer <= TUTORIAL_CELEBRATE_SECONDS - TUTORIAL_PRAISE_DELAY_SECONDS) {
                tutorialPraised = true
                // Wait for the tapped word to be spoken first, then praise with a happy C-major chime.
                val timbre = getResolvedTimbre(SynthTimbre.MARIMBA)
                notePlayer.playFrequency(523.25f, timbre, 0.30f, 0.8f)
                notePlayer.playFrequency(659.25f, timbre, 0.26f, 0.8f)
                notePlayer.playFrequency(783.99f, timbre, 0.24f, 0.9f)
                announceTutorial("Great job!")
            }
            if (tutorialCelebrateTimer <= 0f) finishTutorial()
        }
    }

    private fun setTutorialTarget(x: Float, y: Float, visualRadius: Float, hitRadius: Float) {
        hasTutorialTarget = true
        tutorialTargetX = x
        tutorialTargetY = y
        tutorialTargetRadius = visualRadius
        tutorialHitRadius = hitRadius
    }

    private fun refreshTutorialTarget() {
        if (isStaticDisplay) {
            layoutStaticGrid()
            setTutorialTarget(
                staticTileCenterX(0),
                staticTileCenterY(0),
                minOf(staticCellWidth, staticCellHeight) * 0.5f,
                maxOf(staticCellWidth, staticCellHeight) * 0.5f
            )
            return
        }
        when (worldType) {
            WorldType.ANIMAL_CHOIR -> {
                val animal = animals[0]
                val hit = getAnimalHitRadiusPx()
                setTutorialTarget(animal.normX * canvasWidth, animal.normY * canvasHeight, hit * 0.8f, hit)
            }
            WorldType.COLOR_RAIN -> {
                var drop = tutorialTargetDrop
                if (drop == null || !drop.active) {
                    drop = raindrops.firstOrNull { it.active }
                    tutorialTargetDrop = drop
                }
                if (drop != null) {
                    setTutorialTarget(drop.x, drop.y, drop.radius, drop.radius + getRaindropHitMarginPx())
                } else {
                    hasTutorialTarget = false
                }
            }
            WorldType.PEEK_A_BOO -> {
                val spot = hidingSpots.firstOrNull { !it.isOpen }
                if (spot != null) {
                    val hit = getHidingSpotHitRadiusPx()
                    setTutorialTarget(spot.normX * canvasWidth, spot.normY * canvasHeight, hit * 0.8f, hit)
                } else {
                    hasTutorialTarget = false
                }
            }
            WorldType.STARLIGHT_LULLABY -> {
                val star = stars[3]
                setTutorialTarget(
                    star.normX * canvasWidth,
                    star.normY * canvasHeight,
                    star.getRadiusPx(density) * 2f,
                    getStarHitRadiusPx()
                )
            }
            WorldType.SHAPE_MATCH -> {
                val shape = shapes[0]
                val hit = getShapeHitRadiusPx()
                setTutorialTarget(shape.normX * canvasWidth, shape.normY * canvasHeight, hit * 0.75f, hit)
            }
            WorldType.BUBBLE_COUNT,
            WorldType.ENGLISH_ALPHABET,
            WorldType.BENGALI_ALPHABET,
            WorldType.ARABIC_ALPHABET -> {
                var bubble = tutorialTargetBubble
                if (bubble == null || !bubble.active || bubble.y < canvasHeight * 0.2f) {
                    bubble = bubbles.firstOrNull { it.active && it.y in (canvasHeight * 0.3f)..(canvasHeight * 0.9f) }
                    tutorialTargetBubble = bubble
                }
                if (bubble != null) {
                    setTutorialTarget(bubble.x, bubble.y, bubble.radius, bubble.radius + getBubbleHitMarginPx())
                } else {
                    hasTutorialTarget = false
                }
            }
        }
    }

    private fun tutorialPrompt(): String = when {
        isVoiceGame -> voicePrompt()
        isStaticDisplay && worldType == WorldType.COLOR_RAIN -> "Tap a color!"
        isStaticDisplay -> "Tap a letter!"
        else -> floatingTutorialPrompt()
    }

    private fun floatingTutorialPrompt(): String = when (worldType) {
        WorldType.ANIMAL_CHOIR -> "Tap the ${animals[0].species.displayName.lowercase()}!"
        WorldType.COLOR_RAIN -> "Tap the raindrop!"
        WorldType.PEEK_A_BOO -> "Tap to peek!"
        WorldType.STARLIGHT_LULLABY -> "Touch the star!"
        WorldType.SHAPE_MATCH -> "Tap the ${shapes[0].type.displayName.lowercase()}!"
        WorldType.BUBBLE_COUNT,
        WorldType.ENGLISH_ALPHABET,
        WorldType.BENGALI_ALPHABET,
        WorldType.ARABIC_ALPHABET -> "Pop the bubble!"
    }

    private fun announceTutorial(text: String) {
        activeBannerWord = text
        bannerAlpha = 1f
        speechManager.speak(text, englishTags)
    }

    private fun onTutorialTap(hitTarget: Boolean) {
        tutorialTapCount++
        if (hitTarget || tutorialTapCount >= TUTORIAL_TAPS_TO_PASS) {
            tutorialStage = TutorialStage.CELEBRATING
            tutorialCelebrateTimer = TUTORIAL_CELEBRATE_SECONDS
            tutorialPraised = false
            val cx = if (hasTutorialTarget) tutorialTargetX else canvasWidth / 2f
            val cy = if (hasTutorialTarget) tutorialTargetY else canvasHeight / 2f
            spawnParticleBurst(Offset(cx, cy), Color(0xFFFFD166), count = 14, speed = 260f)
        }
    }

    fun getResolvedTimbre(requestedTimbre: SynthTimbre): SynthTimbre {
        if (!isHalalModeEnabled) return requestedTimbre
        return when (requestedTimbre) {
            SynthTimbre.SOFT_KNOCK -> SynthTimbre.SOFT_KNOCK
            SynthTimbre.MARIMBA -> SynthTimbre.MARIMBA
            SynthTimbre.ANIMAL_MEOW, SynthTimbre.ANIMAL_CHIRP -> requestedTimbre
            else -> SynthTimbre.SOFT_KNOCK // Restrict wind/horns/kalimba/music box to Duff / Soft Knock
        }
    }

    fun getAnimalHitRadiusPx(): Float {
        val baseRadius = minOf(canvasWidth, canvasHeight) * (if (ageMode == AgeMode.INFANT_6_12M) 0.22f else 0.16f)
        val minInfantTargetRadiusPx = 48f * density
        return if (ageMode == AgeMode.INFANT_6_12M) maxOf(baseRadius, minInfantTargetRadiusPx) else baseRadius
    }

    fun getRaindropHitMarginPx(): Float {
        val baseMargin = if (ageMode == AgeMode.INFANT_6_12M) 48f * density else 32f * density
        val minInfantTargetRadiusPx = 48f * density
        return if (ageMode == AgeMode.INFANT_6_12M) maxOf(baseMargin, minInfantTargetRadiusPx) else baseMargin
    }

    fun getHidingSpotHitRadiusPx(): Float {
        val baseRadius = minOf(canvasWidth, canvasHeight) * 0.18f
        val minInfantTargetRadiusPx = 48f * density
        return if (ageMode == AgeMode.INFANT_6_12M) maxOf(baseRadius, minInfantTargetRadiusPx) else baseRadius
    }

    fun getStarHitRadiusPx(): Float {
        val baseRadius = minOf(canvasWidth, canvasHeight) * 0.12f
        val minInfantTargetRadiusPx = 48f * density
        return if (ageMode == AgeMode.INFANT_6_12M) maxOf(baseRadius, minInfantTargetRadiusPx) else baseRadius
    }

    fun getShapeHitRadiusPx(): Float {
        val baseRadius = minOf(canvasWidth, canvasHeight) * 0.16f
        val minInfantTargetRadiusPx = 48f * density
        return if (ageMode == AgeMode.INFANT_6_12M) maxOf(baseRadius, minInfantTargetRadiusPx) else baseRadius
    }

    fun getBubbleHitMarginPx(): Float {
        val baseMargin = if (ageMode == AgeMode.INFANT_6_12M) 48f * density else 32f * density
        val minInfantTargetRadiusPx = 48f * density
        return if (ageMode == AgeMode.INFANT_6_12M) maxOf(baseMargin, minInfantTargetRadiusPx) else baseMargin
    }

    fun update(dt: Float) {
        val clampedDt = dt.coerceIn(0.001f, 0.05f)
        elapsedTime += clampedDt

        // 1. Session Wind-Down Timer Step
        if (sessionTimerMinutes > 0 && sessionPhase != SessionPhase.COMPLETED) {
            sessionElapsedSeconds += clampedDt
            val totalSeconds = sessionTimerMinutes * 60f
            val remainingSeconds = totalSeconds - sessionElapsedSeconds

            if (remainingSeconds <= 45f) {
                sessionPhase = SessionPhase.WINDING_DOWN
                val progress = (1f - (remainingSeconds / 45f)).coerceIn(0f, 1f)
                screenDimAlpha = progress * 0.85f
            }

            if (sessionElapsedSeconds >= totalSeconds) {
                sessionPhase = SessionPhase.COMPLETED
                screenDimAlpha = 0.92f
            }
        }

        if (sessionPhase == SessionPhase.COMPLETED) return

        // 2. UI-Thread Multi-Step Beat Clock Processing (Handles every step since last frame with wrap-around)
        val currentStep = notePlayer.getBeatStep()
        if (lastProcessedBeatStep == -1) {
            lastProcessedBeatStep = currentStep
        } else if (currentStep != lastProcessedBeatStep) {
            var stepToProcess = (lastProcessedBeatStep + 1) % 16
            while (true) {
                if (worldType == WorldType.ANIMAL_CHOIR) {
                    for (animal in animals) {
                        if (animal.isLooping && stepToProcess in animal.species.loopSteps) {
                            notePlayer.playFrequency(
                                freqHz = animal.species.baseFreq,
                                timbre = getResolvedTimbre(animal.species.timbre),
                                volume = 0.26f,
                                durationSeconds = 0.36f
                            )
                            animal.beatPulse = 1f
                            animal.scaleVelocity = 3.2f
                        }
                    }
                }
                if (stepToProcess == currentStep) break
                stepToProcess = (stepToProcess + 1) % 16
            }
            lastProcessedBeatStep = currentStep
        }

        // 3. Auto-Rotate World Timer Step (paused while a first-run tutorial is teaching
        // and while a "say it" round is being played)
        if (isAutoRotateEnabled && !isTutorialActive && !wantsMicrophone) {
            autoRotateTimer += clampedDt
            if (autoRotateTimer >= 45f) {
                autoRotateTimer = 0f
                val nextIdx = (worldType.ordinal + 1) % WorldType.entries.size
                worldType = WorldType.entries[nextIdx]
                announceWord("Entering ${worldType.title}")
            }
        }

        // 4. Banner Alpha Decay
        if (bannerAlpha > 0f) {
            bannerAlpha = (bannerAlpha - clampedDt * 0.45f).coerceAtLeast(0f)
        }

        // 5. Update Preallocated Object Pools
        for (r in ripplePool) {
            if (!r.active) continue
            r.progress += clampedDt * 1.4f
            if (r.progress >= 1f) r.active = false
        }

        for (p in particlePool) {
            if (!p.active) continue
            p.x += p.vx * clampedDt
            p.y += p.vy * clampedDt
            if (worldType == WorldType.COLOR_RAIN) {
                p.vy += 420f * clampedDt
            }
            p.alpha -= clampedDt * 1.35f
            if (p.alpha <= 0f) p.active = false
        }

        // 6. World-specific updates
        when (worldType) {
            WorldType.ANIMAL_CHOIR -> updateAnimalChoir(clampedDt)
            WorldType.COLOR_RAIN ->
                if (isStaticDisplay) updateStaticChart(clampedDt) else updateColorRain(clampedDt)
            WorldType.PEEK_A_BOO -> updatePeekABoo(clampedDt)
            WorldType.STARLIGHT_LULLABY -> updateStarlight(clampedDt)
            WorldType.SHAPE_MATCH -> updateShapeMatch(clampedDt)
            WorldType.BUBBLE_COUNT,
            WorldType.ENGLISH_ALPHABET,
            WorldType.BENGALI_ALPHABET,
            WorldType.ARABIC_ALPHABET ->
                if (isStaticDisplay) updateStaticChart(clampedDt) else updateBubbleCount(clampedDt)
        }

        if (isVoiceGame) updateVoiceGame(clampedDt)
        updateTutorial(clampedDt)
    }

    private fun updateAnimalChoir(dt: Float) {
        val stiffness = 140f
        val damping = 12f
        for (animal in animals) {
            val displacement = 1f - animal.scale
            val accel = displacement * stiffness - animal.scaleVelocity * damping
            animal.scaleVelocity += accel * dt
            animal.scale += animal.scaleVelocity * dt
            animal.beatPulse = (animal.beatPulse - dt * 2.5f).coerceAtLeast(0f)
        }
    }

    private fun updateColorRain(dt: Float) {
        rainSpawnTimer -= dt
        var activeCount = 0
        for (d in raindrops) {
            if (d.active) activeCount++
        }

        if (rainSpawnTimer <= 0f && activeCount < 9) {
            rainSpawnTimer = if (ageMode == AgeMode.INFANT_6_12M) 1.35f else 0.95f
            val colorType = DropColor.entries[Random.nextInt(DropColor.entries.size)]
            val margin = canvasWidth * 0.1f

            for (d in raindrops) {
                if (!d.active) {
                    val dropRadiusPx = if (ageMode == AgeMode.INFANT_6_12M) 52f * density else 42f * density
                    d.reset(
                        px = Random.nextFloat() * (canvasWidth - margin * 2f) + margin,
                        py = canvasHeight * 0.16f,
                        rad = dropRadiusPx,
                        spdY = canvasHeight * (if (ageMode == AgeMode.INFANT_6_12M) 0.14f else 0.19f),
                        col = colorType,
                        wobble = Random.nextFloat() * 6.28f
                    )
                    break
                }
            }
        }

        val groundY = canvasHeight * 0.86f
        for (drop in raindrops) {
            if (!drop.active) continue
            drop.y += drop.speedY * dt
            drop.wobblePhase += dt * 2.2f // Photosensitivity safe oscillation (< 2.5 Hz)
            if (drop.y >= groundY) {
                sproutFlowerAt(drop.x, drop.colorType, playSound = false)
                drop.active = false
            }
        }

        for (flower in flowers) {
            if (!flower.active) continue
            flower.bloomProgress = (flower.bloomProgress + dt * 2.2f).coerceAtMost(1f)
            flower.swayPhase += dt * 2.0f // Photosensitivity safe sway (< 2.5 Hz)
        }
    }

    private fun updatePeekABoo(dt: Float) {
        knockCooldown -= dt
        if (knockCooldown <= 0f) {
            knockCooldown = 3.6f
            val closedSpots = hidingSpots.filter { !it.isOpen }
            if (closedSpots.isNotEmpty()) {
                val chosen = closedSpots[Random.nextInt(closedSpots.size)]
                chosen.isKnocking = true
                chosen.wigglePhase = 1f
                notePlayer.playFrequency(392.00f, getResolvedTimbre(SynthTimbre.SOFT_KNOCK), 0.30f, 0.18f)
            }
        }

        for (spot in hidingSpots) {
            if (spot.wigglePhase > 0f) {
                spot.wigglePhase = (spot.wigglePhase - dt * 1.4f).coerceAtLeast(0f)
                if (spot.wigglePhase == 0f) spot.isKnocking = false
            }
            if (spot.isOpen) {
                spot.openAmount = (spot.openAmount + dt * 3.5f).coerceAtMost(1f)
                spot.openTimer -= dt
                if (spot.openTimer <= 0f) {
                    spot.isOpen = false
                }
            } else {
                spot.openAmount = (spot.openAmount - dt * 2.2f).coerceAtLeast(0f)
            }
        }
    }

    private fun updateStarlight(dt: Float) {
        for (star in stars) {
            star.twinklePhase += dt * 2.0f // Photosensitivity safe twinkle (< 2.5 Hz)
            star.litAmount = (star.litAmount - dt * 0.18f).coerceAtLeast(0.25f)
        }
        for (edge in constellationEdges) {
            if (!edge.active) continue
            edge.alpha -= dt * 0.14f
            if (edge.alpha <= 0f) edge.active = false
        }
    }

    private fun updateShapeMatch(dt: Float) {
        for (s in shapes) {
            s.pulsePhase += dt * 2.0f // Photosensitivity safe pulse (< 2.5 Hz)
            if (s.bloomProgress > 0f) {
                s.bloomProgress = (s.bloomProgress - dt * 1.2f).coerceAtLeast(0f)
            }
        }
    }

    private fun updateBubbleCount(dt: Float) {
        bubbleSpawnTimer -= dt
        var activeCount = 0
        for (b in bubbles) {
            if (b.active) activeCount++
        }

        if (bubbleSpawnTimer <= 0f && activeCount < 8) {
            bubbleSpawnTimer = if (ageMode == AgeMode.INFANT_6_12M) 1.2f else 0.85f
            val margin = canvasWidth * 0.12f
            val rad = if (ageMode == AgeMode.INFANT_6_12M) 56f * density else 46f * density
            val alphabet = Alphabets.forWorld(worldType)

            for (b in bubbles) {
                if (!b.active) {
                    val bubbleColor = listOf(
                        Color(0xFF9BF6FF), Color(0xFFFFADAD), Color(0xFFFFD6A5),
                        Color(0xFFCAFFBF), Color(0xFFBDB2FF)
                    ).random()
                    val px = Random.nextFloat() * (canvasWidth - margin * 2f) + margin
                    val py = canvasHeight * 0.95f
                    val spdY = canvasHeight * (if (ageMode == AgeMode.INFANT_6_12M) 0.12f else 0.16f)
                    val wobble = Random.nextFloat() * 6.28f
                    if (alphabet != null) {
                        val index = currentAlphabetIndex % alphabet.size
                        b.resetLabel(px, py, rad, spdY, index + 1, alphabet[index].glyph, bubbleColor, wobble)
                        currentAlphabetIndex = (index + 1) % alphabet.size
                    } else {
                        b.reset(px, py, rad, spdY, currentBubbleNumber, bubbleColor, wobble)
                        currentBubbleNumber = (currentBubbleNumber + 1) % DIGIT_NAMES.size
                    }
                    break
                }
            }
        }

        for (b in bubbles) {
            if (!b.active) continue
            b.y -= b.speedY * dt
            b.wobblePhase += dt * 2.0f // Photosensitivity safe wobble (< 2.5 Hz)
            if (b.y <= -b.radius * 2f) {
                b.active = false
            }
        }
    }

    fun onPointerDown(pointerId: Long, position: Offset) {
        if (sessionPhase == SessionPhase.COMPLETED) return
        if (shouldRateLimitPointer(pointerId)) return

        val normX = (position.x / maxOf(1f, canvasWidth)).coerceIn(0f, 1f)
        spawnRipple(position, pickRippleColor())

        // A finished "say it" round shows the score; a tap starts the next round
        if (isVoiceGame && isVoiceRoundOver) {
            if (voiceOverElapsed >= VOICE_RESTART_DELAY_SECONDS) startVoiceRound()
            return
        }

        // Evaluate the tutorial hit against the target as it was drawn, before the tap moves anything.
        val trackTutorial = isTutorialActive && tutorialStage == TutorialStage.HINTING
        val tutorialHit = trackTutorial && hasTutorialTarget &&
            hypot(position.x - tutorialTargetX, position.y - tutorialTargetY) <= tutorialHitRadius

        when (worldType) {
            WorldType.ANIMAL_CHOIR -> handleAnimalTouch(position, normX)
            WorldType.COLOR_RAIN ->
                if (isStaticDisplay) handleStaticTouch(pointerId, position, normX, isDrag = false)
                else handleRainTouch(position, normX, isDrag = false)
            WorldType.PEEK_A_BOO -> handlePeekABooTouch(position, normX)
            WorldType.STARLIGHT_LULLABY -> {
                setConnectedStarForPointer(pointerId, -1)
                handleStarlightTouch(pointerId, position, normX, isInitialTap = true)
            }
            WorldType.SHAPE_MATCH -> handleShapeTouch(position, normX)
            WorldType.BUBBLE_COUNT,
            WorldType.ENGLISH_ALPHABET,
            WorldType.BENGALI_ALPHABET,
            WorldType.ARABIC_ALPHABET ->
                if (isStaticDisplay) handleStaticTouch(pointerId, position, normX, isDrag = false)
                else handleBubbleTouch(position, normX, isDrag = false)
        }

        if (trackTutorial) onTutorialTap(tutorialHit)
    }

    fun onPointerMove(pointerId: Long, position: Offset) {
        if (sessionPhase == SessionPhase.COMPLETED) return
        if (isVoiceGame && isVoiceRoundOver) return
        if (shouldRateLimitPointer(pointerId)) return

        val normX = (position.x / maxOf(1f, canvasWidth)).coerceIn(0f, 1f)
        if (isStaticDisplay) {
            handleStaticTouch(pointerId, position, normX, isDrag = true)
            return
        }
        when (worldType) {
            WorldType.COLOR_RAIN -> handleRainTouch(position, normX, isDrag = true)
            WorldType.STARLIGHT_LULLABY -> handleStarlightTouch(pointerId, position, normX, isInitialTap = false)
            WorldType.BUBBLE_COUNT -> handleBubbleTouch(position, normX, isDrag = true)
            WorldType.ENGLISH_ALPHABET,
            WorldType.BENGALI_ALPHABET,
            WorldType.ARABIC_ALPHABET -> handleBubbleTouch(position, normX, isDrag = true)
            else -> {
                if (Random.nextFloat() < 0.25f) {
                    spawnParticleBurst(position, pickRippleColor(), count = 1, speed = 70f)
                }
            }
        }
    }

    fun onPointerUp(pointerId: Long) {
        setConnectedStarForPointer(pointerId, -1)
        clearPointerSlot(pointerId)
    }

    private fun shouldRateLimitPointer(pointerId: Long): Boolean {
        val now = clock.getNanos()
        val slot = getOrCreatePointerSlot(pointerId)
        val last = pointerLastNanosSlots[slot]
        if (now - last < POINTER_RATE_LIMIT_NANOS) {
            return true
        }
        pointerLastNanosSlots[slot] = now
        return false
    }

    private fun getOrCreatePointerSlot(pointerId: Long): Int {
        for (i in 0 until MAX_POINTER_SLOTS) {
            if (pointerIdSlots[i] == pointerId) return i
        }
        for (i in 0 until MAX_POINTER_SLOTS) {
            if (pointerIdSlots[i] == -1L) {
                pointerIdSlots[i] = pointerId
                return i
            }
        }
        return 0
    }

    private fun clearPointerSlot(pointerId: Long) {
        for (i in 0 until MAX_POINTER_SLOTS) {
            if (pointerIdSlots[i] == pointerId) {
                pointerIdSlots[i] = -1L
                pointerLastNanosSlots[i] = 0L
                lastConnectedStarSlots[i] = -1
                lastStaticTileSlots[i] = -1
                break
            }
        }
    }

    private fun getConnectedStarForPointer(pointerId: Long): Int {
        val slot = getOrCreatePointerSlot(pointerId)
        return lastConnectedStarSlots[slot]
    }

    private fun setConnectedStarForPointer(pointerId: Long, starId: Int) {
        val slot = getOrCreatePointerSlot(pointerId)
        lastConnectedStarSlots[slot] = starId
    }

    private fun handleAnimalTouch(pos: Offset, normX: Float) {
        val hitRadius = getAnimalHitRadiusPx()

        var hitAnimal: AnimalActor? = null
        for (animal in animals) {
            val ax = animal.normX * canvasWidth
            val ay = animal.normY * canvasHeight
            if (hypot(pos.x - ax, pos.y - ay) <= hitRadius) {
                hitAnimal = animal
                break
            }
        }

        if (hitAnimal != null) {
            hitAnimal.isLooping = !hitAnimal.isLooping
            hitAnimal.scaleVelocity = 6.5f
            hitAnimal.beatPulse = 1f
            notePlayer.playFrequency(
                freqHz = hitAnimal.species.baseFreq,
                timbre = getResolvedTimbre(hitAnimal.species.timbre),
                volume = 0.42f,
                durationSeconds = 0.55f
            )
            val color = if (ageMode == AgeMode.INFANT_6_12M) {
                hitAnimal.species.highContrastColor
            } else {
                hitAnimal.species.pastelColor
            }
            spawnParticleBurst(
                Offset(hitAnimal.normX * canvasWidth, hitAnimal.normY * canvasHeight),
                color,
                count = if (ageMode == AgeMode.INFANT_6_12M) 4 else 8,
                speed = 210f
            )
            announceWord(hitAnimal.species.displayName)
        } else {
            notePlayer.playPentatonicAt(normX, getResolvedTimbre(defaultTimbre), 0.28f, 0.45f)
        }
    }

    private fun handleRainTouch(pos: Offset, normX: Float, isDrag: Boolean) {
        var poppedDrop: Raindrop? = null
        val extraMargin = getRaindropHitMarginPx()
        for (drop in raindrops) {
            if (!drop.active) continue
            if (hypot(pos.x - drop.x, pos.y - drop.y) <= drop.radius + extraMargin) {
                poppedDrop = drop
                drop.active = false
                break
            }
        }

        if (poppedDrop != null) {
            val col = poppedDrop.colorType.color
            spawnRipple(Offset(poppedDrop.x, poppedDrop.y), col)
            spawnParticleBurst(
                Offset(poppedDrop.x, poppedDrop.y),
                col,
                count = if (ageMode == AgeMode.INFANT_6_12M) 5 else 10,
                speed = 240f
            )
            sproutFlowerAt(poppedDrop.x, poppedDrop.colorType, playSound = true)
            announceWord(poppedDrop.colorType.label)
        } else if (!isDrag) {
            notePlayer.playPentatonicAt(normX, getResolvedTimbre(defaultTimbre), 0.25f, 0.4f)
        }
    }

    private fun sproutFlowerAt(x: Float, colorType: DropColor, playSound: Boolean) {
        for (f in flowers) {
            if (!f.active) {
                f.reset(x, colorType)
                break
            }
        }
        if (playSound) {
            notePlayer.playFrequency(colorType.freqHz * 1.5f, getResolvedTimbre(SynthTimbre.MARIMBA), 0.36f, 0.5f)
        }
    }

    private fun handlePeekABooTouch(pos: Offset, normX: Float) {
        val hitRadius = getHidingSpotHitRadiusPx()
        var touchedSpot: HidingSpot? = null

        for (spot in hidingSpots) {
            val sx = spot.normX * canvasWidth
            val sy = spot.normY * canvasHeight
            if (hypot(pos.x - sx, pos.y - sy) <= hitRadius) {
                touchedSpot = spot
                break
            }
        }

        if (touchedSpot != null) {
            touchedSpot.isOpen = true
            touchedSpot.openTimer = 3.2f
            touchedSpot.wigglePhase = 0.8f
            val idx = hidingSpots.indexOf(touchedSpot)
            val baseFreq = BabyAudioEngine.PENTATONIC_FREQS[idx + 2]
            notePlayer.playFrequency(baseFreq, getResolvedTimbre(SynthTimbre.KALIMBA), 0.38f, 0.55f)
            notePlayer.playFrequency(baseFreq * 1.5f, getResolvedTimbre(SynthTimbre.MUSIC_BOX), 0.30f, 0.65f)

            val col = if (ageMode == AgeMode.INFANT_6_12M) {
                touchedSpot.type.hcAccent
            } else {
                touchedSpot.type.pastelAccent
            }
            spawnParticleBurst(
                Offset(touchedSpot.normX * canvasWidth, touchedSpot.normY * canvasHeight - 40f),
                col,
                count = if (ageMode == AgeMode.INFANT_6_12M) 5 else 9,
                speed = 200f
            )
            announceWord("Peek-a-boo, ${touchedSpot.type.critterName}!")
        } else {
            notePlayer.playPentatonicAt(normX, getResolvedTimbre(SynthTimbre.SOFT_KNOCK), 0.26f, 0.25f)
        }
    }

    private fun handleStarlightTouch(
        pointerId: Long,
        pos: Offset,
        normX: Float,
        isInitialTap: Boolean
    ) {
        val dustColor = if (ageMode == AgeMode.INFANT_6_12M) Color(0xFFFFEA00) else Color(0xFFFFE599)
        if (isInitialTap || Random.nextFloat() < 0.45f) {
            spawnParticleBurst(
                pos,
                dustColor,
                count = if (ageMode == AgeMode.INFANT_6_12M) 3 else 6,
                speed = 85f
            )
        }

        val starHitRadius = getStarHitRadiusPx()
        for (star in stars) {
            val sx = star.normX * canvasWidth
            val sy = star.normY * canvasHeight
            if (hypot(pos.x - sx, pos.y - sy) <= starHitRadius) {
                val prevId = getConnectedStarForPointer(pointerId)
                if (prevId != star.id) {
                    star.litAmount = 1f
                    setConnectedStarForPointer(pointerId, star.id)
                    val noteIdx = star.id % BabyAudioEngine.PENTATONIC_FREQS.size
                    notePlayer.playFrequency(
                        BabyAudioEngine.PENTATONIC_FREQS[noteIdx],
                        getResolvedTimbre(SynthTimbre.MUSIC_BOX),
                        0.34f,
                        1.1f
                    )
                    if (prevId != -1) {
                        for (edge in constellationEdges) {
                            if (!edge.active) {
                                edge.reset(prevId, star.id)
                                break
                            }
                        }
                    }
                }
                return
            }
        }

        if (isInitialTap) {
            notePlayer.playPentatonicAt(normX, getResolvedTimbre(SynthTimbre.MUSIC_BOX), 0.24f, 0.9f)
        }
    }

    private fun handleShapeTouch(pos: Offset, normX: Float) {
        val hitRadius = getShapeHitRadiusPx()
        var hitShape: ShapeActor? = null

        for (s in shapes) {
            val sx = s.normX * canvasWidth
            val sy = s.normY * canvasHeight
            if (hypot(pos.x - sx, pos.y - sy) <= hitRadius) {
                hitShape = s
                break
            }
        }

        if (hitShape != null) {
            hitShape.bloomProgress = 1f
            notePlayer.playFrequency(hitShape.type.freqHz, getResolvedTimbre(SynthTimbre.KALIMBA), 0.38f, 0.65f)
            notePlayer.playFrequency(hitShape.type.freqHz * 1.5f, getResolvedTimbre(SynthTimbre.MUSIC_BOX), 0.28f, 0.75f)

            val col = if (ageMode == AgeMode.INFANT_6_12M) hitShape.type.hcColor else hitShape.type.pastelColor
            spawnParticleBurst(
                Offset(hitShape.normX * canvasWidth, hitShape.normY * canvasHeight),
                col,
                count = if (ageMode == AgeMode.INFANT_6_12M) 6 else 12,
                speed = 220f
            )
            announceWord(hitShape.type.displayName)
        } else {
            notePlayer.playPentatonicAt(normX, getResolvedTimbre(SynthTimbre.KALIMBA), 0.26f, 0.4f)
        }
    }

    private fun handleBubbleTouch(pos: Offset, normX: Float, isDrag: Boolean) {
        var poppedBubble: BubbleActor? = null
        val margin = getBubbleHitMarginPx()

        for (b in bubbles) {
            if (!b.active) continue
            if (hypot(pos.x - b.x, pos.y - b.y) <= b.radius + margin) {
                poppedBubble = b
                b.active = false
                break
            }
        }

        if (poppedBubble != null) {
            spawnRipple(Offset(poppedBubble.x, poppedBubble.y), poppedBubble.color)
            spawnParticleBurst(
                Offset(poppedBubble.x, poppedBubble.y),
                poppedBubble.color,
                count = if (ageMode == AgeMode.INFANT_6_12M) 6 else 10,
                speed = 220f
            )

            if (worldType.isAlphabet) {
                announceLetter((poppedBubble.number - 1).coerceAtLeast(0), poppedBubble.label)
            } else {
                val digit = poppedBubble.number.coerceIn(0, DIGIT_NAMES.size - 1)
                val baseFreq = BabyAudioEngine.PENTATONIC_FREQS[digit % BabyAudioEngine.PENTATONIC_FREQS.size]
                notePlayer.playFrequency(baseFreq, getResolvedTimbre(SynthTimbre.MUSIC_BOX), 0.38f, 0.6f)
                announceWord("${DIGIT_NAMES[digit]}!")
            }
        } else if (!isDrag) {
            notePlayer.playPentatonicAt(normX, getResolvedTimbre(SynthTimbre.MUSIC_BOX), 0.24f, 0.45f)
        }
    }

    /** Chimes and speaks one alphabet letter in its native voice (e.g. Arabic "baa", Bengali "ko"). */
    private fun announceLetter(index: Int, glyph: String) {
        val baseFreq = BabyAudioEngine.PENTATONIC_FREQS[index % BabyAudioEngine.PENTATONIC_FREQS.size]
        notePlayer.playFrequency(baseFreq, getResolvedTimbre(SynthTimbre.MUSIC_BOX), 0.38f, 0.6f)
        val spoken = Alphabets.forWorld(worldType)?.getOrNull(index)?.spoken ?: glyph
        activeBannerWord = if (worldType == WorldType.ARABIC_ALPHABET) "$glyph  $spoken" else glyph
        bannerAlpha = 1f
        speechManager.speakLetter(glyph, spoken, worldType.speechLanguageTags)
    }

    private fun announceWord(
        word: String,
        spoken: String = word,
        languageTags: List<String> = englishTags
    ) {
        activeBannerWord = word
        bannerAlpha = 1f
        if (ageMode != AgeMode.INFANT_6_12M ||
            worldType == WorldType.PEEK_A_BOO ||
            worldType == WorldType.SHAPE_MATCH ||
            worldType.isBubbleWorld ||
            isStaticDisplay
        ) {
            speechManager.speak(spoken, languageTags)
        }
    }

    private fun spawnRipple(pos: Offset, color: Color) {
        for (r in ripplePool) {
            if (!r.active) {
                r.reset(pos.x, pos.y, color)
                break
            }
        }
    }

    private fun spawnParticleBurst(pos: Offset, color: Color, count: Int, speed: Float) {
        var spawned = 0
        for (p in particlePool) {
            if (!p.active) {
                val angle = Random.nextFloat() * 2f * PI.toFloat()
                val mag = (0.35f + Random.nextFloat() * 0.65f) * speed
                p.reset(
                    px = pos.x,
                    py = pos.y,
                    velX = cos(angle) * mag,
                    velY = sin(angle) * mag - 40f,
                    col = color,
                    rad = if (ageMode == AgeMode.INFANT_6_12M) 12f * density else 9f * density
                )
                spawned++
                if (spawned >= count) break
            }
        }
    }

    private fun pickRippleColor(): Color {
        return if (ageMode == AgeMode.INFANT_6_12M) {
            listOf(Color(0xFFFFEA00), Color(0xFF00E5FF), Color(0xFFFF1744), Color(0xFFFFFFFF))
                .random()
        } else {
            listOf(Color(0xFFFFD6A5), Color(0xFFCAFFBF), Color(0xFF9BF6FF), Color(0xFFFFADAD))
                .random()
        }
    }
}
