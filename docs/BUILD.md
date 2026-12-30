# Building BioDex

BioDex runs on Android 10 or later. If you have a signed APK, skip to [installing without building](#installing-without-building). To build from source, run the commands below from the repository root. Run `make` to list all targets.

## Prerequisites

- **JDK 17**. On macOS the Makefile uses `/usr/libexec/java_home -v 17`. On other systems set `JAVA_HOME` to the JDK directory.
- **Android SDK command-line tools** with `platforms;android-36`, `build-tools;36.0.0` and `platform-tools`.

Create a git-ignored `local.properties` in the repository root. Point it at the SDK directory containing `platforms` and `platform-tools`.

```properties
sdk.dir=/absolute/path/to/your/android-sdk
```

The repository includes the Gradle wrapper and field guide assets. The first build may download Gradle and dependencies. Android Studio is optional.

## Build and test without a phone

```bash
make doctor    # Check local paths, signing setup and connected devices
make debug     # Write app/build/outputs/apk/debug/app-debug.apk
make test      # Run JVM tests
make check     # Run Python tests and force a fresh JVM test run
```

Use `make check` after changing catalogue assets. Gradle can reuse earlier test results because the JVM test task doesn't track those files as inputs. A release key is optional for local development.

## Installing without building

Copy a signed APK to your phone and tap it in a file manager. Allow installs from that app if Android asks. This works without USB debugging.

### Updating a phone with saved sightings

Android requires the same package ID and signing key for an in-place update. A debug build normally uses the build machine's `~/.android/debug.keystore`. If Android rejects an update, check the key before removing anything.

> [!WARNING]
> Uninstalling clears local app data and revokes gallery access. [Export the collection and check photo counts](SIGHTINGS.md#back-up-or-move-to-a-new-phone) before switching signing keys or phones. Some photos may need re-linking after import.

For a schema or catalogue update, take a backup first. For developer-managed debug installs, follow the [phone backup procedure](../CLAUDE.md#driving-the-phone) and dry-run the migration on a database copy. After installing, launch BioDex and check that the catalogue and existing sightings load.

## Working on the app over USB

1. Enable developer options by tapping **Build number** seven times under **Settings → About phone**. Enable **USB debugging** in Developer options.
2. Connect with a data cable, unlock the phone and accept the debugging prompt. Run `adb devices` from the SDK's `platform-tools` directory or add it to your path. Check that the intended device appears as `device`.
3. Run `make install` from the repository root to build and install the debug APK. For an existing collection, read [the update instructions](#updating-a-phone-with-saved-sightings) first.

Run `make screenshot` to save the connected device's screen to `shot.png`.

## Instrumented tests on a disposable device

> [!CAUTION]
> `make test-device` uninstalls BioDex. Disconnect your personal phone and use a disposable emulator or test device. Check `adb devices` before running the target.

## Release signing

Use a stable signing key for builds you distribute. Keep a secure backup of the key and passwords so you can sign future updates.

Make a signing key once, **outside the repository**, and keep it somewhere you back up:

```bash
keytool -genkeypair -v -keystore ~/.android/biodex-release.jks -alias biodex \
  -keyalg RSA -keysize 4096 -validity 10000
```

Then create `keystore.properties` at the repo root (git-ignored, like `local.properties`):

```properties
storeFile=/path/to/your-release.jks
storePassword=…
keyAlias=biodex
keyPassword=…
```

```bash
make release    # app/build/outputs/apk/release/app-release.apk
```

Without `keystore.properties`, `make release` produces an unsigned APK. Sign it before installation. Keep signing credentials out of Git.

Release builds leave R8 shrinking disabled. If enabling it, check the rules in `app/proguard-rules.pro` and exercise species lookup and backup import on a test device. Both rely on serialization at runtime.

## Rebuilding the catalogue

The checked-in catalogue is ready to use. Only rebuild it when working on catalogue content.

```bash
make catalogue        # Rebuild Pacific USA and Argentina
make catalogue-test   # Run the catalogue pipeline tests
```

A cold build fetches data from public services. Responses are cached in `tools/catalogue/cache/`. Pass `--refresh` to `build_catalogue.py` to refresh cached data. Bump the affected region's `catalogueVersion` when changing content and run `make check`. See the [catalogue guide](../tools/catalogue/README.md).
