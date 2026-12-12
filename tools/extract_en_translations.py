#!/usr/bin/env python3
"""Streams the English kaikki.org JSONL on stdin; keeps only Tagalog and Central Bikol translations."""
import sys, json
# Reads English kaikki JSONL from stdin; writes compact records with Tagalog / Central Bikol translations.
out = open(sys.argv[1], "w")
for line in sys.stdin:
    if '"tl"' not in line and '"bcl"' not in line:
        continue
    e = json.loads(line)
    if e.get("lang_code") != "en":
        continue
    tr = []
    for t in e.get("translations", []) or []:
        if t.get("code") in ("tl", "bcl") and t.get("word"):
            tr.append([t["code"], t["word"], t.get("sense", ""), t.get("roman", "")])
    for s in e.get("senses", []) or []:
        for t in s.get("translations", []) or []:
            if t.get("code") in ("tl", "bcl") and t.get("word"):
                tr.append([t["code"], t["word"], t.get("sense", "") or (s.get("glosses") or [""])[0], ""])
    if tr:
        out.write(json.dumps({"w": e["word"], "pos": e.get("pos"), "tr": tr}, ensure_ascii=False) + "\n")
