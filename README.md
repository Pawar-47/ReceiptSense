# ReceiptSense

A native Android app for capturing, understanding and keeping track of receipts.

## Status

Repository created. The Android Studio project is being migrated here and ported
to native Android (Kotlin) — see the commit history for progress.

## Project layout (Android / Gradle)

```
ReceiptSense/
├── app/                     # application module
│   ├── src/main/
│   │   ├── AndroidManifest.xml
│   │   ├── java/…           # Kotlin sources
│   │   └── res/             # layouts, drawables, values
│   ├── build.gradle.kts
│   └── proguard-rules.pro
├── gradle/                  # version catalog + wrapper
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

## Build

```bash
./gradlew assembleDebug      # build a debug APK
./gradlew installDebug       # install on a connected device
./gradlew test               # unit tests
```

Requires JDK 17 and Android SDK Platform 34+.
