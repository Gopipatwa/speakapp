# Architecture

## Layers

```
app ──> feature:* ──> data:*  ──> core:model
                 └──> core:*  ──> core:model
```

- **`feature:*`** modules each hold one screen area: a ViewModel, the Compose UI and the plain-Kotlin logic behind them. They never depend on each other; `app` connects them through navigation callbacks.
- **`data:*`** owns storage and loading: DataStore settings, the session history file, scenario assets and model files.
- **`core:*`** owns the engines and shared UI. Each engine is an interface with a real and a fake implementation.
- **DI and navigation:** DI is Hilt. Navigation is type-safe Navigation Compose with `@Serializable` routes.

## Practice loop (scripted)

1. `ScenarioSession` returns the character's line. Its audio id is `<scenario>.<turn>.<variant>`.
2. `PrerecordedVoicePlayer` plays `audio/<gender>/<id>.opus`. If the file is missing, or the line has slot values filled in, it uses the system voice instead.
3. `SpeechToText.listenOnce()` emits Level, Partial and SpeechStarted events, then Final or NoSpeech.
4. `IntentMatcher` tries regex patterns, then keywords, then fuzzy matching against the examples. The first miss gives a retry with a hint; the second moves on politely.
5. At the end, `SessionRepository.finish()` saves the `SessionRecord` to history and opens Feedback. The record includes `TurnStats` and `EngineMetrics`.

## Live chat loop

The model's streamed reply goes through `SentenceSplitter`. Each finished sentence goes into a channel. The voice speaks it while the next sentence is being written. Tapping the orb interrupts the reply.

## Threads

Engines run on `Dispatchers.Default` or `IO`, behind suspend functions or Flows. ViewModels collect on the main thread. `EngineMeter` is only used from the ViewModel's scope.
