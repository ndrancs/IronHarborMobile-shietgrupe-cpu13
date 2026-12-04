# Iron Harbor upstream migration ledger

Candidate branch: `integration/upstream-android-refresh` in `E:\Temp\IH-upstream-android-refresh`.
The protected checkout `E:\VERA20K-ANDROID` remains untouched.

## Frozen inputs

| Input | Full SHA | Finding |
|---|---|---|
| Upstream `origin/main` | `738c7c723fc7353350156892d4c249c43c16e938` | Pinned upstream base merged into the isolated integration candidate. |
| Fork integration branch | `7887b220cfb625a29b875482840c9efbfd84faa9` | Latest fetched `integration/upstream-android-refresh`; added the diagnostics handoff. |
| Fork `vera20k-fork/android-new` | `490c4e149c2d10ec97962ec14d42ea9a55895b73` | Protected source snapshot; B80, versionCode 287. |
| Merge base | `750360cfbc2828d3de0756deea613afe56ad29ba` | Shared history. |
| Fork initial worktree | `052949d91111e1a72aa4c6f9102a9e06c9fb7123` | Dirty and containing untracked local data; left unchanged. |
| Candidate HEAD | Frozen and recorded by the next Actions run | Isolated on `integration/upstream-android-refresh`; `android-new` remains unchanged. |

Fetched divergence is 510 upstream-only and 215 fork-only ancestry commits; cherry-mark identifies 26 patch-equivalent commits. These counts include merges, documentation and bookkeeping and are not feature counts.

## Reading completed

- Read all of `docs/IRONHARBOR_UPSTREAM_MIGRATION_HANDOFF.md` from the fetched fork snapshot, beginning to end, including all ten sections and tables.
- Read all of `docs/IRONHARBOR_DIAGNOSTICS_OVERHAUL_HANDOFF.md` from SHA `7887b220cfb625a29b875482840c9efbfd84faa9`, beginning to end, including every section and checklist.
- Read the supplied project `AGENTS.md`, upstream `AGENTS.md`, upstream `README.md`, full `docs/en/android.md`, `.github/workflows/build-android-apk.yml`, and both full fork Android workflow bodies. Reviewed Android module Gradle files/manifests, Rust module boundaries and the production launcher/HUD/touch/native entry points used by this migration.
- Inspected fork history, patch-equivalence marks, current workflow/run state, launcher/HUD/test source and the affected renderer, storage, mod and input owners. No retail files or signing material were accessed or added.
- At first inspection there were no active Android Actions runs; latest observed fork run was `47181130759` (B80-era source `498ea572cc97e30f7380f80eab0450bb25f4b19a`, success). Its perf variant is not a clean shipping benchmark.
- `adb` is unavailable in the workspace. No device, frame-time, memory, loading or gameplay result is claimed.

## Fork-only reconciliation

