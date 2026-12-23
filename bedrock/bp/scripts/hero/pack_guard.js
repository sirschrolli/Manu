// Damit mit einem Rucksack nie sein Inhalt verloren geht: Verbrennt er am Boden (oder verschwindet er nach fünf Minuten), fällt heraus, was darin war;
// und wird am Schmiedetisch ein großer daraus, behält er sein Fach.
import { world } from "@minecraft/server";
import { on } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { several } from "../core/several.js";
import { every, guard, soon } from "../core/time.js";
import { forgetPack, isPack, known, label, packId, spill } from "./pack_store.js";
import { worn } from "./worn.js";

const ITEM = "minecraft:item";
const bagOf = player => player.getComponent("minecraft:inventory").container;
/** Kennungen aller Rucksäcke, die jemand bei sich hat. */
function carried(player) {
  const bag = bagOf(player), found = new Set();
  for (let slot = 0; slot < bag.size; slot++) {
    const stack = bag.getItem(slot);
    if (isPack(stack) && packId(stack)) found.add(packId(stack));
  }
  const back = worn(player)[0]?.own?.["kaw:pack"];
  if (back) found.add(back);
  return found;
}

// ------------------------------------------------------------------------------------------------ am Boden
/** Liegendes Wesen -> { entity, id, at, dimension } */
const lying = new Map();
/** gerade aufgehoben */
const picked = new Set();
function watch({ entity }) {
  if (!entity.isValid || entity.typeId !== ITEM) return;
  const stack = entity.getComponent(ITEM)?.itemStack, id = isPack(stack) ? packId(stack) : undefined;
  if (id && known(id)) lying.set(entity.id, { entity, id, at: { ...entity.location }, dimension: entity.dimension });
}
world.afterEvents.entitySpawn.subscribe(guard("Rucksack am Boden", watch));
world.afterEvents.entityLoad.subscribe(guard("Rucksack am Boden", watch));
world.afterEvents.entityItemPickup.subscribe(guard("Rucksack aufgehoben", ({ items }) => {
  if (lying.size) for (const stack of several(items)) if (isPack(stack) && packId(stack)) picked.add(packId(stack));
}));

/** Steht dort ein Trichter, der ihn geschluckt haben kann? */
const hopper = (dimension, at) => [0, -1, -2].some(dy => dimension.getBlock({ ...at, y: at.y + dy })?.typeId === "minecraft:hopper")
  || dimension.getEntities({ type: "minecraft:hopper_minecart", location: at, maxDistance: 2.5 }).length > 0;
every(20, () => {
  for (const [key, own] of lying) {
    if (own.entity.isValid) {
      own.at = { ...own.entity.location };
      continue;
    }
    lying.delete(key);
    const { id, at, dimension } = own;
    if (picked.has(id) || !known(id) || !dimension.isChunkLoaded(at) || everyone().some(player => carried(player).has(id)) || hopper(dimension, at)) continue;
    spill(id, dimension, { ...at, y: at.y + 0.3 });
  }
  picked.clear();
}, "Rucksäcke am Boden");
// in einer Kampfwelt verloren: samt Inhalt, wie alles andere
on("pack_lost", ({ stack }) => packId(stack) && forgetPack(packId(stack)));

// ------------------------------------------------------------------------------------------------ Schmiedetisch
/** Spieler -> Rucksäcke, die er an den Schmiedetisch mitbrachte (falls das Spiel die Kennung beim Aufwerten nicht mitnimmt) */
const brought = new Map();
world.afterEvents.playerInteractWithBlock.subscribe(({ player, block }) => {
  if (block.isValid && block.typeId === "minecraft:smithing_table") brought.set(player.id, carried(player));
});
world.afterEvents.playerInventoryItemChange.subscribe(guard("Rucksack vergrößert", ({ player, itemStack }) => {
  if (itemStack?.typeId !== "kingdomsatwar:large_backpack" || packId(itemStack) || !brought.get(player.id)?.size) return;
  soon(() => {
    if (!player.isValid) return;
    const mine = carried(player), [gone] = [...brought.get(player.id)].filter(id => !mine.has(id)), bag = bagOf(player);
    if (!gone) return;
    for (let slot = 0; slot < bag.size; slot++) {
      const stack = bag.getItem(slot);
      if (stack?.typeId !== "kingdomsatwar:large_backpack" || packId(stack)) continue;
      label(stack, gone);
      bag.setItem(slot, stack);
      brought.get(player.id).delete(gone);
      return;
    }
  }, "Rucksack vergrößert");
}));
world.afterEvents.playerLeave.subscribe(event => brought.delete(event.playerId));
