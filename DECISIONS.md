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

## 8. Native-Language Letter Speech
- Alphabet bubbles draw a glyph but speak a separate native `spoken` text (`Alphabets`): Arabic letters by name (ألف، باء…), Bengali letters as syllables, English letters by name.
- `BabySpeechManager` resolves the first installed locale from the world's tag list (`bn-BD`/`bn-IN`/`bn`, `ar-SA`/`ar`/`ar-EG`), then prefers an installed, offline, exact-locale, highest-quality `Voice`.
- Bengali/Arabic text is **never** sent to the English voice: if no native voice exists `speak` returns false and the word pill is the fallback. Parent Controls offers `ACTION_INSTALL_TTS_DATA`.
- The manifest declares `<queries>` for `TTS_SERVICE` / `INSTALL_TTS_DATA` (required for engine and voice visibility on Android 11+).
- `WordSpeaker.speak(word, languageTags)` has a default body delegating to `speak(word)` so existing fakes keep compiling.
- Female / Male voice (Parent Controls): Android's `Voice` has no gender field, so `VoiceGenderMatcher` infers it from the voice name. A voice counts as male only when its name is labelled (`#male_1`) or it is one of three Google en-US voices measured as male speakers (`iol`, `iom`, `tpd`: median pitch 131–138 Hz, against 201–240 Hz for the female en-US voices). Otherwise Male keeps the native voice and lowers the pitch to 0.85; Google's only Bangladeshi voice (`bn-bd-x-ban`, 147 Hz) lands near 125 Hz. Female keeps pitch 1.22 and never selects a male-labelled voice. Google voice names are undocumented, so an unknown name falls back to the pitch change.

## 9. Islamic Music Layer (voice + duff only)
- `IslamicAmbientLayer` is generated in code: no copyrighted nasheeds, no lyrics, and no Quran recitation used as background audio.
- Instrumentation is a sung vocal "hum" drone (C/G) plus a soft duff frame drum, so it is compatible with Halal Audio Mode. A slow wordless phrase stays inside the game's C-pentatonic scale so it never clashes with tapped notes.
- Calm by design: 60 BPM (1 hit per half second at most), low dynamics, slow breathing swells, no sudden events. This follows common guidance for focus-friendly background audio; it does not claim a measured learning effect.
- Mixed after the voice pool with its own smoothed gain (`master * focus * route * musicVolume * speechGain²`, ~350 ms glide), so toggling, muting, and speech ducking never click and spoken letters/numbers stay clear. Off by default; costs nothing when off.
- `NotePlayer.setBackgroundMusicSuspended` fades the music out when the wind-down screen appears.

## 10. First-Run Baby Tutorial
- Shown once per world (persisted as a string set in DataStore). Each world has a real target (animal, raindrop, hiding spot, star, shape, bubble); a halo breathes at 0.8 Hz and the hand taps at 0.71 Hz (< 3 Hz).
- Completes when the target is tapped or after 3 taps anywhere; the tutorial never blocks normal play. Unfinished tutorials time out after 40 s and are not saved, so they return next time.
- Auto-rotate pauses while a tutorial teaches. The ViewModel only applies the saved world when it changes so progress saves never snap the world back.
- Disabled by default in `GameSimulation` (enabled by `GameViewModel`) so unit tests stay deterministic.

