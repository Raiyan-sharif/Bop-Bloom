package raiyan.student.bopandbloom.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.engine.TutorialStage
import raiyan.student.bopandbloom.engine.VoiceInputStatus
import raiyan.student.bopandbloom.model.*
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

// Paints, brushes and palettes are reused across frames; all drawing happens on the UI thread.
private val glyphPaint = Paint().apply {
    isAntiAlias = true
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
}
private val labelPaint = Paint().apply {
    isAntiAlias = true
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
}
private val glyphBounds = android.graphics.Rect()
private val softSkyBrush = Brush.verticalGradient(listOf(Color(0xFFDFF3FF), Color(0xFFF7FBFF)))
private val INK = Color(0xFF1E293B)
private val TILE_COLORS = arrayOf(
    Color(0xFFEF476F), Color(0xFFF78C35), Color(0xFF22B573), Color(0xFF06A6D4),
    Color(0xFF8B5CF6), Color(0xFFEC4899), Color(0xFF3B82F6), Color(0xFF14A89A)
)
private val TILE_COLORS_HIGH_CONTRAST = arrayOf(
    Color(0xFFFFEA00), Color(0xFF00E5FF), Color(0xFFFFFFFF), Color(0xFF00E676)
)
private val BACKDROP_COLORS = arrayOf(
    Color(0xFF9BF6FF), Color(0xFFFFD6A5), Color(0xFFCAFFBF), Color(0xFFBDB2FF)
)
private val VOICE_GREEN = Color(0xFF22C55E)
private val VOICE_GREEN_DARK = Color(0xFF15803D)
private val HUD_DARK = Color(0xFF2B2D42)
private val HUD_GOLD = Color(0xFFFFD166)
private val hudStarPath = Path()

// HUD texts are rebuilt only when their numbers change
private var hudScoreKey = -1
private var hudScoreText = ""
private var hudTimeKey = -1
private var hudTimeText = ""

fun DrawScope.renderGameWorld(sim: GameSimulation) {
    val isHighContrast = sim.ageMode == AgeMode.INFANT_6_12M
    val d = sim.density

    if (sim.isStaticDisplay) {
        drawStaticChart(sim, isHighContrast)
    } else when (sim.worldType) {
        WorldType.ANIMAL_CHOIR -> drawAnimalChoirWorld(sim, isHighContrast)
        WorldType.COLOR_RAIN -> drawColorRainWorld(sim, isHighContrast)
        WorldType.PEEK_A_BOO -> drawPeekABooWorld(sim, isHighContrast)
        WorldType.STARLIGHT_LULLABY -> drawStarlightWorld(sim, isHighContrast)
        WorldType.SHAPE_MATCH -> drawShapeMatchWorld(sim, isHighContrast)
        WorldType.BUBBLE_COUNT -> drawBubbleCountWorld(sim, isHighContrast)
        WorldType.ENGLISH_ALPHABET,
        WorldType.BENGALI_ALPHABET,
        WorldType.ARABIC_ALPHABET -> drawBubbleCountWorld(sim, isHighContrast)
    }

    // Universal touch ripples & celebratory particles across all worlds
    for (ripple in sim.ripplePool) {
        if (!ripple.active) continue
        val radius = (24f + ripple.progress * 145f) * d
        val alpha = (1f - ripple.progress).coerceIn(0f, 1f)
        drawCircle(
            color = ripple.color.copy(alpha = alpha * 0.7f),
            radius = radius,
            center = Offset(ripple.x, ripple.y),
            style = Stroke(width = if (isHighContrast) 10f * d else 6f * d)
        )
    }

    for (p in sim.particlePool) {
        if (!p.active) continue
        drawCircle(
            color = p.color.copy(alpha = p.alpha.coerceIn(0f, 1f)),
            radius = p.radius,
            center = Offset(p.x, p.y)
        )
    }

    drawTutorialHint(sim, isHighContrast)

    if (sim.isVoiceGame) drawVoiceGameOverlay(sim, d)

    // Floating spoken vocabulary banner (12-24m mode & Peek-a-Boo & Shapes & Bubbles)
    if (sim.bannerAlpha > 0.02f && sim.activeBannerWord.isNotEmpty()) {
        drawWordPill(sim.activeBannerWord, sim.bannerAlpha, isHighContrast, d)
    }

    // Gentle Session Wind-Down Screen Dimming
    if (sim.screenDimAlpha > 0.01f) {
        drawRect(Color.Black.copy(alpha = sim.screenDimAlpha.coerceIn(0f, 0.95f)))
    }
}

private fun DrawScope.drawAnimalChoirWorld(sim: GameSimulation, isHC: Boolean) {
    val w = size.width
    val h = size.height
    val d = sim.density

    // Sky & Meadow
    if (isHC) {
        drawRect(Color(0xFF0A0E1A))
        drawRect(
            color = Color(0xFF14213D),
            topLeft = Offset(0f, h * 0.62f),
            size = Size(w, h * 0.38f)
        )
    } else {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFFD8F3DC), Color(0xFFFFF3B0))
            )
        )
        drawOval(
            color = Color(0xFF95D5B2),
            topLeft = Offset(-w * 0.15f, h * 0.56f),
            size = Size(w * 1.3f, h * 0.65f)
        )
    }

    val baseRadius = sim.getAnimalHitRadiusPx() * 0.75f

    for (animal in sim.animals) {
        val cx = animal.normX * w
        val cy = animal.normY * h
        val primary = if (isHC) animal.species.highContrastColor else animal.species.pastelColor

        // Active beat-loop halo ring
        if (animal.isLooping) {
            val haloScale = 1.24f + animal.beatPulse * 0.18f
            drawCircle(
                color = primary.copy(alpha = 0.45f),
                radius = baseRadius * haloScale,
                center = Offset(cx, cy),
                style = Stroke(width = if (isHC) 12f * d else 8f * d)
            )
        }

        scale(scale = animal.scale, pivot = Offset(cx, cy)) {
            drawAnimalCharacter(animal.species, Offset(cx, cy), baseRadius, primary, isHC, d)
        }
    }
}

