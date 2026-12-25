# Changelog
## 2.05 — Integrate adaptive placement search with multi-sheet inventory planning
- Continue from the 2.04 expanded-ordering engine: preserve the 272-candidate search for jobs up to 500 panels and the bounded 100-candidate large-job path.
- Integrate deterministic, bounded inventory lookahead: three sheets for inventories with up to three distinct stock types, two sheets for larger inventories, and one-sheet mode without lookahead.
- Preserve the stock-axis adapter so visible Width × Length inventory rows are converted to cutting Length × Width exactly once; retain the 279 × 8 mm fit regression.
- Protect constrained panels with optimistic material, thickness, grain, kerf, trim and remaining-capacity checks; if stock cannot complete the order, return the best valid partial plan rather than an empty result.
- Fill earlier sheets first when plan quality ties, retain exact physical stock IDs, and prefer the largest reusable remnant on the final selected sheet.
- Add bounded-search progress accounting and regressions for mixed-size stock reservation, three-sheet completion, partial inventory, stable stock IDs, front-loaded sheet use and final-remnant quality.
- Keep the compact table UI, results screen, diagram styling and exports unchanged.
- Set Android versionName to 2.05 and versionCode to 205.

## 2.03 — Saw-path and reusable-remnant refinement
- Keep the first 224 placement candidates and the adaptive best-split selection introduced in 2.02.
- Rebalance the final 48 candidates to test both saw-path-first/remnant-second and remnant-first/saw-path-second feature pairs on the best baseline split.
- Preserve three supplemental part orderings, all original kerf/trim/rotation/grain rules, the 272-candidate cap for jobs up to 500 panels and the strict 100-candidate cap for larger jobs.
- Use the matched 100-panel/10-sheet CutList reference benchmark to compare sheet usage, cuts and total saw path; retain the 3-sheet inventory regression and 279 × 8 cm fit regression.
- Keep the compact table-based interface unchanged.
- Set Android versionName to 2.03 and versionCode to 203.

## 2.02 — Adaptive best-split refinement
- Keep the 224-candidate baseline round across the established part orderings and every enabled split strategy.
- Rank split strategies using the active optimization priority, then concentrate the final 48 remnant-aware candidates on the best baseline split while still covering all three supplemental orderings.
- Keep the total 272-candidate budget for jobs up to 500 panels and the strict 100-candidate budget for larger jobs; explicit user cut-direction preferences remain unchanged.
- Add deterministic tests for best-split selection, tie-breaking, supplemental ordering coverage and unchanged baseline split coverage.
- Add an MDFCut 10-sheet/100-panel inventory benchmark using the exact public CutList dataset, sheet dimensions and kerf; verify all panels are placed and reversing input rows preserves the same physical layout.\n- Update the public CutList probe to report visible layout snapshots separately from full search completion, so a 97%-progress snapshot is not mislabeled as a completed calculation.
- Preserve the compact table UI and all existing cutting geometry, inventory, kerf, trim, rotation, grain and export behavior.
- Set Android versionName to 2.02 and versionCode to 202.

## 2.01 — Reusable-offcut-aware placement scoring
- Add two placement-score features that estimate the largest reusable remnant left by each candidate split: remnant area and its short side.
- Preserve the established first 224 candidate scores and replace the supplemental 48 scoring modes with remnant-aware pairs for jobs up to 500 panels.
- Keep the 100-candidate cap for larger jobs, sampled as 60 legacy, 20 saw-path and 20 remnant-aware scoring candidates.
- Keep all prior cut geometry, kerf, trim, rotation, grain, inventory-axis, stock identity, and layout-validation rules.
- Add deterministic unit tests for horizontal-first versus vertical-first remnant geometry, legacy score compatibility, new feature coverage, and the large-job budget.
- Extend benchmark output coverage through the existing 100 seeded random workshop datasets, three-sheet/100-panel fixture, 279 × 8 cm inventory regression, and three 10-metre cabinetry jobs.
- Keep the simple table-based UI unchanged. This is a development candidate pending CI and benchmark verification, not a published store release.
- Set Android versionName to 2.01 and versionCode to 201.

## 2.00 — Adaptive optimizer candidate
- Preserve the verified 224-candidate search schedule and add up to 48 deterministic candidates across constrained-orientation and repeated-row quantity orderings for jobs up to 500 panels.
- Keep the bounded 100-candidate search for larger orders.
- Retain kerf, edge trim, rotation, grain and material constraints, stock-axis correction, inventory identity and geometry validation.
- Add repeatable five-order, random-layout, 1,000-panel and 10-metre cabinet benchmarks; reference comparison remains observational and is not treated as proof of global optimality.
- Keep the user interface and existing simple table-based workflow unchanged.
- Set Android versionName to 2.00 and versionCode to 200.
- This is a test candidate on a development branch, not a published store release.

