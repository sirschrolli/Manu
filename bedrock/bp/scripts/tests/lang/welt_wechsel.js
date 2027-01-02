// Was meldet das Spiel, wenn ein Wesen in eine andere Welt versetzt wird – und kennen es unsere Verzeichnisse danach noch? (kinds.js, creatures.js, war/fighter.js)
import { system, world } from "@minecraft/server";
import { creatures } from "../../companions/creatures.js";
import { all } from "../../core/kinds.js";
import { bodyOfMan, raise } from "../../war/army/men.js";
import { withLoaded } from "../../world/load.js";
import { stage } from "../lib/boss.js";
import { probe } from "../lib/probe.js";

const say = text => console.warn(`[KAW] WECHSEL ${text}`);
probe("Wesen wechselt die Welt", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), nether = world.getDimension("minecraft:nether"), watched = new Map(), start = system.currentTick, log = (what, id) => watched.has(id) && say(`Tick ${system.currentTick - start}: ${what} ${watched.get(id)}`);
  const subs = [["entityRemove", e => log("entityRemove", e.removedEntityId)], ["entityLoad", e => log("entityLoad", e.entity.id)], ["entitySpawn", e => log(`entitySpawn (${e.cause})`, e.entity.id)]].map(([name, fn]) => [name, world.afterEvents[name].subscribe(fn)]);
  try {
    await withLoaded(nether, { x0: 384, z0: 384, x1: 416, z1: 416 }, async () => {
      const there = (await stage(nether, { x: 400, y: 60, z: 400, size: 12 })).at;
      const goose = dimension.spawnEntity("kingdomsatwar:goose", { x: at.x + 3, y: at.y, z: at.z + 3 }), { me: man } = raise(me, "swordsman", dimension, { x: at.x - 3, y: at.y, z: at.z + 3 });
      await wait(20);
      const soldier = bodyOfMan(man)?.entity, known = () => `Gans im Takt ${all("kingdomsatwar:goose").some(e => e.id === goose.id)}, Merkzettel ${[...creatures()].some(s => s.id === goose.id)}; Soldat ${!!bodyOfMan(man)}`;
      if (!ok(soldier, "ein Soldat")) return;
      watched.set(goose.id, "Gans"), watched.set(soldier.id, "Soldat");
      say(`vorher: ${known()}`);
      goose.teleport(there, { dimension: nether });
      soldier.teleport({ ...there, x: there.x + 2 }, { dimension: nether });
      for (const t of [1, 2, 5, 20, 60]) await system.waitTicks(t), say(`Tick ${system.currentTick - start}: ${known()}, gültig ${goose.isValid} ${soldier.isValid}, dort ${goose.isValid && goose.dimension.id}`);
      ok(all("kingdomsatwar:goose").some(e => e.id === goose.id), "Die Gans hat drüben noch ihren Verstand");
      ok(bodyOfMan(man), "Der Soldat hat drüben noch seinen Verstand");
      for (const e of [goose, soldier]) if (e.isValid) e.remove();
    }, "probe");
  } finally {
    for (const [name, sub] of subs) world.afterEvents[name].unsubscribe(sub);
  }
}, { seconds: 90 });
