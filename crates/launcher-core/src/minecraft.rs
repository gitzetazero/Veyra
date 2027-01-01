// SPDX-License-Identifier: GPL-3.0-only
//! Minecraft's own version files: what a version needs and how it is started.

use std::{
    collections::{BTreeMap, HashSet},
    path::{Path, PathBuf},
    process::{Command, Stdio},
};

use serde::Deserialize;

use crate::{
    error::{Error, Result},
    files::{self, Folders},
    net::{Download, Hash, Http},
};

const VERSIONS_URL: &str = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
const JAVA_URL: &str = "https://launchermeta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json";
const ASSETS_URL: &str = "https://resources.download.minecraft.net";
const LIBRARIES_URL: &str = "https://libraries.minecraft.net/";
/// Oldest version offered. Earlier ones need their sounds and textures laid out in another way.
const OLDEST: &str = "1.7.10";

// ---------- Version list ----------

#[derive(Debug, Clone, Deserialize)]
struct VersionList {
    versions: Vec<ListedVersion>,
}

#[derive(Debug, Clone, Deserialize)]
struct ListedVersion {
    id: String,
    #[serde(rename = "type")]
    kind: String,
    url: String,
    sha1: String,
}

/// Every release, newest first. Without internet, the list from last time.
pub fn releases(http: &Http, folders: &Folders) -> Result<Vec<String>> {
    let list = version_list(http, folders)?;
    let releases = list.versions.into_iter().filter(|v| v.kind == "release");
    let mut names = Vec::new();
    for version in releases {
        let last = version.id == OLDEST;
        names.push(version.id);
        if last {
            break;
        }
    }
    Ok(names)
}

fn version_list(http: &Http, folders: &Folders) -> Result<VersionList> {
    let saved = folders.versions().join("list.json");
    match http.bytes(VERSIONS_URL) {
        Ok(bytes) => {
            let list = serde_json::from_slice(&bytes).map_err(Error::format(VERSIONS_URL))?;
            files::write(&saved, &bytes)?;
            Ok(list)
        }
        Err(err) => files::read_json(&saved)?.ok_or(err),
    }
}

// ---------- Version file ----------

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Version {
    pub id: String,
    pub main_class: String,
    #[serde(rename = "type", default)]
    pub kind: String,
    #[serde(default)]
    pub arguments: Arguments,
    /// Arguments of versions before 1.13, as one text.
    pub minecraft_arguments: Option<String>,
    #[serde(default)]
    pub libraries: Vec<Library>,
    pub asset_index: Option<AssetIndex>,
    #[serde(default)]
    pub downloads: BTreeMap<String, Artifact>,
    pub java_version: Option<JavaVersion>,
    #[serde(default)]
    pub logging: BTreeMap<String, Logging>,
}

#[derive(Debug, Clone, Default, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub struct Arguments {
    #[serde(default)]
    pub game: Vec<Argument>,
    #[serde(default)]
    pub jvm: Vec<Argument>,
    /// Java settings Mojang recommends, memory included.
    #[serde(default)]
    pub default_user_jvm: Vec<Argument>,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(untagged)]
pub enum Argument {
    Plain(String),
    Ruled {
        #[serde(default)]
        rules: Vec<Rule>,
        value: OneOrMany,
    },
}

#[derive(Debug, Clone, Deserialize)]
#[serde(untagged)]
pub enum OneOrMany {
    One(String),
    Many(Vec<String>),
}

