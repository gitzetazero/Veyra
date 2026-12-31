// SPDX-License-Identifier: GPL-3.0-only
//! The one error type of everything that touches the network, the disk or a process.

use std::{io, path::Path};

use crate::accounts::AccountError;

#[derive(Debug, thiserror::Error)]
pub enum Error {
    #[error("cancelled")]
    Cancelled,
    #[error("{url}: {source}")]
    Network {
        url: String,
        source: Box<ureq::Error>,
    },
    #[error("{path}: {source}")]
    Disk { path: String, source: io::Error },
    /// Downloaded or stored data that is not what it should be.
    #[error("{0}")]
    Corrupt(String),
    #[error("not supported: {0}")]
    Unsupported(String),
    /// The game only runs on this Mac with something of Apple's that is not installed.
    #[error("Rosetta is not installed")]
    Rosetta,
    #[error("{0} failed: {1}")]
    Process(String, String),
    /// The player has to sign in, or sign in again.
    #[error("sign-in needed: {0}")]
    SignIn(String),
    #[error("this Microsoft account does not own Minecraft")]
    NotOwned,
    #[error("this Microsoft account cannot use Xbox services: {0}")]
    Xbox(String),
    #[error("the system's password store failed: {0}")]
    Vault(String),
    #[error(transparent)]
    Account(#[from] AccountError),
    #[error("there is no player with that name")]
    NoPlayer,
    /// They wear one of the skins that the game gives.
    #[error("that player has no skin of their own")]
    NoSkin,
    #[error("that image is not a skin")]
    NotSkin,
    /// The game is running or being installed.
    #[error("the game is busy")]
    Busy,
    /// A game is running or being installed, so the launcher cannot be updated.
    #[error("a game is busy")]
    GamesBusy,
    #[error("the launcher is being updated")]
    Updating,
    /// Something the UI should not have asked for.
    #[error("{0}")]
    Refused(String),
}

pub type Result<T = ()> = std::result::Result<T, Error>;

impl Error {
    /// Which message the UI shows for it.
    pub fn code(&self) -> &'static str {
        match self {
            Self::Cancelled => "cancelled",
            Self::Network { source, .. } => match source.as_ref() {
                ureq::Error::StatusCode(404) => "notFound",
                ureq::Error::StatusCode(429) => "tooMany",
                _ => "network",
            },
            Self::Disk { .. } => "disk",
            Self::Corrupt(_) => "corrupt",
            Self::Unsupported(_) => "unsupported",
            Self::Rosetta => "rosetta",
            Self::Process(..) => "process",
            Self::SignIn(_) => "signIn",
            Self::NotOwned => "notOwned",
            Self::Xbox(_) => "xbox",
            // Windows and macOS always have a password store. On Linux it is one more program.
            Self::Vault(_) if cfg!(target_os = "linux") => "keyring",
            Self::Vault(_) => "vault",
            Self::NoPlayer => "noPlayer",
            Self::NoSkin => "noSkin",
            Self::NotSkin => "notSkin",
            Self::GamesBusy => "gamesBusy",
            Self::Updating => "updating",
            Self::Account(AccountError::NeedsPremium) => "needsPremium",
            Self::Account(AccountError::InvalidName) => "invalidName",
            Self::Account(AccountError::NameTaken) => "nameTaken",
            Self::Account(AccountError::Unknown) | Self::Busy | Self::Refused(_) => "failed",
        }
    }

    pub fn network(url: &str, source: ureq::Error) -> Self {
        Self::Network {
            url: url.into(),
            source: Box::new(source),
        }
    }

    /// For `map_err`: names the file an I/O error is about.
    pub fn disk(path: &Path) -> impl FnOnce(io::Error) -> Self {
        let path = path.display().to_string();
        move |source| Self::Disk { path, source }
    }

    /// For `map_err`: names the document that could not be understood.
    pub fn format<E: std::fmt::Display>(what: &str) -> impl FnOnce(E) -> Self {
        let what = what.to_owned();
        move |err| Self::Corrupt(format!("{what}: {err}"))
    }
}
