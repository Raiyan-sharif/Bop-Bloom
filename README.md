# Bop & Bloom 🎵🌸

**Bop & Bloom** is a gentle, offline-first Android learning game for babies and toddlers. A child taps, slides a finger and, from age 2, speaks; the screen answers with soft musical notes, spoken words and calm animation. It teaches animals, colors, shapes, numbers and the **English, Bengali and Arabic alphabets**, and it keeps grown-up settings behind a two-step parent gate.

It is built with Jetpack Compose (Material 3), Kotlin Coroutines and a hand-written, low-latency PCM synthesizer, so every note you hear is generated in code. There are no ads, accounts or analytics, and the app does not ask for internet access.

| | |
|---|---|
| Package | `raiyan.student.bopandbloom` |
| Version | 1.0.0 (version code 1) |
| Platform | Android 8.0+ (`minSdk 26`), phones and tablets, landscape |
| Language | Kotlin 2.2, Jetpack Compose |

---

## ✨ Highlights

- **Nine play worlds**: Animal Choir, Color Rain, Peek-a-Boo Grove, Starlight Lullaby, Shape & Pattern Bloom, Bubble Pop & Count (digits 0–9) and three alphabets: English (A–Z), Bengali (50 letters) and Arabic (28 letters).
- **Three age modes**: 6–12 months, 12–24 months, and **2+ years**, which adds the *Say It* voice game.
- **Native-language speech**: Bengali and Arabic letters are spoken by a Bengali or Arabic voice, never read out by the English voice. Recorded clips can replace the phone's voice letter by letter, and a Female or Male speaking voice can be chosen.
- **Say It game (2+)**: the child says a letter or number, the matching tile turns green, and a score and optional time limit keep count.
- **Show All charts**: every letter, or all 30 named colors, on one screen to tap and hear.
- **Parent Controls** behind a 3-second hold plus a 1-2-3 adult check, with Exit App, sound, music, timers and screen pinning.
- **Halal Audio Mode and Islamic Music**: sound limited to natural vocal tones and soft duff knocks, plus an optional calm hum-and-duff background generated in code (no lyrics, instruments or recordings).
- **Calm by design**: animations stay below 2.5 Hz, loudness is capped, speech ducks the music, and a session timer winds the screen down gently.
- **First-run baby tutorial**: a pulsing halo and a tapping hand show each world once.
- **Private**: no `INTERNET` permission, no tracking. Settings stay on the device.

---

## 👶 Age Modes

| Mode | Meant for | What changes |
|---|---|---|
| **6–12 Months** | Babies | High-contrast colors, oversized touch targets (at least 96 dp across), slower and sparser motion, fewer particles. Words are spoken only where the word is the point: Peek-a-Boo, shapes, numbers, letters and chart tiles. |
| **12–24 Months** | Toddlers | Soft pastel worlds, particle splashes and spoken vocabulary ("Tap the cow!", color and shape names). |
| **2+ Years** | Preschoolers | The Say It game in the three alphabets and in Bubble Pop & Count; other worlds play as in toddler mode. |

---

## 🎮 Play Worlds

| World | What the child does | What happens |
|---|---|---|
| 🐮 **Animal Choir** | Taps the cow, duck, bird, frog and cat | Each animal joins a 16-step musical loop with its own sound, so tapping builds a band. |
| 🌈 **Color Rain** | Catches falling raindrops | 30 named colors at their standard sRGB values; each color chimes on its own pentatonic note, is spoken, and grows a flower. |
| 🙈 **Peek-a-Boo Grove** | Taps wiggling hiding spots (bush, log, barn, pot) | A bunny, bear, owl or fox pops out and its name is spoken. |
| ⭐ **Starlight Lullaby** | Traces glowing stars with a finger | Constellation lines join the stars at a calm 60 BPM. |
| 🔷 **Shape & Pattern Bloom** | Taps circles, triangles, squares and stars | The shape blooms, plays a note and is named. |
| 🔢 **Bubble Pop & Count** | Pops bubbles numbered 0–9 | Each number is spoken and chimes. |
| 🔤 **English Alphabet** | Pops letter bubbles, A–Z | The letter name is spoken. |
| অ **Bengali Alphabet** | Pops letter bubbles (50 letters) | The letter is spoken by a Bengali voice. |
| ع **Arabic Alphabet** | Pops letter bubbles (28 letters) | The letter is spoken by its name (alif, baa, taa…) by an Arabic voice. |

