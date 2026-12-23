// Verzauberungen der Mod. Bedrock kennt keine eigenen: Sie stehen als Eigenschaft am Stück (`kaw:ench`), als Zeile in der Beschreibung, und wirken
// in gear.js. Zu bekommen wie in Java: Bücher aus Truhen, Dungeons und vom Bibliothekar (Gegenstand „enchanted_tome“), sieben davon auch am
// Zaubertisch. Bücher trägt man am Amboss oder Schmiedeamboss auf: antippen mit dem Buch in der Hand. Regeln: Java enchant/*, dungeon/spoils/*.
import { ItemStack, system, world } from "@minecraft/server";
import { particle, sound } from "../core/fx.js";
import { loreLines, relore, single } from "../core/lore.js";
import { list } from "../core/menu.js";
import { emit } from "../core/bus.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { pick, randInt } from "../core/vec.js";
import { WEAPONS } from "../data/magic.js";
import { creative, nameOf } from "./bag.js";
import { refit, strength } from "./gear.js";
import { armorSlot, kindOf, magicOf, pictureOf, vanillaAll } from "./pieces.js";
import { mainhand } from "./station.js";
import { pieces } from "./runes.js";
import { roman } from "./names.js";

const ARMOR = ["head", "chest", "legs", "feet"], BLADE = ["sword", "axe", "spear"], WEAPON = [...BLADE, "mace", "trident"];
const FIRE = "fire_aspect", SHARP = ["sharpness", "smite", "bane_of_arthropods", "dragonslayer", "guardian_bane", "density", "breach", "impaling"], GUARD = ["protection", "fire_protection", "blast_protection", "projectile_protection", "dragonscale"];
/** Höchste Stufe, worauf es passt, Kosten am Amboss je Stufe, womit es sich nicht verträgt; `table`: Gewicht am Zaubertisch. */
export const MAGIC = {
  dragonslayer: { max: 3, on: WEAPON, cost: 4, not: SHARP }, frostbite: { max: 2, on: BLADE, cost: 4, not: [FIRE, "thunderstrike", "venom"] }, lifesteal: { max: 3, on: BLADE, cost: 8, not: [] },
  armor_breaker: { max: 3, on: ["axe"], cost: 4, not: [] }, volley: { max: 1, on: ["bow"], cost: 6, not: [] }, dragonscale: { max: 4, on: ARMOR, cost: 4, not: GUARD },
  windstride: { max: 2, on: ["feet"], cost: 4, not: [] }, weight_curse: { max: 1, on: ARMOR, cost: 8, not: [], curse: true },
  thunderstrike: { max: 2, on: BLADE, cost: 4, not: [FIRE, "frostbite", "venom"], table: 2 }, venom: { max: 2, on: BLADE, cost: 2, not: [FIRE, "frostbite", "thunderstrike"], table: 3 },
  steadfast: { max: 3, on: ["chest"], cost: 2, not: ["vitality"], table: 4 }, vitality: { max: 3, on: ["chest"], cost: 4, not: ["steadfast"], table: 2 },
  owl_eye: { max: 1, on: ["head"], cost: 4, not: [], table: 2 }, leaping: { max: 2, on: ["feet"], cost: 2, not: [], table: 3 }, angler: { max: 3, on: ["fishing_rod"], cost: 2, not: [], table: 3 },
  trap_sense: { max: 2, on: ["feet"], cost: 4, not: [] }, mirror_strike: { max: 3, on: BLADE, cost: 4, not: [] }, grave_rest: { max: 1, on: undefined, cost: 8, not: ["vanishing"] },
  guardian_bane: { max: 3, on: WEAPON, cost: 4, not: SHARP },
};
/** Die Gruppen der Beutestempel (Java: Tags loot/…). */
export const BOOKS = {
  dungeon_common: ["trap_sense", "mirror_strike", "guardian_bane"], grave_rest: ["grave_rest"], arcane: ["frostbite", "lifesteal", "windstride"], dragon: ["dragonslayer", "dragonscale"],
  realm: ["lifesteal", "armor_breaker", "volley", "windstride"],
};
export const TOME = "kingdomsatwar:enchanted_tome";

export const magicName = (id, level) => join(t(`enchantment.kingdomsatwar.${id}`), MAGIC[id]?.max > 1 ? ` ${roman(level)}` : "");
loreLines("Verzauberungen", 30, stack => Object.entries(magicOf(stack)).filter(([id]) => MAGIC[id]).flatMap(([id, level]) => {
  const line = join(MAGIC[id].curse ? "§c" : "§7", magicName(id, level));
  return stack.typeId === TOME ? [line, join("§8  ", t(`enchantment.kingdomsatwar.${id}.desc`)), join("§8  ", t("kaw.tome.how"))] : [line];
}));

