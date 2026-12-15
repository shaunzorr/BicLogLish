"""Helpers shared by the Wiktionary import tools (kaikki.org JSONL extracts)."""
import re
import unicodedata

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


def overlap(a, b):
    wa = set(norm_word(a).split()) - {"to", "a", "the", "of", "or", "and", "be"}
    wb = set(norm_word(b).split()) - {"to", "a", "the", "of", "or", "and", "be"}
    return len(wa & wb)


def read_tsv(path):
    lines = [l.rstrip("\n").rstrip("\r") for l in open(path, encoding="utf-8") if l.strip() and not l.startswith("#")]
    header = lines[0].split("\t")
    return [dict(zip(header, l.split("\t"))) for l in lines[1:]]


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
