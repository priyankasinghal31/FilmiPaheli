#!/usr/bin/env python3
"""Builds app/src/main/assets/trail.json from tools/trail.txt. Run from the repo root: python3 tools/build_trail.py"""
import json, re, sys

zones, levels, errors = [], [], []
zone_ids = set()
for n, line in enumerate(open("tools/trail.txt", encoding="utf-8"), 1):
    line = line.rstrip("\n")
    if not line.strip() or line.startswith("#"):
        continue
    parts = [p.strip() for p in line.split("|")]
    if line.startswith("@zone"):
        if len(parts) != 7:
            errors.append(f"line {n}: a zone needs 7 fields")
            continue
        _, zid, en, hi, top, bottom, path = parts
        for c in (top, bottom, path):
            if not re.fullmatch(r"#[0-9A-Fa-f]{6}", c):
                errors.append(f"line {n}: bad colour {c}")
        zones.append({"id": zid, "en": en, "hi": hi, "top": top, "bottom": bottom, "path": path})
        zone_ids.add(zid)
        continue
    if len(parts) != 7:
        errors.append(f"line {n}: a level needs 7 fields, got {len(parts)}")
        continue
    zone, typ, answer, emoji, en, hi, source = parts
    if zone not in zone_ids:
        errors.append(f"line {n}: unknown zone {zone}")
    if not re.fullmatch(r"[A-Z]+( [A-Z]+)*", answer):
        errors.append(f"line {n}: bad answer {answer!r}")
    if len(emoji) == 0 or not en or not hi:
        errors.append(f"line {n}: empty emoji or clue")
    levels.append({"zone": zone, "type": typ, "answer": answer, "emoji": emoji, "clue": en, "clueHi": hi, "source": source})

if errors:
    print("\n".join(errors))
    sys.exit(1)

# a zone's levels must be next to each other, so the trail can draw one background per zone
order = [l["zone"] for l in levels]
for z in zone_ids:
    idx = [i for i, v in enumerate(order) if v == z]
    if idx and idx != list(range(idx[0], idx[-1] + 1)):
        sys.exit(f"zone {z} is not in one block")

with open("app/src/main/assets/trail.json", "w", encoding="utf-8") as f:
    f.write(json.dumps({"zones": zones, "levels": levels}, ensure_ascii=False, indent=1) + "\n")
print(len(levels), "levels in", len(zones), "zones")
