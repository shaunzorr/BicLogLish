#!/usr/bin/env python3
"""
Applies the hand-picked study decks to the dictionary: what is studied, in what order, and the short
meaning a card shows. Run last, after the import and rank tools.

Writes the columns core_tl (order of the Tagalog deck), gloss (short card meaning), card_tl (the deck word,
then the row's other spellings that are also right), usage and usage_bcl (m marker /
p particle: taught in sentences) and skip (decks that no longer teach the row: "tl", "bcl"), and
assets/sentences.tsv: real sentences per word, for the fill-in and listening exercises.

A deck word reuses the dictionary row with that meaning, the one already studied if it qualifies, so
progress is kept (ids come from a row's English and headword, which are never changed). A word whose meaning
the dictionary lacks gets a new hand-made row at the end. Rows that used to be taught and aren't in the deck
are marked skip, so they stop coming up in reviews.

A sentence is only used for a word if its English contains the word's meaning, which keeps homographs apart.

Usage: build_study_deck.py <dictionary.tsv> <data dir> <tagalog-english pairs.tsv> <sentences.tsv>
"""
import collections
import re
import sys

from wikt_common import norm_word

NEW_COLUMNS = ["gloss", "card_tl", "usage", "usage_bcl", "skip"]
MAX_SENTENCES = 4
STOP = {"to", "a", "an", "the", "of", "or", "and", "be", "in", "on", "for", "it", "is", "up", "out", "at", "my",
        "one", "person", "people", "something", "someone", "casual", "formal", "things", "near", "you", "plural", "polite"}
CRUDE = re.compile(r"\b(cocks?|dick|sex\w*|porn\w*|naked|nude|rap(e|ed|ist)|fuck\w*|shit\w*|whore|bitch|penis|vagina|"
                   r"breasts?|handcuffs|suicide|kill\w*|murder\w*|corpses?|drugs?|fart\w*|hitler|nazi\w*|testicles?|balls)\b", re.I)
IRREGULAR = [line.split() for line in """
eat ate eaten|drink drank drunk|sleep slept asleep|go went gone going|come came|leave left|buy bought|speak spoke spoken|
hear heard|see saw seen|do did done make made does|give gave given|get got take took taken|write wrote written|read|
say said tell told|understand understood|forget forgot forgotten|think thought|believe|bring brought carry|hold held touch|
run ran|sit sat|stand stood|lie lay lying|wake woke woken awake|ride rode|drive drove|begin began start|sell sold|teach taught|
learn learnt|show shown|meet met|win won|lose lost|fall fell fallen|break broke broken|find found|choose chose chosen|
sing sang|swim swam|grow grew grown|become became|child children kid|man men|woman women|foot feet|tooth teeth|mouse mice rat|
person people|steal stole stolen|throw threw thrown|catch caught|hide hid hidden|feel felt|spend spent|know knew known|
send sent|build built|cut|put|cost|pay paid|keep kept|bad badly worse|good well fine|fly flies|knife knives|leaf leaves|
wife husband|can able could may|must should ought|want wants like likes|mum mom mother|dad father|rubbish garbage trash|
shop store|trousers pants|holiday vacation|film movie|mobile phone cellphone|colour color|neighbour neighbor|
sick ill illness|scared afraid frightened|smart intelligent clever|begin beginning|die died dead|quick fast quickly|slow slowly
""".replace("\n", "").split("|")]
FAMILY = collections.defaultdict(set)
for group in IRREGULAR:
    for w in group:
        FAMILY[w] |= set(group)


def stem(w):
    for end in ("iness", "ness", "ing", "ies", "ied", "ed", "es", "ly", "er", "s", "e", "y"):
        if w.endswith(end) and len(w) - len(end) >= 3:
            w = w[: -len(end)]
            break
    return w[:-1] if len(w) > 3 and w[-1] == w[-2] else w


def meaning(text):
    words = {w for w in re.findall(r"[a-z']+", text.lower()) if w not in STOP}
    return {stem(x) for w in words for x in ({w} | FAMILY.get(w, set()))}


def every_word(text):
    return meaning(text) | {stem(w) for w in re.findall(r"[a-z']+", text.lower())}


