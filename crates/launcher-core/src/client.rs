// SPDX-License-Identifier: GPL-3.0-only
//! The VEYRA client, which is part of the game and not one more mod. The launcher carries it inside and, each time the
//! game starts, puts it into a copy of Minecraft that only works for that one time.

use std::{
    fs,
    io::{Cursor, Write},
    path::{Path, PathBuf},
};

use sha2::{Digest, Sha256};
use zip::{ZipArchive, ZipWriter, write::SimpleFileOptions};

use crate::{
    error::{Error, Result},
    files::{self, Folders},
    net::hex,
};

/// File inside the copy with the only pass that it takes.
const PASS: &str = "veyra.pass";

/// A copy of Minecraft with VEYRA inside. It is deleted when this is dropped.
pub struct Built {
    pub jar: PathBuf,
    /// What the client has to be told to start. The copy only has its SHA-256.
    pub pass: String,
}

/// Puts `client`, the files of VEYRA, into a copy of `minecraft`.
pub fn build(folders: &Folders, minecraft: &Path, client: &[u8]) -> Result<Built> {
    clean(folders);
    let pass = secret()?;
    let built = Built {
        jar: folder(folders).join(format!("{}.jar", secret()?)),
        pass,
    };
    files::create_dir(&folder(folders))?;
    fs::copy(minecraft, &built.jar).map_err(Error::disk(&built.jar))?;
    let file = fs::File::options().read(true).write(true).open(&built.jar);
    let file = file.map_err(Error::disk(&built.jar))?;

    let mut jar = ZipWriter::new_append(file).map_err(Error::format("Minecraft"))?;
    let mut client = ZipArchive::new(Cursor::new(client)).map_err(Error::format("VEYRA"))?;
    for index in 0..client.len() {
        let entry = client.by_index_raw(index).map_err(Error::format("VEYRA"))?;
        let name = entry.name().map_err(Error::format("VEYRA"))?.into_owned();
        // Minecraft has its own notes about its file.
        if entry.is_file() && !name.starts_with("META-INF/") {
            jar.raw_copy_file(entry).map_err(Error::format(&name))?;
        }
    }
    jar.start_file(PASS, SimpleFileOptions::default())
        .map_err(Error::format(PASS))?;
    let hash = hex(&Sha256::digest(built.pass.as_bytes()));
    jar.write_all(hash.as_bytes())
        .map_err(Error::disk(&built.jar))?;
    jar.finish().map_err(Error::format("Minecraft"))?;
    Ok(built)
}

/// Deletes what is left from games that did not close well. The one of a game that is open cannot be deleted.
pub fn clean(folders: &Folders) {
    let Ok(left) = fs::read_dir(folder(folders)) else {
        return;
    };
    for item in left.flatten() {
        // If it is in use it goes away the next time.
        let _ = fs::remove_file(item.path());
    }
}

impl Drop for Built {
    fn drop(&mut self) {
        // If this fails, `clean` deletes it the next time.
        let _ = fs::remove_file(&self.jar);
    }
}

fn folder(folders: &Folders) -> PathBuf {
    folders.versions().join("veyra")
}

/// The version of the client that the launcher carries.
pub fn version(client: &[u8]) -> Option<String> {
    #[derive(serde::Deserialize)]
    struct About {
        version: String,
    }
    let mut zip = ZipArchive::new(Cursor::new(client)).ok()?;
    let about = zip.by_name("fabric.mod.json").ok()?;
    let about: About = serde_json::from_reader(about).ok()?;
    Some(about.version)
}

/// 32 random bytes, to be told only to the client.
pub(crate) fn secret() -> Result<String> {
    let mut bytes = [0; 32];
    getrandom::fill(&mut bytes).map_err(|err| Error::Corrupt(err.to_string()))?;
    Ok(hex(&bytes))
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::files::testing::TempFolder;

    fn zip(entries: &[(&str, &str)]) -> Result<Vec<u8>> {
        let mut zip = ZipWriter::new(Cursor::new(Vec::new()));
        for (name, text) in entries {
            zip.start_file(*name, SimpleFileOptions::default())
                .map_err(Error::format(name))?;
            zip.write_all(text.as_bytes())
                .map_err(Error::format(name))?;
        }
        Ok(zip.finish().map_err(Error::format("zip"))?.into_inner())
    }

    fn text(jar: &Path, name: &str) -> Result<Option<String>> {
        let bytes = files::zip_entry(&mut files::open_zip(jar)?, name)?;
        Ok(bytes.map(|b| String::from_utf8_lossy(&b).into_owned()))
    }

    #[test]
    fn the_client_is_inside_a_copy_that_goes_away() -> Result {
        let temp = TempFolder::new("client");
        let folders = Folders::new(&temp.0);
        let minecraft = temp.0.join("26.4.1.jar");
        let game = zip(&[("game.class", "game"), ("META-INF/MANIFEST.MF", "game")])?;
        files::write(&minecraft, &game)?;
        let client = zip(&[
            ("fabric.mod.json", "veyra"),
            ("META-INF/MANIFEST.MF", "veyra"),
        ])?;

        let built = build(&folders, &minecraft, &client)?;
        assert_eq!(version(&client), None);
        assert_eq!(text(&built.jar, "game.class")?.as_deref(), Some("game"));
        assert_eq!(
            text(&built.jar, "fabric.mod.json")?.as_deref(),
            Some("veyra")
        );
        assert_eq!(
            text(&built.jar, "META-INF/MANIFEST.MF")?.as_deref(),
            Some("game")
        );
        let hash = hex(&Sha256::digest(built.pass.as_bytes()));
        assert_eq!(text(&built.jar, PASS)?, Some(hash));
        assert_eq!(fs::read(&minecraft).ok(), Some(game));

        let jar = built.jar.clone();
        drop(built);
        assert!(!jar.exists());
        Ok(())
    }

    #[test]
    fn knows_the_version_of_the_client() -> Result {
        let client = zip(&[(
            "fabric.mod.json",
            r#"{ "id": "veyra", "version": "0.5.0" }"#,
        )])?;
        assert_eq!(version(&client).as_deref(), Some("0.5.0"));
        Ok(())
    }

    #[test]
    fn every_copy_has_its_own_pass_and_old_ones_are_deleted() -> Result {
        let temp = TempFolder::new("client-pass");
        let folders = Folders::new(&temp.0);
        let minecraft = temp.0.join("26.4.1.jar");
        files::write(&minecraft, &zip(&[("game.class", "")])?)?;
        let client = zip(&[("fabric.mod.json", "")])?;
        let left = folder(&folders).join("left.jar");
        files::write(&left, b"")?;
        let first = build(&folders, &minecraft, &client)?.pass.clone();
        let second = build(&folders, &minecraft, &client)?.pass.clone();
        assert_ne!(first, second);
        assert!(!left.exists());
        Ok(())
    }
}
