// Kommt zur Fassung 1.0.3 in den Ordner „vorher“ (Zeile „import "./minenwelt.js";“ ans Ende ihrer main.js, dazu die Datei vorher/muster mit „\[KAW\] MINENWELT ENDE“ und 240):
// Von einer Mine ist nur die westliche Hälfte erkundet, und in jedem Chunk dort hat jemand etwas gesetzt. Weltsamen 7. Geprüft in bp/scripts/tests/lang/altmine.js.
import { BlockVolume, system, world } from "@minecraft/server";

const WEST = { x0: -336, z0: -368, x1: -257, z1: -209 }, WOOD = ["rail", "oak_fence", "dark_oak_fence", "oak_planks", "dark_oak_planks"].map(id => `minecraft:${id}`);
world.afterEvents.worldLoad.subscribe(() => system.run(async () => {
  try {
    const dimension = world.getDimension("overworld");
    dimension.runCommand("gamerule dofiretick false");
    await system.waitTicks(100);
    await world.tickingAreaManager.createTickingArea("mine", { dimension, from: { x: WEST.x0 - 16, y: 0, z: WEST.z0 - 16 }, to: { x: WEST.x1 + 16, y: 0, z: WEST.z1 + 16 } });
    await system.waitTicks(400);
    for (let x = WEST.x0; x <= WEST.x1; x += 16) for (let z = WEST.z0; z <= WEST.z1; z += 16) dimension.setBlockType({ x: x + 8, y: 5, z: z + 8 }, "minecraft:gold_block");
    await system.waitTicks(200);
    // je Chunk und Sorte
    const many = {};
    let n = 0;
    for (let x = WEST.x0; x <= WEST.x1; x += 16) for (let z = WEST.z0; z <= WEST.z1; z += 16) {
      many[`${x} ${z}`] = WOOD.map(id => dimension.getBlocks(new BlockVolume({ x, y: -63, z }, { x: x + 15, y: 62, z: z + 15 }), { includeTypes: [id] }, true).getCapacity());
      n += many[`${x} ${z}`].reduce((a, b) => a + b, 0);
    }
    world.setDynamicProperty("kawprobe:mine", n);
    world.setDynamicProperty("kawprobe:minenholz", JSON.stringify(many));
    // (so sieht eine Welt aus, in der schon einmal jemand mit dem Addon war)
    world.setDynamicProperty("kaw:orte/overworld/99,99", JSON.stringify({ seen: "0".repeat(256), places: {} }));
    console.warn(`[KAW] MINENWELT vorher ${n} Balken, Pfosten und Schienen im Westen`);
    world.tickingAreaManager.removeTickingArea("mine");
    await system.waitTicks(200);
  } catch (error) {
    console.warn(`[KAW] MINENWELT ${error}`);
  }
  console.warn("[KAW] MINENWELT ENDE");
}));
