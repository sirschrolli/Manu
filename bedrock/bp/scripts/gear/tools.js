// Werkzeuge mit eigener Kunst: Bergmannshammer (drei mal drei), Adernbrecher (die ganze Ader), Glutspitzhacke (schmilzt, was sie fördert),
// Erzspürer (Erze leuchten durch den Fels). Weitere Blöcke brechen so, als hätte er sie selbst abgebaut: Beute mit den Verzauberungen, Haltbarkeit,
// Erfahrung – und nur, wo er darf (`may_break`). Zahlen aus item/armory der Java-Mod.
import { BlockPermutation, BlockTypes, BlockVolume, ItemStack, system, world } from "@minecraft/server";
import { ask, emit } from "../core/bus.js";
import { onTap } from "../core/press.js";
import { every, guard, later } from "../core/time.js";
import { isBlade } from "../core/webs.js";
import { ORES } from "../data/foes.js";
import { ORE_XP, SMELT } from "../data/magic.js";
import { flatOf, ringOf } from "../magic/fx.js";
import { creative, enchantment, eyes, fx, inHand, short, snd, wear } from "./lib.js";
import { markPlace } from "./reveal.js";
import { gearItem } from "./use.js";

const center = ({ x, y, z }) => ({ x: x + 0.5, y: y + 0.5, z: z + 0.5 });
const keyOf = ({ x, y, z }) => `${x},${y},${z}`;
/** Erz und Tiefenschiefer-Erz derselben Sorte gehören zu einer Ader. */
const kindOf = id => short(id).replace(/^(lit_)?(deepslate_|deep_|blackstone_)?/, "").replace(/^lit_/, "");
export const isOre = id => id in ORES || id in ORE_XP;

const TIERS = [["minecraft:netherite_tier", 4], ["minecraft:diamond_tier", 3], ["minecraft:iron_tier", 2], ["minecraft:copper_tier", 1], ["minecraft:stone_tier", 1]];
const tierOf = tool => (tool?.hasTag("minecraft:is_pickaxe") ? TIERS.find(([tag]) => tool.hasTag(tag))?.[1] ?? 0 : -1);
const NEEDS = [["minecraft:netherite_tier_destructible", 4], ["minecraft:diamond_tier_destructible", 3], ["minecraft:iron_tier_destructible", 2], ["minecraft:stone_tier_destructible", 1]];
/** Baut diese Spitzhacke den Block ab, und fällt dabei etwas heraus? */
function fits(tool, permutation) {
  if (!permutation.hasTag("minecraft:is_pickaxe_item_destructible")) return isOre(permutation.type.id) && tierOf(tool) >= (ORES[permutation.type.id]?.[1] ?? 0);
  return tierOf(tool) >= (NEEDS.find(([tag]) => permutation.hasTag(tag))?.[1] ?? 0);
}

/** Erfahrungskugeln am Ort; viele auf einmal bekommt er gleich gutgeschrieben. */
function xp(player, at, amount) {
  if (amount <= 0) return;
  if (amount > 8) return void player.addExperience(amount);
  try {
    for (let i = 0; i < amount; i++) player.dimension.spawnEntity("minecraft:xp_orb", at);
  } catch {
    player.addExperience(amount);
  }
}
const oreXp = (id, tool) => {
  const range = ORE_XP[id];
  return range && !enchantment(tool, "silk_touch") ? range[0] + Math.floor(Math.random() * (range[1] - range[0] + 1)) : 0;
};

/** Was die Glutspitzhacke aus einem Fund macht. */
const smelted = stack => (SMELT[stack.typeId] ? new ItemStack(SMELT[stack.typeId], stack.amount) : stack);
const glow = (dimension, at) => {
  fx(dimension, "FLAME", at, 10, 0.3, 0.02);
  fx(dimension, "LAVA", at, 2, 0.2);
  snd(dimension, "FIRECHARGE_USE", at, 0.35, 1.4);
};

/** Bricht weitere Blöcke als dieser Spieler, bis sein Werkzeug zerbricht. Gibt zurück, wie viele es waren. */
export function breakAs(player, blocks) {
  const { dimension } = player, name = inHand(player)?.typeId, free = creative(player);
  let broken = 0, orbs = 0, fame = 0;
  for (const block of blocks) {
    const tool = inHand(player);
    if (tool?.typeId !== name || !block.isValid || block.isAir || !ask("may_break", { player, block }, true)) continue;
    const { permutation } = block, id = block.typeId, at = center(block.location);
    if (!free) {
      for (const stack of world.getLootTableManager().generateLootFromBlockPermutation(permutation, tool) ?? []) dimension.spawnItem(short(name) === "ember_pickaxe" ? smelted(stack) : stack, at);
      orbs += oreXp(id, tool);
      if (!enchantment(tool, "silk_touch")) fame += ORES[id]?.[0] ?? 0;
    }
    fx(dimension, "BLOCK", at, 10, 0.25, 0.05, { block: id });
    block.setType("minecraft:air");
    broken++;
    if (!wear(player, 1)) break;
  }
  if (broken && !free) {
    xp(player, player.location, orbs);
    if (fame) emit("hero_xp", { player, amount: fame, reason: "ore" });
  }
  return broken;
}

