// Der Pionier (tools/bds.sh, Ordner „vorher“): Lebt eine Weile in einer Welt mit einer früheren Fassung des Addons. Er steht an ein paar Stellen herum – dort
// baut und merkt sich das Addon, was es eben tut – und lässt anderswo Land entstehen, ohne hinzugehen. Danach kommt die neue Fassung über dieselbe Welt.
import { system, world } from "@minecraft/server";

const wait = n => system.waitTicks(n), say = text => console.warn(`[KAW] PIONIER ${text}`), send = (id, data) => system.sendScriptEvent(id, JSON.stringify(data));
/** Wo er steht (und wie lange), und wo nur Land entsteht: Diese Gebiete kennt auch die Probe (tests/lang/altewelt.js) */
const STAYS = [[8, 8, 60], [900, -500, 60], [-1200, 700, 60]], LANDS = [[3072, 3072], [3584, 3072], [3072, 3584], [3584, 3584]];

world.afterEvents.worldLoad.subscribe(() => system.run(async () => {
  try {
    const dimension = world.getDimension("overworld"), manager = world.tickingAreaManager;
    dimension.runCommand("gamerule domobspawning false");
    send("kawprobe:spawn", { name: "Pionier", at: { x: 8, y: 200, z: 8 }, mode: "Creative" });
    let me;
    for (let i = 0; i < 100 && !me; i++) {
      await wait(5);
      me = world.getAllPlayers()[0];
    }
    for (const [x, z, seconds] of STAYS) {
      me.teleport({ x, y: 200, z });
      await wait(seconds * 20);
      say(`war bei ${x},${z}`);
    }
    for (const [x, z] of LANDS) {
      await manager.createTickingArea("land", { dimension, from: { x: x - 32, y: 0, z: z - 32 }, to: { x: x + 223, y: 0, z: z + 223 } });
      await wait(20);
      manager.removeTickingArea("land");
      await wait(20);
      say(`Land um ${x},${z} ist da`);
    }
  } catch (error) {
    say(`${error} ${error.stack}`);
  }
  await wait(120);
  say("ENDE");
}));
