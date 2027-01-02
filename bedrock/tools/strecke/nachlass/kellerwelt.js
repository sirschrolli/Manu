// Zwei Tiefe Kerker, denen in 1.0.4 alles unter der Erde fehlt, weil dort unten eine Üppige Höhle liegt (für tests/lang/kelleralt.js, SAMEN=4711). Läuft in 1.0.4 mit, an deren main.js
// angehängt, wie streifen.js: Ihr Land entsteht, und ihre Anker melden sich, als wäre jemand dort gewesen.
//   VORHER/muster: „\[KAW\] KELLERWELT ENDE“ und „300“
import { system, world } from "@minecraft/server";

const PLACES = [[1120, -208], [1152, -672]], WIDE = 48;
const say = text => console.warn(`[KAW] KELLERWELT ${text}`);
world.afterEvents.worldLoad.subscribe(() => system.run(async () => {
  const dimension = world.getDimension("overworld"), manager = world.tickingAreaManager;
  await system.waitTicks(100);
  for (const [i, [x, z]] of PLACES.entries()) {
    try {
      await manager.createTickingArea(`keller_${i}`, { dimension, from: { x: x - WIDE, y: 0, z: z - WIDE }, to: { x: x + WIDE, y: 0, z: z + WIDE } });
      await system.waitTicks(500);
      const rock = [25, 30, 35].map(y => dimension.getBlock({ x, y, z })?.typeId);
      say(`${x},${z}: unten ${rock}`);
      manager.removeTickingArea(`keller_${i}`);
    } catch (error) {
      say(`${error}`);
    }
    await system.waitTicks(20);
  }
  await system.waitTicks(200);
  say("ENDE");
}));