Worlds can rotate by themselves every 45 seconds (an optional Parent Controls setting). The first time each world opens, a short tutorial shows what to do.

### Floating or Show All
The **Letters & Colors Display** setting in Parent Controls applies to the three alphabets and Color Rain. **Floating** keeps the bubbles and raindrops. **Show All** puts every letter (or all 30 colors) on one screen as a chart: tap a tile, or slide a finger across tiles, to hear each one. The Arabic chart runs right to left.

### First-Run Baby Tutorial
The first time each world opens, a pulsing halo and a gently tapping hand point at a real target while a voice says what to do ("Tap the cow!"). Tapping it (or any 3 taps) triggers a celebration and the world is saved as learned. Parents can use **Replay Baby Tutorial** in Parent Controls.

### Say It Game (ages 2+)
Choosing **2+ Years** in Parent Controls turns the three alphabets and Bubble Pop & Count into a speaking game. Every letter (or the digits 0–9) is shown as a chart; the child says them, each one heard turns green, and the score shows as "said / total". **Round time limit** can be No limit, 1, 2 or 3 minutes. The round ends when everything is green or time is up, and a tap starts a new one. Tapping a tile still says it aloud, without scoring.

- It uses the phone's own speech recognition (usually Google's), so it needs the microphone permission, asked when the parent picks the mode, and may need internet. The microphone is on only while the game is on screen.
- The recognizer hears a few said in a row ("A, B, C", "1, 2, 3") far better than one letter alone. Measured on the emulator with a synthesized adult voice fed straight to Google's recognizer: English letters 1 of 26 said once but 23 of 26 said four in a row; numbers 2 of 10 and 9 of 10; Arabic letter names 14 of 28 and 22 of 28; Bengali letters 5 of 21 and 2 of 21. A child's voice through a real microphone was not measured.

---

## 🛡 Parent Controls and Child Safety

### Getting into Parent Controls
Hold the lock pill in the top-right corner for **3 seconds** with a single finger, then tap the numbers **1, 2, 3** in order (their positions are shuffled each time). A resting palm, a second finger, or movement of more than 12 dp cancels the hold, so a child cannot open it by accident.

### The Parent Controls screen
A fixed header shows the current setup ("Animal Choir · 12–24 Months · Sound on") with **Exit App** and a close button, so both are always in reach. The settings below are grouped into cards:

| Card | Settings |
|---|---|
| **Play & Learn World** | A tile for each world, and the Floating / Show All display |
| **Age & Learning Mode** | 6–12 months, 12–24 months, 2+ years; under 2+ the Say It Game time limit, the microphone permission and any problem with listening |
| **Sound & Voice** | Sound on/off (the card header is the switch), volume, Female or Male speaking voice |
| **Music & Audio Style** | Halal Audio Mode, instrument sound (marimba, music box, kalimba, soft knock), Islamic Music and its volume |
| **Play Time & Safety** | Auto-rotate worlds, session timer (off, 5, 10 or 15 minutes), Pin Screen for Baby, Replay Baby Tutorial |

The sheet always uses its own calm light palette, whatever the child's age mode. On a wide screen such as a phone held sideways, the cards sit in two columns that scroll separately and the drag handle is dropped, so more settings fit on a 400 dp tall screen; on a narrow screen they stack in one column.

### While a child plays
- The system back gesture is ignored during play, and the system bars are hidden.
- The screen stays on only while the game is being played, not while Parent Controls or the wind-down screen is open.
- **Pin Screen for Baby** locks the app on screen (Android screen pinning). If pinning is switched off in Android settings, Parent Controls says how to turn it on.
- **Session timer**: in the last 45 seconds the screen dims gradually, then an "All Done Playing!" screen asks for a grown-up (Play Again, or Parent Controls).
- **Photosensitivity**: every visual animation runs below 2.5 Hz, checked by a test that measures the real simulation.
- **Hearing safety**: output is soft-limited to a peak of 0.78 of full scale, spoken words duck the game sounds and music, and unplugging headphones halves the output gain.
- **Missing voices**: if a voice is not installed, the word appears as a floating pill instead and Parent Controls offers an **Install voice data** button.

---

## 🔊 Audio and Speech

