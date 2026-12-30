#!/usr/bin/env python3
"""Builds app/src/main/assets/crossword.json (Crossword levels).

Words and clues come from the home-screen puzzles (so they are already checked): the answer with spaces
removed (4 to 9 letters) and the English and Hindi clue. Each level takes the films of one pack and lets a
random search fit 7 to 9 of them into a small crossing grid. Every grid is verified before it is written.
Levels are numbered in file order, so only ever add levels at the end (re-running with the same inputs gives
the same file because the search is seeded).
"""
import json, os, random, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
MAXSIDE = 10
MINWORDS, MAXWORDS = 7, 9

puzzles = json.load(open(os.path.join(ASSETS, "puzzles.json"), encoding="utf-8"))
packs = json.load(open(os.path.join(ASSETS, "packs.json"), encoding="utf-8"))


def usable(p):
    w = p["answer"].replace(" ", "")
    if not re.fullmatch(r"[A-Z]{4,9}", w) or not p.get("clueHi"):
        return None
    c = p["clue"].upper()
    if any(x in c for x in p["answer"].split() if len(x) >= 4):
        return None  # the clue gives the answer away
    return w


def can_place(grid, dirs, word, r, c, d):
    dr, dc = (0, 1) if d == "A" else (1, 0)
    if (r - dr, c - dc) in grid or (r + dr * len(word), c + dc * len(word)) in grid:
        return -1
    cross = 0
    for i, ch in enumerate(word):
        p = (r + dr * i, c + dc * i)
        if p in grid:
            if grid[p] != ch or d in dirs[p]:
                return -1
            cross += 1
        else:
            if d == "A" and ((p[0] - 1, p[1]) in grid or (p[0] + 1, p[1]) in grid):
                return -1
            if d == "D" and ((p[0], p[1] - 1) in grid or (p[0], p[1] + 1) in grid):
                return -1
    return cross


def put(grid, dirs, word, r, c, d):
    dr, dc = (0, 1) if d == "A" else (1, 0)
    for i, ch in enumerate(word):
        p = (r + dr * i, c + dc * i)
        grid[p] = ch
        dirs.setdefault(p, set()).add(d)


def bbox(grid):
    rs = [p[0] for p in grid]
    cs = [p[1] for p in grid]
    return min(rs), max(rs), min(cs), max(cs)


def attempt(words, rnd):
    order = words[:]
    rnd.shuffle(order)
    order.sort(key=lambda w: -len(w) + rnd.random() * 3)
    grid, dirs, placed = {}, {}, []
    first = order[0]
    put(grid, dirs, first, 0, 0, "A")
    placed.append((first, 0, 0, "A"))
    for w in order[1:]:
        if len(placed) >= MAXWORDS:
            break
        options = []
        for pw, pr, pc, pd in placed:
            d = "D" if pd == "A" else "A"
            for i, ch in enumerate(pw):
                for j, ch2 in enumerate(w):
                    if ch != ch2:
                        continue
                    if pd == "A":
                        r, c = pr - j, pc + i
                    else:
                        r, c = pr + i, pc - j
                    x = can_place(grid, dirs, w, r, c, d)
                    if x >= 1:
                        g2 = dict(grid)
                        put(g2, {}, w, r, c, d)
                        r0, r1, c0, c1 = bbox(g2)
                        if r1 - r0 < MAXSIDE and c1 - c0 < MAXSIDE:
                            options.append((x, (r1 - r0 + 1) * (c1 - c0 + 1), r, c, d))
        if options:
            options.sort(key=lambda o: (-o[0], o[1] + rnd.random() * 8))
            _, _, r, c, d = options[rnd.randrange(min(3, len(options)))]
            put(grid, dirs, w, r, c, d)
            placed.append((w, r, c, d))
    return grid, placed


def verify(grid, placed):
    """Every run of two or more letters must be exactly one placed word, and the grid must be connected."""
    runs = set()
    for (r, c) in grid:
        if (r, c - 1) not in grid and (r, c + 1) in grid:
            w, k = "", c
            while (r, k) in grid:
                w += grid[(r, k)]
                k += 1
            runs.add((w, r, c, "A"))
        if (r - 1, c) not in grid and (r + 1, c) in grid:
            w, k = "", r
            while (k, c) in grid:
                w += grid[(k, c)]
                k += 1
            runs.add((w, r, c, "D"))
    if runs != set(placed):
        return False
    seen, stack = set(), [next(iter(grid))]
    while stack:
        p = stack.pop()
        if p in seen:
            continue
        seen.add(p)
        for q in ((p[0] + 1, p[1]), (p[0] - 1, p[1]), (p[0], p[1] + 1), (p[0], p[1] - 1)):
            if q in grid and q not in seen:
                stack.append(q)
    return len(seen) == len(grid)


def build_level(pool, seed):
    rnd = random.Random(seed)
    words = [p[0] for p in pool]
    best = None
    for _ in range(1500):
        grid, placed = attempt(words, rnd)
        if len(placed) >= MINWORDS and verify(grid, placed):
            if best is None or len(placed) > len(best[1]) or (
                    len(placed) == len(best[1]) and len(grid) < len(best[0])):
                best = (grid, placed)
            if len(placed) >= MAXWORDS and len(grid) <= 45:
                break
    return best


by_pack = {}
for p in puzzles:
    w = usable(p)
    if w and all(w != x[0] for x in by_pack.get(p["pack"], [])):
        by_pack.setdefault(p["pack"], []).append((w, p["clue"], p["clueHi"]))

chunks = {}
for pk in packs:
    words = by_pack.get(pk["id"], [])
    cs = [words[i:i + 9] for i in range(0, len(words), 9)]
    if cs and len(cs[-1]) < 8:
        if len(cs) > 1:
            last = cs.pop()
            cs[-1] = cs[-1] + last
        else:
            cs = []
    chunks[pk["id"]] = [(pk, c) for c in cs]

levels, skipped = [], 0
seed = 0
while any(chunks.values()):
    for pk in packs:
        if not chunks[pk["id"]]:
            continue
        pack, pool = chunks[pk["id"]].pop(0)
        seed += 1
        res = build_level(pool, seed)
        if not res:
            skipped += 1
            continue
        grid, placed = res
        r0, r1, c0, c1 = bbox(grid)
        info = {p[0]: p for p in pool}
        entries = sorted(((r - r0, c - c0, d, w) for w, r, c, d in placed), key=lambda e: (e[0], e[1], e[2]))
        # numbers: cells that start a word, numbered in reading order
        starts = sorted({(e[0], e[1]) for e in entries})
        num = {s: i + 1 for i, s in enumerate(starts)}
        words = []
        for r, c, d, w in entries:
            words.append({"n": num[(r, c)], "dir": d, "r": r, "c": c, "a": w,
                          "clue": info[w][1], "clueHi": info[w][2]})
        levels.append({"en": pack["en"], "hi": pack["hi"], "rows": r1 - r0 + 1, "cols": c1 - c0 + 1,
                       "words": words})

if not levels:
    print("no levels")
    sys.exit(1)
json.dump({"levels": levels}, open(os.path.join(ASSETS, "crossword.json"), "w", encoding="utf-8"),
          ensure_ascii=False, indent=1)
print(len(levels), "crossword levels,", skipped, "skipped; words per level",
      sorted({len(l["words"]) for l in levels}), "max size",
      max(max(l["rows"], l["cols"]) for l in levels))
