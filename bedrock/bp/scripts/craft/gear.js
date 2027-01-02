// Was Schmiedegüte, Runen, eigene Verzauberungen und Flüche an einem Stück bewirken. Waffen rechnen beim Treffer, Rüstungen und alles, was der
// Spieler an sich trägt, laufen über die Werte (core/stats.js): Nachgesehen wird, sobald das Spiel eine Änderung im Inventar oder in der Hand meldet.
import { world } from "@minecraft/server";
import { WEAPONS } from "../data/magic.js";
import { GRADES } from "../data/recipes_forge.js";
import { reinforce, warded } from "../core/armor.js";
import { answer, ask, emit } from "../core/bus.js";
import { alive, besides, heal, hurt } from "../core/combat.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { flight, rawBlow } from "../core/window.js";
import { apply } from "../core/effects.js";
import { everyone } from "../core/everyone.js";
import { line, particle, sound } from "../core/fx.js";
import { setStats } from "../core/stats.js";
import { every, guard, later } from "../core/time.js";
import { rand } from "../core/vec.js";
import { guardian } from "../dungeon/tags.js";
import { armorSlot, curseOf, forgeOf, isArmor, isCursed, isTool, isWeapon, kindOf, magicOf, runeOf, vanillaAll, WORN } from "./pieces.js";
import { moreXp } from "./wisdom.js";

const isPlayer = entity => entity?.typeId === "minecraft:player";
const family = (entity, ...names) => names.some(name => entity.getComponent("minecraft:type_family")?.hasTypeFamily(name));
const UNDEAD = new Set(["skeleton", "stray", "bogged", "parched", "wither_skeleton", "zombie", "husk", "drowned", "zombie_villager", "zombie_villager_v2", "zombie_pigman", "zoglin", "phantom", "wither",
  "skeleton_horse", "zombie_horse", "zombie_nautilus", "camel_husk"].map(id => `minecraft:${id}`));
export const undead = entity => UNDEAD.has(entity.typeId) || family(entity, "undead");
export const dragon = entity => entity.typeId === "minecraft:ender_dragon" || family(entity, "kaw_dragon", "dragon", "lindworm");
const arthropod = entity => family(entity, "arthropod");
/** Gegen wen der Wächterbann hilft: König, Herrscher, Wither, Enderdrache und die Wächter der Dungeons (auch an den Waffen der Soldaten: war/army/edge.js). */
export { guardian as boss };
const aquatic = entity => family(entity, "aquatic", "fish", "squid", "guardian");

/** Wie stark Verzauberungen bei diesem Spieler gerade wirken: 1 ganz, 0 gar nicht („Tote Magie“ in einem Dungeon). */
const powerFor = player => ask("enchant_power", { player }, 1);
/** Die Verzauberungen der Mod an einem Stück, so weit sie gerade wirken. */
const active = (stack, power) => {
  const all = magicOf(stack);
  return power >= 1 ? all : Object.fromEntries(Object.entries(all).map(([id, level]) => [id, Math.floor(level * power)]).filter(([, level]) => level));
};

// ------------------------------------------------------------------------------------------- Waffen
/** So hart schlägt in Java ein Diamantschwert zu: Danach sind die Verzauberungen bemessen. */
const REFERENCE = 7;
/** Auf einer Waffe der Mod, die stärker ist, wirkt jede Schadensverzauberung im selben Verhältnis wie auf dem Diamantschwert (Java rules/WeaponPower). */
export const strength = weapon => Math.max(1, (WEAPONS[weapon.typeId.replace("kingdomsatwar:", "")]?.[0] ?? 0) / REFERENCE);

