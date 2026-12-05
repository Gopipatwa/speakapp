#!/usr/bin/env python3
"""Records every fixed scenario line with Indic Parler-TTS, in an Indian English female and male voice.

Writes content/audio/<female|male>/<scenarioId>.<turnId>.<index>.opus, the names the app looks up.
Lines with {slot} placeholders are skipped: the app speaks those with the system voice.
Existing files are kept unless --force is given, so re-runs only record new lines.

Run on a computer with a GPU if you can (CPU works, slowly). Needs ffmpeg on PATH.

    python -m venv .venv-audio
    .venv-audio\\Scripts\\activate            (Windows)   or   source .venv-audio/bin/activate
    pip install torch soundfile git+https://github.com/huggingface/parler-tts.git
    python tools/generate_audio.py --scenario order-chai-and-snack
    python tools/generate_audio.py                       # everything

Model: ai4bharat/indic-parler-tts (Apache-2.0). Check its model card for current terms.
"""
from __future__ import annotations

import argparse
import json
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCENARIOS = ROOT / "content" / "scenarios"
AUDIO = ROOT / "content" / "audio"
MODEL = "ai4bharat/indic-parler-tts"
PLACEHOLDER = re.compile(r"\{(\w+)}")

# Speaker names come from the Indic Parler-TTS model card (English speakers).
VOICES = {
    "female": "Mary speaks in a warm, friendly Indian English accent at a moderate, clear pace. "
    "The recording is very clear with no background noise.",
    "male": "Thoma speaks in a calm, friendly Indian English accent at a moderate, clear pace. "
    "The recording is very clear with no background noise.",
}


def lines(scenario_filter: str | None):
    for path in sorted(SCENARIOS.glob("*/*.json")):
        s = json.loads(path.read_text(encoding="utf-8"))
        if scenario_filter and s["id"] != scenario_filter:
            continue
        for t in s["turns"]:
            for n, text in enumerate([t["line"], *t.get("variants", [])]):
                if not PLACEHOLDER.search(text):
                    yield f"{s['id']}.{t['id']}.{n}", text


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--scenario", help="only this scenario id")
    parser.add_argument("--voice", choices=sorted(VOICES), help="only this voice")
    parser.add_argument("--force", action="store_true", help="re-record files that already exist")
    parser.add_argument("--bitrate", default="24k", help="Opus bitrate (default 24k: small and clear for speech)")
    args = parser.parse_args()

    if not shutil.which("ffmpeg"):
        print("ffmpeg is required to write Opus files. Install it and put it on PATH.", file=sys.stderr)
        return 1

    todo = [
        (voice, line_id, text)
        for voice in ([args.voice] if args.voice else VOICES)
        for line_id, text in lines(args.scenario)
        if args.force or not (AUDIO / voice / f"{line_id}.opus").exists()
    ]
    if not todo:
        print("Nothing to record: every line already has audio.")
        return 0
    print(f"Recording {len(todo)} lines…")

    # Imported late so --help and the "nothing to do" path work without the heavy packages.
    import soundfile as sf
    import torch
    from parler_tts import ParlerTTSForConditionalGeneration
    from transformers import AutoTokenizer

    device = "cuda" if torch.cuda.is_available() else "cpu"
    model = ParlerTTSForConditionalGeneration.from_pretrained(MODEL).to(device)
    tokenizer = AutoTokenizer.from_pretrained(MODEL)
    description_tokenizer = AutoTokenizer.from_pretrained(model.config.text_encoder._name_or_path)

    with tempfile.TemporaryDirectory() as tmp:
        for i, (voice, line_id, text) in enumerate(todo, 1):
            desc = description_tokenizer(VOICES[voice], return_tensors="pt").to(device)
            prompt = tokenizer(text, return_tensors="pt").to(device)
            with torch.no_grad():
                audio = model.generate(
                    input_ids=desc.input_ids,
                    attention_mask=desc.attention_mask,
                    prompt_input_ids=prompt.input_ids,
                    prompt_attention_mask=prompt.attention_mask,
                )
            wav = Path(tmp) / f"{line_id}.wav"
            sf.write(wav, audio.cpu().numpy().squeeze(), model.config.sampling_rate)
            out = AUDIO / voice / f"{line_id}.opus"
            out.parent.mkdir(parents=True, exist_ok=True)
            subprocess.run(
                ["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav), "-ac", "1", "-ar", "24000",
                 "-c:a", "libopus", "-b:a", args.bitrate, "-application", "voip", str(out)],
                check=True,
            )
            print(f"[{i}/{len(todo)}] {voice}/{out.name}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
