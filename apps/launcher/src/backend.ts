// SPDX-License-Identifier: GPL-3.0-only
// The only door to Rust, which holds the games and settings. These types mirror `launcher-core` and `launcher.rs`.
import { invoke } from '@tauri-apps/api/core';
import { listen } from '@tauri-apps/api/event';
import { useSyncExternalStore } from 'react';

export type Source = 'official' | 'mojang' | 'modrinth' | 'curseforge';
export type SourceFilter = 'all' | 'modrinth' | 'curseforge';

export interface Entry {
  id: string;
  name: string;
  source: Source;
  version: string;
  cover: string | null;
}

export type Status =
  | { kind: 'ready' }
  | { kind: 'running' }
  | { kind: 'installing'; percent: number }
  | { kind: 'failed'; percent: number };

export interface Game extends Entry {
  mods: { id: string; name: string; version: string; enabled: boolean; update: string | null }[];
  worlds: { name: string; lastPlayed: string }[];
  memoryGb: number;
  notifyUpdates: boolean;
  status: Status;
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
}

export interface Results {
  kind: 'browse' | 'matches' | 'link';
  mine: string[];
  found: (Entry & { installed: boolean })[];
}

export type Action =
  | { type: 'install'; pack: string }
  | { type: 'retry' | 'play' | 'stop' | 'duplicate' | 'updateMods'; id: string }
  | { type: 'remove'; id: string; deleteWorlds: boolean }
  | { type: 'reset'; deleteWorlds: boolean }
  | { type: 'setVersion'; id: string; version: string }
  | { type: 'setMemory'; id: string; memoryGb: number }
  | { type: 'setNotifyUpdates'; id: string; notify: boolean }
  | { type: 'toggleMod'; id: string; modId: string }
  | { type: 'addPremium' }
  | { type: 'addOffline'; name: string }
  | { type: 'selectAccount' | 'removeAccount'; id: string };

/** Why Rust refused an action. */
export type ActionError = 'needsPremium' | 'invalidName' | 'nameTaken' | 'failed';

export interface AppInfo {
  versions: string[];
  appVersion: string;
}

let current: State | undefined;
const watchers = new Set<() => void>();

/** Loads the first state and follows every later one. Call it once, before drawing. */
export async function connect(): Promise<AppInfo> {
  await listen<State>('state', ({ payload }) => {
    current = payload;
    watchers.forEach((notify) => notify());
  });
  const { state, ...info } = await invoke<AppInfo & { state: State }>('start');
  current ??= state;
  return info;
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

/** Rejects with an `ActionError`. */
export const act = (action: Action) => invoke<void>('act', { action });
export const saveSettings = (settings: Settings) => invoke<void>('save_settings', { settings });
export const find = (query: string, source: SourceFilter) => invoke<Results>('find', { query, source });
