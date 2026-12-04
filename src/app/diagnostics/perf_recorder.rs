//! The perf build's per-frame CSV recorder.
//!
//! Compiled only with the `perf` feature. It writes one row per rendered
//! frame to `perf/perf-<unix_nanos>-<pid>.csv` under the process data folder
//! (or the working directory), with every SIM phase, render phase, path batch
//! counter, process counter and the GPU mean. All of these are derived timing
//! owned outside the simulation; nothing here is hashed or affects gameplay.
//!
//! Android ships the recorder behind its persistent launcher opt-in, default
//! off; desktop `perf` builds keep their existing always-on recording behavior.
//! SIM/render clocks and GPU sampling remain idle on Android until enabled.

use std::fs::File;
use std::io::{BufWriter, Write as _};
use std::path::PathBuf;
use std::sync::atomic::{AtomicBool, Ordering};

use vera20k_core::sim::frame_profile::{FramePhases, PHASE_KEYS};
use vera20k_core::sim::movement::PathBatchStats;

use crate::app::presentation::render::RENDER_PHASE_KEYS;
use crate::app::presentation::render::RenderPhases;
use crate::app::process_stats::ProcessStatsSampler;
use crate::util::time::Duration;

/// Flush the buffered CSV every this many frames, besides `Drop`.
const FLUSH_EVERY: u64 = 120;
const MAX_SESSION_CSV_BYTES: u64 = 8 * 1024 * 1024;
const MAX_PERF_HISTORY_BYTES: u64 = 20 * 1024 * 1024;
const MAX_PERF_SESSIONS: usize = 3;

/// Optional frame polling is completely idle until the launcher opts in.
static ADVANCED_DIAGNOSTICS: AtomicBool = AtomicBool::new(!cfg!(target_os = "android"));

pub(crate) fn set_advanced_diagnostics_enabled(enabled: bool) {
    ADVANCED_DIAGNOSTICS.store(enabled, Ordering::Release);
}

pub(crate) fn advanced_diagnostics_enabled() -> bool {
    ADVANCED_DIAGNOSTICS.load(Ordering::Acquire)
}

pub(crate) fn prune_retained_history() {
    let root = crate::util::platform_dir::get()
        .map(PathBuf::from)
        .or_else(|| std::env::current_dir().ok())
        .unwrap_or_default();
    retain_perf_history(&root.join("perf"));
}

/// The SIM-side part of one perf row, captured at the tick's tail where the
/// live runtime is guaranteed home. Kept by the [`PerfRecorder`] so the
/// present — which may run beside a lent tick, when `home_runtime()` is
/// `None` — can read the most recently committed tick instead of seeing an
/// empty snapshot. This is what keeps the CSV from being ~99% blank under
/// load.
#[derive(Clone, Copy)]
struct PerfTickSnapshot {
    tick: u64,
    binary_frame: u32,
    objects: usize,
    houses: usize,
    sim: Option<(FramePhases, Duration)>,
    path: Option<PathBatchStats>,
}

/// One frame's worth of recorded values, gathered by
/// [`PerfRecorder::record_frame`] from snapshots and derived ledgers only.
struct PerfRow {
    pub tick: u64,
    pub binary_frame: u32,
    pub wall_ms: f64,
    pub objects: usize,
    pub houses: usize,
    /// The most recent completed SIM frame and its whole span.
    pub sim: Option<(FramePhases, Duration)>,
    pub render: Option<RenderPhases>,
    pub path: Option<PathBatchStats>,
    /// GPU mean from the destructive readback (windowed, lags a few frames).
    pub gpu_ms: Option<f32>,
}

pub(crate) struct PerfRecorder {
    writer: Option<BufWriter<File>>,
    /// The CSV is created at the first recorded frame, not at construction, so
    /// a state that never presents a match frame (a unit test, a menu-only
    /// session) leaves no empty file behind.
    opened: bool,
    frames: u64,
    bytes_written: u64,
    session_manifest: Option<PathBuf>,
    /// Own sampler so recording never competes with the dashboard's sampler.
    process: ProcessStatsSampler,
    /// The latest committed tick's SIM snapshot, written at the tick tail
    /// (runtime home) and read at present time (runtime may be lent). Keeps
    /// the CSV's SIM columns populated while a tick is on the SIM thread.
    last_tick: Option<PerfTickSnapshot>,
}