#[derive(Debug, Clone, Deserialize)]
pub struct Rule {
    action: String,
    os: Option<OsRule>,
    #[serde(default)]
    features: BTreeMap<String, bool>,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
struct OsRule {
    name: Option<String>,
    arch: Option<String>,
    version_range: Option<VersionRange>,
}

#[derive(Debug, Clone, Deserialize)]
struct VersionRange {
    max: Option<String>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct Library {
    /// Maven coordinates: `group:artifact:version[:classifier][@extension]`.
    pub name: String,
    #[serde(default)]
    downloads: LibraryDownloads,
    /// Classifier of the native code for each system, before 1.19.
    #[serde(default)]
    natives: BTreeMap<String, String>,
    #[serde(default)]
    rules: Vec<Rule>,
    /// Maven repository, for libraries without `downloads`.
    url: Option<String>,
    sha1: Option<String>,
    size: Option<u64>,
}

#[derive(Debug, Clone, Default, Deserialize)]
struct LibraryDownloads {
    artifact: Option<Artifact>,
    #[serde(default)]
    classifiers: BTreeMap<String, Artifact>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct Artifact {
    pub url: String,
    pub path: Option<String>,
    pub sha1: Option<String>,
    pub size: Option<u64>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct AssetIndex {
    pub id: String,
    url: String,
    sha1: String,
    size: u64,
}

#[derive(Debug, Clone, Deserialize)]
pub struct JavaVersion {
    component: String,
}

#[derive(Debug, Clone, Deserialize)]
pub struct Logging {
    pub argument: String,
    file: LogFile,
}

#[derive(Debug, Clone, Deserialize)]
struct LogFile {
    id: String,
    sha1: String,
    size: u64,
    url: String,
}

/// The name Mojang uses for this system.
const OS: &str = if cfg!(target_os = "macos") {
    "osx"
} else {
    std::env::consts::OS
};

impl Rule {
    fn applies(&self, features: &HashSet<&str>) -> bool {
        let os = self.os.as_ref().is_none_or(|os| {
            os.name.as_deref().is_none_or(|name| name == OS)
                && os.arch.as_deref().is_none_or(|arch| arch == std::env::consts::ARCH)
                // VEYRA needs a newer Windows than any upper limit Mojang has set.
                && os.version_range.as_ref().is_none_or(|range| range.max.is_none())
        });
        os && self
            .features
            .iter()
            .all(|(name, wanted)| features.contains(name.as_str()) == *wanted)
    }
}

/// The last rule that applies decides. No rules means allowed.
fn allowed(rules: &[Rule], features: &HashSet<&str>) -> bool {
    let mut applying = rules.iter().rev().filter(|r| r.applies(features));
    rules.is_empty() || applying.next().is_some_and(|r| r.action == "allow")
}

/// The arguments that apply to this system with these features.
pub fn resolve(arguments: &[Argument], features: &HashSet<&str>) -> Vec<String> {
    let resolved = arguments.iter().flat_map(|argument| match argument {
        Argument::Plain(text) => vec![text.clone()],
        Argument::Ruled { rules, .. } if !allowed(rules, features) => Vec::new(),
        Argument::Ruled { value, .. } => match value {
            OneOrMany::One(text) => vec![text.clone()],
            OneOrMany::Many(texts) => texts.clone(),
        },
    });
    resolved.collect()
}

/// Whether an argument with this feature exists, for example to open a world directly.
pub fn has_feature(arguments: &[Argument], feature: &str) -> bool {
    arguments.iter().any(|argument| match argument {
        Argument::Plain(_) => false,
        Argument::Ruled { rules, .. } => rules.iter().any(|r| r.features.contains_key(feature)),
    })
}

/// Path of a library in a Maven repository.
pub fn maven_path(name: &str) -> Result<String> {
    let (name, extension) = name.split_once('@').unwrap_or((name, "jar"));
    let parts: Vec<&str> = name.split(':').collect();
    let (group, artifact, version, classifier) = match parts.as_slice() {
        [g, a, v] => (g, a, v, String::new()),
        [g, a, v, c] => (g, a, v, format!("-{c}")),
        _ => return Err(Error::Corrupt(format!("library name {name:?}"))),
    };
    let group = group.replace('.', "/");
    Ok(format!(
        "{group}/{artifact}/{version}/{artifact}-{version}{classifier}.{extension}"
    ))
}

impl Library {
    /// The library without its version, to find older copies of the same one.
    fn key(&self) -> String {
        let mut parts: Vec<&str> = self.name.split(':').collect();
        if parts.len() > 2 {
            parts.remove(2);
        }
        parts.join(":")
    }

    fn is_allowed(&self) -> bool {
        allowed(&self.rules, &HashSet::new())
    }

    fn native(&self) -> Option<&Artifact> {
        let bits = if cfg!(target_pointer_width = "64") {
            "64"
        } else {
            "32"
        };
        let classifier = self.natives.get(OS)?.replace("${arch}", bits);
        self.downloads.classifiers.get(&classifier)
    }

    /// Where the library goes on disk. `None` for the ones that are only native code.
    pub fn path(&self, folders: &Folders) -> Result<Option<PathBuf>> {
        let path = match &self.downloads.artifact {
            Some(Artifact {
                path: Some(path), ..
            }) => path.clone(),
            None if !self.natives.is_empty() => return Ok(None),
            _ => maven_path(&self.name)?,
        };
        files::join(&folders.libraries(), &path).map(Some)
    }

    /// `None` if there is nothing to download, as with files that come inside an installer.
    pub fn download(&self, folders: &Folders) -> Result<Option<Download>> {
        let Some(path) = self.path(folders)? else {
            return Ok(None);
        };
        let hash = |sha1: &Option<String>| sha1.clone().map(Hash::Sha1);
        Ok(match &self.downloads.artifact {
            Some(a) if a.url.is_empty() => None,
            Some(a) => Some(Download::new(&a.url, path, hash(&a.sha1), a.size)),
            None => {
                let base = self
                    .url
                    .as_deref()
                    .unwrap_or(LIBRARIES_URL)
                    .trim_end_matches('/');
                let url = format!("{base}/{}", maven_path(&self.name)?);
                Some(Download::new(url, path, hash(&self.sha1), self.size))
            }
        })
    }
}

/// The first JNA that does not end the game on macOS when a library is not where it looks first, as the ones Minecraft
/// asks for are not. This copy is Mojang's, from Minecraft 1.21.1.
const MENDED_JNA: &str = "5.14.0";
const MENDED_JNA_FILES: [(&str, &str, u64); 2] = [
    (
        "net.java.dev.jna:jna",
        "67bf3eaea4f0718cb376a181a629e5f88fa1c9dd",
        1_878_533,
    ),
    (
        "net.java.dev.jna:jna-platform",
        "28934d48aed814f11e4c584da55c49fa7032b31b",
        1_369_287,
    ),
];

impl Version {
    /// Replaces the JNA of Minecraft 1.17 to 1.20.1, which ends the game on macOS. Older versions have JNA 3 or 4, which
    /// this one cannot stand in for.
    pub fn mend_jna(&mut self) {
        for library in &mut self.libraries {
            let mended = MENDED_JNA_FILES.iter().find(|(name, ..)| {
                let version = library.name.strip_prefix(name);
                let version = version.and_then(|v| v.strip_prefix(":5."));
                let minor = version.and_then(|v| v.split('.').next()?.parse::<u32>().ok());
                minor.is_some_and(|minor| minor < 13)
            });
            if let Some((name, sha1, size)) = mended {
                *library = Library {
                    name: format!("{name}:{MENDED_JNA}"),
                    downloads: LibraryDownloads::default(),
                    natives: BTreeMap::new(),
                    rules: std::mem::take(&mut library.rules),
                    url: None,
                    sha1: Some((*sha1).into()),
                    size: Some(*size),
                };
            }
        }
    }

    /// The version file, kept on disk once downloaded.
    pub fn load(http: &Http, folders: &Folders, id: &str) -> Result<Self> {
        let path = files::join(&folders.versions(), &format!("{id}/{id}.json"))?;
        if let Some(version) = files::read_json(&path).unwrap_or(None) {
            return Ok(version);
        }
        let list = version_list(http, folders)?;
        let listed = list.versions.into_iter().find(|v| v.id == id);
        let listed = listed.ok_or_else(|| Error::Unsupported(format!("Minecraft {id}")))?;
        let file = Download::new(
            listed.url,
            path.clone(),
            Some(Hash::Sha1(listed.sha1)),
            None,
        );
        http.download(vec![file], true, &crate::net::Job::default())?;
        files::read_json(&path)?.ok_or_else(|| Error::Corrupt(format!("Minecraft {id}")))
    }

    /// Adds what a mod loader changes. Its libraries replace older copies of the same ones.
    pub fn with_loader(mut self, loader: LoaderProfile) -> Self {
        let replaced: HashSet<String> = loader.libraries.iter().map(Library::key).collect();
        self.libraries.retain(|l| !replaced.contains(&l.key()));
        self.libraries.splice(0..0, loader.libraries);
        self.main_class = loader.main_class;
        self.arguments.game.extend(loader.arguments.game);
        self.arguments.jvm.extend(loader.arguments.jvm);
        if loader.minecraft_arguments.is_some() {
            self.minecraft_arguments = loader.minecraft_arguments;
        }
        self
    }

    pub fn client_jar(&self, folders: &Folders) -> PathBuf {
        folders
            .versions()
            .join(&self.id)
            .join(format!("{}.jar", self.id))
    }

    pub fn natives_dir(&self, folders: &Folders) -> PathBuf {
        folders.versions().join(&self.id).join("natives")
    }

    pub fn log_config(&self, folders: &Folders) -> Option<(PathBuf, &Logging)> {
        let logging = self.logging.get("client")?;
        let path = files::join(&folders.assets().join("log_configs"), &logging.file.id).ok()?;
        Some((path, logging))
    }

    pub fn java(&self) -> Java<'_> {
        let component = self.java_version.as_ref();
        Java {
            component: component.map_or("jre-legacy", |j| j.component.as_str()),
            intel: cfg!(all(target_os = "macos", target_arch = "aarch64"))
                && !self.knows_apple_silicon(),
        }
    }

    /// Whether its native code is also for Apple's own processors, which is so since 1.19.
    fn knows_apple_silicon(&self) -> bool {
        let mut names = self.libraries.iter().map(|l| l.name.as_str());
        names.any(|name| name.ends_with(":natives-macos-arm64"))
    }

    /// Libraries to start the game with, in order, without the ones for other systems.
    pub fn classpath(&self, folders: &Folders) -> Result<Vec<PathBuf>> {
        let mut paths = Vec::new();
        for library in self.libraries.iter().filter(|l| l.is_allowed()) {
            if let Some(path) = library.path(folders)?.filter(|p| !paths.contains(p)) {
                paths.push(path);
            }
        }
        paths.push(self.client_jar(folders));
        Ok(paths)
    }

    /// The game itself, its libraries and its logging settings.
    pub fn downloads(&self, folders: &Folders) -> Result<Vec<Download>> {
        let mut list = Vec::new();
        let client = self.downloads.get("client");
        let client = client
            .ok_or_else(|| Error::Corrupt(format!("Minecraft {} has no game file", self.id)))?;
        let hash = client.sha1.clone().map(Hash::Sha1);
        list.push(Download::new(
            &client.url,
            self.client_jar(folders),
            hash,
            client.size,
        ));
        for library in self.libraries.iter().filter(|l| l.is_allowed()) {
            list.extend(library.download(folders)?);
            if let Some(native) = library.native() {
                let path = native.path.as_deref().unwrap_or_default();
                let path = files::join(&folders.libraries(), path)?;
                let hash = native.sha1.clone().map(Hash::Sha1);
                list.push(Download::new(&native.url, path, hash, native.size));
            }
        }
        if let Some((path, logging)) = self.log_config(folders) {
            let file = &logging.file;
            let hash = Some(Hash::Sha1(file.sha1.clone()));
            list.push(Download::new(&file.url, path, hash, Some(file.size)));
        }
        Ok(list)
    }

    /// Takes the native code out of the libraries that carry it inside, before 1.19.
    pub fn extract_natives(&self, folders: &Folders) -> Result {
        let target = self.natives_dir(folders);
        files::create_dir(&target)?;
        for library in self.libraries.iter().filter(|l| l.is_allowed()) {
            let Some(path) = library.native().and_then(|n| n.path.as_deref()) else {
                continue;
            };
            let mut zip = files::open_zip(&files::join(&folders.libraries(), path)?)?;
            files::unzip(&mut zip, |name| {
                let wanted = !name.starts_with("META-INF/") && !target.join(name).exists();
                wanted.then(|| files::join(&target, name))
            })?;
        }
        Ok(())
    }

    /// Sounds, languages and other assets.
    pub fn assets(&self, http: &Http, folders: &Folders) -> Result<Vec<Download>> {
        #[derive(Deserialize)]
        struct Index {
            objects: BTreeMap<String, Object>,
        }
        #[derive(Deserialize)]
        struct Object {
            hash: String,
            size: u64,
        }
        let Some(listed) = &self.asset_index else {
            return Ok(Vec::new());
        };
        let path = files::join(
            &folders.assets().join("indexes"),
            &format!("{}.json", listed.id),
        )?;
        let hash = Some(Hash::Sha1(listed.sha1.clone()));
        let file = Download::new(&listed.url, path.clone(), hash, Some(listed.size));
        http.download(vec![file], true, &crate::net::Job::default())?;
        let index: Index =
            files::read_json(&path)?.ok_or_else(|| Error::Corrupt("asset index".into()))?;

        let objects = folders.assets().join("objects");
        let downloads = index.objects.into_values().map(|Object { hash, size }| {
            let folder = hash.get(..2).unwrap_or_default();
            let path = files::join(&objects, &format!("{folder}/{hash}"))?;
            let url = format!("{ASSETS_URL}/{folder}/{hash}");
            Ok(Download::new(url, path, Some(Hash::Sha1(hash)), Some(size)))
        });
        downloads.collect()
    }
}

/// What a mod loader changes in a version: the same format, with fewer fields.
#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct LoaderProfile {
    pub main_class: String,
    #[serde(default)]
    pub arguments: Arguments,
    pub minecraft_arguments: Option<String>,
    #[serde(default)]
    pub libraries: Vec<Library>,
}

// ---------- Java ----------

/// One of the Java builds that Mojang publishes.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Java<'a> {
    component: &'a str,
    /// The one for Intel, on a Mac with one of Apple's own processors.
    intel: bool,
}

impl Java<'_> {
    /// Fails if this computer cannot run it.
    pub fn check(self) -> Result {
        if !self.intel {
            return Ok(());
        }
        // Rosetta is what runs Intel programs there, and it does not always come installed.
        let tried = Command::new("/usr/bin/arch")
            .args(["-x86_64", "/usr/bin/true"])
            .stderr(Stdio::null())
            .status();
        if tried.is_ok_and(|status| status.success()) {
            Ok(())
        } else {
            Err(Error::Rosetta)
        }
    }

