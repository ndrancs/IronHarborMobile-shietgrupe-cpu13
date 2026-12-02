# Selective upstream integration tracker Ã¢â‚¬â€ 2026-12-03

Approved scope: IDs 06Ã¢â‚¬â€œ60 in `docs/android-selective-upstream-integration.md`; IDs 01Ã¢â‚¬â€œ05 remain explicitly excluded.

- Candidate branch: `integration/selective-upstream-20261203`
- Recoverable baseline: `backup/android-new-before-selective-20261203` at `052949d91111e1a72aa4c6f9102a9e06c9fb7123` (B75)
- Fork baseline: `vera20k-fork/android-new` at `052949d91111e1a72aa4c6f9102a9e06c9fb7123`
- Refreshed upstream: `origin/main` at `a590293f5`
- Upstream delta at audit start: fork is 391 commits behind and 146 ahead; item status is based on source equivalence, not ancestry.
- Validation policy: GitHub Actions only for compile/tests/APK; physical-device verification is separately labeled.

Every item begins pending until its implementation is compared in both trees. Commit, CI, test and device evidence is appended to its row as work proceeds. Ã¢â‚¬Å“IntegratedÃ¢â‚¬Â does not mean CI/device verified.

| ID | Approved item | Anchor | Initial status | Existing equivalent / files / dependencies / conflict decision | Validation / perf impact / remaining evidence |
|---:|---|---|---|---|---|
| 6 | Stylus input improvements | 168eba392 (upstream); 71609cad already in B75 | integrated | Existing Android stylus gesture path preserved; pressure-threshold anchoring adapted in `StylusInput.kt` and `android_stylus.rs` | Regression `a_light_first_sample_still_drags_when_the_pressure_rises` included; CI pending; upstream reported OnePlus/Intuos device test, Iron Harbor device validation pending |
| 7 | Android lifecycle improvements. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 8 | Android map picture service. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 9 | Projectile duplicate ID crash fix | 50e0ffc2 (upstream commit); regression tests included | integrated | Cherry-picked without conflict; Ares fire-plan projectile identity path in `src/sim/combat/fire_plan.rs` | Upstream regressions in `src/sim/combat/fire_plan_tests.rs`; CI pending; behavior correctness fix, no FPS claim |
| 10 | Bridge demolition navigation fix (75db7bc4 / d7daacc4; PR #5562). | 75db7bc4 / d7daacc4; PR #5562 | adapted | Implemented the upstream frame-end notification at the B75 bridge owner using `TriggerEffect::BridgeStateChanged`; kept existing bool-return APIs. Added synchronized DETONATE frame-finalizer regression in `src/sim/world/bridge_deck_tests.rs`. | Test and CI pending; no gameplay/device claim until the targeted regression passes |
| 11 | Death-weapon blast handling. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 12 | Superweapon aircraft handling. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 13 | Cargo destruction handling. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 14 | MCV deployment corrections. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 15 | Building firing corrections. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 16 | Harvester mission processing refactor. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 17 | EMP cannon firing corrections. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 18 | Ares tunnel handling corrections. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 19 | Sensor array detection corrections (784ea77d). | 784ea77d | deferred | Cherry-pick was reviewed and aborted: this change adds per-building serialized FogState deposits and a new snapshot layout requiring its complete prior layout lineage; it also overlaps the fork sensor lifecycle owner and save migrations | No partial source retained. Revisit after snapshot migration lineage is reconciled; sensor-array fix is not claimed |
| 20 | Aircraft parasite ejection fix (724bab03). | 724bab03 | integrated | Adapted in `dcaaac298`: emits victim-position crash and terrain handling through the B75 `resolved_terrain` owner | Candidate regression CI pending; gameplay/device behavior not independently verified |
| 21 | Secondary weapon radiation beam fix (562282a3). | 562282a3 | integrated | Adapted in `7a31e0acc` to B75 weapon owner; selected slot is carried through `prepare_fired_wave` and snapshot/hash state | Candidate regression CI pending; deterministic multiplayer hash test in upstream patch |
| 22 | War factory vehicle exit fix (a1e24652). | a1e24652 | integrated | Cherry-pick `c0776cd2f`; preserves a finished vehicle until production animation completes | Candidate regression CI pending; gameplay/device behavior not independently verified |
| 23 | Mind-controlled building capture fix (3c746153, 2caf53d5). | 3c746153, 2caf53d5 | integrated | Cherry-picks `d7960e207`, `0712dc555`; NPatch path clears mind-control owner while stock behavior remains gated | Candidate regression CI pending; synchronized simulation test included upstream |
| 24 | Infantry radiation death fix (6e64370b). | 6e64370b | integrated | Cherry-pick `05dde9bd7`; avoids processing radiation death twice after health reaches zero, NPatch-gated | Candidate regression CI pending; gameplay/device behavior not independently verified |
| 25 | Weapon burst parity fix (4d5af600). | 4d5af600 | integrated | Cherry-pick `3d0e6f67e`; alternate parity for single-slot unit burst under NPatch, retaining stock behavior | Candidate regression CI pending; deterministic gameplay test included |
| 26 | Submerged unit targeting fix (1159ebcd). | 1159ebcd | integrated | Adapted in `e0fed13d0`; terrain-object target uses B75 resolved terrain and LandTargeting check, stock stays unchanged | Candidate regression CI pending; gameplay not device-tested |
| 27 | Garrison kill bounty fix (0f5663d2). | 0f5663d2 | integrated | Cherry-pick `5b12d7401`; attributes kill bounty to firing garrison occupant using stored fire-rotation semantics | Candidate regression CI pending; gameplay not device-tested |
| 28 | Crashing aircraft targeting and firing fix (a6556312). | a6556312 | integrated | Cherry-pick `dc6b27056`; rejects crash-latched firers and targets, with separate world regression | Candidate regression CI pending; gameplay not device-tested |
| 29 | Non-primary suicide weapon fix (30385c28). | 30385c28 | integrated | Adapted in `607a89c12`; keeps B75 `Simulation` owner and computes the killing event once; suicide slot triggers death weapon under NPatch | Candidate regression CI pending; source diff scoped to 109 lines |
| 30 | Industrial plant organic vehicle (b97817b6). | b97817b6 | integrated | Cherry-pick `7a2714661`; plant discount excludes organic units under NPatch; non-organic discount preserved | Candidate regression CI pending |
| 31 | Spawned aircraft selection fix (048e6a51). | 048e6a51 | integrated | Cherry-pick `09121d86f`; spawned aircraft are removed from unit selection through current world-command owner | Candidate regression CI pending |
| 32 | Target immunity and attack cursor fix (f70baff0). | f70baff0 | integrated | Adapted in `d5abb9f4b`; centralizes receiver type immunities and rejects only unforced attack cursor action under NPatch | Candidate regression CI pending; forced and infiltrate/C4 paths preserved by upstream tests |
| 33 | Infantry pip frame corrections (8d9f7b27). | 8d9f7b27 | integrated | Cherry-pick `5589ca96b`; keyless native type passes no longer shift pip frames, retaining native key handling | Candidate regression CI pending |
| 34 | Ares disappearing Firestorm wall fix. | d4e65024 | integrated | Cherry-pick `79d6a7183`; preserved the existing B75 death-frame regression while adding the upstream neighbor-connection regression | Focused CI pending; rendering behavior not device-verified |
| 35 | Ares trench sprite rendering fix. | 32147fdd | integrated | Cherry-pick `b3d4e9399`; retained the B75 trench test and added the upstream first-frame/damaged-state case | Focused CI pending; rendering behavior not device-verified |
| 36 | Building construction animation frame fix. | ddb05e9c | integrated | Cherry-pick `026558e03`; upstream source change applied without conflict | Focused CI pending; no device test yet |
| 37 | HD art sidebar smoothing changes (1fb03319). | 1fb03319 | integrated | Adapted in `287dbbd88`: passed the frame setting into smoothing and removed sidebar process-global state; retained B75 zoom-tracked voxel owner and Android `capture_choices()` interface | Focused CI pending; no device test yet |
| 38 | Fullscreen startup splash centering (c9ed1608). | c9ed1608 | integrated | Cherry-pick `5120b109d`; upstream splash centering correction applied without conflict | Focused CI pending; no device test yet |
| 39 | Renderer ownership refactor (PR #5550, 65768878; 95 files in reviewed merge). | PR #5550, 65768878 | deferred | The 95-file ownership migration conflicts with B75 Android/fork-owned rendering modules (movie backdrop, subtitle preview, HD units, renderer recovery and capture choices); a wholesale cherry-pick would discard Android interfaces and is not an isolated behavior fix. | No partial source retained; revisit only with an explicit owner-by-owner port and renderer regression coverage. |
| 40 | Simulation thread CPU measurement (0b46b2d3). | 0b46b2d3 | integrated | Cherry-pick `44b60004f`; wired per-job simulation CPU duration into existing fork diagnostics, preserving its GPU timer API | Focused CI pending; metrics not yet collected on device |
| 41 | Performance overlay improvements. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 42 | Diagnostics ownership refactor (PR #5542, 844f8b8b). | PR #5542, 844f8b8b | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 43 | Simulation ownership refactors. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 44 | Removal of unnecessary global state (including PRs #5553, #5559). | including PRs #5553, #5559 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 45 | Rust compiler cache disk management (04005fe7). | 04005fe7 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 46 | Audio ownership refactor (PR #5548, 2a8931ce). | PR #5548, 2a8931ce | integrated | Cherry-picked as `ae4947593`; adapted `AppAudioRuntime` ownership and call sites while preserving Iron Harbor launcher preview behavior and omitting upstream-only owner guard file. | Candidate CI pending; Android audio lifecycle/device behavior not independently verified. |
| 47 | Interface sound handling refactor (9d86bbee; PR #5544). | 9d86bbee; PR #5544 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 48 | Audio startup and restore mute handling (12c19dd8). | 12c19dd8 | integrated | Cherry-picked as `b56dd5cc6`; keeps process-start mute/suppression private and adds test constructor without changing the fork preview route. | Candidate CI pending; device audio recovery not independently verified. |
| 49 | Keyboard description text wrapping (0724252f). | 0724252f | integrated | Cherry-picked as `63a462757`; retained the B75 raster regression and added upstream six-line natural-wrap behavior. | Candidate CI pending; rendering regression filter still to be added or confirmed in workflow. |
| 50 | String table ownership refactor (2a0ea5d1; PR #5552). | 2a0ea5d1; PR #5552 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 51 | Concurrent Lightning Storms (6f43409f; optional INI LightningStormMaxConcurrent=1..20, default 1). | 6f43409f | deferred | Attempted exact cherry-pick and aborted before retaining changes. Current B75 snapshot layout is `NPATCH_SETTING_AND_SHARED_WARP_OUT`; upstream change requires intervening serialized owners/layout lineage (RFC production state, sensor centers, no-harvester option, sparse facts, WorldMap) plus concurrent storm save migration and newer Simulation APIs. Sensor item 19 is also deferred. | No partial source retained; do not enable a save-format change until approved migration lineage is adapted and regression-tested. |
| 52 | Required save-game migration updates. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 53 | Save compression changes. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 54 | Replay video recording. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 55 | Campaign movie subtitles. | 5c03777ca and follow-up subtitle commits | already implemented | `5c03777ca` is an ancestor of B75; `src/app/movie_subtitles.rs`, movie playback and fullscreen movie path already provide subtitle tracks. No duplicate feature port. Latest upstream CJK positioning/outline refinements remain a separate visual review. | Existing implementation present; no new CI evidence required for equivalence; Android movie rendering still requires device review if refined. |
| 56 | Campaign briefing diagnostics (f74895ff). | f74895ff | integrated | Cherry-picked as `36d515571`; probe output now includes each campaign mission briefing resolved through selected MISSIONMD and CSF, and campaign reader exposes optional key lookup. | Candidate CI pending; API compatibility and launcher consumer validation remain. |
| 57 | Vera Online direct login (a24bcf17). | a24bcf17 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 58 | Browser gateway WebSocket security update (94c355f4; reviewed upstream pin 8.23.0). | 94c355f4 | integrated | Cherry-picked as `a4c42b3ef`; gateway dependency and lockfile move from ws 8.22.0 to 8.23.0, the fixed release named by the upstream advisory patch. | Candidate CI pending; browser-gateway checks remain. |
| 59 | Relay panic prevention (f1c87a2e). | f1c87a2e | deferred | Current fork predates the #5504 `local_behind` and `receive_behind` code paths that this follow-up hardens. Cherry-pick conflict exposed those missing feature bodies; accepting it would silently add status-reporting functionality rather than just remove panic sites. | No partial source retained; re-evaluate if the underlying relay-behind feature is separately approved/adapted. |
| 60 | Upstream v0.4.5 version synchronization (fe4fbf20; PR #5557). | fe4fbf20; PR #5557 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |

## Candidate-specific decisions

- Upstream is not merged wholesale. Each change will be applied selectively and reviewed for conflicts with Iron Harbor controls, launcher, maps, music, Android lifecycle, caches and rendering.
- The render-resolution branch remains isolated. Its tactical raster work cannot be exposed until screen-space game UI is separated and validated at native resolution.
- Workflow dispatch from this integration branch must not publish a public release or push to `android-new`; inspect and correct workflow routing before any APK run.

## Exclusions

- IDs 01Ã¢â‚¬â€œ05 (Android ZIP game import tasks) and replacement upstream Mobile HUD are out of scope.
