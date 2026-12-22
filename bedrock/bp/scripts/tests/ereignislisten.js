// Die Listen in den Ereignissen „weggeworfen“ und „aufgehoben“ lassen sich nicht durchlaufen; `several` macht richtige daraus.
import { ItemStack, world } from "@minecraft/server";
import { several } from "../core/several.js";
import { probe } from "./lib/probe.js";

const seen = {};
const note = (name, items) => (seen[name] ??= [Object.prototype.toString.call(items), Array.isArray(items), items?.length, typeof items?.[Symbol.iterator], items?.constructor?.name, items?.typeId, several(items).map(i => i.typeId)]);
world.afterEvents.entityItemDrop.subscribe(({ items }) => note("weggeworfen", items));
world.afterEvents.entityItemPickup.subscribe(({ items }) => note("aufgehoben", items));

probe("Ereignislisten", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player();
  dimension.spawnItem(new ItemStack("minecraft:diamond", 3), { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 });
  await wait(60);
  await act("drop");
  await wait(20);
  console.warn(`[KAW] ${JSON.stringify(seen)}`);
  ok(seen.aufgehoben?.[6]?.includes("minecraft:diamond"), `aufgehoben: ${JSON.stringify(seen.aufgehoben)}`);
  ok(seen.weggeworfen?.[6]?.length > 0, `weggeworfen: ${JSON.stringify(seen.weggeworfen)}`);
});
