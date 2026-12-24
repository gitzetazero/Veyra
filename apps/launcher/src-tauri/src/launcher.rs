// SPDX-License-Identifier: GPL-3.0-only
//! What the launcher knows, and what each action from the UI does to it.

use serde::{Deserialize, Serialize};
use veyra_launcher_core::{
    accounts::{AccountError, Accounts},
    library::{Entry, Library, LibraryError, Source, Status},
    search::{Results, SourceFilter, resolve_link, search},
    settings::{MEMORY_GB, Settings},
};

use crate::sample;

/// Everything the UI draws. Sent again after every change.
#[derive(Debug, Clone, Serialize)]
pub struct State {
    pub games: Library,
    pub accounts: Accounts,
    pub settings: Settings,
}

#[derive(Debug, Deserialize)]
#[serde(
    tag = "type",
    rename_all = "camelCase",
    rename_all_fields = "camelCase"
)]
pub enum Action {
    /// `pack` is an id from the catalogue or a link to a modpack.
    Install {
        pack: String,
    },
    Retry {
        id: String,
    },
    Play {
        id: String,
    },
    Stop {
        id: String,
    },
    /// Also cancels a download.
    Remove {
        id: String,
        #[expect(dead_code, reason = "sample games have no world files")]
        delete_worlds: bool,
    },
    /// Puts the official game back to how it was when installed.
    Reset {
        #[expect(dead_code, reason = "sample games have no world files")]
        delete_worlds: bool,
    },
    Duplicate {
        id: String,
    },
    SetVersion {
        id: String,
        version: String,
    },
    SetMemory {
        id: String,
        memory_gb: u8,
    },
    SetNotifyUpdates {
        id: String,
        notify: bool,
    },
    ToggleMod {
        id: String,
        mod_id: String,
    },
    UpdateMods {
        id: String,
    },
    /// Signs in with a Microsoft account that owns Minecraft.
    AddPremium,
    AddOffline {
        name: String,
    },
    SelectAccount {
        id: String,
    },
    RemoveAccount {
        id: String,
    },
}

#[derive(Debug, PartialEq, Eq, thiserror::Error)]
pub enum ActionError {
    #[error(transparent)]
    Library(#[from] LibraryError),
    #[error(transparent)]
    Account(#[from] AccountError),
    #[error("there is no modpack at {0:?}")]
    UnknownPack(String),
    #[error("Minecraft {0:?} cannot be chosen for this game")]
    Version(String),
}

impl ActionError {
    /// Which message the UI shows for it.
    pub fn code(&self) -> &'static str {
        match self {
            Self::Account(AccountError::NeedsPremium) => "needsPremium",
            Self::Account(AccountError::InvalidName) => "invalidName",
            Self::Account(AccountError::NameTaken) => "nameTaken",
            _ => "failed",
        }
    }
}

pub struct Launcher {
    pub state: State,
    catalog: Vec<Entry>,
    sample_failure_shown: bool,
    /// Whether a thread is already moving the downloads.
    pub downloading: bool,
}

impl Launcher {
    pub fn new(settings: Settings) -> Self {
        Self {
            state: State {
                games: sample::library(),
                accounts: Accounts::default(),
                settings,
            },
            catalog: sample::catalog(),
            sample_failure_shown: false,
            downloading: false,
        }
    }

    pub fn search(&self, query: &str, source: SourceFilter) -> Results {
        search(&self.state.games, &self.catalog, query, source)
    }

    pub fn apply(&mut self, action: Action) -> Result<(), ActionError> {
        let games = &mut self.state.games;
        match action {
            Action::Install { pack } => {
                let by_id = || self.catalog.iter().find(|e| e.id == pack).cloned();
                let entry = resolve_link(&self.catalog, &pack).or_else(by_id);
                let entry = entry.ok_or(ActionError::UnknownPack(pack))?;
                games.install(entry, self.state.settings.memory_gb)?;
            }
            Action::Retry { id } => games.retry(&id)?,
            Action::Play { id } => games.play(&id)?,
            Action::Stop { id } => games.stop(&id)?,
            Action::Remove {
                id,
                delete_worlds: _,
            } => games.remove(&id)?,
            Action::Reset { delete_worlds: _ } => {
                let fresh = sample::official();
                let game = games.game_mut(&fresh.entry.id)?;
                if game.status != Status::Ready {
                    return Err(LibraryError::WrongStatus(fresh.entry.id).into());
                }
                *game = fresh;
            }
            Action::Duplicate { id } => games.duplicate(&id)?,
            Action::SetVersion { id, version } => {
                let game = games.game_mut(&id)?;
                // A modpack is made for one version.
                let choosable = matches!(game.entry.source, Source::Official | Source::Mojang);
                if !choosable || !sample::VERSIONS.contains(&version.as_str()) {
                    return Err(ActionError::Version(version));
                }
                if game.status != Status::Ready {
                    return Err(LibraryError::WrongStatus(id).into());
                }
                game.entry.version = version;
            }
            Action::SetMemory { id, memory_gb } => {
                games.game_mut(&id)?.memory_gb =
                    memory_gb.clamp(*MEMORY_GB.start(), *MEMORY_GB.end());
            }
            Action::SetNotifyUpdates { id, notify } => games.game_mut(&id)?.notify_updates = notify,
            Action::ToggleMod { id, mod_id } => games.toggle_mod(&id, &mod_id)?,
            Action::UpdateMods { id } => games.update_mods(&id)?,
            Action::AddPremium => {
                let accounts = &mut self.state.accounts;
                let signed_in = |id: &str| accounts.list().iter().any(|a| a.id == id);
                let [first, ..] = sample::PREMIUM_ACCOUNTS;
                let mut samples = sample::PREMIUM_ACCOUNTS.into_iter();
                let (id, name, face) = samples.find(|(id, ..)| !signed_in(id)).unwrap_or(first);
                accounts.add_premium(id, name, Some(face.into()));
            }
            Action::AddOffline { name } => self.state.accounts.add_offline(name.trim())?,
            Action::SelectAccount { id } => self.state.accounts.select(&id)?,
            Action::RemoveAccount { id } => self.state.accounts.remove(&id)?,
        }
        Ok(())
    }

