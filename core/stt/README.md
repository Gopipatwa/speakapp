# `:core:stt`: Speech to text

`SpeechToText` emits a flow of Level, SpeechStarted, Partial and Final events. The implementations are Moonshine and Whisper through sherpa-onnx, and the Android on-device recogniser. `SpeechToTextProvider` picks the engine from Settings and falls back when a model is missing. `FakeSpeechToText` is for tests.
