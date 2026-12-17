# Changelog

## 0.3.0 — CutList-style settings and inventory-aware cutting
- Removed raw sheet dimensions from the Options section; stock dimensions are sourced from the Inventory table.
- Added persistent per-project cut thickness, material filter, panel labels, one-sheet-only and grain-direction settings.
- Added banding enable/disable and four-edge, long-edge or short-edge banding length calculation.
- Added inventory-aware planning with available sheet quantities and optional single-sheet limit.
- Added regression tests for inventory limits and banding length.

## 0.2.0 — Compact table entry
- Added editable table rows for parts and inventory.
- Reduced row height and table spacing to match the reference app.

## 0.1.0 — MDFCut initial Android MVP
- Added Persian offline-first Android interface.
- Added part entry, guillotine layout and cut-plan preview.
- Added local project storage and automated build workflow.
