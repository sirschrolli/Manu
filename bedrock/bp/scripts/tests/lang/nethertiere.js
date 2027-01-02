// Wer erscheint im Nether von selbst? Zählt je Landschaft anderthalb Minuten lang jedes Wesen, das der Server setzt (und nimmt es gleich wieder fort, damit Platz
// für das nächste ist). Zum Vergleich mit und ohne die Zwillingslandschaften laufen lassen (nach build.py bp/biomes/mc_hell.json … löschen), derselbe Samen.
import { system, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { written } from "../../core/lands.js";
import { withLoaded } from "../../world/load.js";

const say = text => console.warn(`[KAW] MESS ${text}`), LANDS = ["hell", "crimson_forest", "warped_forest", "soulsand_valley", "basalt_deltas"], TIME = 90;
/** Eine Stelle mitten in dieser Landschaft: ringsum auf 48 Blöcke dieselbe */
async function middle(nether, land, wait) {
  const here = (x, z) => {
    const at = nether.calculateClosestBiomeFromSeed({ x, y: 64, z }, `minecraft:${land}`, { boundingSize: { x: 128, y: 128, z: 128 } });
    return at && Math.hypot(at.x - x, at.z - z) < 6;
  };
  for (let r = 2; r < 40; r++) {
    for (let i = -r; i <= r; i++) for (let j = -r; j <= r; j++) {
      if (Math.max(Math.abs(i), Math.abs(j)) !== r) continue;
      const x = i * 48, z = j * 48;
      if ([[0, 0], [48, 0], [-48, 0], [0, 48], [0, -48], [34, 34], [-34, -34], [34, -34], [-34, 34]].every(([a, b]) => here(x + a, z + b))) return { x, z };
    }
    await wait(1);
  }
  return undefined;
}
probe("Nethertiere", async ({ ok, player, wait }) => {
  const nether = world.getDimension("nether"), { me } = await player({ mode: "Creative" }), rule = world.gameRules.doMobSpawning;
  let many;
  const watch = world.afterEvents.entitySpawn.subscribe(({ entity, cause }) => {
    if (!many || cause !== "Spawned" || !entity.isValid || entity.dimension.id !== nether.id || !entity.typeId.startsWith("minecraft:") || entity.typeId === "minecraft:item") return;
    const id = entity.typeId.replace("minecraft:", "");
    many[id] = (many[id] ?? 0) + 1;
    entity.remove();
  });
  try {
    for (const land of LANDS) {
      const at = await middle(nether, land, wait);
      if (!ok(at, `${land}: keine Stelle gefunden`)) continue;
      const { x, z } = at;
      await withLoaded(nether, { x0: x - 56, z0: z - 56, x1: x + 55, z1: z + 55 }, async () => {
        for (let a = -1; a <= 1; a++) for (let b = -1; b <= 1; b++) for (let y = 63; y < 67; y++) nether.setBlockType({ x: x + a, y, z: z + b }, y === 63 ? "minecraft:glass" : "minecraft:air");
        me.teleport({ x: x + 0.5, y: 64, z: z + 0.5 }, { dimension: nether });
        await wait(60);
        world.gameRules.doMobSpawning = true;
        many = {};
        await system.waitTicks(TIME * 20);
        const got = many;
        many = undefined;
        world.gameRules.doMobSpawning = false;
        for (const entity of nether.getEntities({ location: { x, y: 64, z }, maxDistance: 120 })) if (entity.typeId !== "minecraft:player") entity.remove();
        say(`TIERE ${land} (${written(nether, { x, y: 64, z })}) bei ${x} ${z}: ${JSON.stringify(Object.fromEntries(Object.entries(got).sort((a, b) => b[1] - a[1])))}`);
        ok(Object.values(got).reduce((a, b) => a + b, 0) > 3, `${land}: niemand erscheint`);
      }, "probe");
    }
  } finally {
    world.afterEvents.entitySpawn.unsubscribe(watch);
    world.gameRules.doMobSpawning = rule;
  }
}, { seconds: 800 });
