//! Android resident-memory sampling and best-effort Bionic allocator purge.

#![cfg_attr(not(target_os = "android"), allow(dead_code))]

/// Bionic `mallopt` requests: `M_PURGE` is available from API 28 and
/// `M_PURGE_ALL` (`-104`, not `M_MEMTAG_TUNING` at `-102`) from API 34.
/// Older releases reject unknown options without changing allocator state.
/// Source: https://android.googlesource.com/platform/bionic/+/refs/heads/main/libc/include/malloc.h
#[cfg(target_os = "android")]
const M_PURGE: i32 = -101;
#[cfg(target_os = "android")]
const M_PURGE_ALL: i32 = -104;

#[cfg(target_os = "android")]
unsafe extern "C" {
    fn mallopt(param: i32, value: i32) -> i32;
}

/// Return allocator pages freed by completed atlas work to the OS when Bionic
/// supports the request. This is best-effort and never changes game resources.
#[cfg(target_os = "android")]
pub(crate) fn release_free_memory() {
    // SAFETY: Bionic's documented mallopt requests take integer arguments and
    // retain no pointer. Unsupported API-level options return zero/no-op.
    unsafe {
        mallopt(M_PURGE_ALL, 0);
        mallopt(M_PURGE, 0);
    }
}

/// `(VmHWM, VmRSS)` in KiB: process peak and current resident size.
pub(crate) fn resident_kib() -> Option<(u64, u64)> {
    parse_status(&std::fs::read_to_string("/proc/self/status").ok()?)
}

fn parse_status(status: &str) -> Option<(u64, u64)> {
    let field = |name: &str| -> Option<u64> {
        status
            .lines()
            .find_map(|line| line.strip_prefix(name)?.strip_prefix(':'))?
            .split_whitespace()
            .next()?
            .parse()
            .ok()
    };
    Some((field("VmHWM")?, field("VmRSS")?))
}

/// Emit one bounded memory sample after a major atlas stage.
pub(crate) fn log_resident(stage: &str) {
    match resident_kib() {
        Some((peak, now)) => log::info!(
            "Memory after {stage}: peak VmHWM={} MiB, resident VmRSS={} MiB",
            peak / 1024,
            now / 1024
        ),
        None => log::info!("Memory after {stage}: /proc/self/status unavailable"),
    }
}

#[cfg(test)]
mod tests {
    use super::parse_status;

    #[test]
    fn parses_process_peak_and_current_resident_memory() {
        let status = "Name:\tvera\nVmPeak:\t 4000000 kB\nVmHWM:\t 3440000 kB\nVmRSS:\t  990000 kB\nThreads:\t12\n";
        assert_eq!(parse_status(status), Some((3_440_000, 990_000)));
        assert_eq!(parse_status("Name:\tvera\n"), None);
    }
}
