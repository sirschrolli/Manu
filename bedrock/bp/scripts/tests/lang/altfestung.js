// Eine Welt aus der Fassung davor, in der jemand schon ein Stück einer Festung und eine Portalruine im Nether erkundet hat – und nun kommt diese Fassung. Beide bleiben ganz stehen;
// was noch niemand gesehen hat, verschwindet. Das frühere Paket liegt im Ordner „vorher“ und bringt tools/strecke/nachlass/festwelt.js mit; AKTE=1.0.4 SAMEN=7 TESTS=altfestung
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { count } from "../lib/gelaende.js";
import { withLoaded } from "../../world/load.js";
import { isSettled } from "../../world/places.js";
import { fortNear, spots } from "../../world/vanilla.js";

const say = text => console.warn(`[KAW] MESS ${text}`), ids = names => names.split(" ").map(id => `minecraft:${id}`);
const WALLS = ids("stone_bricks mossy_stone_bricks cracked_stone_bricks infested_stone_bricks end_portal_frame"), SIGNS = ids("obsidian crying_obsidian gold_block polished_blackstone_bricks polished_blackstone_brick_stairs polished_blackstone_brick_slab chest");
const total = many => Object.values(many).reduce((a, b) => a + b, 0);
probe("Alte Festung", async ({ ok, player, wait }) => {
  const over = world.getDimension("overworld"), nether = world.getDimension("nether"), fort = fortNear(-137, 265), { me } = await player({ mode: "Creative" });
  if (!ok(fort, "falscher Weltsamen")) return;
  // Die Festung: Nach und nach entsteht auch der Rest von ihr – mit den Merksteinen dieser Fassung
  let whole = 0;
  const half = [[-8, -1], [0, 8]];
  for (const [a0, a1] of half) for (const [b0, b1] of half) {
    const box = { x0: (fort.cx + a0) * 16, z0: (fort.cz + b0) * 16, x1: (fort.cx + a1) * 16 + 15, z1: (fort.cz + b1) * 16 + 15 };
    await withLoaded(over, box, async () => {
      await wait(400);
      const many = count(over, { ...box, y0: -63, y1: 60 }, WALLS);
      whole += total(many);
      say(`Viertel ab ${box.x0} ${box.z0}: ${JSON.stringify(many)}, vorher erkundet: ${isSettled("overworld", Math.floor(box.x0 / 256), Math.floor(box.z0 / 256))}`);
    }, "probe");
  }
  ok(whole > 17000, `Von der Festung sind nur noch ${whole} Mauersteine da (17.528 waren es)`);
  // Die Ruine: Jemand kommt zurück
  const seen = [...spots("nether", { x0: 100, z0: -50, x1: 250, z1: 100 })][0], fresh = [...spots("nether", { x0: -700, z0: -50, x1: -550, z1: 100 })][0];
  const left = ({ x, z }) => withLoaded(nether, { x0: x - 32, z0: z - 32, x1: x + 31, z1: z + 31 }, () => total(count(nether, { x0: x - 18, z0: z - 18, x1: x + 18, z1: z + 18, y0: 5, y1: 122 }, SIGNS)), "probe");
  me.teleport({ x: seen.x + 100, y: 100, z: seen.z }, { dimension: nether });
  await wait(300);
  const kept = await left(seen);
  me.teleport({ x: fresh.x + 100, y: 100, z: fresh.z }, { dimension: nether });
  await wait(400);
  const gone = await left(fresh);
  say(`Ruine im erkundeten Nether ${seen.x} ${seen.z}: ${kept} Blöcke; im neuen ${fresh.x} ${fresh.z}: ${gone}`);
  ok(kept > 30, `Die Ruine im erkundeten Nether ist angetastet: ${kept}`);
  ok(!gone, `Die Ruine im neuen Nether steht noch: ${gone}`);
}, { seconds: 300 });
