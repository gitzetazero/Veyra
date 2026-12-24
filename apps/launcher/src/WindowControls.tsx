// SPDX-License-Identifier: GPL-3.0-only
// The window has no system frame (tauri.conf.json `decorations: false`), so the launcher draws these itself.
// There is no maximize button on purpose: VEYRA is a compact window.
import { getCurrentWindow } from '@tauri-apps/api/window';
import { useI18n } from './i18n';
import { CloseIcon, MinimizeIcon } from './icons';

export function WindowControls() {
  const { t } = useI18n();
  return (
    <div className="window-controls">
      <button
        className="window-button"
        onClick={() => void getCurrentWindow().minimize()}
        aria-label={t('window.minimize')}
      >
        <MinimizeIcon />
      </button>
      <button
        className="window-button window-close"
        onClick={() => void getCurrentWindow().close()}
        aria-label={t('window.close')}
      >
        <CloseIcon />
      </button>
    </div>
  );
}
