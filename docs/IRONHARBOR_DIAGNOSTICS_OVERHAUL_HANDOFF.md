# IronHarborMobile — diagnostics overhaul, retention and performance optimization

## 0. Mandatory reading and execution rules

Read this entire document from beginning to end before making changes. Read AGENTS.md, the existing IRONHARBOR_UPSTREAM_MIGRATION_HANDOFF.md, migration ledger, current workflow definitions and relevant diagnostic source and tests. Continue the ongoing candidate integration; do not reset or discard current work. Fetch and reconcile the latest remote candidate first, coordinate with any active Codex work, and do not overwrite unrelated changes. Use E: for local project storage, GitHub Actions for builds and validation, and verified caching. Keep protected android-new untouched until explicit approval. Keep internal artifacts and diagnostics private; do not publish a release or merge without approval.

The goal is a two-tier diagnostics architecture that retains useful error/crash evidence for every user while eliminating avoidable instrumentation overhead during ordinary gameplay, particularly on low-end and mid-range Android hardware. Do not stop at planning or a successful compile.

## 1. Evidence and source audit

Inspect the IronHarborMobile and pinned upstream VERA20K diagnostic implementations end to end: launcher settings and persistence, native config/JNI, separate game process, engine logging, performance recorder, thread sampling, renderer queries, crash reporting, export/compression, rotation and cleanup. Follow actual call paths, ownership and feature flags; reuse existing systems instead of introducing parallel loggers. Review B80 and B81 archives in IHLOGS:
- B81 Vulkan, December 4 2026 17:34 PHT: https://drive.google.com/file/d/1ywITjQ814w0XtmNwcA5_rdwr2SgUzMx3/view
- B81 OpenGL ES, 17:36 PHT: https://drive.google.com/file/d/1NnE_a9H3YXxnTyQDT7584NDElPOXlkyC/view
- B80 baseline, 08:01 PHT: https://drive.google.com/file/d/1AxEHQK7KWU1cDJ6GflR3pjczCm65ainY/view

Earlier review reported identical historical ~2.47 MB B80 CSVs in B81 exports, identical ~10.49 MB rotated ra2.log.1 in all three archives, ~0.65 MB fresh engine log, and ~3,533 individual missing-terrain warnings per B81 match. Old files dominate exports, but unlimited on-disk growth was not established. Verify these observations using hashes and contents where accessible, trace producer/exporter paths, and distinguish historical evidence from current-session metrics. If Drive is unavailable in your environment, record that limitation and use local logs or synthetic fixtures; do not fabricate measurements.

## 2. Essential diagnostics — always enabled

This tier cannot be disabled by any ordinary UI toggle, preference or advanced mode setting. Keep lightweight event-driven reporting for fatal crashes, uncaught Java/Kotlin exceptions, native panics and relevant crash/exit evidence; errors and critical warnings; missing/corrupt assets; config/storage and mod loading failures; renderer initialization/device loss; allocation failures/OOM where observable; network errors and multiplayer desync; startup/loading/shutdown milestones; Android lifecycle events; build/version/SHA, device and active backend. Record elapsed loading milestones using existing timestamps where feasible, not continuous profiling.

No per-frame metrics, continuous CPU/GPU/memory polling, diagnostic GPU queries, or verbose per-object tracing in essential-only mode. Deduplicate repetitive warnings by bounded keys and summarize occurrence counts, representative examples and context; never hide the first critical error. Use bounded buffers, a bounded asynchronous writer with an explicit overflow policy, rate limits and rotation. Avoid blocking I/O, formatting and allocation on render/simulation/input threads. Preserve critical crash evidence on a best-effort basis without unsafe work in signal handlers, deadlocks or claims that all crashes can be caught (Android may kill a process). Never log passwords, tokens, network credentials, sensitive paths unnecessarily or personal data beyond what troubleshooting needs. Existing engine-functional timing, networking and safety checks are not optional profiling and must remain intact.

## 3. Advanced performance diagnostics — optional, OFF by default

Add one persistent launcher toggle named Advanced Performance Diagnostics, with a clear warning that profiling may reduce performance and increase storage use. New installs and upgrades default OFF unless a prior explicit equivalent opt-in is reliably established. Pass the mode reliably across launcher/game process boundaries, including external launches and restarts. If mode changes apply next launch rather than live, state this in UI; never silently mix modes within an unlabeled session.

When enabled, use existing metrics wherever available: performance CSV, FPS and frame times/pacing/percentiles, CPU and thread timing, memory/peak memory and allocation pressure, supported GPU timings, draw calls/passes/submissions, atlas/texture work, simulation/AI/pathfinding, audio, loading/shader compile and detailed stalls. Clearly mark unavailable metrics; do not fabricate GPU or hardware counters. Choose reasonable sampling intervals and bounded async batches; profiling must not overwhelm gameplay or fill storage.

