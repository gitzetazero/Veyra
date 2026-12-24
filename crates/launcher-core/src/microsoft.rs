// SPDX-License-Identifier: GPL-3.0-only
//! Signing in with Microsoft: the player types a code on Microsoft's page, and VEYRA never sees the password.
//! Microsoft's token is then exchanged for Xbox's, and that one for Minecraft's.

use std::{
    thread,
    time::{Duration, SystemTime, UNIX_EPOCH},
};

use serde::{Deserialize, Serialize, de::DeserializeOwned};
use serde_json::{Value, json};
use ureq::http::Response;

use crate::{
    error::{Error, Result},
    net::{Http, Job},
    skin,
    vault::Tokens,
};

const LOGIN: &str = "https://login.microsoftonline.com/consumers/oauth2/v2.0";
const SCOPE: &str = "XboxLive.signin offline_access";
const MINECRAFT: &str = "https://api.minecraftservices.com";

/// A code for the player to type on Microsoft's page.
#[derive(Debug, Clone, Deserialize)]
pub struct Code {
    pub user_code: String,
    device_code: String,
    expires_in: u64,
    interval: u64,
}

impl Code {
    /// The page, with the code already typed.
    pub fn url(&self) -> String {
        page_for(&self.user_code)
    }
}

pub fn page_for(code: &str) -> String {
    format!("https://www.microsoft.com/link?otc={code}")
}

/// Someone who has signed in and owns Minecraft.
pub struct SignedIn {
    pub id: String,
    pub name: String,
    pub face: Option<String>,
    pub tokens: Tokens,
}

type Answer = std::result::Result<Response<ureq::Body>, ureq::Error>;

/// The status and the document of an answer, also when the status is an error.
fn read<T: DeserializeOwned>(url: &str, answer: Answer) -> Result<(u16, T)> {
    let mut answer = answer.map_err(|err| Error::network(url, err))?;
    let status = answer.status().as_u16();
    let body = answer
        .body_mut()
        .read_to_vec()
        .map_err(|err| Error::network(url, err))?;
    if status >= 500 {
        return Err(Error::network(url, ureq::Error::StatusCode(status)));
    }
    // An empty answer is a document without anything in it.
    let body = if body.is_empty() {
        b"{}".to_vec()
    } else {
        body
    };
    Ok((
        status,
        serde_json::from_slice(&body).map_err(Error::format(url))?,
    ))
}

fn form<T: DeserializeOwned>(http: &Http, url: &str, fields: &[(&str, &str)]) -> Result<(u16, T)> {
    let request = http
        .agent()
        .post(url)
        .config()
        .http_status_as_error(false)
        .build();
    read(url, request.send_form(fields.iter().copied()))
}

fn post<T: DeserializeOwned>(http: &Http, url: &str, body: &impl Serialize) -> Result<(u16, T)> {
    let request = http
        .agent()
        .post(url)
        .config()
        .http_status_as_error(false)
        .build();
    read(
        url,
        request.header("Accept", "application/json").send_json(body),
    )
}

fn text(document: &Value, path: &str) -> Result<String> {
    let value = document.pointer(path).and_then(Value::as_str);
    value
        .map(Into::into)
        .ok_or_else(|| Error::Corrupt(format!("sign-in answer without {path}")))
}

pub fn request_code(http: &Http, client_id: &str) -> Result<Code> {
    let url = format!("{LOGIN}/devicecode");
    let (status, answer) =
        form::<Value>(http, &url, &[("client_id", client_id), ("scope", SCOPE)])?;
    if status != 200 {
        return Err(refused(&answer));
    }
    serde_json::from_value(answer).map_err(Error::format(&url))
}

/// Microsoft's reason, without anything secret.
fn refused(answer: &Value) -> Error {
    Error::SignIn(text(answer, "/error").unwrap_or_else(|_| "refused".into()))
}

/// Waits for the player to type the code.
pub fn wait_for_code(http: &Http, client_id: &str, code: &Code, job: &Job) -> Result<SignedIn> {
    let url = format!("{LOGIN}/token");
    let mut wait = code.interval.clamp(1, 30);
    let ends = now() + code.expires_in;
    while now() < ends {
        for _ in 0..wait * 4 {
            job.check()?;
            thread::sleep(Duration::from_millis(250));
        }
        let answer = form::<Value>(
            http,
            &url,
            &[
                ("client_id", client_id),
                ("grant_type", "urn:ietf:params:oauth:grant-type:device_code"),
                ("device_code", &code.device_code),
            ],
        );
        let (status, answer) = match answer {
            // The connection may come back while the player is still typing.
            Err(Error::Network { .. }) => continue,
            answer => answer?,
        };
        if status == 200 {
            return enter(http, &answer);
        }
        match text(&answer, "/error")?.as_str() {
            "authorization_pending" => {}
            "slow_down" => wait += 5,
            _ => return Err(refused(&answer)),
        }
    }
    Err(Error::SignIn("the code expired".into()))
}

