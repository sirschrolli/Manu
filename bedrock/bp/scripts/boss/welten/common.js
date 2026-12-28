// Was die Bosse der Welten gemeinsam brauchen: Himmelswacht je Boss, Einschlag, Ruck zum Boss, Diener auf den Gegner hetzen, Schwellen des Lebens.
import { MolangVariableMap, system } from "@minecraft/server";
import { AFFLICT, fx, give, groundY, middle, over, toGround, unit } from "../core/index.js";
import { alive } from "../../core/combat.js";
import { nudge } from "../../core/nudge.js";
import { dist, flat } from "../../core/vec.js";

/** Ein Ruck zum Boss hin (die Kette des Schmieds, die Schwere des Sterns, der Sog des Schlunds) – für die Himmelswacht. */
const reel = strength => (victim, boss) => {
  const c = boss.center, l = victim.location, d = { x: c.x - l.x, y: c.y - l.y, z: c.z - l.z };
  if (Math.hypot(d.x, d.y, d.z) < 3) return;
  const v = unit(d);
  boss.fling(victim, { x: v.x * strength, y: Math.min(v.y * strength, 0.1) - 0.25, z: v.z * strength });
};
const all = (...riders) => (e, boss) => riders.forEach(fn => fn(e, boss));
const curse = (id, ticks, level = 0) => e => give(e, id, ticks, level);

/** Die Himmelswacht je Boss (SkyTheme und SkyBoltEntity in Java): Stufe, Farbe, Funken, Zugabe des Treffers. */
export const SKY = {
  reef: { tier: 1, color: 0x3fe0c0, sprite: "water", rider: all(e => e.extinguishFire(false), curse("slowness", 100, 1)) },
  moth: { tier: 1, color: 0xe6c8ff, sprite: "star", rider: curse("slowness", 60, 3) },
  mystik: { tier: 2, color: 0xff5ab4, sprite: "star", rider: all(curse("blindness", 50), (e, boss) => fx.burst(boss.dimension, "smoke", middle(e), { n: 20, radius: 0.6, speed: 1 })) },
  forge: { tier: 2, color: 0xff8a2a, sprite: "flame", rider: all(e => AFFLICT.burn(e, 4), reel(0.9)) },
  star: { tier: 2, color: 0xbfd0ff, sprite: "star", rider: all(curse("glowing", 160), reel(0.8)) },
  glitch: { tier: 2, color: 0x20e8ff, sprite: "pixel", rider: toGround, says: "message.kingdomsatwar.sky_ward.no_fly" },      // „Fliegen ist auf diesem Server nicht erlaubt.“
  void: { tier: 2, color: 0xb45aff, sprite: "void", rider: curse("wither", 100, 1) },
  maw: { tier: 3, color: 0xff3a5a, sprite: "shadow", rider: reel(1.3) },
  creator: { tier: 3, color: 0xffd24a, sprite: "star", rider: all(curse("weakness", 160, 1), curse("glowing", 160)) },
  priest: { tier: 2, color: 0xff6a1a, sprite: "flame", rider: all(e => AFFLICT.burn(e, 6), reel(1)) },
  phase: { tier: 2, color: 0x3fe6cc, sprite: "void", rider: all(curse("slowness", 80, 2), reel(1.1)) },
  echo: { tier: 2, color: 0x29dfeb, sprite: "sound", rider: all(curse("nausea", 120), reel(1)) },
  wind: { tier: 2, color: 0x62dbe8, sprite: "wind", rider: all(curse("nausea", 120), curse("slowness", 80), reel(1)) },
  serpent: { tier: 2, color: 0x3fd98a, sprite: "spore", rider: all(curse("poison", 120, 1), curse("slowness", 80, 1), reel(0.9)) },
  keeper: { tier: 1, color: 0x9ed0ff, sprite: "frost", rider: all(curse("slowness", 80, 2), curse("mining_fatigue", 100, 1)) },
  ash: { tier: 1, color: 0x6fd8e8, sprite: "fire", tint: 0x6fd8e8, rider: curse("wither", 120) },
  raven: { tier: 2, color: 0xe4c254, sprite: "star", rider: all(curse("slowness", 120, 1), curse("mining_fatigue", 120), reel(0.8)) },
  time: { tier: 2, color: 0xffb347, sprite: "glow", rider: all(curse("slowness", 60, 3), curse("mining_fatigue", 80, 1), reel(0.8)) },
};

