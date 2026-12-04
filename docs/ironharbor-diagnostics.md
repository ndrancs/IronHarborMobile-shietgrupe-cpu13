# Iron Harbor diagnostics

## Owners and paths

- Essential launcher and Java crash capture: `StartupDiagnostics` writes the bounded
  startup/exit report and captures only this app UID's Android logcat. This is always
  enabled; an old `auto_capture_enabled=false` preference cannot disable it.
- Essential engine log and panic report: `util::logging` owns `RA2Harbor/Logs/ra2.log`
  on Android, and the dedicated `perf/` folder owns optional recordings. The desktop
  log path remains `logs/` under its working directory.
- Optional frame sampling: the Diagnostics page's persistent **Advanced Performance
  Diagnostics** switch defaults off. The launcher passes its value on each game
  launch through `VeraActivity`, JNI, and `entry::set_advanced_diagnostics_enabled`.
  The perf feature's SIM/render clocks, process sampling, GPU timer reads, row
  formatting and CSV writes remain idle while this switch is off. The in-game
  performance panel retains its own user-visible sampling behavior. Timestamp-query
  markers and readbacks are disabled before frame encoding while both the panel and
  advanced diagnostics are off.
- Process CPU, RSS/peak RSS and thread sampling use the current Android process's
  `/proc/self` counters; unsupported platforms still report zero instead of guessed
  values. A session that creates a fresh performance CSV marks advanced diagnostics
  enabled in the manifest. The session is marked completed when the engine state is
  dropped even when optional recording never opened a writer.
- Session manifest: `perf/current-session.properties` names the current session and
  its exact CSV. Current-session exports include this manifest beside that CSV. A
  fresh game logger removes the old pointer before startup; CSV modification times
  never determine which session an export represents. Clean exit changes the manifest
  to `completed` and records an end timestamp; a crash leaves it `active` as
  interrupted evidence. After wgpu selects an adapter, the manifest records its
  backend and adapter name. At match start it records the map's filename/logical name
  and mod folder, without storing the user's map path. Session IDs combine a nanosecond
  clock value and process ID. The manifest records build, source, platform, start/end
  time, diagnostics mode, device and OS; unavailable values stay explicitly unknown.

## Bounds and overflow

- Engine logs roll at 2 MiB and retain at most two compressed rotations plus the live
  log. Rotation prunes on every rollover and startup.
- Optional CSV files stop at 8 MiB. The `perf/` directory retains at most two previous
  sessions within the remaining 12 MiB budget, for a 20 MiB maximum and three sessions
  including the current one. Pruning runs when Android app diagnostics state is
  constructed, including when recording is off. A cap or write failure disables
  optional recording; it does not affect the simulation.
- An export is written to a `.partial` file and renamed only when complete. ZIP output
  is capped at 16 MiB; before another export, only prior generated ZIPs in the private
  diagnostic export folder are pruned to an 8 MiB allowance. The exporter never
  removes a user-selected export outside that folder.
- Startup reports are capped at 2 MiB; Android exit traces at 256 KiB each; crash
  entries in an export are bounded. Low disk or permission errors produce a launcher
  message or a bounded log warning and do not block gameplay.

## Export, clear, and privacy

- **Export current session** uses the manifest-selected CSV, current/most recent engine
  logs, recent crash data, the bounded startup report, and app-UID logcat.
- **Export full retained history** is a separate explicit action. It includes up to
  three engine logs, five crash reports and three retained CSVs, still subject to the
  archive size cap.
- **Clear generated diagnostics** asks for confirmation, refuses to remove a live
  session, and only deletes known diagnostic names from the dedicated `Logs`, `perf`,
  crash-report, and generated ZIP paths, including dated compressed log rotations and
  abandoned legacy-compaction files. Export creation is serialized so concurrent
  requests cannot prune another in-flight archive. It never removes `Config`, game
  assets, mods, maps, saves, music, or user exports.
- The archive excludes game assets and configuration. Android logcat is filtered to
  the app UID. Network wire/debug logging remains filtered by the Rust logger so
  account passwords and relay credentials are not recorded by dependency trace logs.
- `working_set_mb` is Android process RSS, not PSS or GPU memory. The recorder does not
  invent unavailable hardware values.

## Regression and device validation