## 0.16.7 — Extend search ordering diversity without changing the UI
- Keep the previously verified 224-candidate schedule unchanged.
- Add up to 48 search candidates across constrained-orientation-first and repeated-row quantity orderings for jobs up to 500 physical panels.
- Preserve the 100-candidate cap for larger jobs and add regression coverage for all supplemental ordering/split pairs.
- Extend public CutList comparison observation and retain incomplete-but-valid results instead of treating a still-running search as an application failure.
- Make emulator screenshot extraction best-effort after successful UI tests; missing optional screenshot files no longer fail a green instrumentation run.
- Increase Android versionCode to 62 and versionName to 0.16.7.

## 0.16.4 — Fix stock-axis conversion and long narrow panel fit
- Correct the inventory-to-cutting coordinate mapping: the inventory table stores Width × Length, while the optimizer operates in Length × Width axes. Rectangular stock sheets are now passed to the engine in the same orientation used by the part table.
- Reuse the same stock-axis adapter in unplaced-part fit diagnostics so the explanation and the actual optimizer agree.
- Add a regression for a 279 × 8 cm panel on a 280 × 207 cm stock sheet with 3 mm kerf and rotation disabled; it must fit without rotation.
- Add a kerf/rotation boundary matrix covering 2790 mm, exact sheet-edge fit, a 3 mm kerf remainder, a remainder smaller than kerf, and an allowed 90° rotation.
- Keep the current simple interface and diagram styling unchanged; this release changes the optimizer's stock geometry mapping and tests only.
- Increase Android versionCode to 59 and versionName to 0.16.4.

## 0.16.3 — Add black-box reference fingerprint suite
- Add eight controlled CSV datasets for row-order sensitivity, kerf-boundary fit, rotation, offcut geometry, grouped-versus-expanded quantities, and mixed aspect ratios.
- Add a repeatable test harness that records sheets, placed/unplaced parts, cuts, total saw travel, waste, reusable offcuts, and a normalized physical-layout signature for every probe.
- Verify that reversing source rows and grouping identical quantities do not change MDFCut's physical layout when the actual panels are equivalent.
- Keep the production search budget, geometry rules, and user-facing options unchanged while collecting reference-comparison evidence.
- Increase Android versionCode to 58 and versionName to 0.16.3.

## 0.16.2 — Improve stock-aware layout search and CutList-style diagram output
- Expand jobs up to 500 panels to 224 deterministic candidates: four complete passes across 14 part orderings and all four guillotine split strategies, without changing the 100-candidate cap for larger jobs.
- Add two stock-aware part orderings: tightest feasible stock-fit slack first and aspect-ratio proximity to the stock sheet; precompute their sort keys to avoid repeated work during sorting.
- Keep the large-job budget at 100 while retaining 80 legacy score pairs and 20 saw-path-aware pairs.
- Match the reference diagram's muted six-colour palette and navy-blue dashed edge-banding marks across the Compose preview, PDF and SVG. Use the corresponding blue BANDING layer in DXF.
- Add a tight-kerf adjacency regression, pixel-level emulator verification of blue banding, a 100-million-quantity early-rejection test, and a timed 5,000-panel maximum-input test.
- Increase Android versionCode to 57 and versionName to 0.16.2.

## 0.16.1 — Include saw-path scoring in the large-job search budget
- Keep large jobs at 100 candidate evaluations while replacing 20 legacy score pairs with 20 complementary pairs that place local saw-path length in the primary and secondary scoring positions.
- Sample 80 legacy pairs across the full 10×10 feature grid with a coprime stride, keeping all ten primary and secondary features represented.
- Preserve the 192-candidate small-job search and all existing geometry, kerf, trim, rotation, grain and inventory rules.
- Add regression tests for large-job feature coverage and report a reproducible 1,000-panel fractional-centimetre benchmark (placement count, sheets, cuts, saw path, waste and runtime).
- Increase Android versionCode to 56 and versionName to 0.16.1.

## 0.16.0 — Add local saw-path-aware placement scoring
- Preserve all 100 established placement-score pairs and append 21 pairs that use the actual incremental saw travel for each candidate placement and cut direction.
- Under the default least-waste priority, compare total saw-path length before cut count after sheet count and total unused area; the separate fewest-cuts priority remains cut-count-first.
- Preserve all 144 established search candidates exactly, then add 48 saw-path-aware candidates (one per ordering/split pair) for a 192-candidate small-job search; retain the 100-candidate cap for larger jobs. The five input-order benchmark may improve on, but must not regress beyond, the verified 164,462 mm result.
- Add unit tests for local two-cut path calculation, score-pair compatibility and expanded candidate coverage.
- Increase Android versionCode to 55 and versionName to 0.16.0.

## 0.15.9 — Preserve verified short path while canonicalizing source order
- Build the canonical part sequence from stable source label/name fields, then physical dimensions and cutting metadata; this makes the original and reversed source-order candidates reproducible after any input-row permutation.
- Restore the verified 12-ordering × 4-split, 144-candidate schedule and retain a deterministic reverse-canonical candidate rather than the raw incoming row order.
- Strengthen the 100-panel five-permutation regression with an exact 164,462 mm path-length target from the previously verified best plan.
- Increase Android versionCode to 54 and versionName to 0.15.9.

