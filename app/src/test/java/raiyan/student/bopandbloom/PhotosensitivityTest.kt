package raiyan.student.bopandbloom

import raiyan.student.bopandbloom.engine.GameSimulation
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class PhotosensitivityTest {

    @Test
    fun testRealSimulationAnimationFrequenciesStrictlyBelowThreeHertz() {
        val notePlayer = FakeNotePlayer()
        val wordSpeaker = FakeWordSpeaker()
        val clock = FakeGameClock()
        val sim = GameSimulation(notePlayer, wordSpeaker, clock)

        // Drive simulation over 10 seconds (200 steps at dt = 0.05s)
        var maxWobbleDelta = 0f
        var maxSwayDelta = 0f
        var maxStarDelta = 0f
        var maxPeekWiggleDelta = 0f

        var prevWobblePhase = sim.raindrops[0].wobblePhase
        var prevSwayPhase = sim.flowers[0].swayPhase
        var prevStarPhase = sim.stars[0].twinklePhase
        var prevPeekWigglePhase = sim.hidingSpots[0].wigglePhase

        repeat(200) {
            sim.update(0.05f)

            val wobbleDelta = Math.abs(sim.raindrops[0].wobblePhase - prevWobblePhase) / 0.05f
            val swayDelta = Math.abs(sim.flowers[0].swayPhase - prevSwayPhase) / 0.05f
            val starDelta = Math.abs(sim.stars[0].twinklePhase - prevStarPhase) / 0.05f
            val peekDelta = Math.abs(sim.hidingSpots[0].wigglePhase * 12f - prevPeekWigglePhase * 12f) / 0.05f

            if (wobbleDelta > maxWobbleDelta) maxWobbleDelta = wobbleDelta
            if (swayDelta > maxSwayDelta) maxSwayDelta = swayDelta
            if (starDelta > maxStarDelta) maxStarDelta = starDelta
            if (peekDelta > maxPeekWiggleDelta) maxPeekWiggleDelta = peekDelta

            prevWobblePhase = sim.raindrops[0].wobblePhase
            prevSwayPhase = sim.flowers[0].swayPhase
            prevStarPhase = sim.stars[0].twinklePhase
            prevPeekWigglePhase = sim.hidingSpots[0].wigglePhase
        }

        val rainHz = maxWobbleDelta / (2f * PI.toFloat())
        val flowerHz = maxSwayDelta / (2f * PI.toFloat())
        val starHz = maxStarDelta / (2f * PI.toFloat())
        val peekHz = maxPeekWiggleDelta / (2f * PI.toFloat())

        assertTrue("Rain wobble frequency $rainHz Hz must be < 3.0 Hz", rainHz < 3.0f)
        assertTrue("Flower sway frequency $flowerHz Hz must be < 3.0 Hz", flowerHz < 3.0f)
        assertTrue("Star twinkle frequency $starHz Hz must be < 3.0 Hz", starHz < 3.0f)
        assertTrue("Peek-a-Boo wiggle frequency $peekHz Hz must be < 3.0 Hz", peekHz < 3.0f)
    }
}
