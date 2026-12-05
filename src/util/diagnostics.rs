//! Process-level opt-in for instrumentation that can add frame or tick work.
//!
//! Android's launcher owns the preference and sets it before the engine
//! starts. Other layers read the value through this utility boundary, so the
//! logging, render and app layers never depend on one another for the toggle.

use std::sync::atomic::{AtomicBool, Ordering};

static ADVANCED_DIAGNOSTICS: AtomicBool = AtomicBool::new(!cfg!(target_os = "android"));

/// Set the Android launcher's optional profiling preference.
pub fn set_advanced_diagnostics_enabled(enabled: bool) {
    ADVANCED_DIAGNOSTICS.store(enabled, Ordering::Release);
}

/// Whether optional profiling and automatic deterministic replay capture are enabled.
///
/// Desktop builds retain their profiling behavior; Android stays off when the
/// optional recorder was not compiled in or the launcher preference is unset.
pub fn advanced_diagnostics_enabled() -> bool {
    #[cfg(all(target_os = "android", feature = "perf"))]
    {
        ADVANCED_DIAGNOSTICS.load(Ordering::Acquire)
    }

    #[cfg(all(target_os = "android", not(feature = "perf")))]
    {
        false
    }

    #[cfg(not(target_os = "android"))]
    {
        ADVANCED_DIAGNOSTICS.load(Ordering::Acquire)
    }
}
