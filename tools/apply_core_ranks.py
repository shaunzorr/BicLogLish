#!/usr/bin/env python3
"""Adds a `core` rank column to the dictionary from data/core_words.tsv.

Usage: apply_core_ranks.py <dictionary.tsv> <core_words.tsv>   (rewrites dictionary.tsv in place)

Each core line is `bikol<TAB>english hint`. The matching entry is the one whose Bikol (any variant)
equals the word and whose English contains the hint as a whole word. Hand-curated, common,
non-derived entries win ties. Lines that match nothing are reported and skipped.

After the explicit list, the remaining hand-curated entries (everyday words written for this app)
are ranked by topic, most useful topics first.
"""
import re
import sys
import unicodedata


CURATED_TOPIC_ORDER = [
    "basics", "phrases", "questions", "pronouns", "numbers", "words", "verbs", "describing", "time",
    "people", "food", "body", "feelings", "home", "places", "nature", "animals", "colors", "culture",
]


def norm(text):
    text = unicodedata.normalize("NFD", text.lower())
    text = "".join(c for c in text if unicodedata.category(c) != "Mn")
    return re.sub(r"[^a-z0-9]+", " ", text).strip()


def variants(text):
    return {norm(v) for v in re.split(r"[/,;()]", text) if norm(v)}


def main(dict_path, core_path):
    with open(dict_path, encoding="utf-8") as f:
        lines = f.read().rstrip("\n").split("\n")
    header = lines[0].split("\t")
    if "core" not in header:
        header.append("core")
    rows = [dict(zip(header, l.split("\t"))) for l in lines[1:]]
    for r in rows:
        r["core"] = ""

    by_bikol = {}
    for i, r in enumerate(rows):
        for v in variants(r["bikol"]):
            by_bikol.setdefault(v, []).append(i)

    rank, missing, seen = 0, [], set()
    with open(core_path, encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if not line or line.startswith("#") or line.startswith("bikol\t"):
                continue
            word, hint = (line.split("\t") + [""])[:2]
            pattern = re.compile(r"\b" + re.escape(norm(hint)) + r"\b") if hint else None
            candidates = [
                i for i in by_bikol.get(norm(word), [])
                if i not in seen and (pattern is None or pattern.search(norm(rows[i]["english"])))
            ]
            if not candidates:
                missing.append(line)
                continue
            best = min(candidates, key=lambda i: (rows[i]["origin"] != "", rows[i]["rare"] != "", rows[i]["root"] != "", i))
            seen.add(best)
            rank += 1
            rows[best]["core"] = str(rank)

    explicit = rank
    topic_order = {t: n for n, t in enumerate(CURATED_TOPIC_ORDER)}
    rest = [i for i, r in enumerate(rows) if i not in seen and r["origin"] == "" and not r["root"] and not r["rare"]]
    rest.sort(key=lambda i: (topic_order.get(rows[i]["category"], len(topic_order)), i))
    for i in rest:
        rank += 1
        rows[i]["core"] = str(rank)
    print(f"{explicit} from the core list, {rank - explicit} curated by topic", file=sys.stderr)

    with open(dict_path, "w", encoding="utf-8") as f:
        f.write("\t".join(header) + "\n")
        for r in rows:
            f.write("\t".join(r.get(c, "") for c in header) + "\n")
    print(f"ranked {rank} entries; {len(missing)} core lines matched nothing", file=sys.stderr)
    for m in missing:
        print("  MISSING " + m.replace("\t", "  ~ "), file=sys.stderr)


if __name__ == "__main__":
    main(*sys.argv[1:3])
