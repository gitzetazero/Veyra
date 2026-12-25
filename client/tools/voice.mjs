// SPDX-License-Identifier: GPL-3.0-only
// Makes the voices that say the name of the client:
//   node client/tools/voice.mjs
// Nobody has been recorded: it is a throat of numbers. A buzz goes through five resonances, as it does in a mouth, and
// they move from one letter to the next.
import { RATE, add, begin, bell, chord, finish, noise, random, smooth } from "./synth.mjs";

/**
 * Each letter: when it is reached, in seconds, its resonances, how loud its buzz is and how much air it has. "Veyra" is
 * said "béi-ra", with one short touch of the tongue in the middle.
 */
const LETTERS = [
  [0.0, [240, 1050, 2250, 3400, 4300], 0.0, 0.05],
  [0.05, [250, 1100, 2300, 3400, 4300], 0.3, 0.1],
  [0.1, [280, 1250, 2350, 3450, 4300], 0.34, 0.09],
  [0.155, [470, 1850, 2550, 3550, 4400], 1.0, 0.02],
  [0.29, [450, 1960, 2620, 3600, 4400], 1.0, 0.015],
  [0.41, [310, 2250, 2950, 3650, 4400], 0.85, 0.015],
  [0.455, [320, 2000, 2700, 3600, 4400], 0.7, 0.01],
  [0.477, [330, 1650, 2350, 3500, 4300], 0.12, 0.01],
  [0.497, [360, 1550, 2350, 3500, 4300], 0.14, 0.01],
  [0.525, [650, 1420, 2500, 3500, 4300], 0.95, 0.02],
  [0.6, [820, 1320, 2600, 3550, 4300], 1.0, 0.02],
  [0.95, [800, 1300, 2600, 3550, 4300], 0.85, 0.03],
  [1.25, [700, 1250, 2550, 3500, 4300], 0.0, 0.03],
];
const WIDTHS = [70, 95, 140, 220, 300];
const LASTS = 1.25;

/** What there is between two letters. */
function mouth(t) {
  let i = 0;
  while (i < LETTERS.length - 2 && t >= LETTERS[i + 1][0]) i++;
  const [from, a, loudA, airA] = LETTERS[i];
  const [to, b, loudB, airB] = LETTERS[i + 1];
  const k = smooth((t - from) / (to - from));
  const mix = (x, y) => x + (y - x) * k;
  return { tones: a.map((x, n) => mix(x, b[n])), loud: mix(loudA, loudB), air: mix(airA, airB) };
}

/** One voice that sings two notes. `small` makes its mouth smaller, as the one of somebody younger. */
export function sing(first, second, { small = 1, late = 0, loud = 1, side = 0, from = 0, room = 0.5 } = {}) {
  const held = WIDTHS.map(() => [0, 0]);
  const shake = random() * 6;
  let phase = 0;
  let drift = 0;
  let last = 0;
  let state = mouth(0);
  let gains = [];
  let count = 0;
  add(from + late, LASTS, room, side, (t) => {
    if (count++ % 32 === 0) {
      state = mouth(t);
      gains = state.tones.map((tone, n) => {
        const r = Math.exp((-Math.PI * WIDTHS[n] * small) / RATE);
        const b = 2 * r * Math.cos((2 * Math.PI * Math.min(tone * small, 15000)) / RATE);
        return [1 - b + r * r, b, -r * r];
      });
      drift = drift * 0.98 + noise() * 0.0009;
    }
    // It comes to each note from a little below.
    const note = first * (second / first) ** smooth((t - 0.44) / 0.1) * (1 - 0.06 * Math.exp(-t * 22));
    const wave = 0.011 * smooth((t - 0.62) / 0.25) * Math.sin(2 * Math.PI * 5.4 * t + shake);
    phase = (phase + (note * (1 + wave + drift)) / RATE) % 1;
    // The folds of a throat open slowly and shut at once.
    const open = 0.62;
    const flow = phase < open ? (phase / open) ** 2 * (1 - phase / open) * 6.75 : 0;
    const buzz = (flow - last) * 9 * (200 / note);
    last = flow;
    let sound = buzz * state.loud + noise() * state.air * (0.35 + 0.65 * flow) * 0.5;
    for (let n = 0; n < gains.length; n++) {
      const [a, b, c] = gains[n];
      const next = a * sound + b * held[n][0] + c * held[n][1];
      held[n][1] = held[n][0];
      held[n][0] = next;
      sound = next;
    }
    return sound * loud * Math.min(1, t * 60, (LASTS - t) * 12);
  });
}

if (process.argv[2]) {
  // Only one of them, close, to hear whether it can be understood.
  begin(1.6);
  sing(220, 293.7, { small: 1.1, from: 0.15, room: 0 });
  finish("name", { echo: 0, out: 0.05, to: process.argv[2] });
} else {
  begin(3.2);
  const FROM = 0.06;
  sing(293.7, 440, { small: 1.17, from: FROM, loud: 1 });
  sing(220, 293.7, { small: 1.1, from: FROM, late: 0.008, loud: 0.8, side: -0.55 });
  sing(246.9, 370, { small: 1.14, from: FROM, late: 0.014, loud: 0.7, side: 0.55 });
  sing(146.8, 146.8, { small: 1, from: FROM, late: 0.005, loud: 0.5 });
  chord([146.8, 293.7, 440], FROM + 0.45, FROM + 0.7, 0.5);
  bell(FROM + 0.5, 1174.7, 0.05, 0.3, 1.8);
  bell(FROM + 0.58, 1760, 0.04, -0.3, 1.8);
  finish("name", { echo: 0.35, out: 0.9 });
}
