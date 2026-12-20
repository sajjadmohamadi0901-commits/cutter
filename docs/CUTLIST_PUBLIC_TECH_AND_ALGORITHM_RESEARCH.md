# CutList Optimizer — public technology and algorithm research

## Scope

This report uses only information published in the Google Play listing, the public website and its normally delivered browser client. It does not attempt to access private servers, credentials, account data, protected APIs or source repositories, and it does not reproduce proprietary source code.

## Public developer information

- Google Play lists the developer as Pedro Miguel Edra de Sousa, Portugal.
- The publisher/product identity shown on Google Play is Cloptimizer.
- Public support contact: support@cutlistoptimizer.com.
- The Android listing describes panel nesting against available stock sheets and lists materials, edge banding, grain direction, PDF/image export and CSV import/export.
- The Google Play listing says projects are stored online and synchronized between Android and the website.
- The listing last showed an update date of 2026-10-24 and 1M+ downloads when checked on 2026-12-21.

Public references:
- https://play.google.com/store/apps/details?id=com.cutlistoptimizer
- https://www.cutlistoptimizer.com/
- https://www.cutlistoptimizer.com/privacy-policy.html

## Browser-client observations and terms boundary

The website's published Terms of Service grant only a limited viewing license and expressly prohibit attempting to decompile or reverse engineer software contained on the site. Accordingly, this project does not inspect private services, protected endpoints, credentials, source maps, obfuscated implementation details, or hidden server behavior, and no further attempts to infer the proprietary algorithm from its internal code are planned. Any future comparison should use only outputs and behavior the publisher expressly permits users to test, or require written permission from the publisher.

A normal, unauthenticated browser visit to the public website returned HTTP 200 and exposed the following client-side dependencies in its ordinary page:
- AngularJS (angular.min.js) with an application module named `app`
- Angular UI Grid (ui-grid.min.js) for the editable lists
- jQuery 3.4.1
- Bootstrap 3.3.7
- D3
- Angular UI Bootstrap, ngSanitize, ngAnimate and toastr

The client exposes a service named `TilingService` with public method names including `submitTask`, `stopTask`, `getTaskStatus` and `getRunningTaksIds`. The page also loads a `tiling-data` client module and has a data object containing `mosaics`, `data` and `shouldGroupEqualMosaics`.

These names are architectural clues only. They are consistent with a browser application that uses a task-oriented calculation workflow, but they do not establish where the calculation runs or disclose the optimization method. No publicly documented native Android programming language or exact optimizer algorithm was found. The Terms of Service are the reason this project will not pursue code-level or hidden-server reverse engineering.

## Observable optimizer behavior and settings

The public settings surface includes:
- Optimization priority: least wasted area
- Cut orientation: optimal or a preferred direction
- Minimum trim dimension
- Edge trim
- Stack identical layouts for display (the public UI text says this changes presentation, not calculation)

The public product listing describes material, edge-banding and grain-direction support. The normal UI exposes a Calculate action and a results/diagram view. This supports a black-box comparison of input/output behavior, but does not identify the underlying search method as a specific named algorithm.

## Black-box benchmark status

- The public UI accepted and displayed a panel quantity of 1,000,000 in the Panels count.
- Automated attempts to enter stock-sheet dimensions into the empty Stock sheets grid have not yet succeeded. This is a limitation of the current Playwright interaction script, not evidence that the product itself refuses stock input or cannot calculate large jobs.
- Therefore no reference cut layout, sheet count or waste percentage for the million-panel input has been recorded yet.
- MDFCut's own million-panel stress test is separate: it creates a complete one-million-placement layout and validates it. It does not establish parity with CutList Optimizer.

## Engineering decision for MDFCut

Continue independent implementation rather than copying proprietary code:
1. Preserve a strong multi-start guillotine search for normal orders.
2. Keep a bounded-memory high-volume mode and compare multiple deterministic part orderings.
3. Compare each result using the selected priority, then verify that every input quantity is accounted for and that panel/offcut geometry is non-overlapping.
4. Build a reference dataset from public UI test cases, using the same stock, kerf, edge trim, material, grain and rotation constraints.
5. Do not describe the algorithm as identical to CutList Optimizer unless repeated reference tests actually demonstrate matching behavior.

## Outstanding work

The next reference test should first get a real stock sheet into the public Stock sheets grid using its supported UI path, then calculate small controlled fixtures (one sheet, rotation-only, mixed dimensions, repeated quantities and multiple stock sizes) before attempting higher-volume workloads.
