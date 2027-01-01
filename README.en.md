# Fiche

[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)
[![Icon license: CC BY-SA 4.0](https://img.shields.io/badge/icon_license-CC_BY--SA_4.0-orange.svg)](docs/icon/LICENSE)
[![](https://img.shields.io/badge/powered_by-dsh-4D6BFE?style=flat-square&logo=deepseek&logoColor=white)](https://github.com/deepseek-ai/deepseek-harness)
[![CI](https://github.com/mlkgrnt/Fiche/actions/workflows/ci.yml/badge.svg)](https://github.com/mlkgrnt/Fiche/actions/workflows/ci.yml)

[简体中文](README.md) | **[English](README.en.md)** | [Español](README.es.md) | [Français](README.fr.md)

<img src="docs/icon/icon.svg" width="96" align="right" alt="Fiche icon" />

Fiche is a standalone native Android flashcard app (Kotlin + Jetpack Compose + Material3) that brings Anki decks (`.apkg`) into a clean native interface: **local import, re-typesetting by field role, and FSRS-6 scheduling**, with **multiple-choice answering, `.apkg` migration backups that carry study progress, and per-package stats and Card Library**.

- Current version: **v1.1.1** (Android 13+ / API 33+; code GPL-3.0, icon CC BY-SA 4.0)
- Offline by default: no account login, no ads, no Anki template / CSS / JS rendering; data stays on this device
- The name comes from the French *fiche* (index card)

## Features

### Study and review

- **FSRS-6 scheduling**: aligned with py-fsrs (including golden-sequence unit tests); four-button grading (Again / Hard / Good / Easy) with interval previews; optional custom grading intervals (minutes / hours / days); swipe left on a deck for "↻ Reset / ✓ Mastered".
- **Five native layouts**: `Vocabulary`, `Basic Q&A`, `Cloze`, `Multiple choice`, `Fields` (fallback list of all fields).
- **Multiple choice**: automatically recognizes common structures and lets you answer through native Compose interaction — tap to select (multi-select supported) → "Check answer" for instant grading → show the explanation → then grade with the four FSRS buttons; the Card Library detail also shows the correct option. Falls back to the regular layout automatically when recognition fails. See [Multiple-choice sample analysis](docs/mcq-analysis.md) for details.
- **Stats**: new learned today / reviewed today / day streak, ratings today, cards due for review now and new cards to learn, total learned / total ratings; a 7 / 14 / 30-day upcoming review forecast bar chart and daily new / review study curves. Everything is aggregated on-device from `revlogs` and `cards.due / last_review`, with no extra tables and no network access.
- **Per-package switching**: when multiple packages exist, the Stats page and the Card Library provide a filter bar at the top with "All packages + each package"; stats, Card Library search, and deck browsing show only the selected package, and the selection is saved on-device and persists across restarts.

### Packages and content

- **Package → volume → deck**: the first-level subfolder after the package name in a deck path is a volume (e.g., `西语速通 ELE A1A2::A1`, `::A2`); packages and volumes on the Home page can each be collapsed independently, and their state persists; when there are only single-level decks, no extra hierarchy is shown. On cold start, the studied deck containing the latest-due card is expanded automatically and marked with a badge.
- **Package renaming**: only a display alias is saved; deck paths, progress, package config, and import deduplication are unchanged; the original name can be restored at any time.
- **Field model and one-to-one mapping**: 13 built-in categories — 6 fixed roles (Word / Definition / Translation / Example / Pronunciation / Image) and 7 extra categories (Part of speech / Synonym / Antonym / Collocation / Form / Etymology / Note). On import, fields are matched automatically by alias scoring; unmatched raw fields each become a separate custom field with the same name, and each field maps to only one target. In Package settings → "Front & answer fields", tap to toggle display, long-press to change the mapping / convert to a custom field / delete the mapping, or restore from deleted fields; applying a mapping rewrites the bodies from the raw fields, while cards and review progress stay unchanged.
- **Package settings**: study order (in order / shuffled), study direction (word → meaning / meaning → word), front & answer fields, single-package export to `.apkg`, delete package (after a second confirmation, clears all volumes, decks, cards, review logs, mappings, settings, and collapsed state of the package; media is kept).
- **Card Library (read-only)**: search word / definition / translation / example / extra fields / tags; browse collapsed by package and deck; tap a note to view card details (front and back rendered with the current package settings, plus study status). To change content, go back to Anki or another tool, make the edits, and re-import — learned progress is preserved.
- **Import wizard**: supports modern official exports (`collection.anki21b`, schema 18), legacy official exports (`collection.anki21`), and third-party exports (genanki, etc., `collection.anki2`). The import preview lists the package format, decks, note types, and field-matching results; re-importing the same package with unchanged fields reuses the saved mappings.

### Appearance and language

- **Theme**: follow system / light / dark; light and dark modes can each choose their own accent color (Indigo / Teal / Green / Amber / Rose / Violet / Sky), deriving the full Material 3 palette from the seed color.
- **Custom fonts**: supports `.ttf` / `.ttc` / `.otf` (up to 32 MB), with separate toggles for applying the font to the app interface and to card content; when a font is corrupt or cannot be parsed, it falls back to the system font automatically with a notice.
- **Interface languages**: Simplified Chinese / English / Français / Русский / Español, either following the system or switched manually.

### Backup and migration (`.apkg` only)

Fiche uses **Anki-compatible `.apkg`** as its only backup and migration format; the separate `.zip` backup is no longer used:

- **Export**: Settings → Backup & migration → "Export .apkg (with progress)" opens a package picker that allows exporting **all packages** or **any single package**; Package settings → Backup also offers single-package export for that package. The exported package is written as a standard Anki legacy container (meta=2, `collection.anki21`, schema 11), containing `models / decks / notes / cards / revlog` and media files along with scheduling state, ease, reps/lapses, suspended state, and review logs, and stores Anki's FSRS memory state (`s`/`d`) in `cards.data`.
- **Exact re-import into Fiche**: `.apkg` files exported by Fiche additionally contain `fiche_progress.json` (Anki ignores this entry); importing them back into Fiche restores the exact FSRS state, `suspended`, review logs, field mappings (including the choice structure), package config, and aliases; after switching phones or reinstalling, importing the file restores everything completely.
- **Importing external Anki packages**: reads `crt` and the scheduling columns — review cards restore their due dates from "creation day + due days", learning / relearning cards restore their due times, and the revlog is parsed to restore stats history; FSRS `s`/`d` in `cards.data` are used directly when present; new cards stay unlearned.
- **Progress merging**: when re-importing existing cards, local progress is preferred and only the body is updated; review logs are deduplicated by (card, time, rating).
- **Two-way interoperability with Anki**: exported `.apkg` files can be imported directly into Anki Desktop / AnkiDroid (tick "Include scheduling information" when importing); for the official `anki` Python backend verification script, see [tools/validate_export_with_anki.py](tools/validate_export_with_anki.py).
- **Import entry points**: "Import .apkg" at the bottom right of the Home page, and Settings → Backup & migration → "Import .apkg".
- **Boundaries**: no built-in AnkiWeb / AnkiHub sync; `.colpkg` support is not guaranteed. WebDAV backup may be added in the future.

## Quick start

1. Download the latest `fiche-x.y.z.apk` from [Releases](https://github.com/mlkgrnt/Fiche/releases).
2. On your phone, allow your browser / file manager to "install unknown apps", then tap the APK to install.
3. On first launch, tap "Choose .apkg file"; if you already have decks, tap "Import .apkg" at the bottom right.
4. To upgrade, install the new APK directly, or open Settings → About & updates → Download & updates in the app; **decks and review progress are preserved**.

> Release builds are signed with a fixed release key; debug builds use a different signature from release builds and cannot be installed over each other. Uninstalling the app deletes all on-device data, so export an `.apkg` first.

## Screenshots

<p>
  <img src="docs/screenshots/home.png" width="200" alt="Home: packages → volumes → decks" />
  <img src="docs/screenshots/stats.png" width="200" alt="Stats: new learned today / reviews and upcoming review forecast" />
  <img src="docs/screenshots/stats-history.png" width="200" alt="Stats: last 30 days study curve" />
  <img src="docs/screenshots/card-custom-fields.png" width="200" alt="Study card" />
  <img src="docs/screenshots/note-detail.png" width="200" alt="Card Library: read-only card details" />
  <img src="docs/screenshots/settings-star.png" width="200" alt="Settings: About & updates" />
</p>

## `.apkg` support scope

| Form | Recognized by | Supported content |
| --- | --- | --- |
| Modern official export (meta=3) | `collection.anki21b` (zstd) + schema 18 tables | Note types / templates / CSS, decks, notes, cards, media manifest (protobuf) + compressed entries matched by SHA-1 |
| Legacy official export (meta=2) | `collection.anki21` (or `anki2`) + `col.models/decks` JSON | Same as above, with media mapped via JSON |
| Third-party export (genanki, etc.) | `collection.anki2`, no `meta` | Same as above |

Implementation notes:

- Hand-written minimal protobuf wire decoder (`ProtoReader`), with no AGPL `.proto`-generated code.
- zstd decompression uses `com.qyntrax:unzstd` (pure Java, `VarHandle`, requires API 33+ → minSdk 33).
- schema 18's Anki custom `COLLATE unicase` is rewritten on a temporary copy; `\x1f` in deck names is normalized to `::`.
- Parsing, export, and backup validation are all done locally; export SQLite writes are completed in a single transaction.

## Capability boundaries

### Rendering and templates

- Does not execute Anki template HTML/CSS/JS, conditional templates (`{{#Field}}`), filters (except `{{cloze:...}}`), or custom scripts; cards are typeset natively by Fiche according to field mappings and layout, and are not pixel-for-pixel replicas of Anki cards.
- Multiple templates of a note type are merged into one layout; `ord` is only used for cloze cards to select the cloze index.
- HTML keeps only a semantic subset: paragraphs, headings, bold / italic, lists, quotes, code, images, line breaks; `[sound:]` is extracted into an audio area; LaTeX is displayed as monospaced text; styles and scripts are dropped.
- Image Occlusion has no dedicated support; `.colpkg` (Anki collection backup) support is not guaranteed; very large packages are parsed in memory and are not streaming-optimized for hundreds of MB.
- Multiple choice does not execute template JS, does not shuffle option order, renders options as plain text, and implements no partial credit; when recognition fails, it falls back to the regular layout. For samples and structure notes, see [docs/mcq-analysis.md](docs/mcq-analysis.md).

### Scheduling and interoperability

- After import, scheduling is handled by Fiche's built-in **FSRS-6**. Anki's review due dates, learning due times, `reps/lapses`, suspended state, FSRS `s`/`d` in `cards.data`, and revlog are restored; when there is no FSRS state, stability / difficulty are approximated from `ivl` and ease. Afterward, due dates are not guaranteed to match Anki's.
- Only supports exporting Anki-compatible `.apkg` and importing it into Anki / AnkiDroid; it does not write back directly to an existing local Anki collection, and does not implement AnkiWeb / AnkiHub account sync.
- Does not read Anki deck options such as daily new-card / review limits, learning steps, or ease bonus; filtered / dynamic decks are imported as ordinary decks, and filter criteria are not recalculated.
- Does not support creating or merging decks in the app; deck structure comes from the imported `.apkg`. The Card Library is read-only: notes cannot be edited and single-card progress cannot be reset.

### Data and privacy

- Fully offline by default: apart from manually checking for updates / downloading the APK, no network requests are made; external links such as GitHub / Star on the Settings page are only handed to the system browser to open. There are no accounts, tracking, stats uploads, or ads.
- Update checks visit `api.github.com/repos/mlkgrnt/Fiche/releases/latest`, and downloads visit Release assets; when direct GitHub access fails, it tries the `gh-proxy.org`, `gh-proxy.com`, and `ghfile.geekertao.top` mirrors in order, and the UI indicates the source. Mirrors only receive public Release requests and carry no account or user data.
- Does not check for updates automatically or download in the background; only recognizes the first `.apk` asset in a Release, and installation requires allowing "install unknown apps".
- Clearing all data deletes decks, notes, cards, review logs, and media; theme, fonts, grading intervals, and package settings are kept.
- Font files are limited to 32 MB; when they cannot be parsed, it falls back to the system font; emoji, icons, or glyphs missing from the font are displayed with the system fallback.

## Data and storage

- Local SQLite (`FicheDb`, schema **v6**): `decks` / `notes` (with `raw_fields`, `choice`) / `note_types` (with `roles`, `custom_fields`, `disabled`, `choice_spec`) / `cards` / `revlogs` / `meta`.
- `meta` stores: theme, custom font name and scope (`font_use_ui` / `font_use_cards`), grading intervals, package config (`package_config:<package name>`), Home collapsed state (`home_expanded` / `home_expanded_volumes`), package aliases (`package_alias:<package name>`), the selected package for Stats / Card Library (`stats_package` / `browse_package`, empty value = all).
- Database upgrades run automatically: v4 → v5 migrates old mappings to the strict one-to-one model; v5 → v6 adds `note_types.choice_spec` and `notes.choice` (with an idempotent column-addition check, completed before the mapping migration), preserving existing cards and review progress.
- Exported `.apkg` files additionally include `fiche_progress.json` (exact FSRS, logs, mappings, choice structure, package config, aliases) for exact re-import into Fiche; Anki ignores this entry.
- Stored in the app's private directory, with no storage permission requested; import and export read and write user-specified locations through the system file picker.

## Project structure

```
app/     Android app (Compose + Material3)
  data/    FicheDb / FicheMigration / AndroidSqlDriver / FicheStore / Domain / PackageImporter / StudyStats
           AnkiTransfer (Anki scheduling mapping, Fiche extension codec, PackageExporter)
  ui/      FicheApp / FicheController / Screens / Blocks / FieldMappingDialogs / Accents
  ui/theme/Theme, ThemePalette, CustomFont
  update/  Updater (GitHub Releases checks, APK download, and backup mirrors)
  i18n/    UI strings in five languages
apkg/    Pure-JVM .apkg parsing and export module (ProtoReader, zstd media, legacy Anki schema 11 export)
srs/     Pure-JVM FSRS-6 scheduler (aligned with py-fsrs)
render/  Pure-JVM degraded HTML parser, field mapping and one-to-one model, five layouts (including multiple-choice ChoiceParser)
docs/    Screenshots, multiple-choice analysis (mcq-analysis.md), release notes for each version (release-notes/)
samples/ Test deck scripts and community samples (samples/community/mcq includes ATTRIBUTION.md)
tools/   validate_export_with_anki.py (validates exported packages with the official Anki backend)
.github/workflows/  CI and Release APK workflows
```

## Build and test

Environment: JDK 17, Android SDK (`local.properties` points to the SDK, containing `platforms;android-37.0` and `build-tools;37.0.0`), Gradle 8.13 wrapper.

```bash
./gradlew :apkg:test :srs:test :render:test :app:testDebugUnitTest   # 84 unit tests
./gradlew :app:assembleDebug                                        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease                                      # requires keystore.properties, see below
```

Unit test distribution (84 in total, all passing):

| Module | Count | Coverage |
| --- | --- | --- |
| `:apkg` | 7 | Modern / legacy / third-party `.apkg` parsing, zstd and protobuf media manifest, `ProtoReader`, Anki-compatible export round-trip (scheduling / revlog / media) |
| `:srs` | 6 | FSRS-6 alignment with py-fsrs golden sequences, four-button grading, state transitions |
| `:render` | 26 | Degraded HTML, automatic field matching and one-to-one mapping, custom card fronts / reverse / cloze; `ChoiceTest` (5: star markers, answer text, letter answers, bitmask multi-select, invalid fallback) |
| `:app` | 45 | `UpdaterTest` (12), `HomeGroupingTest` (5), `FieldMappingStoreTest` (7), `StudyStatsTest` (6), `StringsTest` (6), `ThemePaletteTest` (3), `AnkiTransferTest` (6: Anki state / log mapping, export scheduling conventions, extension codec and choice structure storage) |

Release signing: create `keystore.properties` in the repository root (already in `.gitignore` — **do not commit**):

```properties
storeFile=E:/path/to/fiche-release.keystore
storePassword=******
keyAlias=fiche
keyPassword=******
```

When this file exists, `assembleRelease` signs with it automatically (`storeFile` relative paths are resolved from the repository root); when it does not exist, an unsigned APK is produced.

Local note (when paths contain Chinese characters):

```bash
cd /x/better-anki && GRADLE_USER_HOME='E:\fiche-tools\gradle-home' ./gradlew :app:assembleDebug
```

`gradle.properties` already sets `android.overridePathCheck=true`; `GRADLE_USER_HOME` must not point to a directory containing Chinese characters. Dependency versions are pinned to AGP 8.13.2 / Kotlin 2.2.21 / Gradle 8.13, Compose BOM 2025.06.01, core-ktx 1.16.0, activity-compose 1.10.1, lifecycle 2.9.1, kotlinx-serialization-json 1.9.0; compileSdk 37 / targetSdk 36 / minSdk 33.

## CI/CD

- **CI** ([.github/workflows/ci.yml](.github/workflows/ci.yml)): on pushes to `main`, pull requests, and manual triggers, it uses the runner's bundled Android SDK and installs `platform-tools`, `platforms;android-37.0`, and `build-tools;37.0.0`; runs all JVM unit tests, then builds and uploads `fiche-debug-apk` and the test reports.
- **Release** ([.github/workflows/release.yml](.github/workflows/release.yml)): on pushing a `v*` tag or manual triggers, it runs all unit tests first, then builds a signed Release APK with the keystore from Secrets and publishes it as `fiche-X.Y.Z.apk`.
- **Release conventions**: titles are always `Fiche vX.Y.Z`; the short description is read from `docs/release-notes/vX.Y.Z.md` (a minimal default description is generated when the file does not exist), and auto-generated commit lists are not used. See [v1.1.1 release notes](docs/release-notes/v1.1.1.md) for an example.
- Configure the following Secrets in the GitHub repository under **Settings → Secrets and variables → Actions**:

  | Secret | Contents |
  | --- | --- |
  | `ANDROID_KEYSTORE_BASE64` | base64 of the release keystore file (`base64 -w0 fiche-release.keystore`) |
  | `KEYSTORE_PASSWORD` | keystore password |
  | `KEY_ALIAS` | key alias (e.g., `fiche`) |
  | `KEY_PASSWORD` | key password |

## Version history

- **v1.1.1** — Streamlined backup and migration: removed the AnkiWeb / AnkiHub settings section and all `.zip` backup import/export, unifying on `.apkg`; exporting `.apkg` from Settings now lets you choose all packages or a single package; normalized README structure and content; standardized Release titles to `Fiche vX.Y.Z` and adopted short release notes; 84 unit tests.
- **v1.1.0** — Per-package switching for Stats / Card Library; Anki-compatible `.apkg` import/export with progress and exact re-import into Fiche; native multiple-choice layout and answering; multilingual README, badges, and GitHub Actions CI/CD; schema v6.
- **v1.0.0** — Five-language interface (Chinese / English / French / Russian / Spanish); UI copy unified on "卡组" (deck); independent light and dark accent colors; added `StringsTest` and `ThemePaletteTest`.
- **v0.10.0** — New "Stats" page in the bottom navigation: new learned today / reviewed today, day streak, upcoming review forecast bar chart, last 7 / 14 / 30-day study curves; added "Star Fiche" to the Settings page.
- **v0.9.0** — Card Library changed to read-only search and browsing, with new "Card details"; the Home import button hides automatically on scroll; "Latest due" counts only learned cards.
- **v0.8.0** — Field model changed to strict one-to-one mapping; unmatched fields become custom fields; Package settings support long-press mapping edits, adding / restoring fields, and deleting a single package; custom fonts get separate UI / card toggles; schema v5.
- **v0.7.0** — Three-level package → volume → deck structure; package renaming; cold-start location of the latest due; update-mirror fallback.
- **v0.6.0** — Custom fields and fonts; update checks and APK download page; schema v4.
- **v0.5.0** — Swipe left on a deck to reset / mark mastered; custom grading intervals; schema v3.
- **v0.4.0** — Package collapsing and bottom navigation; Package settings and Card Library refactor.
- **v0.3.0 / M3** — Card Library search, themes, backup export, and clearing data.
- **v0.2.0 / M2** — `:srs` / `:render` integrated, media extraction, and four layouts.
- **v0.1.0 / M1** — `.apkg` parsing, FSRS-6, degraded rendering, SQLite data layer, import wizard, and study screen.

## Roadmap

- Consider adding WebDAV backup / restore
- Delete individual decks; suspend / archive cards
- More real-world `.apkg` and multiple-choice deck regression samples

## License

- **Code and application**: [GPL-3.0](LICENSE).
- **Fiche icon** (`docs/icon/icon.svg` and its Android vector derivatives; see [docs/icon/README.md](docs/icon/README.md)): [CC BY-SA 4.0](docs/icon/LICENSE), attributed to **mlkgrnt (Fiche)**. CC BY-SA 4.0 is one-way compatible with GPLv3, so the icon can ship with the GPL-3.0 app; when reusing or adapting the icon on its own, follow the attribution and share-alike requirements. The license grants no trademark rights and implies no endorsement.

Fiche is an independent project and is not affiliated with Anki, AnkiDroid, AnkiWeb, or AnkiHub; Anki is a trademark of Damien Elmes. Other language versions: [简体中文](README.md) / [Español](README.es.md) / [Français](README.fr.md).
