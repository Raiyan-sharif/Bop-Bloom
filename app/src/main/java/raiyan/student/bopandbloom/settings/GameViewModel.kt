package raiyan.student.bopandbloom.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import raiyan.student.bopandbloom.audio.SynthTimbre
import raiyan.student.bopandbloom.model.AgeMode
import raiyan.student.bopandbloom.model.WorldType

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = UserPreferencesRepository(application)

    val prefsState: StateFlow<UserPreferencesState> = repository.userPreferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferencesState()
        )

    fun selectWorld(world: WorldType) {
        viewModelScope.launch {
            repository.setWorldType(world)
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
}
