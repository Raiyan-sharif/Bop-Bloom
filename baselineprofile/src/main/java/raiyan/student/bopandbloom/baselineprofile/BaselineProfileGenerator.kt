package raiyan.student.bopandbloom.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Macrobenchmark Baseline Profile Generator covering cold app startup and a 10-second play journey.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {

    @get:Rule
    val baselineRule = BaselineProfileRule()

    @Test
    fun generateBaselineProfile() {
        baselineRule.collect(
            packageName = "raiyan.student.bopandbloom"
        ) {
            // 1. App Startup Journey
            pressHome()
            startActivityAndWait()

            // 2. 10-second play journey simulation
            device.waitForIdle()
            val width = device.displayWidth
            val height = device.displayHeight

            // Perform interactive canvas taps across screen
            repeat(10) { i ->
                val x = (width * (0.2f + (i % 5) * 0.15f)).toInt()
                val y = (height * (0.3f + (i / 5) * 0.3f)).toInt()
                device.click(x, y)
                Thread.sleep(1000)
            }
        }
    }
}