    /// Name of its folder. Both builds of the same Java can be there.
    fn folder(self) -> String {
        let end = if self.intel { "-intel" } else { "" };
        format!("{}{end}", self.component)
    }

    fn platform(self) -> Result<&'static str> {
        if self.intel {
            Ok("mac-os")
        } else {
            java_platform()
        }
    }
}

/// Mojang's name for the Java build of this system.
fn java_platform() -> Result<&'static str> {
    Ok(match (std::env::consts::OS, std::env::consts::ARCH) {
        ("windows", "x86_64") => "windows-x64",
        ("windows", "aarch64") => "windows-arm64",
        ("linux", "x86_64") => "linux",
        ("macos", "x86_64") => "mac-os",
        ("macos", "aarch64") => "mac-os-arm64",
        (os, arch) => return Err(Error::Unsupported(format!("Java for {os} {arch}"))),
    })
}

/// The Java program. `console` is the one that shows its output, for tools.
pub fn java_program(folders: &Folders, java: Java<'_>, console: bool) -> PathBuf {
    let home = folders.java().join(java.folder());
    if cfg!(windows) {
        home.join("bin")
            .join(if console { "java.exe" } else { "javaw.exe" })
    } else if cfg!(target_os = "macos") {
        home.join("jre.bundle/Contents/Home/bin/java")
    } else {
        home.join("bin/java")
    }
}