## 0.15.8 — Add stable source-order variants and broaden canonical search
- Add deterministic source-label/name ascending and descending orderings while retaining all physical-geometry heuristics; neither variant depends on the incoming row position.
- Expand jobs up to 500 panels from 144 to 168 candidates, covering all 14 ordering families and four split strategies three times each; retain the 100-candidate cap for larger jobs.
- Change the coprime sampling stride to 17 and extend coverage tests through 14 ordering families.
- Keep the five-permutation regression: all permutations must return exactly the same sheet plan and saw-path length.
- Increase Android versionCode to 53 and versionName to 0.15.8.

## 0.15.7 — Make layout search independent of input row order
- Canonicalize active part rows using physical dimensions and cutting-relevant metadata before generating search orderings.
- Replace the incoming-row reverse candidate with a twelfth deterministic width/height ordering; resolve heuristic ties using canonical row rank rather than input order.
- Make the 144-candidate ordering/split schedule operate on the same candidate set for every permutation of the same parts.
- Strengthen the five-order 100-panel benchmark to assert that all five permutations return identical sheet plans and total saw-path lengths.
- Increase Android versionCode to 52 and versionName to 0.15.7.

## 0.15.6 — Search a direct shortest-saw-path split and expand small-job coverage
- Add an automatic split strategy that compares the real local saw travel for vertical-first versus horizontal-first guillotine cuts; explicit horizontal/vertical preferences are unchanged.
- Expand jobs of up to 500 panels to 144 deterministic candidates, covering every available ordering and all four automatic split strategies at least three times; keep 100 candidates for larger jobs to bound runtime.
- Retain the coprime stride to spread scoring groups across the ordering/split search space.
- Add regression tests for shortest-path split choice, full four-way ordering/split coverage and the large-job search cap.
- Increase Android versionCode to 51 and versionName to 0.15.6.

## 0.15.5 — Minimize total saw-path length after cut-count ties
- Add a shared total-cut-length metric that sums generated vertical and horizontal saw-path segments in millimetres without discarding half-millimetre kerf-centre coordinates.
- Under the least-waste priority, compare total saw-path length after equal unused stock area and equal cut count, before internal scrap classification.
- Add a regression test proving that the shorter saw path wins when stock usage, cut count and scrap all tie.
- Keep the 100-candidate search, geometry, kerf, trim, rotation, grain and other optimization priorities unchanged.
- Increase Android versionCode to 50 and versionName to 0.15.5.

## 0.15.4 — Prefer fewer cuts before internal scrap tie-breaks
- Align the least-waste comparator with the visible stock-area objective: after all panels and sheet count, compare total unused stock area, then cut count, before MDFCut's internal kerf/scrap classification.
- Add a regression case where a lower-cut layout has slightly more internally classified scrap but the same total unused stock area.
- Keep the independent fewer-cuts and smaller-stock priorities unchanged.
- Increase Android versionCode to 49 and versionName to 0.15.4.

## 0.15.3 — Balanced sampling across the 100-layout search
- Replace adjacent ordering/split scheduling with a coprime stride so each ten-score primary objective samples the available ordering/direction combinations across the full search space.
- Preserve the 100-layout runtime budget and guarantee that the first full cycle visits every available ordering/split pair for supported job sizes.
- Add regression coverage for full-cycle coverage and even distribution within each primary scoring group.
- Keep geometry validation, kerf, rotation, grain, edge trim, minimum trim, and all optimization priorities unchanged.
- Increase Android versionCode to 48 and versionName to 0.15.3.

## 0.15.2 — Complete 100-strategy search coverage and waste-first ranking
- Fix the candidate schedule so the 100-run search covers every distinct part-ordering and available guillotine split-direction pair instead of repeatedly coupling each ordering to only one split direction.
- Refine the least-waste comparator to minimize total unused stock area first, then unrecoverable kerf/scrap area, then cut count, and use reusable-offcut shape as a later tie-breaker.
- Add regression tests for complete ordering/split coverage and for cut-count ranking after equal unused and scrap areas.
- Keep the shared 100-panel comparison fixture, 100 seeded randomized workshop datasets, 500 randomized geometry layouts and 1,000-panel fractional-centimetre stress test.
- Increase Android versionCode to 47 and versionName to 0.15.2.

## 0.15.1 — Correct fit-all panel-row priority
- Fix fit-all inventory ranking so layouts that place the same number of panels on the same number of sheets prefer layouts covering more distinct source rows.
- Use total placed panel area as the next tie-breaker before reusable-offcut quality.
- Keep complete-panel placement and sheet-count priorities ahead of these quality tie-breakers.
- Add a deterministic 100-dataset randomized regression run covering standard panels, narrow strips, fillers, long rails, multiple sheet sizes and kerf settings.
- Increase Android versionCode to 46 and versionName to 0.15.1.

