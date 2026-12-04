//! Logging initialization helpers.
//!
//! Binaries route `log` records into a file under `logs/` in the current
//! working directory, or to stderr. Each record is one line,
//! `[2026-10-18T20:44:36Z INFO  module::path] message`, with the time in UTC.
//! The live log stays at `<log-dir>/<name>.log`, like Forge's `latest.log`, so
//! readers that follow one path keep working. Android uses `Logs/` and rotates
//! 2 MiB segments with two retained archives; desktop keeps its 10 MiB/20-run
//! policy. Each start-up and mid-run rotation prunes only that dedicated path.
//!
//! `RUST_LOG` filters records as env_logger did: comma-separated directives,
//! each a level (`warn`), a target prefix (`vera20k_core::sim`, all levels) or
//! both (`wgpu_hal=error`); the longest matching prefix wins. A `/text` suffix
//! keeps only messages containing `text`.

use crate::util::time::{SystemTime, UNIX_EPOCH};
use std::backtrace::Backtrace;
use std::fs::{self, File, OpenOptions};
use std::io::{self, Read, Seek, SeekFrom, Write};
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Mutex, OnceLock};

use log::{LevelFilter, Log, Metadata, Record};

/// Whether a panic is writing `except.txt`: the panic hook has no receiver
/// and runs on whichever thread panicked, so the claim is a process-wide
/// atomic.
static EXCEPTION_DUMP_ACTIVE: AtomicBool = AtomicBool::new(false);
static NEXT_LEGACY_ARCHIVE: std::sync::atomic::AtomicU64 =
    std::sync::atomic::AtomicU64::new(0);
/// The file [`init_file_logger`] opened, for messages that point the player
/// at it.
static LOG_FILE: OnceLock<PathBuf> = OnceLock::new();
#[cfg(target_os = "android")]
static SESSION_MANIFEST: OnceLock<PathBuf> = OnceLock::new();

#[cfg(feature = "telemetry")]
#[path = "logging_telemetry.rs"]
mod telemetry;
#[cfg(feature = "telemetry")]
pub use telemetry::{enable_telemetry_capture, ring};

/// Install a logger that appends to `logs/<name>.log`.
///
/// Honors `RUST_LOG` and defaults to `info` when the variable is unset.
/// Returns the resolved log file path on success.
pub fn init_file_logger(name: &str) -> io::Result<PathBuf> {
    // A platform that hands the engine a data directory (Android) keeps its
    // logs there; desktop launches keep the working-directory convention.
    let data_dir = match crate::util::platform_dir::get() {
        Some(dir) => dir.to_path_buf(),
        None => std::env::current_dir()?,
    };
    let mut log_dir = data_dir.clone();
    #[cfg(target_os = "android")]
    log_dir.push("Logs");
    #[cfg(not(target_os = "android"))]
    log_dir.push("logs");
    fs::create_dir_all(&log_dir)?;

    // A new game process must not export a previous process's performance
    // recording as its current session. The perf build writes this pointer
    // only after its opt-in recorder creates a fresh CSV.
    #[cfg(target_os = "android")]
    if name == "ra2" {
        let perf_dir = data_dir.join("perf");
        if let Err(error) = fs::create_dir_all(&perf_dir) {
            eprintln!("Could not prepare the diagnostics session folder: {error}");
        }
        let current = perf_dir.join("current-session.properties");
        if let Err(error) = fs::remove_file(&current)
            && error.kind() != io::ErrorKind::NotFound
        {
            eprintln!("Could not reset the current diagnostics session: {error}");
        }
        let session_id = format!(
            "{}-{}",
            SystemTime::now()
                .duration_since(UNIX_EPOCH)
                .map_or(0, |duration| duration.as_nanos()),
            std::process::id()
        );
        #[cfg(all(feature = "perf", target_os = "android"))]
        let advanced_diagnostics = crate::app::diagnostics::perf_recorder::advanced_diagnostics_enabled();
        #[cfg(not(all(feature = "perf", target_os = "android")))]
        let advanced_diagnostics = false;
        let _ = SESSION_MANIFEST.set(current.clone());
        let manifest = format!(
            "session_id={session_id}\nstatus=active\nstarted_unix_nanos={}\nlog_file={name}.log\nlog_archives=\nperf_csv=\nadvanced_diagnostics={advanced_diagnostics}\nrenderer=unknown\ndevice=unknown\nos=android\nmap=unknown\nmod=unknown\nbuild_version={}\nsource_sha={}\nplatform={}/{}\n",
            SystemTime::now()
                .duration_since(UNIX_EPOCH)
                .map_or(0, |duration| duration.as_nanos()),
            env!("CARGO_PKG_VERSION"),
            option_env!("SOURCE_SHA").unwrap_or("unknown"),
            std::env::consts::OS,
            std::env::consts::ARCH
        );
        let temporary = current.with_extension("properties.partial");
        if fs::write(&temporary, manifest).is_ok() {
            let _ = fs::rename(temporary, current);
        }
    }

    // `ra2.log` is the live file, like Forge's `latest.log`: every reader in
    // the game, the docs and the tooling follows this one path. Slice the
    // previous run aside before opening a fresh one so the name is stable.
    let log_path = log_dir.join(format!("{name}.log"));
    #[cfg(target_os = "android")]
    if name == "ra2" {
        archive_legacy_rotations(
            &log_dir,
            name,
            SystemTime::now(),
            KEPT_LOG_RUNS,
            LOG_ROLL_OVER_BYTES,
        );
    }
    if let Err(error) = archive_live_log(&log_path, name, SystemTime::now()) {
        eprintln!("Could not archive the previous log: {error}");
    }
    prune_old_logs(&log_dir, name, KEPT_LOG_RUNS);

    let file = RollingFile::open(log_path.clone(), name.to_owned(), LOG_ROLL_OVER_BYTES)?;

    // Suppress wgpu_hal's per-frame "Suboptimal present" warnings which
    // flood the log (~100K+ lines per session on AMD Vulkan).
    install("info,wgpu_hal=error", Destination::File(Mutex::new(file)))
        .map_err(|error| io::Error::other(error.to_string()))?;

    let _ = LOG_FILE.set(log_path.clone());
    Ok(log_path)
}

