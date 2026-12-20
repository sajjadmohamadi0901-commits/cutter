# MDFCut 0.14.7 — CutList Optimizer comparison and verification map

This is a feature-by-feature audit of the observable CutList Optimizer workflow and MDFCut's corresponding implementation. It does not claim to reproduce proprietary source code or undisclosed algorithms.

## Public CutList behavior used as the comparison baseline

The official Android listing describes panel-cut optimization from available stock sheets, nesting parts, material types, edge banding, grain direction, PDF/image export and CSV import/export. The official web app exposes optimization priorities of least wasted area, fewer cuts and smaller stock sheets first; cut orientation can be automatic or fixed along a chosen sheet direction; minimum trim dimension avoids cuts leaving strips below a threshold; identical layouts can be grouped for display without changing the calculation.

## Workflow comparison

| Area | Public reference behavior | MDFCut 0.14.7 |
|---|---|---|
| Part entry | Length, width, quantity | Editable RTL parts grid, voice transcript parsing, per-part labels, rotation, material, thickness, grain and banding |
| Stock entry | Stock dimensions and quantities | Editable input rows plus saved offcuts; equivalent stock records group into a row with a tappable quantity editor |
| Optimization priority | Least wasted area, fewer cuts, smaller stock first | Same three priorities plus a fit-all-parts mode |
| Placement search | Internal implementation is proprietary | Deterministic multi-start search across part orderings, 3 guillotine split directions and up to 6 placement scores; best candidate retained |
| Cut orientation | Optimal or fixed direction | Automatic, horizontal or vertical; automatic compares all split directions |
| Minimum trim | Avoids cuts that leave narrow strips | Enforced during fit validation, including kerf deduction |
| Materials / thickness / grain | Material types, edge banding and grain direction | Per-row matching for material, thickness and grain; fixed-grain panels cannot rotate when grain matching is enabled |
| Diagrams | Panel labels and dimensions, sheet layouts and offcuts | Large dedicated results workspace; pan/zoom, text scale, color, dimensions, cut order, banding markers and sheet navigation |
| Repeated layouts | Group repeated identical layouts for display | Auto / Always / Never display grouping, without changing physical sheet count |
| Outputs | PDF/image, CSV | Image, print, PDF report, SVG, DXF, Excel, inventory CSV and JSON backup |

## MDFCut 0.15.0 experimental 100-strategy packing search

- Evaluates 100 distinct placement score combinations per optimization: 10 primary fit objectives crossed with 10 secondary tie-breakers.
- Each candidate also rotates through the existing part orderings and allowed guillotine split directions; the total search is capped at 100 full candidate layouts rather than multiplying 100 by every ordering and split.
- The comparator first minimizes the number of unplaced physical panels. Once all feasible panels are placed, it minimizes consumed sheet count, then prefers the largest reusable offcut and a squarer short-side dimension, followed by lower scrap and fewer cuts.
- All 100 candidates use the same kerf, rotation, grain, edge-trim, minimum-trim and geometry constraints.
- This remains an independent deterministic heuristic search, not a proof of global optimality and not a reproduction of proprietary CutList Optimizer internals.

## Automated regression coverage

- The shared 100-panel benchmark fixture checks every input quantity is accounted for and validates generated geometry.
- The 1,000-panel fractional-centimetre stress test checks every piece is accounted for and enforces a bounded execution time.
- The 500 deterministic randomized-layout test validates quantity accounting and non-overlapping geometry.
- Priority comparator tests verify least unused area, fewer cuts, smaller-stock selection and fit-all-parts tie-breaks.
- Minimum-trim tests verify candidate placements that leave strips below the threshold are rejected.
- StockInventoryBatchTest verifies grouping, increasing/decreasing quantities, record identity and quantity validation.
- Android UI tests verify the inventory quantity control is tappable, A+ changes actual diagram rendering and the dedicated results workspace occupies nearly the full available device viewport.

## Important limits

- MDFCut uses an independent guillotine optimizer. It is not the proprietary CutList Optimizer engine; exact placement order, sheet count and cut coordinates can differ for some inputs.
- A result is one selected best plan containing all sheet layouts, not an alternative-plan gallery. The search compares many internal candidates and exposes every resulting sheet for navigation.
- No rectangular panel optimizer can guarantee a physically possible 100% fill for every arbitrary set of dimensions, kerf, grain, trim and guillotine constraints. The useful target is the best feasible layout under the chosen constraints.
- Voice tests cover recognized speech transcripts and parser behavior. Real microphone recognition still depends on Android speech services, device hardware, accent and workshop noise; it requires physical-device verification.

## Release gate

Version 0.14.7 is ready for user testing after CI passes Kotlin unit tests, Android emulator UI tests and the debug APK build. A CI pass does not replace physical-device microphone checks or verification against the actual panel saw.