# Milestone 2 results · 29 December 2026

**10 passed; 1 not run.** All five budgeting checks passed. The entry
speed check still needs a familiar user. [Acceptance criteria](../acceptance.json)
are separate from these observations.

**Environment:** 0.2 debug, Pixel 7 emulator (API 36), airplane mode on,
Wi-Fi off, synthetic CAD records. Integration build `c6f6a95` has the same
tree as `0456899`. All 20 unit tests and 11 Android tests passed. Debug
lint reported 0 errors and 9 warnings. BB-05 ran on `af8cf4f` before the
final planning fixes.

## Core tracking

| Check | Status | Observed result | Evidence |
| --- | --- | --- | --- |
| BB-01 | not_run | No familiar user timed the $18.50 Restaurants entry from first tap to save confirmation. | No human trial recorded. |
| BB-02 | pass | Tapping Books previewed Book 6 through Book 2, not the keypad. View all (6) exposed Book 1 and its Receipt note. | [HistoryDeviceTest][history] in [TrackingTest][tracking] |
| BB-03 | pass | Amount-first entry in Restaurants showed $18.50 spent. Undo returned spending to $0; only the subsequent split appeared in Activity. | [TrackingTest][tracking] |
| BB-04 | pass | A one-cent mismatch was rejected. Moving the $30 portion to Culture left $70 Groceries, $0 Restaurants and one $100 purchase overall. | [TrackingTest][tracking] |
| BB-05 | pass | Skipping setup required no account or plan. One $18.50 Latte in Coffee retained its date, time and note after force-stop. Three cent entries brought the total to $18.53 after another cold launch. | [Offline restart script](../../tests/first-expense.ps1) |
| BB-06 | pass | Restaurants ranked first in December and Culture in January in the month-order test. On device, switching months changed Books history. Searching “mark” and filtering Restaurants found the $100 Market purchase. | [MonthViewTest](../../app/src/test/java/ca/budgetbucket/MonthViewTest.java), [HistoryDeviceTest][history], [TrackingTest][tracking] |

## Budgeting

| Check | Status | Observed result | Evidence |
| --- | --- | --- | --- |
| BB-07 | pass | After upgrade, December showed $600 discretionary left: $375 of $500 in Restaurants and $225 of $300 in Culture. Tracking showed $200 spent without budget bars. | [Budgeting screenshot](m2-BB-07-budgeting.png) · [Tracking screenshot](m2-BB-07-tracking.png) |
| BB-08 | pass | Switching back preserved $120 left from $200 less one $80 purchase. Cancel kept the plan; reset and replanning at $250 left $170. Other months survived. April retained $50 unallocated after restart and the rejected Music target was absent. | [Mode-switch script](../../tests/mode-switch.ps1) |
| BB-09 | pass | Both $500 and 10% goals on $5,000 allowed $4,500 of targets and rejected another dollar. After upgrade, November showed the full $4,500 plan with $4,200 confirmed income, a $300 shortfall and an $800 total gap including savings. | [Screenshot](m2-BB-09-confirmed-income.png) · [IncomeTest](../../app/src/test/java/ca/budgetbucket/IncomeTest.java) · [IncomeDeviceTest](../../app/src/androidTest/java/ca/budgetbucket/IncomeDeviceTest.java) |
| BB-10 | pass | Moving $20 from Shopping covered the $20 overage on $320 of spending. December targets changed from $300/$100 to $320/$80, preserving the total and purchase. November stayed $300/$100. January was $300/$100 for a one-month move and $320/$80 ongoing, with no balance rollover. The essentials warning allowed cancellation. | [TransferDeviceTest](../../app/src/androidTest/java/ca/budgetbucket/TransferDeviceTest.java) in [TrackingTest][tracking] · [ContinuityDeviceTest](../../app/src/androidTest/java/ca/budgetbucket/ContinuityDeviceTest.java) |
| BB-11 | pass | With a fixed Edmonton clock, no rent posted early. Both February 1 launches showed one January 31 payment. February 29 added one more. Both June 1 launches showed five payments through May 31. Manual entries did not generate a schedule. The weekly $42 Book club entry appeared once across recreation. | [RecurringDeviceTest](../../app/src/androidTest/java/ca/budgetbucket/RecurringDeviceTest.java) · [TrackingTest][tracking] |

**Upgrade check:** Migrating the ledger from version 5 to 7 preserved
December's $80 expense against a $250 target and kept January's plan reset.

[history]: ../../app/src/androidTest/java/ca/budgetbucket/HistoryDeviceTest.java
[tracking]: ../../app/src/androidTest/java/ca/budgetbucket/TrackingTest.java
