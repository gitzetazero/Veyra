// SPDX-License-Identifier: GPL-3.0-only
// English (en_us): the source of every launcher string. Other languages may leave keys out; they fall back to this.

export const en_us = {
  'nav.games': 'Your games',
  'window.minimize': 'Minimize',
  'window.close': 'Close',
  'common.cancel': 'Cancel',
  'common.deleteWorlds': 'Also delete my worlds',

  'preview.note': 'Preview with sample games. Nothing is installed or opened yet.',
  'preview.notBuilt': 'This is not built yet.',

  'search.placeholder': 'Search or paste a link',
  'search.close': 'Close search',
  'search.all': 'All',
  'search.openFile': 'Open file',
  'search.browse': 'Modpacks',
  'search.matches': 'On Modrinth and CurseForge',
  'search.link': 'From your link',
  'search.empty': 'No results. Try another name or paste the link to the modpack.',

  'install.action': 'Install',
  'install.actionFor': 'Install {name}',
  'install.done': 'Installed',
  'install.progress': 'Installing, {percent}%',
  'install.failed': 'The download stopped at {percent}%',
  'install.retry': 'Try again',
  'install.cancel': 'Cancel installation',

  'game.play': 'Play',
  'game.stop': 'Close game',
  'game.running': 'Running',
  'game.official': 'Official version',
  'game.version': 'Minecraft version',

  'tab.mods': 'Mods',
  'tab.worlds': 'Worlds',
  'tab.options': 'Options',

  'mods.included': 'VEYRA comes with its mods included.',
  'mods.empty': 'No mods to show.',
  'mods.update': '{version} available',
  'mods.updateOne': 'Update 1 mod',
  'mods.updateMany': 'Update {count} mods',
  'mods.add': 'Add mod',

  'worlds.empty': 'No worlds yet.',
  'worlds.lastPlayed': 'Last played {date}',
  'worlds.enter': 'Enter',

  'options.memory': 'Memory',
  'options.notify': 'Tell me about new versions',
  'options.notifyHelp': 'Nothing is updated without your permission',
  'options.folder': 'Game folder',
  'options.open': 'Open',
  'options.duplicate': 'Duplicate game',
  'options.duplicateAction': 'Duplicate',
  'options.duplicated': 'Added a copy of {name}.',

  'remove.option': 'Remove game',
  'remove.help': 'You choose what happens to your worlds',
  'remove.title': 'Remove {name}?',
  'remove.body': 'This deletes the game and its mods. Your worlds are kept unless you tick the box.',
  'remove.confirm': 'Remove',
  'remove.done': '{name} was removed.',

  'reset.option': 'Reset VEYRA',
  'reset.help': 'Goes back to how it was when installed',
  'reset.title': 'Reset VEYRA?',
  'reset.body': 'Game files and settings go back to how VEYRA ships them. Your worlds are kept unless you tick the box.',
  'reset.confirm': 'Reset',
  'reset.done': 'VEYRA was reset.',

  'settings.title': 'Settings',
  'settings.language': 'Language',
  'settings.languageHelp': 'Also used inside the game',
  'settings.memory': 'Memory for new games',
  'settings.hide': 'Hide Veyra while playing',
  'settings.folder': 'Games folder',
  'settings.change': 'Change',
  'settings.import': 'Import games',
  'settings.importHelp': 'From Prism, MultiMC or ATLauncher',
  'settings.importAction': 'Import',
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

  'error.failed': 'That did not work. Try again.',
  'error.needsPremium': 'Sign in with a Premium account first.',
  'error.invalidName': 'Use 3 to 16 letters, digits or underscores.',
  'error.nameTaken': 'You already have an account with that name.',
} as const;

export type MessageKey = keyof typeof en_us;
export type Messages = Partial<Record<MessageKey, string>>;
