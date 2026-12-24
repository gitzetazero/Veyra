// SPDX-License-Identifier: GPL-3.0-only
//! The worlds in a game's `saves` folder.

use std::{fs, io::Read, path::Path, time::UNIX_EPOCH};

use serde::Serialize;

use crate::{
    error::{Error, Result},
    files,
};

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct World {
    pub folder: String,
    pub name: String,
    /// Milliseconds since 1970.
    pub last_played: u64,
}

/// The worlds of a game, the last one played first.
pub fn list(saves: &Path) -> Vec<World> {
    let Ok(items) = fs::read_dir(saves) else {
        return Vec::new();
    };
    let worlds = items.flatten().filter_map(|item| {
        let folder = item.file_name().into_string().ok()?;
        let level = item.path().join("level.dat");
        let changed = fs::metadata(&level).ok()?.modified().ok()?;
        let changed = changed.duration_since(UNIX_EPOCH).ok()?.as_millis();
        let (name, played) = describe(&level).unwrap_or_default();
        Some(World {
            name: name
                .filter(|n| !n.is_empty())
                .unwrap_or_else(|| folder.clone()),
            last_played: played.unwrap_or(changed.try_into().unwrap_or(0)),
            folder,
        })
    });
    let mut worlds: Vec<World> = worlds.collect();
    worlds.sort_by_key(|w| std::cmp::Reverse(w.last_played));
    worlds
}

/// Name and time of the last session. Looks for the two values instead of reading the whole file.
fn describe(level: &Path) -> Option<(Option<String>, Option<u64>)> {
    const LIMIT: u64 = 32 << 20;
    let mut data = Vec::new();
    let file = fs::File::open(level).ok()?;
    let unpacked = flate2::read::GzDecoder::new(file).take(LIMIT);
    std::io::BufReader::new(unpacked)
        .read_to_end(&mut data)
        .ok()?;
    // A value is its type, the length of its name, its name and its content. 8 is a text and 4 a long number.
    let name = after(&data, b"\x08\0\x09LevelName").and_then(|rest| {
        let (length, text) = rest.split_first_chunk::<2>()?;
        let text = text.get(..u16::from_be_bytes(*length).into())?;
        String::from_utf8(text.to_vec()).ok()
    });
    let played = after(&data, b"\x04\0\x0aLastPlayed");
    let played = played.and_then(|rest| rest.first_chunk::<8>());
    Some((name, played.map(|bytes| u64::from_be_bytes(*bytes))))
}

fn after<'a>(data: &'a [u8], tag: &[u8]) -> Option<&'a [u8]> {
    let start = data.windows(tag.len()).position(|w| w == tag)?;
    data.get(start + tag.len()..)
}

/// Moves the worlds of a game that is going away to a folder of their own.
pub fn keep(saves: &Path, kept: &Path, game: &str) -> Result {
    if list(saves).is_empty() {
        return Ok(());
    }
    files::create_dir(kept)?;
    let mut names =
        std::iter::once(game.to_owned()).chain((2_u32..).map(|n| format!("{game}-{n}")));
    let target = names.find_map(|name| Some(kept.join(name)).filter(|p| !p.exists()));
    let target = target.ok_or(Error::Busy)?;
    fs::rename(saves, &target).map_err(Error::disk(saves))
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::Write;

    #[test]
    fn lists_worlds_with_their_name_and_keeps_them() -> Result {
        let temp = files::testing::TempFolder::new("worlds");
        let saves = temp.0.join("saves");
        let mut data = b"\x0a\0\0\x0a\0\x04Data\x04\0\x0aLastPlayed".to_vec();
        data.extend(1_700_000_000_000_u64.to_be_bytes());
        data.extend(b"\x08\0\x09LevelName\0\x07Casa \xc3\xb1");
        for (folder, data) in [("a", data), ("b", b"broken".to_vec())] {
            let mut gzip = flate2::write::GzEncoder::new(Vec::new(), flate2::Compression::fast());
            gzip.write_all(&data).map_err(Error::disk(&saves))?;
            let bytes = gzip.finish().map_err(Error::disk(&saves))?;
            files::write(&saves.join(folder).join("level.dat"), &bytes)?;
        }
        files::write(&saves.join("not-a-world/x.txt"), b"")?;
        let worlds = list(&saves);
        let names: Vec<_> = worlds.iter().map(|w| w.name.as_str()).collect();
        assert_eq!(names, ["b", "Casa ñ"]);
        assert_eq!(
            worlds.last().map(|w| w.last_played),
            Some(1_700_000_000_000)
        );

        let kept = temp.0.join("kept");
        keep(&saves, &kept, "pack")?;
        assert!(!saves.exists());
        assert_eq!(list(&kept.join("pack")).len(), 2);
        keep(&saves, &kept, "pack")
    }
}
