// Damit mit einem Rucksack nie sein Inhalt verloren geht, auch wenn er gerade nicht offen ist: Verbrennt er am Boden (oder verschwindet er nach fünf
// Minuten), fällt heraus, was darin war; am Schmiedetisch behält der große das Fach des kleinen; und wer zwei Rucksäcke am Amboss, am Schleifstein
// oder an der Werkbank zu einem macht, bekommt den Inhalt des anderen vor die Füße.
import { world } from "@minecraft/server";
import { on } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { everyone } from "../core/everyone.js";
import { several } from "../core/several.js";
import { every, guard, later, soon } from "../core/time.js";
import { bagOf, inscribe, repay } from "./backpack.js";
import { current, forgetPack, forgotten, ID, isPack, owe, owed, packId, spill, stampOf, usedOf, VERSION } from "./pack_store.js";
import { worn } from "./worn.js";

const ITEM = "minecraft:item";
/** Alle Rucksäcke, die jemand bei sich hat: Kennung -> Nummer der Fassung */
function carried(player) {
  const bag = bagOf(player), found = new Map();
  for (let slot = 0; slot < bag.size; slot++) {
    const stack = bag.getItem(slot);
    if (isPack(stack) && packId(stack)) found.set(packId(stack), stampOf(stack));
  }
  const back = worn(player)[0]?.own;
  if (back?.[ID]) found.set(back[ID], back[VERSION]);
  return found;
}
/** Kann überhaupt etwas darin sein? */
const filled = (id, stamp) => !forgotten(id) && (stamp > 0 || current(id) > 0 || !!owed(id));

// ------------------------------------------------------------------------------------------------ am Boden
/** Liegendes Wesen -> { entity, id, stamp, at, dimension } – auch leere: Vielleicht steht er gerade noch offen da und wird erst gefüllt. */
const lying = new Map();
/** gerade aufgehoben */
const picked = new Set();
function watch({ entity }) {
  if (!entity.isValid || entity.typeId !== ITEM) return;
  const stack = entity.getComponent(ITEM)?.itemStack, id = isPack(stack) ? packId(stack) : undefined;
  if (id) lying.set(entity.id, { entity, id, stamp: stampOf(stack), at: { ...entity.location }, dimension: entity.dimension });
}
world.afterEvents.entitySpawn.subscribe(guard("Rucksack am Boden", watch));
world.afterEvents.entityLoad.subscribe(guard("Rucksack am Boden", watch));
world.afterEvents.entityItemPickup.subscribe(guard("Rucksack aufgehoben", ({ items }) => {
  if (lying.size) for (const stack of several(items)) if (isPack(stack) && packId(stack)) picked.add(packId(stack));
}));

/** Steht dort ein Trichter, der ihn geschluckt haben kann? */
const hopper = (dimension, at) => [0, -1, -2].some(dy => dimension.getBlock({ ...at, y: at.y + dy })?.typeId === "minecraft:hopper")
  || dimension.getEntities({ type: "minecraft:hopper_minecart", location: at, maxDistance: 2.5 }).length > 0;
/** Er flog aus der Hand, während er offen war: Die neue Nummer kommt auf einen neuen Gegenstand am selben Fleck. */
function rewrite(own) {
  const { entity, id, dimension } = own, stack = entity.getComponent(ITEM).itemStack, { v, n, list } = owed(id), motion = entity.getVelocity();
  const fresh = dimension.spawnItem(inscribe(stack, v, n, list), entity.location);
  fresh.clearVelocity();
  fresh.applyImpulse(motion);
  owe(id);
  entity.remove();
}
every(20, () => {
  for (const [key, own] of lying) {
    if (own.entity.isValid) {
      own.at = { ...own.entity.location };
      if (owed(own.id)) rewrite(own);
      continue;
    }
    lying.delete(key);
    const { id, stamp, at, dimension } = own;
    if (picked.has(id) || !filled(id, stamp) || !dimension.isChunkLoaded(at) || [...lying.values()].some(other => other.id === id)) continue;
    if (everyone().some(player => carried(player).has(id)) || hopper(dimension, at)) continue;
    spill(id, stamp, dimension, { ...at, y: at.y + 0.3 });
  }
  picked.clear();
}, "Rucksäcke am Boden");
// in einer Kampfwelt verloren: samt Inhalt, wie alles andere
on("pack_lost", ({ stack }) => packId(stack) && forgetPack(packId(stack)));