/** Auf welche Achse die Seite zeigt, auf die er schaut: Der Block ist schon fort, darum rechnen wir, wo der Blick in ihn eintrat. */
function axis(player, at) {
  const from = eyes(player), dir = player.getViewDirection();
  let best = "y", latest = -Infinity;
  for (const a of ["x", "y", "z"]) {
    if (Math.abs(dir[a]) < 1e-6) continue;
    const enter = ((dir[a] > 0 ? at[a] : at[a] + 1) - from[a]) / dir[a];
    if (enter > latest) [best, latest] = [a, enter];
  }
  return best;
}
/** Was mehr ist als ein Stein (in Java ein Blockobjekt), bleibt neben dem Schlag stehen: Wer es mitnehmen will, schlägt darauf. */
const WHOLE = /:(mob_spawner|trial_spawner|vault|bell|enchanting_table|ender_chest|beacon|conduit|\w*copper_golem_statue|waystone|magic_table|float_crystal|lift_crystal|brew_kettle|still|pendulum|border_stone|world_eater_trophy)$/;
/** Die acht Nachbarn quer zur Blickseite, soweit der Hammer sie schafft (kein Behälter, kein Wegstein, nichts viel Härteres als die Mitte). */
export function plane(player, at, middle) {
  const tool = inHand(player), side = axis(player, at), found = [], hard = NEEDS.find(([tag]) => middle.hasTag(tag))?.[1] ?? 0;
  for (let a = -1; a <= 1; a++) {
    for (let b = -1; b <= 1; b++) {
      if (!a && !b) continue;
      const block = player.dimension.getBlock(side === "x" ? { x: at.x, y: at.y + a, z: at.z + b } : side === "y" ? { x: at.x + a, y: at.y, z: at.z + b } : { x: at.x + a, y: at.y + b, z: at.z });
      if (!block || block.isAir || block.isLiquid || block.getComponent("minecraft:inventory") || WHOLE.test(block.typeId) || !fits(tool, block.permutation)) continue;
      if ((NEEDS.find(([tag]) => block.permutation.hasTag(tag))?.[1] ?? 0) > Math.max(hard, 2)) continue;          // kein Obsidian neben Stein
      found.push(block);
    }
  }
  return found;
}
/** Die Ader um einen Block: alle zusammenhängenden derselben Sorte, auch über Ecken, höchstens 48. */
export function vein(player, at, id) {
  const { dimension } = player, tool = inHand(player), kind = kindOf(id), seen = new Set([keyOf(at)]), queue = [at], found = [];
  while (queue.length && found.length < 48) {
    const p = queue.shift();
    for (let dx = -1; dx <= 1; dx++) for (let dy = -1; dy <= 1; dy++) for (let dz = -1; dz <= 1; dz++) {
      const q = { x: p.x + dx, y: p.y + dy, z: p.z + dz }, key = keyOf(q);
      if (seen.has(key) || found.length >= 48) continue;
      seen.add(key);
      let block;
      try {
        block = dimension.getBlock(q);
      } catch {
        continue;
      }
      if (!block || !isOre(block.typeId) || kindOf(block.typeId) !== kind || !fits(tool, block.permutation)) continue;
      found.push(block);
      queue.push(q);
    }
  }
  const far = b => (b.location.x - at.x) ** 2 + (b.location.y - at.y) ** 2 + (b.location.z - at.z) ** 2;
  return found.sort((a, b) => far(a) - far(b));
}