/// Signs in again without asking the player for anything.
pub fn refresh(http: &Http, client_id: &str, token: &str) -> Result<SignedIn> {
    let url = format!("{LOGIN}/token");
    let fields = [
        ("client_id", client_id),
        ("grant_type", "refresh_token"),
        ("refresh_token", token),
        ("scope", SCOPE),
    ];
    let (status, answer) = form::<Value>(http, &url, &fields)?;
    if status == 200 {
        enter(http, &answer)
    } else {
        Err(refused(&answer))
    }
}

/// From Microsoft's token to Minecraft's, and who the player is.
fn enter(http: &Http, microsoft: &Value) -> Result<SignedIn> {
    let ticket = format!("d={}", text(microsoft, "/access_token")?);
    let (status, xbox) = post::<Value>(
        http,
        "https://user.auth.xboxlive.com/user/authenticate",
        &json!({
            "Properties": { "AuthMethod": "RPS", "SiteName": "user.auth.xboxlive.com", "RpsTicket": ticket },
            "RelyingParty": "http://auth.xboxlive.com",
            "TokenType": "JWT",
        }),
    )?;
    if status != 200 {
        return Err(Error::Xbox(format!("status {status}")));
    }
    let (status, xsts) = post::<Value>(
        http,
        "https://xsts.auth.xboxlive.com/xsts/authorize",
        &json!({
            "Properties": { "SandboxId": "RETAIL", "UserTokens": [text(&xbox, "/Token")?] },
            "RelyingParty": "rp://api.minecraftservices.com/",
            "TokenType": "JWT",
        }),
    )?;
    if status != 200 {
        // For example an account without an Xbox profile, or a child's without permission.
        let code = xsts.pointer("/XErr").and_then(Value::as_u64);
        return Err(Error::Xbox(
            code.map_or(format!("status {status}"), |c| c.to_string()),
        ));
    }
    let user = text(&xsts, "/DisplayClaims/xui/0/uhs")?;
    let identity = format!("XBL3.0 x={user};{}", text(&xsts, "/Token")?);
    let url = format!("{MINECRAFT}/authentication/login_with_xbox");
    let (status, minecraft) = post::<Value>(http, &url, &json!({ "identityToken": identity }))?;
    if status != 200 {
        return Err(Error::SignIn(format!("Minecraft answered {status}")));
    }
    let token = text(&minecraft, "/access_token")?;
    let lasts = minecraft
        .pointer("/expires_in")
        .and_then(Value::as_u64)
        .unwrap_or(0);

    let profile = profile(http, &token)?;
    let skin = profile.skins.iter().find(|s| s.state == "ACTIVE");
    // Signing in is worth more than the picture.
    let face = skin.and_then(|skin| {
        let url = skin.url.replacen("http://", "https://", 1);
        let known = url.starts_with("https://textures.minecraft.net/");
        known
            .then(|| http.bytes(&url).and_then(|png| skin::face(&png)).ok())
            .flatten()
    });
    Ok(SignedIn {
        id: profile.id,
        name: profile.name,
        face,
        tokens: Tokens {
            refresh: text(microsoft, "/refresh_token")?,
            minecraft: token,
            expires: now() + lasts,
        },
    })
}

#[derive(Deserialize)]
struct Profile {
    id: String,
    name: String,
    #[serde(default)]
    skins: Vec<Skin>,
}

#[derive(Deserialize)]
struct Skin {
    state: String,
    url: String,
}

/// Only accounts that own Minecraft have a profile.
fn profile(http: &Http, token: &str) -> Result<Profile> {
    let url = format!("{MINECRAFT}/minecraft/profile");
    let request = http
        .agent()
        .get(&url)
        .config()
        .http_status_as_error(false)
        .build();
    let answer = request
        .header("Authorization", format!("Bearer {token}"))
        .call();
    match read::<Value>(&url, answer)? {
        (200, profile) => serde_json::from_value(profile).map_err(Error::format(&url)),
        (404, _) => Err(Error::NotOwned),
        (status, _) => Err(Error::SignIn(format!("Minecraft answered {status}"))),
    }
}

/// Seconds since 1970.
pub fn now() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map_or(0, |time| time.as_secs())
}
