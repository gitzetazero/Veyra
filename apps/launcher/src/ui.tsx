// SPDX-License-Identifier: GPL-3.0-only
// Small pieces shared by the screens.
import { useState, type ReactNode } from 'react';
import { useI18n } from './i18n';
import { VeyraMark } from './icons';
import type { Entry, Source, Status } from './backend';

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

const SOURCE_NAMES: Record<Exclude<Source, 'official'>, string> = {
  mojang: 'Mojang',
  modrinth: 'Modrinth',
  horizon: 'Horizon Team',
};

export function useSourceName(): (source: Source) => string {
  const { t } = useI18n();
  return (source) => (source === 'official' ? t('game.official') : SOURCE_NAMES[source]);
}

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

/** How far an installation is, in words. */
export function useProgressText(): (status: Status) => string {
  const { t } = useI18n();
  return (status) =>
    status.kind === 'installing'
      ? t(`install.${status.step}`, { done: status.doneMb, total: status.totalMb })
      : t('install.preparing');
}
