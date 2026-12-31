// SPDX-License-Identifier: GPL-3.0-only
//! Starts the game.

use std::{
    collections::HashSet,
    fs,
    io::Write,
    path::Path,
    process::{Child, Command, Stdio},
};

use md5::Digest;

use crate::{
    client::Built,
    error::{Error, Result},
    files::{self, Folders},
    minecraft::{self, Version},
    net::hex,
    options, system,
};

/// Who plays. Offline players have an empty `token`.
#[derive(Clone, PartialEq, Eq)]
pub struct Player {
    pub name: String,
    pub id: String,
    pub token: String,
}

impl Player {
    /// The same id servers and worlds give to a player without an account.
    pub fn offline(name: &str) -> Self {
        let mut id: [u8; 16] = md5::Md5::digest(format!("OfflinePlayer:{name}")).into();
        let [.., version, _, variant, _, _, _, _, _, _, _] = &mut id;
        *version = (*version & 0x0f) | 0x30;
        *variant = (*variant & 0x3f) | 0x80;
        Self {
            name: name.into(),
            id: hex(&id),
            token: String::new(),
        }
    }
}

pub struct Session<'a> {
    /// Minecraft with VEYRA inside, to play it instead of the original.
    pub client: Option<&'a Built>,
    pub folder: &'a Path,
    pub player: &'a Player,
    pub client_id: &'a str,
    pub memory_gb: u8,
    /// Minecraft language code, if the player has chosen one.
    pub language: Option<&'a str>,
    /// Where the client finds the launcher.
    pub link: Option<String>,
    /// Folder of the world to enter directly.
    pub world: Option<&'a str>,
}

/// Whether this version can open a world directly.
pub fn can_enter_worlds(version: &Version) -> bool {
    minecraft::has_feature(&version.arguments.game, QUICK_PLAY)
}

const QUICK_PLAY: &str = "is_quick_play_singleplayer";

/// Everything after the Java program.
pub fn arguments(
    folders: &Folders,
    version: &Version,
    session: &Session<'_>,
) -> Result<Vec<String>> {
    let text = |path: &Path| path.display().to_string();
    let mut classpath = version.classpath(folders)?;
    if let Some(built) = session.client {
        // The game itself is always the last one.
        classpath.pop();
        classpath.push(built.jar.clone());
    }
    let classpath = std::env::join_paths(classpath).map_err(Error::format("classpath"))?;
    let classpath = classpath.to_string_lossy().into_owned();
    let player = session.player;
    let online = !player.token.is_empty();
    let token = if online { player.token.as_str() } else { "0" };
    let assets = version
        .asset_index
        .as_ref()
        .map_or("legacy", |a| a.id.as_str());
    let values = [
        ("auth_player_name", player.name.clone()),
        ("auth_uuid", player.id.clone()),
        ("auth_access_token", token.into()),
        ("auth_session", token.into()),
        ("auth_xuid", String::new()),
        ("clientid", session.client_id.into()),
        ("user_type", if online { "msa" } else { "legacy" }.into()),
        ("user_properties", "{}".into()),
        ("version_name", version.id.clone()),
        ("version_type", version.kind.clone()),
        ("game_directory", text(session.folder)),
        ("assets_root", text(&folders.assets())),
        ("game_assets", text(&folders.assets())),
        ("assets_index_name", assets.into()),
        ("natives_directory", text(&version.natives_dir(folders))),
        ("library_directory", text(&folders.libraries())),
        (
            "classpath_separator",
            if cfg!(windows) { ";" } else { ":" }.into(),
        ),
        ("classpath", classpath),
        ("launcher_name", "veyra".into()),
        ("launcher_version", env!("CARGO_PKG_VERSION").into()),
        (
            "quickPlaySingleplayer",
            session.world.unwrap_or_default().into(),
        ),
    ];
    let fill = |argument: String| {
        // One pass over the argument, so that values are never filled in again.
        let mut filled = String::new();
        let mut rest = argument.as_str();
        while let Some((before, after)) = rest.split_once("${") {
            let (name, end) = after.split_once('}').unwrap_or((after, ""));
            let value = values.iter().find(|(known, _)| *known == name);
            filled.push_str(before);
            filled.push_str(value.map_or("", |(_, v)| v));
            rest = end;
        }
        filled + rest
    };

    let none = HashSet::new();
    let mut list = vec![format!("-Xmx{}G", session.memory_gb)];
    let recommended = minecraft::resolve(&version.arguments.default_user_jvm, &none);
    // Memory is the player's choice, and is only taken when the game needs it.
    let memory = |a: &String| a.starts_with("-Xm") || a == "-XX:+AlwaysPreTouch";
    list.extend(recommended.into_iter().filter(|a| !memory(a)));
    if version.arguments.jvm.is_empty() || version.minecraft_arguments.is_some() {
        // Versions before 1.13 do not say how to start Java.
        let old = [
            "-Djava.library.path=${natives_directory}",
            "-cp",
            "${classpath}",
        ];
        list.extend(old.map(Into::into));
    }
    list.extend(minecraft::resolve(&version.arguments.jvm, &none));
    if let Some((path, logging)) = version.log_config(folders) {
        list.push(logging.argument.replace("${path}", &text(&path)));
    }
    if let Some(built) = session.client {
        // Fabric only looks for what it has to start in the places it is told.
        list.push(format!("-Dfabric.addMods={}", text(&built.jar)));
    }
    list.push(version.main_class.clone());
    match &version.minecraft_arguments {
        Some(old) => list.extend(old.split_whitespace().map(Into::into)),
        None => {
            let quick = session.world.map(|_| QUICK_PLAY);
            let features = quick.into_iter().collect();
            list.extend(minecraft::resolve(&version.arguments.game, &features));
        }
    }
    Ok(list.into_iter().map(fill).collect())
}

