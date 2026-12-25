// SPDX-License-Identifier: GPL-3.0-only
import { useCallback, useEffect, useRef, useState } from 'react';
import { ACCOUNTS_MENU, AccountSwitcher } from './AccountSwitcher';
import { act, installUpdate, saveSettings, useLauncherState, type Action, type Problem } from './backend';
import { I18nProvider, useI18n } from './i18n';
import { BackIcon, SettingsIcon, SkinIcon, VeyraMark } from './icons';
import { ConfirmDialog } from './screens/ConfirmDialog';
import { GameView } from './screens/GameView';
import { Library, NO_SEARCH } from './screens/Library';
import { Settings } from './screens/Settings';
import { Wardrobe } from './screens/Wardrobe';
import { transition } from './transition';
import { UpdateNotice } from './UpdateNotice';
import { WindowControls } from './WindowControls';

type View = { screen: 'library' } | { screen: 'settings' } | { screen: 'wardrobe' } | { screen: 'game'; id: string };

export function App() {
  const { settings } = useLauncherState();
  return (
    <I18nProvider chosen={settings.language}>
      <Launcher />
    </I18nProvider>
  );
}

/** Ids of players come with and without dashes. */
const plain = (id: string) => id.replaceAll('-', '').toLowerCase();

function Launcher() {
  const { t, language } = useI18n();
  const state = useLauncherState();
  const { games, accounts, settings } = state;
  const [view, setView] = useState<View>({ screen: 'library' });
  const [find, setFind] = useState(NO_SEARCH);
  const [notice, setNotice] = useState<string | null>(null);
  const lastOpened = useRef<string | null>(null);

  useEffect(() => {
    if (!notice) return;
    const timer = setTimeout(() => setNotice(null), 6000);
    return () => clearTimeout(timer);
  }, [notice]);

  const openGame = useCallback((id: string) => {
    transition(
      'open',
      () => {
        lastOpened.current = id;
        setView({ screen: 'game', id });
      },
      id,
    );
  }, []);
  const failed = useCallback(
    (problem: Problem) => {
      setNotice(t(`error.${problem}`));
      if (problem !== 'signIn') return;
      setView({ screen: 'library' });
      // Once the library, where the accounts are, has been drawn.
      setTimeout(() => document.getElementById(ACCOUNTS_MENU)?.showPopover());
    },
    [t],
  );
  const dress = () => {
    if (accounts.list.find((a) => a.id === accounts.active)?.kind !== 'premium') {
      setNotice(t('skin.needsPremium'));
      return;
    }
    transition('open', () => {
      lastOpened.current = null;
      setNotice(null);
      setView({ screen: 'wardrobe' });
    });
  };
  const dispatch = useCallback((action: Action) => act(action).catch(failed), [failed]);

  // Games are opened in the launcher's language, so Rust has to know which one the system has.
  useEffect(() => {
    if (!settings.language) saveSettings({ ...settings, language }).catch(failed);
  }, [settings, language, failed]);

  const game = view.screen === 'game' ? games.find((g) => g.id === view.id) : undefined;
  const screen = view.screen === 'game' && !game ? 'library' : view.screen;

  // Horizon has its own accounts. Whose face it is, only VEYRA may know.
  const unknown = !state.horizonAccounts && games.some((g) => g.source === 'horizon' && g.status.kind === 'ready');
  useEffect(() => {
    // Nobody asked for it, so if it fails they are only not shown.
    if (unknown) act({ type: 'lookAtHorizon' }).catch(() => undefined);
  }, [unknown]);
  const same = (id: string) => accounts.list.find((a) => plain(a.id) === plain(id));
  const face = (id: string) => same(id)?.face ?? null;
  const missing = (state.horizonAccounts?.list ?? []).filter((a) => !same(a.id));
  const inHorizon = state.horizonAccounts?.list.map((a) => a.id).join() ?? null;
  const before = useRef(inHorizon);
  useEffect(() => {
    // Only for the one that has just signed in: the menu says it about all of them.
    const known = before.current?.split(',');
    const fresh = known && missing.find((a) => !known.includes(a.id));
    if (inHorizon !== null) before.current = inHorizon;
    if (fresh) setNotice(t('horizon.notHere', { name: fresh.name }));
  }, [inHorizon]);
  const horizonAccounts = state.horizonAccounts && {
    ...state.horizonAccounts,
    list: state.horizonAccounts.list.map((a) => ({ ...a, face: face(a.id) })),
  };

  return (
    <div className="app">
      {/* Frameless window: this strip moves it. */}
      <header className="titlebar" data-tauri-drag-region>
        {screen === 'library' ? (
          <span className="brand" data-tauri-drag-region>
            <VeyraMark width={20} height={20} />
            Veyra
          </span>
        ) : (
          <button
            className="back"
            onClick={() => transition('back', () => setView({ screen: 'library' }), game?.id)}
          >
            <BackIcon />
            {t('nav.games')}
          </button>
        )}
        <WindowControls />
      </header>

      <main className="content">
        {screen === 'library' && (
          <Library
            games={games}
            horizonAccounts={horizonAccounts}
            missing={missing.map((a) => a.name)}
            dispatch={dispatch}
            find={find}
            onFind={setFind}
            focusId={lastOpened.current}
            onOpen={openGame}
            onFailed={failed}
          />
        )}
        {game && <GameView key={game.id} game={game} dispatch={dispatch} onFailed={failed} onNotice={setNotice} />}
        {screen === 'wardrobe' && <Wardrobe key={accounts.active} onFailed={failed} onNotice={setNotice} />}
        {screen === 'settings' && (
          <Settings
            settings={settings}
            onChange={(changed) => void saveSettings(changed).catch(failed)}
            onFailed={failed}
            onNotice={setNotice}
          />
        )}
      </main>

      <ConfirmDialog
        open={state.horizonCode !== null}
        title={t('horizon.signIn')}
        confirmLabel={t('account.copy')}
        onConfirm={() => void navigator.clipboard.writeText(state.horizonCode ?? '')}
        onClose={() => {
          // It also closes by itself, once the player has signed in.
          if (state.horizonCode) void dispatch({ type: 'cancel', id: 'horizon' });
        }}
      >
        <p>{t('horizon.signInHelp')}</p>
        <strong className="sign-in-code">{state.horizonCode}</strong>
      </ConfirmDialog>

      <div role="status">{notice && <p className="note">{notice}</p>}</div>

      {state.update && screen !== 'game' && (
        <UpdateNotice
          update={state.update}
          onInstall={() => {
            setNotice(null);
            installUpdate().catch(failed);
          }}
        />
      )}

      {screen === 'library' && (
        <footer className="footer">
          <div className="footer-player">
            <AccountSwitcher accounts={accounts} code={state.signInCode} problem={state.signInProblem} />
            <button className="text-button" onClick={dress}>
              <SkinIcon />
              {t('skin.title')}
            </button>
          </div>
          <button
            className="text-button"
            onClick={() => {
              transition('open', () => {
                lastOpened.current = null;
                setView({ screen: 'settings' });
              });
            }}
          >
            <SettingsIcon />
            {t('settings.title')}
          </button>
        </footer>
      )}
    </div>
  );
}
