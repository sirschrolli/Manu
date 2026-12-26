// Am Boden: Stoßwelle, Ring, Ausbruch, Regen von oben, Felder, die liegen bleiben.
import { over } from "../../core/body.js";
import { flat, randInt } from "../../core/vec.js";
import { circle, DELAY, disc, lane, ring, wave } from "../core/fx.js";
import { impact } from "../core/fury.js";
import { shoot } from "../core/shots.js";
import { RAD, spin, unit } from "../core/space.js";
import { amount, attack, noise, when } from "./base.js";

/** So hoch muss man sein, wenn die Front einer Stoßwelle kommt. */
const LEAP = 0.5;
/**
 * Stoßwelle: Sie läuft vom Aufprall nach außen, und jeden am Boden trifft sie, wenn ihre Front bei ihm ist – außen schwächer. Wer weit genug weg steht, springt
 * darüber. (In Java trifft sie alle auf einmal, während man die Welle noch kommen sieht.) `core`: So weit um die Mitte trifft der Aufprall selbst, da hilft kein
 * Sprung; `speed`: Blöcke je Tick.
 */
export function shockwave(boss, center, radius, damage, { launch = 0.6, push = 1.2, dust = "dust", color = 0xffffff, afflict, core = Math.min(radius, 5), speed = 1 } = {}) {
  const ticks = Math.max(6, Math.round((radius - 1) / speed)), once = new Set();
  wave(boss.dimension, center, 1, radius, ticks, { color, sprite: dust });
  ring(boss.dimension, dust, center, radius * 0.4, { n: 40, grow: 7, up: 2, size: 0.5, ticks: 18 });
  const strike = (near, far, high) => {
    for (const e of boss.around(center, far, 4)) {
      const l = e.location, d = flat(l, center);
      if (d < near || once.has(e.id) || (!e.isOnGround && l.y - center.y >= high)) continue;
      const f = 1 - d / radius * 0.5;
      boss.hit([e], { damage: damage * f, push: [push * f, launch * f], from: center, afflict, once });
    }
  };
  strike(0, core, 1.5);
  if (radius <= core) return;
  boss.during(ticks + DELAY + 1, i => {
    const far = 1 + (i - DELAY) * (radius - 1) / ticks;
    if (far > core) strike(Math.max(core, far - 1.6), Math.min(radius, far), LEAP);
  });
}

/** Stampfen: bei Tick `hit` eine Stoßwelle um `spot` (Punkt am Körper); vorher zeigt ein Kreis, wo der Aufprall selbst trifft – dahinter hilft ein Sprung. */
export const stomp = ({ hit = 20, spot = [0, 0, 3], radius = 10, damage = 10, launch = 0.9, sound = ["GENERIC_EXPLODE", 3, 0.5], dust, afflict, color, ...more }) => attack({
  clip: "stomp", ticks: hit + 20, cooldown: 140, weight: (boss, target, d) => (boss.around(boss.pos, radius, 4).length >= 2 ? 6 : d < radius - 2 ? 2 : 0),
  tick(boss, target, t) {
    if (t === Math.max(0, hit - 13)) circle(boss.dimension, boss.ground(boss.point(...spot)), Math.min(radius, 5), Math.min(hit, 13), { color: color ?? boss.color });
    if (t !== hit) return;
    const c = { ...boss.point(...spot), y: boss.pos.y };
    noise(boss, sound, c);
    boss.shake(40, 0.8, 18);
    shockwave(boss, c, radius, damage, { launch, dust, afflict, color });
  },
}, more);

/** Ring: läuft ab Tick `load` in `spread` Ticks von `r0` nach `radius`; wer darüber springt oder höher als `jump` Blöcke steht, bleibt unversehrt. `count` Ringe nacheinander. Er trifft, wenn man ihn bei sich sieht (DELAY). */
export const nova = ({ load = 20, spread = 24, r0 = 3, radius = 20, damage = 12, jump = 1.2, band = 1.6, push = [1.4, 0.5], afflict, sprite, color, count = 1, gap = 14, charging = ["BEACON_POWER_SELECT", 3, 0.5], sound = ["GENERIC_EXPLODE", 4, 0.6], ...more }) => attack({
  clip: "ring", ticks: boss => load + spread + (amount(count, boss) - 1) * gap + 4 + DELAY, cooldown: 240, weight: when(7, { far: radius }),
  start(boss, target, run) {
    run.hit = new Set();
  },
  tick(boss, target, t, run) {
    if (t < load) {
      if (t === 2) noise(boss, charging);
      if (t % 4 === 0) ring(boss.dimension, sprite ?? boss.def.element, { ...boss.pos, y: boss.pos.y + 1 }, boss.body.width * 0.5 + 3, { n: 14, grow: -6, up: 2, ticks: 10, size: 0.4 });
      return;
    }
    if (t === load) {
      run.center = boss.ground(boss.pos);
      boss.shake(50, 0.6, 15);
    }
    for (let k = 0; k < amount(count, boss); k++) {
      const i = t - load - k * gap;
      if (i < 0 || i > spread + DELAY) continue;
      if (i === 0) {
        noise(boss, sound, run.center);
        wave(boss.dimension, run.center, r0, radius, spread, { color: color ?? boss.color, sprite: sprite ?? boss.def.element });
      }
      if (i < DELAY) continue;
      const r = r0 + (i - DELAY) * (radius - r0) / spread;
      for (const e of boss.around(run.center, r + 1, 3)) {
        if (flat(e.location, run.center) <= r - band || over(e, run.center.y, jump) || run.hit.has(`${e.id}#${k}`)) continue;
        run.hit.add(`${e.id}#${k}`);
        boss.hit([e], { damage: amount(damage, boss), push, from: run.center, afflict });
      }
    }
  },
}, more);

