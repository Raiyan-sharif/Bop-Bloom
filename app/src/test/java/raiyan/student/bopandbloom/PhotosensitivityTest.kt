package raiyan.student.bopandbloom

import androidx.compose.ui.graphics.Color
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.model.DropColor
import raiyan.student.bopandbloom.model.WorldType
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class PhotosensitivityTest {

    @Test
    fun testRealSimulationAnimationFrequenciesMeasuredGreaterThanZeroAndBelowThreeHertz() {
        val notePlayer = FakeNotePlayer()
        val wordSpeaker = FakeWordSpeaker()
        val clock = FakeGameClock()
        val sim = GameSimulation(notePlayer, wordSpeaker, clock)
        val dt = 0.05f
        val steps = 40
        val totalTime = steps * dt

        // 1. World: Color Rain (Active Raindrop wobble & Flower sway)
        sim.worldType = WorldType.COLOR_RAIN
        sim.raindrops[0].reset(px = 100f, py = 100f, rad = 40f, spdY = 50f, col = DropColor.RED, wobble = 0f)
        sim.flowers[0].reset(px = 100f, col = DropColor.RED)

        val initialRainWobble = sim.raindrops[0].wobblePhase
        val initialFlowerSway = sim.flowers[0].swayPhase

        repeat(steps) { sim.update(dt) }

        val rainWobbleDelta = sim.raindrops[0].wobblePhase - initialRainWobble
        val flowerSwayDelta = sim.flowers[0].swayPhase - initialFlowerSway

        val rainWobbleHz = (rainWobbleDelta / totalTime) / (2f * PI.toFloat())
        val flowerSwayHz = (flowerSwayDelta / totalTime) / (2f * PI.toFloat())

        assertTrue("Rain wobble Hz $rainWobbleHz must be > 0.0 Hz (active measurement)", rainWobbleHz > 0.1f)
        assertTrue("Rain wobble Hz $rainWobbleHz must be < 3.0 Hz (photosensitivity safe)", rainWobbleHz < 3.0f)

        assertTrue("Flower sway Hz $flowerSwayHz must be > 0.0 Hz (active measurement)", flowerSwayHz > 0.1f)
        assertTrue("Flower sway Hz $flowerSwayHz must be < 3.0 Hz (photosensitivity safe)", flowerSwayHz < 3.0f)

        // 2. World: Starlight Lullaby (Star twinkle phase)
        sim.worldType = WorldType.STARLIGHT_LULLABY
        val initialStarTwinkle = sim.stars[0].twinklePhase

        repeat(steps) { sim.update(dt) }

        val starTwinkleDelta = sim.stars[0].twinklePhase - initialStarTwinkle
        val starTwinkleHz = (starTwinkleDelta / totalTime) / (2f * PI.toFloat())

        assertTrue("Star twinkle Hz $starTwinkleHz must be > 0.0 Hz (active measurement)", starTwinkleHz > 0.1f)
        assertTrue("Star twinkle Hz $starTwinkleHz must be < 3.0 Hz (photosensitivity safe)", starTwinkleHz < 3.0f)

        // 3. World: Peek-a-Boo Grove (Knocking Spot wiggle phase)
        sim.worldType = WorldType.PEEK_A_BOO
        val spot = sim.hidingSpots[0]
        spot.isKnocking = true
        spot.wigglePhase = 1.0f

        val initialWigglePhase = spot.wigglePhase
        sim.update(dt)
        val peekWiggleDelta = initialWigglePhase - spot.wigglePhase
        val peekWiggleHz = ((peekWiggleDelta * 12f) / dt) / (2f * PI.toFloat())

        assertTrue("Peek-a-Boo wiggle Hz $peekWiggleHz must be > 0.0 Hz (active measurement)", peekWiggleHz > 0.1f)
        assertTrue("Peek-a-Boo wiggle Hz $peekWiggleHz must be < 3.0 Hz (photosensitivity safe)", peekWiggleHz < 3.0f)

        // 4. World: Shape Match (Shape pulse phase)
        sim.worldType = WorldType.SHAPE_MATCH
        val initialShapePulse = sim.shapes[0].pulsePhase

        repeat(steps) { sim.update(dt) }

        val shapePulseDelta = sim.shapes[0].pulsePhase - initialShapePulse
        val shapePulseHz = (shapePulseDelta / totalTime) / (2f * PI.toFloat())

        assertTrue("Shape pulse Hz $shapePulseHz must be > 0.0 Hz (active measurement)", shapePulseHz > 0.1f)
        assertTrue("Shape pulse Hz $shapePulseHz must be < 3.0 Hz (photosensitivity safe)", shapePulseHz < 3.0f)

        // 5. World: Bubble Count (Bubble wobble phase)
        sim.worldType = WorldType.BUBBLE_COUNT
        sim.bubbles[0].reset(500f, 300f, 40f, 100f, 1, Color.Cyan, 0f)
        val initialBubbleWobble = sim.bubbles[0].wobblePhase

        repeat(steps) { sim.update(dt) }

        val bubbleWobbleDelta = sim.bubbles[0].wobblePhase - initialBubbleWobble
        val bubbleWobbleHz = (bubbleWobbleDelta / totalTime) / (2f * PI.toFloat())

        assertTrue("Bubble wobble Hz $bubbleWobbleHz must be > 0.0 Hz (active measurement)", bubbleWobbleHz > 0.1f)
        assertTrue("Bubble wobble Hz $bubbleWobbleHz must be < 3.0 Hz (photosensitivity safe)", bubbleWobbleHz < 3.0f)
    }
}
