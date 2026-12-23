# Budget Bucket

Android expense tracking, stored locally in SQLite. The first slice supports named
buckets and timestamped CAD purchases with optional notes. No account, budget,
or network is needed.

## Build and run

Use JDK 17 and Android SDK 35. Point `ANDROID_HOME` at the SDK or configure
`sdk.dir` in `local.properties`. With an Android 8+ device or emulator connected:

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
.\gradlew.bat installDebug
```

Open Budget Bucket, tap **+ New bucket**, enter a name and tap **Create**.
Tap **+** beside the bucket, enter a positive amount with at most two decimal
places, optionally add a note, then tap **Save**.

## Offline restart check

Use a fresh English-language phone emulator with the app installed but not
opened. Enable airplane mode and turn off Wi-Fi. With Android platform tools
on PATH, substitute the emulator serial from `adb devices`:

```powershell
.\tests\first-expense.ps1 -Serial emulator-5554
```

The [device test](tests/first-expense.ps1) enters synthetic purchases through
the UI, force-stops the app and compares the visible history after relaunch.
It leaves the test purchases in place. See the [BB-05 result](docs/tests/BB-05.md).