## 11. Show All Charts and Accurate Colors
- `DisplayMode` (Parent Controls) switches the three alphabets and Color Rain between Floating (bubbles, raindrops) and Show All (a chart). Other worlds ignore it. `GameSimulation.isStaticDisplay` is the single switch read by update, touch handling, the tutorial and the renderer.
- The chart fits every item on one screen: `layoutStaticGrid` picks the column count that gives the largest tiles, centers a short last row, and lays Arabic out right to left. The top band stays free for the word banner and the parent lock.
- Showing everything costs target size. On a 914 x 411 dp phone tiles are about 97 dp (English), 87 dp (Arabic, colors) and 67 dp (Bengali, 50 letters), which is below the 96 dp infant guarantee of section 7 for all but English. To compensate, any touch beside or below the chart snaps to the nearest tile, and Floating keeps the large targets.
- A tile speaks on tap and once each time a sliding finger enters it. Chart tiles always speak, including colors in Infant mode.
- `DropColor` is 30 named colors at the CSS named-color sRGB values (the one exception: Brown is `saddlebrown`, since CSS `brown` is a red-brown). The same value is used in both age modes; drops, petals and swatches get a neutral outline so white, black and pale colors stay visible. Chart swatches are drawn flat on a neutral background, with no sheen, so the color is not altered.
- Renderer text paints, brushes and palettes are file-level and reused, so the chart allocates nothing per tile per frame.

