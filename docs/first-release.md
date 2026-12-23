# Budget Bucket — Android first-release specification

**Scope confirmed after six design rounds.** See [product decisions](product-decisions.md) for detailed behaviour, the [glossary](../GLOSSARY.md) for terms and the [local-first decision](adr/0001-local-first-personal-budget.md) for storage rationale. This is a specification, not a completed build.

## What the first build should prove

Can one person record purchases quickly enough to keep doing it, then use the same history to make and adjust a monthly plan? Test on an Android phone, offline, without an account.

1. **Start in either mode.** Select, create or skip starter buckets. Pick a currency in Settings (CAD by default). Switch from Tracking to Budgeting without losing or duplicating expenses. Include spending already recorded for the selected month.
2. **Record an expense.** Open on Discretionary. Tap a row to preview five transactions or its + to enter an amount. The global + starts amount-first. Default to now, with optional date, name and note. Save with Undo. Aim for under five seconds for a familiar bucket from the open home screen.
3. **Review and correct.** Open the full bucket or Activity. Edit, recategorize, split or remove a mistaken entry. Preserve history when archiving a bucket. Support explicitly scheduled recurring expenses.
4. **Plan and adjust.** Set projected income, optional savings goal and bucket budgets. Move budget without moving expenses. Support temporary and ongoing changes. Record overspending and actual income without rewriting the plan.
5. **Review the month.** Show budget, spending and remaining by section and bucket. Compare with the preceding month. Distinguish planned savings from income less recorded spending. Label estimates and show a shortfall when applicable. Do not roll balances forward.
6. **Keep control of records.** Retain records after restart, export CSV and verify an encrypted backup can restore the full plan and history.

## Implementation plan

1. **Core experience.** Build the offline transaction store and Tracking flow first. Deliver starter and custom buckets, both add paths, inline previews, Activity, corrections and splits. Test a purchase through restart on Android and time the fast path.
2. **Budgeting.** Use the same transactions for both modes. Add monthly plans, income, savings goals, mode switching and reset, reallocations, recurring expenses and section summaries. Verify the examples below across month boundaries.
3. **Complete MVP.** Add Reports, comparisons, detailed customization, CSV and encrypted backup/restore. Review both themes, repeat earlier checks, and compare daily use against the owner's current method.

### Reviewing each milestone

Use the [acceptance checklist](acceptance.json) as the single list of checks. Filter by milestone up to and including the one under review. Keep IDs stable when refining checks. Test with synthetic records. Report the build, device and one result per ID; do not edit the checklist to record a run.

Example result: `{"id":"BB-01","status":"not_run","observed":"No Android build yet","evidence":[]}`.
Use `pass` only with the requested evidence, `fail` for a demonstrated mismatch, `blocked` with a reason when verification cannot proceed, or `not_run`. Report missing checks separately. Automated timing cannot establish human entry speed, and an agent cannot certify personal preference. Keep those outcomes separate from software test results.

## Acceptance examples

- Split a $100 purchase into $70 Groceries and $30 Restaurants. Overall spending rises by $100, not $200. Move the $30 to Culture and verify the overall total stays unchanged.
- With $5,000 projected income and a $500 goal, allow $4,500 of budgets. Confirm $4,200 actual income: preserve the plan and show the $300 gap to cover spending and $800 gap to meet the goal as well.
- Spend $320 of a $300 Restaurants budget. Show $20 over. Transfer $20 from Shopping for this month only. Restaurants now has $0 remaining, actual spending is unchanged and next month's target is $300.

## After the proof of concept

Defer history-based budget suggestions, longer-term trends and averages, widgets, cloud sync and iOS support. Revisit optional app lock and public distribution after personal testing. Keep bank imports and their review inbox separate from the manual release. No automatic categorization or notifications in this build.
