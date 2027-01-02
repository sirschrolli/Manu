// Zuschauen: Was ein Spieler sieht, trägt, isst, abbaut, betritt und wie weit er läuft (wie `Collector` in Java). Das meiste melden
// Ereignisse; nur Umsehen (alle drei Sekunden) und Wege (jede Sekunde) muss man selbst nachmessen.
import { EntityInitializationCause, EquipmentSlot, InputButton, ButtonState, world } from "@minecraft/server";
import { ask, on } from "../core/bus.js";
import { culprit } from "../core/combat.js";
import { afterDamage } from "../core/damage.js";
import { everyone } from "../core/everyone.js";
import { wallAt } from "../core/ray.js";
import { every, guard, later } from "../core/time.js";
import { dist, dot, flat, norm, sub } from "../core/vec.js";
import { mountBelow } from "../core/riding.js";
import { carries } from "../mobs/shield.js";
import { catalogue, waiting } from "./catalogue.js";
import { begin, counted, gauge, gaugeAll, give, grant, happened, survey } from "./engine.js";
import { muster } from "./links.js";
import { add, has, set } from "./store.js";

const isPlayer = entity => entity?.typeId === "minecraft:player";
const SIGHT = 16, SEARCH = 26, ANGLE = 0.35, LOOKS = 8, MIMIC = "kingdomsatwar:mimic";
/** Landschaften: eigene ohne Namensraum, die von Minecraft mit. */
export const inLand = (player, id) => happened(player, "l", id.replace(/^kingdomsatwar:/, ""));
/** Welten stehen im Verzeichnis alle ohne Namensraum und heißen wie in Java. */
export const inWorld = (player, id) => happened(player, "l", id === "minecraft:nether" ? "the_nether" : id.replace(/^.*:/, ""));

// ------------------------------------------------------------------------------------------------------------------ Umsehen
const view = entity => mountBelow(entity);

/** Steht zwischen den Augen des Spielers und dem Wesen keine Wand? */
function visible(player, from, to) {
  const way = sub(to, from);
  const far = Math.hypot(way.x, way.y, way.z);
  if (far < 1.5) return true;
  return wallAt(player.dimension, from, norm(way), far - 1.2) === undefined;
}

/** Wen der Spieler vor sich hat: neue Wesen, dazu die eigenen Tiere und das Reittier. */
export function look(player) {
  const mount = view(player);
  if (mount?.isValid) {
    happened(player, "s", mount.typeId);
    happened(player, "r", mount.typeId);
  }
  const eye = player.getHeadLocation(), ahead = player.getViewDirection();
  const found = [];
  for (const entity of player.dimension.getEntities({ location: player.location, maxDistance: SEARCH, excludeTypes: ["minecraft:player", "minecraft:item", "minecraft:xp_orb", "minecraft:arrow"] })) {
    // (eine Mimik, die gerade als Truhe dasteht, verrät sich nicht)
    if (!waiting("s", entity.typeId).some(entry => !has(player, entry)) || entity.getEffect("invisibility") || entity.typeId === MIMIC && entity.getProperty("kingdomsatwar:awake") !== 1) continue;
    const { center: middle, extent } = entity.getAABB();
    if (dist(middle, eye) <= SIGHT + 4 * extent.x && dot(norm(sub(middle, eye)), ahead) >= ANGLE) found.push([entity, middle]);
  }
  // die Sichtlinie kostet am meisten: höchstens acht je Blick, bei mehr Wesen jedes Mal andere
  const first = found.length > LOOKS ? Math.floor(Math.random() * found.length) : 0;
  for (let i = 0; i < Math.min(LOOKS, found.length); i++) {
    const [entity, middle] = found[(first + i) % found.length];
    if (!waiting("s", entity.typeId).some(entry => !has(player, entry))) continue;
    if (visible(player, eye, middle) || visible(player, eye, entity.getHeadLocation())) happened(player, "s", entity.typeId);
  }
}