### Sound
- A pure-Kotlin synthesizer (`SynthCore`) plays up to **16 voices** with 12 ms attack and 30 ms release envelopes, 20 ms equal-power voice stealing (no clicks), a sample-accurate 16-step beat clock and `tanh` soft limiting.
- Nine timbres: marimba, music box, kalimba and soft knock, plus animal sounds (horn, quack, chirp, ribbit, meow). Notes are drawn from a C-pentatonic scale, so taps blend instead of clashing.
- **Halal Audio Mode** keeps natural vocal tones and soft duff knocks: music box, kalimba and the horn, quack and ribbit sounds are replaced by the soft duff knock.
- **Islamic Music** is an optional calm background: a soft sung "hum" drone plus a gentle duff at 60 BPM, generated in code (no recordings, lyrics or Quran recitation). It fades in and out without clicks, lowers while words are spoken, follows Mute and volume, and pauses on the wind-down screen and during the Say It game.

### Speech
Words and letters are spoken in this order of preference:
1. A **recorded clip** for that letter, if one is bundled (see below).
2. The phone's **Text-to-Speech** voice for the world's language: Bengali (`bn-BD`), Arabic (`ar-SA`) or English. Bengali and Arabic text is never sent to the English voice.
3. A visual **word pill** when no voice is installed.

Other details:
- **Female** (default) or **Male** voice: Android has no gender field for voices, so a male voice is chosen by name where the engine labels one; otherwise the same voice is spoken at a lower pitch.
- Bengali letters are spoken from a hand-tuned respelling table (`BengaliPronunciationHelper`) that spells each short letter name the way the voice can say it best.
- One Unicode normalization (`UnicodeLetters`) is used for every script, so a letter matches whether it arrives precomposed, decomposed or in presentation forms.

### Recorded Letter Clips
Alphabet letters can be spoken by recordings instead of the phone's voice. Drop one audio file per letter into `app/src/main/assets/letters/` and rebuild; a letter without a clip keeps using the phone's voice, so clips can be added a few at a time. No clips are bundled yet. `LETTER_CLIPS.md` lists every file name and the folder layout for female and male recordings.

---

## 🔒 Privacy and Permissions

| | |
|---|---|
| **Internet** | The app declares no `INTERNET` permission. |
| **Microphone** (`RECORD_AUDIO`) | Optional. Asked for only when a parent picks 2+ Years or taps **Allow microphone**, and used only while the Say It game is on screen. Audio is handled by Android's speech recognition service (usually Google's), which may use the internet on its own. The app never records or stores audio. |
| **Stored data** | Settings (world, age mode, volume, voice, timers, tutorial progress and so on) are kept in a local Jetpack DataStore. Nothing leaves the device. |
| **Tracking** | None: no ads, analytics or accounts. |

---

## 🧰 Tech Stack

| Area | Choice |
|---|---|
| Language | Kotlin 2.2.10 (Java 17 bytecode) |
| UI | Jetpack Compose (BOM 2026.02.01), Material 3, extended Material icons, a Compose `Canvas` game surface |
| Concurrency | Kotlin Coroutines 1.10, `ViewModel` + `StateFlow` |
| Storage | Jetpack DataStore Preferences 1.1.3 |
| Audio | `AudioTrack` low-latency stream fed by a custom synthesizer |
| Speech | Android `TextToSpeech` and `SpeechRecognizer` |
| Startup | Baseline Profiles (`androidx.profileinstaller`, `:baselineprofile` module) |
| Build | Gradle 9.6 (wrapper), Android Gradle Plugin 9.5.3, version catalog in `gradle/libs.versions.toml`, R8 minification on release |
| SDK | `minSdk 26`, `targetSdk 36`, `compileSdk 37` |
| Tests | JUnit 4, kotlinx-coroutines-test, Compose UI Test, Espresso, AndroidX Test |

---

## 🏗 Architecture Overview

### How it fits together

```
 touch / voice ──► GameCanvasScreen ──► GameSimulation ──► NotePlayer ──► BabyAudioEngine ──► SynthCore ──► AudioTrack
                        ▲                  │   └──────────► WordSpeaker ──► BabySpeechManager ──► clips / TextToSpeech
                        │                  └── state ──────► WorldRenderers (Canvas drawing)
 DataStore ──► UserPreferencesRepository ──► GameViewModel ──┘   (saved settings are pushed into the simulation, engine and speech)
 microphone ──► VoiceInputController ──► SpokenMatcher ──► GameSimulation.onSpeechHeard
```

`GameSimulation` is plain Kotlin. It talks to sound and speech only through the small interfaces `NotePlayer`, `WordSpeaker` and `GameClock`, so the whole game runs in fast JVM unit tests with fakes and no device.

