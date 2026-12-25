// SPDX-License-Identifier: GPL-3.0-only
import { useCallback, useEffect, useRef, type ReactNode } from 'react';
import { AccountSwitcher } from '../AccountSwitcher';
import {
  find as search,
  openFile,
  useAnswer,
  type Accounts,
  type Action,
  type Game,
  type Problem,
  type Results,
} from '../backend';
import { useI18n } from '../i18n';
import { CloseIcon, FileIcon, SearchIcon } from '../icons';
import { Cover, Progress, useProgressText, sourceOf, useSourceName, versionsOf } from '../ui';

export interface Find {
  active: boolean;
  query: string;
}
export const NO_SEARCH: Find = { active: false, query: '' };

interface Props {
  games: Game[];
  /** The accounts signed in to Horizon, once they are known. */
  horizonAccounts: Accounts | null;
  /** The names of the ones that are not in VEYRA. */
  missing: string[];
  dispatch: (action: Action) => void;
  find: Find;
  onFind: (find: Find) => void;
  /** Game to give keyboard focus back to after leaving its page. */
  focusId: string | null;
  onOpen: (id: string) => void;
  onFailed: (problem: Problem) => void;
}

export function Library({ games, horizonAccounts, missing, dispatch, find, onFind, focusId, onOpen, onFailed }: Props) {
  const { t } = useI18n();
  const list = useRef<HTMLDivElement>(null);
  const input = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (focusId) list.current?.querySelector<HTMLElement>(`[data-game="${CSS.escape(focusId)}"]`)?.focus();
  }, [focusId]);

  const { active, query } = find;
  // Searches again when a game is added or removed, too: results say what is installed.
  const count = games.length;
  const ask = useCallback(() => search(query), [query, count]);
  const { data: results, problem } = useAnswer(active ? ask : null, query ? 250 : 0);
  const mine = games.filter((g) => results?.mine.includes(g.id));

  const closeSearch = () => {
    onFind(NO_SEARCH);
    input.current?.blur();
  };
  const chooseFile = () =>
    openFile().then((chosen) => {
      if (chosen) closeSearch();
    }, onFailed);

  const gameRow = (game: Game, featured: boolean) => (
    <GameRow
      key={game.id}
      game={game}
      accounts={game.source === 'horizon' ? horizonAccounts : null}
      missing={missing}
      featured={featured}
      dispatch={dispatch}
      onOpen={onOpen}
    />
  );
  const foundRow = (entry: Results['found'][number]) => (
    <li key={entry.id} className="row">
      <div className="row-main">
        <Cover entry={entry} />
        <RowText name={entry.name}>{entry.author || 'Modrinth'}</RowText>
      </div>
      {entry.installed ? (
        <span className="row-state muted">{t('install.done')}</span>
      ) : (
        <button
          className="row-action"
          aria-label={t('install.actionFor', { name: entry.name })}
          onClick={() => {
            dispatch({ type: 'install', project: entry.id });
            closeSearch();
          }}
        >
          {t('install.action')}
        </button>
      )}
    </li>
  );

  return (
    <div className="library">
      <div className="search">
        <SearchIcon />
        <input
          ref={input}
          value={query}
          placeholder={t('search.placeholder')}
          aria-label={t('search.placeholder')}
          autoComplete="off"
          spellCheck={false}
          onFocus={() => onFind({ ...find, active: true })}
          onChange={(e) => onFind({ active: true, query: e.target.value })}
          onKeyDown={(e) => {
            if (e.key === 'Escape') closeSearch();
          }}
        />
        {active && (
          <button className="search-close" aria-label={t('search.close')} onClick={closeSearch}>
            <CloseIcon />
          </button>
        )}
      </div>

      <div className="scroll" ref={list}>
        {active ? (
          <>
            {mine.length > 0 && (
              <>
                <h2 className="list-title">{t('nav.games')}</h2>
                <ul className="rows">{mine.map((g, i) => gameRow(g, i === 0))}</ul>
              </>
            )}
            <div className="list-head">
              <h2 className="list-title">{t(`search.${results?.kind ?? 'browse'}`)}</h2>
              <button className="text-button" onClick={() => void chooseFile()}>
                <FileIcon />
                {t('search.openFile')}
              </button>
            </div>
            {results ? (
              <ul className="rows">{results.found.map(foundRow)}</ul>
            ) : (
              <p className="empty">{problem ? t(`error.${problem}`) : t('search.loading')}</p>
            )}
            {results && mine.length === 0 && results.found.length === 0 && <p className="empty">{t('search.empty')}</p>}
          </>
        ) : (
          <ul className="rows">{games.map((g) => gameRow(g, g.source === 'official'))}</ul>
        )}
      </div>
    </div>
  );
}

