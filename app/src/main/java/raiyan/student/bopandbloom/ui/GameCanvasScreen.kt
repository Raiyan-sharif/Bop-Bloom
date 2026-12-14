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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.model.AgeMode
import raiyan.student.bopandbloom.model.WorldType
import kotlin.math.hypot

@Composable
fun GameCanvasScreen(
    simulation: GameSimulation,
    currentWorld: WorldType,
    currentAgeMode: AgeMode,
    isParentSettingsOpen: Boolean,
    onOpenParentSettings: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    // Synchronize current device screen density with simulation engine
    simulation.density = density.density

    var frameTick by remember { mutableLongStateOf(0L) }
    var isHoldingGate by remember { mutableStateOf(false) }
    var gateProgress by remember { mutableFloatStateOf(0f) }
    var showAdultConfirmation by remember { mutableStateOf(false) }
    var pillBoundsInWindow by remember { mutableStateOf(Rect.Zero) }

    val maxMovePx = with(density) { 12.dp.toPx() }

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

    // 3.0-second continuous single-pointer hold timer for the Parent Gate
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
                showAdultConfirmation = true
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
                .pointerInput(simulation, pillBoundsInWindow) {
                    val activePointers = mutableSetOf<PointerId>()
                    awaitEachGesture {
                        while (true) {
                            val event = awaitPointerEvent()
                            for (change in event.changes) {
                                // Only swallow touch if it lands inside actual pill bounds
                                val isInsidePill = pillBoundsInWindow != Rect.Zero &&
                                    pillBoundsInWindow.contains(change.position)

                                if (!isInsidePill) {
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
            simulation.density = density.density
            simulation.canvasWidth = size.width
            simulation.canvasHeight = size.height
            renderGameWorld(simulation)
        }

        // Parent Gate lock pill with strict single-pointer hold & movement validation
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .onGloballyPositioned { coordinates ->
                    pillBoundsInWindow = coordinates.boundsInWindow()
                }
                .background(
                    color = Color.Black.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(28.dp)
                )
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitPointerEvent()
                        val pressedPointers = down.changes.filter { it.pressed }

                        // Exactly one pointer required inside pill to initiate hold
                        if (pressedPointers.size == 1) {
                            val primaryChange = pressedPointers.first()
                            val startPos = primaryChange.position
                            val primaryId = primaryChange.id
                            isHoldingGate = true

                            while (isHoldingGate) {
                                val event = awaitPointerEvent()
                                val currentPressed = event.changes.filter { it.pressed }

                                // Any second pointer anywhere on screen or release cancels gate hold
                                if (currentPressed.size != 1) {
                                    isHoldingGate = false
                                    break
                                }

                                val currentChange = currentPressed.first()
                                if (currentChange.id != primaryId) {
                                    isHoldingGate = false
                                    break
                                }

                                // Movement > 12 dp resets gate hold
                                val moveDist = hypot(
                                    currentChange.position.x - startPos.x,
                                    currentChange.position.y - startPos.y
                                )
                                if (moveDist > maxMovePx) {
                                    isHoldingGate = false
                                    break
                                }
                            }
                        } else {
                            isHoldingGate = false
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

        // Adult Confirmation Step
        if (showAdultConfirmation) {
            ParentGateConfirmationDialog(
                onConfirmed = {
                    showAdultConfirmation = false
                    onOpenParentSettings()
                },
                onDismiss = {
                    showAdultConfirmation = false
                }
            )
        }
    }
}
