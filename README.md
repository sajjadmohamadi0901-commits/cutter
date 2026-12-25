# MDFCut — Android panel-saw cutting optimizer

MDFCut is an independent, offline-first Android application for rectangular sheet cutting on a panel saw (دورکن / پنل‌بر). The interface supports Persian, English, Arabic and Turkish; dimensions are stored internally in millimetres.

## Current version — 2.05

### Part and stock tables
- Enter parts and available stock directly in compact editable tables.
- Keep the parts-table column separators and grain/actions heading aligned with the editable row grid.
- The raw-sheet entry grid starts with two blank rows, automatically adds a blank row when the last stock batch is completed, and uses compact right-to-left columns that fit the phone width without horizontal scrolling.
- Available stock dimensions and quantity are read from the Inventory table.
- Each stock row stores its own material, thickness and grain direction; saved inventory metadata and offcut dimensions can be edited later. Equivalent saved sheets are grouped with an editable quantity; changing the quantity creates or removes individual physical stock records.
- Exact stock-batch identity is retained during optimization so only the physical sheets actually selected are consumed.
- Part details can store an individual panel thickness; optional thickness matching prevents a part from being assigned to an incompatible stock sheet.
- Create, switch, duplicate, rename and delete locally saved projects.
- Export and restore a complete offline JSON backup, including projects and reusable offcuts.
- Create and restore password-protected encrypted backups using PBKDF2-HMAC-SHA256 and AES-256-GCM authentication; the password is never stored in the backup.

