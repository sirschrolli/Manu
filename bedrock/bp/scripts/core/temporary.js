// Blöcke auf Zeit (Netze, Sternennetz, Eis): Sie stehen im Buch der Welt, darum bleibt auch nach einem Neustart keiner übrig.
//
//   placeForAWhile(dimension, ort, "kingdomsatwar:star_web", 120, { "kaw:temporary": true })      nur in die Luft; false, wenn da schon etwas ist
//   placeForAWhile(dimension, ort, "minecraft:frosted_ice", 80, undefined, "minecraft:water")     statt dieses Blocks, der danach wiederkommt
import { BlockPermutation, system, world } from "@minecraft/server";
import { book } from "./store.js";
import { every } from "./time.js";
import { floor } from "./vec.js";

const placed = book("kaw:temporary", () => []);
let first = true;

export function placeForAWhile(dimension, at, id, ticks, states, over) {
  const p = floor(at);
  try {
    const block = dimension.getBlock(p);
    if (over ? block?.typeId !== over : !block?.isAir) return false;
    block.setPermutation(BlockPermutation.resolve(id, states));
  } catch {
    return false;          // nicht geladen
  }
  // Stand hier eben noch einer (jemand hat ihn zerschlagen), gilt seine Frist nicht für den neuen
  const old = placed.data.findIndex(([world, x, y, z]) => x === p.x && z === p.z && y === p.y && world === dimension.id);
  if (old >= 0) placed.data.splice(old, 1);
  placed.data.push([dimension.id, p.x, p.y, p.z, id, system.currentTick + ticks, ...(over ? [over] : [])]);
  placed.touch();
  return true;
}

every(10, () => {
  const list = placed.data;
  if (list.length) {
    const now = system.currentTick;
    // Nach einem Neustart zählen die Ticks neu: Dann ist alles, was noch steht, abgelaufen
    const keep = list.filter(([dimension, x, y, z, id, until, over]) => {
      if (!first && now < until) return true;
      try {
        const block = world.getDimension(dimension).getBlock({ x, y, z });
        if (!block) return true;          // Gebiet nicht geladen: später
        if (block.typeId === id) block.setType(over ?? "minecraft:air");
        return false;
      } catch {
        return true;
      }
    });
    if (keep.length !== list.length) {
      list.splice(0, list.length, ...keep);
      placed.touch();
    }
  }
  first = false;
}, "Blöcke auf Zeit");