/** Fester Zuschlag eines Stücks auf jeden Hieb gegen `target` (Schmiedegüte, Runen, Fluch, Verzauberungen). */
export function strikeBonus(weapon, target, power = 1) {
  const kind = kindOf(weapon);
  if (!kind || WORN[kind]) return 0;
  let bonus = GRADES[forgeOf(weapon)].damage;
  const melee = isWeapon(weapon), rune = melee ? runeOf(weapon) : undefined, magic = active(weapon, power), book = vanillaAll(weapon), force = strength(weapon);
  if (rune === "thurisaz") bonus += 1.5;
  if (rune === "kenaz" && undead(target)) bonus += 2;
  if (melee && curseOf(weapon)) bonus += 3;                          // auch geläutert behält es seine Kraft
  if (magic.dragonslayer && dragon(target)) bonus += 3 * magic.dragonslayer * force;
  if (magic.guardian_bane && guardian(target)) bonus += 2.5 * magic.guardian_bane * force;
  // Schärfe gibt in der Mod 0,75 je Stufe und 0,5 dazu, Bann, Nemesis und Harpune 3 je Stufe – mal der Stärke der Waffe. Das Spiel selbst rechnet schon
  // 1,25 und 2,5 je Stufe, abgerundet auf ganze Punkte (gemessen): Hier kommt dazu, was noch fehlt (bei Schärfe also erst auf starken Waffen etwas)
  const sharp = book.sharpness ?? 0, edge = Math.floor(1.25 * sharp), more = sharp ? Math.max(0, (0.75 * sharp + 0.5) * force - edge) : 0;
  const slayer = (book.smite && undead(target) ? book.smite : 0) + (book.bane_of_arthropods && arthropod(target) ? book.bane_of_arthropods : 0) + (book.impaling && aquatic(target) ? book.impaling : 0);
  // unter schwacher Magie geht wieder ab, was das Spiel selbst gerechnet hat
  const bane = Math.floor(2.5 * slayer), lost = power < 1 ? (1 - power) * (edge + bane) : 0;
  return bonus - lost + power * (more + 3 * slayer * force - bane);
}

onDamage("Waffen des Handwerks", 15, hit => {
  if (!isPlayer(hit.attacker) || !hit.weapon) return;
  if (hit.projectile) {
    const book = kindOf(hit.weapon) === "bow" ? vanillaAll(hit.weapon) : {};
    if (book.power && hit.projectile.typeId === "minecraft:arrow") {      // je Stufe 0,15 Grundschaden mehr, mal Tempo des Pfeils (Java EnchantPower; Pfeile der Mod kennen keine Stärke)
      const { now, full } = flight(hit.projectile.id);
      reinforce(hit, 0.15 * book.power * now * (full ? 1 + Math.random() / 2 : 1));
    }
    return;
  }
  if (!hit.melee || hit.scripted) return;                               // eine Fähigkeit ist kein Hieb mit der Klinge
  reinforce(hit, strikeBonus(hit.weapon, hit.target, powerFor(hit.attacker)));
});

/**
 * Wie viel weniger Rüstung gegen dieses Stück abhält (`hit.breach`, ein Teil des ganzen Schadens; Java: armor_effectiveness): Rüstungsbrecher zwölf von hundert je Stufe. Durchbruch, den
 * Zauber des Streitkolbens, rechnet das Spiel selbst, aber nur gegen Getragenes; gegen angewachsene Panzer sind es hier die fünfzehn von hundert je Stufe.
 */
export const breachOf = (magic, book, target) => 0.12 * (magic.armor_breaker ?? 0) + (isPlayer(target) ? 0 : 0.15 * (book.breach ?? 0));
// (nach dem Weiterreichen von einem Glied an seinen Boss – CAUGHT in core/damage.js –, denn erst dort steht eine Rüstung im Weg)
onDamage("Rüstungsbrecher", 18, hit => {
  if (!isPlayer(hit.attacker) || hit.projectile || hit.scripted || !hit.weapon || !(hit.melee || hit.cause === "maceSmash")) return;
  const breach = breachOf(active(hit.weapon, powerFor(hit.attacker)), vanillaAll(hit.weapon), hit.target);
  if (breach) hit.breach = breach;
});
// Was ein Wesen von Minecraft angezogen hat, zog das Spiel schon ab, ehe es uns fragt, und verrät es nicht. Wie viel es war, zeigt der bloße Hieb (`rawBlow`): Davon kommt zurück, was
// durchschlägt. Als Erstes, solange `hit.amount` noch genau der Wert des Spiels ist (Stärke und Schwäche, 0.5, gelten dann für alles zusammen).
onDamage("Rüstungsbrecher an Getragenem", 0.3, hit => {
  const { attacker, target } = hit;
  if (!hit.melee || hit.scripted || !hit.weapon || !isPlayer(attacker) || isPlayer(target) || !target.typeId.startsWith("minecraft:")) return;
  const level = active(hit.weapon, powerFor(attacker)).armor_breaker;
  if (!level) return;
  const bare = rawBlow(attacker, target) * warded(target, hit.cause), held = bare > 0 ? 1 - hit.amount / bare : 0;
  if (held > 0.02) hit.amount += bare * Math.min(held, 0.12 * level);
});

