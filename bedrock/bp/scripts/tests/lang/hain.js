// Ein ganzer Hain fällt auf einmal (ein Bauwerk entsteht darin, ein Drache tobt): Alles Laub muss fallen, und der Speicher der Skripte darf dabei nicht springen.
// Früher suchten Hunderte zugleich nach losem Laub, und jede Suche hielt ihre ganze Gegend fest: vierzig Megabyte auf einmal.   --proben hain   (mit BETA=1)
// braucht: @minecraft/debug-utilities 1.0.0-beta
import { collectRuntimeStats } from "@minecraft/debug-utilities";
import { BlockVolume, system } from "@minecraft/server";
import { withLoaded } from "../../world/load.js";
import { probe } from "../lib/probe.js";

const LOG = "kingdomsatwar:ancient_log", LEAVES = "kingdomsatwar:ancient_leaves", size = () => Number(collectRuntimeStats().memoryAllocatedSize) / 1048576;
probe("hain", async ({ ok, dimension }) => {
  const x0 = 4000, z0 = 4000, y = 200, N = 11, GAP = 6;                      // elf mal elf Bäume in der Luft, je sechs Blöcke auseinander, die Kronen berühren sich
  await withLoaded(dimension, { x0: x0 - 16, z0: z0 - 16, x1: x0 + N * GAP + 16, z1: z0 + N * GAP + 16 }, async () => {
    for (let i = 0; i < N; i++) for (let j = 0; j < N; j++) {
      const x = x0 + i * GAP, z = z0 + j * GAP;
      dimension.fillBlocks(new BlockVolume({ x: x - 3, y: y + 8, z: z - 3 }, { x: x + 2, y: y + 13, z: z + 2 }), LEAVES);
      dimension.fillBlocks(new BlockVolume({ x, y, z }, { x, y: y + 12, z }), LOG);
      if (j % 4 === 3) await system.waitTicks(1);
    }
    const all = new BlockVolume({ x: x0 - 4, y, z: z0 - 4 }, { x: x0 + N * GAP + 4, y: y + 14, z: z0 + N * GAP + 4 });
    const count = id => { let n = 0; for (const _ of dimension.getBlocks(all, { includeTypes: [id] }, true).getBlockLocationIterator()) n++; return n; };
    const before = count(LEAVES), logs = count(LOG), start = size();
    let high = start, slow = 0, last = Date.now();
    const look = system.runInterval(() => { high = Math.max(high, size()); }, 10), beat = system.runInterval(() => { const now = Date.now(); if (now - last > 60) slow++; last = now; }, 1);
    for (let i = 0; i < N; i++) for (let j = 0; j < N; j++) dimension.fillBlocks(new BlockVolume({ x: x0 + i * GAP, y, z: z0 + j * GAP }, { x: x0 + i * GAP, y: y + 12, z: z0 + j * GAP }), "minecraft:air");
    const from = system.currentTick;
    let left = before, still = 0;
    while (left && still < 10 && system.currentTick - from < 3000) {
      await system.waitTicks(60);
      const now = count(LEAVES);
      still = now === left ? still + 1 : 0;
      left = now;
    }
    system.clearRun(look);
    system.clearRun(beat);
    console.warn(`[KAW] HAIN ${logs} Stämme, ${before} Blätter, übrig ${left} nach ${system.currentTick - from} Ticks; Speicher ${start.toFixed(1)}, höchstens ${high.toFixed(1)} MB; ${slow} Ticks über 60 ms`);
    ok(before > 3000 && !left, `übrig ${left} von ${before} Blättern`);
    ok(high - start < 12, `Speicher ${start.toFixed(1)} -> ${high.toFixed(1)} MB`);
  });
}, { seconds: 240 });