## 0.15.0 — One hundred packing strategies and reusable offcut priority
- Replace the seven-mode search with 100 distinct placement score combinations (10 primary fit objectives × 10 secondary tie-breakers).
- Run exactly 100 candidate layouts per optimization, rotating through the available part orderings and guillotine split directions to keep the workload bounded.
- Enforce the ranking order: place every feasible panel first, then minimize consumed sheet count, then prefer the largest and most reusable offcut (area and short-side quality), followed by lower scrap and fewer cuts.
- Keep kerf, edge trim, minimum-trim, rotation eligibility and geometry validation constraints active in every candidate.
- Add tests confirming 100 distinct strategies at all workload sizes and that an incomplete layout never beats a complete layout for offcut quality.
- Increase Android versionCode to 45 and versionName to 0.15.0.

## 0.14.9 — Largest-free-space-first packing
- Add a seventh placement scoring strategy that prioritizes the largest currently available free rectangle, then prefers tighter fit within that space.
- Run the new strategy for small, medium and large part sets while retaining the existing multi-order, split-direction and comparator search.
- Keep area-descending part ordering so the largest remaining panels are considered first; repeatedly fill all compatible free rectangles until no remaining panel fits.
- Preserve existing kerf, edge-trim, minimum-trim, rotation and geometry validation rules.
- Add regression coverage for strategy inclusion at all workload sizes, complete panel accounting and non-overlapping layouts.
- Increase Android versionCode to 44 and versionName to 0.14.9.

## 0.14.8 — Live optimization progress
- Replace the calculation spinner-only feedback with a determinate percentage indicator that advances while each layout candidate and physical panel is evaluated.
- Track progress across the full inventory-selection search, including comparisons between compatible stock batches and repeated sheet selections.
- Keep progress monotonic and report 100% when the search finishes, including early completion, single-sheet mode and cases where no compatible layout can be selected.
- Add regression tests for monotonic progress and final completion in both the single-sheet optimizer and inventory optimizer.
- Increase Android versionCode to 43 and versionName to 0.14.8.

## 0.14.7 — Full-screen results, editable stock quantities and deeper optimization
- Keep the dedicated CutList-style results workspace: after calculation, the sheet diagram uses the available screen area, with sheet navigation at the top and results/export actions at the bottom.
- Group physically equivalent saved stock sheets into one inventory row and show the actual quantity instead of a hard-coded 1. Tapping the quantity opens an editor; increasing/decreasing it creates/removes physical sheet records without changing dimensions or metadata. Dimension/metadata edits, enable/disable, delete and CSV export operate on the complete batch.
- Expand the placement search with six scoring heuristics for small jobs, four for medium jobs and three for large jobs, across multiple part orderings and all available guillotine split directions.
- Align optimization priorities to CutList's public options: least wasted area, fewer cuts, smaller stock sheets first; preserve MDFCut's additional fit-all-parts priority.
- Enforce minimum trim dimension during placement so a candidate is rejected when it would require a narrow leftover strip, not merely hide the strip from the offcut list.
- Add regression tests for inventory batch quantity, tappable quantity cell, priority comparators, stock selection, minimum trim, multi-sheet navigation workspace and emulator viewport dimensions.
- Increase Android versionCode to 42 and versionName to 0.14.7.

## 0.14.6 — Dedicated CutList-style results workspace
- After a successful optimization, open a dedicated cutting-results screen instead of leaving the sheet diagram embedded below the parts, stock and options forms.
- Let the sheet drawing use the full available app viewport beneath the top bar. Keep sheet navigation in the top bar and place statistics, cut sequence, unplaced parts, image export, print, SVG, DXF, offcut saving and Excel export in a compact scrollable action strip.
- Keep a back action to return to the editable project. If a result still exists, provide a one-tap action to reopen the dedicated results screen.
- Add an Android emulator regression that measures the dedicated results workspace against device width and height.
- Increase Android versionCode to 41 and versionName to 0.14.6.

## 0.14.5 — True full-screen sheet preview
- Expand the sheet preview to the full phone viewport instead of the embedded result-card dimensions; the full-screen dialog uses the entire window width and height while keeping the toolbar outside the drawing canvas.
- Pin the enter/exit full-screen button so it remains visible even when the remaining diagram tools need horizontal scrolling.
- Apply safe drawing insets so the toolbar and diagram do not sit beneath Android system bars.
- Automatically choose the sheet orientation that produces the larger fit on the phone screen; the user can still rotate it manually.
- Add an Android emulator regression test that measures full-screen preview width and height against the device display.
- Increase Android versionCode to 40 and versionName to 0.14.5.

## 0.14.4 — Sheet typography and CutList-style controls
- Fix the A+/A− control so it scales the actual diagram text: panel dimensions, part labels, reusable-offcut measurements, cut-order numbers and outer sheet dimensions. Text now has a wider 0.60×–2.50× range while still shrinking when a label cannot fit inside a small panel.
- Reorder the diagram toolbar to the reference workflow: pan/zoom lock, reset, zoom in/out, text size, palette, dimensions, cut order and rotation.
- Extend voice-entry transcript parsing to accept the multiplication sign (×) and “by”, in addition to Persian dimension separators.
- Add Persian/Arabic numeral, decimal, compound-number, multiple-row and Android-rendering regression coverage. The UI test checks that A+ changes pixels in the drawing itself.
- Increase Android versionCode to 39 and versionName to 0.14.4.

