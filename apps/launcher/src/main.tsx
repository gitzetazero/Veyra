// SPDX-License-Identifier: GPL-3.0-only
import '@fontsource-variable/figtree';
import './styles.css';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { App } from './App';
import { connect } from './backend';
import { IS_MAC } from './WindowControls';

// macOS draws its own window buttons, on the left of the title bar (tauri.macos.conf.json).
if (IS_MAC) document.documentElement.dataset.system = 'mac';

const root = document.getElementById('root');
if (root) {
  connect().then(
    () =>
      createRoot(root).render(
        <StrictMode>
          <App />
        </StrictMode>,
      ),
    (err: unknown) => {
      // Also what a plain browser shows: the UI needs the Rust side.
      root.textContent = `VEYRA could not start: ${String(err)}`;
    },
  );
}