/** Donnerschlag: Mit etwas Glück fährt gleich nach dem Hieb ein Blitz in den Getroffenen. Er zählt für sich; was den Hieb härter machte, gilt für ihn nicht. */
export function thunder(target, by, level) {
  if (!alive(target) || Math.random() >= 0.08 + 0.07 * level) return;
  spark(target);
  besides(target, 1 + 1.5 * level, by, "lightning");
}
/** Der Funkenschlag, den man dabei sieht. */
function spark(target) {
  const at = target.location;
  const { dimension } = target, { extent } = target.getAABB(), wide = extent.x * 2, high = extent.y * 2, heart = { x: at.x, y: at.y + high * 0.55, z: at.z };
  sound(dimension, "ambient.weather.lightning.impact", heart, { volume: 0.5, pitch: rand(1.45, 1.75) });
  // ein zackiger Strahl von oben, hellblau mit weißem Kern, dann ein Funkenregen im Getroffenen
  const BENDS = 5, top = at.y + high + 3.2;
  for (let i = 1, from = { x: at.x, y: top, z: at.z }; i <= BENDS; i++) {
    const t = i / BENDS, sway = i === BENDS ? 0 : 0.45 * (1 - t * 0.6), to = { x: at.x + rand(-sway, sway), y: top + (heart.y - top) * t, z: at.z + rand(-sway, sway) };
    line(dimension, "dust", from, to, 0.16, { color: 0x8fd4ff, size: 1.1 });
    line(dimension, "dust", from, to, 0.32, { color: 0xf4fbff, size: 0.7 });
    from = to;
  }
  particle(dimension, "electric_spark", heart, { count: 26, spread: { x: wide * 0.45, y: high * 0.35, z: wide * 0.45 }, speed: 0.4 });
  particle(dimension, "scrape", heart, { count: 10, spread: { x: wide * 0.5, y: high * 0.4, z: wide * 0.5 }, speed: 0.6 });
}
/** Die Mitte eines Wesens (für Teilchen). */
const middle = (entity, share = 0.6) => ({ ...entity.location, y: entity.location.y + entity.getAABB().extent.y * 2 * share });

afterDamage("Waffen des Handwerks", hit => {
  const { attacker, target, weapon } = hit;
  if (!hit.melee || hit.scripted || !isPlayer(attacker) || hit.amount <= 0) return;
  wear(attacker, "Mainhand");
  if (!weapon || !isWeapon(weapon)) return;
  const rune = runeOf(weapon), magic = active(weapon, powerFor(attacker)), curse = curseOf(weapon);
  if (alive(target)) {
    if (rune === "kenaz") target.setOnFire(3, true);
    else if (rune === "isa") apply(target, "slowness", 40, 1);
    if (magic.frostbite) {
      apply(target, "slowness", Math.round(rand(20 + 20 * magic.frostbite, 30 + 30 * magic.frostbite)), magic.frostbite - 1);
      particle(target.dimension, "snowflake", middle(target), { count: 10, spread: { x: 0.3, y: 0.4, z: 0.3 }, speed: 0.02 });
    }
    if (magic.venom) apply(target, "poison", Math.round(rand(20 + 20 * magic.venom, 30 + 30 * magic.venom)), 0);
    if (magic.mirror_strike && Math.random() < 0.1 * magic.mirror_strike) mirror(attacker, target, hit.amount / 2);
    if (magic.thunderstrike) thunder(target, attacker, magic.thunderstrike);
  }
  if (magic.lifesteal) {
    const health = attacker.getComponent("minecraft:health");
    if (health.currentValue < health.effectiveMax) particle(attacker.dimension, "damage_indicator", middle(attacker), { count: 2, spread: { x: 0.25, y: 0.2, z: 0.25 } });
    heal(attacker, 0.5 * magic.lifesteal);
  }
  if (curse?.id === "blood" && !curse.lifted && attacker.id !== target.id) toll(attacker);
});

