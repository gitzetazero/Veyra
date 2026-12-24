// SPDX-License-Identifier: GPL-3.0-only
//! Modrinth: finding modpacks and mods, and reading modpack files (`.mrpack`).

use std::{
    collections::{BTreeMap, HashMap},
    path::Path,
};

use serde::{Deserialize, Serialize};

use crate::{
    error::{Error, Result},
    files,
    library::{Entry, Source},
    loader::{Loader, LoaderKind},
    net::{Download, Hash, Http},
};

const API: &str = "https://api.modrinth.com/v2";
/// The only places a modpack may download from, as Modrinth's own rules say.
const HOSTS: [&str; 4] = [
    "cdn.modrinth.com",
    "github.com",
    "raw.githubusercontent.com",
    "gitlab.com",
];

#[derive(Debug, Deserialize)]
struct SearchPage {
    hits: Vec<Hit>,
}

#[derive(Debug, Deserialize)]
struct Hit {
    project_id: String,
    title: String,
    author: String,
    icon_url: Option<String>,
}

#[derive(Debug, Deserialize)]
struct Project {
    id: String,
    title: String,
    project_type: String,
    icon_url: Option<String>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct PackVersion {
    pub id: String,
    pub project_id: String,
    pub version_number: String,
    version_type: String,
    files: Vec<VersionFile>,
    #[serde(default)]
    dependencies: Vec<Dependency>,
}

#[derive(Debug, Clone, Deserialize)]
struct VersionFile {
    hashes: Hashes,
    url: String,
    filename: String,
    primary: bool,
    size: u64,
}

#[derive(Debug, Clone, Deserialize)]
struct Hashes {
    sha1: String,
    sha512: String,
}

#[derive(Debug, Clone, Deserialize)]
struct Dependency {
    project_id: Option<String>,
    dependency_type: String,
}

fn encode(text: &str) -> String {
    url::form_urlencoded::byte_serialize(text.as_bytes()).collect()
}

fn icon(url: Option<String>) -> Option<String> {
    url.filter(|u| u.starts_with("https://cdn.modrinth.com/"))
}

fn search(http: &Http, query: &str, facets: &[Vec<String>]) -> Result<Vec<Entry>> {
    let facets = serde_json::to_string(facets).map_err(Error::format("search"))?;
    let query = encode(query);
    let page: SearchPage = http.json(&format!(
        "{API}/search?limit=30&query={query}&facets={}",
        encode(&facets)
    ))?;
    let entries = page.hits.into_iter().map(|hit| Entry {
        id: hit.project_id,
        name: hit.title,
        source: Source::Modrinth,
        author: hit.author,
        cover: icon(hit.icon_url),
    });
    Ok(entries.collect())
}

/// Modpacks that match, or the most popular ones for an empty query.
pub fn search_packs(http: &Http, query: &str) -> Result<Vec<Entry>> {
    let loaders = LoaderKind::ALL.map(|l| format!("categories:{}", l.slug()));
    search(
        http,
        query,
        &[vec!["project_type:modpack".into()], loaders.into()],
    )
}

/// Mods that work with this Minecraft and loader.
pub fn search_mods(
    http: &Http,
    query: &str,
    minecraft: &str,
    loader: LoaderKind,
) -> Result<Vec<Entry>> {
    let facets = [
        vec!["project_type:mod".into()],
        vec![format!("versions:{minecraft}")],
        vec![format!("categories:{}", loader.slug())],
        vec!["client_side:required".into(), "client_side:optional".into()],
    ];
    search(http, query, &facets)
}

/// The modpack with this id or link name.
pub fn pack(http: &Http, id: &str) -> Result<Entry> {
    let project: Project = http.json(&format!("{API}/project/{}", encode(id)))?;
    if project.project_type != "modpack" {
        return Err(Error::Unsupported(format!(
            "{} is not a modpack",
            project.title
        )));
    }
    Ok(Entry {
        id: project.id,
        name: project.title,
        source: Source::Modrinth,
        author: String::new(),
        cover: icon(project.icon_url),
    })
}

/// The newest version, preferring finished ones over betas.
fn newest(versions: Vec<PackVersion>) -> Option<PackVersion> {
    let release = versions.iter().position(|v| v.version_type == "release");
    versions.into_iter().nth(release.unwrap_or(0))
}

pub fn newest_pack(http: &Http, project: &str) -> Result<PackVersion> {
    let loaders = LoaderKind::ALL.map(LoaderKind::slug);
    let loaders = serde_json::to_string(&loaders).map_err(Error::format("loaders"))?;
    let (project, loaders) = (encode(project), encode(&loaders));
    let versions = http.json(&format!(
        "{API}/project/{project}/version?loaders={loaders}&include_changelog=false"
    ))?;
    newest(versions).ok_or_else(|| Error::Unsupported("modpack without versions".into()))
}

impl PackVersion {
    fn file(&self) -> Result<&VersionFile> {
        let primary = self.files.iter().find(|f| f.primary).or(self.files.first());
        primary.ok_or_else(|| Error::Corrupt(format!("version {} has no file", self.id)))
    }