interface RowTextProps {
  name: string;
  /** What it is, next to its name. */
  about?: string | null;
  bad?: boolean;
  children: ReactNode;
}

export function RowText({ name, about, bad, children }: RowTextProps) {
  return (
    <span className="row-text">
      <span className="row-title">
        <span className="row-name">{name}</span>
        {about && <span className="muted">{about}</span>}
      </span>
      <span className={bad ? 'bad' : 'muted'}>{children}</span>
    </span>
  );
}

interface GameRowProps {
  game: Game;
  /** Its own accounts, if it does not use VEYRA's. */
  accounts: Accounts | null;
  /** The names of the ones that are not in VEYRA. */
  missing: string[];
  /** Larger row whose main button is always visible. */
  featured: boolean;
  dispatch: (action: Action) => void;
  onOpen: (id: string) => void;
}

function GameRow({ game, accounts, missing, featured, dispatch, onOpen }: GameRowProps) {
  const { t } = useI18n();
  const sourceName = useSourceName();
  const progressText = useProgressText();
  const { id, name, status, problem } = game;
  const idle = status.kind === 'new' || status.kind === 'ready';

  // Who plays takes the place of the second line.
  const switcher = status.kind === 'ready' && !problem ? accounts : null;
  const detail = {
    new: game.source === 'horizon' ? t('horizon.summary') : t('game.notInstalled'),
    ready: [sourceOf(game, sourceName), versionsOf(game)].filter(Boolean).join(', '),
    running: t('game.running'),
    busy: t('install.preparing'),
    installing: progressText(status),
  }[status.kind];

  // Before it is installed, the second line already says it.
  const about = game.source === 'horizon' && (status.kind !== 'new' || problem) ? t('horizon.summary') : null;

  const button = (
    {
      new: [problem ? t('install.retry') : t('install.action'), { type: 'prepare', id }, false],
      ready: [t('game.play'), { type: 'play', id }, true],
      running: [t('game.stop'), { type: 'stop', id }, false],
      busy: null,
      installing: [t('common.cancel'), { type: 'cancel', id }, !featured],
    } satisfies Record<Game['status']['kind'], [string, Action, boolean] | null>
  )[status.kind];

  return (
    <li className={`row${featured ? ' row-featured' : ''}`} data-status={status.kind}>
      <button className="row-main" data-game={id} onClick={() => onOpen(id)}>
        <Cover entry={game} />
        <RowText name={name} about={about} bad={idle && problem !== null}>
          {/* Its place is kept by a space. */}
          {idle && problem ? t(`error.${problem}`) : switcher ? '\u00a0' : detail}
          {status.kind === 'installing' && <Progress percent={status.percent} label={name} />}
        </RowText>
      </button>
      {switcher && (
        <div className="row-account">
          <AccountSwitcher horizon accounts={switcher} missing={missing} />
        </div>
      )}
      {button && (
        <button
          className={featured && idle ? 'play' : `row-action${button[2] ? ' row-action-quiet' : ''}`}
          aria-label={`${button[0]}: ${name}`}
          onClick={() => dispatch(button[1])}
        >
          {button[0]}
        </button>
      )}
    </li>
  );
}