private fun DrawScope.drawAnimalCharacter(
    species: AnimalSpecies,
    center: Offset,
    r: Float,
    bodyColor: Color,
    isHC: Boolean,
    density: Float
) {
    val outlineColor = if (isHC) Color.Black else Color(0xFF3D405B)
    val strokeW = if (isHC) 7f * density else 4f * density

    // Ears / Horns behind head
    when (species) {
        AnimalSpecies.COW -> {
            drawCircle(Color(0xFFFFD166), r * 0.25f, Offset(center.x - r * 0.65f, center.y - r * 0.75f))
            drawCircle(Color(0xFFFFD166), r * 0.25f, Offset(center.x + r * 0.65f, center.y - r * 0.75f))
        }
        AnimalSpecies.CAT -> {
            val leftEar = Path().apply {
                moveTo(center.x - r * 0.75f, center.y - r * 0.35f)
                lineTo(center.x - r * 0.55f, center.y - r * 1.05f)
                lineTo(center.x - r * 0.15f, center.y - r * 0.7f)
                close()
            }
            val rightEar = Path().apply {
                moveTo(center.x + r * 0.75f, center.y - r * 0.35f)
                lineTo(center.x + r * 0.55f, center.y - r * 1.05f)
                lineTo(center.x + r * 0.15f, center.y - r * 0.7f)
                close()
            }
            drawPath(leftEar, bodyColor)
            drawPath(rightEar, bodyColor)
        }
        AnimalSpecies.FROG -> {
            drawCircle(bodyColor, r * 0.34f, Offset(center.x - r * 0.48f, center.y - r * 0.78f))
            drawCircle(bodyColor, r * 0.34f, Offset(center.x + r * 0.48f, center.y - r * 0.78f))
        }
        else -> Unit
    }

    // Main rounded head
    drawCircle(color = bodyColor, radius = r, center = center)
    drawCircle(color = outlineColor, radius = r, center = center, style = Stroke(width = strokeW))

    // Eyes
    val eyeOffsetY = if (species == AnimalSpecies.FROG) -r * 0.78f else -r * 0.18f
    val eyeOffsetX = if (species == AnimalSpecies.FROG) r * 0.48f else r * 0.34f
    val eyeR = r * 0.14f

    drawCircle(Color.White, eyeR, Offset(center.x - eyeOffsetX, center.y + eyeOffsetY))
    drawCircle(Color.White, eyeR, Offset(center.x + eyeOffsetX, center.y + eyeOffsetY))
    drawCircle(Color(0xFF1D1E2C), eyeR * 0.55f, Offset(center.x - eyeOffsetX, center.y + eyeOffsetY))
    drawCircle(Color(0xFF1D1E2C), eyeR * 0.55f, Offset(center.x + eyeOffsetX, center.y + eyeOffsetY))

    // Snout / Beak / Smile
    when (species) {
        AnimalSpecies.COW -> {
            drawOval(
                color = Color(0xFFFFCAD4),
                topLeft = Offset(center.x - r * 0.48f, center.y + r * 0.08f),
                size = Size(r * 0.96f, r * 0.52f)
            )
            drawCircle(outlineColor, r * 0.06f, Offset(center.x - r * 0.18f, center.y + r * 0.32f))
            drawCircle(outlineColor, r * 0.06f, Offset(center.x + r * 0.18f, center.y + r * 0.32f))
        }
        AnimalSpecies.DUCK, AnimalSpecies.BIRD -> {
            drawOval(
                color = Color(0xFFFF9F1C),
                topLeft = Offset(center.x - r * 0.32f, center.y + r * 0.05f),
                size = Size(r * 0.64f, r * 0.36f)
            )
        }
        else -> {
            drawArc(
                color = outlineColor,
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(center.x - r * 0.32f, center.y + r * 0.04f),
                size = Size(r * 0.64f, r * 0.38f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
        }
    }
}

private fun DrawScope.drawColorRainWorld(sim: GameSimulation, isHC: Boolean) {
    val w = size.width
    val h = size.height
    val d = sim.density

    if (isHC) {
        drawRect(Color(0xFF090D16))
        drawRect(Color(0xFF1B263B), Offset(0f, h * 0.84f), Size(w, h * 0.16f))
    } else {
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFCAF0F8), Color(0xFFEDF6F9)))
        )
        drawRect(Color(0xFFB7E4C7), Offset(0f, h * 0.84f), Size(w, h * 0.16f))
    }

    // Soft clouds along top (density-scaled)
    val cloudColor = if (isHC) Color.White else Color.White.copy(alpha = 0.92f)
    for (i in 0..3) {
        val drift = sin(sim.elapsedTime * 0.6f + i) * 24f * d
        val cx = w * (0.16f + i * 0.23f) + drift
        val cy = h * 0.12f
        drawCircle(cloudColor, 54f * d, Offset(cx - 42f * d, cy + 8f * d))
        drawCircle(cloudColor, 68f * d, Offset(cx, cy))
        drawCircle(cloudColor, 52f * d, Offset(cx + 44f * d, cy + 10f * d))
    }

    // Falling raindrops in their true color; the outline keeps white, black and pale drops visible
    val dropOutline = Stroke(width = (if (isHC) 5f else 2.5f) * d)
    val dropOutlineColor = if (isHC) Color.White else INK.copy(alpha = 0.5f)
    for (drop in sim.raindrops) {
        if (!drop.active) continue
        val c = drop.colorType.color
        val swayX = drop.x + sin(drop.wobblePhase) * 8f * d
        val r = drop.radius
        val dropPath = Path().apply {
            moveTo(swayX, drop.y - r * 1.35f)
            cubicTo(
                swayX + r * 1.15f, drop.y - r * 0.1f,
                swayX + r * 1.05f, drop.y + r * 1.0f,
                swayX, drop.y + r * 1.0f
            )
            cubicTo(
                swayX - r * 1.05f, drop.y + r * 1.0f,
                swayX - r * 1.15f, drop.y - r * 0.1f,
                swayX, drop.y - r * 1.35f
            )
            close()
        }
        drawPath(dropPath, c)
        drawPath(dropPath, dropOutlineColor, style = dropOutline)
    }

    // Sprouted flowers on the meadow
    val groundY = h * 0.85f
    val petalOutline = Stroke(width = 1.5f * d)
    val petalOutlineColor = if (isHC) Color.White.copy(alpha = 0.7f) else INK.copy(alpha = 0.3f)
    for (flower in sim.flowers) {
        if (!flower.active) continue
        val c = flower.colorType.color
        val p = flower.bloomProgress
        val stemTopY = groundY - 68f * p * d
        val sway = sin(flower.swayPhase) * 6f * d
        drawLine(
            color = if (isHC) Color(0xFF00E676) else Color(0xFF52B788),
            start = Offset(flower.x, groundY),
            end = Offset(flower.x + sway, stemTopY),
            strokeWidth = 8f * d,
            cap = StrokeCap.Round
        )
        val petalR = 18f * p * d
        for (k in 0 until 5) {
            val ang = (k * 72f) * (PI.toFloat() / 180f)
            val px = flower.x + sway + cos(ang) * petalR * 1.1f
            val py = stemTopY + sin(ang) * petalR * 1.1f
            drawCircle(c, petalR, Offset(px, py))
            drawCircle(petalOutlineColor, petalR, Offset(px, py), style = petalOutline)
        }
        drawCircle(Color(0xFFFFD166), petalR * 0.75f, Offset(flower.x + sway, stemTopY))
    }
}

