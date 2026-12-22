// Geschosse der Bosse: Feuerbälle, Meteore, Eisspeere, Felsbrocken, Seelenpfeile … Sie zerplatzen beim Aufprall, machen nichts kaputt und treffen
// im Umkreis nur Gegner des Bosses (BossProjectile in Java).
//
//   shoot(boss, "fireball", from, dir, 1.4, 9)          Richtung (Länge egal), Blöcke je Tick, Schaden
//   aim(boss, target, from, 10)                          Richtung mit Vorhalt (Ticks)
import { system, world } from "@minecraft/server";
import { LOOKS } from "../../data/looks.js";
import { alive } from "../../core/combat.js";
import { every, report } from "../../core/time.js";
import { dist } from "../../core/vec.js";
import { AFFLICT, isPlayer, middle } from "./foes.js";
import { blast, burst, flat, sound } from "./fx.js";
import { groundY, unit } from "./space.js";
import { free, placeFor } from "./temp.js";

/** Größe, Wirkungskreis, Dauer der Wirkung in Sekunden, fällt es (Blöcke je Tick²), Funken der Spur, Klang, Stoß. */
export const KINDS = {
  fireball: { size: 1, radius: 3, seconds: 4, trail: "flame", hit: AFFLICT.burn, sound: ["GENERIC_EXPLODE", 1.6, 0.8], big: false },
  meteor: { size: 2.2, radius: 4.2, seconds: 5, falls: 0.04, trail: "flame", hit: AFFLICT.burn, sound: ["GENERIC_EXPLODE", 3, 0.8], big: true },
  ice_spear: { size: 1, radius: 2.6, seconds: 4, trail: "frost", hit: AFFLICT.freeze, sound: ["GLASS_BREAK", 1.6, 0.7] },
  icicle: { size: 1.3, radius: 3, seconds: 4, falls: 0.04, trail: "frost", hit: AFFLICT.freeze, sound: ["GLASS_BREAK", 1.6, 0.7] },
  thorn: { size: 0.8, radius: 2.4, seconds: 5, trail: "spore", hit: AFFLICT.poison, sound: ["SWEET_BERRY_BUSH_BREAK", 1.6, 0.8] },
  seed: { size: 1, radius: 2.8, seconds: 4, falls: 0.04, trail: "spore", hit: AFFLICT.poison, sound: ["ROOTED_DIRT_BREAK", 1.6, 0.6], brambles: true },
  boulder: { size: 2.2, radius: 4, seconds: 0, falls: 0.05, trail: "dust", sound: ["GENERIC_EXPLODE", 3, 0.5], push: 1.4, big: true },
  rolling: { size: 2, radius: 3, seconds: 0, rolls: true, trail: "dust", sound: ["GENERIC_EXPLODE", 3, 0.5], push: 1.4 },
  spark: { size: 1.1, radius: 3.2, seconds: 2, trail: "spark", hit: AFFLICT.stun, sound: ["LIGHTNING_BOLT_IMPACT", 1.6, 1.2] },
  bubble: { size: 1.5, radius: 3.2, seconds: 4, trail: "water", hit: AFFLICT.soak, sound: ["GENERIC_SPLASH", 1.6, 0.6], push: 1 },
  soul_bolt: { size: 1.1, radius: 3, seconds: 3, trail: "shadow", hit: AFFLICT.wither, sound: ["SCULK_SHRIEKER_SHRIEK", 1.2, 1.4] },
};
/** Weitere Arten anmelden (eigenes Wesen über `entity`, seine Gestalt als Nummer über `look`, eigene Folgen über `burst(shot, ort)`). */
export const defineShot = (name, kind) => void (KINDS[name] = { size: 1, radius: 2.5, seconds: 0, trail: "glow", ...kind });

const flying = new Map();

