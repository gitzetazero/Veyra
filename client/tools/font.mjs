// SPDX-License-Identifier: GPL-3.0-only
// Makes the TTF files that the game needs from Figtree's web fonts:
//   npm pack @fontsource/figtree && tar -xzf fontsource-figtree-*.tgz
//   node tools/font.mjs package/files core/src/main/resources/assets/veyra/font
// Minecraft cannot ask a font for digits of equal width, so those take the place of the usual ones here.
import fs from "node:fs";
import path from "node:path";
import zlib from "node:zlib";

const [, , from, to] = process.argv;

/** The tables of a WOFF file. Those that the game does not read are left out. */
function tables(file) {
  const woff = fs.readFileSync(file);
  const found = new Map();
  for (let at = 44; at < 44 + 20 * woff.readUInt16BE(12); at += 20) {
    const [offset, packed, size] = [4, 8, 12].map((field) => woff.readUInt32BE(at + field));
    const data = woff.subarray(offset, offset + packed);
    const name = woff.toString("latin1", at, at + 4);
    found.set(name, Buffer.from(packed < size ? zlib.inflateSync(data) : data));
  }
  return found;
}

/** Pairs of glyphs that the feature `tnum` swaps. */
function equalWidth(gsub) {
  const features = gsub.readUInt16BE(6);
  const lookups = gsub.readUInt16BE(8);
  const pairs = new Map();
  for (let i = 0; i < gsub.readUInt16BE(features); i++) {
    const record = features + 2 + 6 * i;
    if (gsub.toString("latin1", record, record + 4) !== "tnum") continue;
    const feature = features + gsub.readUInt16BE(record + 4);
    for (let k = 0; k < gsub.readUInt16BE(feature + 2); k++) {
      const lookup = lookups + gsub.readUInt16BE(lookups + 2 + 2 * gsub.readUInt16BE(feature + 4 + 2 * k));
      const table = lookup + gsub.readUInt16BE(lookup + 6);
      const format = gsub.readUInt16BE(table);
      if (gsub.readUInt16BE(lookup) !== 1) throw new Error("unexpected kind of substitution");
      covered(gsub, table + gsub.readUInt16BE(table + 2)).forEach((glyph, n) => {
        const other = format === 1 ? glyph + gsub.readInt16BE(table + 4) : gsub.readUInt16BE(table + 6 + 2 * n);
        pairs.set(glyph, other);
      });
    }
  }
  return pairs;
}

function covered(gsub, at) {
  const count = gsub.readUInt16BE(at + 2);
  if (gsub.readUInt16BE(at) === 1) return Array.from({ length: count }, (_, i) => gsub.readUInt16BE(at + 4 + 2 * i));
  return Array.from({ length: count }, (_, i) => at + 4 + 6 * i).flatMap((range) => {
    const first = gsub.readUInt16BE(range);
    return Array.from({ length: gsub.readUInt16BE(range + 2) - first + 1 }, (_, i) => first + i);
  });
}

/** Glyphs made of others name them by number, and those numbers change too. */
function rename(shape, moved) {
  if (shape.length === 0 || shape.readInt16BE(0) >= 0) return shape;
  const copy = Buffer.from(shape);
  let flags = 0x20;
  for (let at = 10; flags & 0x20; ) {
    flags = copy.readUInt16BE(at);
    const glyph = copy.readUInt16BE(at + 2);
    copy.writeUInt16BE(moved.get(glyph) ?? glyph, at + 2);
    at += 4 + (flags & 1 ? 4 : 2) + (flags & 0x80 ? 8 : flags & 0x40 ? 4 : flags & 8 ? 2 : 0);
  }
  return copy;
}

function swap(font, pairs) {
  const count = font.get("maxp").readUInt16BE(4);
  const wide = font.get("head").readInt16BE(50) === 1;
  const loca = font.get("loca");
  const start = (glyph) => (wide ? loca.readUInt32BE(4 * glyph) : 2 * loca.readUInt16BE(2 * glyph));
  const shapes = Array.from({ length: count }, (_, i) => font.get("glyf").subarray(start(i), start(i + 1)));
  const metrics = font.get("hmtx");
  if (font.get("hhea").readUInt16BE(34) !== count) throw new Error("some glyphs share their width");
  const widths = Array.from({ length: count }, (_, i) => Buffer.from(metrics.subarray(4 * i, 4 * i + 4)));
  for (const [a, b] of pairs) {
    [shapes[a], shapes[b]] = [shapes[b], shapes[a]];
    [widths[a], widths[b]] = [widths[b], widths[a]];
  }
  const moved = new Map([...pairs].flatMap(([a, b]) => [[a, b], [b, a]]));
  shapes.forEach((shape, i) => (shapes[i] = rename(shape, moved)));
  const places = Buffer.alloc(4 * (count + 1));
  let at = 0;
  shapes.forEach((shape, i) => places.writeUInt32BE((at += shape.length), 4 * (i + 1)));
  font.get("head").writeInt16BE(1, 50);
  font.set("loca", places);
  font.set("glyf", Buffer.concat(shapes));
  font.set("hmtx", Buffer.concat(widths));
}

function ttf(font) {
  const names = [...font.keys()].sort();
  const power = Math.floor(Math.log2(names.length));
  const head = Buffer.alloc(12 + 16 * names.length);
  head.writeUInt32BE(0x00010000, 0);
  [names.length, 16 * 2 ** power, power, 16 * (names.length - 2 ** power)].forEach((n, i) => head.writeUInt16BE(n, 4 + 2 * i));
  const parts = [head];
  let at = head.length;
  names.forEach((name, i) => {
    const data = font.get(name);
    const padded = Buffer.concat([data, Buffer.alloc((4 - (data.length % 4)) % 4)]);
    let sum = 0;
    for (let k = 0; k < padded.length; k += 4) sum = (sum + padded.readUInt32BE(k)) >>> 0;
    head.write(name, 12 + 16 * i, "latin1");
    [sum, at, data.length].forEach((n, k) => head.writeUInt32BE(n, 16 + 16 * i + 4 * k));
    parts.push(padded);
    at += padded.length;
  });
  return Buffer.concat(parts);
}

for (const weight of [400, 600]) {
  for (const part of ["latin", "latin-ext"]) {
    const font = tables(path.join(from, `figtree-${part}-${weight}-normal.woff`));
    const pairs = equalWidth(font.get("GSUB"));
    if (pairs.size > 0) swap(font, pairs);
    for (const unused of ["GSUB", "GPOS", "GDEF", "STAT"]) font.delete(unused);
    const name = `figtree_${part.replace("-", "_")}_${weight}.ttf`;
    fs.writeFileSync(path.join(to, name), ttf(font));
    console.log(name, `${pairs.size} digits of equal width`);
  }
}