private fun DrawScope.drawPeekABooWorld(sim: GameSimulation, isHC: Boolean) {
    val w = size.width
    val h = size.height
    val d = sim.density

    if (isHC) {
        drawRect(Color(0xFF0D1117))
        drawRect(Color(0xFF161B22), Offset(0f, h * 0.68f), Size(w, h * 0.32f))
    } else {
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFFFF1E6), Color(0xFFFDE2E4)))
        )
        drawRect(Color(0xFFA8DADC), Offset(0f, h * 0.68f), Size(w, h * 0.32f))
    }

    val boxSize = sim.getHidingSpotHitRadiusPx() * 1.3f

    for (spot in sim.hidingSpots) {
        val cx = spot.normX * w
        val cy = spot.normY * h
        // Photosensitivity safe wiggle frequency (< 2.7 Hz)
        val wiggleDeg = sin(spot.wigglePhase * 12f) * 9f * spot.wigglePhase

        // Critter popping up behind hiding spot
        if (spot.openAmount > 0.01f) {
            val popOffsetY = -boxSize * 0.65f * spot.openAmount
            val critterColor = if (isHC) Color.White else Color(0xFFFFE5D9)
            drawCircle(critterColor, boxSize * 0.34f, Offset(cx, cy + popOffsetY))
            drawCircle(Color(0xFF1D1E2C), 8f * d, Offset(cx - 18f * d, cy + popOffsetY - 6f * d))
            drawCircle(Color(0xFF1D1E2C), 8f * d, Offset(cx + 18f * d, cy + popOffsetY - 6f * d))
        }

        // Hiding spot foreground
        rotate(degrees = wiggleDeg, pivot = Offset(cx, cy)) {
            val accent = if (isHC) spot.type.hcAccent else spot.type.pastelAccent
            drawRoundRect(
                color = accent,
                topLeft = Offset(cx - boxSize * 0.5f, cy - boxSize * 0.45f),
                size = Size(boxSize, boxSize * 0.9f),
                cornerRadius = CornerRadius(32f * d, 32f * d)
            )
            drawRoundRect(
                color = if (isHC) Color.White else Color(0xFF3D405B),
                topLeft = Offset(cx - boxSize * 0.5f, cy - boxSize * 0.45f),
                size = Size(boxSize, boxSize * 0.9f),
                cornerRadius = CornerRadius(32f * d, 32f * d),
                style = Stroke(width = if (isHC) 7f * d else 4f * d)
            )
        }
    }
}

private fun DrawScope.drawStarlightWorld(sim: GameSimulation, isHC: Boolean) {
    val w = size.width
    val h = size.height
    val d = sim.density

    drawRect(
        brush = Brush.verticalGradient(
            if (isHC) listOf(Color(0xFF000000), Color(0xFF0A1128))
            else listOf(Color(0xFF1D1E3A), Color(0xFF2E294E))
        )
    )

    // Sleepy crescent moon in top-left
    val moonCenter = Offset(w * 0.13f, h * 0.18f)
    drawCircle(Color(0xFFFFF3B0), 56f * d, moonCenter)
    drawCircle(
        if (isHC) Color(0xFF02040A) else Color(0xFF1F203E),
        46f * d,
        Offset(moonCenter.x + 22f * d, moonCenter.y - 12f * d)
    )

    // Glowing constellation lines
    for (edge in sim.constellationEdges) {
        if (!edge.active) continue
        val a = sim.stars.getOrNull(edge.fromId) ?: continue
        val b = sim.stars.getOrNull(edge.toId) ?: continue
        drawLine(
            color = Color(0xFFFFE066).copy(alpha = edge.alpha.coerceIn(0f, 1f) * 0.85f),
            start = Offset(a.normX * w, a.normY * h),
            end = Offset(b.normX * w, b.normY * h),
            strokeWidth = if (isHC) 8f * d else 5f * d,
            cap = StrokeCap.Round
        )
    }

    // Twinkling interactive stars
    for (star in sim.stars) {
        val sx = star.normX * w
        val sy = star.normY * h
        val pulse = 0.85f + 0.15f * sin(star.twinklePhase)
        val baseRadiusPx = star.getRadiusPx(d)
        val glowR = baseRadiusPx * (1.2f + star.litAmount * 1.4f) * pulse
        drawCircle(
            color = Color(0xFFFFD166).copy(alpha = 0.25f + star.litAmount * 0.45f),
            radius = glowR,
            center = Offset(sx, sy)
        )
        drawCircle(
            color = if (star.litAmount > 0.5f) Color(0xFFFFEA00) else Color(0xFFFFF8E7),
            radius = baseRadiusPx * pulse,
            center = Offset(sx, sy)
        )
    }
}

