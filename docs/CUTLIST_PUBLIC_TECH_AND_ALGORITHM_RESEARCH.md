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

## Public technical disclosures and terms boundary

Google Play identifies the developer and product, but does not disclose the programming language, framework or implementation algorithm used by the native Android application. The website's published Terms of Service grant only a limited viewing license and expressly prohibit attempting to decompile or reverse engineer software contained on the site. This project therefore does not inspect source bundles, protected services, source maps, credentials, hidden endpoints or server-side calculation code.

Any technical comparison beyond ordinary documented product use should use only methods expressly permitted by the publisher or require written permission for deeper testing. The public developer contact listed by Google Play is support@cutlistoptimizer.com.

## Observable optimizer behavior and settings

The public settings surface includes:
- Optimization priority: least wasted area
- Cut orientation: optimal or a preferred direction
- Minimum trim dimension
- Edge trim
- Stack identical layouts for display (the public UI text says this changes presentation, not calculation)

The public product listing describes material, edge-banding and grain-direction support. The normal UI exposes a Calculate action and a results/diagram view. This supports a black-box comparison of input/output behavior, but does not identify the underlying search method as a specific named algorithm.

## Black-box benchmark status

- An earlier ordinary UI exercise displayed a panel quantity of 1,000,000 in the Panels count, but did not produce a verified cutting result.
- No reference cut layout, sheet count or waste percentage for that million-panel input has been established.
- Further automated inspection of the site's implementation was stopped after reviewing the published Terms of Service.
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
