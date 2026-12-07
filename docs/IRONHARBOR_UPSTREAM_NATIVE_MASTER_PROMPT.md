# IronHarborMobile — Upstream-Native Android Master Prompt

**Purpose:** Authoritative execution prompt for Gemini Orchestrator  
**Repository:** `shietgrupe-cpu13/IronHarborMobile`  
**Upstream:** `YuriPlanet/vera20k`  
**Document status:** Owner-approved project direction and implementation scope  
**Research snapshot:** 2026-12-07

> Read this entire document before making changes. This is an execution assignment, not a request for another plan. Research the current source, create an isolated upstream-based candidate, implement the approved scope, run CI, investigate failures, and leave a precise handoff. Do not claim work is complete without evidence.

---

## 0. Highest-priority owner decisions

These requirements are authoritative. Do not reinterpret them or revert to older migration instructions.

1. **No separate IronHarbor launcher UI.** The app should open into the native VERA20K game interface. Keep the Android activity and integration code required to start the engine; remove/omit the separate custom launcher experience from this candidate.
2. **Keep the existing IronHarbor touch gesture behavior.** Camera panning remains swipe-based, as it is now. Preserve the actual existing IronHarbor gesture semantics, including selection, orders, pinch/zoom and other supported gestures after auditing their source. Do not replace them with a joystick, a new two-finger camera-pan design, or a redesigned input scheme.
3. **Keep the floating IronHarbor HUD buttons**, but make their layout and bindings editable from inside the game's settings. Changes must apply in real time and persist.
4. **Put IronHarbor-specific settings under the existing VERA20K Experimental settings category.** Add one clearly named entry, **IronHarbor Settings**, which opens a dedicated child/settings page. Do not scatter new controls throughout upstream pages or duplicate upstream options.
5. **Preserve upstream settings and controls.** Existing Experimental settings, Extensions settings, native keyboard editor, native interface layout editor, native mod manager and other upstream functions must continue to work.
6. **One shared-data folder and a separate game-files folder.** Keep `Documents/RA2Harbor/` as IronHarbor's persistent shared-data directory. The actual RA2/YR game files are in a separately selected GameRoot, which may be in Downloads or any other user-selected location. These are two different directories.
7. **Read the existing game files directly.** Do not import, copy, duplicate, move or extract the user's base RA2/YR installation into RA2Harbor or app-private storage. Do not require a game-file import wizard.
8. **Dedicated in-game diagnostics.** Provide Save Full Diagnostics ZIP and Share Full Diagnostics ZIP actions. Both must use the same complete archive collector. A crash must be recorded and surfaced through a recovery dialog, immediately only if the Android host survives, otherwise on the next app launch.
9. **Preserve the user's existing installations and data.** No forced migration, destructive cleanup, uninstall requirement, force-push, or overwrite of user game files.
10. **Do not merge into `main`, `android-new`, or publish a release without the owner's explicit approval.** Work on a new isolated candidate branch.

If older documents, comments, branches or previous prompts conflict with these requirements, this document wins for this migration. In particular, the older migration handoff that says to preserve the separate IronHarbor launcher is superseded.

---

## 1. Repository and baseline facts

Refresh all refs before implementation; the following are research snapshots, not permission to use stale source:

- Upstream repository: https://github.com/YuriPlanet/vera20k
- Upstream main observed at research time: `168107d045f947c6b17b7ebb356c432245c8be49`
- IronHarbor repository: https://github.com/shietgrupe-cpu13/IronHarborMobile
- Existing protected branch `android-new` observed at: `490c4e149c2d10ec97962ec14d42ea9a55895b73`
- B95 branch `feature/b95-upstream-perf-redesign` observed at: `58a93c0e3556591665cc398d3aa7c42e871d273d`
- Existing previous handoff: `docs/IRONHARBOR_UPSTREAM_MIGRATION_HANDOFF.md` (now superseded by this master prompt).

At execution start:
1. Fetch upstream and fork remotes.
2. Record the exact current upstream main SHA and the fork branch SHAs.
3. Inspect the current repository tree and all applicable `AGENTS.md` files before editing.
4. Verify whether the observed upstream source paths and APIs have changed.
5. Pin the candidate to one exact upstream commit and record it in the migration ledger.

Do not assume the research snapshot is still the newest upstream commit. Use the latest upstream main available when the work begins, unless a concrete compatibility or regression finding justifies a different pinned commit.

---

## 2. Mandatory source reading and research

Read, do not merely grep, the relevant source and documentation on both sides.

### Upstream VERA20K

Start with:

- `AGENTS.md`
- `README.md` and contribution/licensing guidance
- `docs/en/android.md`
- `docs/en/menu-reference.md`
- `docs/en/modding.md`
- `docs/en/ini-roots.md`
- `docs/en/ini-directives.md`
- relevant Ares, Phobos, NPatch and VeraX documentation
- Android Gradle modules, manifests, JNI packaging and workflows