    /// Its main file, saved with its own name in `folder` or as `name`.
    pub fn download(&self, folder: &Path, name: Option<&str>) -> Result<Download> {
        let file = self.file()?;
        let path = files::join(folder, name.unwrap_or(&file.filename))?;
        let hash = Some(Hash::Sha512(file.hashes.sha512.clone()));
        Ok(Download::new(&file.url, path, hash, Some(file.size)))
    }
}

// ---------- Mods ----------

/// The newest version of a mod for this Minecraft and loader, and of the mods it needs, except the ones in `have`.
pub fn mod_with_needs(
    http: &Http,
    project: &str,
    minecraft: &str,
    loader: LoaderKind,
    have: &[String],
) -> Result<Vec<PackVersion>> {
    let mut found: Vec<PackVersion> = Vec::new();
    let mut wanted = vec![project.to_owned()];
    while let Some(project) = wanted.pop() {
        if have.contains(&project) || found.iter().any(|v| v.project_id == project) {
            continue;
        }
        let loaders = encode(&format!("[\"{}\"]", loader.slug()));
        let versions = encode(&format!("[\"{minecraft}\"]"));
        let url = format!(
            "{API}/project/{}/version?loaders={loaders}&game_versions={versions}&include_changelog=false",
            encode(&project)
        );
        let version = newest(http.json(&url)?)
            .ok_or_else(|| Error::Unsupported(format!("{project} for Minecraft {minecraft}")))?;
        let needs = version
            .dependencies
            .iter()
            .filter(|d| d.dependency_type == "required");
        wanted.extend(needs.filter_map(|d| d.project_id.clone()));
        found.push(version);
    }
    Ok(found)
}

#[derive(Serialize)]
struct HashQuery<'a> {
    hashes: &'a [String],
    algorithm: &'static str,
    #[serde(skip_serializing_if = "Option::is_none")]
    loaders: Option<[&'static str; 1]>,
    #[serde(skip_serializing_if = "Option::is_none")]
    game_versions: Option<[&'a str; 1]>,
}

/// The project of each file Modrinth knows, by SHA-1.
pub fn projects_of(http: &Http, hashes: &[String]) -> Result<HashMap<String, String>> {
    if hashes.is_empty() {
        return Ok(HashMap::new());
    }
    let query = HashQuery {
        hashes,
        algorithm: "sha1",
        loaders: None,
        game_versions: None,
    };
    let known: HashMap<String, PackVersion> =
        http.post_json(&format!("{API}/version_files"), &query)?;
    Ok(known
        .into_iter()
        .map(|(hash, v)| (hash, v.project_id))
        .collect())
}

/// Newer versions of the files Modrinth knows, by the SHA-1 of the current file.
pub fn updates(
    http: &Http,
    hashes: &[String],
    minecraft: &str,
    loader: LoaderKind,
) -> Result<HashMap<String, PackVersion>> {
    if hashes.is_empty() {
        return Ok(HashMap::new());
    }
    let query = HashQuery {
        hashes,
        algorithm: "sha1",
        loaders: Some([loader.slug()]),
        game_versions: Some([minecraft]),
    };
    let mut newest: HashMap<String, PackVersion> =
        http.post_json(&format!("{API}/version_files/update"), &query)?;
    newest.retain(|hash, version| !version.files.iter().any(|f| f.hashes.sha1 == *hash));
    Ok(newest)
}

// ---------- Modpack files ----------

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PackIndex {
    format_version: u32,
    game: String,
    pub name: String,
    files: Vec<PackFile>,
    dependencies: BTreeMap<String, String>,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
struct PackFile {
    path: String,
    hashes: Hashes,
    #[serde(default)]
    env: BTreeMap<String, String>,
    downloads: Vec<String>,
    file_size: Option<u64>,
}

pub fn read_pack(path: &Path) -> Result<PackIndex> {
    let mut zip = files::open_zip(path)?;
    let index = files::zip_entry(&mut zip, "modrinth.index.json")?;
    let index =
        index.ok_or_else(|| Error::Unsupported("this file is not a Modrinth modpack".into()))?;
    let index: PackIndex = serde_json::from_slice(&index).map_err(Error::format("modpack"))?;
    if index.format_version != 1 || index.game != "minecraft" {
        return Err(Error::Unsupported("this kind of modpack".into()));
    }
    Ok(index)
}

impl PackIndex {
    pub fn minecraft(&self) -> Result<&str> {
        let version = self.dependencies.get("minecraft").map(String::as_str);
        version.ok_or_else(|| Error::Corrupt("modpack without a Minecraft version".into()))
    }

    pub fn loader(&self) -> Option<Loader> {
        let names = [
            ("fabric-loader", LoaderKind::Fabric),
            ("quilt-loader", LoaderKind::Quilt),
            ("forge", LoaderKind::Forge),
            ("neoforge", LoaderKind::NeoForge),
        ];
        names.into_iter().find_map(|(name, kind)| {
            let version = self.dependencies.get(name)?.clone();
            Some(Loader { kind, version })
        })
    }

    /// Its mods and other files for the client.
    pub fn downloads(&self, game: &Path) -> Result<Vec<Download>> {
        let client = |f: &&PackFile| f.env.get("client").is_none_or(|c| c != "unsupported");
        let downloads = self.files.iter().filter(client).map(|file| {
            let mut urls = file.downloads.iter().filter(|url| {
                let host = url::Url::parse(url).ok().filter(|u| u.scheme() == "https");
                host.is_some_and(|u| u.host_str().is_some_and(|h| HOSTS.contains(&h)))
            });
            let url = urls.next();
            let url = url.ok_or_else(|| {
                Error::Unsupported(format!("{} comes from another site", file.path))
            })?;
            let hash = Some(Hash::Sha512(file.hashes.sha512.clone()));
            Ok(Download::new(
                url,
                files::join(game, &file.path)?,
                hash,
                file.file_size,
            ))
        });
        downloads.collect()
    }
}

/// Copies the settings and other files that come inside the modpack.
pub fn unpack(pack: &Path, game: &Path) -> Result {
    let mut zip = files::open_zip(pack)?;
    for folder in ["overrides/", "client-overrides/"] {
        files::unzip(&mut zip, |name| {
            Some(files::join(game, name.strip_prefix(folder)?))
        })?;
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn index(files: &str) -> PackIndex {
        let json = format!(
            r#"{{"formatVersion":1,"game":"minecraft","versionId":"1","name":"P","files":[{files}],
            "dependencies":{{"minecraft":"1.21.1","neoforge":"21.1.2"}}}}"#
        );
        match serde_json::from_str(&json) {
            Ok(index) => index,
            Err(err) => unreachable!("{err}"),
        }
    }
    fn file(path: &str, url: &str, client: &str) -> String {
        format!(
            r#"{{"path":"{path}","hashes":{{"sha1":"a","sha512":"b"}},"env":{{"client":"{client}","server":"required"}},
            "downloads":["{url}"],"fileSize":1}}"#
        )
    }

