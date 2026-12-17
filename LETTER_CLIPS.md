# Letter clips

Recorded clips replace the phone's voice for alphabet letters, so every phone says a letter exactly as it was recorded. A letter without a clip keeps using the phone's voice, so clips can be added a few at a time.

## Where the files go

    app/src/main/assets/letters/<language>/<voice>/<file name>.<format>

| Part | Values |
|---|---|
| `<language>` | `bn` Bengali, `ar` Arabic, `en` English |
| `<voice>` | `female` or `male` (the Speaking Voice setting in Parent Controls) |
| `<file name>` | from the tables below, for example `u0995` for ক |
| `<format>` | `mp3`, `ogg`, `m4a` or `wav` |

Example: the female recording of ক is `app/src/main/assets/letters/bn/female/u0995.mp3`.

With only one voice, put the files straight into `letters/<language>/`, with no `female` or `male` folder. They are then used for both settings.

## Which clip is played

1. The recording in the folder of the selected voice.
2. Otherwise a shared recording in `letters/<language>/`: as recorded for Female, at a lower pitch for Male.
3. Otherwise the other voice's recording, pitch-shifted toward the selected voice.
4. Otherwise the phone's voice, as before.

## Recording

- One letter per file, saying what the "Say" column shows, or the name you prefer for that letter.
- Trim the silence at the start and end, and keep each clip under about 2 seconds.
- Record every clip at the same distance and loudness, in a quiet room.
- Rebuild the app after adding files. No code change is needed.

## File names

A file name is the letter's Unicode code point in hex with a `u` in front. Letters made of two code points join them with `_`.

### Bengali (50 letters): `letters/bn/`

| # | Letter | Say | File name |
|---|---|---|---|
| 1 | অ | স্বরে অ | `u0985` |
| 2 | আ | স্বরে আ | `u0986` |
| 3 | ই | হ্রস্ব ই | `u0987` |
| 4 | ঈ | দীর্ঘ ঈ | `u0988` |
| 5 | উ | হ্রস্ব উ | `u0989` |
| 6 | ঊ | দীর্ঘ ঊ | `u098a` |
| 7 | ঋ | ঋ | `u098b` |
| 8 | এ | এ | `u098f` |
| 9 | ঐ | ঐ | `u0990` |
| 10 | ও | ও | `u0993` |
| 11 | ঔ | ঔ | `u0994` |
| 12 | ক | ক | `u0995` |
| 13 | খ | খ | `u0996` |
| 14 | গ | গ | `u0997` |
| 15 | ঘ | ঘ | `u0998` |
| 16 | ঙ | ঙ | `u0999` |
| 17 | চ | চ | `u099a` |
| 18 | ছ | ছ | `u099b` |
| 19 | জ | বর্গীয় জ | `u099c` |
| 20 | ঝ | ঝ | `u099d` |
| 21 | ঞ | ইঞ | `u099e` |
| 22 | ট | ট | `u099f` |
| 23 | ঠ | ঠ | `u09a0` |
| 24 | ড | ড | `u09a1` |
| 25 | ঢ | ঢ | `u09a2` |
| 26 | ণ | মূর্ধন্য ণ | `u09a3` |
| 27 | ত | ত | `u09a4` |
| 28 | থ | থ | `u09a5` |
| 29 | দ | দ | `u09a6` |
| 30 | ধ | ধ | `u09a7` |
| 31 | ন | দন্ত্য ন | `u09a8` |
| 32 | প | প | `u09aa` |
| 33 | ফ | ফ | `u09ab` |
| 34 | ব | ব | `u09ac` |
| 35 | ভ | ভ | `u09ad` |
| 36 | ম | ম | `u09ae` |
| 37 | য | অন্তঃস্থ য | `u09af` |
| 38 | র | র | `u09b0` |
| 39 | ল | ল | `u09b2` |
| 40 | শ | তালব্য শ | `u09b6` |
| 41 | ষ | মূর্ধন্য ষ | `u09b7` |
| 42 | স | দন্ত্য স | `u09b8` |
| 43 | হ | হ | `u09b9` |
| 44 | ড় | ড-য়ে শূন্য ড় | `u09a1_u09bc` |
| 45 | ঢ় | ঢ-য়ে শূন্য ঢ় | `u09a2_u09bc` |
| 46 | য় | য় | `u09af_u09bc` |
| 47 | ৎ | খণ্ড ত | `u09ce` |
| 48 | অং | অনুস্বার | `u0985_u0982` |
| 49 | অঃ | বিসর্গ | `u0985_u0983` |
| 50 | অঁ | চন্দ্রবিন্দু | `u0985_u0981` |

### Arabic (28 letters): `letters/ar/`

| # | Letter | Say | File name |
|---|---|---|---|
| 1 | ا | ألف | `u0627` |
| 2 | ب | باء | `u0628` |
| 3 | ت | تاء | `u062a` |
| 4 | ث | ثاء | `u062b` |
| 5 | ج | جيم | `u062c` |
| 6 | ح | حاء | `u062d` |
| 7 | خ | خاء | `u062e` |
| 8 | د | دال | `u062f` |
| 9 | ذ | ذال | `u0630` |
| 10 | ر | راء | `u0631` |
| 11 | ز | زاي | `u0632` |
| 12 | س | سين | `u0633` |
| 13 | ش | شين | `u0634` |
| 14 | ص | صاد | `u0635` |
| 15 | ض | ضاد | `u0636` |
| 16 | ط | طاء | `u0637` |
| 17 | ظ | ظاء | `u0638` |
| 18 | ع | عين | `u0639` |
| 19 | غ | غين | `u063a` |
| 20 | ف | فاء | `u0641` |
| 21 | ق | قاف | `u0642` |
| 22 | ك | كاف | `u0643` |
| 23 | ل | لام | `u0644` |
| 24 | م | ميم | `u0645` |
| 25 | ن | نون | `u0646` |
| 26 | ه | هاء | `u0647` |
| 27 | و | واو | `u0648` |
| 28 | ي | ياء | `u064a` |

### English: `letters/en/`

English letters work the same way: A is `u0041`, B is `u0042`, and so on to Z, `u005a`.
