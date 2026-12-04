# Iron Harbor upstream migration ledger

Candidate branch: `integration/upstream-android-refresh` in `E:\Temp\IH-upstream-android-refresh`.
The protected checkout `E:\VERA20K-ANDROID` remains untouched.

## Frozen inputs

| Input | Full SHA | Finding |
|---|---|---|
| Upstream `origin/main` | `3e48710a661dcc982c4633f10a075b0baf9b020c` | Reviewed migration base. |
| Fork `vera20k-fork/android-new` | `490c4e149c2d10ec97962ec14d42ea9a55895b73` | Protected source snapshot; B80, versionCode 287. |
| Merge base | `750360cfbc2828d3de0756deea613afe56ad29ba` | Shared history. |
| Fork initial worktree | `052949d91111e1a72aa4c6f9102a9e06c9fb7123` | Dirty and containing untracked local data; left unchanged. |
| Candidate HEAD | Pending commit | No candidate changes have been published to `android-new`. |

Fetched divergence is 510 upstream-only and 215 fork-only ancestry commits; cherry-mark identifies 26 patch-equivalent commits. These counts include merges, documentation and bookkeeping and are not feature counts.

## Reading completed

- Read all of `docs/IRONHARBOR_UPSTREAM_MIGRATION_HANDOFF.md` from the fetched fork snapshot, beginning to end, including all ten sections and tables.
- Read the supplied project `AGENTS.md`, upstream `AGENTS.md`, upstream `README.md`, full `docs/en/android.md`, `.github/workflows/build-android-apk.yml`, and both full fork Android workflow bodies. Reviewed Android module Gradle files/manifests, Rust module boundaries and the production launcher/HUD/touch/native entry points used by this migration.
- Inspected fork history, patch-equivalence marks, current workflow/run state, launcher/HUD/test source and the affected renderer, storage, mod and input owners. No retail files or signing material were accessed or added.
- At first inspection there were no active Android Actions runs; latest observed fork run was `47181130759` (B80-era source `498ea572cc97e30f7380f80eab0450bb25f4b19a`, success). Its perf variant is not a clean shipping benchmark.
- `adb` is unavailable in the workspace. No device, frame-time, memory, loading or gameplay result is claimed.

## Fork-only reconciliation

| Fork change group (representative exact commits) | Disposition on pinned upstream | Evidence / remaining work |
|---|---|---|
| Android launcher, shared storage, install/mod/map/music catalogs, import/export, diagnostics, branding and tests (`d51793bae`, `a1926d0dc`, `dd2662d99`, `4933e78d0`, `a902cd2c7`, `d555f8d50`, `c16a988e5`) | Ported into the thin `:app`; native launcher entry points were moved into `android/lib_main/src/launcher_jni.rs`, using current upstream configuration, path and profile owners. | Run `47260660087` confirmed the retry helper, then found a manifest exported conflict; app now explicitly overrides the library setting. Activity/manifest merge and device SAF/import flows remain to validate on a device. |
| Persistent external data root and app/game process separation (`a1926d0dc`, `d51793bae`) | Adapted to the current `:app` + `:vera-activity` modules; the app persists its chosen shared root and game process resolves it with a private-data fallback. | Candidate compile and install checks pending. Exercise install/upgrade/storage migration on device. |
| Movable configurable floating HUD and key latch (`302be2b45`, `2e19b4453`, layout/settings/editor tests) | Ported as a single `GameHudFactory` overlay. It declares that it does not implement the engine's replacement touch HUD, so the upstream app retains the game layout. Factory failure reports an error and never silently swaps to the stock HUD. | Kotlin/JVM checks pending. Button gestures, visual placement and lifecycle still need physical-device checks. |
| Touch gestures, control groups, camera and stylus (`touch.rs`, `camera.rs`, `dispatch.rs`, `android_hud.rs`, `android_stylus.rs`) | Selective port into current input owners. Preserves 250 ms quick one-finger pan vs select drag, 400 ms long press, two-finger pan/pinch and stationary two-finger right-click; group actions enter the existing dispatch owner. | Added focused regression cases for the threshold, incremental pan and context tap. CI and physical gestures pending. Stylus remains upstream's current owner; compare against fork behavior on hardware. |
| NPatch/Ares gameplay and compatibility fixes | Upstream retains the current engine behavior; reviewed representative current owners rather than copying fork files across the architectural migration. | Full commit-family audit and relevant mod regression run still pending; do not claim every historical fork fix equivalent until each remaining group is checked. |
| Android memory, atlas and overlay optimizations (`26e9edb28`, `72a8666db`, `17bb10975`, `7a8967a08`, `a89f8a8a2`, `edee609ce`, `0956cbd53`, `bf05b36e2`) | Reuse upstream's reviewed modular/atlas implementation where present; current upstream Android integration includes bounded atlas page composition and a separate map-picture library. | The exact surviving fork-only changes still need per-path equivalence checks and matched-device profiling. No performance claim. |
| Whole-zoom terrain reuse (`cb36d3354`) | Equivalent upstream patch `c21b62959`; retained from upstream. | Confirmed patch-equivalent history. |
| INI/MIX name hashing (`c6ef01be3`, `6b5f61261`) | Equivalent upstream patch `c3efffb14`; retained from upstream. | Confirmed patch-equivalent history. |
| Ares entity category filtering (`b3ee17964`) | Upstream has the corresponding category-indexed existence-scan optimization (`4950c36d4`); retained from upstream. | Source-level semantic equivalence; include focused Ares test in CI. |
| Perf CSV first-frame open (`d1648f4df`) | Current upstream carries the corresponding first-recorded-frame behavior (`e422eebbb`); retained from upstream. | Source/test confirmation still pending in the candidate test run. |
| Follow-up buffer reuse and inline voxel recoil (`182010283`, `e1eebae07`) | Not copied blindly; upstream owner layouts differ. Current code contains the follow-up and recoil owners, but equivalence and residual allocation costs remain to audit. | CI filters include their focused tests. Preserve any unresolved performance gap in final report. |
| Earlier B76/B71 workflow, artifact receipts, release notes and checkpoints | Do not migrate stale receipts or historical evidence. Retain the active sync workflow, adapt its module paths and packaging, and add a manual candidate-only workflow. | No auto-trigger from `integration/**`; candidate workflow is workflow_dispatch only, read-only permission and artifact-only output. Future promotion remains gated. |

