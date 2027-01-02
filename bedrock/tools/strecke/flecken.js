// Ein Flickenteppich aus altem und neuem Land (für tests/lang/grenze.js), wie er wirklich entsteht: Bedrock sichert einen Chunk oft nur, wenn sich darin etwas geändert hat, und so fehlen
// dem erkundeten Land am Rand der Sicht überall einzelne Chunks. Läuft wie streifen.js in einer FRÜHEREN Fassung mit: Knapp die Hälfte der Gegend, in Flecken von zwei mal zwei Chunks,
// bleibt alt, den Rest erzeugt danach die neue Fassung.
//   VORHER/muster: „\[KAW\] FLECKEN ENDE“ und „1100“
import { system, world } from "@minecraft/server";

/** Erstes Feld (256 Blöcke) in x und z, und so viele Felder je Seite; Breite eines Flecks; Anteil, der alt bleibt */
const [CX, CZ, SIDE] = [-4, -4, 4], CELL = 256, WIDE = 32, SHARE = 0.45;
const say = text => console.warn(`[KAW] FLECKEN ${text}`);
/** (immer dieselben Flecken: gemischt aus der Stelle, nicht gewürfelt) */
const chosen = (x, z) => (((Math.imul(x + 7919, 0x9e3779b1) ^ Math.imul(z + 104729, 0x85ebca6b)) >>> 7) % 1000) / 1000 < SHARE;

world.afterEvents.worldLoad.subscribe(() => system.run(async () => {
  const dimension = world.getDimension("overworld"), manager = world.tickingAreaManager, parts = [];
  for (let x = CX * CELL; x < (CX + SIDE) * CELL; x += WIDE) for (let z = CZ * CELL; z < (CZ + SIDE) * CELL; z += WIDE) if (chosen(x / WIDE, z / WIDE)) parts.push([x, z]);
  const all = parts.length;
  let done = 0;
  const worker = async n => {
    for (let part = parts.shift(); part; part = parts.shift()) {
      const [x, z] = part, id = `fleck_${n}_${done}`, area = { dimension, from: { x, y: 0, z }, to: { x: x + WIDE - 1, y: 0, z: z + WIDE - 1 } };
      try {
        await manager.createTickingArea(id, area);
        await system.waitTicks(100);
        for (const block of ["glass", "air"]) {
          for (let a = x + 8; a < x + WIDE; a += 16) for (let b = z + 8; b < z + WIDE; b += 16) dimension.setBlockType({ x: a, y: 310, z: b }, `minecraft:${block}`);
          await system.waitTicks(10);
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
  world.setDynamicProperty("kawprobe:gegend", JSON.stringify([CX, CZ, SIDE]));
  await Promise.all([1, 2, 3, 4, 5, 6, 7, 8].map(worker));
  await system.waitTicks(200);
  say(`${done} von ${all} Flecken sind da`);
  say("ENDE");
}));
