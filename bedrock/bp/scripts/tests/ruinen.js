// Der Räumer im Hintergrund: Kommt ein Spieler in die Nähe einer Portalruine, ist sie weg, bevor er da ist. Wo schon einer war, bleibt sie stehen.
import { BlockVolume, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { count } from "./lib/gelaende.js";
import { comingIn } from "../world/grid.js";
import { isNatural } from "../world/ground.js";
import { withLoaded } from "../world/load.js";
import { work } from "../world/pace.js";
import { placesNear } from "../world/places.js";
import { clear, makeWay, ruinIn, spots } from "../world/vanilla.js";

const RED = ["minecraft:netherrack", "minecraft:crying_obsidian"];
probe("Portalruinen", async ({ ok, equal, player, wait }) => {
  const dimension = world.getDimension("overworld"), list = [...spots("portal", { x0: -1500, z0: -1500, x1: 1500, z1: 1500 })].sort((a, b) => Math.hypot(a.x, a.z) - Math.hypot(b.x, b.z)).filter(s => Math.hypot(s.x, s.z) > 420);
  const [first, second] = list, { me } = await player({ mode: "Creative" });
  const red = ({ x, z }) => withLoaded(dimension, { x0: x - 32, z0: z - 32, x1: x + 31, z1: z + 31 }, () => Object.values(count(dimension, { x0: x - 28, z0: z - 28, x1: x + 28, z1: z + 28, y0: -64, y1: 160 }, RED)).reduce((a, b) => a + b, 0), "probe");
  equal([ruinIn("overworld", first.x - 5, first.z - 5, first.x + 5, first.z + 5), ruinIn("overworld", first.x + 60, first.z + 60, first.x + 90, first.z + 90), ruinIn("nether", first.x, first.z, first.x, first.z)], [true, false, false], "ruinIn");
  // er steht mit einem Schlag mitten darin: Dann gehört sie ihm
  me.teleport({ x: second.x + 0.5, y: 200, z: second.z + 0.5 });
  await wait(70);
  me.teleport({ x: second.x + 100.5, y: 200, z: second.z + 0.5 });
  await wait(100);
  ok((await red(second)) > 20, "Die Ruine, in der schon einer war, ist verschwunden");
  // er nähert sich nur
  me.teleport({ x: first.x + 110.5, y: 200, z: first.z + 0.5 });
  let left = 1;
  for (let i = 0; i < 12 && left; i++) {
    await wait(60);
    left = await red(first);
  }
  equal(left, 0, `Die Ruine bei ${first.x} ${first.z} ist weg, bevor er da ist (daneben: ${placesNear(dimension, first, 140, undefined, true).map(p => `${p.kind} ${p.entry.s} ${p.x} ${p.z}`).join(", ") || "nichts"}; Netherrack übrig)`);
  // wo der Bauhof bauen will, verschwindet sie vorher
  const third = list[2], box = { x0: third.x - 48, z0: third.z - 48, x1: third.x + 47, z1: third.z + 47 };
  await withLoaded(dimension, box, () => work(makeWay(dimension, box), "Probe"), "probe");
  equal(await red(third), 0, "Die Ruine ist weg, bevor der Bauhof baut (Netherrack übrig)");
  // hat der Weltgenerator an derselben Stelle etwas von uns gebaut, verliert es keinen Block
  const shared = await work((function* () {
    for (const spot of [...spots("portal", { x0: -9000, z0: -9000, x1: 9000, z1: 9000 })].sort((a, b) => Math.hypot(a.x, a.z) - Math.hypot(b.x, b.z)).slice(20)) {
      const one = (yield* comingIn(dimension, { x0: spot.x - 10, z0: spot.z - 10, x1: spot.x + 10, z1: spot.z + 10 })).find(found => found.natural);
      if (one) return { spot, one };
      yield;
    }
    return undefined;
  })(), "Probe");
  if (!ok(shared, "Keine Ruine, auf der ein Bauwerk steht")) return;
  const { spot, one: { kind, box: b } } = shared, both = { x0: Math.max(b.x0, spot.x - 24), z0: Math.max(b.z0, spot.z - 24), x1: Math.min(b.x1, spot.x + 24), z1: Math.min(b.z1, spot.z + 24) };
  const own = () => work((function* () {
    const out = new Map();
    for (let x = both.x0; x <= both.x1; x++) {
      for (const at of dimension.getBlocks(new BlockVolume({ x, y: -60, z: both.z0 }, { x, y: 200, z: both.z1 }), { excludeTypes: ["minecraft:air"] }, true).getBlockLocationIterator()) {
        const id = dimension.getBlock(at)?.typeId;
        if (id && !isNatural(id) && !/water|lava|magma/.test(id)) out.set(`${at.x} ${at.y} ${at.z}`, id);
      }
      yield;
    }
    return out;
  })(), "Probe");
  let before;
  await withLoaded(dimension, { x0: Math.min(b.x0, spot.x - 40), z0: Math.min(b.z0, spot.z - 40), x1: Math.max(b.x1, spot.x + 40), z1: Math.max(b.z1, spot.z + 40) }, async () => void (await wait(60), before = await own()), "probe");
  await clear(dimension, spot);
  await withLoaded(dimension, both, async () => {
    const now = await own(), lost = [...before].filter(([at, id]) => now.get(at) !== id);
    console.warn(`[KAW] MESS Ruine bei ${spot.x} ${spot.z} auf ${kind} ${JSON.stringify(b)}: ${before.size} Blöcke vorher, ${lost.length} verloren`);
    ok(before.size > 20 && !lost.length, `${kind} bei ${spot.x} ${spot.z} hat ${lost.length} von ${before.size} Blöcken verloren: ${lost.slice(0, 5).map(l => l.join(" ")).join("; ")}`);
  }, "probe");
}, { seconds: 320 });
