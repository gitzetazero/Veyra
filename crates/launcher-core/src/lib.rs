// SPDX-License-Identifier: GPL-3.0-only
//! VEYRA launcher core: everything the launcher does, apart from drawing it.
//! Planned modules: `paths`, `net` (downloader), `log`, `install`, `java`, `integrity`, `launch`.
#![forbid(unsafe_code)]

pub mod accounts;
pub mod error;
pub mod files;
pub mod library;
pub mod minecraft;
pub mod net;
pub mod options;
pub mod search;
pub mod settings;
