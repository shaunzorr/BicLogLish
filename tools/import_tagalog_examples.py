#!/usr/bin/env python3
"""
Gives entries a Tagalog usage example (example_tagalog / example_tagalog_english columns), like the
Bikol example columns. Sources, best first:
  1. A Wiktionary example under a sense of the same Tagalog word whose gloss matches the entry's English.
  2. (--loose) A Wiktionary example under any sense of the same word, for Tagalog-only rows (the gloss is
     the entry's own English, so a sense mismatch is unlikely).
  3. Tatoeba (optional, --tatoeba sentences.tsv: "tagalog<TAB>english" pairs): a real sentence that contains
     the word as a whole token. Shortest sentence wins.
  4. A Wiktionary example written for another word that contains this word as a whole token.

Also migrates the old layout, where Tagalog-only rows kept their Tagalog example in example_bikol.
Existing example_tagalog values are kept. Re-running is safe.

When a word-frequency list is given (--freq, "word count" per line), sentences made of common words are
preferred, which keeps out most dialectal and archaic examples; token matches (3 and 4) must be mostly
common words.

Usage: import_tagalog_examples.py <dictionary.tsv> <kaikki.org-dictionary-Tagalog.jsonl>
           [--tatoeba pairs.tsv] [--freq tl_frequency.txt]
Wiktionary is CC BY-SA 4.0; Tatoeba is CC BY 2.0 FR.
"""
import collections
import json
import re
import sys

from wikt_common import clean_text, norm_word, overlap

NEW_COLUMNS = ["example_tagalog", "example_tagalog_english"]
MAX_LEN = 140


MIN_COMMON = 0.75
COMMON = set()


def commonness(sentence, word=""):
    """Share of a sentence's words (other than the word itself) that are common Tagalog words."""
    if not COMMON:
        return 1.0
    rest = [t for t in norm_word(sentence).split() if t != word]
    return sum(t in COMMON for t in rest) / len(rest) if rest else 1.0


def best(candidates, word, text=lambda c: c[0]):
    return max(candidates, key=lambda c: (round(commonness(text(c), word), 1), -len(text(c))))


def tokens(sentence):
    return set(norm_word(sentence).split())


def variants(tagalog):
    return [norm_word(v) for v in re.split(r"[/,;()]", tagalog) if norm_word(v)]


def load_wiktionary(path):
    """norm word -> [(gloss, tagalog, english)] and a flat list of every example pair."""
    by_word, every = collections.defaultdict(list), []
    for line in open(path, encoding="utf-8"):
        e = json.loads(line)
        if e.get("lang_code") != "tl":
            continue
        for s in e.get("senses", []):
            gloss = " ".join(s.get("glosses", []))
            for x in s.get("examples", []) or []:
                tl = clean_text(x.get("text", ""))
                en = clean_text(x.get("english") or x.get("translation") or "")
                if not tl or not en or len(tl) > MAX_LEN or x.get("type") == "quotation":
                    continue
                by_word[norm_word(e["word"])].append((gloss, tl, en))
                every.append((tl, en))
    return by_word, every


def load_pairs(path):
    pairs = []
    for line in open(path, encoding="utf-8"):
        parts = line.rstrip("\n").split("\t")
        if len(parts) >= 2 and parts[0] and parts[1] and len(parts[0]) <= MAX_LEN:
            pairs.append((clean_text(parts[0]), clean_text(parts[1])))
    return pairs


def token_index(pairs):
    index = collections.defaultdict(list)
    for tl, en in sorted(set(pairs), key=lambda p: len(p[0])):
        if len(tl.split()) < 3:  # a word or two is not a usage example
            continue
        for t in tokens(tl):
            index[t].append((tl, en))
    return index


def main(dict_path, tl_path, tatoeba_path=None, freq_path=None):
    if freq_path:
        COMMON.update(norm_word(l.split()[0]) for l in open(freq_path, encoding="utf-8") if l.strip())
    with open(dict_path, encoding="utf-8") as f:
        lines = f.read().rstrip("\n").split("\n")
    header = lines[0].split("\t")
    rows = [dict(zip(header, l.split("\t"))) for l in lines[1:]]
    for c in NEW_COLUMNS:
        if c not in header:
            header.insert(header.index("example_english") + 1 + NEW_COLUMNS.index(c), c)

    by_word, every = load_wiktionary(tl_path)
    wikt_tokens = token_index(every)
    tatoeba_tokens = token_index(load_pairs(tatoeba_path)) if tatoeba_path else {}

    stats = collections.Counter()
    for r in rows:
        tagalog_only = not r.get("bikol", "").strip() and r.get("tagalog", "").strip()
        if tagalog_only and r.get("example_bikol") and not r.get("example_tagalog"):
            r["example_tagalog"], r["example_tagalog_english"] = r["example_bikol"], r.get("example_english", "")
            r["example_bikol"] = r["example_english"] = ""
            stats["migrated from example_bikol"] += 1
        if not r.get("tagalog", "").strip():
            continue
        if r.get("example_tagalog"):
            stats["already had one"] += 1
            continue

        words = variants(r["tagalog"])
        candidates = [c for w in words for c in by_word.get(w, [])]
        found, how = None, None
        matched = [c for c in candidates if overlap(r["english"], c[0])]
        word = words[0] if words else ""
        if matched:
            top = max(overlap(r["english"], c[0]) for c in matched)
            found = best([c for c in matched if overlap(r["english"], c[0]) == top], word, lambda c: c[1])
            how = "wiktionary, same sense"
        elif tagalog_only and candidates:
            found, how = best(candidates, word, lambda c: c[1]), "wiktionary, same word"
        if found:
            found = found[1:]
        else:
            # Multi-word forms (mag-isa -> "mag isa") must appear as a whole phrase.
            single = [w for w in words if len(w) >= 2 and len(w.split()) <= 3]
            for index, label in ((tatoeba_tokens, "tatoeba"), (wikt_tokens, "wiktionary, other entry")):
                hits = [p for w in single for p in index.get(w.split()[0], [])
                        if f" {w} " in f" {norm_word(p[0])} " and commonness(p[0], w) >= MIN_COMMON]
                if hits:
                    found, how = best(hits, word), label
                    break
        if found:
            r["example_tagalog"], r["example_tagalog_english"] = found
            stats["added: " + how] += 1
        else:
            stats["none found"] += 1

    with open(dict_path, "w", encoding="utf-8") as f:
        f.write("\t".join(header) + "\n")
        for r in rows:
            f.write("\t".join(clean_text(r.get(c, "")) for c in header) + "\n")

    with_tl = [r for r in rows if r.get("tagalog", "").strip()]
    print(f"{sum(1 for r in with_tl if r.get('example_tagalog'))} of {len(with_tl)} entries with Tagalog now have a "
          f"Tagalog example; core: {sum(1 for r in with_tl if r.get('core_tl') and r.get('example_tagalog'))}"
          f" of {sum(1 for r in with_tl if r.get('core_tl'))}", file=sys.stderr)
    for k, v in sorted(stats.items()):
        print(f"  {k}: {v}", file=sys.stderr)


if __name__ == "__main__":
    args = sys.argv[1:]
    options = {}
    for flag in ("--tatoeba", "--freq"):
        if flag in args:
            i = args.index(flag)
            options[flag] = args[i + 1]
            del args[i:i + 2]
    main(args[0], args[1], options.get("--tatoeba"), options.get("--freq"))
