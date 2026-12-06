# Play Console — Data safety answers

Answer these exactly as the shipped build behaves. If you change the app's behaviour, update them.

## Data collection and security

- **Does your app collect or share any of the required user data types?** No.
  ReceiptSense has no server, no analytics and no third-party SDKs that receive user data.
  All records, images and settings remain in the app's private storage on the device.

- **Is all of the user data collected by your app encrypted in transit?** Not applicable —
  no user data leaves the device. Play Billing traffic is handled by Google Play.

## Data types (all marked "Not collected")

- Personal info — not collected
- Financial info — not collected
- Health and fitness — not collected
- Messages — not collected
- Photos and videos — not collected by the developer; the user's scans stay on the device
- Audio — not collected
- Files and docs — not collected by the developer
- Calendar, contacts, location, web browsing, app activity, app info and performance,
  device or other IDs — not collected

## Data handling

- **Is data encrypted in transit?** Not applicable.
- **Can users request that their data be deleted?** Users delete data directly in the app
  (delete a purchase, or clear app storage / uninstall). No request to the developer is needed.
- **Do you have a privacy policy URL?** Publish `docs/PRIVACY_POLICY.md` and use that URL.

## Permissions declaration

- `USE_EXACT_ALARM` — declare that reminders are the core function. Play requires this
  permission only for alarm and calendar apps; if the review rejects it, remove
  `USE_EXACT_ALARM` from `AndroidManifest.xml` and request `SCHEDULE_EXACT_ALARM` at runtime
  instead. `AlarmScheduler` already falls back to inexact delivery when exact access is denied.
- `POST_NOTIFICATIONS` — requested at runtime before the first reminder is scheduled.
- `READ_MEDIA_IMAGES` is deliberately **not** declared: the app uses the system photo picker.

## Advertising

- **Does your app contain ads?** No.

## Content rating and target audience

- Not designed for children.
- No user-generated content is shared between users.
