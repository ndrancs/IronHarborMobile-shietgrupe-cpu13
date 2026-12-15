# B105 development checkpoint

Updated: 2026-12-15

## Release and source baseline

- Working branch: `feature/b105-upstream-cloak-diagnostics`.
- B104 recovery baseline: official tag `android-b104-storage-diagnostics-313`,
  source `e6521445160994feb419f72b435024da2c05dd4f`, APK SHA-256
  `edf805293519cef8c4d40a75b06dd6e66db18d93c75ae44d239bf70d58b96a0a`.
- Integrated upstream main: `51d785d0c14c85cabe0ea613a2fd5dbe03efab8f`, via
  merge commit `c98a5f93e65a165eed28e6e079e04b816ad7e6ef`.
- The current branch includes the extracted app workspace crates. Recent
  Android compatibility fixes preserve the existing touch HUD, control-group
  actions and touch chat. Commit `cc427dee5e` restored JNI access to the existing
  Android touch HUD. Run 48805020384 passed launcher JVM tests and ARM64
  standard/performance preflight against that commit.
- IronHarborMobile PR #6 is open and currently reported mergeable; no merge
  conflict is reported. B104 is already the latest official release. No B105
  artifact has been published.
- The upstream audit records stable tag `v0.4.8`, the 268-commit comparison
  through the B105 checkpoint, and all 40 post-cut upstream commits explicitly
  excluded from this release's frozen scope in
  [B105_UPSTREAM_AUDIT.md](B105_UPSTREAM_AUDIT.md).

## Current implementation and evidence

- User data remains rooted at `Documents/RA2Harbor`; game assets remain
  zero-copy under the separately selected GameRoot.
- Diagnostic export has separate share and Save ZIP flows, retained shared
  archives, and coverage for logs, startup evidence, crash-recovery reports and
  opt-in performance CSVs. The chooser now carries the read grant and ClipData
  both on the payload and chooser. Run 48810335316 caught invalid Java method
  chaining because `Intent.setClipData` returns `void`; commit `f627501410`
  fixes it. Focused JVM run 48812212425 is registered; device verification of
  share and Save ZIP remains outstanding.
- Android keeps the separate packed-sprite snapshot pass. Cloak, palette,
  packed-material, depth and GPU readback coverage exists in the renderer and
  original-game oracle tree. This does not yet prove the reported Ghost Miner,
  Shadow Tank or submarine pixels on device; no comparison screenshot has been
  supplied in this worktree.
- The ignored GPU replay test
  `retained_mobile_translucency_matches_original_packed_words` is an exact
  ignored-test entry in the Android regression inventory. The 488081 run passed
  it on lavapipe using the host merged path. Commit `b48e31c55a` makes the
  ignored-test runner force the Android split snapshot path. Run 48809383354
  passed against source `437ee5a30fc599c98ba8c99e54ca105477cf7212`; its
  success requires the exact ignored test to pass under the forced fallback.
  The actual Poco render remains to be checked.
- The connected test device is a Poco X7 Pro (`2412DPC0AG`, Android 17). It
  currently has the B104 APK installed and has not yet been used to validate a
  B105 build.

## CI and Watch Guard

- Failed targeted runs 48792999635 and 48799258881 exposed, respectively,
  stale app-layer APIs and Android input integration errors (`E0502`, `E0277`,
  `E0308`). The corresponding fixes are in commits `1bb38fbef0049ae64f59410c98e07d4ccbab6282`
  and `3b67eb5dc037e9467e0d8e75b0a434b30f5cb8d5`.
- Run 48800878764 failed on private input-module access from Android JNI and stale
  test filters after upstream crate moves. Commit `cc427dee5e` adds the public
  Android touch HUD facade. Run 48805020384 passed those native compilation gates.
- Lightweight checks passed before the current run:
  `python -m tools.group_tests check`,
  `python -m tools.android_ci_matrix validate`, and `git diff --check`.
- Current lightweight CI checks pass for the inventory expansion:
  `python -m unittest tools.test_android_ci_regression` (3 tests),
  `python -m tools.group_tests check`, and
  `python -m tools.android_ci_matrix validate` (78 unique filters + 1 exact
  ignored test across 33 configurations). Exact app-leaf and frontend filters
  were reassigned to their owning upstream workspace crates; this inventory
  Run 48806246930 confirmed the startup-splash tests belong to app-leaf and
  proved the ignored GPU replay passes on lavapipe, while exposing a summary
  counter bug. Commit `7055b83246` fixed ownership and parsing; run 48808132381
  passed the corrected app-leaf/frontend/render groups. Its GPU replay used the
  host merged path. Commit `b48e31c55a` forces the Android split snapshot path
  for the exact GPU test; run 48809383354 is validating that route.
- The share-intent JVM fix was followed by signed candidate 314 publication in
  run `48813264175`; the candidate's identity and checksum are recorded below.
  The remaining device share/save, HUD, touch, map and renderer checks still
  require an available Android device. The B105 release workflow publishes to
  `testing` only; nightly and official remain unchanged pending owner approval.
- Focused Android JVM run 48810335316 validates the chooser URI, MIME type,
  ClipData and read grants for the diagnostics share flow; it is registered with
  Watch Guard against commit `4ec6697a54`.

## Device feedback and corrective candidate

- Signed candidate 314 was published to the `testing` prerelease from source
  `32e5fe5c5a29caa8eeaeee18a4db730e929c8ebb` by run `48813264175`. Its
  downloaded APK was independently checked against the manifest, including
  package `org.ironharbor.mobile`, version `0.4.9` / code 314, official signing
  certificate and SHA-256 `91e7fd90a2bb65e29b040816dae1e20277bfa968d129f00bfa315a85377ba775`.
  It was installed on the Poco X7 Pro. The map rendered and the floating `EDIT`
  / `HUD` controls were visible; this does not establish that the older swipe
  and two-finger cancel gestures remained intact.
- Source comparison against the pre-upstream B104 branch found the regression:
  upstream touch refactoring removed the quick in-game one-finger swipe pan and
  the stationary two-finger right-click action. Those gestures are restored in
  the current working changes, with pinch zoom retained and focused mapper tests
  added.
- Loose map discovery only scanned top-level files from each game folder. It
  now also scans each folder's `Maps/` directory, preserves relative map paths,
  and lets a selected mod's same-path map override the game-folder copy. A
  focused scenario discovery regression test covers this case.
- Corrective candidate is versionCode 316 (`B105-HUD-COMMAND-MAP`). Publish
  only to `testing`; keep official and nightly releases unchanged.
  Physical-device validation of swipe, two-finger cancel, mod map load, and
  diagnostic export remains outstanding.

## B105 continuation: map ownership, SKEYS rail, and current upstream

- Fetched the latest upstream `main` at `a24ce6dde87779227328fe9611254117718c060f`
  and integrated it in merge commit `b0b6ccabb1`. This source is not yet
  CI-validated. The existing IronHarbor GameRoot chooser, UserDataRoot adoption,
  HUD actions, and touch path were preserved during conflict resolution.
- The reported map compile error was fixed in commit `87c165cf28` by cloning
  the mod directory at the ownership boundary. Its scenario-source regression
  still needs a focused CI run; no map test result is claimed for this update.
- The native SKEYS rail implementation is in `104234c927`; follow-up settings
  and collapse tests are in local commit `370b4c53f7`. It is opt-in by default
  and uses the existing HUD action path. The layout and command tests have not
  yet completed in CI. `HOLD` has no existing supported HUD action in the
  current command catalog, so it remains unresolved rather than mapped to a
  fabricated action.
- The refreshed regression inventory assigns simulation filters to the
  upstream workspace crates and adds the Android profile-path test. Verified:
  `python -B -m tools.group_tests check` and
  `python -B -m tools.android_ci_matrix validate` pass with 80 unique filters
  and one exact ignored test across 31 package/feature/group configurations.
  Focused Rust, JVM, Android input, and ARM64 CI results remain pending.
- Permission-revoked startup now retains the canonical shared UserDataRoot when
  its directory cannot be resolved or created; it does not treat `filesDir` as
  user data. Rust regressions cover missing shared roots, rejection of a
  private-files pointer, and backward-compatible `VERA.INI` migration into
  `Config/` without removing or overwriting profiles. These tests are included
  in the existing util regression group and still require GitHub Actions; they
  are part of merge commit `b0b6ccabb1`.
- The diagnostics archive previously omitted a private-root `except.txt` when
  it was outside `Diagnostics/Sessions`, even though crash recovery reads that
  file. The exporter now includes it as `crash/private-except.txt`, with
  contents/manifest entries and a regression assertion in
  `DiagnosticLogArchivePipelineTest`, committed in `9cd0f38d25`. Android JVM
  validation remains pending.
- Workflow `49101717130` is still assigned to the existing Watch Guard watcher
  for its original source SHA. No status query or duplicate workflow has been
  issued while that watcher is active. Its result must be reconciled before a
  new run is dispatched for the changed source.
