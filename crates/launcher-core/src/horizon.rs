// SPDX-License-Identifier: GPL-3.0-only
//! Horizon (<https://playhorizon.dev>): Minecraft rewritten in Rust by the Horizon Team. VEYRA gets Horizon's own
//! launcher from its releases and uses its commands, so installing, updating and signing in work as Horizon wants.
//! Everything of it is in the game's folder: the worlds, and its launcher and versions in [`OWN`].

use std::{
    env::consts::{ARCH, OS},
    fs,
    path::{Path, PathBuf},
    process::{Child, Command, Stdio},
    thread,
    time::Duration,
};

use serde::{Deserialize, Serialize};

#[cfg(windows)]
use crate::launch::close_windows;
use crate::{
    accounts::{Account, AccountError, AccountKind, Accounts},
    error::{Error, Result},
    files::{self, Folders},
    library::{Game, Source},
    microsoft::now,
    minecraft::Version,
    net::{Download, Hash, Http, Job, Step},
    options, system,
};

pub const ID: &str = "horizon";
pub const WEBSITE: &str = "https://playhorizon.dev/";
/// Whether VEYRA can install it on this computer.
pub const AVAILABLE: bool = PACKAGE.is_some();

const RELEASES: &str = "https://api.github.com/repos/horizon-rust/horizon/releases?per_page=50";
const DOWNLOADS: &str = "https://github.com/horizon-rust/horizon/releases/download/";
/// The package for this computer, if there is one.
const PACKAGE: Option<&str> = match (OS.as_bytes(), ARCH.as_bytes()) {
    (b"windows", b"x86_64") => Some("horizon-launcher-windows-x64.zip"),
    (b"windows", b"aarch64") => Some("horizon-launcher-windows-arm64.zip"),
    (b"linux", b"x86_64") => Some("horizon-launcher-linux-x86_64.tar.gz"),
    (b"macos", b"x86_64") => Some("horizon-launcher-macos-x64.zip"),
    (b"macos", b"aarch64") => Some("horizon-launcher-macos-arm64.zip"),
    _ => None,
};
/// What is taken out of the package: the program or, on macOS, the app it is in, which is signed as a whole.
const APP: &str = if cfg!(windows) {
    "horizon-launcher.exe"
} else if cfg!(target_os = "macos") {
    "Horizon.app"
} else {
    "horizon-launcher"
};
/// Where the program is in it.
const INSIDE_APP: &str = "Contents/MacOS/horizon-launcher";
/// Folder with Horizon's launcher and versions.
const OWN: &str = "horizon-launcher";
/// How often to look for a new version, in seconds. There are several a day.
const UPDATE_EVERY: u64 = 24 * 60 * 60;

pub fn game(memory_gb: u8) -> Game {
    Game::new(ID, "Horizon", Source::Horizon, memory_gb)
}

#[derive(Deserialize)]
struct Release {
    tag_name: String,
    prerelease: bool,
    assets: Vec<Asset>,
}

#[derive(Deserialize)]
struct Asset {
    name: String,
    size: u64,
    digest: Option<String>,
    browser_download_url: String,
}

/// The newest launcher. Horizon publishes other things on the same page.
fn newest(releases: Vec<Release>) -> Result<Asset> {
    let missing = || Error::Corrupt("Horizon has no launcher for this computer".into());
    let mut launchers = releases.into_iter().filter(|r| !r.prerelease);
    let release = launchers.find(|r| r.tag_name.starts_with("launcher@"));
    let mut assets = release.ok_or_else(missing)?.assets.into_iter();
    let asset = assets
        .find(|a| Some(a.name.as_str()) == PACKAGE)
        .ok_or_else(missing)?;
    if asset.browser_download_url.starts_with(DOWNLOADS) {
        Ok(asset)
    } else {
        Err(missing())
    }
}

#[derive(Deserialize)]
struct Listed {
    tag: String,
    available_here: bool,
}

#[derive(Deserialize)]
struct Lock {
    minecraft: LockedMinecraft,
}

#[derive(Deserialize)]
struct LockedMinecraft {
    version: String,
}

