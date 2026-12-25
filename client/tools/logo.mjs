// SPDX-License-Identifier: GPL-3.0-only
// Prints the letters of the logo as a path for `ui/Logo.java`, taken from Figtree's bold font as a TTF file:
//   node tools/logo.mjs figtree-latin-700.ttf VEYRA
import fs from "node:fs";

const [, , file, word] = process.argv;
/** Height of the capitals and where they start, in the units of the mark. */
const HEIGHT = 18;
const LEFT = 38.5;
const TOP = 7.5;

const font = fs.readFileSync(file);
const at = {};
for (let i = 0; i < font.readUInt16BE(4); i++) {
  const record = 12 + 16 * i;
  at[font.toString("latin1", record, record + 4)] = font.readUInt32BE(record + 8);
}
const long = font.readInt16BE(at.head + 50) === 1;
const start = (glyph) =>
  at.glyf + (long ? font.readUInt32BE(at.loca + 4 * glyph) : 2 * font.readUInt16BE(at.loca + 2 * glyph));

/** The glyph of a letter, from the table that covers the basic plane. */
function glyphOf(letter) {
  for (let i = 0; i < font.readUInt16BE(at.cmap + 2); i++) {
    const table = at.cmap + font.readUInt32BE(at.cmap + 8 + 8 * i);
    if (font.readUInt16BE(table) !== 4) continue;
    const twice = font.readUInt16BE(table + 6);
    for (let k = 0; k < twice; k += 2) {
      if (letter > font.readUInt16BE(table + 14 + k)) continue;
      const from = font.readUInt16BE(table + 16 + twice + k);
      const delta = font.readUInt16BE(table + 16 + 2 * twice + k);
      const range = table + 16 + 3 * twice + k;
      const offset = font.readUInt16BE(range);
      if (offset === 0) return (letter + delta) & 0xffff;
      return (font.readUInt16BE(range + offset + 2 * (letter - from)) + delta) & 0xffff;
    }
  }
  throw new Error("no such letter");
}

/** Closed lines of points; each point says whether it is on the line. */
function outline(glyph) {
  let p = start(glyph);
  const count = font.readInt16BE(p);
  if (count < 0) throw new Error("made of other glyphs");
  p += 10;
  const ends = Array.from({ length: count }, (_, i) => font.readUInt16BE(p + 2 * i));
  p += 2 * count;
  p += 2 + font.readUInt16BE(p);
  const flags = [];
  while (flags.length <= ends.at(-1)) {
    const flag = font[p++];
    flags.push(flag);
    if (flag & 8) for (let n = font[p++]; n > 0; n--) flags.push(flag);
  }
  const read = (short, same) => {
    let value = 0;
    return flags.map((flag) => {
      if (flag & short) value += flag & same ? font[p++] : -font[p++];
      else if (!(flag & same)) {
        value += font.readInt16BE(p);
        p += 2;
      }
      return value;
    });
  };
  const xs = read(2, 16);
  const ys = read(4, 32);
  const points = flags.map((flag, i) => ({ x: xs[i], y: ys[i], on: (flag & 1) === 1 }));
  return ends.map((end, i) => points.slice(i ? ends[i - 1] + 1 : 0, end + 1));
}

const capitals = font.readInt16BE(at["OS/2"] + 88);
const scale = HEIGHT / capitals;
const wide = font.readUInt16BE(at.hhea + 34);
const round = (n) => String(Math.round(n * 100) / 100);
let pen = LEFT;
let path = "";
for (const letter of word) {
  const glyph = glyphOf(letter.codePointAt(0));
  const point = ({ x, y }) => `${round(pen + x * scale)} ${round(TOP + HEIGHT - y * scale)}`;
  const middle = (a, b) => ({ x: (a.x + b.x) / 2, y: (a.y + b.y) / 2, on: true });
  for (const line of outline(glyph)) {
    const full = line.flatMap((p, i) => {
      const before = line[(i + line.length - 1) % line.length];
      return p.on || before.on ? [p] : [middle(before, p), p];
    });
    const first = full.findIndex((p) => p.on);
    const turned = [...full.slice(first), ...full.slice(0, first), full[first]];
    path += `M${point(turned[0])}`;
    for (let i = 1; i < turned.length; i++) {
      if (turned[i].on) path += `L${point(turned[i])}`;
      else path += `Q${point(turned[i])} ${point(turned[++i])}`;
    }
    path += "z";
  }
  pen += font.readUInt16BE(at.hmtx + 4 * Math.min(glyph, wide - 1)) * scale;
}
console.log(`right end: ${round(pen)}`);
console.log(path);
