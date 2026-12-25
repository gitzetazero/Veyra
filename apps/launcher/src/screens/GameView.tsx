// SPDX-License-Identifier: GPL-3.0-only
import { useCallback, useEffect, useRef, useState } from 'react';
import {
  act,
  contents as askContents,
  findMods,
  modUpdates,
  openFolder,
  useAnswer,
  versions as askVersions,
  type Action,
  type Contents,
  type Game,
  type Problem,
} from '../backend';
import { useI18n } from '../i18n';
import { CloseIcon, PlusIcon, SearchIcon } from '../icons';
import { transition } from '../transition';
import { Cover, MemorySelect, Option, Progress, Switch, useProgressText, sourceOf, useSourceName, versionsOf } from '../ui';
import { ConfirmDialog } from './ConfirmDialog';
import { RowText } from './Library';

type Tab = 'mods' | 'worlds' | 'options';

interface Props {
  game: Game;
  dispatch: (action: Action) => Promise<void>;
  onFailed: (problem: Problem) => void;
  onNotice: (text: string) => void;
}

const LOADER_NAMES: Record<string, string> = {
  fabric: 'Fabric',
  quilt: 'Quilt',
  forge: 'Forge',
  neoforge: 'NeoForge',
};

export function GameView({ game, dispatch, onFailed, onNotice }: Props) {
  const { t } = useI18n();
  const sourceName = useSourceName();
  const title = useRef<HTMLHeadingElement>(null);
  const picksVersion = game.source === 'mojang';
  const horizon = game.source === 'horizon';
  // They are always on the list.
  const fixed = horizon || game.source === 'official';
  const tabs: Tab[] = game.loader ? ['mods', 'worlds', 'options'] : ['worlds', 'options'];
  const [chosen, setTab] = useState<Tab>('mods');
  const tab = tabs.includes(chosen) ? chosen : 'worlds';

  useEffect(() => title.current?.focus(), []);

  const { data: versions } = useAnswer(picksVersion ? askVersions : null);
  // Its folder changes while it runs or is being changed.
  const { id, installed } = game;
  const settled = game.status.kind === 'ready';
  const ask = useCallback(() => askContents(id), [id, settled]);
  const { data: contents, reload } = useAnswer(installed ? ask : null);

  const about = [
    sourceOf(game, sourceName),
    !picksVersion && game.minecraft && `Minecraft ${versionsOf(game)}`,
    game.loader && LOADER_NAMES[game.loader.kind],
  ];

  return (
    <div className="game">
      <div className="game-head">
        <Cover entry={game} />
        <div className="game-title">
          <h1 ref={title} tabIndex={-1}>
            {game.name}
          </h1>
          <span className="muted">{about.filter(Boolean).join(', ')}</span>
        </div>
      </div>

      <MainButton game={game} dispatch={dispatch} />

      {/* A game that could not be installed has no options yet, where this is otherwise. */}
      {!installed && game.status.kind === 'new' && !fixed && (
        <button
          className="row-action game-remove"
          onClick={() => void dispatch({ type: 'remove', id, deleteWorlds: false })}
        >
          {t('remove.confirm')}
        </button>
      )}

      {horizon && !installed && <AboutHorizon dispatch={dispatch} />}

      {picksVersion && game.minecraft && (
        <select
          className="version"
          aria-label={t('game.version')}
          value={game.minecraft}
          disabled={!versions || (game.status.kind !== 'ready' && game.status.kind !== 'new')}
          onChange={(e) => void dispatch({ type: 'setVersion', id, version: e.target.value })}
        >
          {(versions ?? [game.minecraft]).map((v) => (
            <option key={v} value={v}>
              Minecraft {v}
            </option>
          ))}
        </select>
      )}

      {installed && (
        <>
          <nav className="tabs" aria-label={game.name}>
            {tabs.map((name) => (
              <button
                key={name}
                className="tab"
                aria-current={tab === name ? 'page' : undefined}
                onClick={() => transition('tab', () => setTab(name))}
              >
                {t(`tab.${name}`)}
              </button>
            ))}
          </nav>
          {tab === 'mods' && contents && (
            <Mods game={game} contents={contents} reload={reload} dispatch={dispatch} onNotice={onNotice} />
          )}
          {tab === 'worlds' && contents && <Worlds game={game} contents={contents} dispatch={dispatch} />}
          {tab === 'options' && <Options game={game} dispatch={dispatch} onFailed={onFailed} onNotice={onNotice} />}
        </>
      )}
    </div>
  );
}

function AboutHorizon({ dispatch }: Pick<Props, 'dispatch'>) {
  const { t } = useI18n();
  return (
    <div className="about">
      <p>{t('horizon.about')}</p>
      <p>{t('horizon.needs')}</p>
      <p className="muted">{t('horizon.by')}</p>
      <button className="row-action" onClick={() => void dispatch({ type: 'openWebsite' })}>
        {t('horizon.website')}
      </button>
    </div>
  );
}