impl Default for PerfRecorder {
    fn default() -> Self {
        Self::new()
    }
}

impl PerfRecorder {
    pub(crate) fn new() -> Self {
        // Prune closed sessions even when this process keeps advanced sampling
        // off. This runs once with app state construction, never in the frame loop.
        #[cfg(target_os = "android")]
        prune_retained_history();
        Self {
            writer: None,
            opened: false,
            frames: 0,
            bytes_written: 0,
            session_manifest: None,
            process: ProcessStatsSampler::default(),
            last_tick: None,
        }
    }

    /// Capture the committed tick's SIM snapshot. Called at the tick's tail,
    /// where the runtime is home; the rows of the draws that follow read it.
    pub(crate) fn note_committed_tick(&mut self, simulation: &crate::sim::world::Simulation) {
        if !ADVANCED_DIAGNOSTICS.load(Ordering::Acquire) {
            return;
        }
        self.last_tick = Some(PerfTickSnapshot {
            tick: simulation.session().tick(),
            binary_frame: simulation.session().binary_frame(),
            objects: simulation.entities().len(),
            houses: simulation.houses().len(),
            sim: simulation.frame_profile().last_frame(),
            path: simulation.path_batch_stats(),
        });
    }

    /// Record one presented in-game frame: its wall time, render phases and
    /// GPU mean (from the destructive, windowed readback).
    ///
    /// The SIM fields come from the snapshot captured at the last committed
    /// tick's tail, not from `home_runtime()` — while a tick is lent to the
    /// SIM thread the runtime is away, and reading it here left ~99% of rows
    /// blank under load. The snapshot persists across all draws of that tick
    /// instead. It is the most recent tick, not a sum of the ticks this
    /// picture spans: a "where the frame went" diagnostic, not a billing
    /// ledger.
    pub(crate) fn record_frame(&mut self, wall_ms: f64, render: RenderPhases, gpu_ms: Option<f32>) {
        if !ADVANCED_DIAGNOSTICS.load(Ordering::Acquire) {
            return;
        }
        let (tick, binary_frame, objects, houses, sim, path) = match self.last_tick {
            Some(snap) => (
                snap.tick,
                snap.binary_frame,
                snap.objects,
                snap.houses,
                snap.sim,
                snap.path,
            ),
            None => (0, 0, 0, 0, None, None),
        };
        self.record(PerfRow {
            tick,
            binary_frame,
            wall_ms,
            objects,
            houses,
            sim,
            render: Some(render),
            path,
            gpu_ms,
        });
    }

    fn open() -> Option<File> {
        let mut dir = crate::util::platform_dir::get()
            .map(PathBuf::from)
            .unwrap_or_else(|| std::env::current_dir().unwrap_or_default());
        dir.push("perf");
        if let Err(error) = std::fs::create_dir_all(&dir) {
            log::warn!("perf: cannot create {}: {error}", dir.display());
            return None;
        }
        let name = format!(
            "perf-{}-{}.csv",
            std::time::SystemTime::now()
                .duration_since(std::time::UNIX_EPOCH)
                .map_or(0, |d| d.as_nanos()),
            std::process::id()
        );
        let path = dir.join(name);
        match File::create(&path) {
            Ok(mut file) => {
                let header = Self::header();
                if let Err(error) = file.write_all(header.as_bytes()) {
                    log::warn!("perf: cannot write header to {}: {error}", path.display());
                    return None;
                }
                let Some(file_name) = path.file_name().and_then(|name| name.to_str()) else {
                    return None;
                };
                crate::util::logging::set_session_perf_csv(file_name);
                log::info!("perf: recording to {}", path.display());
                Some(file)
            }
            Err(error) => {
                log::warn!("perf: cannot create {}: {error}", path.display());
                None
            }
        }
    }