    /// Moves the sample downloads forward. Returns whether any is still going.
    pub fn tick_downloads(&mut self) -> bool {
        let games = &mut self.state.games;
        let active = games.games().iter().filter_map(|g| match g.status {
            Status::Installing { percent } => Some((g.entry.id.clone(), percent)),
            _ => None,
        });
        for (id, percent) in active.collect::<Vec<_>>() {
            let fails =
                !self.sample_failure_shown && (id.as_str(), percent) == sample::FAILING_DOWNLOAD;
            self.sample_failure_shown |= fails;
            // Both only refuse games that are not downloading, and these are.
            let _ = if fails {
                games.fail(&id)
            } else {
                games.advance(&id, 1)
            };
        }
        let mut games = games.games().iter();
        games.any(|g| matches!(g.status, Status::Installing { .. }))
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use veyra_launcher_core::library::OFFICIAL_ID;

    fn status(launcher: &Launcher, id: &str) -> Option<Status> {
        let mut games = launcher.state.games.games().iter();
        games.find(|g| g.entry.id == id).map(|g| g.status)
    }

    #[test]
    fn the_official_game_comes_first() {
        let launcher = Launcher::new(Settings::default());
        let first = launcher.state.games.games().first();
        assert_eq!(first.map(|g| g.entry.id.as_str()), Some(OFFICIAL_ID));
    }

    #[test]
    fn installs_from_the_catalogue_or_a_link() {
        let mut launcher = Launcher::new(Settings::default());
        let link = "https://modrinth.com/modpack/something-new";
        for pack in ["rlcraft", link] {
            assert_eq!(
                launcher.apply(Action::Install { pack: pack.into() }),
                Ok(())
            );
        }
        while launcher.tick_downloads() {}
        assert_eq!(status(&launcher, "rlcraft"), Some(Status::Ready));
        assert_eq!(status(&launcher, "something-new"), Some(Status::Ready));
        let unknown = Action::Install {
            pack: "nope".into(),
        };
        assert_eq!(
            launcher.apply(unknown),
            Err(ActionError::UnknownPack("nope".into()))
        );
    }

    #[test]
    fn the_failing_sample_fails_once_and_then_finishes() {
        let mut launcher = Launcher::new(Settings::default());
        let (id, percent) = sample::FAILING_DOWNLOAD;
        assert_eq!(launcher.apply(Action::Install { pack: id.into() }), Ok(()));
        while launcher.tick_downloads() {}
        assert_eq!(status(&launcher, id), Some(Status::Failed { percent }));
        assert_eq!(launcher.apply(Action::Retry { id: id.into() }), Ok(()));
        while launcher.tick_downloads() {}
        assert_eq!(status(&launcher, id), Some(Status::Ready));
    }

    #[test]
    fn only_offered_versions_can_be_chosen_and_never_for_a_modpack() {
        let mut launcher = Launcher::new(Settings::default());
        let mut set = |id: &str, version: &str| {
            launcher.apply(Action::SetVersion {
                id: id.into(),
                version: version.into(),
            })
        };
        assert_eq!(set(OFFICIAL_ID, "1.21.1"), Ok(()));
        assert_eq!(
            set(OFFICIAL_ID, "../x"),
            Err(ActionError::Version("../x".into()))
        );
        assert_eq!(
            set("skyfactory-4", "26.3"),
            Err(ActionError::Version("26.3".into()))
        );
    }

    #[test]
    fn an_offline_account_needs_a_premium_one() {
        let mut launcher = Launcher::new(Settings::default());
        let offline = || Action::AddOffline {
            name: " Steve ".into(),
        };
        let refused = launcher.apply(offline()).map_err(|err| err.code());
        assert_eq!(refused, Err("needsPremium"));
        assert_eq!(launcher.apply(Action::AddPremium), Ok(()));
        assert_eq!(launcher.apply(offline()), Ok(()));
        let active = launcher.state.accounts.active().map(|a| a.name.as_str());
        assert_eq!(active, Some("Steve"));
    }

    #[test]
    fn resetting_puts_the_official_game_back() {
        let mut launcher = Launcher::new(Settings::default());
        let id = || OFFICIAL_ID.to_owned();
        assert_eq!(
            launcher.apply(Action::SetMemory {
                id: id(),
                memory_gb: 200
            }),
            Ok(())
        );
        let first = |l: &Launcher| l.state.games.games().first().map(|g| g.memory_gb);
        assert_eq!(first(&launcher), Some(64));
        assert_eq!(
            launcher.apply(Action::Reset {
                delete_worlds: false
            }),
            Ok(())
        );
        assert_eq!(launcher.state.games, sample::library());
    }
}
