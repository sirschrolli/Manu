// Wie weit hält sich Laub am Holz? Ein Stamm, daneben eine Zeile Laub, die Zeit läuft tausendfach: Was bleibt stehen? (world/boughs.js: HOLD)   TESTS=laub … 120
import { BlockPermutation, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";

probe("Laub", async ({ ok, dimension, at, wait }) => {
  const rows = [["minecraft:oak_leaves", { update_bit: true }, "minecraft:oak_log"], ["minecraft:spruce_leaves", { update_bit: true }, "minecraft:spruce_log"], ["minecraft:cherry_leaves", { update_bit: true }, "minecraft:cherry_log"]];
  rows.forEach(([leaf, states, log], i) => {
    dimension.setBlockType({ x: at.x - 8, y: at.y + 4, z: at.z - 8 + i * 6 }, log);
    for (let d = 1; d <= 12; d++) dimension.setBlockPermutation({ x: at.x - 8 + d, y: at.y + 4, z: at.z - 8 + i * 6 }, BlockPermutation.resolve(leaf, states));
  });
  const before = world.gameRules.randomTickSpeed;
  world.gameRules.randomTickSpeed = 3000;
  try {
    await wait(200);
  } finally {
    world.gameRules.randomTickSpeed = before;
  }
  const far = rows.map((_, i) => {
    let d = 0;
    while (/leaves/.test(dimension.getBlock({ x: at.x - 8 + d + 1, y: at.y + 4, z: at.z - 8 + i * 6 })?.typeId)) d++;
    return d;
  });
  console.warn(`[KAW] MESS Laub hält sich ${rows.map(([leaf], i) => `${leaf.replace("minecraft:", "")} ${far[i]}`).join(", ")} Blöcke weit`);
  ok(far.every(d => d > 0 && d < 12), `unerwartet: ${far}`);
}, { seconds: 40 });