export function shoot(boss, name, from, dir, speed, damage, more = {}) {
  const kind = KINDS[name], id = kind.entity ?? "kingdomsatwar:boss_projectile";
  const d = unit(dir);
  try {
    const entity = boss.dimension.spawnEntity(id, from);
    const looks = LOOKS[id.split(":")[1]];
    const look = typeof kind.look === "number" ? kind.look : looks?.findIndex(keys => keys.includes(more.look ?? name)) ?? -1;
    if (look > 0) entity.setProperty("kingdomsatwar:look", look);
    const shot = { entity, id: entity.id, boss, name, kind, damage: damage * boss.power, born: system.currentTick, at: from, v: { x: d.x * speed, y: d.y * speed, z: d.z * speed }, ...more };
    const flight = entity.getComponent("minecraft:projectile");
    if (kind.rolls || kind.guided || more.guide) {
      shot.steered = true;                              // das Script führt es selbst
    } else if (flight) {
      flight.owner = boss.entity;
      flight.gravity = kind.falls ?? 0;
      flight.shoot(shot.v, { uncertainty: 0 });
    } else shot.steered = true;
    flying.set(shot.id, shot);
    return shot;
  } catch (error) {
    report(`Geschoss ${name}`, error);
    return undefined;
  }
}

/** Richtung vom Maul zum Ziel mit Vorhalt und etwas Streuung. */
export function aim(from, target, lead = 10, spread = 0.06) {
  const v = target.getVelocity(), m = middle(target);
  const d = unit({ x: m.x + v.x * lead - from.x, y: m.y - from.y, z: m.z + v.z * lead - from.z });
  const r = () => (Math.random() - 0.5) * spread;
  return unit({ x: d.x + r(), y: d.y + r(), z: d.z + r() });
}

/** Der Wurf, mit dem ein fallendes Geschoss nach `ticks` am Ziel ankommt: Geschwindigkeit in Blöcken je Tick. */
export const lob = (from, to, ticks, gravity = 0.05) => ({ x: (to.x - from.x) / ticks, y: (to.y - from.y) / ticks + gravity * (ticks + 1) / 2, z: (to.z - from.z) / ticks });

export function explode(shot, at) {
  if (!flying.delete(shot.id)) return;
  const { boss, kind } = shot;
  if (shot.entity.isValid) shot.entity.remove();
  if (!boss.valid) return;
  const { dimension } = boss, r = kind.radius;
  if (kind.burst) kind.burst(shot, at);
  else {
    if (kind.big || kind.hit === AFFLICT.burn) blast(dimension, at);
    burst(dimension, kind.trail, at, { n: 26, radius: r * 0.3, speed: 5, size: 0.4, ticks: 18 });
    flat(dimension, "glow", at, r * 0.4, r, 8, { color: 0xffffff, alpha: 0.35 });
    if (kind.brambles) brambles(dimension, at);
  }
  if (kind.sound) sound(dimension, kind.sound[0], at, kind.sound[1], kind.sound[2] + (Math.random() - 0.5) * 0.15);
  for (const e of boss.foes.all()) {
    const d = dist(middle(e), at);
    if (d > r + 0.5) continue;
    const f = Math.max(0.35, 1 - d / (r + 0.5));
    if (shot.touched?.has(e.id)) continue;
    if (isPlayer(e)) boss.join(e);
    e.applyDamage(shot.damage * f, { cause: "entityAttack", damagingEntity: boss.entity });
    if (kind.seconds) kind.hit?.(e, kind.seconds);
    kind.after?.(e, shot);
    boss.push(e, at, (kind.push ?? 0.7) * f, 0.4 * f);
  }
  shot.done?.(at);
}

/** Dornengestrüpp rund um den Einschlag, verschwindet nach zehn Sekunden. */
function brambles(dimension, at) {
  for (let x = -1; x <= 1; x++) {
    for (let z = -1; z <= 1; z++) {
      if (Math.random() > 0.6) continue;
      const y = groundY(dimension, { x: at.x + x, y: at.y, z: at.z + z }, 2, 4);
      if (y === undefined) continue;
      const spot = { x: at.x + x, y, z: at.z + z };
      if (free(dimension, spot)) placeFor(dimension, spot, "kingdomsatwar:bramble", 200);
    }
  }
}

