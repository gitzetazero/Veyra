// SPDX-License-Identifier: GPL-3.0-only
// Small pieces shared by the screens.
import { useEffect, useRef, useState, type ReactNode } from 'react';
import { useI18n } from './i18n';
import { VeyraMark } from './icons';
import { still } from './transition';
import type { Entry, Game, Source, Status } from './backend';

export function Cover({ entry }: { entry: Pick<Entry, 'name' | 'source' | 'cover'> }) {
  // Covers come from the internet, which may not be there.
  const [broken, setBroken] = useState(false);
  if (entry.source === 'horizon') return <img className="cover" src="/horizon.svg" alt="" />;
  if (entry.source === 'mojang') return <img className="cover" src="/block.svg" alt="" />;
  if (entry.cover && !broken) {
    return <img className="cover" src={entry.cover} alt="" loading="lazy" onError={() => setBroken(true)} />;
  }
  return (
    <span className="cover cover-plain" aria-hidden>
      {entry.source === 'official' ? <VeyraMark /> : entry.name.charAt(0).toUpperCase()}
    </span>
  );
}

/** Its Minecraft version, or all the ones whose servers it can join. */
export function versionsOf({ minecraft, serversSince }: Game): string {
  return minecraft && serversSince ? `${serversSince} – ${minecraft}` : minecraft;
}

const SOURCE_NAMES: Record<Exclude<Source, 'official'>, string> = {
  mojang: 'Mojang',
  modrinth: 'Modrinth',
  horizon: 'Horizon Team',
};

export function useSourceName(): (source: Source) => string {
  const { t } = useI18n();
  return (source) => (source === 'official' ? t('game.official') : SOURCE_NAMES[source]);
}

/** Who makes it and, for VEYRA, which version of the client it is. */
export const sourceOf = ({ source, client }: Game, sourceName: (source: Source) => string) =>
  client ? `${sourceName(source)} ${client}` : sourceName(source);

interface SwitchProps {
  label: string;
  checked: boolean;
  disabled?: boolean;
  onChange: (checked: boolean) => void;
}

export function Switch({ label, checked, disabled, onChange }: SwitchProps) {
  return (
    <input
      type="checkbox"
      role="switch"
      className="switch"
      aria-label={label}
      checked={checked}
      disabled={disabled}
      onChange={(e) => onChange(e.target.checked)}
    />
  );
}

export function Option({ title, help, children }: { title: string; help?: string; children: ReactNode }) {
  return (
    <div className="option">
      <div className="option-text">
        <span className="option-title">{title}</span>
        {help && <span className="muted">{help}</span>}
      </div>
      {children}
    </div>
  );
}

const MEMORY_GB = [2, 3, 4, 6, 8, 10, 12, 16];

export function MemorySelect({
  label,
  value,
  onChange,
}: {
  label: string;
  value: number;
  onChange: (gb: number) => void;
}) {
  return (
    <select className="select" aria-label={label} value={value} onChange={(e) => onChange(Number(e.target.value))}>
      {MEMORY_GB.map((gb) => (
        <option key={gb} value={gb}>
          {gb} GB
        </option>
      ))}
    </select>
  );
}

const BLOCKS = 10;

/**
 * A block that moves along the bar. An animation without end would draw as many times a second as the screen can, and
 * use a third of a processor core for as long as an installation takes. This draws six times.
 */
function Going() {
  const block = useRef<HTMLSpanElement>(null);
  useEffect(() => {
    if (still.matches) return;
    let place = 0;
    const timer = setInterval(() => {
      place = (place + 1) % BLOCKS;
      if (block.current) block.current.style.transform = `translateX(${place * 100}%)`;
    }, 160);
    return () => clearInterval(timer);
  }, []);
  return <span ref={block} className="progress-going" />;
}

/** How far something is. Without a value, it only shows that it goes on. */
export function Progress({ label, percent }: { label: string; percent: number | null }) {
  return (
    <span
      className="progress"
      role="progressbar"
      aria-label={label}
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={percent ?? undefined}
    >
      {percent === null ? (
        <Going />
      ) : (
        <span className="progress-value" style={{ transform: `scaleX(${percent / 100})` }} />
      )}
    </span>
  );
}

/** How far an installation is, in words. */
export function useProgressText(): (status: Status) => string {
  const { t } = useI18n();
  return (status) =>
    status.kind === 'installing'
      ? t(`install.${status.step}`, { done: status.doneMb, total: status.totalMb })
      : t('install.preparing');
}
