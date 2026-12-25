// SPDX-License-Identifier: GPL-3.0-only
// Draws the icon of the game's window: VEYRA's mark folded over the corner of a block of earth and grass. Both the
// block and its colours are VEYRA's own. It needs ffmpeg:
//   node client/tools/icon.mjs
import { spawnSync } from "node:child_process";
import { fileURLToPath } from "node:url";

const SIDES = [16, 32, 48, 128, 256];
const FINE = 8;
const GRASS = [[0x5b, 0x8a, 0x3b], [0x6f, 0x9f, 0x4a], [0x84, 0xb4, 0x5c]];
const EARTH = [[0x69, 0x4a, 0x33], [0x7d, 0x5a, 0x3f], [0x91, 0x69, 0x4a]];
/** How far the grass hangs, for each column of the two sides. */
const HANGS = [2, 3, 2, 2, 3, 1, 2, 2, 2, 1, 3, 2, 2, 3, 2, 1];

const some = (a, b, seed) => {
  const n = Math.sin(a * 127.1 + b * 311.7 + seed * 74.7) * 43758.5453;
  return n - Math.floor(n);
};
const pick = (tones, a, b, seed) => {
  const n = some(a, b, seed);
  return tones[n < 0.25 ? 0 : n < 0.78 ? 1 : 2];
};

function inside(points, x, y) {
  let is = false;
  for (let i = 0, j = points.length - 1; i < points.length; j = i++) {
    const [ax, ay] = points[i];
    const [bx, by] = points[j];
    if (ay > y !== by > y && x < ((bx - ax) * (y - ay)) / (by - ay) + ax) is = !is;
  }
  return is;
}

/** The two folds of the mark, as in `ui/Logo.java`. */
const LEFT = [[2.5, 6], [11.1, 6], [20, 27], [12.4, 27]];
const RIGHT = [[20.9, 6], [29.5, 6], [20, 27], [15.85, 17.2]];

/** The colour of a place, from 0 to 1, or nothing. */
function at(x, y) {
  const half = 0.47;
  const lean = 0.235;
  const top = 0.02;
  const across = (x - 0.5) / half;
  if (Math.abs(across) > 1) return null;
  const edge = top + 2 * lean - Math.abs(across) * lean;
  if (y < edge) {
    // From the far corner along each side.
    const down = (y - top) / lean;
    const a = (down + across) / 2;
    const b = (down - across) / 2;
    if (a < 0 || b < 0) return null;
    return pick(GRASS, Math.floor(a * 8), Math.floor(b * 8), 1).map((c) => c * 1.12);
  }
  const v = (y - edge) / 0.49;
  if (v > 1) return null;
  const left = across < 0;
  const u = 1 - Math.abs(across);
  // The mark is folded over the corner of the block, which is in the middle of it.
  const markX = 16 + across * 15.2;
  const markY = 6 + ((v - 0.09) / 0.84) * 21;
  if (inside(LEFT, markX, markY)) return left ? [255, 255, 255] : [0xec, 0xee, 0xf2];
  if (inside(RIGHT, markX, markY)) return [0x9c, 0xa1, 0xad];
  const column = Math.min(7, Math.floor(u * 8)) + (left ? 0 : 8);
  const row = Math.floor(v * 8);
  const light = left ? 0.84 : 0.60;
  return pick(row < HANGS[column] ? GRASS : EARTH, column, row, 2).map((c) => c * light);
}

for (const side of SIDES) {
  const out = Buffer.alloc(side * side * 4);
  for (let y = 0; y < side; y++) {
    for (let x = 0; x < side; x++) {
      const sum = [0, 0, 0];
      let seen = 0;
      for (let k = 0; k < FINE * FINE; k++) {
        const color = at((x + ((k % FINE) + 0.5) / FINE) / side, (y + (Math.floor(k / FINE) + 0.5) / FINE) / side);
        if (!color) continue;
        seen++;
        color.forEach((c, i) => (sum[i] += Math.min(255, c)));
      }
      const i = 4 * (y * side + x);
      for (let c = 0; c < 3; c++) out[i + c] = seen ? Math.round(sum[c] / seen) : 0;
      out[i + 3] = Math.round((seen / FINE / FINE) * 255);
    }
  }
  const to = fileURLToPath(new URL(`../core/src/main/resources/assets/veyra/icons/${side}.png`, import.meta.url));
  const made = spawnSync(
    "ffmpeg",
    ["-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", `${side}x${side}`, "-i", "-", "-update", "1", to],
    { input: out, stdio: ["pipe", "inherit", "inherit"] },
  );
  if (made.status !== 0) process.exit(1);
}
