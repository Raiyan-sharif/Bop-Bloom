package raiyan.student.bopandbloom

import android.app.ActivityManager
import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import raiyan.student.bopandbloom.audio.BabyAudioEngine
import raiyan.student.bopandbloom.audio.BabySpeechManager
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.settings.GameViewModel
import raiyan.student.bopandbloom.ui.GameCanvasScreen
import raiyan.student.bopandbloom.ui.ParentSettingsSheet

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()

        val audioEngine = BabyAudioEngine(this)
        val speechManager = BabySpeechManager(this, audioEngine)
        val simulation = GameSimulation(audioEngine, speechManager)

        setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                val lifecycleOwner = LocalLifecycleOwner.current
                val prefs by viewModel.prefsState.collectAsStateWithLifecycle()

                var showParentSheet by remember { mutableStateOf(false) }

                // Synchronize DataStore state with GameSimulation & BabyAudioEngine
                DisposableEffect(prefs) {
                    simulation.worldType = prefs.worldType
                    simulation.ageMode = prefs.ageMode
                    simulation.sessionTimerMinutes = prefs.sessionTimerMinutes
                    simulation.isAutoRotateEnabled = prefs.isAutoRotateEnabled

                    audioEngine.masterVolume = prefs.masterVolume
                    audioEngine.isMuted = prefs.isMuted
                    speechManager.isMuted = prefs.isMuted
                    onDispose { }
                }

                // Dynamic Keep Screen On flag: ONLY during active play
                DisposableEffect(showParentSheet, simulation.isWindDownComplete) {
                    val shouldKeepOn = !showParentSheet && !simulation.isWindDownComplete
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
                                audioEngine.start()
                            }
                            Lifecycle.Event.ON_PAUSE -> {
                                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                audioEngine.stop()
                            }
                            Lifecycle.Event.ON_DESTROY -> {
                                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                audioEngine.stop()
                                speechManager.shutdown()
                            }
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        audioEngine.stop()
                        speechManager.shutdown()
                    }
                }

                val isPinned = isScreenPinned()

                GameCanvasScreen(
                    simulation = simulation,
                    currentWorld = prefs.worldType,
                    currentAgeMode = prefs.ageMode,
                    isParentSettingsOpen = showParentSheet,
                    onOpenParentSettings = { showParentSheet = true }
                )

                if (showParentSheet) {
                    ParentSettingsSheet(
                        selectedWorld = prefs.worldType,
                        selectedAgeMode = prefs.ageMode,
                        selectedTimbre = prefs.defaultTimbre,
                        masterVolume = prefs.masterVolume,
                        isMuted = prefs.isMuted,
                        sessionTimerMinutes = prefs.sessionTimerMinutes,
                        isAutoRotateEnabled = prefs.isAutoRotateEnabled,
                        isScreenPinned = isPinned,
                        onSelectWorld = { world -> viewModel.selectWorld(world) },
                        onSelectAgeMode = { mode -> viewModel.selectAgeMode(mode) },
                        onSelectTimbre = { timbre -> viewModel.selectDefaultTimbre(timbre) },
                        onVolumeChange = { vol -> viewModel.setMasterVolume(vol) },
                        onMuteToggle = { muted -> viewModel.toggleMute(muted) },
                        onSelectSessionTimer = { min -> viewModel.setSessionTimerMinutes(min) },
                        onToggleAutoRotate = { enabled -> viewModel.toggleAutoRotate(enabled) },
                        onPinScreenForBaby = {
                            try {
                                startLockTask()
                            } catch (_: Exception) {
                                Toast.makeText(
                                    this,
                                    "Enable Screen Pinning in Android Settings > Security to lock the screen.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        onUnpinScreen = {
                            try {
                                stopLockTask()
                            } catch (_: Exception) {
                            }
                        },
                        onDismiss = { showParentSheet = false }
                    )
                }
            }
        }
    }

    private fun isScreenPinned(): Boolean {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