/** Ein Bild, das über einem Block in der Luft steht (tools/kaw/zierrat.py): zweimal in der Sekunde neu gesetzt, und dank der Weltzeit `t` ohne Ruck. */
export function hang(dimension, id, at, values) {
  const vars = new MolangVariableMap();
  for (const key in values) vars.setFloat(`variable.${key}`, values[key]);
  vars.setFloat("variable.t", system.currentTick % 7200 / 20);
  dimension.spawnParticle(`kingdomsatwar:${id}`, at, vars);
}

/** Diese Bosse werden in Java mit sinkendem Leben weder stärker noch schneller – nur der Zorn (Fury) legt zu –, und Gift und Verdorren schaden ihnen. */
export const STEADY = { power: () => 1, tempo: () => 1, even: true, immune: [] };

/**
 * Einschlag: Schaden nach Nähe (am Rand noch `least`), alle fliegen auf und weg. `away`, `up`: Stoß; `sound`: [Name, laut, hoch]; `dust`: Funken der Welle.
 */
export function crash(boss, at, radius, damage, { away = 0.8, up = 0.6, least = 0.4, tall = 4, dust = "dust", color, quake = [26, 0.4, 12], sound, afflict, once, wave = true, cause } = {}) {
  const { dimension } = boss;
  if (quake) fx.shake(dimension, at, ...quake);
  if (sound) boss.sound(sound[0], sound[1] ?? 3, sound[2] ?? 1, at);
  if (wave) {
    fx.wave(dimension, at, 0.6, radius, 7, { color: color ?? 0xffffff, sprite: dust });
    fx.burst(dimension, dust, { ...at, y: at.y + 0.4 }, { n: 30, radius: radius * 0.35, speed: 5, lift: 3, size: 0.45, ticks: 20 });
  }
  let n = 0;
  for (const e of boss.around(at, radius + 0.5, tall)) {
    if (once?.has(e.id)) continue;
    once?.add(e.id);
    const f = Math.max(least, 1 - dist(e.location, at) / (radius + 1));
    n += boss.hit([e], { damage: damage * f, push: [away * f, up * f], from: at, afflict, cause });
  }
  return n;
}

/** Gibt einem Wesen genau diese Geschwindigkeit (Blöcke je Tick) – ziehen, festhalten, heranreißen. `y` ohne Angabe: sein Fall bleibt. */
export function drag(victim, { x, y, z }) {
  if (!alive(victim)) return;
  const v = victim.getVelocity();
  try {
    victim.applyImpulse({ x: x - v.x, y: y === undefined ? 0 : y - v.y, z: z - v.z });
  } catch {
    // reitet gerade
  }
}

/** Schleudert ihn im Bogen, damit er in `ticks` Ticks bei `to` ist. */
export const toss = (victim, to, ticks = 16) => {
  const l = victim.location;
  drag(victim, { x: (to.x - l.x) / ticks * 1.15, y: (to.y - l.y) / ticks + 0.04 * ticks, z: (to.z - l.z) / ticks * 1.15 });
};

/**
 * Eine Sichel aus Licht, Feuer oder Wind fährt dicht über den Boden (`dir`: Richtung, Länge 1): zur Seite treten oder darüber springen. Die Mitte läuft
 * voraus. `span`: Breite, `speed`: Blöcke je Tick, `life`: Ticks.
 */
