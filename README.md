# Bop & Bloom 🎵🌸

**Bop & Bloom** is an architectural sensory musical learning game for babies aged 6 to 24 months, built with Jetpack Compose (Material 3), Kotlin Coroutines, and a low-latency PCM DSP audio engine.

---

## 🏗 Architecture Overview

- **`audio/`**:
  - `SynthCore`: Pure Kotlin offline DSP engine handling 16-voice synthesis, attack/release envelopes, 8 ms voice-stealing fade-outs, sample-accurate beat clock, and `tanh` soft limiting (peak ceiling ≤ 0.78).
  - `IslamicAmbientLayer`: Optional calm "nasheed-style" background generated in code (soft vocal hum drone + gentle duff at 60 BPM; no instruments, lyrics, or recordings). Mixed inside `SynthCore`, fades in/out click-free, and ducks hard while words are spoken.
  - `BabyAudioEngine`: Native Android `AudioTrack` wrapper managing thread loop, audio focus loss/gain, and headphone unplug broadcast listeners. Each `start()` makes a fresh session (track plus render thread), the thread idles instead of spinning while the track is paused, and the audio restarts by itself if the track fails.
  - `SPSCEventRingBuffer`: Lock-free, Single-Producer Single-Consumer queue for UI-to-audio thread command passing.
- **`speech/`**: `BabySpeechManager` providing child-paced speech: recorded letter clips when the app bundles them (`LetterClips`, `LetterClipPlayer`; file list in `LETTER_CLIPS.md`), otherwise Text-to-Speech with audio ducking, native-language voice selection (Bengali `bn-BD`, Arabic `ar-SA`; never read by the English voice), a parent-selectable Female (default, pitch 1.22) or Male speaking voice (`VoiceGenderMatcher`), and visual word pill fallbacks when a voice is missing. `UnicodeLetters` is the single Unicode normalization used for every script. For the Say It game, `VoiceInputController` listens with the phone's speech recognition service and `SpokenMatcher` / `SpokenForms` decide which letters or numbers were said.
- **`engine/`**: `GameSimulation` pure Kotlin engine using abstractions (`NotePlayer`, `WordSpeaker`, `GameClock`), preallocated object pools (`TouchRipple`, `SplashParticle`, `Raindrop`, `Flower`, `ConstellationEdge`), 15 Hz pointer rate-limiting, session wind-down timer (`SessionPhase`), auto-rotating worlds, and the once-per-world first-run baby tutorial (`TutorialStage`).
- **`model/`**: Domain enums and pooled data structures (`WorldType`, `AgeMode`, `DisplayMode`, `AnimalSpecies`, `DropColor`, `HidingSpotType`) and the `Alphabets` letter data (glyph + native spoken name). `DropColor` holds 30 named colors at their standard sRGB values.
- **`settings/`**: `UserPreferencesRepository` (Jetpack DataStore Preferences, including music and tutorial-seen state) and `GameViewModel` managing state survival across configuration changes and process death.
- **`ui/`**: `GameCanvasScreen`, `WorldRenderers` (including the tutorial hand/halo overlay), `ParentSettingsSheet` (built from the cards and controls in `ParentControlsComponents`, in its own `ParentControlsTheme` palette), `ParentGateConfirmationDialog`, and `WindDownScreen` using adaptive Compose vector graphics.
- **`:baselineprofile`**: Macrobenchmark module generating Baseline Profiles for fast app startup and smooth 60 fps play.

### Play Worlds
Animal Choir, Color Rain, Peek-a-Boo Grove, Starlight Lullaby, Shape & Pattern Bloom, **Bubble Pop & Count (digits 0–9)**, **English Alphabet (A–Z)**, **Bengali Alphabet (50 letters)**, and **Arabic Alphabet (28 letters, spoken by letter name)**. Bengali and Arabic use the device's native TTS voice; if the voice data is missing, Parent Controls shows an **Install voice data** button.

### Parent Controls Screen
Opened by the 3-second hold on the lock pill plus the 1-2-3 adult check. A fixed header shows the current setup ("Animal Choir · 12–24 Months · Sound on") with **Exit App** and a close button, so both are always in reach; the settings below are grouped into cards: **Play & Learn World** (a tile for each world, plus Letters & Colors Display), **Age & Learning Mode** (with the Say It Game options under 2+ Years), **Sound & Voice** (the card header is the sound switch), **Music & Audio Style** (Halal Audio Mode, instrument sound, Islamic music) and **Play Time & Safety** (auto-rotate, session timer, screen pinning, replay tutorial). The sheet always uses its own calm light palette, whatever the child's age mode. On a wide screen such as a phone held sideways, the cards sit in two columns that scroll separately and the drag handle is dropped, so more settings fit on a 400 dp tall screen; on a narrow screen they stack in one column.

### Floating or Show All
The **Letters & Colors Display** setting in Parent Controls applies to the three alphabets and Color Rain. **Floating** keeps the bubbles and raindrops. **Show All** puts every letter (or all 30 colors) on one screen as a chart: tap a tile, or slide a finger across tiles, to hear each one. The Arabic chart runs right to left.

### Recorded Letter Clips
Alphabet letters can be spoken by recordings instead of the phone's voice. Drop one audio file per letter into `app/src/main/assets/letters/` and rebuild; a letter without a clip keeps using the phone's voice. `LETTER_CLIPS.md` lists every file name and the folder layout for female and male recordings.

### Say It Game (ages 2+)
Choosing **2+ Years** in Parent Controls turns the three alphabets and Bubble Pop & Count into a speaking game. Every letter (or the digits 0–9) is shown as a chart; the child says them, each one heard turns green, and the score shows as "said / total". **Round time limit** can be No limit, 1, 2 or 3 minutes. The round ends when everything is green or time is up, and a tap starts a new one. Tapping a tile still says it aloud, without scoring.

- It uses the phone's own speech recognition (usually Google's), so it needs the microphone permission, asked when the parent picks the mode, and may need internet. The microphone is on only while the game is on screen.
- The recognizer hears a few said in a row ("A, B, C", "1, 2, 3") far better than one letter alone. Measured on the emulator with a synthesized adult voice fed straight to Google's recognizer: English letters 1 of 26 said once but 23 of 26 said four in a row; numbers 2 of 10 and 9 of 10; Arabic letter names 14 of 28 and 22 of 28; Bengali letters 5 of 21 and 2 of 21. A child's voice through a real microphone was not measured.

### First-Run Baby Tutorial
The first time each world opens, a pulsing halo and a gently tapping hand point at a real target while a voice says what to do ("Tap the cow!"). Tapping it (or any 3 taps) triggers a celebration and the world is saved as learned. Parents can use **Replay Baby Tutorial** in Parent Controls.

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
