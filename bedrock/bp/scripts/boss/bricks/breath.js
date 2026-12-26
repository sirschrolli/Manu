// Aus der Ferne: Odem, Strahl, Salve.
import { foreseen, midst } from "../core/foes.js";
import { beam as light, burst, DELAY, line, spray } from "../core/fx.js";
import { fanOut, RAD, segmentDistance, spin, unit, wallAt } from "../core/space.js";
import { steer } from "../core/sky.js";
import { aim as aimed, shoot } from "../core/shots.js";
import { amount, attack, noise, spotOf, when } from "./base.js";

/**
 * Odem: Von Tick `from` bis `to` schwenkt der Kopf über das Ziel (`swing` Grad zu jeder Seite); wer im Kegel steht (`range` Blöcke, halber Winkel `half`),
 * nimmt alle `every` Ticks Schaden. `sprite`: Funken (Element oder Bild), `mist`: zweite Funken dazwischen.
 */
export const breath = ({ sprite = "fire", mist, damage = 6, range = 20, half = 16, from = 18, to = 62, every = 4, swing = 32, afflict, inhale = ["FIRECHARGE_USE", 2, 0.5], sound, spot = "mouth", push, size = 0.6, density = 6, ...more }) => attack({
  clip: "breath", ticks: to + 12, cooldown: 150, turn: from, lunge: 1, weight: when(6, { near: 5, far: range, angle: 70 }),
  start(boss, target, run) {
    run.side = Math.random() < 0.5 ? 1 : -1;
  },
  tick(boss, target, t, run) {
    const { dimension } = boss, mouth = spotOf(boss, spot, target);
    if (t === 4) noise(boss, inhale, mouth);
    if (t < from) {
      if (t % 3 === 0) burst(dimension, mist ?? sprite, mouth, { n: 4, radius: 0.5, speed: 0.6, size: 0.35 });
      return;
    }
    if (t > to) return;
    if (t === from) noise(boss, sound, mouth);
    const m = midst(foreseen(target, DELAY), target, 0.4);
    const straight = unit({ x: m.x - mouth.x, y: m.y - mouth.y, z: m.z - mouth.z }, boss.forward);
    const dir = spin(straight, Math.sin(((t - from) / (to - from) - 0.5) * Math.PI) * swing * RAD * run.side);
    spray(dimension, sprite, mouth, dir, { n: density, speed: range * 1.25, spread: range * 0.16, size, ticks: 18 });
    if (mist && t % 3 === 0) spray(dimension, mist, { x: mouth.x + dir.x * 3, y: mouth.y + dir.y * 3, z: mouth.z + dir.z * 3 }, dir, { n: 3, speed: range * 0.8, spread: range * 0.2, size: size * 1.2, ticks: 22 });
    if (t % every === 0) boss.hit(boss.cone(mouth, dir, range, half), { damage, afflict, push, from: mouth });
  },
}, more);

/**
 * Strahl: `load` Ticks lädt er (eine dünne Linie zeigt, wohin), dann brennt ein Strahl, der dem Ziel höchstens `track` Grad je Tick folgt – seitlich laufen
 * hilft. Wände halten ihn auf. `width`: halbe Breite des Treffers; `single`: trifft jeden nur einmal.
 */
export const beam = ({ sprite = "glow", color, damage = 5, range = 26, width = 0.9, load = 24, last = 50, every = 5, track = 1.4, thick = 0.45, afflict, push, spot = "mouth", charging = ["WARDEN_SONIC_CHARGE", 2, 1.2], sound, single = false, end, ...more }) => attack({
  clip: "breath", ticks: load + last + 10, cooldown: 220, turn: load, steady: true, weight: when(5, { near: 4, far: range, angle: 90 }),
  tick(boss, target, t, run) {
    const { dimension } = boss, from = spotOf(boss, spot, target), tone = color ?? boss.color;
    if (t === 0) noise(boss, charging, from);
    if (t > load + last) return;
    const m = midst(foreseen(target), target), want = unit({ x: m.x - from.x, y: m.y - from.y, z: m.z - from.z }, boss.forward);
    run.dir = run.dir ? steer(run.dir, want, (t < load - 6 ? 8 : t < load ? 0 : track) * RAD) : want;
    const far = Math.max(1, wallAt(dimension, from, run.dir, range) ?? range);
    const to = { x: from.x + run.dir.x * far, y: from.y + run.dir.y * far, z: from.z + run.dir.z * far };
    if (t < load) {
      if (t % 3 === 0) line(dimension, "glow", from, to, { n: far * 1.5, color: tone, size: 0.1, ticks: 4, spread: 0.02 });
      burst(dimension, "glow", from, { n: 2, radius: 1.2 - t / load, speed: -1.5, color: tone, size: 0.25, ticks: 8 });
      return;
    }
    if (t === load) noise(boss, sound, from);
    boss.turnTo({ x: from.x + run.dir.x * 10, y: 0, z: from.z + run.dir.z * 10 }, 6);
    if (t % 2 === 0) {
      line(dimension, sprite, from, to, { n: far * 3, color: tone, size: thick, ticks: 3, spread: 0.08, glow: true });
      if (sprite === "glow") light(dimension, from, to, { wide: thick * 0.28, ticks: 4 });       // heller Kern
    }
    if (t % 4 === 0) burst(dimension, "star", to, { n: 6, speed: 4, color: tone, size: 0.25 });
    if (single || t % every === 0) boss.hit(boss.foes.all().filter(e => segmentDistance(midst(foreseen(e), e), from, to) < width + 0.4), { damage, afflict, push, from, once: single ? (run.once ??= new Set()) : undefined });
    if (t === load + last) end?.(boss, to);
  },
}, more);

/**
 * Salve: `count` Geschosse (Arten: core/shots.js), eines alle `every` Ticks ab Tick `first`, mit Vorhalt; `fan`: so viele zugleich, `angle` Grad auseinander.
 */
export const volley = ({ shot = "fireball", count = 4, first = 14, every = 8, speed = 1.4, damage = 9, fan = 1, angle = 12, lead = 10, spread = 0.06, spot = "mouth", sound = ["BLAZE_SHOOT", 3, 0.5], more: extra, ...more }) => attack({
  clip: "volley", ticks: boss => first + 4 + amount(count, boss) * every, cooldown: 110, turn: 999, where: "any", weight: (boss, target, d) => (boss.flying || d > 10 ? 5 : 1),
  tick(boss, target, t) {
    if (t < first || (t - first) % every || (t - first) / every >= amount(count, boss)) return;
    const from = spotOf(boss, spot, target), n = amount(fan, boss);
    const straight = aimed(from, target, lead, spread);
    fanOut(from, straight, n, angle).forEach(({ at, dir }, i) => shoot(boss, shot, at, dir, speed, amount(damage, boss), typeof extra === "function" ? extra(boss, target, i) : extra));
    noise(boss, sound, from);
  },
}, more);