When disabled, gate collection at the source, not merely CSV output. Skip optional timing queries, counters, sampler threads/timers, GPU instrumentation, profile allocations, formatting, buffers and disk writes. Avoid expensive log argument evaluation when disabled. Keep only necessary low-cost branch checks. Audit all call sites and prove absence of optional sampling/writes by tests and instrumented verification. Do not remove actual engine timing/control logic. Essential diagnostics remain independent and active.

## 4. Session identity and fresh exports

Create a unique, collision-resistant session ID for each actual game execution, including process restarts and separate game-process launches. Bind manifests and files to session ID, build version/code, exact source SHA, renderer, device/OS, start/end timestamps, diagnostic mode and relevant game/mod/map metadata. Record lifecycle state (active/completed/interrupted) with atomic updates and safe crash recovery. Distinguish launcher-only events from gameplay sessions; ensure the launcher can identify the correct latest or active game session across processes.

Create a fresh advanced recording only when enabled; never append new measurements to historical B80 CSV or attach an old CSV to B81. Use session-specific filenames/directories and explicit manifest-based export selection, not broad recursive globs. If advanced mode is OFF or recording failed, report that truthfully in the manifest/UI. Current-session export must contain only the selected session's logs, metadata and any corresponding performance/crash files. If old untagged files exist, classify them as legacy/unknown, never current. Full-history export labels each retained session and legacy group distinctly. Handle concurrent exports, active writers, process kills, partial files and clock changes; use snapshots or bounded flush/coordination without blocking gameplay. Do not silently misattribute renderer or build.

## 5. Retention, rotation and safe cleanup

Suggested initial policy (MiB = 1,048,576 bytes; adjust with documented reasons):
- Essential logs: 2 MiB per segment, current plus at most two retained rotated segments; cap aggregate essential log storage across sessions.
- Advanced recordings: retain at most three recent recorded sessions and 20 MiB total; apply a per-session cap or bounded segments and clearly mark truncation.
- Crash reports: retain latest five, with explicit per-report and aggregate byte caps; preserve recent critical evidence preferentially.
- Establish a hard global diagnostic storage budget (for example 40 MiB, inclusive of retained crash and metadata files); account for active logs, pending writes, temporary exports, and explicitly bounded emergency crash allowance. Document exact limits, priority and behavior when full.

Enforce caps on rotation, periodic low-frequency maintenance, startup and relevant session transitions, not every frame. Delete oldest eligible closed files/session groups first. Protect active writers and in-flight export snapshots; if no safe eviction is possible, stop optional recording or rate-limit it and record a bounded warning. Avoid repeated full scans and handle low disk space, permission failures, interrupted cleanup and legacy migration gracefully. Keep export scratch files in a bounded dedicated directory and remove abandoned temporary files. User-saved exports outside that directory are not auto-deleted.

Restrict cleanup to dedicated diagnostics paths and known owned files in the existing RA2Harbor Logs layout; validate canonical paths, reject traversal/symlink escapes, do not follow arbitrary links or delete unrelated files. Never touch game assets, mods, maps, saves, music, configuration or user exports. Do not delete active logs while the game is using them. If legacy logs are migrated, preserve bounded history and clearly label unknown sessions; no duplicate copies indefinitely. Clear history must be safe with both processes active and must not turn off essential logging.

## 6. Launcher UI

Use existing IronHarbor launcher design and navigation, not upstream replacement.
- Essential Diagnostics: Always Enabled (noninteractive), explain lightweight error/crash reporting.
- Advanced Performance Diagnostics: persistent switch OFF by default; explain costs and whether restart is required.
- Diagnostic management: storage usage, current session identity/status and mode; Export Current Session (default), Export Full Diagnostic History, Clear Diagnostic History with confirmation.
- Keep export available in either mode. Report missing recording, truncated logs, pending cleanup, export errors and successful share/export accurately.
- Run scans, compression, export and cleanup off UI/gameplay threads. No ANRs. Use existing sharing/storage permission mechanisms, do not expose logs publicly by default.

## 7. Investigate recent B81 issues and preserve improvements

Investigate and fix confirmed regressions, not just suppress their evidence:
- Repetitive ~3,533 missing-terrain warnings per match: compare B80 aggregation, restore bounded summary with actual missing asset context; distinguish genuine missing assets from duplicate reporting.
- OpenGL ES first-frame stall reported at ~446 ms; render passes up to ~46 and submissions up to six in observed workload. Trace pipeline warmup, shader/atlas uploads, pass scheduling and CPU/GPU synchronization. Distinguish first-use from sustained costs and fix only evidence-supported causes; do not trade correctness for fewer submissions.
- Missing overlay frames and 29-AI compatibility warnings: compare upstream and B80 behavior, classify as inherited or migration regression, retain meaningful warnings and investigate actual failures.
- Stale historical CSV and rotated logs as above.
- Loading-stage RSS reported B80 Vulkan ~1835 MiB, B81 Vulkan ~1706 MiB, B81 GLES ~1515 MiB. Preserve improvements, but these are not sustained-memory or matched-backend performance benchmarks. Do not attribute old CSV data to B81.

