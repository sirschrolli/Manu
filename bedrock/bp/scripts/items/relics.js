// Totems und Äpfel der Macht (Java: relic/*). Ein Totem wirkt in der zweiten Hand dauernd; hält man es, wenn der Tod kommt – in welcher Hand auch
// immer –, hält es ihn auf: mehr Herzen als das Totem von Minecraft, eigene Zustände, und die Kraft seines Elements gegen alle Feinde ringsum. Die Äpfel
// wirken beim Essen (Baustein „eat“ mit ihren Zuständen); hier steht nur das Zweite Leben, das der letzte schenkt.
//
// Reihenfolge, wenn ein Treffer tödlich wäre: Letztes Gefecht (Held) – Totem – Zweites Leben – Licht der Unsterblichkeit, Zeitwächter – am Boden liegen.
// Ein Totem der Unsterblichkeit von Minecraft in der Hand löst das Spiel selbst aus; dann hält sich alles hier zurück. Wer gerettet wurde, meldet der Bus:
// `saved { player, by }` (Name des Totems oder „second_life“).
//
//   totemOf(stapel)      „ember“ … oder undefined      foesAround(player, umkreis)      wen eine Nova trifft
import { EquipmentSlot, ItemStack, world } from "@minecraft/server";
import { bolt } from "../boss/core/fx.js";
import { emit } from "../core/bus.js";
import { hand } from "../core/coins.js";
import { heal, health, hurt } from "../core/combat.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { apply, clear, give, HARMFUL, level } from "../core/effects.js";
import { dim } from "../core/dark.js";
import { everyone } from "../core/everyone.js";
import { particle, sound } from "../core/fx.js";
import { loreLines, relore } from "../core/lore.js";
import { belongs } from "../core/owner.js";
import { activation } from "../core/screen.js";
import { setStats } from "../core/stats.js";
import { join, t, tell, title } from "../core/text.js";
import { every, guard, now, soon } from "../core/time.js";
import { unseen } from "../core/unseen.js";
import { away, body, burn, firm, foe, hostile, near } from "../gear/lib.js";
import { forget } from "../mobs/foes.js";
import { isFirm } from "../world/ground.js";

const PREFIX = "kingdomsatwar:totem_", VANILLA = "minecraft:totem_of_undying";
const isPlayer = entity => entity?.typeId === "minecraft:player";
/** Dagegen hilft nichts (Befehle, das Nichts unter der Welt). */
const FATE = new Set(["void", "selfDestruct", "override"]);
/** Zustände, die länger halten, gehören zu Werten (core/stats.js) und bleiben. */
const LASTING = 20 * 60 * 60;

/**
 * Name -> { color, health: so viel Leben nach der Rettung (−1: alles), effects: [Zustand, Sekunden, Stufe], stats: Werte in der zweiten Hand,
 * aura: Zustand dort, unseen: Feinde bemerken ihn erst aus diesem Teil der Entfernung, charges: so oft hält es }
 */
export const TOTEMS = {
  ember: { color: "§6", health: 16, aura: "fire_resistance", effects: [["regeneration", 20, 1], ["fire_resistance", 120, 0], ["absorption", 30, 1]] },
  frost: { color: "§b", health: 16, stats: { armor: 2 }, effects: [["regeneration", 20, 1], ["resistance", 20, 1], ["absorption", 30, 1]] },
  // (Bedrock kennt kein Angriffstempo: Wer schneller schlüge, trifft härter – wie bei Talenten und Zubehör)
  storm: { color: "§e", health: 16, stats: { speed: 0.15, melee: 0.1 }, effects: [["regeneration", 20, 1], ["speed", 30, 1], ["haste", 30, 1]] },
  stone: { color: "§7", health: 20, stats: { armor: 3, toughness: 2, knockback: 0.4 }, effects: [["regeneration", 20, 1], ["absorption", 60, 4], ["resistance", 8, 2]] },
  grove: { color: "§a", health: 24, effects: [["regeneration", 30, 2], ["saturation", 1, 3]] },
  tide: { color: "§3", health: 16, aura: "conduit_power", stats: { swim: 0.5 }, effects: [["regeneration", 20, 1], ["conduit_power", 180, 0], ["dolphins_grace", 60, 0], ["water_breathing", 180, 0]] },
  shadow: { color: "§5", health: 16, aura: "night_vision", unseen: 0.5, effects: [["regeneration", 20, 1], ["invisibility", 20, 0], ["speed", 20, 1]] },
  void: { color: "§9", health: 16, stats: { safe_fall: 10000 }, effects: [["regeneration", 20, 1], ["slow_falling", 30, 0]] },
  creator: { color: "§e", health: -1, stats: { health: 10 }, charges: 3, effects: [["regeneration", 30, 2], ["absorption", 120, 4], ["resistance", 30, 1], ["fire_resistance", 120, 0]] },
};
export const totemOf = stack => (stack?.typeId.startsWith(PREFIX) ? stack.typeId.slice(PREFIX.length) : undefined);
const gear = player => player.getComponent("minecraft:equippable");
const inOffhand = player => totemOf(gear(player)?.getEquipment(EquipmentSlot.Offhand));

