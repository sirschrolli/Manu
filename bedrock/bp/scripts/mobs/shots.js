// Geschosse der Monster (Java: MonsterShot, GladiatorNetEntity, ThrownWeaponEntity): ein Wesen mit vielen Gestalten. Die Flugbahn rechnet das Spiel
// (Schwere und Luftwiderstand wie in Java), Schaden und Wirkung kommen von hier, damit Rüstung, Schild und Härte gelten.
import { system, world } from "@minecraft/server";
import { effect } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { late } from "../core/lag.js";
import { every, guard, later, soon } from "../core/time.js";
import { isMonster, valid } from "./foes.js";
import { dust, sparks } from "./fx.js";
import { sound } from "../core/fx.js";
import { norm, sub } from "../core/vec.js";
import { deal, middle } from "./strike.js";
import { placeForAWhile } from "../core/temporary.js";
import { chill } from "./frost.js";

const ID = "kingdomsatwar:monster_shot";
/** Kennung des Geschosses -> { mob, kind, damage, swift (Blöcke je Tick, mit denen es losflog), hit(victim, at) } */
const flying = new Map();
/** Kennungen der Geschosse, die ein Schlag zurückschickt (`returns`, siehe unten). */
const loose = new Set();

const slow = (v, ticks, stage) => effect(v, "slowness", ticks, stage);
/**
 * Gestalt (Nummer der Eigenschaft look, siehe rp/render_controllers/monster_shot; `entity`: ein eigenes Wesen), Schwere, Farbe des Aufpralls, Klang, Wirkung auf
 * Opfer und Ort. `returns`: Ein gut gezielter Schlag schickt es zurück.
 */
export const SHOTS = {
  MUD: { look: 0, color: 0x4a3a2a, sound: ["kingdomsatwar:entity.mire_shambler.splat", 1, 1], hit: v => (slow(v, 70, 1), effect(v, "blindness", 24)) },
  MAGMA: { look: 1, color: 0xff7a1a, glow: true, sound: ["item.firecharge.use", 1, 0.9], hit: v => v.setOnFire(5, true), ground: (at, dimension) => ignite(at, dimension) },
  SOUL: { look: 20, gravity: 0, color: 0x4ad8e0, glow: true, sound: ["particle.soul_escape", 1.4, 0.8], hit: v => (v.setOnFire(3, true), slow(v, 50), effect(v, "weakness", 80)) },
  CHORUS: { look: 3, color: 0xb070ff, glow: true, sound: ["mob.endermen.portal", 0.8, 1.3] },
  WEB: { look: 4, color: 0xf0f0f0, sound: ["break.web", 1, 0.8], hit: v => (slow(v, 50, 3), web(v.location, v.dimension)), ground: (at, dimension) => web(at, dimension) },
  ROCK: { look: 5, color: 0x8a8a80, sound: ["dig.stone", 1.2, 0.7], hit: v => slow(v, 20, 1) },
  SAND: { look: 23, color: 0xd8c38a, sound: ["dig.sand", 1.2, 0.8], hit: v => (effect(v, "blindness", 45), slow(v, 40)) },
  SLIME: { look: 6, color: 0x7acc5a, sound: ["mob.slime.small", 1, 0.8], hit: v => slow(v, 70, 1) },
  SKULL: { look: 7, color: 0x3a3330, sound: ["dig.bone_block", 1.2, 0.7], hit: v => (effect(v, "wither", 100), v.setOnFire(2, true)) },
  VOID: { look: 8, color: 0xa050f0, glow: true, sound: ["mob.endermen.portal", 0.7, 0.8], hit: v => (effect(v, "nausea", 100), slow(v, 40)) },
  BONE: { look: 9, gravity: 0.012, color: 0xede6d2, sound: ["dig.bone_block", 1, 1.1] },
  SPARK: { look: 21, gravity: 0.012, color: 0xffa030, glow: true, sound: ["random.fizz", 0.7, 1.3], hit: v => v.setOnFire(3, true) },
  FROST: { look: 10, gravity: 0, color: 0xcfeeff, glow: true, sound: ["random.glass", 0.8, 1.4], hit: v => (slow(v, 60, 1), chill(v, 90, 60)) },
  CORAL: { look: 11, color: 0xe04a4a, sound: ["dig.coral", 1.2, 0.9], hit: v => slow(v, 30) },
  INK: { look: 12, color: 0x20202c, sound: ["mob.squid.ink_squirt", 0.8, 0.8], hit: v => (effect(v, "blindness", 50), slow(v, 30)) },
  NECRO: { look: 22, gravity: 0, color: 0x5cff7a, glow: true, sound: ["particle.soul_escape", 1.2, 1.1], hit: v => (effect(v, "wither", 60), effect(v, "weakness", 60)) },
  FIRE: { look: 1, gravity: 0, color: 0xff8a2a, glow: true, sound: ["random.fizz", 1, 0.9], hit: v => v.setOnFire(5, true), ground: (at, dimension) => ignite(at, dimension) },
  SPEAR: { look: 13, color: 0x9a7a50, sound: ["item.trident.hit", 1, 1], land: "item.trident.hit_ground" },
  NET: { look: 14, gravity: 0.035, color: 0xd9c9a3, sound: ["break.web", 1.6, 0.8] },
  THORN: { look: 15, gravity: 0.03, color: 0x5a7a2a, sound: ["block.cactus_flower.break", 1, 1.2] },
  KNIFE: { look: 25, gravity: 0.03, color: 0xc8c8d0, sound: ["item.trident.hit", 0.7, 1.5], land: "item.trident.hit_ground" },
  ICE: { look: 18, gravity: 0.04, color: 0xcfeeff, glow: true, sound: ["random.glass", 1.2, 0.7] },
  POT: { entity: "kingdomsatwar:fire_pot", gravity: 0.05, color: 0xff8a2a, glow: true, sound: ["block.decorated_pot.shatter", 1.2, 0.95] },
  SHARD: { entity: "kingdomsatwar:warden_shard", gravity: 0, inertia: 1, color: 0xc8a0ff, glow: true, sound: ["kingdomsatwar:entity.warden_shard.hit", 1, 1.05], hit: v => slow(v, 30, 1), returns: true },
};
export const gravity = kind => SHOTS[kind].gravity ?? 0.04;

