// Was Schmiedegüte, Runen, eigene Verzauberungen und Flüche an einem Stück bewirken. Waffen rechnen beim Treffer, Rüstungen und alles, was der
// Spieler an sich trägt, laufen über die Werte (core/stats.js): Zweimal in der Sekunde wird nachgesehen, ob sich etwas geändert hat.
import { system, world } from "@minecraft/server";
import { GRADES } from "../data/recipes_forge.js";
import { alive, heal, hurt } from "../core/combat.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { apply } from "../core/effects.js";
import { particle, sound } from "../core/fx.js";
import { setStats } from "../core/stats.js";
import { every, guard, later } from "../core/time.js";
import { rand } from "../core/vec.js";
import { armorSlot, curseOf, forgeOf, isArmor, isTool, isWeapon, kindOf, magicOf, powerOf, runeOf, vanillaAll, WORN } from "./pieces.js";

const isPlayer = entity => entity?.typeId === "minecraft:player";
const family = (entity, ...names) => names.some(name => entity.getComponent("minecraft:type_family")?.hasTypeFamily(name));
const UNDEAD = new Set(["skeleton", "stray", "bogged", "parched", "wither_skeleton", "zombie", "husk", "drowned", "zombie_villager", "zombie_villager_v2", "zombie_pigman", "zoglin", "phantom", "wither",
  "skeleton_horse", "zombie_horse", "zombie_nautilus", "camel_husk"].map(id => `minecraft:${id}`));
export const undead = entity => UNDEAD.has(entity.typeId) || family(entity, "undead");
export const dragon = entity => entity.typeId === "minecraft:ender_dragon" || family(entity, "kaw_dragon", "dragon", "lindworm");
export const boss = entity => ["minecraft:ender_dragon", "minecraft:wither", "minecraft:elder_guardian", "minecraft:warden"].includes(entity.typeId) || family(entity, "kaw_boss");
const arthropod = entity => family(entity, "arthropod");
const aquatic = entity => family(entity, "aquatic", "fish", "squid", "guardian");

// ------------------------------------------------------------------------------------------- Waffen
/** Fester Zuschlag eines Stücks auf jeden Hieb gegen `target` (Schmiedegüte, Runen, Fluch, Verzauberungen). */
export function strikeBonus(weapon, target) {
  const kind = kindOf(weapon);
  if (!kind || WORN[kind]) return 0;
  let bonus = GRADES[forgeOf(weapon)].damage;
  const melee = isWeapon(weapon), rune = melee ? runeOf(weapon) : undefined, magic = magicOf(weapon), book = vanillaAll(weapon);
  if (rune === "thurisaz") bonus += 1.5;
  if (rune === "kenaz" && undead(target)) bonus += 2;
  if (melee && curseOf(weapon)) bonus += 3;                          // auch geläutert behält es seine Kraft
  if (magic.dragonslayer && dragon(target)) bonus += 3 * magic.dragonslayer;
  if (magic.guardian_bane && boss(target)) bonus += 2.5 * magic.guardian_bane;
  // Bann, Nemesis und Harpune sind in der Mod stärker als gewohnt (Schärfe ist es in Bedrock schon); starke Waffen heben sie mit
  let extra = 0;
  if (book.smite && undead(target)) extra += 0.5 * book.smite;
  if (book.bane_of_arthropods && arthropod(target)) extra += 0.5 * book.bane_of_arthropods;
  if (book.impaling && aquatic(target)) extra += 0.5 * book.impaling;
  return bonus + extra * Math.max(1, powerOf(weapon) / 7);
}

/** Rüstungspunkte, die ein Wesen angelegt hat. */
const armorOf = entity => {
  const worn = entity.getComponent("minecraft:equippable");
  return worn ? Object.values(WORN).reduce((sum, slot) => sum + powerOf(worn.getEquipment(slot)), 0) : 0;
};

onDamage("Waffen des Handwerks", 15, hit => {
  if (!isPlayer(hit.attacker) || !hit.weapon) return;
  if (hit.projectile) {
    const book = kindOf(hit.weapon) === "bow" ? vanillaAll(hit.weapon) : {};
    if (book.power) hit.amount += 0.15 * book.power * 2;               // je Stufe ein wenig mehr Grundschaden (mal Tempo des Pfeils)
    return;
  }
  if (!hit.melee) return;
  hit.amount += strikeBonus(hit.weapon, hit.target);
  const magic = magicOf(hit.weapon);
  if (magic.armor_breaker) {
    const armor = Math.min(20, armorOf(hit.target)) * 0.04;
    if (armor > 0) hit.amount *= (1 - armor * (1 - 0.12 * magic.armor_breaker)) / (1 - armor);
  }
  if (magic.thunderstrike && Math.random() < 0.08 + 0.07 * magic.thunderstrike) {
    hit.amount += 1 + 1.5 * magic.thunderstrike;
    const { target } = hit;
    system.run(() => spark(target));
  }
});

