// SPDX-License-Identifier: GPL-3.0-only
//! VEYRA launcher core: everything the launcher does, apart from drawing it.
#![deny(unsafe_code)]

pub mod accounts;
pub mod client;
pub mod error;
pub mod files;
pub mod horizon;
pub mod install;
pub mod launch;
pub mod launcher;
pub mod library;
pub mod link;
pub mod loader;
pub mod microsoft;
pub mod minecraft;
pub mod modrinth;
pub mod mods;
pub mod net;
pub mod official;
pub mod options;
pub mod search;
pub mod settings;
pub mod skin;
mod system;
pub mod vault;
pub mod wardrobe;
pub mod worlds;