private fun DrawScope.drawShapeMatchWorld(sim: GameSimulation, isHC: Boolean) {
    val w = size.width
    val h = size.height
    val d = sim.density

    if (isHC) {
        drawRect(Color(0xFF0F172A))
    } else {
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFF3E8FF), Color(0xFFE0E7FF)))
        )
    }

    val baseRadius = sim.getShapeHitRadiusPx() * 0.75f

    for (s in sim.shapes) {
        val cx = s.normX * w
        val cy = s.normY * h
        val primary = if (isHC) s.type.hcColor else s.type.pastelColor
        val pulse = 1f + 0.06f * sin(s.pulsePhase) + s.bloomProgress * 0.25f

        if (s.bloomProgress > 0.01f) {
            drawCircle(
                color = primary.copy(alpha = s.bloomProgress * 0.6f),
                radius = baseRadius * (1.3f + s.bloomProgress * 0.4f),
                center = Offset(cx, cy),
                style = Stroke(width = 8f * d)
            )
        }

        scale(scale = pulse, pivot = Offset(cx, cy)) {
            drawShapeObject(s.type, Offset(cx, cy), baseRadius, primary, isHC, d)
        }
    }
}

private fun DrawScope.drawShapeObject(
    type: ShapeType,
    center: Offset,
    r: Float,
    color: Color,
    isHC: Boolean,
    density: Float
) {
    val strokeW = if (isHC) 7f * density else 4f * density
    val outlineColor = if (isHC) Color.White else Color(0xFF334155)

    when (type) {
        ShapeType.CIRCLE -> {
            drawCircle(color = color, radius = r, center = center)
            drawCircle(color = outlineColor, radius = r, center = center, style = Stroke(width = strokeW))
        }
        ShapeType.TRIANGLE -> {
            val triPath = Path().apply {
                moveTo(center.x, center.y - r * 1.15f)
                lineTo(center.x + r * 1.1f, center.y + r * 0.85f)
                lineTo(center.x - r * 1.1f, center.y + r * 0.85f)
                close()
            }
            drawPath(triPath, color)
            drawPath(triPath, outlineColor, style = Stroke(width = strokeW))
        }
        ShapeType.SQUARE -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(center.x - r * 0.85f, center.y - r * 0.85f),
                size = Size(r * 1.7f, r * 1.7f),
                cornerRadius = CornerRadius(24f * density, 24f * density)
            )
            drawRoundRect(
                color = outlineColor,
                topLeft = Offset(center.x - r * 0.85f, center.y - r * 0.85f),
                size = Size(r * 1.7f, r * 1.7f),
                cornerRadius = CornerRadius(24f * density, 24f * density),
                style = Stroke(width = strokeW)
            )
        }
        ShapeType.STAR -> {
            val starPath = Path().apply {
                val outerR = r * 1.15f
                val innerR = r * 0.52f
                for (i in 0 until 10) {
                    val angle = (i * 36f - 90f) * (PI.toFloat() / 180f)
                    val radius = if (i % 2 == 0) outerR else innerR
                    val px = center.x + cos(angle) * radius
                    val py = center.y + sin(angle) * radius
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(starPath, color)
            drawPath(starPath, outlineColor, style = Stroke(width = strokeW))
        }
    }
}

private fun DrawScope.drawBubbleCountWorld(sim: GameSimulation, isHC: Boolean) {
    val d = sim.density

    if (isHC) {
        drawRect(Color(0xFF020617))
    } else {
        drawRect(brush = softSkyBrush)
        drawSoftBackdrop(sim.elapsedTime, d)
    }

    val rimStroke = Stroke(width = (if (isHC) 6f else 4f) * d)
    glyphPaint.color = if (isHC) android.graphics.Color.WHITE else 0xFF1E293B.toInt()
    if (isHC) glyphPaint.clearShadowLayer() else glyphPaint.setShadowLayer(4f * d, 0f, 0f, android.graphics.Color.WHITE)

    for (b in sim.bubbles) {
        if (!b.active) continue
        val bx = b.x + sin(b.wobblePhase) * 10f * d
        val by = b.y
        val r = b.radius
        val center = Offset(bx, by)

        // Glassy bubble: tinted body, lighter core, deeper rim and two highlights
        drawCircle(b.color.copy(alpha = if (isHC) 0.35f else 0.5f), r, center)
        if (!isHC) {
            drawCircle(Color.White.copy(alpha = 0.28f), r * 0.78f, Offset(bx - r * 0.08f, by - r * 0.10f))
        }
        drawCircle(if (isHC) Color.White else lerp(b.color, INK, 0.25f), r, center, style = rimStroke)
        drawCircle(Color.White.copy(alpha = 0.8f), r * 0.20f, Offset(bx - r * 0.40f, by - r * 0.42f))
        drawCircle(Color.White.copy(alpha = 0.6f), r * 0.08f, Offset(bx - r * 0.12f, by - r * 0.64f))

        drawCenteredGlyph(b.label.ifEmpty { b.number.toString() }, bx, by, r * 1.05f, r * 1.5f)
    }
}

