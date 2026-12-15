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

/**
 * 60+ fps frame-rate-independent simulation engine managing all six play worlds.
 * Decoupled via [NotePlayer], [WordSpeaker], and [GameClock] interfaces for 100% unit testability.
 */
class GameSimulation(
    private val notePlayer: NotePlayer,
    private val speechManager: WordSpeaker,
    private val clock: GameClock = SystemGameClock()
) {
    private var _worldType by mutableStateOf(WorldType.ANIMAL_CHOIR)
    var worldType: WorldType
        get() = _worldType
        set(value) {
            _worldType = value
            activeBannerWord = ""
            bannerAlpha = 0f
            autoRotateTimer = 0f
            bubbleSpawnTimer = 0f
            currentBubbleNumber = 1
            currentAlphabetIndex = 0
            for (bubble in bubbles) {
                bubble.active = false
            }
        }

    var ageMode: AgeMode by mutableStateOf(AgeMode.TODDLER_12_24M)
    var defaultTimbre: SynthTimbre by mutableStateOf(SynthTimbre.MARIMBA)
    var isHalalModeEnabled: Boolean by mutableStateOf(false)

    var canvasWidth: Float = 1920f
    var canvasHeight: Float = 1080f
    var density: Float = 1.0f

    var activeBannerWord: String by mutableStateOf("")
    var bannerAlpha: Float by mutableFloatStateOf(0f)
    var elapsedTime: Float = 0f

    // Session Wind-Down Phase State (Compose Reactive State)
    var sessionPhase: SessionPhase by mutableStateOf(SessionPhase.PLAYING)
    var sessionTimerMinutes: Int = 0 // 0 = off, 5, 10, 15
    var sessionElapsedSeconds: Float = 0f
    var screenDimAlpha: Float by mutableFloatStateOf(0f)

    val isWindDownComplete: Boolean
        get() = sessionPhase == SessionPhase.COMPLETED

    // Auto-Rotate World State
    var isAutoRotateEnabled: Boolean = false
    private var autoRotateTimer: Float = 0f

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

    // World 6: Bubble Pop & Count
    val bubbles = Array(12) {
        BubbleActor(0f, 0f, 48f, 180f, 1, 0f, Color.White).apply { active = false }
    }
    private var bubbleSpawnTimer = 0f
    private var currentBubbleNumber = 1
    private var currentAlphabetIndex = 0
    private val englishAlphabet = ('A'..'Z').map(Char::toString)
    private val bengaliAlphabet = listOf(
        "অ", "আ", "ই", "ঈ", "উ", "ঊ", "ঋ", "এ", "ঐ", "ও", "ঔ",
        "ক", "খ", "গ", "ঘ", "ঙ", "চ", "ছ", "জ", "ঝ", "ঞ",
        "ট", "ঠ", "ড", "ঢ", "ণ", "ত", "থ", "দ", "ধ", "ন",
        "প", "ফ", "ব", "ভ", "ম", "য", "র", "ল", "শ", "ষ", "স", "হ",
        "ড়", "ঢ়", "য়", "ৎ", "ং", "ঃ", "ঁ"
    )
    private val arabicAlphabet = listOf(
        "ا", "ب", "ت", "ث", "ج", "ح", "خ", "د", "ذ", "ر", "ز",
        "س", "ش", "ص", "ض", "ط", "ظ", "ع", "غ", "ف", "ق", "ك",
        "ل", "م", "ن", "ه", "و", "ي"
    )

    // Pointer rate-limiting: max 15 Hz retrigger per PointerId (66 ms threshold)
    private val MAX_POINTER_SLOTS = 32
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

        // 3. Auto-Rotate World Timer Step
        if (isAutoRotateEnabled) {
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
            WorldType.COLOR_RAIN -> updateColorRain(clampedDt)
            WorldType.PEEK_A_BOO -> updatePeekABoo(clampedDt)
            WorldType.STARLIGHT_LULLABY -> updateStarlight(clampedDt)
            WorldType.SHAPE_MATCH -> updateShapeMatch(clampedDt)
            WorldType.BUBBLE_COUNT -> updateBubbleCount(clampedDt)
            WorldType.ENGLISH_ALPHABET,
            WorldType.BENGALI_ALPHABET,
            WorldType.ARABIC_ALPHABET -> updateBubbleCount(clampedDt)
        }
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
            val alphabet = when (worldType) {
                WorldType.ENGLISH_ALPHABET -> englishAlphabet
                WorldType.BENGALI_ALPHABET -> bengaliAlphabet
                WorldType.ARABIC_ALPHABET -> arabicAlphabet
                else -> null
            }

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
                        b.resetLabel(px, py, rad, spdY, index + 1, alphabet[index], bubbleColor, wobble)
                        currentAlphabetIndex = (index + 1) % alphabet.size
                    } else {
                        b.reset(px, py, rad, spdY, currentBubbleNumber, bubbleColor, wobble)
                        currentBubbleNumber = if (currentBubbleNumber >= 5) 1 else currentBubbleNumber + 1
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

        when (worldType) {
            WorldType.ANIMAL_CHOIR -> handleAnimalTouch(position, normX)
            WorldType.COLOR_RAIN -> handleRainTouch(position, normX, isDrag = false)
            WorldType.PEEK_A_BOO -> handlePeekABooTouch(position, normX)
            WorldType.STARLIGHT_LULLABY -> {
                setConnectedStarForPointer(pointerId, -1)
                handleStarlightTouch(pointerId, position, normX, isInitialTap = true)
            }
            WorldType.SHAPE_MATCH -> handleShapeTouch(position, normX)
            WorldType.BUBBLE_COUNT -> handleBubbleTouch(position, normX, isDrag = false)
            WorldType.ENGLISH_ALPHABET,
            WorldType.BENGALI_ALPHABET,
            WorldType.ARABIC_ALPHABET -> handleBubbleTouch(position, normX, isDrag = false)
        }
    }

    fun onPointerMove(pointerId: Long, position: Offset) {
        if (sessionPhase == SessionPhase.COMPLETED) return
        if (shouldRateLimitPointer(pointerId)) return

        val normX = (position.x / maxOf(1f, canvasWidth)).coerceIn(0f, 1f)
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
            val col = if (ageMode == AgeMode.INFANT_6_12M) {
                poppedDrop.colorType.highContrast
            } else {
                poppedDrop.colorType.pastel
            }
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

            val isAlphabetWorld = worldType in setOf(
                WorldType.ENGLISH_ALPHABET,
                WorldType.BENGALI_ALPHABET,
                WorldType.ARABIC_ALPHABET
            )
            val numIdx = if (isAlphabetWorld) {
                (poppedBubble.number - 1).coerceAtLeast(0)
            } else {
                (poppedBubble.number - 1).coerceIn(0, 4)
            }
            val baseFreq = BabyAudioEngine.PENTATONIC_FREQS[numIdx * 2 % BabyAudioEngine.PENTATONIC_FREQS.size]

            notePlayer.playFrequency(baseFreq, getResolvedTimbre(SynthTimbre.MUSIC_BOX), 0.38f, 0.6f)
            if (isAlphabetWorld) {
                announceWord(poppedBubble.label)
            } else {
                val numberNames = arrayOf("One", "Two", "Three", "Four", "Five")
                val numIdxForName = (poppedBubble.number - 1).coerceIn(0, 4)
                announceWord("${numberNames[numIdxForName]}!")
            }
        } else if (!isDrag) {
            notePlayer.playPentatonicAt(normX, getResolvedTimbre(SynthTimbre.MUSIC_BOX), 0.24f, 0.45f)
        }
    }

    private fun announceWord(word: String) {
        activeBannerWord = word
        bannerAlpha = 1f
        if (ageMode == AgeMode.TODDLER_12_24M || worldType in setOf(WorldType.PEEK_A_BOO, WorldType.SHAPE_MATCH, WorldType.BUBBLE_COUNT)) {
            speechManager.speak(word)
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
