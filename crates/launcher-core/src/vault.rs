// SPDX-License-Identifier: GPL-3.0-only
//! Keeps sign-ins on disk, encrypted. The key is in the system's password store, which has no room for the sign-ins
//! themselves on Windows.

use std::{collections::BTreeMap, fs, path::PathBuf};

use chacha20poly1305::{
    ChaCha20Poly1305, Key, Nonce,
    aead::{Aead, KeyInit},
};
use serde::{Deserialize, Serialize};

use crate::{
    error::{Error, Result},
    files,
};

/// What signing in gives. Never shown, logged or sent to anyone but Microsoft and Mojang.
#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Tokens {
    /// Gets a new `minecraft` token without signing in again.
    pub refresh: String,
    pub minecraft: String,
    /// When `minecraft` stops working, in seconds since 1970.
    pub expires: u64,
}

/// Tokens by account id.
pub type AllTokens = BTreeMap<String, Tokens>;

pub struct Vault {
    file: PathBuf,
    service: String,
}

const NONCE: usize = 12;

impl Vault {
    /// `service` is the name of the key in the system's password store.
    pub fn new(file: PathBuf, service: &str) -> Self {
        Self {
            file,
            service: service.into(),
        }
    }

    pub fn load(&self) -> Result<AllTokens> {
        let bytes = match fs::read(&self.file) {
            Ok(bytes) => bytes,
            Err(err) if err.kind() == std::io::ErrorKind::NotFound => return Ok(AllTokens::new()),
            Err(err) => return Err(Error::disk(&self.file)(err)),
        };
        let key = self.key()?;
        let key = key.ok_or_else(|| Error::Vault("the key is missing".into()))?;
        open(&key, &bytes)
    }

    pub fn save(&self, tokens: &AllTokens) -> Result {
        let key = match self.key()? {
            Some(key) => key,
            None => self.new_key()?,
        };
        files::write(&self.file, &seal(&key, tokens)?)
    }

    /// Fails if the system has nowhere to keep the key.
    pub fn check(&self) -> Result {
        self.key().map(|_| ())
    }

    fn entry(&self) -> Result<keyring::Entry> {
        keyring::Entry::new(&self.service, "sign-ins").map_err(|err| Error::Vault(err.to_string()))
    }

    fn key(&self) -> Result<Option<[u8; 32]>> {
        match self.entry()?.get_secret() {
            Ok(secret) => Ok(secret.try_into().ok()),
            Err(keyring::Error::NoEntry) => Ok(None),
            Err(err) => Err(Error::Vault(err.to_string())),
        }
    }

    fn new_key(&self) -> Result<[u8; 32]> {
        let key = random()?;
        let saved = self.entry()?.set_secret(&key);
        saved.map_err(|err| Error::Vault(err.to_string()))?;
        Ok(key)
    }
}

fn random<const N: usize>() -> Result<[u8; N]> {
    let mut bytes = [0; N];
    getrandom::fill(&mut bytes).map_err(|err| Error::Vault(err.to_string()))?;
    Ok(bytes)
}

/// A random number used once, followed by the encrypted tokens.
fn seal(key: &[u8; 32], tokens: &AllTokens) -> Result<Vec<u8>> {
    let nonce: [u8; NONCE] = random()?;
    let plain = serde_json::to_vec(tokens).map_err(Error::format("sign-ins"))?;
    let cipher = ChaCha20Poly1305::new(&Key::from(*key));
    let sealed = cipher.encrypt(&Nonce::from(nonce), plain.as_slice());
    let sealed = sealed.map_err(|_| Error::Vault("could not encrypt".into()))?;
    Ok([nonce.as_slice(), &sealed].concat())
}

fn open(key: &[u8; 32], bytes: &[u8]) -> Result<AllTokens> {
    let broken = || Error::Vault("the saved sign-ins cannot be read".into());
    let (nonce, sealed) = bytes.split_first_chunk::<NONCE>().ok_or_else(broken)?;
    let cipher = ChaCha20Poly1305::new(&Key::from(*key));
    let plain = cipher.decrypt(&Nonce::from(*nonce), sealed);
    let plain = plain.map_err(|_| broken())?;
    serde_json::from_slice(&plain).map_err(|_| broken())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_the_same_key_opens_unchanged_tokens() -> Result {
        let tokens = Tokens {
            refresh: "secret-refresh".into(),
            minecraft: "secret-minecraft".into(),
            expires: 5,
        };
        let all = AllTokens::from([("a".to_owned(), tokens)]);
        let key = [7; 32];
        let mut sealed = seal(&key, &all)?;
        assert!(!String::from_utf8_lossy(&sealed).contains("secret"));
        assert!(open(&key, &sealed)? == all);
        assert!(open(&[8; 32], &sealed).is_err());
        assert!(open(&key, b"short").is_err());
        if let Some(byte) = sealed.last_mut() {
            *byte ^= 1;
        }
        assert!(open(&key, &sealed).is_err());
        Ok(())
    }
}
