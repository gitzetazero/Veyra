// SPDX-License-Identifier: GPL-3.0-only
import { useEffect, useRef, useState } from 'react';
import type { Action, Game } from '../backend';
import { useI18n } from '../i18n';
import { PlusIcon } from '../icons';
import { Cover, MemorySelect, Option, Switch, useSourceName } from '../ui';
import { ConfirmDialog } from './ConfirmDialog';

type Tab = 'mods' | 'worlds' | 'options';

interface Props {
  game: Game;
  versions: string[];
  dispatch: (action: Action) => void;
  onNotBuilt: () => void;
  onNotice: (text: string) => void;
}

export function GameView({ game, versions, dispatch, onNotBuilt, onNotice }: Props) {
  const { t } = useI18n();
  const sourceName = useSourceName();
  const [tab, setTab] = useState<Tab>('mods');
  const title = useRef<HTMLHeadingElement>(null);
  const installed = game.status.kind === 'ready' || game.status.kind === 'running';
  const picksVersion = game.source === 'official' || game.source === 'mojang';

  useEffect(() => title.current?.focus(), []);

  const about = [sourceName(game.source), !picksVersion && game.version && `Minecraft ${game.version}`];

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

      {picksVersion && (
        <select
          className="version"
          aria-label={t('game.version')}
          value={game.version}
          disabled={game.status.kind !== 'ready'}
          onChange={(e) => dispatch({ type: 'setVersion', id: game.id, version: e.target.value })}
        >
          {versions.map((v) => (
            <option key={v} value={v}>
              Minecraft {v}
            </option>
          ))}
        </select>
      )}

      {installed && (
        <>
          <nav className="tabs" aria-label={game.name}>
            {(['mods', 'worlds', 'options'] as const).map((id) => (
              <button
                key={id}
                className="tab"
                aria-current={tab === id ? 'page' : undefined}
                onClick={() => setTab(id)}
              >
                {t(`tab.${id}`)}
              </button>
            ))}
          </nav>
          {tab === 'mods' && <Mods game={game} dispatch={dispatch} onNotBuilt={onNotBuilt} />}
          {tab === 'worlds' && <Worlds game={game} dispatch={dispatch} />}
          {tab === 'options' && <Options game={game} dispatch={dispatch} onNotBuilt={onNotBuilt} onNotice={onNotice} />}
        </>
      )}
    </div>
  );
}

function MainButton({ game: { id, status }, dispatch }: Pick<Props, 'game' | 'dispatch'>) {
  const { t } = useI18n();
  if (status.kind === 'ready' || status.kind === 'running') {
    const playing = status.kind === 'running';
    return (
      <button className="play play-wide" onClick={() => dispatch({ type: playing ? 'stop' : 'play', id })}>
        {playing ? t('game.stop') : t('game.play')}
      </button>
    );
  }
  const failed = status.kind === 'failed';
  const values = { percent: status.percent };
  return (
    <div className="download">
      <p className={failed ? 'bad' : undefined}>
        {failed ? t('install.failed', values) : t('install.progress', values)}
      </p>
      <progress value={status.percent} max={100} aria-label={t('install.progress', values)} />
      <div className="download-actions">
        {failed && (
          <button className="play" onClick={() => dispatch({ type: 'retry', id })}>
            {t('install.retry')}
          </button>
        )}
        <button className="row-action" onClick={() => dispatch({ type: 'remove', id, deleteWorlds: false })}>
          {t('install.cancel')}
        </button>
      </div>
    </div>
  );
}

function Mods({ game, dispatch, onNotBuilt }: Pick<Props, 'game' | 'dispatch' | 'onNotBuilt'>) {
  const { t } = useI18n();
  const updates = game.mods.filter((m) => m.update).length;
  return (
    <>
      <div className="scroll">
        {game.mods.length === 0 ? (
          <p className="empty">{game.source === 'official' ? t('mods.included') : t('mods.empty')}</p>
        ) : (
          <ul>
            {game.mods.map((m) => (
              <li key={m.id} className="mod">
                <span className="mod-name">{m.name}</span>
                <span className="muted">{m.update ? t('mods.update', { version: m.update }) : m.version}</span>
                <Switch
                  label={m.name}
                  checked={m.enabled}
                  onChange={() => dispatch({ type: 'toggleMod', id: game.id, modId: m.id })}
                />
              </li>
            ))}
          </ul>
        )}
      </div>
      {game.source !== 'official' && (
        <div className="mod-actions">
          {updates > 0 && (
            <button className="text-button" onClick={() => dispatch({ type: 'updateMods', id: game.id })}>
              {updates === 1 ? t('mods.updateOne') : t('mods.updateMany', { count: updates })}
            </button>
          )}
          <button className="text-button mod-add" onClick={onNotBuilt}>
            <PlusIcon />
            {t('mods.add')}
          </button>
        </div>
      )}
    </>
  );
}

function Worlds({ game, dispatch }: Pick<Props, 'game' | 'dispatch'>) {
  const { t, language } = useI18n();
  const date = new Intl.DateTimeFormat(language.replace('_', '-'), { dateStyle: 'medium', timeZone: 'UTC' });
  if (game.worlds.length === 0) return <p className="empty">{t('worlds.empty')}</p>;
  return (
    <div className="scroll">
      {game.worlds.map((w) => (
        <Option
          key={w.name}
          title={w.name}
          help={t('worlds.lastPlayed', { date: date.format(new Date(w.lastPlayed)) })}
        >
          <button
            className="row-action"
            aria-label={`${t('worlds.enter')}: ${w.name}`}
            disabled={game.status.kind !== 'ready'}
            onClick={() => dispatch({ type: 'play', id: game.id })}
          >
            {t('worlds.enter')}
          </button>
        </Option>
      ))}
    </div>
  );
}

function Options({ game, dispatch, onNotBuilt, onNotice }: Omit<Props, 'versions'>) {
  const { t } = useI18n();
  const [confirming, setConfirming] = useState(false);
  const [deleteWorlds, setDeleteWorlds] = useState(false);
  const official = game.source === 'official';
  const { id, name } = game;
  const running = game.status.kind === 'running';

  return (
    <div className="scroll">
      <Option title={t('options.memory')}>
        <MemorySelect
          label={t('options.memory')}
          value={game.memoryGb}
          onChange={(memoryGb) => dispatch({ type: 'setMemory', id, memoryGb })}
        />
      </Option>
      <Option title={t('options.notify')} help={t('options.notifyHelp')}>
        <Switch
          label={t('options.notify')}
          checked={game.notifyUpdates}
          onChange={(notify) => dispatch({ type: 'setNotifyUpdates', id, notify })}
        />
      </Option>
      <Option title={t('options.folder')}>
        <button className="row-action" onClick={onNotBuilt}>
          {t('options.open')}
        </button>
      </Option>
      {!official && (
        <Option title={t('options.duplicate')}>
          <button
            className="row-action"
            disabled={running}
            onClick={() => {
              dispatch({ type: 'duplicate', id });
              onNotice(t('options.duplicated', { name }));
            }}
          >
            {t('options.duplicateAction')}
          </button>
        </Option>
      )}
      <Option
        title={official ? t('reset.option') : t('remove.option')}
        help={official ? t('reset.help') : t('remove.help')}
      >
        <button className="row-action bad" disabled={running} onClick={() => setConfirming(true)}>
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
          dispatch(official ? { type: 'reset', deleteWorlds } : { type: 'remove', id, deleteWorlds });
          onNotice(official ? t('reset.done') : t('remove.done', { name }));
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
