# ReceiptSense — Privacy Policy

_Last updated: the date of your first release. Replace the contact placeholder before publishing._

ReceiptSense is a local-first purchase-protection app. This policy describes exactly what the app
does with your information.

## What ReceiptSense collects

**Nothing is sent to us.** ReceiptSense has no accounts, no analytics, no crash reporting and no
advertising SDKs. There is no server operated by the developer that receives your data.

Everything you enter or scan is stored in the app's private storage on your device:

- purchase records (store, product, amount, dates, notes, serial and order numbers)
- receipt images and documents you scan or import
- deadlines, warranties, claims, repairs and the activity timeline
- your settings (name, currency, reminder schedule, theme, app-lock preference)

## Network access

The app declares `INTERNET` because Google Play Billing needs it to contact the Play Store when
you view or purchase ReceiptSense Pro. Receipt scanning, text recognition, storage, search,
reminders and backup never use the network. Text recognition runs entirely on the device using
ML Kit's bundled model.

Google Play Billing is provided by Google and is subject to Google's own privacy policy. ReceiptSense
receives only the purchase state (purchased or not) and the product identifier.

## Android system backup

If you have Android's system backup turned on, Google may include the app's private data
(database and document files) in a device backup, according to your device settings. ReceiptSense
does not control that. If you prefer, turn off backup for ReceiptSense in Android Settings, or
leave `allowBackup` disabled in the build.

## Your control over your data

- **Export:** Settings → Backup & restore → Export backup writes a `.zip` file to a location you
  choose. It contains your database and the original documents.
- **Delete a record:** deleting a purchase removes it, its receipts, deadlines, warranties and
  claims from the device.
- **Delete everything:** clear the app's storage in Android Settings, or uninstall the app. Both
  remove all app data permanently.

## Permissions and why they are requested

| Permission | Why |
| --- | --- |
| `CAMERA` | Photograph a receipt with the document scanner |
| `POST_NOTIFICATIONS` | Deadline reminders |
| `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` | Deliver a reminder at the chosen minute |
| `RECEIVE_BOOT_COMPLETED` | Re-arm reminders after a restart |
| `USE_BIOMETRIC` | Optional app lock |
| `com.android.vending.BILLING` | Purchase ReceiptSense Pro |
| `INTERNET` | Play Billing only |

Gallery and PDF imports use the Android system picker, so the app only ever receives the specific
files you choose.

## Children

ReceiptSense is not directed at children and collects no personal information.

## Contact

_Replace with your support email before publishing._