function spark(target) {
  if (!target.isValid) return;
  const at = target.location;
  sound(target.dimension, "chime.amethyst_block", at, { pitch: 1.7 });
  sound(target.dimension, "ambient.weather.lightning.impact", at, { volume: 0.25, pitch: 1.8 });
  for (let i = 0; i < 10; i++) particle(target.dimension, "minecraft:electric_spark_particle", { x: at.x + rand(-0.5, 0.5), y: at.y + rand(0.2, 1.8), z: at.z + rand(-0.5, 0.5) });
}

afterDamage("Waffen des Handwerks", hit => {
  const { attacker, target, weapon } = hit;
  if (!hit.melee || !isPlayer(attacker) || hit.amount <= 0) return;
  wear(attacker, "Mainhand");
  if (!weapon || !isWeapon(weapon)) return;
  const rune = runeOf(weapon), magic = magicOf(weapon), curse = curseOf(weapon);
  if (alive(target)) {
    if (rune === "kenaz") target.setOnFire(3, true);
    else if (rune === "isa") apply(target, "slowness", 40, 1);
    if (magic.frostbite) {
      apply(target, "slowness", Math.round(rand(20 + 20 * magic.frostbite, 30 + 30 * magic.frostbite)), magic.frostbite - 1);
      for (let i = 0; i < 6; i++) particle(target.dimension, "minecraft:snowflake_particle", { x: target.location.x + rand(-0.4, 0.4), y: target.location.y + rand(0.3, 1.6), z: target.location.z + rand(-0.4, 0.4) });
    }
    if (magic.venom) apply(target, "poison", Math.round(rand(20 + 20 * magic.venom, 30 + 30 * magic.venom)), 0);
    if (magic.mirror_strike && Math.random() < 0.1 * magic.mirror_strike) mirror(attacker, target, hit.amount / 2);
  }
  if (magic.lifesteal) heal(attacker, 0.5 * magic.lifesteal);
  if (curse?.id === "blood" && !curse.lifted && attacker.id !== target.id) toll(attacker);
});

/** Ein Spiegelbild der Klinge schlägt elf Ticks später noch einmal zu (so lange schützt das Spiel vor dem nächsten Hieb). */
function mirror(attacker, target, amount) {
  later(11, () => {
    if (!alive(target) || !attacker.isValid) return;
    const at = target.location;
    for (let i = 0; i < 8; i++) particle(target.dimension, "minecraft:magic_critical_hit_emitter", { x: at.x + rand(-0.4, 0.4), y: at.y + rand(0.5, 1.6), z: at.z + rand(-0.4, 0.4) });
    sound(target.dimension, "block.enchanting_table.use", at, { volume: 0.5, pitch: 1.7 });
    hurt(target, amount, attacker, "magic");
  }, "Spiegelschlag");
}

/** Der Blutzoll: ein halbes Herz je Treffer, nie das letzte. */
export function toll(player) {
  const health = player.getComponent("minecraft:health");
  if (player.getGameMode() === "Creative" || health.currentValue <= 1) return;
  health.setCurrentValue(Math.max(1, health.currentValue - 1));
  for (let i = 0; i < 5; i++) particle(player.dimension, "kingdomsatwar:effect", { x: player.location.x + rand(-0.25, 0.25), y: player.location.y + rand(0.6, 1.2), z: player.location.z + rand(-0.25, 0.25) }, { "variable.color": { red: 0.54, green: 0.06, blue: 0.06 } });
}

// Rune der Weisheit: anderthalbmal so viel Erfahrung – die halbe Menge obendrauf, so viel wie das Wesen gab
world.afterEvents.entityDie.subscribe(guard("Ansuz", ({ deadEntity, damageSource }) => {
  const killer = damageSource.damagingEntity;
  if (!isPlayer(killer) || !killer.isValid || damageSource.damagingProjectile) return;
  if (runeOf(killer.getComponent("minecraft:equippable").getEquipment("Mainhand")) !== "ansuz") return;
  const { dimension, location } = deadEntity;
  // die Kugeln des Spiels liegen gleich darauf dort: jede zweite bekommt eine Schwester
  later(2, () => {
    const orbs = dimension.getEntities({ type: "minecraft:xp_orb", location, maxDistance: 2.5 });
    for (let i = 0; i < Math.ceil(orbs.length / 2); i++) dimension.spawnEntity("minecraft:xp_orb", location);
  }, "Ansuz");
}));

