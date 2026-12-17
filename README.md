# MDFCut — Android panel-saw cutting optimizer

MDFCut is an independent, offline-first Android app for planning rectangular sheet cuts on a panel saw (دورکن / پنل‌بر). The interface is Persian and right-to-left; dimensions are in millimetres.

## Current MVP — 0.3.0
- Enter parts and stock inventory directly in compact editable tables.
- Read stock dimensions and available quantity from the Inventory table; no separate stock-size fields are shown in Options.
- Configure saw kerf, material filtering, panel labels, single-sheet mode and grain direction per project.
- Configure banding for all edges, long edges or short edges and calculate required total edge-band length.
- Use available inventory sizes and quantities when calculating; optionally restrict a run to one physical sheet.
- Save projects, settings and inventory locally on the device without requiring Internet access.

## Build
Requirements: JDK 17, Android SDK 35 and Gradle 8.9.
```bash
gradle testDebugUnitTest
gradle assembleDebug
```
GitHub Actions runs Kotlin unit tests and builds a debug APK on pushes and pull requests. The APK is uploaded as the `MDFCut-debug-apk` workflow artifact.

## Important limitations
- The optimizer is a heuristic, not a guaranteed global optimum.
- Grain-direction mode currently locks 90-degree rotation for all parts in the project; per-part grain rules are a future refinement.
- Material consideration currently matches the selected project material to inventory material; mixed-material parts within one project are not yet supported.
- Banding currently calculates total edge-band length using the selected global edge pattern; individual edge selection per part is planned.
- The cut sequence is theoretical and is not a certified machine program. Validate every layout with the panel-saw operator and actual machine before production use.
