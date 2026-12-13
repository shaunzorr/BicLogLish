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

bcl_path, tl_path, en_path, curated_path, out_path = sys.argv[1:6]
overrides_path = sys.argv[6] if len(sys.argv) > 6 else None

COLUMNS = ["english", "bikol", "tagalog", "pos", "category", "note", "example_bikol", "example_english", "origin", "root", "rare"]

POS_MAP = {
    "noun": "noun", "verb": "verb", "adj": "adjective", "adv": "adverb", "pron": "pronoun",
    "num": "number", "conj": "conjunction", "prep": "particle", "det": "particle", "particle": "particle",
    "intj": "particle", "article": "particle", "phrase": "phrase", "proverb": "phrase", "prep_phrase": "phrase",
}
SKIP_POS = {"name", "prefix", "suffix", "infix", "character", "symbol", "romanization"}
POS_FALLBACK_CATEGORY = {
    "verb": "verbs", "adjective": "describing", "adverb": "words", "conjunction": "words", "particle": "words",
    "pronoun": "pronouns", "number": "numbers", "phrase": "phrases", "noun": "nouns",
}
# Keyword -> category, checked against the words of the first English gloss (nouns only).
TOPIC_KEYWORDS = {
    "animals": "animal fish bird snake insect dog cat pig chicken carabao cow horse goat duck shrimp crab worm "
               "lizard frog monkey rat mouse ant bee fly mosquito beetle shark eel squid octopus shellfish clam "
               "snail turtle deer hen rooster calf puppy kitten spider butterfly moth cockroach louse flea hawk owl",
    "body": "head hair eye nose mouth lip ear tooth teeth tongue neck shoulder arm elbow hand finger nail chest "
            "breast belly stomach navel back waist hip leg knee foot feet toe skin bone blood heart liver lung "
            "face cheek chin forehead eyebrow eyelash throat armpit thigh buttocks heel palm wrist ankle body",
    "food": "food rice dish meal fruit vegetable banana mango coconut bread meat soup sauce sugar salt vinegar "
            "drink wine coffee egg cake snack viand breakfast lunch dinner taro yam cassava corn noodle oil "
            "pepper chili ginger garlic onion milk delicacy",
    "people": "person man woman child mother father brother sister sibling son daughter grandparent grandmother "
              "grandfather grandchild husband wife spouse uncle aunt cousin nephew niece friend neighbor neighbour "
              "baby boy girl teacher priest farmer fisherman relative parent people orphan widow",
    "nature": "tree plant flower leaf grass sea river lake mountain hill stone rock sand soil earth ground sun moon "
              "star sky cloud rain wind storm typhoon fire water wave island forest volcano weather thunder "
              "lightning shore beach mud dust root seed branch bamboo",
    "home": "house room door window roof floor wall table chair bed pillow mat plate bowl cup spoon knife pot "
            "pan basket box bag clothes shirt dress pants shoe hat cloth blanket broom lamp key money tool rope "
            "bottle jar comb mirror umbrella book paper pen",
    "places": "town city village market church school store shop road street path bridge field farm province "
              "country place hospital office yard garden",
    "time": "day night morning noon afternoon evening week month year hour minute today tomorrow yesterday "
            "season time moment",
    "feelings": "anger fear joy happiness sadness love shame pride envy jealousy grief hope pity feeling",
    "colors": "color colour red blue green yellow black white brown purple orange pink gray grey",
}
TOPIC_LOOKUP = {w: cat for cat, words in TOPIC_KEYWORDS.items() for w in words.split()}
TOPIC_ALSO = {"anatomy": "body"}

JUNK_GLOSS = re.compile(r"given name|surname|Basahan spelling|^(synonym|alternative form|alternative spelling|plural|intensified form) of|aspect of", re.I)

RARE_TAGS = {"rare", "uncommon", "archaic", "dated", "obsolete", "dialectal", "misspelling", "nonstandard",
             "literary", "poetic", "historical"}
