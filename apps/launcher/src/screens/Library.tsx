// SPDX-License-Identifier: GPL-3.0-only
import { useEffect, useRef, useState, type ReactNode } from 'react';
import { find as search, type Action, type Game, type Results, type SourceFilter } from '../backend';
import { useI18n } from '../i18n';
import { CloseIcon, FileIcon, SearchIcon } from '../icons';
import { Cover, useSourceName } from '../ui';

export interface Find {
  active: boolean;
  query: string;
  source: SourceFilter;
}
export const NO_SEARCH: Find = { active: false, query: '', source: 'all' };

interface Props {
  games: Game[];
  dispatch: (action: Action) => void;
  find: Find;
  onFind: (find: Find) => void;
  /** Game to give keyboard focus back to after leaving its page. */
  focusId: string | null;
  onOpen: (id: string) => void;
  onNotBuilt: () => void;
}

export function Library({ games, dispatch, find, onFind, focusId, onOpen, onNotBuilt }: Props) {
  const { t } = useI18n();
  const sourceName = useSourceName();
  const list = useRef<HTMLDivElement>(null);
  const input = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (focusId) list.current?.querySelector<HTMLElement>(`[data-game="${CSS.escape(focusId)}"]`)?.focus();
  }, [focusId]);

  const { active, query, source } = find;
  const [results, setResults] = useState<Results | null>(null);
  // Searches again when a game is added or removed, too: results say what is installed.
  useEffect(() => {
    if (!active) return setResults(null);
    let latest = true;
    search(query, source).then((r) => latest && setResults(r), console.error);
    return () => {
      latest = false;
    };
  }, [active, query, source, games.length]);
  const mine = games.filter((g) => results?.mine.includes(g.id));

  const closeSearch = () => {
    onFind(NO_SEARCH);
    input.current?.blur();
  };

  const gameRow = (game: Game, featured: boolean) => (
    <GameRow key={game.id} game={game} featured={featured} dispatch={dispatch} onOpen={onOpen} />
  );
  const foundRow = (entry: Results['found'][number]) => (
    <li key={entry.id} className="row">
      <div className="row-main">
        <Cover entry={entry} />
        <RowText name={entry.name}>{[sourceName(entry.source), entry.version].filter(Boolean).join(', ')}</RowText>
      </div>
      {entry.installed ? (
        <span className="row-state muted">{t('install.done')}</span>
      ) : (
        <button
          className="row-action"
          aria-label={t('install.actionFor', { name: entry.name })}
          onClick={() => {
            dispatch({ type: 'install', pack: results?.kind === 'link' ? query : entry.id });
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
          value={find.query}
          placeholder={t('search.placeholder')}
          aria-label={t('search.placeholder')}
          autoComplete="off"
          spellCheck={false}
          onFocus={() => onFind({ ...find, active: true })}
          onChange={(e) => onFind({ ...find, active: true, query: e.target.value })}
          onKeyDown={(e) => {
            if (e.key === 'Escape') closeSearch();
          }}
        />
        {find.active && (
          <button className="search-close" aria-label={t('search.close')} onClick={closeSearch}>
            <CloseIcon />
          </button>
        )}
      </div>

      {find.active && (
        <div className="sources">
          {(['all', 'modrinth', 'curseforge'] as const).map((s) => (
            <button
              key={s}
              className="source"
              aria-pressed={find.source === s}
              onClick={() => onFind({ ...find, source: s })}
            >
              {s === 'all' ? t('search.all') : sourceName(s)}
            </button>
          ))}
          <button className="text-button sources-file" onClick={onNotBuilt}>
            <FileIcon />
            {t('search.openFile')}
          </button>
        </div>
      )}

      <div className="scroll" ref={list}>
        {find.active ? (
          <>
            {mine.length > 0 && (
              <>
                <h2 className="list-title">{t('nav.games')}</h2>
                <ul className="rows">{mine.map((g, i) => gameRow(g, i === 0))}</ul>
              </>
            )}
            {results && results.found.length > 0 && (
              <>
                <h2 className="list-title">{t(`search.${results.kind}`)}</h2>
                <ul className="rows">{results.found.map(foundRow)}</ul>
              </>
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

function RowText({ name, bad, children }: { name: string; bad?: boolean; children: ReactNode }) {
  return (
    <span className="row-text">
      <span className="row-name">{name}</span>
      <span className={bad ? 'bad' : 'muted'}>{children}</span>
    </span>
  );
}

interface GameRowProps {
  game: Game;
  /** Larger row whose Play button is always visible. */
  featured: boolean;
  dispatch: (action: Action) => void;
  onOpen: (id: string) => void;
}

function GameRow({ game, featured, dispatch, onOpen }: GameRowProps) {
  const { t } = useI18n();
  const sourceName = useSourceName();
  const { id, name, status } = game;

  const detail = {
    ready: [sourceName(game.source), game.version].filter(Boolean).join(', '),
    running: t('game.running'),
    installing: t('install.progress', { percent: 'percent' in status ? status.percent : 0 }),
    failed: t('install.failed', { percent: 'percent' in status ? status.percent : 0 }),
  }[status.kind];

  const [label, action, quiet] = (
    {
      ready: [t('game.play'), { type: 'play', id }, true],
      running: [t('game.stop'), { type: 'stop', id }, false],
      installing: [t('common.cancel'), { type: 'remove', id, deleteWorlds: false }, true],
      failed: [t('install.retry'), { type: 'retry', id }, false],
    } satisfies Record<Game['status']['kind'], [string, Action, boolean]>
  )[status.kind];

  return (
    <li className={`row${featured ? ' row-featured' : ''}`}>
      <button className="row-main" data-game={id} onClick={() => onOpen(id)}>
        <Cover entry={game} />
        <RowText name={name} bad={status.kind === 'failed'}>
          {detail}
          {status.kind === 'installing' && <progress value={status.percent} max={100} aria-label={name} />}
        </RowText>
      </button>
      <button
        className={featured && status.kind === 'ready' ? 'play' : `row-action${quiet ? ' row-action-quiet' : ''}`}
        aria-label={`${label}: ${name}`}
        onClick={() => dispatch(action)}
      >
        {label}
      </button>
    </li>
  );
}