#[derive(Deserialize)]
struct SignedIn {
    accounts: Vec<Player>,
    /// Whether one of them owns Minecraft.
    owner: bool,
}

#[derive(Deserialize)]
struct Player {
    uuid: String,
    name: String,
    selected: bool,
}

impl From<SignedIn> for Accounts {
    fn from(signed_in: SignedIn) -> Self {
        let players = signed_in.accounts;
        // Without a selected one, Horizon plays with the first, as [`Accounts`] does.
        let active = players.iter().find(|p| p.selected).map(|p| p.uuid.clone());
        let list = players.into_iter().map(|p| Account {
            id: p.uuid,
            name: p.name,
            kind: AccountKind::Premium,
            face: None,
        });
        Self::new(list.collect(), active.as_deref())
    }
}

fn program_in(folder: &Path) -> PathBuf {
    let app = folder.join(APP);
    if cfg!(target_os = "macos") {
        app.join(INSIDE_APP)
    } else {
        app
    }
}

/// What is installed, saved next to it.
#[derive(Debug, Default, Serialize, Deserialize)]
struct Installed {
    /// SHA-256 of the package its launcher came in.
    package: String,
    /// The version that is ready to play.
    version: String,
    /// When new versions were last looked for, in seconds since 1970.
    checked: u64,
}

pub struct Horizon {
    home: PathBuf,
    own: PathBuf,
}

impl Horizon {
    pub fn new(folders: &Folders) -> Result<Self> {
        let home = folders.game(ID)?;
        Ok(Self {
            own: home.join(OWN),
            home,
        })
    }

    fn installed(&self) -> PathBuf {
        self.own.join("veyra.json")
    }

    /// Installs it, or updates it if there was nothing to do for a while. `game` learns its Minecraft version.
    pub fn prepare(
        &self,
        http: &Http,
        folders: &Folders,
        game: &mut Game,
        thorough: bool,
        job: &Job,
    ) -> Result {
        let saved: Installed = files::read_json(&self.installed())?.unwrap_or_default();
        let ready = game.installed && !thorough && self.program().exists();
        if ready && now() < saved.checked.saturating_add(UPDATE_EVERY) {
            return Ok(());
        }
        match self.update(http, folders, game, saved, job) {
            // What is there can still be played without internet, or if Horizon's page does not answer.
            Err(err) if ready && !matches!(err, Error::Cancelled) => {
                eprintln!("horizon was not updated: {err}");
                Ok(())
            }
            result => result,
        }
    }

    fn update(
        &self,
        http: &Http,
        folders: &Folders,
        game: &mut Game,
        mut saved: Installed,
        job: &Job,
    ) -> Result {
        files::create_dir(&self.own)?;
        let asset = newest(http.json(RELEASES)?)?;
        let digest = asset.digest.unwrap_or_default();
        let sha256 = digest
            .strip_prefix("sha256:")
            .ok_or_else(|| Error::Corrupt("Horizon's launcher has no hash".into()))?;
        if saved.package != sha256 || !self.program().exists() {
            let zip = self.own.join("package");
            let hash = Some(Hash::Sha256(sha256.into()));
            let file = Download::new(
                asset.browser_download_url,
                zip.clone(),
                hash,
                Some(asset.size),
            );
            http.download(vec![file], true, job)?;
            job.step(Step::GettingHorizon);
            self.unpack(&zip)?;
            // It only takes up space now.
            let _ = fs::remove_file(&zip);
            saved.package = sha256.into();
        }
        job.check()?;

        let listed: Vec<Listed> = self.ask(&["--json", "versions"], job)?;
        let newest = listed.into_iter().find(|v| v.available_here);
        let version = newest
            .ok_or_else(|| Error::Corrupt("Horizon has no versions".into()))?
            .tag;
        if saved.version != version || !game.installed {
            job.step(Step::GettingHorizon);
            self.run(&["install", &version], job)?;
            let folder = files::join(&self.own.join("versions"), &version)?;
            let lock: Option<Lock> = files::read_json(&folder.join("research-lock.json"))?;
            game.minecraft = lock
                .ok_or_else(|| Error::Corrupt("Horizon does not say its Minecraft version".into()))?
                .minecraft
                .version;
            // Horizon has no Minecraft files. It makes its own from the ones Mojang publishes.
            let minecraft = Version::load(http, folders, &game.minecraft)?;
            let mut list = minecraft.downloads(folders)?;
            list.extend(minecraft.assets(http, folders)?);
            http.download(list, true, job)?;
            job.step(Step::BuildingHorizon);
            let shared = folders.versions();
            let shared = shared.parent().unwrap_or(&folders.root).to_string_lossy();
            self.run(
                &["prepare", "--minecraft", &shared, "--version", &version],
                job,
            )?;
            saved.version = version;
        }
        saved.checked = now();
        files::write_json(&self.installed(), &saved)?;
        game.installed = true;
        Ok(())
    }