/// Convert pre-session numbered rotations to the bounded dated archive format.
/// Android's old `ra2.log.N` files predate session manifests and must never be
/// mistaken for the new process's logs.
fn archive_legacy_rotations(
    directory: &Path,
    name: &str,
    now: SystemTime,
    keep: usize,
    max_bytes: u64,
) {
    let prefix = format!("{name}.log.");
    let Ok(entries) = fs::read_dir(directory) else { return };
    let mut rotations = entries
        .flatten()
        .filter_map(|entry| {
            let file_type = entry.file_type().ok()?;
            if !file_type.is_file() {
                return None;
            }
            let path = entry.path();
            let file_name = path.file_name()?.to_str()?;
            let suffix = file_name.strip_prefix(&prefix)?;
            let order = suffix.parse::<u32>().ok()?;
            Some((order, path))
        })
        .collect::<Vec<_>>();
    rotations.sort_by(|left, right| right.0.cmp(&left.0));
    for (_, path) in rotations {
        if let Err(error) = archive_legacy_rotation(&path, name, now, max_bytes) {
            eprintln!("Could not archive legacy log {}: {error}", path.display());
        }
    }
    prune_old_logs(directory, name, keep);
}

fn archive_legacy_rotation(
    path: &Path,
    name: &str,
    now: SystemTime,
    max_bytes: u64,
) -> io::Result<Option<PathBuf>> {
    let size = fs::metadata(path)?.len();
    if size <= max_bytes {
        return archive_live_log(path, name, now);
    }

    let marker = format!("[Earlier legacy bytes omitted; final {max_bytes} bytes follow.]\n");
    let tail_bytes = max_bytes.saturating_sub(marker.len() as u64);
    let nonce = NEXT_LEGACY_ARCHIVE.fetch_add(1, Ordering::Relaxed);
    let temporary = path.with_file_name(format!(
        ".{name}-legacy-{}-{nonce}.partial",
        std::process::id()
    ));
    let mut source = File::open(path)?;
    source.seek(SeekFrom::Start(size.saturating_sub(tail_bytes)))?;
    let mut output = OpenOptions::new()
        .write(true)
        .create_new(true)
        .open(&temporary)?;
    output.write_all(marker.as_bytes())?;
    io::copy(&mut source.take(tail_bytes), &mut output)?;
    output.flush()?;
    drop(output);

    match archive_live_log(&temporary, name, now) {
        Ok(Some(archive)) => {
            if let Err(error) = fs::remove_file(path) {
                eprintln!("Could not remove compacted legacy log {}: {error}", path.display());
            }
            Ok(Some(archive))
        }
        Ok(None) => {
            let _ = fs::remove_file(temporary);
            Ok(None)
        }
        Err(error) => {
            let _ = fs::remove_file(temporary);
            Err(error)
        }
    }
}

/// Add the optional recorder's exact CSV to the current game process manifest.
pub fn set_session_perf_csv(file_name: &str) {
    #[cfg(target_os = "android")]
    {
    if !file_name.starts_with("perf-") || !file_name.ends_with(".csv")
        || file_name.contains('/') || file_name.contains('\\')
    {
        return;
    }
    update_session_property("perf_csv", file_name);
    // A session that actually produced a performance recording was running
    // advanced diagnostics, even if an earlier manifest snapshot was stale.
    update_session_property("advanced_diagnostics", "true");
    }
    #[cfg(not(target_os = "android"))]
    let _ = file_name;
}

/// Record the actual adapter selected by wgpu after the Android session starts.
pub fn set_session_renderer(backend: &str, adapter: &str) {
    #[cfg(target_os = "android")]
    {
        let clean = |value: &str| -> String {
            value
                .chars()
                .filter(|character| !character.is_control())
                .take(96)
                .collect()
        };
        update_session_property("renderer", &clean(&format!("{backend}: {adapter}")));
    }
    #[cfg(not(target_os = "android"))]
    let _ = (backend, adapter);
}

/// Record a bounded Android device and OS description from the host activity.
pub fn set_session_device(device: &str) {
    #[cfg(target_os = "android")]
    {
        let clean: String = device.chars().filter(|character| !character.is_control()).take(128).collect();
        update_session_property("device", &clean);
    }
    #[cfg(not(target_os = "android"))]
    let _ = device;
}

