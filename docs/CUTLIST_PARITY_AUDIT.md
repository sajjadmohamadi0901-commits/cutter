# MDFCut 0.14.4 — CutList Optimizer comparison and verification map

This is a feature-by-feature audit of the observable CutList Optimizer workflow and MDFCut's corresponding implementation. It is not a claim that the two applications share the same source code or proprietary optimization algorithm.

## Workflow comparison

| Area | Reference workflow observed | MDFCut implementation / verification |
|---|---|---|
| Panel entry | Length, width and quantity grid | Editable parts table; MainActivitySmokeTest checks editable-row growth and empty optional cells |
| Stock entry | Stock-sheet dimensions and quantity grid | Inventory batches with metadata and physical stock IDs; MainActivitySmokeTest and inventory tests |
| Cutting options | Kerf, single-sheet mode, labels, materials, edge banding and grain direction | Matching options plus rotation, fit-all-parts priority, units, four-side sheet trim, offcut threshold and grouping |
| Diagram | Colour-filled rectangles, panel dimensions, overall sheet dimensions, offcuts and cut-order display | SheetPreview, geometry validation, panel/edge-band orientation and offcut annotations |
| Diagram interaction | Pan/zoom lock, reset, zoom, text size, palette, dimensions, cut sequence and rotation | Same control family; 0.14.4 aligns toolbar order and fixes text-size scaling across diagram labels |
| Reports | Sheet/result presentation and save/print actions | PDF, Excel workbook, SVG, DXF, direct print, part labels and reusable-offcut inventory |
| Voice entry | Not part of the basic grid workflow | Persian transcript-to-rows input with review-before-insert; parser tests cover numerals, spoken numbers, decimals and multiple rows |

## Automated regression coverage

- CuttingEngineTest.benchmarkOneHundredUniquePanelsFromSharedCutListCsv uses the same 100-unique-panel CSV fixture as the comparison benchmark, checks that every input is accounted for, verifies no panels remain unplaced within the ten-sheet stock allowance, and validates the resulting geometry.
- oneThousandFractionalCentimetrePanelsCompleteWithoutDroppingPieces stress-tests 1,000 decimal-centimetre panels and enforces a 30-second upper bound in the test environment.
- fiveHundredRandomLayoutsRemainValid checks 500 deterministic randomized layouts for complete quantity accounting and valid non-overlapping geometry.
- CuttingGeometryValidator tests cover panel/offcut overlap, trimmed boundaries, cut axes and numbering.
- SheetPreviewRenderingTest covers visible sheet details and toolbar actions; the 0.14.4 addition checks that pressing A+ changes the rendered drawing pixels, not merely the toolbar.
- SpokenPartInputParserTest covers numeric Persian input, Persian words, Persian and Arabic digits, decimal dimensions, compound numbers, quantity, ×, by, multiple rows and invalid quantities.

## Important differences

- MDFCut is an independent offline optimizer. Its deterministic placement search uses multiple orderings, scoring strategies and guillotine split directions. It is not the proprietary CutList Optimizer engine, so identical sheet count, cut sequence or offcut geometry is not guaranteed for every input.
- Cloud account/synchronization features and any remote calculation option are intentionally not included in the offline MDFCut workflow.
- Speech parser tests validate recognized text transcripts. They do not prove microphone recognition quality across every handset, Android speech service, accent or noisy workshop environment; that requires device-level listening tests.

## Release gate

The 0.14.4 build is considered ready for user testing only after GitHub Actions reports Kotlin unit tests, Android emulator UI tests and the debug APK build as successful. A CI pass does not replace a physical-device microphone test or verification against the actual panel saw.
