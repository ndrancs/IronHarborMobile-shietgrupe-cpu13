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
  performance panel retains its own user-visible sampling behavior.
- Session manifest: `perf/current-session.properties` names the current session and
  its exact CSV. Current-session exports include this manifest beside that CSV. A
  fresh game logger removes the old pointer before startup; CSV modification times
  never determine which session an export represents. Clean exit changes the manifest
  to `completed`; a crash leaves it `active` as interrupted evidence. Session IDs
  combine a nanosecond clock value and process ID. The manifest records build, source,
  platform, start time and diagnostics mode; renderer and device are `unknown` until
  the engine has a reliable value for them.

## Bounds and overflow

- Engine logs roll at 2 MiB and retain at most two compressed rotations plus the live
  log. Rotation prunes on every rollover and startup.
- Optional CSV files stop at 8 MiB. The `perf/` directory retains at most two previous
  sessions within the remaining 12 MiB budget, for a 20 MiB maximum and three sessions
  including the current one. A cap or write failure disables optional recording; it
  does not affect the simulation.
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
  crash-report, and generated ZIP paths. It never removes `Config`, game assets, mods,
  maps, saves, music, or user exports.
- The archive excludes game assets and configuration. Android logcat is filtered to
  the app UID. Network wire/debug logging remains filtered by the Rust logger so
  account passwords and relay credentials are not recorded by dependency trace logs.
- `working_set_mb` is Android process RSS, not PSS or GPU memory. The recorder does not
  invent unavailable hardware values.

## Regression and device validation

Launcher JVM coverage verifies the default-off preference, manifest-bound current CSV,
path confinement, generated-export cleanup and preservation of unrelated files. Rust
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