/// Record path-free active map and mod labels for the game session.
pub fn set_session_context(map: &str, mod_name: &str) {
    #[cfg(target_os = "android")]
    {
        let clean = |value: &str| -> String {
            value.chars().filter(|character| !character.is_control()).take(128).collect()
        };
        update_session_property("map", &clean(map));
        update_session_property("mod", &clean(mod_name));
    }
    #[cfg(not(target_os = "android"))]
    let _ = (map, mod_name);
}

/// Add a closed rotation created by this process to its bounded session manifest.
pub fn add_session_log_archive(file_name: &str) {
    #[cfg(target_os = "android")]
    {
        if !file_name.starts_with("ra2-")
            || !file_name.ends_with(".log.gz")
            || !file_name.bytes().all(|byte| byte.is_ascii_alphanumeric() || b".-_".contains(&byte))
        {
            return;
        }
        let Some(path) = SESSION_MANIFEST.get() else { return };
        let Ok(contents) = fs::read_to_string(path) else { return };
        let mut archives = contents
            .lines()
            .find_map(|line| line.strip_prefix("log_archives="))
            .unwrap_or_default()
            .split(',')
            .filter(|name| !name.is_empty())
            .map(str::to_owned)
            .collect::<Vec<_>>();
        if !archives.iter().any(|name| name == file_name) {
            archives.push(file_name.to_owned());
        }
        if archives.len() > 2 {
            archives.drain(..archives.len() - 2);
        }
        update_session_property("log_archives", &archives.join(","));
    }
    #[cfg(not(target_os = "android"))]
    let _ = file_name;
}

/// Close or interrupt the current engine process's diagnostic session.
pub fn finish_diagnostic_session(status: &str) {
    #[cfg(target_os = "android")]
    {
    if matches!(status, "completed" | "interrupted") {
        update_session_property("status", status);
        let ended = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .map_or(0, |duration| duration.as_nanos());
        update_session_property("ended_unix_nanos", &ended.to_string());
    }
    }
    #[cfg(not(target_os = "android"))]
    let _ = status;
}

#[cfg(target_os = "android")]
fn update_session_property(key: &str, value: &str) {
    let Some(path) = SESSION_MANIFEST.get() else { return };
    let Ok(contents) = fs::read_to_string(path) else { return };
    let mut lines: Vec<String> = contents
        .lines()
        .filter(|line| !line.starts_with(&format!("{key}=")))
        .map(str::to_owned)
        .collect();
    lines.push(format!("{key}={value}"));
    let temporary = path.with_extension("properties.partial");
    if fs::write(&temporary, format!("{}\n", lines.join("\n"))).is_ok() {
        let _ = fs::rename(temporary, path);
    }
}

/// Keep each diagnostic segment small enough for bounded crash recovery.
#[cfg(target_os = "android")]
const LOG_ROLL_OVER_BYTES: u64 = 2 * 1024 * 1024;
#[cfg(not(target_os = "android"))]
const LOG_ROLL_OVER_BYTES: u64 = 10 * 1024 * 1024;
/// Android retains two closed slices; desktop keeps its existing 20-run history.
#[cfg(target_os = "android")]
const KEPT_LOG_RUNS: usize = 2;
#[cfg(not(target_os = "android"))]
const KEPT_LOG_RUNS: usize = 20;
const MAX_LOG_MESSAGE_BYTES: usize = 16 * 1024;
#[cfg(target_os = "android")]
const MAX_EXCEPTION_REPORT_BYTES: usize = 1024 * 1024;

/// Slice the live `<name>.log` into `<name>-<UTC stamp>.log.gz`, the Forge
/// `latest.log` rotation. A missing or empty log is left alone; a name
/// collision adds `-n`. The clock is passed in so each slice carries the time
/// it was closed, and a test can pin it.
fn archive_live_log(path: &Path, name: &str, now: SystemTime) -> io::Result<Option<PathBuf>> {
    archive_live_log_from_attempt(path, name, now, 0)
}

fn archive_live_log_from_attempt(
    path: &Path,
    name: &str,
    now: SystemTime,
    start_attempt: u32,
) -> io::Result<Option<PathBuf>> {
    match fs::metadata(path) {
        Ok(meta) if meta.len() > 0 => {}
        Ok(_) => return Ok(None),
        Err(error) if error.kind() == io::ErrorKind::NotFound => return Ok(None),
        Err(error) => return Err(error),
    }
    let stamp: String = utc_timestamp(now)
        .chars()
        .filter(|character| *character != '-' && *character != ':')
        .collect();
    for attempt in start_attempt..1000 {
        let file = if attempt == 0 {
            format!("{name}-{stamp}.log")
        } else {
            format!("{name}-{stamp}-{attempt}.log")
        };
        let archived = path.with_file_name(file);
        if archived.exists() || crate::util::gzip::archive_path(&archived).exists() {
            continue;
        }
        fs::rename(path, &archived)?;
        return crate::util::gzip::gzip_file(&archived);
    }
    Err(io::Error::new(
        io::ErrorKind::AlreadyExists,
        "no free log archive name",
    ))
}

