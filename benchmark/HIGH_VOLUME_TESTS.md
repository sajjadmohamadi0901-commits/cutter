# High-volume optimizer verification

Run the normal Android verification workflow on this branch. It executes Kotlin unit tests, builds the debug APK, and runs Android UI tests on an emulator.

The high-volume regression suite distinguishes two workloads:

- A single source row representing 1,000,000 physical panels with a one-sheet limit. This verifies that the app accepts the requested input count, places the panels that fit on the selected stock sheet, reports the exact remaining quantity, and completes without expanding the entire quantity into multiple copies before the search.
- A multi-sheet inventory batch with more than 5,000 requested panels. This verifies batch-level optimization and exact source-stock identity accounting.

These are input-scale and accounting tests, not evidence that a complete one-million-placement diagram has been rendered or that one million candidate layouts were exhaustively searched. The high-volume shelf strategy is heuristic; its results must be benchmarked against the public CutList Optimizer workflow on matching dimensions, kerf, trim, rotation and stock constraints.