Research these implementation areas at the pinned upstream SHA:

- `src/ui/main_menu_dialogs/options/shell/launcher_pages.rs` — Experimental page and existing controls
- `src/ui/main_menu_dialogs/options.rs` — options categories, settings and layout/coordinate transforms
- `src/app/input/touch.rs` — native gesture state machine
- `src/app/input/hotkeys/catalog.rs` and related hotkey modules — registered game commands and key bindings
- `src/app/diagnostics/perf_recorder.rs` — performance CSV recorder
- `src/audio/custom_music.rs` — custom music discovery and configuration
- `src/util/android_ime.rs` — Android soft keyboard and text input bridge
- `android/vera-activity/src/main/java/org/vera20k/GameHud.kt` — HUD interfaces and factory
- `android/vera-activity/src/main/java/org/vera20k/TouchHud.kt`
- `android/vera-activity/src/main/java/org/vera20k/VeraActivity.kt`
- `android/vera-activity/src/main/java/org/vera20k/HudCamera.kt`
- `android/vera-activity/src/main/java/org/vera20k/AssetImportJob.kt`
- `android/vera-activity/src/main/java/org/vera20k/MapPictureService.kt`
- Android storage, activity lifecycle, crash handling, logging, renderer initialization and file-system adapters.

### IronHarbor fork

Audit the latest B95 branch and `android-new` branch, plus relevant feature branches and their histories. Find the real implementation and tests; do not rely on old reports or file names alone.

Specifically locate and inspect:

- Current Android app/activity integration and native library packaging.
- Existing touch gesture handling and camera swipe/pan behavior.
- Floating HUD buttons, action dispatch, visibility, positions, sizing and persistence.
- Any existing touch-layout editor and key-binding implementation.
- Android IME behavior, focus handling, text entry and manual keyboard access.
- Existing Experimental/options integration, if any.
- `SharedDataStorage`, SAF folder selection, persisted URI grants and storage-path handling.
- The current `Documents/RA2Harbor/` shared-data layout.
- GameRoot selection and how the Rust engine receives the selected game files.
- Mod discovery, mod profile switching, MIX archive ordering, loose-file overlays and case handling.
- Map discovery, map catalog and preview service.
- BGM/music discovery and playback.
- INI profile selection and configuration generation.
- Renderer selection, RendererCrashGuard, Vulkan/OpenGL ES fallback and diagnostics.
- Resolution scaling and touch-coordinate transforms.
- Startup/session diagnostics, engine logs, Android logcat capture, crash markers, ZIP collection and performance CSV export.
- Build workflows, versioning, app ID, signing and release compliance.

Produce a source map with file paths, current behavior, upstream equivalent, tests and proposed disposition before broad implementation. Do not copy entire old fork files blindly.

---

## 3. Git and workspace strategy

### Required candidate branch

Create a new branch named:

`feature/android-upstream-native`

The branch must start from the freshly fetched, reviewed upstream VERA20K main commit, not from B95 or the old `android-new` branch. Push the candidate branch to the user's fork `shietgrupe-cpu13/IronHarborMobile`.

Use the upstream repository as a remote and the user's fork as origin. Confirm that pushes target the user's fork, never YuriPlanet's upstream.

### Protected refs

Do not rewrite, delete, force-push or repurpose:

- `main`
- `android-new`
- `feature/b95-upstream-perf-redesign`
- Existing backup, release or integration branches.

Do not cherry-pick every fork-only commit. Reconcile changes by behavior and evidence. Classify each relevant fork change as:
- already present upstream;
- ported/adapted;
- retained unchanged;
- superseded with evidence;
- intentionally excluded with reason;
- unresolved.

Preserve attribution and license obligations. Never copy retail game assets into GitHub.

### Workspace and builds

- Use drive E: for local clones, worktrees, temporary files and project caches.
- Inspect actual Git status and active worktrees before mutation.
- Do not modify another agent's worktree, process or branch.
- Prefer GitHub Actions for heavy Android ARM64 builds, full regression suites and APK packaging.
- Reuse safe CI caches; do not launch duplicate expensive builds.
- Keep incremental, reviewable commits.
- No force pushes, destructive resets, blanket conflict resolution or unexplained file deletion.

---

## 4. Target architecture: upstream game, thin IronHarbor Android layer

The final app must open into the original VERA20K game interface. There is no separate IronHarbor launcher, Fleet Command Hub or duplicate mod-selection shell.

Keep only the Android application entry point and integration code required to launch and host VERA20K. Do not remove required Android activities, services, providers or lifecycle components merely because the separate launcher UI is removed.

