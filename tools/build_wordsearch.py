#!/usr/bin/env python3
"""Builds app/src/main/assets/wordsearch.json (Word Search levels).

Every level has a theme and 5 or 6 hidden words (spaces removed, 4 to 9 letters). Words come from the
home-screen packs, so they are already checked. Extra hand-made levels can be added in tools/wordsearch.txt:
    English theme|Hindi theme|WORD,WORD,WORD,WORD,WORD
Hand-made levels come first. Add new levels only at the end of the file so existing level numbers never move.
"""
import json, os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
puzzles = json.load(open(os.path.join(ASSETS, "puzzles.json"), encoding="utf-8"))
packs = json.load(open(os.path.join(ASSETS, "packs.json"), encoding="utf-8"))

levels, errors = [], []
extra = os.path.join(ROOT, "tools", "wordsearch.txt")
if os.path.exists(extra):
    for n, line in enumerate(open(extra, encoding="utf-8"), 1):
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        parts = line.split("|")
        if len(parts) != 3:
            errors.append(f"wordsearch.txt line {n}: need 3 fields")
            continue
        words = [w.strip() for w in parts[2].split(",")]
        levels.append({"en": parts[0], "hi": parts[1], "words": words})

by_pack = {}
for p in puzzles:
    w = p["answer"].replace(" ", "")
    if re.fullmatch(r"[A-Z]{4,9}", w):
        lst = by_pack.setdefault(p["pack"], [])
        if w not in lst:
            lst.append(w)

# one list of chunks per pack, then take them round-robin so neighbouring levels differ
chunks = {}
for pk in packs:
    words = by_pack.get(pk["id"], [])
    cs = [words[i:i + 6] for i in range(0, len(words), 6)]
    if cs and len(cs[-1]) < 5:
        if len(cs) > 1:
            cs.pop()
        else:
            cs = []
    chunks[pk["id"]] = [{"en": pk["en"], "hi": pk["hi"], "words": c} for c in cs]
order = [pk["id"] for pk in packs]
i = 0
while any(chunks[k] for k in order):
    for k in order:
        if chunks[k]:
            levels.append(chunks[k].pop(0))

for n, lv in enumerate(levels, 1):
    ws = lv["words"]
    if not 5 <= len(ws) <= 6:
        errors.append(f"level {n}: {len(ws)} words")
    for w in ws:
        if not re.fullmatch(r"[A-Z]{4,9}", w):
            errors.append(f"level {n}: bad word {w!r}")
    if len(set(ws)) != len(ws):
        errors.append(f"level {n}: duplicate word")
if errors:
    print("\n".join(errors))
    sys.exit(1)
json.dump({"levels": levels}, open(os.path.join(ASSETS, "wordsearch.json"), "w", encoding="utf-8"),
          ensure_ascii=False, indent=1)
print(len(levels), "word search levels")
