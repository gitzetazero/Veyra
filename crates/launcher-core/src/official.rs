// SPDX-License-Identifier: GPL-3.0-only
//! The official VEYRA game: one Minecraft version with Fabric, the VEYRA mod and mods that make it run faster.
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
const FABRIC: &str = "0.20.1";
/// Name of the VEYRA mod among the game's mods.
const OWN_MOD: &str = "veyra.jar";

#[derive(Deserialize)]
struct Listed {
    url: String,
    file: String,
    sha512: String,
    size: u64,
}

pub fn game(memory_gb: u8) -> Game {
    let mut game = Game::new(OFFICIAL_ID, "VEYRA", Source::Official, memory_gb);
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

/// Puts the VEYRA mod that comes with the launcher in place, removes mods that older launchers put there and are no
/// longer part of VEYRA, and returns what is there now.
pub fn finish(mods: &Path, own_mod: Option<&Path>, before: &[String]) -> Result<Vec<String>> {
    let mut now: Vec<String> = list()?.into_iter().map(|item| item.file).collect();
    if let Some(jar) = own_mod {
        let bytes = std::fs::read(jar).map_err(Error::disk(jar))?;
        let off = mods.join(format!("{OWN_MOD}{}", crate::mods::OFF));
        let path = if off.exists() {
            off
        } else {
            mods.join(OWN_MOD)
        };
        files::write(&path, &bytes)?;
        now.push(OWN_MOD.into());
    }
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
        let own = temp.0.join("own.jar");
        let mods = temp.0.join("mods");
        for (path, text) in [
            (&own, "new"),
            (&mods.join("old.jar"), ""),
            (&mods.join("mine.jar"), ""),
        ] {
            files::write(path, text.as_bytes())?;
        }
        files::write(&mods.join("veyra.jar.disabled"), b"old")?;
        let now = finish(&mods, Some(&own), &["old.jar".into(), "gone.jar".into()])?;
        assert!(now.iter().any(|n| n == "veyra.jar") && now.len() > 5);
        assert!(!mods.join("old.jar").exists() && mods.join("mine.jar").exists());
        assert!(!mods.join("veyra.jar").exists());
        let bytes = std::fs::read(mods.join("veyra.jar.disabled")).unwrap_or_default();
        assert_eq!(bytes, b"new");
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