/** Schreibt eine Verzauberung an das Stück (ohne zu fragen, ob sie passt). */
export function enchant(stack, id, level) {
  const all = magicOf(stack);
  all[id] = Math.min(MAGIC[id].max, level);
  stack.setDynamicProperty("kaw:ench", JSON.stringify(all));
  if (id === "grave_rest") stack.keepOnDeath = true;                    // bleibt beim Tod bei ihm
  return relore(stack);
}
/** Ein Buch mit einer Verzauberung der Mod (auch für Händler: `tome("volley", 1)`). */
export const tome = (id, level = 1) => enchant(new ItemStack(TOME), id, level);
/** Ein zufälliges Buch einer Gruppe, jede Stufe gleich wahrscheinlich (wie die Beute in Java). */
export function randomTome(group) {
  const id = pick(BOOKS[group] ?? BOOKS.realm);
  return tome(id, randInt(1, MAGIC[id].max));
}

/** Passt sie auf das Stück? `undefined`: ja, sonst der Grund („kind“, „exclusive“, „max“). */
export function refused(stack, id, level) {
  const rule = MAGIC[id], kind = kindOf(stack);
  if (!single(stack) || stack.typeId === TOME || !kind || (rule.on && !rule.on.includes(kind))) return "kind";
  const own = magicOf(stack), book = vanillaAll(stack);
  if (rule.not.some(other => other !== id && (own[other] || book[other]))) return "exclusive";
  if ((own[id] ?? 0) >= rule.max || (own[id] ?? 0) > level) return "max";
  return undefined;
}
/** Zwei gleiche Stufen ergeben die nächste, wie am Amboss. */
export const joined = (have, level, max) => Math.min(max, have === level ? level + 1 : Math.max(have, level));
/** Stufen, die das Auftragen kostet: wie am Amboss die Hälfte des Preises je Stufe (Bücher), dazu was schon daran ist. */
export const tomeCost = (stack, id, level) => Math.max(1, Math.floor(MAGIC[id].cost / 2)) * level + Object.keys(magicOf(stack)).length + Object.keys(vanillaAll(stack)).length;

/** Mit einem Buch in der Hand am Amboss: auf welches Stück? */
export function tomeMenu(player, block) {
  const book = mainhand(player), [id, level] = Object.entries(magicOf(book))[0] ?? [];
  if (!MAGIC[id]) return undefined;
  const found = pieces(player, stack => refused(stack, id, level) !== "kind");
  return list(player, {
    title: magicName(id, level), body: lines(t(`enchantment.kingdomsatwar.${id}.desc`), "", t(found.length ? "kaw.tome.piece" : "kaw.tome.none")),
    entries: found.map(slot => {
      const stack = slot.getItem(), why = refused(stack, id, level), next = joined(magicOf(stack)[id] ?? 0, level, MAGIC[id].max), cost = tomeCost(stack, id, next);
      const poor = !creative(player) && player.level < cost;
      return {
        text: nameOf(stack.typeId), icon: pictureOf(stack.typeId), info: why ? join("§c", t(`kaw.tome.${why}`)) : join(poor ? "§c" : "§a", t("gui.kingdomsatwar.rune_forge.cost", cost)),
        run: () => {
          if (why || poor) return actionbar(player, "§c", why ? t(`kaw.tome.${why}`) : t("gui.kingdomsatwar.rune_forge.cost", cost));
          const hand = player.getComponent("minecraft:equippable").getEquipmentSlot("Mainhand");
          const piece = slot.hasItem() ? slot.getItem() : undefined;
          if (!hand.hasItem() || hand.typeId !== TOME || piece?.typeId !== stack.typeId) return undefined;
          slot.setItem(enchant(piece, id, next));
          if (!creative(player)) {
            hand.setItem(undefined);
            player.addLevels(-cost);
          }
          refit(player);
          const at = block.bottomCenter();
          sound(block.dimension, "random.anvil_use", at, { volume: 0.8 });
          particle(block.dimension, "enchant", { x: at.x, y: at.y + 1.3, z: at.z }, { count: 24, spread: { x: 0.4, y: 0.3, z: 0.4 }, speed: 0.6 });
          actionbar(player, "§d", magicName(id, next));
          emit("enchanted", { player, id: stack.typeId, magic: id, level: next });
          return undefined;
        },
      };
    }),
  });
}

