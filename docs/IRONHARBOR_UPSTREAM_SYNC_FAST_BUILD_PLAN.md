# Iron Harbor Mobile upstream sync and fast build plan

Target branch — android-development

## Goal

Keep Iron Harbor Mobile's Android experience working while selectively bringing in useful VERA20K changes. Make routine development APKs quick and reliable, including when GitHub Actions starts on a fresh runner. Keep signed shipping builds and their release checks available. This is an execution plan, and the items below still need implementation and measurement.

## Starting point

- The engine is a Rust fork of VERA20K. The Android app and native bridge live in this fork's android tree. Upstream now also maintains a separate vera20k-shell repository.
- android-arm64.yml already builds arm64 with cargo-ndk 4.1.2, Android NDK 28.2.13676358, API 26 minimum, SDK 36, Gradle caching, rust-cache and sccache.
- Debug APKs use the Cargo fast profile. Signed releases use shipping with fat LTO and one codegen unit. Keep the shipping cost off ordinary development pushes.
- The current workflow installs cargo-ndk from source on each runner and installs SDK packages during setup. Measure their actual cost along with cache restore, Rust compilation, linking and Gradle before changing them.
- The release source index and compliance procedure record source disclosure and asset checks. Preserve them.

## 1. Establish the baseline

1. Read the branch's AGENTS.md, Android bridge, Cargo manifests, Gradle configuration and Android workflow before editing.
2. Record the current fork SHA, upstream SHA and merge base. Add an upstream remote in a local checkout and inspect the diff. Do not reset the fork or overwrite Android files.
3. Collect at least three comparable CI runs when possible. Record total wall time and per-step durations, runner image, cache hits and misses, cache size, Cargo profile, toolchain versions and APK size.
4. Separate cold cache, warm unchanged build, small app-only edit, small Rust edit and dependency change. Use the same source and feature set when comparing builds.
5. Save a baseline report with run links. Treat the reported 20-minute builds as a symptom until the timing identifies the cause.

## 2. Make the development path fast

### Rust and toolchains

- Retain the fast profile for installable debug APKs. Confirm the actual inherited optimization, LTO and incremental settings from Cargo.toml.
- Cache pinned cargo-ndk installation or use a verified prebuilt distribution where available. Verify version and integrity, and fall back to the pinned locked install if necessary. Measure the improvement.
- Pin Rust and Android tools consistently. Check installed SDK/NDK versions before installing missing packages. GitHub-hosted runners are ephemeral, so measure setup time instead of assuming persistent tools.
- Keep rust-cache for reusable dependencies and appropriate target artifacts. Check actual restore/save logs and cache size. Check whether incremental workspace artifacts survive cache cleanup and can be reused across runners with different checkout paths.
- Keep sccache for eligible non-incremental compilations. Rust incremental compilation and some linking invocations cannot benefit from sccache. Read its statistics before claiming a hit-rate improvement.
- Separate debug/fast and shipping caches. Include relevant toolchain, target, profile, feature and lockfile inputs in cache identity. Never cache signing material or other secrets.
- Avoid cleaning target on ordinary builds. If a cache is corrupt, invalidate only the affected cache and rerun once. Document the cause.
- Consider splitting large Rust crates only after timings show workspace compilation dominates. Measure downstream recompilation and runtime performance before keeping the change.

### Android packaging

- Preserve Gradle's build cache and wrapper. Reuse dependency caches through the existing Gradle action without adding competing cache mechanisms.
- Build only arm64-v8a for the normal development APK. Avoid extra ABIs, desktop targets and release signing in this path.
- Run JVM unit tests and debug packaging together. Ensure native library inputs are current and never restore a stale APK as if it came from the current commit.
- Keep version, package identity, signature, native ABI, ELF and ZIP alignment, and asset-exclusion checks. Preserve the distinction between debug and release package IDs.
- Retain diagnostics on failure. Keep the APK, source SHA and checksum attached to the successful run.

### Workflow scheduling

