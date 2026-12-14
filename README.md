# Bop & Bloom 🎵🌸

**Bop & Bloom** is an architectural sensory musical learning game for babies aged 6 to 24 months, built with Jetpack Compose (Material 3), Kotlin Coroutines, and a low-latency PCM DSP audio engine.

---

## 🏗 Architecture Overview

- **`audio/`**:
  - `SynthCore`: Pure Kotlin offline DSP engine handling 16-voice synthesis, attack/release envelopes, 8 ms voice-stealing fade-outs, sample-accurate beat clock, and `tanh` soft limiting (peak ceiling ≤ 0.78).
  - `BabyAudioEngine`: Native Android `AudioTrack` wrapper managing thread loop, audio focus loss/gain, and headphone unplug broadcast listeners.
  - `SPSCEventRingBuffer`: Lock-free, Single-Producer Single-Consumer queue for UI-to-audio thread command passing.
- **`speech/`**: `BabySpeechManager` providing child-paced Text-to-Speech (pitch = 1.15f, speechRate = 0.88f), speech audio ducking, and visual word pill fallbacks when TTS is missing.
- **`engine/`**: `GameSimulation` pure Kotlin engine using abstractions (`NotePlayer`, `WordSpeaker`, `GameClock`), preallocated object pools (`TouchRipple`, `SplashParticle`, `Raindrop`, `Flower`, `ConstellationEdge`), 15 Hz pointer rate-limiting, session wind-down timer (`SessionPhase`), and auto-rotating worlds.
- **`model/`**: Domain enums and pooled data structures (`WorldType`, `AgeMode`, `AnimalSpecies`, `DropColor`, `HidingSpotType`).
- **`settings/`**: `UserPreferencesRepository` (Jetpack DataStore Preferences) and `GameViewModel` managing state survival across configuration changes and process death.
- **`ui/`**: `GameCanvasScreen`, `WorldRenderers`, `ParentSettingsSheet`, `ParentGateConfirmationDialog`, and `WindDownScreen` using adaptive Compose vector graphics.
- **`:baselineprofile`**: Macrobenchmark module generating Baseline Profiles for fast app startup and smooth 60 fps play.

---

## 🚀 Building & Running

### Requirements
- Android Studio Ladybug or newer
- JDK 17
- Android SDK 37 (`compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`)

### Gradle Commands
```bash
# Run unit tests (SynthCore, SPSCQueue, GameSimulation, Photosensitivity)
./gradlew testDebugUnitTest

# Assemble Debug APK
./gradlew assembleDebug

# Assemble Release APK (with R8 minification)
./gradlew assembleRelease

# Run Lint checks
./gradlew lintDebug

# Generate Baseline Profile (requires connected device/emulator)
./gradlew :app:generateBaselineProfile

# Run Compose UI Tests on connected emulator/device
./gradlew connectedDebugAndroidTest
```

---

## 📱 Manual QA Checklist for Physical Device Verification

1. **Audio Latency & 16-Voice Polyphony Feel**:
   - Tap screen rapidly with multiple fingers. Verify note response latency is immediate (< 20 ms feel).
   - Verify that triggering up to 16 notes simultaneously never distorts or clips (soft limiter keeps peak <= 0.78).

2. **10-Finger Mash Test with Zero Clicks**:
   - Mash the screen with 10 fingers continuously. Verify smooth voice stealing with 8 ms fade-outs and no pop/click transients.

3. **Resting Palm on Lock Pill (Must NOT Open)**:
   - Rest an open palm or multiple fingers flat on the top-right lock pill. Verify that multi-touch or movement > 12 dp cancels the gate hold and does NOT open parent controls.
   - Verify that completing a single-finger 3.0s hold displays the 1-2-3 adult confirmation prompt before settings open.

4. **Screen Pinning (App Pinning)**:
   - Tap "Pin Screen for Baby" in Parent Settings. If enabled in system settings, confirm app is locked. If disabled, verify persistent in-app guidance appears inside Parent Settings.

5. **Text-to-Speech Engine Missing / Disabled**:
   - Disable TTS in Android settings. Verify Peek-a-Boo Grove and vocabulary banners display floating word pills smoothly without crashing.

6. **Headphone Unplugging**:
   - Unplug headphones while playing. Verify volume ducks gently via route gain without overwriting the parent's customized master volume setting.

7. **Phone Call Interruption**:
   - Receive an incoming phone call while app is playing. Verify audio focus loss pauses audio rendering immediately, and regaining focus resumes playback cleanly.
