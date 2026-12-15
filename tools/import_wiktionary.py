#!/usr/bin/env python3
"""
Builds app/src/main/assets/dictionary.tsv from:
  - data/curated.tsv            hand-written entries (always kept, take priority)
  - Wiktionary Central Bikol entries (kaikki.org JSONL extract of English Wiktionary)
  - Tagalog matched by meaning via (1) Tagalog translation tables on English Wiktionary entries,
    (2) cognates: same word in Tagalog with an overlapping meaning, (3) reverse lookup of Tagalog glosses.

Usage: import_wiktionary.py <bcl.jsonl> <tl.jsonl> <en_tr.jsonl> <curated.tsv> <out.tsv> [overrides.tsv]
Wiktionary content is CC BY-SA 4.0; imported rows carry origin=wiktionary for attribution.
"""
import collections
import json
import re
import sys
import unicodedata

from wikt_common import (
    BAD_TL_TAGS, JUNK_GLOSS, POS_MAP, RARE_TAGS, SHOWN_TAGS, SKIP_POS, categorise, clean_text, extract_root,
    gloss_phrases, norm_word, overlap, read_tsv, strip_accents,
)

bcl_path, tl_path, en_path, curated_path, out_path = sys.argv[1:6]
overrides_path = sys.argv[6] if len(sys.argv) > 6 else None

COLUMNS = ["english", "bikol", "tagalog", "pos", "category", "note", "example_bikol", "example_english", "origin", "root", "rare"]

# ---------- Tagalog sources ----------
def load_tagalog(path):
    lemma_phrases = collections.defaultdict(set)   # tl word -> gloss phrases
    phrase_to_tl = collections.defaultdict(collections.Counter)
    for line in open(path, encoding="utf-8"):
        e = json.loads(line)
        if e.get("lang_code") != "tl" or e.get("pos") in SKIP_POS:
            continue
        word = e["word"]
        if " " in word or not re.match(r"^[a-zà-ÿñ-]+$", word):
            continue
        has_sound = 1 if e.get("sounds") else 0
        for i, s in enumerate(e.get("senses", [])):
            if s.get("form_of") or s.get("alt_of") or not s.get("glosses"):
                continue
            tags = set(s.get("tags", []))
            if tags & BAD_TL_TAGS:
                continue
            phrases = gloss_phrases(s["glosses"][-1])
            lemma_phrases[norm_word(word)] |= phrases
            weight = 3 + has_sound - min(i, 2)  # earlier senses and well-documented words rank higher
            for p in phrases:
                phrase_to_tl[p][word.lower()] += weight
    return lemma_phrases, phrase_to_tl


def load_english_translations(path):
    """English headword -> list of (tagalog word, sense text) and list of bikol translations."""
    tl_by_en = collections.defaultdict(list)
    bcl_by_en = collections.defaultdict(list)
    for line in open(path, encoding="utf-8"):
        r = json.loads(line)
        head = norm_word(r["w"])
        for code, word, sense, _ in r["tr"]:
            if code == "tl" and valid_tl(word):
                tl_by_en[head].append((word, sense, r.get("pos") or ""))
            else:
                bcl_by_en[head].append((word, sense, r.get("pos") or ""))
    return tl_by_en, bcl_by_en


def valid_tl(word):
    """Rejects abbreviations, scripts and multi-option junk from translation tables."""
    return bool(re.match(r"^[a-zà-ÿñ][a-zà-ÿñ' -]*$", word)) and len(word) <= 30


# Bikol POS (as mapped) -> compatible English Wiktionary POS values
POS_COMPAT = {
    "noun": {"noun"}, "verb": {"verb"}, "adjective": {"adj"}, "adverb": {"adv"},
    "pronoun": {"pron", "det"}, "number": {"num", "noun"}, "conjunction": {"conj"},
    "particle": {"prep", "particle", "intj", "det", "adv", "conj"}, "phrase": {"phrase", "intj", "proverb"},
}


AMBIGUOUS = set()


def match_tagalog(bikol_word, pos, glosses, tl_by_en, lemma_phrases, phrase_to_tl):
    """Returns (tagalog text, method) or ('', '')."""
    all_gloss = " ".join(glosses)
    first_phrases = gloss_phrases(glosses[0])
    all_phrases = set().union(*(gloss_phrases(g) for g in glosses))

    # 1. cognate: same word exists in Tagalog with an overlapping meaning
    nb = norm_word(bikol_word)
    if nb in lemma_phrases and lemma_phrases[nb] & all_phrases:
        return bikol_word.lower(), "cognate"

    # 2. translation tables of the English gloss headword(s)
    # Sorted with a tie-break: set order changes between runs, and results must be reproducible.
    for phrase in sorted(first_phrases, key=lambda p: (len(p), p)) + sorted(all_phrases - first_phrases, key=lambda p: (len(p), p)):
        cands = tl_by_en.get(phrase, [])
        compat = POS_COMPAT.get(pos)
        if compat:
            cands = [c for c in cands if c[2] in compat]
        if not cands:
            continue
        best = max(cands, key=lambda c: (overlap(c[1], all_gloss), -cands.index(c)))
        if overlap(best[1], all_gloss) == 0 and len({c[1] for c in cands}) > 1:
            AMBIGUOUS.add((norm_word(bikol_word), glosses[0]))
        words = []
        for w, sense, _ in cands:
            if sense == best[1] and w not in words:
                words.append(w)
        return " / ".join(words[:2]), "translation"

    # 3. reverse lookup: Tagalog words glossed with the same phrase
    score = collections.Counter()
    for p in sorted(first_phrases):
        score.update(phrase_to_tl.get(p, {}))
    if not score:
        for p in sorted(all_phrases):
            score.update(phrase_to_tl.get(p, {}))
    if score:
        return max(score.items(), key=lambda kv: (kv[1], kv[0]))[0], "reverse"
    return "", ""


