// SPDX-License-Identifier: GPL-3.0-only
// The only door to Rust, which holds the games and settings. These types mirror `launcher-core`.
import { invoke } from '@tauri-apps/api/core';
import { listen } from '@tauri-apps/api/event';
import { useCallback, useEffect, useState, useSyncExternalStore } from 'react';

export type Source = 'official' | 'mojang' | 'modrinth' | 'horizon';

/** Something found that can be installed. */
export interface Entry {
  id: string;
  name: string;
  source: Source;
  author: string;
  cover: string | null;
}

export type Status =
  | { kind: 'new' }
  | { kind: 'ready' }
  /** Its files are being changed. It takes a moment. */
  | { kind: 'busy' }
  | { kind: 'running' }
  | ({ kind: 'installing' } & Progress);

export interface Progress {
  step: 'checking' | 'downloading' | 'finishing' | 'gettingHorizon' | 'buildingHorizon' | 'signingIn' | 'opening';
  /** Of this step. Null if it cannot be measured. */
  percent: number | null;
  doneMb: number;
  totalMb: number;
}

/** Which message explains a failure. */
export type Problem =
  | 'network'
  | 'notFound'
  | 'disk'
  | 'corrupt'
  | 'unsupported'
  | 'rosetta'
  | 'process'
  | 'signIn'
  | 'notOwned'
  | 'xbox'
  | 'vault'
  | 'keyring'
  | 'needsPremium'
  | 'invalidName'
  | 'nameTaken'
  | 'noPlayer'
  | 'noSkin'
  | 'notSkin'
  | 'tooMany'
  | 'gamesBusy'
  | 'updating'
  | 'failed';

export interface Game {
  id: string;
  name: string;
  source: Source;
  cover: string | null;
  /** Minecraft version. Empty until known. */
  minecraft: string;
  /** The oldest version whose servers it can join, when that is not only its own. */
  serversSince: string | null;
  /** Version of the VEYRA client, which is not the launcher's. */
  client: string | null;
  loader: { kind: string; version: string } | null;
  memoryGb: number;
  installed: boolean;
  status: Status;
  problem: Problem | null;
}

export interface Contents {
  mods: { file: string; name: string; version: string; enabled: boolean }[];
  worlds: { folder: string; name: string; lastPlayed: number }[];
  canEnterWorlds: boolean;
}

export interface Settings {
  language: string | null;
  memoryGb: number;
  hideWhilePlaying: boolean;
}

export interface Account {
  id: string;
  name: string;
  kind: 'premium' | 'offline';
  face: string | null;
}

export interface Accounts {
  list: Account[];
  active: string | null;
  /** Rust refuses offline accounts until there is a Premium one. */
  canAddOffline: boolean;
}

export interface State {
  games: Game[];
  accounts: Accounts;
  settings: Settings;
  /** The code to type on Microsoft's page, while someone is signing in. */
  signInCode: string | null;
  signInProblem: Problem | null;
  /** The same code, when it is Horizon who asks to sign in. */
  horizonCode: string | null;
  /** The accounts signed in to Horizon, which are not VEYRA's. Null until `lookAtHorizon`. */
  horizonAccounts: Accounts | null;
  /** A newer launcher than this one. `percent` is null until the download starts. */
  update: { version: string; installing: boolean; percent: number | null } | null;
}

export interface Results {
  kind: 'browse' | 'matches' | 'link';
  mine: string[];
  found: (Entry & { installed: boolean })[];
}

/** A skin, drawn by Rust. */
export interface Look {
  id: string;
  /** Whose it is, if it has been looked for. */
  player: string | null;
  front: string;
  back: string;
}

export interface Wardrobe {
  skin: Look | null;
  capes: { id: string; name: string; picture: string; worn: boolean }[];
  /** The skins worn before. */
  kept: Look[];
}

export type Change = { type: 'player'; name: string } | { type: 'kept'; id: string } | { type: 'cape'; id: string | null };

