# Core tracking checks — 23 December 2026

Build 0.2 debug, Android 16 Medium Phone emulator (API 36), airplane mode on,
Wi-Fi off. Synthetic purchases only. The [instrumented flow](../../app/src/androidTest/java/ca/budgetbucket/TrackingTest.java)
and [history checks](../../app/src/androidTest/java/ca/budgetbucket/HistoryDeviceTest.java)
exercise the Android UI. History uses a dated fixture. Cold launches were
checked separately with ADB force-stop and start.

| Check | Result | Observation |
| --- | --- | --- |
| BB-01 | Not run (human) | The bucket plus opened amount entry. A familiar user still needs to time $18.50 in Restaurants, first tap to confirmation. Automated execution is not a speed measurement. |
| BB-02 | Pass | Six Books purchases in December and one in November. Preview showed Book 6 through Book 2; View all (6) exposed Book 1 and its receipt details. November showed only its own history. |
| BB-03 | Pass | Global +, $18.50, Restaurants, Save showed $18.50 spent. Undo returned spending to zero. The subsequent $100 split was the only purchase after cold restart. |
| BB-04 | Pass | $70 + $29.99 was rejected for $100. $70 Groceries + $30 Restaurants saved once. Reassigned the latter to Culture. Cold restart: $70 Groceries, $30 Culture, $0 Restaurants, Activity one $100 purchase. |
| BB-05 | Pass | Skipped setup and created Coffee. After force-stop, one $18.50 Latte remained with timestamp. Three cent entries and invalid inputs followed by another restart left four purchases totaling $18.53. Moving Latte to a new non-discretionary Essentials bucket left Coffee $0.03 and overall $18.53. |
| BB-06 | Pass | December/January ordering reversed in the local-boundary unit test. Device search and bucket filter found Market; clearing recovered the list. Edited Book 1 from $1 in December to $2.50 in November, deleted Book 0, filtered November. Cold restart showed $5 Books in December and just Book 1 at $2.50 in November. |
| BB-07 | Not run (budget portion) | Tracking totals are covered by the monthly test ($125 + $75 = $200); budgeting is a later ticket. |

Selected Restaurants, Culture and Groceries at setup. Settings defaulted to CAD.
After a currency change and cold restart, the same total displayed as €100.00
without conversion or repeated setup. All six JVM tests passed.
