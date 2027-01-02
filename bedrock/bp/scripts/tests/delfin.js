// Ein gefütterter Delfin führt zum nächsten Bauwerk am Meeresgrund (world/dolphin.js).
import { probe } from "./lib/probe.js";
import { flat } from "../core/vec.js";
import { withLoaded } from "../world/load.js";
import { lead } from "../world/dolphin.js";

probe("Delfin", async ({ ok, player, dimension, wait }) => {
  const sea = dimension.calculateClosestBiomeFromSeed({ x: 0, y: 40, z: 0 }, "minecraft:deep_ocean", { boundingSize: { x: 6000, y: 128, z: 6000 } });
  if (!ok(!!sea, "kein tiefer Ozean in der Nähe")) return;
  const { me } = await player();
  await withLoaded(dimension, { x0: sea.x - 80, z0: sea.z - 80, x1: sea.x + 80, z1: sea.z + 80 }, async () => {
    me.teleport({ x: sea.x, y: 64, z: sea.z }, { dimension });
    await wait(20);
    const dolphin = dimension.spawnEntity("minecraft:dolphin", { x: sea.x, y: 60, z: sea.z }), from = { ...dolphin.location };
    const goal = await lead(dolphin, me);
    if (!ok(!!goal, "findet kein Ziel")) return;
    const start = flat(from, goal);
    for (let i = 0; i < 14 && dolphin.isValid; i++) {
      await wait(20);
      if (dolphin.isValid) me.teleport({ x: dolphin.location.x, y: 63, z: dolphin.location.z }, { dimension });
    }
    ok(dolphin.isValid, "Delfin ist verschwunden");
    const near = dolphin.isValid ? start - flat(dolphin.location, goal) : 0;
    console.warn(`[KAW] MESS Delfin: Ziel ${goal.kind} in ${Math.round(start)} Blöcken, nach vierzehn Sekunden ${Math.round(near)} näher`);
    ok(near > 30 || start - near < 20, `kommt nur ${Math.round(near)} Blöcke voran`);
    if (dolphin.isValid) dolphin.remove();
  }, "delfin");
}, { seconds: 90 });