/** Welches Totem den Tod aufhielte: { name, slot } – oder „vanilla“, wenn das Spiel sein eigenes nimmt. Die rechte Hand zuerst, wie in Java. */
function ready(player) {
  for (const slot of [EquipmentSlot.Mainhand, EquipmentSlot.Offhand]) {
    const stack = gear(player)?.getEquipment(slot), name = totemOf(stack);
    if (stack?.typeId === VANILLA) return "vanilla";
    if (TOTEMS[name]) return { name, slot };
  }
  return undefined;
}

// ------------------------------------------------------------------------------------------------ In der zweiten Hand
/** Spieler -> { dimension, x, y, z }: der feste Boden, auf dem er zuletzt stand (für das Totem der Leere) */
const ground = new Map();
const held = new Map(), lit = new Set();
let turn = 0;
every(20, () => {
  turn++;
  for (const player of everyone()) {
    if (!player.isValid) continue;
    const name = inOffhand(player), kind = TOTEMS[name];
    if (held.get(player.id) !== name) {
      held.set(player.id, name);
      setStats(player, "totem", kind?.stats);
      unseen(player, "totem", kind?.unseen);
    }
    // Nachtsicht nur im Dunkeln: Bei Tag hellte sie auch den Himmel bis ins Weiße auf (core/dark.js)
    const sight = kind?.aura === "night_vision" && dim(player);
    if (!sight && lit.delete(player.id) && player.getEffect("night_vision")?.duration <= 320) player.removeEffect("night_vision");
    if (!kind) continue;
    if (sight) lit.add(player.id);
    if (kind.aura && (sight || kind.aura !== "night_vision")) {
      // wie ein Leuchtfeuer: ohne Funken – und so lang, dass Nachtsicht nie flackert
      const found = player.getEffect(kind.aura);
      if (!found || found.duration < 260) player.addEffect(kind.aura, 320, { showParticles: false });
    }
    if (name === "grove") {
      if (player.getEffect("poison")) player.removeEffect("poison");
      const life = health(player);
      if (turn % 5 === 0 && life.currentValue > 0 && life.currentValue < life.effectiveMax) heal(player, 1);
    }
  }
}, "Totems");
every(10, () => {
  for (const player of everyone()) if (player.isValid && ready(player)?.name === "void") remember(player);
}, "Totem der Leere");
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  ground.delete(playerId);
  held.delete(playerId);
  lit.delete(playerId);
  saved.delete(playerId);
});

function remember(player) {
  const { dimension, location } = player;
  if (!player.isOnGround || player.isInWater || location.y < dimension.heightRange.min) return;
  const under = dimension.getBlock({ x: location.x, y: location.y - 0.5, z: location.z });
  if (!under || under.isAir || under.isLiquid) return;
  ground.set(player.id, { dimension: dimension.id, x: under.x + 0.5, y: under.y + 1, z: under.z + 0.5 });
}