Use upstream's modular Android architecture where it is appropriate and compatible. Keep the IronHarbor-specific layer small and isolated:
- Android storage and GameRoot integration;
- IronHarbor touch gesture behavior;
- configurable floating HUD;
- key/action bindings;
- keyboard/IME integration;
- renderer recovery and Android resolution fixes;
- diagnostics collection, crash recovery and export;
- compatibility glue for existing user data and supported mod workflows.

Do not fork or duplicate an upstream subsystem when a stable upstream API already provides the needed behavior. Do not force upstream behavior where it conflicts with an explicit IronHarbor requirement.

---

## 5. Settings placement: Experimental → IronHarbor Settings

The latest inspected upstream source contains an existing `Category::Experimental` in `src/ui/main_menu_dialogs/options/shell/launcher_pages.rs`. The menu-reference document may lag behind source; verify the current implementation.

Keep all existing VERA20K Experimental controls exactly as upstream implements them. At the research snapshot these include:
- Smooth Sidebar
- Smooth Online Menus
- Show String Keys
- Performance Stats
- Android RA2 Mode where compiled
- Wide Main Menu
- Skip Intro
- VERA Icon
- HD Map Previews where available
- High Refresh Rate in Battle where available
- Check for Updates where available

Do not duplicate or replace upstream Extensions controls such as Ares, Kratos, NPatch, Phobos, Original AI, Touch Controls or HD artwork.

Add one navigation entry only: **IronHarbor Settings**. It opens a dedicated child page or sub-page containing IronHarbor-specific Android enhancements. Avoid placing many new toggles directly into the existing Experimental page.

Where the same options UI is available from the in-game pause/settings flow, make this same IronHarbor Settings page reachable there too. Reuse one page and one settings state; do not create separate main-menu and in-game copies. If the current in-game route does not expose Experimental, inspect the correct route and add a minimal navigation path to the same page without altering unrelated upstream navigation.

Proposed IronHarbor child sections:
1. Touch Gestures
2. Floating HUD Layout
3. Key Bindings
4. Keyboard
5. Android Graphics
6. Game Directory and Shared Storage
7. Content Compatibility / utilities only where upstream does not already provide the feature
8. Diagnostics
9. About / build and upstream revision

Do not duplicate native Mods, Keyboard, Audio, Display, UI Layout or Extensions pages. Link to or reuse them where appropriate.

---

## 6. Storage contract — two independent directories

This distinction is mandatory and must be reflected in code, documentation, tests and UI.

### A. SharedDataRoot: Documents/RA2Harbor

Keep the existing public shared-data directory at:

`Documents/RA2Harbor/`

This is IronHarbor's persistent shared-data and support directory. It is not the base game installation.

Retain compatible existing contents and paths. The intended organization includes, where supported by the existing implementation:

- `Settings/` — IronHarbor-only settings
- `Controls/` — touch layouts and IronHarbor HUD bindings
- `Profiles/` — IronHarbor profile metadata and user-selected INI profile references
- `Mods/` — shared mod content where the current loader uses this location
- `Maps/` — user maps where the current loader uses this location
- `musics/` — custom music and music.ini where supported
- `Saved Games/` — saves if compatible with upstream save paths
- `MapPreviews/` — generated map previews/cache if compatible
- `logs/` — exported or user-accessible logs
- `perf/` — performance CSVs
- `Diagnostics/` — complete diagnostics ZIPs and summaries

Do not force-move files that already live in GameRoot or another supported mod location. Preserve current path precedence and backward compatibility. If migration is useful, make it opt-in, reversible and documented.

### B. GameRoot: player-selected existing game installation

GameRoot is a separate folder selected by the player using Android's folder picker. It may be in Downloads, another shared-storage directory, an SD card or another accessible location.

Requirements:
- Select an existing RA2/YR game-files directory.
- Read the original game files directly from that location.
- No base-game import wizard.
- No copying or extracting the game into RA2Harbor.
- No duplicate Game/ folder under RA2Harbor.
- No automatic relocation of the player's files.
- Remember the selected folder across process restarts and app updates.
- Persist Android Storage Access Framework read/write URI permissions as needed.
- Provide Change Game Directory in IronHarbor Settings.
- Validate required files without modifying them.
- If permission is revoked or the folder disappears, explain the problem and ask the player to reselect the existing folder. Do not silently choose another path.

Do not assume a SAF tree URI is a normal POSIX path. Verify how the current Rust asset loader opens files. If it requires filesystem paths, implement a correct SAF-compatible access layer or a verified provider-backed adapter. Do not fake a path and do not fall back to copying the full game into private storage. If a required engine API cannot read the selected folder without copying, stop that specific integration, document the concrete technical blocker and propose a no-copy solution before changing the storage contract.