/// Starts the game. What Java prints goes to `logs/veyra.log`.
pub fn start(folders: &Folders, version: &Version, session: &Session<'_>) -> Result<Child> {
    let folder = session.folder;
    if let Some(language) = session.language {
        let path = folder.join("options.txt");
        let current = fs::read_to_string(&path).unwrap_or_default();
        if let Ok(changed) = options::with_language(&current, language) {
            files::write(&path, changed.as_bytes())?;
        }
    }
    let log = folder.join("logs").join("veyra.log");
    files::create_dir(&folder.join("logs"))?;
    let output = fs::File::create(&log).map_err(Error::disk(&log))?;
    let errors = output.try_clone().map_err(Error::disk(&log))?;

    let java = minecraft::java_program(folders, version.java(), false);
    let mut command = Command::new(&java);
    command
        .args(arguments(folders, version, session)?)
        .current_dir(folder)
        .stdin(if session.client.is_some() {
            Stdio::piped()
        } else {
            Stdio::null()
        })
        .stdout(output)
        .stderr(errors);
    // Settings for other Java programs would change how the game runs.
    for name in [
        "_JAVA_OPTIONS",
        "JAVA_TOOL_OPTIONS",
        "JDK_JAVA_OPTIONS",
        "CLASSPATH",
    ] {
        command.env_remove(name);
    }
    system::prepare(&mut command);
    let mut child = command.spawn().map_err(Error::disk(&java))?;
    if let (Some(built), Some(mut input)) = (session.client, child.stdin.take()) {
        // Other programs can see what a game is started with, but not this. If it cannot be written the game has closed.
        let link = session.link.as_deref().unwrap_or_default();
        let _ = writeln!(input, "{} {link}", built.pass);
    }
    Ok(child)
}

