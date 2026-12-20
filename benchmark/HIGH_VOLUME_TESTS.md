# High-volume optimizer verification

Run the normal Android verification workflow on this branch. It executes Kotlin unit tests, builds the debug APK, and runs Android UI tests on an emulator.

The high-volume regression suite distinguishes two workloads:

- A single source row representing 1,000,000 physical panels with a one-sheet limit. This verifies that the app accepts the requested input count, places the panels that fit on the selected stock sheet, reports the exact remaining quantity, and completes without expanding the entire quantity into multiple copies before the search.
- A multi-sheet inventory batch with more than 5,000 requested panels. This verifies batch-level optimization and exact source-stock identity accounting.

An additional full-layout test creates one million placements and 999,999 cut steps on a synthetic 100,000 × 100,000 mm stock sheet, with a 90-second regression bound. It validates the linear-memory high-volume geometry path. The algorithm compares both cut axes and up to eight deterministic orderings for jobs up to 100,000 panels; it deliberately uses four orderings above that size to bound work. These tests do not mean that one million candidate layouts were exhaustively searched, nor do synthetic-stock results establish production accuracy on typical MDF sheet sizes. The high-volume shelf strategy is heuristic; its results must be benchmarked against the public CutList Optimizer workflow on matching dimensions, kerf, trim, rotation and stock constraints.
