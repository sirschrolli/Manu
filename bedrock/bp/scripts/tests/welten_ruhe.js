// Niemand schläft in den eigenen Welten; im Feenreich und in der Schattenwelt merkt sich das Bett trotzdem, wo man erwacht – auch nach dem Tod.
import { BlockPermutation, ItemStack } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { ask } from "../core/bus.js";
import { withLoaded } from "../world/load.js";

const OWN = "kingdomsatwar:";
probe("Schlaf in den eigenen Welten", async ({ ok, equal, player, wait }) => {
  for (const [name, keeps] of [["shadow_world", true], ["fae_realm", true], ["the_void", false]]) {
    // (wer gestorben ist, kann als simulierter Spieler nichts mehr antippen: jedes Mal ein neuer)
    const { me, act } = await player({ mode: "Survival" });
    await ask("travel", { player: me, to: OWN + name, at: { x: 700, y: 90, z: 700 } });
    if (!equal(me.dimension.id, OWN + name, `${name}: angekommen`)) continue;
    const { x, y, z } = me.location, bed = { x: Math.floor(x) + 2, y: Math.floor(y), z: Math.floor(z) }, d = me.dimension;
    await withLoaded(d, { x0: x - 16, z0: z - 16, x1: x + 16, z1: z + 16 }, async () => {
      for (let a = -1; a <= 1; a++) for (let c = -1; c <= 2; c++) d.setBlockType({ x: bed.x + a, y: bed.y - 1, z: bed.z + c }, "minecraft:stone"), d.setBlockType({ x: bed.x + a, y: bed.y, z: bed.z + c }, "minecraft:air");
      d.setBlockPermutation(bed, BlockPermutation.resolve("minecraft:bed", { direction: 0, head_piece_bit: false }));
      d.setBlockPermutation({ ...bed, z: bed.z + 1 }, BlockPermutation.resolve("minecraft:bed", { direction: 0, head_piece_bit: true }));
      me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("minecraft:stick"));
      await wait(5);
      await act("useOnBlock", 0, bed, "Up");
      await wait(20);
      ok(!me.isSleeping && d.getBlock(bed)?.typeId === "minecraft:bed", `${name}: liegt wach, das Bett steht noch`);
      const spawn = me.getSpawnPoint();
      equal(spawn?.dimension.id === d.id, keeps, `${name}: das Bett merkt sich den Ort (${spawn?.dimension.id} ${spawn?.x} ${spawn?.y} ${spawn?.z})`);
      if (!keeps) return;
      me.kill();
      for (let i = 0; i < 20 && !(me.isValid && me.getComponent("minecraft:health")?.currentValue > 0); i++) await wait(5);
      await wait(20);
      equal(me.dimension.id, d.id, `${name}: erwacht am Bett`);
      ok(Math.hypot(me.location.x - bed.x, me.location.z - bed.z) < 6, `${name}: erwacht bei ${me.location.x.toFixed(0)} ${me.location.y.toFixed(0)} ${me.location.z.toFixed(0)}, Bett ${bed.x} ${bed.y} ${bed.z}`);
    }, "probe");
  }
}, { seconds: 160 });
