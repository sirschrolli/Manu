// Wegsteine und Wegkompass (wie `waystone` in Java): Ein Wegstein heißt nach seiner Landschaft oder so, wie ein Namensschild ihn tauft. Der Kompass
// merkt sich bis zu acht; antippen öffnet sein Fenster mit Richtung und Entfernung, und solange man ihn hält, weist er mit einem Pfeil und einem
// Punkt auf der Ortungsleiste zu dem, den man gewählt hat – ohne Ziel zum Anfang der Welt. (Eine drehende Nadel hat in Bedrock nur der Kompass von
// Minecraft.) Reisen kann man mit den Steinen nicht, das konnte man auch in Java nie.
import { GameMode, ItemStack, LocationWaypoint, system, WaypointTexture, world } from "@minecraft/server";
import { landOf } from "../ambience/land.js";
import { block as blockPart } from "../core/components.js";
import { everyone } from "../core/everyone.js";
import { particle, sound } from "../core/fx.js";
import { confirm, drawn, list, windowOpen } from "../core/menu.js";
import { onUse } from "../core/press.js";
import { struck } from "../core/ray.js";
import { book } from "../core/store.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { every, guard, later } from "../core/time.js";
import { dist, flat, yawTo } from "../core/vec.js";
import { FACE, STONES } from "../data/windows.js";
import { biomeName } from "../hero/level.js";
import { rough } from "../war/compass.js";
import { bearing, roundish } from "./chapters.js";
import * as icons from "./icons.js";

export const STONE = "kingdomsatwar:waystone", COMPASS = "kingdomsatwar:waystone_compass", MAX = 8;
const TAG = "minecraft:name_tag", STATE = "kaw:stones";
/** Dimension|x,y,z -> Name: ein Text vom Namensschild oder { b: Landschaft } */
const stones = book("kaw:waystones", () => ({ v: 1, names: {} }));
const said = (key, ...args) => t(`message.kingdomsatwar.waystone.${key}`, ...args);
const window = (key, ...args) => t(`gui.kingdomsatwar.waystone_compass.${key}`, ...args);
const keyOf = (dimension, { x, y, z }) => `${dimension}|${x},${y},${z}`;
const middle = ({ x, y, z }, up = 1.2) => ({ x: x + 0.5, y: y + up, z: z + 0.5 });

// ------------------------------------------------------------------------------------------------------------------ Namen
/** Wie der Stein heißt (wer noch keinen Namen hat, bekommt den seiner Landschaft). */
export function nameAt(block) {
  const { dimension, location } = block, key = keyOf(dimension.id, location), { names } = stones.data;
  if (names[key] === undefined) {
    names[key] = { b: landOf({ id: "", dimension, location }, dimension.getBiome(location)) };
    stones.touch();
  }
  return names[key];
}
const spoken = name => (typeof name === "string" ? name : t("block.kingdomsatwar.waystone.named", biomeName(name.b)));
export function rename(block, name) {
  stones.data.names[keyOf(block.dimension.id, block.location)] = name;
  stones.touch();
}
function forgetStone(dimension, location) {
  const key = keyOf(dimension.id, location), name = stones.data.names[key];
  if (name === undefined) return undefined;
  delete stones.data.names[key];
  stones.touch();
  return name;
}

// ------------------------------------------------------------------------------------------------------------------ Was der Kompass weiß
/** { list: [{ d, x, y, z, n }], goal } – `goal`: Nummer des Ziels oder −1 */
export function known(slot) {
  const text = slot.getDynamicProperty(STATE);
  return typeof text === "string" ? JSON.parse(text) : { list: [], goal: -1 };
}
function store(slot, state) {
  slot.setDynamicProperty(STATE, JSON.stringify(state));
  const goal = state.list[state.goal];
  slot.setLore([
    { rawtext: [{ text: "§r§7" }, t("item.kingdomsatwar.waystone_compass.count", state.list.length, MAX)] },
    { rawtext: goal ? [{ text: "§r§b" }, t("item.kingdomsatwar.waystone_compass.target", spoken(goal.n))] : [{ text: "§r§8" }, t("item.kingdomsatwar.waystone_compass.spawn")] },
  ]);
}
const SLOTS = ["Mainhand", "Offhand"];
/** Der Platz, in dem jemand gerade einen Wegkompass hält. */
export function compassOf(player) {
  const gear = player.getComponent("minecraft:equippable");
  for (const name of SLOTS) {
    const slot = gear?.getEquipmentSlot(name);
    if (slot?.hasItem() && slot.typeId === COMPASS) return slot;
  }
  return undefined;
}

