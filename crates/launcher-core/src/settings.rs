// SPDX-License-Identifier: GPL-3.0-only
//! Launcher preferences, kept in a small JSON file.

use std::path::Path;

use serde::{Deserialize, Serialize};

use crate::{error::Result, files, options::is_valid_language_code};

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
    pub fn load(path: &Path) -> Result<Self> {
        Ok(files::read_json::<Self>(path)?
            .unwrap_or_default()
            .sanitized())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn saves_and_loads_replacing_the_previous_file() -> Result {
        let folder = files::testing::TempFolder::new("settings");
        let path = folder.0.join("settings.json");
        assert_eq!(Settings::load(&path)?, Settings::default());
        files::write_json(&path, &Settings::default())?;
        let changed = Settings {
            language: Some("es_es".into()),
            memory_gb: 8,
            hide_while_playing: false,
        };
        files::write_json(&path, &changed)?;
        assert_eq!(Settings::load(&path)?, changed);
        assert_eq!(
            std::fs::read_dir(&folder.0)
                .map(Iterator::count)
                .unwrap_or(0),
            1
        );
        Ok(())
    }

    #[test]
    fn a_broken_file_is_an_error_and_odd_values_are_replaced() -> Result {
        let folder = files::testing::TempFolder::new("settings-broken");
        let path = folder.0.join("settings.json");
        files::write(&path, b"{ nope")?;
        assert!(Settings::load(&path).is_err());
        files::write(&path, br#"{ "language": "en_us\nfov:2", "memoryGb": 0 }"#)?;
        let expected = Settings {
            memory_gb: 1,
            ..Settings::default()
        };
        assert_eq!(Settings::load(&path)?, expected);
        Ok(())
    }
}