    #[test]
    fn reads_the_version_the_loader_and_the_client_files() -> Result {
        let good = "https://cdn.modrinth.com/a.jar";
        let list = [
            file("mods/a.jar", good, "optional"),
            file("mods/server.jar", good, "unsupported"),
        ];
        let index = index(&list.join(","));
        assert_eq!(index.minecraft()?, "1.21.1");
        assert_eq!(index.loader().map(|l| l.kind), Some(LoaderKind::NeoForge));
        let downloads = index.downloads(Path::new("game"))?;
        let paths: Vec<_> = downloads.iter().map(|d| d.path.clone()).collect();
        assert_eq!(paths, [Path::new("game/mods/a.jar")]);
        Ok(())
    }

    #[test]
    fn refuses_files_outside_the_game_or_from_other_sites() {
        for (path, url) in [
            ("../a.jar", "https://cdn.modrinth.com/a.jar"),
            ("mods/a.jar", "https://evil.test/a.jar"),
            ("mods/a.jar", "http://cdn.modrinth.com/a.jar"),
            ("mods/a.jar", "https://cdn.modrinth.com.evil.test/a.jar"),
        ] {
            let index = index(&file(path, url, "required"));
            assert!(index.downloads(Path::new("game")).is_err(), "{path} {url}");
        }
    }

    #[test]
    fn finished_versions_win_over_newer_betas() {
        let version = |id: &str, kind: &str| PackVersion {
            id: id.into(),
            project_id: "p".into(),
            version_number: String::new(),
            version_type: kind.into(),
            files: Vec::new(),
            dependencies: Vec::new(),
        };
        let id = |list| newest(list).map(|v| v.id);
        assert_eq!(
            id(vec![version("2", "beta"), version("1", "release")]).as_deref(),
            Some("1")
        );
        assert_eq!(
            id(vec![version("2", "beta"), version("1", "alpha")]).as_deref(),
            Some("2")
        );
        assert_eq!(id(Vec::new()), None);
    }
}