### C. Keep the two roots independent

Persist SharedDataRoot and GameRoot separately. Changing GameRoot must never reset, move or delete SharedDataRoot. Losing access to GameRoot must not prevent opening the app, reading existing diagnostics or sharing crash logs.

Use clear internal names such as `sharedDataRoot` and `gameRoot`; do not use one ambiguous `gameDir` variable for both.

---

## 7. Mod, map, music and INI compatibility

Prefer native VERA20K systems. Port only missing Android compatibility behavior.

### Mods and archives
- Preserve the upstream Mods page and loader.
- Audit existing IronHarbor mod catalog behavior before changing it.
- Preserve existing supported mod directories, ZIP/folder mod installation, selection, activation, validation and profile behavior.
- Preserve MIX archive ordering, loose-file overrides, case-insensitive lookup behavior where required by Android, extension activation and mod-specific maps.
- Support the user's existing installations without duplicating large mod trees.
- Test at minimum Vanilla YR, RA2 20XX and Mental Omega 3.3.0 when the corresponding lawful game/mod files are available.
- Investigate the known RA2 20XX missing-cameo problem separately. Compare PC and Android using the same mod revision and engine revision where possible. Inspect cameo/AltCameo resolution, SHP/PCX decoding, MIX precedence, case handling and atlas insertion. Do not claim that a large atlas entry count proves every cameo resolves.

### Maps
- Reuse native map discovery, catalogs and preview systems.
- Preserve existing map formats and map-specific mod rules as supported by source.
- Provide Android file-picker access only for importing user maps/mods when the feature is actually needed; this is not base-game importing.
- Preserve map previews and fix the helper's temporary request/lock lifecycle if reproduced.
- Do not break MPModes/PKT or other native map catalog behavior.

### Music
At the research snapshot, upstream `src/audio/custom_music.rs` loads custom tracks from the writable profile's `musics/` folder and reads `musics/music.ini`. The inspected implementation accepts WAV, AUD and Opus. Do not advertise MP3 unless source proves support.
- Reuse upstream playback and playlist logic.
- Retain the existing IronHarbor music location compatibility where required.
- Provide safe Android file access and settings without creating a second audio engine.
- Preserve music.ini behavior and do not silently overwrite it.

### INI profiles
Use upstream's existing INI-root/profile selection. At the research snapshot, `yr`, `auto` and `custom` are documented; `custom` requires Rules, Art and AI filenames, with optional Sound, EVA, Theme, Battle, Mission, MapSelect, Modes and Map Catalog entries. Verify the latest source before implementation.
- Do not invent a parallel incompatible INI profile format.
- Preserve existing user profiles and file names.
- Make profile selection/editing discoverable in IronHarbor Settings only if upstream does not already expose the required controls.
- Validate paths and report missing profile files clearly.
- Never overwrite the user's INIs during APK updates.

---

## 8. Touch gestures and floating HUD — hard compatibility gate

### Preserve existing gestures exactly

Before editing, record the actual current IronHarbor behavior from source and tests. Include camera pan, unit selection, movement/attack orders, pinch zoom, multi-touch arbitration, edge cases, HUD interaction and lifecycle cancellation.

- Camera panning remains the existing swipe gesture.
- Do not replace swipe panning with a joystick or directional pad.
- Do not silently adopt upstream's two-finger pan semantics as a replacement.
- Keep existing selection/order behavior and gesture priorities.
- Avoid changing gesture thresholds or touch ownership unless a reproduced bug requires it.
- If upstream's gesture state machine is reused, adapt it to reproduce the existing IronHarbor behavior and test equivalence.

### Floating HUD
Keep IronHarbor's existing floating gameplay buttons and actions. Provide an editor reachable from Experimental → IronHarbor Settings → Floating HUD Layout.

The editor should support:
- drag/move buttons;
- resize individual buttons;
- opacity and visibility;
- add/remove or restore supported buttons;
- assign a native game action or supported key binding;
- reset to IronHarbor defaults;
- preview the actual in-game layout;
- immediate application without restarting the match;
- persistent per-layout settings;
- safe handling of screen rotation, display cutouts, insets and resolution changes.

Store positions in a stable normalized coordinate space relative to the usable game viewport, not raw pixels tied to one resolution. The preview and actual HUD must use the same transform.

### Avoid duplicate/overlapping controls
Upstream already has a native HUD and `GameHudFactory` / `GameHud` integration interfaces. Inspect the current upstream contract and the fork's actual integration.
- Only one active touch HUD should own each control.
- Do not draw duplicate upstream and IronHarbor buttons over one another.
- Keep unrelated native game UI, sidebar, minimap and selection feedback intact.
- Make the ownership and event-routing rules explicit.
- If an external HUD factory replaces the default HUD, verify every required native action is still reachable.
- Do not suppress the upstream HUD wholesale unless the replacement is complete and tested.