### Options and settings
- Choose one of four optimization priorities: least wasted area, fewer cuts, smaller stock sheets first, or MDFCut's fit-all-parts mode (maximize placed quantity, then distinct part rows and placed panel area). These map to the public CutList priority concepts; reusable-offcut quality is a later tie-breaker.
- Optional rotation minimization retains the original panel orientation whenever it still fits.
- The optimizer evaluates 272 deterministic candidates for jobs up to 500 physical panels in two stages: the first 224 compare the established part orderings across every enabled guillotine split strategy; the final 48 refinement scores then refine the best split found in that baseline round across all three supplemental orderings, balancing saw-path-first/remnant-second and remnant-first/saw-path-second feature pairs. Jobs above 500 panels retain a strict 100-candidate budget: 60 legacy score pairs, 20 saw-path-aware pairs and 20 remnant-aware pairs. Fourteen established ordering families include area/side/shape, stock-fit slack and stock aspect-ratio strategies; up to three supplemental orderings prioritize constrained orientations and repeated-row quantities. The canonical source order and generated candidate set remain independent of input row order. Every candidate uses the same kerf, rotation, grain, edge-trim and minimum-trim rules; the best candidate is selected using the active priority. The remnant features are local heuristics, not a proof of global optimality.
- Inventory stock dimensions are converted from the visible Width × Length columns to the cutting engine's Length × Width axes at one shared boundary. This keeps stock selection, placement and unplaced-part diagnostics consistent for rectangular sheets, including long narrow panels.
- Repeatable 100-panel inventory benchmarks cover both exactly three and exactly ten 2800 × 2100 mm sheets (280 × 210 cm), each with a 3 mm kerf. The 10-sheet benchmark uses the exact same CSV, stock dimensions, stock count and kerf as the five-run public CutList Optimizer browser probe; it records placed/unplaced pieces, sheets, cuts, saw travel, waste, reusable offcuts and row-order-invariant layout signatures. The public probe reports visible layout snapshots separately from full optimization-completion messages. The smaller black-box reference probe suite contains eight controlled CSV cutlists. Automated tests log the physical layout signature, sheets, placed/unplaced pieces, cuts, total saw travel, waste and reusable offcuts, and verify row-order and grouped-quantity equivalence. The same CSVs can be loaded into CutList Optimizer under identical stock and cutting settings to compare behavior without guessing the hidden implementation.
- When layouts otherwise tie, the optimizer prefers larger, squarer reusable offcuts, making future stock reuse easier.
- Candidate layouts are evaluated incrementally: only the current best layout is retained, and physical panel quantities are expanded once per part ordering and reused across its search modes to reduce allocation and peak memory.
- The calculation control reports monotonic live progress while each candidate ordering and physical panel is evaluated; inventory-search progress reaches 100% when the search finishes.
- Inventory sheet selection uses bounded multi-sheet lookahead: three sheets for up to three distinct stock types and two sheets for larger inventories; single-sheet analysis remains one-sheet-only. The planner evaluates compatible physical stock batches, uses optimistic feasibility bounds to preserve stock needed by constrained panels, and falls back to the best valid partial plan when inventory is insufficient. It keeps exact stock IDs, sorts equivalent batches deterministically, fills earlier sheets first when plan quality ties, and prefers a large reusable remnant on the final selected sheet.
- Every selected cutting plan is checked for panel/offcut overlap, trim-boundary violations, panel-rotation consistency, used-area consistency, trim-area consistency and cut-line geometry. Rectangle overlap checks use a sweep line with compressed Y intervals.
- Unplaced panels show a reason: stock compatibility mismatch, size/trim/kerf restriction, single-sheet mode or insufficient compatible inventory.
- The part-entry grid displays at least five vertically stacked editable rows, automatically adds a blank row when the last row is completed, and keeps dimensions, quantity, banding, label, optional material and grain controls inside the screen width in right-to-left column order, matching CutList Optimizer; empty input cells show no leftover placeholder words; numeric values are right-aligned while digit strings retain normal numeric order; quantity starts blank and keyboard Next moves between input fields.
- Banding can be typed directly in a row and is assigned to all four edges; the part-details dialog retains independent per-edge banding control.
- Cutting-diagram labels remain readable when zooming because text size scales with the view. The A+/A− controls also scale panel dimensions, part names, offcut labels, cut-order numbers and outer sheet dimensions independently of zoom.
- The interface uses a blue accent and compact option controls; measurement choices are limited to Generic, millimetres and centimetres.
- The default least-waste search accounts for every panel first, then minimizes total unused stock area and total saw-path length before using cut count as a tie-breaker; MDFCut's internal kerf/scrap classification and reusable-offcut shape are later tie-breakers. The dedicated fewest-cuts priority remains count-first. The engine returns one best plan containing all required sheet layouts, not a list of intermediate candidates.
- After calculation, a dedicated results workspace replaces the input form. Sheet navigation stays at the top while the large cutting map fills the available area; statistics, cut sequence, unplaced panels, image, print, SVG, DXF, Excel and offcut actions remain available from a compact bottom strip.
- Panel dimensions printed inside sheet diagrams always use centimetres with at most one decimal place; unnecessary trailing zeroes are omitted from displayed measurements (for example, 279.00 becomes 279 and 40.20 becomes 40.2). Dimensions for each panel are shown together on one line (for example, 40×20). Outer sheet dimensions and exported reports retain their existing formatting.
- Cutting calculations run on a background dispatcher, keeping the interface responsive during longer searches and showing an in-progress indicator.
- Each part can independently allow or forbid 90° rotation; when grain matching is enabled, defined grain direction automatically locks 90° rotation to protect the grain.
- Cut orientation preference: none, horizontal/width, or vertical/length.
- Units in the interface: generic, mm and cm. Legacy inch-formatted projects open in millimetres; stored dimensions remain in millimetres.
- Dimension order: length × width or width × length.
- Decimal precision for input and displayed measurements.
- Minimum trim dimension is applied during placement: candidate layouts that would create strips narrower than the selected threshold are rejected (unless the panel exactly fills that side).
- Group identical sheet layouts: Auto, Always or Never.
- Four-side raw-sheet edge trim is editable independently for top, right, bottom and left in Settings; values are preserved when measurement units change.
- Fraction precision can be selected from 1/2 through 1/64 for fractional dimension entry.
- Saw kerf, panel labels, one-sheet-only mode, material consideration, grain direction and edge banding.

### Part details
- Per-part label/code.
- Per-part material, thickness and grain direction.
- Individual banding selection for top, left, bottom and right edges.
- PVC / ABS banding totals by band type.
- A guided workshop mode steps through each cut, shows blade position and highlights the active cut on the sheet diagram.
- Completed workshop cuts are saved per project and cutting-plan fingerprint; a changed layout does not inherit old progress.
- Per-part rotation is configurable in Part Details; active grain constraints take precedence and prevent 90° rotation.
- Export a printable PDF cutting report with sheet diagrams, cut sequences, reusable offcuts and banding totals; the report includes every part row and a separate paginated list of all unplaced panels.
- Export the complete cutting result as an Excel workbook with Summary, Panels, Cuts, Offcuts and Unplaced sheets, including material, thickness, grain, banding, stock source IDs and exact millimetre coordinates.\n- Export each sheet as real-size SVG or DXF (R12) with separate layers for panels, offcuts, cut lines and labels.
- Generate printable part-label sheets with part code, dimensions, material, thickness, grain and edge-banding details.
- Save usable offcuts from a cutting result back into stock inventory.