// ------------------------------------------------------------------------------------------- Haltbarkeit
/** Geschmiedetes hält länger: Von 1 + x abgenutzten Punkten kommt x zurück. */
const worn = new Map();
function wear(player, name) {
  if (!player.isValid) return;
  const slot = player.getComponent("minecraft:equippable").getEquipmentSlot(name), key = `${player.id}|${name}`;
  const share = slot.hasItem() ? GRADES[slot.getDynamicProperty("kaw:forge") ?? 0]?.durability : 0;
  if (!share) return void worn.delete(key);
  const stack = slot.getItem(), state = stack.getComponent("minecraft:durability"), before = worn.get(key);
  if (!state) return;
  if (before?.id === stack.typeId && state.damage > before.damage && Math.random() < share / (1 + share)) {
    state.damage -= 1;
    slot.setItem(stack);
  }
  worn.set(key, { id: stack.typeId, damage: state.damage });
}
world.afterEvents.playerBreakBlock.subscribe(guard("Haltbarkeit", ({ player }) => wear(player, "Mainhand")));
afterDamage("Haltbarkeit der Rüstung", hit => {
  if (isPlayer(hit.target)) for (const name of Object.values(WORN)) wear(hit.target, name);
});

// ------------------------------------------------------------------------------------------- was man am Körper trägt
/** Spieler -> { sign, pieces, main, totals } */
const looks = new Map();
export const outfit = player => looks.get(player.id);
/** Stufe einer Verzauberung der Mod an dem, was er trägt (Summe aller Teile) – auch für andere Themen: `stat(player, "ench_trap_sense")`. */
export const wornMagic = (player, id) => looks.get(player.id)?.totals[id] ?? 0;

const sign = stack => (stack ? `${stack.typeId}/${forgeOf(stack)}/${runeOf(stack) ?? ""}/${stack.getDynamicProperty("kaw:curse") ?? ""}${stack.getDynamicProperty("kaw:lifted") ? "+" : ""}/${stack.getDynamicProperty("kaw:ench") ?? ""}` : "-");

/** Mehr Rüstung, als man hat, als Anteil weniger Schaden: `more` Punkte zu `base` dazu. */
export const armorShare = (base, more) => {
  const before = 0.04 * Math.min(20, base), after = 0.04 * Math.min(20, base + more);
  return before >= 0.8 ? 0 : (after - before) / (1 - before);
};
/** Der Schutzzauber wirkt in der Mod 1,15-mal so stark: `points` sind seine Schutzpunkte (höchstens 20, je 4 %). */
export const spellShare = points => {
  const p = Math.min(20, points);
  return p ? (Math.min(20, p * 1.15) - p) * 0.04 / (1 - 0.04 * p) : 0;
};

/** Alles, was Rüstung und Stück in der Hand an Werten geben (ohne die Waffe selbst). */
export function outfitStats(pieces, main) {
  const values = {}, totals = {};
  const add = (name, amount) => (values[name] = (values[name] ?? 0) + amount);
  let base = 0, armor = 0, tough = 0;
  const spell = { protection: 0, fire_protection: 0, blast_protection: 0, projectile_protection: 0, feather_falling: 0 };
  for (const stack of pieces) {
    if (!stack || !armorSlot(stack)) continue;
    const grade = GRADES[forgeOf(stack)], rune = runeOf(stack), magic = magicOf(stack);
    base += powerOf(stack);
    armor += grade.armor;
    tough += grade.toughness;
    if (curseOf(stack) && isArmor(stack)) {
      armor += 2;
      tough += 1;
    }
    if (rune === "berkano") armor += 1;
    else if (rune === "uruz") {
      add("health", 1);
      add("steadfast", 0.1);
    } else if (rune === "ehwaz") add("speed", 0.04);
    else if (rune === "laguz") add("breath", 1);
    for (const [id, level] of Object.entries(magic)) totals[id] = (totals[id] ?? 0) + level;
    for (const [id, level] of Object.entries(vanillaAll(stack))) if (id in spell) spell[id] += level;
  }
  const solid = armorShare(base, armor) + 0.015 * tough;
  if (solid) for (const name of ["protection_melee", "protection_projectile", "protection_explosion"]) add(name, solid);
  if (spell.protection) add("protection", spellShare(spell.protection));
  for (const [id, name, weight] of [["fire_protection", "protection_fire", 2], ["blast_protection", "protection_explosion", 2], ["projectile_protection", "protection_projectile", 2], ["feather_falling", "protection_fall", 3]]) {
    if (spell[id]) add(name, spellShare(spell[id] * weight + spell.protection) - spellShare(spell.protection));
  }
  if (totals.vitality) add("health", 2 * totals.vitality);
  if (totals.windstride) add("speed", 0.06 * totals.windstride);
  if (totals.weight_curse) add("speed", -0.05 * totals.weight_curse);
  if (totals.steadfast) add("steadfast", 0.15 * totals.steadfast);
  if (totals.leaping) {
    add("jump", totals.leaping >= 2 ? 1 : 0.999999);
    add("protection_fall", 0.12 * totals.leaping);
  }
  for (const [id, level] of Object.entries(totals)) add(`ench_${id}`, level);
  if (main && isTool(main)) {
    const mining = GRADES[forgeOf(main)].mining / 8 + 0.06 * (vanillaAll(main).efficiency ?? 0);
    if (mining) add("mining", mining);
  }
  return { values, totals };
}