/**
 * Ausbruch: `waves`-mal glüht es unter jedem Gegner (und an `extra` weiteren Stellen) `warn` Ticks lang, dann bricht das Element hervor.
 * `struck(boss, ort)`: was dort noch geschieht (Säulen aus Eis, Ranken …); `show(boss, ort)` ersetzt das Bild des Einschlags. `lead`: so viele Ticks
 * zielt er in Laufrichtung voraus, `most`: höchstens so viele Gegner.
 */
export const eruption = ({ element, waves = 2, first = 12, warn = 16, gap = 22, radius = 2.4, range = 36, extra = 3, damage = 12, up = 1.1, tall = 3, afflict, sound = ["GENERIC_EXPLODE", 3, 0.4], quake = 0.5, size = 1.4, show, struck, lead = 0, most = 12, ...more }) => attack({
  clip: "erupt", ticks: boss => first + 18 + amount(waves, boss) * gap, cooldown: 200, turn: 10, weight: when(4, { far: range }),
  tick(boss, target, t, run) {
    if (t === first) {
      noise(boss, sound);
      if (quake) boss.shake(50, quake, 12);
    }
    const i = t - first;
    if (i < 0 || i / gap >= amount(waves, boss)) return;
    if (i % gap === 0) {
      const { pos } = boss;
      run.spots = boss.around(pos, range, 10).slice(0, most).map(e => {
        const l = e.location, v = lead ? e.getVelocity() : { x: 0, z: 0 };
        return boss.ground({ x: l.x + v.x * lead, y: l.y, z: l.z + v.z * lead }, lead ? 3 : 1, 12);        // (unter seinen Füßen, nicht oben auf der Säule der ersten Welle)
      });
      for (let k = 0; k < amount(extra, boss); k++) {
        const a = Math.random() * Math.PI * 2, r = 5 + Math.random() * 18;
        run.spots.push(boss.ground({ x: pos.x + Math.cos(a) * r, y: pos.y, z: pos.z + Math.sin(a) * r }));
      }
      for (const spot of run.spots) circle(boss.dimension, spot, radius, warn, { color: boss.color, sprite: element ?? boss.def.element });
    }
    if (i % gap !== warn) return;
    for (const spot of run.spots) {
      if (show) show(boss, spot);
      else impact(boss.dimension, element ?? boss.def.element, spot, size, { quiet: false });
      struck?.(boss, spot);
      boss.hit(boss.around(spot, radius, tall), { damage, afflict, push: [0, up], from: spot });
    }
  },
}, more);

/** So viele Ticks vorher steht fest, wohin eine Reihe läuft, und ihre Bahn liegt am Boden. */
const AIMED = 7;
/**
 * Reihe: Ab Tick `first` bricht es in einer Linie auf das Ziel zu aus dem Boden, einen Block je Tick. `angles(boss)`: Winkel der Reihen in Grad (eine
 * gerade, weitere im Fächer), `show(boss, ort, i)`: was dort aufragt. Schon beim Ausholen (AIMED) liegt die Bahn da, auf der sie laufen wird.
 */
