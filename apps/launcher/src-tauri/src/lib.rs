// SPDX-License-Identifier: GPL-3.0-only
//! VEYRA launcher desktop app. The UI only draws what Rust sends it (the `state` event) and asks for changes
//! through the commands registered here.
#![forbid(unsafe_code)]

mod launcher;
mod sample;

use std::{
    path::PathBuf,
    sync::{Mutex, MutexGuard, PoisonError},
    thread,
    time::Duration,
};

use launcher::{Action, Launcher, State};
use serde::Serialize;
use tauri::{AppHandle, Emitter, Manager};
use veyra_launcher_core::{
    search::{Results, SourceFilter},
    settings::Settings,
};

struct App {
    launcher: Mutex<Launcher>,
    settings_file: PathBuf,
}

impl App {
    fn launcher(&self) -> MutexGuard<'_, Launcher> {
        self.launcher.lock().unwrap_or_else(PoisonError::into_inner)
    }
}

/// What the UI needs to start.
#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct Start {
    state: State,
    versions: &'static [&'static str],
    app_version: &'static str,
}

#[tauri::command]
fn start(app: tauri::State<'_, App>) -> Start {
    Start {
        state: app.launcher().state.clone(),
        versions: &sample::VERSIONS,
        app_version: env!("CARGO_PKG_VERSION"),
    }
}

#[tauri::command]
fn find(app: tauri::State<'_, App>, query: &str, source: SourceFilter) -> Results {
    app.launcher().search(query, source)
}

#[tauri::command]
fn act(handle: AppHandle, app: tauri::State<'_, App>, action: Action) -> Result<(), &'static str> {
    let starts_download = matches!(action, Action::Install { .. } | Action::Retry { .. });
    let mut launcher = app.launcher();
    launcher.apply(action).map_err(|err| {
        eprintln!("action refused: {err}");
        err.code()
    })?;
    send_state(&handle, &launcher.state);
    if starts_download && !launcher.downloading {
        launcher.downloading = true;
        thread::spawn(move || run_downloads(&handle));
    }
    Ok(())
}

#[tauri::command]
fn save_settings(
    handle: AppHandle,
    app: tauri::State<'_, App>,
    settings: Settings,
) -> Result<(), String> {
    let settings = settings.sanitized();
    let mut launcher = app.launcher();
    settings
        .save(&app.settings_file)
        .map_err(|err| err.to_string())?;
    launcher.state.settings = settings;
    send_state(&handle, &launcher.state);
    Ok(())
}

/// Call it with the launcher locked, so that states reach the UI in order.
fn send_state(handle: &AppHandle, state: &State) {
    if let Err(err) = handle.emit("state", state) {
        eprintln!("could not update the window: {err}");
    }
}

/// Moves the sample downloads until none is left. Nothing is downloaded.
fn run_downloads(handle: &AppHandle) {
    let mut active = true;
    while active {
        thread::sleep(Duration::from_millis(60));
        let app = handle.state::<App>();
        let mut launcher = app.launcher();
        active = launcher.tick_downloads();
        launcher.downloading = active;
        send_state(handle, &launcher.state);
    }
}

/// Starts the app. Exits with status 1 if the window cannot be created.
pub fn run() {
    let result = tauri::Builder::default()
        .setup(|app| {
            let settings_file = app.path().app_config_dir()?.join("settings.json");
            let settings = Settings::load(&settings_file).unwrap_or_else(|err| {
                eprintln!("could not read the settings, using the defaults: {err}");
                Settings::default()
            });
            app.manage(App {
                launcher: Mutex::new(Launcher::new(settings)),
                settings_file,
            });
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![start, find, act, save_settings])
        .run(tauri::generate_context!());
    if let Err(err) = result {
        eprintln!("VEYRA failed to start: {err}");
        std::process::exit(1);
    }
}