## 0.14.3 — Persian voice entry for part dimensions
- Add a microphone action beside the Parts table to dictate dimensions instead of typing them.
- Parse phrases such as “100 در 57 یک عدد” and “صد در پنجاه و هفت سه عدد” into Length, Width and Quantity.
- Support Persian and Arabic digits, common Persian number words, explicit quantities, and multiple entries separated by commas or “بعدی”.
- Show a review dialog with the recognized phrase and parsed rows before inserting them into the Parts table.
- Fill existing blank rows first and append rows only when needed; respect the project's current measurement unit.
- Add parser unit tests and advance Android versionCode to 38 / versionName to 0.14.3.

## 0.14.2 — Compact PVC marks and full-screen sheet preview
- Replace the input banding tick with a tiny four-edge diagram showing exactly which sides receive PVC.
- Draw selected PVC edges as thin dotted orange lines and move the sheet toolbar above the drawing, matching the Cut List Optimizer layout.
- Add a full-screen sheet view so zooming uses the phone display instead of the small embedded preview.
- Keep measurements visible on narrow panels such as 100 × 8 by shrinking compact dimension text and retaining the combined size when an axis label does not fit.
- Make manually entered panel labels visible on smaller placements; change reusable offcuts from cream to white.
- Rename the Options control to “نوار PVC” and move stock quantity into the previous label column.
- Keep each part row’s disable and delete actions separate.
- Increase Android versionCode to 37 and versionName to 0.14.2.


## 0.14.1 — Cut List Optimizer-style diagram details
- Display panel and offcut dimensions in the project's selected unit across the on-screen preview, PDF, SVG and DXF; fix centimetre labels being scaled down (for example, 100 showing as 10).
- Draw selected edge-banding sides directly on panels with orientation-aware orange markers in the preview and exported diagrams.
- Add saved diagram options for panel dimensions, colour fills, labels, cut order and banding marks.
- Align the sheet toolbar with the reference order, use muted colour-filled panels and hatched offcuts, and place total sheet dimensions outside the board in screen and PDF output.
- Add regression tests for unit conversions, rotated banding, vector exports and the rendered Compose preview.
- Increase Android versionCode to 36 and versionName to 0.14.1.

## 0.14.0 — Optimizer-style cutting sheet preview
- Redesign the cutting-sheet view with a dedicated sheet header, a larger clipped drawing area and a fixed bottom toolbar separated from the diagram.
- Move the sheet's length/width dimension lines outside the board, add clearer part labels and measurements, and keep reusable offcut dimensions subtle inside the remnant areas.
- Improve pan and zoom range, keep controls outside the zoomable canvas, and reset the view after changing sheet orientation.
- Increase Android versionCode to 35 and versionName to 0.14.0.

## 0.13.9 — Offcut labels, compact options and large-order stress test
- Add subtle centimetre dimensions inside reusable offcuts on the cutting-sheet preview, PDF sheet diagrams, SVG files and DXF files, including correct labels after 90° display rotation in the interactive preview.
- Replace bulky option switches with compact blue checkboxes and slightly stronger option text.
- Add a real 1,000-panel optimizer test using decimal centimetre dimensions and verify that every panel is either placed or reported as unplaced.
- Increase Android versionCode to 34 and versionName to 0.13.9.

## 0.13.8 — Align parts table columns
- Align the header separators with the part-entry row separators, including the grain/actions column.
- Center the grain/actions heading over its fixed-width controls column so headings and editable cells line up consistently.
- Increase Android versionCode to 33 and versionName to 0.13.8.

## 0.13.7 — Fit all parts optimization priority
- Add a fourth Optimization priority option in Settings: “Fit all parts”.
- Prioritize the maximum number of physical panels placed; on ties, prefer more distinct part rows and greater placed-panel area before waste and cut count.
- Persist the new priority value in saved projects and preserve older priority values.
- Increase Android versionCode to 32 and versionName to 0.13.7.

## 0.13.6 — Two-row stock entry and clean output labels
- Start raw-sheet inventory entry with two blank rows; append another blank row after the last row has dimensions and a positive quantity.
- Stop generating P1/P2 and S1/S2 placeholder labels when panel-label display is enabled; hide legacy generated P-number codes in result, PDF, Excel, SVG and DXF output while preserving user-entered labels.
- Remove unnecessary trailing decimal zeroes from displayed measurements, so 279.00 is shown as 279 and 40.20 as 40.2; entering 279 cm still converts internally to 2,790 mm.
- Present banding as four simple on/off edge choices (top, bottom, left, right); no thickness/type dropdown is shown. A fixed internal default is used for metering.
- Display the two dimensions of each panel together inside the cutting-sheet diagram, for example `40×20`, matching the compact Cut List Optimizer-style presentation.
- Increase Android versionCode to 31 and versionName to 0.13.6.

## 0.13.5 — Stabilize blank-cell UI regression tests
- Invalidate calculated cutting output after dimension edits in either column order for both parts and inventory.
- Replace the unsupported Compose `assertDoesNotExist` import with an empty-semantics-query assertion compatible with the pinned Compose UI test dependency.
- Keep the emulator regression check that empty optional material and thickness cells do not display defaults such as MDF, 16 or a dash.
- Increase Android versionCode to 30 and versionName to 0.13.5.

