// SPDX-License-Identifier: GPL-3.0-only
// What the sounds of the client are made with: nothing but numbers, and ffmpeg to pack them.
import { spawnSync } from "node:child_process";
import { fileURLToPath } from "node:url";

export const RATE = 44100;

let seed = 7;
export const random = () => {
  seed = (Math.imul(seed, 1103515245) + 12345) & 0x7fffffff;
  return seed / 0x7fffffff;
};
export const noise = () => random() * 2 - 1;
export const smooth = (t) => {
  const k = Math.min(1, Math.max(0, t));
  return k * k * (3 - 2 * k);
};

let long = 0;
let size = 0;
let dry;
let wet;

/** Starts another sound, of that many seconds. */
export function begin(seconds) {
  seed = 7;
  long = seconds;
  size = Math.round(long * RATE);
  dry = [new Float64Array(size), new Float64Array(size)];
  wet = [new Float64Array(size), new Float64Array(size)];
}

/** Adds what `at` gives for each second since `from`. `side` goes from -1, left, to 1, and `room` is how much echoes. */
export function add(from, lasts, room, side, at) {
  const start = Math.round(from * RATE);
  const left = Math.cos(((side + 1) * Math.PI) / 4);
  const right = Math.sin(((side + 1) * Math.PI) / 4);
  for (let i = 0; i < lasts * RATE && start + i < size; i++) {
    const value = at(i / RATE);
    dry[0][start + i] += value * left;
    dry[1][start + i] += value * right;
    wet[0][start + i] += value * left * room;
    wet[1][start + i] += value * right * room;
  }
}

/** Noise with only what is around a tone, which may change. */
export function wind(tone, sharp) {
  let low = 0;
  let band = 0;
  return (t) => {
    const f = 2 * Math.sin((Math.PI * Math.min(tone(t), 9000)) / RATE);
    low += f * band;
    band += f * (noise() - low - band / sharp);
    return band / sharp;
  };
}

/** A tone that can slide without a click. */
export function slide(tone) {
  let phase = 0;
  return (t) => {
    phase += (2 * Math.PI * tone(t)) / RATE;
    return Math.sin(phase);
  };
}

/** A small bell. */
export function bell(from, tone, loud, side, lasts = 1.4) {
  add(from, lasts, 1, side, (t) => {
    const fade = Math.exp((-t * 5.2) / lasts) * Math.min(1, t * 700);
    return (
      loud *
      fade *
      (Math.sin(2 * Math.PI * tone * t) +
        0.42 * Math.sin(2 * Math.PI * tone * 2.756 * t) * Math.exp(-t * 7) +
        0.18 * Math.sin(2 * Math.PI * tone * 5.404 * t) * Math.exp(-t * 16))
    );
  });
}

/** Something heavy that falls. */
export function thud(from, loud, low = 36) {
  const deep = slide((t) => low + 92 * Math.exp(-t * 13));
  add(from, 1.6, 0.05, 0, (t) => loud * Math.tanh(1.9 * deep(t)) * 0.8 * Math.exp(-t * 3.6) * Math.min(1, t * 500));
  const thump = wind(() => 210, 1.1);
  add(from, 0.6, 0.5, 0, (t) => loud * thump(t) * 2.2 * Math.exp(-t * 14));
}

/** Air that goes from one tone to another. */
export function whoosh(from, lasts, first, last, loud, spread = 0.8) {
  for (const side of [-spread, spread]) {
    const air = wind((t) => first * (last / first) ** Math.min(1, t / lasts), 1.8);
    add(from, lasts, 0.4, side, (t) => air(t) * loud * Math.sin(Math.PI * Math.min(1, t / lasts)) ** 1.4);
  }
}

