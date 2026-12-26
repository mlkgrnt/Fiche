# Fiche

[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)
[![](https://img.shields.io/badge/powered_by-dsh-4D6BFE?style=flat-square&logo=deepseek&logoColor=white)](https://github.com/deepseek-ai/deepseek-harness)
[![CI](https://github.com/mlkgrnt/Fiche/actions/workflows/ci.yml/badge.svg)](https://github.com/mlkgrnt/Fiche/actions/workflows/ci.yml)

[简体中文](README.md) | **[English](README.en.md)** | [Español](README.es.md) | [Français](README.fr.md)

<img src="docs/icon.svg" width="96" align="right" alt="Fiche icon" />

Tuck an Anki deck (`.apkg`) into one clean card.

Fiche is a standalone native Android flashcard app (Kotlin + Jetpack Compose + Material3): **it imports `.apkg` files locally, re-typesets cards by field role, and schedules reviews with FSRS-6**, and it supports **multiple-choice answering, Anki-compatible migration with study progress, recoverable backups, and per-package stats / card library**. The name comes from the French *fiche* (index card). It is offline by default and stores no AnkiWeb / AnkiHub account credentials; it only opens the network or a browser when the user explicitly taps an update / download, Star, or external-link button.

Current version: **v1.1.0** (Android 13+, GPL-3.0)

<p>
  <img src="docs/screenshots/home.png" width="200" alt="Home: packages → volumes → decks (three bottom tabs)" />
  <img src="docs/screenshots/stats.png" width="200" alt="Stats: new today / reviews and upcoming review forecast" />
  <img src="docs/screenshots/stats-history.png" width="200" alt="Stats: last 30 days study curve" />
  <img src="docs/screenshots/settings-star.png" width="200" alt="Settings: About & updates (including Star Fiche) above the danger zone" />
  <img src="docs/screenshots/note-detail.png" width="200" alt="Card library: read-only card details" />
  <img src="docs/screenshots/custom-fields.png" width="200" alt="Package settings: built-in fields and custom fields grouped" />
  <img src="docs/screenshots/card-custom-fields.png" width="200" alt="Study card" />
  <img src="docs/screenshots/font.png" width="200" alt="Interface / card toggles for custom fonts" />
</p>

## What it is and what it isn't

AnkiDroid's card view relies on a WebView to render user templates in HTML/CSS/JS. Fiche does not build a template engine: **on import it splits each note into field roles, then re-typesets it with native Compose components**. That makes it cleaner and more controllable, but it also means the result is **lossy**.

- **What it is**: an offline reader / flashcard review tool for `.apkg` files; after import it automatically matches built-in fields, and every unmatched raw field becomes its own custom field (one-to-one mapping); supports custom fonts and themes, on-device study stats; built-in update checks and APK downloads.
- **What it isn't**: a full Anki replacement or an automatic sync client; it does not render Anki templates / CSS / JS; it has no built-in AnkiWeb / AnkiHub account sync, and no AI, subscriptions, or ads.

## Features

- **Per-package switching for Stats and Card Library** (v1.1.0): when more than one package exists, a filter bar appears at the top of the Stats page and the Card Library with "All packages + each package"; today's stats, the upcoming forecast, the study curve, and the Card Library's deck list, expanded notes, and search results all count / show only the selected package. The selection is saved on-device and persists across restarts; if the selected package is deleted, it automatically falls back to All packages.
- **Anki-compatible migration with progress** (v1.1.0):
  - **Export**: Settings → Backup → "Export Anki-compatible package .apkg", or Package settings → Backup → "Export this package's .apkg (with study progress)". Writes the official Anki legacy container (meta=2, `collection.anki21`, schema 11) and the standard `models/decks/cards/revlog`, including due dates, intervals, ease, reps/lapses, suspended state, and review logs, and writes Anki's FSRS memory state (`s`/`d`) into `cards.data`; media is carried along as well.
  - **Official Anki verification**: when the package is imported with the official `anki` Python backend and `with_scheduling=True` enabled, review cards' type / queue / due / ivl / factor / reps / lapses and revlog are all preserved. See `tools/validate_export_with_anki.py` for the reproduction script.
  - **Import**: reads Anki's `crt` and scheduling columns: review cards recover their due dates from Anki's "creation day + due days", learning / relearning cards recover their due times, and Anki's revlog is parsed to rebuild stats history; FSRS `s`/`d` in `cards.data` are used directly when present; new cards are imported as unlearned.
  - **Exact round-trip of Fiche exports**: `.apkg` files exported by Fiche additionally carry `fiche_progress.json` (Anki ignores this entry), so importing them back into Fiche restores the exact FSRS state, `suspended`, review logs, tuned field mappings, package config, and aliases; when re-importing existing cards, local progress is still preferred, and logs are deduplicated by card / time / rating.
  - The import preview and completion page show "Includes Fiche study progress and field mappings", the number of cards with imported study progress, and the number of review log entries.
- **Backup and restore** (v1.1.0): Settings → Backup can export a restorable `.zip` (`fiche.db` + `media/` + `fiche-backup.json` manifest); "Restore from backup .zip" first checks the file, database integrity, and backup version, and shows the package / card / review-log counts; after the user confirms, it replaces the database and media as a whole, automatically keeps a rollback copy before replacing, and rolls back and reopens the original data if anything fails. Backups from older schemas (e.g., v5) are automatically migrated to v6 after restore.
- **AnkiWeb / AnkiHub migration path** (v1.1.0): AnkiWeb sync and AnkiHub subscriptions use their own non-public protocols, and Fiche **does not store account passwords or pretend to be a sync client**. Settings provides an "AnkiWeb / AnkiHub" card: you can import a compatible `.apkg` from AnkiWeb / AnkiHub to restore progress, and it presents a bridge flow — one-click export of a progress-carrying `.apkg` → import in Anki / AnkiDroid (tick "include scheduling information") → sync to AnkiWeb — plus links to the official sites. See [docs/ankiweb-ankihub.md](docs/ankiweb-ankihub.md) for details.
- **Multiple choice** (v1.1.0): adds a `Multiple choice` layout that automatically recognizes common deck structures: a single `Options` field (separated by newlines / `<br>`, with the correct item marked by `*` / `✓` / `[x]`, etc.), `Options` + `Correct Answer` / `Answers` (a letter, the full option text, or a `0/1` bitmask), or separate option fields `A..J` / `Option 1..N` + an answer field. On the study screen you tap to select first (multi-select supported) → "Submit answer" grades instantly and shows the correct item and explanation → then grade with the four FSRS-6 buttons; the Card Library detail shows the correct option. If recognition fails, it automatically falls back to the regular layout. See [docs/mcq-analysis.md](docs/mcq-analysis.md) for the research samples and analysis.
- **Multilingual README, badges, and CI/CD** (v1.1.0): the README now opens with a GPL-3.0 license badge, the official `powered by dsh` badge, and a CI status badge; three complete translations are provided: [English](README.en.md) / [Español](README.es.md) / [Français](README.fr.md); GitHub Actions automatically runs all unit tests, builds the debug APK, and signs and publishes the Release APK using Secrets when a `v*` tag is pushed.
- **Importing `.apkg`**: supports modern official exports (`collection.anki21b`, schema 18), legacy official exports (`collection.anki21`), and third-party exports (genanki, etc., `collection.anki2`). The import preview lists the package format, decks, note types, and automatic field-matching results (unmatched fields are automatically created as custom fields); for the same package with unchanged raw fields, re-importing **reuses the saved field mappings**. Deduplication is by `guid`: re-imports only update content and **keep existing review progress**; media extraction includes path-traversal protection.
- **Package → volume → deck** (v0.7.0)
  - The first-level subfolder under a package in the deck path is a **volume** (e.g., `西语速通 ELE A1A2::A1`, `::A2`); Home displays three levels, packages and volumes can each be collapsed independently, and the collapsed state persists so the next launch looks the same.
  - Packages with only direct decks show no redundant level; decks inside a volume are indented to show their in-volume path while keeping the leaf name.
  - **Rename package**: Home package row → Settings → "Rename". This only changes the display name inside Fiche, not the deck path, so study progress, package config, and import deduplication are unaffected; Package settings shows the "Original name"; clearing the name or tapping "Restore original name" restores it; re-importing the same `.apkg` still lands in this package.
  - **Auto-locate the latest due**: on cold start, among **already reviewed** due cards it finds the one with the latest due time, automatically expands its package and volume, and scrolls to the corresponding deck, which gets a "Latest due" badge; decks that have never been studied (all new cards) never show this marker. Returning to Home from the study screen, Package settings, or Card Library keeps the previous scroll position.
- **Field model and one-to-one mapping** (v0.8.0)
  - 13 built-in categories: 6 fixed roles (`Word / Definition / Translation / Example / Pronunciation / Image`) + 7 extra categories (`Part of speech / Synonym / Antonym / Collocation / Form / Etymology / Note`); the v0.6 "Extra" category has been removed.
  - **Automatic matching on import, one-to-one mapping**: each raw field maps to exactly one target — a built-in category, a custom field, or "Unused". No built-in category or custom field is shared by two raw fields.
  - On import, built-in categories are matched automatically by alias scoring: matched fields are kept; **all remaining unmatched fields are automatically created as same-named custom fields** (e.g., "Example translation", "Base form", "Irregular forms", "Source" each become their own section); if no headword was matched, the first unused field is set as the headword.
  - **Adjust directly in Package settings**: "Card front and answer fields" is divided into "Front display" and "Answer display" blocks, each further split into "Built-in fields" and "Custom fields"; **tap** a field to toggle whether it shows on that side, **long-press** a field to open the single-field mapping editor: change it to another built-in category, change it to a custom field (with an editable display name), or delete the mapping. An occupied built-in category is swapped (if the current field is also a built-in field) or the other field is set to Unused.
  - "＋ Add custom field" lets you directly pick any raw field to create a custom field; raw fields whose mappings were deleted are collected in the "Deleted fields" area and can be restored with a tap. Deleting a mapping does not delete the imported raw field data.
  - Multiple note types can be switched at the top of Package settings; applying a mapping rewrites that note type's bodies from `notes.raw_fields`, while **cards and review progress stay unchanged**.
- **Layouts**: `Vocabulary` / `Q&A` / `Cloze` / `Multiple choice` / `Fields` (fallback list of all fields).
- **Package settings** ("Settings" on the right of each Home package row): study order (in order / shuffled), study direction (word → meaning / meaning → word), card front and answer fields (custom display toggles, layout switching, long-press mapping editing, add custom field), backup (export a single package `.apkg` with progress), danger zone → delete package.
- **Review**: FSRS-6 scheduling (aligned with py-fsrs, with golden-sequence unit tests); four-button grading (Again / Hard / Good / Easy) with interval previews; custom grading intervals (minutes / hours / days); swipe left on a deck for "↻ Reset / ✓ Learned".
- **Stats** (v0.10.0, "Stats" in the bottom navigation):
  - **Today**: new learned today (cards whose first review happened today), reviewed today (cards learned earlier and reviewed again today), and day streak; below are ratings today, due for review now, new cards to learn, and total learned / total ratings.
  - **Upcoming review forecast**: using learned cards' next due times, sums how many cards are due each day over the next 7 / 14 / 30 days starting today (bar chart; overdue cards count toward today); new cards to learn (never reviewed) are counted separately and not mixed into the forecast — they enter scheduling only after you start studying them.
  - **Study curve**: daily "new / review" dual-line chart over the last 7 / 14 / 30 days (drawn with Canvas, colored to follow the light / dark theme); the same card on the same day is counted once, while ratings are counted separately.
  - Everything is computed on-device by the pure function `StudyStatsCalculator` from `revlogs` and `cards.due / last_review`, with no extra database writes and no network access.
- **Multilingual UI** (v1.0.0): ships with five interface locales — Simplified Chinese / English / Français / Русский / Español — switchable in "Settings → Language" or set to "Follow system" (matched by system language, unknown languages fall back to English); built-in field titles on cards, grading buttons and interval previews, and update-check / download errors also switch with the language; the UI copy consistently uses "deck" (卡组).
- **Independent light / dark accent colors** (v1.0.0): "Settings → Appearance" lets you choose accent colors for light mode and dark mode separately (Indigo / Teal / Green / Amber / Rose / Violet / Sky), with `ThemePalette` deriving the full Material 3 palette (primary / container / surface / outline, etc.) from a seed color; on "Follow system", the matching accent color follows light/dark automatically.
- **Delete package** (v0.8.0): Package settings → Danger zone → "Delete this package" permanently deletes, after a second confirmation, all volumes, decks, notes, cards, and review logs under that package, as well as its rename alias, field mappings, display settings, and collapsed state; other packages and global settings are unaffected, and media files are not cleaned up automatically.
- **Card Library (read-only, v0.9.0)**: search (word / definition / translation / example / extra fields / tags); browse decks and notes collapsed by package → deck; tap a note to open **read-only "Card details"**: renders each card's front and answer per the current package settings and shows its study status. Editing notes, deleting notes, or resetting single-card progress is not offered — to change content, edit in Anki or another tool and re-import (learned progress is preserved).
- **Import button auto-hides** (v0.9.0): the "Import .apkg" button at the bottom right of Home collapses automatically while scrolling down the list, and reappears when scrolling up or returning to the top; the empty state keeps only the centered "Choose .apkg file" button.
- **Appearance**: follow system / light / dark; **custom fonts** (`.ttf` / `.otf`) can be chosen to apply to the **app UI or card content separately** (two independent toggles, both on by default; with both off the font is kept but rendered with the system default); when a font is corrupt or cannot be parsed, it automatically falls back to the system default font with a notice.
- **On-device data**: export / restore backup `.zip`, clear all data (keeps theme, font, grading intervals, and package settings).
- **Download and updates**: Settings → About & updates (located above "Danger zone") → "Download & updates". Manually check the latest version on GitHub Releases, download the `.apk` in-app, and get guided installation; includes repo and releases page entries. **When direct GitHub access fails or is rate-limited, it automatically switches to backup mirrors** (`gh-proxy.org` / `gh-proxy.com` / `ghfile.geekertao.top`); both update checks and APK downloads fall back automatically, and the UI labels it "Update info fetched through backup mirror" / "· backup mirror". The same card has a "Star Fiche" button (hands the GitHub repo to the system browser to open), with the tagline "Give Fiche a Star, please, meow!"

## Capability boundaries

This section spells out what Fiche explicitly **does not do** or **does not guarantee**, to prevent misunderstandings.

### Import and rendering

| Item | Notes |
| --- | --- |
| Templates / CSS / JS | **Not used at all.** Anki note templates (Front/Back Template) and stylesheets are ignored on import; cards are re-typeset by Fiche from the field mapping and layout, not reproduced pixel for pixel from Anki cards. |
| Template logic | Does not execute Anki conditional templates (`{{#Field}}`), filters (other than `{{cloze:...}}`), or custom scripts. |
| One note type with multiple templates | Merged into the same layout; `ord` is only used to choose the cloze index for Cloze cards. |
| Note types | Only note types used by **imported notes** are saved; decks / note types / templates that were not imported never appear in Fiche. |
| HTML degradation | Keeps only a semantic subset: paragraphs, headings, bold / italic, lists, quotes, code, images, line breaks; `[sound:]` is extracted into an audio area; LaTeX is displayed as monospaced text; unknown tags, scripts, and inline styles are dropped. |
| Media | Extracts and displays images and audio; other media types are stored but not displayed. |
| Image Occlusion | No dedicated support; handled as ordinary fields / images. |
| Multiple choice | Supports native answering and instant grading for common field conventions; does not execute template JS, does not shuffle option order, renders options as plain text, and implements no partial credit; when a proprietary convention cannot be recognized, it automatically falls back to the regular layout (see [docs/mcq-analysis.md](docs/mcq-analysis.md)). |
| `.colpkg` (Anki collection backup) | **Not guaranteed to be supported**; use exported `.apkg` deck packages instead. |
| Very large packages | Parsing happens in phone memory and is not streaming-optimized for packages of hundreds of MB. |

### Scheduling and review

| Item | Notes |
| --- | --- |
| Scheduling algorithm | After import, all cards are scheduled by Fiche's built-in **FSRS-6**. Anki's review due dates (`crt` + `due` days), learning due times, `reps/lapses`, and suspended state are restored; when `cards.data` has FSRS `s`/`d`, those are used directly, otherwise stability / difficulty are approximated from `ivl` and ease. After import, Fiche keeps scheduling with its own FSRS-6, and due times **are not guaranteed to match** Anki's afterward. |
| Write-back | Supports exporting **Anki-compatible `.apkg`** (with scheduling columns, FSRS memory state `cards.data`, revlog, and media), which can be imported into Anki / AnkiDroid and synced to AnkiWeb; does not do automatic AnkiWeb sync, AnkiHub login, or direct write-back to an existing local Anki collection. |
| Deck options | Does not read Anki deck options such as daily new-card limits, review limits, learning steps, or ease bonus; Fiche uses its own FSRS-6 default parameters and optional fixed grading intervals. |
| Filtered decks / dynamic decks | Imported only as ordinary decks; filter criteria are not recalculated. |
| Note editing | The Card Library is read-only: you can search and browse cards, but cannot modify note text or tags in-app or reset single-card progress; to make changes, edit in Anki or another tool and re-import (learned progress is preserved). |
| Note type / deck management | Does not support creating decks, moving cards, or merging decks in-app; deck structure comes from the imported `.apkg`. |
| Backup and restore | Supports `.zip` export and restore (database + media + manifest); restoring replaces all local packages, progress, media, and settings as a whole and requires a second confirmation, rolling back on failure. Backups **do not include custom font files** or downloaded APKs; no automatic cloud backup is implemented. |
| AnkiWeb / AnkiHub | No account login, auto-sync, or shared-deck subscriptions (neither has a public stable API for third-party backups); provides two-way progress-carrying `.apkg` import/export + the official Anki / AnkiDroid bridge flow; see [docs/ankiweb-ankihub.md](docs/ankiweb-ankihub.md) for details. |

Stats definitions (v1.1.0):

- "New learned today" = the number of cards whose first review happened today (multiple ratings on the same day still count once); "Reviewed today" = the number of cards rated at least once today whose first review was before today; "Ratings today" = the number of rows in today's `revlogs`. The history curve is aggregated day by day using the same definitions.
- The forecast counts only cards that have been reviewed (`last_review` non-empty) and are not suspended, bucketed by which local calendar day `due` falls on; anything due earlier than today is grouped into today; anything outside the window is not shown. New cards that have never been reviewed are not counted in the forecast; only their count is shown as "new cards to learn".
- "Streak" = the number of consecutive days with review records going backward from today (or from yesterday if nothing has been reviewed today yet); not having reviewed yet today does not immediately break the streak.
- With a single package selected, all the stats above aggregate only cards and logs from decks under that package (`package name` and `package name::…`); selecting "All packages" means global.

### Field mapping and custom fields

- Alias guessing is only a convenience: English aliases are allowed to substring-match only at length ≥ 4, Chinese aliases at length ≥ 3; when guessing is wrong, just long-press a field in Package settings to change the mapping manually (the import preview only shows automatic matching results and no longer offers on-the-spot editing).
- **Strictly one-to-one**: each raw field corresponds to exactly one target (built-in category, custom field, or Unused); each built-in category and each custom field is also used by at most one raw field. When a field is changed to an already occupied built-in category: if it was itself a built-in field, the two swap; otherwise the occupied field becomes "Unused".
- Custom field bodies are stored in `notes.extras` with a category `key` (the custom field id); built-in extra categories likewise carry a `key` (the role name). After a mapping is deleted the field no longer appears on cards, but the raw field value is still kept in `notes.raw_fields`, and the body is regenerated automatically once the mapping is restored or changed to another target.
- Changing a mapping immediately rewrites the fields and `extras` of all notes of that note type (based on the saved `raw_fields`), while **card rows and review progress stay unchanged**.
- **schema v5 → v6 migration**: adds `choice_spec` to `note_types` and `choice` to `notes`; when upgrading an old database it first adds the columns (idempotent check), then runs the v4→v5 mapping migration; existing cards and progress stay unchanged.
- **schema v4 → v5 migration** (runs automatically on first launch after upgrading from an older version): the old "Extra" (`EXTRA`) field and all custom fields that were not disabled/deleted are converted into their own independent custom fields; disabled built-in categories, deleted custom fields, and disabled `EXTRA` become "Unused"; fields mapped repeatedly to the same built-in category (except the first) become custom fields; card front/answer keys in `package_config` are rewritten in sync to the new custom field ids, and old notes' `extras` are rewritten per the new mapping. v4 custom-field display names (e.g., `Conjugacion`) are preserved.
- **Deleting a package** deletes all of the package's decks, cards, review logs, orphaned notes, `note_types`, package config, and rename aliases, and clears its Home collapsed state; extracted media files and global settings (theme, font, grading intervals) are kept.

### Fonts and appearance

- Font files are capped at 32 MB and only `.ttf` / `.ttc` / `.otf` containers are supported; variable fonts and color fonts are not specifically verified.
- If a font cannot be parsed, it **automatically falls back to the system default font** with a notice, and never crashes the app.
- The scope of a custom font is controlled by two independent toggles: **app UI** (titles, buttons, lists, etc.) and **card content** (front and back text of study cards). The settings page shows the current font and "Applied to: App UI and card content / App UI only / Card content only / Not applied yet".
- Some text (such as emoji, icon glyphs, or CJK glyphs missing from the custom font) is still rendered with the system fallback font.

### Network, privacy, and updates

- **Fully offline by default**: apart from the "Download & updates" page, the app makes no network requests (the Manifest declares the `INTERNET` permission, used only for update checks and APK downloads).
- Update checks visit `api.github.com/repos/mlkgrnt/Fiche/releases/latest` by default; downloads visit the Release asset URL by default; the settings page's "Star Fiche" and the updates page's repo / releases buttons are just handed to the system browser to open — the app itself does not request those addresses.
- **Backup-mirror fallback**: when direct GitHub access fails (non-2xx HTTP, 403 rate limiting, connection timeout, DNS failure, or unparseable content), it falls back in order to three third-party reverse proxies — `https://gh-proxy.org/`, `https://gh-proxy.com/`, and `https://ghfile.geekertao.top/` (the original GitHub URL is appended verbatim after the mirror prefix) — returning as soon as the first one succeeds. Update checks and APK downloads fall back independently; if all fail, it reports "GitHub and backup mirrors are all unavailable". The mirrors are operated by third parties; Fiche sends only public Release requests, carrying no account, device information, or user data, though the requests themselves pass through the mirror servers. A repo that has no Releases yet (HTTP 404) is a definitive result and does not fall back to mirrors.
- **No automatic update checks**, and no background downloads; no analytics, tracking, accounts, or ads (the "Stats" page only reads local review logs and neither goes online nor uploads anything).
- Updates only recognize the **first `.apk` asset** in a Release and do not support incremental updates; installation requires the user to allow Fiche to "install unknown apps".
- Release builds are signed with a fixed release key; **debug builds have a different signature from release builds and cannot be installed over each other**. Uninstalling the app also deletes all local data (decks, progress, fonts).
- Version comparison only compares dotted numeric fields and ignores prerelease suffixes such as `-rc` / `-beta` (`v0.6.0` and `0.6.0-rc.1` are treated as the same version).

### Packages, volumes, and renaming

- A **volume** is only Fiche's display grouping of the deck path: the first segment after the package name is the volume (`package::volume::…deck`). Imported decks are never renamed, moved, or merged, and nothing in Anki's structure is changed; if a package has only direct decks and no subfolders, no volume is created out of thin air.
- **Renaming** only stores a display alias (`meta` table `package_alias:<original package name>`); `decks.name` and the full deck path remain untouched. Therefore backup export, study progress, package config, field mappings, and re-import deduplication all use the original package name. The alias can be edited back to the original name or cleared at any time.
- On cold start, "Latest due" counts only **already reviewed** (`last_review` non-empty), non-suspended due cards, taking the deck of the latest one by `due` descending; new cards and just-reset cards don't count (their `due` is only the import / reset time), so decks that have never been studied never show "Latest due"; if no card qualifies, it stays at the top of the list without scrolling.
- Preserving the scroll position when returning from the study screen relies on the Home list instance staying alive for the lifetime of the process; if the app is reclaimed by the system and relaunched, it returns to cold-start logic (locate the latest-due deck).
- **Deleting a package is irreversible**: the confirmation dialog lists the package's deck count and card count; after deletion the original package name is released, and re-importing the same `.apkg` produces brand-new decks with new-card progress. Deletion does not clean up extracted media files and does not affect other packages.

### Platform

- Android 13 (API 33) and above only; no iOS, desktop, or web version.
- The app UI includes five built-in languages — Simplified Chinese / English / Français / Русский / Español (follows the system by default, switchable at any time); the language of study content depends on the imported deck.

## Download and installation

1. Go to [Releases](https://github.com/mlkgrnt/Fiche/releases) and download the latest `fiche-x.y.z.apk`.
2. On your phone, allow your browser / file manager to "install unknown apps", then tap the APK to install.
3. On first launch, tap "Choose .apkg file" on Home; if you already have decks, tap "Import .apkg" at the bottom right (the button collapses automatically when scrolling down the list and reappears when scrolling up or returning to the top), then pick a package from the system file picker.

Upgrading: if an older version is installed, open "Settings → About & updates → Download & updates" in the old version, or simply install the new APK over it; **decks and review progress are preserved**.

## `.apkg` support

| Form | Recognized by | Supported |
| --- | --- | --- |
| Modern official export (meta=3) | `collection.anki21b` (zstd) + schema 18 tables | Note types / templates / CSS, decks, notes, cards, media manifest (protobuf) + compressed entries matched by SHA-1 |
| Legacy official export (meta=2) | `collection.anki21` (or `anki2`) + `col.models/decks` JSON | Same as above, with media mapped via JSON |
| Third-party export (genanki, etc.) | `collection.anki2`, no `meta` | Same as above |

Implementation notes:

- Hand-written minimal protobuf wire decoder (`ProtoReader`), with no AGPL `.proto`-generated code.
- zstd decompression uses `com.qyntrax:unzstd` (pure Java, `VarHandle`, requires API 33+ → hence minSdk 33).
- SQLite uses `sqlite-jdbc` only during tests; the app uses the framework SQLite (`AndroidSqlDriver`).
- schema 18 tables carry Anki's custom `COLLATE unicase`: before parsing, `sqlite_master` is rewritten on a temporary copy to remove that collation.
- The `\x1f` hierarchy separator in deck names is normalized to `::`.

## Field model

| Category | Constant | Storage | Notes |
| --- | --- | --- | --- |
| Word | `WORD` | Fixed column | The target word shown on the front (rendered as a large heading on Vocabulary cards) |
| Definition | `DEFINITION` | Fixed column | Explains the word in the target language |
| Translation | `TRANSLATION` | Fixed column | Native-language translation |
| Example | `EXAMPLE` | Fixed column | Example sentences / usage |
| Pronunciation | `PRONUNCIATION` | Fixed column | Phonetic transcription or pronunciation (audio is kept when audio tags are present) |
| Image | `IMAGE` | Fixed column | Image field (filename / URL / `<img>`) |
| Part of speech | `PART_OF_SPEECH` | Extra | `n. / v. / adj.`, shown as a subdued line on the front |
| Synonym | `SYNONYM` | Extra | Synonyms / near-synonyms |
| Antonym | `ANTONYM` | Extra | Antonyms |
| Collocation | `COLLOCATION` | Extra | Collocations / phrases / set expressions |
| Form | `FORM` | Extra | Inflected forms / conjugations / plurals / tenses (aliases include `conjugation`, `变位形式`, etc.) |
| Etymology | `ETYMOLOGY` | Extra | Roots and affixes / etymology |
| Note | `NOTE` | Extra | Notes / mnemonics / remarks |
| (Custom) | `CustomField(id, label)` | Extra (with `key`) | Created automatically on import for raw fields that don't match a built-in category, or added manually by the user; the name defaults to the raw field name and can be renamed; each custom field is its own section and can be toggled independently |

Additional notes:

- A raw field's target `FieldTarget` has three kinds: `BuiltIn(role)` (built-in category), `Custom(id)` (custom field), and `Unused` (unmapped / deleted). There is no notion of "disabled": deleting a mapping simply makes it `Unused`, and it can be restored or remapped to another built-in category / custom field at any time.
- Default layouts (when custom display fields are not enabled): Vocabulary card "word → meaning" front = Word + Pronunciation + Part of speech, answer = Definition / Translation / Example / Collocation / Synonym / Antonym / Form / Etymology / Note + all custom fields, with Image always last; other layouts place fields at fixed role positions or list them in field order.
- The database column `note_types.roles` stores mappings as a token array: built-in categories store the role name, custom fields store `custom:<id>`, and Unused stores the empty string `""`; `note_types.custom_fields` stores the `[{"id","label"}]` definitions; the `note_types.disabled` column is kept but always `{}` (only for compatibility with old databases).
- Custom field ids are generated from the raw field name (`cf_` + sanitized field name, with `_2`, `_3`, … added on conflict); later renames don't change the id, so `key`s in note `extras` and display checkboxes in package config don't break.
- The renderer (`CardRenderer`) no longer has a separate "Extra" section: custom field sections use the field's display name as their heading, and built-in extra categories are laid out in role order.

## Project structure

```
app/     Android app (Compose + Material3)
  data/    FicheDb / FicheMigration (v4→v5 migration) / AndroidSqlDriver / FicheStore / Domain / PackageImporter / StudyStats (pure stats computation)
           AnkiTransfer (Anki scheduling mapping, Fiche extension codec, PackageExporter) / BackupArchive / BackupManager
  ui/      FicheApp (navigation + theme) / FicheController (state machine) / Screens (including StatsScreen) / Blocks / FieldMappingDialogs
  ui/theme/Theme (MaterialTheme + card typography LocalCardTypography), CustomFont (font loading, fallback, and FontScope)
  update/  Updater (GitHub Releases checks, parsing, APK download, and backup-mirror fallback)
  src/test/ UpdaterTest, HomeGroupingTest, FieldMappingStoreTest, StudyStatsTest, StringsTest,
            ThemePaletteTest, AnkiTransferTest (progress mapping / extension codec), BackupArchiveTest (backup validation / path traversal)
apkg/    Pure-JVM .apkg parser + export module (ProtoReader, zstd media, legacy Anki schema 11 export, no Android dependencies)
srs/     Pure-JVM FSRS-6 scheduler (aligned with py-fsrs, golden-sequence unit tests)
render/  Pure-JVM degraded HTML parser + field-mapping guesser / one-to-one mapping model + five layouts (including the multiple-choice ChoiceParser, jsoup)
docs/    Icon source, UI screenshots, AnkiWeb / AnkiHub boundary notes (ankiweb-ankihub.md), multiple-choice sample analysis (mcq-analysis.md)
samples/ Scripts that generate test decks and real community samples (samples/community/mcq holds CC-BY-4.0 multiple-choice samples with ATTRIBUTION.md)
tools/   validate_export_with_anki.py (validates exported packages with the official Anki backend)
.github/workflows/ CI (unit tests + debug APK) and Release APK (signed release on v* tags)
research/ Early open-source approaches and competitor research (not part of the build)
gradle/libs.versions.toml version catalog
```

## Data and storage

- Local SQLite (`FicheDb`, schema **v6**): `decks` / `notes` (with `raw_fields`, `choice`) / `note_types` (with `roles`, `custom_fields`, `disabled`, `choice_spec`) / `cards` / `revlogs` / `meta`.
- `meta` stores: theme, custom font name and font scope (`font_use_ui` / `font_use_cards`, `"0"` = off, on by default), grading intervals, package config (`package_config:<package name>`), Home collapsed state (`home_expanded` for packages, `home_expanded_volumes` for volumes), package display aliases (`package_alias:<package name>`), and the package selected in Stats / Card Library (`stats_package` / `browse_package`, empty string = all), etc.
- `.apkg` files exported by Fiche add `fiche_progress.json` alongside the standard zip entries, recording exact FSRS state, review logs, field mappings (including choice structure), package config, and aliases; Anki ignores this entry. A backup `.zip` contains `fiche.db`, `media/<filename>`, and a `fiche-backup.json` manifest.
- Upgrading from v4 to v5 migrates automatically via `FicheMigration.v4ToV5`: `note_types`' `EXTRA` / old custom mappings / disabled categories are converted into a one-to-one mapping of "built-in + custom + unused", rewriting `roles`, `custom_fields`, and `disabled="{}"`; note bodies and `extras` keys are rewritten from `raw_fields`; old keys in `package_config` are rewritten in sync. Existing data and review progress are preserved.
- Upgrading from v3 to v4 automatically runs `ALTER TABLE note_types` to add the `custom_fields` and `disabled` columns.
- The "Stats" page adds no new tables: it directly aggregates `revlogs` (grouped by local-timezone calendar day: new / review / rating counts) and `cards.due / last_review` (next due times of learned, non-suspended cards, and the count of new cards to learn).
- Stored in the app's private directory with no storage permission requested; backup export writes to a user-specified location through the system file picker.

## Build and test

Environment: JDK 17, Android SDK (`local.properties` points to the SDK path), Gradle 8.13 (wrapper).

```bash
./gradlew :apkg:test :srs:test :render:test :app:testDebugUnitTest   # 87 unit tests
./gradlew :app:assembleDebug                                        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease                                      # requires keystore.properties, see below
```

Unit test distribution (87 in total, all passing):

| Module | Count | Coverage |
| --- | --- | --- |
| `:apkg` | 7 | Modern / legacy / third-party `.apkg` parsing, zstd and protobuf media manifest, `ProtoReader`, Anki-compatible export round-trip (scheduling / revlog / media) |
| `:srs` | 6 | FSRS-6 alignment with py-fsrs golden sequences, four-button grading, state transitions |
| `:render` | 26 | Degraded HTML, automatic field matching and one-to-one mapping, long-press remap / swap / unused / restore, custom card fronts, reverse direction, cloze, and `ChoiceTest` (5: star markers / answer text / letter answers / bitmask multi-select, invalid fallback) |
| `:app` | 48 | The original 39: `UpdaterTest` (12: version comparison, User-Agent, repo constants, mirror URL concatenation, update check and download fallback / direct success / no fallback on 404 / all fail); `HomeGroupingTest` (5: path splitting, volume grouping, direct decks coexisting with volumes, single-deck package, sorting); `FieldMappingStoreTest` (7: mapping codec and dangling-target repair, extras and legacy `EXTRA` compatibility, v4→v5 mapping / disable / duplicate-role migration, `package_config` migration); `StudyStatsTest` (6: distinguishing new today / reviews / rating counts, forecast buckets and overdue merging, range truncation, streak days, history-window zero-filling, multiple reviews on the same day); `StringsTest` (6: five-language registration and completeness, per-language interval formats, follow-system matching and fallback, unified "卡组" wording); `ThemePaletteTest` (3: light/dark tone relationships, distinct accent colors, on-color contrast); plus the new `AnkiTransferTest` (6: Anki due / learning-state / revlog mapping, export scheduling conventions, extension codec, choice-structure storage codec) and `BackupArchiveTest` (3: manifest and database validation, rejection of corrupt / newer-version / incomplete-schema backups, media path-traversal protection) |

Release signing: create `keystore.properties` in the repo root (already in `.gitignore` — **do not commit it**):

```properties
storeFile=E:/path/to/fiche-release.keystore
storePassword=******
keyAlias=fiche
keyPassword=******
```

When this file exists, `assembleRelease` signs with it automatically; when it does not exist, the output is an unsigned APK.

Local note (when paths contain Chinese characters):

```bash
cd /x/better-anki && GRADLE_USER_HOME='E:\fiche-tools\gradle-home' ./gradlew :app:assembleDebug
```

`android.overridePathCheck=true` is already set in `gradle.properties`; `GRADLE_USER_HOME` must not point to a directory containing Chinese characters.

Version pinning notes: the latest AndroidX releases such as Compose BOM `2026.12.00` require AGP 9.1+, while the project currently uses AGP 8.13.2 + Gradle 8.13, so versions are pinned to Compose BOM `2025.06.01`, core-ktx `1.16.0`, activity-compose `1.10.1`, and lifecycle `2.9.1`; kotlinx-serialization-json is pinned to `1.9.0`; compileSdk 37 / targetSdk 36 / minSdk 33.

## CI/CD

- **CI ([.github/workflows/ci.yml](.github/workflows/ci.yml))**: on pushes to `main`, pull requests, and manual triggers, runs `:apkg:test`, `:srs:test`, `:render:test`, and `:app:testDebugUnitTest` on Ubuntu + JDK 17 + Android SDK, then runs `:app:assembleDebug` and uploads the `fiche-debug-apk` and test reports.
- **CD ([.github/workflows/release.yml](.github/workflows/release.yml))**: on pushing a `v*` tag (e.g., `v1.1.0`), it first runs all unit tests, then decodes the signing key, generates `keystore.properties`, builds the signed `:app:assembleRelease`, and publishes `fiche-1.1.0.apk` as a Release asset with generated Release Notes.
- Configure the following 4 Secrets in the GitHub repo under **Settings → Secrets and variables → Actions** (never commit key files to the repo):

  | Secret | Value |
  | --- | --- |
  | `ANDROID_KEYSTORE_BASE64` | base64 of the release keystore file (`base64 -w0 fiche-release.keystore`) |
  | `KEYSTORE_PASSWORD` | keystore password |
  | `KEY_ALIAS` | key alias (e.g., `fiche`) |
  | `KEY_PASSWORD` | key password |

- If any signing Secret is missing, the Release job fails explicitly and never uploads an unsigned package. Before releasing, it is recommended to run `./gradlew :apkg:test :srs:test :render:test :app:testDebugUnitTest :app:assembleDebug` locally first.

## Version history

- **v1.1.0** — Stats / Card Library support switching between multiple packages (All + single package, selection persisted); Anki-compatible `.apkg` export with study progress (standard scheduling columns, `cards.data` FSRS state, revlog, media, verified with the official Anki backend) and Anki import progress restoration (due dates / learning state / logs / FSRS state); Fiche exports include `fiche_progress.json` for exact round-trip (state, logs, mappings, config, aliases); backup `.zip` restore with validation, second confirmation, and rollback on failure; new native multiple-choice layout and parser (star markers / answer text / letters / bitmask, multi-select supported); AnkiWeb / AnkiHub migration path and boundary notes added in Settings; README now carries GPL-3.0, powered by dsh, CI badges and English / Spanish / French translations; new GitHub Actions CI and tag-triggered Release CD; schema v6; 87 unit tests.
- **v1.0.0** — UI copy unified on "卡组" (deck); added multilingual UI (Simplified Chinese / English / Français / Русский / Español, switchable in Settings or following the system, with missing copy falling back to English); added independent accent colors for light and dark modes (7 presets, deriving a full Material 3 palette from a seed color, switching automatically with light/dark when following the system); added `StringsTest` and `ThemePaletteTest` (72 unit tests total).
- **v0.10.0** — Added the "Stats" bottom-navigation page: new learned today / reviewed today / streak, a 7 / 14 / 30-day upcoming review forecast bar chart (based on FSRS-6 due times of learned cards, overdue merged into today, new cards to learn counted separately), and 7 / 14 / 30-day daily new and review curves (adaptive to dark / light themes), all computed by `StudyStatsCalculator` from local `revlogs` and card due times; on the settings page, moved "About & updates" above "Danger zone" and added a "Star Fiche" button (opens the GitHub repo in the system browser) with the tagline "Give Fiche a Star, please, meow!".
- **v0.9.0** — Card Library reduced to **read-only search and browsing**: removed single-card editing, deletion, and progress reset (deleted `EditNoteScreen` and the corresponding data-layer methods); tapping a note now opens a read-only "Card details" that renders each card's front and answer using the current package settings and shows its study status; the Home "Import .apkg" floating button now hides automatically as the list scrolls (collapses when scrolling down, reappears when scrolling up or back at the top), and the empty state keeps only "Choose .apkg file"; fixed "Latest due" counting decks that had never been studied (it now counts only due cards with review records).
- **v0.8.0** — Field model refactor: removed the built-in "Extra" category in favor of **strictly one-to-one mapping** (import auto-matches built-in categories and automatically creates same-named custom fields for all unmatched fields); "Field mapping" editing was removed from the import page and the very long dialog, and moved into Package settings → "Card front and answer fields", shown as Built-in fields / Custom fields, where **tap toggles display and long-press edits or deletes a single field's mapping**, plus support for adding custom fields and restoring from "Deleted fields"; re-importing the same package reuses the saved mappings; added **deleting a single package** (second confirmation; clears decks / notes / cards / review logs / mappings and settings); **custom fonts can apply to the app UI or card content separately**; schema v5 (automatic v4→v5 migration preserving display names and progress); fixed field-role lookup returning -1 on a miss.
- **v0.7.0** — Three-level package → volume → deck hierarchy (volume = the first-level subfolder under a package, independently collapsible with remembered state); package renaming (display alias only, without changing paths or progress); returning to Home from the study screen keeps the scroll position; cold start automatically expands and locates the deck containing the latest-due card, labeled "Latest due"; update checks and APK downloads gained backup-mirror fallback (gh-proxy, etc.).
- **v0.6.0** — Field model refactor: 14 built-in categories that can be disabled but not deleted + custom fields (naming, renaming, deleting, creating, independent sections, separate front/answer toggles); Spanish fields such as "变位形式" are automatically recognized as Form; mapping editor redesigned (dropdown menus + built-in category toggles + custom field management); schema v4; custom fonts (UI + cards, fallback on error); new icon and launcher icon; "Download & updates" page (update check, in-app APK download, install guidance, GitHub repo entry).
- **v0.5.0** — Swipe left on a deck for "↻ Reset / ✓ Learned"; unified styling for the four buttons and the "min" label; custom grading intervals; field mapping switched to dropdown menus and 14 field roles; schema v3.
- **v0.4.0** — Package collapsing and bottom navigation; Package settings (study order / direction / custom card front and answer fields / mapping adjustments recalculate bodies); Card Library changed to package → deck collapsing; removed low-information taglines.
- **v0.3.0 / M3** — Card Library search, note editing / reset / deletion, themes, backup export, clearing data.
- **v0.2.0 / M2** — `:srs` / `:render` wired into the app, media extraction, four layouts, re-import preserves scheduling.
- **v0.1.0 / M1** — `.apkg` parsing, FSRS-6, degraded rendering, SQLite data layer, import wizard, study screen.

Roadmap (optional, later): delete individual decks; suspend / archive cards; more real `.apkg` regression samples; consider AnkiWeb / AnkiHub auto-sync once stable public APIs are officially available.

## License

[GPL-3.0](LICENSE). Fiche is an independent project and is not affiliated with Anki, AnkiDroid, AnkiWeb, or AnkiHub; Anki is a trademark of Damien Elmes. The README is available in [简体中文](README.md) / [English](README.en.md) / [Español](README.es.md) / [Français](README.fr.md).