SHOWN_TAGS = RARE_TAGS | {"formal", "informal", "colloquial", "slang", "vulgar", "offensive", "derogatory", "Legazpi",
                          "figuratively", "euphemistic", "childish", "polite", "neologism"}
AFFIX_TEMPLATES = {"prefix", "suffix", "suf", "af", "affix", "confix", "circumfix", "rdp"}


def extract_root(entry):
    """Root from etymology templates such as {{prefix|bcl|mag|kakan}} or {{af|bcl|mag-|kakan|-on}}."""
    for t in entry.get("etymology_templates", []) or []:
        name = t.get("name")
        if name not in AFFIX_TEMPLATES:
            continue
        args = t.get("args", {})
        parts = [args[k] for k in sorted((k for k in args if k.isdigit() and k != "1"), key=int)]
        if name == "prefix" and parts:
            candidate = parts[-1]
        elif name in ("suffix", "suf", "rdp") and parts:
            candidate = parts[0]
        elif name == "confix" and len(parts) >= 3:
            candidate = parts[1]
        else:
            stems = [p for p in parts if p and not p.startswith("-") and not p.endswith("-")]
            candidate = stems[0] if stems else ""
        candidate = candidate.strip()
        if candidate and " " not in candidate and norm_word(candidate) != norm_word(entry["word"]):
            return candidate
    return ""


BAD_TL_TAGS = {"archaic", "obsolete", "dated", "rare", "dialectal", "regional", "slang", "vulgar", "historical"}


def strip_accents(s):
    return "".join(c for c in unicodedata.normalize("NFD", s) if unicodedata.category(c) != "Mn")


def norm_word(s):
    return re.sub(r"[^a-z0-9]+", " ", strip_accents(s.lower())).strip()


def gloss_phrases(gloss):
    """'to wet; to cover or impregnate with any liquid' -> {'wet', 'cover or impregnate with any liquid'}"""
    gloss = re.sub(r"\([^)]*\)", " ", gloss)
    out = set()
    for part in re.split(r"[;,]", gloss):
        p = norm_word(part)
        p = re.sub(r"^(to|a|an|the|be) ", "", p)
        p = re.sub(r"^(something|someone|one s) ", "", p)
        if p and len(p) <= 40:
            out.add(p)
    return out


def clean_text(s):
    return re.sub(r"[\t\r\n]+", " ", s).strip()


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


def overlap(a, b):
    wa = set(norm_word(a).split()) - {"to", "a", "the", "of", "or", "and", "be"}
    wb = set(norm_word(b).split()) - {"to", "a", "the", "of", "or", "and", "be"}
    return len(wa & wb)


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
    for phrase in sorted(first_phrases, key=len) + sorted(all_phrases - first_phrases, key=len):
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
    for p in first_phrases:
        score.update(phrase_to_tl.get(p, {}))
    if not score:
        for p in all_phrases:
            score.update(phrase_to_tl.get(p, {}))
    if score:
        return score.most_common(1)[0][0], "reverse"
    return "", ""


# ---------- curated + overrides ----------
def read_tsv(path):
    lines = [l.rstrip("\n").rstrip("\r") for l in open(path, encoding="utf-8") if l.strip() and not l.startswith("#")]
    header = lines[0].split("\t")
    return [dict(zip(header, l.split("\t"))) for l in lines[1:]]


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


def categorise(pos, glosses, topics):
    for t in topics:
        if t in TOPIC_ALSO and pos == "noun":
            return TOPIC_ALSO[t]
    if pos == "noun":
        head = re.sub(r"\([^)]*\)", " ", re.split(r"[;,]", glosses[0])[0])
        for w in norm_word(head).split():
            w2 = w[:-1] if w.endswith("s") and w[:-1] in TOPIC_LOOKUP else w
            if w2 in TOPIC_LOOKUP:
                return TOPIC_LOOKUP[w2]
    return POS_FALLBACK_CATEGORY.get(pos, "words")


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
