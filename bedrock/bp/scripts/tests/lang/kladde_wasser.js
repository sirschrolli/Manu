// Was kostet Wasser, und wie lange braucht ein Chunk danach Ruhe? Jeder Wasserblock kommt in die Warteschlange seines Chunks, das Spiel arbeitet je Tick nur
// einen Teil davon ab, und jeder neue Block sucht sie ganz durch: Kommt der nächste Schub zu früh, wird er teurer. Hier bekommt jede Messung ihren eigenen
// Chunk: zwei Schübe übereinander, dazwischen eine Pause.   TESTS=kladde_wasser … 300
import { BlockVolume } from "@minecraft/server";
import { probe } from "../lib/probe.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
probe("Wasser", async ({ ok, dimension, wait }) => {
  const Y = 150, spots = [];
  for (let cx = -3; cx <= 2; cx++) for (let cz = -3; cz <= 2; cz++) if (Math.hypot(cx + 0.5, cz + 0.5) < 3) spots.push([cx * 16, cz * 16]);
  const box = ([X, Z], x0, y0, z0, x1, y1, z1, what) => dimension.fillBlocks(new BlockVolume({ x: X + x0, y: Y + y0, z: Z + z0 }, { x: X + x1, y: Y + y1, z: Z + z1 }), what);
  const cases = [];
  for (const layers of [1, 2, 4]) for (const pause of [1, 5, 10, 16, 24, 36]) cases.push([layers, pause]);
  cases.push([4, 60], [8, 24], [8, 60]);
  for (const [i, [layers, pause]] of cases.entries()) {
    const at = spots[i % spots.length], deep = layers * 2, low = i >= spots.length ? 30 : 0;
    box(at, 0, low, 0, 15, low + deep, 15, "minecraft:stone");
    box(at, 1, low + 1, 1, 14, low + deep, 14, "minecraft:air");
    await wait(5);
    const first = Date.now();
    box(at, 1, low + 1, 1, 14, low + layers, 14, "minecraft:water");
    const a = Date.now() - first;
    await wait(pause);
    const second = Date.now();
    box(at, 1, low + layers + 1, 1, 14, low + deep, 14, "minecraft:water");
    const b = Date.now() - second;
    say(`${layers} Lagen, Pause ${pause}: erster Schub ${a} ms, zweiter ${b} ms (${((b * 1000) / (196 * layers)).toFixed(1)} µs je Block)`);
    await wait(5);
  }
  for (const at of spots) for (let y = 0; y < 48; y += 16) box(at, 0, y, 0, 15, y + 15, 15, "minecraft:air");
  ok(true, "gemessen");
}, { seconds: 120 });
