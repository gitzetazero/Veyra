// SPDX-License-Identifier: GPL-3.0-only
// Moves from one screen to another. The browser animates two pictures of the window, so the screens do no extra work.
import { flushSync } from 'react-dom';

/** Whether the system asks for less movement. */
export const still = window.matchMedia('(prefers-reduced-motion: reduce)');

/** The parts of a row that also are at the top of the instance's page, and what they are called there (styles.css). */
const SHARED = [
  ['.cover', 'cover'],
  ['.row-name', 'name'],
] as const;

function nameRow(id: string | null, named: boolean) {
  const row = id && document.querySelector(`[data-game="${CSS.escape(id)}"]`);
  if (!row) return;
  for (const [part, name] of SHARED) {
    row.querySelector<HTMLElement>(part)?.style.setProperty('view-transition-name', named ? name : 'none');
  }
}

/** Makes a `change` of screen or tab. With the `id` of an instance, its cover and name travel between both screens. */
export function transition(kind: 'open' | 'back' | 'tab', change: () => void, id: string | null = null) {
  if (still.matches || !document.startViewTransition) {
    change();
    return;
  }
  const root = document.documentElement;
  if (kind === 'open') nameRow(id, true);
  root.dataset.move = kind;
  const moving = document.startViewTransition(() => {
    flushSync(change);
    if (kind === 'back') nameRow(id, true);
  });
  // It fails if another one starts before, which needs nothing done.
  moving.ready.catch(() => undefined);
  void moving.finished.finally(() => nameRow(id, false));
}