const ANVILS = new Set(["minecraft:anvil", "minecraft:chipped_anvil", "minecraft:damaged_anvil"]), CHESTS = /chest$|barrel$|shulker_box$/;
/** Spieler -> wann er zuletzt an Amboss, Zaubertisch oder einer Truhe war, und wie viele Stufen er am Zaubertisch hatte */
const visits = new Map();
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Amboss", event => {
  const { player, block, itemStack } = event, id = block.typeId;
  if (ANVILS.has(id)) {
    if (itemStack?.typeId === TOME) {
      event.cancel = true;
      if (event.isFirstEvent) soon(() => tomeMenu(player, block), "Buch auftragen");
      return;
    }
    visits.set(player.id, { at: system.currentTick, what: "anvil" });
  } else if (id === "minecraft:enchanting_table") visits.set(player.id, { at: system.currentTick, what: "table", level: player.level });
  else if (CHESTS.test(id)) visits.set(player.id, { at: system.currentTick, what: "chest" });
}));
world.afterEvents.playerLeave.subscribe(({ playerId }) => (visits.delete(playerId), fanned.delete(playerId)));

// ------------------------------------------------------------------------------------------- Zaubertisch
/** Gewicht aller Verzauberungen von Minecraft, die der Tisch auf so ein Stück legen kann – daran misst sich, wie oft eine der Mod dabei ist. */
const POOL = { sword: 34, axe: 31, spear: 34, chest: 28, feet: 35, head: 32, fishing_rod: 9 };
const BOOK_SHARE = 0.1;

/** Welche der sieben Verzauberungen des Tischs ein eben verzaubertes Stück dazubekommt (meistens keine). */
export function tableGift(kind, taken, power, random = Math.random) {
  const open = Object.entries(MAGIC).filter(([, rule]) => rule.table && rule.on.includes(kind) && !rule.not.some(other => taken[other]));
  const weight = open.reduce((sum, [, rule]) => sum + rule.table, 0);
  if (!weight) return undefined;
  // der Tisch zieht je nach Kraft ein bis drei Verzauberungen – jede davon könnte eine der Mod sein
  const draws = Math.max(1, Math.min(3, Object.keys(taken).length)), chance = 1 - (1 - weight / (weight + (POOL[kind] ?? 35))) ** draws;
  if (random() >= chance) return undefined;
  let left = random() * weight;
  const [id, rule] = open.find(([, r]) => (left -= r.table) < 0) ?? open[0];
  return [id, Math.max(1, Math.min(rule.max, Math.round(rule.max * power * (0.6 + 0.4 * random()))))];
}

// ------------------------------------------------------------------------------------------- was eine Verzauberung von Minecraft hier wirklich bringt
/** Waffen, deren Fähigkeiten dieselben Verzauberungen verstärken (Java: AbilityWeapon). */
const ABLE = new Set(["bannhammer", "creator_scepter", "world_spear", "star_lance"].map(id => `kingdomsatwar:${id}`));
/** Was die Mod stärker macht, als man es gewohnt ist (Java: EnchantPower.BOOSTED) – ihre Bücher sagen es. */
const BOOSTED = new Set([...SHARP.slice(0, 3), "impaling", "power", "protection", "fire_protection", "blast_protection", "projectile_protection", "feather_falling", "efficiency", "lure"]);
const EDGE = [["sharpness", "sharpness", n => 0.75 * n + 0.5], ["smite", "smite", n => 3 * n], ["bane_of_arthropods", "bane", n => 3 * n]];
/** Eine Waffe der Mod, die man auch zum Zuschlagen nimmt. */
const ours = stack => stack.typeId.startsWith("kingdomsatwar:") && (WEAPONS[stack.typeId.slice(14)]?.[0] ?? 0) >= 2;
const figure = value => String(Math.round(value * 100) / 100).replace(".", ",");
/** Zeilen über Schärfe, Bann und Nemesis an einer Waffe der Mod: der Betrag auf dieser Waffe, und um wie viel ihre Fähigkeit härter trifft. */
export function edgeLines(stack) {
  if (stack.typeId === "minecraft:enchanted_book") return Object.keys(vanillaAll(stack)).some(id => BOOSTED.has(id)) ? [join("§2", t("tooltip.kingdomsatwar.enchant.boost"))] : [];
  const force = ours(stack) ? strength(stack) : 0;
  if (!force) return [];
  const book = vanillaAll(stack);
  return EDGE.filter(([id]) => book[id]).flatMap(([id, name, points]) => {
    const flat = points(book[id]);
    return [join("§2", t(`tooltip.kingdomsatwar.enchant.${name}`, figure(flat * force))), ...(ABLE.has(stack.typeId) ? [join("§2", t("tooltip.kingdomsatwar.enchant.ability", Math.round(flat / 7 * 100)))] : [])];
  });
}
loreLines("Kraft der Verzauberungen", 35, edgeLines);
/** Schreibt diese Zeilen neu, wenn sich an den Verzauberungen etwas geändert hat (Zaubertisch, Amboss, Handel – das Spiel sagt es uns nicht). */
function sharpen(stack) {
  const now = stack.typeId === "minecraft:enchanted_book" || ours(stack) ? Object.entries(vanillaAll(stack)).flat().join(" ") : "";
  if ((stack.getDynamicProperty("kaw:edge") ?? "") === now) return false;
  stack.setDynamicProperty("kaw:edge", now || undefined);
  relore(stack);
  return true;
}

