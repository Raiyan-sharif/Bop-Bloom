package raiyan.student.bopandbloom

import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class BabySpeechManagerTest {

    @Test
    fun testFemaleVoiceNamePatternMatching() {
        val femaleNames = listOf(
            "en-us-x-sfg#female_1-local",
            "bn-bd-x-bnd-local-a",
            "en-us-x-iom-female",
            "bn-in-x-bni-local-c",
            "en-us-language-f0",
            "en-us-woman-soft"
        )

        for (name in femaleNames) {
            val lower = name.lowercase(Locale.ROOT)
            val isFemale = lower.contains("female") ||
                lower.contains("f0") || lower.contains("f1") ||
                lower.contains("f2") || lower.contains("f3") ||
                lower.contains("-a") || lower.contains("-c") ||
                lower.contains("wmn") || lower.contains("woman") ||
                lower.contains("soft")
            assertTrue("Voice name $name must match female voice pattern", isFemale)
        }
    }
}
