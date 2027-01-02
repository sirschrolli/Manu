// Der Räumer im Nether: Kommt ein Spieler in die Nähe einer Portalruine, ist sie weg, bevor er da ist. Wo schon einer war, bleibt sie stehen.
import { BlockVolume, ItemStack, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { count } from "./lib/gelaende.js";
import { withLoaded } from "../world/load.js";
import { raze, search, survey } from "../world/oldworld.js";
import { work } from "../world/pace.js";
import { makeWay, spots } from "../world/vanilla.js";

const SIGNS = ["obsidian", "crying_obsidian", "gold_block", "polished_blackstone_bricks", "cracked_polished_blackstone_bricks", "polished_blackstone_brick_stairs", "polished_blackstone_brick_slab", "chest", "iron_chain"].map(id => `minecraft:${id}`);
probe("Portalruinen im Nether", async ({ ok, equal, player, wait }) => {
  const nether = world.getDimension("nether"), list = [...spots("nether", { x0: -1500, z0: -1500, x1: 1500, z1: 1500 })].sort((a, b) => Math.hypot(a.x, a.z) - Math.hypot(b.x, b.z)).filter(s => Math.hypot(s.x, s.z) > 300);
  const [first, second, third] = list, { me } = await player({ mode: "Creative" });
  const left = ({ x, z }) => withLoaded(nether, { x0: x - 32, z0: z - 32, x1: x + 31, z1: z + 31 }, () => Object.values(count(nether, { x0: x - 18, z0: z - 18, x1: x + 18, z1: z + 18, y0: 5, y1: 122 }, SIGNS)).reduce((a, b) => a + b, 0), "probe");
  // er steht mit einem Schlag mitten darin: Dann gehört sie ihm
  me.teleport({ x: second.x + 0.5, y: 100, z: second.z + 0.5 }, { dimension: nether });
  await wait(80);
  me.teleport({ x: second.x + 100.5, y: 100, z: second.z + 0.5 }, { dimension: nether });
  await wait(100);
  ok((await left(second)) > 15, "Die Ruine, in der schon einer war, ist verschwunden");
  // er nähert sich nur
  me.teleport({ x: first.x + 110.5, y: 100, z: first.z + 0.5 }, { dimension: nether });
  let rest = 1;
  for (let i = 0; i < 14 && rest; i++) {
    await wait(60);
    rest = await left(first);
  }
  equal(rest, 0, `Die Ruine bei ${first.x} ${first.z} ist weg, bevor er da ist (übrig)`);
  // wo der Bauhof bauen will, verschwindet sie vorher
  const box = { x0: third.x - 48, z0: third.z - 48, x1: third.x + 47, z1: third.z + 47 };
  ok((await left(third)) > 15, `Bei ${third.x} ${third.z} steht keine Ruine`);
  await withLoaded(nether, box, () => work(makeWay(nether, box), "Probe"), "probe");
  equal(await left(third), 0, "Die Ruine ist weg, bevor der Bauhof baut (übrig)");
  // die, in der schon einer war, nimmt der Spielleiter auf Wunsch fort
  const found = await search(nether, { x: second.x + 8, z: second.z + 8 }, 60);
  equal(found.map(one => one.kind), ["portal"], "„Standard-Bauwerke in der Nähe“ im Nether");
  if (!found[0]) return;
  // (in ihre Truhe hat jemand etwas gelegt: Die bleibt)
  await withLoaded(nether, { x0: second.x - 32, z0: second.z - 32, x1: second.x + 31, z1: second.z + 31 }, () => {
    for (const at of nether.getBlocks(new BlockVolume({ x: second.x - 18, y: 5, z: second.z - 18 }, { x: second.x + 18, y: 122, z: second.z + 18 }), { includeTypes: ["minecraft:chest"] }, true).getBlockLocationIterator()) {
      nether.getBlock(at).getComponent("minecraft:inventory").container.setItem(0, new ItemStack("minecraft:stick"));
    }
  }, "probe");
  ok((await raze(nether, await survey(nether, found[0]))) > 0, "Abgetragen wurde nichts");
  equal(await left(second), 1, "Abgetragen (übrig ist nur die Truhe)");
}, { seconds: 240 });
