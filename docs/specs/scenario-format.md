# Scenario format

A file is `content/scenarios/<category>/<id>.json`. The file name must equal `id`, and the folder must equal `category`.

```json
{
  "id": "order-chai-and-snack",
  "title": "Order chai and a snack",
  "category": "food",
  "difficulty": "easy | medium | hard",
  "estimatedMinutes": 3,
  "description": "Shown in the browser.",
  "hindiHint": "Optional hint in Hindi, shown when Hindi hints are on.",
  "character": { "name": "Priya", "role": "café staff", "voice": "female | male" },
  "start": "greet",
  "turns": [
    {
      "id": "greet",
      "line": "Hi, what would you like to drink?",
      "variants": ["Optional other ways to say the line"],
      "hint": "Shown after a miss and when the learner taps Hint.",
      "expects": [
        {
          "id": "drink",
          "keywords": ["chai", "coffee"],
          "patterns": ["optional regex, matched against normalised text"],
          "examples": ["I would like a masala chai"],
          "slots": [{ "name": "drink", "type": "name | number | time | oneOf", "options": ["for oneOf"] }],
          "next": "size"
        }
      ]
    },
    { "id": "bye", "line": "Thank you!", "end": true }
  ],
  "fallbacks": { "repeat": "…", "hintPrefix": "…", "moveOn": "…" }
}
```

## Matching

Before matching, the text is normalised:

- It is lowercased and contractions are expanded.
- Common synonyms and Hindi words are mapped to English.
- Number words become digits.

Matching then tries three things in order:

1. Any matching `patterns` entry wins.
2. Otherwise, the `keywords` entry with the most hits wins.
3. Otherwise, the closest example wins if its fuzzy similarity is at least 0.5.

## Slots

A slot value fills the matching `{name}` placeholders in later lines. A line with a filled placeholder has no recording, so the system voice speaks it.

## Rules

`ScenarioFilesTest` and `tools/validate_scenarios.py` check these rules:

- **Turns:** Turn ids are unique. The start turn exists. At least one turn has `"end": true`.
- **Replies per turn:** A turn that is not an end turn expects at least one reply. An end turn expects none.
- **Links:** Every `next` points to an existing turn. Every turn can be reached from `start`.
- **Matching rules:** Every reply has keywords, patterns or examples. Every pattern compiles.
- **Placeholders:** Every `{placeholder}` is filled by some reply's slot.

## Audio

Each fixed line has a recording named `<id>.<turnId>.<variantIndex>.opus`, under both `content/audio/female/` and `content/audio/male/`. Generate the recordings with `tools/generate_audio.py`. Missing files fall back to the system voice, so the recordings are optional.
