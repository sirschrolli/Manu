// Kommt zu einer früheren Fassung in den Ordner „vorher“ (Zeile „import "./endwelt.js";“ ans Ende ihrer main.js, dazu die Datei vorher/muster mit „\[KAW\] ENDE ENDE“ und 300):
// Im Ende steht jemand eine Dreiviertelminute lang hundert Blöcke vor einer Stadt Minecrafts; von einer zweiten entsteht nur die östliche Hälfte. Geprüft in
// bp/scripts/tests/lang/altende.js (Samen 7).
import { BlockVolume, system, world } from "@minecraft/server";

const CITY = ["purpur_block", "purpur_pillar", "purpur_stairs", "purpur_slab", "end_bricks", "magenta_stained_glass", "end_rod", "chest", "ender_chest"].map(id => `minecraft:${id}`);
const FIRST = { x: 1376, z: 64 }, SECOND = { x: 976, z: 960 };
world.afterEvents.worldLoad.subscribe(() => system.run(async () => {
  try {
    const end = world.getDimension("the_end"), manager = world.tickingAreaManager, wait = n => system.waitTicks(n);
    await wait(100);
    system.sendScriptEvent("kawprobe:spawn", JSON.stringify({ name: "Vorher", at: { x: 8, y: 200, z: 8 }, mode: "Creative" }));
    let me;
    for (let i = 0; i < 100 && !me; i++) {
      await wait(5);
      me = world.getAllPlayers()[0];
    }
    const box = { x0: FIRST.x - 64, z0: FIRST.z - 64, x1: FIRST.x + 111, z1: FIRST.z + 111 };
    await manager.createTickingArea("stadt", { dimension: end, from: { x: box.x0 - 16, y: 0, z: box.z0 - 16 }, to: { x: box.x1 + 16, y: 0, z: box.z1 + 16 } });
    me.teleport({ x: FIRST.x + 124, y: 90, z: FIRST.z }, { dimension: end });
    await wait(900);
    let n = 0;
    for (let x = box.x0; x <= box.x1; x += 16) for (let z = box.z0; z <= box.z1; z += 16) n += end.getBlocks(new BlockVolume({ x, y: 48, z }, { x: x + 15, y: 200, z: z + 15 }), { includeTypes: CITY }, true).getCapacity();
    world.setDynamicProperty("kawprobe:stadt", n);
    console.warn(`[KAW] ENDE vorher: ${n} Blöcke der ersten Stadt, der Spieler steht bei ${Object.values(me.location).map(Math.round)} in ${me.dimension.id}`);
    manager.removeTickingArea("stadt");
    await wait(40);
    // (der äußerste Ring eines Ladegebiets ist noch nicht fertig und zählt nicht: ringsum einen Chunk mehr)
    const half = { dimension: end, from: { x: SECOND.x + 16, y: 0, z: SECOND.z - 80 }, to: { x: SECOND.x + 127, y: 0, z: SECOND.z + 127 } };
    for (let i = 0; i < 60 && !manager.hasCapacity(half); i++) await wait(20);
    await manager.createTickingArea("halb", half);
    await wait(300);
    end.setBlockType({ x: SECOND.x + 40, y: 200, z: SECOND.z + 8 }, "minecraft:gold_block");
    manager.removeTickingArea("halb");
    await wait(100);
  } catch (error) {
    console.warn(`[KAW] ENDE FEHLER ${error}`);
  }
  console.warn("[KAW] ENDE ENDE");
}));
