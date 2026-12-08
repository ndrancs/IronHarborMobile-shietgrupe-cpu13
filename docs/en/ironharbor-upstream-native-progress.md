# IronHarborMobile — Upstream-Native Android Progress (`feature/android-upstream-native`)

## 1. Branch & Baseline

- **Branch:** `feature/android-upstream-native` (remote: `vera20k-fork` / `shietgrupe-cpu13/IronHarborMobile`)
- **Upstream Base SHA (`origin/main`):** `9cab16e2a889bd313387c27e29c2aa1d38609d08` (`Let mods change single texts with strings.ini (#5843)`)
- **CI Frozen Upstream Merge SHA:** `5860d29cd833d1d1b4bf14b2745b690c27944bbd` (merged by CI `Resolve and freeze Android source` during run `47967273428`)
- **Android Packaging Identity:**
  - `applicationId`: `org.ironharbor.mobile`
  - `versionName`: `0.4.8`
  - `versionCode`: `303`
  - Build label: `B96-UPSTREAM-NATIVE`
  - Architecture: Single-process `VeraActivity` (no separate IronHarbor launcher UI / Fleet Command Hub; app opens directly into native VERA20K).

## 2. Commit History on `feature/android-upstream-native`

| Order | Commit SHA | Summary |
| --- | --- | --- |
| 1 | `ec4cbce50` | Phase 1: Single-process `VeraActivity` packaging (`org.ironharbor.mobile`, `versionCode = 303`, `B96-UPSTREAM-NATIVE`), two-root storage & JNI (`IronHarborBridge.kt`, `ironharbor_jni.rs`, `SharedDataStorage.kt`, `LauncherDataRootPointer.kt`), Rust storage/catalog/compat (`android_launcher_settings.rs`, `options_profile.rs`, `mods.rs` ENOSYS fallback, `config.rs`, `ini_roots.rs`, `case_insensitive_path.rs`, `client_install.rs`) |
| 2 | `91e7ffa68` | Phase 2: IronHarbor swipe gestures & HUD queue (`src/app/input/{touch.rs,android_hud.rs,dispatch.rs,mod.rs,android_stylus.rs}`, `src/app/handler.rs`, `android/lib_main/src/touch_hud.rs`) and editable floating HUD (`GameHud.kt`, `VeraActivity.kt`, `IronHarborHudFactory.kt`, `TouchHudOverlay.kt` with manual `KB` button, `TouchHudLayout.kt`, `TouchHudLayoutEditor.kt`, `TouchHudSettings.kt`, `TouchHudKeyLatch.kt`, unit tests) |
| 3 | `7407e2de3` | Phase 3: `src/util/ironharbor_settings.rs`, `LauncherButton::IronHarborSettings` under `Experimental` and in-game `GameControls`, decoupled hooks in `VeraActivity.kt`, unified `IronHarborSettingsDialog.kt` (9 sections), `RendererCrashGuard.kt`, `ResolutionSettings.kt`, `ImmersiveFullscreenSettings.kt`, `PerformanceCsvSettings.kt` |
| 4 | `aad669b37` | Phase 4–5: `AndroidStartupTimer` & `RendererParts::new` OpenGL ES fallback (`src/app/initialize.rs`, `android/lib_main/src/lib.rs`), `SurfaceTouchTransform.kt` & unit tests, `VeraActivity.kt` reduced-resolution touch transform + `reapplySurfaceResolutionScaling()`, `StartupDiagnostics.java`, `SessionDiagnostics.java` (`"game"` role + genuine crash tracking), `DiagnosticLogArchive.java` (`createZip` / `createZipAndSave`, `manifest.json`, rotated `ra2.log*`, secret redaction, retail asset exclusions), `CrashRecoveryDialog.kt`, `IronHarborApplication.java`, and ported Android unit test suites |
| 5 | `3f8c9aa4c` | Phase 6: CI workflow `.github/workflows/sync-upstream-android.yml`, `.github/scripts/gradle-with-network-retry.sh`, `ci/android-regression-filters.json`, `tools/android_ci_matrix.py`, `tools/android_native_fingerprint.py`, and `IronHarborBridge_*` / `VeraActivity_*` JNI export verification |
| 6 | `bd1c213c8` | CI Fix #1: Rust/Kotlin compile fixes (`shell.rs`, `handler.rs`, `IronHarborBridge.kt`, `IronHarborSettingsDialog.kt`) |
| 7 | `6c117851b` | CI Fix #2: `@JvmField` on `VeraActivity` companion hooks and `perf = ["vera20k/perf"]` feature in `android/lib_main/Cargo.toml` |
| 8 | `74b257539` | CI Fix #3: Public `SurfaceTouchTransform` / `TargetSurfaceSize`, `vera20k::app::input::android_hud` path in `touch_hud.rs`, `pub GameConfig::parse_from`, updated regression filter count (`69`) |
| 9 | `fe8f4d2c0` | CI Fix #4: Robolectric `IronHarborApplication.java` init guard, `manifest.json` UTC second precision & `DiagnosticLogArchiveTest.java` rotated log test, `pub mod input;` in `src/app/mod.rs`, `should_profile_simulation_frame` in `src/app/diagnostics/state.rs`, regression tests in `options_profile.rs` and `mods.rs` |

## 3. Implemented Architecture

1. **Direct Upstream-Native Entry (No Separate Launcher UI):**
   - `VeraActivity` is the sole launcher and game activity in a single Android process (`org.ironharbor.mobile`), removing the separate Fleet Command Hub UI while preserving IronHarbor's Android capabilities.
