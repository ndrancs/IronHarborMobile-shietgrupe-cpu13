//! Player-supplied background music, indexed from the writable music folder.
//!
//! VERA extension, no native counterpart: `music.ini` in that folder decides
//! whether in-match random theme playback uses these files. Custom tracks are
//! appended to the Theme playlist. Retail selection keeps its shared Main RNG
//! behavior; imported selection uses Theme's presentation RNG. The WOL lobby
//! remains on stock.
//!
//! Files are read through [`crate::util::file_system`] so the browser build's
//! in-memory VFS behaves like the native filesystem. An absent or broken
//! configuration leaves custom music disabled and the retail playlist intact.

use std::path::{Path, PathBuf};
use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};

use crate::rules::ini_parser::IniFile;
use crate::rules::theme_ini::ThemeEntry;

/// Internal marker on a custom track's `Sound` stem. The character cannot
/// occur in a retail INI value, so a player file named like a retail song
/// never shadows that song when both are in the append playlist.
pub(crate) const CUSTOM_STEM_PREFIX: &str = "\u{1}vera:";

/// Supported source format for a player-supplied track.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub(crate) enum CustomMusicFormat {
    Wav,
    Aud,
    Opus,
    Mp3,
    Ogg,
    Flac,
}

/// One candidate music file. The catalog stores only its path and metadata;
/// encoded bytes are read only after Theme selects this entry.
#[derive(Clone)]
struct CustomTrack {
    path: PathBuf,
    format: CustomMusicFormat,
    failed: Arc<AtomicBool>,
    /// A catalog-shaped view so the Theme runtime can reuse `entry(index)`,
    /// `is_allowed` and `entry_repeats` for these tracks.
    entry: ThemeEntry,
}

/// The indexed, immutable set of player-supplied tracks for one process.
#[derive(Clone)]
pub(crate) struct CustomMusicLibrary {
    mode: MusicMode,
    tracks: Vec<CustomTrack>,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
enum MusicMode {
    Original,
    Combined,
    Imported,
    Pack,
}

impl std::fmt::Debug for CustomMusicLibrary {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("CustomMusicLibrary")
            .field("mode", &self.mode)
            .field("tracks", &self.tracks.len())
            .finish()
    }
}

impl CustomMusicLibrary {
    /// Imported-only modes remove retail entries from the in-match random draw.
    pub(crate) fn exclusive(&self) -> bool {
        matches!(self.mode, MusicMode::Imported | MusicMode::Pack)
    }

    pub(crate) fn len(&self) -> usize {
        self.tracks.len()
    }

    /// Catalog-style entry for a virtual index past the retail catalog.
    pub(crate) fn entry(&self, index: usize) -> Option<&ThemeEntry> {
        self.tracks.get(index).map(|track| &track.entry)
    }

    /// Open one selected custom track. Catalog creation does not read or
    /// retain song bodies, so memory use is bounded by the one active track.
    pub(crate) fn file_at(
        &self,
        index: usize,
    ) -> Option<(crate::assets::mix_archive::SharedBytes, CustomMusicFormat)> {
        let track = self.tracks.get(index)?;
        if track.failed.load(Ordering::Acquire) {
            return None;
        }
        let limit = track.format.max_encoded_bytes();
        let metadata = crate::util::file_system::metadata(&track.path).ok()?;
        if !metadata.is_file() || metadata.len() > limit {
            return None;
        }
        let bytes = read_track(&track.path, limit)?;
        if bytes.len() as u64 > limit {
            return None;
        }
        Some((std::sync::Arc::<[u8]>::from(bytes).into(), track.format))
    }

    pub(crate) fn is_failed(&self, index: usize) -> bool {
        self.tracks
            .get(index)
            .is_none_or(|track| track.failed.load(Ordering::Acquire))
    }

    pub(crate) fn mark_failed(&self, index: usize) {
        if let Some(track) = self.tracks.get(index) {
            track.failed.store(true, Ordering::Release);
        }
    }