// Das Ende hat in Bedrock nur eine Landschaft. Die Gegenden der Mod verrät ihr Boden (tools/kaw/landscape.py verteilt ihn), alles andere heißt wie in
// Java nach der Höhe: Hochland, Mittelland, Kargland, kleine Inseln.
export const END_LANDS = ["minecraft:end_highlands", "minecraft:end_midlands", "minecraft:end_barrens", "minecraft:small_end_islands"];
export const END_GROUNDS = { ender_moss: "ender_forest", chorus_moss: "chorus_thicket", ender_mycelium: "ender_mushroom_woods", star_quartz: "star_quartz_rifts" };
/** `tops`: die obersten Blöcke ringsum als { id, y } oder nichts, wo keine Insel ist. */
export function endLand(tops, y) {
  for (const [ground, land] of Object.entries(END_GROUNDS)) {
    if (tops.filter(top => top?.id.includes(ground)).length < (ground === "star_quartz" ? 1 : 4)) continue;
    // am Rand einer Insel wird aus dem Enderwald der Perlenhain
    return land === "ender_forest" && tops.some(top => !top || top.y < 50) ? "pearl_grove" : land;
  }
  return END_LANDS[y > 62 ? 0 : y > 55 ? 1 : y > 45 ? 2 : 3];
}
/** Die Gegend an einer Stelle der äußeren Inseln (sie muss geladen sein). */
export function landInTheEnd(dimension, { x, y, z }) {
  const tops = [];
  if (Math.hypot(x, z) < 900) return undefined;
  for (let dx = -14; dx <= 14; dx += 7) {
    for (let dz = -14; dz <= 14; dz += 7) {
      let top = dimension.getTopmostBlock({ x: x + dx, z: z + dz });
      // (über der Leere liegt ganz unten nur der unsichtbare Merkstein von world/cities.js: Dort ist keine Insel)
      if (top?.y <= dimension.heightRange.min) top = undefined;
      // unter Farnen, Glocken und kleinen Pilzen liegt der Boden, der zählt
      if (top && !/moss|mycelium|quartz|end_stone/.test(top.typeId)) top = top.below() ?? top;
      tops.push(top && { id: top.typeId, y: top.y });
    }
  }
  return endLand(tops, y);
}

/** Wo der Spieler ist: Landschaft und Welt. */
export function place(player) {
  const { dimension } = player;
  if (dimension.id !== "minecraft:overworld") inWorld(player, dimension.id);
  // („biome“ kennt auch die Gegenden der eigenen Welten und das Land um die Drachennester)
  const biome = ask("biome", { player }, undefined);
  if (biome) inLand(player, biome);
  try {
    const end = dimension.id === "minecraft:the_end" && landInTheEnd(dimension, player.location);
    if (end) inLand(player, end);
  } catch {
    // noch nicht geladen
  }
}

/** Eine Waffe ist, was Java dafür hält: Klingen, Äxte, Speere, der Streitkolben und jedes Werkzeug. */
const ARMS = ["minecraft:is_tool", "minecraft:is_sword", "minecraft:is_axe", "minecraft:is_spear", "minecraft:is_trident"];
const armed = stack => !!stack && (stack.typeId === "minecraft:mace" || ARMS.some(tag => stack.hasTag(tag)));
/** Was der Spieler am Leib trägt: ganze Rüstungssätze und die volle Ausrüstung. */
export function dress(player) {
  const gear = player.getComponent("minecraft:equippable");
  const worn = [EquipmentSlot.Head, EquipmentSlot.Chest, EquipmentSlot.Legs, EquipmentSlot.Feet, EquipmentSlot.Offhand].map(slot => gear?.getEquipment(slot)?.typeId);
  const jewels = ask("worn", { player }, []);
  const all = new Set([...worn, ...jewels].filter(Boolean));
  if (!all.size) return;
  for (const entry of catalogue().wears) if (!has(player, entry) && entry.list.every(id => all.has(id))) give(player, entry);
  for (const id of jewels) happened(player, "h", id);
  if (worn.slice(0, 4).every(Boolean) && jewels.length >= 4 && carries(player, "Offhand") && armed(gear.getEquipment(EquipmentSlot.Mainhand))) grant(player, "armoury/full_kit", { amount: 0 });
}

