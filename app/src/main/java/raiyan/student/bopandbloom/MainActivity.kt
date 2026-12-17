package raiyan.student.bopandbloom

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import raiyan.student.bopandbloom.settings.GameViewModel
import raiyan.student.bopandbloom.ui.GameCanvasScreen
import raiyan.student.bopandbloom.ui.ParentSettingsSheet
import raiyan.student.bopandbloom.ui.theme.BopAndBloomTheme

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()

        setContent {
            val prefs by viewModel.prefsState.collectAsStateWithLifecycle()
            val isLoaded by viewModel.isDataStoreLoaded.collectAsStateWithLifecycle()

            BopAndBloomTheme(ageMode = prefs.ageMode) {
                val lifecycleOwner = LocalLifecycleOwner.current

                var showParentSheet by remember { mutableStateOf(false) }
                var showPinningGuidance by remember { mutableStateOf(false) }
                var isPinnedState by remember { mutableStateOf(isScreenPinned()) }
                // Bumped on resume so the native-voice check re-runs after installing voice data
                var voiceCheckTick by remember { mutableIntStateOf(0) }

                // Dynamic Keep Screen On flag: ONLY during active play
                DisposableEffect(showParentSheet, viewModel.simulation.isWindDownComplete) {
                    val shouldKeepOn = !showParentSheet && !viewModel.simulation.isWindDownComplete
                    if (shouldKeepOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    onDispose {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> {
                                hideSystemBars()
                                isPinnedState = isScreenPinned()
                                voiceCheckTick++
                                viewModel.audioEngine.start()
                            }
                            Lifecycle.Event.ON_PAUSE -> {
                                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                viewModel.audioEngine.stop()
                            }
                            Lifecycle.Event.ON_STOP -> {
                                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                viewModel.audioEngine.stop()
                            }
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        viewModel.audioEngine.stop()
                    }
                }

                if (!isLoaded) {
                    // Neutral branded splash background until DataStore loads preferences
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0D1322)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Bop & Bloom",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                } else {
                    GameCanvasScreen(
                        simulation = viewModel.simulation,
                        currentWorld = prefs.worldType,
                        currentAgeMode = prefs.ageMode,
                        isParentSettingsOpen = showParentSheet,
                        onOpenParentSettings = { showParentSheet = true }
                    )

                    if (showParentSheet) {
                        val needsVoiceInstall = remember(prefs.worldType, voiceCheckTick) {
                            prefs.worldType.needsNativeVoice &&
                                !viewModel.speechManager.isLanguageAvailable(prefs.worldType.speechLanguageTags) &&
                                !viewModel.speechManager.hasClipsForAllLetters(prefs.worldType)
                        }
                        ParentSettingsSheet(
                            selectedWorld = prefs.worldType,
                            selectedAgeMode = prefs.ageMode,
                            selectedTimbre = prefs.defaultTimbre,
                            masterVolume = prefs.masterVolume,
                            isMuted = prefs.isMuted,
                            isHalalModeEnabled = prefs.isHalalModeEnabled,
                            isIslamicMusicEnabled = prefs.isIslamicMusicEnabled,
                            musicVolume = prefs.musicVolume,
                            selectedVoiceGender = prefs.voiceGender,
                            selectedDisplayMode = prefs.displayMode,
                            needsVoiceInstall = needsVoiceInstall,
                            sessionTimerMinutes = prefs.sessionTimerMinutes,
                            isAutoRotateEnabled = prefs.isAutoRotateEnabled,
                            isScreenPinned = isPinnedState,
                            showPinningGuidance = showPinningGuidance,
                            onSelectWorld = { world -> viewModel.selectWorld(world) },
                            onSelectAgeMode = { mode -> viewModel.selectAgeMode(mode) },
                            onSelectTimbre = { timbre -> viewModel.selectDefaultTimbre(timbre) },
                            onVolumeChange = { vol -> viewModel.setMasterVolume(vol) },
                            onMuteToggle = { muted -> viewModel.toggleMute(muted) },
                            onToggleHalalMode = { enabled -> viewModel.toggleHalalMode(enabled) },
                            onToggleIslamicMusic = { enabled -> viewModel.toggleIslamicMusic(enabled) },
                            onMusicVolumeChange = { vol -> viewModel.setMusicVolume(vol) },
                            onSelectVoiceGender = { gender -> viewModel.selectVoiceGender(gender) },
                            onSelectDisplayMode = { mode -> viewModel.selectDisplayMode(mode) },
                            onInstallVoice = { openVoiceDataInstaller() },
                            onReplayTutorial = { viewModel.replayTutorials() },
                            onSelectSessionTimer = { min -> viewModel.setSessionTimerMinutes(min) },
                            onToggleAutoRotate = { enabled -> viewModel.toggleAutoRotate(enabled) },
                            onPinScreenForBaby = {
                                try {
                                    startLockTask()
                                    isPinnedState = isScreenPinned()
                                    showPinningGuidance = !isPinnedState
                                } catch (_: Exception) {
                                    showPinningGuidance = true
                                }
                            },
                            onUnpinScreen = {
                                try {
                                    stopLockTask()
                                    isPinnedState = isScreenPinned()
                                    showPinningGuidance = false
                                } catch (_: Exception) {
                                }
                            },
                            onExitApp = {
                                // Release screen pinning first so the task can actually close
                                try {
                                    stopLockTask()
                                } catch (_: Exception) {
                                }
                                finishAffinity()
                            },
                            onDismiss = { showParentSheet = false }
                        )
                    }
                }
            }
        }
    }

    private fun isScreenPinned(): Boolean {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
    }

    private fun openVoiceDataInstaller() {
        try {
            startActivity(viewModel.speechManager.createInstallVoiceDataIntent())
        } catch (_: Exception) {
            try {
                startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
            }
        }
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
