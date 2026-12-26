// Eine Welt aus der Fassung davor: Im Ende stand jemand vor einer Stadt Minecrafts (kein Feld dort gilt als erledigt), und von einer zweiten ist erst die Hälfte entstanden. Beide
// bleiben ganz stehen, auch wenn beim Update gerade jemand davorsteht; eine dritte, die nie jemand sah, verschwindet.
//   Ordner „vorher“ mit tools/strecke/nachlass/endwelt.js      AKTE=1.0.4 TESTS=altende … 500
import { BlockVolume, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { fate, GONE, KEPT } from "../../world/cities.js";
import { watchBuilding, withLoaded } from "../../world/load.js";
import { CELL, isSettled } from "../../world/places.js";
import { spots } from "../../world/vanilla.js";

const say = text => console.warn(`[KAW] MESS ${text}`), CITY = ["purpur_block", "purpur_pillar", "purpur_stairs", "purpur_slab", "end_bricks", "magenta_stained_glass", "end_rod", "chest", "ender_chest"].map(id => `minecraft:${id}`);
probe("Alte Endstadt", async ({ ok, equal, player, wait }) => {
  const end = world.getDimension("the_end"), { me } = await player({ mode: "Creative" }), steps = [];
  watchBuilding(text => /Endstadt/.test(text) && steps.push(text));
  const at = (x, z) => [...spots("city", { x0: x, z0: z, x1: x, z1: z })][0], [first, second, third] = [at(1376, 64), at(976, 960), at(2000, -224)];
  const before = world.getDynamicProperty("kawprobe:stadt");
  if (!ok(before > 1000 && first && second && third, `Das frühere Paket hat eine Stadt hinterlassen (${before} Blöcke)`)) return;
  const count = async ({ x, z }) => {
    let n = 0;
    await withLoaded(end, { x0: x - 80, z0: z - 80, x1: x + 127, z1: z + 127 }, async () => {
      await wait(100);
      for (let a = -64; a < 112; a += 16) for (let b = -64; b < 112; b += 16) n += end.getBlocks(new BlockVolume({ x: x + a, y: 48, z: z + b }, { x: x + a + 15, y: 200, z: z + b + 15 }), { includeTypes: CITY }, true).getCapacity();
    }, "probe");
    return n;
  };
  // --- jemand steht davor, wenn die neue Fassung kommt, und geht dann fort
  say(`Feld der ersten erledigt: ${isSettled("end", Math.floor(first.x / CELL), Math.floor(first.z / CELL))}, im Buch ${fate(first.key)}`);
  me.teleport({ x: first.x + 124, y: 90, z: first.z }, { dimension: end });
  for (let i = 0; i < 60 && !fate(first.key); i++) await wait(20);
  equal(fate(first.key), KEPT, "die erste bleibt");
  me.teleport({ x: first.x + 124, y: 90, z: first.z + 900 });
  await wait(400);
  equal(await count(first), before, "von der ersten fehlt kein Block");
  // --- die halbe: Der Rest entsteht, wie Minecraft ihn setzt
  me.teleport({ x: second.x + 400, y: 90, z: second.z });
  for (let i = 0; i < 60 && !fate(second.key); i++) await wait(20);
  equal(fate(second.key), KEPT, "die zweite bleibt");
  const whole = await count(second);
  ok(whole > 12000, `die zweite ist ganz (${whole} Blöcke; ohne Addon sind es rund 13.800)`);
  // --- die dritte in neuem Land
  me.teleport({ x: third.x + 420, y: 90, z: third.z });
  for (let i = 0; i < 60 && !fate(third.key); i++) await wait(20);
  equal(fate(third.key), GONE, "die dritte ist fort");
  equal(await count(third), 0, "von ihr ist nichts übrig");
  say(steps.join(" | "));
  watchBuilding(undefined);
}, { seconds: 460 });
