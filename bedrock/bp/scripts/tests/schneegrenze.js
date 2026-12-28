// Wie tief am Berg liegt in Bedrock von Natur aus Schnee? Das Tauwetter (events/thaw.js) darf ihn nicht wegräumen: Was der Weltgenerator verschneit, ist auch im Sommer kalt genug.
// Fern von allen Spielern, dort rührt kein Script an den Schnee.
import { biomeAt, crown, FROSTY, temperatureAt } from "../events/land.js";
import { withLoaded } from "../world/load.js";
import { probe } from "./lib/probe.js";

const say = (...parts) => console.warn(`[KAW] MESSUNG Schneegrenze: ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
const KINDS = ["extreme_hills", "extreme_hills_plus_trees", "extreme_hills_mutated", "stone_beach", "taiga", "mega_taiga", "meadow", "cherry_grove"], STEP = 10;

probe("Schneegrenze", async ({ ok, dimension }) => {
  const wrong = [];
  for (const kind of KINDS) {
    const snow = new Map(), bare = new Map(), spots = [];
    let low = Infinity, high = -Infinity;
    for (const [x, z] of [[0, 0], [4000, 0], [-4000, 0], [0, 4000], [0, -4000], [8000, 8000]]) {
      const found = dimension.calculateClosestBiomeFromSeed({ x, y: 100, z }, `minecraft:${kind}`, { boundingSize: { x: 4096, y: 256, z: 4096 } });
      if (found && !spots.some(spot => Math.hypot(spot.x - found.x, spot.z - found.z) < 200)) spots.push(found);
    }
    for (const spot of spots.slice(0, 4)) {
      const x0 = Math.floor(spot.x) - 48, z0 = Math.floor(spot.z) - 48;
      await withLoaded(dimension, { x0, z0, x1: x0 + 96, z1: z0 + 96 }, () => {
        for (let x = x0; x <= x0 + 96; x += 2) for (let z = z0; z <= z0 + 96; z += 2) {
          const top = crown(dimension, x, z);
          if (!top || biomeAt(dimension, top.location) !== kind) continue;
          const white = /snow/.test(top.typeId), step = Math.floor(top.y / STEP) * STEP, map = white ? snow : bare;
          map.set(step, (map.get(step) ?? 0) + 1);
          if (white) {
            low = Math.min(low, top.y);
            if (temperatureAt(kind, top.y) >= FROSTY) wrong.push([kind, top.y]);
          } else high = Math.max(high, top.y);
        }
      }, "schneegrenze").catch(error => say(`${kind}: ${error}`));
    }
    const list = map => Object.fromEntries([...map].sort((a, b) => a[0] - b[0]));
    say(`${kind}: ${spots.length} Orte; tiefster Schnee ${low}, höchstes Land ohne ${high}; unsere Grenze`, Math.ceil(80 + (temperatureAt(kind, 0) - FROSTY) / 0.00125), "Schnee je Höhe", list(snow), "ohne", list(bare));
  }
  ok(!wrong.length, `an ${wrong.length} Stellen liegt von Natur aus Schnee, wo wir es für zu warm halten: ${JSON.stringify(wrong.slice(0, 6))}`);
}, { seconds: 170 });
