# Releasing ReceiptSense

## What CI builds

Every push and pull request runs **Debug build and tests** (`.github/workflows/android.yml`):
it compiles the debug APK with `./gradlew assembleDebug`, runs the unit tests with
`testDebugUnitTest`, and uploads the APK as the run's `receiptsense-debug-apk` artifact. The
test reports are uploaded when the build fails. Nothing is signed with a real key there — the
debug APK is signed with the debug key Gradle generates on the runner, so it installs on any
device for testing.

## Version

The version lives in `gradle.properties`:

```properties
receiptsense.versionCode=1
receiptsense.versionName=1.0.1
```

Bump both before cutting a build you intend to ship. Play refuses a version code it has
already seen.

## The release key

The key never enters the repository — `keystore.properties` and `*.jks` are git-ignored.

Create it once:

```bash
keytool -genkeypair -v \
  -keystore receiptsense-release.jks \
  -alias receiptsense \
  -keyalg RSA -keysize 4096 -validity 10000
```

Put it next to the key at the project root, in `keystore.properties`:

```properties
storeFile=/absolute/path/to/receiptsense-release.jks
storePassword=…
keyAlias=receiptsense
keyPassword=…
```

On a build machine without the file, the same values come from the environment:
`RECEIPTSENSE_KEYSTORE`, `RECEIPTSENSE_KEYSTORE_PASSWORD`, `RECEIPTSENSE_KEY_ALIAS`,
`RECEIPTSENSE_KEY_PASSWORD`.

With the values present, `./gradlew assembleRelease bundleRelease` signs with them. Without
them the release build still compiles, unsigned, so a fork can build the project.

## Play Console checklist

1. Create the app with the package name `com.receiptsense`.
2. Publish the three Pro products (ids in the README), or the upgrade screen says they are
   missing. Nothing can be charged until they exist.
3. Fill the data safety form from `docs/PLAY_DATA_SAFETY.md` and host
   `docs/PRIVACY_POLICY.md` at a public URL.
4. Upload the AAB, roll out the internal testing track, then promote.
5. Keep the key and the passwords out of the repository and out of the CI logs.