/// Whether a file name is one of our dated `<name>-...log[.gz]` slices.
fn is_log_archive(file: &str, name: &str) -> bool {
    let prefix = format!("{name}-");
    if !file.starts_with(&prefix) {
        return false;
    }
    file.strip_suffix(".gz").unwrap_or(file).ends_with(".log")
}

/// Delete the oldest slices past `keep`; the live `<name>.log` is never a
/// candidate. The timestamp and numeric collision suffix sort in run order.
fn prune_old_logs(dir: &Path, name: &str, keep: usize) {
    let Ok(entries) = fs::read_dir(dir) else {
        return;
    };
    let mut runs: Vec<_> = entries
        .flatten()
        .map(|entry| entry.path())
        .filter(|path| {
            path.file_name()
                .and_then(|file| file.to_str())
                .is_some_and(|file| is_log_archive(file, name))
        })
        .collect();
    if runs.len() <= keep {
        return;
    }
    runs.sort_by_key(|path| {
        path.file_name()
            .and_then(|file| file.to_str())
            .map(|file| log_archive_order(file, name))
    });
    for path in &runs[..runs.len() - keep] {
        if let Err(error) = fs::remove_file(path) {
            eprintln!("Could not remove old log {}: {error}", path.display());
        }
    }
}

fn log_archive_order(file: &str, name: &str) -> (String, u32) {
    let stem = file
        .strip_prefix(&format!("{name}-"))
        .and_then(|stem| stem.strip_suffix(".gz").unwrap_or(stem).strip_suffix(".log"))
        .unwrap_or(file);
    if let Some((stamp, suffix)) = stem.rsplit_once('-')
        && let Ok(suffix) = suffix.parse::<u32>()
    {
        (stamp.to_owned(), suffix)
    } else {
        (stem.to_owned(), 0)
    }
}

/// The live `<name>.log`, sliced to a gz archive once a write passes `limit`.
struct RollingFile {
    /// None while the old log is being closed and compressed.
    file: Option<File>,
    path: PathBuf,
    name: String,
    len: u64,
    limit: u64,
    keep_runs: usize,
    /// Avoid reusing a pruned collision suffix while this live file is open.
    next_archive_attempt: u32,
    /// The clock used to stamp a slice; injectable so a test can pin the name.
    clock: fn() -> SystemTime,
}

impl RollingFile {
    fn open(path: PathBuf, name: String, limit: u64) -> io::Result<Self> {
        Self::open_with_clock(path, name, limit, SystemTime::now)
    }

    fn open_with_clock(
        path: PathBuf,
        name: String,
        limit: u64,
        clock: fn() -> SystemTime,
    ) -> io::Result<Self> {
        Self::open_with_clock_and_keep(path, name, limit, clock, KEPT_LOG_RUNS)
    }

    fn open_with_clock_and_keep(
        path: PathBuf,
        name: String,
        limit: u64,
        clock: fn() -> SystemTime,
        keep_runs: usize,
    ) -> io::Result<Self> {
        let file = OpenOptions::new().create(true).append(true).open(&path)?;
        let len = file.metadata().map_or(0, |meta| meta.len());
        Ok(Self {
            file: Some(file),
            path,
            name,
            len,
            limit,
            keep_runs,
            next_archive_attempt: 0,
            clock,
        })
    }

    fn write_line(&mut self, line: &[u8]) -> io::Result<()> {
        if self.len > 0 && self.len.saturating_add(line.len() as u64) > self.limit {
            self.rotate();
        }
        if let Some(file) = self.file.as_mut() {
            file.write_all(line)?;
            self.len += line.len() as u64;
            return Ok(());
        }
        Ok(())
    }

    fn rotate(&mut self) {
        if let Some(file) = self.file.as_mut() {
            let _ = file.flush();
        }
        // Close first: Windows refuses to rename a file still held open.
        self.file = None;
        match archive_live_log_from_attempt(
            &self.path,
            &self.name,
            (self.clock)(),
            self.next_archive_attempt,
        ) {
            Ok(Some(path)) => {
                if let Some(name) = path.file_name().and_then(|name| name.to_str()) {
                    add_session_log_archive(name);
                    self.next_archive_attempt = log_archive_order(name, &self.name)
                        .1
                        .saturating_add(1);
                }
            }
            Ok(None) => {}
            Err(error) => eprintln!("Could not slice the live log: {error}"),
        }
        if let Some(directory) = self.path.parent() {
            prune_old_logs(directory, &self.name, self.keep_runs);
        }
        // Reopen in append mode: a failed slice leaves the old bytes in place
        // and they must not be lost; a successful one leaves a fresh file.
        self.file = OpenOptions::new()
            .create(true)
            .append(true)
            .open(&self.path)
            .ok();
        self.len = self.file.as_ref()
            .and_then(|file| file.metadata().ok())
            .map_or(0, |metadata| metadata.len());
    }
}

/// The log file [`init_file_logger`] opened; None when the log goes to stderr.
pub fn log_file() -> Option<&'static Path> {
    LOG_FILE.get().map(PathBuf::as_path)
}

/// Install a logger that writes to stderr, filtered by `RUST_LOG` or else
/// `default_filter`. Fails when a logger is already installed.
pub fn init_stderr_logger(default_filter: &str) -> Result<(), log::SetLoggerError> {
    install(default_filter, Destination::Stderr)
}