    /// Build a library of empty, decodable-free entries for selection tests.
    /// The bytes are unused there: tests inject their own `prepare` closure.
    #[cfg(any(test, feature = "test-support"))]
    pub(crate) fn for_test(exclusive: bool, count: usize) -> Arc<Self> {
        let tracks = (0..count)
            .map(|index| CustomTrack {
                path: PathBuf::new(),
                format: CustomMusicFormat::Wav,
                failed: Arc::new(AtomicBool::new(false)),
                entry: ThemeEntry {
                    key: format!("custom{index}"),
                    sound: format!("{CUSTOM_STEM_PREFIX}{index}"),
                    name_key: String::new(),
                    duration_seconds: 0,
                    scenario: 0,
                    normal: true,
                    repeat: false,
                    side_name: None,
                    available: true,
                },
            })
            .collect();
        Arc::new(Self {
            mode: if exclusive {
                MusicMode::Imported
            } else {
                MusicMode::Combined
            },
            tracks,
        })
    }
}

/// Read `musics/music.ini` and index supported music paths without reading song
/// bodies. Track bytes are loaded on demand by [`CustomMusicLibrary::file_at`].
///
/// Returns `None` when the config is absent or disabled. An empty enabled
/// library is valid: `Original` intentionally preserves the active game's
/// playlist without appending player tracks.
pub(crate) fn load(dir: &Path) -> Option<Arc<CustomMusicLibrary>> {
    let config = crate::util::file_system::read_to_string(dir.join("music.ini")).ok()?;
    let ini = IniFile::from_str(&config);
    let music = ini.section("Music");
    let enabled = music
        .and_then(|section| section.read_bool_value("enable"))
        .or_else(|| read_legacy_switch(&ini, "enable"))
        .unwrap_or(false);
    if !enabled {
        return None;
    }
    let mode_name = music.map(|section| section.read_string("Mode", "", 32));
    let mode_name = mode_name
        .as_deref()
        .unwrap_or_default()
        .to_ascii_lowercase();
    let mode = match mode_name.as_str() {
        "original" => MusicMode::Original,
        "imported" => MusicMode::Imported,
        "pack" => MusicMode::Pack,
        "combined" => MusicMode::Combined,
        // Preserve configurations written before Mode existed.
        _ if music
            .and_then(|section| section.read_bool_value("ExclusiveMode"))
            .or_else(|| read_legacy_switch(&ini, "ExclusiveMode"))
            == Some(true) =>
        {
            MusicMode::Imported
        }
        _ => MusicMode::Combined,
    };

    if mode == MusicMode::Original {
        return None;
    }

    let selected_pack = music.map(|section| section.read_string("SelectedPack", "", 256));
    let selected_pack = selected_pack.as_deref().unwrap_or_default();
    let mut found = Vec::new();
    let packs = dir.join("Packs");
    match mode {
        MusicMode::Original => {}
        MusicMode::Combined | MusicMode::Imported => {
            collect_tracks(dir, &mut found);
            if crate::util::file_system::is_dir(&packs) {
                collect_pack_tracks(&packs, 0, &mut found);
            }
        }
        MusicMode::Pack => {
            if safe_pack_name(selected_pack) {
                let selected = packs.join(selected_pack);
                if crate::util::file_system::is_dir(&selected) {
                    collect_pack_tracks(&selected, 0, &mut found);
                }
            }
        }
    }
    found.sort_by(|left, right| left.0.cmp(&right.0).then_with(|| left.1.cmp(&right.1)));
    let tracks: Vec<CustomTrack> = found
        .into_iter()
        .enumerate()
        .map(|(index, (stem, path, format))| CustomTrack {
            path,
            format,
            failed: Arc::new(AtomicBool::new(false)),
            entry: ThemeEntry {
                key: stem,
                sound: format!("{CUSTOM_STEM_PREFIX}{index}"),
                name_key: String::new(),
                duration_seconds: 0,
                scenario: 0,
                normal: true,
                repeat: false,
                side_name: None,
                available: true,
            },
        })
        .collect();
    if tracks.is_empty() {
        return None;
    }
    Some(Arc::new(CustomMusicLibrary { mode, tracks }))
}

/// Old launcher configs accepted these two switches from any INI section.
/// Keep that behavior when the new `[Music]` key is absent.
fn read_legacy_switch(ini: &IniFile, key: &str) -> Option<bool> {
    ini.section_names().into_iter().find_map(|name| {
        ini.section(name)
            .and_then(|section| section.read_bool_value(key))
    })
}

