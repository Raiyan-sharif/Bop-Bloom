package raiyan.student.bopandbloom

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import raiyan.student.bopandbloom.model.AgeMode
import raiyan.student.bopandbloom.model.WorldType

@RunWith(AndroidJUnit4::class)
class GameUiTest {

    @Test
    fun verifyPackageName() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("raiyan.student.bopandbloom", appContext.packageName)
    }

    @Test
    fun verifyWorldTypeTitles() {
        assertEquals(4, WorldType.entries.size)
        assertEquals("Animal Choir", WorldType.ANIMAL_CHOIR.title)
        assertEquals("Color Rain", WorldType.COLOR_RAIN.title)
        assertEquals("Peek-a-Boo Grove", WorldType.PEEK_A_BOO.title)
        assertEquals("Starlight Lullaby", WorldType.STARLIGHT_LULLABY.title)
    }

    @Test
    fun verifyAgeModeTitles() {
        assertEquals(2, AgeMode.entries.size)
        assertEquals("6–12 Months", AgeMode.INFANT_6_12M.label)
        assertEquals("12–24 Months", AgeMode.TODDLER_12_24M.label)
    }
}
