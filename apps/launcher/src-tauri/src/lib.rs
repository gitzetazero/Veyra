// SPDX-License-Identifier: GPL-3.0-only
//! VEYRA launcher desktop app. The UI only draws what Rust sends it (the `state` event) and asks for changes
//! through the commands registered here. What they do is in `launcher-core`.
#![forbid(unsafe_code)]

mod update;

use std::{collections::HashMap, sync::Arc};

use tauri::{
    AppHandle, Emitter, Manager, RunEvent, State, WebviewWindowBuilder, path::BaseDirectory,
};
use tauri_plugin_dialog::DialogExt;
use tauri_plugin_opener::OpenerExt;
use veyra_launcher_core::{
    error::Error,
    launcher::{self, Action, Contents, Event, Launcher, Setup},
    library::Entry,
    search::Results,
    settings::Settings,
    wardrobe::{Change, Look, Wardrobe},
};

/// The VEYRA client. Builds without it start the game as it is.
const CLIENT: Option<&[u8]> = include!(concat!(env!("OUT_DIR"), "/client.rs"));

/// VEYRA's id as a Microsoft application. It is public: every sign-in shows it.
const CLIENT_ID: &str = match option_env!("VEYRA_MSA_CLIENT_ID") {
    Some(id) => id,
    None => "d7397ec8-0f4f-4263-85f4-9ed2146dd941",
};

type App<'a> = State<'a, Arc<Launcher>>;

/// For the UI, an error is only the name of the message to show. The details go to the console.
type Answer<T = ()> = Result<T, &'static str>;

trait OrCode<T> {
    fn or_code(self) -> Answer<T>;
}
impl<T> OrCode<T> for Result<T, Error> {
    fn or_code(self) -> Answer<T> {
        self.map_err(|err| {
            eprintln!("{err}");
            err.code()
        })
    }
}

// Commands are `async` so that none of them runs on the thread that draws the window.

#[tauri::command(async)]
fn start(app: App<'_>) -> launcher::State {
    app.state()
}

#[tauri::command(async)]
fn act(app: App<'_>, action: Action) -> Answer {
    app.act(action).or_code()
}

#[tauri::command(async)]
fn save_settings(app: App<'_>, settings: Settings) -> Answer {
    app.save_settings(settings).or_code()
}

#[tauri::command(async)]
fn find(app: App<'_>, query: &str) -> Answer<Results> {
    app.search(query).or_code()
}

#[tauri::command(async)]
fn versions(app: App<'_>) -> Answer<Vec<String>> {
    app.versions().or_code()
}

#[tauri::command(async)]
fn contents(app: App<'_>, id: &str) -> Answer<Contents> {
    app.contents(id).or_code()
}

#[tauri::command(async)]
fn mod_updates(app: App<'_>, id: &str) -> Answer<HashMap<String, String>> {
    app.mod_updates(id).or_code()
}

#[tauri::command(async)]
fn find_mods(app: App<'_>, id: &str, query: &str) -> Answer<Vec<Entry>> {
    app.search_mods(id, query).or_code()
}

/// Lets the player choose a modpack file. Returns whether they chose one.
#[tauri::command(async)]
fn open_file(handle: AppHandle, app: App<'_>) -> Answer<bool> {
    let dialog = handle.dialog().file().add_filter("Modrinth", &["mrpack"]);
    let Some(path) = dialog
        .blocking_pick_file()
        .and_then(|file| file.into_path().ok())
    else {
        return Ok(false);
    };
    app.install_file(&path).or_code()?;
    Ok(true)
}

#[tauri::command(async)]
fn wardrobe(app: App<'_>) -> Answer<Wardrobe> {
    app.wardrobe().or_code()
}

#[tauri::command(async)]
fn wear(app: App<'_>, change: Change) -> Answer<Wardrobe> {
    app.wear(&change).or_code()
}

#[tauri::command(async)]
fn find_skin(app: App<'_>, name: &str) -> Answer<Look> {
    app.find_skin(name).or_code()
}

/// Lets the player choose the image of a skin, and wears it.
#[tauri::command(async)]
fn open_skin(handle: AppHandle, app: App<'_>) -> Answer<Option<Wardrobe>> {
    let dialog = handle.dialog().file().add_filter("PNG", &["png"]);
    let path = dialog
        .blocking_pick_file()
        .and_then(|file| file.into_path().ok());
    path.map(|path| app.wear_file(&path).or_code()).transpose()
}

