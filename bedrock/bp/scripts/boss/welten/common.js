// Was die Bosse der Welten gemeinsam brauchen: Himmelswacht je Boss, Einschlag, Ruck zum Boss, Diener auf den Gegner hetzen, Schwellen des Lebens.
import { AFFLICT, fx, give, groundY, middle, unit } from "../core/index.js";
import { alive } from "../../core/combat.js";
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
  glitch: { tier: 2, color: 0x20e8ff, sprite: "pixel" },
  void: { tier: 2, color: 0xb45aff, sprite: "void", rider: curse("wither", 100, 1) },
  maw: { tier: 3, color: 0xff3a5a, sprite: "shadow", rider: reel(1.3) },
  creator: { tier: 3, color: 0xffd24a, sprite: "star", rider: all(curse("weakness", 160, 1), curse("glowing", 160)) },
  priest: { tier: 2, color: 0xff6a1a, sprite: "flame", rider: all(e => AFFLICT.burn(e, 6), reel(1)) },
  phase: { tier: 2, color: 0x3fe6cc, sprite: "void", rider: all(curse("slowness", 80, 2), reel(1.1)) },
  echo: { tier: 2, color: 0x29dfeb, sprite: "sound", rider: all(curse("nausea", 120), reel(1)) },
  wind: { tier: 2, color: 0x62dbe8, sprite: "wind", rider: all(curse("nausea", 120), curse("slowness", 80), reel(1)) },
  serpent: { tier: 2, color: 0x3fd98a, sprite: "spore", rider: all(curse("poison", 120, 1), curse("slowness", 80, 1), reel(0.9)) },
};

/** Diese Bosse werden in Java mit sinkendem Leben weder stärker noch schneller – nur der Zorn (Fury) legt zu. */
export const STEADY = { power: () => 1, tempo: () => 1 };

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
  boss.during(life, i => {
    at = boss.ground({ x: at.x + dir.x * speed, y: at.y, z: at.z + dir.z * speed }, 1.6, 5);
    if (i % 2 === 0) {
      const tip = x => ({ x: at.x + side.x * x * half - dir.x * 1.3 * x * x, y: at.y + 0.35, z: at.z + side.z * x * half - dir.z * 1.3 * x * x });
      for (const [a, b] of [[-1, -0.35], [-0.35, 0.35], [0.35, 1]]) fx.line(dimension, sprite, tip(a), tip(b), { n: span * 1.3, size: 0.42, ticks: 5, up: 0.4, spread: 0.06, color });
    }
    for (const e of boss.around(at, half + 1.4, 2)) {
      const x = e.location.x - at.x, z = e.location.z - at.z, across = (x * side.x + z * side.z) / half, along = x * dir.x + z * dir.z + 1.3 * across * across;
      if (Math.abs(across) > 1.12 || along < -1.1 || along > 0.9 || e.location.y - at.y > 1.1) continue;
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

/** Hetzt einen gerufenen Diener auf seinen Gegner: Ein Nadelstich in dessen Namen, und er wehrt sich – auch friedliche Tiere, auch unter Wasser. */
export function rouse(mob, target) {
  if (!alive(mob) || !alive(target)) return;
  const health = mob.getComponent("minecraft:health"), before = health?.currentValue;
  mob.applyDamage(0.01, { cause: "entityAttack", damagingEntity: target });
  if (health && mob.isValid) health.setCurrentValue(before);
  mob.target = target;
}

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