    /// The CSV header: base columns, then 30 SIM phases + total, 14 render
    /// phases, 11 path-batch counters, 5 process counters, and the GPU mean.
    fn header() -> String {
        let mut columns = vec![
            "tick".to_owned(),
            "binary_frame".to_owned(),
            "wall_ms".to_owned(),
            "objects".to_owned(),
            "houses".to_owned(),
        ];
        columns.extend(PHASE_KEYS.iter().map(|key| format!("sim_{key}")));
        columns.push("sim_total_ms".to_owned());
        columns.extend(RENDER_PHASE_KEYS.iter().map(|key| format!("render_{key}")));
        columns.extend([
            "path_waiting".to_owned(),
            "path_searched".to_owned(),
            "path_answered".to_owned(),
            "path_left_out".to_owned(),
            "path_steps".to_owned(),
            "path_urgency2_steps".to_owned(),
            "path_urgency1_steps".to_owned(),
            "path_last_ms".to_owned(),
            "path_mean_ms".to_owned(),
            "path_peak_ms".to_owned(),
            "path_samples".to_owned(),
        ]);
        columns.extend([
            "cpu_percent".to_owned(),
            "cpu_cores".to_owned(),
            "threads".to_owned(),
            "working_set_mb".to_owned(),
            "peak_working_set_mb".to_owned(),
            "gpu_ms".to_owned(),
        ]);
        format!("{}\n", columns.join(","))
    }

    /// Format one row. `process` is sampled here so the recorder owns it.
    fn row(&mut self, sample: PerfRow) -> String {
        let ms = |duration: Duration| format!("{:.3}", duration.as_secs_f64() * 1000.0);
        let mut values = vec![
            sample.tick.to_string(),
            sample.binary_frame.to_string(),
            format!("{:.3}", sample.wall_ms),
            sample.objects.to_string(),
            sample.houses.to_string(),
        ];
        match sample.sim {
            Some((phases, total)) => {
                for slot in 0..PHASE_KEYS.len() {
                    values.push(ms(phases.get(slot)));
                }
                values.push(ms(total));
            }
            None => values.extend(std::iter::repeat_n(String::new(), PHASE_KEYS.len() + 1)),
        }
        match sample.render {
            Some(phases) => values.extend(
                phases
                    .spans()
                    .into_iter()
                    .map(|span| format!("{:.3}", span.as_secs_f64() * 1000.0)),
            ),
            None => values.extend(std::iter::repeat_n(String::new(), RENDER_PHASE_KEYS.len())),
        }
        match sample.path {
            Some(path) => values.extend([
                path.waiting.to_string(),
                path.searched.to_string(),
                path.answered.to_string(),
                path.left_out.to_string(),
                path.steps.to_string(),
                path.urgency2_steps.to_string(),
                path.urgency1_steps.to_string(),
                format!("{:.3}", path.last_ms),
                format!("{:.3}", path.mean_ms),
                format!("{:.3}", path.peak_ms),
                path.samples.to_string(),
            ]),
            None => values.extend(std::iter::repeat_n(String::new(), 11)),
        }
        let process = self.process.sample();
        values.extend([
            format!("{:.2}", process.cpu_percent),
            process.cpu_cores.to_string(),
            process.threads.to_string(),
            format!("{:.1}", process.working_set_mb),
            format!("{:.1}", process.peak_working_set_mb),
        ]);
        values.push(
            sample
                .gpu_ms
                .map_or_else(String::new, |ms| format!("{ms:.3}")),
        );
        format!("{}\n", values.join(","))
    }

    fn record(&mut self, sample: PerfRow) {
        #[cfg(target_os = "android")]
        if self.bytes_written >= MAX_SESSION_CSV_BYTES {
            ADVANCED_DIAGNOSTICS.store(false, Ordering::Release);
            return;
        }
        // Build the row first: it mutably borrows self (process sampler). Only
        // then take the writer, so the two mutable borrows do not overlap.
        let row = self.row(sample);
        if !self.opened {
            self.opened = true;
            self.writer = Self::open().map(BufWriter::new);
            self.bytes_written = self.writer.as_ref()
                .and_then(|writer| writer.get_ref().metadata().ok())
                .map_or(0, |metadata| metadata.len());
            if self.writer.is_some() {
                let root = crate::util::platform_dir::get()
                    .map(PathBuf::from)
                    .or_else(|| std::env::current_dir().ok())
                    .unwrap_or_default();
                self.session_manifest = Some(root.join("perf/current-session.properties"));
            }
        }
        #[cfg(target_os = "android")]
        if self.bytes_written.saturating_add(row.len() as u64) > MAX_SESSION_CSV_BYTES {
            log::warn!("perf: session reached its 8 MiB limit; disabling optional recording");
            ADVANCED_DIAGNOSTICS.store(false, Ordering::Release);
            return;
        }
        let failed = match self.writer.as_mut() {
            Some(writer) => writer.write_all(row.as_bytes()).is_err(),
            None => return,
        };
        if failed {
            log::warn!("perf: write failed; disabling recorder");
            self.writer = None;
            return;
        }
        self.bytes_written = self.bytes_written.saturating_add(row.len() as u64);
        self.frames += 1;
        #[cfg(target_os = "android")]
        if self.bytes_written == MAX_SESSION_CSV_BYTES {
            ADVANCED_DIAGNOSTICS.store(false, Ordering::Release);
        }
        if self.frames % FLUSH_EVERY == 0 {
            self.flush();
        }
    }