/** Large color discs drifting very slowly (about 0.04 Hz) behind the bubbles and the letter chart. */
private fun DrawScope.drawSoftBackdrop(time: Float, d: Float) {
    for (i in 0 until 7) {
        val drift = sin(time * 0.25f + i * 1.7f) * 18f * d
        drawCircle(
            color = BACKDROP_COLORS[i % BACKDROP_COLORS.size].copy(alpha = 0.22f),
            radius = (48f + (i % 3) * 24f) * d,
            center = Offset(
                size.width * (0.07f + i * 0.145f) + drift,
                size.height * (0.22f + (i * 37 % 60) / 100f) + drift * 0.6f
            )
        )
    }
}

/** Draws [text] centered on its real ink bounds, shrunk to fit [maxWidth]. Uses [glyphPaint]. */
private fun DrawScope.drawCenteredGlyph(text: String, cx: Float, cy: Float, textSize: Float, maxWidth: Float) {
    glyphPaint.textSize = textSize
    val width = glyphPaint.measureText(text)
    if (width > maxWidth && width > 0f) glyphPaint.textSize = textSize * maxWidth / width
    glyphPaint.getTextBounds(text, 0, text.length, glyphBounds)
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawText(text, cx, cy - glyphBounds.exactCenterY(), glyphPaint)
    }
}

/** "Show All" chart: every letter or color on one screen, each tile tappable. */
private fun DrawScope.drawStaticChart(sim: GameSimulation, isHC: Boolean) {
    val d = sim.density
    val isColors = sim.worldType == WorldType.COLOR_RAIN
    sim.layoutStaticGrid()

    if (isHC) {
        drawRect(Color(0xFF020617))
    } else if (isColors) {
        // Neutral backdrop so every swatch is seen as its true color
        drawRect(Color(0xFFF4F6F8))
    } else {
        drawRect(brush = softSkyBrush)
        drawSoftBackdrop(sim.elapsedTime, d)
    }

    val cellW = sim.staticCellWidth
    val cellH = sim.staticCellHeight
    val isVoiceGame = sim.isVoiceGame
    val borderStroke = Stroke(width = (if (isHC) 4f else 2f) * d)
    val pressStroke = Stroke(width = 5f * d)
    val wavePhase = 2f * PI.toFloat() * GameSimulation.STATIC_IDLE_WAVE_HZ * sim.elapsedTime

    glyphPaint.color = if (isHC) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    if (isHC || isVoiceGame) glyphPaint.clearShadowLayer() else glyphPaint.setShadowLayer(3f * d, 0f, 1.5f * d, 0x66000000)
    labelPaint.color = if (isHC) android.graphics.Color.WHITE else 0xFF1E293B.toInt()

    for (i in 0 until sim.staticItemCount) {
        val cx = sim.staticTileCenterX(i)
        val cy = sim.staticTileCenterY(i)
        val press = sim.staticPress[i]
        // Tiles breathe gently and pop when tapped
        val scale = 1f + 0.018f * sin(wavePhase + i * 0.55f) + 0.12f * press

        if (isColors) {
            drawColorTile(DropColor.entries[i], cx, cy, cellW, cellH, scale, press, isHC, d, borderStroke, pressStroke)
            continue
        }
        val glyph = sim.staticGlyph(i) ?: continue
        if (isVoiceGame) {
            drawVoiceTile(glyph, sim.voiceMatched[i], cx, cy, cellW, cellH, scale, press, d, borderStroke, pressStroke)
        } else {
            drawLetterTile(glyph, i, cx, cy, cellW, cellH, scale, press, isHC, d, borderStroke, pressStroke)
        }
    }
}

/** "Say it" game tile: a white card until the child says it, then green with a check mark. */
private fun DrawScope.drawVoiceTile(
    glyph: String,
    isMatched: Boolean,
    cx: Float,
    cy: Float,
    cellW: Float,
    cellH: Float,
    scale: Float,
    press: Float,
    d: Float,
    borderStroke: Stroke,
    pressStroke: Stroke
) {
    val w = cellW * 0.86f * scale
    val h = cellH * 0.86f * scale
    val topLeft = Offset(cx - w / 2f, cy - h / 2f)
    val tileSize = Size(w, h)
    val corner = CornerRadius(minOf(w, h) * 0.24f)

    drawRoundRect(Color.Black.copy(alpha = 0.16f), Offset(topLeft.x, topLeft.y + 4f * d), tileSize, corner)
    drawRoundRect(if (isMatched) VOICE_GREEN else Color.White, topLeft, tileSize, corner)
    drawRoundRect(
        color = if (isMatched) VOICE_GREEN_DARK else INK.copy(alpha = 0.28f),
        topLeft = topLeft,
        size = tileSize,
        cornerRadius = corner,
        style = borderStroke
    )
    drawPressRing(topLeft, tileSize, corner, press, false, d, pressStroke)

    glyphPaint.color = if (isMatched) android.graphics.Color.WHITE else 0xFF1E293B.toInt()
    drawCenteredGlyph(glyph, cx, cy, minOf(h * 0.60f, w * 0.78f), w * 0.80f)

    if (isMatched) {
        // Check mark badge in the top corner
        val r = minOf(w, h) * 0.13f
        val bx = topLeft.x + w - r * 1.5f
        val by = topLeft.y + r * 1.5f
        drawCircle(Color.White, r, Offset(bx, by))
        val stroke = r * 0.32f
        drawLine(VOICE_GREEN_DARK, Offset(bx - r * 0.48f, by + r * 0.02f), Offset(bx - r * 0.12f, by + r * 0.38f), stroke, StrokeCap.Round)
        drawLine(VOICE_GREEN_DARK, Offset(bx - r * 0.12f, by + r * 0.38f), Offset(bx + r * 0.50f, by - r * 0.34f), stroke, StrokeCap.Round)
    }
}