def variants(text):
    return [norm_word(v) for v in re.split(r"[/,;]", re.sub(r"\([^)]*\)", " ", text)) if norm_word(v)]


def read_deck(path, columns):
    for line in open(path, encoding="utf-8"):
        line = line.rstrip("\n")
        if line and not line.startswith("#"):
            yield (line.split("|") + [""] * columns)[:columns]


def main(dict_path, data, pairs_path, sentences_path):
    lines = open(dict_path, encoding="utf-8").read().rstrip("\n").split("\n")
    header = lines[0].split("\t")
    rows = [dict(zip(header, l.split("\t"))) for l in lines[1:]]
    header += [c for c in NEW_COLUMNS if c not in header]
    for r in rows:
        r["gloss"] = r["card_tl"] = r["usage"] = r["usage_bcl"] = r["skip"] = ""

    retired = {tuple(x) for x in read_deck(f"{data}/taught_before.tsv", 4)}  # deck, bikol, tagalog, english
    key = lambda deck, r: (deck, r["bikol"], r["tagalog"], r["english"])

    by_word = collections.defaultdict(list)
    for i, r in enumerate(rows):
        for v in variants(r["tagalog"]):
            if i not in by_word[v]:
                by_word[v].append(i)

    deck, created, used, wants = [], [], set(), {}
    entries = list(read_deck(f"{data}/tagalog_deck.tsv", 4))
    deck_words = {norm_word(e[0]) for e in entries}
    for word, gloss, flag, hint in entries:
        w, want = norm_word(word), meaning(gloss) | {stem(hint)} - {""}
        pool = [i for i in by_word[w] if i not in used]
        if flag == "n":
            pool = [i for i in pool if len(variants(rows[i]["tagalog"])) == 1]
        if flag in ("m", "p"):
            pool = [i for i in pool if key("tl", rows[i]) in retired] or [i for i in pool if not rows[i]["bikol"]]
        else:
            pool = [] if flag == "new" else [i for i in pool if want & every_word(rows[i]["english"])]

        def rank(i):
            r = rows[i]
            senses = [every_word(s) for s in r["english"].split(" / ")]
            place = next((n for n, s in enumerate(senses) if want & s), 9)
            return (key("tl", r) not in retired, len(variants(r["tagalog"])) > 1, place, bool(r["bikol"]), r["rare"] != "", i)

        if pool:
            best = min(pool, key=rank)
        else:
            best = len(rows)
            rows.append({c: "" for c in header} | {"english": gloss, "tagalog": word, "category": "words",
                                                    "pos": "verb" if gloss.startswith("to ") else "other"})
            created.append(word)
        used.add(best)
        wants[best] = want
        others = [v.strip() for v in re.split(r"[/;]", rows[best]["tagalog"]) if norm_word(v) and norm_word(v) not in deck_words]
        rows[best]["card_tl"] = " / ".join([word] + others)
        rows[best]["gloss"], rows[best]["usage"] = gloss, flag if flag in ("m", "p") else ""
        deck.append(best)
    for r in rows:
        r["core_tl"] = ""
    for n, i in enumerate(deck, 1):
        rows[i]["core_tl"] = str(n)

    # Bikol: the existing order, minus numbers, duplicates and little-used words.
    edits, missed = list(read_deck(f"{data}/bikol_deck_edits.tsv", 4)), []
    ranked = lambda r: int(r["core"]) if r["core"] else 10 ** 6
    for word, hint, gloss, flag in edits:
        found = [r for r in rows if norm_word(word) in variants(r["bikol"]) and r["bikol"].strip() != ""
                 and norm_word(hint) in norm_word(r["english"])]
        found.sort(key=lambda r: (r["bikol"] != word, ranked(r)))
        if not found:
            missed.append(word)
            continue
        r = found[0]
        if gloss == "-":
            r["core"] = ""
        else:
            if not r["core"]:
                r["core"] = "12"
            if r["core_tl"] == "":  # the Tagalog deck's wording wins on a shared row
                r["gloss"] = gloss
            r["usage_bcl"] = flag
    for r in rows:
        if r["pos"] == "number" and r["core"]:
            r["core"] = ""
    for n, r in enumerate(sorted((r for r in rows if r["core"]), key=ranked), 1):
        r["core"] = str(n)

    for r in rows:
        skip = [d for d, col in (("bcl", "core"), ("tl", "core_tl")) if key(d, r) in retired and not r[col]]
        r["skip"] = ",".join(skip)

    # Sentences.
    pairs = [l.rstrip("\n").split("\t")[:2] for l in open(pairs_path, encoding="utf-8")]
    common = {norm_word(l.split()[0]) for l in open(f"{data}/tagalog_frequency.txt", encoding="utf-8") if l.strip() and l[0] != "#"}
    index = collections.defaultdict(list)
    for tl, en in pairs:
        words = [norm_word(w).replace(" ", "") for w in tl.split() if norm_word(w)]  # mag-aral is one word
        if 3 <= len(words) <= 9 and len(en) <= 70 and '"' not in tl and not CRUDE.search(en) and sum(w in common for w in words) >= 0.8 * len(words):
            for w, n in collections.Counter(words).items():
                if n == 1:
                    index[w].append((tl, en))
    out, none = [], []
    for word, tl, en in read_deck(f"{data}/grammar_word_sentences.tsv", 3):
        out.append(("tl", norm_word(word), tl, en))
    for i in deck:
        r = rows[i]
        if r["usage"]:
            continue
        want, picked, openings = wants[i], [], set()
        for v in [norm_word(x).replace(" ", "") for x in r["card_tl"].split(" / ")[:1]]:
            hits = [(tl, en) for tl, en in index.get(v, []) if want & every_word(en)]
            hits = sorted(hits, key=lambda p: (len(p[0].split()) < 4, len(p[0])))
            for tl, en in hits:
                opening = tuple(norm_word(tl).split()[:2])
                if opening not in openings and len(picked) < MAX_SENTENCES:
                    openings.add(opening)
                    picked.append(("tl", v, tl, en))
        out += picked
        if picked:
            r["example_tagalog"], r["example_tagalog_english"] = picked[0][2], picked[0][3]
        else:
            none.append(r["tagalog"])

    # Bikol sentences: the grammar guide's and the dictionary's own, matched on the whole word.
    bikol = {(r["example_bikol"], r["example_english"]) for r in rows if r["example_bikol"].endswith((".", "?", "!")) and r["example_english"] and "..." not in r["example_bikol"] and " ang " not in r["example_bikol"]}
    for line in open(f"{data}/../app/src/main/assets/grammar.txt", encoding="utf-8"):
        if line.startswith("> "):
            cells = [c.strip() for c in line[2:].split("|")]
            if len(cells) >= 2 and "..." not in cells[0] and cells[0].endswith((".", "?", "!")):
                bikol.add((cells[0], cells[1]))
    for r in rows:
        if r["core"] and r["usage_bcl"]:
            for v in variants(r["bikol"]):
                hits = sorted(((b, e) for b, e in bikol if norm_word(b).split().count(v) == 1 and len(b.split()) <= 9), key=lambda p: (len(p[0]), p))
                out += [("bcl", v, b, e) for b, e in hits[:6]]

    with open(dict_path, "w", encoding="utf-8") as f:
        f.write("\t".join(header) + "\n")
        for r in rows:
            f.write("\t".join(r.get(c, "") for c in header) + "\n")
    with open(sentences_path, "w", encoding="utf-8") as f:
        f.write("lang\tword\ttext\tenglish\n")
        for s in dict.fromkeys(out):
            f.write("\t".join(x.replace("\t", " ") for x in s) + "\n")
    print(f"Tagalog deck {len(deck)} words, {len(created)} new rows: {' '.join(created)}")
    print(f"Bikol deck {sum(1 for r in rows if r['core'])}; edits not matched: {missed}")
    print(f"skipped: tl {sum('tl' in r['skip'] for r in rows)}, bcl {sum('bcl' in r['skip'] for r in rows)}")
    print(f"sentences {len(out)}; words without one {len(none)}: {' '.join(none)}")


if __name__ == "__main__":
    main(*sys.argv[1:5])
