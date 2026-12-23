# Budget Bucket: offline Android tracking and budgeting

Suggested triage label: `ready-for-agent`

## Problem Statement

I want to know what I spend on essentials, what I choose to spend, and what that leaves for investing. I may not know what a realistic budget looks like until I have tracked purchases for a month or two. Recording a coffee has to be fast enough that I will actually do it. When my commission changes, I need to see the effect on savings without losing the plan I made or rewriting what I spent.

## Solution

Give one person an offline Android app with two starting points. Tracking mode answers “Where did my money go?” without asking for income or targets. Budgeting mode answers “What can I still spend within my plan?” using the same expense history. Both open directly to monthly buckets, not a dashboard that stands between the user and the keypad.

Keep three amounts distinct: remaining discretionary budget, projected savings if the plan is followed, and income left after recorded expenses. The last figure is not proof that the money was invested.

## User Stories

1. As a new user, I want to start offline without registration, so that I can record a purchase immediately.
2. As a tracker, I want to skip income and budgets, so that I can learn my spending habits first.
3. As a planner, I want to start directly in Budgeting, so that I need no prior history.
4. As a new user, I want to select starter buckets, create my own or start blank, so that setup reflects my life.
5. As a user outside Canada, I want an accessible currency setting, so that I am not limited to CAD.
6. As a shopper, I want Discretionary to open first, so that I can see my remaining allowance before buying.
7. As a tracker, I want the selected section's spending instead of a fictitious allowance, so that unbudgeted spending is clear.
8. As a user, I want each section sorted by actual spending for the selected month, so that the largest costs stand out.
9. As a shopper, I want a dedicated plus on each bucket, so that I can enter an amount and save without selecting the bucket again.
10. As a shopper, I want a global plus, so that I can enter the amount before choosing a bucket.
11. As a user, I want the current date and time supplied automatically with optional details, so that routine purchases require no typing beyond the amount.
12. As a user, I want to undo a save, so that an accidental entry is easy to reverse.
13. As a user, I want to expand a bucket in place, so that I can inspect its five latest purchases without leaving the list.
14. As a user, I want to inspect a purchase's date, time, name and note, so that I can identify unfamiliar entries.
15. As a user, I want the full month's bucket history and a prior-month comparison, so that I can understand changes.
16. As a user, I want searchable, filterable Activity, so that I can find, correct or remove a mistaken expense.
17. As a shopper, I want to split one receipt across sections, so that the parts are accurate and the total is counted once.
18. As a user, I want to recategorize a purchase or portion, so that I can correct totals without changing my budget.
19. As a renter, I want to schedule known bills, so that I do not have to re-enter rent or accept guessed expenses.
20. As a user, I want to customize a bucket in its settings, so that daily entry stays uncluttered.
21. As a user, I want to archive an unused bucket, so that old purchases survive cleanup.
22. As a tracker, I want to start budgeting mid-month, so that earlier expenses count without re-entry.
23. As a planner, I want to return to Tracking and back, so that I can hide my plan without losing it.
24. As a planner, I want an explicit reset, so that I can redo a month's plan without discarding my spending history.
25. As a commission earner, I want separate projected and actual income, so that I can compare expectations with results.
26. As a saver, I want an optional fixed or percentage savings goal, so that I can reserve money before allocating spending.
27. As a planner, I want to see the amount still available to allocate, so that my initial plan fits my income.
28. As a planner, I want section and overall totals to follow bucket edits, so that I never maintain the same budget twice.
29. As a planner, I want to see budget, spent and remaining per bucket, so that I can decide where to cut back.
30. As a shopper, I want to record spending beyond a target, so that overspending remains visible rather than omitted.
31. As a planner, I want to move available budget between buckets, so that I can cover overspending without inventing a transaction.
32. As a planner, I want one-month and ongoing adjustments, so that a special occasion does not permanently change my plan.
33. As a commission earner, I want a shortfall shown when actual income falls, so that I can respond without losing my original allocations.
34. As a user, I want a fresh calendar month without rollover, so that unused balances do not inflate next month's allowance.
35. As a saver, I want monthly comparisons of spending, surplus and savings rate, so that I can see how discretionary choices affect potential investments.
36. As a user, I want readable amounts in light and dark themes, so that I can spot an overrun without relying on colour alone.
37. As a user, I want local records to survive an offline restart, so that my history is available without a network.
38. As a user, I want CSV history export, so that I can reconcile purchases independently.
39. As a user, I want an encrypted full backup and restore, so that I can move devices without a hosted account.

## Implementation Decisions

### Milestone 1 — Core experience

- Build for Android first with later iOS support in mind. Local records are authoritative. No server, login or bank connection is required. The project has no existing application stack or storage schema to preserve.
- Use Buckets, Activity and Reports as the three destinations. Start on Buckets with a calendar-month selector and Discretionary / Non-discretionary tabs. Each bucket belongs to one section. Recompute descending spending order per month and section.
- Keep row expansion and expense entry separate. The row previews up to five recent entries; the row plus opens a numeric keypad with that bucket selected. Global plus opens amount-first entry. Allow a date change, name, note and optional split without requiring them. Save returns to the previous context with Undo.
- A purchase has one total, timestamp and one or more bucket portions. Portions must reconcile exactly to the total. Count portions in buckets and the purchase once overall. After edits, removals, undo or recategorization, update all affected months and summaries. Reallocation changes a plan, never a purchase.