/** Ein Spiegelbild der Klinge schlägt elf Ticks später noch einmal zu (so lange schützt das Spiel vor dem nächsten Hieb). */
function mirror(attacker, target, amount) {
  later(11, () => {
    if (!alive(target) || !attacker.isValid) return;
    const at = middle(target);
    particle(target.dimension, "block", at, { block: "minecraft:glass", count: 12, spread: { x: 0.3, y: 0.4, z: 0.3 }, speed: 0.05 });
    particle(target.dimension, "sweep_attack", at);
    sound(target.dimension, "chime.amethyst_block", at, { pitch: 1.5 });
    hurt(target, amount, attacker, "magic");
  }, "Spiegelschlag");
}

/** Der Blutzoll: ein halbes Herz je Treffer, nie das letzte. */
export function toll(player) {
  const health = player.getComponent("minecraft:health");
  if (player.getGameMode() === "Creative" || health.currentValue <= 1) return;
  health.setCurrentValue(Math.max(1, health.currentValue - 1));
  particle(player.dimension, "dust", { ...player.location, y: player.location.y + 0.9 }, { color: 0x8a1010, size: 0.9, count: 6, spread: { x: 0.22, y: 0.3, z: 0.22 } });
}

// Rune der Weisheit: anderthalbmal so viel Erfahrung von jedem, den man mit dieser Waffe in der Hand besiegt
moreXp(50, (xp, { killer }) => (runeOf(killer.getComponent("minecraft:equippable").getEquipment("Mainhand")) === "ansuz" ? Math.round(xp * 1.5) : xp));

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
/** Spieler -> { pieces, main, totals, cursed, runes } */
const looks = new Map();
export const outfit = player => looks.get(player.id);
/** Stufe einer Verzauberung der Mod an dem, was er trägt (Summe aller Teile) – auch für andere Themen: `stat(player, "ench_trap_sense")`. */
export const wornMagic = (player, id) => looks.get(player.id)?.totals[id] ?? 0;

/** Der Schutzzauber wirkt in der Mod 1,15-mal so stark: `points` sind seine Schutzpunkte (höchstens 20, je 4 %); unter schwacher Magie weniger. */
export const spellShare = (points, power = 1) => {
  const p = Math.min(20, points);
  return p ? (Math.min(20, points * 1.15 * power) - p) * 0.04 / (1 - 0.04 * p) : 0;
};