/// Maximum encoded bytes read when a single selected track starts.
const MAX_CUSTOM_TRACK_BYTES: u64 = 64 * 1024 * 1024;
// AUD is decoded whole by its existing engine reader; bound its expansion to
// keep a selected compressed file from allocating hundreds of MiB of PCM.
const MAX_CUSTOM_AUD_BYTES: u64 = 8 * 1024 * 1024;

impl CustomMusicFormat {
    fn max_encoded_bytes(self) -> u64 {
        if self == Self::Aud {
            MAX_CUSTOM_AUD_BYTES
        } else {
            MAX_CUSTOM_TRACK_BYTES
        }
    }
}

fn collect_tracks(dir: &Path, found: &mut Vec<(String, PathBuf, CustomMusicFormat)>) {
    let Ok(listing) = crate::util::file_system::read_dir(dir) else {
        return;
    };
    for entry in listing.flatten() {
        let path = entry.path();
        let Ok(kind) = entry.file_type() else {
            continue;
        };
        if !kind.is_file() {
            continue;
        }
        let Some((stem, format)) = music_stem(&path) else {
            continue;
        };
        let Ok(metadata) = crate::util::file_system::metadata(&path) else {
            continue;
        };
        if metadata.is_file() && metadata.len() <= format.max_encoded_bytes() {
            found.push((stem, path, format));
        }
    }
}

fn collect_pack_tracks(
    dir: &Path,
    depth: usize,
    found: &mut Vec<(String, PathBuf, CustomMusicFormat)>,
) {
    if depth > 12 {
        return;
    }
    let Ok(listing) = crate::util::file_system::read_dir(dir) else {
        return;
    };
    for entry in listing.flatten() {
        let path = entry.path();
        let Ok(kind) = entry.file_type() else {
            continue;
        };
        if kind.is_dir() {
            collect_pack_tracks(&path, depth + 1, found);
            continue;
        }
        if !kind.is_file() {
            continue;
        }
        let Some((stem, format)) = music_stem(&path) else {
            continue;
        };
        let Ok(metadata) = crate::util::file_system::metadata(&path) else {
            continue;
        };
        if metadata.is_file() && metadata.len() <= format.max_encoded_bytes() {
            found.push((stem, path, format));
        }
    }
}

fn safe_pack_name(name: &str) -> bool {
    !name.is_empty()
        && name != "."
        && name != ".."
        && !name.contains(['/', '\\', ':'])
        && Path::new(name)
            .components()
            .all(|component| matches!(component, std::path::Component::Normal(_)))
}

#[cfg(not(all(feature = "wasm", target_arch = "wasm32", target_os = "unknown")))]
fn read_track(path: &Path, limit: u64) -> Option<Vec<u8>> {
    use std::io::Read;
    let mut file = crate::util::file_system::regular_file(path).ok()?;
    let mut bytes = Vec::new();
    file.take(limit.saturating_add(1))
        .read_to_end(&mut bytes)
        .ok()?;
    (bytes.len() as u64 <= limit).then_some(bytes)
}

#[cfg(all(feature = "wasm", target_arch = "wasm32", target_os = "unknown"))]
fn read_track(path: &Path, limit: u64) -> Option<Vec<u8>> {
    let bytes = crate::util::file_system::read(path).ok()?;
    (bytes.len() as u64 <= limit).then_some(bytes)
}

/// Supported extensions; `.ogg` is decoded as Ogg Vorbis by Symphonia.
fn music_stem(path: &Path) -> Option<(String, CustomMusicFormat)> {
    let extension = path.extension()?.to_str()?;
    let format = if extension.eq_ignore_ascii_case("wav") {
        CustomMusicFormat::Wav
    } else if extension.eq_ignore_ascii_case("aud") {
        CustomMusicFormat::Aud
    } else if extension.eq_ignore_ascii_case("opus") {
        CustomMusicFormat::Opus
    } else if extension.eq_ignore_ascii_case("mp3") {
        CustomMusicFormat::Mp3
    } else if extension.eq_ignore_ascii_case("ogg") {
        CustomMusicFormat::Ogg
    } else if extension.eq_ignore_ascii_case("flac") {
        CustomMusicFormat::Flac
    } else {
        return None;
    };
    let stem = path.file_stem()?.to_str()?;
    (!stem.is_empty()).then(|| (stem.to_string(), format))
}

