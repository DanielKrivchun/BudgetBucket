# Budget Bucket — agreed behaviour

## Modes and platform

- Build a mobile app for Android first, with iOS support planned.
- Choose Tracking or Budgeting from the start. Tracking requires neither income nor budgets. Budgeting does not require prior tracking.
- Switching to Budgeting counts all expenses in the selected month, including those entered before switching. Returning to Tracking hides the plan without deleting it. Switching back restores it.
- Offer an explicit reset. Working interpretation: reset the selected month's plan for re-entry, not the expense history. Preview the scope before applying it and leave other months unchanged.
- After the MVP, offer optional budget suggestions when enough history exists; never apply them automatically.

## Monthly buckets

- Use calendar months initially. Custom periods are a possible future addition.
- Both modes have two tabs: Non-discretionary (essentials) and Discretionary (optional spending). People choose their own buckets in each.
- Plan against projected monthly income, including expected commissions. Keep optional confirmed actual income separate. Until confirmed, label income-based savings estimates as projected.
- An optional monthly savings goal (fixed amount or percentage of income) reduces income available for spending. Keep it outside both spending sections. Cap initial allocations at the available amount.
- Sum bucket budgets to calculate each section budget automatically. Income corrections update savings estimates, not bucket amounts. Accept corrections even if they produce a shortfall and show the shortfall clearly.
- When budgeting, set a target and show the budget, spent amount and remaining amount, even when negative. Flag overspending but never block expense entry, even if actual spending exceeds income.
- Move budget between buckets within or across sections, up to the source's remaining funds. Warn when moving funds away from essentials. Offer a choice between this month only and this month onward. This changes the plan, not the spending history.
- Default transfers to this month only and regular budget edits to this month onward. Offer both choices for either action. Never rewrite previous months' budgets.
- No rollover of unused balances. Keep past months available for review.
- Within each tab, sort buckets by total spending in the selected month, highest first. Changing months changes the ranking.

## Quick entry

- Bucket first: tap the bucket's own **+**, enter the amount on the numeric keypad and save. Tapping the row itself expands history instead.
- Amount first: tap **+**, enter the amount, choose a bucket and save.
- Both paths default to now and allow an optional date change, name and note. Neither requires opening extra fields to save. Offer Undo after saving.
- Allow editing and recategorizing expenses. Update affected bucket and section totals without moving budget. A split purchase counts once overall and only its assigned portions count in each bucket.
- Automatically record only recurring expenses explicitly scheduled by the user, such as rent and subscriptions. Do not infer recurring charges from history at launch.

## Mobile experience

- Open on Buckets, with Discretionary selected, a month selector and the section summary above the list. Emphasize remaining funds in Budgeting and spending in Tracking. Bottom navigation: Buckets, Activity, Reports. Activity supports searching, filtering and editing transactions.
- Start with warm light backgrounds and a dark theme, rounded cards, distinctive pastels, recognizable icons, clear typography and large amounts. Use subtle motion and tactile feedback. Integrate progress bars into bucket rows in Budgeting; avoid literal buckets and repetitive text-and-bar layouts. Keep Tracking free of budget indicators.
- Expand a bucket inline to preview its five latest transactions for the selected month. Tap a transaction for date, time and any description or note. Open the full bucket for all expenses that month and comparisons with prior months.
- Offer selectable starter buckets, custom buckets or a blank start. Keep name, icon, colour, section, budget and archive controls in bucket settings, not on the main list. Archiving preserves history.
- Defer notifications. Future Android widgets: small quick-add keypad shortcut; larger version with discretionary balance, favourite buckets and quick add.

## Monthly overview and report

- Reports compares the selected and preceding months: income versus expenses, spending by section, monthly savings and savings rate, and budget versus actual spending where applicable. Defer longer trends and averages.
- Show the total budget, spending by section, remaining discretionary budget across all discretionary buckets, and remaining budget beside each bucket.
- Show monthly spending and what was left over in historical reports. Distinguish money left in the spending plan from income left after expenses.
- Help people see how spending affects what they could save or invest. Do not describe unspent income as an actual investment.

## Personal use, privacy and portability

- Start with an individual, Android-first proof of concept for personal use. Public distribution is a possibility, not a launch requirement. No shared budgets or required account.
- Manual tracking and budgeting work offline with financial records stored locally. Support CSV history export and encrypted full backup and restore. An optional app lock is low priority.
- Default to CAD and make the primary currency easy to choose in Settings.

## Future bank imports

- No bank connections or automatic categorization in the first release. User-scheduled recurring expenses are not inferred from transaction history.
- Later, imported purchases awaiting review appear in an Uncategorized inbox in Activity. Count them once in overall spending but not in either section until assigned. Allow assignment, splitting and exclusion of non-expenses such as transfers and credit card payments.
