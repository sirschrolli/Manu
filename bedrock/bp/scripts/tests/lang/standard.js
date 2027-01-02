// Steht in neuem Land noch irgendetwas, das Minecraft selbst gebaut hat? Fragt `/locate` in allen drei Welten von fünf Punkten aus nach allem, was es kennt (die Antworten
// stehen im Protokoll hinter „KONSOLE“), und sieht dort nach, wo nur Zählen hilft (TESTS=standard SAMEN=… 300).
import { BlockVolume, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { biomeOf } from "../../world/climate.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { spots } from "../../world/vanilla.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
const NAMES = "ancient_city bastion_remnant buried_treasure end_city fortress mansion mineshaft monument pillager_outpost ruined_portal ruins shipwreck stronghold temple trail_ruins trial_chambers village".split(" ");
probe("Standard-Bauwerke", async ({ ok, wait }) => {
  const asks = [];
  for (const [dim, names, far] of [["overworld", NAMES, 4000], ["nether", ["fortress", "bastion_remnant", "ruined_portal"], 2000], ["the_end", ["end_city"], 3000]]) {
    for (const name of names) for (const [a, b] of [[0, 0], [1, 1], [-1, 1], [1, -1], [-1, -1]]) asks.push(`execute in ${dim} positioned ${a * far} 64 ${b * far} run locate structure ${name}`);
  }
  for (let i = 0; i < asks.length; i++) {
    console.warn(`[KAW] KONSOLE ${asks[i]}`);
    if (i % 10 === 9) await wait(20);
  }
  // Vergrabene Schätze: Truhen im Strand
  const dimension = world.getDimension("overworld"), beach = [];
  const list = [...spots("treasure", { x0: -3000, z0: -3000, x1: 3000, z1: 3000 })].sort((a, b) => Math.hypot(a.x, a.z) - Math.hypot(b.x, b.z));
  for (const [i, spot] of list.entries()) {
    if (beach.length >= 12) break;
    if (i > 600) break;
    if (/beach/.test(await work(biomeOf(dimension, spot.x + 8, spot.z + 8), "Probe"))) beach.push(spot);
  }
  let chests = 0;
  for (const { x, z } of beach) {
    await withLoaded(dimension, { x0: x, z0: z, x1: x + 15, z1: z + 15 }, async () => {
      await wait(20);
      const found = [...dimension.getBlocks(new BlockVolume({ x, y: 20, z }, { x: x + 15, y: 90, z: z + 15 }), { includeTypes: ["minecraft:chest"] }, true).getBlockLocationIterator()];
      // (ein Schatz ist vergraben; was offen dasteht, gehört zu einem unserer Bauwerke am Strand)
      const buried = found.filter(p => /sand|gravel|stone|dirt|clay/.test(dimension.getBlock({ x: p.x, y: p.y + 1, z: p.z })?.typeId ?? ""));
      chests += buried.length;
      say(`Strand ${x} ${z}: ${dimension.getBiome({ x: x + 8, y: 64, z: z + 8 }).id}, Truhen ${JSON.stringify(found)}`);
    }, "probe");
  }
  ok(beach.length >= 4, `nur ${beach.length} Strände, an denen ein Schatz läge`);
  ok(!chests, `${chests} Truhen im Strand`);
  await wait(200);
}, { seconds: 280 });