onDamage("Totem des Frosts", 104, hit => {
  if (hit.cause === "freezing" && isPlayer(hit.target) && inOffhand(hit.target) === "frost") hit.cancel = true;
});
/** Wer den Träger im Nahkampf trifft, spürt die Glut oder den Frost seines Totems. */
afterDamage("Totems", ({ target: player, attacker, melee, amount }) => {
  if (!melee || amount <= 0 || !isPlayer(player) || !attacker?.isValid || attacker.id === player.id) return;
  const name = inOffhand(player);
  if (name === "ember") burn(attacker, 4);
  else if (name === "frost") {
    attacker.addEffect("slowness", 60, { amplifier: 1 });
    give(attacker, "chilled", 60, 0, { quiet: true });
  }
});

// ------------------------------------------------------------------------------------------------ Wenn der Tod kommt
/** Spieler -> bis zu diesem Tick kann ihm nichts geschehen (mehrere tödliche Treffer im selben Augenblick) */
const saved = new Map();
const GRACE = 10;

onDamage("Totem", 295.3, hit => {
  const { target: player } = hit;
  if (!isPlayer(player)) return;
  if (hit.cause === "void") {
    // aus dem Nichts unter der Welt rettet nur das Totem der Leere
    const found = ready(player);
    if (found?.name !== "void" || player.location.y >= player.dimension.heightRange.min || !safeSpot(player)) return;
    hit.cancel = true;
    if ((saved.get(player.id) ?? 0) < now()) {
      saved.set(player.id, now() + GRACE);
      soon(() => player.isValid && fromTheVoid(player, found), "Totem der Leere");
    }
    return;
  }
  if (FATE.has(hit.cause)) return;
  if ((saved.get(player.id) ?? 0) >= now()) return void (hit.cancel = true);
  if (hit.amount < hit.health) return;
  const found = ready(player);
  if (!found || found === "vanilla") return;
  hit.cancel = true;
  saved.set(player.id, now() + GRACE);
  soon(() => player.isValid && revive(player, found), "Totem");
});
onDamage("Zweites Leben", 295.6, hit => {
  const { target: player } = hit;
  if (!isPlayer(player) || FATE.has(hit.cause) || hit.amount < hit.health || !level(player, "second_life") || ready(player)) return;
  hit.cancel = true;
  saved.set(player.id, now() + GRACE);
  soon(() => player.isValid && secondLife(player), "Zweites Leben");
});

/** „Ladungen: 2 / 3“ steht am Totem des Schöpfers, sobald es einmal gehalten hat (dass es dreimal hält, sagt seine Beschreibung). */
loreLines("Totem", 10, stack => {
  const wear = TOTEMS[totemOf(stack)]?.charges && stack.getComponent("minecraft:durability");
  return wear?.damage ? [join("§r§6", t("totem.kingdomsatwar.charges", wear.maxDurability - wear.damage, wear.maxDurability))] : [];
});

/** Nimmt das Totem aus der Hand; das des Schöpfers bleibt mit einer Ladung weniger dort, bis es dreimal gehalten hat. */
function spend(player, { name, slot }) {
  // (wer im selben Augenblick auf der Schnellleiste weitersprang, hält jetzt etwas anderes: Dann liegt es im Gepäck)
  const bag = player.getComponent("minecraft:inventory").container, places = [gear(player).getEquipmentSlot(slot), ...Array.from({ length: bag.size }, (_, i) => bag.getSlot(i))];
  const place = places.find(at => at.hasItem() && at.typeId === PREFIX + name), stack = place?.getItem();
  if (!stack) return;
  if (stack.amount > 1) {
    stack.amount -= 1;
    return void place.setItem(stack);
  }
  const wear = TOTEMS[name].charges && stack.getComponent("minecraft:durability");
  if (!wear) return void place.setItem(undefined);
  if (wear.damage + 1 >= wear.maxDurability) {
    place.setItem(undefined);
    return void sound(player.dimension, "random.break", player.location, { volume: 0.9, pitch: 0.8 });
  }
  wear.damage += 1;
  place.setItem(relore(stack));
}

/** Alle Zustände fallen ab – nur das Zweite Leben nicht. */
function strip(player) {
  for (const { typeId, duration } of player.getEffects()) if (duration < LASTING) player.removeEffect(typeId);
  clear(player, undefined, (_, name) => name !== "second_life");
}

