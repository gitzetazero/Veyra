// SPDX-License-Identifier: GPL-3.0-only
//! The search field: finds games by name, or reads a pasted modpack link.

use serde::{Deserialize, Serialize};
use unicode_normalization::{UnicodeNormalization, char::is_combining_mark};
use url::Url;

use crate::library::{Entry, Library, Source};

/// Which catalogue to look in.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum SourceFilter {
    All,
    Modrinth,
    CurseForge,
}

impl SourceFilter {
    fn allows(self, source: Source) -> bool {
        match self {
            Self::All => true,
            Self::Modrinth => source == Source::Modrinth,
            Self::CurseForge => source == Source::CurseForge,
        }
    }
}

/// What the entries in [`Results::found`] are.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize)]
#[serde(rename_all = "lowercase")]
pub enum Kind {
    /// Nothing typed yet: the whole catalogue.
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

/// Searches the player's games and the catalogue. Installed games that match are only listed as the player's.
pub fn search(library: &Library, catalog: &[Entry], query: &str, filter: SourceFilter) -> Results {
    let with_state = |entry: &Entry| Found {
        installed: library.contains(&entry.id),
        entry: entry.clone(),
    };
    if let Some(entry) = resolve_link(catalog, query) {
        return Results {
            kind: Kind::Link,
            mine: Vec::new(),
            found: vec![with_state(&entry)],
        };
    }

    let words = words(query);
    let browsing = words.is_empty();
    let mine = library.games().iter().map(|g| &g.entry);
    let mine = mine.filter(|e| !browsing && matches(&e.name, &words));
    let found = catalog
        .iter()
        .filter(|e| filter.allows(e.source) && matches(&e.name, &words))
        .map(with_state)
        .filter(|f| browsing || !f.installed);
    Results {
        kind: if browsing {
            Kind::Browse
        } else {
            Kind::Matches
        },
        mine: mine.map(|e| e.id.clone()).collect(),
        found: found.collect(),
    }
}

/// The modpack a pasted link points to, with its catalogue details when it has them.
pub fn resolve_link(catalog: &[Entry], link: &str) -> Option<Entry> {
    let linked = parse_pack_link(link)?;
    let known = catalog
        .iter()
        .find(|e| e.id == linked.id && e.source == linked.source);
    Some(known.cloned().unwrap_or(linked))
}

/// Lower case, without accents.
fn fold(text: &str) -> String {
    let base: String = text.nfd().filter(|c| !is_combining_mark(*c)).collect();
    base.to_lowercase()
}

fn words(query: &str) -> Vec<String> {
    fold(query).split_whitespace().map(Into::into).collect()
}

/// Whether the name has every word, in any order.
fn matches(name: &str, words: &[String]) -> bool {
    let name = fold(name);
    words.iter().all(|w| name.contains(w.as_str()))
}

/// Reads a modpack page link from Modrinth or CurseForge. Any other text or site gives `None`.
pub fn parse_pack_link(text: &str) -> Option<Entry> {
    let url = Url::parse(text.trim()).ok()?;
    if url.scheme() != "https" {
        return None;
    }
    let host = url.host_str()?;
    let path: Vec<&str> = url.path_segments()?.collect();
    let (source, slug) = match (host.strip_prefix("www.").unwrap_or(host), path.as_slice()) {
        ("modrinth.com", ["modpack", slug, ..]) => (Source::Modrinth, *slug),
        ("curseforge.com", ["minecraft", "modpacks", slug, ..]) => (Source::CurseForge, *slug),
        _ => return None,
    };
    let safe = |c: char| c.is_ascii_alphanumeric() || c == '-' || c == '_';
    if slug.len() > 64 || !slug.chars().all(safe) {
        return None;
    }
    let name = title(slug);
    (!name.is_empty()).then(|| Entry {
        id: slug.to_ascii_lowercase(),
        name,
        source,
        version: String::new(),
        cover: None,
    })
}

/// `fabulously-optimized` → `Fabulously Optimized`, until the real name is known.
fn title(slug: &str) -> String {
    let words = slug.split(['-', '_']).filter_map(|word| {
        let mut chars = word.chars();
        let first = chars.next()?;
        Some(format!("{}{}", first.to_ascii_uppercase(), chars.as_str()))
    });
    words.collect::<Vec<_>>().join(" ")
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::library::Game;

    fn entry(name: &str, source: Source) -> Entry {
        Entry {
            id: name.to_lowercase(),
            name: name.into(),
            source,
            version: String::new(),
            cover: None,
        }
    }

    /// Runs a search with SkyFactory 4 installed and returns (kind, own games, found names).
    fn run(query: &str, filter: SourceFilter) -> (Kind, Vec<String>, Vec<(String, bool)>) {
        let sky = entry("SkyFactory 4", Source::CurseForge);
        let library = Library::new(vec![Game::new(sky.clone(), 4)]);
        let catalog = [
            entry("Skyblock", Source::Modrinth),
            entry("Montaña Épica", Source::CurseForge),
            sky,
        ];
        let results = search(&library, &catalog, query, filter);
        let found = results
            .found
            .into_iter()
            .map(|f| (f.entry.name, f.installed));
        (results.kind, results.mine, found.collect())
    }

    #[test]
    fn an_empty_query_browses_the_catalogue() {
        let (kind, mine, found) = run("  ", SourceFilter::All);
        assert_eq!((kind, mine.len(), found.len()), (Kind::Browse, 0, 3));
        assert_eq!(found.last(), Some(&("SkyFactory 4".into(), true)));
    }

    #[test]
    fn matches_split_into_own_games_and_the_rest() {
        let (kind, mine, found) = run("SKY", SourceFilter::All);
        assert_eq!(kind, Kind::Matches);
        assert_eq!(mine, ["skyfactory 4"]);
        assert_eq!(found, [("Skyblock".into(), false)]);
    }

    #[test]
    fn case_accents_and_word_order_do_not_matter() {
        assert_eq!(run("epica MONTANA", SourceFilter::All).2.len(), 1);
        assert_eq!(run("4 sky", SourceFilter::All).1.len(), 1);
        assert_eq!(run("nope", SourceFilter::All).2.len(), 0);
    }

    #[test]
    fn the_filter_limits_the_catalogue() {
        let modrinth = run("", SourceFilter::Modrinth).2;
        assert_eq!(modrinth, [("Skyblock".into(), false)]);
        assert_eq!(run("", SourceFilter::CurseForge).2.len(), 2);
    }

    #[test]
    fn a_link_gives_only_that_modpack() {
        let link = "https://modrinth.com/modpack/skyblock";
        let (kind, mine, found) = run(link, SourceFilter::CurseForge);
        assert_eq!((kind, mine.len()), (Kind::Link, 0));
        assert_eq!(found, [("Skyblock".into(), false)]);
    }

    #[test]
    fn a_link_uses_the_catalogue_details_of_the_same_source() {
        let mut known = entry("RLCraft", Source::CurseForge);
        known.version = "1.12.2".into();
        let catalog = [known.clone()];
        let resolve = |link| resolve_link(&catalog, link);
        assert_eq!(
            resolve("https://www.curseforge.com/minecraft/modpacks/rlcraft"),
            Some(known)
        );
        let other = resolve("https://modrinth.com/modpack/rlcraft");
        assert_eq!(other.map(|e| e.name), Some("Rlcraft".into()));
    }

    #[test]
    fn reads_modpack_links() {
        let read = |link| parse_pack_link(link).map(|e| (e.id, e.name, e.source));
        assert_eq!(
            read(" https://modrinth.com/modpack/Fabulously-Optimized "),
            Some((
                "fabulously-optimized".into(),
                "Fabulously Optimized".into(),
                Source::Modrinth
            ))
        );
        assert_eq!(
            read("https://www.curseforge.com/minecraft/modpacks/rlcraft/files/1"),
            Some(("rlcraft".into(), "Rlcraft".into(), Source::CurseForge))
        );
    }

    #[test]
    fn rejects_other_links() {
        for bad in [
            "rlcraft",
            "http://modrinth.com/modpack/a",
            "https://modrinth.com/mod/sodium",
            "https://modrinth.com/modpack/",
            "https://modrinth.com/modpack/--",
            "https://modrinth.com.evil.test/modpack/a",
            "https://evil.test/https://modrinth.com/modpack/a",
            "https://modrinth.com/modpack/%2e%2e%2fa",
            "https://www.curseforge.com/minecraft/mc-mods/jei",
        ] {
            assert_eq!(parse_pack_link(bad), None, "{bad}");
        }
    }
}