export function crescent(boss, from, dir, { span = 6, speed = 0.8, life = 30, damage = 8, color = 0xffffff, sprite = "glow", push = [0.55, 0.3], afflict, cause = "magic", hit = new Set() } = {}) {
  const { dimension } = boss, half = span / 2, side = { x: -dir.z, z: dir.x };
  let at = boss.ground(from, 2, 12);
  const shown = fx.blade(dimension, at, dir, { span, speed, ticks: life, color, ground: p => boss.ground(p, 1.6, 5)?.y });
  boss.during(life + fx.DELAY, i => {
    at = boss.ground({ x: at.x + dir.x * speed, y: at.y, z: at.z + dir.z * speed }, 1.6, 5);
    const tip = (x, up) => fx.edge(at, dir, span, x, up);
    if (i % 2 === 0 && i < life) {
      // Funken lösen sich von der Schneide und bleiben glitzernd zurück
      if (shown) fx.burst(dimension, "star", tip(Math.random() * 1.8 - 0.9), { n: 3, radius: 0.35, speed: 0.4, size: 0.22, ticks: 16, color });
      else for (const [a, b] of [[-1, -0.35], [-0.35, 0.35], [0.35, 1]]) {
        fx.beam(dimension, tip(a), tip(b), { wide: 0.24, ticks: 4, color });
        fx.line(dimension, sprite, tip(a), tip(b), { n: span * 0.8, size: 0.42, ticks: 5, up: 0.4, spread: 0.06, color });
      }
    }
    if (i < fx.DELAY) return;
    const seen = { x: at.x - dir.x * speed * fx.DELAY, y: at.y, z: at.z - dir.z * speed * fx.DELAY };            // (sie trifft, wo man sie sieht)
    for (const e of boss.around(seen, half + 1.5, 2.5)) {
      const x = e.location.x - seen.x, z = e.location.z - seen.z, across = (x * side.x + z * side.z) / half, along = x * dir.x + z * dir.z - fx.BULGE * Math.max(0, 1 - across * across);
      if (Math.abs(across) > 1.1 || along < -1.2 || along > 0.8 || over(e, at.y, 1.1)) continue;
      boss.hit([e], { damage, once: hit, cause, afflict });
      if (!hit.has(`${e.id}!`)) boss.fling(e, { x: dir.x * push[0], y: push[1], z: dir.z * push[0] });
      hit.add(`${e.id}!`);
    }
  });
}

/** Ein Stern stürzt vom Himmel: `wait` Ticks nach dem Warnkreis löst er sich und schlägt nach `fall` Ticks ein. `then(boss, ort)`: was er anrichtet. */
export function fallingStar(boss, at, { wait = 20, fall = 15, height = 21, radius = 2.4, damage = 10, color = 0x9ad8ff, push = [0.6, 0.45], sound, then, warn = true } = {}) {
  const { dimension } = boss, a = Math.random() * Math.PI * 2, top = { x: at.x + Math.cos(a) * height * 0.18, y: at.y + height, z: at.z + Math.sin(a) * height * 0.18 };
  if (warn) fx.circle(dimension, at, radius, wait + fall, { color, sprite: "star" });
  const on = f => ({ x: top.x + (at.x - top.x) * f, y: top.y + (at.y - top.y) * f, z: top.z + (at.z - top.z) * f });
  boss.after(wait, () => boss.during(fall, i => {
    fx.line(dimension, "glow", on(i / fall), on((i + 1) / fall), { n: 7, size: 0.5, ticks: 7, spread: 0.08, color: 0xeaf6ff });
    if (i % 2 === 0) fx.burst(dimension, "star", on((i + 1) / fall), { n: 4, radius: 0.2, speed: 1, color });
  }, () => {
    if (sound) boss.sound(...sound, at);
    fx.burst(dimension, "star", { ...at, y: at.y + 0.4 }, { n: 26, radius: 0.5, speed: 5, lift: 1, color, ticks: 18 });
    fx.flat(dimension, "wave", at, 0.4, radius + 0.6, 8, { color });
    boss.hit(boss.around(at, radius + 0.4, 3), { damage, push, from: at, cause: "magic" });
    then?.(boss, at);
  }));
}

