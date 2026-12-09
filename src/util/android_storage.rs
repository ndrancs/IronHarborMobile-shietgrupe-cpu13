// Copyright (c) 2026 Halvor Nikolai Rusten and VERA20K contributors.
// SPDX-License-Identifier: GPL-3.0-only
// Additional GPLv3 Section 7 terms apply where applicable; see LEGAL.md.

//! Android installation discovery and the one config.toml location.
//!
//! The engine reads `Config/config.toml` first, then a root-level
//! `config.toml`, under the data directory the platform adopted. Shells and
//! the importer must write the first path, not their own `filesDir`, or the
//! engine and the UI disagree about which installation is configured.
//!
//! Discovery never demands a particular shared folder. It migrates an older
//! config, then looks for an installation in the directories this process can
//! actually read. An inaccessible folder is simply not a candidate.

use std::path::{Path, PathBuf};

/// The config.toml the engine reads first under `data_dir`.
pub fn config_path(data_dir: &Path) -> PathBuf {
    data_dir.join("Config").join("config.toml")
}

/// Whether `dir` names a retail installation: a folder with ra2.mix or
/// ra2md.mix, in any letter case.
pub fn names_game_archives(dir: &Path) -> bool {
    crate::util::case_insensitive_path::find(dir, "ra2.mix").is_some()
        || crate::util::case_insensitive_path::find(dir, "ra2md.mix").is_some()
}

/// Move a config an older build wrote beside the data root, or in the
/// package's files directory, into [`config_path`]. An existing canonical
/// config is never overwritten. Returns the canonical path when it now exists.
pub fn migrate_config(data_dir: &Path, internal_dir: &Path) -> Option<PathBuf> {
    let canonical = config_path(data_dir);
    if canonical.is_file() {
        return Some(canonical);
    }
    for legacy in [data_dir.join("config.toml"), internal_dir.join("config.toml")] {
        if !legacy.is_file() {
            continue;
        }
        if let Some(parent) = canonical.parent() {
            let _ = std::fs::create_dir_all(parent);
        }
        if std::fs::copy(&legacy, &canonical).is_ok() {
            return Some(canonical);
        }
        return None;
    }
    None
}

/// The config the engine should use: an existing one (after migration), or one
/// written for an installation already present under the app's own folders.
/// Returns `None` when nothing is configured and no readable installation was
/// found, which is when the shell shows its importer.
pub fn discover_installation(data_dir: &Path, internal_dir: &Path) -> Option<PathBuf> {
    if let Some(config) = migrate_config(data_dir, internal_dir) {
        return Some(config);
    }
    for candidate in [internal_dir.join("ra2"), data_dir.join("ra2")] {
        if !names_game_archives(&candidate) {
            continue;
        }
        let canonical = config_path(data_dir);
        let previous = std::fs::read_to_string(&canonical).unwrap_or_default();
        let contents =
            crate::util::config::set_paths_key(&previous, "ra2_dir", &candidate.to_string_lossy());
        if let Some(parent) = canonical.parent() {
            let _ = std::fs::create_dir_all(parent);
        }
        if std::fs::write(&canonical, contents).is_ok() {
            return Some(canonical);
        }
    }
    None
}

#[cfg(test)]
mod tests {
    use super::*;

    struct Temp(PathBuf);

    impl Temp {
        fn new(name: &str) -> Self {
            let path = std::env::temp_dir().join(format!(
                "vera20k-android-storage-{name}-{}-{}",
                std::process::id(),
                std::time::SystemTime::now()
                    .duration_since(std::time::UNIX_EPOCH)
                    .unwrap()
                    .as_nanos()
            ));
            std::fs::create_dir_all(&path).unwrap();
            Self(path)
        }
        fn path(&self) -> &Path {
            &self.0
        }
    }

    impl Drop for Temp {
        fn drop(&mut self) {
            let _ = std::fs::remove_dir_all(&self.0);
        }
    }

    #[test]
    fn an_installation_is_a_folder_with_a_retail_archive() {
        let temp = Temp::new("archives");
        assert!(!names_game_archives(temp.path()));
        std::fs::write(temp.path().join("RA2.MD.MIX"), []).unwrap();
        assert!(!names_game_archives(temp.path()));
        std::fs::write(temp.path().join("Ra2MD.MIX"), []).unwrap();
        assert!(names_game_archives(temp.path()));
    }

    #[test]
    fn a_legacy_root_config_moves_to_the_engine_path_without_overwriting() {
        let temp = Temp::new("migrate");
        let data = temp.path().join("data");
        let internal = temp.path().join("internal");
        std::fs::create_dir_all(&data).unwrap();
        std::fs::create_dir_all(&internal).unwrap();
        std::fs::write(data.join("config.toml"), "ra2_dir = \"old\"").unwrap();

        assert_eq!(migrate_config(&data, &internal), Some(config_path(&data)));
        assert_eq!(
            std::fs::read_to_string(config_path(&data)).unwrap(),
            "ra2_dir = \"old\""
        );

        std::fs::write(data.join("config.toml"), "ra2_dir = \"newer\"").unwrap();
        assert_eq!(migrate_config(&data, &internal), Some(config_path(&data)));
        assert_eq!(
            std::fs::read_to_string(config_path(&data)).unwrap(),
            "ra2_dir = \"old\"",
            "the canonical config wins"
        );
    }

    #[test]
    fn the_package_files_config_is_a_legacy_source_too() {
        let temp = Temp::new("internal");
        let data = temp.path().join("data");
        let internal = temp.path().join("internal");
        std::fs::create_dir_all(&data).unwrap();
        std::fs::create_dir_all(&internal).unwrap();
        std::fs::write(internal.join("config.toml"), "ra2_dir = \"private\"").unwrap();

        assert_eq!(migrate_config(&data, &internal), Some(config_path(&data)));
        assert!(config_path(&data).is_file());
    }

    #[test]
    fn discovery_uses_an_existing_installation_in_the_app_folder() {
        let temp = Temp::new("discover");
        let data = temp.path().join("data");
        let internal = temp.path().join("internal");
        let game = internal.join("ra2");
        std::fs::create_dir_all(&game).unwrap();
        std::fs::create_dir_all(&data).unwrap();
        std::fs::write(game.join("ra2.mix"), []).unwrap();

        let config = discover_installation(&data, &internal).expect("found the installation");
        let text = std::fs::read_to_string(config).unwrap();
        let unescaped = text.replace("\\\\", "\\");
        assert!(
            unescaped.contains(game.to_string_lossy().as_ref()),
            "{text}"
        );
    }

    #[test]
    fn nothing_readable_means_the_importer() {
        let temp = Temp::new("nothing");
        let data = temp.path().join("data");
        let internal = temp.path().join("internal");
        std::fs::create_dir_all(&data).unwrap();
        std::fs::create_dir_all(&internal).unwrap();
        assert_eq!(discover_installation(&data, &internal), None);
    }
}
