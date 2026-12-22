// Was Trolle, Zyklopen und Steinwesen werfen: Brocken, die er vorher über dem Kopf stemmt, Splitter, Steine von der Decke.
import { defineShot, fx, lob, shoot } from "../core/index.js";
import { flat, ill, rand } from "./tools.js";

const FALL = 0.05;
defineShot("splitter", { entity: "kingdomsatwar:monster_shot", look: 5, size: 0.5, radius: 0.9, seconds: 1, falls: 0.04, trail: "dust", push: 0.3, hit: ill("slowness", 20, 1), sound: ["STONE_BREAK", 1.2, 0.8] });
const boulder = more => ({
  entity: "kingdomsatwar:troll_boulder", size: 1.2, radius: 2.4, falls: FALL, trail: "dust", push: 1, sound: ["GENERIC_EXPLODE", 1.8, 0.7],
  burst({ boss, split }, at) {
    const { dimension } = boss;
    fx.blast(dimension, { ...at, y: at.y + 0.3 });
    fx.burst(dimension, "dust", at, { n: 40, radius: 0.8, speed: 6, size: 0.5, ticks: 20 });
    fx.wave(dimension, at, 0.4, 2.6, 7, { color: 0xc8b8a0, sprite: "dust" });
    boss.sound("kingdomsatwar:entity.cave_troll.smash", 2.4, 0.65, at);
    // in Rage fliegen Splitter weiter
    for (let i = 0; split && i < 5; i++) {
      const a = i * Math.PI * 2 / 5 + rand(0, 0.5);
      shoot(boss, "splitter", { x: at.x, y: at.y + 0.7, z: at.z }, { x: Math.cos(a) * 0.38, y: rand(0.42, 0.54), z: Math.sin(a) * 0.38 }, 0.62, 4);
    }
  },
  ...more,
});
defineShot("brocken", boulder());
defineShot("deckenstein", boulder({ radius: 1.5, push: 0.3, sound: ["STONE_BREAK", 2, 0.6], burst({ boss }, at) {
  fx.burst(boss.dimension, "dust", at, { n: 24, radius: 0.5, speed: 4.5, size: 0.4, ticks: 18 });
  boss.sound("kingdomsatwar:entity.cave_troll.smash", 1.4, 0.95, at);
} }));

/** Er hält etwas über sich (ein Wesen, das `at(boss)` jeden Tick folgt), bis `drop()` oder das Ende des Angriffs. */
export function hoist(boss, id, at) {
  let e;
  try {
    e = boss.dimension.spawnEntity(id, at(boss));
  } catch {
    return { drop() {} };
  }
  const held = { entity: e, drop() {
    if (e.isValid) e.remove();
  } };
  boss.during(120, () => {
    if (!e.isValid) return false;
    e.clearVelocity();
    e.teleport(at(boss));
    return true;
  }, held.drop);
  return held;
}

/** Wirft im Bogen auf eine Stelle, `speed` Blöcke je Tick, mit Vorhalt auf den Läufer. */
export function hurl(boss, kind, from, target, speed, damage, more = {}) {
  const v = target.getVelocity?.() ?? { x: 0, z: 0 }, l = target.location ?? target;
  const to = { x: l.x + v.x * 8, y: l.y + 0.2, z: l.z + v.z * 8 };
  const d = lob(from, to, Math.max(9, Math.round(flat(from, to) / speed)), FALL);
  return shoot(boss, kind, from, d, Math.hypot(d.x, d.y, d.z), damage, more);
}

/** Ein Stein löst sich von der Decke (oder fällt aus der Luft), höchstens `high` Blöcke hoch. */
export function rockfall(boss, at, damage, high = 9) {
  const roof = boss.dimension.getBlockFromRay({ x: at.x, y: at.y + 1, z: at.z }, { x: 0, y: 1, z: 0 }, { includePassableBlocks: false, maxDistance: high });
  const y = roof ? roof.block.y - 0.9 : at.y + high;
  fx.burst(boss.dimension, "dust", { ...at, y }, { n: 6, radius: 0.4, speed: 0.6, lift: -3, ticks: 18 });
  return shoot(boss, "deckenstein", { x: at.x, y: Math.max(at.y + 2, y), z: at.z }, { x: 0, y: -1, z: 0 }, 0.3, damage);
}

/** Staub rieselt von der Decke. */
export function crumble(boss, at, radius) {
  for (let i = 0; i < 5; i++) {
    const p = { x: at.x + rand(-radius, radius), y: at.y + 6, z: at.z + rand(-radius, radius) };
    fx.burst(boss.dimension, "dust", p, { n: 4, radius: 0.5, speed: 0.4, lift: -4, ticks: 24 });
  }
}