### Real-time bindings
Reuse upstream's registered command/hotkey catalog wherever possible. The IronHarbor HUD editor should bind buttons to valid engine commands/actions, not merely store decorative labels.
- Support key capture and supported key combinations.
- Support press/hold and toggle semantics only where the engine action supports them.
- Correctly release keys/modifiers to prevent stuck input.
- Keep original upstream keyboard shortcut editing functional.
- Avoid dispatching fake or unsafe key events when a native action API is available.
- Persist bindings in the IronHarbor settings namespace, not by overwriting upstream keyboard configuration.

---

## 9. Keyboard and Android IME

Reuse and extend upstream's Android IME integration in `src/util/android_ime.rs` and `VeraActivity.kt`.

Required behavior:
- Automatically show the Android soft keyboard when a text field genuinely requests text input and receives focus.
- Cover chat, lobby credentials, player names, map search, mod/profile naming and other actual text-editing fields.
- Hide or relinquish the keyboard when focus leaves the field or the dialog closes.
- Handle keyboard insets, resize/pan, orientation changes, back button and IME composition correctly.
- Do not pop up the text keyboard during ordinary gameplay or when a physical keyboard is connected and no text entry is requested.
- Keep password/credential fields secure and redact secrets from logs/diagnostics.
- Provide a manual floating keyboard button in the IronHarbor HUD for players who want to open the Android keyboard on demand.

Distinguish text IME from gameplay key bindings. An Android IME primarily commits text; it is not automatically a complete gaming keyboard that emits arbitrary hardware key-down/key-up events. If a virtual gameplay-key panel is required, implement it separately using the engine's supported action/key dispatch and clearly distinguish it from the text keyboard. Do not claim arbitrary Ctrl/Alt/function-key support unless it is actually implemented and tested.

---

## 10. Renderer, resolution and device compatibility

Preserve and audit the existing Android renderer safeguards rather than blindly copying them.

### Renderer selection and crash guard
- Inspect RendererCrashGuard and existing Vulkan/OpenGL ES selection/fallback.
- Preserve a safe OpenGL ES fallback for devices where Vulkan startup fails.
- Record the requested renderer, selected renderer, fallback reason, GPU/vendor/device and initialization outcome in startup diagnostics.
- Ensure a failed renderer attempt does not cause an endless crash loop.
- Keep user-selected renderer preferences and automatic recovery behavior consistent.
- Test both Vulkan and OpenGL ES where the device supports them.

### Resolution scaling and touch alignment
B95 has a reported physical-device regression: reducing render resolution causes touch targets/HUD alignment to diverge from their visible positions, while native resolution aligns correctly.
- Reproduce on a real device before editing.
- Identify the exact render viewport transform and input coordinate transform.
- Use one authoritative transform for rendering, HUD hit testing and touch input.
- Account for letterboxing, aspect ratio, viewport offsets, density, cutouts, system bars, keyboard insets and orientation.
- Recalculate transforms immediately after resolution changes.
- Do not change the gesture model to hide a coordinate bug.
- Test native, every preset and custom resolutions with visible target points and real touch input.

### Memory and performance
- Audit upstream atlas/memory work, including the relevant PRs/commits previously discussed as #5779, #5780 and #5781. Verify current ancestry and exact code; do not assume the B95 branch either includes or omits them.
- Do not reapply an optimization already present.
- Measure process-specific and total app memory; distinguish VmRSS, VmHWM and Java/native allocations.
- Compare equivalent workloads, same mod, map, camera, resolution, renderer and session length.
- Verify atlas limits/budgets and release of staging/CPU buffers by inspecting code and runtime evidence.
- Reuse upstream performance CSV recorder where possible and make sure its output is included in diagnostics.
- Avoid claims of improved FPS without controlled measurements.

---

## 11. Diagnostics, one-ZIP export and crash recovery

This is a release-critical feature. The player must not hunt down and upload logs one by one.

### In-game diagnostics page
Inside Experimental → IronHarbor Settings → Diagnostics provide:
- Record detailed performance data (opt-in if expensive).
- Save Full Diagnostics ZIP.
- Share Full Diagnostics ZIP.
- View a concise diagnostic summary.
- Show archive creation errors and missing/inaccessible sources.

Save completed archives to `Documents/RA2Harbor/Diagnostics/` where permission is available. Also support the Android native Sharesheet. Save and Share must call the same archive collector so their contents cannot diverge.