/** Anfangsgeschwindigkeit, mit der ein Geschoss nach `ticks` Ticks bei `to` ist (Schwere `g`, je Tick ein Hundertstel Luftwiderstand). */
export function lob(from, to, ticks, g = 0.04) {
  const way = (1 - Math.pow(0.99, ticks)) / 0.01;
  const fall = g * (ticks - way) / 0.01;
  return { x: (to.x - from.x) / way, y: (to.y - from.y + fall) / way, z: (to.z - from.z) / way };
}

/** Wohin ein Opfer in `ticks` Ticks etwa läuft. */
export function lead(target, ticks, share = 0.5) {
  const v = target.getVelocity(), at = target.location;
  return { x: at.x + v.x * ticks, y: at.y + (target.typeId === "minecraft:player" ? 1.8 : target.getAABB().extent.y * 2) * share, z: at.z + v.z * ticks };
}

export const turned = (v, degrees) => {
  const a = degrees * Math.PI / 180, c = Math.cos(a), s = Math.sin(a);
  return { x: v.x * c - v.z * s, y: v.y, z: v.z * c + v.x * s };
};

/** Schießt: `more` überschreibt Schaden und Wirkung ({ hit, land, damage, magic, returns }). */
export function shoot(mob, kind, from, velocity, damage, more = {}) {
  const form = SHOTS[kind];
  let shot;
  try {
    shot = mob.dimension.spawnEntity(form.entity ?? ID, from);
  } catch {
    return undefined;       // nicht geladen
  }
  const flight = shot.getComponent("minecraft:projectile");
  const look = more.look ?? form.look;
  if (look) shot.setProperty("kingdomsatwar:look", look);
  flight.owner = mob;
  flight.gravity = more.gravity ?? gravity(kind);
  flight.airInertia = more.inertia ?? form.inertia ?? 0.99;
  flight.shoot(velocity);
  flying.set(shot.id, { shot, mob, kind, damage, form, born: system.currentTick, swift: Math.hypot(velocity.x, velocity.y, velocity.z), ...more });
  if (form.returns || more.returns) loose.add(shot.id);
  return shot;
}