/** Frisch gefallene Gegenstände (für die Glutspitzhacke), nur solange jemand eine in der Hand hat. */
let smelters = 0;
const fresh = [];
world.afterEvents.entitySpawn.subscribe(({ entity }) => {
  if (smelters <= system.currentTick || !entity?.isValid || entity.typeId !== "minecraft:item") return;
  fresh.push({ entity, tick: system.currentTick, at: entity.location });
  while (fresh.length && fresh[0].tick < system.currentTick - 5) fresh.shift();
});
gearItem("ember_pickaxe", { held: () => (smelters = system.currentTick + 20) });
function smeltDrops(dimension, at, since) {
  let any = false;
  for (const { entity, tick, at: where } of fresh) {
    if (tick < since || !entity.isValid || Math.hypot(where.x - at.x, where.y - at.y, where.z - at.z) > 1.2) continue;
    const stack = entity.getComponent("minecraft:item")?.itemStack;
    if (!stack || !SMELT[stack.typeId]) continue;
    const v = entity.getVelocity();
    entity.remove();
    const now = dimension.spawnItem(smelted(stack), where);
    now.clearVelocity();
    now.applyImpulse(v);
    any = true;
  }
  if (any) glow(dimension, at);
}

world.afterEvents.playerBreakBlock.subscribe(guard("Werkzeuge", ({ player, block, brokenBlockPermutation: was, itemStackBeforeBreak: tool, dimension }) => {
  const at = { ...block.location }, id = was.type.id, name = short(tool?.typeId);
  // Die Erze der Mod geben Erfahrung wie die von Minecraft (deren Kugeln macht das Spiel selbst)
  if (id.startsWith("kingdomsatwar:") && ORE_XP[id] && !creative(player) && fits(tool, was)) xp(player, center(at), oreXp(id, tool));
  if (name === "ember_pickaxe" && !creative(player)) {
    const tick = system.currentTick;
    later(1, () => smeltDrops(dimension, center(at), tick), "Glutspitzhacke");
  }
  // Klingen, die kein Schwert sind (Wurfmesser, Phasenklinge): Den Faden einer Spinnwebe gibt das Spiel nur Schwertern
  if (id === "minecraft:web" && !creative(player) && isBlade(tool) && !tool.hasTag("minecraft:is_sword")) dimension.spawnItem(new ItemStack("minecraft:string"), center(at));
  if (player.isSneaking || !fits(tool, was)) return;
  if (name === "miner_hammer") breakAs(player, plane(player, at, was));
  else if (name === "vein_breaker" && isOre(id)) {
    const blocks = vein(player, at, id);
    if (!blocks.length) return;
    for (const b of blocks.slice(0, 24)) fx(dimension, "WITCH", center(b.location), 3, 0.3, 0.01);
    const n = breakAs(player, blocks);
    snd(dimension, "AMETHYST_CLUSTER_BREAK", at, 0.8, 0.7 + Math.min(n, 20) * 0.03);
  }
}));

// ------------------------------------------------------------------------------------------- Abnutzung beim Abbauen
// Minecrafts Werkzeuge verlieren mit jedem Block einen Punkt Haltbarkeit, eigene in Bedrock nie: Das Spiel zieht ihnen nur für Hiebe etwas ab (gemessen, tests/hand_werkzeug.js). Also tun wir es,
// wie in Java: ein Punkt je Block; Gras, Blumen und Fackeln kosten nichts. (Schwertern zieht das Spiel selbst einen ab; tut es das einmal nicht, sind es zwei.)
const FIRM = ["pickaxe", "axe", "shovel", "hoe"].map(tool => `minecraft:is_${tool}_item_destructible`);
/** Spieler -> wann er zuletzt anfing, einen Block abzubauen */
const begun = new Map();
world.afterEvents.playerStartBreakingBlock.subscribe(({ player }) => void begun.set(player.id, system.currentTick));
world.afterEvents.playerLeave.subscribe(({ playerId }) => begun.delete(playerId));
const lost = stack => stack?.getComponent("minecraft:durability")?.damage;
world.afterEvents.playerBreakBlock.subscribe(guard("Abnutzung", ({ player, brokenBlockPermutation: was, itemStackBeforeBreak: before, itemStackAfterBreak: after }) => {
  const points = !before?.typeId.startsWith("kingdomsatwar:") ? 0 : before.hasTag("minecraft:is_tool") ? 1 : before.hasTag("minecraft:is_sword") ? 2 : 0;
  // (`after`: Was das Spiel selbst abzieht, reicht)
  if (!points || lost(after) !== lost(before) || inHand(player)?.typeId !== before.typeId) return;
  // Was im selben Augenblick bricht, war weich – oder das Werkzeug ist so schnell
  if (system.currentTick - (begun.get(player.id) ?? -10) < 1 && !FIRM.some(tag => was.hasTag(tag))) return;
  wear(player, points);
}));