function look(player) {
  const worn_ = player.getComponent("minecraft:equippable");
  if (!worn_) return;
  const pieces = Object.values(WORN).map(slot => worn_.getEquipment(slot)), main = worn_.getEquipment("Mainhand");
  const before = looks.get(player.id);
  // Verzauberungen von Minecraft ändern sich nur mit dem Stück – alle zehn Sekunden sehen wir trotzdem ganz nach
  const now = `${[...pieces, main].map(sign).join("|")}|${Math.floor(system.currentTick / 200)}`;
  if (before?.sign === now) return;
  const { values, totals } = outfitStats(pieces, main);
  looks.set(player.id, { sign: now, pieces, main, totals });
  setStats(player, "ausruestung", values);
}
every(10, () => world.getAllPlayers().forEach(guard("Ausrüstung", look)), "Ausrüstung");
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  looks.delete(playerId);
  for (const slot of [...Object.values(WORN), "Mainhand"]) worn.delete(`${playerId}|${slot}`);
});
/** Sofort neu rechnen (nach einer Änderung an einem Stück). */
export const refit = player => {
  looks.delete(player.id);
  look(player);
};

// Drachenschuppe schützt vor allem, was von Drachen kommt (je Stufe zweieinhalb Schutzpunkte)
onDamage("Drachenschuppe", 125, hit => {
  if (!isPlayer(hit.target) || !hit.attacker || !dragon(hit.attacker)) return;
  const level = wornMagic(hit.target, "dragonscale");
  if (level) hit.amount *= 1 - Math.min(0.8, 0.1 * level);
});

// Eulenauge und die Rune des Wassers
every(20, () => {
  for (const player of world.getAllPlayers()) {
    const own = looks.get(player.id);
    if (!own) continue;
    if (own.totals.owl_eye) {
      const sees = player.getEffect("night_vision");
      if (!sees || sees.duration < 260) player.addEffect("night_vision", 400, { showParticles: false });
      own.owl = true;
    } else if (own.owl) {
      own.owl = false;
      if ((player.getEffect("night_vision")?.duration ?? 0) <= 400) player.removeEffect("night_vision");
    }
    const breath = own.pieces.filter(stack => runeOf(stack) === "laguz").length;
    if (breath && player.isInWater) {
      const lungs = player.getComponent("minecraft:breathable");
      // je Stück ein Punkt Atemzuschlag wie in Java: Von (1 + n) Sekunden kosten nur eine Luft
      if (lungs && Math.random() < breath / (1 + breath)) lungs.airSupply = Math.min(lungs.totalSupply * 20, lungs.airSupply + 20);
      if (player.isSwimming) player.applyImpulse({ x: player.getViewDirection().x * 0.03 * breath, y: player.getViewDirection().y * 0.03 * breath, z: player.getViewDirection().z * 0.03 * breath });
    }
  }
}, "Eulenauge und Laguz");

// Standhaft: Ein Teil des Rückstoßes wird gleich wieder aufgehoben
afterDamage("Standhaft", hit => {
  if (!isPlayer(hit.target) || !hit.melee) return;
  const values = outfitStats(looks.get(hit.target.id)?.pieces ?? [], undefined).values;
  const hold = 0.68 * Math.min(1, values.steadfast ?? 0);               // gemessen: Der Weg schrumpft stärker als das Tempo
  if (hold <= 0) return;
  later(1, () => {
    if (!alive(hit.target)) return;
    const v = hit.target.getVelocity();
    if (Math.hypot(v.x, v.z) > 0.05) hit.target.applyImpulse({ x: -v.x * hold, y: 0, z: -v.z * hold });
  }, "Standhaft");
});