/**
 * Ein Schwarzes Loch in `c` zieht ein Geschoss an (alle zwei Ticks gerufen): Es biegt ab und vergeht in seinem Kern. Geworfene Waffen lässt es in Ruhe:
 * Java lässt sie als Gegenstand herausfallen, hier wüsste niemand, wessen Dreizack mit welchem Zauber es war.
 */
export function swallow(boss, shot, c) {
  if (/trident|thrown|spear/.test(shot.typeId) || shot.getComponent("minecraft:projectile")?.owner?.id === boss.entity.id) return;
  const l = shot.location, d = { x: c.x - l.x, y: c.y - l.y, z: c.z - l.z }, far = Math.hypot(d.x, d.y, d.z);
  if (far < 1.3) {
    fx.burst(boss.dimension, "glow", l, { n: 7, radius: 0.15, speed: 1, size: 0.2, color: 0xb070ff });
    return shot.remove();
  }
  const v = shot.getVelocity();
  shot.clearVelocity();
  shot.applyImpulse({ x: v.x * 0.92 + d.x / far * 0.28, y: v.y * 0.92 + d.y / far * 0.28, z: v.z * 0.92 + d.z / far * 0.28 });
}

/** Hetzt einen gerufenen Diener auf seinen Gegner: Ein Nadelstich in dessen Namen, und er wehrt sich – auch friedliche Tiere, auch unter Wasser. */
export const rouse = (mob, target) => void (alive(target) && nudge(mob, target));

/** Freie Plätze rings um den Boss (Diener, Trugbilder): `count` Punkte in `near` bis `far` Blöcken, auf festem Boden nah seiner Höhe. */
export function places(boss, count, near, far, center = boss.pos) {
  const found = [];
  for (let i = 0; i < 40 && found.length < count; i++) {
    const a = Math.random() * Math.PI * 2, r = near + Math.random() * (far - near);
    const at = boss.inside({ x: center.x + Math.cos(a) * r, y: center.y + 1, z: center.z + Math.sin(a) * r }, boss.reach - 2);
    const y = groundY(boss.dimension, at, 3, 8);
    if (y === undefined || Math.abs(y - center.y) > 5 || found.some(p => flat(p, at) < 1.6)) continue;
    found.push({ x: at.x, y, z: at.z });
  }
  while (found.length < count) found.push({ ...center });
  return found;
}

/** Etwas, das je Kampf nur einmal geschieht und auch das Speichern übersteht: `once(boss, "brut2", () => …)`. */
export function once(boss, name, fn) {
  const keep = (boss.data.keep ??= {});
  if (keep[name]) return false;
  keep[name] = 1;
  boss.dirty = true;
  fn?.();
  return true;
}
export const did = (boss, name) => !!boss.data.keep?.[name];

/**
 * Lässt den Boss ("all") oder ein Teil von ihm (`parts` in tools/kaw/bosses/welten.json: Hut, Dreizack …) verschwinden und wieder erscheinen.
 * Ist er ganz fort, trifft ihn nichts – dafür gehört `if (boss.data.hidden) return 0;` in seinen `guard`.
 */
export function conceal(boss, part = "all", on = true) {
  const i = part === "all" ? 0 : (boss.body.parts?.indexOf(part) ?? -1) + 1;
  if (part !== "all" && !i) return;
  const mask = boss.data.off ?? 0, next = on ? mask | (1 << i) : mask & ~(1 << i);
  if (!i) boss.data.hidden = on;
  if (next === mask && boss.data.off !== undefined) return;
  boss.data.off = next;
  if (boss.valid) boss.entity.setProperty("kingdomsatwar:off", next);
}
/** Alles wieder da (nach dem Laden, nach dem Kampf). */
export function reveal(boss) {
  boss.data.off = 0;
  boss.data.hidden = false;
  if (boss.valid && boss.body.parts) boss.entity.setProperty("kingdomsatwar:off", 0);
}

