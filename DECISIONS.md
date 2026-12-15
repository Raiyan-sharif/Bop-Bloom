# Architectural Decisions - Bop & Bloom

## 1. Pure DSP Core Architecture (`SynthCore`)
- Extract all PCM audio synthesis, 16-voice allocation, attack/release envelopes, 5 ms voice stealing fade-out, sample-accurate beat clock counting, and `tanh` peak limiting (capped at ≤ 0.78) into a pure-Kotlin class `SynthCore`.
- `SynthCore` operates on raw `FloatArray` buffers and is 100% testable offline without Android `AudioTrack` or OS dependencies.
- `BabyAudioEngine` wraps `SynthCore`, managing the native `AudioTrack` stream, thread loop, Audio Focus, and headphone unplug broadcast receiver.

## 2. Lock-Free Audio-Thread Isolation & SPSC Event Queue
- Note commands from the UI thread are posted to `SynthCore` via `SPSCEventRingBuffer`.
- The beat clock runs entirely inside `SynthCore` during buffer rendering, exposing current beat step through an `AtomicInteger`. The UI thread reads this `AtomicInteger` during vsync frame updates to trigger loop notes.
- The UI thread is the **sole producer** calling `SPSCEventRingBuffer.offer()`.
- When `SPSCEventRingBuffer` is full, `offer()` drops the incoming event and returns `false` without modifying `tail`.
- Audio focus queue clearing uses a `@Volatile var drainRequested` flag checked at the top of `render()` on the audio thread to preserve SPSC single-consumer constraints.

## 3. Audio Gain Separation & Soft Limiter Drive Gain
- Parent master volume is stored in `masterVolume` and modified *only* by parent settings controls.
- Transient audio focus shifts modify `focusGain` (1.0f active, 0.35f ducked, 0f lost).
- Headphone unplugging modifies `routeGain` (0.5f on noisy event).
- Speech ducking modifies `speechGain` (0.35f while TTS speaks).
- Total output gain is calculated as `masterVolume * focusGain * routeGain * speechGain`.
- `tanh` soft limiter drive multiplier adjusted from 1.35f to 0.70f to maintain click-free sample-to-sample derivatives (≤ 0.10f) across 16 simultaneous pentatonic voices while still reaching peak output ≤ 0.78 full scale.

## 4. Child Safety & Two-Step Parent Gate
- Parent Gate pill touch tracking requires **exactly one** pointer inside the pill's actual bounds that moves less than 12 dp over a continuous 3.0-second period.
- Any secondary touch anywhere on screen or movement > 12 dp immediately resets the 3.0-second hold timer.
- Upon 3.0s completion, an adult-only visual confirmation dialog ("Tap targets 1, 2, 3 in sequence") appears before Parent Settings opens.
- Hardcoded top-right dead zone is eliminated; touches outside the pill's actual bounds register as standard game taps.

## 5. Pure Interfaces for GameSimulation & Fake-Based Tests
- `GameSimulation` depends on abstractions: `NotePlayer`, `WordSpeaker`, and `GameClock`.
- `GameSimulationTest` uses test fakes (`FakeNotePlayer`, `FakeWordSpeaker`, `FakeGameClock`) to test real simulation logic end-to-end without mocking frameworks or copied logic.

## 6. Reactive StateFlow & ViewModel Lifecycle
- `GameSimulation` session phase (`SessionPhase.PLAYING`, `WINDING_DOWN`, `COMPLETED`) and screen dimming are exposed via Compose `StateFlow` / Compose `State` so UI recompositions trigger reliably.
- `GameViewModel` holds long-lived simulation and audio references across activity configuration changes and screen rotations.

## 7. Density-Independent & Photosensitive Responsive Visuals
- All touch targets, particle sizes, raindrop radii, and star nodes are scaled using `dp` units and density factors.
- In Infant 6–12M mode, hit target bounds are guaranteed to be at least 96 dp wide/high.
- All visual animations (wobbles, wiggles, twinkling) operate below 2.5 Hz to satisfy photosensitivity guidelines (< 3.0 Hz).
