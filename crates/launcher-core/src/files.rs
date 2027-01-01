// SPDX-License-Identifier: GPL-3.0-only
//! Where everything is kept, and small file helpers.

use std::{
    fs,
    io::{Read, Seek},
    path::{Component, Path, PathBuf},
    sync::atomic::{AtomicU32, Ordering},
};

use serde::{Serialize, de::DeserializeOwned};
use zip::ZipArchive;

use crate::error::{Error, Result};

/// VEYRA's folder. Games have their own folders; Minecraft, Java and loaders are shared between them.
#[derive(Debug, Clone)]
pub struct Folders {
    pub root: PathBuf,
}

impl Folders {
    pub fn new(root: impl Into<PathBuf>) -> Self {
        Self { root: root.into() }
    }

    /// The Minecraft folder (`.minecraft`) of a game.
    pub fn game(&self, id: &str) -> Result<PathBuf> {
        join(&self.root.join("games"), id)
    }

    pub fn libraries(&self) -> PathBuf {
        self.root.join("shared/libraries")
    }

    pub fn assets(&self) -> PathBuf {
        self.root.join("shared/assets")
    }

    pub fn versions(&self) -> PathBuf {
        self.root.join("shared/versions")
    }

    pub fn java(&self) -> PathBuf {
        self.root.join("shared/java")
    }

    /// Worlds of removed games that the player chose to keep.
    pub fn kept_worlds(&self) -> PathBuf {
        self.root.join("kept-worlds")
    }
}

/// Joins a relative path that comes from outside. Anything that could leave `base` is refused.
pub fn join(base: &Path, relative: &str) -> Result<PathBuf> {
    let refuse = || Error::Corrupt(format!("unsafe path {relative:?}"));
    // Colons are drives and alternate streams on Windows; backslashes are separators only there.
    if relative.is_empty() || relative.contains(['\\', ':', '\0']) {
        return Err(refuse());
    }
    let mut path = base.to_path_buf();
    for part in Path::new(relative).components() {
        match part {
            Component::Normal(name) => path.push(name),
            Component::CurDir => {}
            _ => return Err(refuse()),
        }
    }
    if path == base {
        Err(refuse())
    } else {
        Ok(path)
    }
}

pub fn create_dir(path: &Path) -> Result {
    fs::create_dir_all(path).map_err(Error::disk(path))
}

/// A name next to `path` that nothing else is using.
pub fn temporary(path: &Path) -> PathBuf {
    static NEXT: AtomicU32 = AtomicU32::new(0);
    let n = NEXT.fetch_add(1, Ordering::Relaxed);
    let mut name = path.file_name().unwrap_or_default().to_owned();
    name.push(format!(".{}-{n}.part", std::process::id()));
    path.with_file_name(name)
}

/// Writes a new file and then swaps it in, so a crash halfway never leaves a broken one.
pub fn write(path: &Path, bytes: &[u8]) -> Result {
    if let Some(folder) = path.parent() {
        create_dir(folder)?;
    }
    let new = temporary(path);
    fs::write(&new, bytes).map_err(Error::disk(&new))?;
    fs::rename(&new, path).map_err(Error::disk(path))
}

/// Reads a JSON file. `None` if there is none.
pub fn read_json<T: DeserializeOwned>(path: &Path) -> Result<Option<T>> {
    match fs::read(path) {
        Ok(bytes) => {
            let value = serde_json::from_slice(&bytes);
            value
                .map(Some)
                .map_err(Error::format(&path.display().to_string()))
        }
        Err(err) if err.kind() == std::io::ErrorKind::NotFound => Ok(None),
        Err(err) => Err(Error::disk(path)(err)),
    }
}

pub fn write_json<T: Serialize>(path: &Path, value: &T) -> Result {
    let bytes = serde_json::to_vec_pretty(value).map_err(Error::format("saving"))?;
    write(path, &bytes)
}

/// Deletes a folder and what is in it. Fine if it does not exist.
pub fn remove_dir(path: &Path) -> Result {
    match fs::remove_dir_all(path) {
        Err(err) if err.kind() != std::io::ErrorKind::NotFound => Err(Error::disk(path)(err)),
        _ => Ok(()),
    }
}

/// Copies a folder. Links are skipped: they could lead out of it.
pub fn copy_dir(from: &Path, to: &Path) -> Result {
    create_dir(to)?;
    for item in fs::read_dir(from).map_err(Error::disk(from))? {
        let item = item.map_err(Error::disk(from))?;
        let (source, target) = (item.path(), to.join(item.file_name()));
        let kind = item.file_type().map_err(Error::disk(&source))?;
        if kind.is_dir() {
            copy_dir(&source, &target)?;
        } else if kind.is_file() {
            fs::copy(&source, &target).map_err(Error::disk(&source))?;
        }
    }
    Ok(())
}