### Archive contents
Collect all available relevant files from app-private storage and SharedDataRoot, including:
- current engine logs;
- rotated and compressed engine logs;
- startup stage timings and startup diagnostics;
- session records and clean-exit/crash markers;
- renderer selection, GPU and device information;
- crash metadata and native stack/tombstone data when Android exposes it to the app;
- Android logcat entries the app is legally/technically permitted to collect;
- map-picture/helper logs and request/lock diagnostics;
- performance CSVs from current and previous relevant sessions;
- mod/profile/map identification and file-validation summaries;
- app version, versionCode, exact engine/upstream/fork commit and build type;
- a machine-readable manifest and human-readable summary.

Do not silently omit files. The manifest must list included files, source paths/categories, sizes and collection errors. Include a clear list of unavailable sources. Redact passwords, tokens, private keys, credentials and other secrets. Never include copyrighted retail game assets or entire mod archives in the diagnostics ZIP.

Before presenting the ZIP, close/flush active log writers where safe, finish copying, validate that the ZIP opens and contains the manifest, then expose it for saving/sharing. Do not create dozens of individual exports.

### Crash detection and popup
A fatal native SIGSEGV may kill the entire game process; that process cannot reliably display its own popup after it has died. Implement this honestly:
- For recoverable engine failures where the Android host survives, show the recovery dialog immediately.
- For fatal Java/native process death, write a minimal crash marker using a crash-safe mechanism where possible, preserve last-session metadata, and detect it on the next app launch.
- On next launch, show a clear recovery dialog with **Share Crash Logs**, **Save Diagnostics ZIP** and **Dismiss**.
- Do not label force-stop, normal exit, mission abort, user cancellation or ordinary task removal as a crash.
- Do not infer a crash solely because a process is absent.
- Ensure the recovery UI works even if GameRoot permission has been revoked.
- If SharedDataRoot is unavailable, keep the archive in app-private storage and still allow sharing; explain that saving to Documents needs folder permission.
- Keep crash markers bounded and clear them only after the report has been safely archived or the user dismisses it.

### Performance CSV
Upstream's recorder at the research snapshot writes CSVs under the process data directory. Trace the actual active output path in the Android process and make the ZIP collector include those files. If recording is missing or disabled, fix the configuration/lifecycle and prove that a test session produces a non-empty CSV.

---

## 12. Existing data and installation compatibility

- Preserve app ID `org.ironharbor.mobile` unless a concrete blocker is found and explicitly reported.
- Preserve the user's existing signing identity and upgrade path. Never use upstream debug signing for an IronHarbor release.
- Increment versionCode above the highest version already distributed by this fork when producing an installable candidate.
- Do not delete or overwrite existing `Documents/RA2Harbor` content.
- Do not force the user to uninstall the current app.
- Do not change GameRoot or SharedDataRoot silently.
- Keep current mods, maps, profiles, music, saves, controls and diagnostics accessible.
- Provide a reversible, tested migration only where a schema/path change is unavoidable.
- Keep retail game files and private diagnostics out of the repository, artifacts and public releases.
- Follow GPLv3 and all upstream/fork attribution and source-distribution requirements.

---

## 13. Physical-device validation matrix

CI success is not physical-device validation. Do not invent results.

### Infinix X6871 — Mali MT6895
- Install candidate APK.
- Test Vulkan startup failure/recovery where reproducible.
- Verify RendererCrashGuard and OpenGL ES fallback.
- Verify RENDERER_SELECTION diagnostics contain requested/selected backend and fallback reason.
- Test second launch after a forced renderer failure; ensure no crash loop.
- Test swipe camera panning and floating HUD hit targets at native and scaled resolution.

### Xiaomi 2412DPC0AG — Mali-G720 MC7
- Test Vanilla YR, RA2 20XX and Mental Omega 3.3.0.
- Measure client/mod catalog startup time.
- Measure atlas construction, VmRSS and VmHWM for equivalent sessions.
- Verify the expected atlas budget/optimization from upstream source rather than assuming it.
- Test all HUD buttons and touch-layout editing at native, reduced and custom resolutions.
- Confirm touch alignment after changing resolution without restarting where supported.
- Verify BGM, map previews, INI profile selection and clean session exits.
- Confirm performance CSV is produced and included in one ZIP.

### Adreno device
- Collect equivalent Vulkan and OpenGL ES startup baselines where supported.
- Capture opt-in performance CSV samples.
- Verify renderer diagnostics and fallback.
- Test touch layout, keyboard and content compatibility.

### Comparative baseline
Use B95 as a preserved comparison build. Compare B95 and the new candidate using the same device, game files, mod revision, map, renderer, resolution, graphics settings and workload. Record exact build SHAs. Do not compare unlike sessions as if they were controlled benchmarks.

---

## 14. Implementation phases and delivery gates

Work incrementally. Do not attempt a massive blind merge.