function announce(player, name) {
  const { dimension, location: at } = player;
  sound(dimension, "item.totem.use", at, { volume: 1 });
  particle(dimension, "totem_of_undying", { ...at, y: at.y + 1 }, { count: 60, spread: { x: 0.5, y: 0.9, z: 0.5 }, speed: 0.4 });
  if (!activation(player, `totem_${name}`)) title(player, join(TOTEMS[name].color, t(`item.${PREFIX}${name}`)), join("§7", t("kaw.relic.saved")), { fadeIn: 2, stay: 30, fadeOut: 14 });
}

export function revive(player, found) {
  const { name } = found, kind = TOTEMS[name], life = health(player);
  spend(player, found);
  strip(player);
  life.setCurrentValue(kind.health < 0 ? life.effectiveMax : Math.min(life.effectiveMax, kind.health));
  for (const [id, seconds, stage] of kind.effects) apply(player, id, seconds * 20, stage);
  announce(player, name);
  POWERS[name](player);
  emit("saved", { player, by: name });
}

// ------------------------------------------------------------------------------------------------ Die Kraft des Elements
/** Wer dem Träger feind ist: Monster und Bosse. Eigene Tiere, Truppen und Freunde nie. */
export const foesAround = (player, radius) => near(player.dimension, player.location, radius, radius * 0.6, entity => hostile(entity) && foe(player, entity) && !belongs(entity, player));
const strike = (player, victim, amount) => hurt(victim, amount, player, "magic", { quiet: true });

/** Ein Ring aus Funken, der vom Träger aus über den Boden läuft (`speed`: Blöcke je Tick). */
function ring(player, id, height, count, speed) {
  const { dimension, location: { x, y, z } } = player;
  for (let i = 0; i < count; i++) {
    const a = (i / count) * Math.PI * 2, dx = Math.cos(a), dz = Math.sin(a);
    particle(dimension, id, { x: x + dx * 0.7, y: y + height, z: z + dz * 0.7 }, { motion: { x: dx * speed, y: 0.02 * speed, z: dz * speed } });
  }
}
const cloud = (player, id, height, count, spread, speed, more) => particle(player.dimension, id, { ...player.location, y: player.location.y + height }, { count, spread, speed, ...more });
const noise = (player, id, volume, pitch) => sound(player.dimension, id, player.location, { volume, pitch });
/** Stößt einen Feind vom Träger weg; wer fest steht, fliegt weniger weit. */
function push(player, victim, strength, lift) {
  if (!victim.isValid) return;
  const loose = 1 - firm(victim);
  if (loose > 0) away(victim, player.location, strength * loose, lift * loose);
}