- Remaining B105 work: validate the map/MIX catalog end-to-end; finish and
  validate upstream integration; complete rail behavior, layout backup and
  command tests (including a supported HOLD decision); verify diagnostics ZIP
  export/share and cloak rendering; run full signed candidate validation and
  publish to testing only. Device interaction and official promotion remain
  unverified/not authorized.
- `adb devices -l` currently reports no attached device, so Poco interaction,
  Logcat, diagnostic share/Save ZIP verification, and the reported cloak pixels
  cannot be checked on-device in this session.

## Focused touch regression correction

- Run `48823078211` failed three touch tests because an immediate first
  movement was classified as a camera pan before UI/select dragging could begin.
  The same run confirmed the map discovery tests and the remaining input tests
  passed.
- Commit `db7457e059ea96e70413cac0acf9c4cc70d18a3c` gives a threshold-crossing
  movement the normal drag behavior immediately, while preserving the existing
  short one-finger swipe pan after 50 ms and before the held-drag timeout. It
  also preserves the original two-finger gesture origin if one finger lifts
  before the survivor moves. A stationary two-finger tap still synthesizes a
  right-click for the game's cancel/context action.
- Focused validation run `48825013900` passed at the exact commit above:
  Android launcher JVM tests, both app-input regression groups, and host/ARM64
  standard and performance native preflights. The map regression passed on the
  preceding run `48823078211`; it is unchanged by the follow-up touch-only
  commit.
- Watch Guard emitted the completion event but left its authoritative status
  at `queued`. GitHub's terminal result was queried once, confirmed successful,
  then reconciled into the locked registry and acknowledged.
- Workflow `48826432530` was the first signed versionCode 315 candidate run; it
  failed at Linux audio-header installation and published no APK.
- Full signed release workflow `48826432530` has now been dispatched from
  source `3909328d9346c02d0898d3a86f22706207470430` and registered with Watch
  Guard. It is the first B105 versionCode 315 candidate workflow; nightly and
  official release channels remain untouched.
- The `blitter_a` native reference generator had extra fields after its JSON
  corpus was deliberately compacted; translucent cases also emitted redundant
  `prior_colors` and replay-leaf addresses. The generator now matches the
  committed projection, and both `blitter_a --check` and
  `blitter_a --translucent --check` pass against `E:\RA2 PORT\orig\gamemd.exe`.
  Both checks report native outputs match and write no files; the corpus's
  pixel/depth values were not regenerated. Sidecar hashes now match the exact
  compact JSON payloads.

## Floating HUD command routing

- Watch Guard reported candidate run `48826432530` failed only because the
  Ubuntu audio-header setup ran `apt-get update` against a blocked Microsoft
  package feed (HTTP 403). The required Ubuntu packages were available; the
  workflow now updates only Ubuntu's own apt source list.
- The IronHarborMobile custom floating HUD had been marked as external, which
  intentionally disables VERA's built-in HUD queue. Its buttons therefore
  reached either raw PC key events or no command. They now pass VERA touch-HUD
  command JSON through a bounded JNI queue and the existing frame dispatcher,
  without enabling the built-in HUD layout or changing gameplay touch gestures.
- VERA now resolves PSI Wave, Psychic Reveal, Psychic Dominator and Genetic
  Mutator against the active sidebar's actual special-power sections. Mission
  briefing, selection, orders, base/event, menu and build confirmation use
  engine-owned actions. Focused Kotlin and Rust regressions were added; CI
  validation and the versionCode 316 signed candidate remain pending.

## HUD host-test ownership correction

- Run `48835209059` compiled `vera20k-app-presentation` test-support on Linux
  after the Android-only `mobile_hud` module had been enabled under `cfg(test)`.
  It failed because that module depends on Android/root-only presentation APIs.
  Commit `e03757db1d` restored the Android/wasm module gate while retaining the
  root crate's host-testable external command queue.
- Run `48836764448` confirmed launcher JVM tests and app-input regressions passed
  and the presentation code compiled, but the inventory still requested the
  now-unavailable `mobile_hud` host test. Its pure special-power matcher now
  lives in the host-supported shared HUD transport module, with the focused
  test inventory assigned to `vera20k-app-leaf` (`b9207d597a`). This preserves
  the exact matcher coverage without compiling the Android presentation module
  on Linux.
- `python -m tools.group_tests check` and the targeted Android CI matrix
  validation pass for the corrected inventory. Focused GitHub Actions run
  `48838223986` completed successfully for the app-leaf and presentation groups
  at `b9207d597a`. The full signed versionCode 316 release workflow
  `48840778797` is registered with Watch Guard; its validation and testing-only
  publication are pending. `adb devices -l` currently reports no connected
  device, so physical checks must wait until one is available.


## Shortcut rail UX addition — 2026-12-13

