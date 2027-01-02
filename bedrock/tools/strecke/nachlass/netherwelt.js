// Kommt zu einer früheren Fassung in den Ordner „vorher“ (Zeile „import "./netherwelt.js";“ ans Ende ihrer main.js, dazu die Datei vorher/muster mit
// „\[KAW\] NETHER ENDE“ und 240): Lässt im Nether Land mit einer Festung entstehen und merkt sich, was dort steht. Geprüft in bp/scripts/tests/lang/netheralt.js.
import { BlockVolume, system, world } from "@minecraft/server";

// (Erkundet ist, was ein Spieler gesehen hat: Der äußerste Ring eines Ladegebiets ist noch nicht fertig und zählt nicht. Darum reicht es ringsum weiter.)
const OLD = { x0: 336, z0: 272, x1: 463, z1: 399 }, OPEN = { x0: -768, z0: -768, x1: -641, z1: -641 }, OVER = { x0: 5008, z0: 5008, x1: 5135, z1: 5135 }, RING = 32, PLAIN = ["air", "netherrack", "bedrock", "lava", "flowing_lava"].map(id => `minecraft:${id}`), AREA = "kawprobe_nether";
world.afterEvents.worldLoad.subscribe(() => system.run(async () => {
  try {
    const nether = world.getDimension("nether"), manager = world.tickingAreaManager, many = {}, bricks = {};
    await system.waitTicks(100);
    // (dasselbe in der Oberwelt, nur zum Vergleich: ein Stück Land, das fünfzehn Sekunden geladen war und in dem niemand etwas tat)
    await manager.createTickingArea(AREA, { dimension: world.getDimension("overworld"), from: { x: OVER.x0, y: 0, z: OVER.z0 }, to: { x: OVER.x1, y: 0, z: OVER.z1 } });
    await system.waitTicks(300);
    manager.removeTickingArea(AREA);
    await system.waitTicks(20);
    await manager.createTickingArea(AREA, { dimension: nether, from: { x: OPEN.x0, y: 0, z: OPEN.z0 }, to: { x: OPEN.x1, y: 0, z: OPEN.z1 } });
    await system.waitTicks(300);
    // (in jeder zweiten Reihe von Chunks ein Block von Spielerhand, die anderen bleiben unberührt)
    for (let x = OPEN.x0; x <= OPEN.x1; x += 16) for (let z = OPEN.z0; z <= OPEN.z1; z += 32) nether.setBlockType({ x: x + 8, y: 5, z: z + 8 }, "minecraft:gold_block");
    await system.waitTicks(20);
    manager.removeTickingArea(AREA);
    await system.waitTicks(20);
    await manager.createTickingArea(AREA, { dimension: nether, from: { x: OLD.x0 - RING, y: 0, z: OLD.z0 - RING }, to: { x: OLD.x1 + RING, y: 0, z: OLD.z1 + RING } });
    await system.waitTicks(400);
    for (let x = OLD.x0; x <= OLD.x1; x += 16) for (let z = OLD.z0; z <= OLD.z1; z += 16) {
      for (const at of nether.getBlocks(new BlockVolume({ x, y: 0, z }, { x: x + 15, y: 127, z: z + 15 }), { excludeTypes: PLAIN }, true).getBlockLocationIterator()) {
        const id = nether.getBlock(at).typeId.replace("minecraft:", "");
        many[id] = (many[id] ?? 0) + 1;
        if (id === "nether_brick") bricks[`${x},${z}`] = (bricks[`${x},${z}`] ?? 0) + 1;
      }
      await system.waitTicks(1);
    }
    world.setDynamicProperty("kawprobe:nether", JSON.stringify(many));
    world.setDynamicProperty("kawprobe:ziegel", JSON.stringify(bricks));
    console.warn(`[KAW] NETHER vorher: Netherziegel ${many.nether_brick}`);
    manager.removeTickingArea(AREA);
    await system.waitTicks(100);
  } catch (error) {
    console.warn(`[KAW] NETHER FEHLER ${error}`);
  }
  console.warn("[KAW] NETHER ENDE");
}));