fn install(default_filter: &str, destination: Destination) -> Result<(), log::SetLoggerError> {
    let spec = std::env::var("RUST_LOG").unwrap_or_else(|_| default_filter.to_owned());
    let filter = Filter::parse(&spec);
    let max_level = filter.max_level();
    log::set_logger(Box::leak(Box::new(Logger {
        filter,
        destination,
    })))?;
    log::set_max_level(max_level);
    Ok(())
}

enum Destination {
    Stderr,
    /// Locked because the `log` crate's logger is one process-wide `Sync`
    /// value that every thread writes through `&self`.
    File(Mutex<RollingFile>),
}

struct Logger {
    filter: Filter,
    destination: Destination,
}

impl Log for Logger {
    fn enabled(&self, metadata: &Metadata<'_>) -> bool {
        metadata.level() <= self.filter.level_for(metadata.target())
    }

    fn log(&self, record: &Record<'_>) {
        if !self.enabled(record.metadata()) {
            return;
        }
        let message = record.args().to_string();
        if let Some(text) = &self.filter.message_contains
            && !message.contains(text.as_str())
        {
            return;
        }
        #[cfg(target_os = "android")]
        let message = bounded_log_message(message);
        #[cfg(not(target_os = "android"))]
        let message = message;
        #[cfg(feature = "telemetry")]
        telemetry::record(record.level(), record.target(), &message);
        let line = format!(
            "[{} {:<5} {}] {message}\n",
            utc_timestamp(SystemTime::now()),
            record.level(),
            record.target()
        );
        // A failed log write has nowhere to be reported.
        let _ = match &self.destination {
            Destination::Stderr => io::stderr().lock().write_all(line.as_bytes()),
            Destination::File(file) => match file.lock() {
                Ok(mut file) => file.write_line(line.as_bytes()),
                Err(_) => Ok(()),
            },
        };
    }

    fn flush(&self) {
        let _ = match &self.destination {
            Destination::Stderr => io::stderr().flush(),
            Destination::File(file) => file.lock().map_or(Ok(()), |mut rolling| {
                rolling.file.as_mut().map_or(Ok(()), |file| file.flush())
            }),
        };
    }
}

fn bounded_log_message(message: String) -> String {
    truncate_utf8(message, MAX_LOG_MESSAGE_BYTES, " [message truncated]")
}

fn truncate_utf8(mut message: String, max_bytes: usize, marker: &str) -> String {
    if message.len() <= max_bytes {
        return message;
    }
    let mut end = max_bytes.saturating_sub(marker.len());
    while !message.is_char_boundary(end) {
        end -= 1;
    }
    message.truncate(end);
    message.push_str(marker);
    message
}

/// A parsed `RUST_LOG` value.
struct Filter {
    /// `(target prefix, level)`, shortest prefix first; `None` is the default.
    directives: Vec<(Option<String>, LevelFilter)>,
    message_contains: Option<String>,
}

impl Filter {
    fn parse(spec: &str) -> Self {
        let (directives_text, message_contains) = match spec.split_once('/') {
            Some((directives, text)) => (directives, Some(text.to_owned())),
            None => (spec, None),
        };
        let mut directives: Vec<(Option<String>, LevelFilter)> = Vec::new();
        for directive in directives_text.split(',').map(str::trim) {
            if directive.is_empty() {
                continue;
            }
            let (target, level) = match directive.split_once('=') {
                None => match directive.parse() {
                    Ok(level) => (None, level),
                    Err(_) => (Some(directive), LevelFilter::Trace),
                },
                Some((target, level)) if level.trim().is_empty() => {
                    (Some(target.trim()), LevelFilter::Trace)
                }
                Some((target, level)) => match level.trim().parse() {
                    Ok(level) => (Some(target.trim()), level),
                    Err(_) => {
                        eprintln!("warning: invalid logging spec '{level}', ignoring it");
                        continue;
                    }
                },
            };
            let target = target.map(str::to_owned);
            // A repeated target keeps its last level.
            directives.retain(|(existing, _)| *existing != target);
            directives.push((target, level));
        }
        if directives.is_empty() {
            directives.push((None, LevelFilter::Error));
        }
        directives.sort_by_key(|(target, _)| target.as_ref().map_or(0, String::len));
        Self {
            directives,
            message_contains,
        }
    }

    /// The level of the longest directive prefix of `target`; `Off` when none match.
    fn level_for(&self, target: &str) -> LevelFilter {
        let level = self
            .directives
            .iter()
            .rev()
            .find(|(prefix, _)| {
                prefix
                    .as_deref()
                    .is_none_or(|prefix| target.starts_with(prefix))
            })
            .map_or(LevelFilter::Off, |&(_, level)| level);
        // ureq and tungstenite TRACE include unredacted HTTP and WebSocket
        // wire data (the lobby stream's bearer and frames). This logger owns
        // every destination (including telemetry); RUST_LOG must never expose
        // account passwords, bearer tokens or relay grants. Keep diagnostic
        // errors without accepting dependency wire/debug logs.
        // https://docs.rs/ureq/3.5.0/ureq/#unversioned
        if matches!(
            target.split("::").next(),
            Some("ureq" | "ureq_proto" | "tungstenite")
        ) {
            level.min(LevelFilter::Info)
        } else {
            level
        }
    }

