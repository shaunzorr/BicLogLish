# BicLogLish

English · Bikol · Tagalog dictionary for Android, built for learning Central Bikol.

## Install on your phone

1. On your phone, open **https://github.com/shaunzorr/BicLogLish/releases/latest** (log in to GitHub first; the repo is private).
2. Tap **BicLogLish.apk**, open the download, and allow "install unknown apps" for your browser when asked.
3. New builds install over the old one; your saved words are kept.

Each release also has `BicLogLish-debug.apk`: a debug build (shown as "BicLogLish Debug") that installs as a separate app next to the normal one. Both are signed with the key committed in `app/release.keystore`, so there is nothing to set up.

Every push to `main` (or a `claude/*` branch) builds a new APK and publishes it as a GitHub release automatically.

## Features

- About 6,100 Bikol entries with English and Tagalog.
- Search in any of the three languages at once, or filter to one; ignores case and accents.
- Browse by topic (greetings, food, verbs, family, false friends in notes...).
- Entry pages with notes, example sentences and "false friend" warnings (words that mean something different in Tagalog).
- Core vocabulary per language, so new cards start with the words you'll actually hear: about 420 hand-ranked Bikol words, and 1,500 Tagalog words ranked by real frequency (film subtitles), with conjugated forms counted toward their root.
- About 23,000 Tagalog-only entries (Tagalog ↔ English) on top of the Bikol dictionary: about 29,000 entries in all.
- 🔊 Hear Tagalog and English words read aloud (phone's text-to-speech; there's no Bikol voice anywhere).
- Type-your-answer reviews (default): the app marks your answer, forgives small typos and accents, and suggests a grade. Flip-card mode is still there.
- Separate Bikol and Tagalog reviews with spaced repetition: each word comes back just before you'd forget it (Again / Hard / Good / Easy).
- Built-in updates: the app checks GitHub for a newer build when opened and offers a one-tap update (Saved → ⋮ → App updates to check manually). Needs the repository to be public.
- Per-language streaks with a daily goal, rest days and a 5-week calendar.
- Reminders: as many as you like, each with its own time, days, languages and a "skip if goal already done" option.
- Free-practice flashcards by topic or saved words.
- Grammar guide: markers, pronouns, linkers, negation, questions, verb focus and aspect, false friends with Tagalog.
- Word families: related forms grouped under their root; rare words ranked lower in search.
- Backup & sync: link a file on Google Drive (Saved → Backup); every change is saved to it automatically, and another phone can restore from it.
- Save favourites, and add your own words (stored on the phone).

## The dictionary data

`app/src/main/assets/dictionary.tsv` (about 6,100 entries) is generated; don't edit it by hand. It is built from:

- `data/curated.tsv`: about 330 hand-written entries with notes, examples and false-friend warnings. **Edit this one** (it opens in Excel / Google Sheets). Curated entries always take priority.
- Central Bikol entries from [Wiktionary](https://en.wiktionary.org/), via the kaikki.org extracts. Licensed CC BY-SA 4.0; imported rows have `origin=wiktionary`, and the app credits Wiktionary on those entries.
- Tagalog-only entries from Tagalog entries on Wiktionary (same licence), skipping concepts the dictionary already has.
- Tagalog word frequencies from [FrequencyWords](https://github.com/hermitdave/FrequencyWords) (OpenSubtitles 2018, CC BY-SA 4.0), in `data/tagalog_frequency.txt`.
- Tagalog for imported entries, matched by meaning: Tagalog translation tables on English Wiktionary words, cognates (same word in Tagalog with a matching meaning), and reverse lookup of Tagalog glosses. Gaps and known bad matches are written by hand in `data/tagalog_overrides.tsv`.

Accuracy: the curated words and the hand-written Tagalog were compiled without a native-speaker review, and the automatic Tagalog matches can be approximate. Check anything important with a Bikolano speaker.

To regenerate (needs network access to kaikki.org):

```sh
mkdir -p /tmp/wikt && cd /tmp/wikt
curl -LO "https://kaikki.org/dictionary/Central%20Bikol/kaikki.org-dictionary-CentralBikol.jsonl"
curl -LO "https://kaikki.org/dictionary/Tagalog/kaikki.org-dictionary-Tagalog.jsonl"
curl -L "https://kaikki.org/dictionary/English/kaikki.org-dictionary-English.jsonl" | python3 /path/to/repo/tools/extract_en_translations.py en_tr.jsonl
cd /path/to/repo
python3 tools/import_wiktionary.py /tmp/wikt/kaikki.org-dictionary-CentralBikol.jsonl \
  /tmp/wikt/kaikki.org-dictionary-Tagalog.jsonl /tmp/wikt/en_tr.jsonl \
  data/curated.tsv app/src/main/assets/dictionary.tsv data/tagalog_overrides.tsv
python3 tools/import_tagalog.py app/src/main/assets/dictionary.tsv /tmp/wikt/kaikki.org-dictionary-Tagalog.jsonl
python3 tools/apply_core_ranks.py app/src/main/assets/dictionary.tsv data/core_words.tsv
python3 tools/apply_tagalog_ranks.py app/src/main/assets/dictionary.tsv /tmp/wikt/kaikki.org-dictionary-Tagalog.jsonl \
  data/tagalog_frequency.txt data/tagalog_core_senses.tsv
```

`data/core_words.tsv` is the hand-ranked core vocabulary (most useful first); new Bikol review cards are introduced in that order. `data/tagalog_core_senses.tsv` pins the right sense of frequent Tagalog homographs (para = for, not the jeepney call). Each line needs an English hint so the right sense is picked; the tool lists lines that match nothing.

Columns: `english, bikol, tagalog, pos, category, note, example_bikol, example_english, origin, root, rare, core, core_tl`. Tagalog-only rows have a blank `bikol`, and their examples (in the `example_bikol` column) are Tagalog: the example is always in the entry's headword language. A row's id (used for favourites) is built from its `bikol` and `english` text.

## Project layout

- `core/` – plain Kotlin: data model, TSV codec, search engine, flashcard and word-of-the-day logic, with unit tests.
- `app/` – Android app (Jetpack Compose): `data/` repositories, `di/` container, `ui/<feature>/` screen + ViewModel per feature.
- `.github/workflows/build-apk.yml` – CI: tests, builds the signed APK, publishes the release.
