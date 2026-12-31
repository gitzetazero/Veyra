// SPDX-License-Identifier: GPL-3.0-only
//! The launcher itself: what it knows, and what each action from the UI does.

use std::{
    collections::HashMap,
    path::{Path, PathBuf},
    process::Child,
    sync::{
        Arc, Mutex, MutexGuard, PoisonError,
        atomic::{AtomicBool, Ordering},
        mpsc,
    },
    thread,
    time::Duration,
};

use serde::{Deserialize, Serialize};

use crate::{
    accounts::{Account, AccountError, AccountKind, Accounts},
    client,
    error::{Error, Result},
    files::{self, Folders},
    horizon::{self, Horizon},
    install,
    launch::{self, Player, Session},
    library::{Entry, Game, Library, OFFICIAL_ID, Source, Status},
    link::{self, Ask, Client, Door, Say},
    loader::LoaderKind,
    microsoft::{self, SignedIn},
    minecraft::{self, Version},
    modrinth,
    mods::{self, Mod},
    net::{Http, Job, Progress, Step},
    official, options,
    search::{self, Results},
    settings::{MEMORY_GB, Settings},
    system,
    vault::Vault,
    wardrobe::{self, Change, Look, Wardrobe},
    worlds::{self, World},
};

/// Everything the UI draws. Sent again after every change.
#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct State {
    pub games: Library,
    pub accounts: Accounts,
    pub settings: Settings,
    /// The code to type on Microsoft's page, while someone is signing in.
    pub sign_in_code: Option<String>,
    /// Why the last sign-in failed, as an [`Error::code`].
    pub sign_in_problem: Option<&'static str>,
    /// The same code, when it is Horizon who asks to sign in.
    pub horizon_code: Option<String>,
    /// The accounts signed in to Horizon, which are not VEYRA's. Missing until [`Action::LookAtHorizon`].
    pub horizon_accounts: Option<Accounts>,
    /// A newer launcher than this one, if there is one.
    pub update: Option<Update>,
}

#[derive(Debug, Clone, Serialize)]
pub struct Update {
    pub version: String,
    /// Whether the player has asked for it. Until it ends, nothing can happen to the games.
    pub installing: bool,
    /// How much has been downloaded, once it is known.
    pub percent: Option<u8>,
}

/// What is inside a game's folder.
#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Contents {
    mods: Vec<Mod>,
    worlds: Vec<World>,
    /// Whether this version can open a world directly.
    can_enter_worlds: bool,
}

#[derive(Debug, Deserialize)]
#[serde(
    tag = "type",
    rename_all = "camelCase",
    rename_all_fields = "camelCase"
)]
pub enum Action {
    /// Adds a modpack from Modrinth, or Minecraft on its own if `project` is empty.
    Install {
        project: String,
    },
    /// Installs a game that is already on the list, or finishes doing it.
    Prepare {
        id: String,
    },
    Cancel {
        id: String,
    },
    /// Opens a game, and directly one of its worlds if there is a `world` folder.
    Play {
        id: String,
        world: Option<String>,
    },
    Stop {
        id: String,
    },
    Remove {
        id: String,
        delete_worlds: bool,
    },
    /// Opens the page of a game that is not VEYRA's.
    OpenWebsite,
    /// Puts the official game back to how it was when installed.
    Reset {
        delete_worlds: bool,
    },
    Duplicate {
        id: String,
    },
    SetVersion {
        id: String,
        version: String,
    },
    SetMemory {
        id: String,
        memory_gb: u8,
    },
    ToggleMod {
        id: String,
        file: String,
    },
    UpdateMods {
        id: String,
    },
    AddMod {
        id: String,
        project: String,
    },
    /// Starts signing in with a Microsoft account.
    AddPremium,
    CancelPremium,
    AddOffline {
        name: String,
    },
    SelectAccount {
        id: String,
    },
    RemoveAccount {
        id: String,
    },
    /// Finds out who has signed in to Horizon.
    LookAtHorizon,
    /// Starts signing in to Horizon with one more account.
    AddHorizonAccount,
    SelectHorizonAccount {
        id: String,
    },
    RemoveHorizonAccount {
        id: String,
    },
}

/// What to do with a game once it is installed.
enum Then {
    Nothing,
    /// Open it, and directly one of its worlds if there is a folder.
    Play(Option<String>),
    /// Sign in to Horizon with one more account.
    SignIn,
}

