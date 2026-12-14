package raiyan.student.bopandbloom

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import raiyan.student.bopandbloom.engine.AudioEngineNotePlayer
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.engine.SessionPhase
import raiyan.student.bopandbloom.engine.SpeechManagerWordSpeaker
import raiyan.student.bopandbloom.engine.SystemGameClock
import raiyan.student.bopandbloom.model.AgeMode
import raiyan.student.bopandbloom.model.WorldType
import raiyan.student.bopandbloom.ui.GameCanvasScreen
import raiyan.student.bopandbloom.ui.WindDownScreen
import raiyan.student.bopandbloom.ui.theme.BopAndBloomTheme

@RunWith(AndroidJUnit4::class)
class GameUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun verifyPackageName() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("raiyan.student.bopandbloom", appContext.packageName)
    }

    @Test
    fun verifyWindDownScreenAppearsWhenSessionCompleted() {
        var restartClicked = false
        var settingsClicked = false

        composeTestRule.setContent {
            BopAndBloomTheme(ageMode = AgeMode.TODDLER_12_24M) {
                WindDownScreen(
                    onRestartSession = { restartClicked = true },
                    onOpenParentSettings = { settingsClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithText("All Done Playing!").assertIsDisplayed()
        composeTestRule.onNodeWithText("Play Again").assertIsDisplayed()
        composeTestRule.onNodeWithText("Parent Controls").assertIsDisplayed()
    }

    @Test
    fun verifyWorldAndAgeModeTitles() {
        assertEquals(4, WorldType.entries.size)
        assertEquals("Animal Choir", WorldType.ANIMAL_CHOIR.title)
        assertEquals("Color Rain", WorldType.COLOR_RAIN.title)
        assertEquals("Peek-a-Boo Grove", WorldType.PEEK_A_BOO.title)
        assertEquals("Starlight Lullaby", WorldType.STARLIGHT_LULLABY.title)

        assertEquals(2, AgeMode.entries.size)
        assertEquals("6–12 Months", AgeMode.INFANT_6_12M.label)
        assertEquals("12–24 Months", AgeMode.TODDLER_12_24M.label)
    }
}
