# Android performance integration ledger

Status is source-audited unless a row explicitly says CI or device-tested. This
ledger tracks selected Android-safe work against upstream VERA20K and B77
diagnostics; it is not a claim that Android performance has improved. Updated
2026-12-04 for the unvalidated B80 candidate.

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

## Current and prior selected changes

### B80 candidate on `feature/android-whole-zoom-ground-cache` (not CI-validated)

| Area | Change | Evidence/status |
| --- | --- | --- |
| Whole-zoom ground | Adapted upstream `c21b629595c2d0a5256fb184fabe2dd15f22ffb`: retain/reuse ground while scrolling at integer zoom, keep fractional zoom redraw, invalidate retained output for HD tile/overlay changes. | Source port; existing whole-zoom test wired to B80 Actions. No device A/B yet. |
| Ares type query | Adapted upstream `4950c36d4`: narrow unit-existence checks through the entity-category index while keeping order. | Existing focused test wired to B80 Actions; no local build/test. |
| INI/MIX hashing | Adapted upstream `c3efffb`: static CRC table, streamed padding and ASCII INI names without a narrowed copy. Added byte-folding MIX hash to remove the remaining uppercase filename `Vec`. | Existing CRC semantics plus new parity test; source-inspected only. |
| Performance CSV | Adapted upstream `e422eeb`: open the capture only on first recorded frame, reuse the row buffer and skip further work after writer failure. | Existing tests wired to B80 Actions; perf-capture overhead still needs matched measurement. |
| Voxel recoil | Adapted upstream `a5d96f4`: inline small recoil state rather than allocating a per-recoil box; keep save encoding and record-size bounds. | Existing serialization/boundary regression wired to B80 Actions. Static layout review estimates +60 B per GameEntity (~1.2 MB at 20,000 entities) in exchange for removing per-recoil boxes; net memory benefit is unmeasured. |
| Simulation follow-up allocations | Adapted the buffer-reuse idea from upstream `f3e989e` to this branch's AnimStore and DiscoveryFollowUps owners: drain in place, retain both producer buffers, and prepend nested events without an intermediate combined `Vec`. | Read-only critic confirmed Anim-first order and no sim decisions/RNG/timer changes. Tests cover retained capacity and prepend order; Actions pending. Pending `VecDeque` remains per invocation. |

The candidate also bumps APK metadata to B80/versionCode 287 and updates prerelease/stable release notes. B79 `android-new` remains untouched until validation. It is a perf prerelease candidate, not a stable release. No performance gain is claimed.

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
- B79 passed the focused Rust/JVM tests, ARM64 native compilation, APK signing,
  package/ABI/alignment checks, and performance prerelease publication in run
  `47157128900` from source `35b2d1a`. Earlier failed attempts `47150343429`
  and `47151911472` are superseded. No device performance claim is established;
  the latest Drive diagnostics are still B77.
- B78 retry completed successfully in run `47143420541`; it produced the B78
  performance APK. Later B79 validation does not replace a same-device A/B.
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