    /// Whether someone has signed in with an account that owns Minecraft. Horizon only opens then.
    pub fn has_owner(&self, job: &Job) -> Result<bool> {
        self.signed_in(job).map(|s| s.owner)
    }

    pub fn accounts(&self, job: &Job) -> Result<Accounts> {
        self.signed_in(job).map(Accounts::from)
    }

    fn signed_in(&self, job: &Job) -> Result<SignedIn> {
        self.ask(&["--json", "account", "list"], job)
    }

    /// Plays with another of the accounts that have signed in.
    pub fn select(&self, id: &str, job: &Job) -> Result {
        self.run(
            &["account", "select", known(&self.accounts(job)?, id)?],
            job,
        )
    }

    pub fn sign_out(&self, id: &str, job: &Job) -> Result {
        self.run(
            &["account", "sign-out", known(&self.accounts(job)?, id)?],
            job,
        )
    }

    /// Asks the player to sign in to Horizon, and plays with that account from then on. Only Horizon may use its
    /// sign-ins. `show` gets the code to type on Microsoft's page.
    pub fn sign_in(&self, job: &Job, mut show: impl FnMut(&str)) -> Result {
        let mut shown = false;
        self.finish(self.start(&["account", "sign-in"])?, job, || {
            if !shown && let Some(code) = code_in(&self.printed()) {
                shown = true;
                show(&code);
            }
        })
        .map_err(|err| match err {
            Error::Process(_, reason) => Error::SignIn(reason),
            err => err,
        })?;
        if self.has_owner(job)? {
            Ok(())
        } else {
            Err(Error::NotOwned)
        }
    }

    /// Opens the game. The process ends when the game does.
    pub fn play(&self, language: Option<&str>, world: Option<&str>) -> Result<Child> {
        if let Some(language) = language {
            let path = self.home.join("options.txt");
            let current = fs::read_to_string(&path).unwrap_or_default();
            if let Ok(changed) = options::with_language(&current, language) {
                files::write(&path, changed.as_bytes())?;
            }
        }
        let mut arguments = vec!["play"];
        // In one piece, so that a world's name is never taken for an option.
        let world = world.map(|world| format!("--world={world}"));
        arguments.extend(world.as_deref());
        self.start(&arguments)
    }

    fn program(&self) -> PathBuf {
        program_in(&self.own)
    }

    /// Replaces its launcher with the one in a package.
    fn unpack(&self, package: &Path) -> Result {
        // Apart, so that a package that is not right leaves what there was. macOS also refuses to run a program that
        // has been written over.
        let fresh = self.own.join("fresh");
        let _ = fs::remove_dir_all(&fresh);
        files::create_dir(&fresh)?;
        #[cfg(target_os = "linux")]
        files::untar(package, APP, &fresh.join(APP))?;
        #[cfg(not(target_os = "linux"))]
        files::unzip(&mut files::open_zip(package)?, |name| {
            let (first, _) = name.split_once('/').unwrap_or((name, ""));
            (first == APP).then(|| files::join(&fresh, name))
        })?;
        let program = program_in(&fresh);
        if !program.is_file() {
            return Err(Error::Corrupt("Horizon's package has no launcher".into()));
        }
        files::make_executable(&program)?;
        let app = self.own.join(APP);
        if app.is_dir() {
            fs::remove_dir_all(&app).map_err(Error::disk(&app))?;
        }
        fs::rename(fresh.join(APP), &app).map_err(Error::disk(&app))?;
        // It is empty now.
        let _ = fs::remove_dir_all(&fresh);
        Ok(())
    }