function MainButton({ game: { id, status, problem }, dispatch }: Pick<Props, 'game' | 'dispatch'>) {
  const { t } = useI18n();
  const progressText = useProgressText();
  if (status.kind === 'installing' || status.kind === 'busy') {
    const percent = status.kind === 'installing' ? status.percent : null;
    return (
      <div className="download">
        <p>{progressText(status)}</p>
        <Progress percent={percent} label={progressText(status)} />
        {status.kind === 'installing' && (
          <div className="download-actions">
            <button className="row-action" onClick={() => void dispatch({ type: 'cancel', id })}>
              {t('common.cancel')}
            </button>
          </div>
        )}
      </div>
    );
  }
  const [label, action] = (
    {
      new: [problem ? t('install.retry') : t('install.action'), { type: 'prepare', id }],
      ready: [t('game.play'), { type: 'play', id }],
      running: [t('game.stop'), { type: 'stop', id }],
    } satisfies Record<typeof status.kind, [string, Action]>
  )[status.kind];
  return (
    <>
      <button className="play play-wide" onClick={() => void dispatch(action)}>
        {label}
      </button>
      {problem && status.kind !== 'running' && <p className="game-problem bad">{t(`error.${problem}`)}</p>}
    </>
  );
}

interface ModsProps extends Pick<Props, 'game' | 'dispatch' | 'onNotice'> {
  contents: Contents;
  reload: () => void;
}

function Mods({ game, contents, reload, dispatch, onNotice }: ModsProps) {
  const { t } = useI18n();
  const [adding, setAdding] = useState(false);
  const { id, status } = game;
  const idle = status.kind === 'ready';
  // VEYRA's own mods are updated with the launcher.
  const changeable = game.source !== 'official';
  const ask = useCallback(() => modUpdates(id), [id, contents]);
  const { data: updates } = useAnswer(changeable && idle ? ask : null);
  const count = Object.keys(updates ?? {}).length;

  // Others may change with it, and they may be out of sight.
  const toggle = async (file: string, enabled: boolean) => {
    await dispatch({ type: 'toggleMod', id, file });
    reload();
    const now = await askContents(id).catch(() => null);
    const before = new Map(contents.mods.map((m) => [m.file, m.enabled]));
    const others = now?.mods.filter((m) => m.file !== file && before.has(m.file) && before.get(m.file) !== m.enabled);
    if (others?.length) {
      onNotice(t(enabled ? 'mods.alsoOn' : 'mods.alsoOff', { names: others.map((m) => m.name).join(', ') }));
    }
  };

  if (adding) return <AddMod game={game} dispatch={dispatch} onClose={() => setAdding(false)} />;
  return (
    <>
      <div className="scroll">
        {contents.mods.length === 0 ? (
          <p className="empty">{t('mods.empty')}</p>
        ) : (
          <ul>
            {contents.mods.map((m) => {
              const update = updates?.[m.file];
              return (
                <li key={m.file} className="mod">
                  <span className="mod-name">{m.name}</span>
                  <span className="mod-version muted">
                    {update ? t('mods.update', { version: update }) : m.version}
                  </span>
                  <Switch
                    label={m.name}
                    checked={m.enabled}
                    disabled={!idle}
                    onChange={(enabled) => void toggle(m.file, enabled)}
                  />
                </li>
              );
            })}
          </ul>
        )}
      </div>
      {changeable && (
        <div className="mod-actions">
          {count > 0 && (
            <button
              className="text-button"
              onClick={() => void dispatch({ type: 'updateMods', id }).then(() => onNotice(t('mods.updated')))}
            >
              {count === 1 ? t('mods.updateOne') : t('mods.updateMany', { count })}
            </button>
          )}
          <button className="text-button mod-add" disabled={!idle} onClick={() => setAdding(true)}>
            <PlusIcon />
            {t('mods.add')}
          </button>
        </div>
      )}
    </>
  );
}