    pub(crate) fn flush(&mut self) {
        if let Some(writer) = self.writer.as_mut()
            && let Err(error) = writer.flush()
        {
            log::warn!("perf: flush failed: {error}");
        }
    }
}

fn retain_perf_history(directory: &std::path::Path) {
    let Ok(entries) = std::fs::read_dir(directory) else { return };
    let mut sessions = entries
        .flatten()
        .filter_map(|entry| {
            let path = entry.path();
            let name = path.file_name()?.to_str()?.to_owned();
            let stem = name.strip_prefix("perf-")?.strip_suffix(".csv")?;
            let (stamp, pid) = stem.split_once('-')?;
            if stamp.is_empty() || pid.is_empty()
                || !stamp.bytes().all(|byte| byte.is_ascii_digit())
                || !pid.bytes().all(|byte| byte.is_ascii_digit())
                || !entry.file_type().ok()?.is_file()
            {
                return None;
            }
            let bytes = entry.metadata().ok()?.len();
            Some((path, name, bytes))
        })
        .collect::<Vec<_>>();
    sessions.sort_by(|left, right| left.1.cmp(&right.1));
    let mut retained_bytes = 0_u64;
    let mut retained_count = 0_usize;
    for (path, _, bytes) in sessions.into_iter().rev() {
        if retained_count < MAX_PERF_SESSIONS - 1
            && retained_bytes.saturating_add(bytes)
                <= MAX_PERF_HISTORY_BYTES - MAX_SESSION_CSV_BYTES
        {
            retained_count += 1;
            retained_bytes = retained_bytes.saturating_add(bytes);
        } else if let Err(error) = std::fs::remove_file(path) {
            log::warn!("perf: could not prune an old session: {error}");
        }
    }
}

impl Drop for PerfRecorder {
    fn drop(&mut self) {
        self.flush();
        crate::util::logging::finish_diagnostic_session("completed");
    }
}

#[cfg(all(test, tests_app))]
mod tests {
    use super::*;

    static ADVANCED_MODE_TEST_LOCK: std::sync::Mutex<()> = std::sync::Mutex::new(());

    #[test]
    fn phase_key_tables_are_consistent() {
        // The recorder zips these tables with the ledgers' span arrays; a
        // mismatch would silently misalign every CSV column.
        assert_eq!(
            PHASE_KEYS.len(),
            vera20k_core::sim::frame_profile::PHASE_COUNT
        );
        assert_eq!(RENDER_PHASE_KEYS.len(), RenderPhases::COUNT);
    }

    #[test]
    fn header_has_all_columns_in_order() {
        let header = PerfRecorder::header();
        let columns: Vec<&str> = header.trim_end().split(',').collect();
        assert_eq!(
            columns.len(),
            5 + PHASE_KEYS.len() + 1 + RENDER_PHASE_KEYS.len() + 11 + 5 + 1
        );
        assert_eq!(
            &columns[..5],
            &["tick", "binary_frame", "wall_ms", "objects", "houses"]
        );
        assert_eq!(columns[5], "sim_commands_ingress");
        assert_eq!(columns[5 + PHASE_KEYS.len()], "sim_total_ms");
        assert_eq!(columns[6 + PHASE_KEYS.len()], "render_snapshot");
        assert_eq!(columns.last().copied(), Some("gpu_ms"));
    }

    #[test]
    fn a_new_recorder_creates_no_file_until_a_frame_is_recorded() {
        let recorder = PerfRecorder::new();
        assert!(!recorder.opened);
        assert!(recorder.writer.is_none());
    }

    #[test]
    fn advanced_sampling_stays_off_until_explicitly_enabled() {
        let _guard = ADVANCED_MODE_TEST_LOCK
            .lock()
            .unwrap_or_else(|error| error.into_inner());
        let was_enabled = advanced_diagnostics_enabled();
        set_advanced_diagnostics_enabled(false);
        assert!(!advanced_diagnostics_enabled());
        set_advanced_diagnostics_enabled(true);
        assert!(advanced_diagnostics_enabled());
        set_advanced_diagnostics_enabled(was_enabled);
    }

