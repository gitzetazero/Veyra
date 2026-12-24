// SPDX-License-Identifier: GPL-3.0-only
//! Mod loaders: Fabric, Quilt, Forge and NeoForge.

use std::{
    collections::{BTreeMap, HashMap},
    path::{Path, PathBuf},
    process::Command,
};

use serde::{Deserialize, Serialize};

use crate::{
    error::{Error, Result},
    files::{self, Folders},
    minecraft::{self, Library, LoaderProfile, Version, maven_path},
    net::{Download, Hash, Http, Job},
};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum LoaderKind {
    Fabric,
    Quilt,
    Forge,
    NeoForge,
}

impl LoaderKind {
    pub const ALL: [Self; 4] = [Self::Fabric, Self::Quilt, Self::Forge, Self::NeoForge];

    /// Name on Modrinth.
    pub fn slug(self) -> &'static str {
        match self {
            Self::Fabric => "fabric",
            Self::Quilt => "quilt",
            Self::Forge => "forge",
            Self::NeoForge => "neoforge",
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Loader {
    pub kind: LoaderKind,
    pub version: String,
}

/// A loader ready to be downloaded. Forge and NeoForge also have to build their files afterwards.
pub struct Prepared {
    pub profile: LoaderProfile,
    pub downloads: Vec<Download>,
    installer: Option<Installer>,
}

impl Loader {
    fn folder(&self, folders: &Folders, minecraft: &str) -> Result<PathBuf> {
        let name = format!("{}-{}-{minecraft}", self.kind.slug(), self.version);
        files::join(&folders.versions(), &name)
    }

    pub fn prepare(&self, http: &Http, folders: &Folders, minecraft: &str) -> Result<Prepared> {
        let folder = self.folder(folders, minecraft)?;
        let version = &self.version;
        match self.kind {
            LoaderKind::Fabric => {
                let base = "https://meta.fabricmc.net/v2/versions/loader";
                let url = format!("{base}/{minecraft}/{version}/profile/json");
                simple(http, &folder, &url)
            }
            LoaderKind::Quilt => {
                let base = "https://meta.quiltmc.org/v3/versions/loader";
                let url = format!("{base}/{minecraft}/{version}/profile/json");
                simple(http, &folder, &url)
            }
            LoaderKind::Forge => {
                let full = format!("{minecraft}-{version}");
                let base = "https://maven.minecraftforge.net/net/minecraftforge/forge";
                let url = format!("{base}/{full}/forge-{full}-installer.jar");
                Installer::prepare(http, folders, folder, &url)
            }
            LoaderKind::NeoForge => {
                let base = "https://maven.neoforged.net/releases/net/neoforged";
                // The first NeoForge still used Forge's name and numbers.
                let url = if minecraft == "1.20.1" {
                    let full = format!("{minecraft}-{version}");
                    format!("{base}/forge/{full}/forge-{full}-installer.jar")
                } else {
                    format!("{base}/neoforge/{version}/neoforge-{version}-installer.jar")
                };
                Installer::prepare(http, folders, folder, &url)
            }
        }
    }
}

/// Fabric and Quilt publish a profile with everything in it.
fn simple(http: &Http, folder: &Path, url: &str) -> Result<Prepared> {
    let path = folder.join("profile.json");
    if !path.exists() {
        files::write(&path, &http.bytes(url)?)?;
    }
    let profile = files::read_json(&path)?;
    Ok(Prepared {
        profile: profile.ok_or_else(|| Error::Corrupt(url.into()))?,
        downloads: Vec::new(),
        installer: None,
    })
}

impl Prepared {
    /// Builds the loader's own files, once. Needs Minecraft, Java and the downloads to be there.
    pub fn finish(&self, folders: &Folders, version: &Version, job: &Job) -> Result {
        let installer = self.installer.as_ref();
        installer.map_or(Ok(()), |i| i.run(folders, version, job))
    }
}

/// The installer of Forge and NeoForge: a jar with a profile and the steps to patch Minecraft.
struct Installer {
    folder: PathBuf,
    jar: PathBuf,
    steps: Steps,
}

#[derive(Debug, Deserialize)]
struct Steps {
    /// Values for the steps' arguments, one for the client and one for the server.
    #[serde(default)]
    data: HashMap<String, BTreeMap<String, String>>,
    #[serde(default)]
    processors: Vec<Step>,
    #[serde(default)]
    libraries: Vec<Library>,
}

#[derive(Debug, Deserialize)]
struct Step {
    #[serde(default)]
    sides: Vec<String>,
    jar: String,
    #[serde(default)]
    classpath: Vec<String>,
    #[serde(default)]
    args: Vec<String>,
}

impl Installer {
    fn prepare(http: &Http, folders: &Folders, folder: PathBuf, url: &str) -> Result<Prepared> {
        let jar = folder.join("installer.jar");
        if !jar.exists() {
            let sha1 = String::from_utf8_lossy(&http.bytes(&format!("{url}.sha1"))?)
                .trim()
                .to_owned();
            let file = Download::new(url, jar.clone(), Some(Hash::Sha1(sha1)), None);
            http.download(vec![file], true, &Job::default())?;
        }
        let mut zip = files::open_zip(&jar)?;
        let mut document = |name: &str| {
            let bytes = files::zip_entry(&mut zip, name)?;
            bytes.ok_or_else(|| Error::Unsupported(format!("installer without {name}: {url}")))
        };
        let profile: LoaderProfile = serde_json::from_slice(&document("version.json")?)
            .map_err(Error::format("version.json"))?;
        let steps: Steps = serde_json::from_slice(&document("install_profile.json")?)
            .map_err(Error::format("install_profile.json"))?;

        // Libraries that come inside the installer.
        let libraries = folders.libraries();
        files::unzip(&mut zip, |name| {
            let path = files::join(&libraries, name.strip_prefix("maven/")?);
            path.map(|p| (!p.exists()).then_some(p)).transpose()
        })?;

        let all = profile.libraries.iter().chain(&steps.libraries);
        let downloads = all
            .map(|l| l.download(folders))
            .filter_map(Result::transpose);
        Ok(Prepared {
            downloads: downloads.collect::<Result<_>>()?,
            profile,
            installer: Some(Self { folder, jar, steps }),
        })
    }

    fn run(&self, folders: &Folders, version: &Version, job: &Job) -> Result {
        let done = self.folder.join("installed");
        if done.exists() {
            return Ok(());
        }
        let values = self.values(folders, version)?;
        let java = minecraft::java_program(folders, version.java_component(), true);
        for step in &self.steps.processors {
            job.check()?;
            if step.sides.is_empty() || step.sides.iter().any(|s| s == "client") {
                self.run_step(folders, &java, step, &values)?;
            }
        }
        files::write(&done, b"")
    }

    /// What `{NAME}` means in the steps' arguments.
    fn values(&self, folders: &Folders, version: &Version) -> Result<HashMap<String, String>> {
        let text = |path: &Path| path.display().to_string();
        let mut values = HashMap::from([
            ("SIDE".into(), "client".into()),
            ("MINECRAFT_JAR".into(), text(&version.client_jar(folders))),
            ("MINECRAFT_VERSION".into(), version.id.clone()),
            ("ROOT".into(), text(&folders.root.join("shared"))),
            ("INSTALLER".into(), text(&self.jar)),
            ("LIBRARY_DIR".into(), text(&folders.libraries())),
        ]);
        let mut zip = files::open_zip(&self.jar)?;
        for (name, sides) in &self.steps.data {
            let Some(value) = sides.get("client") else {
                continue;
            };
            let value = if let Some(inside) = value.strip_prefix('/') {
                let bytes = files::zip_entry(&mut zip, inside)?;
                let bytes =
                    bytes.ok_or_else(|| Error::Corrupt(format!("installer without {inside}")))?;
                let path = files::join(&self.folder, inside)?;
                files::write(&path, &bytes)?;
                text(&path)
            } else {
                literal(folders, value)?
            };
            values.insert(name.clone(), value);
        }
        Ok(values)
    }

    fn run_step(
        &self,
        folders: &Folders,
        java: &Path,
        step: &Step,
        values: &HashMap<String, String>,
    ) -> Result {
        let library = |name: &str| files::join(&folders.libraries(), &maven_path(name)?);
        let jar = library(&step.jar)?;
        let manifest = files::zip_entry(&mut files::open_zip(&jar)?, "META-INF/MANIFEST.MF")?;
        let manifest = String::from_utf8_lossy(&manifest.unwrap_or_default()).into_owned();
        let main_class = manifest
            .lines()
            .find_map(|line| line.strip_prefix("Main-Class:"));
        let main_class =
            main_class.ok_or_else(|| Error::Corrupt(format!("{} has no main class", step.jar)))?;

        let mut classpath = vec![jar];
        for name in &step.classpath {
            classpath.push(library(name)?);
        }
        let classpath = std::env::join_paths(classpath).map_err(Error::format("classpath"))?;
        let mut command = Command::new(java);
        command.arg("-cp").arg(classpath).arg(main_class.trim());
        for argument in &step.args {
            command.arg(literal(folders, &fill(argument, values))?);
        }
        command.current_dir(&self.folder);
        hide_console(&mut command);
        let output = command.output().map_err(Error::disk(java))?;
        if output.status.success() {
            return Ok(());
        }
        let text = [output.stdout, output.stderr].concat();
        let text = String::from_utf8_lossy(&text);
        let end: Vec<&str> = text.lines().rev().take(15).collect();
        let end: Vec<&str> = end.into_iter().rev().collect();
        Err(Error::Process(step.jar.clone(), end.join("\n")))
    }
}

/// `[group:artifact:version]` is the path of a library and `'text'` is just text.
fn literal(folders: &Folders, value: &str) -> Result<String> {
    if let Some(name) = value.strip_prefix('[').and_then(|v| v.strip_suffix(']')) {
        let path = files::join(&folders.libraries(), &maven_path(name)?)?;
        if let Some(folder) = path.parent() {
            files::create_dir(folder)?;
        }
        return Ok(path.display().to_string());
    }
    let quoted = value.strip_prefix('\'').and_then(|v| v.strip_suffix('\''));
    Ok(quoted.unwrap_or(value).into())
}

/// Replaces every `{NAME}` that has a value.
fn fill(text: &str, values: &HashMap<String, String>) -> String {
    let mut filled = String::new();
    let mut rest = text;
    while let Some((before, after)) = rest.split_once('{') {
        filled.push_str(before);
        match after
            .split_once('}')
            .and_then(|(name, end)| Some((values.get(name)?, end)))
        {
            Some((value, end)) => {
                filled.push_str(value);
                rest = end;
            }
            None => {
                filled.push('{');
                rest = after;
            }
        }
    }
    filled + rest
}

/// Without this, Windows opens a black window for each Java tool.
pub(crate) fn hide_console(command: &mut Command) {
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        const CREATE_NO_WINDOW: u32 = 0x0800_0000;
        command.creation_flags(CREATE_NO_WINDOW);
    }
    #[cfg(not(windows))]
    let _ = command;
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn step_arguments_are_filled_in() {
        let values = HashMap::from([
            ("A".to_owned(), "x{B}".to_owned()),
            ("B".to_owned(), "y".to_owned()),
        ]);
        assert_eq!(fill("{A}/z/{B}", &values), "x{B}/z/y");
        assert_eq!(fill("{C} {A", &values), "{C} {A");
    }

    #[test]
    fn step_values_are_libraries_or_text() -> Result {
        let temp = files::testing::TempFolder::new("loader");
        let folders = Folders::new(&temp.0);
        assert_eq!(literal(&folders, "'1.2'")?, "1.2");
        assert_eq!(literal(&folders, "--task")?, "--task");
        let path = folders.libraries().join("a/b/1/b-1-c.txt");
        assert_eq!(PathBuf::from(literal(&folders, "[a:b:1:c@txt]")?), path);
        Ok(())
    }
}