/// The files of the Java that Mojang publishes for a version.
pub fn java_downloads(http: &Http, folders: &Folders, java: Java<'_>) -> Result<Vec<Download>> {
    #[derive(Deserialize)]
    struct Build {
        manifest: Artifact,
    }
    #[derive(Deserialize)]
    struct Manifest {
        files: BTreeMap<String, Item>,
    }
    #[derive(Deserialize)]
    #[serde(tag = "type", rename_all = "lowercase")]
    enum Item {
        File {
            #[serde(default)]
            executable: bool,
            downloads: BTreeMap<String, Artifact>,
        },
        Directory,
        Link {
            target: String,
        },
    }

    let (component, folder) = (java.component, java.folder());
    let home = files::join(&folders.java(), &folder)?;
    // Next to the folder and not inside, where only Java's own files go.
    let saved = folders.java().join(format!("{folder}.json"));
    let manifest: Manifest = match files::read_json(&saved).unwrap_or(None) {
        Some(manifest) => manifest,
        None => {
            type Builds = BTreeMap<String, BTreeMap<String, Vec<Build>>>;
            let platform = java.platform()?;
            let mut builds: Builds = http.json(JAVA_URL)?;
            let build = builds
                .remove(platform)
                .and_then(|mut b| b.remove(component));
            let build = build.and_then(|b| b.into_iter().next());
            let build = build
                .ok_or_else(|| Error::Unsupported(format!("Java {component} for {platform}")))?;
            let hash = build.manifest.sha1.map(Hash::Sha1);
            let file = Download::new(build.manifest.url, saved.clone(), hash, build.manifest.size);
            http.download(vec![file], true, &crate::net::Job::default())?;
            files::read_json(&saved)?.ok_or_else(|| Error::Corrupt("Java file list".into()))?
        }
    };

    let mut list = Vec::new();
    for (name, item) in manifest.files {
        let path = files::join(&home, &name)?;
        match item {
            Item::File {
                executable,
                mut downloads,
            } => {
                let raw = downloads.remove("raw");
                let raw = raw.ok_or_else(|| Error::Corrupt(format!("Java file {name}")))?;
                let mut file = Download::new(raw.url, path, raw.sha1.map(Hash::Sha1), raw.size);
                file.executable = executable;
                list.push(file);
            }
            Item::Directory => files::create_dir(&path)?,
            Item::Link { target } => link(&target, &path)?,
        }
    }
    Ok(list)
}