/**
 * Auf erbeuteter Rüstung liegt manchmal ein Fluch der Schwere: eine von zwölf Verzauberungen, die eine Truhe in Java auslost. Nur was eben aus einer Truhe
 * kommt und noch nie jemand hatte – nie, was einer selbst verzaubert oder gekauft hat.
 */
export const odds = { heavy: 1 / 12 };

/** Zum ersten Mal in der Hand eines Spielers und verzaubert: Was der Tisch, ein Händler oder eine Truhe in Java dazugelegt hätte. */
export function firstSight(player, slot, stack) {
  if (sharpen(stack)) slot.setItem(stack);
  if (stack.getDynamicProperty("kaw:seen")) return;
  const visit = visits.get(player.id), here = visit && system.currentTick - visit.at < 20 * 60 ? visit : undefined;
  const taken = stack.typeId === "minecraft:enchanted_book" ? undefined : vanillaAll(stack);
  if (taken) {
    if (!Object.keys(taken).length) return;
    stack.setDynamicProperty("kaw:seen", true);
    if (here?.what !== "anvil") {
      const top = Math.max(...Object.values(taken)), gift = tableGift(kindOf(stack), taken, Math.min(1, 0.35 + 0.16 * top));
      if (gift) enchant(stack, ...gift);
      else if (here?.what === "chest" && armorSlot(stack) && Math.random() < odds.heavy) enchant(stack, "weight_curse", 1);
    }
    slot.setItem(stack);
  } else if (here?.what !== "table" || !here.level) return;
  else if (Math.random() < BOOK_SHARE) {
    const table = Object.keys(MAGIC).filter(id => MAGIC[id].table), id = pick(table);
    slot.setItem(tome(id, randInt(1, MAGIC[id].max)));
  }
  if (here?.what === "table") lapis(player, here);
}

/** Der Zaubertisch will in dieser Welt doppelt so viel Lapislazuli: Der zweite Teil geht aus dem Inventar – fehlt er, kostet es Erfahrung. */
function lapis(player, visit) {
  const spent = Math.max(0, Math.min(3, visit.level - player.level));
  visit.level = player.level;
  if (!spent || creative(player)) return;
  let left = spent;
  const bag = player.getComponent("minecraft:inventory").container;
  for (let i = 0; i < bag.size && left > 0; i++) {
    const slot = bag.getSlot(i);
    if (!slot.hasItem() || slot.typeId !== "minecraft:lapis_lazuli") continue;
    const some = Math.min(left, slot.amount);
    if (some === slot.amount) slot.setItem(undefined);
    else slot.amount -= some;
    left -= some;
  }
  if (left) player.addLevels(-left);
  actionbar(player, "§9", t("kaw.enchant.lapis", spent));
}

// ------------------------------------------------------------------------------------------- Pfeilhagel
/** Der Bogen schießt drei Pfeile auf einmal, zwölf Grad auseinander. */
const own = new Set();
/** Spieler -> Tick des letzten Fächers: Was gleich darauf noch erscheint, sind Zugaben, auch die der Krone „Pfeilhagel“ – sonst riefe ein Fächer den nächsten. */
const fanned = new Map();
world.afterEvents.entitySpawn.subscribe(guard("Pfeilhagel", ({ entity }) => {
  if (!entity.isValid || !/arrow/.test(entity.typeId) || own.delete(entity.id)) return;
  const shooter = entity.getComponent("minecraft:projectile")?.owner;
  if (!shooter?.isValid || shooter.typeId !== "minecraft:player" || Math.abs(system.currentTick - (fanned.get(shooter.id) ?? -99)) < 4) return;
  const bow = mainhand(shooter);
  if (kindOf(bow) !== "bow" || !magicOf(bow).volley) return;
  fanned.set(shooter.id, system.currentTick);
  const speed = entity.getVelocity(), dimension = entity.dimension, at = entity.location;
  for (const angle of [-12, 12]) {
    const a = angle * Math.PI / 180, more = dimension.spawnEntity(entity.typeId, at);
    own.add(more.id);
    const flying = more.getComponent("minecraft:projectile");
    if (!flying) continue;
    flying.owner = shooter;
    flying.shoot({ x: speed.x * Math.cos(a) - speed.z * Math.sin(a), y: speed.y, z: speed.x * Math.sin(a) + speed.z * Math.cos(a) });
    more.addTag("kaw_volley");                                          // Zugaben hebt keiner auf (siehe unten)
  }
}));
world.afterEvents.projectileHitBlock.subscribe(guard("Pfeilhagel: liegen", ({ projectile }) => {
  if (projectile?.isValid && projectile.hasTag("kaw_volley")) projectile.remove();
}));
