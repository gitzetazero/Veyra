// SPDX-License-Identifier: GPL-3.0-only
// Iris needs Sodium, so they go off and come on together, as in the launcher.
const sodium = document.getElementById('sodium');
const iris = document.getElementById('iris');
const note = document.querySelector('.mods-note');

sodium.addEventListener('change', () => {
  if (sodium.checked || !iris.checked) return;
  iris.checked = false;
  note.textContent = note.dataset.off;
});
iris.addEventListener('change', () => {
  if (!iris.checked || sodium.checked) return;
  sodium.checked = true;
  note.textContent = note.dataset.on;
});
