// SPDX-License-Identifier: GPL-3.0-only
import { useEffect, useRef, useState, type FormEvent } from 'react';
import {
  findSkin,
  openSkin,
  wardrobe,
  wear,
  type Change,
  type Look,
  type Problem,
  type Wardrobe as WardrobeData,
} from '../backend';
import { useI18n } from '../i18n';
import { FileIcon, SearchIcon } from '../icons';

interface Props {
  onFailed: (problem: Problem) => void;
  onNotice: (text: string | null) => void;
}

const Body = ({ look }: { look: Look }) => (
  <div className="bodies">
    <img src={look.front} alt="" />
    <img src={look.back} alt="" />
  </div>
);

/** The skin and the cape of the account in use, and the skins of others. */
export function Wardrobe({ onFailed, onNotice }: Props) {
  const { t } = useI18n();
  const [mine, setMine] = useState<WardrobeData | null>(null);
  /** Seen, but not worn yet. */
  const [chosen, setChosen] = useState<Look | null>(null);
  const [name, setName] = useState('');
  const [busy, setBusy] = useState(true);
  const title = useRef<HTMLHeadingElement>(null);

  useEffect(() => {
    title.current?.focus();
    let here = true;
    wardrobe()
      .then((all) => here && setMine(all), (problem: Problem) => here && onFailed(problem))
      .finally(() => here && setBusy(false));
    return () => {
      here = false;
    };
  }, [onFailed]);

  const run = async <T,>(work: Promise<T>, then: (answer: T) => void) => {
    setBusy(true);
    onNotice(null);
    try {
      then(await work);
    } catch (problem) {
      onFailed(problem as Problem);
    }
    setBusy(false);
  };
  const put = (change: Change) =>
    run(wear(change), (all) => {
      setMine(all);
      if (change.type === 'cape') return;
      setChosen(null);
      onNotice(t('skin.done'));
    });
  const search = (event: FormEvent) => {
    event.preventDefault();
    if (name.trim() && !busy) void run(findSkin(name), setChosen);
  };

  const shown = chosen ?? mine?.skin;
  return (
    <div className="settings">
      <h1 ref={title} tabIndex={-1} className="settings-title">
        {t('skin.title')}
      </h1>
      <form className="search" role="search" onSubmit={search}>
        <SearchIcon />
        <input
          value={name}
          maxLength={25}
          placeholder={t('skin.search')}
          aria-label={t('skin.search')}
          autoComplete="off"
          spellCheck={false}
          onChange={(e) => setName(e.target.value)}
        />
      </form>
      <div className="scroll" aria-busy={busy}>
        <div className="wearing">
          {shown ? <Body look={shown} /> : <div className="bodies" />}
          <div className="wearing-text">
            <strong>{chosen ? (chosen.player ?? t('skin.kept')) : t('skin.mine')}</strong>
            {chosen ? (
              <>
                <button
                  className="play"
                  disabled={busy}
                  onClick={() =>
                    void put(
                      chosen.player ? { type: 'player', name: chosen.player } : { type: 'kept', id: chosen.id },
                    )
                  }
                >
                  {t('skin.wear')}
                </button>
                <button className="text-button" onClick={() => setChosen(null)}>
                  {t('skin.back')}
                </button>
              </>
            ) : (
              <>
                <span className="muted">{t(mine || busy ? 'skin.help' : 'skin.offline')}</span>
                <button
                  className="text-button"
                  disabled={busy || !mine}
                  onClick={() =>
                    void run(openSkin(), (all) => {
                      if (all) setMine(all);
                      if (all) onNotice(t('skin.done'));
                    })
                  }
                >
                  <FileIcon />
                  {t('skin.file')}
                </button>
              </>
            )}
          </div>
        </div>

        {mine && (
          <>
            <h2 className="list-title">{t('skin.capes')}</h2>
            {mine.capes.length === 0 ? (
              <p className="note">{t('skin.noCapes')}</p>
            ) : (
              <div className="clothes">
                <button
                  className="cloth"
                  aria-pressed={mine.capes.every((cape) => !cape.worn)}
                  disabled={busy}
                  onClick={() => void put({ type: 'cape', id: null })}
                >
                  <span className="cape cape-none" />
                  {t('skin.noCape')}
                </button>
                {mine.capes.map((cape) => (
                  <button
                    key={cape.id}
                    className="cloth"
                    aria-pressed={cape.worn}
                    disabled={busy}
                    onClick={() => void put({ type: 'cape', id: cape.id })}
                  >
                    <img className="cape" src={cape.picture} alt="" />
                    {cape.name}
                  </button>
                ))}
              </div>
            )}
            <h2 className="list-title">{t('skin.before')}</h2>
            <div className="clothes">
              {mine.kept.map((look, index) => (
                <button
                  key={look.id}
                  className="cloth"
                  aria-label={t('skin.number', { number: index + 1 })}
                  aria-pressed={look.id === mine.skin?.id}
                  onClick={() => setChosen(look.id === mine.skin?.id ? null : look)}
                >
                  <img className="body" src={look.front} alt="" />
                </button>
              ))}
            </div>
          </>
        )}
      </div>
    </div>
  );
}