const owns = (player, stack) => {
  if (!stack) return;
  happened(player, "h", stack.typeId);
  for (const name of ask("enchantments", { item: stack }, [])) happened(player, "x", name);
};
/** Alles, was jemand bei sich hat (beim Betreten; danach meldet es das Spiel). */
export function pockets(player) {
  const { container } = player.getComponent("minecraft:inventory");
  for (let i = 0; i < container.size; i++) owns(player, container.getItem(i));
  for (const slot of [EquipmentSlot.Head, EquipmentSlot.Chest, EquipmentSlot.Legs, EquipmentSlot.Feet, EquipmentSlot.Offhand]) owns(player, player.getComponent("minecraft:equippable").getEquipment(slot));
}

// ------------------------------------------------------------------------------------------------------------------ Wege und Zeiten
const STRIDE = 20;
const spots = new Map();      // Spieler -> { at, dimension, sleeping, peak: höchster Punkt, seit er den Boden verlassen hat }
const BOATS = /boat|raft/, CARTS = /minecart/;

function travel(player) {
  const old = spots.get(player.id);
  const now = { at: player.location, dimension: player.dimension.id, sleeping: player.isSleeping, peak: undefined };
  spots.set(player.id, now);
  add(player, "played", STRIDE);
  add(player, "alive", STRIDE);
  if (!old || old.dimension !== now.dimension) return;
  if (now.sleeping && !old.sleeping) {
    add(player, "nights");
    const { x, y, z } = now.at;
    if ([0, 0.6].some(down => player.dimension.getBlock({ x, y: y - down, z })?.typeId === "minecraft:straw_bed")) add(player, "sleep_in_straw_bed");
  }
  const way = dist(old.at, now.at);
  if (way > 4 * STRIDE) return;              // weiter kommt keiner in dieser Zeit: Dann hat ihn etwas versetzt
  if (way < 0.05 && old.peak === undefined) return;
  const mount = view(player);
  if (mount?.isValid) return void add(player, BOATS.test(mount.typeId) ? "boat" : CARTS.test(mount.typeId) ? "minecart" : "ridden", way);
  if (player.isGliding) return void add(player, "aviate", way);
  if (player.isFlying) return;
  const drop = old.at.y - now.at.y;
  if (player.isClimbing) return void add(player, "climb", Math.abs(drop));
  if (player.isSwimming || player.isInWater) return void add(player, "swum", way);
  const landed = player.isOnGround;
  if (drop > 2 && !landed || drop > 3) add(player, "fall", drop);
  if (!landed) now.peak = Math.max(old.peak ?? -Infinity, old.at.y, now.at.y);
  else if (old.peak - now.at.y >= DEEP) later(20, () => player.isValid && (player.getComponent("minecraft:health")?.currentValue ?? 0) > 0 && grant(player, "explorer/free_fall", { amount: 0 }), "Sturz");
  const ground = flat(old.at, now.at);
  if (ground < 0.05) return;
  add(player, "walked", ground);
  if (player.isSneaking) add(player, "sneak", ground);
}
/** Wer so tief fällt und es überlebt, hat etwas zu erzählen. */
const DEEP = 60;

let beat = 0;
every(STRIDE, () => {
  beat++;
  for (const [i, player] of everyone().entries()) {
    if (ask("waiting", { player })) continue;
    travel(player);
    survey(player, beat + i);
    const turn = (beat + i) % 6;
    if (turn % 3 === 0) look(player);
    else if (turn % 3 === 1) place(player);
    else if (turn === 2) dress(player);
    else muster(player);
  }
}, "Umsehen");

