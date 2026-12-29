# Budget Bucket

Android expense tracking and budgeting, stored locally in SQLite. Choose starter
buckets and select **Tracking** or **Budgeting**. **Skip** starts Tracking
with an empty list. Both modes open on the current month's Discretionary buckets.

Budgeting asks for projected monthly income and a target for each selected
bucket. Enter zero explicitly for a bucket with no allowance. Targets cannot
exceed projected income less the optional savings goal at setup, but spending is never blocked. The header shows the
section balance, overall budget and unallocated income. Each row shows how
much is left or over, with spending and target below. [Budgeting checks](docs/tests/BB-07.md).

Choose **Income and savings** in Buckets to correct the selected month's
projection, goal or confirmed income without moving targets. Leave actual
income blank for an estimate. A percentage goal uses the projection, not
actual income. Projected savings assume you spend every target; income less
spending uses recorded purchases instead. See the [income checks](docs/tests/BB-09.md).

Use **Settings → Switch to Budgeting** to plan the selected month with existing
purchases. **Switch to Tracking** hides the plan without clearing it. If you
add a bucket in Tracking, use **Set target** on its row when you return to
Budgeting. New bucket targets, **Set target** and **Edit target** default to
**This month onward**, even after confirming income. The available amount for
a new bucket accounts for later commitments and savings goals. Choose
**This month only** for a temporary allowance. To start
over, open the month in Buckets, select **Settings → Reset monthly plan** and
review the confirmation. **Set monthly plan** replaces only that month's income
and targets. Expenses, buckets and other months stay intact.

With at least two planned buckets, choose **Move budget** in Buckets.
Select a source, destination and amount. You can move up to the source's
remaining budget, even across sections. Moving money away from essentials
requires confirmation. Transfers default to **This month only**; choose
**This month onward** to adjust future targets too. If any affected month
has too little remaining, the whole move is rejected. Months without a plan
are skipped. Neither option changes
purchases or earlier months. Each month starts with its targets, not the
previous month's balances. See the [reallocation checks](docs/tests/BB-10.md).

In either mode, open **Settings → Recurring expenses → New schedule**.
Choose a bucket, amount, start date and weekly or monthly frequency. A past
start date records all payments due through today. The app catches up offline
when you return. **Stop repeating** keeps past purchases and cancels future
ones. See the [recurring expense checks](docs/tests/BB-11.md).

The default currency is CAD. Changing it in Settings relabels amounts without
conversion. Neither mode needs an account or network. Tracking needs no budget.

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

See the [cumulative milestone 2 results](docs/tests/milestone-2.md) for the
tested build, screenshots and remaining human timing check.

Run each flow separately on a fresh English-language phone emulator, with
animations disabled. The tests add synthetic records. For the combined
onboarding, Activity, history and split flow, run
`./gradlew connectedDebugAndroidTest`. For the independent restart check,
follow the steps below.

### Mode switching and reset (BB-08)

With the debug APK installed on a fresh offline emulator, run
`./tests/mode-switch.ps1 -Serial emulator-5554` (substitute your serial).
The [test](tests/mode-switch.ps1) checks the same purchase across both modes,
cancels a reset, then resets and replans one month across cold launches.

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
