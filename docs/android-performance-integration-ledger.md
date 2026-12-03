# Android performance integration ledger

Status is source-audited unless a row explicitly says CI or device-tested. This
ledger tracks selected Android-safe work against upstream VERA20K and B77
diagnostics; it is not a claim that Android performance has improved.

## Baseline and upstream comparison

- Iron Harbor baseline: `android-new` B76, `5ed51660eb02dab56ded0b80e290f3f8cb2dd522`.
- B77 diagnostic source: `7a8967a08b5865a0ea91af81bf95cfc86fb1a3f8`;
  Xiaomi 2412DPC0AG, Android 16, Vulkan, 103,515 map cells, 32 houses.
- Upstream APK run: [47109927677](https://github.com/YuriPlanet/vera20k/actions/runs/47109927677),
  source `f77171ec93bd37cd3cbe7b43de5e0cc0e645334b`. It packages a
  `shipping` Rust library without the `perf` feature in a debug APK wrapper.
- Iron Harbor's `perf` workflow also uses the shipping Cargo profile, but enables
  `perf`, which forces frame/render timing and records a CSV row per frame. This
  is a material A/B confounder; it is a plausible contributor to the user's
  smoother upstream impression, not a measured explanation. Compare shipping
  builds under the same device, map, match, renderer and capture conditions.
- The latest upstream path history after `f77171e` has only campaign-resume,
  RA2-dialog-colour and WebAssembly budget changes in the inspected `src/sim`,
  `src/render`, runtime and diagnostic paths. No newer applicable rendering or
  simulation optimization was identified in those paths.

## B77 evidence to investigate

The B77 CSV records structure-phase peaks at ticks 2245 (286.092 ms), 2413
(289.293 ms) and 2581 (356.015 ms). The corresponding whole simulation phase
peaks were 288.497, 293.010 and 359.047 ms. These are simulation-ledger spans,
not frame durations; they must not be converted into FPS claims. Existing
building timing covered the whole structure turn, so it did not identify the
expensive operation. Dedicated simulation-thread diagnostics were present:
frame capture averaged about 3.6–5.5 ms and world-copy about 2.5–3.6 ms.

The CSV also recorded median/p95/p99 simulation totals of 5.713/13.743/35.494
ms, GPU means of 11.252/15.020/22.427 ms, and process RSS median/p95/p99 of
2,269/2,304/2,410 MiB. RSS is not PSS or GPU allocation. The provided B77 log
had runtime atlas examples up to 77.5 ms for a 1,011-sprite growth batch. The
reported atlas-preparation regression requires same-session, same-batch
comparison; historical whole-file medians mix sessions and are not a valid
before/after benchmark.

## Selected changes on `feature/android-performance-b76`

| Area | Change | Evidence/status |
| --- | --- | --- |
| Overlay work | B78 skips terrain recalculation for overlay data writes. | Implemented in `a89f8a8a`; B78 validation succeeded in run `47143420541`. |
| Mip memory | Adapted upstream `f77171e` mip-chain generation to append each level directly into the final chain, removing the per-level temporary vector and copy. | Source change only; existing picture mip pixel tests cover output. Device memory and frame measurements pending. |
| Initial atlas memory | Added the Android resident-memory checkpoint at the actual `RasterMessage::Finished` initial-publication path, which bypassed the existing `finish_drawn` checkpoint. | Source change only; verify B79 startup log contains `Memory after initial sprite atlas publication`. |
| Building attribution | Added six exclusive nested simulation buckets: operational state, damage, animation, mission logic, production and update tail. The existing `buildings` column remains the unclassified remainder. | Source change only; verify B79 CSV columns are present and inspect the same high-spike workload. No gameplay decisions changed. |
| Atlas preparation attribution | Added stage timing for object-source setup, resource/palette discovery, picture preparation and raster binding, with new/needed-key counts in the existing growth log stream. | Source change only; correlate B79 batches of 101–500 new keys against the reported 7.2→17.9 ms preparation change. |
| Diagnostic overhead | Reuses one CSV row buffer instead of allocating a vector and per-field strings on every perf frame. Column order, decimal precision, process sampler and sample cadence remain unchanged. | Source change only; JVM/native regression CI pending. Compare perf-capture overhead separately from normal shipping. |
| Expanded timing report compatibility | Replaced unsupported derived defaults/Serde handling for 36-element phase arrays with explicit defaults and sequence serialization. Added round-trip and truncated-array regression tests. | Root cause of B79 run `47150343429` failure; corrected candidate awaits CI. |

## Upstream items reviewed

- **Adapted:** `f77171e` direct-to-final-buffer mip chain, to preserve pixels while
  avoiding the intermediate level buffer.
- **Already present/equivalent:** lazy page-at-a-time picture composition and
  Android SHP upload bounded to one in-flight band with retirement before the
  next band. Keep these owners; do not port a duplicate.
- **Preserve:** Iron Harbor's Android allocator purge uses Bionic `M_PURGE_ALL`
  value `-104`; do not copy the upstream `-102` value, which names a different
  allocator option on current Bionic.
- **Excluded:** upstream's Android Activity/HUD/storage module migration in
  `f77171e`; it conflicts with the protected Iron Harbor launcher, HUD, input
  and storage architecture. No launcher/control redesign is part of this work.
- **Already upstream after the referenced APK:** `85e18d46d` campaign trigger
  resume after fullscreen movies, `531f1d7a5` RA2 neutral-dialog colours, and
  `4accbb8d7` WebAssembly frame budget. The latter two do not address the B77
  Android bottlenecks; the campaign fix is gameplay/UI behavior and remains a
  separate compatibility integration item.

## Validation and next steps

- Local compilation and test execution are prohibited; all compilation,
  regression tests, release/perf APKs and benchmarks must run in GitHub Actions.
- B79 run `47150343429` validated launcher tests, but both Rust jobs failed to
  compile because `[u128; 36]: Default` and Serde's derived fixed-array support
  for `[f64; 36]` were unavailable. The focused source fix now preserves the
  array API and JSON sequence shape, with length-validation regression tests;
  rerun all workflow gates before treating B79 as validated.
- B78 retry completed successfully in run `47143420541`; the run produced the
  B78 performance APK. B79 validation is pending; no APK performance claims are
  established until the device workload is repeated.
- On device, repeat the same B77 map/mod and workload with equivalent renderer,
  camera, speed, AI count, temperature state and build type. Capture startup
  time, FPS/1% lows, frame times, simulation phases, GPU time, RSS/PSS and
  thermals. Compare normal shipping against upstream shipping; use the perf
  build only for attribution and account for its instrumentation.
- Remaining source-level targets: explain the 101–500 sprite preparation
  increase with same-session timings; reduce SimHost frame-capture/world-copy
  costs only after profiling their callers; assess other upstream owner/cache
  changes by behavior equivalence before adapting them. No performance result
  is established yet for the changes in this ledger.