### Phase 0 — Audit and baseline
- Refresh refs and pin upstream SHA.
- Read all instructions and relevant source.
- Map current B95 behavior and existing user data paths.
- Create a concise migration ledger and test matrix.
- Build/test an untouched upstream-based Android candidate to establish the baseline.
- Do not remove any fork behavior until its role and replacement are understood.

### Phase 1 — Clean upstream Android foundation
- Create `feature/android-upstream-native` from latest upstream main.
- Make the fork build with IronHarbor app identity and signing configuration.
- Launch into the native VERA20K interface.
- Confirm the game can read the separately selected GameRoot without copying.
- Preserve SharedDataRoot independently.

### Phase 2 — Touch gestures and HUD
- Port existing IronHarbor swipe gestures and other actual gesture behavior.
- Integrate one floating HUD through the correct upstream Android HUD boundary.
- Prevent overlapping/duplicate upstream and IronHarbor controls.
- Add the in-game HUD layout editor and real-time bindings.
- Verify persistence and viewport alignment.

### Phase 3 — Keyboard and settings
- Add one IronHarbor Settings entry under Experimental.
- Expose the same child settings page from the in-game settings route where appropriate.
- Preserve all upstream Experimental and Extensions controls.
- Integrate automatic IME focus behavior and manual keyboard access.
- Keep native hotkey editor functional.

### Phase 4 — Content and data compatibility
- Preserve GameRoot and SharedDataRoot separation.
- Reconcile mod/map/music/INI behavior with upstream.
- Test Vanilla YR, RA2 20XX and Mental Omega where lawful files are available.
- Investigate missing RA2 20XX cameos with PC-vs-Android evidence.
- Do not reimplement native systems unnecessarily.

### Phase 5 — Graphics, performance and resolution
- Port only required renderer safety and Android fixes.
- Fix resolution/touch coordinate mismatch.
- Audit atlas memory optimization and performance recorder.
- Produce controlled performance comparisons.

### Phase 6 — Diagnostics and crash recovery
- Implement one shared ZIP collector.
- Add in-game Save/Share controls.
- Add crash marker and next-launch recovery dialog.
- Verify the ZIP includes engine logs, startup/session data, map helper logs, renderer data and performance CSVs.
- Test missing permissions and unavailable files gracefully.

### Phase 7 — CI and candidate APK
- Run focused tests after each coherent change set.
- Run Android unit/instrumentation tests and ARM64 CI.
- Inspect all failed jobs and resolve root causes.
- Produce a signed or correctly installable debug candidate using the fork's identity/versioning rules.
- Verify APK metadata, package ID, ABI, signing, file size and installation/upgrade behavior.
- Do not call it a release build unless it is actually a release build.

### Phase 8 — Final handoff
- Update progress documentation with exact SHAs, commits, test commands, CI links, APK artifact link and unresolved physical-device checks.
- Summarize what was ported, reused, excluded and why.
- List known limitations and any blocked work.
- Keep candidate isolated. Do not merge to `android-new` or `main`, publish a public release or delete old branches without explicit owner approval.

---

## 15. Required regression tests

Add focused tests through production code for the changes made. At minimum cover:

1. SharedDataRoot and GameRoot are independent; changing one does not mutate the other.
2. Persisted SAF access survives process restart; revoked permission produces a clear recovery path.
3. GameRoot validation reads existing files without copying or modifying them.
4. Existing mod/MIX precedence and loose-file override behavior remain intact.
5. Custom music discovery respects supported formats and music.ini.
6. INI profile selection preserves existing rules/art/AI roots and rejects invalid paths safely.
7. IronHarbor gesture semantics remain swipe-based and do not become joystick/two-finger pan.
8. Only one HUD owns a control; no duplicate/overlapping hit regions.
9. HUD layout and bindings persist and update immediately.
10. Render and touch transforms remain aligned at native, scaled, custom, inset and rotated layouts.
11. Keyboard opens only for focused text input or explicit manual request; it does not pop during normal play.
12. Crash detection distinguishes crash from clean exit/force-stop/mission abort.
13. Diagnostics ZIP includes a non-empty manifest and all available logs/CSV files; missing sources are reported.
14. ZIP redaction excludes secrets and retail game assets.

Keep tests proportional. Add physical-device checks where an emulator cannot validate GPU, IME, SAF or touch behavior.

---

## 16. Acceptance criteria

The candidate is not ready for promotion until all applicable items are evidenced:

