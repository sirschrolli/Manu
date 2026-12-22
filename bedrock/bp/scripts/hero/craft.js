// Abbauen, Fällen, Ernten (HeroCraft, HeroCrowns und HeroJewels der Java-Mod): ein zweites Erz, ein Stamm mehr, ein Setzling, reichere Ernte und
// Neusäen – dazu die Kronen Erzader, Baumfäller und Große Ernte und die Kleinode Felsbrecher, Neues Grün und Goldene Ernte. Geduckt gilt nur der
// eine Block.
import { BlockPermutation, EquipmentSlot, GameMode, ItemStack, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { actionbar, t } from "../core/text.js";
import { guard, job, later } from "../core/time.js";
import { ORES } from "../data/foes.js";
import { CROWN, JEWEL, LEVEL, PER } from "../data/hero.js";
import { roll } from "./crowns.js";
import { award, enchantment, oreXp, pickaxeTier } from "./level.js";
import { cloud, sound } from "./light.js";
import { crop, isLog, natural, ripe, saplingOf, wildLeaf, young } from "./plants.js";
import { talentValue } from "./powers.js";
import { has, hero, mastered, rank, talentPoints } from "./state.js";

const loot = (permutation, tool) => world.getLootTableManager().generateLootFromBlockPermutation(permutation, tool) ?? [];
const middle = at => ({ x: Math.floor(at.x) + 0.5, y: Math.floor(at.y) + 0.3, z: Math.floor(at.z) + 0.5 });
const drop = (dimension, at, id, count = 1) => dimension.spawnItem(new ItemStack(id, count), middle(at));
const tool = player => player.getComponent("minecraft:equippable")?.getEquipment(EquipmentSlot.Mainhand);
const is = (stack, kind) => !!stack?.hasTag(`minecraft:is_${kind}`);

/** Meisterschaft: Aussicht auf ein zweites Erz, einen Stamm mehr, auf Neusäen. */
const mastery = (player, talent) => mastered(talentPoints(hero(player), talent));
const farming = player => Math.min(1, talentValue(hero(player), "farming") / 100);
const replant = player => (has(player, "harvest") ? 1 : Math.min(1, LEVEL.FARM_REPLANT * mastery(player, "farming")));

/** Was es zu einem abgebauten Block noch dazugibt. */
function extras(player, dimension, at, permutation, stack) {
  const id = permutation.type.id;
  if (ORES[id]) {
    if (!enchantment(stack, "silk_touch") && pickaxeTier(stack) >= ORES[id][1] && Math.random() < LEVEL.MINING_DOUBLE * mastery(player, "mining")) {
      const [first] = loot(permutation, stack);
      if (first) drop(dimension, at, first.typeId);
    }
  } else if (isLog(id)) {
    if (Math.random() < LEVEL.WOOD_EXTRA * mastery(player, "woodcutting")) drop(dimension, at, id);
    if (Math.random() < PER.FORESTER_SAPLING * rank(player, "forester")) {
      const sapling = saplingOf(id);
      if (sapling) drop(dimension, at, sapling);
    }
  } else if (ripe(permutation)) {
    const { seed } = crop(permutation), pieces = loot(permutation, stack);
    const fruit = pieces.find(piece => piece.typeId !== seed) ?? pieces[0];
    if (fruit && Math.random() < farming(player)) drop(dimension, at, fruit.typeId);
    if (Math.random() < replant(player)) later(1, () => sow(dimension, at, permutation, seed ?? pieces[0]?.typeId), "Neusäen");
  }
}

/** Sät gleich wieder aus – mit einem Samen aus der Ernte, die dort liegt. */
function sow(dimension, at, permutation, seed) {
  const block = dimension.getBlock(at);
  if (!block?.isAir || !seed) return;
  const lying = dimension.getEntities({ type: "minecraft:item", location: middle(at), maxDistance: 2.5 }).find(e => e.getComponent("minecraft:item")?.itemStack.typeId === seed);
  if (!lying) return;
  const stack = lying.getComponent("minecraft:item").itemStack, where = { ...lying.location };
  lying.remove();
  if (stack.amount > 1) {
    stack.amount -= 1;
    dimension.spawnItem(stack, where).clearVelocity();
  }
  block.setPermutation(young(permutation));
}

/** Nutzt das Werkzeug in der Hand um eins ab. `false`, wenn es zerbrochen oder ein anderes ist. */
function wear(player, kind) {
  const slot = player.getComponent("minecraft:equippable")?.getEquipmentSlot(EquipmentSlot.Mainhand);
  if (!slot?.hasItem() || slot.typeId !== kind) return false;
  const stack = slot.getItem(), life = stack.getComponent("minecraft:durability");
  if (!life || life.unbreakable) return true;
  if (Math.random() * 100 >= life.getDamageChance(enchantment(stack, "unbreaking"))) return true;
  if (life.damage + 1 >= life.maxDurability) {
    slot.setItem(undefined);
    sound(player.dimension, "entity.item.break", player.location);
    return false;
  }
  life.damage += 1;
  slot.setItem(stack);
  return true;
}

/** Erfahrungskugeln, die Erze in Minecraft geben (die der Mod stehen in ihrem Block). */
const ORBS = { coal: [0, 2], diamond: [3, 7], emerald: [3, 7], lapis: [2, 5], redstone: [1, 5], quartz: [2, 5], nether_gold: [0, 1] };
function orbs(id) {
  const name = Object.keys(ORBS).find(key => id.includes(`${key}_ore`));
  if (!name || !id.startsWith("minecraft:")) return 0;
  const [low, high] = ORBS[name];
  return low + Math.floor(Math.random() * (high - low + 1));
}

/** Eine Kraft nimmt diesen Block mit, so als hätte er ihn selbst abgebaut. `false`: Das Werkzeug ist hin. */
function dig(player, at, stack, quiet) {
  const { dimension } = player, block = dimension.getBlock(at);
  if (!block || block.isAir || !ask("may_break", { player, block }, true)) return true;
  if (!wear(player, stack.typeId)) return false;
  const { permutation } = block, pieces = loot(permutation, stack), id = block.typeId;
  block.setType("minecraft:air");
  for (const piece of pieces) dimension.spawnItem(piece, middle(at));
  extras(player, dimension, at, permutation, stack);
  if (!enchantment(stack, "silk_touch")) {
    const xp = oreXp(id, stack), more = orbs(id);
    if (xp) award(player, xp, "ore");
    if (more) dimension.spawnXp(middle(at), more);
  }
  if (!quiet) {
    cloud(dimension, "block", { ...middle(at), y: at.y + 0.5 }, 6, 0.3, 0.05, { block: id });
    sound(dimension, isLog(id) ? "dig.wood" : ripe(permutation) ? "dig.grass" : "dig.stone", at, { volume: 0.7, pitch: 0.8 });
  }
  return true;
}

/** Alles, was mit `origin` zusammenhängt (auch über Ecken) und passt – nah zuerst, ohne ihn selbst. */
function* connected(dimension, origin, match, max) {
  const out = [], seen = new Set([`${origin.x},${origin.y},${origin.z}`]), queue = [origin];
  while (queue.length && out.length < max) {
    const at = queue.shift();
    for (let dx = -1; dx <= 1; dx++) for (let dy = -1; dy <= 1; dy++) for (let dz = -1; dz <= 1; dz++) {
      const next = { x: at.x + dx, y: at.y + dy, z: at.z + dz }, key = `${next.x},${next.y},${next.z}`;
      if (seen.has(key)) continue;
      seen.add(key);
      const block = dimension.getBlock(next);
      if (!block || !match(block)) continue;
      out.push(next);
      queue.push(next);
      if (out.length >= max) return out;
    }
    yield;
  }
  return out;
}
/** Hängt gewachsenes Laub daran (ein Baum, kein Haus)? */
function grown(dimension, logs) {
  for (const { x, y, z } of [...logs].reverse()) {
    for (const [dx, dy, dz] of [[0, 1, 0], [1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1], [0, -1, 0]]) {
      const block = dimension.getBlock({ x: x + dx, y: y + dy, z: z + dz });
      if (block && wildLeaf(block)) return true;
    }
  }
  return false;
}

/** Baut die Stellen nacheinander ab, über mehrere Ticks verteilt. */
function* digAll(player, places, stack) {
  let n = 0;
  for (const at of places) {
    if (!player.isValid || !dig(player, at, stack, n % 4)) return;
    if (++n % 3 === 0) yield;
  }
}

/** Neues Grün: Fällt ein gewachsener Baum, keimt an seinem Fuß gleich sein Setzling, sobald der Fuß frei ist. */
function regrow(dimension, origin, id, tries = 12) {
  const sapling = saplingOf(id);
  if (!sapling || id.includes("stripped_")) return;
  let foot = origin;
  for (let i = 0; i < 32 && isLog(dimension.getBlock({ ...foot, y: foot.y - 1 })?.typeId ?? ""); i++) foot = { ...foot, y: foot.y - 1 };
  const plant = left => {
    const block = dimension.getBlock(foot);
    if (!block) return;
    if (!block.isAir) return void (left > 0 && later(10, () => plant(left - 1), "Neues Grün"));
    if (!natural(block.below())) return;
    block.setPermutation(BlockPermutation.resolve(sapling));
    const at = { ...middle(foot), y: foot.y + 0.4 };
    cloud(dimension, "happy_villager", at, 12, 0.35);
    sound(dimension, "block.azalea.place", at, { volume: 1, pitch: 1.1 });
    sound(dimension, "item.bone_meal.use", at, { volume: 0.6, pitch: 1.2 });
  };
  later(5, () => plant(tries), "Neues Grün");
}

/** Goldene Ernte: Karotten werden golden, Melonen glitzern, anderes lässt Goldklumpen fallen – und ganz selten ein goldener Apfel. */
function golden(player, dimension, at, id) {
  const gold = roll(player, JEWEL.GOLD_CHANCE), apple = roll(player, JEWEL.APPLE_CHANCE);
  if (gold) {
    if (id === "minecraft:carrots") drop(dimension, at, "minecraft:golden_carrot");
    else if (id === "minecraft:melon_block") drop(dimension, at, "minecraft:glistering_melon_slice", 1 + Math.floor(Math.random() * 2));
    else drop(dimension, at, "minecraft:gold_nugget", 2 + Math.floor(Math.random() * 3));
  }
  if (apple) {
    drop(dimension, at, "minecraft:golden_apple");
    actionbar(player, "§6", t("hero.kingdomsatwar.jewel.apple"));
  }
  if (!gold && !apple) return;
  cloud(dimension, "wax_on", middle(at), 14, 0.35, 0.5);
  sound(dimension, "block.amethyst_block.chime", at, { volume: 1, pitch: 1.5 });
  sound(dimension, "block.note_block.chime", at, { volume: 0.8, pitch: 1.8 });
}

/** Was eine Spitzhacke im Vorbeigehen nicht mitnimmt: viel härter als Stein, oder es steckt etwas darin. */
const HARD = /obsidian|ancient_debris|netherite_block|enchanting_table|respawn_anchor|spawner|beacon|reinforced|bedrock|vault|anvil|_door$|lodestone/;
function rocks(player, dimension, at, id) {
  const { x: pitch, y: yaw } = player.getRotation(), sideways = Math.abs(((yaw % 180) + 180) % 180 - 90) < 45;
  const out = [];
  for (let a = -JEWEL.ROCK_RADIUS; a <= JEWEL.ROCK_RADIUS; a++) for (let b = -JEWEL.ROCK_RADIUS; b <= JEWEL.ROCK_RADIUS; b++) {
    if (!a && !b) continue;
    const spot = Math.abs(pitch) > 50 ? { x: at.x + a, y: at.y, z: at.z + b } : sideways ? { x: at.x, y: at.y + a, z: at.z + b } : { x: at.x + a, y: at.y + b, z: at.z };
    const block = dimension.getBlock(spot);
    if (!block || !block.hasTag("minecraft:is_pickaxe_item_destructible") || HARD.test(block.typeId) && !HARD.test(id) || block.getComponent("minecraft:inventory")) continue;
    out.push(spot);
  }
  return out;
}

world.afterEvents.playerBreakBlock.subscribe(guard("Abbauen", ({ player, dimension, block, brokenBlockPermutation: permutation, itemStackBeforeBreak: before }) => {
  if (player.getGameMode() === GameMode.Creative) return;
  const id = permutation.type.id, at = { x: block.x, y: block.y, z: block.z };
  extras(player, dimension, at, permutation, before);
  const fruit = ripe(permutation);
  if (has(player, "golden_harvest") && (fruit || id === "minecraft:melon_block")) golden(player, dimension, at, id);
  if (isLog(id) && (has(player, "regrowth") || has(player, "timber") && is(before, "axe") && !player.isSneaking)) {
    job((function* () {
      const logs = yield* connected(dimension, at, b => isLog(b.typeId), CROWN.TIMBER_MAX);
      if (!grown(dimension, [at, ...logs])) return;
      if (has(player, "regrowth")) regrow(dimension, at, id);
      if (has(player, "timber") && is(before, "axe") && !player.isSneaking) yield* digAll(player, logs, before);
    })(), "Baumfäller");
    return;
  }
  if (player.isSneaking || !tool(player)) return;
  const vein = has(player, "ore_vein") && ORES[id];
  if (vein && pickaxeTier(before) >= ORES[id][1]) {
    job((function* () {
      yield* digAll(player, yield* connected(dimension, at, b => b.typeId === id, CROWN.VEIN_MAX), before);
    })(), "Erzader");
  } else if (fruit && is(before, "hoe") && has(player, "harvest")) {
    const places = [], r = CROWN.HARVEST_RADIUS;
    for (let dx = -r; dx <= r; dx++) for (let dy = -1; dy <= 1; dy++) for (let dz = -r; dz <= r; dz++) {
      const spot = { x: at.x + dx, y: at.y + dy, z: at.z + dz }, other = dimension.getBlock(spot);
      if ((dx || dy || dz) && other && ripe(other.permutation)) places.push(spot);
    }
    job(digAll(player, places, before), "Große Ernte");
  } else if (has(player, "rock_breaker") && is(before, "pickaxe") && !vein && permutation.hasTag("minecraft:is_pickaxe_item_destructible")) {
    job(digAll(player, rocks(player, dimension, at, id), before), "Felsbrecher");
  }
}));
