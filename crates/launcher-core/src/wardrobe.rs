// SPDX-License-Identifier: GPL-3.0-only
//! The skin and the capes of a Premium account, and the skins of others. What is worn is kept by Mojang, so every
//! server shows it.

use std::path::{Path, PathBuf};

use base64::{Engine, prelude::BASE64_STANDARD};
use serde::{Deserialize, Serialize};
use serde_json::{Value, json};
use ureq::http::Request;

use crate::{
    error::{Error, Result},
    files,
    net::{self, Http},
    skin,
};

const PROFILE: &str = "https://api.minecraftservices.com/minecraft/profile";
const SESSIONS: &str = "https://sessionserver.mojang.com/session/minecraft/profile";
const TEXTURES: &str = "https://textures.minecraft.net/";

/// How many of the skins that have been worn are shown.
const KEPT: usize = 12;

/// A skin, seen.
#[derive(Debug, Clone, Serialize)]
pub struct Look {
    /// The name of its file, once it has been worn.
    pub id: String,
    /// Whose skin it is, if it has been looked for.
    pub player: Option<String>,
    pub front: String,
    pub back: String,
    /// The skin itself, for the client.
    pub image: String,
    pub slim: bool,
    #[serde(skip)]
    pub face: Option<String>,
}

#[derive(Debug, Clone, Serialize)]
pub struct Cape {
    pub id: String,
    pub name: String,
    pub picture: String,
    /// The cape itself, for the client.
    pub image: String,
    pub worn: bool,
}

/// Everything that an account can wear.
#[derive(Debug, Clone, Serialize)]
pub struct Wardrobe {
    pub skin: Option<Look>,
    /// The ones that Mojang has given to the account: there are no others.
    pub capes: Vec<Cape>,
    /// The skins worn before, the last one first.
    pub kept: Vec<Look>,
}

#[derive(Debug, Deserialize)]
#[serde(tag = "type", rename_all = "camelCase")]
pub enum Change {
    /// The skin that another player has now.
    Player {
        name: String,
    },
    /// One worn before.
    Kept {
        id: String,
    },
    Cape {
        id: Option<String>,
    },
}

/// A skin as the game wants it.
struct Skin {
    png: Vec<u8>,
    slim: bool,
}

impl Skin {
    fn look(&self, player: Option<String>) -> Result<Look> {
        let body = skin::body(&self.png, Some(self.slim))?;
        Ok(Look {
            id: self.id(),
            player,
            front: body.front,
            back: body.back,
            image: BASE64_STANDARD.encode(&self.png),
            slim: body.slim,
            face: skin::face(&self.png).ok(),
        })
    }

    fn id(&self) -> String {
        let hash = net::sha1_of_bytes(&self.png);
        format!("{hash}{}", if self.slim { "-slim" } else { "" })
    }

    fn keep(&self, folder: &Path) -> Result {
        // Writing it again makes it the last one.
        files::write(&kept_file(folder, &self.id())?, &self.png)
    }
}

fn kept_file(folder: &Path, id: &str) -> Result<PathBuf> {
    let hash = id.strip_suffix("-slim").unwrap_or(id);
    if hash.len() != 40 || !hash.bytes().all(|c| c.is_ascii_hexdigit()) {
        return Err(Error::Refused(format!("{id} is not a skin")));
    }
    Ok(folder.join(format!("{id}.png")))
}

fn read_kept(folder: &Path, id: &str) -> Result<Skin> {
    let path = kept_file(folder, id)?;
    Ok(Skin {
        png: std::fs::read(&path).map_err(Error::disk(&path))?,
        slim: id.ends_with("-slim"),
    })
}

/// The skins worn before. One that cannot be read is not worth an error.
fn kept(folder: &Path) -> Vec<Look> {
    let Ok(entries) = std::fs::read_dir(folder) else {
        return Vec::new();
    };
    let mut all: Vec<_> = entries
        .flatten()
        .filter_map(|entry| {
            let name = entry.file_name().into_string().ok()?;
            let id = name.strip_suffix(".png")?.to_owned();
            Some((entry.metadata().ok()?.modified().ok()?, id))
        })
        .collect();
    all.sort_by(|a, b| b.cmp(a));
    all.iter()
        .filter_map(|(_, id)| read_kept(folder, id).ok()?.look(None).ok())
        .take(KEPT)
        .collect()
}

#[derive(Deserialize)]
struct Profile {
    #[serde(default)]
    skins: Vec<Texture>,
    #[serde(default)]
    capes: Vec<Texture>,
}

#[derive(Deserialize)]
struct Texture {
    id: String,
    state: String,
    url: String,
    #[serde(default)]
    variant: String,
    #[serde(default)]
    alias: String,
}

impl Texture {
    fn worn(&self) -> bool {
        self.state == "ACTIVE"
    }
}