#[cfg(unix)]
fn link(target: &str, path: &Path) -> Result {
    if path.symlink_metadata().is_ok() {
        return Ok(());
    }
    if let Some(folder) = path.parent() {
        files::create_dir(folder)?;
    }
    std::os::unix::fs::symlink(target, path).map_err(Error::disk(path))
}

#[cfg(not(unix))]
fn link(target: &str, path: &Path) -> Result {
    let _ = path;
    Err(Error::Unsupported(format!("link to {target}")))
}

#[cfg(test)]
mod tests {
    use super::*;

    fn parse<T: serde::de::DeserializeOwned>(json: &str) -> T {
        match serde_json::from_str(json) {
            Ok(value) => value,
            Err(err) => unreachable!("{err}: {json}"),
        }
    }

    #[test]
    fn rules_pick_the_arguments_for_this_system() {
        let other = if OS == "osx" { "linux" } else { "osx" };
        let arguments: Vec<Argument> = parse(&format!(
            r#"["a", {{"rules":[{{"action":"allow","os":{{"name":"{OS}"}}}}],"value":["b","c"]}},
            {{"rules":[{{"action":"allow","os":{{"name":"{other}"}}}}],"value":"no"}},
            {{"rules":[{{"action":"allow"}},{{"action":"disallow","os":{{"name":"{OS}"}}}}],"value":"no"}},
            {{"rules":[{{"action":"allow","os":{{"name":"{OS}","versionRange":{{"max":"10.0.1"}}}}}}],"value":"old"}},
            {{"rules":[{{"action":"allow","features":{{"quick":true}}}}],"value":"q"}}]"#
        ));
        assert_eq!(resolve(&arguments, &HashSet::new()), ["a", "b", "c"]);
        assert_eq!(
            resolve(&arguments, &HashSet::from(["quick"])),
            ["a", "b", "c", "q"]
        );
        assert!(has_feature(&arguments, "quick") && !has_feature(&arguments, "other"));
    }

    #[test]
    fn maven_names_become_paths() {
        let path = |name| maven_path(name).ok();
        assert_eq!(path("a.b:c:1").as_deref(), Some("a/b/c/1/c-1.jar"));
        assert_eq!(path("a.b:c:1:x@txt").as_deref(), Some("a/b/c/1/c-1-x.txt"));
        assert_eq!(path("a:b"), None);
    }

    #[test]
    fn versions_without_native_code_for_apple_silicon_need_intel_java() -> Result {
        let apple = cfg!(all(target_os = "macos", target_arch = "aarch64"));
        let old: Version = parse(
            r#"{"id":"1.18.2","mainClass":"m","javaVersion":{"component":"java-runtime-beta"},
            "libraries":[{"name":"org.lwjgl:lwjgl:3.2.1","natives":{"osx":"natives-macos"}}]}"#,
        );
        assert!(!old.knows_apple_silicon());
        assert_eq!(old.java().intel, apple);
        let new: Version = parse(
            r#"{"id":"1.19","mainClass":"m","javaVersion":{"component":"java-runtime-gamma"},"libraries":[
            {"name":"org.lwjgl:lwjgl:3.3.1:natives-macos"},{"name":"org.lwjgl:lwjgl:3.3.1:natives-macos-arm64"}]}"#,
        );
        assert!(new.knows_apple_silicon());
        assert!(!new.java().intel);
        new.java().check()
    }

    #[test]
    fn only_the_jna_that_ends_the_game_is_replaced() -> Result {
        let mut version: Version = parse(
            r#"{"id":"1.20.1","mainClass":"m","libraries":[
            {"name":"net.java.dev.jna:jna:5.12.1","downloads":{"artifact":{"url":"old","path":"old.jar"}}},
            {"name":"net.java.dev.jna:jna-platform:5.8.0"},{"name":"net.java.dev.jna:jna:4.4.0"},
            {"name":"net.java.dev.jna:platform:3.4.0"},{"name":"net.java.dev.jna:jna:5.13.0"},
            {"name":"net.java.dev.jna:jna:5.19.1-mojang"},{"name":"a:b:5.1.0"}]}"#,
        );
        version.mend_jna();
        let names: Vec<_> = version.libraries.iter().map(|l| l.name.as_str()).collect();
        assert_eq!(
            names,
            [
                "net.java.dev.jna:jna:5.14.0",
                "net.java.dev.jna:jna-platform:5.14.0",
                "net.java.dev.jna:jna:4.4.0",
                "net.java.dev.jna:platform:3.4.0",
                "net.java.dev.jna:jna:5.13.0",
                "net.java.dev.jna:jna:5.19.1-mojang",
                "a:b:5.1.0"
            ]
        );
        let first = version.libraries.first();
        let first = first.map(|l| l.download(&Folders::new("r"))).transpose()?;
        assert_eq!(
            first.flatten().map(|d| d.url).as_deref(),
            Some("https://libraries.minecraft.net/net/java/dev/jna/jna/5.14.0/jna-5.14.0.jar")
        );
        Ok(())
    }

    #[test]
    fn both_builds_of_a_java_have_their_own_folder() -> Result {
        let java = |intel| Java {
            component: "jre-legacy",
            intel,
        };
        assert_eq!(java(false).folder(), "jre-legacy");
        assert_eq!(java(true).folder(), "jre-legacy-intel");
        assert_eq!(java(true).platform()?, "mac-os");
        Ok(())
    }

    #[test]
    fn the_loader_replaces_older_copies_of_its_libraries() -> Result {
        let version: Version = parse(
            r#"{"id":"1.21.1","mainClass":"vanilla","arguments":{"game":["g"],"jvm":["j"]},
            "libraries":[{"name":"org.ow2.asm:asm:9.3"},{"name":"org.lwjgl:lwjgl:3"},{"name":"org.lwjgl:lwjgl:3:natives-windows"}]}"#,
        );
        let loader: LoaderProfile = parse(
            r#"{"mainClass":"knot","arguments":{"game":[],"jvm":["extra"]},
            "libraries":[{"name":"org.ow2.asm:asm:9.8","url":"https://maven.fabricmc.net/"}]}"#,
        );
        let merged = version.with_loader(loader);
        let folders = Folders::new("r");
        let names: Vec<_> = merged
            .classpath(&folders)?
            .iter()
            .filter_map(|p| Some(p.file_name()?.to_string_lossy().into_owned()))
            .collect();
        assert_eq!(
            names,
            [
                "asm-9.8.jar",
                "lwjgl-3.jar",
                "lwjgl-3-natives-windows.jar",
                "1.21.1.jar"
            ]
        );
        assert_eq!(merged.main_class, "knot");
        assert_eq!(
            resolve(&merged.arguments.jvm, &HashSet::new()),
            ["j", "extra"]
        );
        let asm = merged.libraries.first().map(|l| l.download(&folders));
        let url = asm.transpose()?.flatten().map(|d| d.url);
        assert_eq!(
            url.as_deref(),
            Some("https://maven.fabricmc.net/org/ow2/asm/asm/9.8/asm-9.8.jar")
        );
        Ok(())
    }
}
