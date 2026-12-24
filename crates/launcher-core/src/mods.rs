// SPDX-License-Identifier: GPL-3.0-only
//! The mods in a game's `mods` folder.

use std::{collections::HashMap, fs, path::Path};

use serde::{Deserialize, Serialize};

use crate::{
    error::{Error, Result},
    files,
    loader::LoaderKind,
    modrinth,
    net::{Http, Job, sha1_of},
};

/// What the name of a mod ends with when it is turned off. Every launcher does it this way.
pub const OFF: &str = ".disabled";

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
pub struct Mod {
    /// File name without [`OFF`].
    pub file: String,
    pub name: String,
    pub version: String,
    pub enabled: bool,
}

pub fn list(folder: &Path) -> Vec<Mod> {
    let Ok(items) = fs::read_dir(folder) else {
        return Vec::new();
    };
    let names = items
        .flatten()
        .filter_map(|item| item.file_name().into_string().ok());
    let mods = names.filter_map(|on_disk| {
        let file = on_disk.strip_suffix(OFF).unwrap_or(&on_disk);
        let plain = file.strip_suffix(".jar")?;
        let (name, version) = describe(&folder.join(&on_disk)).unwrap_or_default();
        Some(Mod {
            name: if name.is_empty() { plain.into() } else { name },
            version,
            enabled: file == on_disk,
            file: file.into(),
        })
    });
    let mut mods: Vec<Mod> = mods.collect();
    mods.sort_by_cached_key(|m| (m.name.to_lowercase(), m.file.clone()));
    mods
}

/// Name and version, as each loader's mods declare them.
fn describe(jar: &Path) -> Option<(String, String)> {
    #[derive(Deserialize)]
    struct Fabric {
        #[serde(default)]
        id: String,
        name: Option<String>,
        #[serde(default)]
        version: String,
    }
    #[derive(Deserialize)]
    struct Quilt {
        quilt_loader: QuiltLoader,
    }
    #[derive(Deserialize)]
    struct QuiltLoader {
        id: String,
        version: String,
        #[serde(default)]
        metadata: QuiltMetadata,
    }
    #[derive(Default, Deserialize)]
    struct QuiltMetadata {
        name: Option<String>,
    }
    #[derive(Deserialize)]
    struct OldForge {
        name: String,
        #[serde(default)]
        version: String,
    }

    let mut zip = files::open_zip(jar).ok()?;
    let mut read = |name: &str| files::zip_entry(&mut zip, name).ok().flatten();
    if let Some(json) = read("fabric.mod.json") {
        let Fabric { id, name, version } = serde_json::from_slice(&json).ok()?;
        return Some((name.unwrap_or(id), version));
    }
    if let Some(json) = read("quilt.mod.json") {
        let Quilt { quilt_loader: l } = serde_json::from_slice(&json).ok()?;
        return Some((l.metadata.name.unwrap_or(l.id), l.version));
    }
    let toml = read("META-INF/neoforge.mods.toml").or_else(|| read("META-INF/mods.toml"));
    if let Some(toml) = toml {
        let toml = String::from_utf8_lossy(&toml).into_owned();
        let mut version = toml_value(&toml, "version").unwrap_or_default();
        if version.contains("${") {
            let manifest = read("META-INF/MANIFEST.MF").unwrap_or_default();
            let manifest = String::from_utf8_lossy(&manifest).into_owned();
            let line = manifest
                .lines()
                .find_map(|l| l.strip_prefix("Implementation-Version:"));
            version = line.unwrap_or_default().trim().into();
        }
        return Some((toml_value(&toml, "displayName")?, version));
    }
    let list: Vec<OldForge> = serde_json::from_slice(&read("mcmod.info")?).ok()?;
    let first = list.into_iter().next()?;
    Some((first.name, first.version))
}

/// The first `key = "value"` after `[[mods]]`. Enough for two texts, without a TOML reader.
fn toml_value(toml: &str, key: &str) -> Option<String> {
    let (_, mods) = toml.split_once("[[mods]]")?;
    mods.lines().find_map(|line| {
        let (name, value) = line.split_once('=')?;
        let value = value.trim();
        let quote = value.chars().next().filter(|c| "\"'".contains(*c))?;
        let value = value.get(1..)?.split(quote).next()?;
        (name.trim() == key).then(|| value.to_owned())
    })
}

/// Turns a mod on or off.
pub fn toggle(folder: &Path, file: &str) -> Result {
    let on = files::join(folder, file)?;
    let off = files::join(folder, &format!("{file}{OFF}"))?;
    let (from, to) = if on.exists() { (on, off) } else { (off, on) };
    fs::rename(&from, &to).map_err(Error::disk(&from))
}