// ------------------------------------------------------------------------------------------------------------------ Was das Spiel meldet
const after = world.afterEvents;
const watch = (event, name, fn) => after[event].subscribe(guard(`Fortschritte ${name}`, fn));

watch("playerSpawn", "Betreten", ({ player, initialSpawn }) => {
  if (!initialSpawn) return;
  later(30, () => {
    if (!player.isValid) return;
    begin(player);
    pockets(player);
  }, "Fortschritte");
});
after.playerLeave.subscribe(({ playerId }) => spots.delete(playerId));
watch("playerInventoryItemChange", "Inventar", ({ player, itemStack, beforeItemStack }) => {
  if (!itemStack || !player.isValid) return;
  owns(player, itemStack);
  // verzaubert: eben noch schlicht, jetzt mit Zeichen – und zuletzt stand er am Zaubertisch
  if (benches.get(player.id) === "minecraft:enchanting_table" && itemStack.getComponent("minecraft:enchantable")?.getEnchantments().length
    && (!beforeItemStack || beforeItemStack.typeId === itemStack.typeId || itemStack.typeId === "minecraft:enchanted_book") && !beforeItemStack?.getComponent("minecraft:enchantable")?.getEnchantments().length) {
    add(player, "enchant_item");
    benches.delete(player.id);
  }
});
watch("playerCraftRecipe", "Werkbank", ({ player, itemStack }) => itemStack && happened(player, "h", itemStack.typeId));
watch("itemCompleteUse", "Essen", ({ source, itemStack }) => isPlayer(source) && itemStack && counted(source, "u", itemStack.typeId));
watch("playerButtonInput", "Sprung", ({ player, button, newButtonState }) => {
  if (button === InputButton.Jump && newButtonState === ButtonState.Pressed && !player.isFlying && !player.isInWater && !player.isGliding) add(player, "jump");
});
watch("targetBlockHit", "Zielblock", ({ source }) => isPlayer(source) && add(source, "target_hit"));

const STONE = /^minecraft:(stone|granite|diorite|andesite|deepslate|tuff|netherrack|basalt|blackstone|end_stone|sandstone|red_sandstone|calcite|dripstone_block|cobblestone|hardened_clay)$/;
const LOG = /(_log|_stem|_wood|_hyphae|^minecraft:log2?|^minecraft:wood)$/;
watch("playerBreakBlock", "Abbauen", ({ player, brokenBlockPermutation, itemStackBeforeBreak, itemStackAfterBreak }) => {
  const id = brokenBlockPermutation.type.id;
  if (waiting("m", id).length) counted(player, "m", id);
  if (STONE.test(id)) add(player, "stone");
  else if (LOG.test(id)) add(player, "wood");
  else if (/diamond_ore$/.test(id)) add(player, "diamonds");
  if (itemStackBeforeBreak?.getComponent("minecraft:durability") && !itemStackAfterBreak) add(player, "broken");
});

/** Werkstätten und Kleinigkeiten: Block -> Zähler */
export const BENCHES = {
  loom: "interact_with_loom", stonecutter_block: "interact_with_stonecutter", grindstone: "interact_with_grindstone", cartography_table: "interact_with_cartography_table",
  anvil: "interact_with_anvil", chipped_anvil: "interact_with_anvil", damaged_anvil: "interact_with_anvil", blast_furnace: "interact_with_blast_furnace", lit_blast_furnace: "interact_with_blast_furnace",
  smithing_table: "interact_with_smithing_table", brewing_stand: "interact_with_brewingstand", beacon: "interact_with_beacon", lectern: "interact_with_lectern", smoker: "interact_with_smoker",
  lit_smoker: "interact_with_smoker", chest: "open_chest", barrel: "open_chest", ender_chest: "open_enderchest", trapped_chest: "trigger_trapped_chest", noteblock: "tune_noteblock", bell: "bell_ring",
};
const benches = new Map();     // Spieler -> der Block, den er zuletzt benutzt hat
watch("playerInteractWithBlock", "Benutzen", ({ player, block, isFirstEvent, itemStack, beforeItemStack }) => {
  if (!isFirstEvent) return;
  const id = block.typeId.replace("minecraft:", "");
  benches.set(player.id, block.typeId);
  const held = (beforeItemStack ?? itemStack)?.typeId ?? "";
  if (BENCHES[id]) add(player, BENCHES[id]);
  else if (id.endsWith("shulker_box")) add(player, "open_shulker_box");
  else if (id === "jukebox" && /music_disc/.test(held)) add(player, "play_record");
  else if (id === "flower_pot" && held) add(player, "pot_flower");
  else if (id === "cauldron" && /banner$/.test(held)) add(player, "clean_banner");
  else if (/(^|:)(\w+_)?cake$/.test(id) || id.endsWith("candle_cake")) add(player, "eat_cake_slice");
});