- Added the compact mobile shortcut-rail HTML reference at
  [ironharbor-shortcut-rail.html](ironharbor-shortcut-rail.html), commit
  \`0ce0ee6d6a37738fc5fc739e05911d3fb37728e8\`.
- The intended UI is one narrow, vertically scrollable drawer labelled
  \`SKEYS\`. Each tile displays only its shortcut token (for example \`C1\`,
  \`Q\`, \`FATTACK\`, \`HOLD\`, \`STOP\`); no descriptions, group-name subtitles,
  HUD button, SET 1 or SET 2 controls are placed inside the drawer.
- A small edge handle collapses/expands the whole drawer. The rail is optional
  and must have an enable/disable switch in the existing in-game
  \`Options -> Game Controls -> IronHarbor Settings -> Floating HUD\` settings
  surface (also reachable through the existing Experimental entry).
- Style controls: configurable panel/header/key-tile/key-text/text/border
  colors, rail opacity, and shortcut-key zoom. Zoom scales only each key
  tile's height and glyph size; it must not change drawer width, viewport
  height, anchor or overall footprint. A larger zoom therefore shows fewer
  keys at once while preserving vertical scrolling.
- This is a design/prototype addition only. The HTML is a visual interaction
  reference; the shipped feature must be native Android UI and reuse the
  existing TouchHudSettings, TouchHudOverlay, TouchHudLayoutEditor,
  IronHarborSettingsDialog and engine command routing. Do not ship a WebView.
- Preserve the existing floating HUD, C1-C10 control-group semantics,
  SET1/SET2 legacy behavior outside the new rail, key/modifier dispatch,
  per-button customization and layout backup compatibility. The new rail
  must not create a second command dispatcher.
- Native implementation, automated tests, GitHub Actions validation and
  physical-device verification are not yet complete.

## B105 remote checkpoint — 2026-12-13

- The remote integration branch was checked after the last map-catalog work.
  Its head was \`d4072af2336fbea5f25c2c8e54030ec1c6832f04\`; no later B105
  implementation commit or active workflow was present at that checkpoint.
- Latest workflow \`49063054398\` completed with failure. Launcher JVM tests,
  ARM64 compile preflight and other regression groups passed, but the map
  regression group could not compile:
  \`error[E0382]: borrow of moved value: mod_dir\` at
  \`src/map/scenario_sources.rs:1105:87\`. The regression filters did not run,
  and APK packaging was skipped. Fix this compile error and rerun the focused
  map group before treating the map-catalog change as validated.
- Latest workflow:
  https://github.com/shietgrupe-cpu13/IronHarborMobile/actions/runs/49063054398
- No B105 APK has been produced by that failed run. Do not promote or publish
  an unverified candidate. Continue from the current branch head after checking
  the local worktree and Watch Guard registry; do not overwrite concurrent
  Codex changes or create duplicate watchers.
- Commit `87c165cf28` fixes the reported `E0382` by cloning the selected mod
  path before `ModFolder::loose` consumes it, retaining the original path for
  the test asset manager. The focused map regression has not yet been rerun on
  this fix; APK validation and the shortcut-rail implementation remain pending.

## Native SKEYS rail implementation in progress

- The native Android implementation is being added to `TouchHudSettings`,
  `TouchHudOverlay`, `TouchHudLayoutEditor`, and the existing
  `IronHarborSettingsDialog`; no HTML runtime or second dispatcher is used.
- The rail is opt-in (default off), uses the existing HUD action path, excludes
  SET selectors, supports ordered/visible shortcuts, colors, opacity and
  tile-only zoom, and retains the legacy HUD controls. Layout backup encoding
  is version 6; imports of versions 1–5 take rail defaults.
- Focused JVM tests cover shortcut filtering/order, Force Fire routing,
  control-group identity, zoom bounds and legacy backup migration. These
  changes have not yet been run on CI or device-tested. The registered map
  validation run `49099405120` is also pending at this checkpoint.

## B105 resume checkpoint — 2026-12-13

- Fetched `feature/b105-upstream-cloak-diagnostics`; remote head was
  `257a3e51886cdab41925059a57e81f011a808f28` before the native rail commit.
  Source commit `104234c927155396606d36e00471e1cd4a6795ad` adds the first
  native rail implementation and was pushed to the same feature branch. The
  pre-existing untracked `candidate-verification/` remains untouched.
- `python -m tools.group_tests check` and `git diff --check` both passed on the
  current working changes. No local Android or Rust build was run.
- The rail editor now scrolls its full settings form on short screens. Settings
  reload rebuilds the rail so saved ordering, visibility, colors, opacity and
  zoom are reflected immediately. Tests include all six saved colors and the
  explicit default-off setting.
- No existing IronHarbor/VERA HUD action named `HOLD` was found in the current
  source catalog or command router. Do not fabricate a new engine action; the
  requested HOLD tile remains unresolved pending confirmation of a real
  supported command mapping.
- Android launcher JVM workflow `49101717130` is assigned to source SHA
  `104234c927155396606d36e00471e1cd4a6795ad`, registered with Watch Guard,
  and has one background shell watcher (session `33460`). Results are pending.
- One stale-registry reconciliation for map run `49099405120` confirmed
  source SHA `257a3e51886cdab41925059a57e81f011a808f28`; launcher JVM tests
  passed, its map regression job was still queued, and native preflight jobs
  were cancelled when another run on the same ref was dispatched. The map
  regression has not passed.
- The focused map regression for the ownership correction is assigned to
  workflow `49099405120` at source SHA
  `257a3e51886cdab41925059a57e81f011a808f28`; it is registered with the
  existing Watch Guard and has one background watcher. Its terminal result
  has not yet been consumed here.
- Next: consume the Android JVM workflow result; rerun map regression after
  same-ref CI concurrency clears; consume the map workflow's terminal result;
  then continue the remaining upstream, cloak-rendering, diagnostics and
  compatibility work before any signed B105 testing candidate.

## B105 diagnostics follow-up — 2026-12-13

- Commit `ee37f95eaf88a4d863af60352e6e003ca3093c68` (pushed to the feature
  branch) expands IHLOGS coverage for private-root engine logs, crash reports
  and session-only crash status. It also fixes the new regression test's
  `ExportBundle` field name and asserts generated/saved ZIP contents.
- `git diff --check`, `python -B -m tools.group_tests check`, and
  `python -B -m tools.android_ci_matrix validate` pass. The focused Android
  JVM test has not run yet. Focused workflow `49107278953` was dispatched at
  this commit on `validation/b105-ee37f95` for Android JVM tests, the
  `vera20k-map` group, and native compile preflights (`validation_only`; no
  APK packaging). Its run ID is registered with the existing healthy Watch
  Guard supervisor. Consume its terminal result through Watch Guard.
- Remaining: finish focused CI, validate the full B105 source and signed
  testing candidate, and continue the cloak/device investigation. No device is
  connected; do not claim visual cloak validation or publish an unverified
  APK.

## CI event update — 2026-12-13

- Watch Guard output for run `49101717130` confirms the focused map regression
  group passed on source `104234c927155396606d36e00471e1cd4a6795ad`, including
  the `vera20k-map` test configuration. Its Android launcher JVM job failed;
  GitHub reports its logs unavailable until the workflow completes, so the
  failure cause is not yet known. The workflow remains under the registered
  Watch Guard entry. Do not infer its overall result from the passing map job.
- Run `49107278953` remains the targeted validation for commit
  `ee37f95eaf88a4d863af60352e6e003ca3093c68`; Watch Guard owns its monitoring.

## HUD command follow-up — 2026-12-13

- Source review found that Force Move (`MOVE`/ALT) and Add Selection
  (`ADD`/SHIFT) hit the unknown-key warning before the existing held-modifier
  path, so they could not be armed from the floating HUD. Reordered dispatch
  so default modifier actions are handled before the missing-key warning, and
  retained explicit custom key bindings. Focused mapping assertions were
  added. The regression inventory and `git diff --check` pass. Workflow
  `49108425184` is registered with Watch Guard for Android JVM tests and the
  app-input touch group at source `af6705c02a3437e85bd969e0263f394c5b79311c`;
  it is test-only and will not package an APK.

## B105 compile blocker correction — 2026-12-13

- The original `E0382` map regression was already corrected in commit
  `87c165cf28`: `ModFolder::loose` receives a clone, leaving `mod_dir` for the
  test asset manager. The map catalog tests for loose `.map`/`.yrm` files and
  MIX-only maps remain intact. No focused map test has yet passed on the
  current source revision.
- Failure logs from validation run `49107278953` exposed two additional
  compile blockers: the shortcut editor called `reloadTouchHud` through a
  generic `Activity`, and `GameConfig`'s two `PathsConfig` constructors did
  not initialize `saved_game_dir` or `migration`. The editor now safely calls
  the reload hook when hosted by `VeraActivity`; game-root constructors mark
  the explicitly selected root as saved and leave migration unset (profile
  loading assigns pending migration after parsing).
- Static checks pass after these corrections: `git diff --check`, group
  inventory validation (80 unique filters, one exact ignored test, 31
  package/feature/group configurations), and Android CI matrix validation.
  No local builds or tests were run. The corrections still require focused
  GitHub Actions validation.
- Current changed files: `TouchHudLayoutEditor.kt`, `src/util/config.rs`, and
  this progress record. Existing untracked `candidate-verification/` is
  preserved. These changes were subsequently committed and pushed as
  `85bea939d5`; see the following focused-validation checkpoint for the run ID.

## Focused validation dispatch — 2026-12-13

- Commit `85bea939d59f879e18bd40d30ef030ec3f249de0` contains the launcher
  reload type guard and complete `PathsConfig` initialization. It is pushed to
  `feature/b105-upstream-cloak-diagnostics`.
- Failed Android launcher job `151062579023` from run `49108425184` confirms
  the editor's generic-`Activity` call as the Kotlin compilation failure.
  Failed input regression jobs `151062579062` and `151062579074` both stopped
  at the same `PathsConfig` missing-field errors; no input regression filters
  ran. The corrections are included in `85bea939d5`.
- Validation-only run `49109810379` targets that exact SHA, the `vera20k-map`
  and `vera20k-app-input` packages, Android JVM tests, and the workflow's
  Android compile preflight. The Watch Guard registry contains the run and the
  installed supervisor reports it as running. No APK packaging or release
  publication is part of this run.
- `git diff --check`, `python -B -m tools.group_tests check` (80 unique
  filters; one exact ignored test; 31 package/feature/group configurations),
  and `python -B -m tools.android_ci_matrix validate` pass locally. The test
  binaries themselves have not yet been executed on this source revision.
- Still required after focused CI: inspect and correct any remaining failed
  preflight, verify map and input test execution, continue upstream/rendering/
  diagnostics and device investigations, then run full mandatory release
  validation and publish a signed testing candidate only if every gate passes.

## Focused validation failure and correction — 2026-12-13

- Watch Guard marked run `49109810379` failed on source
  `85bea939d59f879e18bd40d30ef030ec3f249de0`. The native host-standard log
  identifies `E0425` at `src/ui/main_menu_dialogs/options/shell.rs:756`: the
  Game Controls footer used an out-of-scope `keyboard` variable. The existing
  layout tests require the Keyboard link in that row for all pause-menu
  templates, so the visibility predicate is now explicitly `true`. The
  comment describes the actual footer contents. Android launcher JVM tests
  and the `vera20k-map` regression group passed on that SHA. Both app-input
  groups and all native compile preflights failed; the host-standard log shows
  the same source compile error. Several other failed-job log downloads timed
  out at GitHub's log receiver.
- `git diff --check`, group inventory validation (80 filters, one exact
  ignored test, 31 configurations), and Android CI matrix validation pass
  after this correction. No local build was run. Dispatch one corrected
  validation-only run for app-input and native preflight; retain the passing
  map result as evidence for commit `85bea939d5` and preserve all map catalog
  changes and existing HUD controls.
- Commit `06d9bcd117fbc3ef52664a73a7d993a80fa573e8` applies the Game Controls
  footer correction. Validation-only workflow
  `49111213674` targets that exact SHA with `vera20k-app-input`, launcher JVM
  tests and native compile preflight; it is registered with Watch Guard, whose
  healthy supervisor recognizes it as queued. No APK is packaged.

## Latest upstream delta — 2026-12-13

- The fetched upstream `origin/main` head is
  `aaa0f2e20454f82bb5845b013af0b5616e29e085`. Relative to merge base
  `a24ce6dde87779227328fe9611254117718c060f`, this feature branch is 31
  upstream commits behind (177 branch-only commits); the upstream-side diff
  spans 208 files. These changes have not yet been integrated.
- The delta touches the existing map catalog paths (`src/map/scenario_sources.rs`,
  `src/app/map_library.rs`, `src/app/shell_maps.rs`), rendering, game input,
  multiplayer UI and Android JNI. It includes online map browsing and Android
  import-completion changes. Integration must preserve B105's mod-folder MIX
  discovery and zero-copy game-folder access.
- The upstream-side diff removes B105's client-catalog validation for mod maps,
  both loose and MIX-only mod-map regression cases, and the `Maps/` loose-file
  discovery/shadowing logic from `src/map/scenario_sources.rs`. Carrying this
  file from upstream unchanged would reintroduce the map-catalog regression;
  integrate any new upstream behavior around the B105 scanner and retain its
  tests. The online-map library change is separate and can be integrated with
  the preserved mod discovery.
- Upstream's current `src/ui/main_menu_dialogs/options/shell.rs` removes the
  branch's Android IronHarbor Settings route from Game Controls along with the
  older footer. Reconcile that UI migration while retaining the requested
  Options → Game Controls → IronHarbor Settings → Floating HUD path; do not
  accept upstream's removal unchanged. This audit is read-only; merge remains
  pending until the registered validation run is consumed.
- Upstream also replaces Android's `Documents/RA2Harbor` engine-root adoption
  and direct GameRoot recovery in `android/lib_main/src/lib.rs` with
  `internal_data_path()`, and deletes the IronHarbor JNI settings hooks,
  `nativeConfigPath`, startup-stage capture and clean-exit diagnostic hook.
  Preserve the shell integration and the separated GameRoot/UserDataRoot
  contract when resolving this file; do not take that upstream storage change.
- Upstream removes `separate_packed_snapshot_pass` and its Android policy test
  from `src/render/gpu.rs`. Keep the Android split snapshot fallback and its
  evidence while integrating unrelated render changes; dropping it would
  reinstate the reported opaque-white cloak/submerge failure on Mali.

## Corrected validation follow-up — 2026-12-13

- Watch Guard completed `49111213674` as failed on SHA
  `06d9bcd117fbc3ef52664a73a7d993a80fa573e8`. Android launcher JVM tests
  passed. Both app-input groups and all native compile preflights failed; the
  host-standard and app-input-d-z logs identify the same `E0609` in
  `src/ui/main_menu_dialogs/options/shell.rs:1131`, where the branch referenced
  the removed `OptionsDialogState.in_game_sound_label` field.
- The sound shortcut now follows upstream's page-aware labels: `GUI:Sound`
  on match-tab pages and `VERA:Themes` elsewhere. This preserves the in-game
  Game Controls entry behavior while removing the stale field access.
  `git diff --check`, group inventory validation, and Android CI matrix
  validation pass; no local build was run. Run another focused app-input/JVM/
  native-preflight validation before integrating the remaining upstream delta.
- Commit `7e57cecc5c336adcac014cfdb0b5d46c6eb61bd7` applies the correction.
  Validation-only run `49111783847` targets that SHA for both app-input groups,
  launcher JVM tests and native compile preflights. The run is registered with
  the healthy Watch Guard supervisor as queued; APK packaging is disabled.

## B105 validation follow-up — 2026-12-13

- Watch Guard reported run `49111783847` terminal `failed` on source
  `7e57cecc5c336adcac014cfdb0b5d46c6eb61bd7`. Android launcher JVM tests,
  both app-input regression groups, `arm64-mappic`, `host-standard` and
  `host-perf` passed. `arm64-game-standard` and `arm64-game-perf` failed with
  the same `E0425`: `android/lib_main/src/lib.rs` registered and exported
  `nativeConfigPath`, which called the removed
  `vera20k::util::config::config_write_path` API.
- The Kotlin/Java source has no `nativeConfigPath` declaration or caller. The
  live GameRoot save path is `IronHarborBridge.nativeSetGameRoot`, which writes
  `Documents/RA2Harbor/Config/config.toml` directly. Removed the obsolete JNI
  export and registration rather than restoring a dead alternate path. This
  keeps the existing centralized UserDataRoot/GameRoot behavior intact.
- The SKEYS rail and its focused JVM coverage are present at this SHA. The
  491117 launcher JVM job passed; review of the full test matrix and command
  behavior remains part of B105 validation. The map catalog and
  `mod_dir.clone()` ownership fix remain in the source; run the focused map
  group against the corrected JNI source before continuing the broader B105
  integration.
- No local build was run. `git diff --check` passed after the JNI cleanup.
  Commit `2836ca0208152b7beda7f4f43f8da49f754ff9ff` removes the obsolete JNI
  path. Validation-only run `49113056669` is registered with Watch Guard for
  the focused `vera20k-map` group and native compile preflights. APK packaging
  is disabled; results are pending.
- The HTML prototype includes `HOLD`, but the current VERA command catalog
  exposes no distinct Hold action. Do not invent an engine command or bind it
  to an unrelated key. This token/action mapping remains unresolved while the
  other registered shortcut commands stay wired to their existing actions.
- No ADB devices are currently attached, so the rail, diagnostics sharing and
  cloak rendering still need physical-device validation before a B105
  candidate can be considered owner-tested.
- Fetched current upstream `main` at
  `901533b3579267549b8f5187f4993a2d651a27eb`. It is 37 commits beyond the
  shared base `a24ce6dde87779227328fe9611254117718c060f`; only six commits are
  newer than the previously audited `aaa0f2e2` head. Thirteen paths overlap
  branch changes, including Android JNI and renderer/app presentation files.
  The upstream changes are not integrated yet; preserve the centralized
  storage path, map catalog scanner, native HUD dispatch and Android packed
  snapshot fallback during that merge.

## B105 implementation update ? 2026-12-13

- Watch Guard and GitHub verified validation-only run `49113056669` succeeded on
  commit `2836ca0208152b7beda7f4f43f8da49f754ff9ff`: the focused
  `vera20k-map` regression (including the `mod_dir.clone()` ownership fix),
  Android launcher JVM tests, ARM64 game standard/perf preflights, ARM64 mappic,
  and host standard/perf preflights passed. APK packaging was disabled.
- Integrated fetched upstream `main` at
  `901533b3579267549b8f5187f4993a2d651a27eb`. The merge includes 241 changed
  paths. Conflict resolutions preserve the mod-folder music lookup, map image
  fallback behavior, diagnostics, centralized `Documents/RA2Harbor` paths,
  Android launcher settings hooks, and Android packed-snapshot fallback. The
  map catalog ownership fix and loose/MIX catalog tests remain in the merged
  source. Static checks (`git diff --check`, group inventory, CI matrix) pass.
- Upstream merge focused CI is still required before treating the integration
  as validated. Then run the full mandatory B105 regression and signed ARM64
  testing-candidate workflow. Do not publish until all gates and APK identity,
  certificate and checksum verification pass.
- Remaining product gaps: prototype `HOLD` has no distinct supported engine
  action and must not be fabricated; no Android device is attached for rail,
  cloak or diagnostic-sharing verification. Continue investigation and test
  these on-device before B105 completion.

- Focused validation of the upstream merge was dispatched as run `49114966125`
  on exact source commit `60829c526801c82a378f0f9b2381af1a8524b72c`, covering map,
  audio, rules, UI, render and affected app packages. It is validation-only with
  APK packaging disabled, registered as queued in the existing Watch Guard
  registry. Await its terminal event before recording a result or starting the
  full B105 candidate workflow.

## Upstream merge failure correction - 2026-12-13

- Focused run `49114966125` failed on merge source `60829c526801c82a378f0f9b2381af1a8524b72c`. Failed-job logs identified an upstream `push_new_edit` signature update missing `frame_right_px` in `src/app/shell_mods.rs`, removed `MapPictures::finish_picture`/output verification breaking `vera20k-app-leaf`, invalid AUD files incorrectly counted as playable themes, missing `BuildPerimeter` controls, offline General's displaced audio picker, and the regression runner undercounting failing libtest summaries.
- Working corrections restore PNG output validation and failure caching, pass the zero frame-right inset for the mods-name editor, reject AUD entries without a decodable duration, place Build Perimeter below the existing experimental controls, restore the offline audio-device picker beside Language, and parse both `ok` and `FAILED` test summaries. A summary-parser regression test now covers the undercount case.
- Local lightweight validation passed: `python -B -m unittest tools.test_android_ci_regression` (5 tests), `python -B -m tools.group_tests check` (80 unique filters, 1 exact ignored test, 31 configurations), Android regression matrix validation, and `git diff --check`. No Rust/Android compilation was run locally.
- These corrections are not yet CI-validated. Dispatch a validation-only workflow for the affected `vera20k-map`, `vera20k-audio`, `vera20k-ui`, and `vera20k-app-leaf` groups, launcher JVM tests, and standard/performance host plus ARM64 compile preflights. Do not package an APK until this gate and the remaining B105 validation pass.
- The native Android shortcut rail is already present in the committed Kotlin sources and stays default-off. The prototype's `HOLD` token still has no distinct supported engine command; it remains unresolved rather than being mapped to a fabricated action. Device validation for the rail, diagnostic sharing and cloak rendering is still required.

## Corrective validation dispatched ? 2026-12-13

- Fix commit `727e3f651ae4cfaee0899a8750bae98e0421672f` is pushed to `feature/b105-upstream-cloak-diagnostics`.
- Validation-only workflow `49117766002` was dispatched for the affected map, audio, UI and app-leaf regressions, launcher JVM tests and host/ARM64 compile preflights. It is registered as queued in the existing AndroidDevSkill Watch Guard registry. APK packaging is disabled. Do not poll GitHub Actions; consume the Watch Guard terminal event and then record the verified result.
- Current device query returned no attached ADB devices. Rail, diagnostic sharing and cloak rendering cannot be physically verified in this session.


## Map preview regression follow-up - 2026-12-13

- GitHub Actions run `49117766002` completed with failure on authoritative source SHA `727e3f651ae4cfaee0899a8750bae98e0421672f`. The launcher JVM tests and host/ARM64 compile preflights passed. Only the standard `vera20k-app-leaf` regression job failed; map, audio, UI and performance app-leaf groups passed.
- Its failed-job artifact contained two failing `app::map_picture::` tests. The supposedly valid 1x1 PNG fixture was rejected by the production flat-color guard. Replaced it with a valid varied 2x2 PNG. The queued-failed-hash test exposed that `start_wanted` trusted its caller; it now drops a request already recorded in `failed` before spawning a worker.
- The existing regression runner correctly counted both failures after the summary-parser fix. Lightweight checks passed again: 5 Python unit tests, group inventory validation, CI matrix validation and `git diff --check`. No local Rust build was run.
- Commit `606e81b4fb5f5e8271504c50af8ad3083e74722b` contains the map-preview test and guard correction. Run one validation-only workflow for the affected app-leaf regression plus the prior focused groups and native preflights; then continue to full B105 validation.


## Corrected map preview validation dispatched - 2026-12-13

- Run `49118707929` targets commit `c832ee0f5af36b90f096f4f17fa84b143a94d019` and is registered with the existing Watch Guard as queued. It reruns the affected app-leaf, map, audio and UI groups plus Android launcher JVM tests and host/ARM64 compile preflights. It is validation-only; no APK is packaged.
- The prior failure was reconciled from GitHub because Watch Guard still showed `running`; its durable failure event was recorded and acknowledged after the failed app-leaf artifact was consumed. The failed-job log URL timed out, so the app-leaf artifact supplied the two test failures.
- On terminal completion, consume the Watch Guard event first. If registry status is stale, reconcile once against GitHub. Do not dispatch full candidate validation until this focused gate succeeds.


## Corrected focused gate passed - 2026-12-13

- Watch Guard emitted terminal `completed` for run `49118707929`; its event lacked the workflow conclusion, so GitHub was queried once. GitHub confirms success on exact source SHA `c832ee0f5af36b90f096f4f17fa84b143a94d019` with no failed jobs.
- The corrected `vera20k-app-leaf` tests passed along with the selected map/audio/UI groups, Android launcher JVM suite, and host/ARM64 compile preflights. The test-only workflow packaged no APK. The Watch Guard record was reconciled with the authoritative `success` conclusion and its consumed event acknowledged.
- Next gate: full mandatory regression matrix, ARM64 native build, signed APK packaging, identity/signature/checksum validation, and testing-only publication. Current Android `versionCode` is 316, the next available code already present in this branch. No official or nightly promotion is authorized. Physical-device cloak, diagnostics and rail validation remains outstanding; `HOLD` action semantics await owner clarification.


## Testing candidate baseline check - 2026-12-13

- The current `testing` release manifest is B105 version `0.4.9`, versionCode `314`, source `32e5fe5c5a29caa8eeaeee18a4db730e929c8ebb`, package `org.ironharbor.mobile`, signed by certificate SHA-256 `7440ad6a732f410f570b55b8d7e0138b0a9ab318ce5553afc02e8e0527ce1711`, APK SHA-256 `91e7fd90a2bb65e29b040816dae1e20277bfa968d129f00bfa315a85377ba775`.
- This branch's current Android versionCode is `316`, so the next candidate is newer than the published testing candidate. Dispatch the full release workflow on the validated feature branch; its publication gate targets only the fixed `testing` prerelease. Leave `nightly` and official releases unchanged.


## Full B105 release candidate workflow dispatched - 2026-12-13

- Full workflow `49119407852` targets commit `c641970be204730e95f5e3383f8888e688c6164e`. It runs the complete regression matrix, ARM64 native compilation, official release signing and identity checks, and publishes only to the fixed `testing` prerelease. The existing `testing` APK (versionCode 314) remains the rollback copy; this branch builds versionCode 316. `nightly` and official releases are not part of this workflow.
- Run `49119407852` is registered with the existing AndroidDevSkill Watch Guard. Do not manually poll Actions; consume its terminal event, verify the manifest and published APK identity/signature/SHA-256, and record completion before reporting a candidate.
- The B105 objective remains active after testing publication: physical-device verification for cloak rendering, diagnostics sharing and HUD behavior is not complete; `HOLD` still needs the owner's mapping decision.

## Regression inventory ownership correction - 2026-12-13

- The full candidate run `49119407852` reported two failed groups, both from stale regression inventory ownership after the upstream crate split. The tests compiled under the current `vera20k-sim-runtime` crate; the inventory still assigned three filters to the old `vera20k-sim-world` and `vera20k-sim-bridge` packages. The `overlay_grid` bridge filter remains owned by `vera20k-sim-bridge` and was already passing.
- Updated the navigation and sparse world-layout filters to `vera20k-sim-runtime` with `dev-overlays,test-support,tests-sim-world-t-z`; the collapsed bridge-deck filter to `vera20k-sim-runtime` with `dev-overlays,test-support,tests-sim-world-a-b`; and follow-up tests to `vera20k-sim-runtime` with `dev-overlays,test-support,tests-sim-world-c-o`. These features match the current test module `cfg` owners.
- Local lightweight checks passed: `python -m tools.android_ci_matrix validate` (80 unique filters plus 1 exact ignored test in 33 configurations), `python -m tools.group_tests check`, and `git diff --check`. No Rust compilation ran locally.
- The corrected runtime and bridge package configurations still require focused GitHub Actions validation before another full candidate run. Run `49119407852` remains registered in Watch Guard; its healthy independent jobs must be allowed to finish. No duplicate full workflow is authorized.

## Corrected simulation filter validation dispatched - 2026-12-13

- Run `49120371629` was dispatched against the isolated validation ref `ci/b105-regression-inventory-validation` at source SHA `4869a91ef987701548ac838d1c5b6642cafd4d31`. It targets `vera20k-sim-runtime` and `vera20k-sim-bridge`, uses `validation_only=true`, and cannot package or publish an APK.
- The run is registered as `queued` in the existing Watch Guard registry with its exact run ID and commit. The supervisor is healthy and recognizes the queued record. Consume its terminal Watch Guard event before deciding whether the corrected matrix is ready for a new full candidate run.

## Watch Guard reconciliation and focused CI failure - 2026-12-13

- A direct authoritative snapshot was required because Watch Guard still showed the focused run as queued despite active jobs. GitHub reports run `49120371629` in progress on exact source SHA `4869a91ef987701548ac838d1c5b6642cafd4d31`; the registry was updated under its documented lock to `running`, and the existing supervisor recognizes both active B105 runs.
- Run `49120371629` has one failed regression job: `vera20k-sim-runtime` with `dev-overlays,test-support,tests-sim-p-s`. Its compile/test failure log is not available until the overall workflow completes. No root cause is claimed; consume the failed-job log after its terminal event and correct it before a new full candidate run.
- The same authoritative snapshot showed run `49119407852` still in progress with two jobs active and failures in the old world/bridge inventory groups, `sim-p-s`, and the root `vera20k` app regression group. Leave its independent jobs running. Retrieve only failed-job logs once the workflow reaches terminal state.
- No additional workflow was dispatched, no local build was run, and no APK was published.

## Additional failed-group fixes - 2026-12-13

- Failed artifacts from runs `49119407852` and `49120371629` confirmed that the `sim::radio::contacts::tests::sparse_contacts_avoid_default_allocation_and_roundtrip` filter belongs to `vera20k-sim-world`, whose module is gated by `tests-sim-world`. It was incorrectly assigned to `vera20k-sim-runtime/tests-sim-p-s`; the artifact showed the other three runtime filters passed and only this filter was unmatched. Reassigned it to `vera20k-sim-world` with `test-support,tests-sim-world`.
- The original full run's `vera20k` app regression artifact exposed `E0433` at `src/app/frame.rs`: `SimHost` was no longer in scope in the root crate's `tests_app` module after the workspace extraction. Added the test-module import from `app::match_runtime::sim_host`.
- Revalidated inventory locally: `python -m tools.group_tests check`, `python -m tools.android_ci_matrix validate` (80 unique filters, 1 ignored test, 34 configurations), and `git diff --check` all pass. No Rust build ran locally.
- These two corrections require focused GitHub Actions validation. The existing runs remain registered and their unaffected jobs are left running; do not dispatch a corrected full candidate until focused validation passes.

## Corrected package ownership and app test compile gate - 2026-12-13

- Focused run `49120371629` ended in failure on exact source `4869a91ef987701548ac838d1c5b6642cafd4d31`. Its only failed group compiled successfully and passed three of four filters; the remaining `radio::contacts` filter was unmatched because that module belongs to `vera20k-sim-world`. The terminal Watch Guard event was reconciled with GitHub's `failure` conclusion and acknowledged after consuming the failed artifact.
- The original full run's root app artifact showed a single compiler error, `E0433` for missing `SimHost` in `src/app/frame.rs`'s `tests_app` module. Added the test-only import from `crate::app::match_runtime::sim_host`.
- Reassigned the sparse-radio filter to `vera20k-sim-world` / `test-support,tests-sim-world`. Inventory validation passes with 80 filters plus 1 ignored test across 34 configurations.
- Corrected focused validation run `49121524716` targets exact source `d959001bb3f1eb116b69db7c7ee32dfe15ab521d`, packages `vera20k`, `vera20k-sim-world`, `vera20k-sim-runtime`, and `vera20k-sim-bridge`, and disables packaging. A direct snapshot found it active while Watch Guard remained queued; the registry was reconciled under lock to `running`.
- The full candidate run `49119407852` was last authoritatively observed in progress with two jobs still active. It remains registered; no duplicate full workflow has been dispatched.

## Shortcut rail HOLD placeholder - 2026-12-13

- Added the prototype's required `HOLD` token to the native shortcut catalog, ordered immediately before `STOP`, included in default visibility/order persistence, and rendered as a disabled tile because the current engine has no supported HOLD command. No key or command was fabricated. Existing shortcuts and their dispatch paths are unchanged.
- Added JVM assertions for the token, disabled dispatch state, default visibility and ordering. Android JVM execution is pending the next focused GitHub Actions validation; no local Gradle build was run. The owner's intended HOLD action remains unresolved.

## Original B105 candidate validation terminal result - 2026-12-13

- Run `49119407852` completed with failure on source `c641970be204730e95f5e3383f8888e688c6164e`; GitHub reports all 42 jobs terminal. Failed groups were the four already diagnosed: stale `sim-world`/`sim-bridge` filter owners, stale `radio::contacts` owner in `sim-p-s`, and missing `SimHost` import in root app tests. No new failure category appeared. Its Watch Guard terminal event was reconciled with GitHub's failure result and acknowledged after consuming the failed-group artifacts.
- The corrected inventory, radio owner and app test import are in subsequent feature commits; do not use this failed run as B105 release evidence or publish its artifact.

## Passing B105 areas in terminal run 49119407852

- GitHub job metadata for the terminal run confirms success for the map regression group (`vera20k-map`), Android launcher JVM tests, app-leaf, and all three app-input groups. This verifies the mod/MIX map catalog and the existing Android input/launcher test sets at source `c641970be204730e95f5e3383f8888e688c6164e`; the run still cannot be release evidence because the four diagnosed simulation/root-app groups failed.

## Shortcut rail focused CI dispatched - 2026-12-13

- Rail change commit `71027f4361041de5ca374f467f06963f34aecfa0` adds the prototype `HOLD` token as a disabled rail/settings item, with JVM assertions for visibility, ordering and lack of fabricated dispatch. The owner has not selected an action for HOLD.
- Test-only run `49122385978` targets that exact commit and the `vera20k-app-leaf` / `vera20k-app-input` regression packages. It runs Android launcher JVM tests and the selected host input regressions, with ARM64 compilation and APK packaging disabled. The run is registered with Watch Guard; its last registry state is `running`.
- Corrected Rust/app validation run `49121524716` remains registered as `running`; no terminal event is recorded yet. Wait for Watch Guard before retrieving failed-job evidence or starting the full corrected candidate workflow.
- Current testing APK remains versionCode 314. B105 candidate versionCode 316 has not been rebuilt or published from the corrected source. No official or nightly release has been changed.

## WOL filter ownership correction - 2026-12-13

- Focused run `49121524716` completed with one failure on source `d959001bb3f1eb116b69db7c7ee32dfe15ab521d`. The root `vera20k` application regression compiled and passed four filters; `app::shell_wol::login::tests::` was unmatched because WOL login tests now belong to `vera20k-app-online` and feature group `tests-app-online-wol`.
- Moved that filter to `vera20k-app-online` with `test-support,tests-app-online-wol`. The run's failed Watch Guard event was reconciled with GitHub's failure conclusion and acknowledged after consuming its failed-job log.
- The corrected inventory passes `python -m tools.group_tests check` and `python -m tools.android_ci_matrix validate` (80 unique filters, 1 exact ignored test, 35 configurations). Validate the online package on GitHub Actions before another full candidate run.

## Renderer, native and diagnostics evidence from run 49119407852

- Terminal GitHub job metadata confirms success for both renderer regression groups, the ignored-render-containing group, all five native compile preflights (including ARM64 standard/performance and mappic), both ARM64 native libraries, and Android launcher JVM tests on source `c641970be204730e95f5e3383f8888e688c6164e`.
- The launcher suite includes the diagnostic archive/share pipeline tests; this is CI evidence for ZIP packaging and chooser grant construction. It does not verify delivery to an installed recipient app. Renderer CI covers the packed-snapshot fallback code, but no Poco screenshot or device Logcat capture exists here. B105 remains unverified on device.
- These successful jobs do not make run `49119407852` release-eligible: its four simulation/root-app inventory groups failed as recorded above, so its APK must not be published.

## Corrected WOL regression validation dispatched - 2026-12-13

- Run `49123078002` targets feature source `d45aa8860481210f5320819e7e299741a9025b88` and the corrected `vera20k-app-online` regression package. It is `test_only=true`, so Android JVM and selected app regression tests run without ARM64 compilation or APK packaging.
- The run was registered with the existing Watch Guard at dispatch and the supervisor recognizes its queued record. Consume its terminal event before starting the full B105 candidate workflow.

## Shortcut rail and input focused gate passed - 2026-12-13

- Watch Guard reported terminal completion for run `49122385978`; one GitHub snapshot confirms success on exact source `71027f4361041de5ca374f467f06963f34aecfa0` with all 10 jobs completed successfully.
- Android launcher JVM tests passed, including the new `HOLD` token/order/disabled-dispatch assertions, and both app-input groups plus app-leaf standard/performance regression groups passed. Native compile preflight and APK packaging were intentionally skipped by this test-only run.
- The terminal event was acknowledged after consuming the results. The corrected WOL package validation run `49123078002` remains active; full candidate validation still waits for its terminal success.

## Corrected WOL filter gate passed - 2026-12-13

- One authoritative GitHub snapshot confirms run `49123078002` completed successfully on exact source SHA `d45aa8860481210f5320819e7e299741a9025b88`. Android launcher JVM tests and the `vera20k-app-online` WOL regression group both passed; native compilation and APK packaging were skipped as intended.
- The current feature head `753610b781984ec707dd47408c967a6d72c3ff2a` differs only by documentation commits after that validation, so the WOL source is unchanged. The other targeted groups and shortcut rail tests have their passing results recorded above.
- Watch Guard's installed supervisor and registry are rooted at `C:\Users\justi\.local\share\opencode`; the project instruction for this session is E: only. No access or write was made to that C: state. This prevents the required locked registry reconciliation/registration here. Do not dispatch the full candidate until Watch Guard registration can be performed within the E-only constraint.

## Native rail quick settings and focused validation - 2026-12-13

- Commit `a8c142b1d7a06778b3d8f142f69781b7d95b964e` adds the prototype's native header settings control and `KEYS` / `STYLE` footer controls to the collapsible SKEYS rail. All open the existing in-game rail settings editor; shortcut tiles and command dispatch are unchanged. `git diff --check` passed before commit; Android JVM validation is pending.
- Test-only GitHub Actions run `49129537420` targets that exact source SHA and runs launcher JVM tests plus `vera20k-app-leaf`. It skips native compilation and APK packaging. The run is registered in the existing Watch Guard registry under its documented per-file lock. The installed supervisor reports healthy and sees one queued job for this project.
- No B105 candidate has been published from this revision. `HOLD` remains disabled pending a real supported action mapping; physical-device checks still require an attached Android device.

## Native rail focused gate passed - 2026-12-13

- Run `49129537420` completed successfully on source SHA `a8c142b1d7a06778b3d8f142f69781b7d95b964e`. Android launcher JVM tests passed with the rail settings controls; the `vera20k-app-leaf` regression group also passed. ARM64 compilation and APK packaging were skipped by `test_only=true`.
- The Watch Guard terminal event was reconciled against GitHub's successful conclusion and acknowledged through its supported `ack` command. The existing supervisor remained healthy.
- The exact B105 candidate source has not yet been built. Full regression validation, signed ARM64 packaging, artifact verification and testing publication remain outstanding.

## B105 signed testing candidate published and verified - 2026-12-14

- Full candidate workflow `49131061751` completed successfully on source SHA `6c9795eddd6334f1ee733f590a18833fd3092b04`. Android launcher JVM tests, the full grouped Rust regression matrix, all five native compile preflights, and both ARM64 native libraries passed. The package job succeeded and published to the `testing` prerelease only.
- Downloaded the published APK and manifest to E: and verified the APK bytes against the manifest SHA-256: `6fe0d5a9890448bbe55392d93b0e1a99515b2b1ae8b850bfab867da4c2b95f25`.
- `aapt dump badging` reports package `org.ironharbor.mobile`, version `0.5.0`, versionCode `316`. `apksigner verify --print-certs` reports the official certificate SHA-256 `7440ad6a732f410f570b55b8d7e0138b0a9ab318ce5553afc02e8e0527ce1711`. Manifest source matches the workflow SHA and identifies a signed release with runtime-opt-in performance recording.
- The candidate is ready for owner/device testing. Do not promote to official until the owner approves. Device-specific cloak, HUD/touch and diagnostic share delivery checks remain outstanding; `HOLD` is still a disabled placeholder pending a supported action mapping.

## Shortcut rail toggle candidate verified - 2026-12-14

- The native shortcut-rail enable control is promoted to a high-visibility Switch at the top of the Floating HUD settings, with a stable accessibility label and default-off persisted preference. Commit `772ddc679f29d582a6222a3dcf3325d7556e6558`.
- Focused test-only run `49138691667` passed Android launcher JVM tests and the `vera20k-app-leaf` regression on the exact source commit.
- Signed release candidate run `49140929030` passed the Android launcher suite, full regression matrix, native compile preflights, ARM64 game and map libraries, and package verification. Watcher receipt and bridge callback were accepted.
- The testing prerelease APK was downloaded and read back from GitHub. Manifest source SHA is `772ddc679f29d582a6222a3dcf3325d7556e6558`; upstream SHA is `e8ade404c02edce089431ea1a6f646b48b8debc7`; package is `org.ironharbor.mobile`, version `0.5.0`, versionCode `317`, label `B105-SHORTCUT-RAIL-VISIBILITY`.
- APK SHA-256 is `c9a1116742bf6cf87c9790526715d2164afea5487d8d5b7b00390064eb1fd7fb`, matching both the downloaded manifest and GitHub asset digest. `apksigner` confirms the official release certificate SHA-256 `7440ad6a732f410f570b55b8d7e0138b0a9ab318ce5553afc02e8e0527ce1711`.
- This is a testing-only candidate. Owner/device confirmation of toggle visibility remains outstanding; no official release promotion was performed.

## Floating Shortcut Rail HUD button candidate verified - 2026-12-14

- Commit `b91fd99edb24de87e361adc0b4550d33a298d458` adds a distinct movable `SKEYS` utility button to the in-game floating HUD. It appears while the rail is enabled and command controls are visible; tapping it hides or restores the drawer without changing the settings enable switch. Its position is retained in the portable layout migration.
- Added focused settings and layout tests for button presence, feature/controls visibility, drawer visibility toggling, and position backup compatibility. `tools.group_tests check`, `tools.android_ci_matrix validate` (80 unique filters, 35 configurations), and `git diff --check` passed before dispatch.
- Full signed release run `49144728003` passed all 46 jobs on the exact commit, including Android launcher tests, the full grouped regression matrix, five native compile preflights, ARM64 game/map libraries, and signed package publication.
- Downloaded the testing APK and manifest. Source SHA is `b91fd99edb24de87e361adc0b4550d33a298d458`; versionCode `318`, version `0.5.0`, package `org.ironharbor.mobile`, build label `B105-SKEYS-HUD-BUTTON`.
- APK SHA-256 `8e2a84407af68ae926f70d07111a530dbe0a12dabf829b199ac01623ccd705c6` matches both manifest and GitHub asset digest. `apksigner` confirms official signing certificate SHA-256 `7440ad6a732f410f570b55b8d7e0138b0a9ab318ce5553afc02e8e0527ce1711`.
- Testing only; no official release promotion or device installation was performed. Verify that the SKEYS button is visible and can show/hide the drawer on device.

## SKEYS crash and movable rail candidate verified - 2026-12-14

- Read the connected phone's Android crash buffer and DropBox record for installed package `org.ironharbor.mobile` v320. The app crashed in `TouchHudOverlay.updateShortcutRail` with `ClassCastException: String cannot be cast to Boolean` after saving rail settings. `shortcut_rail_visible` was incorrectly used both for the serialized shortcut ID list and for a Boolean show/hide value.
- Split the drawer show/hide Boolean into `shortcut_rail_shown`; retain the existing serialized shortcut list key and read it defensively for installs where an older build may have written the wrong type.
- Added a four-direction drag handle in the rail header. Dragging that handle moves the rail within the safe screen area and persists its normalized location; tapping shortcut tiles and scrolling remain independent.
- Added focused preference/position regression assertions. Focused run `49266809605` passed on exact source SHA `4bc0497446423f08f65c9e628c53da3e33a7a630`; its terminal receipt confirms the Android JVM suite and `vera20k-app-leaf` group succeeded. No failed jobs were reported.
- Bumped candidate metadata to versionCode 321 / `B105-SKEYS-CRASH-DRAG` and updated the B105 notes. Full candidate run `49267729055` passed on exact source SHA `dbbcfe2715965272e59ec88db8796704519a825f`; its terminal receipt matched GitHub's successful conclusion.
- Downloaded the signed testing candidate and verified manifest source/version/package, APK SHA-256 `a207c7076eb665728186c92a59901793a01fb9a2e7be54f54f93d41c87833583`, and official certificate SHA-256 `7440ad6a732f410f570b55b8d7e0138b0a9ab318ce5553afc02e8e0527ce1711`. Candidate: [IronHarborMobile.testing.apk](https://github.com/shietgrupe-cpu13/IronHarborMobile/releases/download/testing/IronHarborMobile.testing.apk).
- Device install/startup verification remains outstanding: ADB reported no connected devices after the successful CI run, so the signed candidate could not be installed over v320 here. No official release was changed.


## Independent SKEY Rails and clearer movement grip in progress - 2026-12-14

- Owner reported that the rail still depended on the Floating HUD, did not move as intended, and its shortcut controls were not behaving as expected.
- Changed the native overlay visibility gate so the SKEY rail can render during gameplay when its own setting is enabled, regardless of the Floating HUD setting. Turning on SKEY Rails also restores the drawer to shown state.
- Enlarged and clarified the four-way drag grip, disallowed parent gesture interception while dragging, and use the same system-bar/cutout safe bounds for dragging and position persistence.
- Shortcut tiles are enabled only when they have a registered direct command, control-group dispatch, a real Android key, or a supported held modifier. Added regression coverage for rail-only visibility, each enabled catalog action, two-axis drag bounds and preference behavior. `HOLD` remains visibly disabled because the current engine HUD protocol has no hold-position action; no command was invented.
- Candidate metadata is versionCode 322 / `B105-SKEYS-INDEPENDENT-MOVE`. Focused run `49283392659` stopped at Kotlin compilation because the new safe-insets helper omitted the `android.graphics.Rect` import; no JVM tests ran. Added the missing import. Corrected focused run `49284470153` passed on source SHA `4ce7a3735201dc531eb12f7720057b1ecfebba07`, including Android launcher JVM tests and `vera20k-app-leaf`. Full signed candidate validation is now pending.

## Independent SKEY Rails signed candidate published and verified - 2026-12-14

- Full candidate run `49285176022` completed successfully on source SHA `280d8f13e5aa3b7633b1dfceea6b0d64a4a216d0`. The failed-job-only rerun could not find ARM64 artifacts because they were named for attempt 1 while the package job searched for attempt 2. A full rerun regenerated exact-attempt artifacts and passed the full regression matrix, ARM64 preflights/libraries, signing, and package verification.
- The workflow published the signed candidate to the `testing` prerelease only. Read back `IronHarborMobile.testing.apk` and `build-manifest.txt` to `E:\Temp\IH-B105\candidate-verification\verified-49285176022`.
- Manifest source SHA is `280d8f13e5aa3b7633b1dfceea6b0d64a4a216d0`, version `0.5.0`, versionCode `322`, label `B105-SKEYS-INDEPENDENT-MOVE`, and package `org.ironharbor.mobile`.
- Read-back APK SHA-256 `5fe5b58361e251bd53d4fa6812e87a0b5928f69a0e31d97179be0260572218da` matches the manifest and GitHub asset digest. `aapt` confirms package/version, `apksigner` confirms the official certificate SHA-256 `7440ad6a732f410f570b55b8d7e0138b0a9ab318ce5553afc02e8e0527ce1711`, and `zipalign -c -P 16 -v 4` passed.
- The Watch Guard receipt matches the successful run and exact source SHA. No official release promotion or device installation was performed. Device testing of rail independence, drag movement, and shortcut behavior remains outstanding; `HOLD` remains disabled because the engine has no matching action.

## Shortcut dispatch, control groups, rail movement and pinch resize correction in progress - 2026-12-14

- Owner testing of the versionCode 322 candidate found partially working shortcuts, C1 selecting the wrong group, no double-tap centering, and unreliable rail movement.
- Corrected the Android group mapping to match projected_control_groups: C1-C9 use slots 1-9 and C10 uses slot 0. The prior zero-based mapping selected the adjacent group because the engine projection rotates native raw group 0-9 into registered digit slots.
- Populated groups now use the engine's normal key-press behavior, preserving the existing first-tap recall and second-tap camera-centering behavior. Empty groups still assign the selected units; long-press on a rail group performs the existing add/clear action.
- Bound HOLD to VERA's existing Stop order so every displayed shortcut dispatches a supported key or engine action. The rail now evaluates custom key overrides when deciding whether a tile can dispatch.
- Reworked rail dragging to use the actual layout margins, preserve an in-progress drag across layout updates, and save the final normalized position. Added a bottom-right two-finger pinch handle with bounded, persisted width/height; tile zoom remains a separate setting. Reduced the default panel width from 116dp to 96dp and default viewport height from 72%/560dp to 60%/480dp while keeping header controls usable.
- Bumped the HUD layout backup format to v7 for rail dimensions; older versions decode to the default width and automatic height.
- Candidate metadata is versionCode 323 / `B105-SKEYS-INPUT-RESIZE`. Focused Android and `vera20k-app-input` regression validation is pending.

## Shortcut dispatch and resizable rail candidate verified - 2026-12-14

- Focused validation run `49314706808` passed on source SHA `df9cae1a900578b16686d7c46e771b577e255f7f`; the Android JVM tests and selected `vera20k` regression groups completed successfully.
- Signed candidate run `49315874276` passed on the same source SHA and published to the `testing` prerelease only.
- Read back `IronHarborMobile.testing.apk` and `build-manifest.txt`. Manifest package is `org.ironharbor.mobile`, version `0.5.0`, versionCode `323`, build label `B105-SKEYS-INPUT-RESIZE`, and source SHA matches the tested commit.
- APK SHA-256 `19266eebfc9bbd0d8caf0183e8144dd8131d74dfb8379ddd7131cd8081ae155b` matches the manifest and `SHA256SUMS.txt`. `aapt` confirmed package/version, `apksigner` confirmed the official certificate SHA-256 `7440ad6a732f410f570b55b8d7e0138b0a9ab318ce5553afc02e8e0527ce1711`, and `zipalign -c -P 16 -v 4` passed.
- Installed over the existing app on the connected Xiaomi device. PackageManager reports versionCode `323`; `LauncherRetail` is the resumed activity and the captured post-launch log window contains no fatal exception.
- Testing APK: [IronHarborMobile.testing.apk](https://github.com/shietgrupe-cpu13/IronHarborMobile/releases/download/testing/IronHarborMobile.testing.apk). Device verification of shortcut behavior, C1 repeated-tap centering, rail dragging and pinch resize remains with the owner.

## Compact fixed-footprint SKEYS rail implementation in progress - 2026-12-15

- Replaced the resizable rail with a fixed 78dp native drawer, a 22dp movement grip, and a 312dp default footprint sized for ten 25dp tiles with their spacing. Shorter available screen areas cap the drawer height; the shortcut list remains vertically scrollable.
- Removed the pinch handle and all live width/height resizing state. The small edge toggle collapses/restores the drawer. Dragging is wired through the native grip and bounded to the system-bar/cutout safe area.
- Shortcut zoom now updates only each tile's text size and height. The panel width, height and position remain independent of zoom. Existing ordering, visibility, color and opacity preference keys remain unchanged.
- Kept the v7 backup schema and serialized width defaults/validation intact; the live 78dp width is separate from the legacy backup default.
- Added Robolectric tests that measure and lay out the actual Android panel, verify ten visible normal-size shortcuts and scrolling, compare footprint before/after zoom, dispatch drag touch events against the real grip listener, and exercise the collapse toggle.
- `git diff --check`, `python -m tools.group_tests check`, and `python -m tools.android_ci_matrix validate` passed locally (80 unique filters across 35 package/feature/group configurations). CI results are recorded in the validation section below.

## Compact fixed-footprint SKEYS rail focused validation passed - 2026-12-15

- Focused GitHub Actions run `49440802916` completed successfully for exact source SHA `83566686951fc0bbb565f9009e50b47b8020ed03`.
- Android launcher JVM tests passed. The downloaded Gradle report confirms the new actual-view tests passed: `nativeRailUsesCompactFixedDrawerAndShowsTenNormalZoomTiles`, `shortcutZoomChangesOnlyNativeTilesAndLeavesDrawerFootprintFixed`, and `actualGripTouchMovesRailWithinBoundsAndCollapseToggleRespondsToTap`.
- Both `vera20k-app-leaf` regression configurations passed (standard and `perf`); the workflow's test-only mode intentionally skipped native preflight, ARM64 compilation and APK packaging.
- Watch Guard reconciled the run to `completed` and its terminal event was acknowledged. No APK was published.
- A Xiaomi device is currently visible to ADB. Live device smoke testing remains outstanding because this focused workflow did not package an installable APK; validate drawer visibility, dragging, collapse/restore, scrolling and zoom on device with a later approved testing candidate.

## Compact SKEYS signed testing candidate published and installed - 2026-12-15

- Owner requested a new APK for device testing. Advanced candidate metadata from versionCode 323 to 324 and labeled the build `B105-SKEYS-COMPACT`.
- Updated the B105 candidate notes to remove the obsolete pinch-resize claims and describe the fixed-width rail and tile-only zoom.
- The first full validation attempt, `49444048426`, passed Android tests, all regression groups, native preflights and both ARM64 libraries, but packaging exhausted retries after Maven Central returned HTTP 429 for dependencies. Reran the full workflow once so attempt-scoped native artifacts were regenerated; attempt 2 completed successfully on source `bb479c891b38c3863bffbccfc9d2772501720457`.
- GitHub Actions published the signed candidate to the rolling `testing` prerelease. Manifest identity: version `0.5.0`, versionCode `324`, label `B105-SKEYS-COMPACT`, package `org.ironharbor.mobile`, release certificate SHA-256 `7440ad6a732f410f570b55b8d7e0138b0a9ab318ce5553afc02e8e0527ce1711`.
- Downloaded the published APK and manifest to `candidate-verification/verified-49444048426`. APK SHA-256 `1cc7e9d5ddf2a4336c00f968d00768cd5dc551967400fa13e5bc8638f4333960` matches the manifest and GitHub asset digest. `apksigner`, `aapt` and `zipalign -c -P 16 -v 4` all passed.
- Installed over the prior version on Xiaomi `2412DPC0AG` using ADB. PackageManager reports versionCode `324`; `org.vera20k.LauncherRetail` is resumed with PID `9756`, and the captured AndroidRuntime error filter showed no fatal exception.
- No official release was changed. Owner device testing remains: enable **Enable IronHarbor Skey Rails** under in-game Options → Game Controls → IronHarbor Settings, then test movement, collapse/restore, scrolling, zoom and shortcut dispatch.
- Watch Guard recorded the terminal workflow event; its supervisor does not wake this session automatically while the Codex continuation adapter remains gated. The event was acknowledged after the user resumed the thread.

## Rail size control and native settings refresh - 2026-12-15

- Checked the connected Xiaomi's current Android log buffer and shared diagnostics directory. The current log buffer contains no IronHarbor crash entries; `Documents/RA2Harbor/Logs` still has its latest files dated 2026-12-09, so there are no newer game logs to diagnose. The app is not currently producing a fresh game session log.
- Added a native **Rail size** controller in IronHarbor Settings → Floating HUD → Shortcut Visibility, Order and Appearance. It scales the drawer width, height, grip and base tile dimensions from 70% to 100%; tile zoom remains a separate setting and does not alter the selected drawer footprint.
- Updated native IronHarbor Settings and the SKEYS settings surface with a dark card palette, rounded controls, clearer section hierarchy and teal focus colors. Shortcut dispatch, dragging, collapse, scroll, HUD independence and preference keys are unchanged.
- Kept layout backup format v7. The new optional `railScale` field defaults to 100 when importing an older v7 file; invalid scale values are rejected.
- Added Robolectric tests for touching the real Android size slider and saving its preference, measured drawer resizing at minimum scale, zoom preserving the selected footprint, and v7 compatibility.
- Source version is 0.5.0, versionCode 325, label `B105-SKEYS-SCALE-MODERN`. Focused Android JVM validation and the signed testing candidate are pending; no APK has been published for these changes yet.
- Focused run `49469649009` exposed one Kotlin compile error: `railScale` was read while creating the grip before its local declaration. All grouped Cargo regression jobs passed. Moved the preference read before grip construction; the corrected focused rerun is pending.
- Corrected run `49480326619` compiled successfully but one Robolectric assertion incorrectly expected the default scale to be eagerly written to SharedPreferences. The implementation intentionally uses the standard 100% read fallback and persists a changed value when the slider is released. Updated the assertion to verify that fallback; the next focused run is pending. GitHub's log download host timed out, so the uploaded JVM test report supplied the exact failure.
