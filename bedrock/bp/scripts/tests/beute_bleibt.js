// Die Beute eines Bosses liegt fünfundzwanzig Minuten, ein Siegelsplitter, bis ihn jemand aufhebt: Vor dem Vergehen wird sie erneuert (boss/core/keep.js). Steht das Land gerade still, weil
// alle weit fort sind, lässt sich dort nichts ablegen – dann bleibt das Alte liegen. (Bis 1.0.9 war es danach fort; gesehen als „Fehler in Beute ablegen“ in einem Probenlauf)
import { Dimension, ItemStack, system } from "@minecraft/server";
import { clearItem, leave, renew } from "../boss/core/keep.js";
import { probe } from "./lib/probe.js";

probe("beute_bleibt", async ({ equal, dimension, at, wait }) => {
  // (was frühere Proben hier liegen ließen, zählt nicht mit; ein Splitter, den man nur entfernt, kommt wieder)
  const sweep = () => dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 24 }).forEach(clearItem);
  sweep();
  const spots = [-6, 6].map(x => ({ x: at.x + x + 0.5, y: at.y + 0.2, z: at.z + 0.5 })), stacks = [new ItemStack("kingdomsatwar:fire_seal_shard", 1), new ItemStack("minecraft:diamond", 3)];
  const first = stacks.map((stack, i) => leave(dimension, stack, spots[i], { precious: i === 0 }));
  const there = () => dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 20 }).map(e => e.getComponent("minecraft:item").itemStack).map(s => `${s.typeId.split(":")[1]}×${s.amount}`).sort();
  await wait(10);
  const spawn = Dimension.prototype.spawnItem;
  Dimension.prototype.spawnItem = () => {
    throw new Error("LocationInUnloadedChunkError (Probe)");
  };
  try {
    renew(system.currentTick + 5000);
  } finally {
    Dimension.prototype.spawnItem = spawn;
  }
  await wait(10);
  equal([there(), first.map(e => e.isValid)], [["diamond×3", "fire_seal_shard×1"], [true, true]], "Das Land steht still: Alles bleibt liegen");
  renew(system.currentTick + 5000);
  await wait(10);
  equal([there(), first.map(e => e.isValid)], [["diamond×3", "fire_seal_shard×1"], [false, false]], "Es läuft wieder: Alles ist erneuert, nichts doppelt");
  sweep();
});