// Zucht: Bedrock sagt nur, dass etwas geboren wurde. Wer eben noch gefüttert hat, war es – bis die Begleiter es selbst ansagen („bred“).
const fed = new Map();
let told = false;
const raised = (player, id) => {
  add(player, "animals_bred");
  happened(player, "b", id);
};
watch("playerInteractWithEntity", "Füttern", ({ player, target, beforeItemStack, itemStack }) => {
  if (beforeItemStack ?? itemStack) fed.set(player.id, { id: target.typeId, at: world.getAbsoluteTime() });
});
watch("entitySpawn", "Zucht", ({ entity, cause }) => {
  if (told || cause !== EntityInitializationCause.Born || !entity.isValid) return;
  for (const player of entity.dimension.getPlayers({ location: entity.location, maxDistance: 16 })) {
    const last = fed.get(player.id);
    if (last?.id === entity.typeId && Math.abs(world.getAbsoluteTime() - last.at) < 1200) return raised(player, entity.typeId);
  }
});
watch("entityDie", "Tod", ({ deadEntity, damageSource }) => {
  if (!isPlayer(deadEntity)) return;
  add(deadEntity, "deaths");
  set(deadEntity, "alive", 0);
  // wer ihn umbrachte, den kennt er jetzt, auch wenn er ihn nie sah
  const foe = culprit(damageSource);
  if (foe && !isPlayer(foe)) happened(deadEntity, "s", foe.typeId);
});

// ------------------------------------------------------------------------------------------------------------------ Was andere ansagen
/** Er hat es erlegt – oder es starb kurz nach seinem Hieb an etwas anderem (feats.js; `foe`: ein Ungeheuer, nur sie zählen dann auch für ihre Art). */
const slew = ({ player, id, foe = true }) => {
  if (foe) {
    happened(player, "s", id);
    counted(player, "k", id);
  }
  add(player, "mob_kills");
};
on("enemy_killed", slew);
on("credited", slew);
on("tamed", ({ player, id }) => {
  happened(player, "s", id);
  happened(player, "t", id);
});
on("bred", ({ player, id }) => {
  told = true;
  raised(player, id);
});
on("rode", ({ player, id }) => happened(player, "r", id));
on("place_entered", ({ player, id }) => {
  const name = String(id).replace(/^.*:/, "");
  happened(player, "p", name);
  happened(player, "l", name);
});
on("dimension_entered", ({ player, id }) => inWorld(player, id));
on("feat", ({ player, id, amount, step }) => grant(player, id, { amount: amount ?? 1, step }));
on("crafted", ({ player, id }) => happened(player, "h", id));
on("level_up", ({ player }) => gauge(player, "level"));
on("town_building", ({ player }) => player && gaugeAll(player, name => name.startsWith("building/") || ["buildings", "beds", "residents", "town_tier"].includes(name)));
on("story", ({ player }) => gaugeAll(player, name => name.startsWith("chapter/")));

afterDamage("Fortschritte", hit => {
  if (isPlayer(hit.attacker) && hit.target !== hit.attacker) add(hit.attacker, "damage", hit.amount);
  if (isPlayer(hit.target)) add(hit.target, "hurt", hit.amount);
});
