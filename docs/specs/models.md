# Models

The model catalog is `content/models.json`. Each entry lists:

- id, kind (CHAT, STT, VAD or VOICE) and engine
- size, minimum RAM and speed tier
- files, each with a URL, a SHA-256 and an archive type
- licence
- whether a Hugging Face token is needed

| Kind | Default | Notes |
|---|---|---|
| Chat | Qwen3.5 0.8B (LiteRT-LM) | Downloads without a token because it is not gated. Gemma 3 270M and 1B are gated and need a Hugging Face token. Gemma 4 E2B is for phones with 6 GB of RAM or more. |
| Speech-to-text | Moonshine tiny (English) | Whisper tiny is the alternative. Until one is downloaded, the app uses the Android on-device recogniser. |
| VAD | Silero | Until it is downloaded, the app uses an energy-based detector. |
| Voices | System en-IN voice | Piper voices are optional. There is no Indian English Piper voice yet. |

Downloads resume if they are interrupted (HTTP Range) and are checked against their SHA-256. Archives are unpacked with a guard against path traversal. Users can also import a model from a file.

`DeviceInfo.recommendFor()` suggests the largest model that needs no token and fits the phone's RAM. The Models screen runs a speed test that measures time to the first word and words per second. Timings from real sessions appear on the Progress tab.
