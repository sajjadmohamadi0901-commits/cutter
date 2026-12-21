# MDFCut reference-probe baseline — 0.16.3

These measurements were captured from the successful GitHub Actions run for the 0.16.3 reference-probe branch. Stock: 1000×800 mm, kerf: 3 mm, least-wasted-area priority, automatic orientation, no edge trim, no minimum trim, rotation allowed, max 5 sheets.

| Dataset | Panels | Sheets | Cuts | Total cut length (mm) | Non-reusable waste (mm²) | Reusable offcut area (mm²) |
|---|---:|---:|---:|---:|---:|---:|
| 01 — original row order | 7 | 1 | 7 | 3,927 | 11,781 | 54,000 |
| 02 — reversed row order | 7 | 1 | 7 | 3,927 | 11,781 | 54,000 |
| 03 — kerf boundary | 4 | 1 | 3 | 1,797 | 5,391 | 0 |
| 04 — rotation choices | 5 | 1 | 9 | 4,041 | 12,123 | 96,477 |
| 05 — offcut shapes | 4 | 1 | 3 | 1,797 | 5,391 | 0 |
| 06 — grouped quantities | 8 | 2 | 7 | 4,094 | 12,282 | 497,000 |
| 07 — expanded quantities | 8 | 2 | 7 | 4,094 | 12,282 | 497,000 |
| 08 — mixed aspect ratios | 10 | 2 | 19 | 7,560 | 22,680 | 798,220 |

## Observations from MDFCut's baseline

- Datasets 01 and 02 produce the same physical layout after reversing input rows.
- Datasets 06 and 07 produce the same physical layout, cut count and saw travel when the same physical panels are represented as grouped quantities or separate rows.
- Dataset 03 exactly fills the 1000×800 mm sheet when kerf is included: panel area 794,609 mm² plus 5,391 mm² of kerf/scrap; no reusable offcut remains.
- All 8 probe datasets placed every requested physical panel, and the geometry checks passed.

## Interpretation limit

This is MDFCut's baseline only. It does not identify the reference app's algorithm. The next step is to run the identical CSV files in the official CutList Optimizer with the same stock and settings, then compare normalized placement coordinates, orientation, cut order, cut length and offcut geometry. Multiple algorithms can produce the same layout for a simple dataset, so one matching case is not enough to identify an implementation.
