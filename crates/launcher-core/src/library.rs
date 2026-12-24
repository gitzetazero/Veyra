// SPDX-License-Identifier: GPL-3.0-only
//! The player's games and everything that can happen to them. No disk or network access here.

use serde::Serialize;

/// The official VEYRA game: always first, can be reset but never removed or duplicated.
pub const OFFICIAL_ID: &str = "veyra";

/// Where a game comes from.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize)]
#[serde(rename_all = "lowercase")]
pub enum Source {
    Official,
    Mojang,
    Modrinth,
    CurseForge,
}

/// Something that can be installed.
#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
pub struct Entry {
    pub id: String,
    pub name: String,
    pub source: Source,
    /// Minecraft version. Empty until known, for example for a pasted link.
    pub version: String,
    /// Address of the cover image, if there is one.
    pub cover: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
pub struct Mod {
    pub id: String,
    pub name: String,
    pub version: String,
    pub enabled: bool,
    /// Newer version available, if any.
    pub update: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct World {
    pub name: String,
    /// Day it was last played, as `YYYY-MM-DD`.
    pub last_played: String,
}

/// `percent` is always below 100: a finished download is `Ready`.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize)]
#[serde(tag = "kind", rename_all = "lowercase")]
pub enum Status {
    Ready,
    Running,
    Installing { percent: u8 },
    Failed { percent: u8 },
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Game {
    #[serde(flatten)]
    pub entry: Entry,
    pub mods: Vec<Mod>,
    pub worlds: Vec<World>,
    pub memory_gb: u8,
    pub notify_updates: bool,
    pub status: Status,
}

impl Game {
    /// An installed game with no mods or worlds yet.
    pub fn new(entry: Entry, memory_gb: u8) -> Self {
        Self {
            entry,
            mods: Vec::new(),
            worlds: Vec::new(),
            memory_gb,
            notify_updates: true,
            status: Status::Ready,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum LibraryError {
    #[error("there is no game called {0:?}")]
    UnknownGame(String),
    #[error("{0:?} is already installed")]
    AlreadyInstalled(String),
    #[error("{0:?} cannot do that right now")]
    WrongStatus(String),
    #[error("the official game cannot be removed or duplicated")]
    Official,
}

type Result<T = ()> = std::result::Result<T, LibraryError>;

/// Installed games, in the order they are shown.
#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize)]
#[serde(transparent)]
pub struct Library {
    games: Vec<Game>,
}

impl Library {
    pub fn new(games: Vec<Game>) -> Self {
        Self { games }
    }

    pub fn games(&self) -> &[Game] {
        &self.games
    }

    pub fn contains(&self, id: &str) -> bool {
        self.games.iter().any(|g| g.entry.id == id)
    }

    fn position(&self, id: &str) -> Result<usize> {
        self.games
            .iter()
            .position(|g| g.entry.id == id)
            .ok_or_else(|| LibraryError::UnknownGame(id.into()))
    }

    /// The game, to change its options.
    pub fn game_mut(&mut self, id: &str) -> Result<&mut Game> {
        let index = self.position(id)?;
        self.games
            .get_mut(index)
            .ok_or_else(|| LibraryError::UnknownGame(id.into()))
    }

    /// Moves a game to the status `next` gives for its current one; `None` means it is not allowed.
    fn transition(&mut self, id: &str, next: impl Fn(Status) -> Option<Status>) -> Result {
        let game = self.game_mut(id)?;
        game.status = next(game.status).ok_or_else(|| LibraryError::WrongStatus(id.into()))?;
        Ok(())
    }

    /// Adds the game at the end and starts its download.
    pub fn install(&mut self, entry: Entry, memory_gb: u8) -> Result {
        if self.contains(&entry.id) {
            return Err(LibraryError::AlreadyInstalled(entry.id));
        }
        let mut game = Game::new(entry, memory_gb);
        game.status = Status::Installing { percent: 0 };
        self.games.push(game);
        Ok(())
    }

    /// Records download progress. Reaching 100 leaves the game ready to play.
    pub fn advance(&mut self, id: &str, by: u8) -> Result {
        self.transition(id, |status| match status {
            Status::Installing { percent } => Some(match percent.saturating_add(by) {
                100.. => Status::Ready,
                percent => Status::Installing { percent },
            }),
            _ => None,
        })
    }

    pub fn fail(&mut self, id: &str) -> Result {
        self.transition(id, |status| match status {
            Status::Installing { percent } => Some(Status::Failed { percent }),
            _ => None,
        })
    }

    /// Resumes a failed download from what is already there.
    pub fn retry(&mut self, id: &str) -> Result {
        self.transition(id, |status| match status {
            Status::Failed { percent } => Some(Status::Installing { percent }),
            _ => None,
        })
    }

    pub fn play(&mut self, id: &str) -> Result {
        self.transition(id, |s| (s == Status::Ready).then_some(Status::Running))
    }

    pub fn stop(&mut self, id: &str) -> Result {
        self.transition(id, |s| (s == Status::Running).then_some(Status::Ready))
    }

    /// Removes a game, or cancels its download. A running game has to be closed first.
    pub fn remove(&mut self, id: &str) -> Result {
        let index = self.position(id)?;
        let game = self.game_mut(id)?;
        if game.entry.source == Source::Official {
            return Err(LibraryError::Official);
        }
        if game.status == Status::Running {
            return Err(LibraryError::WrongStatus(id.into()));
        }
        self.games.remove(index);
        Ok(())
    }

    /// Adds a copy right below the original.
    pub fn duplicate(&mut self, id: &str) -> Result {
        let index = self.position(id)?;
        let mut copy = self.game_mut(id)?.clone();
        if copy.entry.source == Source::Official {
            return Err(LibraryError::Official);
        }
        if copy.status != Status::Ready {
            return Err(LibraryError::WrongStatus(id.into()));
        }
        let original = copy.entry.clone();
        for n in 2_u32.. {
            copy.entry.id = format!("{}-{n}", original.id);
            copy.entry.name = format!("{} ({n})", original.name);
            let taken = |g: &Game| g.entry.id == copy.entry.id || g.entry.name == copy.entry.name;
            if !self.games.iter().any(taken) {
                break;
            }
        }
        self.games.insert(index + 1, copy);
        Ok(())
    }

    pub fn toggle_mod(&mut self, id: &str, mod_id: &str) -> Result {
        for m in &mut self.game_mut(id)?.mods {
            if m.id == mod_id {
                m.enabled = !m.enabled;
            }
        }
        Ok(())
    }

    /// Moves every mod with a newer version to it.
    pub fn update_mods(&mut self, id: &str) -> Result {
        for m in &mut self.game_mut(id)?.mods {
            if let Some(version) = m.update.take() {
                m.version = version;
            }
        }
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn entry(id: &str, source: Source) -> Entry {
        Entry {
            id: id.into(),
            name: id.into(),
            source,
            version: "1.21.1".into(),
            cover: None,
        }
    }

    /// VEYRA and one game called `a`.
    fn library() -> Library {
        Library::new(vec![
            Game::new(entry(OFFICIAL_ID, Source::Official), 4),
            Game::new(entry("a", Source::Modrinth), 4),
        ])
    }

    fn status(library: &Library, id: &str) -> Option<Status> {
        let game = library.games().iter().find(|g| g.entry.id == id);
        game.map(|g| g.status)
    }

    fn names(library: &Library) -> Vec<&str> {
        let games = library.games().iter();
        games.map(|g| g.entry.name.as_str()).collect()
    }

    #[test]
    fn installing_adds_the_game_at_the_end_and_finishes_as_ready() {
        let mut lib = library();
        assert_eq!(lib.install(entry("b", Source::CurseForge), 6), Ok(()));
        assert_eq!(names(&lib), [OFFICIAL_ID, "a", "b"]);
        assert_eq!(status(&lib, "b"), Some(Status::Installing { percent: 0 }));
        assert_eq!(lib.advance("b", 99), Ok(()));
        assert_eq!(status(&lib, "b"), Some(Status::Installing { percent: 99 }));
        assert_eq!(lib.advance("b", 255), Ok(()));
        assert_eq!(status(&lib, "b"), Some(Status::Ready));
    }

    #[test]
    fn the_same_pack_is_not_installed_twice() {
        let mut lib = library();
        assert_eq!(
            lib.install(entry("a", Source::Modrinth), 4),
            Err(LibraryError::AlreadyInstalled("a".into()))
        );
        assert_eq!(lib, library());
    }

    #[test]
    fn a_failed_download_resumes_where_it_stopped() {
        let mut lib = Library::default();
        assert_eq!(lib.install(entry("b", Source::Modrinth), 4), Ok(()));
        assert_eq!(lib.advance("b", 43), Ok(()));
        assert_eq!(lib.fail("b"), Ok(()));
        assert!(lib.advance("b", 10).is_err());
        assert_eq!(status(&lib, "b"), Some(Status::Failed { percent: 43 }));
        assert_eq!(lib.retry("b"), Ok(()));
        assert_eq!(status(&lib, "b"), Some(Status::Installing { percent: 43 }));
    }

    #[test]
    fn a_game_is_playable_only_when_ready() {
        let mut lib = library();
        assert_eq!(lib.play("a"), Ok(()));
        assert_eq!(lib.play("a"), Err(LibraryError::WrongStatus("a".into())));
        assert_eq!(lib.stop("a"), Ok(()));
        assert_eq!(status(&lib, "a"), Some(Status::Ready));
        assert_eq!(lib.install(entry("b", Source::Modrinth), 4), Ok(()));
        assert_eq!(lib.play("b"), Err(LibraryError::WrongStatus("b".into())));
        assert_eq!(lib.play("x"), Err(LibraryError::UnknownGame("x".into())));
    }

    #[test]
    fn the_official_game_is_never_removed_or_duplicated() {
        let mut lib = library();
        assert_eq!(lib.remove(OFFICIAL_ID), Err(LibraryError::Official));
        assert_eq!(lib.duplicate(OFFICIAL_ID), Err(LibraryError::Official));
        assert_eq!(lib, library());
    }

    #[test]
    fn a_running_game_is_not_removed() {
        let mut lib = library();
        assert_eq!(lib.play("a"), Ok(()));
        assert_eq!(lib.remove("a"), Err(LibraryError::WrongStatus("a".into())));
        assert_eq!(lib.stop("a"), Ok(()));
        assert_eq!(lib.remove("a"), Ok(()));
        assert_eq!(names(&lib), [OFFICIAL_ID]);
    }

    #[test]
    fn copies_sit_below_the_original_with_their_own_id_and_name() {
        let mut lib = library();
        assert_eq!(lib.duplicate("a"), Ok(()));
        assert_eq!(lib.duplicate("a"), Ok(()));
        assert_eq!(names(&lib), [OFFICIAL_ID, "a", "a (3)", "a (2)"]);
        assert!(lib.contains("a-2") && lib.contains("a-3"));
    }

    #[test]
    fn updating_mods_only_touches_the_ones_with_a_newer_version() {
        let sample = |id: &str, version: &str, update: Option<&str>| Mod {
            id: id.into(),
            name: id.into(),
            version: version.into(),
            enabled: true,
            update: update.map(Into::into),
        };
        let mut game = Game::new(entry("a", Source::Modrinth), 4);
        game.mods = vec![sample("x", "1", Some("2")), sample("y", "5", None)];
        let mut lib = Library::new(vec![game]);
        assert_eq!(lib.update_mods("a"), Ok(()));
        assert_eq!(lib.toggle_mod("a", "y"), Ok(()));
        let mut off = sample("y", "5", None);
        off.enabled = false;
        assert_eq!(
            lib.games().first().map(|g| g.mods.clone()),
            Some(vec![sample("x", "2", None), off])
        );
    }
}
