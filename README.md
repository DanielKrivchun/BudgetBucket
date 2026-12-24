# Budget Bucket

Android expense tracking, stored locally in SQLite. Choose starter buckets or skip setup, then track monthly spending across
Discretionary and Non-discretionary buckets. Settings defaults to CAD; changing
currency relabels amounts without conversion. No account, budget,
or network is needed.

## Build and run

Use JDK 17 and Android SDK 35. Point `ANDROID_HOME` at the SDK or configure
`sdk.dir` in `local.properties`. With an Android 8+ device or emulator connected:

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
.\gradlew.bat installDebug
```

Open Budget Bucket, skip suggestions, tap **+ New bucket**, enter a name and tap **Create**.
Tap **+** beside the bucket, enter a positive amount with at most two decimal
places, optionally add a note, then tap **Save**.

Tap a bucket to preview five purchases or open its full monthly history.
The **−** collapses either history or the inline keypad. Use **Details** to
change the date or enter a name or note. Use **Add expense** for amount-first
entry and search for a bucket. **Split** adds another bucket;
enter each portion, including the first, then **Apply split** and **Save**. Tap a
purchase in a bucket or Activity to edit it or confirm removal.

## Device tests

Run each flow separately on a fresh English-language phone emulator, with
animations disabled. The tests add synthetic records. For the combined
onboarding, Activity, history and split flow, run
`./gradlew connectedDebugAndroidTest`. For the independent restart check,
follow the steps below.

### Offline restart check

Use a fresh English-language phone emulator with the app installed but not
opened. Enable airplane mode and turn off Wi-Fi. With Android platform tools
on PATH, substitute the emulator serial from `adb devices`:

```powershell
.\tests\first-expense.ps1 -Serial emulator-5554
```

The [device test](tests/first-expense.ps1) enters synthetic purchases through
the UI, force-stops the app and compares the visible history after relaunch.
It leaves the test purchases in place. See the [BB-05 result](docs/tests/BB-05.md).