/// Asks the game to close, as its window's close button does, so that it saves the world first.
/// `force` does not wait for it: for a game that does not answer.
pub fn ask_to_close(pid: u32, force: bool) {
    #[cfg(windows)]
    if !force && close_windows(pid) {
        return;
    }
    // Without a window there is no world open yet, so nothing is lost.
    let pid = pid.to_string();
    let mut command = if cfg!(windows) {
        let mut command = Command::new("taskkill");
        command.args(["/F", "/PID", &pid]);
        command
    } else {
        let mut command = Command::new("kill");
        command.args(force.then_some("-KILL")).arg(&pid);
        command
    };
    system::prepare(&mut command);
    // If it fails the game is still open, and the player can close it.
    let _ = command.stdout(Stdio::null()).stderr(Stdio::null()).status();
}

/// Presses the close button of every window of a process. `taskkill` sends another message, which leaves Minecraft
/// before 1.13 without a window but still running. Returns whether there was any window.
#[cfg(windows)]
#[expect(unsafe_code, reason = "Windows has no safe way to do it")]
pub(crate) fn close_windows(pid: u32) -> bool {
    use std::ptr::null;
    use windows_sys::Win32::UI::WindowsAndMessaging::{
        FindWindowExW, GetWindowThreadProcessId, IsWindowVisible, PostMessageW, SC_CLOSE,
        WM_SYSCOMMAND,
    };
    let mut found = false;
    let mut window = std::ptr::null_mut();
    loop {
        // SAFETY: null means every top-level window, and `window` is null or came from the previous call. Windows
        // checks window handles, so one that has just closed only makes these calls fail.
        unsafe {
            window = FindWindowExW(std::ptr::null_mut(), window, null(), null());
            if window.is_null() {
                return found;
            }
            let mut owner = 0;
            GetWindowThreadProcessId(window, &raw mut owner);
            if owner == pid && IsWindowVisible(window) != 0 {
                found = true;
                PostMessageW(window, WM_SYSCOMMAND, SC_CLOSE as usize, 0);
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use std::{
        thread,
        time::{Duration, Instant},
    };

    use super::*;
    use crate::{
        files::testing::TempFolder,
        install,
        library::{Game, Source},
        net::{Http, Job},
        official,
    };

    fn version(json: &str) -> Result<Version> {
        serde_json::from_str(json).map_err(Error::format("test"))
    }

    fn run(version: &Version, world: Option<&str>) -> Result<String> {
        let player = Player::offline("Steve");
        let session = Session {
            client: None,
            link: None,
            folder: Path::new("game"),
            player: &player,
            client_id: "id",
            memory_gb: 6,
            language: None,
            world,
        };
        Ok(arguments(&Folders::new("root"), version, &session)?.join(" "))
    }

    #[test]
    fn offline_players_have_the_id_servers_give_them() {
        // The well-known offline id of "Notch".
        assert_eq!(
            Player::offline("Notch").id,
            "b50ad385829d3141a2167e7d7539ba7f"
        );
    }

    #[test]
    fn modern_versions_say_how_to_start_and_can_open_a_world() -> Result {
        let version = version(
            r#"{"id":"26.3","type":"release","mainClass":"Main","arguments":{
            "default-user-jvm":[{"value":["-Xms2G","-Xmx4G","-XX:+AlwaysPreTouch"]},"-XX:+UseZGC"],
            "jvm":["-Dbrand=${launcher_name}","-cp","${classpath}"],
            "game":["--username","${auth_player_name}","--accessToken","${auth_access_token}","--unknown","${x}",
            {"rules":[{"action":"allow","features":{"is_quick_play_singleplayer":true}}],
            "value":["--quickPlaySingleplayer","${quickPlaySingleplayer}"]}]}}"#,
        )?;
        let jar = Folders::new("root")
            .versions()
            .join("26.3")
            .join("26.3.jar");
        let expected = format!(
            "-Xmx6G -XX:+UseZGC -Dbrand=veyra -cp {} Main --username Steve --accessToken 0 --unknown ",
            jar.display()
        );
        assert_eq!(run(&version, None)?, expected);
        let world = "My ${auth_access_token} world";
        assert_eq!(
            run(&version, Some(world))?,
            format!("{expected} --quickPlaySingleplayer {world}")
        );
        assert!(can_enter_worlds(&version));
        Ok(())
    }

    /// Installs a game as the launcher does, opens it, and closes it when it has drawn something.
    fn open(mut game: Game) -> Result {
        let temp = TempFolder::new("open");
        let (folders, http) = (&Folders::new(&temp.0), Http::default());
        let version = install::prepare(&http, folders, &mut game, true, &Job::default())?;
        let folder = folders.game(&game.id)?;
        // Nobody wants to hear it.
        files::write(&folder.join("options.txt"), b"soundCategory_master:0.0\n")?;
        let player = Player::offline("Steve");
        let session = Session {
            client: None,
            link: None,
            folder: &folder,
            player: &player,
            client_id: "test",
            memory_gb: 2,
            language: None,
            world: None,
        };
        let mut child = start(folders, &version, &session)?;
        let pid = child.id();
        let log = folder.join("logs/veyra.log");
        let said = || String::from_utf8_lossy(&fs::read(&log).unwrap_or_default()).into_owned();
        let wait = |seconds: u64, done: &mut dyn FnMut() -> bool| {
            let started = Instant::now();
            while !done() && started.elapsed() < Duration::from_secs(seconds) {
                thread::sleep(Duration::from_millis(500));
            }
            done()
        };
        let mut ended = || child.try_wait().ok().flatten().is_some();
        // All its textures are put together once it has a window.
        let drawn = || said().contains("-atlas");
        wait(180, &mut || drawn() || ended());
        // GitHub's Macs have no graphics card, so there it is enough that the game has got as far as asking for a
        // window, with its native code loaded for the right processor.
        let no_window = cfg!(target_os = "macos")
            && said().contains("LWJGL")
            && !said().contains("UnsatisfiedLinkError");
        eprintln!("{} drew something: {}", game.minecraft, drawn());
        let opened = drawn() || no_window;
        ask_to_close(pid, false);
        let closed = wait(60, &mut ended);
        if !closed {
            ask_to_close(pid, true);
        }
        let _ = child.wait();
        assert!(opened, "{} did not open:\n{}", game.minecraft, said());
        assert!(closed, "{} did not close:\n{}", game.minecraft, said());
        Ok(())
    }

    fn open_minecraft(id: &str) -> Result {
        let mut game = Game::new(id, id, Source::Mojang, 2);
        game.minecraft = id.into();
        open(game)
    }

    #[test]
    #[ignore = "downloads and opens Minecraft"]
    fn opens_1_12() -> Result {
        open_minecraft("1.12.2")
    }

    #[test]
    #[ignore = "downloads and opens Minecraft"]
    fn opens_1_16() -> Result {
        open_minecraft("1.16.5")
    }

    #[test]
    #[ignore = "downloads and opens Minecraft"]
    fn opens_1_20() -> Result {
        open_minecraft("1.20.1")
    }

    /// Old versions of JNA end the game on macOS when the paths they look in are too long.
    #[test]
    #[ignore = "downloads and opens Minecraft"]
    fn opens_long_name() -> Result {
        let mut game = Game::new(&"a".repeat(40), "Long", Source::Mojang, 2);
        game.minecraft = "1.20.1".into();
        open(game)
    }

    /// With Fabric and its mods.
    #[test]
    #[ignore = "downloads and opens Minecraft"]
    fn opens_veyra() -> Result {
        open(official::game(2))
    }

    #[test]
    fn old_versions_get_the_arguments_they_do_not_mention() -> Result {
        let version = version(
            r#"{"id":"1.12.2","mainClass":"Main","minecraftArguments":"--username ${auth_player_name} --version ${version_name}"}"#,
        )?;
        let line = run(&version, None)?;
        assert!(line.contains("-Djava.library.path=") && line.contains(" -cp "));
        assert!(line.ends_with(" Main --username Steve --version 1.12.2"));
        assert!(!can_enter_worlds(&version));
        Ok(())
    }
}