const POWERS = {
  ember(player) {
    for (const victim of foesAround(player, 6)) {
      strike(player, victim, 10);
      burn(victim, 8);
      push(player, victim, 0.8, 0.35);
    }
    ring(player, "flame", 0.3, 24, 0.42);
    ring(player, "small_flame", 0.9, 16, 0.3);
    cloud(player, "flame", 1, 60, { x: 1.8, y: 0.7, z: 1.8 }, 0.04);
    cloud(player, "smoke", 1.4, 24, { x: 1.6, y: 0.6, z: 1.6 }, 0.02);
    noise(player, "item.firecharge.use", 1.2, 0.7);
    noise(player, "entity.blaze.shoot", 0.9, 0.6);
  },
  frost(player) {
    for (const victim of foesAround(player, 6)) {
      strike(player, victim, 6);
      if (!victim.isValid) continue;
      victim.addEffect("slowness", 120, { amplifier: 4 });
      give(victim, "chilled", 120, 0, { quiet: true });
    }
    ring(player, "snowflake", 0.3, 28, 0.4);
    cloud(player, "snowflake", 1, 60, { x: 2.2, y: 0.8, z: 2.2 }, 0.02);
    cloud(player, "block", 0.6, 40, { x: 2, y: 0.5, z: 2 }, 0, { block: "minecraft:ice" });
    noise(player, "block.glass.break", 1, 0.6);
    noise(player, "block.powder_snow.break", 1.2, 0.7);
  },
  storm(player) {
    for (const victim of foesAround(player, 8).slice(0, 6)) {
      bolt(player.dimension, { ...victim.location }, 0xfff2a0, { height: 14, quiet: true });
      strike(player, victim, 12);
    }
    ring(player, "electric_spark", 0.8, 24, 0.5);
    noise(player, "item.trident.thunder", 0.9, 1.2);
  },
  stone(player) {
    for (const victim of foesAround(player, 6)) {
      strike(player, victim, 6);
      push(player, victim, 0, 0.9);
    }
    cloud(player, "block", 0.2, 90, { x: 2.6, y: 0.2, z: 2.6 }, 0, { block: "minecraft:stone" });
    ring(player, "campfire_cosy_smoke", 0.1, 16, 0.12);
    noise(player, "entity.generic.explode", 0.7, 0.6);
    noise(player, "block.stone.break", 1.2, 0.5);
  },
  grove(player) {
    for (const friend of near(player.dimension, player.location, 10, 5, entity => entity.id !== player.id && belongs(entity, player))) {
      heal(friend, 20, { plain: true });
      particle(friend.dimension, "heart", body(friend, 1.1), { count: 4, spread: 0.3 });
    }
    cloud(player, "happy_villager", 1, 50, { x: 2.4, y: 1, z: 2.4 }, 0);
    cloud(player, "cherry_leaves", 2.2, 40, { x: 2, y: 0.6, z: 2 }, 0);
    noise(player, "item.bone_meal.use", 1.2, 0.8);
    noise(player, "block.amethyst_block.chime", 1, 1.2);
  },
  tide(player) {
    player.extinguishFire(false);
    for (const victim of foesAround(player, 7)) {
      strike(player, victim, 4);
      if (!victim.isValid) continue;
      victim.extinguishFire(false);
      push(player, victim, 1.6, 0.45);
    }
    ring(player, "splash", 0.4, 32, 0.6);
    cloud(player, "splash", 0.8, 100, { x: 2.6, y: 0.6, z: 2.6 }, 0.2);
    cloud(player, "bubble_pop", 1, 40, { x: 2, y: 0.8, z: 2 }, 0.02);
    noise(player, "entity.player.splash.high_speed", 1.2, 0.8);
    noise(player, "item.trident.riptide_3", 0.8, 0.9);
  },
  shadow(player) {
    for (const victim of foesAround(player, 10)) {
      forget(victim.id);
      victim.addEffect("weakness", 160, { amplifier: 1 });
      victim.addEffect("slowness", 160, { amplifier: 1 });
    }
    cloud(player, "large_smoke", 1, 60, { x: 1.2, y: 0.9, z: 1.2 }, 0.02);
    cloud(player, "squid_ink", 1, 40, 0.8, 0.05);
    cloud(player, "witch", 1, 30, { x: 1.4, y: 0.9, z: 1.4 }, 0);
    noise(player, "entity.illusioner.mirror_move", 1, 0.7);
    noise(player, "entity.enderman.teleport", 0.6, 0.5);
  },
  void(player) {
    cloud(player, "reverse_portal", 1, 70, { x: 0.5, y: 0.9, z: 0.5 }, 0.05);
    const at = refuge(player);
    if (at) {
      player.teleport(at);
      noise(player, "item.chorus_fruit.teleport", 1, 1);
    }
    cloud(player, "end_rod", 1, 24, { x: 0.4, y: 0.8, z: 0.4 }, 0.03);
  },
  creator(player) {
    for (const victim of foesAround(player, 8)) {
      strike(player, victim, 16);
      push(player, victim, 1, 0.4);
    }
    ring(player, "end_rod", 0.3, 32, 0.5);
    ring(player, "end_rod", 1.2, 20, 0.3);
    cloud(player, "dust", 1.1, 70, { x: 0.8, y: 1.1, z: 0.8 }, 0, { color: 0xffe58a, size: 1.5 });
    noise(player, "block.beacon.activate", 1, 1.4);
    noise(player, "block.amethyst_block.resonate", 1, 0.8);
  },
};

