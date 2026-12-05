# `:core:audio`: Audio in and out

`MicrophoneSource` delivers 16 kHz mono frames. `AudioPlayback` plays PCM and Opus assets and reports the playback level. Voice activity detection uses Silero (sherpa-onnx) or a simple energy-based fallback.
