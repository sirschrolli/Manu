// Die Orte der Questreihen und die Lager der Banden auf gewachsenem Land: Liegen sie auf dem Boden (nicht darin und nicht darüber), auf trockenem Land, und
// bleiben keine halben Bäume in der Luft? Läuft nur, wenn man sie nennt: --proben orte_natur
import { BiomeTypes, world } from "@minecraft/server";
import { buildWagon, clearing, ground } from "../../story/ambush.js";
import { buildCamp } from "../../story/chains.js";
import { build } from "../../war/bounty/hideout.js";
import { isFirm } from "../../world/ground.js";
import { withLoaded } from "../../world/load.js";
import { CELL, settle } from "../../world/places.js";
import { probe } from "../lib/probe.js";

const LANDS = ["plains", "forest", "taiga", "savanna", "swampland", "desert", "roofed_forest", "extreme_hills", "ice_plains", "jungle", "beach", "birch_forest", "river", "sunflower_plains", "mangrove_swamp", "meadow"];
const LOG = /(_log|_wood)$/, say = text => console.warn(`[KAW] ${text}`);

probe("Orte auf gewachsenem Land", async ({ ok, player, dimension, wait }) => {
  world.setTimeOfDay(3000);
  const { me } = await player({ mode: "Creative" });
  let built = 0, none = 0;
  for (const [i, biome] of LANDS.entries()) {
    if (!BiomeTypes.get(`minecraft:${biome}`)) { say(`${biome}: gibt es nicht`); continue; }
    const land = dimension.calculateClosestBiomeFromSeed({ x: 1500, y: 64, z: 1500 }, `minecraft:${biome}`, { boundingSize: { x: 6000, y: 256, z: 6000 } });
    if (!land) { say(`${biome}: nicht in der Nähe`); continue; }
    for (let cx = Math.floor((land.x - 90) / CELL); cx <= Math.floor((land.x + 90) / CELL); cx++) for (let cz = Math.floor((land.z - 90) / CELL); cz <= Math.floor((land.z + 90) / CELL); cz++) settle("overworld", cx, cz);
    me.teleport({ x: land.x + 0.5, y: 200, z: land.z + 0.5 });
    await withLoaded(dimension, { x0: land.x - 80, z0: land.z - 80, x1: land.x + 80, z1: land.z + 80 }, async () => {
      const start = Date.now(), fire = clearing(dimension, land.x, land.z, 4, 24), took = Date.now() - start;
      const place = fire && dimension.getBlock(fire), free = !fire || !isFirm(place) && !place.isLiquid && isFirm(place.below());
      ok(free, `${biome}: das Lagerfeuer des Anfangs stünde in ${place?.typeId} auf ${place?.below()?.typeId}`);
      const kind = ["Wagen", "Lager", "Versteck"][i % 3], from = Date.now();
      const made = kind === "Wagen" ? buildWagon(dimension, land.x, land.z) : kind === "Lager" ? buildCamp(dimension, land.x, land.z, { first: "Probe", epithet: 0 })?.center : build(dimension, land, i + 1), time = Date.now() - from;
      if (!made) return void (none++, say(`${biome}: kein Platz für ${kind} (${time} ms)`));
      built++;
      await wait(20);
      const size = kind === "Wagen" ? 5 : 7, id = (dx, dy, dz) => dimension.getBlock({ x: made.x + dx, y: made.y + dy, z: made.z + dz })?.typeId.replace(/^.*:/, "") ?? "?";
      let wet = 0, trunks = 0, hollow = 0;
      for (let dx = -size; dx <= size; dx++) for (let dz = -size; dz <= size; dz++) {
        if (dx * dx + dz * dz > size * size) continue;
        if (/water/.test(id(dx, -1, dz)) || /water/.test(id(dx, 0, dz))) wet++;
        if (!isFirm(dimension.getBlock({ x: made.x + dx, y: made.y - 1, z: made.z + dz }))) hollow++;
        for (let dy = 6; dy <= 24; dy++) if (LOG.test(id(dx, dy, dz))) trunks++;
      }
      // der Rand: Liegt der Platz so hoch wie das Land ringsum?
      const rim = [], floors = {};
      for (let k = 0; k < 24; k++) {
        const g = ground(dimension, made.x + Math.cos(k / 24 * Math.PI * 2) * (size + 2), made.z + Math.sin(k / 24 * Math.PI * 2) * (size + 2));
        if (g) rim.push(g.y - made.y);
      }
      for (let dx = -size; dx <= size; dx++) for (let dz = -size; dz <= size; dz++) if (dx * dx + dz * dz <= size * size) floors[id(dx, -1, dz)] = (floors[id(dx, -1, dz)] ?? 0) + 1;
      rim.sort((a, b) => a - b);
      say(`${biome}: ${kind} bei ${made.x} ${made.y} ${made.z}, ${Math.round(Math.hypot(made.x - land.x, made.z - land.z))} Blöcke daneben, ${time} ms (Feuerplatz ${took} ms); Rand ${rim[0]}..${rim.at(-1)}, Mitte ${rim[rim.length >> 1]}, Boden ${JSON.stringify(floors)}, Wasser ${wet}, hohl ${hollow}, Stämme darüber ${trunks}`);
      ok(!wet && !hollow, `${biome}: ${kind} steht im Wasser (${wet}) oder über Löchern (${hollow})`);
      ok(!trunks, `${biome}: ${trunks} Stämme schweben über dem ${kind}`);
      ok(Math.abs(rim[rim.length >> 1] ?? 0) <= 1 && rim[2] >= -4 && rim.at(-3) <= 6, `${biome}: ${kind} liegt nicht im Gelände: ${rim}`);
      for (const e of dimension.getEntities({ location: made, maxDistance: 30, families: ["kaw_bandit"] })) e.remove();
    }, "orte");
  }
  ok(built >= 8, `nur ${built} Orte gebaut, ${none}-mal kein Platz`);
}, { seconds: 500 });
