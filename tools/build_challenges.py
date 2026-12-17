#!/usr/bin/env python3
"""Builds app/src/main/assets/challenge.json: the film pool and the daily challenge schedule.

pool   A list of puzzle ids, one per film, taken from free ordinary packs. The pool only ever grows:
       new films are added at the end and nothing is reordered or removed, because friend challenge
       codes and the daily schedule refer to films by their position in this list.
daily  For each challenge day, five pool positions.

Run from the repo root after changing films:  python3 tools/build_challenges.py
It keeps every existing day and only adds new days (400 days ahead).
Challenge days change at 11:00 UTC, the same time Google Play Games resets its daily leaderboard.
"""
import json, random, datetime, sys

PUZZLES = json.load(open("app/src/main/assets/puzzles.json", encoding="utf-8"))
PACKS = {p["id"]: p for p in json.load(open("app/src/main/assets/packs.json", encoding="utf-8"))}
PATH = "app/src/main/assets/challenge.json"
DAYS_AHEAD = 400
FILMS_PER_DAY = 5
MAX_POOL = 2047          # positions must fit in 11 bits (see ChallengeCode.java)

try:
    data = json.load(open(PATH, encoding="utf-8"))
except FileNotFoundError:
    data = {"pool": [], "daily": {}}

pool = data["pool"]
known_ids = {p["id"] for p in PUZZLES}
for pid in pool:
    if pid not in known_ids:
        sys.exit(f"Pool id {pid} no longer exists. Never rename or remove a film that is in the pool.")

in_pool_answers = {next(p["answer"] for p in PUZZLES if p["id"] == pid) for pid in pool}
for p in PUZZLES:
    pack = PACKS.get(p["pack"])
    if not pack or pack.get("variant") or pack.get("cost", 0) > 0:
        continue
    if p["answer"] in in_pool_answers:
        continue
    pool.append(p["id"])
    in_pool_answers.add(p["answer"])

if len(pool) > MAX_POOL:
    sys.exit(f"Pool has {len(pool)} films, more than {MAX_POOL}. The code format needs widening.")
if len(pool) < 400:
    sys.exit("Pool must have at least 400 films (the app's fallback schedule uses the first 400).")

def challenge_day(now_utc):
    return (now_utc - datetime.timedelta(hours=11)).date()

today = challenge_day(datetime.datetime.now(datetime.timezone.utc))
daily = data["daily"]
added = 0
for n in range(DAYS_AHEAD):
    day = (today + datetime.timedelta(days=n)).isoformat()
    if day in daily:
        continue
    recent = set()
    for back in range(1, 41):
        prev = (today + datetime.timedelta(days=n - back)).isoformat()
        recent.update(daily.get(prev, []))
    candidates = [i for i in range(len(pool)) if i not in recent] or list(range(len(pool)))
    daily[day] = sorted(random.Random(day).sample(candidates, FILMS_PER_DAY))
    added += 1

data["daily"] = dict(sorted(daily.items()))
with open(PATH, "w", encoding="utf-8") as f:
    json.dump(data, f, ensure_ascii=False, separators=(",", ":"))
print(f"pool: {len(pool)} films, daily schedule: {len(daily)} days ({added} added), first day {min(daily)}, last day {max(daily)}")
