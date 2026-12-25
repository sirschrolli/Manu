// Der Räumer im Hintergrund: Kommt ein Spieler in die Nähe einer Portalruine, ist sie weg, bevor er da ist. Wo schon einer war, bleibt sie stehen.
import { world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { count } from "./lib/gelaende.js";
import { withLoaded } from "../world/load.js";
import { ruinIn, spots } from "../world/vanilla.js";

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
  equal(left, 0, "Die Ruine ist weg, bevor er da ist (Netherrack übrig)");
}, { seconds: 90 });