| Fork change group (representative exact commits) | Disposition on pinned upstream | Evidence / remaining work |
|---|---|---|
| Android launcher, shared storage, install/mod/map/music catalogs, import/export, diagnostics, branding and tests (`d51793bae`, `a1926d0dc`, `dd2662d99`, `4933e78d0`, `a902cd2c7`, `d555f8d50`, `c16a988e5`) | Ported into the thin `:app`; native launcher entry points were moved into `android/lib_main/src/launcher_jni.rs`. The current engine removed launcher-facing config parsing/profile helpers and the manifest's Mental Omega identity hint, so those contracts are being restored through the config and mod-definition owners. | Run `47265410442` passed launcher JVM tests and exposed the missing APIs in the ARM64 library build. The source-level fixes are pending a fresh Actions run; device SAF/import flows remain to validate on hardware. |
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
- Latest upstream adds Android Credential Manager, virtual Autofill and IME composition. The candidate includes its Rust/JNI/Kotlin integration and upstream JVM coverage. The activity now retains a HUD-owned hardware-pointer stream through terminal UP/CANCEL; added JVM coverage for the capture owner and restored four fork stylus regressions. Latest upstream merge and these changes still need Actions validation.
- Run `47308300452` completed successfully on source `4e5b53739570afddd73799d249528924a97c7270` with upstream base `738c7c723fc7353350156892d4c249c43c16e938`. Launcher JVM tests passed; all 59 main engine filters and nine independent tail jobs passed; the optimized ARM64 library built and met alignment checks; signed release packaging and APK verification passed. No branch promotion or release publication occurred.
- Audited the original 63 engine regression filters and their feature groups against the prior pinned upstream tree in one batch. Run `47294114903` recorded 412 passing executions and no failed assertions; it exposed one zero-discovery filter. Corrected its required `perf,tests-app` features, then validated the previously unresolved four filters independently in run `47303206823` (terrain-picture 1 passed, perf-recorder 1 passed, animation-class 22 passed/1 ignored, follow-ups 1 passed). Twelve tests were ignored in that run; ignored coverage is not claimed as executed. No filters were removed.
- Latest upstream `738c7c7` adds WOL credential and virtual Autofill/IME pathways. The workflow retains the original 63 in order, adds five owning-module regression filters with `tests-app`, `tests-ui` and `tests-util`, and runs the final nine filters independently. Run `47308300452` passed all 68 actual regression filters, including every final batch; no filters were removed.
- Confirmed the launcher publishes shared settings at `files/Config/config.toml`, while upstream engine discovery previously checked only the working and executable directories for lowercase `config.toml`. Updated the config owner so a prepared run's local file wins, followed by shared `Config/config.toml`, the legacy shared root file and executable directory. Its production-owner regression test asserts shared and run-local precedence; Actions validation is pending.
- The candidate restores config snapshot parsing, profile-preserving edits and Mental Omega identity suggestions on their owning modules, and resolves the pinned-mod root from the engine's selected data-root owner. Config discovery prefers run-local, then shared `Config/config.toml`, the legacy shared root file and executable directory.
- The migration run used no native reuse because its Rust source changed; the optimized ARM64 build completed in 28m49s. Local Cargo/Gradle compilation is prohibited by the project workflow; validation is via GitHub Actions.
- Diagnostics implementation is in progress: essential capture is always on; optional frame sampling defaults off and is handed from launcher to native startup; engine logs rotate at 2 MiB with two retained rotations; CSVs are bound to a session manifest and capped at 8 MiB each/20 MiB history; exports require a manifest for current CSVs and label unassociated history legacy/unknown. The launcher offers current-session export, explicit full history and scoped confirmed clear. See `docs/ironharbor-diagnostics.md`.

## Validation, artifacts and gates

| Gate | State | Evidence needed |
|---|---|---|
| Migration source tests + ARM64 package | Passed for `4e5b53739570afddd73799d249528924a97c7270` | Run [47308300452](https://github.com/shietgrupe-cpu13/IronHarborMobile/actions/runs/47308300452). 59 main filters, nine independent tail jobs, launcher JVM, ARM64 native build and signed package verification all passed. This SHA predates the diagnostics implementation below. |
| Migration APK artifact | Generated, internal Actions artifact only | Artifact `IronHarborMobile B81-MIGRATION.apk`, source `4e5b53739570afddd73799d249528924a97c7270`, upstream `738c7c723fc7353350156892d4c249c43c16e938`, versionCode 288, APK SHA-256 `97400aaac7b22a09bc758afefce0cfbfe25b1498d1db6bfffc772ac5f0250c19`. Not a validation artifact for newer diagnostics code. |
| Diagnostics implementation validation | Pending | Must run the added preference/archive/logger/perf regressions, all existing candidate gates, and a fresh signed ARM64 package from the diagnostics commit. |
| ARM64 binary hashes and device install | Pending diagnostics candidate | Capture native library hashes, APK signature/alignment metadata, and a device install result from the new exact source SHA. No gameplay, FPS, memory, loading, or device compatibility result is claimed by CI. |
| Performance/gameplay regression matrix | Pending | Matched clean B80, upstream shipping and candidate builds, same assets/maps/settings/device; repeated frame-time, RSS/PSS, load and gameplay measurements. CI alone is not a benchmark. |
| Device behavior | Pending | Run the checklist on owner Poco X7 Pro and at least one available low-end device: upgrade/install, storage/import, vanilla/mod, launch/exit, floating HUD customization/lifecycle, gestures/pinch/stylus, audio, LAN/online, save/load, map preview/re-entry and log/OOM/ANR review. |
| Promotion or release | Not authorized | Stop at the candidate artifact. Owner approval and device gates are required before PR merge/promotion/publication. |

The migration-only SHA above has a verified internal APK. The diagnostics candidate remains unvalidated until its own Actions run and artifact complete. No device benchmark, gameplay, memory, loading, or production-readiness result is claimed.
