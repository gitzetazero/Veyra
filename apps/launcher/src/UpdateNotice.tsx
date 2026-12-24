// SPDX-License-Identifier: GPL-3.0-only
import type { State } from './backend';
import { useI18n } from './i18n';
import { Progress } from './ui';

interface Props {
  update: NonNullable<State['update']>;
  onInstall: () => void;
}

/** Says that there is a newer launcher, and how far it is once the player has asked for it. */
export function UpdateNotice({ update, onInstall }: Props) {
  const { t } = useI18n();
  const { version, installing, percent } = update;
  if (!installing) {
    return (
      <div className="update">
        <span role="status">{t('update.available', { version })}</span>
        <button className="row-action" onClick={onInstall}>
          {t('update.install')}
        </button>
      </div>
    );
  }
  return (
    <div className="update">
      <span>{percent === null ? t('update.preparing') : t('update.progress', { percent })}</span>
      <Progress percent={percent} label={t('update.preparing')} />
    </div>
  );
}
