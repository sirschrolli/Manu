// Böschungen (world/slopes.js): Der Weltgenerator stellt jedes Bauwerk auf eine ebene Platte. Ragt sie frei über ein Tal, wächst davor ein Hang; steht dahinter eine Wand,
// liegt an ihrem Fuß Geröll; reicht ein Fluss in den Grundriss, wird er dort aufgefüllt – ein Burggraben nicht. Auf ebenem Land geschieht nichts.
import { BlockVolume, world } from "@minecraft/server";
import { withLoaded } from "../world/load.js";
import { banked, shape } from "../world/slopes.js";
import { probe } from "./lib/probe.js";

const HALF = 6, FLOOR = 63;
/** Ein Bauwerk von 13 × 13 Säulen um (x, z), dessen Bodenlage auf FLOOR liegt */
const fake = (dimension, x, z) => ({
  kind: "expedition", dimension, x, y: FLOOR + 1, z, turn: 0, entry: { k: "expedition", b: 1 }, save() {}, box: { x0: x - HALF, y0: FLOOR, z0: z - HALF, x1: x + HALF, y1: FLOOR + 8, z1: z + HALF },
  spec: { rows: [-HALF, ...Array(2 * HALF + 1).fill([-HALF, HALF]).flat()] },
});
const lay = (d, x0, y0, z0, x1, y1, z1, id) => { for (let y = y0; y <= y1; y += 4) d.fillBlocks(new BlockVolume({ x: x0, y, z: z0 }, { x: x1, y: Math.min(y1, y + 3), z: z1 }), id); };
/** Der oberste feste Block einer Säule */
const top = (d, x, z) => { for (let y = FLOOR + 20; y > 30; y--) { const id = d.getBlock({ x, y, z }).typeId; if (!/air|water|grass$|fern/.test(id)) return y; } return 30; };
const scene = (name, x, build, look) => probe(`Böschung: ${name}`, async ({ ok, equal }) => {
  const d = world.getDimension("kingdomsatwar:the_void"), z = 30000;
  await withLoaded(d, { x0: x - 48, z0: z - 48, x1: x + 47, z1: z + 47 }, async () => {
    lay(d, x - 42, FLOOR - 24, z - 42, x + 42, FLOOR + 20, z + 42, "minecraft:air");
    lay(d, x - 42, FLOOR - 24, z - 42, x + 42, FLOOR - 21, z + 42, "minecraft:stone");
    build(d, x, z);
    const before = banked.length, place = fake(d, x, z);
    await shape(place);
    equal(place.entry.b, undefined, "gemerkt, dass hier nichts mehr zu tun ist");
    look({ ok, equal, d, x, z, columns: banked.length > before ? Number(banked.at(-1).match(/(\d+) Säulen/)[1]) : 0 });
  }, "probe");
}, { seconds: 60 });

const plate = (d, x, z, rim, low = FLOOR - 4) => (lay(d, x - rim, low, z - rim, x + rim, FLOOR - 1, z + rim, "minecraft:dirt"), lay(d, x - rim, FLOOR, z - rim, x + rim, FLOOR, z + rim, "minecraft:grass_block"));
const land = (d, x, z, y) => (lay(d, x - 42, FLOOR - 20, z - 42, x + 42, y - 1, z + 42, "minecraft:dirt"), lay(d, x - 42, y, z - 42, x + 42, y, z + 42, "minecraft:grass_block"));

scene("Hang vor der Platte", 30000, (d, x, z) => (land(d, x, z, FLOOR - 14), plate(d, x, z, HALF + 10)), ({ ok, equal, d, x, z, columns }) => {
  const at = [1, 4, 8, 13].map(out => top(d, x + HALF + 10 + out, z));
  ok(columns > 300, `ein Hang ringsum (${columns} Säulen)`);
  ok(at.every((y, i) => y <= (at[i - 1] ?? FLOOR) + 1) && at[0] >= FLOOR - 5 && at[3] < FLOOR - 6, `er fällt nach außen ab (${at})`);
  ok(!d.getBlock({ x: x + HALF + 11, y: FLOOR - 7, z }).isAir, "unter der Platte ist es von der Seite zu");
  equal([top(d, x, z), top(d, x + 42, z)], [FLOOR, FLOOR - 14], "Bauwerk und Tal bleiben, wie sie sind");
});
scene("ebenes Land", 30200, (d, x, z) => land(d, x, z, FLOOR), ({ equal, columns, d, x, z }) => equal([columns, top(d, x + 12, z)], [0, FLOOR], "nichts angerührt"));
scene("Geröll an der Wand", 30400, (d, x, z) => (land(d, x, z, FLOOR), lay(d, x + HALF + 11, FLOOR + 1, z - 42, x + 42, FLOOR + 12, z + 42, "minecraft:stone")), ({ ok, equal, d, x, z, columns }) => {
  const heap = [-9, -6, -3, 0, 3, 6, 9].map(b => top(d, x + HALF + 10, z + b) - FLOOR);
  ok(columns > 20 && heap.filter(h => h > 0).length >= 5 && Math.max(...heap) <= 6, `am Fuß der Wand liegt Geröll (${heap})`);
  equal([-6, 0, 6].map(b => top(d, x + HALF + 3, z + b)), [FLOOR, FLOOR, FLOOR], "am Bauwerk bleibt der Weg frei");
});
scene("Fluss und Burggraben", 30600, (d, x, z) => {
  land(d, x, z, FLOOR);
  const water = (x0, z0, x1, z1) => (lay(d, x0, FLOOR, z0, x1, FLOOR, z1, "minecraft:air"), lay(d, x0, FLOOR - 5, z0, x1, FLOOR - 1, z1, "minecraft:water"));
  water(x + HALF - 1, z - 42, x + HALF + 4, z + 42);
  water(x - 3, z - 3, x + 3, z - 3), water(x - 3, z + 3, x + 3, z + 3), water(x - 3, z - 3, x - 3, z + 3), water(x + 3, z - 3, x + 3, z + 3);
}, ({ ok, equal, d, x, z }) => {
  ok(top(d, x + HALF, z) >= FLOOR - 1 && top(d, x + HALF - 1, z + 2) >= FLOOR - 1, `im Grundriss ist der Fluss aufgefüllt (${top(d, x + HALF, z)})`);
  equal([d.getBlock({ x: x + 3, y: FLOOR - 1, z }).typeId, d.getBlock({ x, y: FLOOR - 1, z: z - 3 }).typeId], ["minecraft:water", "minecraft:water"], "der Graben ringsum geschlossen bleibt");
  ok(/water/.test(d.getBlock({ x: x + HALF + 4, y: FLOOR - 1, z: z + 30 }).typeId), "weiter weg fließt der Fluss");
});