/**
 * Ein Fächer: `angles` sind die Grade neben der Richtung `velocity`. Die Geschosse starten nebeneinander (`gap` Blöcke auseinander) – sonst
 * träfen sie gleich einander.
 */
export function fan(mob, kind, from, velocity, angles, damage, more = {}, gap = 0.5) {
  const flat = Math.hypot(velocity.x, velocity.z) || 1, side = { x: -velocity.z / flat, z: velocity.x / flat };
  return angles.map((angle, i) => {
    const off = (i - (angles.length - 1) / 2) * gap;
    return shoot(mob, kind, { x: from.x + side.x * off, y: from.y, z: from.z + side.z * off }, turned(velocity, angle), damage, more);
  });
}

const burst = (dimension, at, form) => (form.glow ? sparks : dust)(dimension, at, form.color, { count: 18, wide: 0.2, high: 0.2, speed: 2, rise: -2, size: 1.3 });

function finish(entry, at, dimension, victim) {
  const { shot, mob, form } = entry;
  // Sein eigener Feuerball ist wie bei Minecraft das Ende einer Rauchqualle
  const damage = entry.returned && victim?.isValid && victim.typeId === "minecraft:ghast" ? 1000 : entry.damage;
  flying.delete(entry.id);
  loose.delete(entry.id);
  burst(dimension, at, form);
  const [id, volume, pitch] = victim || !form.land ? form.sound : [form.land, 1, 1];
  sound(dimension, id, at, { volume, pitch: pitch * (0.9 + Math.random() * 0.2) });
  if (victim && valid(victim) && !(entry.returned && victim.typeId === "minecraft:player") && !(isMonster(victim) && mob?.isValid && isMonster(mob) && victim.id !== entry.aim?.id)) {
    if (damage <= 0 || deal(mob, victim, damage, { shot })) (entry.hit ?? form.hit)?.(victim, at, entry);
  } else if (!victim) (entry.ground ?? form.ground)?.(at, dimension, entry);
  // (ist der Schütze inzwischen fort, bleibt es beim Treffer selbst)
  if (mob?.isValid) entry.end?.(at, victim, entry);
  if (shot.isValid) shot.remove();
}

world.afterEvents.projectileHitEntity.subscribe(guard("Geschoss trifft", event => {
  const id = event.projectile?.id, entry = flying.get(id);
  if (!entry) return;
  const victim = event.getEntityHit()?.entity;
  if (victim && victim.id === entry.mob?.id || hanging.has(id)) return;
  const far = loose.has(id) && entry.mob?.isValid ? late(victim) : 0;
  if (far) hang({ ...entry, id }, event, victim, far);
  else finish({ ...entry, id }, event.location, event.dimension, victim);
}));
world.afterEvents.projectileHitBlock.subscribe(guard("Geschoss schlägt ein", event => {
  const id = event.projectile?.id, entry = flying.get(id);
  if (entry) finish({ ...entry, id }, event.location, event.dimension);
}));