export type Action =
  /** An empty `project` is Minecraft on its own. */
  | { type: 'install'; project: string }
  | { type: 'prepare' | 'cancel' | 'stop' | 'duplicate' | 'updateMods'; id: string }
  | { type: 'play'; id: string; world?: string }
  | { type: 'remove'; id: string; deleteWorlds: boolean }
  | { type: 'openWebsite' }
  | { type: 'reset'; deleteWorlds: boolean }
  | { type: 'setVersion'; id: string; version: string }
  | { type: 'setMemory'; id: string; memoryGb: number }
  | { type: 'toggleMod'; id: string; file: string }
  | { type: 'addMod'; id: string; project: string }
  | { type: 'addPremium' | 'cancelPremium' }
  | { type: 'addOffline'; name: string }
  | { type: 'selectAccount' | 'removeAccount'; id: string }
  | { type: 'lookAtHorizon' | 'addHorizonAccount' }
  | { type: 'selectHorizonAccount' | 'removeHorizonAccount'; id: string };

let current: State | undefined;
const watchers = new Set<() => void>();

/** Loads the first state and follows every later one. Call it once, before drawing. */
export async function connect(): Promise<void> {
  await listen<State>('state', ({ payload }) => {
    current = payload;
    watchers.forEach((notify) => notify());
  });
  const state = await invoke<State>('start');
  current ??= state;
}

function watch(notify: () => void) {
  watchers.add(notify);
  return () => void watchers.delete(notify);
}

export function useLauncherState(): State {
  const state = useSyncExternalStore(watch, () => current);
  if (!state) throw new Error('connect() must finish before drawing');
  return state;
}

// All of these reject with a `Problem`.
export const act = (action: Action) => invoke<void>('act', { action });
export const saveSettings = (settings: Settings) => invoke<void>('save_settings', { settings });
export const find = (query: string) => invoke<Results>('find', { query });
export const versions = () => invoke<string[]>('versions');
export const contents = (id: string) => invoke<Contents>('contents', { id });
/** Newer versions by file name. */
export const modUpdates = (id: string) => invoke<Record<string, string>>('mod_updates', { id });
export const findMods = (id: string, query: string) => invoke<Entry[]>('find_mods', { id, query });
/** What the account in use can wear. */
export const wardrobe = () => invoke<Wardrobe>('wardrobe');
export const wear = (change: Change) => invoke<Wardrobe>('wear', { change });
/** The skin of another player. */
export const findSkin = (name: string) => invoke<Look>('find_skin', { name });
/** Lets the player choose the image of a skin, and wears it. Null if they changed their mind. */
export const openSkin = () => invoke<Wardrobe | null>('open_skin');
/** Lets the player choose a modpack file. False if they changed their mind. */
export const openFile = () => invoke<boolean>('open_file');
/** Opens the folder of a game, or the one with everything. */
export const openFolder = (id?: string) => invoke<void>('open_folder', { id });

/** Looks for a newer launcher. If there is one, it is also in the state. */
export const checkUpdate = () => invoke<boolean>('check_update');
/** Closes this launcher and opens the new one. */
export const installUpdate = () => invoke<void>('install_update');

export interface Answer<T> {
  data: T | null;
  problem: Problem | null;
  reload: () => void;
}

/** Asks Rust something, and again when `ask` changes, `wait` milliseconds later. `ask` must be memoised. */
export function useAnswer<T>(ask: (() => Promise<T>) | null, wait = 0): Answer<T> {
  const [data, setData] = useState<T | null>(null);
  const [problem, setProblem] = useState<Problem | null>(null);
  const [round, setRound] = useState(0);
  useEffect(() => {
    if (!ask) {
      setData(null);
      setProblem(null);
      return;
    }
    let latest = true;
    const timer = setTimeout(() => {
      ask().then(
        (answer) => {
          if (!latest) return;
          setData(answer);
          setProblem(null);
        },
        (reason: Problem) => {
          if (!latest) return;
          setData(null);
          setProblem(reason);
        },
      );
    }, wait);
    return () => {
      latest = false;
      clearTimeout(timer);
    };
  }, [ask, wait, round]);
  return { data, problem, reload: useCallback(() => setRound((n) => n + 1), []) };
}