/** Mit dem Kompass an einem Stein: Er merkt ihn sich und nimmt ihn als Ziel; kennt er ihn schon, lernt er auch einen neuen Namen. */
export function remember(player, slot, block) {
  const state = known(slot), { x, y, z } = block.location, d = block.dimension.id, name = nameAt(block), { dimension } = block;
  const index = state.list.findIndex(stone => stone.d === d && stone.x === x && stone.y === y && stone.z === z);
  if (index < 0 && state.list.length >= MAX) {
    sound(dimension, "SoundEvents.CHISELED_BOOKSHELF_PICKUP_ENCHANTED", block.location, { volume: 0.8, pitch: 0.7 });
    return void actionbar(player, "§c", said("full", MAX));
  }
  if (index >= 0) {
    state.list[index].n = name;
    state.goal = index;
    actionbar(player, "§6", said("target", spoken(name)));
  } else {
    state.goal = state.list.push({ d, x, y, z, n: name }) - 1;
    actionbar(player, "§a", said("saved", spoken(name), state.list.length, MAX));
    particle(dimension, "end_rod", middle(block.location, 1.1), { count: 14, spread: { x: 0.25, y: 0.3, z: 0.25 }, speed: 0.03 });
  }
  store(slot, state);
  quiet(player);
  sound(dimension, "SoundEvents.LODESTONE_COMPASS_LOCK", block.location, { volume: 1 });
  particle(dimension, "enchant", middle(block.location, 1.3), { count: 24, spread: 0.35, speed: 0.5 });
}

/** Steht der Stein nicht mehr? Prüfen lässt sich das nur, wo die Welt geladen ist. */
function gone(stone) {
  try {
    const dimension = world.getDimension(stone.d);
    return dimension.isChunkLoaded(stone) && dimension.getBlock(stone)?.typeId !== STONE;
  } catch {
    return false;
  }
}
function forget(slot, index) {
  const state = known(slot), [stone] = state.list.splice(index, 1);
  if (state.goal === index) state.goal = -1;
  else if (state.goal > index) state.goal--;
  store(slot, state);
  return stone;
}

// ------------------------------------------------------------------------------------------------------------------ Am Stein
/** Spieler -> Tick, in dem er zuletzt einen Stein berührt hat (dann öffnet derselbe Tipp nicht auch noch das Fenster) */
const touched = new Map();
/** Spieler -> bis dahin bleibt die letzte Meldung stehen */
const calm = new Map();
const quiet = (player, ticks = 50) => calm.set(player.id, system.currentTick + ticks);

export function touch(player, block) {
  const now = system.currentTick;
  if (now - (touched.get(player.id) ?? -10) < 5) return;
  touched.set(player.id, now);
  const hand = player.getComponent("minecraft:equippable").getEquipmentSlot("Mainhand"), tag = hand.hasItem() && hand.typeId === TAG ? hand.nameTag : undefined;
  if (tag) {
    rename(block, tag);
    if (player.getGameMode() !== GameMode.Creative) {
      if (hand.amount > 1) hand.amount--;
      else hand.setItem(undefined);
    }
    sound(block.dimension, "SoundEvents.BOOK_PAGE_TURN", block.location, { volume: 1 });
    particle(block.dimension, "enchant", middle(block.location), { count: 20, spread: 0.3, speed: 0.4 });
    actionbar(player, "§6", said("renamed", tag));
    return;
  }
  const slot = compassOf(player);
  if (slot) remember(player, slot, block);
  else actionbar(player, "§7", said("info", spoken(nameAt(block))));
}

/** Steine, in deren Nähe gerade jemand ist: Dimension|x,y,z -> { block, at } */
const near = new Map();
const BEAT = 70, FAR = 64;
/** Spieler -> der Stein (Dimension|x,y,z), zu dem der Kompass in seiner Hand gerade weist */
const aims = new Map();
export const aimOf = player => aims.get(player.id);
/** Der Kristall über dem Stein: ein Teilchen, das sich eine Runde lang dreht. Wer mit dem Kompass hierher unterwegs ist – und nur er –, sieht ihn schneller kreisen
 *  und heller leuchten (Java: WaystoneRenderer). */