// ------------------------------------------------------------------------------------------- Zurückschlagen
// Wie der Feuerball des Ghasts: Wer im rechten Augenblick zuschlägt, schickt das Geschoss dorthin, wohin er blickt – ungefähr auf den Schützen gezielt, trifft es ihn.
// Über einen Realm kommt der Hieb ein paar Ticks später an, als der Spieler ihn sieht; darum zählt auch einer, der eben erst war.
// Und ist es hier schon da, während sein Hieb noch unterwegs ist, hängt es so lange vor ihm in der Luft (`hang`); im eigenen Spiel trifft es sofort.
/** Kennung -> { victim, due (Tick), v (sein Schwung) } der Geschosse, die auf einen Hieb warten. */
const hanging = new Map(), BACK = 0.5;
function hang({ id, shot, mob, kind, damage, form, born, swift, ...more }, { location: at, hitVector }, victim, ticks) {
  const way = norm(hitVector);
  flying.delete(id);
  loose.delete(id);
  if (shot.isValid) shot.remove();                                 // (es hat schon getroffen: An seine Stelle tritt ein gleiches, einen halben Block davor)
  const next = shoot(mob, kind, { x: at.x - way.x * BACK, y: at.y - way.y * BACK, z: at.z - way.z * BACK }, { x: way.x * 0.01, y: way.y * 0.01, z: way.z * 0.01 }, damage, more);
  if (next) hanging.set(next.id, { victim, due: system.currentTick + ticks, v: { x: way.x * swift, y: way.y * swift, z: way.z * swift } });
}
every(1, () => {
  for (const [id, { victim, due, v }] of hanging) {
    const entry = flying.get(id);
    if (entry?.shot.isValid && system.currentTick < due) continue;
    hanging.delete(id);
    if (!entry?.shot.isValid) continue;
    const at = entry.shot.location, l = victim.isValid ? victim.location : undefined;
    // (wer ihm auf seinem eigenen Bild ausgewichen ist, an dem fliegt es vorbei)
    if (l && Math.hypot(at.x - l.x, at.z - l.z) < BACK + 0.8 && at.y > l.y - 0.4 && at.y < l.y + 2.2) finish({ ...entry, id }, at, victim.dimension, victim);
    else entry.shot.getComponent("minecraft:projectile").shoot(v);
  }
}, "Geschosse warten");

const PARRY = 5, NEAR = 4.2, AIM = 0.97;
/** Kennung des Spielers -> { player, tick } seines letzten Schlags. */
const swung = new Map();
function strikeBack(player, reach = NEAR) {
  const eyes = player.getHeadLocation(), look = player.getViewDirection();
  let hits = 0;
  for (const id of loose) {
    const entry = flying.get(id), { shot, mob } = entry ?? {};
    if (!shot?.isValid) {
      loose.delete(id);
      continue;
    }
    const at = shot.location, d = sub(at, eyes), far = Math.hypot(d.x, d.y, d.z);
    if (far > reach || shot.dimension.id !== player.dimension.id || far > 1.2 && (d.x * look.x + d.y * look.y + d.z * look.z) / far < 0.8) continue;
    const v = shot.getVelocity(), speed = Math.max(1, Math.hypot(v.x, v.y, v.z)) * 1.4, home = mob?.isValid ? norm(sub(middle(mob, 0.6), at)) : look;
    const way = home.x * look.x + home.y * look.y + home.z * look.z > AIM ? home : look, flight = shot.getComponent("minecraft:projectile");
    flight.owner = player;
    flight.shoot({ x: way.x * speed, y: way.y * speed, z: way.z * speed });
    loose.delete(id);
    hanging.delete(id);
    Object.assign(entry, { mob: player, returned: true, damage: entry.damage * 2, born: system.currentTick });
    sparks(player.dimension, at, entry.form.color, { count: 14, wide: 0.2, high: 0.2, speed: 3 });
    sound(player.dimension, "game.player.attack.strong", at, { volume: 1, pitch: 1.4 });
    sound(player.dimension, "chime.amethyst_block", at, { volume: 1.4, pitch: 1.6 });
    hits++;
  }
  return hits;
}
world.afterEvents.playerSwingStart.subscribe(guard("Zurückschlagen", ({ player, swingSource }) => {
  if (loose.size && /Attack|Mine/.test(swingSource) && !strikeBack(player)) swung.set(player.id, { player, tick: system.currentTick });
}));
every(1, () => {
  if (!swung.size) return;
  for (const [id, { player, tick }] of swung) if (!player.isValid || system.currentTick - tick > PARRY || strikeBack(player, 3)) swung.delete(id);
}, "Zurückschlagen");

