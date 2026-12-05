# IronHarbor migration device validation

Status: pending physical-device access. CI does not establish gameplay, FPS, touch feel, loading time or device memory use.

## Builds to record

- Candidate: B85-MIGRATION, versionCode 292. Use the signed APK and build manifest from the Actions run for the exact candidate SHA; do not infer its source from the filename.
- IronHarbor baseline: use a clean shipping B80 APK with its exact source SHA, profile, APK checksum and signing certificate recorded. Do not use the B80 perf APK.
- Upstream reference: use a clean shipping ARM64 APK built from a recorded upstream SHA and the same shipping profile. Do not treat an unverified main build as the APK previously tested by the owner.
- Record device model, Android build, display refresh rate/resolution, free storage, battery level, power mode, network state, renderer, game-data/mod versions, map, seed, AI count/difficulty, simulation speed and graphics settings for every run.

## Controlled performance runs

1. Install each signed build over the previous same-package build; verify the package ID and version after install. Do not uninstall the user's existing game data.
2. Keep the advanced diagnostics toggle OFF for the performance comparison. Verify exports contain only the current session. Run one separately labelled diagnostics-ON pass only to estimate instrumentation overhead.
3. For each build and scenario, run three cold-start and three warm-start trials on the same device. Keep the device unplugged or use the same charging state throughout; allow it to return to the same thermal range between trials.
4. Record raw frame-time samples and p50/p95/p99, average FPS and 1% lows using the same external profiler and sampling settings for all builds. Also record CPU/GPU time if exposed, memory PSS and RSS by `:app`, `:game` and `:mappic` plus total, first-frame/startup time, map/mod load time, audio underruns, OOM/ANR and input-to-action latency. Do not substitute simulation tick rate for FPS or RSS for PSS.
5. Run these scenarios with identical inputs for each build:
   - Vanilla small skirmish, early and late game.
   - High-unit stress skirmish and one large/HD map.
   - Mental Omega/Ares or the user's most-used mod.
   - Campaign launch, save/load and return to launcher.
   - Repeated map previews and repeated match entry/exit.
   - LAN and online match start, synchronization and clean exit where a second peer is available.
6. Review the current-session diagnostic export after each candidate run for crashes, frame stalls, errors, stale CSVs, historical data, warning summaries and session-finalization state. Keep raw measurements and exported reports private; redact account names, IPs and device identifiers before sharing.

## Function and compatibility checks

- Upgrade to B85 in place; confirm the launcher, installation path, existing settings, shared maps, mods and saves remain available.
- Exercise every Fleet Command hub destination, all five themes, profile create/edit/rename/delete/pin/unpin, independent mod/INI/Ares selections, artwork selection, map/mod import, music configuration, diagnostics export and filesystem access.
- In a live match, check one-finger camera pan, drag selection, tap/long-press, two-finger centroid pan and pinch, pinch-lift click suppression, minimap, menus, targeting, building placement, superweapon confirm/cancel, stylus/mouse if available, and HUD control groups/modifier latches.
- In HUD settings, move and resize controls, customize labels/visibility/opacity/layout, pause/resume and leave/re-enter a match. Verify no duplicate stock HUD, stuck key, accidental order or camera movement from overlay touches.
- Verify the selected Vulkan and GLES paths separately on devices that support them. Check launcher cold start, first match frame, game-to-launcher return, low-memory behavior, audio/music and mod compatibility.

## Result record

For each trial attach the build manifest and APK checksum, scenario configuration, raw profiler export, per-process memory sample, diagnostics archive, and a short result note. Report median and spread across the three runs. Compare sustained and p95/p99 frame-time changes against both clean baselines; investigate any repeatable regression before promotion. If a low-end device is unavailable, mark that coverage pending. Do not claim FPS improvement from CI or from a single run.
