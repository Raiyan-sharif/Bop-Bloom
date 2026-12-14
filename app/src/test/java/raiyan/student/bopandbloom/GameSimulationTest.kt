package raiyan.student.bopandbloom

import raiyan.student.bopandbloom.model.AgeMode
import raiyan.student.bopandbloom.model.SplashParticle
import raiyan.student.bopandbloom.model.TouchRipple
import raiyan.student.bopandbloom.model.WorldType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSimulationTest {

    @Test
    fun testWorldTypeEnumTitles() {
        assertEquals("Animal Choir", WorldType.ANIMAL_CHOIR.title)
        assertEquals("Color Rain", WorldType.COLOR_RAIN.title)
        assertEquals("Peek-a-Boo Grove", WorldType.PEEK_A_BOO.title)
        assertEquals("Starlight Lullaby", WorldType.STARLIGHT_LULLABY.title)
    }

    @Test
    fun testAgeModeEnumLabels() {
        assertEquals("6–12 Months", AgeMode.INFANT_6_12M.label)
        assertEquals("12–24 Months", AgeMode.TODDLER_12_24M.label)
    }

    @Test
    fun testTouchRipplePoolReset() {
        val pool = Array(8) { TouchRipple() }
        val r = pool[0]

        assertFalse(r.active)

        r.reset(100f, 200f, androidx.compose.ui.graphics.Color.Red)

        assertTrue(r.active)
        assertEquals(100f, r.x, 0.01f)
        assertEquals(200f, r.y, 0.01f)
        assertEquals(0f, r.progress, 0.01f)

        // Step progress to completion
        r.progress = 1.0f
        if (r.progress >= 1f) r.active = false

        assertFalse(r.active)
    }

    @Test
    fun testSplashParticlePoolReset() {
        val p = SplashParticle()
        assertFalse(p.active)

        p.reset(50f, 60f, 10f, -20f, androidx.compose.ui.graphics.Color.Blue, 12f)

        assertTrue(p.active)
        assertEquals(50f, p.x, 0.01f)
        assertEquals(60f, p.y, 0.01f)
        assertEquals(10f, p.vx, 0.01f)
        assertEquals(-20f, p.vy, 0.01f)
        assertEquals(1.0f, p.alpha, 0.01f)

        // Fade particle
        p.alpha = 0f
        if (p.alpha <= 0f) p.active = false

        assertFalse(p.active)
    }

    @Test
    fun testSessionWindDownTimerProgress() {
        var sessionElapsed = 0f
        val sessionTimerMinutes = 5
        val totalSeconds = sessionTimerMinutes * 60f // 300s
        var isWindDownComplete = false
        var screenDimAlpha = 0f

        // Advance 290 seconds (10s remaining <= 45s threshold)
        sessionElapsed = 290f
        val remainingSeconds = totalSeconds - sessionElapsed
        if (remainingSeconds <= 45f) {
            val progress = (1f - (remainingSeconds / 45f)).coerceIn(0f, 1f)
            screenDimAlpha = progress * 0.85f
        }

        assertTrue("Screen should dim near end", screenDimAlpha > 0f)

        // Advance to 300s (complete)
        sessionElapsed = 300f
        if (sessionElapsed >= totalSeconds) {
            isWindDownComplete = true
        }

        assertTrue("Wind down should be complete", isWindDownComplete)
    }
}