## 12. Recorded Letter Clips and Unified Unicode Handling
- Letter pronunciation is a fixed set (50 Bengali, 28 Arabic, 26 English), so recordings are the accurate answer: identical on every phone, offline, and independent of the installed TTS voice. Speech-recognition models (for example Vosk) transcribe speech and cannot produce it, and a bundled neural TTS engine would add far more size without guaranteeing better single-letter pronunciation.
- `WordSpeaker.speakLetter(glyph, spoken, languageTags)` carries the glyph so `BabySpeechManager` can play a clip, falling back to TTS for letters without one. Clips can therefore be added gradually, and with no clips the app behaves exactly as before.
- Clips live in `assets/letters/<language>/[female|male]/<key>.<mp3|ogg|m4a|wav>`. Assets are used instead of `res/raw` because the file names are built at runtime from code points (invisible to the resource shrinker) and assets allow language and voice sub-folders.
- `<key>` is the letter's normalized Unicode code points in hex (`ক` is `u0995`, `ب` is `u0628`, `ড়` is `u09a1_u09bc`), so one naming rule covers every script. `LETTER_CLIPS.md` is the generated file list, and a unit test fails if it stops matching `Alphabets`.
- `UnicodeLetters.normalize` is the one normalization for all scripts: it drops invisible joiners, direction marks, the dotted circle, tatweel and whitespace, then applies NFKC. A letter therefore matches whether Bengali ড় arrives precomposed or decomposed, or Arabic arrives as presentation forms. `BengaliPronunciationHelper` uses the same function.
- Voice setting: the selected voice's recording plays as recorded; a shared recording is lowered for Male; the other voice's recording is pitch-shifted as a last resort (`LetterClips.resolve`).
- `LetterClipPlayer` reuses one `MediaPlayer` with `prepareAsync`, so nothing blocks the frame loop; a new letter or any TTS word cuts off the clip, and game sounds duck while it plays.
- `BabySpeechManager` takes the clip `AssetManager` as a constructor argument (the app's assets by default). `SpeechClipPathTest` uses that to run the real game, speech manager and player on a device against stand-in recordings held in the test APK.

## 13. Say It Game (ages 2+): Speech Recognition
- A third age mode, `AgeMode.PRESCHOOL_2_PLUS`, turns the worlds with a fixed set of things to say (three alphabets, digits 0–9) into a speaking game; other worlds play as in toddler mode. All rules live in `GameSimulation` (`onSpeechHeard`, round timer, score) and are unit tested with typed "heard" text, so no microphone is needed to test them.
- Recognition uses the phone's `SpeechRecognizer`, chosen by the owner over a bundled recognizer: it covers English, Bengali and Arabic and adds nothing to the APK. A bundled alternative was measured at 55 MB for the engine plus about 87 MB for a Bengali model, and no small offline Arabic model was found. The costs are that audio may be sent to the recognition service, some languages need internet, and accuracy depends on the phone. `EXTRA_PREFER_OFFLINE` is not set, because a phone without the offline language pack would then hear nothing.
- Measured limits (emulator, Google recognizer, synthesized adult voice fed in through `EXTRA_AUDIO_SOURCE`): one short word said alone is usually returned as "no match", while the same words in a row are recognized. English letters 1/26 alone and 23/26 four in a row; numbers 2/10 and 9/10; Arabic names 14/28 and 22/28; Bengali letters 5/21 and 2/21. So the prompt is "Say the letters!" and Parent Controls gives the same tip. Not measured: children's voices and a real microphone. If single letters matter more than app size, the next step is a bundled recognizer limited to the letter names.
- Google's service delivers the finished text as a partial result flagged `final_result` followed by an empty final result, so `VoiceInputController` accepts either. Listening is restarted after every result, silence or error, since the service hears one utterance at a time.
- `SpokenMatcher` decides what counts. Each item accepts its glyph, the name the app speaks, and transcriptions seen from the recognizer ("see" for C, "free" for 3, খো for খ, ازاي for ز). "ABC" and "123" are split into characters. An utterance counts if every word names an item, if it is one or two words with one name in it, or if a row of three or more names has a single misheard word; other sentences are ignored so that talk in the room does not score. Bengali letters that sound the same (ই/ঈ, ন/ণ, শ/ষ/স) share their short forms and are awarded in chart order. Known side effects: "OK" lights O and K, and words such as "you" or "see" count as U and C.
- The app never listens to itself: the microphone opens only when the game is in front, Parent Controls is closed, a round is on and the app has been silent for 400 ms. A match plays a chime instead of speech, and background music is paused in this mode. The round timer waits whenever the microphone cannot hear.
- `RECORD_AUDIO` is requested only when the parent picks the mode or taps **Allow microphone**. Without it, or without a recognition service, the chart still works by touch and the screen says why it cannot hear.
- English letter A is spoken as "Ei": the recognizer showed that Google's voice reads the earlier respelling "Ay" like the letter I.

## 14. Parent Controls Layout
- The screen is a grown-up's, so it does not follow the child's age mode. `ParentSettingsSheet` wraps itself in `ParentControlsTheme`, one light palette (the game's sky blue, pink and mint, deepened so switches, sliders and text meet contrast on white). Before this it inherited the 6–12 Months black-and-gold scheme and the stock purple chips.
- The app is locked to landscape, so a phone gives about 914 x 411 dp. The old single column was a 640 dp wide strip that needed a long scroll. The sheet now uses the full width (`sheetMaxWidth = Dp.Unspecified`) and, from 720 dp wide, two columns. Each column has its own `verticalScroll`: with one shared scroll the shorter column left half the screen blank while the other scrolled. Left: what the child plays (world, display mode, age, Say It Game). Right: audio, music, time and safety.
- Under 480 dp tall the drag handle is dropped and the header shrinks, which lifts the visible settings area from about 275 dp to about 300 dp of the 411 dp screen. The close button covers what the handle signalled. Height comes from `LocalWindowInfo`, not `LocalConfiguration`, which lint flags for sizing.
- Exit App and Close live in a header that does not scroll, so they never need a search. Narrower than 560 dp, Exit App moves to a second row so the title is not cut off. A one-line summary (world, age, sound) shows what is set while the cards are scrolled out of view. The divider under the header appears only once content scrolls beneath it, through `derivedStateOf`, so scrolling does not recompose the header.
- Controls follow how many choices there are: a tile grid for the nine worlds (a large symbol is easier to recognise than a chip with an emoji), radio cards where each option needs a sentence (age mode), a segmented control for two to four short options (display mode, voice, time limit, session timer), chips where names differ in length (instrument sound). Every on/off row is one `toggleable` row with `Role.Switch` and the switch itself inert, so the whole row is the touch target; the Sound & Voice card header is its switch. Segments, tiles and cards use `selectable` with `Role.RadioButton`, so TalkBack and the UI tests see selected state.
- Warnings use one banner component with a kind (warning, info, ok), including the missing voice data, the microphone state and why pinning is blocked. Microphone allowed with no problem now says so in green instead of showing nothing.
- The public signature of `ParentSettingsSheet` and every user-visible label tests rely on were kept, so `MainActivity` is unchanged. Two labels changed: "Pin Screen for Baby (Prevent Accidental Exit)" is now "Pin Screen for Baby" with the explanation beneath it, and "Default Instrument Sound" is now "Instrument Sound".
- Verified on the emulator at 411 x 914 dp and at 914 x 411 dp (display resized, since the emulator ignored rotation for the test activity) and in the real app through the real hold-and-confirm gate.

## 15. Leak and Race Audit: Audio Engine and Speech Manager
- Method: the app was recreated 10 and then 40 more times (`am start --activity-clear-task`) with a heap dump (`am dumpheap`, `hprof-conv`) after each batch. Instance counts were compared, and the shortest chain from a GC root to every survivor was traced, ignoring `Reference.referent` (weak and phantom links keep nothing alive). Each finding was then reproduced by a device test before it was fixed (`LifecycleLeakAndRaceTest`).
- Leak: after 40 recreations 18 `BabyAudioEngine`, `SynthCore` and `BabySpeechManager` objects were alive against 5 view models. The chain was the speech service's binder, then `TextToSpeech`, then our anonymous utterance listener and init lambda, then the manager, then the engine. `shutdown()` was called, but the service keeps its callback binder until its own process collects it, and Android's `TextToSpeech` keeps the listeners. The callbacks are now one small `TtsCallbacks` object whose reference to the manager `shutdown()` clears, so a late-dropped `TextToSpeech` holds nothing of ours. After the fix the same run leaves 1 of each.
- Race: while audio focus was lost the render thread used a full CPU core (2,000 ms of CPU in 2 s, against 30 ms when playing) at `URGENT_AUDIO` priority. `write()` on a paused `AudioTrack` returns 0 at once, and the loop counted 0 as success. It now writes the rest of the chunk in a loop and sleeps 10 ms on a 0 result, so a paused track costs nothing and `stop()` still ends the thread within one wake-up.
- Race: `isRunning` was one flag shared by every run, and a render thread that died on a failed write left it set. The engine then thought it was playing, `start()` returned early, and the sound stayed off until the screen was left. State is now a `Session` (track, thread, its own `isActive` flag), replaced by every `start()`; a thread only ever looks at its own session, so a slow one cannot mix with the next. A failed track is reported to the main thread, which releases it and starts a new session, up to 3 times until the next `start()` (a lifecycle call resets the count).
- Leak and crash: `start()` registered the headphone receiver, the device callback and audio focus before building the track, and `AudioTrack.Builder.build()` or `play()` can throw. That left all three registered and crashed `onResume`. A failed start now releases what it took and stays silent; `stop()` always releases the registrations, even when no session got as far as starting (it used to return early without doing so).
- `SynthCore.render` allocated a `NoteEvent` when draining after focus returned, breaking its own no-allocation rule on the audio thread; it reuses the existing one.
- Checked and sound: the SPSC ring buffer (release and acquire ordering on head and tail, full detection survives int wraparound, one producer: the main thread), the `@Volatile` flags and atomic counters shared with the audio thread, `viewModelScope` loops, the process-wide DataStore, `VoiceInputController` (`destroy()` on release, stale sessions ignored), the letter-clip `MediaPlayer`, and that no Activity or ViewModel is retained (1 of each after 40 recreations).
- Left alone: `BengaliPronunciationHelper.speakLetter`, `configureBengaliVoice` and `testCandidates` have no callers; the first keeps a static `MediaPlayer`, so it would leak if anyone called it. The system also keeps small framework objects per recreation (`TextToSpeech`, `ViewRootImpl.W`, the `AudioTrack` player stub) until the speech, window and audio services drop their binders; none of them refer to app objects. The renderer allocates a few `Path` objects per frame, which is garbage-collector churn and not a leak.