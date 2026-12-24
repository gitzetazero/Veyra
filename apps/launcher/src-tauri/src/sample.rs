// SPDX-License-Identifier: GPL-3.0-only
//! Sample games until the core can install and launch real ones; delete this file then.
//! The covers are original VEYRA artwork standing in for each modpack's real cover.

use veyra_launcher_core::library::{Entry, Game, Library, Mod, OFFICIAL_ID, Source, World};

/// Minecraft versions offered, newest first.
pub const VERSIONS: [&str; 10] = [
    "26.3", "26.2", "26.1.2", "1.21.11", "1.21.8", "1.21.4", "1.21.1", "1.20.6", "1.20.4", "1.20.1",
];

/// Accounts that "sign in", in this order, until there is a real Microsoft sign-in: id, name and face.
pub const PREMIUM_ACCOUNTS: [(&str, &str, &str); 2] = [
    ("sample-1", "Premium_Demo", "/sample-faces/1.svg"),
    ("sample-2", "Premium_Demo2", "/sample-faces/2.svg"),
];

/// This download stops once at this percentage, to show how a failed download looks.
pub const FAILING_DOWNLOAD: (&str, u8) = ("vault-hunters-3", 43);

fn entry(id: &str, name: &str, source: Source, version: &str, cover: Option<&str>) -> Entry {
    Entry {
        id: id.into(),
        name: name.into(),
        source,
        version: version.into(),
        cover: cover.map(|c| format!("/sample-covers/{c}.webp")),
    }
}

fn cobblemon() -> Entry {
    let (id, name) = ("cobblemon-fabric", "Cobblemon Official");
    entry(id, name, Source::Modrinth, "1.21.1", Some("meadow"))
}

fn all_the_mods() -> Entry {
    let (id, name) = ("all-the-mods-10", "All the Mods 10");
    entry(id, name, Source::CurseForge, "1.21.1", Some("city"))
}

fn sky_factory() -> Entry {
    let (id, name) = ("skyfactory-4", "SkyFactory 4");
    entry(id, name, Source::CurseForge, "1.12.2", Some("sky"))
}

#[rustfmt::skip]
pub fn catalog() -> Vec<Entry> {
    vec![
        entry("fabulously-optimized", "Fabulously Optimized", Source::Modrinth, "1.21.11", Some("valley")),
        entry("vault-hunters-3", "Vault Hunters 3", Source::CurseForge, "1.18.2", Some("cave")),
        entry("rlcraft", "RLCraft", Source::CurseForge, "1.12.2", Some("mesa")),
        entry("prominence-ii", "Prominence II", Source::Modrinth, "1.20.1", Some("snow")),
        cobblemon(),
        all_the_mods(),
        sky_factory(),
    ]
}

/// The official game as it is when installed.
pub fn official() -> Game {
    Game::new(
        entry(OFFICIAL_ID, "VEYRA", Source::Official, "26.3", None),
        4,
    )
}

pub fn library() -> Library {
    let sample_mod = |id: &str, name: &str, version: &str, update: Option<&str>| Mod {
        id: id.into(),
        name: name.into(),
        version: version.into(),
        enabled: true,
        update: update.map(Into::into),
    };
    let world = |name: &str, last_played: &str| World {
        name: name.into(),
        last_played: last_played.into(),
    };

    let mut cobblemon = Game::new(cobblemon(), 6);
    cobblemon.mods = vec![
        sample_mod("cobblemon", "Cobblemon", "1.7.1", None),
        sample_mod("fabric-api", "Fabric API", "0.116.7", None),
        sample_mod("sodium", "Sodium", "0.6.13", Some("0.7.0")),
        sample_mod("lithium", "Lithium", "0.15.1", None),
        sample_mod("iris", "Iris", "1.8.8", Some("1.8.12")),
        sample_mod("xaeros-minimap", "Xaero’s Minimap", "25.2.10", None),
    ];
    if let Some(minimap) = cobblemon.mods.last_mut() {
        minimap.enabled = false;
    }
    cobblemon.worlds = vec![
        world("Starter Island", "2026-12-23"),
        world("Tournament", "2026-12-02"),
    ];

    let minecraft = entry(
        "minecraft",
        "Minecraft",
        Source::Mojang,
        "26.3",
        Some("island"),
    );
    Library::new(vec![
        official(),
        cobblemon,
        Game::new(all_the_mods(), 8),
        Game::new(sky_factory(), 4),
        Game::new(minecraft, 4),
    ])
}