    fn output(&self) -> [PathBuf; 2] {
        ["veyra.out", "veyra.log"].map(|name| self.own.join(name))
    }

    /// What the last command has said so far, apart from its answer.
    fn printed(&self) -> String {
        let [_, log] = self.output();
        String::from_utf8_lossy(&fs::read(log).unwrap_or_default()).into_owned()
    }

    fn start(&self, arguments: &[&str]) -> Result<Child> {
        let create = |path: &Path| fs::File::create(path).map_err(Error::disk(path));
        let [out, log] = self.output();
        let program = self.program();
        let mut command = in_hidden_console(&program, arguments);
        command
            .current_dir(&self.own)
            .env("HORIZON_HOME", &self.home)
            .env("HORIZON_LAUNCHER_HOME", &self.own)
            // VEYRA does it.
            .env("HORIZON_LAUNCHER_NO_SELF_UPDATE", "1")
            .stdin(Stdio::null())
            .stdout(create(&out)?)
            .stderr(create(&log)?);
        system::prepare(&mut command);
        #[cfg(unix)]
        {
            // The game is started by Horizon's launcher. In a group, [`close`] can find both.
            use std::os::unix::process::CommandExt;
            command.process_group(0);
        }
        command.spawn().map_err(Error::disk(&program))
    }

    /// Waits for a command, calling `tick` meanwhile. Ends it if the job is cancelled.
    fn finish(&self, mut child: Child, job: &Job, mut tick: impl FnMut()) -> Result {
        let program = self.program();
        loop {
            tick();
            if let Err(cancelled) = job.check() {
                close(child.id(), true);
                let _ = child.wait();
                return Err(cancelled);
            }
            if let Some(status) = child.try_wait().map_err(Error::disk(&program))? {
                if status.success() {
                    return Ok(());
                }
                let said = self.printed();
                let last = said.lines().last().unwrap_or_default();
                return Err(Error::Process(
                    "Horizon".into(),
                    format!("{status}: {last}"),
                ));
            }
            thread::sleep(Duration::from_millis(100));
        }
    }

    fn run(&self, arguments: &[&str], job: &Job) -> Result {
        self.finish(self.start(arguments)?, job, || {})
    }

    fn ask<T: serde::de::DeserializeOwned>(&self, arguments: &[&str], job: &Job) -> Result<T> {
        self.run(arguments, job)?;
        let [out, _] = self.output();
        let answer = files::read_json(&out)?;
        answer.ok_or_else(|| Error::Corrupt("Horizon did not answer".into()))
    }
}

/// Asks the game that a command started to close, as its window's close button does. Without a window there is no
/// world open yet, so then, or with `force`, the command and everything it started end at once.
#[cfg(windows)]
pub fn close(pid: u32, force: bool) {
    // Not `taskkill` without `/F`: it refuses because the game has a console host of its own.
    if !force {
        let mut asked = false;
        for process in started_by(pid) {
            asked |= close_windows(process);
        }
        if asked {
            return;
        }
    }
    let mut command = Command::new("taskkill");
    command.args(["/F", "/T", "/PID", &pid.to_string()]);
    system::prepare(&mut command);
    // If it fails, it had already ended.
    let _ = command.stdout(Stdio::null()).stderr(Stdio::null()).status();
}

/// Asks the game that a command started to close, which it does after saving the world. Its launcher ends after it.
/// Without a game, or with `force`, the command and everything it started end at once.
#[cfg(unix)]
pub fn close(pid: u32, force: bool) {
    let group = pid.to_string();
    let run = |program: &str, arguments: &[&str]| {
        let mut command = Command::new(program);
        command.args(arguments).stderr(Stdio::null());
        system::prepare(&mut command);
        // If it fails, everything had already ended.
        command.output().map(|o| o.stdout).unwrap_or_default()
    };
    if !force {
        let listed = run("pgrep", &["-g", &group]);
        let listed = String::from_utf8_lossy(&listed);
        let started: Vec<&str> = listed.lines().filter(|p| *p != group).collect();
        if !started.is_empty() {
            run("kill", &[&["-TERM"], started.as_slice()].concat());
            return;
        }
    }
    let signal = if force { "KILL" } else { "TERM" };
    // Systems do not agree on how `kill` is given a group, but their shells do.
    run("sh", &["-c", &format!("kill -s {signal} -- -{group}")]);
}