every(1, () => {
  for (const shot of flying.values()) {
    const { entity, kind, boss } = shot;
    if (!boss.valid || system.currentTick - shot.born > (kind.life ?? 200)) {
      flying.delete(shot.id);
      if (entity.isValid) entity.remove();
      continue;
    }
    if (!entity.isValid) {                              // eingeschlagen, ohne dass wir das Ereignis bekamen
      explode(shot, shot.at);
      continue;
    }
    shot.age = (shot.age ?? 0) + 1;
    if (shot.steered) {
      if (!guide(shot)) continue;
    } else shot.at = entity.location;
    if (kind.trail && shot.age % 2 === 0) burst(boss.dimension, kind.trail, shot.at, { n: kind.size > 1.5 ? 4 : 2, radius: kind.size * 0.35, speed: 0.4, size: kind.size * 0.3, ticks: 12 });
    kind.fly?.(shot);
  }
}, "Geschosse der Bosse");

/** Geführte Geschosse: rollen über den Boden oder folgen `guide(shot)`; falsch, wenn sie eingeschlagen sind. */
function guide(shot) {
  const { boss, kind, entity } = shot, { dimension } = boss;
  shot.guide?.(shot);
  if (kind.falls && !kind.rolls) shot.v.y -= kind.falls;
  const next = { x: shot.at.x + shot.v.x, y: shot.at.y + shot.v.y, z: shot.at.z + shot.v.z };
  if (kind.rolls) {
    const g = groundY(dimension, next, 1.3, 3);
    const wall = dimension.getBlock({ x: next.x, y: shot.at.y + 1.3, z: next.z });
    if (g === undefined || (wall && !wall.isAir && !wall.isLiquid) || g - shot.at.y > 1.3) return explode(shot, shot.at), false;
    next.y = Math.max(g, shot.at.y - 0.8);
  } else if (!kind.ghost) {
    const inside = dimension.getBlock(next);
    if (inside && !inside.isAir && !inside.isLiquid && groundY(dimension, next, 0.5, 1) !== undefined) return explode(shot, shot.at), false;
  }
  for (const e of boss.foes.all()) {
    if (dist(middle(e), { x: next.x, y: next.y + (kind.rolls ? 1 : 0), z: next.z }) < kind.size * 0.5 + 0.7) return explode(shot, next), false;
  }
  shot.at = next;
  entity.teleport(next, { rotation: { x: 0, y: Math.atan2(-shot.v.x, shot.v.z) * 180 / Math.PI } });
  return true;
}

/** Findet zu einem Treffer unser Geschoss (die Kennung gibt es auch noch, wenn das Wesen schon fort ist). */
function landed(event) {
  let id;
  try {
    id = event.projectile?.id;
  } catch {
    id = undefined;
  }
  const shot = flying.get(id) ?? [...flying.values()].find(s => !s.steered && dist(s.at, event.location) < 4);
  if (shot && !shot.steered) explode(shot, event.location);
}
world.afterEvents.projectileHitBlock.subscribe(landed);
world.afterEvents.projectileHitEntity.subscribe(event => {
  const hit = event.getEntityHit()?.entity;
  if (hit?.isValid && !alive(hit)) return;
  landed(event);
});

/** Nimmt alle Geschosse eines Bosses fort. */
export function clearShots(boss) {
  for (const shot of flying.values()) {
    if (shot.boss !== boss) continue;
    flying.delete(shot.id);
    if (shot.entity.isValid) shot.entity.remove();
  }
}
export const shotsOf = boss => [...flying.values()].filter(shot => shot.boss === boss);
