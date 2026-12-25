// SPDX-License-Identifier: GPL-3.0-only
//! The player's games: what they are and in which order they are shown. No network access here.

use serde::{Deserialize, Serialize};

use crate::{
    error::{Error, Result},
    horizon,
    loader::Loader,
    net::Progress,
};

/// The official VEYRA game: always first, can be reset but never removed or duplicated.
pub const OFFICIAL_ID: &str = "veyra";

/// Where a game comes from.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum Source {
    Official,
    /// Minecraft on its own.
    Mojang,
    Modrinth,
    /// Another game, with its own launcher underneath. See [`crate::horizon`].
    Horizon,
}

/// Something found that can be installed.
#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
pub struct Entry {
    /// Id of the project. Empty for Minecraft on its own.
    pub id: String,
    pub name: String,
    pub source: Source,
    pub author: String,
    /// Address of the cover image, if there is one.
    pub cover: Option<String>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, Serialize)]
#[serde(tag = "kind", rename_all = "lowercase")]
pub enum Status {
    /// Not installed yet, or not completely.
    New,
    #[default]
    Ready,
    Installing(Progress),
    /// Its files are being changed. It takes a moment and cannot be cancelled.
    Busy,
    Running,
}

impl Status {
    pub fn is_idle(self) -> bool {
        matches!(self, Self::New | Self::Ready)
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Game {
    /// Also the name of its folder.
    pub id: String,
    pub name: String,
    pub source: Source,
    /// Modrinth project of the modpack. Missing when it was installed from a file.
    #[serde(default)]
    pub project: Option<String>,
    #[serde(default)]
    pub cover: Option<String>,
    /// Minecraft version. Empty until known.
    #[serde(default)]
    pub minecraft: String,
    /// The oldest version whose servers it can join, when that is not only its own.
    #[serde(skip_deserializing)]
    pub servers_since: Option<&'static str>,
    /// Version of the VEYRA client, for the official game.
    #[serde(skip_deserializing)]
    pub client: Option<String>,
    #[serde(default)]
    pub loader: Option<Loader>,
    pub memory_gb: u8,
    /// Whether its own files are in place. Minecraft itself is checked every time.
    #[serde(default)]
    pub installed: bool,
    /// Whether the player does not want VEYRA to install it by itself.
    #[serde(default)]
    pub declined: bool,
    /// Files VEYRA put in the official game, to replace them when they change.
    #[serde(default)]
    pub provided: Vec<String>,
    #[serde(skip_deserializing)]
    pub status: Status,
    /// Why the last installation or session ended badly, as an [`Error::code`].
    #[serde(skip_deserializing)]
    pub problem: Option<&'static str>,
}

impl Game {
    pub fn new(id: &str, name: &str, source: Source, memory_gb: u8) -> Self {
        Self {
            id: id.into(),
            name: name.into(),
            source,
            project: None,
            cover: None,
            minecraft: String::new(),
            servers_since: None,
            client: None,
            loader: None,
            memory_gb,
            installed: false,
            declined: false,
            provided: Vec::new(),
            status: Status::New,
            problem: None,
        }
    }

    /// The status when nothing is happening to it.
    pub fn idle(&self) -> Status {
        if self.installed {
            Status::Ready
        } else {
            Status::New
        }
    }
}

/// The games, in the order they are shown.
#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize)]
#[serde(transparent)]
pub struct Library {
    games: Vec<Game>,
}

impl Library {
    /// The saved games, after the ones that are always there: the official one and the ones VEYRA offers.
    pub fn new(saved: Vec<Game>, fixed: Vec<Game>) -> Self {
        let mut games = fixed;
        for mut game in saved {
            game.status = game.idle();
            match games.iter_mut().find(|g| g.id == game.id) {
                Some(known) => {
                    game.servers_since = known.servers_since;
                    game.client = known.client.take();
                    *known = game;
                }
                None => games.push(game),
            }
        }
        Self { games }
    }

    pub fn games(&self) -> &[Game] {
        &self.games
    }

    fn position(&self, id: &str) -> Result<usize> {
        let position = self.games.iter().position(|g| g.id == id);
        position.ok_or_else(|| Error::Refused(format!("there is no game {id:?}")))
    }

    pub fn get(&self, id: &str) -> Result<&Game> {
        let index = self.position(id)?;
        self.games.get(index).ok_or(Error::Busy)
    }

    pub fn get_mut(&mut self, id: &str) -> Result<&mut Game> {
        let index = self.position(id)?;
        self.games.get_mut(index).ok_or(Error::Busy)
    }

    /// The game, only if it is neither running nor being installed.
    pub fn idle_mut(&mut self, id: &str) -> Result<&mut Game> {
        let game = self.get_mut(id)?;
        if game.status.is_idle() {
            Ok(game)
        } else {
            Err(Error::Busy)
        }
    }

    /// Whether no game is running or having its files changed.
    pub fn all_idle(&self) -> bool {
        self.games.iter().all(|g| g.status.is_idle())
    }

    /// An id for a new game that no other uses, made from its name so that its folder can be recognised.
    pub fn free_id(&self, name: &str) -> String {
        let letters = name.chars().map(|c| match c {
            c if c.is_ascii_alphanumeric() => c.to_ascii_lowercase(),
            _ => '-',
        });
        let id: String = letters.collect();
        let words: Vec<&str> = id.split('-').filter(|w| !w.is_empty()).collect();
        let id: String = words.join("-").chars().take(40).collect();
        // Windows does not allow folders called `con` or `nul`, among others. All of them are short.
        let id = if id.len() < 5 {
            format!("game-{id}")
        } else {
            id
        };
        let id = id.trim_matches('-').to_owned();
        let taken = |id: &str| self.games.iter().any(|g| g.id == id);
        if !taken(&id) {
            return id;
        }
        let mut numbered = (2_u32..).map(|n| format!("{id}-{n}"));
        numbered.find(|id| !taken(id)).unwrap_or_default()
    }

    pub fn add(&mut self, game: Game) -> Result {
        if self.position(&game.id).is_ok() {
            return Err(Error::Refused(format!("{:?} already exists", game.id)));
        }
        self.games.push(game);
        Ok(())
    }

    /// Takes a game off the list. Its files are not touched here.
    pub fn remove(&mut self, id: &str) -> Result<Game> {
        if self.idle_mut(id)?.source == Source::Official {
            return Err(Error::Refused("the official game cannot be removed".into()));
        }
        let index = self.position(id)?;
        // It stays on offer.
        if let Some(game) = self.games.get_mut(index)
            && game.source == Source::Horizon
        {
            let fresh = horizon::game(game.memory_gb);
            return Ok(std::mem::replace(game, fresh));
        }
        Ok(self.games.remove(index))
    }

    /// A copy with its own id and name, to be put right below the original with [`Self::add_below`].
    pub fn copy_of(&mut self, id: &str) -> Result<Game> {
        let mut copy = self.idle_mut(id)?.clone();
        if matches!(copy.source, Source::Official | Source::Horizon) || !copy.installed {
            return Err(Error::Refused(format!("{id:?} cannot be duplicated")));
        }
        let names = (2_u32..).map(|n| format!("{} ({n})", copy.name));
        let mut free = names.filter(|name| !self.games.iter().any(|g| g.name == *name));
        copy.name = free.next().unwrap_or_default();
        copy.id = self.free_id(&copy.name);
        copy.problem = None;
        Ok(copy)
    }

    pub fn add_below(&mut self, id: &str, game: Game) {
        let index = self.position(id).map_or(self.games.len(), |i| i + 1);
        self.games.insert(index, game);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn game(id: &str, source: Source) -> Game {
        let mut game = Game::new(id, id, source, 4);
        game.installed = true;
        game.status = Status::Ready;
        game
    }

    fn library() -> Library {
        let official = game(OFFICIAL_ID, Source::Official);
        Library::new(vec![game("a", Source::Modrinth)], vec![official])
    }

    fn names(library: &Library) -> Vec<&str> {
        library.games().iter().map(|g| g.name.as_str()).collect()
    }

    #[test]
    fn the_official_game_is_always_first_and_never_removed_or_duplicated() {
        let mut saved = game(OFFICIAL_ID, Source::Official);
        saved.memory_gb = 9;
        let fresh = crate::official::game(4);
        let mut lib = Library::new(vec![game("a", Source::Modrinth), saved], vec![fresh]);
        assert_eq!(names(&lib), [OFFICIAL_ID, "a"]);
        assert_eq!(lib.games().first().map(|g| g.memory_gb), Some(9));
        // Launchers before 0.4.0 did not know it.
        let since = lib.games().first().and_then(|g| g.servers_since);
        assert_eq!(since, Some(crate::official::SERVERS_SINCE));
        assert!(lib.remove(OFFICIAL_ID).is_err());
        assert!(lib.copy_of(OFFICIAL_ID).is_err());
    }

    #[test]
    fn horizon_is_always_on_offer_below_the_official_game() -> Result {
        let fixed = || vec![game(OFFICIAL_ID, Source::Official), horizon::game(4)];
        let mut saved = horizon::game(4);
        saved.installed = true;
        let mut lib = Library::new(vec![game("a", Source::Modrinth), saved], fixed());
        assert_eq!(names(&lib), [OFFICIAL_ID, "Horizon", "a"]);
        assert_eq!(lib.get(horizon::ID)?.status, Status::Ready);
        assert!(lib.copy_of(horizon::ID).is_err());
        assert!(lib.remove(horizon::ID)?.installed);
        assert_eq!(names(&lib), [OFFICIAL_ID, "Horizon", "a"]);
        assert_eq!(lib.get(horizon::ID)?.status, Status::New);
        Ok(())
    }

    #[test]
    fn saved_games_come_back_idle() -> Result {
        let mut running = game("a", Source::Modrinth);
        running.status = Status::Running;
        running.problem = Some("crash");
        let json = serde_json::to_string(&[running]).map_err(Error::format("test"))?;
        let saved = serde_json::from_str(&json).map_err(Error::format("test"))?;
        let lib = Library::new(saved, vec![game(OFFICIAL_ID, Source::Official)]);
        assert_eq!(lib.get("a")?, &game("a", Source::Modrinth));
        Ok(())
    }

    #[test]
    fn a_busy_game_is_not_removed_or_duplicated() -> Result {
        let mut lib = library();
        for status in [
            Status::Running,
            Status::Busy,
            Status::Installing(Progress::default()),
        ] {
            lib.get_mut("a")?.status = status;
            assert!(matches!(lib.remove("a"), Err(Error::Busy)));
            assert!(matches!(lib.copy_of("a"), Err(Error::Busy)));
        }
        lib.get_mut("a")?.status = Status::Ready;
        assert_eq!(lib.remove("a")?.id, "a");
        assert_eq!(names(&lib), [OFFICIAL_ID]);
        Ok(())
    }

    #[test]
    fn copies_sit_below_the_original_with_their_own_id_and_name() -> Result {
        let mut lib = library();
        lib.add(game("z", Source::Mojang))?;
        for _ in 0..2 {
            let copy = lib.copy_of("a")?;
            lib.add_below("a", copy);
        }
        assert_eq!(names(&lib), [OFFICIAL_ID, "a", "a (3)", "a (2)", "z"]);
        let ids: std::collections::HashSet<_> = lib.games().iter().map(|g| &g.id).collect();
        assert_eq!(ids.len(), 5);
        Ok(())
    }

    #[test]
    fn ids_are_safe_folder_names_and_never_repeat() -> Result {
        let mut lib = library();
        assert_eq!(lib.free_id("Fabulously Optimized!"), "fabulously-optimized");
        assert_eq!(lib.free_id("../../Añadir"), "a-adir");
        assert_eq!(lib.free_id("CON"), "game-con");
        assert_eq!(lib.free_id("日本"), "game");
        assert_eq!(lib.free_id(OFFICIAL_ID), "veyra-2");
        lib.add(game("veyra-2", Source::Modrinth))?;
        assert_eq!(lib.free_id("Veyra"), "veyra-3");
        assert!(lib.free_id(&"long ".repeat(50)).len() <= 40);
        Ok(())
    }
}