function crystal({ dimension, location }, key, at, size) {
  const watching = everyone().filter(player => player.isValid && player.dimension.id === dimension.id && dist(player.location, location) < FAR);
  if (!watching.some(player => aims.get(player.id) === key)) return particle(dimension, "kingdomsatwar:waystone_crystal", at, { size, lit: 0 });
  for (const player of watching) particle(player, "kingdomsatwar:waystone_crystal", at, { size, lit: aims.get(player.id) === key ? 1 : 0 });
  return undefined;
}
blockPart("kingdomsatwar:waystone", {
  onPlayerInteract({ block, player }) {
    if (player) touch(player, block);
  },
  // der Kristall über dem Stein, dazu Zeichen, die zu ihm hinaufschweben
  onTick({ block }) {
    const { dimension, location } = block, key = keyOf(dimension.id, location);
    if (!everyone().some(player => player.isValid && player.dimension.id === dimension.id && dist(player.location, location) < 48)) return;
    near.set(key, { block, at: system.currentTick });
    const open = !block.above() || block.above().isAir || block.above().isLiquid;
    crystal(block, key, middle(location, open ? 1.2 : 1.0), open ? 1 : 0.7);
    if (Math.random() < 0.6) particle(dimension, "enchant", middle(location, 1.3), { count: 3, spread: 0.5, speed: 0.5 });
    if (Math.random() < 0.25) particle(dimension, "end_rod", middle(location, 1.05), { count: 1, spread: 0.12, speed: 0.012 });
  },
});

// Ein getaufter Stein behält seinen Namen, auch wenn man ihn abbaut und woanders aufstellt
const carried = new Map();
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Wegstein", ({ player, itemStack }) => {
  if (itemStack?.typeId === STONE) carried.set(player.id, itemStack.nameTag);
}));
world.afterEvents.playerPlaceBlock.subscribe(guard("Wegstein", ({ player, block }) => {
  if (block.typeId !== STONE) return;
  forgetStone(block.dimension, block.location);
  if (carried.get(player.id)) rename(block, carried.get(player.id));
  else nameAt(block);
}));
world.afterEvents.playerBreakBlock.subscribe(guard("Wegstein", ({ block, dimension, brokenBlockPermutation }) => {
  if (brokenBlockPermutation.type.id !== STONE) return;
  const name = forgetStone(dimension, block.location);
  near.delete(keyOf(dimension.id, block.location));
  if (typeof name !== "string") return;
  const { location } = block;
  later(1, () => {
    for (const drop of dimension.getEntities({ type: "minecraft:item", location: middle(location, 0.5), maxDistance: 2 })) {
      const { itemStack } = drop.getComponent("minecraft:item");
      if (itemStack.typeId !== STONE || itemStack.nameTag) continue;
      itemStack.nameTag = name;
      dimension.spawnItem(itemStack, drop.location);
      return void drop.remove();
    }
  }, "Wegstein");
}));

// ------------------------------------------------------------------------------------------------------------------ Das Fenster
const WORLDS = { "minecraft:overworld": "overworld", "minecraft:nether": "nether", "minecraft:the_end": "end" };
const HERE = 6;
const wind = found => t(`direction.kingdomsatwar.${found.direction}`);
/** „etwa 120 Blöcke Richtung Norden“, „im Nether“, „Du bist da!“ */
function where(player, stone) {
  if (stone.d !== player.dimension.id) return window(`dimension.${WORLDS[stone.d] ?? "other"}`);
  const found = bearing(player.location, stone);
  return found.distance < HERE ? window("here") : window("distance", rough(found.distance, 0), wind(found));
}
const ICON = "textures/kaw/item/waystone_compass_16";

/** Das Zifferblatt für unser Fenster (Aufbau: tools/kaw/compass_ui.py). Oben ist vorne: Wer es öffnet, steht still und sieht, wohin er gehen muss. */
export function dial(player, stones, target) {
  const yaw = player.getRotation().y, field = degrees => ((Math.round((degrees - yaw) / 22.5) % 16) + 16) % 16;
  const near = (from, at) => Math.abs(at.x + 0.5 - from.x) < 1.5 && Math.abs(at.z + 0.5 - from.z) < 1.5;
  const toward = at => (near(player.location, at) ? undefined : field(yawTo(player.location, { x: at.x + 0.5, z: at.z + 0.5 })));
  const here = stone => stone.d === player.dimension.id, spot = target ? here(target) && target : player.dimension.id === "minecraft:overworld" && world.getDefaultSpawnLocation();
  const way = spot ? toward(spot) : undefined;
  const letters = Array(16).fill(""), jewels = Array(16).fill("");
  for (const [name, degrees] of [["south", 0], ["west", 90], ["north", 180], ["east", 270]]) letters[field(degrees)] = join(name === "north" ? "§c" : "§7", window(name));
  // zwei in derselben Richtung: Der spätere rückt ein Feld weiter; das Ziel kommt zuerst
  const order = stones.map((stone, i) => i).filter(i => here(stones[i])).sort((a, b) => (stones[b] === target) - (stones[a] === target));
  for (const i of order) {
    const at = toward(stones[i]), free = at === undefined ? undefined : [0, 1, -1, 2, -2].map(k => (at + k + 16) % 16).find(k => !jewels[k]);
    if (free !== undefined) jewels[free] = `${FACE.tones[i]}${FACE.jewel}`;
  }
  return [way === undefined ? "-" : FACE.needles[way + (target ? 0 : 16)], ...letters, ...jewels];
}