# ---------- curated + overrides ----------
curated = read_tsv(curated_path)
overrides = {}
if overrides_path:
    for r in read_tsv(overrides_path):
        overrides[(norm_word(r["bikol"]), norm_word(r["english"]))] = r["tagalog"]

curated_keys = collections.defaultdict(list)
for r in curated:
    for v in re.split(r"[/,;()]", r["bikol"]):
        if norm_word(v):
            curated_keys[norm_word(v)].append(r["english"])


def duplicates_curated(bikol, glosses):
    for english in curated_keys.get(norm_word(bikol), []):
        if any(overlap(english, g) for g in glosses):
            return True
    return False


# ---------- main ----------
lemma_phrases, phrase_to_tl = load_tagalog(tl_path)
tl_by_en, _ = load_english_translations(en_path)

stats = collections.Counter()
METHODS = []
imported = []
seen = set()
for line in open(bcl_path, encoding="utf-8"):
    e = json.loads(line)
    if e.get("lang_code") != "bcl" or e.get("pos") in SKIP_POS:
        continue
    pos = POS_MAP.get(e.get("pos"), "other")
    senses = [s for s in e.get("senses", [])
              if s.get("glosses") and not s.get("form_of") and not s.get("alt_of")
              and not ({"form-of", "alt-of"} & set(s.get("tags", [])))]
    if not senses:
        continue

    if all(JUNK_GLOSS.search(s["glosses"][-1]) for s in senses):
        stats["skipped: name/spelling/inflection note"] += 1
        continue
    canonical = next((f["form"] for f in e.get("forms", []) if "canonical" in f.get("tags", [])), e["word"])
    bikol = clean_text(canonical)
    glosses = [clean_text(s["glosses"][-1]) for s in senses][:4]
    key = (norm_word(bikol), norm_word(glosses[0]))
    if key in seen:
        continue
    seen.add(key)
    if duplicates_curated(bikol, glosses):
        stats["skipped: already curated"] += 1
        continue

    english = " / ".join(dict.fromkeys(glosses))
    if len(english) > 160:
        english = english[:157].rsplit(" ", 1)[0] + "…"

    notes = []
    tags = sorted({t for s in senses for t in s.get("tags", [])} & SHOWN_TAGS)
    is_rare = all(set(s.get("tags", [])) & RARE_TAGS for s in senses)
    if tags:
        notes.append("Usage: " + ", ".join(tags) + ".")
    syn = [s["word"] for s in e.get("synonyms", [])][:4]
    if syn:
        notes.append("Synonyms: " + ", ".join(syn) + ".")
    ant = [s["word"] for s in e.get("antonyms", [])][:3]
    if ant:
        notes.append("Opposite: " + ", ".join(ant) + ".")

    ex_bcl = ex_en = ""
    for s in senses:
        for ex in s.get("examples", []) or []:
            if ex.get("text") and (ex.get("english") or ex.get("translation")):
                ex_bcl, ex_en = clean_text(ex["text"]), clean_text(ex.get("english") or ex.get("translation"))
                break
        if ex_bcl:
            break

    override = overrides.get((norm_word(bikol), norm_word(english)))
    if override is not None:
        tagalog, method = override, "override"
    else:
        tagalog, method = match_tagalog(e["word"], pos, glosses, tl_by_en, lemma_phrases, phrase_to_tl)
    if (norm_word(e["word"]), glosses[0]) in AMBIGUOUS and method == "translation":
        method = "translation-ambiguous"
    stats["tagalog: " + (method or "none")] += 1
    METHODS.append((bikol, english, tagalog, method, pos))

    topics = {t for s in senses for t in s.get("topics", [])}
    imported.append({
        "english": english, "bikol": bikol, "tagalog": clean_text(tagalog), "pos": pos,
        "category": categorise(pos, glosses, topics), "note": " ".join(notes),
        "example_bikol": ex_bcl, "example_english": ex_en, "origin": "wiktionary",
        "root": extract_root(e), "rare": "1" if is_rare else "",
    })

imported.sort(key=lambda r: strip_accents(r["bikol"].lower()))
with open(out_path, "w", encoding="utf-8") as f:
    f.write("\t".join(COLUMNS) + "\n")
    for r in curated + imported:
        f.write("\t".join(clean_text(r.get(c, "")) for c in COLUMNS) + "\n")

print(f"curated: {len(curated)}  imported: {len(imported)}  total: {len(curated) + len(imported)}")
for k, v in sorted(stats.items()):
    print(f"  {k}: {v}")
print("with root:", sum(1 for r in imported if r["root"]), " rare:", sum(1 for r in imported if r["rare"]))
print("categories:", collections.Counter(r["category"] for r in imported).most_common())

if len(sys.argv) > 7:
    with open(sys.argv[7], "w", encoding="utf-8") as f:
        for row in METHODS:
            f.write("\t".join(row) + "\n")
