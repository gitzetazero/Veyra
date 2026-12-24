// SPDX-License-Identifier: GPL-3.0-only
import { useCallback, useEffect, useRef, useState } from 'react';
import { ACCOUNTS_MENU, AccountSwitcher } from './AccountSwitcher';
import { act, installUpdate, saveSettings, useLauncherState, type Action, type Problem } from './backend';
import { I18nProvider, useI18n } from './i18n';
import { BackIcon, SettingsIcon, VeyraMark } from './icons';
import { ConfirmDialog } from './screens/ConfirmDialog';
import { GameView } from './screens/GameView';
import { Library, NO_SEARCH } from './screens/Library';
import { Settings } from './screens/Settings';
import { UpdateNotice } from './UpdateNotice';
import { WindowControls } from './WindowControls';

type View = { screen: 'library' } | { screen: 'settings' } | { screen: 'game'; id: string };

export function App() {
  const { settings } = useLauncherState();
  return (
    <I18nProvider chosen={settings.language}>
      <Launcher />
    </I18nProvider>
  );
}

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
    lastOpened.current = id;
    setView({ screen: 'game', id });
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
  const dispatch = useCallback((action: Action) => act(action).catch(failed), [failed]);

  // Games are opened in the launcher's language, so Rust has to know which one the system has.
  useEffect(() => {
    if (!settings.language) saveSettings({ ...settings, language }).catch(failed);
  }, [settings, language, failed]);

  const game = view.screen === 'game' ? games.find((g) => g.id === view.id) : undefined;
  const screen = view.screen === 'game' && !game ? 'library' : view.screen;

  // Horizon has its own accounts. Whose face it is, only VEYRA may know.
  const horizon = game?.source === 'horizon' ? game : undefined;
  const horizonAccounts = horizon && state.horizonAccounts;
  const unknown = horizon?.status.kind === 'ready' && !state.horizonAccounts;
  useEffect(() => {
    if (unknown) void dispatch({ type: 'lookAtHorizon' });
  }, [unknown, dispatch]);
  const face = (id: string) => accounts.list.find((a) => a.id === id)?.face ?? null;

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
          <button className="back" onClick={() => setView({ screen: 'library' })}>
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
            dispatch={dispatch}
            find={find}
            onFind={setFind}
            focusId={lastOpened.current}
            onOpen={openGame}
            onFailed={failed}
          />
        )}
        {game && <GameView key={game.id} game={game} dispatch={dispatch} onFailed={failed} onNotice={setNotice} />}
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

      {horizonAccounts && (
        <footer className="footer">
          <AccountSwitcher
            horizon
            accounts={{ ...horizonAccounts, list: horizonAccounts.list.map((a) => ({ ...a, face: face(a.id) })) }}
            disabled={horizon.status.kind !== 'ready'}
          />
        </footer>
      )}

      {screen === 'library' && (
        <footer className="footer">
          <AccountSwitcher accounts={accounts} code={state.signInCode} problem={state.signInProblem} />
          <button
            className="text-button"
            onClick={() => {
              lastOpened.current = null;
              setView({ screen: 'settings' });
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
