# BicLogLish

English · Bikol · Tagalog dictionary for Android, built for learning Central Bikol.

## Install on your phone

1. On your phone, open **https://github.com/shaunzorr/BicLogLish/releases/latest** (log in to GitHub first; the repo is private).
2. Tap **BicLogLish.apk**, open the download, and allow "install unknown apps" for your browser when asked.
3. New builds install over the old one; your saved words are kept.

Each release also has `BicLogLish-debug.apk`: a debug build (shown as "BicLogLish Debug") that installs as a separate app next to the normal one. Both are signed with the key committed in `app/release.keystore`, so there is nothing to set up.

Every push to `main` (or a `claude/*` branch) builds a new APK and publishes it as a GitHub release automatically.

## Features

- Search in any of the three languages at once, or filter to one; ignores case and accents.
- Browse by topic (greetings, food, verbs, family, false friends in notes...).
- Entry pages with notes, example sentences and "false friend" warnings (words that mean something different in Tagalog).
- Flashcards: English → Bikol, Tagalog → Bikol or Bikol → English, by topic or just your saved words.
- Save favourites, and add your own words (stored on the phone).

## Editing the dictionary

All built-in words live in [`app/src/main/assets/dictionary.tsv`](app/src/main/assets/dictionary.tsv), a tab-separated file you can open in Excel / Google Sheets.
Columns: `english, bikol, tagalog, pos, category, note, example_bikol, example_english`.
Keep the `english` and `bikol` text of an existing row stable if you can: the row's id (used for favourites) is built from them.

The word list is Central Bikol (Naga/Legazpi standard). It was compiled without a native-speaker review, so check anything important with a Bikolano speaker and fix rows as you go.

## Project layout

- `core/` – plain Kotlin: data model, TSV codec, search engine, flashcard and word-of-the-day logic, with unit tests.
- `app/` – Android app (Jetpack Compose): `data/` repositories, `di/` container, `ui/<feature>/` screen + ViewModel per feature.
- `.github/workflows/build-apk.yml` – CI: tests, builds the signed APK, publishes the release.
