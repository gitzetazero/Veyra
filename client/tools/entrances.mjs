// SPDX-License-Identifier: GPL-3.0-only
// Makes the sounds of the player's comings and goings in the first screen:
//   node client/tools/entrances.mjs
// The moments are the ones of each class of dev.veyra.core.menu, in milliseconds. The sound of an entrance starts EARLY
// before them, and the one of an exit right with it.
import { add, begin, bell, chord, finish, noise, random, slide, smooth, sparks, thud, whoosh, wind } from "./synth.mjs";

const EARLY = 320;
const at = (moment) => (EARLY + moment) / 1000;

{
  // Landing.java: they fall from the sky, and stand up.
  const GROUND = at(420);
  begin(4.6);
  // The way down: air that gets closer, a little apart in each ear.
  for (const side of [-0.7, 0.7]) {
    const air = wind((t) => 500 + 5200 * (t / GROUND) ** 2.2, 2.2);
    add(0, GROUND, 0.25, side, (t) => air(t) * 0.75 * (t / GROUND) ** 2.6);
  }
  const falling = slide((t) => 1250 - 950 * (t / GROUND) ** 1.6);
  add(0, GROUND, 0.5, 0, (t) => falling(t) * 0.07 * Math.sin((Math.PI * t) / GROUND));

  // The ground.
  thud(GROUND, 1);
  const crack = wind((t) => 2600 * Math.exp(-t * 6) + 500, 1.3);
  add(GROUND, 0.5, 0.6, 0, (t) => crack(t) * 0.95 * Math.exp(-t * 22));
  // The wave that goes out.
  for (const side of [-0.9, 0.9]) {
    const wave = wind((t) => 1500 * Math.exp(-t * 1.8) + 180, 1.6);
    add(GROUND + 0.04, 1.3, 0.4, side, (t) => wave(t) * 0.30 * Math.exp(-t * 3.2) * Math.min(1, t * 14));
  }

  // What flies off.
  sparks(GROUND + 0.05, 13, 0.055, 0.04);
  chord([146.8, 220, 293.7, 370, 440, 587.3], at(750), at(1850));
  bell(at(1700), 587.3, 0.13, -0.2, 2.2);
  bell(at(1780), 880, 0.11, 0.25, 2.2);
  bell(at(1860), 1174.7, 0.1, 0, 2.4);
  finish("landing");
}

{
  // Portal.java: a door opens, hums while they come, and shuts behind them.
  const OPEN = at(480);
  const SHUT = at(1780);
  begin(4.8);
  whoosh(0.05, OPEN + 0.25, 220, 2600, 0.5);
  thud(at(0), 0.35, 48);
  for (const side of [-0.7, 0.7]) {
    const low = slide((t) => 73.4 + side * 0.9 + 1.4 * Math.sin(t * 9));
    const mid = slide((t) => 146.8 + side * 1.6 + 5 * Math.sin(t * 7 + side));
    const air = wind((t) => 700 + 480 * Math.sin(t * 6.5 + side * 2), 5);
    const open = (t) => smooth(t / 0.4) * (1 - smooth((t - (SHUT - at(0)) + 0.35) / 0.35));
    add(at(0), SHUT - at(0) + 0.1, 0.6, side, (t) => open(t) * (0.2 * low(t) + 0.1 * Math.tanh(3 * mid(t)) + 0.45 * air(t)));
  }
  // Their steps.
  for (const [i, moment] of [600, 850, 1100, 1350].entries()) {
    const step = wind(() => 320 + 60 * i, 1.4);
    add(at(moment), 0.25, 0.7, i % 2 ? 0.2 : -0.2, (t) => step(t) * (0.3 + 0.28 * i) * Math.exp(-t * 30));
  }
  whoosh(SHUT - 0.3, 0.34, 2400, 300, 0.7, 0.4);
  thud(SHUT, 0.7, 44);
  sparks(SHUT + 0.03, 11, 0.06, 0.04, [1318.5, 1568, 1975.5, 2349.3, 2637]);
  chord([164.8, 246.9, 329.6, 392, 493.9, 740], at(1450), at(2150));
  bell(at(1980), 659.3, 0.12, 0.2, 2.2);
  bell(at(2060), 987.8, 0.11, -0.25, 2.2);
  bell(at(2140), 1480, 0.08, 0, 2.4);
  finish("portal");
}

{
  // Storm.java: lightning, three times.
  begin(5);
  whoosh(0, 0.4, 90, 260, 0.5);
  for (const [moment, loud, side] of [[0, 0.45, -0.6], [330, 0.55, 0.6], [700, 1, 0]]) {
    const from = at(moment);
    // It tears the air first...
    const tear = wind((t) => 900 + 5200 * Math.exp(-t * 16), 0.9);
    let gate = 1;
    add(from, 0.5, 0.5, side, (t) => {
      if (random() < 0.004) gate = 0.25 + random();
      return loud * gate * tear(t) * 1.5 * Math.exp(-t * 15);
    });
    // ...and then it rolls away.
    for (const ear of [-0.8, 0.8]) {
      const roll = wind((t) => 130 + 190 * Math.exp(-t * 3), 1.2);
      add(from + 0.03, 1.9, 0.5, ear, (t) => {
        const waves = 0.62 + 0.38 * Math.sin(t * 17 + ear * 2) * Math.sin(t * 7.3);
        return loud * roll(t) * 1.7 * waves * Math.exp(-t * (loud < 1 ? 5 : 2.1)) * Math.min(1, t * 60);
      });
    }
  }
  thud(at(700), 1, 34);
  // What is left runs over the body.
  for (let i = 0; i < 26; i++) {
    const zap = wind(() => 2500 + 4200 * random(), 2.5);
    add(at(900 + 750 * random()), 0.05, 0.5, noise() * 0.6, (t) => zap(t) * 0.35 * Math.exp(-t * 90));
  }
  chord([123.5, 185, 246.9, 293.7, 370, 493.9], at(1150), at(2000), 1.1);
  bell(at(1850), 493.9, 0.13, -0.2, 2.4);
  bell(at(1930), 740, 0.11, 0.25, 2.2);
  bell(at(2010), 1174.7, 0.09, 0, 2.4);
  finish("storm");
}

