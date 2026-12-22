#!/usr/bin/env python3
"""
Adds Tagalog-first entries (Tagalog -> English, no Bikol) to the dictionary from Tagalog Wiktionary
(kaikki.org JSONL extract). Concepts the dictionary already has (same Tagalog word with an overlapping
English meaning) are skipped. Re-running replaces the Tagalog-first rows from the previous run.

Usage: import_tagalog.py <dictionary.tsv> <kaikki.org-dictionary-Tagalog.jsonl>   (rewrites dictionary.tsv)
Examples go in the example_tagalog columns; run import_tagalog_examples.py afterwards to fill the rest.
Wiktionary content is CC BY-SA 4.0; rows carry origin=wiktionary for attribution.
"""
import collections
import json
import re
import sys

from wikt_common import (
    JUNK_GLOSS, POS_MAP, RARE_TAGS, SHOWN_TAGS, SKIP_POS, categorise, clean_text, extract_root,
    norm_word, overlap, strip_accents,
)

TAGALOG_JUNK = re.compile(
    r"Baybayin spelling|abbreviation of|initialism of|clipping of|superseded|ligatured form|"
    r"name of the Latin[- ]?(script )?letter|^(obsolete|archaic|misspelling|eye dialect)",
    re.I,
)
EXTRA_SKIP_POS = {"contraction", "circumfix", "affix", "punct"}
MAX_WORDS = 3


def is_tagalog_first(row):
    return not row.get("bikol", "").strip() and row.get("origin") == "wiktionary"


def main(dict_path, tl_path):
    with open(dict_path, encoding="utf-8") as f:
        lines = f.read().rstrip("\n").split("\n")
    header = lines[0].split("\t")
    rows = [dict(zip(header, l.split("\t"))) for l in lines[1:]]
    kept = [r for r in rows if not is_tagalog_first(r)]

    known = collections.defaultdict(list)  # normalised Tagalog word -> English of rows that already have it
    for r in kept:
        for v in re.split(r"[/,;()]", r["tagalog"]):
            if norm_word(v):
                known[norm_word(v)].append(r["english"])

    stats = collections.Counter()
    added, seen = [], set()
    for line in open(tl_path, encoding="utf-8"):
        e = json.loads(line)
        if e.get("lang_code") != "tl" or e.get("pos") in SKIP_POS | EXTRA_SKIP_POS:
            continue
        word = e["word"]
        if (len(word.split()) > MAX_WORDS or not re.match(r"^[A-Za-zÀ-ÿñÑ' -]+$", word)
                or word.startswith("-") or word.endswith("-") or len(norm_word(word)) < 2):
            stats["skipped: format"] += 1
            continue
        senses = [s for s in e.get("senses", [])
                  if s.get("glosses") and not s.get("form_of") and not s.get("alt_of")
                  and not ({"form-of", "alt-of"} & set(s.get("tags", [])))
                  and not JUNK_GLOSS.search(s["glosses"][-1]) and not TAGALOG_JUNK.search(s["glosses"][-1])]
        if not senses:
            stats["skipped: inflection/spelling/name"] += 1
            continue
        glosses = [clean_text(s["glosses"][-1]) for s in senses][:4]
        key = (norm_word(word), norm_word(glosses[0]))
        if key in seen:
            continue
        seen.add(key)
        if any(overlap(english, g) for english in known.get(norm_word(word), []) for g in glosses):
            stats["skipped: already in dictionary"] += 1
            continue

        canonical = next((f["form"] for f in e.get("forms", []) if "canonical" in f.get("tags", [])), word)
        pos = POS_MAP.get(e.get("pos"), "other")
        english = " / ".join(dict.fromkeys(glosses))
        if len(english) > 160:
            english = english[:157].rsplit(" ", 1)[0] + "…"

        notes = []
        tags = sorted({t for s in senses for t in s.get("tags", [])} & SHOWN_TAGS)
        if tags:
            notes.append("Usage: " + ", ".join(tags) + ".")
        syn = [s["word"] for s in e.get("synonyms", [])][:4]
        if syn:
            notes.append("Synonyms: " + ", ".join(syn) + ".")
        ant = [s["word"] for s in e.get("antonyms", [])][:3]
        if ant:
            notes.append("Opposite: " + ", ".join(ant) + ".")

        ex_tl = ex_en = ""
        for s in senses:
            for ex in s.get("examples", []) or []:
                if ex.get("text") and (ex.get("english") or ex.get("translation")):
                    ex_tl, ex_en = clean_text(ex["text"]), clean_text(ex.get("english") or ex.get("translation"))
                    break
            if ex_tl:
                break

        topics = {t for s in senses for t in s.get("topics", [])}
        added.append({
            "english": english, "bikol": "", "tagalog": clean_text(canonical), "pos": pos,
            "category": categorise(pos, glosses, topics), "note": " ".join(notes),
            "example_tagalog": ex_tl, "example_tagalog_english": ex_en, "origin": "wiktionary",
            "root": extract_root(e), "rare": "1" if all(set(s.get("tags", [])) & RARE_TAGS for s in senses) else "",
        })
        stats["added"] += 1

    added.sort(key=lambda r: strip_accents(r["tagalog"].lower()))
    with open(dict_path, "w", encoding="utf-8") as f:
        f.write("\t".join(header) + "\n")
        for r in kept + added:
            f.write("\t".join(clean_text(r.get(c, "")) for c in header) + "\n")

    print(f"kept {len(kept)} rows, added {len(added)} Tagalog-first rows", file=sys.stderr)
    for k, v in sorted(stats.items()):
        print(f"  {k}: {v}", file=sys.stderr)
    print("  rare:", sum(1 for r in added if r["rare"]), " with root:", sum(1 for r in added if r["root"]), file=sys.stderr)


if __name__ == "__main__":
    main(*sys.argv[1:3])
