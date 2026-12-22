// Dungeons bauen: von jeder Art die oberste Ebene. Wie lange dauert es, wie lang ist der längste Schritt?
import { world } from "@minecraft/server";
import { Ground } from "../dungeon/ground.js";
import { master, raise, roomsInOrder } from "../dungeon/floors.js";
import { DungeonRealm, DungeonShape } from "../dungeon/generated/plan.js";
import { planOf, planning } from "../dungeon/plans.js";
import { THEMES } from "../dungeon/theme.js";
import { cost, work } from "../dungeon/work.js";
import { withLoaded } from "../world/load.js";
import { probe } from "./lib/probe.js";

/** Ein Samen mit dieser Bauform. */
function seedOf(shape, from) {
  for (let seed = from; ; seed++) if (planOf(seed).shape === shape) return seed;
}

for (const theme of THEMES.slice(0, 3)) {
  probe(`Bau ${theme}`, async ({ ok }) => {
    const seed = seedOf(DungeonShape.TOWER, 1000 * (theme.number + 1)), index = 40;
    const t0 = Date.now();
    Object.assign(cost, { step: 0, name: "", tick: 0, ticks: 0, sum: 0 });
    await work("Plan", planning(seed + 7777777));
    console.warn(`[KAW] ${theme}: Plan in ${Date.now() - t0} ms, längster Schritt ${cost.step} ms`);
    const ground = new Ground(world.getDimension(theme.world)), plan = planOf(seed), corner = DungeonRealm.corner(index), size = plan.grid * 14;
    await withLoaded(ground.dimension, { x0: corner.x - 8, z0: corner.z - 8, x1: corner.x + size + 8, z1: corner.z + size + 8 }, async () => {
      const d = master(ground, { theme, index, seed }, 0), rooms = roomsInOrder(d), start = Date.now(), steps = {};
      Object.assign(cost, { step: 0, name: "", tick: 0, ticks: 0, sum: 0 });
      let chests = 0;
      for (const room of rooms) {
        const before = cost.step;
        const site = await work(`${room.kind}/${room.form}`, raise(ground, d, room));
        chests += site.chests.length;
        if (cost.step > before) steps[cost.name] = cost.step;
      }
      console.warn(`[KAW] ${theme} ${plan.shape} ${plan.grid}²: ${rooms.length} Räume in ${((Date.now() - start) / 1000).toFixed(1)} s, ${cost.ticks} Ticks mit ${(cost.sum / cost.ticks).toFixed(1)} ms im Mittel, längster ${cost.tick} ms; ${chests} Truhen; längste Schritte ${JSON.stringify(steps)}`);
      const boss = plan.lair(0), at = DungeonRealm.cellCenter(index, 0, boss.i0, boss.j0);
      ok(!ground.read(at.x, at.y - 1, at.z).isAir(), "Die Halle des Wächters hat keinen Boden");
      const l = ground.dimension.getLightLevel({ x: at.x, y: at.y + 1, z: at.z });
      console.warn(`[KAW] ${theme}: Licht in der Halle ${l}, Himmel ${ground.dimension.getSkyLightLevel({ x: at.x, y: at.y + 1, z: at.z })}`);
    }, "dungeon");
  }, { seconds: 120 });
}
