// Liegen in frisch erzeugter Landschaft Gegenstände herum? Fällt beim Erzeugen eine Pflanze ab (kein Halt, falscher Grund), bleibt sie als Gegenstand liegen,
// im Wasser wippt sie ohne Ende – und jedes Gerät in der Nähe muss sie zeichnen und bewegen.   TESTS=liegt_natur … 300
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { withLoaded } from "../../world/load.js";

const BIOMES = ["minecraft:beach", "minecraft:ocean", "minecraft:deep_ocean", "minecraft:lukewarm_ocean", "minecraft:cold_ocean", "minecraft:river", "minecraft:plains", "minecraft:forest", "minecraft:swampland",
  "minecraft:taiga", "minecraft:jungle", "minecraft:savanna", "kingdomsatwar:coral_coast", "kingdomsatwar:storm_coast", "kingdomsatwar:royal_meadows", "kingdomsatwar:mist_moor", "kingdomsatwar:primeval_forest", "kingdomsatwar:rock_gorges",
  "kingdomsatwar:ash_fields", "kingdomsatwar:frost_peaks", "kingdomsatwar:dragon_graveyard", "kingdomsatwar:wisteria_vale", "minecraft:roofed_forest", "minecraft:meadow", "minecraft:mesa"];
const short = id => id.replace(/^\w+:/, "");
probe("liegt in der Natur", async ({ ok, dimension, wait }) => {
  dimension.runCommand("gamerule domobspawning false");
  let most = 0;
  for (const biome of BIOMES) {
    const at = dimension.calculateClosestBiomeFromSeed({ x: 700, y: 64, z: 700 }, biome, { boundingSize: { x: 6000, y: 128, z: 6000 } });
    if (!at) {
      console.warn(`[KAW] MESS ${short(biome)}: nicht in der Nähe`);
      continue;
    }
    const x = Math.floor(at.x / 16) * 16 - 40, z = Math.floor(at.z / 16) * 16 - 40, born = new Map();
    const heard = world.afterEvents.entitySpawn.subscribe(({ entity, cause }) => {
      if (!entity.isValid || entity.typeId !== "minecraft:item") return;
      const what = `${short(entity.getComponent("minecraft:item")?.itemStack.typeId ?? "?")} (${cause})`;
      born.set(what, (born.get(what) ?? 0) + 1);
    });
    await withLoaded(dimension, { x0: x, z0: z, x1: x + 95, z1: z + 95 }, async () => {
      const counts = async () => {
        const kinds = new Map();
        for (const e of dimension.getEntities({ type: "minecraft:item" })) {
          const p = e.location;
          if (p.x < x || p.x > x + 96 || p.z < z || p.z > z + 96) continue;
          const wet = dimension.getBlock(p)?.typeId === "minecraft:water" ? "~" : "", id = wet + short(e.getComponent("minecraft:item")?.itemStack.typeId ?? "?");
          kinds.set(id, (kinds.get(id) ?? 0) + 1);
        }
        return kinds;
      };
      await wait(40);
      const early = [...(await counts()).values()].reduce((a, b) => a + b, 0);
      await wait(200);
      const kinds = await counts(), all = [...kinds.values()].reduce((a, b) => a + b, 0);
      most = Math.max(most, all);
      console.warn(`[KAW] MESS ${short(biome)} bei ${x} ${z}: nach 2 s ${early}, nach 12 s ${all} auf 96 × 96 – ${[...kinds].sort((a, b) => b[1] - a[1]).slice(0, 12).map(([k, n]) => `${n} ${k}`).join(", ")}; gemeldet: ${[...born].sort((a, b) => b[1] - a[1]).slice(0, 6).map(([k, n]) => `${n} ${k}`).join(", ")}`);
    }, "probe");
    world.afterEvents.entitySpawn.unsubscribe(heard);
  }
  ok(most < 30, `bis zu ${most} Gegenstände auf 36 Chunks`);
}, { seconds: 460 });
