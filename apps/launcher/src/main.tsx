// SPDX-License-Identifier: GPL-3.0-only
import '@fontsource-variable/figtree';
import './styles.css';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { App } from './App';
import { connect } from './backend';

const root = document.getElementById('root');
if (root) {
  connect().then(
    (info) =>
      createRoot(root).render(
        <StrictMode>
          <App info={info} />
        </StrictMode>,
      ),
    (err: unknown) => {
      // Also what a plain browser shows: the UI needs the Rust side.
      root.textContent = `VEYRA could not start: ${String(err)}`;
    },
  );
}
