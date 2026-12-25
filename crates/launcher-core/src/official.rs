// SPDX-License-Identifier: GPL-3.0-only
//! The official VEYRA game: one Minecraft version with VEYRA inside, Fabric and mods that make it run faster.
//! The exact files are listed in `official.json` and come from their authors' pages on Modrinth.

use std::path::Path;

use serde::Deserialize;

use crate::{
    error::{Error, Result},
    files,
    library::{Game, OFFICIAL_ID, Source},
    loader::{Loader, LoaderKind},
    net::{Download, Hash},
};

pub const MINECRAFT: &str = "26.4.1";
/// ViaFabricPlus goes further back, but this is what VEYRA checks.
pub const SERVERS_SINCE: &str = "1.8.8";
const FABRIC: &str = "0.20.1";

#[derive(Deserialize)]
struct Listed {
    url: String,
    file: String,
    sha512: String,
    size: u64,
}

pub fn game(memory_gb: u8) -> Game {
    let mut game = Game::new(OFFICIAL_ID, "VEYRA", Source::Official, memory_gb);
    game.servers_since = Some(SERVERS_SINCE);
    pin(&mut game);
    game
}

/// Moves the game to the versions of this launcher.
pub fn pin(game: &mut Game) {
    game.minecraft = MINECRAFT.into();
    game.loader = Some(Loader {
        kind: LoaderKind::Fabric,
        version: FABRIC.into(),
    });
}

/// Its mods that are missing. The ones the player has turned off stay off, also when `before`, what an older launcher
/// put there, has another version of them.
pub fn downloads(mods: &Path, before: &[String]) -> Result<Vec<Download>> {
    let listed = list()?.into_iter().map(|item| {
        let mut path = files::join(mods, &item.file)?;
        let off = |file: &str| files::join(mods, &format!("{file}{}", crate::mods::OFF));
        let mut same = before.iter().filter(|old| title(old) == title(&item.file));
        if off(&item.file)?.exists() || same.any(|old| off(old).is_ok_and(|p| p.exists())) {
            path = off(&item.file)?;
        }
        let hash = Some(Hash::Sha512(item.sha512));
        Ok(Download::new(item.url, path, hash, Some(item.size)))
    });
    listed.collect()
}

/// The name of a mod's file without its version: `sodium-fabric` for `sodium-fabric-0.9.4+mc26.4.jar`.
fn title(file: &str) -> &str {
    let version = file
        .match_indices('-')
        .find(|(dash, _)| file[dash + 1..].starts_with(|c: char| c.is_ascii_digit()));
    version.map_or(file, |(dash, _)| &file[..dash])
}

/// Removes mods that older launchers put there and are no longer part of VEYRA, and returns what is there now.
pub fn finish(mods: &Path, before: &[String]) -> Result<Vec<String>> {
    let now: Vec<String> = list()?.into_iter().map(|item| item.file).collect();
    for old in before.iter().filter(|name| !now.contains(name)) {
        for name in [old.clone(), format!("{old}{}", crate::mods::OFF)] {
            // Fine if it is already gone.
            let _ = std::fs::remove_file(files::join(mods, &name)?);
        }
    }
    Ok(now)
}

fn list() -> Result<Vec<Listed>> {
    serde_json::from_str(include_str!("official.json")).map_err(Error::format("official.json"))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn mods_that_are_no_longer_part_of_it_go_away_and_the_rest_stay() -> Result {
        let temp = files::testing::TempFolder::new("official");
        let mods = temp.0.join("mods");
        // VEYRA itself was a mod before 0.4.0.
        for name in ["veyra.jar", "old.jar.disabled", "mine.jar"] {
            files::write(&mods.join(name), b"")?;
        }
        let before = ["veyra.jar", "old.jar", "gone.jar"].map(String::from);
        let now = finish(&mods, &before)?;
        assert!(now.len() > 5 && now.iter().all(|name| !before.contains(name)));
        assert!(!mods.join("veyra.jar").exists() && !mods.join("old.jar.disabled").exists());
        assert!(mods.join("mine.jar").exists());
        Ok(())
    }

    #[test]
    fn its_mods_come_from_modrinth_and_can_be_off() -> Result {
        let temp = files::testing::TempFolder::new("official-off");
        let first = downloads(&temp.0, &[])?.into_iter().next();
        let first = first.ok_or(Error::Busy)?;
        assert!(first.url.starts_with("https://cdn.modrinth.com/"));
        let name = first
            .path
            .file_name()
            .unwrap_or_default()
            .to_string_lossy()
            .into_owned();
        let off = temp.0.join(format!("{name}.disabled"));
        files::write(&off, b"")?;
        assert_eq!(
            downloads(&temp.0, &[])?.first().map(|d| d.path.clone()),
            Some(off)
        );
        Ok(())
    }

    #[test]
    fn a_mod_that_is_off_stays_off_in_a_new_version() -> Result {
        let temp = files::testing::TempFolder::new("official-new");
        let before = [
            "sodium-fabric-0.9.4+mc26.3.jar",
            "iris-fabric-1.12.3+mc26.3.jar",
        ];
        files::write(&temp.0.join(format!("{}.disabled", before[0])), b"")?;
        files::write(&temp.0.join(before[1]), b"")?;
        let off: Vec<_> = downloads(&temp.0, &before.map(String::from))?
            .into_iter()
            .filter_map(|d| Some(d.path.file_name()?.to_string_lossy().into_owned()))
            .filter(|name| name.ends_with(crate::mods::OFF))
            .collect();
        assert_eq!(off.len(), 1, "{off:?}");
        assert!(
            off.iter()
                .all(|name| name.starts_with("sodium-fabric-") && name != before[0])
        );
        Ok(())
    }
}
