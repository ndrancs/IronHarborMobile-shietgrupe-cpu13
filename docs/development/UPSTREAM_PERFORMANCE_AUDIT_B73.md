# Upstream and Android performance audit — B73 candidate

Audit date: 2026-12-01. This report separates source changes from tested or
device-measured results. No local Rust, Gradle, or APK compilation was run.

## Revisions and evidence

| Reference | State at audit | Finding |
|---|---|---|
| `android-new` | B72, `1281a72ab28d1a0bd462eac58e00a0fd3883f90b` | Latest successful Android CI source and B72 perf prerelease. |
| B72 build input | upstream base `750360cfbc2828d3de0756deea613afe56ad29ba` | This is the upstream revision frozen by the successful B72 run; it is older than current upstream. |
| `origin/main` | `edf400ea09177fba4a41ec15e3c3550430f5d5cd` | VERA20K v0.4.3-era main; graph comparison is 138 commits ahead / 201 behind for B72. This is not a claim that 201 commits were individually portable. |
| `codex/fps-atlas-worker-decode` | `50959f72f2e20dba472b03cb2017aed24beab1e0` | Three commits unique to the branch: worker frame decode, a documentation clarification, and delta-based live atlas preparation. Its PR #3 is open and has no CI checks recorded at audit time. |
| `android-development` | `1293fb441727e2522f6a284d88faf4f108a1ee3e` | 84 commits are unique relative to B72; its tree is an Android legacy reference, not a merge candidate. |

The B72 device diagnostics were captured on a Xiaomi 2412DPC0AG, Android 16,
ARM64, using Mental Omega. Launcher preflight was 28 ms total / 21 ms engine
selection; this does not measure complete game startup. Deduplicated performance
CSV rows show simulation total p95 28.731 ms and p99 40.283 ms. Overlay phase
p95 was 1.703 ms, with isolated maxima around 168 ms. GPU timing p95 was
15.115 ms. Reported working-set/RSS median was 2626.9 MB and peak 2733.7 MB;
these fields do not separately identify PSS or GPU allocations. These are B72
observations, not before/after measurements for this candidate.

The B72 `ra2.log` atlas records show repeated growth publications and about
10.5 ms main-thread preparation plus 3.7 ms publishing in one event; worker
wall time is not a render-thread stall measurement. No controlled B72/B73
comparison has been run, so this change makes no FPS, battery, or memory-gain
claim.

## Integrated from the fork atlas branch

Adapted the delta-preparation portion of
`50959f72f2e20dba472b03cb2017aed24beab1e0`:

- Ordinary runtime atlas growth now derives object, remap, and fog coverage
  from accumulated changed IDs and newly added fog records, using existing
  match-stable rule/terrain coverage.
- Entity category lookup during delta preparation is restricted to changed
  entities. Full entity coverage remains the fallback for first/reset checks,
  color-map changes, and changed entities with module image overrides.
- Changed-look tracking is retained while the raster worker is active. After
  publication, the pending set is checked against the new atlas before it is
  cleared or another growth begins.
- Harvest overlay detection uses changed entities on the delta path; a newly
  appearing miner still requests the overlay frames.
- The focused regression asserts an owner/look change passes only that entity
  into delta preparation while another entity remains live in the simulation.

This is source integration only until the named GitHub Actions test and ARM64
APK jobs pass. The build version is advanced to B73 / versionCode 280; Cargo's
upstream-facing semantic version remains 0.4.4.

## Branch and upstream comparison

