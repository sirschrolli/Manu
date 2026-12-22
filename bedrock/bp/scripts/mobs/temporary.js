// Blöcke, die nach einer Weile wieder verschwinden (Spinnweben, Netze, Eis). Sie stehen im Buch der Welt: Auch nach einem Neustart bleibt keiner übrig.
import { system, world } from "@minecraft/server";
import { book } from "../core/store.js";
import { every } from "../core/time.js";
import { floor } from "../core/vec.js";

const placed = book("kaw:kampf_bloecke", () => []);
let first = true;

/** Setzt `id` in die Luft (nie über etwas anderes) und nimmt ihn nach `ticks` Ticks wieder fort. */
export function placeForAWhile(dimension, at, id, ticks) {
  const p = floor(at);
  try {
    const block = dimension.getBlock(p);
    if (!block?.isAir) return false;
    block.setType(id);
  } catch {
    return false;
  }
  placed.data.push([dimension.id, p.x, p.y, p.z, id, system.currentTick + ticks]);
  placed.touch();
  return true;
}

every(10, () => {
  const list = placed.data;
  if (!list.length) return void (first = false);
  const now = system.currentTick;
  const keep = list.filter(([dimension, x, y, z, id, until]) => {
    if (!first && now < until && until - now < 12000) return true;
    try {
      const block = world.getDimension(dimension).getBlock({ x, y, z });
      if (!block) return true;          // Gebiet nicht geladen: später
      if (block.typeId === id) block.setType("minecraft:air");
      return false;
    } catch {
      return true;
    }
  });
  first = false;
  if (keep.length !== list.length) {
    placed.data.splice(0, list.length, ...keep);
    placed.touch();
  }
}, "Blöcke auf Zeit");