### Threads
- **Main thread**: touch, the game loop (one `update` per display frame, time step clamped to 1–50 ms), drawing and the lifecycle.
- **Audio thread** (`BopAndBloomAudio`, audio priority): renders and writes PCM. The main thread hands it notes through a lock-free single-producer/single-consumer ring buffer, and shares a few `@Volatile` flags and atomic counters with it. It uses no locks and allocates nothing while rendering.
- **Text-to-speech callbacks** arrive on the speech engine's thread and touch only atomics and volatile fields.

### Packages

| Package | Key classes |
|---|---|
| **`audio/`** | `SynthCore` (16-voice DSP, envelopes, voice stealing, beat clock, soft limiter), `IslamicAmbientLayer` (hum and duff background, mixed inside `SynthCore`), `BabyAudioEngine` (`AudioTrack` wrapper: audio focus, headphone unplug, one session per start, restarts itself if the track fails), `SPSCEventRingBuffer`, `SynthTimbre` |
| **`speech/`** | `BabySpeechManager` (clips, then TTS, ducking, Female/Male voice), `LetterClips` and `LetterClipPlayer`, `BengaliPronunciationHelper`, `VoiceGenderMatcher`, `UnicodeLetters`, and for Say It: `VoiceInputController`, `SpokenMatcher`, `SpokenForms` |
| **`engine/`** | `GameSimulation` (all world rules, pooled actors, pointer rate-limiting at 15 Hz, tutorial, session timer, Say It rounds), `SimulationInterfaces` (`NotePlayer`, `WordSpeaker`, `GameClock` and their Android adapters), `VoiceInputStatus` |
| **`model/`** | `WorldType`, `AgeMode`, `DisplayMode`, `VoiceGender`, `Alphabets`, `DropColor` (30 colors), `AnimalSpecies`, `HidingSpotType`, `ShapeType`, and preallocated actor classes (`Raindrop`, `Flower`, `SplashParticle`, `TouchRipple` and others) |
| **`settings/`** | `UserPreferencesRepository` (DataStore) and `GameViewModel` (survives configuration changes, owns the engine, speech and microphone) |
| **`ui/`** | `GameCanvasScreen` (game loop, touch, parent-gate pill), `WorldRenderers`, `ParentSettingsSheet` with `ParentControlsComponents`, `ParentGateConfirmationDialog`, `WindDownScreen`, and `theme/` (`BopAndBloomTheme` by age mode, `ParentControlsTheme`) |
| **`:baselineprofile`** | Macrobenchmark module that generates the Baseline Profile |

### Project layout

```
Bop-Bloom/
├── app/
│   ├── src/main/java/raiyan/student/bopandbloom/
│   │   ├── MainActivity.kt          activity, permissions, lifecycle hooks
│   │   ├── audio/  engine/  model/  settings/  speech/  ui/
│   ├── src/main/assets/letters/     bundled letter clips (bn/ and ar/, female/ and male/)
│   ├── src/test/                    JVM unit tests
│   └── src/androidTest/             on-device tests
├── baselineprofile/                 Baseline Profile generator
├── gradle/libs.versions.toml        dependency and plugin versions
├── README.md                        this file
├── DECISIONS.md                     design decisions and measured results
├── AUDIT.md                         record of defects found and fixed in the first code review
├── PLAN.md                          implementation and verification plan
└── LETTER_CLIPS.md                  file names and layout for recorded letter clips
```

---

## 🚀 Building & Running

### Requirements
- A recent Android Studio that supports Android Gradle Plugin 9.5 (the wrapper downloads Gradle 9.6 itself)
- JDK 17 or newer to run Gradle (the JDK bundled with Android Studio works); the code compiles to Java 17
- Android SDK 37 (`compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`)
- An emulator or phone running Android 8.0 or newer for the on-device tests and for trying the app

### Get it running
1. Open the project in Android Studio and let Gradle sync, or build from a terminal (on Windows use `gradlew.bat` instead of `./gradlew`).
2. Run the `app` configuration on a device or emulator, or install the debug APK:
   ```bash
   ./gradlew assembleDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
3. The app opens in landscape. Hold the lock pill for 3 seconds and tap 1, 2, 3 to reach Parent Controls.

For Bengali and Arabic speech, the phone needs voice data for those languages (Settings → Text-to-speech, or the **Install voice data** button in Parent Controls).

### Gradle Commands
```bash
# Run unit tests (SynthCore, SPSCQueue, GameSimulation, Photosensitivity, Say It matching and more)
./gradlew testDebugUnitTest

# Assemble Debug APK
./gradlew assembleDebug

# Assemble Release APK (with R8 minification)
./gradlew assembleRelease