// ------------------------------------------------------------------------------------------------ Werkbänke: Aus zweien wird einer, aus klein wird groß
const BENCH = /anvil$|^minecraft:(grindstone|smithing_table|crafting_table)$/;
/** Spieler -> { player, at, look: wo er steht und hinschaut, box: vor einer Kiste, bench: an einer Werkbank, crafted: ein Rucksack kam heraus, had: Kennung -> Fassung,
 *  was dabei aus seinem Gepäck ging } – bis er sich bewegt: Dann ist jedes Fenster zu, und was übrig ist, liegt wieder in seinem Gepäck. */
const stands = new Map();
function stand(player, fresh = false) {
  let own = stands.get(player.id);
  if (!own || fresh) stands.set(player.id, (own = { player, at: { ...player.location }, look: player.getRotation().y, had: new Map() }));
  return own;
}
world.afterEvents.playerInteractWithBlock.subscribe(guard("Rucksack an der Werkbank", ({ player, block }) => {
  const last = stands.get(player.id);
  if (last?.bench || last?.crafted) settle(last);                      // das vorige Fenster ist zu
  if (!block.isValid || !last && !carried(player).size) return;
  const own = stand(player, true);
  own.bench = BENCH.test(block.typeId);
  own.box = !own.bench;
  if (own.bench) own.had = carried(player);
}));
// (auch im eigenen Gepäck kann man werken)
world.afterEvents.playerCraftRecipe.subscribe(guard("Rucksack gewerkt", ({ player, itemStack }) => {
  if (isPack(itemStack) && stands.has(player.id)) stands.get(player.id).crafted = true;
}));

/** Was fehlt, seit er dort steht, steckt in dem, was er mitnahm – oder ist darin aufgegangen. */
const lost = ({ player, had }) => {
  const now = new Set([player, ...everyone()].flatMap(who => [...carried(who).keys()]));      // (auch wer ihn aufhob, weil er ihm hingeworfen wurde)
  return [...had].filter(([id, stamp]) => !now.has(id) && filled(id, stamp) && ![...lying.values()].some(own => own.id === id));
};
export function settle(own) {
  const { player } = own, missing = lost(own);
  // Hat das Ergebnis keine Kennung (das Spiel nahm sie nicht mit), bekommt es die des ersten
  const bag = bagOf(player);
  for (let slot = 0; slot < bag.size && missing.length; slot++) {
    const stack = bag.getItem(slot);
    if (!isPack(stack) || packId(stack)) continue;
    const [id, stamp] = missing.shift();
    stack.setDynamicProperty(ID, id);
    bag.setItem(slot, inscribe(stack, current(id) ?? stamp, usedLast.get(id)));
  }
  for (const [id, stamp] of missing) spill(id, stamp, player.dimension, { ...player.location, y: player.location.y + 0.5 });
}
/** Kennung -> belegte Plätze, wie sie zuletzt daranstanden */
const usedLast = new Map();
every(10, () => {
  for (const [key, own] of stands) {
    const { player, at, look } = own;
    if (player.isValid) {
      const here = player.location;
      if (Math.hypot(here.x - at.x, here.y - at.y, here.z - at.z) < 0.05 && Math.abs(player.getRotation().y - look) < 1 && alive(player)) continue;
      if (own.bench || own.crafted) settle(own);
    }
    stands.delete(key);
  }
}, "Rucksack an der Werkbank");

world.afterEvents.playerInventoryItemChange.subscribe(guard("Rucksack im Gepäck", ({ player, itemStack, beforeItemStack }) => {
  if (!isPack(itemStack) && !isPack(beforeItemStack) || !player.isValid) return;
  const id = isPack(itemStack) ? packId(itemStack) : undefined, was = isPack(beforeItemStack) ? packId(beforeItemStack) : undefined;
  if (id) usedLast.set(id, usedOf(itemStack));
  if (was && was !== id && !stands.get(player.id)?.box) {
    usedLast.set(was, usedOf(beforeItemStack));
    stand(player).had.set(was, stampOf(beforeItemStack));
  }
  if (id && owed(id)) soon(() => player.isValid && repay(player), "Rucksack nachtragen");
}));
world.afterEvents.playerSpawn.subscribe(guard("Rucksack beim Betreten", ({ player, initialSpawn }) => {
  if (initialSpawn) later(10, () => player.isValid && repay(player), "Rucksack nachtragen");
}));
world.beforeEvents.playerLeave.subscribe(guard("Rucksack an der Werkbank", ({ player }) => {
  const own = stands.get(player.id);
  stands.delete(player.id);
  if (!own?.bench && !own?.crafted) return;
  const missing = lost(own), { dimension } = player, at = { ...player.location, y: player.location.y + 0.5 };
  soon(() => missing.forEach(([id, stamp]) => spill(id, stamp, dimension, at)), "Rucksack an der Werkbank");
}));
