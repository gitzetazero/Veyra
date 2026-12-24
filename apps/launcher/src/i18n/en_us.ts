// SPDX-License-Identifier: GPL-3.0-only
// English (en_us): the source of every launcher string. Other languages may leave keys out; they fall back to this.

export const en_us = {
  'nav.games': 'Your games',
  'window.minimize': 'Minimize',
  'window.close': 'Close',
  'common.cancel': 'Cancel',
  'common.deleteWorlds': 'Also delete my worlds',

  'search.placeholder': 'Search or paste a Modrinth link',
  'search.close': 'Close search',
  'search.openFile': 'Open file',
  'search.browse': 'Modpacks',
  'search.matches': 'On Modrinth',
  'search.link': 'From your link',
  'search.empty': 'No results. Try another name or paste the link to the modpack.',
  'search.loading': 'Searching…',

  'install.action': 'Install',
  'install.actionFor': 'Install {name}',
  'install.done': 'Installed',
  'install.preparing': 'Preparing…',
  'install.progress': 'Installing, {percent}%',
  'install.retry': 'Try again',
  'install.cancel': 'Cancel installation',

  'game.play': 'Play',
  'game.stop': 'Close game',
  'game.running': 'Running',
  'game.notInstalled': 'Not installed',
  'game.official': 'Official version',
  'game.version': 'Minecraft version',

  'tab.mods': 'Mods',
  'tab.worlds': 'Worlds',
  'tab.options': 'Options',

  'mods.empty': 'No mods yet.',
  'mods.update': '{version} available',
  'mods.updateOne': 'Update 1 mod',
  'mods.updateMany': 'Update {count} mods',
  'mods.add': 'Add mod',
  'mods.addAction': 'Add',
  'mods.adding': 'Adding…',
  'mods.added': 'Added',
  'mods.search': 'Search mods for this game',
  'mods.back': 'Back to the mods',
  'mods.updated': 'Mods updated.',

  'worlds.empty': 'No worlds yet.',
  'worlds.lastPlayed': 'Last played {date}',
  'worlds.enter': 'Enter',

  'options.memory': 'Memory',
  'options.folder': 'Game folder',
  'options.open': 'Open',
  'options.duplicate': 'Duplicate game',
  'options.duplicateAction': 'Duplicate',
  'options.duplicated': 'Added a copy of {name}.',

  'remove.option': 'Remove game',
  'remove.help': 'You choose what happens to your worlds',
  'remove.title': 'Remove {name}?',
  'remove.body':
    'This deletes the game and its mods. Your worlds are moved to the kept-worlds folder, inside Veyra’s, unless you tick the box.',
  'remove.confirm': 'Remove',
  'remove.done': '{name} was removed.',

  'reset.option': 'Reset VEYRA',
  'reset.help': 'Goes back to how it was when installed',
  'reset.title': 'Reset VEYRA?',
  'reset.body':
    'Game files and settings go back to how VEYRA ships them. Your worlds are kept unless you tick the box.',
  'reset.confirm': 'Reset',
  'reset.done': 'VEYRA was reset.',

  'horizon.summary': 'Minecraft rewritten in Rust',
  'horizon.about':
    'Minecraft rewritten from scratch in Rust. It is another game, not a mod: it opens your worlds and joins normal servers, has its own mods and, according to its authors, starts sooner and runs more smoothly.',
  'horizon.needs':
    'It needs a Premium account. The first time, it asks you to sign in again because Horizon has its own sign-in. It takes up about 2 GB.',
  'horizon.by': 'Made by the Horizon Team, open source (LGPL-3.0). It is not part of Veyra or Mojang.',
  'horizon.website': 'Visit playhorizon.dev',
  'horizon.page': 'Horizon website',
  'horizon.signIn': 'Sign in to Horizon',
  'horizon.signInHelp':
    'Horizon has its own sign-in, and only asks once. Use the page that has opened. If it asks for a code, type this one:',

  'settings.title': 'Settings',
  'settings.language': 'Language',
  'settings.languageHelp': 'Also used inside the game',
  'settings.memory': 'Memory for new games',
  'settings.hide': 'Hide Veyra while playing',
  'settings.folder': 'Veyra folder',
  'settings.folderHelp': 'Your games and the worlds you kept',
  'settings.about': 'Veyra {version}. Open source, GPL-3.0.',

  'account.title': 'Accounts',
  'account.signIn': 'Sign in',
  'account.premium': 'Premium',
  'account.offline': 'Offline',
  'account.addPremium': 'Add Premium account',
  'account.addOffline': 'Add offline account',
  'account.name': 'Player name',
  'account.add': 'Add',
  'account.remove': 'Remove {name}',
  'account.code': 'Sign in on the page that has opened. If it asks for a code, type this one:',
  'account.copy': 'Copy code',

  'error.failed': 'That did not work. Try again.',
  'error.network': 'Could not connect. Check your internet connection.',
  'error.notFound': 'That does not exist on Modrinth.',
  'error.disk': 'Could not write to the disk. Check that there is free space.',
  'error.corrupt': 'A file arrived damaged. Try again.',
  'error.unsupported': 'Veyra cannot install this yet.',
  'error.process': 'The game closed because of an error.',
  'error.signIn': 'Sign in to play.',
  'error.notOwned': 'That Microsoft account does not own Minecraft.',
  'error.xbox': 'Xbox does not let that account in. Sign in once at xbox.com and try again.',
  'error.vault': 'The system could not save your sign-in.',
  'error.needsPremium': 'Sign in with a Premium account first.',
  'error.invalidName': 'Use 3 to 16 letters, digits or underscores.',
  'error.nameTaken': 'You already have an account with that name.',
} as const;

export type MessageKey = keyof typeof en_us;
export type Messages = Partial<Record<MessageKey, string>>;