#[cfg(all(test, tests_audio))]
mod tests {
    use super::*;
    use std::sync::atomic::{AtomicUsize, Ordering};

    static NEXT_TEST_DIR: AtomicUsize = AtomicUsize::new(0);

    fn test_dir() -> PathBuf {
        std::env::temp_dir().join(format!(
            "vera20k-musics-{}-{}",
            std::process::id(),
            NEXT_TEST_DIR.fetch_add(1, Ordering::Relaxed)
        ))
    }

    #[test]
    fn mode_is_read_from_music_section_and_original_keeps_stock_catalog() {
        let dir = test_dir();
        std::fs::create_dir_all(&dir).expect("create test music dir");
        std::fs::write(dir.join("Track.wav"), pcm_wav()).expect("write track");
        std::fs::write(
            dir.join("music.ini"),
            "[Other]\nenable=yes\n[Music]\nenable=yes\nMode=Original\n",
        )
        .expect("write config");
        assert!(
            load(&dir).is_none(),
            "Original must not append imported songs"
        );
        let _ = std::fs::remove_dir_all(&dir);
    }

    #[test]
    fn legacy_enable_and_exclusive_switches_outside_music_remain_supported() {
        let dir = test_dir();
        std::fs::create_dir_all(&dir).expect("create test music dir");
        std::fs::write(dir.join("Track.wav"), pcm_wav()).expect("write track");
        std::fs::write(
            dir.join("music.ini"),
            "[LegacyLauncher]\nenable=yes\nExclusiveMode=yes\n",
        )
        .expect("write legacy config");
        let library = load(&dir).expect("legacy switches still enable custom music");
        assert!(library.exclusive());
        assert_eq!(library.len(), 1);
        let _ = std::fs::remove_dir_all(&dir);
    }

    #[test]
    fn music_stem_accepts_supported_music_formats() {
        let stem = |name: &str| music_stem(Path::new(name));
        assert_eq!(
            stem("Rock.WAV"),
            Some(("Rock".to_string(), CustomMusicFormat::Wav))
        );
        assert_eq!(
            stem("Theme.aud"),
            Some(("Theme".to_string(), CustomMusicFormat::Aud))
        );
        assert_eq!(
            stem("Calm.Opus"),
            Some(("Calm".to_string(), CustomMusicFormat::Opus))
        );
        assert_eq!(
            stem("song.MP3"),
            Some(("song".to_string(), CustomMusicFormat::Mp3))
        );
        assert_eq!(
            stem("song.ogg"),
            Some(("song".to_string(), CustomMusicFormat::Ogg))
        );
        assert_eq!(
            stem("song.FLAC"),
            Some(("song".to_string(), CustomMusicFormat::Flac))
        );
        assert_eq!(music_stem(Path::new("notes.txt")), None);
        assert_eq!(music_stem(Path::new("noextension")), None);
    }

    fn pcm_wav() -> Vec<u8> {
        let samples: Vec<i16> = (0..512).map(|i| (i % 64) as i16).collect();
        let mut file = b"RIFF\0\0\0\0WAVEfmt \x10\0\0\0".to_vec();
        file.extend(1u16.to_le_bytes()); // PCM
        file.extend(1u16.to_le_bytes()); // mono
        file.extend(22_050u32.to_le_bytes()); // sample rate
        file.extend(44_100u32.to_le_bytes()); // byte rate
        file.extend(2u16.to_le_bytes()); // block align
        file.extend(16u16.to_le_bytes()); // bits per sample
        file.extend(b"data");
        file.extend(((samples.len() * 2) as u32).to_le_bytes());
        for sample in samples {
            file.extend(sample.to_le_bytes());
        }
        file
    }