/** Score, time left and microphone state of the "say it" game, and the result card when a round ends. */
private fun DrawScope.drawVoiceGameOverlay(sim: GameSimulation, d: Float) {
    val total = sim.staticItemCount
    val pillH = 40f * d
    val top = 16f * d
    var x = 16f * d
    val gap = 8f * d
    val corner = CornerRadius(pillH / 2f)
    labelPaint.textSize = pillH * 0.46f
    val baseline = top + pillH / 2f - (labelPaint.ascent() + labelPaint.descent()) / 2f

    // Score: a gold star and "said / all"
    val scoreKey = sim.voiceScore * 1000 + total
    if (scoreKey != hudScoreKey) {
        hudScoreKey = scoreKey
        hudScoreText = "${sim.voiceScore} / $total"
    }
    val starR = pillH * 0.30f
    val scoreTextW = labelPaint.measureText(hudScoreText)
    val scoreW = pillH * 0.5f + starR * 2f + 6f * d + scoreTextW + pillH * 0.45f
    drawRoundRect(HUD_DARK.copy(alpha = 0.92f), Offset(x, top), Size(scoreW, pillH), corner)
    drawStar(Offset(x + pillH * 0.5f + starR, top + pillH / 2f), starR, HUD_GOLD)
    labelPaint.color = android.graphics.Color.WHITE
    val scoreTextX = x + pillH * 0.5f + starR * 2f + 6f * d + scoreTextW / 2f
    drawIntoCanvas { it.nativeCanvas.drawText(hudScoreText, scoreTextX, baseline, labelPaint) }
    x += scoreW + gap

    // Time left, when the parent set a limit
    if (sim.voiceTimeLimitSeconds > 0) {
        val secondsLeft = ceil(sim.voiceTimeLeft).toInt().coerceAtLeast(0)
        if (secondsLeft != hudTimeKey) {
            hudTimeKey = secondsLeft
            hudTimeText = "${secondsLeft / 60}:${(secondsLeft % 60).toString().padStart(2, '0')}"
        }
        val timeW = labelPaint.measureText("0:00") + pillH * 0.9f
        val isEnding = secondsLeft <= 10 && !sim.isVoiceRoundOver
        drawRoundRect((if (isEnding) Color(0xFFB45309) else HUD_DARK).copy(alpha = 0.92f), Offset(x, top), Size(timeW, pillH), corner)
        drawIntoCanvas { it.nativeCanvas.drawText(hudTimeText, x + timeW / 2f, baseline, labelPaint) }
        x += timeW + gap
    }

    // Microphone: green and pulsing with the voice while listening, gray while the app talks, red when off
    val status = sim.voiceStatus
    val micR = pillH / 2f
    val micCenter = Offset(x + micR, top + micR)
    val micColor = when {
        !status.canHear -> Color(0xFFDC2626)
        status == VoiceInputStatus.LISTENING && sim.wantsMicrophone -> VOICE_GREEN_DARK
        else -> Color(0xFF94A3B8)
    }
    if (micColor == VOICE_GREEN_DARK) {
        drawCircle(VOICE_GREEN.copy(alpha = 0.35f), micR * (1.15f + 0.45f * sim.micLevel.coerceIn(0f, 1f)), micCenter)
    }
    drawCircle(micColor, micR, micCenter)
    drawMicrophone(micCenter, micR, d)
    if (!status.canHear) {
        drawLine(Color.White, Offset(micCenter.x - micR * 0.55f, micCenter.y + micR * 0.55f), Offset(micCenter.x + micR * 0.55f, micCenter.y - micR * 0.55f), 3f * d, StrokeCap.Round)
        // The reason, for the parent, on a second line under the HUD
        labelPaint.textSize = 13f * d
        labelPaint.color = 0xFFB91C1C.toInt()
        val messageX = 16f * d + labelPaint.measureText(status.message) / 2f
        drawIntoCanvas { it.nativeCanvas.drawText(status.message, messageX, top + pillH + 17f * d, labelPaint) }
    }

    if (sim.isVoiceRoundOver) drawVoiceResult(sim.voiceScore, total, d)
}

private fun DrawScope.drawStar(center: Offset, outerR: Float, color: Color) {
    hudStarPath.reset()
    for (i in 0 until 10) {
        val angle = (i * 36f - 90f) * (PI.toFloat() / 180f)
        val radius = if (i % 2 == 0) outerR else outerR * 0.48f
        val px = center.x + cos(angle) * radius
        val py = center.y + sin(angle) * radius
        if (i == 0) hudStarPath.moveTo(px, py) else hudStarPath.lineTo(px, py)
    }
    hudStarPath.close()
    drawPath(hudStarPath, color)
}

private fun DrawScope.drawMicrophone(center: Offset, r: Float, d: Float) {
    val bodyW = r * 0.42f
    val bodyH = r * 0.72f
    val bodyTop = center.y - r * 0.58f
    drawRoundRect(Color.White, Offset(center.x - bodyW / 2f, bodyTop), Size(bodyW, bodyH), CornerRadius(bodyW / 2f))
    // The cup under the capsule, then the stem
    val cupR = r * 0.40f
    val cupCenterY = bodyTop + bodyH - cupR * 0.75f
    drawArc(
        color = Color.White,
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(center.x - cupR, cupCenterY - cupR),
        size = Size(cupR * 2f, cupR * 2f),
        style = Stroke(width = 2f * d, cap = StrokeCap.Round)
    )
    drawLine(
        Color.White,
        Offset(center.x, cupCenterY + cupR),
        Offset(center.x, cupCenterY + cupR + r * 0.16f),
        2f * d,
        StrokeCap.Round
    )
}