    fn max_level(&self) -> LevelFilter {
        self.directives
            .iter()
            .map(|&(_, level)| level)
            .max()
            .unwrap_or(LevelFilter::Off)
    }
}

/// `YYYY-MM-DDTHH:MM:SSZ` for `time`, in UTC; the epoch for earlier times.
fn utc_timestamp(time: SystemTime) -> String {
    let seconds = time
        .duration_since(UNIX_EPOCH)
        .map_or(0, |since| since.as_secs());
    let (days, second_of_day) = (seconds / 86_400, seconds % 86_400);
    // Gregorian date from days since 1970-01-01 (Howard Hinnant's civil_from_days).
    let shifted = days + 719_468;
    let era = shifted / 146_097;
    let day_of_era = shifted % 146_097;
    let year_of_era =
        (day_of_era - day_of_era / 1_460 + day_of_era / 36_524 - day_of_era / 146_096) / 365;
    let day_of_year = day_of_era - (365 * year_of_era + year_of_era / 4 - year_of_era / 100);
    let month_index = (5 * day_of_year + 2) / 153;
    let day = day_of_year - (153 * month_index + 2) / 5 + 1;
    let month = if month_index < 10 {
        month_index + 3
    } else {
        month_index - 9
    };
    let year = year_of_era + era * 400 + u64::from(month <= 2);
    format!(
        "{year:04}-{month:02}-{day:02}T{:02}:{:02}:{:02}Z",
        second_of_day / 3_600,
        second_of_day / 60 % 60,
        second_of_day % 60
    )
}

/// Register a panic hook that writes the panic info and backtrace to the log
/// file when one is available. Each outermost panic creates or replaces
/// retail's `except.txt` report in the current working directory; recursive
/// hook entry is suppressed. The default stderr hook is preserved so terminal
/// users still see output. `notify` runs last, once all of that is written,
/// so a player without a terminal can be told; it must not panic.
pub fn install_panic_hook(
    log_path: Option<&Path>,
    notify: Option<fn(&std::panic::PanicHookInfo<'_>)>,
) {
    let prev_hook = std::panic::take_hook();
    let log_path = log_path.map(Path::to_owned);

    std::panic::set_hook(Box::new(move |info| {
        let Some(_guard) = claim_exception_dump(&EXCEPTION_DUMP_ACTIVE) else {
            prev_hook(info);
            return;
        };

        // Capture while the panic stack is still live.
        finish_diagnostic_session("interrupted");
        let backtrace = Backtrace::force_capture();

        if let Some(log_path) = &log_path
            && let Ok(mut file) = OpenOptions::new().append(true).open(log_path)
        {
            let _ = writeln!(file, "\n========== PANIC ==========");
            let _ = writeln!(file, "{info}");
            let _ = writeln!(file, "\n{backtrace}");
            let _ = writeln!(file, "===========================");
            let _ = file.flush();
        }

        let _ = write_exception_dump(info, &backtrace);

        // Preserve default stderr output for terminal users.
        prev_hook(info);

        if let Some(notify) = notify {
            notify(info);
        }
    }));
}

struct ExceptionDumpGuard<'a> {
    active: &'a AtomicBool,
}

impl Drop for ExceptionDumpGuard<'_> {
    fn drop(&mut self) {
        self.active.store(false, Ordering::Release);
    }
}

#[inline]
fn claim_exception_dump(active: &AtomicBool) -> Option<ExceptionDumpGuard<'_>> {
    active
        .compare_exchange(false, true, Ordering::AcqRel, Ordering::Acquire)
        .ok()
        .map(|_| ExceptionDumpGuard { active })
}

fn write_exception_dump(
    info: &std::panic::PanicHookInfo<'_>,
    backtrace: &Backtrace,
) -> io::Result<()> {
    let report = normalize_crlf(&format!(
        "{info}\nInternal Version {}\n\n{backtrace}\n",
        crate::util::version::retail_internal_version()
    ));
    #[cfg(target_os = "android")]
    let report = truncate_utf8(
        report,
        MAX_EXCEPTION_REPORT_BYTES,
        "\n[Exception report truncated at the 1 MiB safety limit.]\n",
    );

    let mut options = OpenOptions::new();
    options.write(true).create(true).truncate(true);
    #[cfg(windows)]
    {
        use std::os::windows::fs::OpenOptionsExt;
        options.share_mode(0).attributes(0x80);
    }

    let mut file = options.open("except.txt")?;
    file.write_all(report.as_bytes())?;
    file.flush()
}

fn normalize_crlf(text: &str) -> String {
    text.replace("\r\n", "\n").replace('\n', "\r\n")
}

#[cfg(all(test, tests_util))]
mod tests {
    use std::sync::atomic::AtomicBool;
    use std::time::{Duration, SystemTime, UNIX_EPOCH};

    use log::LevelFilter;

    use super::{
        Filter, MAX_LOG_MESSAGE_BYTES, RollingFile, archive_legacy_rotations, archive_live_log, bounded_log_message,
        claim_exception_dump, is_log_archive, prune_old_logs, truncate_utf8, utc_timestamp,
    };