This is the current reconciliation state, not a claim that all 215 fork-only commits have been individually behavior-verified. The gameplay-fix and performance groups remain open until source-family review and focused validation close them.

## Candidate implementation state

- Restored the Iron Harbor app source, artwork, launcher services and JVM tests to `android/app`, retaining application ID `org.ironharbor.mobile`, persistent release signing configuration, versionCode 288 and migration label `B81-MIGRATION`.
- Integrated upstream `:vera-activity`, its `:mappic` service and JNI contracts. Added Iron Harbor launcher JNI in the modular native library and routed custom HUD actions through the existing input dispatch path.
- The candidate workflow freezes the candidate SHA and pinned upstream SHA, runs focused engine tests and app/library JVM tests, builds both ARM64 libraries with upstream's separate package commands, and assembles a persistently signed release candidate. It does not merge, push, tag or publish.
- The ongoing sync workflow remains at its established path. It now uses `android/vera-activity/src/main/jniLibs`, builds and validates both native libraries, has a source/toolchain/profile/target/SDK/NDK/effective-flags keyed cache, runs both JVM test tasks, and has a B81/versionCode 288 release guard. It is not being dispatched in this migration.
- Both workflow files now split Cargo test filters into valid single filters and fail if a focused run matches zero tests or emits `SKIPPED`.
- `git diff --check` passed before the latest workflow and Rust edits; rerun before commit. Local Rust/Gradle compilation is unavailable and prohibited by the project workflow; validation is via GitHub Actions.

## Validation, artifacts and gates

| Gate | State | Evidence needed |
|---|---|---|
| Candidate commit/push | Complete | `6cd5ec240` pushed only to `integration/upstream-android-refresh`; `android-new` unchanged. |
| Upstream shipping reference APK | Pending | Locate the exact upstream Actions artifact/source metadata; otherwise report the pinned source and build recipe as reference, not the APK the owner tested. |
| Focused engine + launcher/library tests | Pending next run | Run `47258193639` failed from missing helper and owner mismatches. Run `47260660087` at `f5679812386bc18a9860c4a03e43cfe03fa7e3ec` found a type mismatch, app manifest conflict, and two old touch tests expecting immediate selection; fixes are on `4f86243a2`. Workflow now uses feature-aware `tools.cargo_run` so zero-match filters fail at the actual command. |
| ARM64 release libraries/APK | Pending | Successful candidate run; exact source/upstream SHA; both `.so` checksums and 16 KB LOAD alignments; merged manifest, JNI exports, package/version and signing identity; APK ZIP alignment/checksum. |
| Installable candidate artifact | Pending | Download workflow artifact and verify its SHA-256 and metadata. Never publish a GitHub release. |
| Performance/gameplay regression matrix | Pending | Matched clean B80, upstream shipping and candidate builds, same assets/maps/settings/device; repeated frame-time, RSS/PSS, load and gameplay measurements. CI alone is not a benchmark. |
| Device behavior | Pending | Run the checklist on owner Poco X7 Pro and at least one available low-end device: upgrade/install, storage/import, vanilla/mod, launch/exit, floating HUD customization/lifecycle, gestures/pinch/stylus, audio, LAN/online, save/load, map preview/re-entry and log/OOM/ANR review. |
| Promotion or release | Not authorized | Stop at the candidate artifact. Owner approval and device gates are required before PR merge/promotion/publication. |

No benchmark, device test, candidate APK, passing Actions result or production readiness is claimed until its evidence is recorded here.
