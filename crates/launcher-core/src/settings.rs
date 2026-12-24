// SPDX-License-Identifier: GPL-3.0-only
//! Launcher preferences, kept in a small JSON file.

use std::{fs, io, path::Path};

use serde::{Deserialize, Serialize};

use crate::options::is_valid_language_code;

/// Memory a game may be given, in GB.
pub const MEMORY_GB: std::ops::RangeInclusive<u8> = 1..=64;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Settings {
    /// Minecraft language code. `None` follows the system.
    pub language: Option<String>,
    /// Memory for newly installed games.
    pub memory_gb: u8,
    pub hide_while_playing: bool,
}

impl Default for Settings {
    fn default() -> Self {
        Self {
            language: None,
            memory_gb: 4,
            hide_while_playing: true,
        }
    }
}

impl Settings {
    /// Replaces values that make no sense, whether they come from an edited file or from the UI.
    pub fn sanitized(mut self) -> Self {
        self.language = self.language.filter(|code| is_valid_language_code(code));
        self.memory_gb = self.memory_gb.clamp(*MEMORY_GB.start(), *MEMORY_GB.end());
        self
    }

    /// Reads the file. A missing file gives the defaults.
    pub fn load(path: &Path) -> io::Result<Self> {
        match fs::read(path) {
            Ok(bytes) => Ok(serde_json::from_slice::<Self>(&bytes)?.sanitized()),
            Err(err) if err.kind() == io::ErrorKind::NotFound => Ok(Self::default()),
            Err(err) => Err(err),
        }
    }

    /// Writes a new file and then swaps it in, so a crash halfway never leaves a broken one.
    pub fn save(&self, path: &Path) -> io::Result<()> {
        if let Some(folder) = path.parent() {
            fs::create_dir_all(folder)?;
        }
        let new = path.with_extension("json.new");
        fs::write(&new, serde_json::to_vec_pretty(self)?)?;
        fs::rename(&new, path)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::path::PathBuf;

    /// A folder of its own for each test, removed when it ends.
    struct TempFolder(PathBuf);
    impl TempFolder {
        fn new(name: &str) -> Self {
            let id = std::process::id();
            Self(std::env::temp_dir().join(format!("veyra-settings-{name}-{id}")))
        }
    }
    impl Drop for TempFolder {
        fn drop(&mut self) {
            let _ = fs::remove_dir_all(&self.0);
        }
    }

    #[test]
    fn saves_and_loads_replacing_the_previous_file() -> io::Result<()> {
        let folder = TempFolder::new("roundtrip");
        let path = folder.0.join("settings.json");
        assert_eq!(Settings::load(&path)?, Settings::default());
        Settings::default().save(&path)?;
        let changed = Settings {
            language: Some("es_es".into()),
            memory_gb: 8,
            hide_while_playing: false,
        };
        changed.save(&path)?;
        assert_eq!(Settings::load(&path)?, changed);
        assert_eq!(fs::read_dir(&folder.0)?.count(), 1);
        Ok(())
    }

    #[test]
    fn a_broken_file_is_an_error_and_odd_values_are_replaced() -> io::Result<()> {
        let folder = TempFolder::new("broken");
        fs::create_dir_all(&folder.0)?;
        let path = folder.0.join("settings.json");
        fs::write(&path, "{ nope")?;
        assert!(Settings::load(&path).is_err());
        fs::write(&path, r#"{ "language": "en_us\nfov:2", "memoryGb": 0 }"#)?;
        let expected = Settings {
            memory_gb: 1,
            ..Settings::default()
        };
        assert_eq!(Settings::load(&path)?, expected);
        Ok(())
    }
}