# Run Lint checks
./gradlew lintDebug

# Generate Baseline Profile (requires connected device/emulator)
./gradlew :app:generateBaselineProfile

# Run the on-device tests (Compose UI, speech, audio engine) on a connected emulator/device
./gradlew connectedDebugAndroidTest

# Run one on-device test class
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=raiyan.student.bopandbloom.GameUiTest
```

The release build is minified but **unsigned**: no signing configuration is checked in, so add your own keystore before publishing.

---

## 🧪 Testing

### Unit tests (`app/src/test`, JVM, no device)
About 130 tests. Because the simulation talks to sound and speech through interfaces, they exercise the real game logic with fakes.

| Suite | Covers |
|---|---|
| `SynthCoreTest`, `AudioEngineTest`, `SPSCQueueTest` | Voice stealing without clicks or dropped notes, peak limiter bounds (no NaN or infinity), sample-accurate beat clock, pentatonic mapping, a multi-threaded ring buffer stress test |
| `GameSimulationTest`, `StaticDisplayTest`, `DigitsAndAlphabetTest` | Taps in every world, pointer rate-limiting, 96 dp infant targets, Halal remapping, session wind-down, auto-rotate, Show All charts, complete alphabets and digits, which voice speaks which world |
| `TutorialTest` | First-run tutorial targets, prompts, completion, replay and timeout |
| `PhotosensitivityTest` | Measures the real animation frequencies and checks they stay below 3 Hz |
| `IslamicMusicTest` | The calm background: off and silent by default, click-free fades, ducking while a word is spoken, mute, suspend and volume, steady 60 BPM, and game notes staying within the peak ceiling |
| `BengaliPronunciationTest`, `LetterClipsTest`, `VoiceGenderMatcherTest`, `BabySpeechManagerTest` | Bengali respellings, clip file names and voice choice (recorded, shared, pitch-shifted, fallback to the phone's voice), `LETTER_CLIPS.md` naming every Bengali and Arabic clip, voice-gender detection |
| `SpokenMatcherTest`, `VoiceGameTest` | What counts as a letter or number said aloud, rounds, scoring, the timer and the microphone rules |

### On-device tests (`app/src/androidTest`)
About 50 tests, run on an emulator or phone.

| Suite | Covers |
|---|---|
| `GameUiTest` | Compose UI: game screen, parent gate, wind-down, and every control of Parent Controls |
| `SpeechClipPathTest`, `LetterClipPlayerTest` | The real game, speech manager and clip player against stand-in recordings |
| `VoiceInputControllerTest` | The microphone controller against the phone's recognition service, including a recognition test that feeds synthesized speech to it (Android 13+; skipped where the service cannot be used) |
| `LifecycleLeakAndRaceTest` | Regression tests for the audio and speech lifecycle: a shut-down speech manager and audio engine can be garbage collected, the audio thread does not burn CPU while audio focus is lost, and the sound restarts if the audio track fails |

Tests that need audio output or a speech engine skip themselves when the device has none.

### Quality checks
- `./gradlew lintDebug` reports warnings only (outdated dependency versions, unused default colors and similar), no errors.
- Memory leaks and thread races were audited with heap dumps; the findings and fixes are in `DECISIONS.md`, section 15.

---

## 🔧 Extending the App

- **Add or change letters**: edit `Alphabets` (glyph and spoken name). The Say It word forms in `SpokenForms` follow from it, and Bengali letters also have a pronunciation entry in `BengaliPronunciationHelper`. A unit test fails if `LETTER_CLIPS.md` stops listing every Bengali and Arabic clip.
- **Add letter recordings**: follow `LETTER_CLIPS.md`; no code change is needed.
- **Add a world**: add a `WorldType`, its rules in `GameSimulation`, its drawing in `WorldRenderers` and a tutorial target; the tests that loop over every world will check it.

---

## ⚠️ Known Limitations

- **Say It accuracy**: a recognizer rarely hears a single short letter, and Bengali is the weakest of the three languages. Letters said in a row work far better (see the measurements above). A child's voice through a real microphone has not been measured; test on a real phone.
- **Voices depend on the phone**: Bengali and Arabic speech uses the installed Text-to-Speech voice data. No recorded clips are bundled yet.
- **Landscape only**: the activity is locked to landscape.
- **Show All on the Bengali chart** has tiles smaller than the 96 dp infant target size, because 50 letters share one screen. Any touch beside the chart snaps to the nearest tile to compensate, and Floating keeps the large targets.
- **Release signing** is not configured.
- Automated tests run on an emulator; the checklist below is for a real device.

---

## 📚 More Documentation

| File | What it holds |
|---|---|
| [`DECISIONS.md`](DECISIONS.md) | Why things are built the way they are, with measurements: DSP core, lock-free audio, child safety, photosensitivity, native speech, Islamic music, tutorials, Show All charts, letter clips, the Say It game, the Parent Controls layout, and the leak and race audit |
| [`AUDIT.md`](AUDIT.md) | The 21 defects found in the first independent code review and how each was fixed |
| [`PLAN.md`](PLAN.md) | The implementation and verification plan |
| [`LETTER_CLIPS.md`](LETTER_CLIPS.md) | Folder layout, file names and recording tips for letter clips |

---

## 📱 Manual QA Checklist for Physical Device Verification

1. **Audio Latency & 16-Voice Polyphony Feel**:
   - Tap screen rapidly with multiple fingers. Verify note response latency is immediate (< 20 ms feel).
   - Verify that triggering up to 16 notes simultaneously never distorts or clips (soft limiter keeps peak <= 0.78).

2. **10-Finger Mash Test with Zero Clicks**:
   - Mash the screen with 10 fingers continuously. Verify smooth voice stealing with 20 ms fade-outs and no pop/click transients.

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
   - Receive an incoming phone call while app is playing. Verify audio focus loss pauses audio rendering immediately, regaining focus resumes playback cleanly, and the phone does not warm up or drain faster while the call lasts (the audio thread must idle).

8. **Native Bengali & Arabic Voices**:
   - Open Bengali Alphabet and Arabic Alphabet and pop bubbles. Verify letters are spoken by a native voice (Arabic by letter name: alif, baa, taa…). If Parent Controls shows "Install voice data", install it and re-test.

9. **First-Run Tutorial**:
   - Clear app data, launch, and verify the halo + tapping hand and voice prompt appear in each world once, celebrate on tap, and do not return after restart. Verify **Replay Baby Tutorial** shows it again.

10. **Islamic Music**:
    - Turn on Islamic Music in Parent Controls. Verify a soft hum + duff fades in, lowers while a letter/number is spoken, follows Mute and volume, fades out on the wind-down screen, and works with Halal Audio Mode on.

11. **Speaking Voice (Female / Male)**:
    - In Parent Controls tap Male, then Female. Verify a sample word is spoken on each tap, English words use a man's voice in Male, Bengali letters sound clearly deeper in Male, and the choice survives an app restart.

12. **Show All Charts & Colors**:
    - Set Letters & Colors Display to Show All. Open each alphabet and Color Rain: verify every letter or color is on one screen, each tile speaks when tapped, sliding a finger speaks each tile once, and the Arabic chart starts at the top right. Check each color swatch looks like its spoken name, and that white and black are visible in both age modes. Switch back to Floating and verify bubbles and raindrops return.

13. **Recorded Letter Clips**:
    - Add a recording for one letter (see `LETTER_CLIPS.md`) and rebuild. Verify that letter plays the recording in both Floating and Show All, other letters still use the phone's voice, game sounds lower while the clip plays, Mute silences it, and the Female / Male setting picks the matching folder. Verify clips still play with the phone's Bengali or Arabic voice data removed.

14. **Say It Game (2+ Years)**:
    - Pick 2+ Years in Parent Controls and allow the microphone. In English Alphabet say "A, B, C, D": verify those tiles turn green with a chime, the score counts up, and the microphone dot pulses with your voice. Say a single letter once and twice and note whether it is heard. Repeat with numbers in Bubble Pop & Count and with the Bengali and Arabic alphabets, with a child's voice if possible.
    - Set a 1 minute limit: verify the timer counts down, the result card shows the score, and a tap starts a new round. Open Parent Controls or leave the app and verify the phone's microphone indicator turns off. Deny the microphone and verify the game screen says it cannot hear and Parent Controls offers **Allow microphone**. Turn on airplane mode and note whether each language still listens.

15. **Parent Controls Screen**:
    - Hold the lock pill for 3 seconds and confirm 1-2-3. With the phone held sideways verify two columns, that each column scrolls on its own, and that Exit App and the close button stay on screen while scrolling. Turn the phone upright (or use a narrow window) and verify one column with Exit App under the title. Verify the sheet looks the same in 6–12 Months mode, that each world tile selects with a check mark, the header summary follows the world, age and sound choices, and that switching to 2+ Years opens the Say It Game panel.