Finish fork-only optimization reconciliation against the latest agreed upstream baseline. Preserve verified existing optimizations and optional instrumentation only where beneficial. Do not change game logic just to improve profiling numbers.

## 8. Non-negotiable preservation

Strictly preserve IronHarbor launcher and branding, original touch gestures, customizable floating HUD and HUD layout editor, package/signing identity, canonical /storage/emulated/0/Documents/RA2Harbor/ layout and Config/config.toml discovery, legacy compatibility, direct game-file discovery, mods including Mental Omega, saves, maps, music, networking, Vulkan/GLES, gameplay fidelity, stability and low-end compatibility. Do not replace custom launcher or controls with stock VERA20K. No destructive migration or unrelated changes.

## 9. Automated tests and CI

Add regression tests at actual owning layers (Rust, Kotlin/JVM, Android integration as appropriate) for:
- Essential diagnostics active regardless of advanced toggle; defaults and explicit migration opt-in; persistence and correct process handoff.
- Advanced off means no optional timers/sampling/GPU queries/buffer creation/CSV writing; on produces meaningful fresh metrics; correct mode/identity and failure reporting.
- Unique session IDs, restart/crash handling, active/completed session selection, renderer/build metadata, current-only export with no stale CSV, legacy history labeling, advanced-off export.
- Log aggregation, bounded buffers, overflow, rotation, per-category/global limits, expired file removal, low storage/permission errors, concurrent writer/export/cleanup safety and orphan scratch cleanup.
- Safe clear history and path confinement; demonstrate unrelated game assets/configs are untouched.
- Launcher remains responsive, input/HUD/storage/mod/audio/network regressions remain covered.
- Native and Android build validation, both ARM64 libraries, exact APK identity/signature/alignment and artifact metadata.

Use GitHub Actions rather than local heavy builds. Reuse exact-input caches and artifacts only after validating source identity and hashes. Audit all test filters and feature flags using actual discovery, collect all independent failures rather than aborting at first unmatched filter, parallelize unresolved checks, and do not drop coverage. Separate internal APK packaging from regression validation when useful, but never bypass shipping/release gates. Respect existing active CI and isolated candidate branch. Fix failures, rerun relevant checks and report real pass/skip/fail totals. Generate persistently signed optimized shipping-profile ARM64 internal candidate (not merely debug), artifact only; no promotion or public release without approval.

## 10. Physical-device validation and acceptance

Prepare reproducible benchmark instructions for low-end and mid-range devices and the user's Poco X7 Pro where available. Compare essential-only vs advanced-on in the same optimized build, matched backend/resolution/mod/map/player count/game speed, warmup, duration and workload. Record startup/load time, frame-time percentiles, FPS/1% lows, stalls, sustained and peak RSS, disk bytes/writes, CPU and battery/thermal conditions where actually measurable. Repeat runs, distinguish instrumentation cost from workload variance. Use an independent low-overhead measurement method for essential-only mode (do not turn on advanced profiling to measure OFF); document its own overhead. Compare against B80 and upstream only with matched settings and actual fresh evidence. If no device is available, do not claim physical measurements; deliver the internal APK and checklist for user testing.

Acceptance gates:
- Essential error/crash reporting remains useful and cannot be turned off by the advanced switch.
- Advanced OFF by default and no avoidable profiling work or CSV writes when OFF.
- Fresh correctly attributed recordings when ON.
- Current export has no old files mislabeled as current, full history is clearly labeled.
- Bounded retention enforced under repeated sessions and low storage; safe clear-history and responsive export.
- Confirmed regressions addressed or documented with reproducible evidence and a concrete follow-up.
- Existing custom launcher, controls, filesystem, mod/gameplay compatibility and optimized build preserved.
- CI and APK verification passed; real device checks separately identified, no unverified claims.

## 11. Deliverables and handoff

Update the migration ledger and add a concise diagnostics architecture/retention document: ownership and call paths, toggle/default migration behavior, exact file layout, limits and overflow policy, error redaction, session/export selection, crash recovery, tests and benchmark procedure. List source changes, exact commits, CI links and artifact identity. Report measured facts separately from hypotheses, remaining blockers and untested cases. Continue implementation and CI validation until the automated acceptance gates pass; request physical testing only when device access is genuinely required. Do not merely produce documentation or mark incomplete tasks done.
