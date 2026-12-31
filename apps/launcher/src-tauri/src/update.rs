// SPDX-License-Identifier: GPL-3.0-only
//! Updates of the launcher itself, from its releases on GitHub. Only what is signed with VEYRA's key, and for the
//! version that is announced, is ever installed. `tauri.conf.json` has the address and the public key.

use std::{sync::Arc, time::Duration};

use tauri::{
    AppHandle, Manager,
    utils::{config::BundleType, platform::bundle_type},
};
use tauri_plugin_updater::{Error, Update, UpdaterExt};
use veyra_launcher_core::launcher::Launcher;

use crate::{Answer, OrCode};

/// Looks for a newer version and offers it to the player. Returns whether there is one.
pub async fn check(handle: &AppHandle) -> Answer<bool> {
    let version = find(handle).await?.map(|update| update.version);
    let found = version.is_some();
    launcher(handle).offer_update(version).or_code()?;
    Ok(found)
}

/// Installs the newest version, closes the launcher and opens the new one. It only returns if something went wrong.
pub async fn install(handle: &AppHandle) -> Answer {
    let launcher = launcher(handle);
    launcher.begin_update().or_code()?;
    let result = download_and_install(handle, &launcher).await;
    if result == Ok(true) {
        // On Windows the installer has already closed this one. The others only change its files.
        handle.restart();
    }
    launcher.end_update().or_code()?;
    result?;
    launcher.offer_update(None).or_code()
}

/// Returns false if the version that was on offer is no longer there.
async fn download_and_install(handle: &AppHandle, launcher: &Arc<Launcher>) -> Answer<bool> {
    // Asked again because the launcher may have been open for days.
    let Some(update) = find(handle).await? else {
        return Ok(false);
    };
    let mut done = 0;
    let mut shown = None;
    let on_chunk = |size: usize, total: Option<u64>| {
        done += size as u64;
        let percent = total.and_then(|total| percent(done, total));
        if let Some(percent) = percent.filter(|_| percent != shown) {
            shown = Some(percent);
            // Only what is shown: it can go on without it.
            let _ = launcher.update_progress(percent);
        }
    };
    if is_arch_package() {
        // This also checks its signature.
        let package = update.download(on_chunk, || {}).await;
        let package = package.map_err(|err| code(&err))?;
        let launcher = Arc::clone(launcher);
        let installing = move || launcher.install_arch_package(&package).or_code();
        let installed = tauri::async_runtime::spawn_blocking(installing).await;
        installed.map_err(|_| "failed")??;
    } else {
        let installed = update.download_and_install(on_chunk, || {}).await;
        installed.map_err(|err| code(&err))?;
    }
    Ok(true)
}

/// Whether it was installed with a package of Arch Linux, which the updater would take for an AppImage.
fn is_arch_package() -> bool {
    matches!(bundle_type(), Some(BundleType::Pacman))
}

async fn find(handle: &AppHandle) -> Answer<Option<Update>> {
    let mut updater = handle.updater_builder();
    if is_arch_package() {
        updater = updater.target("linux-x86_64-pacman");
    }
    let updater = updater
        // Without these, a connection that stalls would never end.
        .configure_client(|client| {
            client
                .connect_timeout(Duration::from_secs(15))
                .read_timeout(Duration::from_secs(30))
        })
        .build()
        .map_err(|err| code(&err))?;
    updater.check().await.map_err(|err| code(&err))
}

fn launcher(handle: &AppHandle) -> Arc<Launcher> {
    Arc::clone(&handle.state::<Arc<Launcher>>())
}

fn percent(done: u64, total: u64) -> Option<u8> {
    let percent = done.saturating_mul(100).checked_div(total)?;
    u8::try_from(percent.min(100)).ok()
}

/// Which message the UI shows for it. The details go to the console.
fn code(err: &Error) -> &'static str {
    eprintln!("update: {err}");
    match err {
        Error::Reqwest(_) | Error::Network(_) | Error::ReleaseNotFound => "network",
        Error::Minisign(_)
        | Error::Base64(_)
        | Error::SignatureUtf8(_)
        | Error::SignedVersionMismatch { .. }
        | Error::MissingSignedVersion => "corrupt",
        Error::Io(_) => "disk",
        _ => "failed",
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn progress_is_a_percentage() {
        assert_eq!(percent(0, 200), Some(0));
        assert_eq!(percent(199, 200), Some(99));
        assert_eq!(percent(300, 200), Some(100));
        assert_eq!(percent(1, 0), None);
    }

    #[test]
    fn failures_say_what_happened() {
        let mismatch = Error::SignedVersionMismatch {
            signed: "0.2.0".into(),
            announced: "9.0.0".into(),
        };
        assert_eq!(code(&mismatch), "corrupt");
        assert_eq!(code(&Error::MissingSignedVersion), "corrupt");
        assert_eq!(code(&Error::ReleaseNotFound), "network");
        assert_eq!(code(&Error::Network("404".into())), "network");
        assert_eq!(code(&Error::InvalidUpdaterFormat), "failed");
    }
}
