// Pfeilfallen im Schlangentempel und im Tiefen Kerker: Wer in den Stolperdraht läuft, auf den schießen die Spender neben den beiden Haken (in Java dieselbe Schaltung: Der Haken gibt dem
// Stein, an dem er hängt, Strom, und der Spender darüber löst aus).
import { BlockVolume, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { empty, raise } from "../world/build.js";
import { SITES } from "../world/generated/sites.js";
import { withLoaded } from "../world/load.js";

probe("Pfeilfallen", async ({ ok, player, dimension, at: home, wait }) => {
  const { me } = await player({ mode: "Survival" }), place = { x: 2400, y: 130, z: 2400 };
  me.addEffect("resistance", 20000, { amplifier: 4, showParticles: false });
  for (const kind of ["serpent_temple", "deep_dungeon"]) {
    const [x0, y0, z0, x1, y1, z1] = SITES[kind].variants[0].box, low = { x: place.x + x0, y: place.y + y0, z: place.z + z0 }, high = { x: place.x + x1, y: place.y + y1, z: place.z + z1 };
    await withLoaded(dimension, { x0: low.x - 2, z0: low.z - 2, x1: high.x + 2, z1: high.z + 2 }, async () => {
      await raise(kind, { dimension, ...place, variant: 0, level: false });
      await wait(20);
      const wires = [];
      for (let y = low.y; y <= high.y; y += 32) {
        for (const at of dimension.getBlocks(new BlockVolume({ ...low, y }, { ...high, y: Math.min(high.y, y + 31) }), { includeTypes: ["minecraft:trip_wire"] }, true).getBlockLocationIterator()) wires.push(at);
      }
      ok(wires.length, `${kind}: kein Stolperdraht`);
      for (const at of wires) {
        const near = { location: { x: at.x + 0.5, y: at.y + 1, z: at.z + 0.5 }, maxDistance: 5 }, along = dimension.getBlock(at).permutation.getState("minecraft:connection_east") ? "x" : "z";
        const hooks = [-1, 1].map(side => dimension.getBlock({ ...at, [along]: at[along] + side }));
        for (const e of dimension.getEntities({ ...near, type: "minecraft:arrow" })) e.remove();
        // (er trifft oft schon im nächsten Tick und ist fort: Gezählt wird, wenn er losfliegt, nicht, ob er gerade zu sehen ist)
        let shots = 0, seen = 0, pulled = false;
        const watcher = world.afterEvents.entitySpawn.subscribe(({ entity }) => entity.typeId === "minecraft:arrow" && (!entity.isValid || Math.hypot(entity.location.x - at.x - 0.5, entity.location.y - at.y - 1, entity.location.z - at.z - 0.5) < 5) && shots++);
        me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
        for (let i = 0; i < 20 && !shots; i++) {
          await wait(2);
          pulled ||= hooks.some(hook => hook.permutation.getState("powered_bit"));
          seen = Math.max(seen, dimension.getEntities({ ...near, type: "minecraft:arrow" }).length);
        }
        world.afterEvents.entitySpawn.unsubscribe(watcher);
        const spot = [at.x - place.x, at.y - place.y, at.z - place.z], health = me.getComponent("minecraft:health").currentValue;
        console.warn(`[KAW] MESS ${kind} Draht bei ${spot}: Haken ${hooks.map(h => h.typeId.replace("minecraft:", ""))}, gezogen ${pulled}, ${shots} Pfeile (zu sehen ${seen}), Leben ${health}`);
        ok(pulled && shots, `${kind}: Falle bei ${spot} löst nicht aus (gezogen ${pulled}, ${shots} Pfeile)`);
        me.teleport({ x: home.x + 0.5, y: home.y, z: home.z + 0.5 });
        await wait(15);
      }
      await empty(dimension, low, high);
      for (const e of dimension.getEntities({ location: place, maxDistance: 120 })) if (e.typeId !== "minecraft:player") e.remove();
    }, "probe");
  }
}, { seconds: 200 });
