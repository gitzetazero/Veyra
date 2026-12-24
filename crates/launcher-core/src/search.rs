// SPDX-License-Identifier: GPL-3.0-only
//! The search field: finds games by name, or reads a pasted modpack link.

use serde::Serialize;
use unicode_normalization::{UnicodeNormalization, char::is_combining_mark};
use url::Url;

use crate::{
    error::Result,
    library::{Entry, Library, Source},
    modrinth,
    net::Http,
};

/// What the entries in [`Results::found`] are.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize)]
#[serde(rename_all = "lowercase")]
pub enum Kind {
    /// Nothing typed yet: the most popular modpacks.
    Browse,
    /// Matches for the typed text.
    Matches,
    /// The modpack a pasted link points to.
    Link,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
pub struct Found {
    #[serde(flatten)]
    pub entry: Entry,
    pub installed: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
pub struct Results {
    pub kind: Kind,
    /// Ids of the player's own games that match.
    pub mine: Vec<String>,
    pub found: Vec<Found>,
}

/// Searches the player's games and Modrinth. `library` is a copy: searching takes time.
pub fn search(http: &Http, library: &Library, query: &str) -> Result<Results> {
    let (kind, found) = match parse_pack_link(query) {
        Some(slug) => (Kind::Link, vec![modrinth::pack(http, &slug)?]),
        None => {
            let kind = if query.trim().is_empty() {
                Kind::Browse
            } else {
                Kind::Matches
            };
            let mut found = modrinth::search_packs(http, query.trim())?;
            let minecraft = minecraft();
            if matches(&minecraft.name, query) {
                found.insert(0, minecraft);
            }
            (kind, found)
        }
    };
    Ok(arrange(library, query, kind, found))
}

/// Installed games that match are only listed as the player's.
fn arrange(library: &Library, query: &str, kind: Kind, found: Vec<Entry>) -> Results {
    let games = library.games().iter();
    let mine = games.filter(|g| kind == Kind::Matches && matches(&g.name, query));
    let mine: Vec<String> = mine.map(|g| g.id.clone()).collect();
    let installed = |entry: &Entry| {
        let mut games = library.games().iter();
        games.any(|g| match entry.source {
            Source::Mojang => g.source == Source::Mojang,
            _ => g.project.as_ref() == Some(&entry.id),
        })
    };
    let found = found.into_iter().map(|entry| Found {
        installed: installed(&entry),
        entry,
    });
    Results {
        kind,
        mine,
        found: found
            .filter(|f| kind != Kind::Matches || !f.installed)
            .collect(),
    }
}

/// Minecraft on its own, without mods.
pub fn minecraft() -> Entry {
    Entry {
        id: String::new(),
        name: "Minecraft".into(),
        source: Source::Mojang,
        author: "Mojang".into(),
        cover: None,
    }
}

/// Lower case, without accents.
fn fold(text: &str) -> String {
    let base: String = text.nfd().filter(|c| !is_combining_mark(*c)).collect();
    base.to_lowercase()
}

/// Whether the name has every word of the query, in any order.
fn matches(name: &str, query: &str) -> bool {
    let name = fold(name);
    fold(query).split_whitespace().all(|w| name.contains(w))
}

/// Reads the link to a modpack's page on Modrinth. Any other text or site gives `None`.
pub fn parse_pack_link(text: &str) -> Option<String> {
    let url = Url::parse(text.trim()).ok()?;
    if url.scheme() != "https" || !matches!(url.host_str()?, "modrinth.com" | "www.modrinth.com") {
        return None;
    }
    let path: Vec<&str> = url.path_segments()?.collect();
    let ["modpack", slug, ..] = path.as_slice() else {
        return None;
    };
    let safe = |c: char| c.is_ascii_alphanumeric() || "-_!.".contains(c);
    let valid = !slug.is_empty() && slug.len() <= 64 && slug.chars().all(safe);
    valid.then(|| (*slug).to_owned())
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::library::{Game, OFFICIAL_ID};

    fn entry(name: &str) -> Entry {
        Entry {
            id: name.to_lowercase(),
            name: name.into(),
            source: Source::Modrinth,
            author: String::new(),
            cover: None,
        }
    }

    /// Arranges two results with `Sky` installed: (own games, found names and whether they are installed).
    fn run(query: &str, kind: Kind) -> (Vec<String>, Vec<(String, bool)>) {
        let mut sky = Game::new("sky-id", "Sky", Source::Modrinth, 4);
        sky.project = Some("sky".into());
        let official = Game::new(OFFICIAL_ID, "VEYRA", Source::Official, 4);
        let library = Library::new(vec![sky], vec![official]);
        let results = arrange(
            &library,
            query,
            kind,
            vec![minecraft(), entry("Sky"), entry("Skyblock")],
        );
        let found = results
            .found
            .into_iter()
            .map(|f| (f.entry.name, f.installed));
        (results.mine, found.collect())
    }

    #[test]
    fn browsing_shows_what_is_installed_and_matches_split_it() {
        let all = [
            ("Minecraft".into(), false),
            ("Sky".into(), true),
            ("Skyblock".into(), false),
        ];
        assert_eq!(run("", Kind::Browse), (Vec::new(), all.into()));
        let rest = [("Minecraft".into(), false), ("Skyblock".into(), false)];
        assert_eq!(
            run("SKY", Kind::Matches),
            (vec!["sky-id".into()], rest.into())
        );
    }

    #[test]
    fn case_accents_and_word_order_do_not_matter() {
        assert!(matches("Montaña Épica", "epica MONTANA"));
        assert!(!matches("Montaña Épica", "epica mar"));
    }

    #[test]
    fn reads_only_modrinth_modpack_links() {
        let read = parse_pack_link;
        assert_eq!(
            read(" https://modrinth.com/modpack/Fo ").as_deref(),
            Some("Fo")
        );
        assert_eq!(
            read("https://www.modrinth.com/modpack/fo/version/1").as_deref(),
            Some("fo")
        );
        for bad in [
            "fo",
            "http://modrinth.com/modpack/a",
            "https://modrinth.com/mod/sodium",
            "https://modrinth.com/modpack/",
            "https://modrinth.com.evil.test/modpack/a",
            "https://evil.test/https://modrinth.com/modpack/a",
            "https://modrinth.com/modpack/%2e%2e%2fa",
            "https://www.curseforge.com/minecraft/modpacks/rlcraft",
        ] {
            assert_eq!(read(bad), None, "{bad}");
        }
    }
}
