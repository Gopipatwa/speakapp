# Speak Practice

An offline Android app for practising spoken English, made for Indian learners.

- **Scenarios.** You talk through short, real-life conversations: ordering chai, booking a table, a train ticket, a doctor visit, a job interview. Each one is a JSON graph of turns, and the app understands many ways of answering.
- **Just talk.** You chat freely with a small language model that runs on the phone (LiteRT-LM).
- **Feedback** after every session: your pace, filler words, the phrases you used and the ones you missed, and one thing to try next time.
- **Progress stats.** These cover your streak, minutes per day, a pace trend with the comfortable range shaded, filler words per 100 words, and how often you were understood first time. They also show how fast this phone runs each engine: speech recognition delay, how long the voice takes to start, the model's time to its first word and words per second, and model load time. The Progress tab also lists phone details (chip, cores, RAM, storage used by models).
- Speech recognition uses Moonshine or Whisper through sherpa-onnx, with Silero VAD. The Android on-device recogniser is the fallback. Voices are pre-recorded Opus files, the system's en-IN voice, or Piper.
- **No internet needed after setup.** Nothing you say leaves the phone.

## Build it without Android Studio (Windows)

This machine has everything installed on `D:\android-toolchain`: JDK 25, Gradle 9.9.3, the Android SDK (platform 37.2, build-tools 37.0.0) and the Gradle cache.

```powershell
cd D:\speakapp
. .\env.ps1
.\gradlew.bat :app:assembleDebug
```

The APK is written to `app\build\outputs\apk\debug\app-debug.apk`. To install it on a phone with USB debugging turned on:

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Other tasks:

| Task | Command |
|---|---|
| Unit tests | `.\gradlew.bat testDebugUnitTest` |
| Style check / fix | `.\gradlew.bat ktlintCheck` / `.\gradlew.bat ktlintFormat` |
| Check scenario files | `python tools\validate_scenarios.py` (add `--audio` to list missing recordings) |
| Record scenario audio | `python tools\generate_audio.py` (see the script's header) |
| Signed release | set `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, then `.\gradlew.bat :app:bundleRelease` |

### Setting it up on another machine

1. Install JDK 25 and the Android command-line tools. Then run `sdkmanager "platforms/android-37.2" "build-tools/37.0.0" "platform-tools"`.
2. Create `local.properties` with `sdk.dir=<path to the SDK>`, or set `ANDROID_HOME`.
3. Run `./gradlew :app:assembleDebug`. On the first build, `settings.gradle.kts` downloads the sherpa-onnx AAR into `third_party/maven/` and checks its SHA-256.

On Linux or macOS, mark the wrapper as executable before you push. The CI runs on Linux:

```
git update-index --chmod=+x gradlew
```

## Modules

| Module | What it does |
|---|---|
| `app` | Activity, navigation (bottom bar on phones, rail on tablets), DI root, Bluetooth headset prompt |
| `core:model` | Plain Kotlin data: scenarios, model catalog, settings, session records, `SpeechMetrics`, `EngineMeter` |
| `core:design` | Material 3 Expressive theme, the breathing voice orb, buttons, progress, icons |
| `core:audio` | Microphone at 16 kHz, playback, voice activity detection (Silero or energy-based) |
| `core:stt` | Speech-to-text: Moonshine or Whisper via sherpa-onnx, and the Android recogniser |
| `core:tts` | Voices: pre-recorded Opus, the system en-IN voice, Piper |
| `core:llm` | Chat model on LiteRT-LM, prompts, sentence splitting for streaming speech |
| `core:permissions` | Asking for the mic, notifications and Bluetooth in context, with a reason card |
| `data:scenarios` | Loads and validates scenario JSON |
| `data:settings` | Settings (DataStore), streak, and session history (JSON lines on the phone) |
| `data:models` | Model catalog, download with resume and checksum check, import from a file, device info |
| `feature:onboarding` | First run: welcome, permissions, voice choice, model downloads |
| `feature:home` | Streak card, practice choices, scenario browser (list and detail on wide screens) |
| `feature:scripted` | Scenario engine and screen: speak, listen, match, hint, retry, move on |
| `feature:live` | Free conversation with the on-device model |
| `feature:feedback` | The summary after a session |
| `feature:stats` | The Progress tab: speaking trends and engine performance |
| `feature:models` | Download, import, choose and speed-test models |
| `feature:settings` | Voice, speed, speech engine, reminders, Hugging Face token |

Content lives in `content/`: `scenarios/<category>/*.json`, `audio/<female|male>/*.opus` and `models.json`. It is packaged as app assets.

Design notes are in [`docs/specs`](docs/specs). The repository rules are in [`AGENTS.md`](AGENTS.md).