## 0.13.4 — Finish inventory grid cleanup
- Remove the remaining empty helper-text container under the stock table that prevented Kotlin compilation.
- Make the delete-all-inventory action reset every new stock row without filling the material cell.
- Correct the fallback part name for CSV rows with no label.
- Increase Android versionCode to 29 and versionName to 0.13.4.

## 0.13.3 — Clean input cells and synchronize cutting results
- Keep empty material and thickness cells blank; apply defaults only internally when saving new stock or parts.
- Leave empty banding and inventory-label cells visually blank, and remove redundant helper/metadata rows from entry tables.
- Align CSV-imported dimensions with the manual Length × Width table order.
- Clear old cutting results whenever part rows, stock rows, kerf, matching options or project settings change.
- Added regression tests for blank optional fields, stock-row growth, dimension mapping and empty-cell UI behavior.
- Increased Android versionCode to 28 and versionName to 0.13.3.

## 0.13.2 — Inventory entry verification
- Added an accessible inventory-table menu label so the stock-entry controls can be operated and tested reliably.
- Added an Android emulator UI regression test confirming that Add stock row creates additional editable inventory cells.
- Kept the existing compact right-to-left table layout, blank input cells, and cutting calculations unchanged.
- Increased Android versionCode to 27 and versionName to 0.13.2.

## 0.13.1 — Clean part and stock entry fields
- Removed leftover placeholder words from empty part-entry and stock-inventory input cells after the left-to-right table layout change.
- Kept the column headings and all table data-entry behavior intact; empty cells now remain visually clear.
- Increased Android versionCode to 26 and versionName to 0.13.1.

## 0.13.0 — Complete Excel workbook export
- Added a real XLSX workbook export with separate Summary, Panels, Cuts, Offcuts and Unplaced sheets.
- Exported exact millimetre dimensions and coordinates, part labels/material/thickness/grain/banding, stock source IDs, cut sequence and reusable offcut measurements.
- Included overall sheet, panel, waste, kerf and cut-length statistics plus edge-banding totals.
- Added regression tests for workbook package structure, escaped text, all report sheets and empty results.
- Increased Android versionCode to 25 and versionName to 0.13.0.

# Changelog

## 0.12.2 — CutList right-to-left compact tables
- Reversed both part-entry and raw-sheet inventory tables to right-to-left column order, matching CutList Optimizer's Persian workflow.
- Right-aligned numeric input values while preserving the standard left-to-right order of digit strings and decimal values.
- Kept labels and text fields right-to-left.
- Compactly fitted stock dimensions, labels, material, thickness, quantity and grain/actions into the available phone width without horizontal scrolling.
- Reduced inventory row height, button widths and header text sizes to match the part-entry table.
- Preserved material, thickness, grain direction and active state when a completed stock row automatically creates the next blank row.
- Added regression coverage for stock-row metadata inheritance and unique row IDs.
- Increased Android versionCode to 24 and versionName to 0.12.2.
## 0.12.1 — Multi-row compact part entry
- Fixed the part-entry layout so its header, five initial rows and additional rows stack vertically instead of overlapping.
- Kept dimensions, quantity, banding, label, optional material and grain/action controls inside the available screen width.
- Set the part-entry grid direction to left-to-right and reduced row height and column spacing for two-digit values.
- Added a regression test that ensures a single-row starting table expands to five editable rows.
- Increased Android versionCode to 23 and versionName to 0.12.1.

## 0.12.0 — CutList settings parity
- Added editable top, right, bottom and left raw-sheet edge-trim margins to Settings.
- Preserved edge-trim values when changing measurement units or fraction precision; invalid or negative edge values are rejected.
- Added selectable fractional input precision from 1/2 to 1/64.
- Added regression tests for edge-trim parsing, validation, project loading and unit conversion.
- Increased Android versionCode to 22 and versionName to 0.12.0.

## 0.11.1 — Complete workshop PDF reports
- Added paginated full part lists to PDF reports; reports no longer stop after the first 30 rows.
- Added paginated details for every unplaced panel, including dimensions, material, thickness and quantity, alongside the summary count.
- Kept the report summary focused on sheet usage, waste, reusable offcuts and edge-banding totals.
- Increased Android versionCode to 21 and versionName to 0.11.1.

## 0.11.0 — Complete stock-entry and inventory optimization workflow
- Added a raw-sheet entry table with at least five editable rows and automatic row growth after a complete stock batch is entered.
- Added editable saved offcut dimensions and metadata, including material, thickness and grain direction.
- Added three selectable optimization priorities: balanced / less waste, fewer cuts, and less stock-sheet area, while maximizing placed parts first.
- Preserved exact inventory-row identity through sheet selection so only the physical stock sheets used by the cutting plan are consumed.
- Added regression tests for dynamic stock entry, saved stock metadata, priority selection and exact inventory consumption.
- Increased Android versionCode to 20 and versionName to 0.11.0.