/// Shows the folder of a game, or the one with everything, in the system's file manager.
#[tauri::command(async)]
fn open_folder(handle: AppHandle, app: App<'_>, id: Option<&str>) -> Answer {
    let folder = app.folder(id).or_code()?;
    let opened = handle
        .opener()
        .open_path(folder.to_string_lossy(), None::<&str>);
    opened.map_err(|err| {
        eprintln!("{err}");
        "failed"
    })
}

/// Looks for a newer launcher. Returns whether there is one.
#[tauri::command]
async fn check_update(handle: AppHandle) -> Answer<bool> {
    update::check(&handle).await
}

#[tauri::command]
async fn install_update(handle: AppHandle) -> Answer {
    update::install(&handle).await
}

fn show_window(handle: &AppHandle, show: bool) {
    let Some(window) = handle.get_webview_window("main") else {
        return;
    };
    let result = if show {
        window
            .show()
            .and_then(|()| window.unminimize())
            .and_then(|()| window.set_focus())
    } else {
        window.hide()
    };
    if let Err(err) = result {
        eprintln!("could not change the window: {err}");
    }
}

fn open_window(handle: &AppHandle) -> tauri::Result<()> {
    for window in &handle.config().app.windows {
        WebviewWindowBuilder::from_config(handle, window)?.build()?;
    }
    Ok(())
}

fn on_event(handle: &AppHandle, event: Event<'_>) {
    let result = match event {
        Event::Changed(state) => handle.emit("state", state).map_err(|err| err.to_string()),
        Event::Open(url) => handle
            .opener()
            .open_url(url, None::<&str>)
            .map_err(|err| err.to_string()),
        Event::Hide(hide) => {
            show_window(handle, !hide);
            Ok(())
        }
        Event::Rest => {
            // It was only waiting for VEYRA to close.
            if handle.webview_windows().is_empty() {
                handle.exit(0);
            }
            Ok(())
        }
    };
    if let Err(err) = result {
        eprintln!("{err}");
    }
}

/// Shows the launcher when it is opened again.
fn come_back(handle: &AppHandle) {
    // Its window may have been closed while VEYRA is open.
    if handle.get_webview_window("main").is_none()
        && let Err(err) = open_window(handle)
    {
        eprintln!("could not open the window: {err}");
    }
    show_window(handle, true);
}

/// Starts the app. Exits with status 1 if the window cannot be created.
pub fn run() {
    let result = tauri::Builder::default()
        // Two launchers would write over each other's games.
        .plugin(tauri_plugin_single_instance::init(|handle, _, _| {
            come_back(handle);
        }))
        .plugin(tauri_plugin_dialog::init())
        .plugin(tauri_plugin_opener::init())
        .plugin(tauri_plugin_updater::Builder::new().build())
        .setup(|app| {
            // Before 0.4.0 the client was a file next to the launcher. It is fine if it is not there.
            let _ = std::fs::remove_file(app.path().resolve("veyra.jar", BaseDirectory::Resource)?);
            let setup = Setup {
                // `VEYRA_HOME` keeps everything in another folder, for example to try things out.
                root: match std::env::var_os("VEYRA_HOME") {
                    Some(folder) => folder.into(),
                    None => app.path().app_local_data_dir()?,
                },
                client_id: CLIENT_ID,
                client: CLIENT,
                vault: "dev.veyra.launcher",
            };
            let handle = app.handle().clone();
            let launcher = Launcher::new(setup, move |event| on_event(&handle, event));
            if let Err(err) = launcher.preinstall() {
                eprintln!("VEYRA was not installed: {err}");
            }
            app.manage(launcher);
            if !cfg!(debug_assertions) {
                let handle = app.handle().clone();
                // Nobody asked for it, so if it fails nothing is shown.
                tauri::async_runtime::spawn(async move { update::check(&handle).await });
            }
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![
            start,
            act,
            save_settings,
            find,
            versions,
            contents,
            mod_updates,
            find_mods,
            open_file,
            wardrobe,
            wear,
            find_skin,
            open_skin,
            open_folder,
            check_update,
            install_update,
        ])
        .build(tauri::generate_context!());
    let app = match result {
        Ok(app) => app,
        Err(err) => {
            eprintln!("VEYRA failed to start: {err}");
            std::process::exit(1);
        }
    };
    app.run(|handle, event| {
        // Clicking it in the Dock does not start another one.
        #[cfg(target_os = "macos")]
        if let RunEvent::Reopen {
            has_visible_windows: false,
            ..
        } = event
        {
            come_back(handle);
        }
        // Without its window, which is what weighs, the launcher keeps talking with a VEYRA that is open.
        if let RunEvent::ExitRequested {
            code: None, api, ..
        } = event
            && handle.state::<Arc<Launcher>>().is_client_open()
        {
            api.prevent_exit();
        }
    });
}