private fun DrawScope.drawVoiceResult(score: Int, total: Int, d: Float) {
    drawRect(Color.Black.copy(alpha = 0.45f))
    val cardW = minOf(340f * d, size.width * 0.7f)
    val cardH = minOf(230f * d, size.height * 0.62f)
    val topLeft = Offset((size.width - cardW) / 2f, (size.height - cardH) / 2f + 14f * d)
    val corner = CornerRadius(28f * d)
    drawRoundRect(Color.Black.copy(alpha = 0.25f), Offset(topLeft.x, topLeft.y + 6f * d), Size(cardW, cardH), corner)
    drawRoundRect(Color.White, topLeft, Size(cardW, cardH), corner)
    drawRoundRect(HUD_GOLD, topLeft, Size(cardW, cardH), corner, style = Stroke(width = 5f * d))

    val cx = size.width / 2f
    drawStar(Offset(cx, topLeft.y + cardH * 0.27f), cardH * 0.19f, Color(0xFFFFB703))

    glyphPaint.color = 0xFF1E293B.toInt()
    glyphPaint.clearShadowLayer()
    drawCenteredGlyph("$score / $total", cx, topLeft.y + cardH * 0.62f, cardH * 0.24f, cardW * 0.8f)

    labelPaint.color = 0xFF475569.toInt()
    labelPaint.textSize = minOf(18f * d, cardH * 0.09f)
    drawIntoCanvas { it.nativeCanvas.drawText("Tap to play again", cx, topLeft.y + cardH * 0.90f, labelPaint) }
}

private fun DrawScope.drawLetterTile(
    glyph: String,
    index: Int,
    cx: Float,
    cy: Float,
    cellW: Float,
    cellH: Float,
    scale: Float,
    press: Float,
    isHC: Boolean,
    d: Float,
    borderStroke: Stroke,
    pressStroke: Stroke
) {
    val w = cellW * 0.86f * scale
    val h = cellH * 0.86f * scale
    val topLeft = Offset(cx - w / 2f, cy - h / 2f)
    val tileSize = Size(w, h)
    val corner = CornerRadius(minOf(w, h) * 0.24f)
    val fill = if (isHC) {
        TILE_COLORS_HIGH_CONTRAST[index % TILE_COLORS_HIGH_CONTRAST.size]
    } else {
        TILE_COLORS[index % TILE_COLORS.size]
    }

    if (!isHC) {
        drawRoundRect(Color.Black.copy(alpha = 0.16f), Offset(topLeft.x, topLeft.y + 4f * d), tileSize, corner)
    }
    drawRoundRect(fill, topLeft, tileSize, corner)
    if (!isHC) {
        // Soft sheen across the upper half
        drawRoundRect(
            color = Color.White.copy(alpha = 0.18f),
            topLeft = Offset(topLeft.x + w * 0.06f, topLeft.y + h * 0.05f),
            size = Size(w * 0.88f, h * 0.42f),
            cornerRadius = CornerRadius(minOf(w, h) * 0.20f)
        )
    }
    drawRoundRect(Color.White.copy(alpha = if (isHC) 1f else 0.6f), topLeft, tileSize, corner, style = borderStroke)
    drawPressRing(topLeft, tileSize, corner, press, isHC, d, pressStroke)

    drawCenteredGlyph(glyph, cx, cy, minOf(h * 0.60f, w * 0.78f), w * 0.80f)
}

private fun DrawScope.drawColorTile(
    color: DropColor,
    cx: Float,
    cy: Float,
    cellW: Float,
    cellH: Float,
    scale: Float,
    press: Float,
    isHC: Boolean,
    d: Float,
    borderStroke: Stroke,
    pressStroke: Stroke
) {
    val labelH = cellH * 0.22f
    val w = cellW * 0.84f * scale
    val h = (cellH - labelH) * 0.86f * scale
    val topLeft = Offset(cx - w / 2f, cy - labelH / 2f - h / 2f)
    val swatchSize = Size(w, h)
    val corner = CornerRadius(minOf(w, h) * 0.24f)

    if (!isHC) {
        drawRoundRect(Color.Black.copy(alpha = 0.16f), Offset(topLeft.x, topLeft.y + 4f * d), swatchSize, corner)
    }
    // The swatch stays flat, with no sheen or tint, so the color is shown exactly
    drawRoundRect(color.color, topLeft, swatchSize, corner)
    drawRoundRect(
        color = if (isHC) Color.White else INK.copy(alpha = 0.45f),
        topLeft = topLeft,
        size = swatchSize,
        cornerRadius = corner,
        style = borderStroke
    )
    drawPressRing(topLeft, swatchSize, corner, press, isHC, d, pressStroke)

    labelPaint.textSize = minOf(labelH * 0.70f, cellW * 0.20f)
    val labelWidth = labelPaint.measureText(color.label)
    val maxWidth = cellW * 0.96f
    if (labelWidth > maxWidth) labelPaint.textSize *= maxWidth / labelWidth
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawText(color.label, cx, cy + cellH / 2f - labelH * 0.30f, labelPaint)
    }
}

private fun DrawScope.drawPressRing(
    topLeft: Offset,
    tileSize: Size,
    corner: CornerRadius,
    press: Float,
    isHC: Boolean,
    d: Float,
    pressStroke: Stroke
) {
    if (press <= 0.01f) return
    val grow = 4f * d
    drawRoundRect(
        color = (if (isHC) Color.White else Color(0xFFFFB703)).copy(alpha = press.coerceIn(0f, 1f)),
        topLeft = Offset(topLeft.x - grow, topLeft.y - grow),
        size = Size(tileSize.width + grow * 2f, tileSize.height + grow * 2f),
        cornerRadius = CornerRadius(corner.x + grow),
        style = pressStroke
    )
}

