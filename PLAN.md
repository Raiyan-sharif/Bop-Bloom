# Task Execution Plan - Bop & Bloom

- [x] **Task 1: Dependencies & Catalog Configuration**
  - Add `androidx.datastore:datastore-preferences` to catalog & build file.
  - Add testing dependencies (`kotlinx-coroutines-test`, Compose UI testing libraries).
  - Verify SDK versions (`compileSdk 37`, `targetSdk 36`, `minSdk 26`).

- [x] **Task 2: Lock-Free Real-Time Audio Engine (`audio/`)**
  - Implement `SPSCEventRingBuffer.kt` for lock-free UI-to-audio-thread command passing.
  - Refactor `BabyAudioEngine.kt` to eliminate locks (`synchronized`) inside the render thread.
  - Preallocate 16 voices with ≥2 ms attack ramps and release envelopes.
  - Implement voice stealing with fast fade-outs.
  - Implement `tanh` soft limiter capped strictly at 0.78 peak ceiling.
  - Implement Audio Focus manager (`AUDIOFOCUS_GAIN`, ducking/pause on focus loss) and `BecomingNoisyReceiver` (headphone unplugging).
  - Integrate speech audio ducking.

- [x] **Task 3: Child-Paced Speech Engine (`speech/`)**
  - Refactor `BabySpeechManager.kt` for async TTS init with visual pill fallback.
  - Implement pitch (1.15f), speech rate (0.88f), audio ducking integration, and clean shutdown.

- [x] **Task 4: Pure Kotlin Simulation & Object Pools (`engine/` & `model/`)**
  - Refactor `GameSimulation.kt` for pure Kotlin unit-testability.
  - Implement preallocated object pools for `TouchRipple` and `SplashParticle` to eliminate frame GC allocations.
  - Implement pointer rate-limiting (max 15 Hz per `PointerId`) to handle resting palms.
  - Implement Session Wind-Down Timer (5m, 10m, 15m) with gradual slowdown, screen dimming, and "All Done" transition.
  - Implement optional auto-rotate world timer.

- [x] **Task 5: DataStore & ViewModel (`settings/`)**
  - Implement `UserPreferencesRepository.kt` with DataStore Preferences.
  - Implement `GameViewModel.kt` exposing state via `StateFlow` surviving configuration changes & process death.

- [x] **Task 6: Multi-Touch, Responsive Renderers & Parent Controls (`ui/`)**
  - Update `GameCanvasScreen.kt`: 10+ multi-touch pointer tracking, single frame clock (`withFrameNanos`), isolated 3.0s Parent Gate lock pill, `BackHandler` intercepting back gestures during play, and scoped `FLAG_KEEP_SCREEN_ON`.
  - Update `WorldRenderers.kt`: High contrast (≥96 dp touch targets) and pastel modes, photosensitivity compliance (no strobe > 3 Hz), responsive landscape & portrait rendering.
  - Implement `WindDownScreen.kt` for session completion.
  - Update `ParentSettingsSheet.kt`: World, age mode, instrument, volume, timer, auto-rotate, screen pin/unpin (`startLockTask()` / `stopLockTask()`).

- [x] **Task 7: Comprehensive Unit & UI Tests**
  - Unit tests: pentatonic frequencies, position-to-note mapping, limiter output bounds (≤0.78, no NaN/Inf), lock-free ring buffer, voice stealing, beat clock, parent gate timing, world simulation.
  - Compose UI tests: 3.0s parent gate hold, back handler consumption, age mode theme toggle.

- [x] **Task 8: Baseline Profile & Release Build Verification**
  - Add `app/src/main/baseline-prof.txt` rules.
  - Run `./gradlew clean assembleDebug assembleRelease lintDebug testDebugUnitTest` and verify zero errors.

- [x] **Task 9: Documentation & Verification Finalization**
  - Finalize `README.md`, `AUDIT.md`, `PLAN.md`, and `DECISIONS.md`.