2. **Preserved IronHarbor Touch Gestures & Editable Floating HUD:**
   - Single-finger quick swipe-pan (`<250ms`), hold-then-drag selection box (`>=250ms`), stationary 2-finger tap right-click (`<=300ms`), and pinch-zoom.
   - `IronHarborHudFactory` / `TouchHudOverlay` replaces upstream `TouchHud` (`usesEngineTouchHud() = false`) with live layout editing, real-time key bindings, and a manual floating `KB` keyboard button.
3. **Single Upstream-Aligned Settings Entry:**
   - All upstream `Category::Experimental` and `Extensions` controls remain intact.
   - One entry (`IronHarbor Settings`) under `Experimental` and in-game `Game Controls` opens the unified `IronHarborSettingsDialog` (9 sections: storage/game root, renderer & crash guard, resolution & immersive fullscreen, floating HUD & editor, performance CSV, diagnostics, etc.).
4. **Two Independent Storage Roots (Zero Base-Game Copy):**
   - `SharedDataRoot` (`Documents/RA2Harbor/`) holds logs, diagnostics ZIPs, mods, maps, saves, profiles, and settings.
   - `GameRoot` reads the user-selected RA2/YR installation folder directly in place with zero copy/import wizard.
   - `mods.rs` handles Android `ENOSYS` file-lock errors gracefully.
5. **Renderer Safety & Fixed Reduced-Resolution Touch Alignment:**
   - `RendererCrashGuard` + `RendererParts::new` in-process OpenGL ES fallback + `RENDERER_SELECTION` telemetry record requested, initialized, and active renderer without silent misreporting.
   - `SurfaceTouchTransform` maps touch coordinates cleanly between window space and scaled fixed-resolution surfaces in `VeraActivity`.
6. **Unified Diagnostics ZIP & Next-Launch Crash Recovery:**
   - Save Full Diagnostics ZIP (`Documents/RA2Harbor/Diagnostics/`) and Share Full Diagnostics ZIP share one collector (`manifest.json`, rotated `ra2.log*`, secret redaction, perf CSV, retail asset exclusions).
   - Genuine native/JVM crash detection triggers `CrashRecoveryDialog` on next launch even if `GameRoot` SAF permission is unavailable or revoked.

## 4. CI Verification & APK Artifacts

- **Green CI Run:** [`47967273428`](https://github.com/shietgrupe-cpu13/IronHarborMobile/actions/runs/47967273428) (`sync-upstream-android.yml`, `build_type=debug`, source SHA `fe8f4d2c0ed04d50bd34e39c9e081a45fed95ac3`)
- **Job Outcomes:** 38/38 active jobs passed (with `Audit prior regression results and all filters` skipped as expected on `workflow_dispatch`):
  - `Resolve and freeze Android source` — Passed
  - `Android launcher tests` (Kotlin compile + Robolectric/JVM unit tests) — Passed
  - `ARM64 native (game)` & `ARM64 native (mappic)` (shipping ARM64 builds, JNI export checks, alignment & SHA256 verification) — Passed
  - All 6 `Native compile preflight` jobs (`host-standard`, `host-perf`, `arm64-mappic`, `arm64-game-standard`, `arm64-game-perf`) — Passed
  - All 27 `Regression` test groups — Passed
  - `Package, verify, and publish Android APK` — Passed
- **Verified APK Artifact:**
  - Artifact name: `IronHarborMobile B96-UPSTREAM-NATIVE.debug.apk`
  - Metadata artifact: `IronHarborMobile-build-metadata-fe8f4d2c0ed04d50bd34e39c9e081a45fed95ac3-1`
  - `build-manifest.txt`: `source_sha=fe8f4d2c0ed04d50bd34e39c9e081a45fed95ac3`, `upstream_sha=5860d29cd833d1d1b4bf14b2745b690c27944bbd`, `build_type=debug`, `version_name=0.4.8`, `version_code=303`
  - `SHA256SUMS.txt`: `904e197dcd5dedc0464843875bc8f0e1be88536e7551b777e2703cc234f6232a  dist/IronHarborMobile B96-UPSTREAM-NATIVE.debug.apk`

## 5. Verification Scope & Remaining Physical-Device Checks

- **Verified in CI & Unit Tests:**
  - Rust workspace & Android crate compilation (host & `aarch64-linux-android` standard/perf/mappic), all 27 Rust regression test groups, Android Kotlin/Java compilation, Robolectric JVM unit tests (`SurfaceTouchTransformTest`, `DiagnosticLogArchiveTest`, HUD/layout/settings tests), JNI export verification (`IronHarborBridge_*` and `VeraActivity_*`), and signed/aligned ARM64 APK packaging.
- **Pending Physical-Device Validation (not runnable in headless CI / no local `adb` device attached):**
  - End-to-end install & launch on target hardware: **Infinix X6871 (Mali MT6895)**, **Xiaomi 2412DPC0AG**, and additional Adreno devices.
  - On-device Vulkan initialization vs. `RendererCrashGuard` in-process OpenGL ES fallback and shader compilation stability.
  - Live touch-gesture feel, `SurfaceTouchTransform` accuracy at reduced resolution presets, `TouchHudOverlay` layout editor persistence, and `KB` IME toggle.
  - Live SAF `GameRoot` selection, `Documents/RA2Harbor/` persistence, in-game `Experimental -> IronHarbor Settings` dialog interaction, and `CrashRecoveryDialog` next-launch recovery flow.
