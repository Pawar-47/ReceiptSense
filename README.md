# ReceiptSense

**Never lose a receipt, return, or warranty.**

ReceiptSense is a native Android app for purchase lifecycle management: it keeps the original
receipt, watches return windows and warranties, reminds you before a deadline closes, and keeps
claims and repairs in one timeline. It is local-first — no account, no upload, no server.

Kotlin · Jetpack Compose · Material 3 · Room (with FTS4) · Hilt · Navigation Compose · DataStore ·
WorkManager · AlarmManager · ML Kit (Document Scanner, Text Recognition) · Google Play Billing ·
kotlinx.serialization · Coil. Classification and autocomplete are 100% offline, from a bundled
catalog and dictionaries. Versions are pinned in `gradle/libs.versions.toml`.

## What is implemented

| Area | State |
| --- | --- |
| Design system (colours, type, spacing, shapes, high contrast, comfortable spacing) | Complete, light and dark |
| Database (17 entities, FTS index, foreign keys, indexes) | Complete, schema version 6 |
| Purchase CRUD, items, archive, delete, timeline | Complete |
| Each product keeps its own category, model, serial number and note | Complete |
| Deadlines (8 types), statuses, per-deadline reminders | Complete |
| Reminder engine (AlarmManager + WorkManager repair, boot recovery, snooze, handled) | Complete |
| Warranties as independent coverage periods, with an add-cover flow | Complete |
| Claims, repairs, activity timeline; a claim names the product it is about | Complete |
| Full-text search (Room FTS4) over merchant, product, notes, OCR text, serial, order number | Complete |
| Receipt scanning (ML Kit Document Scanner), gallery and PDF import | Complete |
| OCR reading of up to three pages, rows rebuilt in reading order | Complete |
| Currency and amount recognition (glyphs, codes, decimal commas, grouped digits), checked against the receipt's own numbers | Complete |
| Context-aware receipt parsing with a category, warranty, return and exchange window per product | Complete |
| Quantity, unit price and line total mapped per product, with the receipt's own maths validated and disagreements flagged for a check | Complete |
| Date recognition across printed formats (numeric, textual, compact), validated before use | Complete |
| Quotations, proforma invoices, orders and delivery notes are recognised and flagged as not-yet-paid documents | Complete |
| Offline product/brand/synonym catalog (4,300 entries): classification and autocomplete | Complete |
| OCR review with editable suggestions and duplicate detection | Complete |
| Backup and restore (versioned ZIP with `backup.json` + original files) | Complete |
| Settings, reminder intervals and delivery time, theme, high contrast, comfortable spacing | Complete |
| App lock (defers to the device's own credential check) | Complete |
| Pro upgrade via Google Play Billing | Implemented; needs products in Play Console |
| Unit tests (reminder policy, money, receipt parsing, classification, settings ranges) | Complete |
| CSV export, claim-ready PDF report per purchase | Complete |
| Full-screen document viewer (a receipt page opens over the app, pinch to zoom) | Complete |

## Icon

The launcher mark is an OEM receipt: `ic_launcher_foreground.xml` draws a white slip with a
royal blue outline and five scalloped edges, a cyan scan line across its middle and an emerald
warranty shield with a check, all inside the 66dp safe zone of the 108dp canvas; the field is
`ic_launcher_background_gradient.xml`, and `ic_launcher_monochrome.xml` is the Android 13 themed
variant. `ui/icons/OemReceiptIcon.kt` draws the same mark in Compose — for the onboarding header
— and exports it as a bitmap with `oemReceiptIconBitmap`.

## Building

Everything builds on GitHub Actions: every push and pull request runs **Debug build and
tests**, which compiles the debug APK and runs the unit tests, then uploads the APK as the
run's `receiptsense-debug-apk` artifact. Download it from the run's **Artifacts** section and
install it on a device or emulator.

Locally, with JDK 17 and the Android SDK installed:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

The release key never sits in the repository. The debug build is signed with Gradle's own debug
key, so it needs nothing from you; without `keystore.properties` (or the `RECEIPTSENSE_*`
variables) the release build is unsigned. See [docs/RELEASE.md](docs/RELEASE.md) for signing,
the version bump and the Play checklist.

## Where things are

- `app/` — the Android application, in `com.receiptsense`.
- `app/src/main/resources/offline_catalog.tsv` — the bundled 4,300-entry product, brand and
  synonym catalog the classifier and autocomplete read, with no network call.
- `docs/ARCHITECTURE.md` — how it is put together and the decisions behind it.
- `docs/PRIVACY_POLICY.md`, `docs/PLAY_DATA_SAFETY.md`, `docs/RELEASE.md` — publishing.
