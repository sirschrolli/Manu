// Kommt zu einer früheren Fassung in den Ordner „vorher“ (Zeile „import "./festwelt.js";“ ans Ende ihrer main.js, dazu die Datei vorher/muster mit
// „\[KAW\] FESTWELT ENDE“ und 300): Ein Spieler steht so, dass er nur ein Stück der Festung sieht, und im Nether in Sichtweite einer Portalruine. Weltsamen 7.
// Geprüft in bp/scripts/tests/lang/altfestung.js.
import { system, world } from "@minecraft/server";

const wait = n => system.waitTicks(n), say = text => console.warn(`[KAW] FESTWELT ${text}`);
/** Die Festung beginnt bei -2190 4242, die Ruine steht bei 164 28 */
const STAYS = [["overworld", -2330, 4242, 50], ["nether", 262, 40, 40]];
world.afterEvents.worldLoad.subscribe(() => system.run(async () => {
  try {
    world.getDimension("overworld").runCommand("gamerule domobspawning false");
    system.sendScriptEvent("kawprobe:spawn", JSON.stringify({ name: "Pionier", at: { x: 8, y: 200, z: 8 }, mode: "Creative" }));
    let me;
    for (let i = 0; i < 100 && !me; i++) {
      await wait(5);
      me = world.getAllPlayers()[0];
    }
    for (const [where, x, z, seconds] of STAYS) {
      me.teleport({ x, y: where === "nether" ? 100 : 200, z }, { dimension: world.getDimension(where) });
      await wait(seconds * 20);
      say(`war bei ${where} ${x},${z}`);
    }
    me.teleport({ x: 8, y: 200, z: 8 }, { dimension: world.getDimension("overworld") });
  } catch (error) {
    say(`${error} ${error.stack}`);
  }
  await wait(200);
  say("ENDE");
}));