    #[test]
    fn load_indexes_paths_and_reads_only_the_selected_file() {
        let dir = test_dir();
        std::fs::create_dir_all(&dir).expect("test musics dir");
        std::fs::write(dir.join("track.wav"), pcm_wav()).expect("write wav");
        std::fs::write(dir.join("other.wav"), b"not a wav").expect("write broken");
        std::fs::write(dir.join("notes.txt"), b"ignore me").expect("write notes");

        // Disabled: no library even though files are present.
        std::fs::write(dir.join("music.ini"), "[Music]\nenable=no\n").expect("write ini");
        assert!(
            load(&dir).is_none(),
            "disabled config keeps retail playlist"
        );

        // Enabled catalogs keep metadata and paths, without touching audio bytes.
        std::fs::write(
            dir.join("music.ini"),
            "[Music]\nenable=yes\nMode=Imported\n",
        )
        .expect("write ini");
        let library = load(&dir).expect("indexed library");
        assert_eq!(
            library.len(),
            2,
            "catalog indexes candidates by metadata only"
        );
        assert!(library.exclusive(), "Imported mode excludes retail entries");
        let entry = library.entry(0).expect("first entry");
        assert_eq!(entry.key, "other");
        assert_eq!(entry.sound, format!("{CUSTOM_STEM_PREFIX}0"));
        assert!(library.file_at(2).is_none(), "past the end");

        // A deleted unselected file is not playable from a hidden retained
        // copy; the selected file is read on demand and remains decodable.
        std::fs::remove_file(dir.join("other.wav")).expect("remove unselected file");
        assert!(
            library.file_at(0).is_none(),
            "catalog did not retain its bytes"
        );
        let (bytes, format) = library.file_at(1).expect("selected custom bytes");
        assert_eq!(format, CustomMusicFormat::Wav);
        assert!(crate::audio::theme::track_bytes_loadable(&bytes, false));
        library.mark_failed(1);
        assert!(library.file_at(1).is_none(), "failed tracks are not reread");

        let _ = std::fs::remove_dir_all(&dir);
    }

    #[test]
    fn pack_mode_scans_only_the_selected_pack_and_rejects_path_traversal() {
        let dir = test_dir();
        let packs = dir.join("Packs");
        std::fs::create_dir_all(packs.join("A").join("Disc 1")).expect("create selected pack");
        std::fs::create_dir_all(packs.join("B")).expect("create other pack");
        std::fs::write(dir.join("root.wav"), pcm_wav()).expect("write root song");
        std::fs::write(
            packs.join("A").join("Disc 1").join("a.flac"),
            b"metadata only",
        )
        .expect("write selected candidate");
        std::fs::write(packs.join("B").join("b.mp3"), b"metadata only")
            .expect("write other candidate");
        std::fs::write(
            dir.join("music.ini"),
            "[Music]\nenable=yes\nMode=Pack\nSelectedPack=A\n",
        )
        .expect("write config");
        let library = load(&dir).expect("selected pack catalog");
        assert_eq!(library.len(), 1, "pack mode excludes root and other packs");
        assert!(library.exclusive());

        std::fs::write(
            dir.join("music.ini"),
            "[Music]\nenable=yes\nMode=Pack\nSelectedPack=../B\n",
        )
        .expect("write unsafe pack selection");
        assert!(
            load(&dir).is_none(),
            "path traversal cannot select another folder"
        );
        let _ = std::fs::remove_dir_all(&dir);
    }

    #[test]
    fn combined_mode_keeps_same_named_songs_from_separate_packs() {
        let dir = test_dir();
        std::fs::create_dir_all(dir.join("Packs/A")).expect("create first pack");
        std::fs::create_dir_all(dir.join("Packs/B")).expect("create second pack");
        std::fs::write(dir.join("Packs/A/Theme.wav"), pcm_wav()).expect("write first track");
        std::fs::write(dir.join("Packs/B/Theme.wav"), pcm_wav()).expect("write second track");
        std::fs::write(
            dir.join("music.ini"),
            "[Music]\nenable=yes\nMode=Combined\n",
        )
        .expect("write config");
        let library = load(&dir).expect("combined catalog");
        assert_eq!(library.len(), 2, "distinct paths remain selectable");
        let _ = std::fs::remove_dir_all(&dir);
    }
}
