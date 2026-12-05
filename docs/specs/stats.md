# Progress and performance stats

The Progress tab (`feature:stats`) shows two kinds of numbers: how the learner is speaking, and how fast this phone runs the engines. Everything is computed on the phone from `files/history/sessions.jsonl`. That file holds one `SessionRecord` per line and keeps the newest 1000.

## How you are speaking

| Stat | How it is computed |
|---|---|
| Sessions, minutes, words | Counts over every saved session. "Minutes of you speaking" adds up the utterance durations. |
| Day streak and best streak | Counted in calendar days in the user's time zone. The current streak still counts if today has no practice yet. |
| This week | Minutes practised on each of the last 7 days, shown as a bar chart. |
| Speaking pace | Words per minute of speaking time. Only sessions with at least 5 words and 2 seconds of speech count. The chart shows the last 20 sessions and shades the comfortable range of 90 to 170 wpm. The change figure compares the average of the last 5 sessions with the 5 before. |
| Filler words | Fillers per 100 words, using the list in `SpeechMetrics` ("um", "uh", "like", "basically", "actually", "matlab", "accha", "you know", "I mean" and others). Up to 3 per 100 counts as the natural range. |
| Understood first time | In scripted sessions, the share of turns matched without a retry. Below it: how many turns were understood first time, after one retry, moved on, or skipped, and how many hints were shown. |
| What you practise | The number of sessions in each scenario category. |
| Personal bests | Longest streak, fastest pace inside the comfortable range, longest session, most words in one session, and fewest filler words. Only sessions of 30 words or more count for fewest filler words. |

## How fast this phone runs

`EngineMeter` measures each timing below during every session and stores it in `EngineMetrics`.

| Timing | Measured from → to | Fast / OK / Slow |
|---|---|---|
| Understanding you, per speech engine | End of speech (speech start + speech duration) → final transcript | ≤500 ms / ≤1.2 s / slower |
| Voice starts speaking | `speak()` is called → playback level first goes above 0.02 | ≤300 ms / ≤800 ms / slower |
| Reply starts, per model | Message is sent → first non-blank token | ≤1 s / ≤2.5 s / slower |
| Reply speed, per model | Words ÷ time from the first token to the end of the reply | ≥6 / ≥3 / fewer words per second |
| Model loads, per model | Duration of `ChatModel.load()` | ≤3 s / ≤8 s / slower |

Each timing shows three numbers:

- the average
- the slowest 10%, which is the nearest-rank 90th percentile
- how many measurements it is based on

Values outside 0 to 60 seconds are treated as measuring errors and dropped. The rating is always written as a word, never shown by colour alone.

The device card shows the phone model, the chip (`Build.SOC_MODEL` on API 31 and later), CPU cores, total and free RAM, the ABI and the Android version. It also shows storage used by models, free storage, and the chosen chat model and speech engine.

## Chart rules

- **Colour:** each chart shows one series, in the theme's primary colour. Grid lines and axis text use neutral colours.
- **Marks:** lines are 2 dp wide. Markers are 8 dp with a ring in the surface colour. Bars have 4 dp rounded tops and start from a zero baseline.
- **Reading values:** tapping or dragging on a chart shows the value. Every chart card can switch to a table.
- **Single values** are shown as stat tiles, not charts.

## Reset

"Reset stats", at the bottom of the tab, deletes the history file after the user confirms. It does not touch anything else.