    fn pinned_time() -> SystemTime {
        UNIX_EPOCH + Duration::from_secs(1_792_355_076)
    }

    #[test]
    fn the_live_log_is_sliced_to_a_dated_gz_and_old_slices_are_pruned() {
        use std::io::Read;
        let dir = std::env::temp_dir().join(format!("vera20k-log-archive-{}", std::process::id()));
        std::fs::create_dir_all(&dir).unwrap();
        let live = dir.join("ra2.log");
        std::fs::write(&live, b"previous run").unwrap();

        let archived = archive_live_log(&live, "ra2", pinned_time())
            .unwrap()
            .unwrap();
        assert_eq!(archived, dir.join("ra2-20261018T202436Z.log.gz"));
        assert!(!live.exists(), "the live path is freed for the new run");
        let mut decoder = flate2::read::GzDecoder::new(std::fs::File::open(&archived).unwrap());
        let mut decoded = Vec::new();
        decoder.read_to_end(&mut decoded).unwrap();
        assert_eq!(decoded, b"previous run");

        // An empty or missing live log leaves no archive behind.
        std::fs::write(&live, b"").unwrap();
        assert_eq!(archive_live_log(&live, "ra2", pinned_time()).unwrap(), None);
        assert!(live.exists());
        std::fs::remove_file(&live).unwrap();
        assert_eq!(archive_live_log(&live, "ra2", pinned_time()).unwrap(), None);

        // Oldest slices go once there are more than `keep`; the live path is
        // never a candidate.
        let older = dir.join("ra2-20260101T000000Z.log.gz");
        let newer = dir.join("ra2-20260102T000000Z.log.gz");
        std::fs::write(&older, b"old").unwrap();
        std::fs::write(&newer, b"new").unwrap();
        std::fs::write(&live, b"live run").unwrap();
        prune_old_logs(&dir, "ra2", 2);
        assert!(!older.exists());
        assert!(newer.exists());
        assert!(archived.exists());
        assert_eq!(std::fs::read(&live).unwrap(), b"live run");
        std::fs::remove_dir_all(dir).unwrap();
    }

    #[test]
    fn rotation_happens_before_a_line_would_exceed_the_segment_limit() {
        use std::io::Read;
        let dir = std::env::temp_dir().join(format!("vera20k-log-live-{}", std::process::id()));
        std::fs::create_dir_all(&dir).unwrap();
        let live = dir.join("ra2.log");
        let mut file =
            RollingFile::open_with_clock(live.clone(), "ra2".to_owned(), 8, pinned_time).unwrap();
        file.write_line(b"12345678").unwrap();
        assert_eq!(std::fs::read(&live).unwrap(), b"12345678");

        // A new line stays whole in the next segment when it would exceed the
        // previous segment's limit.
        file.write_line(b"9").unwrap();
        let archive = dir.join("ra2-20261018T202436Z.log.gz");
        assert!(archive.exists());
        assert_eq!(std::fs::read(&live).unwrap(), b"9");
        file.write_line(b"next").unwrap();
        assert_eq!(std::fs::read(&live).unwrap(), b"9next");

        let mut decoder = flate2::read::GzDecoder::new(std::fs::File::open(&archive).unwrap());
        let mut decoded = Vec::new();
        decoder.read_to_end(&mut decoded).unwrap();
        assert_eq!(decoded, b"12345678");
        std::fs::remove_dir_all(dir).unwrap();
    }

    #[test]
    fn diagnostic_log_message_truncation_keeps_utf8_and_marks_the_boundary() {
        let message = bounded_log_message("€".repeat(MAX_LOG_MESSAGE_BYTES));
        assert!(message.len() <= MAX_LOG_MESSAGE_BYTES);
        assert!(message.is_char_boundary(message.len()));
        assert!(message.ends_with(" [message truncated]"));
    }

    #[test]
    fn bounded_exception_report_preserves_the_panic_prefix_and_marks_truncation() {
        let report = truncate_utf8(
            "€panic backtrace".to_owned(),
            12,
            "[trunc]",
        );
        assert!(report.len() <= 12);
        assert!(report.starts_with("€p"));
        assert!(report.ends_with("[trunc]"));
    }

    #[test]
    fn legacy_numbered_rotations_become_retained_dated_archives() {
        let dir = std::env::temp_dir().join(format!("vera20k-legacy-log-{}", std::process::id()));
        std::fs::create_dir_all(&dir).unwrap();
        let mut recent = vec![b'x'; 200];
        recent.extend_from_slice(b"\nFATAL EXCEPTION: old renderer loss\n");
        std::fs::write(dir.join("ra2.log.1"), recent).unwrap();
        std::fs::write(dir.join("ra2.log.2"), b"older legacy slice").unwrap();
        let now = pinned_time();

        archive_legacy_rotations(&dir, "ra2", now, 2, 96);

        assert!(!dir.join("ra2.log.1").exists());
        assert!(!dir.join("ra2.log.2").exists());
        let archives = std::fs::read_dir(&dir)
            .unwrap()
            .flatten()
            .filter_map(|entry| entry.file_name().into_string().ok())
            .filter(|name| name.starts_with("ra2-") && name.ends_with(".log.gz"))
            .collect::<Vec<_>>();
        assert_eq!(archives.len(), 2);
        use std::io::Read;
        let retained = archives
            .iter()
            .map(|name| {
                let mut decoder = flate2::read::GzDecoder::new(
                    std::fs::File::open(dir.join(name)).unwrap(),
                );
                let mut bytes = Vec::new();
                decoder.read_to_end(&mut bytes).unwrap();
                bytes
            })
            .collect::<Vec<_>>();
        let fatal = retained
            .iter()
            .find(|bytes| bytes.windows(6).any(|window| window == b"FATAL "))
            .unwrap();
        assert!(fatal.starts_with(b"[Earlier legacy bytes omitted; final 96 bytes follow.]"));
        assert!(fatal.ends_with(b"FATAL EXCEPTION: old renderer loss\n"));
        std::fs::remove_dir_all(dir).unwrap();
    }