function AddMod({ game: { id, status }, onClose }: Pick<Props, 'game' | 'dispatch'> & { onClose: () => void }) {
  const { t } = useI18n();
  const [query, setQuery] = useState('');
  const [added, setAdded] = useState<Record<string, 'adding' | 'added' | Problem>>({});
  const ask = useCallback(() => findMods(id, query), [id, query]);
  const { data: found, problem } = useAnswer(ask, query ? 250 : 0);

  const add = async (project: string) => {
    const mark = (state: 'adding' | 'added' | Problem) => setAdded((all) => ({ ...all, [project]: state }));
    mark('adding');
    await act({ type: 'addMod', id, project }).then(() => mark('added'), mark);
  };

  return (
    <>
      <div className="search mod-search">
        <SearchIcon />
        <input
          autoFocus
          value={query}
          placeholder={t('mods.search')}
          aria-label={t('mods.search')}
          autoComplete="off"
          spellCheck={false}
          onChange={(e) => setQuery(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Escape') onClose();
          }}
        />
        <button className="search-close" aria-label={t('mods.back')} onClick={onClose}>
          <CloseIcon />
        </button>
      </div>
      <div className="scroll">
        {!found && <p className="empty">{problem ? t(`error.${problem}`) : t('search.loading')}</p>}
        {found?.length === 0 && <p className="empty">{t('search.empty')}</p>}
        <ul className="rows">
          {found?.map((entry) => {
            const state = added[entry.id];
            const failed = state && state !== 'adding' && state !== 'added' ? state : null;
            return (
              <li key={entry.id} className="row">
                <div className="row-main">
                  <Cover entry={entry} />
                  <RowText name={entry.name} bad={failed !== null}>
                    {failed ? t(`error.${failed}`) : entry.author}
                  </RowText>
                </div>
                {state === 'adding' || state === 'added' ? (
                  <span className="row-state muted">{t(`mods.${state}`)}</span>
                ) : (
                  <button
                    className="row-action"
                    aria-label={`${t('mods.addAction')}: ${entry.name}`}
                    disabled={status.kind !== 'ready'}
                    onClick={() => void add(entry.id)}
                  >
                    {t('mods.addAction')}
                  </button>
                )}
              </li>
            );
          })}
        </ul>
      </div>
    </>
  );
}

function Worlds({ game, contents, dispatch }: Pick<Props, 'game' | 'dispatch'> & { contents: Contents }) {
  const { t, language } = useI18n();
  const date = new Intl.DateTimeFormat(language.replace('_', '-'), { dateStyle: 'medium' });
  if (contents.worlds.length === 0) return <p className="empty">{t('worlds.empty')}</p>;
  return (
    <div className="scroll">
      {contents.worlds.map((w) => (
        <Option
          key={w.folder}
          title={w.name}
          help={t('worlds.lastPlayed', { date: date.format(new Date(w.lastPlayed)) })}
        >
          {contents.canEnterWorlds && (
            <button
              className="row-action"
              aria-label={`${t('worlds.enter')}: ${w.name}`}
              disabled={game.status.kind !== 'ready'}
              onClick={() => void dispatch({ type: 'play', id: game.id, world: w.folder })}
            >
              {t('worlds.enter')}
            </button>
          )}
        </Option>
      ))}
    </div>
  );
}

function Options({ game, dispatch, onFailed, onNotice }: Props) {
  const { t } = useI18n();
  const [confirming, setConfirming] = useState(false);
  const [deleteWorlds, setDeleteWorlds] = useState(false);
  const official = game.source === 'official';
  const horizon = game.source === 'horizon';
  const { id, name } = game;
  const idle = game.status.kind === 'ready';

  // Errors have their own notice.
  const run = (action: Action, done: string) => act(action).then(() => onNotice(done), onFailed);

  return (
    <div className="scroll">
      {/* Memory is a setting of Java, which Horizon does not use. */}
      {!horizon && (
        <Option title={t('options.memory')}>
          <MemorySelect
            label={t('options.memory')}
            value={game.memoryGb}
            onChange={(memoryGb) => void dispatch({ type: 'setMemory', id, memoryGb })}
          />
        </Option>
      )}
      <Option title={t('options.folder')}>
        <button className="row-action" onClick={() => void openFolder(id).catch(onFailed)}>
          {t('options.open')}
        </button>
      </Option>
      {horizon && (
        <Option title={t('horizon.page')}>
          <button className="row-action" onClick={() => void dispatch({ type: 'openWebsite' })}>
            {t('options.open')}
          </button>
        </Option>
      )}
      {!official && !horizon && (
        <Option title={t('options.duplicate')}>
          <button
            className="row-action"
            disabled={!idle}
            onClick={() => void run({ type: 'duplicate', id }, t('options.duplicated', { name }))}
          >
            {t('options.duplicateAction')}
          </button>
        </Option>
      )}
      <Option
        title={official ? t('reset.option') : t('remove.option')}
        help={official ? t('reset.help') : t('remove.help')}
      >
        <button className="row-action bad" disabled={!idle} onClick={() => setConfirming(true)}>
          {official ? t('reset.confirm') : t('remove.confirm')}
        </button>
      </Option>

      <ConfirmDialog
        open={confirming}
        danger
        title={official ? t('reset.title') : t('remove.title', { name })}
        confirmLabel={official ? t('reset.confirm') : t('remove.confirm')}
        onClose={() => setConfirming(false)}
        onConfirm={() => {
          setConfirming(false);
          void (official
            ? run({ type: 'reset', deleteWorlds }, t('reset.done'))
            : run({ type: 'remove', id, deleteWorlds }, t('remove.done', { name })));
        }}
      >
        <p>{official ? t('reset.body') : t('remove.body')}</p>
        <label className="check">
          <input type="checkbox" checked={deleteWorlds} onChange={(e) => setDeleteWorlds(e.target.checked)} />
          {t('common.deleteWorlds')}
        </label>
      </ConfirmDialog>
    </div>
  );
}