private fun DrawScope.drawTutorialHint(sim: GameSimulation, isHC: Boolean) {
    if (!sim.isTutorialActive || !sim.hasTutorialTarget) return
    val d = sim.density
    val gold = if (isHC) Color(0xFFFFEA00) else Color(0xFFFFB703)
    val center = Offset(sim.tutorialTargetX, sim.tutorialTargetY)
    val r = max(sim.tutorialTargetRadius, 40f * d)

    if (sim.tutorialStage == TutorialStage.CELEBRATING) {
        drawTutorialCelebration(sim.tutorialCelebrationProgress, center, r, gold, d)
        return
    }

    val t = sim.tutorialTime
    val breath = 0.5f + 0.5f * sin(2f * PI.toFloat() * GameSimulation.TUTORIAL_BREATH_HZ * t)
    val haloRadius = r * (1.15f + 0.10f * breath)
    drawCircle(color = gold.copy(alpha = 0.16f + 0.12f * breath), radius = haloRadius, center = center)
    drawCircle(
        color = gold.copy(alpha = 0.85f),
        radius = haloRadius,
        center = center,
        style = Stroke(width = (if (isHC) 7f else 5f) * d)
    )

    // The hand glides up, taps the target, then lifts; a ring spreads from the touch point.
    val cycle = (t / GameSimulation.TUTORIAL_TAP_PERIOD_SECONDS) % 1f
    val press = if (cycle < 0.55f) {
        val p = cycle / 0.55f
        p * p * (3f - 2f * p)
    } else {
        1f - (cycle - 0.55f) / 0.45f
    }
    if (cycle >= 0.55f) {
        val ringProgress = (cycle - 0.55f) / 0.45f
        drawCircle(
            color = gold.copy(alpha = (1f - ringProgress) * 0.8f),
            radius = r * (0.35f + 0.75f * ringProgress),
            center = center,
            style = Stroke(width = 6f * d)
        )
    }
    drawTapHand(Offset(center.x, center.y + (1f - press) * r * 0.9f), r, isHC, d)
}

private fun DrawScope.drawTapHand(tip: Offset, r: Float, isHC: Boolean, d: Float) {
    val fingerW = r * 0.5f
    val fingerH = r * 1.1f
    val palmW = fingerW * 2.3f
    val palmH = r * 1.1f
    val outline = if (isHC) Color(0xFFFFEA00) else Color(0xFF334155)
    val stroke = Stroke(width = (if (isHC) 6f else 4f) * d, cap = StrokeCap.Round)
    val palmTopLeft = Offset(tip.x - palmW / 2f, tip.y + fingerH * 0.7f)

    drawRoundRect(
        color = Color.White,
        topLeft = palmTopLeft,
        size = Size(palmW, palmH),
        cornerRadius = CornerRadius(fingerW * 0.9f, fingerW * 0.9f)
    )
    drawRoundRect(
        color = outline,
        topLeft = palmTopLeft,
        size = Size(palmW, palmH),
        cornerRadius = CornerRadius(fingerW * 0.9f, fingerW * 0.9f),
        style = stroke
    )
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(tip.x - fingerW / 2f, tip.y),
        size = Size(fingerW, fingerH + r * 0.1f),
        cornerRadius = CornerRadius(fingerW / 2f, fingerW / 2f)
    )
    val fingerOutline = Path().apply {
        moveTo(tip.x - fingerW / 2f, tip.y + fingerH)
        lineTo(tip.x - fingerW / 2f, tip.y + fingerW / 2f)
        arcTo(Rect(tip.x - fingerW / 2f, tip.y, tip.x + fingerW / 2f, tip.y + fingerW), 180f, 180f, false)
        lineTo(tip.x + fingerW / 2f, tip.y + fingerH)
    }
    drawPath(fingerOutline, outline, style = stroke)
}

private fun DrawScope.drawTutorialCelebration(progress: Float, center: Offset, r: Float, gold: Color, d: Float) {
    val grow = (progress / 0.35f).coerceIn(0f, 1f)
    val eased = 1f - (1f - grow) * (1f - grow)
    val fade = 1f - ((progress - 0.6f) / 0.4f).coerceIn(0f, 1f)
    val outerR = r * 1.1f * eased
    if (outerR <= 1f) return

    drawCircle(
        color = gold.copy(alpha = 0.55f * fade),
        radius = r * (0.8f + 0.9f * progress),
        center = center,
        style = Stroke(width = 8f * d)
    )
    val starPath = Path().apply {
        for (i in 0 until 10) {
            val angle = (i * 36f - 90f) * (PI.toFloat() / 180f)
            val radius = if (i % 2 == 0) outerR else outerR * 0.5f
            val px = center.x + cos(angle) * radius
            val py = center.y + sin(angle) * radius
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }
    drawPath(starPath, gold.copy(alpha = 0.92f * fade))
    drawPath(starPath, Color.White.copy(alpha = fade), style = Stroke(width = 5f * d))
}

private fun DrawScope.drawWordPill(word: String, alpha: Float, isHC: Boolean, d: Float) {
    val pillH = minOf(48f * d, size.height * 0.16f)
    labelPaint.textSize = pillH * 0.58f
    val maxTextWidth = size.width * 0.75f - pillH
    var textWidth = labelPaint.measureText(word)
    if (textWidth > maxTextWidth && textWidth > 0f) {
        labelPaint.textSize *= maxTextWidth / textWidth
        textWidth = maxTextWidth
    }
    val pillW = maxOf(textWidth + pillH, pillH * 2.2f)
    val topLeft = Offset((size.width - pillW) * 0.5f, size.height * 0.04f)
    val pillSize = Size(pillW, pillH)
    val corner = CornerRadius(pillH / 2f)

    if (!isHC) {
        drawRoundRect(Color.Black.copy(alpha = alpha * 0.18f), Offset(topLeft.x, topLeft.y + 3f * d), pillSize, corner)
    }
    drawRoundRect((if (isHC) Color.White else Color(0xFF2B2D42)).copy(alpha = alpha * 0.94f), topLeft, pillSize, corner)
    drawRoundRect(
        color = (if (isHC) Color(0xFFFFEA00) else Color(0xFFFFD166)).copy(alpha = alpha),
        topLeft = topLeft,
        size = pillSize,
        cornerRadius = corner,
        style = Stroke(width = 3f * d)
    )

    labelPaint.color = if (isHC) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    labelPaint.alpha = (alpha * 255).toInt().coerceIn(0, 255)
    val baseline = topLeft.y + pillH / 2f - (labelPaint.ascent() + labelPaint.descent()) / 2f
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawText(word, size.width * 0.5f, baseline, labelPaint)
    }
    labelPaint.alpha = 255
}
