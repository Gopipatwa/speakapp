# AGENTS.md: rules for anyone (human or AI) changing this repository

Speak Practice is an offline Android app for practising spoken English: scripted conversations,
live chat with a small on-device model, and feedback and stats after every session.
Nothing the user says ever leaves the phone.

## Build without Android Studio

```powershell
. .\env.ps1                      # sets JAVA_HOME, ANDROID_HOME, GRADLE_USER_HOME (all on D:)
.\gradlew.bat :app:assembleDebug # APK in app/build/outputs/apk/debug/
.\gradlew.bat testDebugUnitTest  # all unit tests
.\gradlew.bat ktlintCheck        # style; ktlintFormat fixes most issues
python tools/validate_scenarios.py
```

## Hard rules

1. **Offline first.** The only network calls are model downloads in `data:models`, started by the user.
   No analytics, no crash reporting, no cloud speech or chat APIs.
2. **Module boundaries.** `feature:*` modules never depend on each other. Shared code goes to `core:*`
   (no Android business logic in `core:model`) or `data:*`. The `app` module only wires navigation and DI.
3. **Engines behind interfaces.** Speech-to-text, voices and chat models are used through
   `SpeechToText`, `VoicePlayer` and `ChatModel`, each with a fake for tests and previews.
4. **Logic is plain Kotlin and unit tested.** The scenario engine (`ScenarioSession`, `IntentMatcher`),
   feedback (`FeedbackCalculator`), stats (`StatsCalculator`) and `SpeechMetrics` have no Android
   dependencies. Change them test-first.
5. **Scenarios are data.** Never hard-code dialogue in Kotlin. Add JSON under
   `content/scenarios/<category>/<id>.json`; the file name is the id and the folder is the category.
   `ScenarioFilesTest` and `tools/validate_scenarios.py` must pass.
6. **Saved data stays compatible.** `SessionRecord` is stored as JSON lines. New fields need defaults;
   never rename or remove a field without a migration.
7. **Strings in resources.** User-visible text lives in each module's `res/values/strings.xml`.
   Write for learners: short, plain, friendly English.
8. **Accessibility.** Every icon button has a content description. Charts can switch to a table and
   never use colour alone for meaning. Respect reduced motion (the voice orb already does).
9. **Secrets.** Never commit keystores, passwords or Hugging Face tokens. Release signing reads
   `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` from the environment.
10. **Versions.** All versions live in `gradle/libs.versions.toml`. Build logic lives in
    `build-logic/convention`; modules apply `speak.*` plugins, not third-party plugin ids.

## Where things are

See `README.md` for the module map and `docs/specs/` for the design of each part.
