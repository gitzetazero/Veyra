// SPDX-License-Identifier: GPL-3.0-only
// Small pieces shared by the screens.
import type { ReactNode } from 'react';
import { useI18n } from './i18n';
import { VeyraMark } from './icons';
import type { Entry, Source } from './backend';

export function Cover({ entry }: { entry: Pick<Entry, 'name' | 'source' | 'cover'> }) {
  if (entry.cover) return <img className="cover" src={entry.cover} alt="" />;
  return (
    <span className="cover cover-plain" aria-hidden>
      {entry.source === 'official' ? <VeyraMark /> : entry.name.charAt(0).toUpperCase()}
    </span>
  );
}

const SOURCE_NAMES: Record<Exclude<Source, 'official'>, string> = {
  mojang: 'Mojang',
  modrinth: 'Modrinth',
  curseforge: 'CurseForge',
};

export function useSourceName(): (source: Source) => string {
  const { t } = useI18n();
  return (source) => (source === 'official' ? t('game.official') : SOURCE_NAMES[source]);
}

interface SwitchProps {
  label: string;
  checked: boolean;
  onChange: (checked: boolean) => void;
}

export function Switch({ label, checked, onChange }: SwitchProps) {
  return (
    <input
      type="checkbox"
      role="switch"
      className="switch"
      aria-label={label}
      checked={checked}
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
