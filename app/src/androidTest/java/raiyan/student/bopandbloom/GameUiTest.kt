package raiyan.student.bopandbloom

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso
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
import raiyan.student.bopandbloom.model.DisplayMode
import raiyan.student.bopandbloom.model.VoiceGender
import raiyan.student.bopandbloom.model.WorldType
import raiyan.student.bopandbloom.ui.GameCanvasScreen
import raiyan.student.bopandbloom.ui.ParentGateConfirmationDialog
import raiyan.student.bopandbloom.ui.ParentSettingsSheet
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
    fun verifyGameCanvasSetsSimulationDensityToDeviceDensity() {
        composeTestRule.mainClock.autoAdvance = false
        val sim = GameSimulation(UiTestNotePlayer(), UiTestWordSpeaker(), UiTestGameClock())
        var deviceDensity = 0f

        composeTestRule.setContent {
            deviceDensity = LocalDensity.current.density
            BopAndBloomTheme {
                GameCanvasScreen(
                    simulation = sim,
                    currentWorld = WorldType.ANIMAL_CHOIR,
                    currentAgeMode = AgeMode.TODDLER_12_24M,
                    isParentSettingsOpen = false,
                    onOpenParentSettings = {}
                )
            }
        }

        composeTestRule.mainClock.advanceTimeBy(100)
        assertEquals(deviceDensity, sim.density, 0.01f)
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
        composeTestRule.mainClock.autoAdvance = false
        val sim = GameSimulation(UiTestNotePlayer(), UiTestWordSpeaker(), UiTestGameClock())

        composeTestRule.setContent {
            BopAndBloomTheme(ageMode = AgeMode.TODDLER_12_24M) {
                GameCanvasScreen(
                    simulation = sim,
                    currentWorld = WorldType.ANIMAL_CHOIR,
                    currentAgeMode = AgeMode.TODDLER_12_24M,
                    isParentSettingsOpen = false,
                    onOpenParentSettings = {}
                )
            }
        }

        sim.sessionPhase = SessionPhase.COMPLETED
        composeTestRule.mainClock.advanceTimeBy(100)

        composeTestRule.onNodeWithText("All Done Playing!").assertIsDisplayed()
    }

    @Test
    fun verifyParentGateHold3SecondsOpensConfirmationDialog() {
        composeTestRule.mainClock.autoAdvance = false
        val sim = GameSimulation(UiTestNotePlayer(), UiTestWordSpeaker(), UiTestGameClock())

        composeTestRule.setContent {
            BopAndBloomTheme(ageMode = AgeMode.TODDLER_12_24M) {
                GameCanvasScreen(
                    simulation = sim,
                    currentWorld = WorldType.ANIMAL_CHOIR,
                    currentAgeMode = AgeMode.TODDLER_12_24M,
                    isParentSettingsOpen = false,
                    onOpenParentSettings = {}
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Hold 3 seconds for Parent Settings")
            .performTouchInput {
                down(center)
            }

        composeTestRule.mainClock.advanceTimeBy(3100)

        composeTestRule.onNodeWithContentDescription("Hold 3 seconds for Parent Settings")
            .performTouchInput {
                up()
            }

        composeTestRule.mainClock.advanceTimeBy(100)
        composeTestRule.onNodeWithText("Adult Confirmation").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tap the numbers in order (1, 2, 3) to open Parent Controls.").assertIsDisplayed()
    }

    @Test
    fun verifyParentGateReleaseAt2900msResetsWithoutOpeningDialog() {
        composeTestRule.mainClock.autoAdvance = false
        val sim = GameSimulation(UiTestNotePlayer(), UiTestWordSpeaker(), UiTestGameClock())

        composeTestRule.setContent {
            BopAndBloomTheme(ageMode = AgeMode.TODDLER_12_24M) {
                GameCanvasScreen(
                    simulation = sim,
                    currentWorld = WorldType.ANIMAL_CHOIR,
                    currentAgeMode = AgeMode.TODDLER_12_24M,
                    isParentSettingsOpen = false,
                    onOpenParentSettings = {}
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Hold 3 seconds for Parent Settings")
            .performTouchInput {
                down(center)
            }

        composeTestRule.mainClock.advanceTimeBy(2900)

        composeTestRule.onNodeWithContentDescription("Hold 3 seconds for Parent Settings")
            .performTouchInput {
                up()
            }

        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.onNodeWithText("Adult Confirmation").assertDoesNotExist()
    }

    @Test
    fun verifyParentGateDrag20dpFailsAndResetsHold() {
        composeTestRule.mainClock.autoAdvance = false
        val sim = GameSimulation(UiTestNotePlayer(), UiTestWordSpeaker(), UiTestGameClock())

        composeTestRule.setContent {
            BopAndBloomTheme(ageMode = AgeMode.TODDLER_12_24M) {
                GameCanvasScreen(
                    simulation = sim,
                    currentWorld = WorldType.ANIMAL_CHOIR,
                    currentAgeMode = AgeMode.TODDLER_12_24M,
                    isParentSettingsOpen = false,
                    onOpenParentSettings = {}
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Hold 3 seconds for Parent Settings")
            .performTouchInput {
                down(center)
                moveBy(Offset(60f, 60f))
            }

        composeTestRule.mainClock.advanceTimeBy(3100)

        composeTestRule.onNodeWithContentDescription("Hold 3 seconds for Parent Settings")
            .performTouchInput {
                up()
            }

        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.onNodeWithText("Adult Confirmation").assertDoesNotExist()
    }

    @Test
    fun verifyParentGateTwoPointerHoldFailsAndResetsHold() {
        composeTestRule.mainClock.autoAdvance = false
        val sim = GameSimulation(UiTestNotePlayer(), UiTestWordSpeaker(), UiTestGameClock())

        composeTestRule.setContent {
            BopAndBloomTheme(ageMode = AgeMode.TODDLER_12_24M) {
                GameCanvasScreen(
                    simulation = sim,
                    currentWorld = WorldType.ANIMAL_CHOIR,
                    currentAgeMode = AgeMode.TODDLER_12_24M,
                    isParentSettingsOpen = false,
                    onOpenParentSettings = {}
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Hold 3 seconds for Parent Settings")
            .performTouchInput {
                down(0, center)
                down(1, center + Offset(10f, 10f))
            }

        composeTestRule.mainClock.advanceTimeBy(3100)

        composeTestRule.onNodeWithContentDescription("Hold 3 seconds for Parent Settings")
            .performTouchInput {
                up(0)
                up(1)
            }

        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.onNodeWithText("Adult Confirmation").assertDoesNotExist()
    }

    @Test
    fun verifyBackGestureConsumedDuringPlay() {
        composeTestRule.mainClock.autoAdvance = false
        val sim = GameSimulation(UiTestNotePlayer(), UiTestWordSpeaker(), UiTestGameClock())

        composeTestRule.setContent {
            BopAndBloomTheme(ageMode = AgeMode.TODDLER_12_24M) {
                GameCanvasScreen(
                    simulation = sim,
                    currentWorld = WorldType.ANIMAL_CHOIR,
                    currentAgeMode = AgeMode.TODDLER_12_24M,
                    isParentSettingsOpen = false,
                    onOpenParentSettings = {}
                )
            }
        }

        Espresso.pressBackUnconditionally()
        composeTestRule.mainClock.advanceTimeBy(100)

        composeTestRule.onNodeWithContentDescription("Hold 3 seconds for Parent Settings").assertIsDisplayed()
    }

    private fun showParentControls(
        onExitApp: () -> Unit = {},
        onSelectVoiceGender: (VoiceGender) -> Unit = {},
        onSelectDisplayMode: (DisplayMode) -> Unit = {},
        ageMode: AgeMode = AgeMode.TODDLER_12_24M,
        isMicrophoneAllowed: Boolean = true,
        voiceProblem: String = "",
        onSelectAgeMode: (AgeMode) -> Unit = {},
        onSelectVoiceTimeLimit: (Int) -> Unit = {},
        onAllowMicrophone: () -> Unit = {},
        world: WorldType = WorldType.ANIMAL_CHOIR,
        onSelectWorld: (WorldType) -> Unit = {},
        isMuted: Boolean = false,
        onMuteToggle: (Boolean) -> Unit = {},
        isHalalModeEnabled: Boolean = false,
        onToggleHalalMode: (Boolean) -> Unit = {},
        isIslamicMusicEnabled: Boolean = false,
        onToggleIslamicMusic: (Boolean) -> Unit = {},
        isScreenPinned: Boolean = false,
        showPinningGuidance: Boolean = false,
        needsVoiceInstall: Boolean = false,
        onInstallVoice: () -> Unit = {},
        onSelectSessionTimer: (Int) -> Unit = {},
        onReplayTutorial: () -> Unit = {},
        onDismiss: () -> Unit = {}
    ) {
        composeTestRule.setContent {
            BopAndBloomTheme {
                ParentSettingsSheet(
                    selectedWorld = world,
                    selectedAgeMode = ageMode,
                    selectedTimbre = SynthTimbre.MARIMBA,
                    masterVolume = 0.8f,
                    isMuted = isMuted,
                    isHalalModeEnabled = isHalalModeEnabled,
                    isIslamicMusicEnabled = isIslamicMusicEnabled,
                    musicVolume = 0.6f,
                    selectedVoiceGender = VoiceGender.FEMALE,
                    selectedDisplayMode = DisplayMode.FLOATING,
                    voiceTimeLimitSeconds = 0,
                    isMicrophoneAllowed = isMicrophoneAllowed,
                    voiceProblem = voiceProblem,
                    needsVoiceInstall = needsVoiceInstall,
                    sessionTimerMinutes = 0,
                    isAutoRotateEnabled = false,
                    isScreenPinned = isScreenPinned,
                    showPinningGuidance = showPinningGuidance,
                    onSelectWorld = onSelectWorld,
                    onSelectAgeMode = onSelectAgeMode,
                    onSelectTimbre = {},
                    onVolumeChange = {},
                    onMuteToggle = onMuteToggle,
                    onToggleHalalMode = onToggleHalalMode,
                    onToggleIslamicMusic = onToggleIslamicMusic,
                    onMusicVolumeChange = {},
                    onSelectVoiceGender = onSelectVoiceGender,
                    onSelectDisplayMode = onSelectDisplayMode,
                    onSelectVoiceTimeLimit = onSelectVoiceTimeLimit,
                    onAllowMicrophone = onAllowMicrophone,
                    onInstallVoice = onInstallVoice,
                    onReplayTutorial = onReplayTutorial,
                    onSelectSessionTimer = onSelectSessionTimer,
                    onToggleAutoRotate = {},
                    onPinScreenForBaby = {},
                    onUnpinScreen = {},
                    onExitApp = onExitApp,
                    onDismiss = onDismiss
                )
            }
        }
    }

    @Test
    fun verifyParentControlsShowsExitAppButtonAtTopAndInvokesExit() {
        var exitClicked = false
        showParentControls(onExitApp = { exitClicked = true })

        composeTestRule.onNodeWithText("Parent Controls").assertIsDisplayed()
        composeTestRule.onNodeWithText("Exit App").assertIsDisplayed()
        composeTestRule.onNodeWithText("Exit App").performClick()
        assertTrue("Exit App must invoke onExitApp", exitClicked)
    }

    @Test
    fun verifyParentControlsOffersFemaleAndMaleVoice() {
        var selected: VoiceGender? = null
        showParentControls(onSelectVoiceGender = { selected = it })

        composeTestRule.onNodeWithText("Female").performScrollTo().assertIsDisplayed().assertIsSelected()
        composeTestRule.onNodeWithText("Male").performScrollTo().assertIsNotSelected().performClick()
        assertEquals(VoiceGender.MALE, selected)
    }

    @Test
    fun verifyParentControlsOffersFloatingAndShowAllDisplay() {
        var selected: DisplayMode? = null
        showParentControls(onSelectDisplayMode = { selected = it })

        composeTestRule.onNodeWithText("Floating").performScrollTo().assertIsDisplayed().assertIsSelected()
        composeTestRule.onNodeWithText("Show All").performScrollTo().assertIsNotSelected().performClick()
        assertEquals(DisplayMode.STATIC, selected)
    }

    @Test
    fun verifyParentControlsShowsEveryWorldAsATileAndSelectsOnTap() {
        var selected: WorldType? = null
        showParentControls(world = WorldType.COLOR_RAIN, onSelectWorld = { selected = it })

        for (world in WorldType.entries) {
            composeTestRule.onNodeWithText(world.title).performScrollTo().assertIsDisplayed()
        }
        composeTestRule.onNodeWithText("Color Rain").assertIsSelected()
        composeTestRule.onNodeWithText("Animal Choir").assertIsNotSelected()
        composeTestRule.onNodeWithText(WorldType.COLOR_RAIN.subtitle).performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithText("Arabic Alphabet").performScrollTo().performClick()
        assertEquals(WorldType.ARABIC_ALPHABET, selected)
    }

    @Test
    fun verifyParentControlsHeaderSummarisesTheCurrentSetup() {
        showParentControls(world = WorldType.PEEK_A_BOO, isMuted = true)
        composeTestRule.onNodeWithText("Peek-a-Boo Grove · 12–24 Months · Sound off").assertIsDisplayed()
    }

    @Test
    fun verifyParentControlsCloseButtonDismisses() {
        var dismissed = false
        showParentControls(onDismiss = { dismissed = true })

        composeTestRule.onNodeWithContentDescription("Close").assertIsDisplayed().performClick()
        assertTrue(dismissed)
    }

    @Test
    fun verifyParentControlsSoundSwitchTogglesMuteFromTheWholeHeader() {
        var muted: Boolean? = null
        showParentControls(onMuteToggle = { muted = it })

        composeTestRule.onNodeWithText("Sound & Voice").performScrollTo().performClick()
        assertEquals("Turning the switch off mutes", true, muted)
    }

    @Test
    fun verifyParentControlsMusicSwitchesReportTheirNewState() {
        var halal: Boolean? = null
        var islamic: Boolean? = null
        showParentControls(
            isHalalModeEnabled = true,
            onToggleHalalMode = { halal = it },
            onToggleIslamicMusic = { islamic = it }
        )

        composeTestRule.onNodeWithText("Halal Audio Mode").performScrollTo().performClick()
        assertEquals(false, halal)
        composeTestRule.onNodeWithText("Islamic Music (Nasheed-style)").performScrollTo().performClick()
        assertEquals(true, islamic)
    }

    @Test
    fun verifyParentControlsMusicVolumeOnlyAppearsWhileIslamicMusicIsOn() {
        showParentControls(isIslamicMusicEnabled = false)
        composeTestRule.onNodeWithText("Music volume").assertDoesNotExist()
    }

    @Test
    fun verifyParentControlsShowsMusicVolumeWhenIslamicMusicIsOn() {
        showParentControls(isIslamicMusicEnabled = true)
        composeTestRule.onNodeWithText("Music volume").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun verifyParentControlsHalalModeOffersOnlyDuffAndMarimba() {
        showParentControls(isHalalModeEnabled = true)
        composeTestRule.onNodeWithText("Duff / Soft Knock").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Marimba").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kalimba").assertDoesNotExist()
        composeTestRule.onNodeWithText("Music box").assertDoesNotExist()
    }

    @Test
    fun verifyParentControlsSessionTimerChoicesAreSelectable() {
        var minutes = -1
        showParentControls(onSelectSessionTimer = { minutes = it })

        composeTestRule.onNodeWithText("Off").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithText("10 Min").performScrollTo().assertIsNotSelected().performClick()
        assertEquals(10, minutes)
    }

    @Test
    fun verifyParentControlsReplayTutorialReplaysAndClosesTheSheet() {
        var replayed = false
        var dismissed = false
        showParentControls(onReplayTutorial = { replayed = true }, onDismiss = { dismissed = true })

        composeTestRule.onNodeWithText("Replay Baby Tutorial").performScrollTo().performClick()
        assertTrue(replayed)
        assertTrue(dismissed)
    }

    @Test
    fun verifyParentControlsOffersPinningAndShowsWhySettingsBlockIt() {
        showParentControls(showPinningGuidance = true)
        composeTestRule.onNodeWithText("Pin Screen for Baby").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Unpin Screen").assertDoesNotExist()
        composeTestRule.onNodeWithText(
            "Screen Pinning is disabled in Android settings. To lock the screen, open Android " +
                "Settings > Security > App Pinning and turn it ON."
        ).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun verifyParentControlsOffersUnpinWhileThePhoneIsPinned() {
        showParentControls(isScreenPinned = true, showPinningGuidance = true)
        composeTestRule.onNodeWithText("Unpin Screen").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Pin Screen for Baby").assertDoesNotExist()
        composeTestRule.onNodeWithText("Screen Pinning is disabled", substring = true).assertDoesNotExist()
    }

    @Test
    fun verifyParentControlsOffersToInstallMissingNativeVoice() {
        var installRequested = false
        showParentControls(
            world = WorldType.BENGALI_ALPHABET,
            needsVoiceInstall = true,
            onInstallVoice = { installRequested = true }
        )

        composeTestRule.onNodeWithText("Install voice data").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(installRequested)
        composeTestRule.onNodeWithText("The native Bengali voice is not installed", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun verifyParentControlsHidesTheVoiceInstallOfferWhenNotNeeded() {
        showParentControls(needsVoiceInstall = false)
        composeTestRule.onNodeWithText("Install voice data").assertDoesNotExist()
    }
    @Test
    fun verifyParentControlsOffersTheAgeTwoPlusMode() {
        var selected: AgeMode? = null
        showParentControls(onSelectAgeMode = { selected = it })

        composeTestRule.onNodeWithText("12–24 Months").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithText("Say It Game").assertDoesNotExist()
        composeTestRule.onNodeWithText("2+ Years").performScrollTo().assertIsNotSelected().performClick()
        assertEquals(AgeMode.PRESCHOOL_2_PLUS, selected)
    }

    @Test
    fun verifyAgeTwoPlusShowsTheSayItGameTimeLimitChoices() {
        var seconds = -1
        showParentControls(ageMode = AgeMode.PRESCHOOL_2_PLUS, onSelectVoiceTimeLimit = { seconds = it })

        composeTestRule.onNodeWithText("2+ Years").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithText("Say It Game").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("No limit").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithText("2 Min").performScrollTo().assertIsNotSelected().performClick()
        assertEquals(120, seconds)
        composeTestRule.onNodeWithText("Allow microphone").assertDoesNotExist()
    }

    @Test
    fun verifyAgeTwoPlusAsksForTheMicrophoneWhenItIsOff() {
        var asked = false
        showParentControls(
            ageMode = AgeMode.PRESCHOOL_2_PLUS,
            isMicrophoneAllowed = false,
            onAllowMicrophone = { asked = true }
        )

        composeTestRule.onNodeWithText("Allow microphone").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(asked)
    }

    @Test
    fun verifyAgeTwoPlusTellsTheParentWhyVoiceIsNotWorking() {
        showParentControls(ageMode = AgeMode.PRESCHOOL_2_PLUS, voiceProblem = "Voice needs internet")
        composeTestRule.onNodeWithText("Voice needs internet.").performScrollTo().assertIsDisplayed()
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