## 0.10.9 — Simpler blue interface and material-efficient printing
- Changed the app accent from green to blue and made Options controls more compact, with smaller labels and tighter spacing.
- Simplified unit choices to Generic, millimetres and centimetres; legacy inch-based projects open in millimetres while preserving stored dimensions.
- Removed advanced optimization priority choices. The default optimizer first places as many panels as possible, then prefers fewer stock sheets, lower unusable waste and better reusable offcuts.
- Reordered results so per-sheet statistics and the cutting map appear before overall statistics.
- Added direct Android print support for the selected sheet, including panel dimensions in centimetres and the cutting sequence.
- Kept panel labels inside sheet diagrams in centimetres with at most one decimal place and no trailing .0.
- Increased Android versionCode to 19 and versionName to 0.10.9.

## 0.10.8 — Cleaner sheet dimension labels
- Sheet diagrams now preserve the selected measurement unit and show no more than one decimal place; unnecessary trailing .0 is omitted (for example, 40.0 becomes 40 and 40.2 remains 40.2).
- Kept this formatting limited to the two dimensions printed inside each panel; outer sheet dimensions and exports are unchanged.
- Increased Android versionCode to 18 and versionName to 0.10.8.

## 0.10.7 — Compact part entry and readable sheet labels
- Added inline per-row banding entry; a selected banding name is applied to all four edges, while the part-details dialog still allows individual edge choices.
- Made the parts table responsive so length, width, quantity, banding and label remain visible within the screen width, with material and grain controls sharing the remaining space.
- Left quantity cells blank by default for both parts and stock rows.
- Added keyboard Next navigation between numeric and text entry cells.
- Increased cutting-diagram dimension, label and cut-number text sizes; zoom now scales the text instead of cancelling its enlargement.
- Increased Android versionCode to 17 and versionName to 0.10.7.

## 0.10.6 — Reusable offcut quality tie-breaker
- When candidate layouts tie on unplaced panels and the selected primary objectives, prefer the plan with the largest reusable offcut; equal-area remnants are ranked by the width of their shorter side.
- Kept least-waste, fewest-cuts and smallest-stock priorities ahead of the new secondary offcut-quality comparison.
- Added tests for equal-area square versus narrow offcuts and empty reusable-offcut results.
- Increased Android versionCode to 16 and versionName to 0.10.6.

## 0.10.5 — Reasons for unplaced panels
- Added per-panel explanations for unplaced parts: disabled/empty stock, material/thickness/grain incompatibility, sheet dimensions after edge trim and kerf, single-sheet mode, or exhausted compatible stock.
- Mirrored inventory compatibility and first-sheet dimensional-fit rules in a focused diagnostic helper.
- Added regression tests for inventory filters, rotation, trim, kerf, one-sheet limits and stock exhaustion.
- Increased Android versionCode to 15 and versionName to 0.10.5.

## 0.10.4 — Cutting geometry validation
- Added runtime validation for panel and reusable-offcut bounds, overlaps, rotation dimensions and used-area accounting.
- Added cut-line axis, coordinate, bounds and sequential-number checks.
- Added a sweep-line plus compressed-Y segment-tree overlap check, avoiding quadratic pairwise comparisons.
- Added regression tests for touching boundaries, panel/offcut overlap, trim bounds, malformed cut lines and generated trimmed/untrimmed plans.
- Increased Android versionCode to 14 and versionName to 0.10.4.

## 0.10.3 — Faster inventory sheet selection
- Added a bounded-sheet option to the cutting engine while preserving the unrestricted default behavior.
- Inventory selection now evaluates only one candidate sheet per stock batch; the inventory loop continues to choose subsequent sheets from the remaining panels.
- Added regression tests for bounded-sheet quantity accounting, unrestricted multi-sheet behavior and continued inventory selection.
- Increased Android versionCode to 13 and versionName to 0.10.3.

## 0.10.2 — Lower-memory optimizer search
- Evaluated candidate layouts incrementally and retained only the current best result instead of building a list of every candidate layout.
- Expanded repeated part quantities once per source ordering and reused the immutable physical-panel list across split and placement scoring modes.
- Added regression coverage for exact per-row quantity accounting through repeated-row search.
- Increased Android versionCode to 12 and versionName to 0.10.2.

## 0.10.1 — Responsive background calculations
- Moved the inventory-driven cutting search to a background dispatcher so large calculations do not block the Android UI thread.
- Added a visible progress indicator to the Calculate action and guarded against starting duplicate calculations.
- Preserved a calculation snapshot of parts, stock and options before dispatching the background work.
- Increased Android versionCode to 11 and versionName to 0.10.1.

## 0.10.0 — Expanded guillotine placement search
- Added four free-rectangle placement scoring heuristics: short-side fit, area fit, long-side fit and bottom-left.
- The optimizer compares those scores across deterministic part orderings and allowed guillotine split directions, then selects the best result according to the configured priority.
- Added adaptive search budgets: small jobs evaluate all four placement heuristics, medium jobs evaluate three and large jobs use two to keep worst-case calculation time bounded.
- Added regression coverage for search budget boundaries, repeatability, exact quantity accounting and non-overlapping geometry.
- Increased Android versionCode to 10 and versionName to 0.10.0.

