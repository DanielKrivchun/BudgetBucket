# Budget Bucket redesign

## Agreed direction

Settle the design before resuming feature tickets. Reconsider layout, controls and interactions, not just colours. Preserve the [financial rules and entry paths](../product-decisions.md), including the [five-second goal](../first-release.md) for familiar buckets.

Make the app feel personal and recognizable. Explore the idea of giving money a place of its own: a jar, pocket, open rim or other container can suggest a bucket without depicting a literal pail. In Tracking, never imply a spending limit or remaining balance.

## Visual exploration — not approved UI

![Three Tracking home concepts, left to right: editorial list, illustrated grid, bold graphic list](tracking-concepts.png)

**Selected direction: C, the graphic list.** Keep bold figures and compact, recognizable pictograms. Use one bucket per row, not a grid. Avoid detailed illustrations that compete with amounts. The palette is open.

![Graphic list variations: blue Tracking, teal Tracking, teal Budgeting](graphic-list.png)

**Selected treatment: middle screen, not the earlier grid.** Use its understated, borderless bucket backgrounds. Keep the pictogram fixed; in Budgeting only, let the pastel backdrop drain as remaining funds decrease. This replaces the separate progress bar proposed in the original brief. Keep amounts bold, lighten supporting text and separators, and compact the header.

![Indigo, burnt orange and cobalt](palettes.png)

**Selected palette and typography:** cobalt (#315CCE), 40% fill opacity over the faint bucket silhouette and locally bundled [Inter](./LICENSE). Use medium names, semibold row figures and a bold total. The [interactive study](./fill.html) takes precedence over the generated boards for lettering and fill.

**Section header: solid cobalt in both modes.** Update the amount as spending changes, never the header background. Only individual bucket backgrounds drain, and only in Budgeting.

## Expense entry

Expand the selected bucket inline, pushing later rows down instead of sliding a sheet up over the screen. Its compact + retains a 48 dp touch target and becomes a minus to collapse. Open directly on the large amount and custom decimal keypad, with a full-width cobalt Save action. A row's + preselects that bucket; the global action allows amount first, above the list. Choose buckets from a searchable list showing frequently used buckets first. Keep date, name, note and split controls out of the required path. Validate all portions before accepting a split and offer Undo after saving.

Animate the panel height, following rows and any necessary scrolling together. Do not reserve a blank gap before revealing content. Respect reduced motion. Whether opened from the row (history) or + (entry), show one minus on the expanded row and no duplicate close icon. Back returns from nested steps; standalone amount-first entry has Cancel because it has no parent row.

The [expense-entry prototype](./expense.html) uses five sample buckets for the current month. Entries live only in the tab. Tap a row to review demo purchases, including other dates. Reset demo or reload to start over. This is a focused entry study, not the final navigation or history design.

## Android implementation

Tracking uses the solid cobalt header, bundled Inter, static tinted icons, inline monthly history and the native expense editor. Tracking has no budget denominator: do not drain its icons. Budgeting shows remaining amounts and drains only the tinted backdrop, leaving the pictogram fixed. Overspent rows show the amount over in red.

Back from Details or Split discards only that step's unconfirmed changes. Done and Apply split update the draft; Save writes the purchase. While editing, hide Undo for the previous purchase so it cannot discard the draft. Restore it on cancellation. Split feedback shows how much is unassigned or over the purchase total.

Still to explore: Activity and Reports layouts, Budgeting and dark mode.