// ------------------------------------------------------------------------------------------------ Das Totem der Leere
const open = block => !!block && !block.isLiquid && !isFirm(block);
/** Fester Boden in der Nähe, fort von dem, was ihn getötet hätte – wie nach einer Chorusfrucht. */
function refuge(player) {
  const { dimension, location: from } = player, { min, max } = dimension.heightRange;
  for (let i = 0; i < 24; i++) {
    const x = Math.floor(from.x + (Math.random() - 0.5) * 16), z = Math.floor(from.z + (Math.random() - 0.5) * 16);
    try {
      let block = dimension.getBlock({ x, y: Math.max(min + 1, Math.min(max - 3, Math.floor(from.y + (Math.random() - 0.5) * 16))), z });
      for (let down = 0; block && down < 10 && !isFirm(block); down++) block = block.below();
      if (isFirm(block) && !/magma|cactus|campfire|fire$/.test(block.typeId) && open(block.above()) && open(block.above(2))) return { x: x + 0.5, y: block.y + 1, z: z + 0.5 };
    } catch { /* nicht geladen */ }
  }
  return undefined;
}

/** Wohin das Totem jemanden aus dem Nichts zurückträgt: der letzte feste Boden, sonst die Oberfläche über ihm. */
function safeSpot(player) {
  const last = ground.get(player.id);
  if (last?.dimension === player.dimension.id) return last;
  try {
    const top = player.dimension.getTopmostBlock({ x: player.location.x, z: player.location.z });
    return top && { x: top.x + 0.5, y: top.y + 1, z: top.z + 0.5 };
  } catch {
    return undefined;
  }
}
function fromTheVoid(player, found) {
  const at = safeSpot(player), life = health(player);
  if (!at) return;
  spend(player, found);
  player.teleport({ x: at.x, y: at.y, z: at.z });
  player.clearVelocity();
  strip(player);
  life.setCurrentValue(Math.min(life.effectiveMax, TOTEMS.void.health));
  for (const [id, seconds, stage] of TOTEMS.void.effects) apply(player, id, seconds * 20, stage);
  announce(player, "void");
  cloud(player, "reverse_portal", 1, 60, { x: 0.5, y: 0.9, z: 0.5 }, 0.05);
  cloud(player, "end_rod", 1, 30, { x: 0.4, y: 0.8, z: 0.4 }, 0.03);
  noise(player, "item.chorus_fruit.teleport", 1, 0.8);
  emit("saved", { player, by: "void" });
}

// ------------------------------------------------------------------------------------------------ Das Zweite Leben
/** Volle Herzen, alles Schädliche fällt ab, Licht und Klang – und es ist verbraucht. */
export function secondLife(player) {
  const { dimension, location: at } = player, life = health(player);
  clear(player, "second_life");
  clear(player, undefined, definition => definition.harmful);
  for (const { typeId } of player.getEffects()) if (HARMFUL.includes(typeId.replace("minecraft:", ""))) player.removeEffect(typeId);
  player.extinguishFire(false);
  life.setCurrentValue(life.effectiveMax);
  player.addEffect("regeneration", 200, { amplifier: 1 });
  player.addEffect("resistance", 100, { amplifier: 1 });
  ring(player, "end_rod", 0.2, 32, 0.3);
  cloud(player, "dust", 1, 60, { x: 0.6, y: 1, z: 0.6 }, 0, { color: 0xffe9a0, size: 1.4 });
  particle(dimension, "totem_of_undying", { ...at, y: at.y + 1 }, { count: 40, spread: { x: 0.4, y: 0.8, z: 0.4 }, speed: 0.4 });
  noise(player, "item.totem.use", 0.8, 1.2);
  noise(player, "block.amethyst_block.resonate", 1, 1);
  if (!activation(player, "immortal_apple")) title(player, join("§6", t("effect.kingdomsatwar.second_life")), join("§7", t("kaw.relic.saved")), { fadeIn: 2, stay: 30, fadeOut: 14 });
  tell(player, "§6", t("message.kingdomsatwar.second_life"));
  emit("saved", { player, by: "second_life" });
}

/** Für Proben und Spielleiter: ein Totem in die Hand. */
export const giveTotem = guard("Totem", (player, name) => hand(player, new ItemStack(PREFIX + name)));