export const row = ({ first = 12, spot = [0, 0, 5], from = 3, length = 30, angles = [0], wide = 1.7, tall = 3, damage = 10, up = 1, along = 0.3, afflict, show, sound = ["GENERIC_EXPLODE", 2.5, 0.5], quake = 0.5, ...more }) => attack({
  clip: "erupt", ticks: first + length + 10, cooldown: 170, turn: first - AIMED, weight: when(6, { near: 6, far: length, angle: 50 }),
  start(boss, target, run) {
    run.hit = new Set();
  },
  tick(boss, target, t, run) {
    const { dimension } = boss;
    if (t === first - AIMED) {
      run.from = boss.ground(boss.point(...spot));
      const d = unit({ x: target.location.x - run.from.x, y: 0, z: target.location.z - run.from.z }, boss.forward);
      run.dirs = amount(angles, boss).map(a => spin(d, a * RAD));
      for (const dir of run.dirs) lane(dimension, run.from, { x: run.from.x + dir.x * (from + length), y: run.from.y, z: run.from.z + dir.z * (from + length) }, wide * 0.8, AIMED + 20, { color: boss.color });
    }
    if (t === first) {
      noise(boss, sound, run.from);
      if (quake) boss.shake(45, quake, 14);
      ring(dimension, "dust", run.from, 2.4, { n: 24, grow: 5, up: 1.6, size: 0.5 });
    }
    if (t <= first || t > first + length) return;
    const i = t - first - 1, far = from + i;
    for (const d of run.dirs) {
      const p = boss.ground({ x: run.from.x + d.x * far, y: run.from.y, z: run.from.z + d.z * far }, 4, 8);
      show?.(boss, p, i);
      boss.hit(boss.around({ ...p, y: p.y + 1 }, wide, tall), { damage, once: run.hit, afflict: e => (boss.fling(e, { x: d.x * along, y: up, z: d.z * along }), afflict?.(e, boss)) });
    }
  },
}, more);

/**
 * Regen von oben: von Tick `from` bis `to` alle `every` Ticks ein Einschlag – auf einen Gegner (Anteil `aimed`) oder irgendwo im Umkreis. Mit `shot` stürzt
 * ein Geschoss aus `height` Blöcken herab, sonst schlägt das Element nach `warn` Ticks ein.
 */
export const rainfall = ({ shot, element, from = 18, to = 96, every = 5, height = 34, speed = 1.2, damage = 14, radius = 3, aimed = 0.7, scatter = 8, around = 26, warn, afflict, push = [0.4, 0.4], sound, count = 1, ...more }) => attack({
  clip: "rain", ticks: to + 14, cooldown: 320, weight: 5,
  tick(boss, target, t) {
    if (t === from - 6) noise(boss, sound);
    if (t < from || t > to || (t - from) % every) return;
    for (let k = 0; k < amount(count, boss); k++) {
      const foes = boss.foes.all(), c = boss.arena;
      let spot;
      if (foes.length && Math.random() < aimed) {
        const l = foes[randInt(0, foes.length - 1)].location;
        spot = { x: l.x + (Math.random() - 0.5) * scatter, y: l.y, z: l.z + (Math.random() - 0.5) * scatter };
      } else {
        const a = Math.random() * Math.PI * 2, r = 4 + Math.random() * around;
        spot = { x: c.x + Math.cos(a) * r, y: c.y + 4, z: c.z + Math.sin(a) * r };
      }
      spot = boss.ground(spot, 6, 20);
      const fall = warn ?? Math.round(height / speed);
      circle(boss.dimension, spot, radius, fall, { color: boss.color });
      if (shot) {
        const at = { x: spot.x + 8 * (Math.random() - 0.5), y: spot.y + height, z: spot.z + 8 * (Math.random() - 0.5) };
        shoot(boss, shot, at, { x: spot.x - at.x, y: spot.y - at.y, z: spot.z - at.z }, speed, damage);
      } else {
        boss.after(fall, () => {
          impact(boss.dimension, element ?? boss.def.element, spot, radius * 0.5);
          boss.hit(boss.around(spot, radius, 3), { damage, afflict, push, from: spot });
        });
      }
    }
  },
}, more);

/**
 * Ein Feld, das liegen bleibt (Glut, Gift, Eis): `ticks` lang bekommt alle `every` Ticks Schaden, wer darin steht. `follow()`: neue Mitte je Tick;
 * `radius` darf eine Funktion der vergangenen Ticks sein (es schrumpft).
 */
export function field(boss, at, { radius = 2.5, ticks = 100, every = 10, damage = 2, sprite, color, afflict, tall = 2, follow, sound } = {}) {
  let center = at;
  noise(boss, sound, at);
  boss.during(ticks, i => {
    center = follow?.(center, i) ?? center;
    const r = typeof radius === "function" ? radius(i) : radius;
    if (i % 10 === 0) {
      disc(boss.dimension, sprite ?? boss.def.element, { ...center, y: center.y + 0.1 }, r, { n: r * r * 1.2 + 4, up: 0.7, ticks: 16, size: 0.35, color });
      if (i % 20 === 0) ring(boss.dimension, "glow", { ...center, y: center.y + 0.1 }, r, { n: r * 5, ticks: 22, size: 0.16, color: color ?? boss.color });
    }
    if (i % every === every - 1) boss.hit(boss.around(center, r, tall), { damage, afflict });
  });
}