    #[test]
    fn advanced_off_does_not_poll_or_create_a_recording() {
        let _guard = ADVANCED_MODE_TEST_LOCK
            .lock()
            .unwrap_or_else(|error| error.into_inner());
        let was_enabled = advanced_diagnostics_enabled();
        set_advanced_diagnostics_enabled(false);

        let mut recorder = PerfRecorder::new();
        recorder.record_frame(16.0, RenderPhases::default(), None);

        assert!(!recorder.opened);
        assert!(recorder.writer.is_none());
        assert!(recorder.process.last_instant.is_none());
        assert_eq!(recorder.frames, 0);
        set_advanced_diagnostics_enabled(was_enabled);
    }

    #[cfg(target_os = "linux")]
    #[test]
    fn process_sampling_reads_linux_proc_metrics() {
        let mut sampler = ProcessStatsSampler::default();
        let sample = sampler.sample();

        assert!(sample.working_set_mb > 0.0);
        assert!(sample.peak_working_set_mb >= sample.working_set_mb);
        assert!(sample.threads > 0);
    }

    #[test]
    fn retained_history_keeps_only_two_recent_sessions_and_stays_within_budget() {
        let directory = std::env::temp_dir().join(format!(
            "vera20k-perf-retention-{}-{}",
            std::process::id(),
            std::time::SystemTime::now()
                .duration_since(std::time::UNIX_EPOCH)
                .map_or(0, |duration| duration.as_nanos())
        ));
        std::fs::create_dir_all(&directory).unwrap();
        let old = directory.join("perf-100-1.csv");
        let middle = directory.join("perf-200-1.csv");
        let recent = directory.join("perf-300-1.csv");
        for path in [&old, &middle, &recent] {
            std::fs::write(path, b"header\n").unwrap();
        }
        let oversized = directory.join("perf-400-1.csv");
        std::fs::File::create(&oversized)
            .unwrap()
            .set_len(MAX_PERF_HISTORY_BYTES - MAX_SESSION_CSV_BYTES + 1)
            .unwrap();

        retain_perf_history(&directory);

        assert!(!old.exists());
        assert!(middle.exists());
        assert!(recent.exists());
        assert!(!oversized.exists());
        assert!(std::fs::read_dir(&directory).unwrap().flatten().count() <= MAX_PERF_SESSIONS - 1);
        std::fs::remove_dir_all(directory).unwrap();
    }

    fn perf_row(with_sim: bool) -> PerfRow {
        let sim = if with_sim {
            let mut phases = FramePhases::default();
            phases.set(0, Duration::from_millis(2));
            Some((phases, Duration::from_millis(40)))
        } else {
            None
        };
        PerfRow {
            tick: 7,
            binary_frame: 7,
            wall_ms: 16.5,
            objects: 100,
            houses: 30,
            sim,
            render: None,
            path: None,
            gpu_ms: Some(3.25),
        }
    }

    #[test]
    fn a_snapshot_row_has_populated_sim_cells_and_one_without_does_not() {
        let mut recorder = PerfRecorder {
            writer: None,
            opened: true,
            frames: 0,
            bytes_written: 0,
            session_manifest: None,
            process: ProcessStatsSampler::default(),
            last_tick: None,
        };
        let with = recorder.row(perf_row(true));
        let cells: Vec<&str> = with.trim_end().split(',').collect();
        // Base 5, then 30 sim phases + total all present when snapshot exists.
        assert_eq!(cells[5], "2.000", "first SIM phase from the snapshot");
        assert_eq!(cells[5 + PHASE_KEYS.len()], "40.000", "SIM total from the snapshot");
        let without = recorder.row(perf_row(false));
        let cells: Vec<&str> = without.trim_end().split(',').collect();
        assert_eq!(cells[5], "", "no snapshot leaves SIM cells blank");
        assert_eq!(cells[5 + PHASE_KEYS.len()], "", "and no SIM total");
        // Both rows keep the base columns and the GPU value.
        assert_eq!(cells[0], "7");
        assert_eq!(cells[3], "100", "objects");
        assert_eq!(cells[4], "30", "houses");
        assert_eq!(cells.last().copied(), Some("3.250"));
    }
}