- [ ] Candidate branch starts from the reviewed latest upstream main SHA.
- [ ] App opens into native VERA20K UI; no separate IronHarbor launcher UI remains.
- [ ] One IronHarbor Settings entry exists under Experimental.
- [ ] Existing upstream Experimental and Extensions settings remain intact.
- [ ] The same IronHarbor child page is reachable from in-game settings where supported.
- [ ] Camera panning remains swipe-based and matches existing IronHarbor behavior.
- [ ] Existing floating HUD actions work and do not overlap/duplicate upstream controls.
- [ ] HUD layout can be edited live and persists.
- [ ] Buttons can bind to real supported engine actions/keys.
- [ ] Android IME opens for focused text fields and via the manual keyboard button.
- [ ] Documents/RA2Harbor remains the persistent shared-data root.
- [ ] GameRoot is separately selected by the player and can be in Downloads or another folder.
- [ ] Engine reads GameRoot directly; no base-game copy/import occurs.
- [ ] Existing mods, maps, music, INI profiles and saves remain accessible.
- [ ] Renderer selection/fallback is recorded and tested on the target devices.
- [ ] Reduced-resolution touch alignment is fixed on physical hardware.
- [ ] Performance CSV is produced and included in diagnostics.
- [ ] Save and Share Diagnostics create the same complete ZIP.
- [ ] Fatal process crashes are reported on next launch without false-positive clean exits.
- [ ] CI passes for the candidate; physical tests are reported honestly as passed or pending.
- [ ] No protected branch was rewritten and no release was published without approval.

---

## 17. Reporting format

Maintain `docs/IRONHARBOR_UPSTREAM_NATIVE_PROGRESS.md` (or update an existing project progress file if one is already authoritative). Keep it concise and current.

For each implementation session report:
- upstream SHA and candidate SHA;
- completed phases and exact files changed;
- commits pushed;
- tests actually run and results;
- GitHub Actions run links and failed job root causes;
- APK artifact link and verified metadata, if produced;
- physical-device tests completed or still pending;
- remaining blockers and next concrete task.

Do not report a feature as complete because its code compiles. Distinguish source-integrated, unit-tested, CI-tested, APK-verified and physical-device-verified.

---

## 18. Research references

Use these pinned references as the initial research map; refresh links and source at execution time:

- Upstream repository: https://github.com/YuriPlanet/vera20k
- Upstream Android guide: https://github.com/YuriPlanet/vera20k/blob/main/docs/en/android.md
- Upstream menu reference: https://github.com/YuriPlanet/vera20k/blob/main/docs/en/menu-reference.md
- Upstream modding guide: https://github.com/YuriPlanet/vera20k/blob/main/docs/en/modding.md
- Upstream INI roots: https://github.com/YuriPlanet/vera20k/blob/main/docs/en/ini-roots.md
- Upstream INI directives: https://github.com/YuriPlanet/vera20k/blob/main/docs/en/ini-directives.md
- Experimental page source: https://github.com/YuriPlanet/vera20k/blob/main/src/ui/main_menu_dialogs/options/shell/launcher_pages.rs
- Touch gesture source: https://github.com/YuriPlanet/vera20k/blob/main/src/app/input/touch.rs
- HUD interface: https://github.com/YuriPlanet/vera20k/blob/main/android/vera-activity/src/main/java/org/vera20k/GameHud.kt
- HUD implementation: https://github.com/YuriPlanet/vera20k/blob/main/android/vera-activity/src/main/java/org/vera20k/TouchHud.kt
- Android activity and IME integration: https://github.com/YuriPlanet/vera20k/blob/main/android/vera-activity/src/main/java/org/vera20k/VeraActivity.kt
- Hotkey command catalog: https://github.com/YuriPlanet/vera20k/blob/main/src/app/input/hotkeys/catalog.rs
- Android IME bridge: https://github.com/YuriPlanet/vera20k/blob/main/src/util/android_ime.rs
- Custom music loader: https://github.com/YuriPlanet/vera20k/blob/main/src/audio/custom_music.rs
- Performance recorder: https://github.com/YuriPlanet/vera20k/blob/main/src/app/diagnostics/perf_recorder.rs
- IronHarbor repository: https://github.com/shietgrupe-cpu13/IronHarborMobile
- B95 reference branch: https://github.com/shietgrupe-cpu13/IronHarborMobile/tree/feature/b95-upstream-perf-redesign
- Protected existing branch: https://github.com/shietgrupe-cpu13/IronHarborMobile/tree/android-new

---

## Final instruction to Gemini Orchestrator

Begin with the mandatory reading and source audit, then create the isolated branch from the freshly fetched upstream main. Implement the approved architecture end to end in validated increments. Do not stop after writing another plan or updating documentation. Do not invent test results, FPS improvements, crash behavior or mod compatibility. Preserve the two-directory storage contract, swipe-based IronHarbor gestures, editable floating HUD, native VERA20K UI and one-ZIP crash diagnostics throughout the migration.

When blocked, identify the exact source/API limitation, continue independent safe work, and report the blocker with evidence. Do not silently change the owner's requirements.
