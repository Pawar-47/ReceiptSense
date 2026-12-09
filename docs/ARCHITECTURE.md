# ReceiptSense

**Never lose a receipt, return, or warranty.**

ReceiptSense is a native Android app for purchase lifecycle management: it keeps the original
receipt, watches return windows and warranties, reminds you before a deadline closes, and keeps
claims and repairs in one timeline. It is local-first — no account, no upload, no server.

The interface is implemented in Kotlin and Jetpack Compose, following the Google Stitch design
handoff this app superseded: the handoff's own files are not part of this repository.

---

## What is implemented

| Area | State |
| --- | --- |
| Design system (colours, type, spacing, shapes, high contrast, comfortable spacing) | Complete, light and dark |
| Database (17 entities, FTS index, foreign keys, indexes) | Complete, schema version 6 (each product's own category, model, serial and note; a claim names its product) |
| Purchase CRUD, items, archive, delete, timeline | Complete |
| Deadlines (8 types), statuses, per-deadline reminders | Complete |
| Reminder engine (AlarmManager + WorkManager repair, boot recovery, snooze, handled) | Complete |
| Warranties as independent coverage periods, with an add-cover flow | Complete |
| Claims, repairs, activity timeline | Complete |
| Full-text search (Room FTS4 over merchant, product, notes, OCR text, serial, order number, items) | Complete |
| Receipt scanning (ML Kit Document Scanner), gallery and PDF import | Complete |
| OCR reading of up to three pages, rows rebuilt in reading order | Complete |
| Context-aware receipt parsing (product, merchant, address, totals, references) | Complete |
| Return windows, warranties and exchange windows read from the receipt | Complete |
| Quantity, unit price and line total mapped per product, with the receipt's own maths validated | Complete |
| Offline product/brand/synonym catalog (4,300 entries) with classification and autocomplete | Complete |
| OCR review with editable suggestions and duplicate detection | Complete |
| Backup and restore (versioned ZIP with `backup.json` + original files) | Complete |
| Settings, reminder intervals (custom too) and delivery time, theme | Complete |
| App lock (defers to the device's own credential check, and needs one) | Complete |
| Pro upgrade via Google Play Billing | Implemented; needs products published in Play Console |
| Unit tests (reminder policy, money, receipt parsing, classification, settings ranges) | Complete |
| CSV export of every purchase | Complete |
| Claim-ready PDF report per purchase | Complete |
| Full-screen document viewer (a receipt page opens over the app, pinch to zoom) | Complete |

## Tech stack

Kotlin · Jetpack Compose · Material 3 · Room (with FTS4) · Hilt · Coroutines/Flow · Navigation
Compose · DataStore · WorkManager · AlarmManager · CameraX (via ML Kit Document Scanner) · ML Kit
Text Recognition · Google Play Billing · kotlinx.serialization · Coil. Classification and
autocomplete are 100% offline: a bundled catalog and dictionaries, never a network call.

Versions are pinned in `gradle/libs.versions.toml`.

## Architecture

```
com.receiptsense
├── data
│   ├── db          Room entities, DAOs, converters, database
│   ├── repository  Purchase, Deadline, Protection, Settings, OfflineLexicon
│   └── backup      Versioned portable backup format
├── domain
│   ├── intelligence  Offline catalog, dictionaries and the deterministic classifier
│   ├── model       Enums and AppSettings
│   └── reminder    ReminderPolicy (pure) and ReminderEngine (reconciling)
├── billing         Google Play Billing wrapper
├── notifications   Channels, alarm scheduling, receivers, repair worker
├── ocr             ML Kit engine and the receipt parser (pure, unit-tested)
├── scanner         Private file store, scan session, document scanner launcher
└── ui              Theme, components, navigation, screens
```

### Design decisions worth knowing

- **Dates are local dates, times are instants.** A purchase made on Dec 1 still reads Dec 1
  after a flight. `LocalDate` is stored as epoch days, `Instant` as epoch millis.
- **Money is stored in minor units.** Never a `Double`. Formatting and parsing go through the
  currency's own fraction digits, so JPY stays whole.
- **Warranty coverage and deadlines are separate records.** A warranty is coverage; a deadline
  is a date that matters. A warranty usually produces a deadline, never the same row.
- **OCR only ever suggests.** Extracted values prefill an editable form; the raw OCR text is
  kept alongside the untouched original image.
- **OCR reads a receipt, not a template.** A day-first date anywhere on the receipt settles
  the convention for every ambiguous date on it, and only a receipt that settles nothing is
  read by its currency; "1.234,56" and "1,234.56" both read as 1,234.56.
- **Labels are read as meaning, not as wording.** "Item", "Product", "Description" and "Goods"
  all name the product, on the line or as a heading above it, and the product, its items and
  its order number are carried into the purchase as editable suggestions.
- **A receipt is a structure, not a list of words.** A number is money only with a decimal
  fraction or a currency glyph, or on a summary line; that is why a store number, a street
  number, a ZIP code and "2 years" never become prices or products. Addresses, store numbers,
  reference lines and policy sentences are never items.
- **Protection dates come from the receipt.** "Return policy: 30 days" and "Warranty: 2 years"
  are counted from the purchase date, and a printed "Return by" or "Warranty expires" date
  wins over a stated duration.
- **Quantities are their own field.** "1 x Espresso Coffee Machine" is quantity 1 of the
  product "Espresso Coffee Machine"; no quantity prefix ever becomes part of a name. A count
  printed on its own line ("Qty: 2") or after the name ("Mug ×2", "Mug 2 pcs") belongs to the
  product it sits with, and a bare number in a column gap is a count only when the printed line
  set it apart — so "iPad 2" keeps its model number.
- **A line's prices are placed, not just read.** Two prices on a line are the unit price and the
  line total ("2 @ 6.00 12.00"); a single price marked per unit ("2 @ 6.00", "500.00 each") is
  multiplied by the count to make the line total, and a single unmarked price is the line total.
  The unit price is stored beside the line total, and `quantity × unit price` is checked against
  the line total before either is trusted.
- **A clause belongs to the product it sits with.** A warranty, return or exchange written on or
  just under a product's line is that product's, and a clause printed between a product's name
  line and its price line still belongs to that product. Only the clauses left over are the
  receipt's, and one clause stated once covers every product while one clause per product is
  matched product by product. A clause that names its product ("Warranty: Laptop 2 years, Charger
  6 months") reaches only that product, and a clause already given to a product is never
  overwritten by a later generic one.
- **Words that only ever label a total are never products.** "TOTAL", "SUBTOTAL", "GST",
  "DISCOUNT", "PAYMENT", "CASH", "QTY" and the row labels are filtered as whole words, so a
  line of labels — even one standing on its own above its amount — never becomes a product, and
  "Extended Warranty Plan" is still a product.
- **A disagreement is flagged, never forced.** When the item prices, a quantity times its unit
  price, or the total do not agree, the reading is left as printed and the field is marked for a
  check in the review and on the form, instead of being adjusted to look consistent.
- **A receipt adds up.** Subtotal plus tax must equal the total, and only when a 0 read as an 8
  or the other way round makes them add up is the reading used — and it is shown in the review.
  Two readings that both add up are ambiguous, so the receipt is left as read.
- **A multi-product receipt is one purchase.** The products of one receipt are its lines,
  each with its own price, and the receipt keeps the transaction total: four products bought
  together are never four purchases in the counts or the protected value. Every product is
  saved, shown on the purchase and listed on the Purchases screen and in Needs Attention.
- **Each product is protected on its own.** A deadline or a warranty can name one product, so
  four products on one receipt carry four return windows and four warranties; each is coloured
  by its own time left, and editing one never moves another.
- **The same receipt is saved once.** A photograph taken again or read again is matched on the
  shop, the day, the amount and the printed reference — never on the file, never on product
  names alone — and the check runs again the moment it is saved, so a receipt offers the saved
  purchase however it reached the form; its prompt has three actions — open the saved receipt,
  save this one anyway, or don't add it.
- **One concern, one card.** A receipt's return window and its warranty share one card, named
  after the store; each product has its own row with a Return column and a Warranty column, each
  cell coloured by its own time left, and prices stay out of this section.
- **The purchase summary is a dashboard.** The protected value opens the vault, "Purchases" opens
  the purchases, "Return windows" and "Warranties" open the deadlines on that filter, and
  "Open claims" opens claims: each tile is a tap target of its own.
- **The review names every product.** "Products name" lists all of them, with a quantity
  where the receipt printed one, instead of showing only the first product.
- **The store is the name near the top.** The largest, capitalised line that is not an
  address, a date, a reference or a slogan is the store; its position, capitalisation,
  length and wording are weighed together, never a fixed line.
- **A form is one inset list.** Every field is a quiet label above a 40dp line of body text on
  a soft field, dates carry a small calendar glyph, and the amount's currency is a labelled
  field of the same height.
- **Search is one quiet field.** It is smaller than the heading above it, its placeholder is grey,
  and it sits in a 40dp inset field rather than a tall outlined box.
- **Return and warranty are counted apart.** Each deadline row carries its own deadline and
  countdown, in five steps of time left — a product can be days from its return window with a
  year of cover left.
- **A purchase can be deleted.** The details screen deletes it from a red action in its header,
  after a confirmation that names what goes with it, and the cascading rows and stored receipts
  leave nothing orphaned.
- **Pro lives in Settings.** The upgrade and its benefits are offered there only, never as a
  banner on Home or in the purchase form. Pro is not open yet, so the screen says "Coming soon",
  nothing can be charged, and no Play Store answer can crash the app.
- **Search types straight into its own field.** The query and the cursor are the field's own
  state, so fast typing, editing in the middle and deleting never reorder characters.
- **Reminders are chosen, not fixed.** Each interval is a chip ("30 days before", "On the day") with
  a custom number of days, and the delivery time is picked with a clock in the device's own time zone.
- **The vault locks when you leave it.** App lock needs a device screen lock, stays on once enabled
  without locking the settings screen mid-change, and asks for the credential on every return. The
  lock screen is drawn over the app, not in place of it, so a captured receipt, a filled-in form
  and a save in flight all survive it, and a save pressed just before it runs when it unlocks.
- **One pill component.** `StatusPill` and `SelectablePill` keep every chip centred, single-line and
  the same height, so a long label shortens with an ellipsis instead of breaking the chip.
- **One purchase, one attention card.** A return window and a warranty for the same product
  share one card; the receipt stays one purchase with its products named and no prices, and each
  alert keeps its own countdown — the card's header never repeats a date.
- **Colour means status, not decoration.** Product names, counts, icons and dates stay neutral.
  Time left is read in five steps — soft green for plenty, soft amber for moderate, soft orange
  for limited, soft red for very little and a restrained red once a deadline has passed — and a
  return window and a warranty are always counted apart.
- **The purchase summary is the standard card.** An elevated surface with a tinted icon, the
  amount in the foreground and one line of counts: no gradient and no saturated block.
- **Home reads like a vault.** A soft blue field behind the brand shield, the "On this device"
  pill and the latest-receipt action, the protected value on the same blue wash with a tinted
  shield and four white metric tiles, and each attention card holds a row per product with its
  own Return and Warranty cells. `accentSurface` is one token, so the field is the same in light
  and dark and never a saturated block.
- **The launcher icon is an OEM receipt.** A crisp white receipt with a royal blue outline and
  five scalloped edges on a cool off-white field, a cyan scan line across its middle and an
  emerald warranty shield with a check on its bottom-right — all inside the 66dp safe zone, so a
  circular, squircle or teardrop mask never clips the shield. It has a themed (monochrome)
  variant for Android 13, and `ui/icons/OemReceiptIcon.kt` draws the same mark in Compose for
  the onboarding header and for a bitmap.
- **Reminders are reconciled, never trusted.** Every sync deletes a deadline's reminders and
  rebuilds them from settings, then re-arms the alarms. That is what makes reboots, app
  updates, timezone changes and permission changes recoverable.
- **Restore rebuilds alarms.** Backups deliberately do not contain reminder rows.
- **Classification is offline and deterministic.** `offline_catalog.tsv` (products, brands and
  synonyms) is read into memory once, then mirrored into Room so autocomplete and full-text
  search can query it; `OfflineClassifier` weighs an exact name, then a two-word phrase, then a
  single head noun, then token overlap, then the brand, then the merchant, and always returns a
  category rather than nothing. Nothing is sent anywhere, and the same receipt classifies the
  same way every time.
- **A receipt can say "no returns" or "exchange only".** Those clauses are read as meaning, not
  as a duration: the review shows the policy as printed and the form carries the exchange window
  next to the return window, so a purchase that can only be exchanged never looks returnable.
- **Accessibility is a setting, not a guess.** High contrast sharpens borders and secondary
  labels, and comfortable spacing grows the touch targets; both are stored with the other
  settings and applied through the theme, so every screen follows them at once.
- **A damaged settings file is not a crash.** A settings read that fails falls back to the
  defaults, and every value read is brought back into range: the currency must be three letters,
  a reminder offset is a day between 0 and 365, and the hour and minute are a real time of day.
  So a restored or corrupted value can never crash a lookup or point a reminder at a time that
  does not exist.
- **Restore never brings back a record without its file.** A document or attachment row is only
  restored when its file came back with the backup or is already on the device, so a purchase
  never shows a page that is not there.
- **A restore is sized.** The manifest is capped on its own, well below the picture budget, so a
  damaged or hostile file is refused instead of being read into memory.
- **A half-written copy is not a receipt.** If copying a scan into private storage fails, the
  partial file is removed, so nothing can point at it.
- **A scan is read from the copy that is kept.** OCR runs on the private copy, never on the
  picker's temporary file, so an expired grant cannot blank a page; and a page already saved —
  by file hash as well as by shop, day, amount and reference — offers the saved purchase instead
  of a second copy.
- **A claim names its product.** The new-claim sheet lists the receipt's products, the claim
  stores which one it concerns, and the claim details show that product — so three products on
  one receipt keep three claims, and a claim on the whole receipt stays receipt-wide.
- **A quotation is not a receipt.** A proforma invoice, purchase order, quotation, estimate,
  delivery note, packing slip or order confirmation is still scanned and editable, but the
  review says plainly that it is not a completed purchase.
- **The vault reads like a countdown.** A warranty card leads with the time left — "28 days",
  "17 months", "2 years" — in its urgency colour, the price sits beneath it, and one thin
  progress bar per card shows how much of that window is left. The default vault list is
  grouped by time ("Ending soon", "Under warranty", "No coverage yet"), carries its protected
  value, and its folder chips each show how many receipts they hold; a query or a sort returns
  the flat list.

## Building

The repository builds on GitHub Actions: every push and pull request runs `Debug build and tests`,
which compiles the debug APK and runs the unit tests, and uploads the APK as the run's artifact.

Locally, with a JDK 17 and the Android SDK installed:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

## Releasing

The release key lives outside the repository: `keystore.properties`, or the `RECEIPTSENSE_*`
environment variables, and `*.jks` is git-ignored. Without it the release build is unsigned and
still compiles. See [docs/RELEASE.md](docs/RELEASE.md) for the signing setup, the version bump
and the Play Console checklist.


## Google Play setup for Pro

Create these products in Play Console before the upgrade screen can show prices:

| Product ID | Type |
| --- | --- |
| `receiptsense_pro_monthly` | Subscription |
| `receiptsense_pro_annual` | Subscription |
| `receiptsense_pro_lifetime` | One-time product |

If they are missing, the Pro screen says so plainly and every existing record stays readable.
Entitlement is cached locally and never locks records away when it lapses.

## Repository layout

- `app/` — the Android application.
- `app/src/main/resources/offline_catalog.tsv` — the bundled product, brand and synonym catalog.
- `docs/` — architecture, privacy policy and Play data-safety notes.
