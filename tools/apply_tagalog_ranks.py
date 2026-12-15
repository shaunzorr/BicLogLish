#!/usr/bin/env python3
"""
Adds a `core_tl` rank column (Tagalog core vocabulary, most frequent first) to the dictionary.

Usage: apply_tagalog_ranks.py <dictionary.tsv> <kaikki Tagalog.jsonl> <data/tagalog_frequency.txt> <data/tagalog_core_senses.tsv> [limit]

Frequencies come from the OpenSubtitles Tagalog word list (hermitdave/FrequencyWords, CC BY-SA 4.0).
Inflected forms and contractions count toward their lemma (kumain, kinain -> kain; yan -> iyan),
using Wiktionary's form-of data, and linker forms (akong, isang) toward their base word.
Each lemma ranks the single best row: a sense pinned in tagalog_core_senses.tsv (word<TAB>English hint)
if any, else hand-curated first, then Tagalog-first rows, then others. Pin senses for frequent homographs
(para = for, not the jeepney call; sana = hope, not devastation).
"""
import collections
import json
import re
import sys

from wikt_common import norm_word


# Everyday spellings the subtitles use that Wiktionary doesn't link to their standard word.
COLLOQUIAL = {"yung": "iyon", "yun": "iyon", "ung": "iyon", "nyo": "ninyo", "nya": "niya", "sya": "siya",
              "isang": "isa", "noong": "noon", "dun": "doon", "dyan": "diyan", "ganun": "ganoon", "ganyan": "ganiyan"}
NOT_LINKER_FORMS = {"nang", "ang", "lang", "yang", "sang", "tang", "ung"}


FORM_GLOSS = re.compile(
    r"^(?:superseded, pre-2007 spelling|alternative spelling|alternative form|ligatured form|contraction) of ([^\s,;(]+)",
    re.I,
)


def lemma_map(tl_path):
    """normalised inflected/contracted/ligatured form -> candidate lemmas (normalised)"""
    forms = collections.defaultdict(list)
    for line in open(tl_path, encoding="utf-8"):
        e = json.loads(line)
        if e.get("lang_code") != "tl":
            continue
        word = norm_word(e["word"])
        for s in e.get("senses", []):
            targets = [link.get("word", "") for link in (s.get("form_of") or []) + (s.get("alt_of") or [])]
            match = FORM_GLOSS.match((s.get("glosses") or [""])[-1])
            if match:
                targets.append(match.group(1))
            for t in targets:
                lemma = norm_word(t)
                if lemma and lemma != word and lemma not in forms[word]:
                    forms[word].append(lemma)
    return forms


def read_senses(path):
    pinned = {}
    for line in open(path, encoding="utf-8"):
        line = line.rstrip("\n")
        if not line or line.startswith("#") or line.startswith("tagalog\t"):
            continue
        word, hint = (line.split("\t") + [""])[:2]
        if hint == "-":  # never rank this word (subtitle noise)
            pinned[norm_word(word)] = re.compile(r"(?!)")
            continue
        pinned[norm_word(word)] = re.compile(r"\b" + re.escape(norm_word(hint)) + r"\b")
    return pinned


def main(dict_path, tl_path, freq_path, senses_path, limit=1500):
    with open(dict_path, encoding="utf-8") as f:
        lines = f.read().rstrip("\n").split("\n")
    header = lines[0].split("\t")
    if "core_tl" not in header:
        header.append("core_tl")
    rows = [dict(zip(header, l.split("\t"))) for l in lines[1:]]

    by_tagalog = collections.defaultdict(list)
    for i, r in enumerate(rows):
        r["core_tl"] = ""
        for v in re.split(r"[/,;()]", r["tagalog"]):
            if norm_word(v):
                by_tagalog[norm_word(v)].append(i)

    forms = lemma_map(tl_path)
    pinned = read_senses(senses_path)

    freq = {}
    for line in open(freq_path, encoding="utf-8"):
        parts = line.split()
        if len(parts) == 2 and parts[1].isdigit():
            freq.setdefault(norm_word(parts[0]), int(parts[1]))

    def lemma_of(word):
        """The dictionary word a frequency-list word counts toward, or None."""
        own = word in by_tagalog
        if COLLOQUIAL.get(word) in by_tagalog:
            return COLLOQUIAL[word]
        # Inflections, contractions, old spellings, ligatured forms: towards the most frequent known lemma,
        # unless the word is a dictionary word in its own right and more frequent than that lemma.
        targets = [t for t in forms.get(word, []) if t in by_tagalog]
        if targets:
            best = max(targets, key=lambda t: freq.get(t, 0))
            if not own or freq.get(best, 0) > freq.get(word, 0):
                return best
        # Linker forms not in Wiktionary (akong -> ako, naming -> namin): only when the base is more
        # frequent, so real words like upang, hanggang and tulong aren't split.
        if word not in NOT_LINKER_FORMS and word.endswith("ng"):
            for base in (word[:-1] if word[:-1].endswith("n") else "", word[:-2] if word[-3:-2] in "aeiou" else ""):
                if base and base in by_tagalog and freq.get(base, 0) > freq.get(word, 0):
                    return base
        return word if own else None

    counts = collections.Counter()
    unmatched = []
    for line in open(freq_path, encoding="utf-8"):
        parts = line.split()
        if len(parts) != 2 or not parts[1].isdigit():
            continue
        word, count = norm_word(parts[0]), int(parts[1])
        lemma = lemma_of(word)
        if lemma:
            counts[lemma] += count
        elif count >= 100:
            unmatched.append(parts[0])

    def priority(i):
        r = rows[i]
        curated = r["origin"] == ""
        tagalog_first = not r["bikol"].strip()
        return (not curated, not tagalog_first, r["rare"] != "", r["root"] != "" and norm_word(r["root"]) != norm_word(r["tagalog"]), i)

    used, rank = set(), 0
    for lemma, _ in sorted(counts.items(), key=lambda kv: (-kv[1], kv[0])):
        candidates = [i for i in by_tagalog[lemma] if i not in used]
        if not candidates:
            continue
        hint = pinned.get(lemma)
        if hint:
            hinted = [i for i in candidates if hint.search(norm_word(rows[i]["english"]))]
            if not hinted:
                continue  # the pinned sense was already ranked through another word (niya / kanya): skip
            candidates = hinted
        best = min(candidates, key=priority)
        used.add(best)
        rank += 1
        rows[best]["core_tl"] = str(rank)
        if rank >= limit:
            break

    with open(dict_path, "w", encoding="utf-8") as f:
        f.write("\t".join(header) + "\n")
        for r in rows:
            f.write("\t".join(r.get(c, "") for c in header) + "\n")
    print(f"ranked {rank} Tagalog core entries from {len(counts)} matched lemmas", file=sys.stderr)
    print(f"frequent words (100+) with no dictionary row: {len(unmatched)}: {' '.join(unmatched[:60])}", file=sys.stderr)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4], int(sys.argv[5]) if len(sys.argv) > 5 else 1500)
