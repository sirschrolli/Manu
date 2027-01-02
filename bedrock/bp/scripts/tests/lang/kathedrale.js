// Entsteht die Stille Kathedrale (nur im Tiefen Dunkel) dort, wo sie vorhergesagt ist? Je Feld, in dessen Säule irgendwo das Tiefe Dunkel liegt und dessen Los sie zuerst zöge:
// was vorhergesagt ist, was der Generator gesetzt hat und welche Landschaft im erzeugten Land in welcher Höhe liegt (D: Tiefes Dunkel, t: Tropfstein, l: üppige Höhle).
//      TESTS=kathedrale … 700
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { tempo } from "../../world/climate.js";
import { chunkRandom, draws, foretell, startOf } from "../../world/grid.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { cellPlaces } from "../../world/places.js";

const say = text => console.warn(`[KAW] MESS ${text}`), BOX = { boundingSize: { x: 128, y: 128, z: 128 } }, KIND = "silent_cathedral";
const SIGN = { deep_dark: "D", dripstone_caves: "t", lush_caves: "l" };
probe("Stille Kathedrale", async ({ ok, wait }) => {
  const dimension = world.getDimension("overworld"), found = [];
  dimension.runCommand("gamerule domobspawning false");
  tempo.rest = 0;
  for (let r = 4; r < 70 && found.length < 30; r++) for (let i = -r; i <= r && found.length < 30; i++) for (const j of [-r, r]) {
    const [cx, cz] = startOf("deep", i, j), lot = draws("deep", cx, cz)[0], x = cx * 16, z = cz * 16;
    if (lot?.[0] !== KIND) continue;
    const at = dimension.calculateClosestBiomeFromSeed({ x, y: -40, z }, "minecraft:deep_dark", BOX);
    if (!at || at.x !== x || at.z !== z) continue;
    found.push({ i, j, x, z, y: lot[4][0] + chunkRandom(cx, cz).int(lot[4][1] - lot[4][0] + 1), told: await work(foretell(dimension, "deep", i, j), "Vorhersage") });
    await wait(1);
  }
  say(`${found.length} Felder, davon ${found.filter(f => f.told?.kind === KIND).length} mit Vorhersage`);
  let right = 0;
  for (const { i, j, x, z, y, told } of found) {
    await withLoaded(dimension, { x0: x - 24, z0: z - 24, x1: x + 24, z1: z + 24 }, async () => {
      let place;
      for (let n = 0; n < 14 && !place; n++) {
        await wait(5);
        place = [...cellPlaces("overworld", i, j)].find(p => p.standing && p.key.endsWith("/t"));
      }
      const column = (dx, dz) => {
        let list = "";
        for (let h = -64; h < 128; h += 8) list += SIGN[dimension.getBiome({ x: x + dx, y: h, z: z + dz })?.id.replace(/^.*:(?:mc_)?/, "")] ?? ".";
        return list;
      };
      const stands = place?.kind === KIND, says = told?.kind === KIND;
      if (stands === says) right++;
      let top = 0;
      for (let h = 300; h > -60 && !top; h--) if (dimension.getBlock({ x: x + 20, y: h, z: z + 20 })?.isSolid) top = h;
      say(`${x},${z} Tiefe ${y}: vorhergesagt ${told?.kind ?? "nichts"}, da ${place ? `${place.kind} ${place.y}` : "nichts"}; ab -64 je 8: ${column(0, 0)} ${column(-1, -1)} ${column(8, 8)} ${column(16, 16)} ${column(-16, -16)} Boden ${top}`);
    }, "probe");
  }
  ok(right >= found.length * 0.85, `${right} von ${found.length} Vorhersagen stimmen`);
}, { seconds: 660 });