### Offline behavior
- Projects and settings are stored on the device.
- No network permission is needed for the cutting calculation.
- Complete JSON backup/restore supports manual transfer between devices.
- Cloud synchronization across devices is not implemented yet; it requires a configured backend and account/authentication flow.
- Local project and offcut writes are committed before the app reports success; a malformed individual stored row no longer hides all other valid projects or remnants.
- Server-side calculation is intentionally not provided in this offline edition.

### 10-metre cabinetry comparison benchmark
- Three separate 18 mm MDF cabinet jobs model 10 m of base cabinets (720 × 560 mm carcass), 10 m of upper cabinets (1100 × 330 mm carcass), and 10 m of wardrobe units (2400 × 580 mm carcass). The base/upper projects each contain 14 modules (600/700/800 mm widths) and 70 panels; the wardrobe project contains ten 1000 mm modules and 90 panels.
- Each comparison uses 20 stock sheets of 2800 × 2100 mm and a 3 mm kerf. The same CSV datasets are run through MDFCut and, where the public web UI is reachable, the visible CutList Optimizer interface. Original and reversed row order are tested separately.
- Results log placed/unplaced parts, sheet count, cut count, total saw travel, used/waste/offcut area, layout signature and elapsed time; geometry checks reject overlaps or out-of-bounds placements.
- These are reproducible carcass-only benchmark assumptions, not final shop drawings. Door fronts, backs, drawers, plinths, legs, countertops and hardware are excluded pending a dimensioned manufacturing plan. See [the Persian benchmark assumptions](docs/CABINET_10M_BENCHMARK_FA.md).

## Build and tests
Requirements: JDK 17, Android SDK 35 and Gradle 8.9.
```bash
gradle testDebugUnitTest
gradle assembleDebug
```
GitHub Actions runs unit tests and builds a debug APK on pushes and pull requests.

## Signed release APK
The Release variant is signed with a persistent Android upload key. The private PKCS#12 keystore is deliberately not stored in this repository. Configure the two repository Actions secrets described in [docs/RELEASE_SIGNING.md](docs/RELEASE_SIGNING.md), then run the Android workflow manually or push a version tag such as `v0.11.0`. The workflow verifies the APK signature and publishes the signed APK as a 90-day Actions artifact.

For local signed builds, set `ANDROID_KEYSTORE_FILE` to the `.p12` file path, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` ( `mdfcut-release` ) and `ANDROID_KEY_PASSWORD` in the environment before running `gradle assembleRelease`.

## Known differences and limits
- The original CutList Optimizer APK 1.123 lists 17 UI languages. MDFCut currently provides Persian, English, Arabic and Turkish; the remaining language translations are not yet complete.
- The original APK's Optimization Level control was inside a commented TODO block and was not active. MDFCut does not present it as an original active setting.
- Cloud project synchronization is not implemented yet; existing local projects remain usable and can be transferred through the JSON backup/restore workflow.
- The original app's server-side calculation option is intentionally omitted because MDFCut is designed to run offline.
- Optimization evaluates multiple deterministic part-ordering and split-direction strategies, with optional rotation minimization and three stock-selection objectives; it remains a heuristic, not a globally optimal search.
- The stock selector first maximizes the number of parts placed on a sheet, then applies the selected waste, cut-count or smaller-stock priority.
- Input validation limits a calculation to 5,000 physical panels and rejects unsafe dimension, kerf and quantity values before the optimizer expands parts.
- Panel-saw cut sequence is theoretical; fences, clamps, support rules and machine-specific safety constraints are not fully modelled. Verify plans with the actual operator and machine before production.
- The default edge-band preset applies a common band type when no per-edge choice is defined; per-edge overrides are supported.
- Stock material, thickness and grain metadata are assigned per inventory row; thickness filtering is optional and must be enabled in Options.