/** Ein Klick auf einen Stein macht ihn zum Ziel, noch einer hebt es auf – wie in Java; vergessen lässt sich einer über den Knopf unten. */
export async function openCompass(player) {
  const slot = compassOf(player);
  if (!slot || windowOpen(player)) return undefined;
  const { list: stones, goal } = known(slot), target = stones[goal], painted = !!drawn(player);
  const short = stone => {
    const found = bearing(player.location, stone);
    return stone.d === player.dimension.id && found.distance >= HERE ? window("distance_short", rough(found.distance, 0), wind(found)) : where(player, stone);
  };
  const places = stones.map((stone, i) => ({
    text: join(i === goal ? (painted ? "§l" : `${icons.PIN} §l`) : "", spoken(stone.n), "§r"), info: painted ? join("§8", short(stone)) : where(player, stone), icon: painted ? undefined : ICON,
    focus: i === goal, run: () => aim(player, i === goal ? undefined : stone),
  }));
  while (painted && places.length < STONES) places.push({ text: join("§8", window("free")), closed: true });
  return list(player, {
    title: window("title"), page: "compass", middle: painted ? dial(player, stones, target) : undefined,
    body: lines(join(target ? "§6" : "§7", target ? said("target", spoken(target.n)) : window(player.dimension.id === "minecraft:overworld" ? "to_spawn" : "spinning"), "§r"),
      target && painted && where(player, target), join("§8", window("count", stones.length, MAX), "§r"), !stones.length && lines("", join("§7", window("free_hint"), "§r"))),
    entries: [
      ...places,
      target && { text: window("clear"), info: painted ? undefined : window("clear_hint"), run: () => aim(player, undefined) },
      stones.length && { text: t("kaw.waystone.forget"), run: () => openForget(player) },
    ],
  });
}
/** Welchen soll er vergessen? */
function openForget(player) {
  const slot = compassOf(player);
  return slot && list(player, {
    title: t("kaw.waystone.forget"), body: join("§7", window("count", known(slot).list.length, MAX)), rows: true,
    entries: [...known(slot).list.map(stone => ({ text: spoken(stone.n), info: where(player, stone), icon: ICON, run: () => drop(player, stone) })), { text: t("kaw.story.back"), run: () => openCompass(player) }],
  });
}
const same = (a, b) => a.d === b.d && a.x === b.x && a.y === b.y && a.z === b.z;
/** Der Kompass kann inzwischen weg sein oder den Stein vergessen haben. */
const find = (player, stone) => {
  const slot = compassOf(player), index = slot ? known(slot).list.findIndex(other => same(other, stone)) : -1;
  return index < 0 ? undefined : { slot, index };
};
function aim(player, stone) {
  const slot = compassOf(player);
  if (!slot) return;
  const state = known(slot), index = stone ? state.list.findIndex(other => same(other, stone)) : -1;
  quiet(player);
  if (stone && index < 0) return;
  if (stone && gone(stone)) {
    forget(slot, index);
    sound(player.dimension, "SoundEvents.CHISELED_BOOKSHELF_PICKUP_ENCHANTED", player.location, { volume: 0.8, pitch: 0.7 });
    return void actionbar(player, "§c", said("gone", spoken(stone.n)));
  }
  state.goal = index;
  store(slot, state);
  sound(player.dimension, "SoundEvents.LODESTONE_COMPASS_LOCK", player.location, { volume: 0.7, pitch: 1.2 });
  actionbar(player, stone ? "§6" : "§7", stone ? said("target", spoken(stone.n)) : said("spawn"));
}
async function drop(player, stone) {
  if (!await confirm(player, { title: t("kaw.waystone.forget"), body: spoken(stone.n), yes: t("kaw.waystone.forget"), no: t("kaw.story.back") })) return openForget(player);
  const found = find(player, stone);
  if (!found) return undefined;
  forget(found.slot, found.index);
  quiet(player);
  sound(player.dimension, "SoundEvents.BOOK_PAGE_TURN", player.location, { volume: 1, pitch: 0.8 });
  return void actionbar(player, "§7", said("forgotten", spoken(stone.n)));
}
onUse(guard("Wegkompass", ({ source, itemStack }) => {
  if (itemStack.typeId !== COMPASS || source.typeId !== "minecraft:player") return;
  later(2, () => source.isValid && system.currentTick - (touched.get(source.id) ?? -10) > 5 && openCompass(source), "Wegkompass");
}));

