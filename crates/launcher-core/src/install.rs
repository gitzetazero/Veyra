// SPDX-License-Identifier: GPL-3.0-only
//! Puts everything a game needs in place.

use std::path::Path;

use crate::{
    error::{Error, Result},
    files::{self, Folders},
    library::{Game, Source},
    minecraft::{self, Version},
    modrinth,
    net::{Http, Job},
    official,
};

/// Gets what is missing and returns the version to start. `thorough` checks every file, not only its size.
/// `game` learns its versions and whether it is installed on the way.
pub fn prepare(
    http: &Http,
    folders: &Folders,
    own_mod: Option<&Path>,
    game: &mut Game,
    thorough: bool,
    job: &Job,
) -> Result<Version> {
    let folder = folders.game(&game.id)?;
    files::create_dir(&folder)?;
    let pack = folders
        .root
        .join("downloads")
        .join(format!("{}.mrpack", game.id));
    let mut list = Vec::new();
    match game.source {
        Source::Official => {
            official::pin(game);
            list = official::downloads(&folder.join("mods"), &game.provided)?;
        }
        Source::Mojang if game.minecraft.is_empty() => {
            let newest = minecraft::releases(http, folders)?.into_iter().next();
            game.minecraft =
                newest.ok_or_else(|| Error::Corrupt("no Minecraft versions".into()))?;
        }
        Source::Modrinth if !game.installed => {
            if let Some(project) = &game.project {
                let version = modrinth::newest_pack(http, project)?;
                let name = pack
                    .file_name()
                    .unwrap_or_default()
                    .to_string_lossy()
                    .into_owned();
                let folder = pack.parent().unwrap_or(&folders.root);
                http.download(
                    vec![version.download(folder, Some(&name))?],
                    true,
                    &Job::default(),
                )?;
            }
            let index = modrinth::read_pack(&pack)?;
            game.minecraft = index.minecraft()?.into();
            game.loader = index.loader();
            list = index.downloads(&folder)?;
        }
        _ => {}
    }
    job.check()?;

    let mut version = Version::load(http, folders, &game.minecraft)?;
    let loader = game
        .loader
        .as_ref()
        .map(|l| l.prepare(http, folders, &game.minecraft));
    let loader = loader.transpose()?;
    if let Some(loader) = &loader {
        version = version.with_loader(loader.profile.clone());
        list.extend(loader.downloads.iter().cloned());
    }
    list.extend(version.downloads(folders)?);
    list.extend(version.assets(http, folders)?);
    list.extend(minecraft::java_downloads(
        http,
        folders,
        version.java_component(),
    )?);
    http.download(list, thorough, job)?;

    version.extract_natives(folders)?;
    if let Some(loader) = &loader {
        loader.finish(folders, &version, job)?;
    }
    match game.source {
        Source::Official => {
            game.provided = official::finish(&folder.join("mods"), own_mod, &game.provided)?;
        }
        Source::Modrinth if !game.installed => {
            modrinth::unpack(&pack, &folder)?;
            // It is not needed any more. If it cannot be deleted, it only takes up space.
            let _ = std::fs::remove_file(&pack);
        }
        _ => {}
    }
    game.installed = true;
    Ok(version)
}
