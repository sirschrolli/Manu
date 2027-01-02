// Niemand fällt ins Bodenlose: Wer irgendwo hingerät, wo noch gar kein Land ist (viel zu schnell geflogen, hingezaubert), sinkt sanft, bis der Boden da ist –
// oder steht am nächsten sicheren Platz.
import { world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { ask } from "../core/bus.js";
import { isFirm } from "../world/ground.js";
import { withLoaded } from "../world/load.js";
import { REALMS } from "../worlds/realms.js";
import { settled } from "../worlds/settle.js";

probe("Rand der eigenen Welten", async ({ ok, player, wait }) => {
  for (const realm of REALMS) {
    const { me } = await player({ mode: "Survival" });
    await ask("travel", { player: me, to: realm.id, at: { x: 2200, y: 90, z: -2200 } });
    const far = { x: 3600.5, y: (realm.sea ?? realm.home ?? 100) + 45, z: -2200.5 };
    ok(!settled(realm, far.x, far.z), `${realm.name}: dort ist noch kein Land`);
    me.teleport(far, { dimension: world.getDimension(realm.id) });
    let lowest = far.y, ticks = 0;
    for (; ticks < 900; ticks += 5) {
      await wait(5);
      lowest = Math.min(lowest, me.location.y);
      if (settled(realm, me.location.x, me.location.z) && (me.isOnGround || me.isInWater) && ticks > 40) break;
    }
    const { x, y, z } = me.location, life = me.getComponent("minecraft:health").currentValue;
    await withLoaded(me.dimension, { x0: x - 8, z0: z - 8, x1: x + 8, z1: z + 8 }, () => {
      const under = me.dimension.getBlock({ x, y: y - 0.5, z });
      console.warn(`[KAW] ${realm.name}: nach ${(ticks / 20).toFixed(1)} s bei ${x.toFixed(0)} ${y.toFixed(0)} ${z.toFixed(0)} auf ${under?.typeId}, tiefster Punkt ${lowest.toFixed(0)}, Leben ${life}`);
      ok((isFirm(under) || under?.isLiquid) && life > 0 && me.dimension.id === realm.id, `${realm.name}: steht auf ${under?.typeId} (${x.toFixed(0)} ${y.toFixed(0)} ${z.toFixed(0)}), Leben ${life}`);
    }, "probe");
  }
}, { seconds: 330 });
