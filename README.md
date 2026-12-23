# MDFCut — Android panel-saw cutting optimizer

MDFCut is an independent, offline-first Android application for rectangular sheet cutting on a panel saw (دورکن / پنل‌بر). The interface supports Persian, English, Arabic and Turkish; dimensions are stored internally in millimetres.

## Current version — 0.16.4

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
- The optimizer evaluates 188 deterministic placement-score candidates for jobs up to 500 panels and 100 candidates for larger jobs. The first 144 candidates preserve the previously verified search exactly: 12 canonical part orderings × four split strategies × three candidate passes. Forty-four additional candidates score the exact local saw-pass count and the local saw-path length for the split direction being tested, using both as primary and secondary placement objectives. The canonical source order is based on stable label/name fields and cutting metadata, and the final reverse-order candidate is derived from that canonical sequence; permuting the same input rows therefore does not change the search candidate set or final plan. For automatic cut orientation it compares balanced, horizontal-first, vertical-first and a split that directly minimizes the two local saw-travel lengths. A coprime-stride schedule continues to spread the candidate groups across every ordering/split pair. Every candidate uses the same kerf, rotation, grain, edge-trim and minimum-trim rules; the best candidate is selected using the active priority. Search remains heuristic, not a proof of global optimality.
- When layouts otherwise tie, the optimizer prefers larger, squarer reusable offcuts, making future stock reuse easier.
- Candidate layouts are evaluated incrementally: only the current best layout is retained, and physical panel quantities are expanded once per part ordering and reused across its search modes to reduce allocation and peak memory.
- The calculation control reports monotonic live progress while each candidate ordering and physical panel is evaluated; inventory-search progress reaches 100% when the search finishes.
- Inventory sheet selection uses a bounded three-sheet beam search over the next stock choices. It simulates alternative sheet sequences, preserves larger stock for panels that need it, and selects the first sheet from the best complete or best partial plan. The optimistic capacity check prunes impossible routes but falls back to the best partial plan when the inventory cannot fit the entire order.
- The cutting map always displays vertical and horizontal saw paths in separate colours; the cut-order control independently shows or hides their sequence numbers. The shared PNG output follows the CutList-style layout with the sheet diagram, outside dimensions, stock-use statistics and a compact cut-operation table.
- Every selected cutting plan is checked for panel/offcut overlap, trim-boundary violations, panel-rotation consistency, used-area consistency, trim-area consistency and cut-line geometry. Rectangle overlap checks use a sweep line with compressed Y intervals.
- Unplaced panels show a reason: stock compatibility mismatch, size/trim/kerf restriction, single-sheet mode or insufficient compatible inventory.
- The part-entry grid displays at least five vertically stacked editable rows, automatically adds a blank row when the last row is completed, and keeps dimensions, quantity, banding, label, optional material and grain controls inside the screen width in right-to-left column order, matching CutList Optimizer; empty input cells show no leftover placeholder words; numeric values are right-aligned while digit strings retain normal numeric order; quantity starts blank and keyboard Next moves between input fields.
- Banding can be typed directly in a row and is assigned to all four edges; the part-details dialog retains independent per-edge banding control.
- Cutting-diagram labels remain readable when zooming because text size scales with the view. The A+/A− controls also scale panel dimensions, part names, offcut labels, cut-order numbers and outer sheet dimensions independently of zoom.
- The interface uses a blue accent and compact option controls; measurement choices are limited to Generic, millimetres and centimetres.
- The default least-waste search accounts for every panel first, then minimizes total unused stock area and total saw-path length, followed by cut count; MDFCut's internal kerf/scrap classification and reusable-offcut shape are later tie-breakers. The separate fewer-cuts priority continues to minimize cut count directly. The engine returns one best plan containing all required sheet layouts, not a list of intermediate candidates.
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