Launcher JVM coverage verifies the default-off preference, manifest-bound current CSV,
path confinement, current-session log selection, generated-export cleanup and
preservation of unrelated files. Rust
coverage verifies disabled recorder construction, CSV schema, and bounded rotation.
GitHub Actions runs the launcher tests, focused engine regressions, and optimized
ARM64 native/package gates for the same frozen source SHA.

Before promotion, install the signed candidate on a low-end ARM64 device and verify:

1. Default-off launch creates no new performance CSV; turning the switch on records
   only the next game process, and turning it off stops subsequent sampling.
2. Relaunches and game restarts export only the matching session; a crash leaves an
   interrupted session, and full history is included only when requested.
3. Clear removes generated diagnostics while preserving game/config/mod/map/save/music
   data and user-selected exports.
4. Exercise OGL/Vulkan startup, mod/map load, input gestures, floating HUD, suspend and
   resume. Capture frame time, peak RSS/PSS from the device profiler, first-frame time,
   log growth, and APK install/launch outcome with the same workloads before and after.

No device benchmark or gameplay result is claimed by CI; record actual device, build
SHA, renderer, workload, frame-time distribution, memory and loading measurements in
the review before promotion.

## Archive audit that motivated B82

The two supplied B81 exports (OpenGL ES and Vulkan) both contained the same 2,468,217
byte performance CSV and a 10,485,826 byte rotated engine log. The CSV had 6,233 rows
and came from B80; it was not selected by a B81 session manifest. Each engine log
contained 3,533 repetitive missing-TMP terrain-asset warnings. The B82 changes bind
current exports to the manifest, cap each engine-log segment, migrate oversized legacy
rotations to bounded dated archives, and summarize those terrain warnings once per map
build with a count and at most eight examples. The logs also showed first-frame costs
of about 545 ms on OpenGL ES (28 passes, 4 submissions) and 341 ms on Vulkan (14 passes,
2 submissions). These are single-session observations, not a controlled comparison;
the B82 source disables optional pass timing and per-frame pass messages by default,
but does not claim a measured frame-time improvement.

## B82 device-log follow-up (December 4, 2026)

The two newest IHLOGS exports were `1RG_-CjYeYpBVTvQdnM-K_yxiAFIqfsNz` (13:15 UTC,
completed Vulkan session) and `1daQro_7XNQe0WcUJzQ3GXYXfsNP_-RKd` (13:16 UTC,
subsequent Vulkan session). Both identify B82 source `88bc15ca3d9c589628e9ab22e67ff75862411d43`,
the same Xiaomi 2412DPC0AG / Mali-G720 MC7 device, map and 30-slot skirmish.

- The first session exported 628 CSV rows despite `advanced_diagnostics=false` in its
  manifest, and its engine log says that a performance CSV was opened and a 523-tick
  deterministic diagnostic replay was flushed. The session flag and artifacts
  contradict each other; recording is optional and does not replace multiplayer
  synchronization or checksums. CSV creation now records the actual mode. The next
  device export must confirm the corrected manifest and whether advanced collection
  follows the launcher's selected value.
- Android process counters were all zero in that CSV because Android had fallen
  through to the unsupported-platform sampler. Android now uses the `/proc/self`
  implementation shared with Linux.
- The completed session's CSV reports `wall_ms` median 8.61 ms and p95 12.46 ms,
  while sampled `gpu_ms` median is 11.85 ms and p95 25.30 ms. The engine log records
  14 passes / 2 submissions on frame 1, 13 on frames 2–3, and a later maximum of 15
  passes / 2 submissions. Excluding the first row, 112 of 580 GPU samples exceed
  16.67 ms and the peak is 29.87 ms. The first frame is reported at 308 ms; the early
  CSV rows attribute substantial CPU time to initial sidebar and other rendering work.
- The following export has no CSV, as expected for the recorded off mode, but its
  session manifest still says `active` after the launcher reports return from game.
  Session finalization now runs even without a performance writer.

The fresh CSV proves that optional recording was active for at least part of the first
B82 session; its `advanced_diagnostics=false` manifest was inaccurate. Treat its frame
and tick timings as instrumented data, not an ordinary advanced-off shipping baseline.
The second session, with no CSV, is the expected off-mode path, but it contains no
independent frame-time sample. Both B81 archives reused the same 6,233-row CSV dated
before those sessions, so B81 has no matched CSV baseline either. The B81/B82 replay
tick counts are not FPS measurements and omit game speed and pause time. A controlled
repeated-device comparison is still required before attributing the slowdown or claiming
an improvement.