pub type Zip = ZipArchive<std::io::BufReader<fs::File>>;

pub fn open_zip(path: &Path) -> Result<Zip> {
    let file = fs::File::open(path).map_err(Error::disk(path))?;
    let name = path.display().to_string();
    ZipArchive::new(std::io::BufReader::new(file)).map_err(Error::format(&name))
}

/// One small text or data file of a zip. `None` if it is not there.
pub fn zip_entry<R: Read + Seek>(zip: &mut ZipArchive<R>, name: &str) -> Result<Option<Vec<u8>>> {
    const LIMIT: u64 = 64 << 20;
    let entry = match zip.by_name(name) {
        Ok(entry) => entry,
        Err(zip::result::ZipError::FileNotFound) => return Ok(None),
        Err(err) => return Err(Error::format(name)(err)),
    };
    let mut bytes = Vec::new();
    let read = entry.take(LIMIT).read_to_end(&mut bytes);
    read.map_err(Error::format(name))?;
    Ok(Some(bytes))
}

/// Extracts the files whose path `target` accepts, to the path it gives.
pub fn unzip(zip: &mut Zip, target: impl Fn(&str) -> Option<Result<PathBuf>>) -> Result {
    for index in 0..zip.len() {
        let mut entry = zip.by_index(index).map_err(Error::format("zip"))?;
        if !entry.is_file() {
            continue;
        }
        let name = entry.name().map_err(Error::format("zip"))?.into_owned();
        let Some(path) = target(&name) else {
            continue;
        };
        let path = path?;
        if let Some(folder) = path.parent() {
            create_dir(folder)?;
        }
        let mut file = fs::File::create(&path).map_err(Error::disk(&path))?;
        std::io::copy(&mut entry, &mut file).map_err(Error::disk(&path))?;
    }
    Ok(())
}

/// Extracts one file of a `.tar.gz`.
#[cfg(target_os = "linux")]
pub fn untar(package: &Path, name: &str, target: &Path) -> Result {
    let what = package.display().to_string();
    let file = fs::File::open(package).map_err(Error::disk(package))?;
    let mut tar = tar::Archive::new(flate2::read::GzDecoder::new(file));
    for entry in tar.entries().map_err(Error::format(&what))? {
        let mut entry = entry.map_err(Error::format(&what))?;
        let path = entry.path().map_err(Error::format(&what))?;
        let found = path.strip_prefix(".").unwrap_or(&path) == Path::new(name);
        if found && entry.header().entry_type().is_file() {
            let mut file = fs::File::create(target).map_err(Error::disk(target))?;
            std::io::copy(&mut entry, &mut file).map_err(Error::disk(target))?;
            return Ok(());
        }
    }
    Err(Error::Corrupt(format!("{what} without {name}")))
}

/// Lets a file be run as a program. On Windows its name says so.
pub fn make_executable(path: &Path) -> Result {
    #[cfg(unix)]
    {
        use std::os::unix::fs::PermissionsExt;
        let mode = fs::Permissions::from_mode(0o755);
        fs::set_permissions(path, mode).map_err(Error::disk(path))?;
    }
    #[cfg(not(unix))]
    let _ = path;
    Ok(())
}

#[cfg(test)]
pub(crate) mod testing {
    use std::{fs, path::PathBuf};

    /// A folder of its own for a test, removed when it ends.
    pub struct TempFolder(pub PathBuf);
    impl TempFolder {
        pub fn new(name: &str) -> Self {
            let id = std::process::id();
            let path = std::env::temp_dir().join(format!("veyra-test-{name}-{id}"));
            let _ = fs::create_dir_all(&path);
            Self(path)
        }
    }
    impl Drop for TempFolder {
        fn drop(&mut self) {
            let _ = fs::remove_dir_all(&self.0);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn outside_paths_cannot_leave_their_folder() {
        let base = Path::new("base");
        assert_eq!(
            join(base, "mods/a.jar").ok(),
            Some(base.join("mods").join("a.jar"))
        );
        assert_eq!(join(base, "./a").ok(), Some(base.join("a")));
        for bad in [
            "",
            ".",
            "..",
            "../a",
            "mods/../../a",
            "/etc/x",
            "C:/x",
            "C:x",
            "a\\..\\..\\b",
            "a:stream",
            "a\0",
        ] {
            assert!(join(base, bad).is_err(), "{bad:?}");
        }
    }
}
