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
import androidx.compose.ui.graphics.nativeCanvas
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.engine.TutorialStage
import raiyan.student.bopandbloom.model.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

fun DrawScope.renderGameWorld(sim: GameSimulation) {
    val isHighContrast = sim.ageMode == AgeMode.INFANT_6_12M
    val d = sim.density

    when (sim.worldType) {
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

    // Floating spoken vocabulary banner (12-24m mode & Peek-a-Boo & Shapes & Bubbles)
    if (sim.bannerAlpha > 0.02f && sim.activeBannerWord.isNotEmpty()) {
        drawWordPill(sim.activeBannerWord, sim.bannerAlpha, isHighContrast)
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

    // Falling raindrops
    for (drop in sim.raindrops) {
        if (!drop.active) continue
        val c = if (isHC) drop.colorType.highContrast else drop.colorType.pastel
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
        if (isHC) {
            drawPath(dropPath, Color.White, style = Stroke(width = 5f * d))
        }
    }

    // Sprouted flowers on the meadow
    val groundY = h * 0.85f
    for (flower in sim.flowers) {
        if (!flower.active) continue
        val c = if (isHC) flower.colorType.highContrast else flower.colorType.pastel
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
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFE0F2FE), Color(0xFFF0F9FF)))
        )
    }

    for (b in sim.bubbles) {
        if (!b.active) continue
        val bx = b.x + sin(b.wobblePhase) * 10f * d
        val by = b.y
        val r = b.radius

        drawCircle(
            color = b.color.copy(alpha = if (isHC) 0.35f else 0.25f),
            radius = r,
            center = Offset(bx, by)
        )
        drawCircle(
            color = if (isHC) Color.White else b.color,
            radius = r,
            center = Offset(bx, by),
            style = Stroke(width = if (isHC) 6f * d else 4f * d)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.6f),
            radius = r * 0.22f,
            center = Offset(bx - r * 0.38f, by - r * 0.38f)
        )

        drawIntoCanvas { canvas ->
            val paint = Paint().apply {
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
                textSize = r * 1.05f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                color = if (isHC) android.graphics.Color.WHITE else android.graphics.Color.DKGRAY
            }
            val bubbleText = b.label.ifEmpty { b.number.toString() }
            canvas.nativeCanvas.drawText(bubbleText, bx, by + r * 0.35f, paint)
        }
    }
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

private fun DrawScope.drawWordPill(word: String, alpha: Float, isHC: Boolean) {
    val pillW = (word.length * 34f + 120f).coerceIn(240f, size.width * 0.75f)
    val pillH = 92f
    val left = (size.width - pillW) * 0.5f
    val top = size.height * 0.08f

    drawRoundRect(
        color = (if (isHC) Color.White else Color(0xFF2B2D42)).copy(alpha = alpha * 0.92f),
        topLeft = Offset(left, top),
        size = Size(pillW, pillH),
        cornerRadius = CornerRadius(46f, 46f)
    )

    drawIntoCanvas { canvas ->
        val paint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = if (isHC) android.graphics.Color.BLACK else android.graphics.Color.WHITE
            this.alpha = (alpha * 255).toInt().coerceIn(0, 255)
        }
        canvas.nativeCanvas.drawText(word, size.width * 0.5f, top + pillH * 0.67f, paint)
    }
}
