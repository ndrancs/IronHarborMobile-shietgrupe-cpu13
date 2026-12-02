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
| 19 | Sensor array detection corrections (784ea77d). | 784ea77d | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 20 | Aircraft parasite ejection fix (724bab03). | 724bab03 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 21 | Secondary weapon radiation beam fix (562282a3). | 562282a3 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 22 | War factory vehicle exit fix (a1e24652). | a1e24652 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 23 | Mind-controlled building capture fix (3c746153, 2caf53d5). | 3c746153, 2caf53d5 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 24 | Infantry radiation death fix (6e64370b). | 6e64370b | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 25 | Weapon burst parity fix (4d5af600). | 4d5af600 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 26 | Submerged unit targeting fix (1159ebcd). | 1159ebcd | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 27 | Garrison kill bounty fix (0f5663d2). | 0f5663d2 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 28 | Crashing aircraft targeting and firing fix (a6556312). | a6556312 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 29 | Non-primary suicide weapon fix (30385c28). | 30385c28 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 30 | Industrial plant organic vehicle fix (b97817b6). | b97817b6 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 31 | Spawned aircraft selection fix (048e6a51). | 048e6a51 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 32 | Target immunity and attack cursor fix (f70baff0). | f70baff0 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 33 | Infantry pip frame corrections (8d9f7b27). | 8d9f7b27 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 34 | Ares disappearing Firestorm wall fix. | d4e65024 | integrated | Cherry-pick `79d6a7183`; preserved the existing B75 death-frame regression while adding the upstream neighbor-connection regression | Focused CI pending; rendering behavior not device-verified |
| 35 | Ares trench sprite rendering fix. | 32147fdd | integrated | Cherry-pick `b3d4e9399`; retained the B75 trench test and added the upstream first-frame/damaged-state case | Focused CI pending; rendering behavior not device-verified |
| 36 | Building construction animation frame fix. | ddb05e9c | integrated | Cherry-pick `026558e03`; upstream source change applied without conflict | Focused CI pending; no device test yet |
| 37 | HD art sidebar smoothing changes (1fb03319). | 1fb03319 | integrated | Adapted in `287dbbd88`: passed the frame setting into smoothing and removed sidebar process-global state; retained B75 zoom-tracked voxel owner and Android `capture_choices()` interface | Focused CI pending; no device test yet |
| 38 | Fullscreen startup splash centering (c9ed1608). | c9ed1608 | integrated | Cherry-pick `5120b109d`; upstream splash centering correction applied without conflict | Focused CI pending; no device test yet |
| 39 | Renderer ownership refactor (PR #5550, 65768878; 95 files in reviewed merge). | PR #5550, 65768878; 95 files in reviewed merge | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 40 | Simulation thread CPU measurement (0b46b2d3). | 0b46b2d3 | integrated | Cherry-pick `44b60004f`; wired per-job simulation CPU duration into existing fork diagnostics, preserving its GPU timer API | Focused CI pending; metrics not yet collected on device |
| 41 | Performance overlay improvements. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 42 | Diagnostics ownership refactor (PR #5542, 844f8b8b). | PR #5542, 844f8b8b | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 43 | Simulation ownership refactors. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 44 | Removal of unnecessary global state (including PRs #5553, #5559). | including PRs #5553, #5559 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 45 | Rust compiler cache disk management (04005fe7). | 04005fe7 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 46 | Audio ownership refactor (PR #5548, 2a8931ce). | PR #5548, 2a8931ce | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 47 | Interface sound handling refactor (9d86bbee; PR #5544). | 9d86bbee; PR #5544 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 48 | Audio startup and restore mute handling (12c19dd8). | 12c19dd8 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 49 | Keyboard description text wrapping (0724252f). | 0724252f | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 50 | String table ownership refactor (2a0ea5d1; PR #5552). | 2a0ea5d1; PR #5552 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 51 | Concurrent Lightning Storms (6f43409f; optional INI LightningStormMaxConcurrent=1..20, default 1). | 6f43409f; optional INI LightningStormMaxConcurrent=1..20, default 1 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 52 | Required save-game migration updates. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 53 | Save compression changes. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 54 | Replay video recording. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 55 | Campaign movie subtitles. | not pinned in handoff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 56 | Campaign briefing diagnostics (f74895ff). | f74895ff | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 57 | Vera Online direct login (a24bcf17). | a24bcf17 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 58 | Browser gateway WebSocket security update (94c355f4, ws 8.23.0 in reviewed revision; verify current advisories and dependency constraints). | 94c355f4, ws 8.23.0 in reviewed revision; verify current advisories and dependency constraints | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 59 | Relay panic prevention (f1c87a2e). | f1c87a2e | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |
| 60 | Upstream v0.4.5 version synchronization (fe4fbf20; PR #5557). | fe4fbf20; PR #5557 | pending | Source equivalence and dependencies not yet audited | No candidate evidence yet |

## Candidate-specific decisions

- Upstream is not merged wholesale. Each change will be applied selectively and reviewed for conflicts with Iron Harbor controls, launcher, maps, music, Android lifecycle, caches and rendering.
- The render-resolution branch remains isolated. Its tactical raster work cannot be exposed until screen-space game UI is separated and validated at native resolution.
- Workflow dispatch from this integration branch must not publish a public release or push to `android-new`; inspect and correct workflow routing before any APK run.

## Exclusions

- IDs 01Ã¢â‚¬â€œ05 (Android ZIP game import tasks) and replacement upstream Mobile HUD are out of scope.