/** Alles, was Rüstung und Stück in der Hand an Werten geben (ohne die Waffe selbst); was sie bedeuten, steht in core/stats.js und core/attributes.js. */
export function outfitStats(pieces, main, power = 1) {
  const values = {}, totals = {};
  const add = (name, amount) => amount && (values[name] = Math.round(((values[name] ?? 0) + amount) * 1e4) / 1e4);
  const spell = { protection: 0, fire_protection: 0, blast_protection: 0, projectile_protection: 0, feather_falling: 0 };
  for (const stack of pieces) {
    if (!stack || !armorSlot(stack)) continue;
    const grade = GRADES[forgeOf(stack)], rune = runeOf(stack);
    add("armor", grade.armor);
    add("toughness", grade.toughness);
    if (curseOf(stack) && isArmor(stack)) {                             // auch geläutert behält es seine Kraft
      add("armor", 2);
      add("toughness", 1);
    }
    if (rune === "berkano") add("armor", 1);
    else if (rune === "uruz") {
      add("health", 1);
      add("knockback", 0.1);
    } else if (rune === "ehwaz") add("speed", 0.04);
    else if (rune === "laguz") {
      add("oxygen", 1);
      add("swim", 0.15);
    }
    for (const [id, level] of Object.entries(active(stack, power))) totals[id] = (totals[id] ?? 0) + level;
    for (const [id, level] of Object.entries(vanillaAll(stack))) if (id in spell) spell[id] += level;
  }
  add("protection", spellShare(spell.protection, power));
  for (const [id, name, weight] of [["fire_protection", "protection_fire", 2], ["blast_protection", "protection_explosion", 2], ["projectile_protection", "protection_projectile", 2], ["feather_falling", "protection_fall", 3]]) {
    if (spell[id]) add(name, spellShare(spell[id] * weight + spell.protection, power) - spellShare(spell.protection, power));
  }
  add("health", 2 * (totals.vitality ?? 0));
  add("speed", 0.06 * (totals.windstride ?? 0) - 0.05 * (totals.weight_curse ?? 0));
  add("knockback", 0.15 * (totals.steadfast ?? 0));
  add("jump", 0.4 * (totals.leaping ?? 0));
  add("safe_fall", totals.leaping ?? 0);
  add("night_vision", totals.owl_eye ? 1 : 0);
  for (const [id, level] of Object.entries(totals)) add(`ench_${id}`, level);
  if (main && isTool(main)) {
    add("efficiency", GRADES[forgeOf(main)].mining);
    add("mining", 0.06 * power * (vanillaAll(main).efficiency ?? 0));            // Effizienz gräbt in der Mod je Stufe sechs Hundertstel schneller
  }
  return { values, totals };
}

function look(player) {
  const worn_ = player.getComponent("minecraft:equippable");
  if (!worn_) return;
  const pieces = Object.values(WORN).map(slot => worn_.getEquipment(slot)), main = worn_.getEquipment("Mainhand");
  const before = looks.get(player.id), { values, totals } = outfitStats(pieces, main, powerFor(player));
  const cursed = isWeapon(main) && isCursed(main) || pieces.some(isCursed), runes = isWeapon(main) && !!runeOf(main) && pieces.every(stack => isArmor(stack) && runeOf(stack));
  looks.set(player.id, { pieces, main, totals, cursed, runes });
  setStats(player, "handwerk", values);
  if (cursed && !before?.cursed || runes && !before?.runes) emit("outfit_changed", { player, cursed, runes });
}
/** Bei wem sich etwas geändert haben kann. Was ein Script oder Befehl anlegt, meldet das Spiel nicht: Darum ist jeder alle fünf Sekunden an der Reihe. */
const changed = new Set();
world.afterEvents.playerInventoryItemChange.subscribe(({ player, itemStack, beforeItemStack }) => {
  if (itemStack?.typeId !== beforeItemStack?.typeId) changed.add(player.id);          // nur abgenutzt oder einer weniger: dasselbe Stück
});
for (const name of ["playerHotbarSelectedSlotChange", "playerSpawn"]) world.afterEvents[name].subscribe(({ player }) => changed.add(player.id));
const check = guard("Ausrüstung", look);
let beat = 0;
every(10, () => {
  beat++;
  for (const [i, player] of everyone().entries()) if (changed.delete(player.id) || (beat + i) % 10 === 0) check(player);
}, "Ausrüstung");
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  looks.delete(playerId);
  changed.delete(playerId);
  for (const slot of [...Object.values(WORN), "Mainhand"]) worn.delete(`${playerId}|${slot}`);
});
/** Sofort neu rechnen (nach einer Änderung an einem Stück). */
export const refit = check;

// Drachenschuppe schützt vor allem, was von Drachen kommt (je Stufe zweieinhalb Schutzpunkte)
onDamage("Drachenschuppe", 163, hit => {
  if (!isPlayer(hit.target) || !hit.attacker || !dragon(hit.attacker)) return;
  const level = wornMagic(hit.target, "dragonscale");
  if (level) hit.amount *= 1 - Math.min(0.8, 0.1 * level);
});

// Andere Themen fragen nach den eigenen Verzauberungen eines Gegenstands (Fortschritte)
answer("enchantments", ({ item }) => (item ? Object.keys(magicOf(item)) : undefined));
