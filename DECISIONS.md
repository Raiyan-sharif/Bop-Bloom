# Architectural & Implementation Decisions - Bop & Bloom

## 1. Package Structure
To maintain a modular codebase, code is organized under `raiyan.student.bopandbloom`:
- `audio/`: `BabyAudioEngine`, `SynthTimbre`, `SPSCEventRingBuffer`, audio focus & noisy broadcast receivers.
- `speech/`: `BabySpeechManager` wrapping `TextToSpeech` with ducking and visual fallbacks.
- `model/`: Immutable state data classes, domain enums (`WorldType`, `AgeMode`, `AnimalSpecies`, `DropColor`, `HidingSpotType`).
- `engine/`: `GameSimulation` (pure Kotlin, unit-testable game loop, physics, object pools).
- `settings/`: `UserPreferencesRepository` (Jetpack DataStore Preferences) and `GameViewModel`.
- `ui/`: `GameCanvasScreen`, `WorldRenderers`, `ParentSettingsSheet`, `WindDownScreen`, themes.
- `util/`: Helper utilities (e.g. rate limiters, screen pinning helpers).

## 2. Lock-Free Real-Time Audio Architecture
- To prevent audio buffer underruns and jitter on Android's low-latency audio thread, `BabyAudioEngine` uses a lock-free Single-Producer Single-Consumer (SPSC) ring buffer to send note trigger commands from the UI thread to the audio render loop thread.
- The audio render thread performs zero memory allocations, zero locks (`synchronized`), zero logging, and zero coroutines inside `renderAudioLoop()`.
- Voices use a preallocated 16-element array. Each voice includes exponential/linear attack envelopes (≥2 ms) and release envelopes to eliminate audio clicks/pops on note start, note stop, or voice stealing.

## 3. Preallocated Object Pools for 60 FPS Canvas Graphics
- Instead of allocating and garbage collecting short-lived `TouchRipple` and `SplashParticle` objects dynamically during touch events, `GameSimulation` uses preallocated object pools with active/inactive flags.
- Render state is stored in plain Kotlin arrays/lists passed directly to Compose `Canvas` drawing scopes, avoiding snapshot-state tracking overhead during vsync updates (`withFrameNanos`).

## 4. Jetpack DataStore Preferences & ViewModel
- Game preferences (age mode, selected world, master volume, mute state, auto-rotate world, session timer duration) are stored asynchronously using Jetpack DataStore (`PreferencesDataStore`).
- `GameViewModel` manages `StateFlow` state, ensuring settings survive screen rotation and process death.

## 5. Child Safety & Parent Gate Isolation
- The Parent Gate top-right lock pill requires a continuous 3.0-second single touch with visual progress feedback.
- Multi-touch events across the rest of the canvas are filtered out from the Parent Gate hit box so that active baby play cannot interrupt or prematurely trigger parent controls.
- Screen pinning calls `Activity.startLockTask()`, with `stopLockTask()` accessible exclusively through the verified Parent Gate sheet.