/// Horizon's launcher shares the console of who starts it with the game, which is a console program. Without one,
/// Windows opens a console window next to the game. VEYRA has none, so `cmd` starts it from one that is not shown.
#[cfg(windows)]
fn in_hidden_console(program: &Path, arguments: &[&str]) -> Command {
    use std::{fmt::Write, os::windows::process::CommandExt};
    let mut command = Command::new("cmd.exe");
    // `cmd` puts the variables in after reading the line, so nothing in a world's name can be taken for a command.
    let mut line = String::from("\"!VEYRA_PROGRAM!\"");
    command.env("VEYRA_PROGRAM", program);
    for (index, argument) in arguments.iter().enumerate() {
        command.env(format!("VEYRA_ARGUMENT_{index}"), argument);
        // Writing to a text does not fail.
        let _ = write!(line, " \"!VEYRA_ARGUMENT_{index}!\"");
    }
    command.raw_arg(format!("/D /V:ON /S /C \"{line}\""));
    command
}

#[cfg(not(windows))]
fn in_hidden_console(program: &Path, arguments: &[&str]) -> Command {
    let mut command = Command::new(program);
    command.args(arguments);
    command
}

/// The processes that a process started, and the ones that those started, that are still running.
#[cfg(windows)]
fn started_by(pid: u32) -> Vec<u32> {
    let mut found = children(pid);
    let mut next = 0;
    while let Some(&process) = found.get(next) {
        next += 1;
        for child in children(process) {
            if child != pid && !found.contains(&child) {
                found.push(child);
            }
        }
    }
    found
}

/// The processes that a process started and are still running.
#[cfg(windows)]
#[expect(unsafe_code, reason = "Windows has no safe way to do it")]
fn children(pid: u32) -> Vec<u32> {
    use windows_sys::Win32::{
        Foundation::{CloseHandle, INVALID_HANDLE_VALUE},
        System::Diagnostics::ToolHelp::{
            CreateToolhelp32Snapshot, PROCESSENTRY32W, Process32FirstW, Process32NextW,
            TH32CS_SNAPPROCESS,
        },
    };
    let mut found = Vec::new();
    // SAFETY: the snapshot is only used after checking it and is closed once. `PROCESSENTRY32W` is plain numbers, for
    // which zero is valid, and says its own size, as Windows asks.
    unsafe {
        let snapshot = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0);
        if snapshot == INVALID_HANDLE_VALUE {
            return found;
        }
        let mut process: PROCESSENTRY32W = std::mem::zeroed();
        process.dwSize = u32::try_from(size_of::<PROCESSENTRY32W>()).unwrap_or_default();
        let mut more = Process32FirstW(snapshot, &raw mut process) != 0;
        while more {
            if process.th32ParentProcessID == pid {
                found.push(process.th32ProcessID);
            }
            more = Process32NextW(snapshot, &raw mut process) != 0;
        }
        CloseHandle(snapshot);
    }
    found
}

/// `id`, only if it is one of the accounts, so that nothing else reaches Horizon.
fn known<'a>(accounts: &Accounts, id: &'a str) -> Result<&'a str> {
    if accounts.list().iter().any(|a| a.id == id) {
        Ok(id)
    } else {
        Err(AccountError::Unknown.into())
    }
}