### Milestone 2 — Budgeting

- Share one expense history across modes. Tracking hides budget controls and indicators. Switching modes never resets data. For explicit reset, preview and clear only the selected month's plan for re-entry, preserving expenses and other months. This is the working interpretation of reset, not a data wipe.
- Use calendar months, CAD by default and one selectable primary currency. Keep money calculations precise to the currency's minor unit. Do not imply an exchange-rate conversion.
- Require a target for each budgeted bucket. Section budget is the sum of its bucket targets. Total budget is the sum of both sections. Remaining equals budget less spent at each level, including negative results. Do not clamp negative buckets to zero before summing.
- Initial allocation capacity is projected monthly income less the optional savings goal. For a percentage goal, use projected income when planning. Show capacity less total budget as unallocated. Block initial over-allocation, never expense entry or income corrections.
- Projected savings at plan equals projected income less total budget. The goal is not another expense. Monthly surplus equals confirmed income less recorded expenses; if income is unconfirmed, use projected income and label the estimate. Distinguish a plan shortfall from a missed savings goal. Do not present unavailable income or a zero-income savings rate as a measured percentage.
- Reallocations cannot exceed the source's positive remaining amount. Warn before moving funds away from essentials. Transfers default to this month only; target edits default to this month onward. Offer both scopes for either. Preserve prior months and carry forward targets, not unused balances or overspending.
- Record only explicitly scheduled recurring expenses. A due occurrence posts once even after reopening offline. Future occurrences are not spending.

### Milestone 3 — Complete MVP

- Reports compares the selected and preceding months: spending by section and bucket, budget versus actual, income, surplus and savings rate where available. Tracking must remain useful without plan or income data.
- Use rounded cards, warm light surfaces, a dark theme, pastel accents, recognizable icons, large amounts, subtle motion and tactile feedback. Integrate progress bars into budgeted rows, not literal bucket illustrations. Keep name, icon, colour, section, budget and archive actions in settings. Preserve archived history.
- CSV is a readable history export, not a backup. Reconcile splits without counting parent and portions twice. Encrypted backup restores the full local state, including archived buckets, schedules, allocations and history. Failed authentication must not replace existing records.

## Testing Decisions

Use the Android app as the primary test boundary. Exercise onboarding, Buckets, Activity, monthly planning, Reports and portability through visible actions and observable results. Test outputs, not component names, internal state or database layout. Use synthetic data and controlled dates. There is no existing executable test suite; the 15 agreed acceptance cases are the baseline.

| Milestone | Checks | Required observations |
| --- | --- | --- |
| 1 | BB-01–06 | Time entry on Android, distinguish row and plus actions, undo, reconcile splits, restart offline and verify ordering and search. |
| 2 | BB-07–11 | Verify section and bucket totals, switch and reset modes, correct income, move budget across months and avoid duplicate scheduled expenses. |
| 3 | BB-12–15 | Compare reports, reconcile export and restore, inspect both themes and collect owner feedback. |

Use these worked cases to catch errors that a visually plausible screen can hide:

- Split $100 into $70 Groceries and $30 Restaurants. Move the $30 portion to Culture. Overall spending remains $100 and the plan does not change.
- Spend $320 against $300 Restaurants. Move $20 of remaining Shopping budget to Restaurants for this month. Remaining changes from −$20 to $0; spending stays $320 and next month's target remains $300.
- Plan $4,500 of spending from $5,000 income with a $500 goal. Reject another dollar of initial allocation. Confirm $4,200 income. Preserve the plan and show a $300 plan shortfall or an $800 gap including the goal, never a combined $1,100.
- With $5,000 confirmed income, increasing expenses from $4,000 to $4,200 reduces surplus from $1,000 to $800 and savings rate from 20% to 16%.

Review cumulatively by milestone. Record build, device, check ID, observed result, evidence and status (pass, fail, blocked or not run). Keep results separate from criteria. A familiar user should record $18.50 from the open bucket list in under five seconds, from first tap to save confirmation. Automation cannot substitute for human timing or the owner's assessment of whether daily use beats the previous method.

## Out of Scope

No bank integration, import inbox, automatic categorization, notifications, shared budgets, cloud sync, required accounts, widgets, iOS release, additional app lock, investment portfolio tracking or public launch. Defer history-based suggestions, advanced trends, multi-month averages and custom budget periods. No balance rollover.

## Further Notes

The first release is for individual use. Judge it by whether entering a purchase is quick, remaining discretionary funds are obvious, changes are easy to explain and the user can see what spending leaves for investing. A later bank inbox should count an uncategorized purchase once overall without assigning it to either section prematurely. That future workflow must not complicate manual entry.