/** Bells here and there. */
export function sparks(from, count, apart, loud, tones = [1174.7, 1318.5, 1568, 1760, 2093, 2349.3, 2637]) {
  for (let i = 0; i < count; i++) {
    const tone = tones[Math.floor(random() * tones.length)];
    bell(from + apart * i + 0.03 * random(), tone, loud * (1 - i / (count * 1.25)), noise() * 0.9, 0.7);
  }
}

/** Voices that open from `from` to `open` and stay until the end. */
export function chord(tones, from, open, loud = 1) {
  tones.forEach((tone, i) => {
    for (const side of [-0.6, 0.6]) {
      const voice = tone * (1 + side * 0.0035);
      add(from, long - from, 0.7, side, (t) => {
        const wide = smooth(t / (open - from)) * Math.exp(-Math.max(0, t - open + from) * 1.7);
        let sum = 0;
        for (let k = 1; k <= 5; k++) {
          sum += Math.sin(2 * Math.PI * voice * k * t + i + k) / k ** (2.6 - 1.1 * wide);
        }
        return loud * sum * wide * (0.075 / (1 + i * 0.22));
      });
    }
  });
}

/**
 * Ends the sound in a wide valley and keeps it. `echo` is how much of the valley is heard, and
 * `loud` how strong its strongest moment is, so that all of them sound the same.
 */
export function finish(name, { echo = 0.55, out = 0.8, loud = 0.17, to } = {}) {
  for (let ear = 0; ear < 2; ear++) {
    const sum = new Float64Array(size);
    for (const [time, back] of [[0.0297, 0.84], [0.0371, 0.83], [0.0411, 0.82], [0.0437, 0.81]]) {
      const wait = Math.round((time + ear * 0.0011) * RATE);
      const held = new Float64Array(wait);
      let soft = 0;
      for (let i = 0; i < size; i++) {
        const out = held[i % wait];
        soft = out * 0.72 + soft * 0.28;
        held[i % wait] = wet[ear][i] + soft * back;
        sum[i] += out * 0.25;
      }
    }
    for (const time of [0.0051, 0.0127]) {
      const wait = Math.round(time * RATE);
      const held = new Float64Array(wait);
      for (let i = 0; i < size; i++) {
        const out = held[i % wait];
        const into = sum[i] + out * 0.6;
        held[i % wait] = into;
        sum[i] = out - into * 0.6;
      }
    }
    for (let i = 0; i < size; i++) dry[ear][i] += sum[i] * echo;
  }
  let most = 0;
  for (let i = 0; i < size; i++) {
    const end = smooth((long - i / RATE) / out);
    for (const ear of dry) {
      ear[i] = Math.tanh(ear[i] * 0.95) * end;
      most = Math.max(most, Math.abs(ear[i]));
    }
  }
  const moment = Math.round(0.4 * RATE);
  let strong = 0;
  for (let from = 0; from + moment <= size; from += moment >> 2) {
    let sum = 0;
    for (let i = from; i < from + moment; i++) sum += dry[0][i] ** 2 + dry[1][i] ** 2;
    strong = Math.max(strong, Math.sqrt(sum / moment / 2));
  }
  const gain = 32767 * Math.min(0.85 / most, loud / strong);
  const sound = Buffer.alloc(size * 4);
  for (let i = 0; i < size; i++) {
    sound.writeInt16LE(Math.round(dry[0][i] * gain), i * 4);
    sound.writeInt16LE(Math.round(dry[1][i] * gain), i * 4 + 2);
  }
  const file = to ?? fileURLToPath(new URL(`../core/src/main/resources/assets/veyra/sounds/${name}.ogg`, import.meta.url));
  const made = spawnSync(
    "ffmpeg",
    ["-v", "error", "-y", "-f", "s16le", "-ar", String(RATE), "-ac", "2", "-i", "-", "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", "-c:a", file.endsWith(".wav") ? "pcm_s16le" : "libvorbis", "-q:a", "4", file],
    { input: sound, stdio: ["pipe", "inherit", "inherit"] },
  );
  if (made.status !== 0) process.exit(1);
}