## 0.9.0 — Four-language UI and protected project transfer
- Added a centralized translation catalog and wired the whole app interface, settings and detail dialogs for Persian, English, Arabic and Turkish.
- Added correct right-to-left layout selection for Persian and Arabic, with left-to-right layout for English and Turkish.
- Added regression tests for translations, dynamic project/offcut labels and RTL layout selection.
- Added password-protected encrypted backup export/import using PBKDF2-HMAC-SHA256 and AES-256-GCM authenticated encryption.
- Added per-part 90° rotation control; enabling grain matching automatically prevents rotation for parts with a defined grain direction.
- Corrected the axis mapping when reusable offcuts return to stock inventory, preserving length/width orientation and grain semantics.
- Corrected direct optimizer priority 2 scoring to prefer smaller stock area after maximizing fit.
- Increased Android versionCode to 9 and versionName to 0.9.0.

## 0.8.0 — Safer data, advanced priorities and workshop exports
- Fixed unplaced-panel quantity reporting so repeated unfit panels are aggregated by source row without multiplying the remaining quantity.
- Added strict limits for stock dimensions, kerf, panel dimensions and total panel count before optimizer expansion.
- Added Persian and Arabic numeral parsing, Arabic decimal separators and rejection of negative dimensions.
- Hardened CSV parsing with UTF-8 BOM support and strict malformed-quote handling.
- Added a third optimizer priority: choose smaller stock sheets after maximizing the number of placed panels.
- Added an optional panel-rotation minimization preference and applied it to first-sheet placement as well as later placements.
- Added real-size SVG and DXF R12 exports with separate geometry layers for sheets, panels, offcuts, cuts and labels.
- Added persistent workshop cut completion keyed to a fingerprint of the current cutting plan.
- Made project and offcut persistence synchronous and resilient to isolated malformed local records.
- Increased Android versionCode to 8 and versionName to 0.8.0.

## 0.7.0 — Optimizer search and guided workshop mode
- Expanded deterministic guillotine search across twelve part orderings.
- Added horizontal-first and vertical-first candidate evaluation when no explicit cut direction is selected; explicit user preferences remain respected.
- Added a guided workshop mode with previous/next cut navigation, blade position and active-cut highlighting.
- Added duplicate-project support without replacing the source project.
- Exposed thickness matching in Options and added the inventory thickness column.
- Increased Android versionCode to 7 and versionName to 0.7.0.

## 0.4.0 — CutList Optimizer settings and per-part finishing
- Added settings for optimization priority (least waste / fewest cuts), cut orientation, units, dimension order, decimal precision, fractional-inch precision, minimum offcut size and identical-layout grouping.
- Added per-project settings persistence.
- Added unit-aware input and output conversions for metric, imperial and fractional inch dimensions.
- Added raw-sheet edge trim settings and cut-coordinate offsets.
- Added material and grain compatibility matching between parts and available stock.
- Added per-part labels, material, grain direction and individual edge-band selection.
- Added banding totals grouped by PVC/ABS type.
- Added regression tests for units, cut orientation, edge trim, material/grain constraints and layout grouping.

## 0.3.0 — Inventory-driven cutting and main options
- Removed separate stock dimension fields from Options; stock sizes are taken from the inventory table.
- Added saw kerf, material, panel label, single-sheet and grain options.
- Added banding direction and summary.

## 0.2.0 — Compact table entry
- Added editable table rows for parts and inventory.
- Reduced row height and table spacing to match the reference app.

## 0.1.0 — MDFCut initial Android MVP
- Added Persian offline-first Android interface and guillotine cutting engine.

## 0.5.0 — Workshop-ready exports, backup and optimizer improvements
- Added printable PDF cutting reports with sheet diagrams, cut sequences, offcut summaries and banding totals.
- Added printable part-label PDF sheets.
- Added complete JSON backup and restore for projects and reusable inventory.
- Added project rename and delete controls.
- Added saving generated reusable offcuts back into inventory with material, grain and thickness metadata.
- Improved cutting optimizer by testing multiple deterministic part orderings and comparing candidates by selected optimization priority.
- Corrected waste reporting so reusable offcuts are not counted as unrecoverable waste.
- Preserved the established length-first coordinate convention so existing projects retain their saved dimensions.
- Preserved stable part IDs across repeated placements and fixed stock selection to maximize fitted parts before tie-breaking by waste or cut count.
- Added regression tests for inventory selection, duplicate-looking part rows and reusable offcut accounting.

## 0.6.0 — Thickness-aware material inventory
- Added material, thickness and grain metadata controls for every stock inventory row, including edit controls for saved offcuts.
- Added per-part thickness to the part details editor and local project backup schema (existing projects default to 16 mm).
- Added optional part-to-stock thickness matching in the optimizer.
- Included stock and part thickness in inventory display, identical-layout grouping and printable PDF reports/labels.
- Added regression tests for matching and unavailable thickness combinations.
