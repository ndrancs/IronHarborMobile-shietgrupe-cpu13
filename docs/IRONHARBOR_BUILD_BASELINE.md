# Iron Harbor Android build baseline

## Historical measurements

Both successful runs built the same source revision (`1293fb441727e2522f6a284d88faf4f108a1ee3e`) with the Android ARM64 debug workflow. The native Cargo build dominates the wall time; Gradle/JVM tests and APK packaging take about one to two minutes.

| Run | Total | ARM64 Cargo | Gradle/JVM/APK | Rust sccache | Cargo target cache |
| --- | ---: | ---: | ---: | ---: | --- |
| [45861918181](https://github.com/shietgrupe-cpu13/IronHarborMobile/actions/runs/45861918181) | 3m18s | 44s | 26s | 237 hits / 0 misses (100%) | `No cache found` |
| [45868706157](https://github.com/shietgrupe-cpu13/IronHarborMobile/actions/runs/45868706157) | 21m12s | 17m55s | 1m25s | 2 hits / 235 misses (0.84%) | `No cache found` |
| [47824748277](https://github.com/shietgrupe-cpu13/IronHarborMobile/actions/runs/47824748277) | 14m27s | 10m06s | 2m02s | 142 hits / 95 misses (59.92%) | `No cache found` |
| [50762186401](https://github.com/shietgrupe-cpu13/IronHarborMobile/actions/runs/50762186401) | 14m14s | 9m56s | 1m47s | 0 hits / 237 misses (0%) | versioned cache miss; 1s restore |

On these runs, cargo-ndk 4.1.2 was compiled from crates.io during setup (about 26–38 seconds). Run 45861918181 reported 100% sccache hits and finished the native build in 44 seconds. The next run, 46 minutes later, used the same source SHA but reported only 2 Rust hits and took 17m55s to compile. This proves the long builds are native cache misses, but the preserved logs do not identify why the sccache objects were unavailable. The workflow also reported `No cache found` for the Rust target cache in all three runs. Run 45861918181 uploaded a 399 MB Rust cache archive, but the same key missed on the later run. Cache eviction, scope behavior, or a cache-version mismatch remain possible; none is confirmed by these logs.

The workflow's daily schedule is not active for `android-development`: scheduled workflows run from the repository default branch (`main`), where this Android workflow file is absent. No scheduled runs were found.

The three runs span 3m18s to 21m12s for the same source SHA; Cargo varies from 44 seconds to 17m55s while Gradle stays between 26 seconds and 2m02s. A warm unchanged debug run can already finish under ten minutes when sccache hits, but the current workflow does not reliably preserve enough cache state. A small Rust-edit measurement is still outstanding.

## Changes in this pass

- Debug Cargo cache now retains workspace crates so the incremental `fast` profile can reuse its own compiled outputs. Shipping cache inputs remain separate and shipping artifacts remain disabled.
- The debug cache key is versioned once to avoid restoring the prior archive, which excluded workspace crates.
- The workflow now reports the exact Cargo cache hit, cargo-ndk cache/install time, native compile time, Android JVM/APK time, existing Gradle profile and sccache statistics. The manifest records the same per-phase values with the source SHA.
- The pinned cargo-ndk command now skips installation when version 4.1.2 is already present in Cargo's restored bin cache; its existing locked install remains the fallback.

Run 50762186401 is the first build after the versioned cache change: the new key missed, native compile took 9m56s, and the APK passed CI verification. It is a cold bootstrap measurement, not evidence of a speedup. Run 50768723558 is the unchanged warm-cache measurement. The first focused Linux dispatch (50762227679) reported success but matched zero tests; the workflow was corrected to invoke `tools.cargo_run`, and corrected run 50768628327 is pending. No Rust regression is claimed passed until that corrected run executes the named test.

## Build configuration verified

- Debug native artifact: ARM64 only, Cargo `fast` profile, `lto = false`, `incremental = true`; it inherits the release optimization level from `Cargo.toml`.
- Shipping native artifact: separate `shipping` profile and cache; stable release signing and APK checks remain in the shipping path.
- Gradle uses `gradle/actions/setup-gradle`, runs Android JVM tests and packages one debug APK. The observed Gradle profile totals were 26s, 1m25s and 2m02s.
- sccache v0.16.0 is active on GitHub Actions. The recorded Rust hit rate varied from 0.84% to 100%; both hit and miss counts are preserved in workflow artifacts.