/// Mojang still writes its addresses without the s.
fn texture(http: &Http, url: &str) -> Result<Vec<u8>> {
    let url = url.replacen("http://", "https://", 1);
    if !url.starts_with(TEXTURES) {
        return Err(Error::Corrupt(format!("{url} is not one of Mojang's")));
    }
    http.bytes(&url)
}

/// Asks something about the account, whose profile is the answer.
fn ask(
    http: &Http,
    method: &str,
    path: &str,
    token: &str,
    kind: &str,
    body: &[u8],
) -> Result<Profile> {
    let url = format!("{PROFILE}{path}");
    let request = Request::builder()
        .method(method)
        .uri(&url)
        .header("Authorization", format!("Bearer {token}"))
        .header("Content-Type", kind);
    let failed = Error::format::<ureq::http::Error>("profile");
    let answer = if body.is_empty() {
        http.agent().run(request.body(()).map_err(failed)?)
    } else {
        http.agent().run(request.body(body).map_err(failed)?)
    };
    let mut answer = answer.map_err(|err| match err {
        ureq::Error::StatusCode(401 | 403) => Error::SignIn("Mojang did not accept it".into()),
        ureq::Error::StatusCode(404) => Error::NotOwned,
        ureq::Error::StatusCode(400) => Error::Corrupt("Mojang did not want it".into()),
        err => Error::network(&url, err),
    })?;
    answer
        .body_mut()
        .read_json()
        .map_err(|err| Error::network(&url, err))
}

fn show(http: &Http, folder: &Path, profile: &Profile) -> Result<Wardrobe> {
    let worn = profile.skins.iter().find(|skin| skin.worn());
    let skin = worn
        .map(|worn| {
            let skin = Skin {
                png: texture(http, &worn.url)?,
                slim: worn.variant == "SLIM",
            };
            // The one before it would be lost with the first change.
            if !kept_file(folder, &skin.id())?.exists() {
                skin.keep(folder)?;
            }
            skin.look(None)
        })
        .transpose()?;
    let capes = profile.capes.iter().map(|cape| {
        let png = texture(http, &cape.url)?;
        Ok(Cape {
            id: cape.id.clone(),
            name: cape.alias.clone(),
            picture: skin::cape(&png)?,
            image: BASE64_STANDARD.encode(&png),
            worn: cape.worn(),
        })
    });
    Ok(Wardrobe {
        skin,
        capes: capes.collect::<Result<_>>()?,
        kept: kept(folder),
    })
}

/// What the account of `token` can wear. `folder` has the skins worn before.
pub fn open(http: &Http, folder: &Path, token: &str) -> Result<Wardrobe> {
    show(
        http,
        folder,
        &ask(http, "GET", "", token, "application/json", &[])?,
    )
}

pub fn change(http: &Http, folder: &Path, token: &str, change: &Change) -> Result<Wardrobe> {
    let kind = "application/json";
    let profile = match change {
        Change::Player { name } => return wear(http, folder, token, &of_player(http, name)?.1),
        Change::Kept { id } => return wear(http, folder, token, &read_kept(folder, id)?),
        Change::Cape { id: Some(id) } => {
            let body = json!({ "capeId": id }).to_string();
            ask(http, "PUT", "/capes/active", token, kind, body.as_bytes())?
        }
        Change::Cape { id: None } => ask(http, "DELETE", "/capes/active", token, kind, &[])?,
    };
    show(http, folder, &profile)
}

/// Wears a skin from a file of the player.
pub fn wear_file(http: &Http, folder: &Path, token: &str, path: &Path) -> Result<Wardrobe> {
    let png = std::fs::read(path).map_err(Error::disk(path))?;
    let slim = skin::body(&png, None).map_err(|_| Error::NotSkin)?.slim;
    wear(http, folder, token, &Skin { png, slim })
}

fn wear(http: &Http, folder: &Path, token: &str, skin: &Skin) -> Result<Wardrobe> {
    let (kind, body) = upload(skin);
    let profile = ask(http, "POST", "/skins", token, &kind, &body)?;
    skin.keep(folder)?;
    show(http, folder, &profile)
}

/// A form with a file, as browsers send them.
fn upload(skin: &Skin) -> (String, Vec<u8>) {
    // It is not in the image: it would have to have its own hash inside.
    let edge = format!("veyra-{}", skin.id());
    let variant = if skin.slim { "slim" } else { "classic" };
    let mut body = format!(
        "--{edge}\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n{variant}\r\n\
         --{edge}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\n\
         Content-Type: image/png\r\n\r\n"
    )
    .into_bytes();
    body.extend(&skin.png);
    body.extend(format!("\r\n--{edge}--\r\n").as_bytes());
    (format!("multipart/form-data; boundary={edge}"), body)
}

/// Looks for the skin of another player.
pub fn find(http: &Http, name: &str) -> Result<Look> {
    let (name, skin) = of_player(http, name)?;
    skin.look(Some(name))
}

