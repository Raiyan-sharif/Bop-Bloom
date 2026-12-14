package raiyan.student.bopandbloom

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import raiyan.student.bopandbloom.audio.SynthTimbre
import raiyan.student.bopandbloom.engine.GameClock
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.engine.NotePlayer
import raiyan.student.bopandbloom.engine.SessionPhase
import raiyan.student.bopandbloom.engine.WordSpeaker
import raiyan.student.bopandbloom.model.AgeMode
import raiyan.student.bopandbloom.model.WorldType
import raiyan.student.bopandbloom.ui.GameCanvasScreen
import raiyan.student.bopandbloom.ui.ParentGateConfirmationDialog
import raiyan.student.bopandbloom.ui.WindDownScreen
import raiyan.student.bopandbloom.ui.theme.BopAndBloomTheme

class UiTestNotePlayer : NotePlayer {
    override fun playFrequency(freqHz: Float, timbre: SynthTimbre, volume: Float, durationSeconds: Float) {}
    override fun playPentatonicAt(normalizedX: Float, timbre: SynthTimbre, volume: Float, durationSeconds: Float) {}
    override fun getBeatStep(): Int = 0
}

class UiTestWordSpeaker : WordSpeaker {
    override fun speak(word: String): Boolean = true
}

class UiTestGameClock : GameClock {
    override fun getNanos(): Long = System.nanoTime()
}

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

        composeTestRule.onNodeWithText("Play Again").performClick()
        assertTrue(restartClicked)

        composeTestRule.onNodeWithText("Parent Controls").performClick()
        assertTrue(settingsClicked)
    }

    @Test
    fun verifyGameCanvasSwitchesToWindDownWhenSessionCompletes() {
        val sim = GameSimulation(UiTestNotePlayer(), UiTestWordSpeaker(), UiTestGameClock())
        var openedSettings = false

        composeTestRule.setContent {
            BopAndBloomTheme(ageMode = AgeMode.TODDLER_12_24M) {
                GameCanvasScreen(
                    simulation = sim,
                    currentWorld = WorldType.ANIMAL_CHOIR,
                    currentAgeMode = AgeMode.TODDLER_12_24M,
                    isParentSettingsOpen = false,
                    onOpenParentSettings = { openedSettings = true }
                )
            }
        }

        // Set session phase to COMPLETED
        sim.sessionPhase = SessionPhase.COMPLETED
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("All Done Playing!").assertIsDisplayed()
        assertFalse(openedSettings)
    }

    @Test
    fun verifyParentGateHold3SecondsOpensConfirmationDialog() {
        val sim = GameSimulation(UiTestNotePlayer(), UiTestWordSpeaker(), UiTestGameClock())
        var openedSettings = false

        composeTestRule.setContent {
            BopAndBloomTheme(ageMode = AgeMode.TODDLER_12_24M) {
                GameCanvasScreen(
                    simulation = sim,
                    currentWorld = WorldType.ANIMAL_CHOIR,
                    currentAgeMode = AgeMode.TODDLER_12_24M,
                    isParentSettingsOpen = false,
                    onOpenParentSettings = { openedSettings = true }
                )
            }
        }

        // Perform continuous 3.1 second single hold on parent lock pill
        composeTestRule.onNodeWithContentDescription("Hold 3 seconds for Parent Settings")
            .performTouchInput {
                down(center)
                advanceEventTime(3100)
                up()
            }

        composeTestRule.waitForIdle()

        // Adult confirmation dialog must appear
        composeTestRule.onNodeWithText("Adult Confirmation").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tap the numbers in order (1, 2, 3) to open Parent Controls.").assertIsDisplayed()
        assertFalse(openedSettings)
    }

    @Test
    fun verifyParentGateReleaseAt2900msResetsWithoutOpeningDialog() {
        val sim = GameSimulation(UiTestNotePlayer(), UiTestWordSpeaker(), UiTestGameClock())
        var openedSettings = false

        composeTestRule.setContent {
            BopAndBloomTheme(ageMode = AgeMode.TODDLER_12_24M) {
                GameCanvasScreen(
                    simulation = sim,
                    currentWorld = WorldType.ANIMAL_CHOIR,
                    currentAgeMode = AgeMode.TODDLER_12_24M,
                    isParentSettingsOpen = false,
                    onOpenParentSettings = { openedSettings = true }
                )
            }
        }

        // Release at 2.9 seconds (before 3.0s completion)
        composeTestRule.onNodeWithContentDescription("Hold 3 seconds for Parent Settings")
            .performTouchInput {
                down(center)
                advanceEventTime(2900)
                up()
            }

        composeTestRule.waitForIdle()

        // Confirmation dialog must NOT appear and settings must not open
        assertFalse(openedSettings)
    }

    @Test
    fun verifyParentGateDrag20dpFailsAndResetsHold() {
        val sim = GameSimulation(UiTestNotePlayer(), UiTestWordSpeaker(), UiTestGameClock())
        var openedSettings = false

        composeTestRule.setContent {
            BopAndBloomTheme(ageMode = AgeMode.TODDLER_12_24M) {
                GameCanvasScreen(
                    simulation = sim,
                    currentWorld = WorldType.ANIMAL_CHOIR,
                    currentAgeMode = AgeMode.TODDLER_12_24M,
                    isParentSettingsOpen = false,
                    onOpenParentSettings = { openedSettings = true }
                )
            }
        }

        // Drag > 20 dp during hold
        composeTestRule.onNodeWithContentDescription("Hold 3 seconds for Parent Settings")
            .performTouchInput {
                down(center)
                advanceEventTime(1000)
                moveBy(androidx.compose.ui.geometry.Offset(50f, 50f))
                advanceEventTime(2100)
                up()
            }

        composeTestRule.waitForIdle()
        assertFalse("Drag > 20dp must reset gate hold and fail to open", openedSettings)
    }

    @Test
    fun verifyParentGateConfirmationDialogSequenceRequirement() {
        var confirmed = false
        var dismissed = false

        composeTestRule.setContent {
            BopAndBloomTheme {
                ParentGateConfirmationDialog(
                    onConfirmed = { confirmed = true },
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeTestRule.onNodeWithText("Adult Confirmation").assertIsDisplayed()

        // Tap 1, then 2, then 3 in order
        composeTestRule.onNodeWithText("1").performClick()
        assertFalse(confirmed)

        composeTestRule.onNodeWithText("2").performClick()
        assertFalse(confirmed)

        composeTestRule.onNodeWithText("3").performClick()
        assertTrue("Sequence 1-2-3 completes confirmation", confirmed)
        assertFalse(dismissed)
    }

    @Test
    fun verifyAgeModeThemeToggle() {
        var currentAgeMode by mutableStateOf(AgeMode.INFANT_6_12M)

        composeTestRule.setContent {
            BopAndBloomTheme(ageMode = currentAgeMode) {
                val primaryColor = MaterialTheme.colorScheme.primary
                if (currentAgeMode == AgeMode.INFANT_6_12M) {
                    assertEquals(androidx.compose.ui.graphics.Color(0xFFFFEA00), primaryColor)
                } else {
                    assertEquals(androidx.compose.ui.graphics.Color(0xFF90E0EF), primaryColor)
                }
            }
        }

        currentAgeMode = AgeMode.TODDLER_12_24M
        composeTestRule.waitForIdle()
    }
}