// ------------------------------------------------------------------------------------------------------------------ In der Hand
/** Der Punkt auf der Ortungsleiste, solange man den Kompass hält: Spieler -> { key, waypoint } */
const marks = new Map();
/** Der Punkt des Kompasses auf der Ortungsleiste (dort stehen auch die von Wegweiser, Karten und Expedition). */
export const markOf = player => marks.get(player.id)?.waypoint;
function mark(player, stone) {
  const key = stone ? keyOf(stone.d, stone) : "", old = marks.get(player.id);
  if ((old?.key ?? "") === key) return;
  if (old?.waypoint.isValid && player.locatorBar.hasWaypoint(old.waypoint)) player.locatorBar.removeWaypoint(old.waypoint);
  marks.delete(player.id);
  if (!stone || stone.d !== player.dimension.id || player.locatorBar.count >= player.locatorBar.maxCount) return;
  const waypoint = new LocationWaypoint({ dimension: player.dimension, ...middle(stone, 1) }, { textureBoundsList: [{ texture: WaypointTexture.SmallStar, lowerBound: 0 }] }, { red: 0.31, green: 0.86, blue: 0.82 });
  player.locatorBar.addWaypoint(waypoint);
  marks.set(player.id, { key, waypoint });
}
const turn = (player, at) => icons.arrow((yawTo(player.location, { x: at.x + 0.5, z: at.z + 0.5 }) - player.getRotation().y) / 45);
function point(player, goal) {
  if (goal && goal.d !== player.dimension.id) return ["§7", spoken(goal.n), " – ", where(player, goal)];
  if (goal) return dist(player.location, goal) < HERE ? [icons.PIN, " §b", spoken(goal.n), " §7– ", window("here")] : [turn(player, goal), " §b", spoken(goal.n), " §7– ", t("kaw.map.blocks", roundish(flat(player.location, goal)))];
  if (player.dimension.id !== "minecraft:overworld") return ["§7", window("spinning")];
  return [turn(player, world.getDefaultSpawnLocation()), " §7", window("to_spawn")];
}
every(10, () => {
  const now = system.currentTick;
  for (const player of everyone()) {
    if (!player.isValid) continue;
    const slot = compassOf(player), state = slot && known(slot);
    let goal = state?.list[state.goal];
    if (goal && now % 40 < 10 && dist(player.location, goal) < 24 && goal.d === player.dimension.id && gone(goal)) {
      forget(slot, state.goal);
      quiet(player);
      actionbar(player, "§c", said("gone", spoken(goal.n)));
      goal = undefined;
    }
    if (goal) aims.set(player.id, keyOf(goal.d, goal));
    else aims.delete(player.id);
    if (goal || marks.has(player.id)) mark(player, goal);
    if (slot && (calm.get(player.id) ?? 0) < now) actionbar(player, ...point(player, goal));
    else if (!slot && near.size) look(player);
  }
  if (now % 100 < 10) for (const [key, { at }] of near) if (now - at > 2 * BEAT) near.delete(key);
}, "Wegkompass");
/** Wer einen Wegstein ansieht, liest seinen Namen. */
function look(player) {
  if (![...near.values()].some(({ block }) => block.dimension.id === player.dimension.id && dist(block.location, player.location) < 8)) return;
  const found = struck(player.dimension, player.getHeadLocation(), player.getViewDirection(), 7)?.block;
  if (found?.typeId === STONE && (calm.get(player.id) ?? 0) < system.currentTick) actionbar(player, "§b", spoken(nameAt(found)));
}
world.afterEvents.playerLeave.subscribe(({ playerId }) => [touched, calm, marks, aims, carried].forEach(map => map.delete(playerId)));

/** Ein Wegkompass, der diese Steine schon kennt (Proben, Belohnungen). */
export function compassWith(blocks, goal = 0) {
  const stack = new ItemStack(COMPASS);
  store(stack, { list: blocks.map(block => ({ d: block.dimension.id, ...block.location, n: nameAt(block) })), goal });
  return stack;
}
