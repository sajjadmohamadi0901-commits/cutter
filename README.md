# MDFCut — Android panel-saw cutting optimizer

MDFCut is an independent, offline-first Android app for planning rectangular sheet cuts on a panel saw (دورکن / پنل‌بر). The interface is Persian and right-to-left; all dimensions and coordinates are in millimetres.

## Current MVP — 0.2.0
- Create and switch between multiple named cutting projects.
- Save each project's sheet dimensions, saw kerf and parts independently.
- Add rectangular parts with names, quantities and optional 90° rotation.
- Calculate a guillotine layout and display part labels, theoretical cut paths and coordinates.
- Report placed/unplaced parts, reusable offcuts and area statistics.
- Maintain an on-device offcut inventory with size, material and thickness; add and remove remnants manually.
- Store project and inventory data locally on the phone. The app does not request Internet permission.

## Build
Requirements: JDK 17, Android SDK 35 and Gradle 8.9.
```bash
gradle testDebugUnitTest
gradle assembleDebug
```
GitHub Actions runs Kotlin unit tests and builds a debug APK on pushes and pull requests. The APK is uploaded as the `MDFCut-debug-apk` workflow artifact.

## Current limitations
- The optimizer is a deterministic heuristic, not a guaranteed global optimum.
- The cut sequence is a theoretical guillotine plan, not a certified machine program. Fence movement, clamps, trim cuts, panel support, squaring and machine-specific constraints are not fully modelled.
- Offcuts can be recorded and managed, but are not yet automatically selected and consumed by the optimizer.
- Inventory matching by material, thickness and grain, PDF/CSV reports, edge banding, pricing and labels are planned.
- Validate every layout with the actual panel-saw operator and machine before production use; the drawing does not replace machine safety procedures.

## Roadmap
1. Automatic offcut selection and reuse during optimization.
2. Inventory matching by material, colour, thickness and grain direction.
3. PDF/CSV reports, edge-band calculation and part labels.
4. Better panel-saw-specific sequencing and optimization.
5. Validation with real MDF cutting orders.