/**
 * Nach zehn Sekunden ist jeder Flug vorbei. Ein Wesen, das beim Einschlag von selbst vergeht (`remove_on_hit`), ist schon fort, ehe das Spiel den Treffer meldet: So lange bleibt es gemerkt.
 * (Sonst vergaß diese Runde jeden zweiten Feuertopf, und er traf, ohne etwas zu tun. Alle übrigen Geschosse hier bleiben, bis dieses Script sie entfernt.)
 */
const REPORTED = 3;
every(2, () => {
  const now = system.currentTick;
  for (const [id, entry] of flying) {
    const { shot } = entry;
    if (!shot.isValid) {
      if (now - (entry.lost ??= now) > REPORTED) flying.delete(id);
    } else if (now - entry.born > 200) {
      flying.delete(id);
      shot.remove();
    } else entry.fly?.(shot, entry);
  }
}, "Geschosse");

// ------------------------------------------------------------------------------------------- Pfeile
/** Kennung des Pfeils -> { mob, damage, hit } – echte Pfeile von Minecraft, deren Schaden die Java-Mod bestimmt. */
const arrows = new Map();
/** Schießt einen Pfeil. `damage` vor Rüstung und Härte; `hit(opfer)` läuft, wenn er verletzt. */
export function arrow(mob, from, velocity, damage, hit) {
  let shot;
  try {
    shot = mob.dimension.spawnEntity("minecraft:arrow", from);
  } catch {
    return undefined;
  }
  const flight = shot.getComponent("minecraft:projectile");
  flight.owner = mob;
  flight.shoot(velocity);
  arrows.set(shot.id, { mob, damage, hit });
  later(200, () => arrows.delete(shot.id), "Pfeile");
  return shot;
}
/** Ist das ein Pfeil aus einer Kunst (und nicht der gewöhnliche Schuss)? */
export const isArtArrow = id => arrows.has(id);
/** Sein eigener Schaden wird abgefangen und gleich danach mit unserer Zahl neu gerechnet. */
onDamage("Pfeile der Monster", 1, hit => {
  const known = hit.projectile && arrows.get(hit.projectile.id);
  if (!known || known.dealt) return;
  hit.cancel = true;
  known.dealt = true;
  const { target, projectile } = hit;
  soon(() => {
    if (target.isValid && deal(known.mob, target, known.damage, { shot: projectile })) known.hit?.(target);
    if (projectile.isValid) projectile.remove();
  }, "Pfeil trifft");
});

/** Zielt wie die Schützen von Minecraft: leicht über den Kopf hinweg, je weiter, desto höher. */
export function aimed(from, target, speed) {
  const at = target.location, dx = at.x - from.x, dz = at.z - from.z, flat = Math.hypot(dx, dz);
  const dy = at.y + 0.6 - from.y + flat * 0.2 * (1.6 / speed) ** 2;
  const len = Math.hypot(dx, dy, dz) || 1;
  return { x: dx / len * speed, y: dy / len * speed, z: dz / len * speed };
}

// ------------------------------------------------------------------------------------------- Orte
function web(at, dimension) {
  placeForAWhile(dimension, at, "minecraft:web", 60);
}
function ignite(at, dimension) {
  try {
    const block = dimension.getBlock(at);
    if (block?.isAir && block.below()?.isAir === false && world.gameRules.doFireTick && world.gameRules.mobGriefing) block.setType("minecraft:fire");
  } catch {
    // nicht geladen
  }
}

/** Verzaubertes Wurfnetz: hält sein Opfer fest, bis es das Netz zerreißt oder die Zeit um ist. */
export function snare(victim, ticks) {
  const { dimension } = victim, at = victim.location;
  let held = placeForAWhile(dimension, at, "minecraft:web", ticks);
  held = placeForAWhile(dimension, { ...at, y: at.y + 1 }, "minecraft:web", ticks) || held;
  effect(victim, "slowness", ticks, held ? 1 : 3);
  dust(dimension, { ...at, y: at.y + 1 }, 0xd9c9a3, { count: 14, wide: 0.4, high: 0.7, speed: 0.4, size: 1.4 });
}
