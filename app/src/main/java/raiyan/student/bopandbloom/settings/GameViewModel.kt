package raiyan.student.bopandbloom.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import raiyan.student.bopandbloom.audio.BabyAudioEngine
import raiyan.student.bopandbloom.audio.SynthTimbre
import raiyan.student.bopandbloom.engine.AudioEngineNotePlayer
import raiyan.student.bopandbloom.engine.GameSimulation
import raiyan.student.bopandbloom.engine.SpeechManagerWordSpeaker
import raiyan.student.bopandbloom.engine.SystemGameClock
import raiyan.student.bopandbloom.model.AgeMode
import raiyan.student.bopandbloom.model.Alphabets
import raiyan.student.bopandbloom.model.DisplayMode
import raiyan.student.bopandbloom.model.VoiceGender
import raiyan.student.bopandbloom.model.WorldType
import raiyan.student.bopandbloom.speech.BabySpeechManager

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = UserPreferencesRepository(application)

    val audioEngine: BabyAudioEngine = BabyAudioEngine(application)
    val speechManager: BabySpeechManager = BabySpeechManager(application, audioEngine)
    val simulation: GameSimulation = GameSimulation(
        notePlayer = AudioEngineNotePlayer(audioEngine),
        speechManager = SpeechManagerWordSpeaker(speechManager),
        clock = SystemGameClock()
    )

    private val _isDataStoreLoaded = MutableStateFlow(false)
    val isDataStoreLoaded: StateFlow<Boolean> = _isDataStoreLoaded.asStateFlow()

    val prefsState: StateFlow<UserPreferencesState> = repository.userPreferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferencesState()
        )

    init {
        simulation.isTutorialEnabled = true
        simulation.onTutorialFinished = { world ->
            viewModelScope.launch { repository.markTutorialSeen(world) }
        }

        viewModelScope.launch {
            var lastAppliedWorld: WorldType? = null
            repository.userPreferencesFlow.collect { prefs ->
                // Only push the world when the saved choice changed, so unrelated settings
                // (or auto-rotate / tutorial progress saves) never snap the world back.
                if (prefs.worldType != lastAppliedWorld) {
                    simulation.worldType = prefs.worldType
                    lastAppliedWorld = prefs.worldType
                }
                simulation.ageMode = prefs.ageMode
                simulation.defaultTimbre = prefs.defaultTimbre
                simulation.sessionTimerMinutes = prefs.sessionTimerMinutes
                simulation.isAutoRotateEnabled = prefs.isAutoRotateEnabled
                simulation.isHalalModeEnabled = prefs.isHalalModeEnabled
                simulation.displayMode = prefs.displayMode
                simulation.configureTutorial(prefs.seenTutorialWorlds)

                audioEngine.masterVolume = prefs.masterVolume
                audioEngine.isMuted = prefs.isMuted
                audioEngine.musicVolume = prefs.musicVolume
                audioEngine.isIslamicMusicEnabled = prefs.isIslamicMusicEnabled
                speechManager.isMuted = prefs.isMuted
                speechManager.voiceGender = prefs.voiceGender

                _isDataStoreLoaded.value = true
            }
        }
    }

    fun selectWorld(world: WorldType) {
        viewModelScope.launch {
            repository.setWorldType(world)
        }
    }

    fun replayTutorials() {
        simulation.restartTutorials()
        viewModelScope.launch {
            repository.resetTutorials()
        }
    }

    fun toggleIslamicMusic(enabled: Boolean) {
        viewModelScope.launch {
            repository.setIslamicMusicEnabled(enabled)
        }
    }

    fun setMusicVolume(volume: Float) {
        viewModelScope.launch {
            repository.setMusicVolume(volume)
        }
    }

    fun selectAgeMode(mode: AgeMode) {
        viewModelScope.launch {
            repository.setAgeMode(mode)
        }
    }

    fun setMasterVolume(volume: Float) {
        viewModelScope.launch {
            repository.setMasterVolume(volume)
        }
    }

    fun toggleMute(muted: Boolean) {
        viewModelScope.launch {
            repository.setIsMuted(muted)
        }
    }

    fun setSessionTimerMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.setSessionTimerMinutes(minutes)
        }
    }

    fun toggleAutoRotate(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoRotateEnabled(enabled)
        }
    }

    fun selectDefaultTimbre(timbre: SynthTimbre) {
        viewModelScope.launch {
            repository.setDefaultTimbre(timbre)
        }
    }

    fun toggleHalalMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setHalalModeEnabled(enabled)
        }
    }

    fun selectDisplayMode(mode: DisplayMode) {
        viewModelScope.launch {
            repository.setDisplayMode(mode)
        }
    }

    fun selectVoiceGender(gender: VoiceGender) {
        speechManager.voiceGender = gender
        // Speak a sample in the current world's language so the parent hears the choice
        val world = simulation.worldType
        val letter = if (world.needsNativeVoice) Alphabets.forWorld(world)?.firstOrNull() else null
        if (letter != null) {
            speechManager.speakLetter(letter.glyph, letter.spoken, world.speechLanguageTags)
        } else {
            speechManager.speak("Hello!", world.speechLanguageTags)
        }
        viewModelScope.launch {
            repository.setVoiceGender(gender)
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stop()
        speechManager.shutdown()
    }
}