/// What the desktop app has to do.
pub enum Event<'a> {
    Changed(&'a State),
    /// Opens an address in the browser.
    Open(&'a str),
    /// The launcher's window should be hidden, or shown again.
    Hide(bool),
    /// A game has closed, or finished installing, and everything about it has been saved.
    Rest,
}

pub struct Setup {
    /// VEYRA's folder.
    pub root: PathBuf,
    /// VEYRA's id as a Microsoft application. It is public.
    pub client_id: &'static str,
    /// The VEYRA client that the launcher carries inside, if this build has it.
    pub client: Option<&'static [u8]>,
    /// Name of VEYRA in the system's password store.
    pub vault: &'static str,
}

type Notify = Box<dyn Fn(Event<'_>) + Send + Sync>;

pub struct Launcher {
    http: Http,
    folders: Folders,
    vault: Vault,
    client_id: &'static str,
    client: Option<&'static [u8]>,
    notify: Notify,
    data: Mutex<Data>,
    /// Held while sign-ins are read and written, so that two games do not renew the same one.
    signing: Mutex<()>,
    /// Held while Horizon is asked something: all its answers go to the same file. Lock it before `data`.
    horizon: Mutex<()>,
    /// The client, while it is open. Lock it after `data`.
    link: Mutex<Option<Client>>,
}

struct Data {
    state: State,
    /// Installations, by game.
    jobs: HashMap<String, Arc<Job>>,
    /// Running games.
    running: HashMap<String, Running>,
    signing_in: Option<Arc<Job>>,
}

impl Data {
    /// Updating closes the launcher, so nothing else may start meanwhile.
    fn not_updating(&self) -> Result {
        match &self.state.update {
            Some(update) if update.installing => Err(Error::Updating),
            _ => Ok(()),
        }
    }
}

struct Running {
    pid: u32,
    /// Whether the player has already asked for it to close.
    closing: bool,
}

#[derive(Default, Serialize, Deserialize)]
struct SavedAccounts {
    list: Vec<Account>,
    active: Option<String>,
}

fn lock<T>(mutex: &Mutex<T>) -> MutexGuard<'_, T> {
    mutex.lock().unwrap_or_else(PoisonError::into_inner)
}

/// Reads a saved file. A broken one is set aside, so that nothing in it is lost.
fn load<T: Default>(path: &Path, read: impl Fn(&Path) -> Result<T>) -> T {
    read(path).unwrap_or_else(|err| {
        eprintln!("could not read {}: {err}", path.display());
        // If this fails, the file is still where it was.
        let _ = std::fs::rename(path, path.with_extension("broken.json"));
        T::default()
    })
}

fn official_folder(root: &Path) -> PathBuf {
    root.join("games").join(OFFICIAL_ID)
}

/// The language of VEYRA, once it has been opened.
fn game_language(root: &Path) -> Option<String> {
    let options = std::fs::read_to_string(official_folder(root).join("options.txt")).ok()?;
    options::language(&options).map(String::from)
}

/// Changes the language of a VEYRA that is not open. Without options yet, it takes the launcher's when it opens.
fn tell_language(root: &Path, language: &str) -> Result {
    let path = official_folder(root).join("options.txt");
    if let Ok(current) = std::fs::read_to_string(&path)
        && let Ok(changed) = options::with_language(&current, language)
    {
        files::write(&path, changed.as_bytes())?;
    }
    Ok(())
}

impl Launcher {
    pub fn new(setup: Setup, notify: impl Fn(Event<'_>) + Send + Sync + 'static) -> Arc<Self> {
        let root = setup.root;
        let mut settings = load(&root.join("settings.json"), Settings::load);
        // It may have been changed in VEYRA with the launcher closed.
        if settings.language.is_some() {
            settings.language = game_language(&root).or(settings.language);
        }
        let games: Vec<Game> = load(&root.join("library.json"), |p| {
            Ok(files::read_json(p)?.unwrap_or_default())
        });
        let saved: SavedAccounts = load(&root.join("accounts.json"), |p| {
            Ok(files::read_json(p)?.unwrap_or_default())
        });
        let mut official = official::game(settings.memory_gb);
        official.client = setup.client.and_then(client::version);
        let mut fixed = vec![official];
        if horizon::AVAILABLE {
            fixed.push(horizon::game(settings.memory_gb));
        }
        let state = State {
            games: Library::new(games, fixed),
            accounts: Accounts::new(saved.list, saved.active.as_deref()),
            settings,
            sign_in_code: None,
            sign_in_problem: None,
            horizon_code: None,
            horizon_accounts: None,
            update: None,
        };
        Arc::new(Self {
            http: Http::default(),
            vault: Vault::new(root.join("sign-ins.bin"), setup.vault),
            folders: Folders::new(root),
            client_id: setup.client_id,
            client: setup.client,
            notify: Box::new(notify),
            data: Mutex::new(Data {
                state,
                jobs: HashMap::new(),
                running: HashMap::new(),
                signing_in: None,
            }),
            signing: Mutex::new(()),
            horizon: Mutex::new(()),
            link: Mutex::new(None),
        })
    }

    fn data(&self) -> MutexGuard<'_, Data> {
        lock(&self.data)
    }

    pub fn state(&self) -> State {
        self.data().state.clone()
    }

    /// Changes something without saving it.
    fn show<T>(&self, change: impl FnOnce(&mut Data) -> Result<T>) -> Result<T> {
        let mut data = self.data();
        let result = change(&mut data)?;
        // Still locked, so that states reach the UI in order.
        (self.notify)(Event::Changed(&data.state));
        self.tell(&data.state);
        Ok(result)
    }

    /// Changes something and saves it.
    fn change<T>(&self, change: impl FnOnce(&mut Data) -> Result<T>) -> Result<T> {
        self.show(|data| {
            let result = change(data)?;
            let State {
                games, accounts, ..
            } = &data.state;
            files::write_json(&self.folders.root.join("library.json"), games)?;
            let accounts = SavedAccounts {
                list: accounts.list().to_vec(),
                active: accounts.active().map(|a| a.id.clone()),
            };
            files::write_json(&self.folders.root.join("accounts.json"), &accounts)?;
            Ok(result)
        })
    }

    pub fn save_settings(&self, settings: Settings) -> Result {
        let settings = settings.sanitized();
        self.show(|data| {
            files::write_json(&self.folders.root.join("settings.json"), &settings)?;
            if let Some(language) = &settings.language
                && data.state.settings.language != settings.language
            {
                // It is only a preference: the launcher keeps it even if VEYRA cannot be told. One that is open is
                // told at the end, and writes its own options.
                let open = data.running.contains_key(OFFICIAL_ID);
                if !open && let Err(err) = tell_language(&self.folders.root, language) {
                    eprintln!("VEYRA was not told the language: {err}");
                }
            }
            data.state.settings = settings;
            Ok(())
        })
    }

    /// Takes the language that has been chosen inside VEYRA.
    fn follow_language(&self, code: String) -> Result {
        self.show(|data| {
            data.state.settings.language = Some(code);
            files::write_json(
                &self.folders.root.join("settings.json"),
                &data.state.settings,
            )
        })
    }

    /// Tells the client that is open what has changed.
    fn tell(&self, state: &State) {
        if let Some(client) = lock(&self.link).as_mut() {
            client.follow(
                &state.accounts,
                state.sign_in_code.as_deref(),
                state.sign_in_problem,
                state.settings.language.as_deref(),
            );
        }
    }

    /// Talks with the client until `closed`.
    fn talk(self: &Arc<Self>, door: &Door, playing: String, closed: &AtomicBool) {
        let Some(mut reader) = door.wait(closed) else {
            return;
        };
        let Ok(stream) = reader.get_ref().try_clone() else {
            return;
        };
        let (enter, entering) = mpsc::channel();
        {
            let data = self.data();
            let language = data.state.settings.language.clone();
            *lock(&self.link) = Some(Client::new(stream, language, playing, enter));
            self.tell(&data.state);
        }
        // Someone may have to sign in again, and meanwhile the client can ask for other things.
        let launcher = Arc::clone(self);
        thread::spawn(move || {
            while entering.recv().is_ok() {
                match launcher.player() {
                    Ok(player) => launcher.say(&Say::Enter {
                        id: &player.id,
                        name: &player.name,
                        token: &player.token,
                    }),
                    Err(err) => eprintln!("the client stays with its account: {err}"),
                }
            }
        });
        while let Some(ask) = link::hear(&mut reader) {
            self.answer(ask);
        }
        *lock(&self.link) = None;
    }

    fn say(&self, what: &Say<'_>) {
        if let Some(client) = lock(&self.link).as_mut() {
            client.say(what);
        }
    }

    fn answer(self: &Arc<Self>, ask: Ask) {
        let (number, result) = match ask {
            Ask::Hello { .. } => return,
            Ask::Language { code } => {
                if let Some(client) = lock(&self.link).as_mut() {
                    client.speaks(&code);
                }
                if let Err(err) = self.follow_language(code) {
                    eprintln!("the language of VEYRA was not kept: {err}");
                }
                return;
            }
            Ask::CancelAccount => {
                if let Err(err) = self.act(Action::CancelPremium) {
                    eprintln!("sign-in: {err}");
                }
                return;
            }
            Ask::SelectAccount { number, id } => (number, self.choose(&id).map(|()| (None, None))),
            Ask::AddAccount { number } => {
                (number, self.act(Action::AddPremium).map(|()| (None, None)))
            }
            Ask::Wardrobe { number } => (number, self.wardrobe().map(|all| (Some(all), None))),
            Ask::Wear { number, change } => {
                (number, self.wear(&change).map(|all| (Some(all), None)))
            }
            Ask::FindSkin { number, name } => {
                (number, self.find_skin(&name).map(|look| (None, Some(look))))
            }
        };
        let problem = result.as_ref().err().map(|err| {
            eprintln!("{err}");
            err.code()
        });
        let (wardrobe, look) = result.unwrap_or_default();
        self.say(&Say::Answer {
            number,
            problem,
            wardrobe: wardrobe.as_ref(),
            look: look.as_ref(),
        });
    }

    /// Changes the account in use, if it can play.
    fn choose(&self, id: &str) -> Result {
        let account = self.data().state.accounts.clone();
        let account = account.list().iter().find(|account| account.id == id);
        self.player_of(account.cloned().ok_or(AccountError::Unknown)?)?;
        self.change(|data| Ok(data.state.accounts.select(id)?))
    }

    /// Whether VEYRA is open, and talks with this launcher.
    pub fn is_client_open(&self) -> bool {
        self.data().running.contains_key(OFFICIAL_ID)
    }

    // ---------- Questions ----------

    pub fn search(&self, query: &str) -> Result<Results> {
        let games = self.state().games;
        search::search(&self.http, &games, query)
    }

    /// Minecraft versions, newest first.
    pub fn versions(&self) -> Result<Vec<String>> {
        minecraft::releases(&self.http, &self.folders)
    }

    /// The folder of a game, or of everything. It exists.
    pub fn folder(&self, id: Option<&str>) -> Result<PathBuf> {
        let path = match id {
            Some(id) => self.folders.game(&self.game(id)?.id)?,
            None => self.folders.root.clone(),
        };
        files::create_dir(&path)?;
        Ok(path)
    }

    /// Installs a newer launcher from a package of Arch Linux. The system asks for the administrator's password.
    pub fn install_arch_package(&self, package: &[u8]) -> Result {
        system::install_arch_package(&self.folders.root, package)
    }

    pub fn contents(&self, id: &str) -> Result<Contents> {
        let folder = self.folder(Some(id))?;
        let game = self.game(id)?;
        let enter = || Version::load(&self.http, &self.folders, &game.minecraft);
        Ok(Contents {
            mods: mods::list(&folder.join("mods")),
            worlds: worlds::list(&folder.join("saves")),
            can_enter_worlds: game.source == Source::Horizon
                || game.installed && enter().is_ok_and(|v| launch::can_enter_worlds(&v)),
        })
    }

    /// Newer versions of a game's mods, by file name.
    pub fn mod_updates(&self, id: &str) -> Result<HashMap<String, String>> {
        let (folder, minecraft, loader) = self.modded(id)?;
        let updates = mods::updates(&self.http, &folder, &minecraft, loader)?;
        let named = updates.into_iter().map(|(file, version)| {
            let file = file.strip_suffix(mods::OFF).unwrap_or(&file).to_owned();
            (file, version.version_number)
        });
        Ok(named.collect())
    }

    pub fn search_mods(&self, id: &str, query: &str) -> Result<Vec<Entry>> {
        let (_, minecraft, loader) = self.modded(id)?;
        modrinth::search_mods(&self.http, query, &minecraft, loader)
    }

    fn game(&self, id: &str) -> Result<Game> {
        self.data().state.games.get(id).cloned()
    }

    /// The mods folder, Minecraft version and loader of a game whose mods the player can change.
    fn modded(&self, id: &str) -> Result<(PathBuf, String, LoaderKind)> {
        let game = self.game(id)?;
        let loader = game.loader.filter(|_| game.source != Source::Official);
        let loader =
            loader.ok_or_else(|| Error::Refused(format!("{id:?} cannot have other mods")))?;
        Ok((
            self.folders.game(id)?.join("mods"),
            game.minecraft,
            loader.kind,
        ))
    }

    // ---------- Actions ----------

    /// Does what the player asked for. Long installations go on in the background.
    pub fn act(self: &Arc<Self>, action: Action) -> Result {
        match action {
            Action::Install { project } if project.is_empty() => {
                let entry = search::minecraft();
                let memory = self.data().state.settings.memory_gb;
                self.add(|games| {
                    Game::new(
                        &games.free_id(&entry.name),
                        &entry.name,
                        entry.source,
                        memory,
                    )
                })
            }
            Action::Install { project } => {
                let pack = modrinth::pack(&self.http, &project)?;
                let memory = self.data().state.settings.memory_gb;
                self.add(|games| {
                    let mut game =
                        Game::new(&games.free_id(&pack.name), &pack.name, pack.source, memory);
                    game.project = Some(pack.id);
                    game.cover = pack.cover;
                    game
                })
            }
            Action::Prepare { id } => self.begin(&id, Then::Nothing),
            Action::Cancel { id } => {
                let job = self.data().jobs.get(&id).cloned();
                job.ok_or(Error::Busy)?.cancel();
                Ok(())
            }
            Action::Play { id, world } => self.begin(&id, Then::Play(world)),
            Action::Stop { id } => {
                let running = self
                    .data()
                    .running
                    .get_mut(&id)
                    .map(|r| (r.pid, std::mem::replace(&mut r.closing, true)));
                let (pid, again) = running.ok_or(Error::Busy)?;
                if id == horizon::ID {
                    horizon::close(pid, again);
                } else {
                    launch::ask_to_close(pid, again);
                }
                Ok(())
            }
            Action::Remove { id, delete_worlds } => {
                if self.game(&id)?.source == Source::Official {
                    return Err(Error::Refused("the official game cannot be removed".into()));
                }
                self.busy(&id, |_, folder| {
                    self.delete_files(&id, folder, delete_worlds)
                })?;
                self.change(|data| {
                    if id == horizon::ID {
                        data.state.horizon_accounts = None;
                    }
                    data.state.games.remove(&id).map(|_| ())
                })
            }
            Action::OpenWebsite => {
                (self.notify)(Event::Open(horizon::WEBSITE));
                Ok(())
            }
            Action::Reset { delete_worlds } => self.reset(delete_worlds),
            Action::Duplicate { id } => {
                let copy = self.data().state.games.copy_of(&id)?;
                self.busy(&id, |_, folder| {
                    files::copy_dir(folder, &self.folders.game(&copy.id)?)
                })?;
                self.change(|data| {
                    data.state.games.add_below(&id, copy);
                    Ok(())
                })
            }
            Action::SetVersion { id, version } => {
                let known = self.versions()?.contains(&version);
                self.change(|data| {
                    let game = data.state.games.idle_mut(&id)?;
                    // Modpacks and VEYRA are made for one version.
                    if !known || game.source != Source::Mojang {
                        return Err(Error::Refused(format!(
                            "Minecraft {version:?} cannot be chosen"
                        )));
                    }
                    game.minecraft = version;
                    Ok(())
                })
            }
            Action::SetMemory { id, memory_gb } => self.change(|data| {
                let memory = memory_gb.clamp(*MEMORY_GB.start(), *MEMORY_GB.end());
                data.state.games.get_mut(&id)?.memory_gb = memory;
                Ok(())
            }),
            Action::ToggleMod { id, file } => {
                self.busy(&id, |_, folder| mods::toggle(&folder.join("mods"), &file))
            }
            Action::UpdateMods { id } => {
                let (folder, minecraft, loader) = self.modded(&id)?;
                self.busy(&id, |_, _| {
                    mods::update_all(&self.http, &folder, &minecraft, loader)
                })
            }
            Action::AddMod { id, project } => {
                let (folder, minecraft, loader) = self.modded(&id)?;
                self.busy(&id, |_, _| {
                    mods::add(&self.http, &folder, &project, &minecraft, loader)
                })
            }
            Action::AddPremium => self.sign_in(),
            Action::CancelPremium => self.show(|data| {
                if let Some(job) = data.signing_in.take() {
                    job.cancel();
                }
                data.state.sign_in_code = None;
                data.state.sign_in_problem = None;
                Ok(())
            }),
            Action::AddOffline { name } => {
                self.change(|data| Ok(data.state.accounts.add_offline(name.trim())?))
            }
            Action::SelectAccount { id } => {
                self.change(|data| Ok(data.state.accounts.select(&id)?))
            }
            Action::RemoveAccount { id } => {
                self.change(|data| Ok(data.state.accounts.remove(&id)?))?;
                let _signing = lock(&self.signing);
                let mut tokens = self.vault.load()?;
                match tokens.remove(&id) {
                    Some(_) => self.vault.save(&tokens),
                    None => Ok(()),
                }
            }
            Action::LookAtHorizon => {
                let _asking = lock(&self.horizon);
                let game = self.game(horizon::ID)?;
                // Its page asks again when it is.
                if game.status != Status::Ready {
                    return Ok(());
                }
                self.show_horizon_accounts(&Horizon::new(&self.folders)?, &Job::default())
            }
            Action::AddHorizonAccount => {
                if !self.game(horizon::ID)?.installed {
                    return Err(Error::Refused("Horizon is not installed".into()));
                }
                self.begin(horizon::ID, Then::SignIn)
            }
            Action::SelectHorizonAccount { id } => {
                self.change_horizon_accounts(|horizon, job| horizon.select(&id, job))
            }
            Action::RemoveHorizonAccount { id } => {
                self.change_horizon_accounts(|horizon, job| horizon.sign_out(&id, job))
            }
        }
    }

    fn change_horizon_accounts(&self, change: impl FnOnce(&Horizon, &Job) -> Result) -> Result {
        self.busy(horizon::ID, |game, _| {
            if !game.installed {
                return Err(Error::Refused("Horizon is not installed".into()));
            }
            let _asking = lock(&self.horizon);
            let (horizon, job) = (Horizon::new(&self.folders)?, Job::default());
            change(&horizon, &job)?;
            self.show_horizon_accounts(&horizon, &job)
        })
    }

    /// Call it with `horizon` locked.
    fn show_horizon_accounts(&self, horizon: &Horizon, job: &Job) -> Result {
        let accounts = horizon.accounts(job)?;
        self.show(|data| {
            data.state.horizon_accounts = Some(accounts);
            Ok(())
        })
    }

    /// Installs VEYRA if it is not there yet, unless the player has said no. Call it once, when the app opens.
    pub fn preinstall(self: &Arc<Self>) -> Result {
        let official = self.game(OFFICIAL_ID)?;
        if official.installed || official.declined {
            return Ok(());
        }
        self.begin(OFFICIAL_ID, Then::Nothing)
    }

    /// Installs a modpack from a file (`.mrpack`).
    pub fn install_file(self: &Arc<Self>, path: &Path) -> Result {
        let index = modrinth::read_pack(path)?;
        let memory = self.data().state.settings.memory_gb;
        let id = self.data().state.games.free_id(&index.name);
        let kept = self
            .folders
            .root
            .join("downloads")
            .join(format!("{id}.mrpack"));
        files::create_dir(&self.folders.root.join("downloads"))?;
        std::fs::copy(path, &kept).map_err(Error::disk(path))?;
        self.add(|_| Game::new(&id, &index.name, Source::Modrinth, memory))
    }

    /// Adds a game to the list and starts installing it.
    fn add(self: &Arc<Self>, game: impl FnOnce(&Library) -> Game) -> Result {
        let id = self.change(|data| {
            data.not_updating()?;
            let games = &mut data.state.games;
            let game = game(games);
            let id = game.id.clone();
            let same = |g: &Game| game.project.is_some() && g.project == game.project;
            if games.games().iter().any(same) {
                return Err(Error::Refused(format!(
                    "{:?} is already installed",
                    game.name
                )));
            }
            games.add(game)?;
            Ok(id)
        })?;
        self.begin(&id, Then::Nothing)
    }

    /// Does something with a game's files while nothing else can happen to it.
    fn busy<T>(&self, id: &str, work: impl FnOnce(&Game, &Path) -> Result<T>) -> Result<T> {
        let game = self.show(|data| {
            data.not_updating()?;
            let game = data.state.games.idle_mut(id)?;
            let before = game.clone();
            game.status = Status::Busy;
            Ok(before)
        })?;
        let result = self
            .folders
            .game(id)
            .and_then(|folder| work(&game, &folder));
        self.show(|data| {
            data.state.games.get_mut(id)?.status = game.status;
            Ok(())
        })?;
        result
    }

    /// Deletes a game's folder. The worlds are moved to a safe place unless the player says otherwise.
    fn delete_files(&self, id: &str, folder: &Path, delete_worlds: bool) -> Result {
        if !delete_worlds {
            worlds::keep(&folder.join("saves"), &self.folders.kept_worlds(), id)?;
        }
        files::remove_dir(folder)?;
        // It is only there if the installation did not finish.
        let _ = std::fs::remove_file(
            self.folders
                .root
                .join("downloads")
                .join(format!("{id}.mrpack")),
        );
        Ok(())
    }

    fn reset(&self, delete_worlds: bool) -> Result {
        self.busy(OFFICIAL_ID, |_, folder| {
            let saves = folder.join("saves");
            let aside = files::temporary(folder);
            let keep = !delete_worlds && saves.exists();
            if keep {
                std::fs::rename(&saves, &aside).map_err(Error::disk(&saves))?;
            }
            let deleted = files::remove_dir(folder);
            if keep {
                files::create_dir(folder)?;
                std::fs::rename(&aside, &saves).map_err(Error::disk(&aside))?;
            }
            deleted
        })?;
        self.change(|data| {
            let mut fresh = official::game(data.state.settings.memory_gb);
            fresh.declined = true;
            *data.state.games.get_mut(OFFICIAL_ID)? = fresh;
            Ok(())
        })
    }

    // ---------- Installing and playing ----------

    /// Installs what is missing in the background, and then does what `then` says.
    fn begin(self: &Arc<Self>, id: &str, then: Then) -> Result {
        let job = Arc::new(Job::default());
        let thorough = self.show(|data| {
            data.not_updating()?;
            let nobody = data.state.accounts.active().is_none();
            let game = data.state.games.idle_mut(id)?;
            if matches!(then, Then::Play(_)) && nobody && game.source != Source::Horizon {
                return Err(Error::SignIn("there are no accounts".into()));
            }
            game.status = Status::Installing(Progress::default());
            // Something may be broken if it went wrong last time.
            let thorough = game.problem.take().is_some() || !game.installed;
            data.jobs.insert(id.into(), Arc::clone(&job));
            Ok(thorough)
        })?;
        let launcher = Arc::clone(self);
        let id = id.to_owned();
        thread::spawn(move || {
            let result = if id == horizon::ID {
                launcher.run_horizon(thorough, then, &job)
            } else {
                launcher.run(&id, thorough, then, &job)
            };
            if let Err(err) = launcher.finish(&id, result) {
                eprintln!("{id}: {err}");
            }
            (launcher.notify)(Event::Rest);
        });
        Ok(())
    }

    /// Installs a game, and opens it if `then` says so.
    fn run(self: &Arc<Self>, id: &str, thorough: bool, then: Then, job: &Job) -> Result {
        let version = self.prepare(id, job, |game| {
            install::prepare(&self.http, &self.folders, game, thorough, job)
        })?;
        match then {
            Then::Play(world) => self.play(id, &version, world.as_deref(), job),
            Then::Nothing | Then::SignIn => Ok(()),
        }
    }

    fn run_horizon(&self, thorough: bool, then: Then, job: &Job) -> Result {
        let asking = lock(&self.horizon);
        let horizon = Horizon::new(&self.folders)?;
        self.prepare(horizon::ID, job, |game| {
            horizon.prepare(&self.http, &self.folders, game, thorough, job)
        })?;
        let world = match then {
            Then::Nothing => return Ok(()),
            Then::SignIn => return self.sign_in_to_horizon(&horizon, job),
            Then::Play(world) => world,
        };
        if !horizon.has_owner(job)? {
            self.sign_in_to_horizon(&horizon, job)?;
        }
        job.check()?;
        self.show_step(horizon::ID, Step::Opening)?;
        let language = self.state().settings.language;
        let child = horizon.play(language.as_deref(), world.as_deref())?;
        drop(asking);
        self.watch(horizon::ID, child)
    }

    /// Call it with `horizon` locked.
    fn sign_in_to_horizon(&self, horizon: &Horizon, job: &Job) -> Result {
        self.show_step(horizon::ID, Step::SigningIn)?;
        let set_code = |code: Option<String>| {
            self.show(|data| {
                data.state.horizon_code = code;
                Ok(())
            })
        };
        let signed_in = horizon.sign_in(job, |code| {
            // Only fails if the window is gone.
            let _ = set_code(Some(code.into()));
            (self.notify)(Event::Open(microsoft::PAGE));
        });
        set_code(None)?;
        signed_in?;
        self.show_horizon_accounts(horizon, job)
    }

    /// Does `install` while showing its progress, and keeps what the game learned.
    fn prepare<T>(
        &self,
        id: &str,
        job: &Job,
        install: impl FnOnce(&mut Game) -> Result<T>,
    ) -> Result<T> {
        let mut game = self.game(id)?;
        let result = self.showing(id, job, || install(&mut game));
        // What was learned is worth keeping even if it failed. The rest may have changed meanwhile.
        self.change(|data| {
            let known = data.state.games.get_mut(id)?;
            known.minecraft = game.minecraft;
            known.loader = game.loader;
            known.provided = game.provided;
            known.installed = game.installed;
            Ok(())
        })?;
        result
    }

    /// Does `work` while showing the progress of `job`.
    fn showing<T>(&self, id: &str, job: &Job, work: impl FnOnce() -> T) -> T {
        let done = AtomicBool::new(false);
        thread::scope(|scope| {
            scope.spawn(|| {
                let mut shown = None;
                while !done.load(Ordering::Relaxed) {
                    let progress = job.progress();
                    if shown != Some(progress) {
                        shown = Some(progress);
                        // The game cannot leave the list while it is being installed.
                        let _ = self.show(|data| {
                            data.state.games.get_mut(id)?.status = Status::Installing(progress);
                            Ok(())
                        });
                    }
                    thread::sleep(Duration::from_millis(150));
                }
            });
            let result = work();
            done.store(true, Ordering::Relaxed);
            result
        })
    }

    /// Shows what comes after installing.
    fn show_step(&self, id: &str, step: Step) -> Result {
        let progress = Progress {
            step,
            ..Progress::default()
        };
        self.show(|data| {
            data.state.games.get_mut(id)?.status = Status::Installing(progress);
            Ok(())
        })
    }

    /// Opens the game and waits until it closes.
    fn play(
        self: &Arc<Self>,
        id: &str,
        version: &Version,
        world: Option<&str>,
        job: &Job,
    ) -> Result {
        self.show_step(id, Step::Opening)?;
        let player = self.player()?;
        job.check()?;
        let folder = self.folders.game(id)?;
        let State {
            settings, games, ..
        } = self.state();
        let built = self.client.filter(|_| id == OFFICIAL_ID);
        let built =
            built.map(|c| client::build(&self.folders, &version.client_jar(&self.folders), c));
        // It is deleted at the end, when the game has closed.
        let built = built.transpose()?;
        // Without it, the client only cannot change what the launcher keeps.
        let door = built.as_ref().and_then(|_| {
            let door = Door::open();
            door.inspect_err(|err| eprintln!("{err}")).ok()
        });
        let playing = self.data().state.accounts.active().map(|a| a.id.clone());
        let playing = playing.unwrap_or_default();
        let session = Session {
            client: built.as_ref(),
            link: door.as_ref().map(Door::address),
            folder: &folder,
            player: &player,
            client_id: self.client_id,
            memory_gb: games.get(id)?.memory_gb,
            language: settings.language.as_deref(),
            world,
        };
        let child = launch::start(&self.folders, version, &session)?;
        let Some(door) = door else {
            return self.watch(id, child);
        };
        let closed = AtomicBool::new(false);
        thread::scope(|scope| {
            scope.spawn(|| self.talk(&door, playing, &closed));
            let result = self.watch(id, child);
            closed.store(true, Ordering::Relaxed);
            if let Some(client) = lock(&self.link).as_ref() {
                client.close();
            }
            result
        })
    }

    /// Shows a game as running until it closes.
    fn watch(&self, id: &str, mut child: Child) -> Result {
        let pid = child.id();
        self.show(|data| {
            data.jobs.remove(id);
            data.running.insert(
                id.into(),
                Running {
                    pid,
                    closing: false,
                },
            );
            data.state.games.get_mut(id)?.status = Status::Running;
            Ok(())
        })?;
        if self.state().settings.hide_while_playing {
            (self.notify)(Event::Hide(true));
        }
        let ended = child.wait();
        let (closing, last) = {
            let mut data = self.data();
            let closing = data.running.remove(id).is_some_and(|r| r.closing);
            (closing, data.running.is_empty())
        };
        if last {
            (self.notify)(Event::Hide(false));
        }
        let ended = ended.map_err(Error::disk(Path::new(id)))?;
        if ended.success() || closing {
            return Ok(());
        }
        Err(Error::Process(id.into(), ended.to_string()))
    }

    /// Leaves the game as it should be after `result`.
    fn finish(&self, id: &str, result: Result) -> Result {
        let game = self.change(|data| {
            data.jobs.remove(id);
            let game = data.state.games.get_mut(id)?;
            game.status = game.idle();
            if let Err(err) = &result
                && !matches!(err, Error::Cancelled)
            {
                eprintln!("{id}: {err}");
                game.problem = Some(err.code());
            }
            if matches!(result, Err(Error::Cancelled)) && !game.installed {
                game.declined = true;
            }
            Ok(game.clone())
        })?;
        // Cancelling the first installation takes the game away.
        if matches!(result, Err(Error::Cancelled))
            && !game.installed
            && game.source != Source::Official
        {
            self.busy(id, |_, folder| self.delete_files(id, folder, false))?;
            self.change(|data| data.state.games.remove(id).map(|_| ()))?;
        }
        Ok(())
    }

    // ---------- Updating the launcher ----------

    /// Offers a newer launcher, or none. It changes nothing while one is being installed.
    pub fn offer_update(&self, version: Option<String>) -> Result {
        self.show(|data| {
            if data.not_updating().is_ok() {
                data.state.update = version.map(|version| Update {
                    version,
                    installing: false,
                    percent: None,
                });
            }
            Ok(())
        })
    }

    /// Call it before installing the update on offer, and [`Self::end_update`] if that fails.
    pub fn begin_update(&self) -> Result {
        self.show(|data| {
            data.not_updating()?;
            if !data.state.games.all_idle() {
                return Err(Error::GamesBusy);
            }
            let update = data.state.update.as_mut();
            let update = update.ok_or_else(|| Error::Refused("there is no update".into()))?;
            update.installing = true;
            Ok(())
        })
    }

    pub fn update_progress(&self, percent: u8) -> Result {
        self.show(|data| {
            if let Some(update) = &mut data.state.update {
                update.percent = Some(percent);
            }
            Ok(())
        })
    }

    /// The update was not installed. It stays on offer.
    pub fn end_update(&self) -> Result {
        self.show(|data| {
            if let Some(update) = &mut data.state.update {
                update.installing = false;
                update.percent = None;
            }
            Ok(())
        })
    }

    // ---------- Accounts ----------

    fn sign_in(self: &Arc<Self>) -> Result {
        if cfg!(target_os = "linux") {
            // It may have no password store. Better to know before going to Microsoft's page.
            self.vault.check()?;
        }
        let code = microsoft::request_code(&self.http, self.client_id)?;
        let job = Arc::new(Job::default());
        self.show(|data| {
            if let Some(before) = data.signing_in.replace(Arc::clone(&job)) {
                before.cancel();
            }
            data.state.sign_in_code = Some(code.user_code.clone());
            data.state.sign_in_problem = None;
            Ok(())
        })?;
        (self.notify)(Event::Open(microsoft::PAGE));
        let launcher = Arc::clone(self);
        thread::spawn(move || {
            let result = microsoft::wait_for_code(&launcher.http, launcher.client_id, &code, &job);
            let result = result.and_then(|signed_in| {
                job.check()?;
                launcher.remember(signed_in, true)
            });
            if matches!(result, Err(Error::Cancelled)) {
                return;
            }
            let shown = launcher.show(|data| {
                data.signing_in = None;
                data.state.sign_in_code = None;
                data.state.sign_in_problem = result.as_ref().err().map(Error::code);
                Ok(())
            });
            for err in [result, shown].into_iter().filter_map(Result::err) {
                eprintln!("sign-in: {err}");
            }
        });
        Ok(())
    }

    /// Keeps a sign-in, and starts using its account if it is `new`.
    fn remember(&self, signed_in: SignedIn, new: bool) -> Result {
        let _signing = lock(&self.signing);
        self.store(signed_in, new).map(|_| ())
    }

    /// Call it with `signing` locked.
    fn store(&self, signed_in: SignedIn, new: bool) -> Result<Player> {
        let SignedIn {
            id,
            name,
            face,
            tokens,
        } = signed_in;
        // Sign-ins that cannot be read are of no use. Their players will be asked to sign in again.
        let mut all = self.vault.load().unwrap_or_default();
        let player = Player {
            name: name.clone(),
            id: id.clone(),
            token: tokens.minecraft.clone(),
        };
        all.insert(id.clone(), tokens);
        self.vault.save(&all)?;
        self.change(|data| {
            let accounts = &mut data.state.accounts;
            let active = accounts.active().map(|a| a.id.clone());
            accounts.add_premium(&id, &name, face);
            if let Some(active) = active.filter(|_| !new) {
                accounts.select(&active)?;
            }
            Ok(())
        })?;
        Ok(player)
    }

    /// What the account in use can wear.
    pub fn wardrobe(&self) -> Result<Wardrobe> {
        self.dress(|folder, token| wardrobe::open(&self.http, folder, token))
    }

    /// Changes the skin or the cape of the account in use, for everyone who sees the player.
    pub fn wear(&self, change: &Change) -> Result<Wardrobe> {
        self.dress(|folder, token| wardrobe::change(&self.http, folder, token, change))
    }

    pub fn wear_file(&self, path: &Path) -> Result<Wardrobe> {
        self.dress(|folder, token| wardrobe::wear_file(&self.http, folder, token, path))
    }

    /// The skin of another player.
    pub fn find_skin(&self, name: &str) -> Result<Look> {
        wardrobe::find(&self.http, name)
    }

    fn dress(&self, work: impl FnOnce(&Path, &str) -> Result<Wardrobe>) -> Result<Wardrobe> {
        let player = self.player()?;
        if player.token.is_empty() {
            return Err(AccountError::NeedsPremium.into());
        }
        let wardrobe = work(&self.folders.root.join("skins"), &player.token)?;
        let face = wardrobe.skin.as_ref().and_then(|skin| skin.face.clone());
        let accounts = self.data().state.accounts.clone();
        let known = accounts.list().iter().find(|a| a.id == player.id);
        if face.is_some() && known.is_some_and(|a| a.face != face) {
            self.change(|data| {
                data.state.accounts.set_face(&player.id, face);
                Ok(())
            })?;
        }
        Ok(wardrobe)
    }

    /// The account in use, ready to play.
    fn player(&self) -> Result<Player> {
        let account = self.data().state.accounts.active().cloned();
        self.player_of(account.ok_or_else(|| Error::SignIn("there are no accounts".into()))?)
    }

    fn player_of(&self, account: Account) -> Result<Player> {
        if account.kind == AccountKind::Offline {
            return Ok(Player::offline(&account.name));
        }
        let _signing = lock(&self.signing);
        let saved = self
            .vault
            .load()
            .map_err(|err| Error::SignIn(err.to_string()))?;
        let saved = saved.get(&account.id).cloned();
        let saved = saved.ok_or_else(|| Error::SignIn("it is not saved".into()))?;
        if saved.expires <= microsoft::now() + 10 * 60 {
            match microsoft::refresh(&self.http, self.client_id, &saved.refresh) {
                Ok(signed_in) => return self.store(signed_in, false),
                // Without internet, the player can still enter their own worlds.
                Err(Error::Network { .. }) => {}
                Err(err) => return Err(err),
            }
        }
        Ok(Player {
            name: account.name,
            id: account.id,
            token: saved.minecraft,
        })
    }
}

#[cfg(test)]
mod tests {
    use std::{
        io::{BufRead, BufReader, Read, Write},
        net::TcpStream,
    };

    use super::*;
    use crate::files::testing::TempFolder;

    fn launcher(root: &Path) -> Arc<Launcher> {
        let setup = Setup {
            root: root.into(),
            client_id: "test",
            client: None,
            vault: "veyra-test",
        };
        Launcher::new(setup, |_| {})
    }

    /// A launcher with VEYRA and an installed game called `pack` that has a world and a mod.
    fn with_pack(root: &Path) -> Result<Arc<Launcher>> {
        let mut game = Game::new("pack", "Pack", Source::Modrinth, 4);
        game.installed = true;
        files::write_json(&root.join("library.json"), &[game])?;
        for file in ["games/pack/saves/a/level.dat", "games/pack/mods/m.jar"] {
            files::write(&root.join(file), b"")?;
        }
        Ok(launcher(root))
    }

    fn ids(launcher: &Launcher) -> Vec<String> {
        launcher
            .state()
            .games
            .games()
            .iter()
            .map(|g| g.id.clone())
            // It is only offered on some systems.
            .filter(|id| id != horizon::ID)
            .collect()
    }

    #[test]
    fn starts_with_the_official_game_and_needs_an_account_to_play() {
        let temp = TempFolder::new("launcher-new");
        let launcher = launcher(&temp.0);
        assert_eq!(ids(&launcher), [OFFICIAL_ID]);
        let play = Action::Play {
            id: OFFICIAL_ID.into(),
            world: None,
        };
        assert_eq!(launcher.act(play).map_err(|e| e.code()), Err("signIn"));
        assert_eq!(
            launcher.state().games.games().first().map(|g| g.status),
            Some(Status::New)
        );
    }

    #[test]
    fn veyra_and_the_launcher_share_the_language() -> Result {
        let temp = TempFolder::new("launcher-language");
        let options = official_folder(&temp.0).join("options.txt");
        let speak = |launcher: &Launcher, code: &str| {
            launcher.save_settings(Settings {
                language: Some(code.into()),
                ..launcher.state().settings
            })
        };
        let first = launcher(&temp.0);
        // Before VEYRA has been opened there is nothing to change.
        speak(&first, "es_es")?;
        assert!(!options.exists());
        files::write(&options, b"fov:0.5\nlang:es_es\n")?;
        speak(&first, "fr_fr")?;
        assert_eq!(game_language(&temp.0).as_deref(), Some("fr_fr"));
        // Changed in the game with the launcher closed.
        files::write(&options, b"lang:ja_jp\n")?;
        let again = launcher(&temp.0);
        assert_eq!(again.state().settings.language.as_deref(), Some("ja_jp"));
        // While it is open, it is the game who writes its options.
        again.show(|data| {
            let running = Running {
                pid: 0,
                closing: false,
            };
            data.running.insert(OFFICIAL_ID.into(), running);
            Ok(())
        })?;
        speak(&again, "de_de")?;
        assert_eq!(game_language(&temp.0).as_deref(), Some("ja_jp"));
        Ok(())
    }

    #[test]
    fn the_client_and_the_launcher_follow_each_other() -> Result {
        let temp = TempFolder::new("launcher-link");
        let account = |id: &str, name: &str, kind| Account {
            id: id.into(),
            name: name.into(),
            kind,
            face: None,
        };
        let saved = SavedAccounts {
            list: vec![
                account("offline:alex", "Alex", AccountKind::Offline),
                account("offline:steve", "Steve", AccountKind::Offline),
                account("1", "Unsigned", AccountKind::Premium),
            ],
            active: None,
        };
        files::write_json(&temp.0.join("accounts.json"), &saved)?;
        let launcher = launcher(&temp.0);
        let door = Door::open()?;
        let address = door.address();
        let (port, secret) = address.split_once(' ').unwrap_or_default();
        let port: u16 = port.parse().unwrap_or_default();
        let closed = AtomicBool::new(false);
        let failed = |err: std::io::Error| Error::Process("test".into(), err.to_string());
        thread::scope(|scope| {
            scope.spawn(|| launcher.talk(&door, "offline:alex".into(), &closed));
            // Whoever does not know the secret is not heard.
            let mut other = TcpStream::connect(("127.0.0.1", port)).map_err(failed)?;
            writeln!(other, r#"{{"type":"hello","secret":"no"}}"#).map_err(failed)?;
            assert_eq!(other.read(&mut [0]).unwrap_or(0), 0);

            let mut client = TcpStream::connect(("127.0.0.1", port)).map_err(failed)?;
            writeln!(client, r#"{{"type":"hello","secret":"{secret}"}}"#).map_err(failed)?;
            let mut lines = BufReader::new(client.try_clone().map_err(failed)?).lines();
            let mut next = || -> Result<serde_json::Value> {
                let line = lines
                    .next()
                    .unwrap_or_else(|| Ok("{}".into()))
                    .map_err(failed)?;
                serde_json::from_str(&line).map_err(Error::format("test"))
            };
            let first = next()?;
            assert_eq!(first["type"], "accounts");
            assert_eq!(first["accounts"]["active"], "offline:alex");

            // The game changes the account...
            let ask = r#"{"type":"selectAccount","number":1,"id":"offline:steve"}"#;
            writeln!(client, "{ask}").map_err(failed)?;
            assert_eq!(next()?["accounts"]["active"], "offline:steve");
            // ...and the answer and who enters come in any order.
            let both = [next()?, next()?];
            let of = |kind: &str| both.iter().find(|said| said["type"] == kind).cloned();
            assert_eq!(of("enter").unwrap_or_default()["name"], "Steve");
            assert_eq!(of("answer").unwrap_or_default()["number"], 1);
            let active = launcher.state().accounts.active().map(|a| a.name.clone());
            assert_eq!(active.as_deref(), Some("Steve"));

            // An account that has to sign in again is not chosen.
            let ask = r#"{"type":"selectAccount","number":2,"id":"1"}"#;
            writeln!(client, "{ask}").map_err(failed)?;
            assert_eq!(next()?["problem"], "signIn");

            // The launcher changes it.
            launcher.act(Action::SelectAccount {
                id: "offline:alex".into(),
            })?;
            assert_eq!(next()?["accounts"]["active"], "offline:alex");
            assert_eq!(next()?["name"], "Alex");

            // The language, both ways.
            launcher.save_settings(Settings {
                language: Some("fr_fr".into()),
                ..launcher.state().settings
            })?;
            assert_eq!(next()?["code"], "fr_fr");
            writeln!(client, r#"{{"type":"language","code":"ja_jp"}}"#).map_err(failed)?;
            // Its own change is not told back, so the next thing said is the answer.
            let ask = r#"{"type":"wardrobe","number":3}"#;
            writeln!(client, "{ask}").map_err(failed)?;
            let answer = next()?;
            assert_eq!(answer["number"], 3);
            assert_eq!(answer["problem"], "needsPremium");
            let language = launcher.state().settings.language;
            assert_eq!(language.as_deref(), Some("ja_jp"));
            client.shutdown(std::net::Shutdown::Both).map_err(failed)?;
            Ok::<_, Error>(())
        })?;
        assert!(lock(&launcher.link).is_none());
        Ok(())
    }

    #[test]
    fn removing_a_game_keeps_its_worlds_unless_told_otherwise() -> Result {
        for delete_worlds in [false, true] {
            let temp = TempFolder::new(&format!("launcher-remove-{delete_worlds}"));
            let launcher = with_pack(&temp.0)?;
            launcher.act(Action::Remove {
                id: "pack".into(),
                delete_worlds,
            })?;
            assert_eq!(ids(&launcher), [OFFICIAL_ID]);
            assert!(!temp.0.join("games/pack").exists());
            assert_eq!(
                temp.0.join("kept-worlds/pack/a/level.dat").exists(),
                !delete_worlds
            );
            assert_eq!(ids(&super::tests::launcher(&temp.0)), [OFFICIAL_ID]);
        }
        Ok(())
    }

    #[test]
    fn a_copy_has_its_own_files() -> Result {
        let temp = TempFolder::new("launcher-copy");
        let launcher = with_pack(&temp.0)?;
        launcher.act(Action::Duplicate { id: "pack".into() })?;
        assert_eq!(ids(&launcher), [OFFICIAL_ID, "pack", "pack-2"]);
        launcher.act(Action::ToggleMod {
            id: "pack-2".into(),
            file: "m.jar".into(),
        })?;
        let on = |id| {
            launcher
                .contents(id)
                .map(|c| c.mods.iter().all(|m| m.enabled))
        };
        assert!(on("pack")? && !on("pack-2")?);
        assert!(
            launcher
                .act(Action::ToggleMod {
                    id: "pack".into(),
                    file: "../x".into()
                })
                .is_err()
        );
        // An error leaves the game usable.
        assert_eq!(launcher.game("pack")?.status, Status::Ready);
        Ok(())
    }

    #[test]
    fn resetting_the_official_game_keeps_its_worlds() -> Result {
        let temp = TempFolder::new("launcher-reset");
        let launcher = launcher(&temp.0);
        for file in ["saves/a/level.dat", "options.txt"] {
            files::write(&temp.0.join("games/veyra").join(file), b"")?;
        }
        launcher.act(Action::SetMemory {
            id: OFFICIAL_ID.into(),
            memory_gb: 200,
        })?;
        assert_eq!(launcher.game(OFFICIAL_ID)?.memory_gb, 64);
        launcher.act(Action::Reset {
            delete_worlds: false,
        })?;
        let mut fresh = official::game(4);
        fresh.declined = true;
        assert_eq!(launcher.game(OFFICIAL_ID)?, fresh);
        assert!(!temp.0.join("games/veyra/options.txt").exists());
        assert_eq!(launcher.contents(OFFICIAL_ID)?.worlds.len(), 1);
        launcher.act(Action::Reset {
            delete_worlds: true,
        })?;
        assert_eq!(launcher.contents(OFFICIAL_ID)?.worlds.len(), 0);
        Ok(())
    }

    #[test]
    fn a_broken_library_is_set_aside() -> Result {
        let temp = TempFolder::new("launcher-broken");
        files::write(&temp.0.join("library.json"), b"nope")?;
        assert_eq!(ids(&launcher(&temp.0)), [OFFICIAL_ID]);
        assert!(temp.0.join("library.broken.json").exists());
        Ok(())
    }

    #[test]
    fn accounts_are_remembered_and_offline_ones_need_a_premium_one() -> Result {
        let temp = TempFolder::new("launcher-accounts");
        let offline = || Action::AddOffline {
            name: " Steve ".into(),
        };
        assert_eq!(
            launcher(&temp.0).act(offline()).map_err(|e| e.code()),
            Err("needsPremium")
        );
        let alex = Account {
            id: "1".into(),
            name: "Alex".into(),
            kind: AccountKind::Premium,
            face: None,
        };
        let saved = SavedAccounts {
            list: vec![alex],
            active: None,
        };
        files::write_json(&temp.0.join("accounts.json"), &saved)?;
        launcher(&temp.0).act(offline())?;
        let launcher = launcher(&temp.0);
        assert!(launcher.player()? == Player::offline("Steve"));
        launcher.act(Action::SelectAccount { id: "1".into() })?;
        // Its sign-in was never saved here.
        assert_eq!(
            launcher.player().map(|_| ()).map_err(|e| e.code()),
            Err("signIn")
        );
        Ok(())
    }

    #[test]
    fn veyra_is_installed_by_itself_until_the_player_says_no() -> Result {
        let temp = TempFolder::new("launcher-preinstall");
        let first = launcher(&temp.0);
        // While updating nothing starts, so trying to install is seen without downloading anything.
        let tries = |launcher: &Arc<Launcher>| -> Result<bool> {
            launcher.offer_update(Some("9.0.0".into()))?;
            launcher.begin_update()?;
            let tried = launcher.preinstall().map_err(|e| e.code());
            launcher.end_update()?;
            Ok(tried == Err("updating"))
        };
        assert!(tries(&first)?);
        // Without internet it is tried again the next time.
        first.finish(OFFICIAL_ID, Err(Error::Busy))?;
        assert!(tries(&launcher(&temp.0))?);
        first.finish(OFFICIAL_ID, Err(Error::Cancelled))?;
        assert_eq!(ids(&first), [OFFICIAL_ID]);
        let later = launcher(&temp.0);
        assert!(!tries(&later)?);
        // Nor is it when it is already there.
        later.change(|data| {
            let game = data.state.games.get_mut(OFFICIAL_ID)?;
            (game.installed, game.declined) = (true, false);
            Ok(())
        })?;
        assert!(!tries(&launcher(&temp.0))?);
        Ok(())
    }

    #[test]
    fn horizon_accounts_need_horizon() -> Result {
        let temp = TempFolder::new("launcher-horizon-accounts");
        let launcher = launcher(&temp.0);
        launcher.act(Action::LookAtHorizon)?;
        assert!(launcher.state().horizon_accounts.is_none());
        let id = || "a1".to_owned();
        for action in [
            Action::AddHorizonAccount,
            Action::SelectHorizonAccount { id: id() },
            Action::RemoveHorizonAccount { id: id() },
        ] {
            assert!(launcher.act(action).is_err());
        }
        assert_eq!(launcher.game(horizon::ID)?.status, Status::New);
        Ok(())
    }

    fn update(launcher: &Launcher) -> Option<(String, bool, Option<u8>)> {
        let update = launcher.state().update;
        update.map(|u| (u.version, u.installing, u.percent))
    }

    #[test]
    fn an_update_is_offered_and_installed_once() -> Result {
        let temp = TempFolder::new("launcher-update");
        let launcher = launcher(&temp.0);
        assert!(launcher.begin_update().is_err());
        launcher.offer_update(Some("9.0.0".into()))?;
        assert_eq!(update(&launcher), Some(("9.0.0".into(), false, None)));
        launcher.begin_update()?;
        assert!(launcher.begin_update().is_err());
        launcher.update_progress(40)?;
        // A check that ends meanwhile changes nothing.
        launcher.offer_update(None)?;
        assert_eq!(update(&launcher), Some(("9.0.0".into(), true, Some(40))));
        // If it fails, it is still on offer.
        launcher.end_update()?;
        assert_eq!(update(&launcher), Some(("9.0.0".into(), false, None)));
        launcher.offer_update(None)?;
        assert_eq!(update(&launcher), None);
        Ok(())
    }

    #[test]
    fn an_update_waits_for_the_games() -> Result {
        let temp = TempFolder::new("launcher-update-busy");
        let launcher = with_pack(&temp.0)?;
        launcher.offer_update(Some("9.0.0".into()))?;
        for status in [
            Status::Running,
            Status::Busy,
            Status::Installing(Progress::default()),
        ] {
            launcher.data().state.games.get_mut("pack")?.status = status;
            let refused = launcher.begin_update().map_err(|e| e.code());
            assert_eq!(refused, Err("gamesBusy"));
        }
        assert_eq!(update(&launcher), Some(("9.0.0".into(), false, None)));
        Ok(())
    }

    #[test]
    fn games_wait_for_the_update() -> Result {
        let temp = TempFolder::new("launcher-updating");
        let launcher = with_pack(&temp.0)?;
        launcher.offer_update(Some("9.0.0".into()))?;
        launcher.begin_update()?;
        let id = || "pack".to_owned();
        for action in [
            Action::Install {
                project: String::new(),
            },
            Action::Prepare { id: id() },
            Action::Duplicate { id: id() },
            Action::Remove {
                id: id(),
                delete_worlds: true,
            },
        ] {
            assert_eq!(launcher.act(action).map_err(|e| e.code()), Err("updating"));
        }
        assert_eq!(ids(&launcher), [OFFICIAL_ID, "pack"]);
        assert!(temp.0.join("games/pack/saves/a/level.dat").exists());
        launcher.end_update()?;
        launcher.act(Action::Duplicate { id: id() })
    }
}