{
  // Flip.java: a jump, a turn in the air and a hello.
  const GROUND = at(760);
  begin(4.2);
  const spring = slide((t) => 170 + 520 * smooth(t / 0.26));
  add(at(-40), 0.34, 0.4, 0.6, (t) => 0.22 * spring(t) * Math.sin((Math.PI * t) / 0.34));
  // The air turns with them, from the right to the middle.
  for (let i = 0; i < 3; i++) whoosh(at(60 + 210 * i), 0.24, 500 + 200 * i, 2300 + 300 * i, 0.42 + 0.06 * i, 0.5 - 0.15 * i);
  thud(GROUND, 0.55, 52);
  const dust = wind((t) => 2200 * Math.exp(-t * 7) + 420, 1.2);
  add(GROUND, 0.4, 0.4, 0, (t) => dust(t) * 0.55 * Math.exp(-t * 17));
  sparks(GROUND + 0.03, 8, 0.05, 0.035);
  // It plays with the hand.
  [783.99, 987.77, 1174.7, 1568].forEach((tone, i) => bell(at(1330 + 115 * i), tone, 0.12, i % 2 ? 0.3 : -0.3, 1.2));
  chord([196, 293.7, 392, 493.9, 587.3], at(1250), at(1900), 0.9);
  bell(at(2010), 1975.5, 0.06, 0.3, 1.6);
  finish("flip");
}

{
  // Hologram.java: a line goes up and leaves them made.
  const FIRST = at(180);
  const MADE = at(1220);
  begin(4.4);
  const on = slide((t) => 90 + 260 * smooth(t / 0.3));
  add(at(0), 0.5, 0.4, 0, (t) => 0.3 * on(t) * Math.sin((Math.PI * t) / 0.5));
  const lasts = MADE - FIRST;
  for (const side of [-0.6, 0.6]) {
    const up = slide((t) => 220 * 4 ** smooth(t / lasts) + side * 2);
    add(FIRST, lasts, 0.7, side, (t) => {
      const beat = 0.55 + 0.45 * Math.sin(2 * Math.PI * 15 * t);
      return 0.11 * Math.tanh(2.2 * up(t)) * beat * Math.min(1, t * 12, (lasts - t) * 12);
    });
  }
  // Each part that is made says so.
  const STEPS = [440, 554.4, 659.3, 740, 880, 1108.7, 1318.5, 1480, 1760, 2217.5];
  STEPS.forEach((tone, i) => bell(FIRST + (lasts * (i + 0.5)) / STEPS.length, tone, 0.05, i % 2 ? 0.5 : -0.5, 0.5));
  thud(MADE, 0.45, 55);
  whoosh(MADE - 0.02, 0.6, 3200, 500, 0.35);
  chord([110, 220, 277.2, 329.6, 440, 554.4, 659.3], MADE - 0.1, at(1950));
  bell(MADE, 1318.5, 0.1, 0, 1.6);
  bell(at(1880), 880, 0.11, -0.25, 2.2);
  bell(at(1960), 1318.5, 0.09, 0.25, 2.2);
  finish("hologram");
}

{
  // Leap.java: they crouch and go up.
  const JUMP = 0.3;
  begin(2.2);
  const ready = slide((t) => 260 - 120 * smooth(t / JUMP));
  add(0, JUMP, 0.3, 0, (t) => 0.16 * ready(t) * Math.sin((Math.PI * t) / JUMP));
  thud(JUMP, 0.6, 46);
  whoosh(JUMP - 0.02, 0.75, 500, 6500, 0.85);
  const up = slide((t) => 300 * 7 ** (t / 0.6));
  add(JUMP, 0.6, 0.8, 0, (t) => 0.12 * up(t) * Math.exp(-t * 3.5) * Math.min(1, t * 40));
  sparks(JUMP + 0.05, 9, 0.05, 0.045);
  finish("leap", { out: 0.6, loud: 0.13 });
}

{
  // Fade.java: the line goes down.
  const lasts = 0.62;
  begin(2);
  for (const side of [-0.6, 0.6]) {
    const down = slide((t) => 880 * 0.25 ** smooth(t / lasts) + side * 2);
    add(0.26, lasts, 0.7, side, (t) => {
      const beat = 0.55 + 0.45 * Math.sin(2 * Math.PI * 17 * t);
      return 0.12 * Math.tanh(2.2 * down(t)) * beat * Math.min(1, t * 12, (lasts - t) * 12);
    });
  }
  [1760, 1318.5, 1108.7, 880, 659.3, 440].forEach((tone, i) => bell(0.28 + 0.1 * i, tone, 0.06, i % 2 ? 0.5 : -0.5, 0.6));
  whoosh(0.15, 0.8, 2600, 300, 0.35);
  thud(0.88, 0.25, 50);
  finish("fade", { out: 0.6, loud: 0.13 });
}
