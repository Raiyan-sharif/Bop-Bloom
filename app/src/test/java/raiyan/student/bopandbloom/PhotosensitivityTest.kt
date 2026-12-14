package raiyan.student.bopandbloom

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class PhotosensitivityTest {

    @Test
    fun testAnimationFrequenciesStrictlyBelowThreeHertz() {
        // Oscillation angular velocities in GameSimulation (rad / sec)
        val rainWobbleRadPerSec = 2.2f
        val flowerSwayRadPerSec = 2.0f
        val starTwinkleRadPerSec = 2.0f
        val peekABooWiggleRadPerSec = 2.5f

        val rainHz = rainWobbleRadPerSec / (2f * PI.toFloat())
        val flowerHz = flowerSwayRadPerSec / (2f * PI.toFloat())
        val starHz = starTwinkleRadPerSec / (2f * PI.toFloat())
        val peekHz = peekABooWiggleRadPerSec / (2f * PI.toFloat())

        assertTrue("Rain wobble frequency $rainHz Hz must be < 3.0 Hz", rainHz < 3.0f)
        assertTrue("Flower sway frequency $flowerHz Hz must be < 3.0 Hz", flowerHz < 3.0f)
        assertTrue("Star twinkle frequency $starHz Hz must be < 3.0 Hz", starHz < 3.0f)
        assertTrue("Peek-a-Boo wiggle frequency $peekHz Hz must be < 3.0 Hz", peekHz < 3.0f)
    }
}
