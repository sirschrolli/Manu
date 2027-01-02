// Was alle Waffen, Rüstungen und Werkzeuge mit Sonderwirkung brauchen: wen darf es treffen, wohin zielt der Spieler, wie nutzt sich etwas ab,
// wie sieht und klingt es. Die Zahlen und Namen der Klänge und Teilchen stehen wie im Java-Quelltext.
import { EquipmentSlot, GameMode, system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { alive, blow, hurt } from "../core/combat.js";
import { apply, define, might } from "../core/effects.js";
import { particle, sound } from "../core/fx.js";
import { late } from "../core/lag.js";
import { ownerId } from "../core/owner.js";
import { struck } from "../core/ray.js";
import { soundId } from "../core/sounds.js";
import { stat } from "../core/stats.js";
import { guard } from "../core/time.js";
import { dot, norm } from "../core/vec.js";
import { ARENAS } from "../data/arenas.js";
import { WEAPONS } from "../data/magic.js";
import { magicOf } from "../craft/pieces.js";
import { guardian } from "../dungeon/tags.js";

export const PLAYER = "minecraft:player";
export const isPlayer = entity => entity?.typeId === PLAYER;
export const short = id => (id ?? "").slice((id ?? "").indexOf(":") + 1);
export const creative = player => player.getGameMode() === GameMode.Creative;
export const spectator = player => player.getGameMode() === GameMode.Spectator;

// ------------------------------------------------------------------------------------------- Sehen und Hören
/** Teilchen wie `sendParticles`: Name aus Java, Anzahl, Streuung (Zahl oder { x, y, z }), Tempo; `more`: color, size, block, motion … */
export const fx = (dimension, name, at, count = 1, spread = 0, speed = 0, more) => particle(dimension, name, at, { count, spread, speed, ...more });
/** Klang wie `playSound`: Name aus Java (Kennung oder Konstante aus SoundEvents), Lautstärke, Stimmlage. */
export const snd = (dimension, name, at, volume = 1, pitch = 1) => sound(dimension, soundId(name), at, { volume, pitch });
export const roll = (base, more) => base + Math.random() * more;

/** Höhe und Breite eines Wesens. */
export function size(entity) {
  try {
    const { extent } = entity.getAABB();
    return { h: Math.max(0.2, extent.y * 2), w: Math.max(0.2, extent.x * 2) };
  } catch {
    return { h: 1.8, w: 0.6 };
  }
}
/** Ein Punkt am Leib: 0 Füße, 1 Scheitel (`getY(0.6)` in Java). */
export const body = (entity, share = 0.5) => ({ x: entity.location.x, y: entity.location.y + size(entity).h * share, z: entity.location.z });
export const eyes = entity => (isPlayer(entity) ? entity.getHeadLocation() : body(entity, 0.85));
export const aimed = (from, dir, d) => ({ x: from.x + dir.x * d, y: from.y + dir.y * d, z: from.z + dir.z * d });
/** Blickrichtung ohne Höhe (schaut jemand senkrecht, gilt die Drehung des Leibs). */
export function ahead(entity) {
  const look = entity.getViewDirection();
  const long = Math.hypot(look.x, look.z);
  if (long > 1e-2) return { x: look.x / long, y: 0, z: look.z / long };
  const yaw = entity.getRotation().y * Math.PI / 180;
  return { x: -Math.sin(yaw), y: 0, z: Math.cos(yaw) };
}

// ------------------------------------------------------------------------------------------- Wen es trifft
const LIFELESS = ["minecraft:item", "minecraft:xp_orb", "minecraft:arrow", "minecraft:armor_stand", "minecraft:painting", "minecraft:lightning_bolt", "minecraft:falling_block", "kingdomsatwar:spell_fx", "kingdomsatwar:table_fx"];

/** Gehört dieses Wesen zu ihm: er selbst, seine Tiere, Drachen und Soldaten, seine Gruppe samt deren Gefolge (Java: EntityGroupMixin)? */
export function ally(player, entity) {
  if (entity.id === player.id) return true;
  const lord = isPlayer(player) && (isPlayer(entity) ? entity.id : ownerId(entity));
  return !!lord && (lord === player.id || !!ask("friends", { player, other: { id: lord } }, false));
}

/** Darf die Fähigkeit eines Spielers dieses Wesen treffen? */
export function foe(player, entity) {
  if (!entity?.isValid || entity.id === player.id || LIFELESS.includes(entity.typeId) || !entity.getComponent("minecraft:health") || !alive(entity) || entity.hasComponent("minecraft:projectile")) return false;
  if (isPlayer(entity)) {
    const mode = entity.getGameMode();
    if (mode === GameMode.Creative || mode === GameMode.Spectator || !world.gameRules.pvp) return false;
  }
  return !ally(player, entity);
}
const families = (entity, ...names) => {
  const own = entity.getComponent("minecraft:type_family");
  return !!own && names.some(name => own.hasTypeFamily(name));
};
export const undead = entity => families(entity, "undead");
export const hostile = entity => families(entity, "monster", "kaw_boss", "undead");
/** Bosse (Java: Hardness.isBoss) – Tiefenhüter und Großer Wächter gehören nicht dazu. */
export const boss = entity => families(entity, "kaw_boss") || ["minecraft:wither", "minecraft:ender_dragon"].includes(entity.typeId);
export const family = families;
export const fireproof = entity => entity.hasComponent("minecraft:fire_immune");

/** Alle Lebewesen um einen Punkt: waagerecht `radius`, nach oben und unten `height`. `test` entscheidet zuletzt. */
export function near(dimension, at, radius, height, test) {
  const reach = Math.hypot(radius, height) + 1.5;
  return dimension.getEntities({ location: at, maxDistance: reach, excludeTypes: LIFELESS }).filter(entity => {
    if (Math.abs(entity.location.y - at.y) > height + 0.5) return false;
    return Math.hypot(entity.location.x - at.x, entity.location.z - at.z) <= radius + size(entity).w * 0.5 && test(entity);
  });
}

/** Lebewesen in einem Kegel vor den Augen; `cos`: Mindest-Kosinus zur Blickrichtung, gemessen an ihrer Mitte. Auf wem das Fadenkreuz liegt, der zählt immer: Steht einer dicht vor ihm
 *  und er schaut ihm ins Gesicht, läge dessen Mitte schon unterhalb des Kegels. */
export function cone(player, range, cos, test = entity => foe(player, entity)) {
  const from = eyes(player), look = player.getViewDirection();
  return player.dimension.getEntities({ location: from, maxDistance: range + 1, excludeTypes: LIFELESS }).filter(entity => {
    if (!test(entity)) return false;
    const c = body(entity), to = { x: c.x - from.x, y: c.y - from.y, z: c.z - from.z };
    return Math.hypot(to.x, to.y, to.z) <= range && (dot(norm(to), look) >= cos || through(entity, from, look, range) !== undefined);
  });
}

const NONE = { x: 0, y: 0, z: 0 };
/** Wo ein Strahl eine um `grow` vergrößerte Hülle trifft (Entfernung) – oder undefined. `shift`: stünde es um so viel verschoben. */
export function through(entity, from, dir, range, grow = 0.3, shift = NONE) {
  let box;
  try {
    box = entity.getAABB();
  } catch {
    return undefined;
  }
  let near = 0, far = range;
  for (const axis of ["x", "y", "z"]) {
    const mid = box.center[axis] + shift[axis], lo = mid - box.extent[axis] - grow, hi = mid + box.extent[axis] + grow;
    if (Math.abs(dir[axis]) < 1e-6) {
      if (from[axis] < lo || from[axis] > hi) return undefined;
      continue;
    }
    const a = (lo - from[axis]) / dir[axis], b = (hi - from[axis]) / dir[axis];
    near = Math.max(near, Math.min(a, b));
    far = Math.min(far, Math.max(a, b));
  }
  return near <= far ? near : undefined;
}

/** Bis wohin der Blick reicht: Entfernung bis zur ersten Wand (höchstens `range`). */
export function sight(dimension, from, dir, range) {
  let hit;
  try {
    hit = struck(dimension, from, dir, range);
  } catch {
    return { d: range };
  }
  return hit ? { d: hit.far, block: hit.block, at: hit.point, face: hit.face } : { d: range };
}

/** Wo es für jemanden, der `ticks` Ticks weit weg ist, noch sein könnte: wo es ist, wo es da war und auf halbem Weg (als Verschiebungen). */
function trailing(entity, ticks) {
  if (!ticks) return [NONE];
  const v = entity.getVelocity(), y = entity.isOnGround ? 0 : v.y;
  return [0, ticks / 2, ticks].map(k => ({ x: -v.x * k, y: -y * k, z: -v.z * k }));
}
/** Wie `through`, für einen Spieler, der zielt: Was läuft, sieht er über einen Realm noch dort, wo es eben war – auch dorthin darf er zielen (core/lag.js). */
export function lined(player, entity, from, dir, range, grow) {
  const hits = trailing(entity, late(player)).map(shift => through(entity, from, dir, range, grow, shift)).filter(d => d !== undefined);
  return hits.length ? Math.min(...hits) : undefined;
}
/** Das Wesen, auf das der Spieler zielt (nicht durch Wände); am Handy ist Zielen schwer, darum gilt auch knapp daneben. */
export function target(player, range, { grow = 0.6, walls = true, test = entity => foe(player, entity) } = {}) {
  const from = eyes(player), look = player.getViewDirection();
  const reach = walls ? sight(player.dimension, from, look, range).d + 0.5 : range;
  let best, least = Infinity;
  for (const entity of player.dimension.getEntities({ location: aimed(from, look, range / 2), maxDistance: range / 2 + 3, excludeTypes: LIFELESS })) {
    if (!test(entity)) continue;
    const d = lined(player, entity, from, look, reach, grow);
    if (d !== undefined && d < least) [best, least] = [entity, d];
  }
  return best;
}
/** Sieht er es (keine Wand dazwischen)? */
export function sees(player, entity) {
  const from = eyes(player), to = body(entity, 0.7), d = Math.hypot(to.x - from.x, to.y - from.y, to.z - from.z);
  return d < 1 || sight(player.dimension, from, norm({ x: to.x - from.x, y: to.y - from.y, z: to.z - from.z }), d).d >= d - 0.4;
}

/** Fester Boden bei einem Punkt: von `up` Blöcken darüber bis `down` darunter; sonst undefined (Abgrund). */
export function ground(dimension, at, up = 1.5, down = 3) {
  const from = { x: at.x, y: at.y + up, z: at.z };
  const hit = sight(dimension, from, { x: 0, y: -1, z: 0 }, up + down);
  return hit.block ? { x: at.x, y: hit.at.y, z: at.z } : undefined;
}
export function under(dimension, at) {
  try {
    return dimension.getBlock({ x: at.x, y: at.y - 0.3, z: at.z });
  } catch {
    return undefined;
  }
}

// ------------------------------------------------------------------------------------------- Treffen
/** Schaden durch eine Fähigkeit: „playerAttack“ in Java heißt hier entityAttack, „indirectMagic“ magic. Gibt zurück, ob er ankam. */
export const strike = (entity, amount, player, cause = "entityAttack") => hurt(entity, amount, player, cause);
/** Schaden durch ein Geschoss dieses Spielers (in Java „thrown“ oder „mobProjectile“). Das Spiel nimmt das nur mit dem Geschoss selbst an. */
export function pierce(entity, amount, player, shot) {
  if (!alive(entity)) return false;
  try {
    if (shot?.isValid) return blow(entity, amount, player, "projectile", shot);
  } catch {
    // schon fort: Dann zählt es als Hieb
  }
  return hurt(entity, amount, player);
}
/** Ein Stoß in Blöcken je Tick, wie `push` in Java. Wer reitet oder festsitzt, bleibt. */
export function shove(entity, x, y, z) {
  try {
    entity.applyImpulse({ x, y, z });
  } catch {
    // reitet gerade
  }
}
/** Stößt es waagerecht von einem Punkt weg. */
export function away(entity, from, strength, lift, fallback) {
  const x = entity.location.x - from.x, z = entity.location.z - from.z, long = Math.hypot(x, z);
  const d = long > 1e-2 ? { x: x / long, z: z / long } : fallback ?? { x: 0, z: 0 };
  shove(entity, d.x * strength, lift, d.z * strength);
}
/** Wie fest jemand steht (Java: KNOCKBACK_RESISTANCE, 0 bis 1). `applyImpulse` weiß nichts davon: Wo Java den Stoß daran misst, kommt nur `1 - firm(wesen)` an. */
export const firm = entity => (isPlayer(entity) ? Math.max(0, Math.min(1, stat(entity, "knockback"))) : ask("firm", { entity }, 0));
export const burn = (entity, seconds) => !fireproof(entity) && entity.setOnFire(Math.max(1, Math.round(seconds)), true);
export const burning = entity => (entity.getComponent("minecraft:onfire")?.onFireTicksRemaining ?? 0) > 0;
/** Ein Zustand oder eine Wirkung, benannt wie in Java. */
export const inflict = (entity, id, ticks, amplifier = 0) => alive(entity) && apply(entity, id, ticks, amplifier);
/** Verlängert einen Zustand, verkürzt aber keinen stärkeren oder längeren. */
export function prolong(entity, id, ticks, amplifier) {
  const now = entity.getEffect(id);
  if (!now || now.amplifier < amplifier || now.duration < ticks) inflict(entity, id, ticks, Math.max(amplifier, now?.amplifier ?? 0));
}

// Bedrock lässt niemanden per Script frieren: Wer in Java erstarrt, bekommt hier diese Wirkung – Raureif, und alle zwei Sekunden ein halbes Herz Schaden.
define("chilled", {
  harmful: true,
  every: 40,
  tick(entity) {
    hurt(entity, 1, undefined, "freezing");
    fx(entity.dimension, "snowflake", body(entity, 0.6), 6, 0.3, 0.01);
  },
});

// ------------------------------------------------------------------------------------------- Was er in der Hand hält
export const SLOTS = [EquipmentSlot.Head, EquipmentSlot.Chest, EquipmentSlot.Legs, EquipmentSlot.Feet];
export const gear = entity => entity.getComponent("minecraft:equippable");
export const inHand = (entity, slot = EquipmentSlot.Mainhand) => gear(entity)?.getEquipment(slot);

export function enchantment(stack, id) {
  try {
    return stack?.getComponent("minecraft:enchantable")?.getEnchantment(id)?.level ?? 0;
  } catch {
    return 0;
  }
}

/** Der Schlag mit dieser Waffe, wie Java ihn rechnet (mit der Faust); 0, wenn es keine Waffe der Mod ist. */
export const baseDamage = stack => (WEAPONS[short(stack?.typeId)]?.[0] ?? 0);
/** Der ganze Angriff eines Spielers mit dieser Waffe: Davon bekommt ein Nebentreffer seinen Anteil (ArmoryCombat.share). */
export const attackOf = (player, stack) => Math.max(0, baseDamage(stack) + might(player));

/**
 * Was Verzauberungen einer Fähigkeit der Waffe dazugeben (WeaponPower.ability): denselben Anteil, den ein Diamantschwert durch sie gewinnt –
 * mit Schärfe V 61 Prozent mehr, mit Bann V gegen Untote gut das Dreifache.
 */
export function ability(stack, entity, amount) {
  if (!stack) return amount;
  const sharp = enchantment(stack, "sharpness"), own = magicOf(stack);
  let bonus = sharp ? 0.75 * sharp + 0.5 : 0;
  if (undead(entity)) bonus += 3 * enchantment(stack, "smite");
  if (family(entity, "arthropod")) bonus += 3 * enchantment(stack, "bane_of_arthropods");
  if (own.dragonslayer && (entity.typeId === "minecraft:ender_dragon" || family(entity, "kaw_dragon", "dragon", "lindworm"))) bonus += 3 * own.dragonslayer;
  if (own.guardian_bane && guardian(entity)) bonus += 2.5 * own.guardian_bane;
  return amount * (1 + bonus / 7);
}

/** Nutzt einen getragenen Gegenstand ab (mit Haltbarkeit); zerbricht er, ist er fort. */
export function wear(player, amount = 1, slot = EquipmentSlot.Mainhand) {
  if (isPlayer(player) && creative(player)) return true;
  const place = gear(player);
  const stack = place?.getEquipment(slot);
  const life = stack?.getComponent("minecraft:durability");
  if (!life || life.unbreakable) return true;
  const firm = enchantment(stack, "unbreaking");
  let loss = 0;
  for (let i = 0; i < amount; i++) if (Math.random() < 1 / (firm + 1)) loss++;
  if (!loss) return true;
  if (life.damage + loss >= life.maxDurability) {
    place.setEquipment(slot, undefined);
    snd(player.dimension, "ITEM_BREAK", player.location, 0.8, 1);
    return false;
  }
  life.damage += loss;
  place.setEquipment(slot, stack);
  return true;
}

/** Nimmt ein Stück aus einer Hand (im Kreativmodus bleibt es). */
export function consume(player, slot = EquipmentSlot.Mainhand) {
  if (creative(player)) return;
  const place = gear(player), stack = place.getEquipment(slot);
  if (!stack) return;
  if (stack.amount === 1) return void place.setEquipment(slot, undefined);
  stack.amount -= 1;
  place.setEquipment(slot, stack);
}

/** Merkt sich eine Zahl am Gegenstand in der Hand (Seelen der Grabsichel, Feder des Aufziehschlüssels). */
export function note(player, key, value, slot = EquipmentSlot.Mainhand) {
  const place = gear(player)?.getEquipmentSlot(slot);
  if (place?.hasItem()) place.setDynamicProperty(key, value);
}

// ------------------------------------------------------------------------------------------- Bewegung und Wetter
/** Ein Sprungschlag: fallend, nicht im Wasser, nicht an der Leiter, nicht im Sattel. */
export const falling = player => player.isFalling && !player.isOnGround && !player.isInWater && !player.isClimbing && !player.isFlying && !player.isGliding && !player.getComponent("minecraft:riding");

/** Versetzt den Spieler, wenn dort Platz für ihn ist. */
export function place(player, at) {
  try {
    return player.tryTeleport(at, { checkForBlocks: true, keepVelocity: false });
  } catch {
    return false;
  }
}

/**
 * Ein Satz in Blickrichtung, waagerecht und nie durch Wände: so weit es geht, höchstens `range` Blöcke, Stufen hinauf. Gibt Anfang und Ende
 * zurück – oder undefined, wenn kein Schritt von `min` Blöcken möglich ist.
 */
export function leap(player, range, min = 1.5) {
  const from = { ...player.location }, dir = ahead(player), { dimension } = player;
  const free = Math.min(sight(dimension, { ...from, y: from.y + 1.15 }, dir, range + 0.5).d, sight(dimension, { ...from, y: from.y + 1.6 }, dir, range + 0.5).d);
  for (let d = Math.min(range, free - 0.5); d >= min; d -= 0.5) {
    for (const up of [0, 1]) {
      const to = { x: from.x + dir.x * d, y: from.y + up, z: from.z + dir.z * d };
      if (place(player, to)) return { from, to, dir, length: d };
    }
  }
  return undefined;
}

/** Wetter je Dimension: Das Spiel sagt nur, wenn es sich ändert – darum merken wir es uns in der Welt. */
const WET = "kaw:rain";
let rain;
world.afterEvents.weatherChange.subscribe(guard("Wetter", ({ dimension, newWeather }) => {
  if (dimension !== "overworld" && dimension !== "minecraft:overworld") return;
  rain = newWeather !== "Clear";
  world.setDynamicProperty(WET, rain);
}));
export function raining() {
  rain ??= world.getDynamicProperty(WET) === true;
  return rain;
}
const DRY = /desert|savanna|mesa|badlands|hell|nether|crimson|warped|basalt|soul|the_end/;
export const underSky = entity => {
  try {
    const top = entity.dimension.getTopmostBlock({ x: entity.location.x, z: entity.location.z });
    return !top || top.location.y < entity.location.y + 1.5;
  } catch {
    return false;
  }
};
/** Im Wasser oder im Regen? */
export function wet(entity) {
  if (entity.isInWater) return true;
  if (!raining() || entity.dimension.id !== "minecraft:overworld" || !underSky(entity)) return false;
  try {
    return !DRY.test(entity.dimension.getBiome(entity.location).id);
  } catch {
    return true;
  }
}
/** Die Welt, in der jemand ist („nether“, „the_end“, „the_void“ …). Eine Kampfwelt zählt als die, deren Hort sie nachbildet (BossArenaKind.counts). */
export const realm = dimension => short(ARENAS[short(dimension.id)]?.home ?? dimension.id);
export const inWorld = (entity, ...names) => names.includes(realm(entity.dimension));
/** Nacht (Monster wachen)? Nur, wo es Tag und Nacht gibt; im Feenreich ist immer Dämmerung, in der Schattenwelt immer Nacht. */
export function night(dimension) {
  const where = realm(dimension);
  if (where === "shadow_world") return true;
  if (where !== "overworld") return false;
  const time = world.getTimeOfDay();
  return time >= 13000 && time < 23000;
}

/** Zählt je Spieler etwas mit (Treffer bis zum Glockenschlag); überdauert das Ausloggen. */
export function count(player, name, every) {
  const key = `kaw:n_${name}`;
  const n = ((player.getDynamicProperty(key) ?? 0) + 1) % every;
  player.setDynamicProperty(key, n);
  return n;
}
export const counted = (player, name) => player.getDynamicProperty(`kaw:n_${name}`) ?? 0;

/** Wann etwas wieder bereit ist, nur für diese Sitzung (kurze Pausen). */
const pauses = new Map();
export function ready(entity, name, ticks) {
  const key = `${entity.id}|${name}`, now = system.currentTick;
  if ((pauses.get(key) ?? 0) > now) return false;
  if (pauses.size > 2000) for (const [k, until] of pauses) if (until < now) pauses.delete(k);
  pauses.set(key, now + ticks);
  return true;
}
export const resting = (entity, name) => Math.max(0, (pauses.get(`${entity.id}|${name}`) ?? 0) - system.currentTick);
export const rouse = (entity, name) => pauses.delete(`${entity.id}|${name}`);
