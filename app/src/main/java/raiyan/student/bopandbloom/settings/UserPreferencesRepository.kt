package raiyan.student.bopandbloom.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import raiyan.student.bopandbloom.audio.SynthTimbre
import raiyan.student.bopandbloom.model.AgeMode
import raiyan.student.bopandbloom.model.DisplayMode
import raiyan.student.bopandbloom.model.VoiceGender
import raiyan.student.bopandbloom.model.WorldType

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bop_bloom_settings")

data class UserPreferencesState(
    val worldType: WorldType = WorldType.ANIMAL_CHOIR,
    val ageMode: AgeMode = AgeMode.TODDLER_12_24M,
    val masterVolume: Float = 0.8f,
    val isMuted: Boolean = false,
    val sessionTimerMinutes: Int = 0,
    val isAutoRotateEnabled: Boolean = false,
    val defaultTimbre: SynthTimbre = SynthTimbre.MARIMBA,
    val isHalalModeEnabled: Boolean = false,
    val isIslamicMusicEnabled: Boolean = false,
    val musicVolume: Float = 0.6f,
    val voiceGender: VoiceGender = VoiceGender.FEMALE,
    val displayMode: DisplayMode = DisplayMode.FLOATING,
    val voiceTimeLimitSeconds: Int = 0,
    val seenTutorialWorlds: Set<WorldType> = emptySet()
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val WORLD_TYPE = stringPreferencesKey("world_type")
        val AGE_MODE = stringPreferencesKey("age_mode")
        val MASTER_VOLUME = floatPreferencesKey("master_volume")
        val IS_MUTED = booleanPreferencesKey("is_muted")
        val SESSION_TIMER_MINUTES = intPreferencesKey("session_timer_minutes")
        val IS_AUTO_ROTATE_ENABLED = booleanPreferencesKey("is_auto_rotate_enabled")
        val DEFAULT_TIMBRE = stringPreferencesKey("default_timbre")
        val IS_HALAL_MODE_ENABLED = booleanPreferencesKey("is_halal_mode_enabled")
        val IS_ISLAMIC_MUSIC_ENABLED = booleanPreferencesKey("is_islamic_music_enabled")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val VOICE_GENDER = stringPreferencesKey("voice_gender")
        val DISPLAY_MODE = stringPreferencesKey("display_mode")
        val VOICE_TIME_LIMIT_SECONDS = intPreferencesKey("voice_time_limit_seconds")
        val SEEN_TUTORIAL_WORLDS = stringSetPreferencesKey("seen_tutorial_worlds")
    }

    val userPreferencesFlow: Flow<UserPreferencesState> = context.dataStore.data
        .map { prefs ->
            val worldName = prefs[Keys.WORLD_TYPE] ?: WorldType.ANIMAL_CHOIR.name
            val ageName = prefs[Keys.AGE_MODE] ?: AgeMode.TODDLER_12_24M.name
            val timbreName = prefs[Keys.DEFAULT_TIMBRE] ?: SynthTimbre.MARIMBA.name

            UserPreferencesState(
                worldType = runCatching { WorldType.valueOf(worldName) }.getOrDefault(WorldType.ANIMAL_CHOIR),
                ageMode = runCatching { AgeMode.valueOf(ageName) }.getOrDefault(AgeMode.TODDLER_12_24M),
                masterVolume = (prefs[Keys.MASTER_VOLUME] ?: 0.8f).coerceIn(0.1f, 1f),
                isMuted = prefs[Keys.IS_MUTED] ?: false,
                sessionTimerMinutes = prefs[Keys.SESSION_TIMER_MINUTES] ?: 0,
                isAutoRotateEnabled = prefs[Keys.IS_AUTO_ROTATE_ENABLED] ?: false,
                defaultTimbre = runCatching { SynthTimbre.valueOf(timbreName) }.getOrDefault(SynthTimbre.MARIMBA),
                isHalalModeEnabled = prefs[Keys.IS_HALAL_MODE_ENABLED] ?: false,
                isIslamicMusicEnabled = prefs[Keys.IS_ISLAMIC_MUSIC_ENABLED] ?: false,
                musicVolume = (prefs[Keys.MUSIC_VOLUME] ?: 0.6f).coerceIn(0.1f, 1f),
                voiceGender = runCatching { VoiceGender.valueOf(prefs[Keys.VOICE_GENDER] ?: "") }
                    .getOrDefault(VoiceGender.FEMALE),
                displayMode = runCatching { DisplayMode.valueOf(prefs[Keys.DISPLAY_MODE] ?: "") }
                    .getOrDefault(DisplayMode.FLOATING),
                voiceTimeLimitSeconds = (prefs[Keys.VOICE_TIME_LIMIT_SECONDS] ?: 0).coerceIn(0, 3600),
                seenTutorialWorlds = (prefs[Keys.SEEN_TUTORIAL_WORLDS] ?: emptySet())
                    .mapNotNull { name -> runCatching { WorldType.valueOf(name) }.getOrNull() }
                    .toSet()
            )
        }

    suspend fun setWorldType(world: WorldType) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WORLD_TYPE] = world.name
        }
    }

    suspend fun setAgeMode(mode: AgeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AGE_MODE] = mode.name
        }
    }

    suspend fun setMasterVolume(volume: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MASTER_VOLUME] = volume.coerceIn(0.1f, 1f)
        }
    }

    suspend fun setIsMuted(muted: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_MUTED] = muted
        }
    }

    suspend fun setSessionTimerMinutes(minutes: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SESSION_TIMER_MINUTES] = minutes
        }
    }

    suspend fun setAutoRotateEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_AUTO_ROTATE_ENABLED] = enabled
        }
    }

    suspend fun setDefaultTimbre(timbre: SynthTimbre) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_TIMBRE] = timbre.name
        }
    }

    suspend fun setHalalModeEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_HALAL_MODE_ENABLED] = enabled
        }
    }

    suspend fun setIslamicMusicEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_ISLAMIC_MUSIC_ENABLED] = enabled
        }
    }

    suspend fun setMusicVolume(volume: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MUSIC_VOLUME] = volume.coerceIn(0.1f, 1f)
        }
    }

    suspend fun setVoiceGender(gender: VoiceGender) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VOICE_GENDER] = gender.name
        }
    }

    suspend fun setDisplayMode(mode: DisplayMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DISPLAY_MODE] = mode.name
        }
    }

    suspend fun setVoiceTimeLimitSeconds(seconds: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VOICE_TIME_LIMIT_SECONDS] = seconds.coerceIn(0, 3600)
        }
    }

    suspend fun markTutorialSeen(world: WorldType) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SEEN_TUTORIAL_WORLDS] = (prefs[Keys.SEEN_TUTORIAL_WORLDS] ?: emptySet()) + world.name
        }
    }

    suspend fun resetTutorials() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.SEEN_TUTORIAL_WORLDS)
        }
    }
}