| Change | Classification | B72 comparison / decision |
|---|---|---|
| `50959f72` delta-based atlas preparation | Integrated | B72 had cached static coverage and background rasterization, but its ordinary growth path still collected coverage and object pairs from the full world. |
| `563fb4fd7f9691d35cfdd6cc1cb50db8d29cdc9a` decode SHP frame indices before atlas publication | Deferred | This shortens render-thread decode work but retains decoded frame buffers through an upload batch. With B72 working-set around 2.7 GB and no same-scenario memory capture, the peak-memory tradeoff is not established. The current worker already performs SHP raster preparation; upload remains banded. |
| `06e46309882e229726bcb4a8c951c71f713e9db7` decoded-frame ownership clarification | Documentation-only | Not independently needed for the adapted delta path. |
| `android-development` `f354760ea` path-batch queue reuse | Already present by implementation | B72's path-batch search reuses its queued request/index state; the old commit is not copied solely to reproduce an equivalent optimization. |
| `android-development` `c3fa1a74b` Spark-system count/index | Already present by implementation | B72 counts eligible Spark systems and selects by a second ordered pass rather than allocating a temporary vector. |
| `android-development` `d5f5c6a13` simulation pooled-work scheduling | Not ported | It changes the simulation/pool ownership and scheduling architecture across many files. B72 already has its current worker pool; no evidence shows the legacy patch improves this source revision. |
| `android-development` `656f5e795` particle walk buffers | Not ported | The legacy implementation is coupled to particle-system ownership refactors and large diffs in `fire.rs`, `gas.rs`, and `particles/mod.rs`; it needs profiling and a focused compatibility patch before adoption. |
| `android-development` `2a7d5fb1f`, `46374887c` display preparation parallelism | Not ported | Large changes span the frame and presentation pipeline. Need Android workload evidence and a patch against current ownership, not a commit-level cherry-pick. |
| `android-development` `ecc7bc7ab` path contacts inline | Deferred | Changes key layout and simulation hot-path representation; requires deterministic and memory comparison on the current engine before integration. |

The legacy branch also contains launcher, file-management, control, and Android
features that remain valuable but are outside this engine-performance change.
This audit does not reintroduce or replace them, and it excludes upstream Mobile
HUD.

## Requested upstream changes

| Upstream change | Classification | Decision |
|---|---|---|
| #5462 / `6c58e8fc3`, manager ownership and cache reuse | Partly already present; remainder architectural | B72 already applies fully-cloaked runtime state during spawn. Cache-box reuse, spawn/capture/slave/bomb ownership fixes depend on the newer manager-store ownership migration; do not copy isolated fragments. The PR's one-run all-workers vs four-worker benchmark is not an A/B measurement of those changes. |
| #5465, `fcb88c890`, dated compressed log rotation | Similar behavior already present | Android's `src/util/logging.rs` keeps `ra2.log` live and rolls a file over 10 MiB to `.1`; diagnostics retain recognized engine log files. Upstream's dated gzip archive history is not needed to fix the current atlas issue. |
| #5464, `db8d81256`, optional save-body compression | Independent feature | Not a rendering/FPS fix. Keep upstream's default uncompressed save semantics unless a separate Android storage request justifies an opt-in port. |
| #5395 / `edcafda29`, UnInit/finalization owner split | Broad architecture refactor | Does not demonstrate an Android FPS gain. Defer as a separately validated lifecycle migration; preserve current engine behavior in this performance candidate. |
| #5490, `6f4c89f22` plus follow-ups | Broad ownership and teardown-note refactor | No measured Android performance result; defer with #5395 rather than partially porting its ownership model. |
| #526140fef, avoid write/COW of unchanged map cells | Already present by implementation | B72 contains `OverlayGrid::holds_finalized_map_cell` and the corresponding conditional writes in `track_cell_recalc.rs` and `NavigationCaches`; overlay spikes remain in the CSV, so this is not sufficient evidence to attribute or fix them. |
| upstream #5412 browser picture budget and later browser work | Platform-specific | Not copied into Android's atlas without a separate Android resource-budget design; browser code is not an Android Vulkan optimization. |

Official upstream reference: VERA20K v0.4.3 release notes and source history.
See [upstream releases](https://github.com/YuriPlanet/vera20k/releases),
[PR #5462](https://github.com/YuriPlanet/vera20k/pull/5462),
[PR #5465](https://github.com/YuriPlanet/vera20k/pull/5465),
[PR #5464](https://github.com/YuriPlanet/vera20k/pull/5464),
[PR #5395](https://github.com/YuriPlanet/vera20k/pull/5395), and
[PR #5490](https://github.com/YuriPlanet/vera20k/pull/5490).

## Validation and remaining work

- Source-level diff and whitespace review: pending final candidate review.
- Focused renderer regression: added to the Android workflow; result pending.
- ARM64 Rust library build and APK packaging/signature/ABI checks: pending the
  Android workflow.
- Identical B72/B73 Android scenario comparison: pending a device run. Capture
  same mod, map, seed, player count, game speed, camera, renderer, graphics,
  thermal state, and run duration; compare frame-time percentiles, simulation
  phases, RSS/PSS if available, and load time.
- No Android device has run this candidate yet. Multiplayer, vanilla, Mental
  Omega resource correctness, and long-session stability remain device checks.

Upstream and fork PR scope deliberately remains small: this is an Android fork
optimization, not a direct upstream contribution. No upstream PR is created.