// ------------------------------------------------------------------------------------------- Axt, Hacke und Schaufel an Blöcken der Mod
// Entrinden, Ackerland, Trampelpfade: An Minecrafts Blöcken können das auch unsere Werkzeuge von selbst. Für die Hölzer und Böden der Mod muss es
// hier stehen – dann aber für jede Axt, Hacke und Schaufel.
const SOIL = /^kingdomsatwar:shadow_(soil|grass)$/;
const WORK = [
  ["minecraft:is_axe", id => (/_(log|wood)$/.test(id) && !id.includes(":stripped_") ? id.replace(":", ":stripped_") : undefined), "AXE_STRIP", false],
  ["minecraft:is_hoe", id => (SOIL.test(id) ? "kingdomsatwar:shadow_farmland" : undefined), "HOE_TILL", true],
  ["minecraft:is_shovel", id => (SOIL.test(id) ? "kingdomsatwar:shadow_path" : undefined), "SHOVEL_FLATTEN", true],
];
onTap(guard("Werkzeuge", ({ source: player, itemStack: tool, block, blockFace: face }) => {
  const id = block.typeId;
  if (!tool || !id.startsWith("kingdomsatwar:")) return;
  for (const [tag, turn, sound, open] of WORK) {
    const next = tool.hasTag(tag) && turn(id);
    if (!next || !BlockTypes.get(next) || open && (face === "Down" || !block.above()?.isAir) || !ask("may_break", { player, block }, true)) continue;
    const face_ = block.permutation.getState("minecraft:block_face");
    block.setPermutation(BlockPermutation.resolve(next, face_ === undefined ? undefined : { "minecraft:block_face": face_ }));
    snd(player.dimension, sound, center(block.location), 1, 1);
    wear(player, 1);
    return;
  }
}));

// ------------------------------------------------------------------------------------------- Erzspürer
/** Farbe des Leuchtens je Sorte; die Erze der Königreiche leuchten violett. */
const COLORS = {
  diamond_ore: 0x5cf5e8, emerald_ore: 0x2be36f, gold_ore: 0xffd83a, nether_gold_ore: 0xffd83a, iron_ore: 0xe8b898, copper_ore: 0xe87a4e, redstone_ore: 0xff2a2a, lapis_ore: 0x3a6bff, coal_ore: 0x9a9a9a,
  quartz_ore: 0xf4eee6, ancient_debris: 0xb0704e,
};
const RADIUS = 12, MOST = 160;
/** Alle Erze im Umkreis, die nächsten zuerst. */
export function scan(dimension, at) {
  const c = { x: Math.floor(at.x), y: Math.floor(at.y), z: Math.floor(at.z) }, { min, max } = dimension.heightRange, found = [];
  const volume = new BlockVolume({ x: c.x - RADIUS, y: Math.max(min, c.y - RADIUS), z: c.z - RADIUS }, { x: c.x + RADIUS, y: Math.min(max - 1, c.y + RADIUS), z: c.z + RADIUS });
  for (const p of dimension.getBlocks(volume, { includeTypes: known() }, true).getBlockLocationIterator()) {
    const d = (p.x - c.x) ** 2 + (p.y - c.y) ** 2 + (p.z - c.z) ** 2;
    if (d <= RADIUS * RADIUS) found.push({ p, d });
  }
  return found.sort((a, b) => a.d - b.d).slice(0, MOST).map(({ p }) => p);
}
/** Kennungen aller Erze, die es in diesem Spiel gibt (eine unbekannte ließe die Suche scheitern). */
let types;
const known = () => (types ??= [...new Set([...Object.keys(ORES), ...Object.keys(ORE_XP)])].filter(id => BlockTypes.get(id)));
gearItem("ore_seeker", {
  use({ player, dimension, wear: tire }) {
    const ores = scan(dimension, player.location);
    for (const p of ores) {
      const id = dimension.getBlock(p)?.typeId ?? "";
      markPlace(player, dimension, center(p), 160, { color: COLORS[kindOf(id)] ?? 0xe45cff, glyph: "ore", size: 1.5 });
    }
    const at = player.location;
    ringOf(dimension, "glow", { ...at, y: at.y + 0.1 }, 0.6, { n: 34, grow: 7, ticks: 24, color: 0xb060ff, size: 0.22 });
    flatOf(dimension, "wave", at, 0.5, 9, 22, { color: 0x9a5cff, alpha: 0.5 });
    snd(dimension, "ENDER_EYE_DEATH", at, 0.9, 0.6);
    snd(dimension, "AMETHYST_BLOCK_CHIME", at, 1, 0.8);
    tire(2);
    return 200;
  },
});
every(200, () => {
  while (fresh.length && fresh[0].tick < system.currentTick - 5) fresh.shift();
}, "Werkzeuge");