/// The code to sign in, in what Horizon prints: `…in a browser and enter the code ABCD1234`.
fn code_in(printed: &str) -> Option<String> {
    let (_, after) = printed.split_once("enter the code ")?;
    // The line may be half written.
    let (code, _) = after.split_once(char::is_whitespace)?;
    let right = (6..=12).contains(&code.len()) && code.chars().all(|c| c.is_ascii_alphanumeric());
    right.then(|| code.to_owned())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[cfg(windows)]
    #[test]
    fn finds_what_a_process_started() -> std::io::Result<()> {
        // It waits for a key that never comes.
        let mut child = Command::new("cmd")
            .args(["/C", "pause"])
            .stdin(Stdio::piped())
            .stdout(Stdio::null())
            .spawn()?;
        let found = children(std::process::id());
        child.kill()?;
        child.wait()?;
        assert!(found.contains(&child.id()));
        Ok(())
    }

    #[test]
    fn finds_the_newest_launcher_among_the_releases() -> Result {
        let name = PACKAGE.unwrap_or("none");
        let release = |tag: &str, prerelease: bool, host: &str| {
            let url = format!("{host}{tag}/{name}");
            serde_json::json!({ "tag_name": tag, "prerelease": prerelease, "assets": [
                { "name": "SHA256SUMS", "size": 1, "digest": null, "browser_download_url": "" },
                { "name": name, "size": 1, "digest": "sha256:00", "browser_download_url": url },
            ]})
        };
        let find = |list: serde_json::Value| {
            newest(serde_json::from_value(list).map_err(Error::format("test"))?)
        };
        let found = find(serde_json::json!([
            release("sdk-1", true, DOWNLOADS),
            release("launcher@3", true, DOWNLOADS),
            release("v9", false, DOWNLOADS),
            release("launcher@2", false, DOWNLOADS),
            release("launcher@1", false, DOWNLOADS),
        ]))?;
        assert!(found.browser_download_url.contains("launcher@2/"));
        assert!(find(serde_json::json!([])).is_err());
        let elsewhere = release("launcher@2", false, "https://example.com/");
        assert!(find(serde_json::json!([elsewhere])).is_err());
        Ok(())
    }

    #[test]
    fn reads_the_code_once_it_is_complete() {
        let text =
            "To sign in, open https://www.microsoft.com/link in a browser and enter the code ";
        assert_eq!(
            code_in(&format!("{text}ABCD1234\r\n")).as_deref(),
            Some("ABCD1234")
        );
        for unfinished in [
            "",
            text,
            "enter the code ABCD12",
            "enter the code <b>x</b> \n",
        ] {
            assert_eq!(code_in(unfinished), None);
        }
    }
}

#[cfg(test)]
mod account_tests {
    use super::*;

    fn read(json: &str) -> Result<Accounts> {
        let signed_in: SignedIn = serde_json::from_str(json).map_err(Error::format("test"))?;
        Ok(signed_in.into())
    }

