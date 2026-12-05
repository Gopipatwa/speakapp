# `:core:tts`: Voices

`VoicePlayer` has three implementations: pre-recorded Opus lines (`audio/<gender>/<id>.opus`), the system en-IN voice, and Piper through sherpa-onnx. `VoicePlayerFactory` chooses the voice for scripted lines, live chat and samples.