fn of_player(http: &Http, name: &str) -> Result<(String, Skin)> {
    let name = name.trim();
    let allowed = |c: char| c.is_ascii_alphanumeric() || c == '_';
    if name.is_empty() || name.len() > 25 || !name.chars().all(allowed) {
        return Err(Error::NoPlayer);
    }
    #[derive(Deserialize)]
    struct Player {
        id: String,
        name: String,
    }
    let player: Player = http
        .json(&format!("{PROFILE}/lookup/name/{name}"))
        .map_err(|err| match err {
            Error::Network { source, .. }
                if matches!(*source, ureq::Error::StatusCode(404 | 400)) =>
            {
                Error::NoPlayer
            }
            err => err,
        })?;
    let profile: Value = http.json(&format!("{SESSIONS}/{}", player.id))?;
    let (url, slim) = worn_by(&profile)?;
    let png = texture(http, &url)?;
    Ok((player.name, Skin { png, slim }))
}

/// The address of the skin in a public profile, and whether its arms are slim.
fn worn_by(profile: &Value) -> Result<(String, bool)> {
    let properties = profile.pointer("/properties").and_then(Value::as_array);
    let textures = properties
        .into_iter()
        .flatten()
        .find(|property| property.pointer("/name").and_then(Value::as_str) == Some("textures"))
        .and_then(|property| property.pointer("/value")?.as_str())
        .and_then(|value| BASE64_STANDARD.decode(value).ok())
        .and_then(|bytes| serde_json::from_slice::<Value>(&bytes).ok());
    let skin = textures.as_ref().and_then(|t| t.pointer("/textures/SKIN"));
    // Whoever has never chosen one has the game's, which is not in the profile.
    let url = skin.and_then(|skin| skin.pointer("/url")?.as_str());
    let url = url.ok_or(Error::NoSkin)?;
    let model = skin.and_then(|skin| skin.pointer("/metadata/model")?.as_str());
    Ok((url.into(), model == Some("slim")))
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::files::testing::TempFolder;

    #[test]
    fn reads_public_profiles() -> Result {
        let profile = |textures: Value| {
            let value = BASE64_STANDARD.encode(textures.to_string());
            json!({ "id": "a", "properties": [{ "name": "textures", "value": value }] })
        };
        let url = "http://textures.minecraft.net/texture/abc";
        let slim = profile(
            json!({ "textures": { "SKIN": { "url": url, "metadata": { "model": "slim" } } } }),
        );
        assert_eq!(worn_by(&slim)?, (url.into(), true));
        let classic = profile(json!({ "textures": { "SKIN": { "url": url } } }));
        assert_eq!(worn_by(&classic)?, (url.into(), false));
        let none = profile(json!({ "textures": {} }));
        assert!(matches!(worn_by(&none), Err(Error::NoSkin)));
        Ok(())
    }

    #[test]
    fn only_mojang_gives_textures() {
        for url in [
            "https://example.com/a",
            "http://textures.minecraft.net.example.com/a",
            "file:///c:/a",
        ] {
            let answer = texture(&Http::default(), url);
            assert!(matches!(answer, Err(Error::Corrupt(_))), "{url}");
        }
    }

    #[test]
    fn keeps_skins_by_what_they_are() -> Result {
        let temp = TempFolder::new("wardrobe");
        let skin = Skin {
            png: b"image".to_vec(),
            slim: true,
        };
        skin.keep(&temp.0)?;
        let again = read_kept(&temp.0, &skin.id())?;
        assert_eq!((again.png, again.slim), (skin.png, true));
        // It is not an image, so it is not shown.
        assert!(kept(&temp.0).is_empty());
        for id in ["../settings", "", "zz", "..\\a-slim"] {
            assert!(read_kept(&temp.0, id).is_err(), "{id}");
        }
        Ok(())
    }

    #[test]
    fn uploads_the_image_and_its_arms() {
        let skin = Skin {
            png: vec![1, 2, 3],
            slim: false,
        };
        let (kind, body) = upload(&skin);
        let edge = kind.split("boundary=").nth(1).unwrap_or_default();
        let text = String::from_utf8_lossy(&body);
        assert!(text.starts_with(&format!("--{edge}\r\n")));
        assert!(text.contains("name=\"variant\"\r\n\r\nclassic\r\n"));
        assert!(text.contains("Content-Type: image/png\r\n\r\n\u{1}\u{2}\u{3}\r\n"));
        assert!(text.ends_with(&format!("\r\n--{edge}--\r\n")));
    }

    #[test]
    #[ignore = "asks Mojang"]
    fn finds_a_player() -> Result {
        let look = find(&Http::default(), "jeb_")?;
        assert_eq!(look.player.as_deref(), Some("jeb_"));
        let nobody = find(&Http::default(), "aq_9_zz_81_kk_x7");
        assert!(matches!(nobody, Err(Error::NoPlayer)), "{nobody:?}");
        Ok(())
    }
}