/**
 * Eine Welle rollt als Ring über den Boden: `from` bis `to` Blöcke, `speed` Blöcke je Tick. Wer springt, entgeht ihr. `up`, `out`: Stoß nach oben und
 * außen, `hit`: wen sie schon traf (Set, auch für mehrere Wellen zusammen), `fits(e)`: zählt nur diese.
 */
export function groundWave(boss, at, { from = 1.5, to = 14, speed = 0.65, damage = 12, up = 0.7, out = 0.6, cause = "entityAttack", color = 0xffffff, sprite = "dust", tall = 1.2, band = 0.6, afflict, hit = new Set(), sound, fits } = {}) {
  const ticks = Math.max(1, Math.round((to - from) / speed));
  if (sound) boss.sound(sound[0], sound[1] ?? 3, sound[2] ?? 1, at);
  fx.wave(boss.dimension, at, from, to, ticks, { color, sprite });
  boss.during(ticks + fx.DELAY, i => {
    const r = from + speed * (i + 1 - fx.DELAY);           // (sie trifft, wenn man sie bei sich sieht)
    if (r > from) for (const e of boss.around(at, r + 1.2, 3)) {
      const d = flat(e.location, at);
      if (hit.has(e.id) || d < r - speed - band || d > r + band || e.location.y - at.y > tall || !e.isOnGround || fits?.(e) === false) continue;
      boss.hit([e], { damage, push: [out, up], from: at, once: hit, cause, afflict });
    }
  });
}

/** Buntes Papier: vier Farben auf einmal. */
const PAPER = [0xff5ab4, 0xffd86a, 0xc88cff, 0x6adfff];
export function confetti(dimension, at, n = 40, spread = 0.6, speed = 5, colors = PAPER) {
  for (const color of colors) fx.burst(dimension, "pixel", at, { n: n / colors.length, radius: spread, speed, lift: -2.5, drag: 1.6, size: 0.17, ticks: 34, color, glow: false });
}
/** Ein heller Blitz an einer Stelle. */
export const flash = (dimension, at, color = 0xffffff, size = 2.6, ticks = 6) => fx.burst(dimension, "glow", at, { n: 2, radius: 0.05, speed: 0, size, ticks, color });

/** Zählt seine Künste mit: `since(boss, "hut")` sagt, wie viele seitdem vergangen sind (für „frühestens jede vierte“). */
export function count(boss, name) {
  boss.data.arts = (boss.data.arts ?? 0) + 1;
  (boss.data.artAt ??= {})[name] = boss.data.arts;
}
export const since = (boss, name) => (boss.data.arts ?? 0) - (boss.data.artAt?.[name] ?? -9);

/** Weißglühend, strahlend, in der Zugabe: Von da an schimmert er (Farben: SHIMMER in tools/kaw/welten.py). In seinem `tick` rufen. */
export function shine(boss, on) {
  if (!!boss.data.glanz === on || !boss.valid) return;
  boss.data.glanz = on;
  boss.entity.setProperty("kingdomsatwar:glanz", on ? 1 : 0);
}

/** Wo der `k`-te der sieben Kronensplitter steht, die den Weltenfresser binden (`c`: Mitte des Rings). */
export const shardAt = (c, k) => {
  const a = -Math.PI / 2 + (k + 0.5) * Math.PI * 2 / 7;
  return { x: Math.floor(c.x) + Math.round(Math.cos(a) * 15.5), y: Math.floor(c.y) + 1, z: Math.floor(c.z) + Math.round(Math.sin(a) * 15.5) };
};