    #[test]
    fn mid_run_rotation_keeps_only_the_two_newest_closed_slices() {
        let dir = std::env::temp_dir().join(format!("vera20k-log-cap-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&dir);
        std::fs::create_dir_all(&dir).unwrap();
        let live = dir.join("ra2.log");
        let mut file = RollingFile::open_with_clock_and_keep(
            live, "ra2".to_owned(), 2, pinned_time, 2,
        )
        .unwrap();
        for _ in 0..5 {
            file.write_line(b"xx").unwrap();
        }
        let archives = std::fs::read_dir(&dir).unwrap()
            .flatten()
            .filter(|entry| is_log_archive(&entry.file_name().to_string_lossy(), "ra2"))
            .count();
        assert_eq!(archives, 2);
        assert!(!dir.join("ra2-20261018T202436Z-1.log.gz").exists());
        assert!(dir.join("ra2-20261018T202436Z-2.log.gz").exists());
        assert!(dir.join("ra2-20261018T202436Z-3.log.gz").exists());
        drop(file);
        std::fs::remove_dir_all(dir).unwrap();
    }

    #[test]
    fn rust_log_directives_pick_the_longest_matching_target() {
        let filter =
            Filter::parse("info,wgpu_hal=error, vera20k_core::sim=debug,vera20k_core::sim::miner");
        assert_eq!(filter.level_for("vera20k::app"), LevelFilter::Info);
        assert_eq!(filter.level_for("wgpu_hal::metal"), LevelFilter::Error);
        assert_eq!(
            filter.level_for("vera20k_core::sim::world"),
            LevelFilter::Debug
        );
        assert_eq!(
            filter.level_for("vera20k_core::sim::miner::system"),
            LevelFilter::Trace
        );
        assert_eq!(filter.max_level(), LevelFilter::Trace);
        assert_eq!(filter.message_contains, None);

        let only_rules = Filter::parse("vera20k_core::rules=warn/refused");
        assert_eq!(
            only_rules.level_for("vera20k_core::rules::ini"),
            LevelFilter::Warn
        );
        assert_eq!(only_rules.level_for("vera20k_core::sim"), LevelFilter::Off);
        assert_eq!(only_rules.message_contains.as_deref(), Some("refused"));

        // A repeated target keeps its last level; an empty spec logs errors.
        assert_eq!(
            Filter::parse("debug,warn").level_for("any"),
            LevelFilter::Warn
        );
        assert_eq!(Filter::parse("").level_for("any"), LevelFilter::Error);
        assert_eq!(Filter::parse("off").max_level(), LevelFilter::Off);
    }

    #[test]
    fn http_wire_logging_cannot_expose_credentials_even_with_explicit_trace() {
        let filter = Filter::parse("trace,ureq=trace,ureq_proto::client=trace,tungstenite=trace");
        assert_eq!(filter.level_for("ureq::request"), LevelFilter::Info);
        assert_eq!(filter.level_for("ureq_proto::client"), LevelFilter::Info);
        assert_eq!(
            filter.level_for("tungstenite::handshake::client"),
            LevelFilter::Info
        );
        assert_eq!(filter.level_for("vera20k::app"), LevelFilter::Trace);
        assert_eq!(Filter::parse("off").level_for("ureq"), LevelFilter::Off);
    }

    #[test]
    fn timestamps_are_utc_calendar_dates() {
        let at = |seconds| utc_timestamp(UNIX_EPOCH + Duration::from_secs(seconds));
        assert_eq!(at(0), "1970-01-01T00:00:00Z");
        assert_eq!(at(951_782_400), "2000-02-29T00:00:00Z");
        assert_eq!(at(1_792_355_076), "2026-10-18T20:24:36Z");
        assert_eq!(at(4_107_542_399), "2100-02-28T23:59:59Z");
        assert_eq!(at(4_107_542_400), "2100-03-01T00:00:00Z");
    }

    #[test]
    fn exception_dump_guard_blocks_recursion_then_rearms() {
        let active = AtomicBool::new(false);
        let outer = claim_exception_dump(&active).expect("first handler entry");
        assert!(
            claim_exception_dump(&active).is_none(),
            "recursive handler entry must not overwrite the active report"
        );

        drop(outer);
        assert!(
            claim_exception_dump(&active).is_some(),
            "a later independent handler entry must replace except.txt"
        );
    }
}
