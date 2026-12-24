// SPDX-License-Identifier: GPL-3.0-only
// Points the buttons at the newest installer. If GitHub does not answer, they still open its page of releases.
fetch('https://api.github.com/repos/gitzetazero/Veyra/releases/latest')
  .then((answer) => (answer.ok ? answer.json() : null))
  .then((release) => {
    const installer = release?.assets.find((a) => a.name.endsWith('-setup.exe'));
    if (!installer) return;
    for (const link of document.querySelectorAll('.download')) link.href = installer.browser_download_url;
  })
  .catch(() => undefined);
