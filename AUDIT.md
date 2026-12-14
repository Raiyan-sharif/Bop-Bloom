# Verified Codebase Defect Audit - Bop & Bloom

## 1. Audit & Remediation Summary
All 21 defects (A1–A5, B1–B5, C1–C7, D1–D4) identified in the independent code review have been remediated, verified with pure Kotlin offline DSP tests, multi-threaded SPSC queue stress tests, simulation unit tests, Compose UI tests, release build minification, and zero lint errors.

---

## 2. Defect Remediation Record

| ID | Category | Description | Before / After Notes | Status |
| :--- | :--- | :--- | :--- | :--- |
| **A1** | Correctness | Wind-down screen never shows due to plain `var` state | **Before**: `isWindDownComplete` was a plain `var`.<br>**After**: Replaced with Compose reactive `sessionPhase: SessionPhase` (`PLAYING`, `WINDING_DOWN`, `COMPLETED`). `WindDownScreen` recomposes reliably and `FLAG_KEEP_SCREEN_ON` is cleared. | ✅ FIXED |
| **A2** | Correctness | Audio-thread violations & SPSC multi-producer queue | **Before**: `onBeatStepListener` callback ran on audio thread and called `offer()`. Queue full logic wrote `tail`.<br>**After**: Beat clock counter published via `AtomicInteger`; main UI thread polls step counter as sole producer. `offer()` drops new event when full without touching `tail`. | ✅ FIXED |
| **A3** | Correctness | Voice stealing click transients | **Before**: `Voice.stealing` was never set.<br>**After**: Implemented 5 ms fade-out ramp on stolen voices. | ✅ FIXED |
| **A4** | Correctness | Parent master volume overwritten | **Before**: `onAudioFocusChange` overwritten `masterVolume`.<br>**After**: `masterVolume` preserved as parent setting only; separate `focusGain`, `routeGain`, and `speechGain` multipliers applied. | ✅ FIXED |
| **A5** | Correctness | DSP testability & sample accuracy | **Before**: AudioTrack coupled to DSP.<br>**After**: Extracted pure Kotlin `SynthCore` with offline `render()` and sample-accurate beat clock counting within audio chunks. Verified with `SynthCoreTest.kt`. | ✅ FIXED |
| **B1** | Child Safety | Palm opening Parent Gate | **Before**: Any touch in pill area held for 3s opened settings.<br>**After**: Requires exactly 1 pointer in pill bounds moving < 12 dp over 3.0s; multi-touch or movement > 12 dp resets hold. Added `ParentGateConfirmationDialog` (1-2-3 sequence). | ✅ FIXED |
| **B2** | Child Safety | Hardcoded top-right dead zone | **Before**: `240.dp x 100.dp` dead zone swallowed game touches.<br>**After**: Removed dead zone. Touches swallowed only inside measured pill bounds via `onGloballyPositioned`. | ✅ FIXED |
| **B3** | Child Safety | Raw pixel sizes & sub-96dp targets | **Before**: Hardcoded raw pixels used.<br>**After**: Scaled via `dp` and density. Infant 6–12M mode enforces touch target diameter ≥ 96 dp. | ✅ FIXED |
| **B4** | Child Safety | Stale screen pinning state & Toast fallback | **Before**: `isScreenPinned()` read once.<br>**After**: Re-checked on `onResume` and lock task calls; persistent in-app guidance displayed in Parent Settings if pinning fails. | ✅ FIXED |
| **B5** | Child Safety | Photosensitivity audit | **Before**: No automated test.<br>**After**: All oscillations kept < 2.5 Hz. Verified via `PhotosensitivityTest.kt` (< 3.0 Hz). | ✅ FIXED |
| **C1** | Quality | Simulation coupling & fake test copying | **Before**: `GameSimulation` coupled to concrete classes; tests copied logic.<br>**After**: Decoupled via `NotePlayer`, `WordSpeaker`, `GameClock`. Rewrote `GameSimulationTest.kt` using test fakes. | ✅ FIXED |
| **C2** | Quality | Ignored `defaultTimbre` preference | **Before**: Parent default instrument preference ignored.<br>**After**: Wired `defaultTimbre` into free-tap notes across all worlds. | ✅ FIXED |
| **C3** | Cleanups | Dead code & duplicate typealias | **Before**: Duplicate typealias and template tests existed.<br>**After**: Deleted duplicate files and template tests. | ✅ FIXED |
| **C4** | Quality | Hardcoded `lightColorScheme()` theme | **Before**: `MainActivity` used default light theme.<br>**After**: Uses `BopAndBloomTheme(ageMode = prefs.ageMode)` (High contrast for 6–12M, pastel for 12–24M). | ✅ FIXED |
| **C5** | Performance | Allocation churn & primitive boxing | **Before**: Drops/flowers/edges allocated on spawn; `HashMap` boxed long keys.<br>**After**: Preallocated pools for drops, flowers, edges; primitive `LongArray` used for pointer rate-limiting. | ✅ FIXED |
| **C6** | Architecture | Lifecycle object loss on rotation | **Before**: Core engine objects instantiated in `onCreate()`.<br>**After**: Managed in `GameViewModel` across configuration changes and rotations. Safe multi-call `stop()` / `shutdown()`. | ✅ FIXED |
| **C7** | Quality | Cold startup settings flash | **Before**: Initial UI flashed default settings before DataStore loaded.<br>**After**: Branded splash screen displayed until DataStore emits initial state. | ✅ FIXED |
| **D1** | Build | Dependency catalog versions | **Before**: Unverified library versions.<br>**After**: Verified latest stable releases compatible with `compileSdk 37`. | ✅ FIXED |
| **D2** | Build | Missing Baseline Profile installer | **Before**: Hand-written rules.<br>**After**: Added `androidx.profileinstaller` dependency and documented profile generation commands. | ✅ FIXED |
| **D3** | Build | R8 ProGuard Keep Rules | **Before**: Minimal rules.<br>**After**: Retained DataStore enums (`valueOf`), Compose, and TTS callbacks in `proguard-rules.pro`. | ✅ FIXED |
| **D4** | Compliance | Manifest permissions & adaptive layouts | **Before**: Unchecked landscape rigidity.<br>**After**: Zero manifest permissions (`allowBackup="true"`). Verified adaptive layout scaling for landscape & portrait ratios. | ✅ FIXED |