/// File names and SHA-1 of the mods in the folder.
fn hashes(folder: &Path) -> Result<HashMap<String, String>> {
    let mods = list(folder).into_iter().map(|m| {
        let name = if m.enabled { m.file } else { m.file + OFF };
        Ok((sha1_of(&folder.join(&name))?, name))
    });
    mods.collect()
}

/// Newer versions on Modrinth, by file name.
pub fn updates(
    http: &Http,
    folder: &Path,
    minecraft: &str,
    loader: LoaderKind,
) -> Result<HashMap<String, modrinth::PackVersion>> {
    let names = hashes(folder)?;
    let known: Vec<String> = names.keys().cloned().collect();
    let newer = modrinth::updates(http, &known, minecraft, loader)?;
    let by_name = newer
        .into_iter()
        .filter_map(|(hash, v)| Some((names.get(&hash)?.clone(), v)));
    Ok(by_name.collect())
}

/// Replaces every mod that has a newer version. The ones that are off stay off.
pub fn update_all(http: &Http, folder: &Path, minecraft: &str, loader: LoaderKind) -> Result {
    for (old, version) in updates(http, folder, minecraft, loader)? {
        let mut file = version.download(folder, None)?;
        if old.ends_with(OFF) {
            let mut name = file.path.file_name().unwrap_or_default().to_owned();
            name.push(OFF);
            file.path.set_file_name(name);
        }
        let new = file.path.clone();
        http.download(vec![file], true, &Job::default())?;
        let old = folder.join(old);
        if old != new {
            fs::remove_file(&old).map_err(Error::disk(&old))?;
        }
    }
    Ok(())
}

/// Downloads a mod from Modrinth and the mods it needs.
pub fn add(
    http: &Http,
    folder: &Path,
    project: &str,
    minecraft: &str,
    loader: LoaderKind,
) -> Result {
    let hashes: Vec<String> = hashes(folder)?.into_keys().collect();
    let have: Vec<String> = modrinth::projects_of(http, &hashes)?
        .into_values()
        .collect();
    let versions = modrinth::mod_with_needs(http, project, minecraft, loader, &have)?;
    let downloads = versions.iter().map(|v| v.download(folder, None));
    http.download(downloads.collect::<Result<_>>()?, true, &Job::default())
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::Write;

    fn jar(path: &Path, name: &str, text: &str) -> Result {
        let file = fs::File::create(path).map_err(Error::disk(path))?;
        let mut zip = zip::ZipWriter::new(file);
        let options = zip::write::SimpleFileOptions::default();
        zip.start_file(name, options)
            .map_err(Error::format("test"))?;
        zip.write_all(text.as_bytes()).map_err(Error::disk(path))?;
        zip.finish().map(|_| ()).map_err(Error::format("test"))
    }

    #[test]
    fn reads_the_names_of_every_kind_of_mod() -> Result {
        let temp = files::testing::TempFolder::new("mods");
        let folder = &temp.0;
        jar(
            &folder.join("a.jar"),
            "fabric.mod.json",
            r#"{"id":"x","name":"Sodium","version":"1"}"#,
        )?;
        jar(
            &folder.join("b.jar.disabled"),
            "META-INF/mods.toml",
            "license=\"no\"\nversion=\"no\"\n[[mods]]\nversion = '2' # x\ndisplayName=\"Create\"\n",
        )?;
        jar(
            &folder.join("c.jar"),
            "mcmod.info",
            r#"[{"modid":"j","name":"JEI","version":"3"}]"#,
        )?;
        jar(&folder.join("d.jar"), "other", "")?;
        files::write(&folder.join("e.txt"), b"")?;
        let found = list(folder)
            .into_iter()
            .map(|m| (m.name, m.version, m.enabled));
        let expected = [
            ("Create", "2", false),
            ("d", "", true),
            ("JEI", "3", true),
            ("Sodium", "1", true),
        ];
        let expected = expected.map(|(n, v, on)| (n.to_owned(), v.to_owned(), on));
        assert_eq!(found.collect::<Vec<_>>(), expected);
        Ok(())
    }

    #[test]
    fn turning_a_mod_off_and_on_keeps_its_file() -> Result {
        let temp = files::testing::TempFolder::new("mods-toggle");
        files::write(&temp.0.join("a.jar"), b"")?;
        toggle(&temp.0, "a.jar")?;
        assert!(temp.0.join("a.jar.disabled").exists() && !temp.0.join("a.jar").exists());
        toggle(&temp.0, "a.jar")?;
        assert!(temp.0.join("a.jar").exists());
        assert!(toggle(&temp.0, "../a.jar").is_err());
        assert!(toggle(&temp.0, "nope.jar").is_err());
        Ok(())
    }
}
