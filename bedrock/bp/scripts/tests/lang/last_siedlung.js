// Was bekommt ein Gerät zu tun, wenn jemand in seiner Siedlung steht (sechzehn Leute arbeiten, der Baumeister baut ein Haus), in einem Dorf oder im Hof einer
// Burg der Reiche – am Tag und in der Nacht? Aufrufe, neu zu zeichnende Würfel, Wesen in Bewegung.   TESTS=last_siedlung … 700
import { world } from "@minecraft/server";
import { phase, say } from "../lib/phase.js";
import { probe } from "../lib/probe.js";
import { workingTown } from "../lib/siedlung.js";
import { skipStart } from "../../story/start.js";
import { withLoaded } from "../../world/load.js";
import { PEOPLED } from "../../world/places.js";
import { nearest, realize } from "../../world/plan.js";

probe("last_siedlung", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ name: "Bürgermeister", mode: "Creative" });
  skipStart();
  const end = await workingTown(me, dimension, at, wait);
  for (const [name, seconds, where, time] of [["SIEDLUNG TAG", 60, { x: at.x + 2, y: at.y + 1, z: at.z - 4 }, 2500], ["SIEDLUNG NACHT", 30, { x: at.x + 2, y: at.y + 1, z: at.z - 4 }, 15500]]) {
    world.setTimeOfDay(time);
    me.teleport(where, { facingLocation: at });
    await wait(200);
    await phase(name, seconds, me, wait);
  }
  await end();
  ok(true, "gemessen");
}, { seconds: 300 });

for (const [kind, name] of [["village_timber", "DORF"], ["realm_castle", "BURG"]]) {
  probe(`last_${name}`, async ({ ok, player, dimension, wait }) => {
    const { me } = await player({ name: `Gast ${name}`, mode: "Creative" });
    world.setTimeOfDay(2500);
    const goal = await nearest(kind, dimension, me.location), place = goal && (await realize(goal));
    if (!ok(place?.standing, `${kind} steht nicht`)) return;
    await withLoaded(dimension, { x0: place.box.x0 - 16, z0: place.box.z0 - 16, x1: place.box.x1 + 16, z1: place.box.z1 + 16 }, async () => {
      const top = (x, z) => dimension.getTopmostBlock({ x, z })?.y ?? place.y;
      me.teleport({ x: place.x + 0.5, y: Math.max(place.y, top(place.x, place.z)) + 1, z: place.z + 0.5 });
      for (let i = 0; i < 80 && place.entry.s !== PEOPLED; i++) await wait(5);
      await wait(200);
      const folk = dimension.getEntities({ location: me.location, maxDistance: 80, excludeTypes: ["minecraft:player", "minecraft:item"] }), kinds = new Map();
      for (const e of folk) kinds.set(e.typeId, (kinds.get(e.typeId) ?? 0) + 1);
      say(`${name} bei ${place.x} ${place.y} ${place.z}: ${folk.length} Wesen: ${[...kinds].sort((a, b) => b[1] - a[1]).map(([id, n]) => `${n} ${id.replace(/^.*:/, "")}`).join(", ")}`);
      const things = new Map();
      for (const e of dimension.getEntities({ location: me.location, maxDistance: 90, type: "minecraft:item" })) {
        const id = e.getComponent("minecraft:item")?.itemStack.typeId.replace(/^\w+:/, "");
        things.set(id, (things.get(id) ?? 0) + 1);
      }
      const lie = [...things.values()].reduce((a, b) => a + b, 0);
      say(`${name}: ${lie} Gegenstände am Boden: ${[...things].sort((a, b) => b[1] - a[1]).slice(0, 12).map(([id, n]) => `${n} ${id}`).join(", ")}`);
      ok(lie < 40, `${lie} Gegenstände liegen herum`);
      for (const [when, time] of [["TAG", 3500], ["NACHT", 15500]]) {
        world.setTimeOfDay(time);
        await wait(300);
        await phase(`${name} ${when}`, 40, me, wait);
      }
    }, "town_probe");
  }, { seconds: 260 });
}