    #[test]
    fn reads_the_accounts_horizon_lists() -> Result {
        // What `horizon-launcher --json account list` prints.
        let accounts = read(
            r#"{"accounts":[
                {"name":"Alex","uuid":"a1","selected":false,"authentication":{"state":"ready"}},
                {"name":"Sam","uuid":"b2","selected":true,"authentication":{"state":"ready"}}
            ],"sign_in_configured":true,"owner":true}"#,
        )?;
        let names: Vec<_> = accounts.list().iter().map(|a| a.name.as_str()).collect();
        assert_eq!(names, ["Alex", "Sam"]);
        assert_eq!(accounts.active().map(|a| a.id.as_str()), Some("b2"));
        assert_eq!(known(&accounts, "a1")?, "a1");
        assert!(known(&accounts, "--help").is_err());
        Ok(())
    }

    #[test]
    fn without_a_selected_account_the_first_one_plays() -> Result {
        let accounts =
            read(r#"{"accounts":[{"name":"Alex","uuid":"a1","selected":false}],"owner":true}"#)?;
        assert_eq!(accounts.active().map(|a| a.id.as_str()), Some("a1"));
        assert_eq!(
            read(r#"{"accounts":[],"owner":false}"#)?,
            Accounts::default()
        );
        Ok(())
    }
}

#[cfg(all(test, unix))]
mod close_tests {
    use std::{os::unix::process::CommandExt, time::Instant};

    use super::*;

    /// A launcher that waits for its game and then answers with 7.
    fn launcher() -> std::io::Result<Child> {
        let mut command = Command::new("sh");
        command.args(["-c", "sleep 60; exit 7"]).process_group(0);
        let child = command.spawn()?;
        // Until it has started the game.
        let started = Instant::now();
        while started.elapsed() < Duration::from_secs(10) {
            let listed = Command::new("pgrep")
                .args(["-g", &child.id().to_string()])
                .output()?;
            if listed.stdout.iter().filter(|b| **b == b'\n').count() > 1 {
                break;
            }
            thread::sleep(Duration::from_millis(20));
        }
        Ok(child)
    }

    #[test]
    fn asking_closes_the_game_and_its_launcher_ends_after_it() -> std::io::Result<()> {
        let mut child = launcher()?;
        close(child.id(), false);
        assert_eq!(child.wait()?.code(), Some(7));
        Ok(())
    }

    #[test]
    fn forcing_ends_everything() -> std::io::Result<()> {
        let mut child = launcher()?;
        close(child.id(), true);
        // A signal ended it, so there is no code.
        assert_eq!(child.wait()?.code(), None);
        let left = Command::new("pgrep")
            .args(["-g", &child.id().to_string()])
            .output()?;
        assert!(left.stdout.is_empty());
        Ok(())
    }
}

#[cfg(test)]
mod package_tests {
    use super::*;
    use crate::files::testing::TempFolder;

    #[cfg(target_os = "linux")]
    fn pack(path: &Path, name: &str) -> std::io::Result<()> {
        let file = flate2::write::GzEncoder::new(fs::File::create(path)?, Default::default());
        let mut tar = tar::Builder::new(file);
        let mut header = tar::Header::new_gnu();
        header.set_size(3);
        header.set_mode(0o644);
        tar.append_data(&mut header, name, &b"new"[..])?;
        tar.into_inner()?.finish()?;
        Ok(())
    }

    #[cfg(not(target_os = "linux"))]
    fn pack(path: &Path, name: &str) -> std::io::Result<()> {
        use std::io::Write;
        let mut zip = zip::ZipWriter::new(fs::File::create(path)?);
        zip.start_file(name, zip::write::SimpleFileOptions::default())?;
        zip.write_all(b"new")?;
        zip.finish()?;
        Ok(())
    }

    #[test]
    fn a_package_replaces_the_launcher_only_if_it_has_one() -> Result {
        let temp = TempFolder::new("horizon-package");
        let horizon = Horizon::new(&Folders::new(&temp.0))?;
        let package = temp.0.join("package");
        let program = horizon.program();
        files::write(&program, b"old")?;

        pack(&package, "other").map_err(Error::disk(&package))?;
        assert!(horizon.unpack(&package).is_err());
        let read = || fs::read(&program).unwrap_or_default();
        assert_eq!(read(), b"old");

        let name = program.strip_prefix(&horizon.own);
        let name = name.map_err(Error::format("test"))?.to_string_lossy();
        pack(&package, &name.replace('\\', "/")).map_err(Error::disk(&package))?;
        horizon.unpack(&package)?;
        assert_eq!(read(), b"new");
        #[cfg(unix)]
        {
            use std::os::unix::fs::PermissionsExt;
            let mode = fs::metadata(&program).map_err(Error::disk(&program))?;
            assert_eq!(mode.permissions().mode() & 0o777, 0o755);
        }
        Ok(())
    }
}

#[cfg(all(test, windows))]
mod console_tests {
    use super::*;
    use crate::files::testing::TempFolder;

    #[test]
    fn arguments_arrive_as_they_are_and_the_exit_code_comes_back() -> Result {
        let temp = TempFolder::new("horizon console & co");
        // It answers with its second argument, and fails.
        let script = temp.0.join("say it.cmd");
        files::write(
            &script,
            b"@echo off\r\nsetlocal DisableDelayedExpansion\r\nset \"V=%~2\"\r\nset V\r\nexit 7\r\n",
        )?;
        let mut command = in_hidden_console(&script, &["play", "--world=a (1) !x! ^y"]);
        system::prepare(&mut command);
        let output = command.output().map_err(Error::disk(&script))?;
        let said = String::from_utf8_lossy(&output.stdout).into_owned();
        assert!(said.contains("V=--world=a (1) !x! ^y"), "{said}");
        assert_eq!(output.status.code(), Some(7));
        Ok(())
    }
}
