// Streifen aus altem und neuem Land (für tests/lang/grenze.js). Läuft in einer FRÜHEREN Fassung mit, an deren main.js angehängt: In einer Gegend entsteht jeder zweite Streifen von
// vier Chunks Breite, den Rest erzeugt danach die neue Fassung. So endet fast jedes Bauwerk der Gegend mitten am Rand des alten Landes.
//   Vorbereiten: VORHER/bp = Verhaltenspaket der früheren Fassung, diese Datei als scripts/streifen.js, in main.js `import "./streifen.js";`, und VORHER/muster mit den Zeilen
//   „\[KAW\] STREIFEN ENDE“ und „900“ (tools/bds.sh). Die Gegend steht auch in tests/lang/grenze.js.
import { system, world } from "@minecraft/server";

/** Erstes Feld (256 Blöcke) in x und z, und so viele Felder je Seite */
const [CX, CZ, SIDE] = [-6, -6, 6], CELL = 256, WIDE = 64;
const say = text => console.warn(`[KAW] STREIFEN ${text}`);

world.afterEvents.worldLoad.subscribe(() => system.run(async () => {
  const dimension = world.getDimension("overworld"), manager = world.tickingAreaManager, parts = [];
  for (let x = CX * CELL; x < (CX + SIDE) * CELL; x += 2 * WIDE) for (let z = CZ * CELL; z < (CZ + SIDE) * CELL; z += CELL) parts.push([x, z]);
  let done = 0;
  const worker = async n => {
    for (let part = parts.shift(); part; part = parts.shift()) {
      const [x, z] = part, id = `streifen_${n}_${done}`, area = { dimension, from: { x, y: 0, z }, to: { x: x + WIDE - 1, y: 0, z: z + CELL - 1 } };
      try {
        while (!manager.hasCapacity(area)) await system.waitTicks(10);
        await manager.createTickingArea(id, area);
        // (erst wenn auch Bäume und Erze darin sind, ist ein Chunk wirklich fertig und bleibt, wie er ist)
        await system.waitTicks(200);
        // (einen Chunk, in dem sich seit seiner Entstehung nichts geändert hat, sichert das Spiel oft nicht: ein Block Glas hoch oben, und wieder fort)
        for (const block of ["glass", "air"]) {
          for (let cx = x + 8; cx < x + WIDE; cx += 16) for (let cz = z + 8; cz < z + CELL; cz += 16) dimension.setBlockType({ x: cx, y: 310, z: cz }, `minecraft:${block}`);
          await system.waitTicks(20);
        }
        manager.removeTickingArea(id);
        await system.waitTicks(10);
        done++;
      } catch (error) {
        say(`${error}`);
        await system.waitTicks(40);
        parts.push(part);
      }
    }
  };
  await system.waitTicks(100);
  world.setDynamicProperty("kawprobe:streifen", true);
  await Promise.all([1, 2, 3, 4].map(worker));
  await system.waitTicks(200);
  say(`${done} Stücke sind da`);
  say("ENDE");
}));
