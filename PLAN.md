# Master Plan - Bop & Bloom Implementation & Verification

- [x] **Task 1: Pure DSP Core (`SynthCore.kt`) & Offline Audio Tests (Defects A2, A3, A4, A5)**
  - Implement pure Kotlin `SynthCore` with offline `render(mixBuffer, frames)` method.
  - Implement sample-accurate beat clock counting inside `SynthCore` publishing to `AtomicInteger`.
  - Implement 16-voice allocation with 8 ms attack ramp, release envelopes, and 8 ms smooth cosine voice-stealing fade out with pending note queue.
  - Implement `tanh` peak limiter capped strictly at ≤ 0.78 full scale with NaN/Inf safety.
  - Implement SPSC queue fix: drop new event on full without writing `tail`.
  - Separate `masterVolume` from `focusGain`, `routeGain`, and `speechGain`.
  - Add unit tests in `SynthCoreTest.kt` verifying 16 maxed voices for 5s, peak ≤ 0.78, no NaN/Inf, no click transients, and beat clock step alignment ±1 sample.
  - Add `SPSCQueueTest.kt` concurrent stress test (1M events across 2 threads).

- [x] **Task 2: Refactor `BabyAudioEngine.kt` (Defects A2, A4, C6, Item 9)**
  - Wrap `SynthCore` inside `BabyAudioEngine`.
  - Connect `AtomicInteger` beat step counter for UI thread polling.
  - Handle audio focus gain/loss (pause on loss, resume on gain) and output route changes using `AudioDeviceCallback` / `routeGain`.
  - Check `requestAudioFocus()` return code before starting playback.
  - Ensure `start()`, `stop()`, and `shutdown()` are safe for multi-call lifecycle safety.

- [x] **Task 3: Simulation Interfaces, Fakes & GameSimulation Refactoring (Defects A1, C1, C2, C5, Item 10)**
  - Define interfaces: `NotePlayer`, `WordSpeaker`, `GameClock`.
  - Refactor `GameSimulation` to accept interfaces.
  - Wire `defaultTimbre` preference into free-tap notes across all worlds.
  - Expose `SessionPhase` (`PLAYING`, `WINDING_DOWN`, `COMPLETED`) via Compose state so `WindDownScreen` recomposes reliably.
  - Eliminate primitive boxing and allocation churn (use primitive arrays/pools).
  - Process every beat step from `lastProcessedBeatStep + 1` to `currentStep` with 16-step wrap-around handling on main UI thread.
  - Rewrite `GameSimulationTest.kt` using test fakes (`FakeNotePlayer`, `FakeWordSpeaker`, `FakeGameClock`) to test real simulation logic.

- [x] **Task 4: Child-Safe Parent Gate & Touch Targets (Defects B1, B2, B3, B5, Item 7)**
  - Implement single-pointer Parent Gate hold tracker: requires 1 pointer in pill bounds moving < 12 dp over 3.0s; multi-touch or movement > 12 dp resets hold.
  - Add adult confirmation step (`ParentGateConfirmationDialog`) with shuffled 1-2-3 target buttons before opening Parent Settings.
  - Remove hardcoded top-right dead zone in `GameCanvasScreen`.
  - Scale sizes via `density` and enforce touch target diameters ≥ 96 dp in Infant 6–12M mode.
  - Add photosensitivity unit test asserting animation & oscillation rates < 3.0 Hz.

- [x] **Task 5: Speech Engine & Cleanups (Defects C3, C4, C7, B4, Item 3)**
  - Delete `audio/BabySpeechManager.kt` typealias file and legacy test stubs.
  - Call `speechManager.shutdown()` exclusively in `GameViewModel.onCleared()`.
  - Update `MainActivity.kt` to use `BopAndBloomTheme(ageMode = ...)` instead of `lightColorScheme()`.
  - Add neutral branded splash screen during DataStore initial preference load to prevent settings flash.
  - Re-check `isScreenPinned()` on `onResume` and after lock task calls; display in-app parent guidance when pinning fails.

- [x] **Task 6: ViewModel Architecture & Application Scope (Defects C6, A1)**
  - Store `GameSimulation`, `BabyAudioEngine`, and `BabySpeechManager` in `GameViewModel` / application scope so state survives configuration changes and screen rotation.
  - Expose `SessionPhase` and `KeepScreenOn` via `StateFlow` so `FLAG_KEEP_SCREEN_ON` clears when paused or in settings/wind-down.

- [x] **Task 7: Build, Catalog, Baseline Profile & Keep Rules (Defects D1, D2, D3, D4, Item 8)**
  - Verify dependency versions in `libs.versions.toml` with compileSdk 37.
  - Create `:baselineprofile` Gradle module with `BaselineProfileGenerator` class covering startup + 10s play journey.
  - Add `androidx.profileinstaller` dependency to `app/build.gradle.kts`.
  - Add R8 keep rules for enums (`valueOf` / `values`) in `proguard-rules.pro`. Remove blanket rules.
  - Verify manifest permissions (zero permissions, `allowBackup="true"`). Ensure landscape & portrait adaptive layouts work.

- [x] **Task 8: Compose UI Tests & Full Build Verification (Defects B1, A1, Item 6)**
  - Add Compose UI tests in `GameUiTest.kt` for: 3.0s single hold opening confirmation, 2.9s release resetting, 2-pointer hold failing, dragging finger failing, 1-2-3 dialog sequence, back button consumption during play, age mode theme toggle, and wind-down screen appearance.
  - Run `./gradlew clean assembleDebug assembleRelease lintDebug testDebugUnitTest`.

- [x] **Task 9: Final Documentation & Verification Report**
  - Update `README.md`, `AUDIT.md`, `PLAN.md`, and `DECISIONS.md`.