- Keep path filters for code and build inputs. Documentation-only edits should not start an expensive Android build.
- Cancel superseded development runs for the same branch. For manual builds of different refs, use a concurrency key that includes the requested source ref so unrelated jobs do not cancel each other.
- Keep manual debug and signed release dispatch available. Keep scheduled builds only if they provide useful coverage. Do not run full shipping optimization on each push.
- Use trusted cache writers. Pull requests from untrusted branches should be read-only where applicable. Do not expose secrets to untrusted builds.
- Add a concise job summary with checkout, tool setup, cache restore, Rust build, Gradle, verification and upload times. Preserve sccache stats and Cargo timing reports for diagnostic runs.

## 3. Select upstream changes

1. Fetch upstream and inspect changes by area. Track engine, rendering, Android bridge, input, assets, networking and documentation separately.
2. Prioritize user-visible crashes, correctness and performance improvements that apply to the Android fork. Record upstream commit IDs and dependencies for each candidate.
3. Check whether a fix is already present in the fork. Classify candidates as already present, safe to cherry-pick, needs adaptation, irrelevant or blocked.
4. Apply small coherent batches on a working branch. Prefer cherry-picks when clean; adapt conflicting changes with attribution and tests. Avoid wholesale merges of upstream shell and branding files.
5. Preserve custom input, folder import, launcher integration, diagnostics and application identity. Review JNI signatures and lifecycle behavior whenever the bridge changes.
6. Maintain a sync ledger with accepted, deferred and rejected commits and reasons. Do not interpret commit count as feature completion.
7. Run focused tests for each batch, followed by an ARM64 debug APK. Use a broader regression run for changes to shared engine behavior.

## 4. Validate the Android experience

- Test fresh install, upgrade without data loss, game-folder selection, import, permissions and restart.
- Verify menus, touch gestures, selection, camera movement, pause/resume, audio and rendering on a representative Android device.
- Use user-supplied lawful game files and mods. Test vanilla and representative mod configurations, recording exact source revision, device, Android version, settings and observed limitations.
- Compare frame time, median FPS and 1% lows in repeatable scenes on the same device. Include warmup, scenario, graphics settings and sample duration. Report thermal conditions and crashes.
- Check save/load and deterministic behavior after simulation changes. Treat multiplayer compatibility as unverified until tested with matching builds.
- Keep game assets and private signing credentials out of the repository, build caches and distributed APKs.

## 5. Review release readiness

- Audit the exact shipped dependency and asset graph, including Rust, Android, native libraries, fonts and artwork. Preserve license notices and credits.
- Review Ares-derived code and GPL compatibility with qualified advice or rights-holder permission where needed. Do not assume translation or separate files resolve license questions.
- Review Phobos dependencies and attribution. Document supported features and known gaps using tested evidence.
- Follow ANDROID_RELEASE_COMPLIANCE.md and update ANDROID_RELEASE_SOURCES.md for each distributed APK. Provide the exact corresponding source and required build scripts under the applicable terms.
- Keep the fork clearly unofficial and use authorized branding. Publish no retail game files or unlicensed mod assets.
- Record source SHA, tool versions, APK SHA-256, signature verification, test results and release notes. Only use the signed shipping workflow for intended releases.

## 6. Execution order and acceptance

| Phase | Deliverable | Acceptance |
| --- | --- | --- |
| Baseline | Timing report and cache audit | Identify the largest measured delays |
| Fast CI | Tool and cache improvements | Warm debug builds measurably faster with identical verification |
| Upstream sync | Small reviewed batches and sync ledger | Focused tests pass and APK installs |
| Device validation | Reproducible test and performance report | No new observed regressions in tested scenarios |
| Release | Signed build and source record | Compliance and APK checks pass |

Aim for warm development APKs under 10 minutes where practical and measure improvement against the baseline. This is a target, not a guarantee. Cold builds may take longer. If a step remains slow, report its duration and the next measured bottleneck.

## Agent instructions

Proceed autonomously with scoped implementation of the plan. Start with baseline instrumentation and safe cache/tool-install improvements, then sync a small useful upstream batch. Keep CI caching enabled. Batch related changes and avoid repeated full builds for documentation-only edits. Run the smallest relevant local checks before requesting an APK build. Preserve current working changes and release safeguards. Report run links, timings, cache statistics, source SHAs and remaining issues. Do not claim a build or gameplay test passed without evidence.
