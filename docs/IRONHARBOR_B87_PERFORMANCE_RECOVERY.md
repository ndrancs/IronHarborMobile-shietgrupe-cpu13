# IronHarbor B87 performance recovery

## Goal and boundaries

B81 is the primary device baseline because the owner reports it was the smoothest
IronHarbor build in actual play. Its diagnostics archives do not contain a valid
B81 frame-time baseline, so they must not be used to dispute that device result.
The newest VERA20K performance APK is a second owner-reported positive comparator;
its exact build identity and measurements are not yet attached to this ledger.

This recovery targets source regressions while keeping the B86 launcher, editable
profiles, themes, gestures, HUD, filesystem, mods, extensions, networking, signer,
and default-off advanced diagnostics. It does not revert the engine wholesale or
change simulation decisions. B87 is a candidate only; it is not a release or a
merge into `android-new`.

## Evidence inspected

The source comparison is B81 Actions source
`4e5b53739570afddd73799d249528924a97c7270` against B86 integration source
`3f162997d9dbd622efbe63687ce9494f71f168ea` (104 first-parent commits and 760
changed paths, including upstream merges). B81's successful Actions run is
[47308300452](https://github.com/shietgrupe-cpu13/IronHarborMobile/actions/runs/47308300452).

The B81 GLES and Vulkan archives identify source
`d4628c0b3436c67295764cd876cceb663fb5f458`, while the successful B81 workflow
is on `4e5b537...`; the archives therefore are not byte-for-byte evidence for the
requested B81 source. Both archives also contain the same 2,468,217-byte CSV
(SHA-256 `84b5e074577c9a6f87e6e1a3e85e37969b4bc4d4fc87aa8f1e0792d838cc3580`),
also present in B80 and B82 and dated before the B81 sessions. The B81 CSV is
stale. The archives confirm their respective GLES and Vulkan backends in their
engine logs, but each carries a 10,485,826-byte old rotated log and 3,533
repetitive terrain warnings. Those facts show diagnostic archive pollution and
log volume, not a frame-time cause.

The B83 (`15ddd4a8...`) and B85 (`0f7eb52b...`) exports were read with their
session manifests, CSVs, engine logs, startup reports and archive indexes. Both
are the same Xiaomi 2412DPC0AG / Android 16 / Mali-G720 MC7 / Vulkan device and
map (`Arctic_Circle_16_Ice_Passages.map`); both have advanced diagnostics ON.
They are useful leads but are not an OFF-mode or controlled FPS comparison.

| Diagnostic-on observation | B83 | B85 | Limit |
|---|---:|---:|---|
| CSV wall time median / P95 | 8.76 / 11.59 ms | 9.73 / 14.32 ms | Not displayed or presented FPS |
| GPU samples above 16.67 ms | 23.9% | 41.7% | 531 vs 350 samples; instrumented |
| First recorded frame | 285.6 ms | 384.4 ms | Startup sample, not steady-state FPS |
| First committed simulation tick | 246.9 ms | 299.9 ms | Diagnostics ON; not attributed |
| `sim_late_ai` in that tick | 231.7 ms | 285.0 ms | +53.3 ms in the same broad phase; not a commander-only timer |
| Sprite atlas build | 2,766 ms | 3,391 ms | 44,238 sprites / 3 pages / about 129 MiB |
| Runtime atlas growth | 13 events / 700 ms elapsed | 10 / 678 ms elapsed | Main-thread publication was about 0.9 ms median |
| Render passes / submissions in first logged frame | 14 / 2 | 14 / 2 | No observed pass-count regression |
| Terrain warning summary | one summary | one summary | 401 missing references, at most eight examples |

CSV wall/GPU samples and startup log timings are not Android presentation
intervals. RSS is not PSS or GPU memory. B83 and B85 archives have no matched
advanced-diagnostics-OFF run, and no supplied archive establishes B81 FPS,
1%/0.1% lows, thermal behavior or frame-presentation intervals.

## B81-to-B86 source audit

| Area | Findings |
|---|---|
| GPU submission and pacing | B83 and B85 both logged 14 passes / 2 submissions on the first recorded frame. Current wgpu surface pacing uses FIFO with a two-frame maximum latency when VSync is on; the B81-to-B86 diff does not show a VSync/profile change. The atlas publication path and pass-batching limit were already present in B81. No source evidence justifies changing present mode or frame synchronization. |
| Atlases and uploads | The sprite-atlas construction, runtime growth, atlas budget, texture-upload and terrain-submission owners are unchanged between B81 and B86. B85's longer build/growth elapsed time is a lead to profile, not proof of a newly introduced mechanism. Logged growth publication itself is under 1 ms median on the main thread. Preserve atlas coverage and upload lifetime until a trace shows a stall. |
| Terrain | The 3,533-warning flood was fixed by summarizing repeated missing TMP references, retaining a count and bounded examples. B83/B85 each log one summary. This avoids log CPU/storage overhead without hiding errors. |
| Simulation and Brutal AI | B81 predates the adaptive Brutal VERA commander. Upstream adds `src/sim/vera_commander/` and makes its house state part of deterministic simulation. B85's first committed tick is 299.9 ms at 32 houses / 322 objects versus B83's 246.9 ms; the B85 trace makes the new AI path a credible lead, but AI difficulty and source-level cause have not been isolated. `ThinkFrames=30` bounds ongoing commander work to scheduled think frames, while the initial frame can have several due houses together. Do not alter due order, RNG draws, orders, timers or networking as a performance shortcut. |
| AI group tracking and allocations | `groups::track` builds a `BTreeSet` of currently seen unit IDs only to answer membership queries while retaining old enemy groups. That creates tree-node allocations on each due commander think. B87 replaces that set with one sorted, deduplicated `Vec<u64>` and binary search. Ordering and membership results are identical; this does not touch simulation state, random draws or command order. |
| Diagnostics | The advanced performance recorder, phase clocks, process sampling and GPU timer are already gated by the launcher's default-off setting in B86. `MatchDiagnosticsState::get_or_begin_replay` also refuses optional diagnostic journaling when the setting is off. Required network checksum/synchronization and deterministic simulation state remain independent. No always-on CSV or GPU query work was found on the default-off path. |
| Launcher during gameplay | The launcher Activity is not the game Activity. Its music preview stops on pause; launcher scans/imports use a bounded executor; the gameplay Activity pauses it. The active gesture edge-exclusion poll is 500 ms and is removed on pause. No persistent launcher worker was found that plausibly competes with the game throughout a match. |
| Rust shipping profile and ARM64 | `shipping` is unchanged from B81 to B86: it inherits release, uses fat LTO and one codegen unit. Android Actions still targets `aarch64-linux-android`, strips symbols, fingerprints native inputs, uses exact native artifact checksums, sccache and Rust/Gradle caches. Compiler flags are not a source-supported explanation for the reported regression. |
| Rendering changes | Renderer/presentation changes were reviewed alongside the B83/B85 pass data. The session samples show no pass-count increase; candidate changes such as sidebar smoothing and cursor resource lifetime need an isolated device A/B before alteration. The approved launcher artwork and native-resolution UI remain untouched. |

## B87 implementation

`src/sim/vera_commander/groups.rs::track` now uses a contiguous sorted ID vector
for the existing-set membership check. The vector is deduplicated to preserve
set semantics even if malformed or future view construction repeats an ID.
`binary_search` only answers membership; the returned order is never iterated.
All commander decision order, score calculations, command emission, timers,
RNG use, snapshot state, hashes, multiplayer rules and playback remain unchanged.

`army.rs::think` also prunes remembered orders against the current own-unit
view. The old nested scan was O(orders × own units) on every due commander
think. `View::read` collects `own` from `EntityStore::values()` in ascending
stable-ID order, so pruning now uses binary search in O(orders × log own units)
without another allocation. It keeps the same orders and BTreeMap iteration
order; it does not change decisions, commands, timers, RNG, or synchronized
state. The focused AI regression covers retaining live orders and removing
stale ones. The Android Actions engine gate now runs the commander test group.

`View::remember` previously scanned every owned unit for every stale remembered
enemy object to decide whether its last cell was visible. `View::read` already
builds a 16-cell spatial index for the same owned sight sources. B87 retains the
exact capped remembered-sight radius (including the missing-profile default of
one cell) alongside each source and reuses that index for remembered cells.
Because this query is capped at five cells, its existing adjacent-bucket search
covers every possible source; fog-of-war outcomes and the satellite exception
are unchanged. The production-path regression checks the five-cell boundary,
building removal and destroyed-cost accounting. The Android engine gate now
runs this view regression separately from the army group.

These changes target large Brutal-AI battles; no numeric speedup is claimed
until the release-mode benchmark runs with the authorized retail fixture. The
existing `groups` regression tests exercise grouping, follow-up history and
the case where a previously unseen unit returns in another group.

The GitHub benchmark workflow reached its retail-data prerequisite but the
repository has no `RETAIL_GAME_DATA_URL` secret. Runs `47490806277` and
`47492594492` therefore produced no benchmark numbers. The owner has been asked
to configure the secret or identify another approved fixture source; no
substitute fixture is treated as equivalent to the retail 20,000-unit battle.
To avoid repeated setup-only failures, subsequent push runs require a
`[b87-bench]` commit marker; after the secret is configured, update the
workflow file in a marker commit to run it.

No render-resolution or FSR control is added to B87 yet. An older uncommitted
experiment does lower the tactical color and depth targets, but it also leaves
some in-game interface artwork and overlays in the reduced composition. It
therefore does not meet the native-resolution UI requirement, and it has no
device validation. FSR 1 remains deferred until a complete scaled-scene path
preserves UI and is measured on device.

## Validation and device comparison

The candidate increments Android versionCode from 293 to 294 and Cargo version
from 0.4.6 to 0.4.7. GitHub Actions must validate the AI regression group, the
full Linux workspace suite, the ARM64 shipping native library, launcher tests,
signer/package identity, library checksums and APK alignment against one exact
source SHA. Reuse is permitted only for an exact source/toolchain/profile
fingerprint. The ARM64 artifact is signed with the existing persistent key.

The owner has also reported that the newest VERA20K performance APK feels very
good. Treat B81 and that APK as two separate owner-confirmed device anchors.
The [public VERA20K v0.4.5 release](https://github.com/YuriPlanet/vera20k/releases/tag/v0.4.5)
contains desktop packages but no Android APK. Before using the owner-tested
Android build as a numerical comparator, record its source SHA, version,
renderer and device workload; those details were not included with the request.
The latest fork prerelease explicitly labeled `perf` is B80 from Actions run
`47181130759` (source `498ea572cc97e30f7380f80eab0450bb25f4b19a`). It is a
candidate comparator, but the owner has not confirmed that this is the APK they
tested.

For device testing, install B81, the exact VERA20K performance APK, B85, B86 and
B87 on the same Xiaomi 2412DPC0AG. Keep refresh rate, game speed,
map, seed, mod, player count, zoom, resolution and AI difficulty fixed. Run
Vulkan and OpenGL ES separately, normal matches and a large Brutal-AI battle.
For each build/workload/renderer, perform three cooled runs with advanced
diagnostics OFF and three separate runs with it ON; record the manifest mode
and source SHA to catch installation or settings mistakes. Capture at least a
two-minute active match per run. Do not use CSV `wall_ms` as presentation FPS.

Capture Android FrameTimeline/SurfaceFlinger presented-frame timestamps and
report average FPS, 1% and 0.1% lows, and P50/P95/P99 presentation intervals;
record CPU/GPU frame work, first-frame and first-tick duration, memory, atlas
growth/upload stalls, load times, device temperature and thermal state. Compare
like-for-like percentiles, report each run and its median, and reject throttled
or background-interrupted trials. A headless `sim-bench` result can validate
deterministic simulation throughput and hashes; it is not proof of Android FPS.

No physical device is attached to this development environment. Until the owner
returns matched device captures, B87 is a validated build candidate at most, not
a demonstrated recovery of B81 smoothness. The remaining required result is the
owner's equivalent device comparison described above.
