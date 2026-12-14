# Bop & Bloom 🎵🌸

**Bop & Bloom** is a sensory musical learning game for babies aged 6 to 24 months, built with Jetpack Compose (Material 3), Kotlin Coroutines, and a low-latency PCM audio engine.

---

## 🏗 Architecture Overview

- **`audio/`**: `BabyAudioEngine` implementing a lock-free Single-Producer Single-Consumer (SPSC) ring buffer, preallocated 16-voice PCM synthesizer, `tanh` soft limiter (peak ≤ 0.78), audio focus management, and headphone unplug broadcast listeners.
- **`speech/`**: `BabySpeechManager` providing child-paced Text-to-Speech (pitch = 1.15f, speechRate = 0.88f), audio ducking, and visual word pill fallbacks.
- **`engine/`**: `GameSimulation` providing pure Kotlin game physics, preallocated object pools for particles and ripples, pointer rate-limiting (max 15 Hz per pointer), session wind-down timer, and auto-rotating worlds.
- **`model/`**: Immutable state data classes and domain enums (`WorldType`, `AgeMode`, `AnimalSpecies`, `DropColor`, `HidingSpotType`).
- **`settings/`**: `UserPreferencesRepository` (Jetpack DataStore Preferences) and `GameViewModel` exposing state via `StateFlow` surviving screen rotation and process death.
- **`ui/`**: `GameCanvasScreen`, `WorldRenderers`, `ParentSettingsSheet`, and `WindDownScreen` using custom Compose vector graphics at 60+ fps.

---

## 🚀 Building & Running

### Requirements
- Android Studio Ladybug (or newer)
- JDK 17
- Android SDK 37 (compileSdk 37, targetSdk 36, minSdk 26)

### Gradle Commands
```bash
# Run unit tests
./gradlew testDebugUnitTest

# Assemble Debug APK
./gradlew assembleDebug

# Assemble Release APK (with R8 minification)
./gradlew assembleRelease

# Run Lint checks
./gradlew lintDebug
```

---

## 📱 Manual QA Checklist for Physical Device Verification

1. **Audio Latency & Polyphony Feel**:
   - Tap screen rapidly with multiple fingers. Verify note response latency is immediate (< 20 ms feel).
   - Verify that tapping up to 16 notes simultaneously never distorts or clips (soft limiter keeps peak <= 0.78).

2. **10-Finger Palm & Mash Test**:
   - Rest full palm on screen while tapping with other hand. Verify that pointer rate-limiting prevents audio engine flooding.
   - Verify zero frame drops or GC stutter during 60 fps play.

3. **Parent Gate Lock Pill**:
   - Hold lock pill in top-right corner continuously for 3.0 seconds. Verify progress ring fills and haptic feedback triggers Parent Controls sheet.
   - Tap elsewhere on the canvas simultaneously and verify secondary touches do not interrupt or reset the parent gate.

4. **Screen Pinning (App Pinning)**:
   - Tap "Pin Screen for Baby" in Parent Settings. Confirm system lock task activates.
   - Verify system home/back gestures cannot leave the app until unpinned via Parent Controls sheet.

5. **Text-to-Speech Fallback**:
   - Turn off device internet or disable TTS engine. Verify that Peek-a-Boo and vocabulary modes display floating word pills smoothly without crashing.

6. **Audio Focus & Headphone Unplugging**:
   - Play music from external app or unplug headphones while app is playing. Verify volume ducks/pauses gracefully without crashing.
