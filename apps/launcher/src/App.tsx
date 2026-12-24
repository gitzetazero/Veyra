// SPDX-License-Identifier: GPL-3.0-only
import { useCallback, useEffect, useRef, useState } from 'react';
import { AccountSwitcher } from './AccountSwitcher';
import { act, saveSettings, useLauncherState, type Action, type AppInfo } from './backend';
import { I18nProvider, useI18n } from './i18n';
import { BackIcon, SettingsIcon, VeyraMark } from './icons';
import { GameView } from './screens/GameView';
import { Library, NO_SEARCH } from './screens/Library';
import { Settings } from './screens/Settings';
import { WindowControls } from './WindowControls';

type View = { screen: 'library' } | { screen: 'settings' } | { screen: 'game'; id: string };

export function App({ info }: { info: AppInfo }) {
  const { settings } = useLauncherState();
  return (
    <I18nProvider chosen={settings.language}>
      <Launcher info={info} />
    </I18nProvider>
  );
}

function Launcher({ info }: { info: AppInfo }) {
  const { t } = useI18n();
  const { games, accounts, settings } = useLauncherState();
  const [view, setView] = useState<View>({ screen: 'library' });
  const [find, setFind] = useState(NO_SEARCH);
  const [notice, setNotice] = useState<string | null>(null);
  const lastOpened = useRef<string | null>(null);

  // A notice gives way to the permanent preview note after a few seconds.
  useEffect(() => {
    if (!notice) return;
    const timer = setTimeout(() => setNotice(null), 5000);
    return () => clearTimeout(timer);
  }, [notice]);

  const openGame = useCallback((id: string) => {
    lastOpened.current = id;
    setView({ screen: 'game', id });
  }, []);
  const notBuilt = useCallback(() => setNotice(t('preview.notBuilt')), [t]);
  const failed = useCallback(
    (err: unknown) => {
      console.error(err);
      setNotice(t('error.failed'));
    },
    [t],
  );
  const dispatch = useCallback((action: Action) => void act(action).catch(failed), [failed]);

  const game = view.screen === 'game' ? games.find((g) => g.id === view.id) : undefined;
  const screen = view.screen === 'game' && !game ? 'library' : view.screen;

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
            onNotBuilt={notBuilt}
          />
        )}
        {game && (
          <GameView
            key={game.id}
            game={game}
            versions={info.versions}
            dispatch={dispatch}
            onNotBuilt={notBuilt}
            onNotice={setNotice}
          />
        )}
        {screen === 'settings' && (
          <Settings
            settings={settings}
            onChange={(changed) => void saveSettings(changed).catch(failed)}
            appVersion={info.appVersion}
            onNotBuilt={notBuilt}
          />
        )}
      </main>

      <p className="note" role="status">
        {notice ?? t('preview.note')}
      </p>

      {screen === 'library' && (
        <footer className="footer">
          <AccountSwitcher accounts={accounts} />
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
