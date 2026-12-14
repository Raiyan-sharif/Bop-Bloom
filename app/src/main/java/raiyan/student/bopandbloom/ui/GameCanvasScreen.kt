package raiyan.student.bopandbloom.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.model.AgeMode
import raiyan.student.bopandbloom.model.WorldType
import kotlinx.coroutines.delay

@Composable
fun GameCanvasScreen(
    simulation: GameSimulation,
    currentWorld: WorldType,
    currentAgeMode: AgeMode,
    isParentSettingsOpen: Boolean,
    onOpenParentSettings: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var frameTick by remember { mutableLongStateOf(0L) }
    var isHoldingGate by remember { mutableStateOf(false) }
    var gateProgress by remember { mutableFloatStateOf(0f) }

    // Intercept back gesture during play so babies cannot exit accidentally
    BackHandler(enabled = !isParentSettingsOpen && !simulation.isWindDownComplete) {
        // Intercepted back press during play: require parent gate hold
    }

    // 60+ fps game loop synchronized to display vsync
    LaunchedEffect(simulation) {
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = (now - lastNanos) / 1_000_000_000f
            lastNanos = now
            simulation.update(dt)
            frameTick = now
        }
    }

    // 3.0-second continuous hold timer for the Parent Gate
    LaunchedEffect(isHoldingGate) {
        if (isHoldingGate) {
            val stepMs = 30L
            val totalMs = 3000f
            var elapsed = 0f
            while (isHoldingGate && elapsed < totalMs) {
                delay(stepMs)
                elapsed += stepMs
                gateProgress = (elapsed / totalMs).coerceIn(0f, 1f)
            }
            if (isHoldingGate && gateProgress >= 1f) {
                isHoldingGate = false
                gateProgress = 0f
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onOpenParentSettings()
            }
        } else {
            gateProgress = 0f
        }
    }

    if (simulation.isWindDownComplete) {
        WindDownScreen(
            onRestartSession = { simulation.resetSession() },
            onOpenParentSettings = onOpenParentSettings
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-palm multi-touch interactive play canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(simulation) {
                    val activePointers = mutableSetOf<PointerId>()
                    awaitEachGesture {
                        while (true) {
                            val event = awaitPointerEvent()
                            for (change in event.changes) {
                                // Exclude top-right corner parent gate hit box from main game touches
                                val isTopRightCorner = change.position.x >= size.width - 240.dp.toPx() &&
                                    change.position.y <= 100.dp.toPx()

                                if (!isTopRightCorner) {
                                    if (change.pressed) {
                                        if (activePointers.add(change.id)) {
                                            simulation.onPointerDown(change.id.value, change.position)
                                        } else if (change.position != change.previousPosition) {
                                            simulation.onPointerMove(change.id.value, change.position)
                                        }
                                        change.consume()
                                    } else if (activePointers.remove(change.id)) {
                                        simulation.onPointerUp(change.id.value)
                                    }
                                }
                            }
                            if (event.changes.none { it.pressed }) {
                                activePointers.clear()
                                break
                            }
                        }
                    }
                }
        ) {
            @Suppress("UNUSED_VARIABLE")
            val tick = frameTick
            simulation.canvasWidth = size.width
            simulation.canvasHeight = size.height
            renderGameWorld(simulation)
        }

        // Isolated Parent Gate lock pill in top-right corner
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .background(
                    color = Color.Black.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(28.dp)
                )
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitPointerEvent()
                        if (down.changes.any { it.pressed }) {
                            isHoldingGate = true
                            while (true) {
                                val ev = awaitPointerEvent()
                                if (ev.changes.none { it.pressed }) {
                                    isHoldingGate = false
                                    break
                                }
                            }
                        }
                    }
                }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(28.dp)) {
                    if (gateProgress > 0f) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = Color(0xFFFFD166),
                                startAngle = -90f,
                                sweepAngle = 360f * gateProgress,
                                useCenter = false,
                                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Hold 3 seconds for Parent Settings",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isHoldingGate) "Hold..." else currentWorld.title,
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
