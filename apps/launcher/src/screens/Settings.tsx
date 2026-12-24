// SPDX-License-Identifier: GPL-3.0-only
import { useEffect, useMemo, useRef, useState } from 'react';
import { getVersion } from '@tauri-apps/api/app';
import { checkUpdate, openFolder, useAnswer, type Problem, type Settings as SettingsData } from '../backend';
import { useI18n } from '../i18n';
import { MINECRAFT_LANGUAGES } from '../i18n/languages';
import { MemorySelect, Option, Switch } from '../ui';

interface Props {
  settings: SettingsData;
  onChange: (settings: SettingsData) => void;
  onFailed: (problem: Problem) => void;
  onNotice: (text: string | null) => void;
}

export function Settings({ settings, onChange, onFailed, onNotice }: Props) {
  const { t, language } = useI18n();
  const { data: version } = useAnswer(getVersion);
  const [checking, setChecking] = useState(false);
  const title = useRef<HTMLHeadingElement>(null);

  useEffect(() => title.current?.focus(), []);

  // If there is a newer one, the window shows it by itself.
  const check = () => {
    setChecking(true);
    onNotice(null);
    checkUpdate()
      .then((found) => {
        if (!found) onNotice(t('update.none'));
      }, onFailed)
      .finally(() => setChecking(false));
  };

  // Sorted by native name; the region tells apart variants such as Español (España) and Español (México).
  const languages = useMemo(
    () => [...MINECRAFT_LANGUAGES].sort((a, b) => a.name.localeCompare(b.name) || a.region.localeCompare(b.region)),
    [],
  );

  return (
    <div className="settings">
      <h1 ref={title} tabIndex={-1} className="settings-title">
        {t('settings.title')}
      </h1>
      <div className="scroll">
        <Option title={t('settings.language')} help={t('settings.languageHelp')}>
          <select
            className="select select-long"
            aria-label={t('settings.language')}
            value={language}
            onChange={(e) => onChange({ ...settings, language: e.target.value })}
          >
            {languages.map((l) => (
              <option key={l.code} value={l.code} dir={l.rtl ? 'rtl' : 'ltr'}>
                {l.name} ({l.region})
              </option>
            ))}
          </select>
        </Option>
        <Option title={t('settings.memory')}>
          <MemorySelect
            label={t('settings.memory')}
            value={settings.memoryGb}
            onChange={(memoryGb) => onChange({ ...settings, memoryGb })}
          />
        </Option>
        <Option title={t('settings.hide')}>
          <Switch
            label={t('settings.hide')}
            checked={settings.hideWhilePlaying}
            onChange={(hideWhilePlaying) => onChange({ ...settings, hideWhilePlaying })}
          />
        </Option>
        <Option title={t('settings.folder')} help={t('settings.folderHelp')}>
          <button className="row-action" onClick={() => void openFolder().catch(onFailed)}>
            {t('options.open')}
          </button>
        </Option>
        <Option title={t('update.option', { version: version ?? '' })} help={t('settings.about')}>
          <button className="row-action" disabled={checking} onClick={check}>
            {t(checking ? 'update.checking' : 'update.check')}
          </button>
        </Option>
      </div>
    </div>
  );
}
