#!/usr/bin/env python3
"""Checks every scenario JSON file under content/scenarios. No dependencies beyond Python 3.9+.

Mirrors data/scenarios ScenarioValidator.kt so content writers get the same answers without
Gradle. Exit code is 1 if any file has a problem.

    python tools/validate_scenarios.py              # validate all
    python tools/validate_scenarios.py --audio      # also report missing recorded audio
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCENARIOS = ROOT / "content" / "scenarios"
AUDIO = ROOT / "content" / "audio"
REQUIRED = ["id", "title", "category", "difficulty", "estimatedMinutes", "character", "start", "turns"]
DIFFICULTIES = {"easy", "medium", "hard"}
SLOT_TYPES = {"name", "number", "time", "oneOf"}
PLACEHOLDER = re.compile(r"\{(\w+)}")


def spoken_forms(turn: dict) -> list[str]:
    return [turn.get("line", "")] + list(turn.get("variants", []))


def validate(path: Path) -> list[str]:
    try:
        s = json.loads(path.read_text(encoding="utf-8"))
    except json.JSONDecodeError as e:
        return [f"not valid JSON: {e}"]
    problems: list[str] = []
    for key in REQUIRED:
        if key not in s:
            problems.append(f"missing field '{key}'")
    if problems:
        return problems
    if s["id"] != path.stem:
        problems.append(f"id '{s['id']}' should match the file name '{path.stem}'")
    if s["category"] != path.parent.name:
        problems.append(f"category '{s['category']}' should match the folder '{path.parent.name}'")
    if s["difficulty"] not in DIFFICULTIES:
        problems.append(f"difficulty must be one of {sorted(DIFFICULTIES)}")

    turns = s["turns"]
    ids = [t.get("id") for t in turns]
    by_id = {t.get("id"): t for t in turns}
    for dup in sorted({i for i in ids if ids.count(i) > 1}):
        problems.append(f"duplicate turn id '{dup}'")
    if s["start"] not in by_id:
        problems.append(f"start turn '{s['start']}' does not exist")
    if not any(t.get("end") for t in turns):
        problems.append('no turn has "end": true')

    slots = {sl["name"] for t in turns for e in t.get("expects", []) for sl in e.get("slots", [])}
    for t in turns:
        tid = t.get("id")
        expects = t.get("expects", [])
        if not t.get("line"):
            problems.append(f"turn '{tid}' has no line")
        if not t.get("end") and not expects:
            problems.append(f"turn '{tid}' is not an end turn but expects no reply")
        if t.get("end") and expects:
            problems.append(f"end turn '{tid}' should not expect replies")
        for e in expects:
            eid = e.get("id")
            if e.get("next") not in by_id:
                problems.append(f"turn '{tid}' intent '{eid}' points to missing turn '{e.get('next')}'")
            if not (e.get("keywords") or e.get("patterns") or e.get("examples")):
                problems.append(f"turn '{tid}' intent '{eid}' has no keywords, patterns or examples")
            for p in e.get("patterns", []):
                try:
                    re.compile(p)
                except re.error:
                    problems.append(f"turn '{tid}' has invalid pattern '{p}'")
            for sl in e.get("slots", []):
                if sl.get("type") not in SLOT_TYPES:
                    problems.append(f"turn '{tid}' slot '{sl.get('name')}' has unknown type '{sl.get('type')}'")
                if sl.get("type") == "oneOf" and not sl.get("options"):
                    problems.append(f"turn '{tid}' slot '{sl.get('name')}' is oneOf but has no options")
        for name in sorted({m for f in spoken_forms(t) for m in PLACEHOLDER.findall(f)} - slots):
            problems.append(f"turn '{tid}' uses {{{name}}} but no reply fills that slot")

    reachable: set[str] = set()
    stack = [s["start"]]
    while stack:
        i = stack.pop()
        if i in reachable or i not in by_id:
            continue
        reachable.add(i)
        stack.extend(e.get("next") for e in by_id[i].get("expects", []))
    for i in ids:
        if i not in reachable:
            problems.append(f"turn '{i}' can never be reached")
    return problems


def missing_audio(path: Path) -> list[str]:
    """Lines without placeholders should have recorded audio for both voices."""
    s = json.loads(path.read_text(encoding="utf-8"))
    missing = []
    for t in s["turns"]:
        for n, form in enumerate(spoken_forms(t)):
            if PLACEHOLDER.search(form):
                continue  # filled at runtime, spoken by the system voice
            for voice in ("female", "male"):
                f = AUDIO / voice / f"{s['id']}.{t['id']}.{n}.opus"
                if not f.exists():
                    missing.append(str(f.relative_to(ROOT)))
    return missing


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--audio", action="store_true", help="also list lines with no recorded audio (warning only)")
    args = parser.parse_args()

    files = sorted(SCENARIOS.glob("*/*.json"))
    if not files:
        print(f"No scenario files found under {SCENARIOS}", file=sys.stderr)
        return 1
    failed = 0
    seen: dict[str, Path] = {}
    for f in files:
        problems = validate(f)
        sid = f.stem
        if sid in seen:
            problems.append(f"id also used by {seen[sid].relative_to(ROOT)}")
        seen[sid] = f
        rel = f.relative_to(ROOT)
        if problems:
            failed += 1
            print(f"FAIL {rel}")
            for p in problems:
                print(f"     - {p}")
        else:
            print(f"ok   {rel}")
        if args.audio and not problems:
            gaps = missing_audio(f)
            if gaps:
                print(f"     warning: {len(gaps)} audio files missing (system voice will be used)")
    print(f"\n{len(files) - failed}/{len(files)} scenarios valid")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
