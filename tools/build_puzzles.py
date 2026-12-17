#!/usr/bin/env python3
"""Builds app/src/main/assets/puzzles.json from tools/puzzles/*.txt (and Hindi clues from tools/puzzles_hi/*.txt).

Two kinds of lines in tools/puzzles/*.txt:

  pack|ANSWER|emoji|clue|category|year     a film with its own clue
  pack|ANSWER                              reuse a film that is already defined (emoji, clue, Hindi clue and all)

Answers use A-Z and single spaces only. The pack id must exist in app/src/main/assets/packs.json.
A film with its own clue may appear only once, except in "variant" packs (dialogues, songs, directors, villains, holi),
which ask about a film in a different way, and in "reuse" packs (star and festival packs), where a film may come back
with a new emoji and a new clue. Every puzzle keeps its own progress. A line with year 0 is ignored.
IDs come from the pack and the title, so never rename a film's answer after release.

Hindi clues: tools/puzzles_hi/*.txt, one per line:  puzzle-id|हिन्दी सुराग
Run from the repo root:  python3 tools/build_puzzles.py
"""
import glob, json, re, sys, collections

packs = json.load(open("app/src/main/assets/packs.json", encoding="utf-8"))
PACK_IDS = {p["id"] for p in packs}
VARIANT = {p["id"] for p in packs if p.get("variant")}
REUSE = {p["id"] for p in packs if p.get("reuse")}   # packs that may repeat a film with a new clue

def slug(answer):
    return answer.lower().replace(" ", "-")

errors = []
items = []          # ("full", pack, answer, emoji, clue, cat, year) or ("ref", pack, answer)
for path in sorted(glob.glob("tools/puzzles/*.txt")):
    for n, line in enumerate(open(path, encoding="utf-8"), 1):
        line = line.rstrip("\n")
        if not line.strip() or line.startswith("#"):
            continue
        parts = [p.strip() for p in line.split("|")]
        where = f"{path}:{n}"
        if len(parts) == 2:
            pack, answer = parts
            kind = "ref"
            rest = ()
        elif len(parts) == 6:
            pack, answer, emoji, clue, cat, year = parts
            if year == "0":
                continue
            kind = "full"
            rest = (emoji, clue, cat, year)
        else:
            errors.append(f"{where}: expected 2 or 6 fields, got {len(parts)}")
            continue
        if pack not in PACK_IDS:
            errors.append(f"{where}: unknown pack {pack!r}")
        if not re.fullmatch(r"[A-Z]+( [A-Z]+)*", answer):
            errors.append(f"{where}: bad answer {answer!r}")
        items.append((kind, pack, answer, where) + rest)

hindi = {}
for path in sorted(glob.glob("tools/puzzles_hi/*.txt")):
    for line in open(path, encoding="utf-8"):
        line = line.rstrip("\n")
        if not line.strip() or line.startswith("#"):
            continue
        pid, _, text = line.partition("|")
        hindi[pid.strip()] = text.strip()

# the first own-clue definition of each film in an ordinary pack is the source for references
source = {}
for it in items:
    kind, pack, answer = it[0], it[1], it[2]
    if kind == "full" and pack not in VARIANT and pack not in REUSE:
        if answer in source:
            errors.append(f"{it[3]}: duplicate {answer} (already in {source[answer][1]}). Use a 2-field reference line instead.")
        else:
            source[answer] = it

out, seen_ids, count = [], {}, collections.Counter()
for it in items:
    kind, pack, answer, where = it[:4]
    pid = f"{pack}-{slug(answer)}"
    if pid in seen_ids:
        errors.append(f"{where}: {pid} appears twice in the same pack")
        continue
    seen_ids[pid] = where
    if kind == "full":
        emoji, clue, cat, year = it[4:]
        src_pid = pid
    else:
        src = source.get(answer)
        if src is None:
            errors.append(f"{where}: reference to {answer} but no ordinary pack defines it")
            continue
        emoji, clue, cat, year = src[4:]
        src_pid = f"{src[1]}-{slug(answer)}"
    entry = {"id": pid, "pack": pack, "answer": answer, "emoji": emoji, "clue": clue, "category": cat, "year": year}
    hi = hindi.get(pid) or hindi.get(src_pid)
    if hi:
        entry["clueHi"] = hi
    out.append(entry)
    count[pack] += 1

if errors:
    print("\n".join(errors))
    sys.exit(1)

ids = {o["id"] for o in out}
unknown = [k for k in hindi if k not in ids]
missing = [o["id"] for o in out if "clueHi" not in o]
empty = [p["id"] for p in packs if count[p["id"]] == 0]

with open("app/src/main/assets/puzzles.json", "w", encoding="utf-8") as f:
    f.write("[\n" + ",\n".join("  " + json.dumps(o, ensure_ascii=False) for o in out) + "\n]\n")

print(len(out), "puzzles")
print(dict(count))
print(f"Hindi clues: {len(out) - len(missing)} of {len(out)}")
if empty:
    print("Packs with no films:", empty)
if unknown:
    print("Hindi ids with no film:", unknown)
    sys.exit(1)
if missing:
    print("Missing Hindi:", missing[:25], "..." if len(missing) > 25 else "")
