// Kommt zu einer früheren Fassung in den Ordner „vorher“ (Zeile „import "./festwelt.js";“ ans Ende ihrer main.js, dazu die Datei vorher/muster mit
// „\[KAW\] FESTWELT ENDE“ und 300): Ein Spieler steht so, dass er nur ein Stück einer Festung sieht, und im Nether in Sichtweite einer Portalruine. In einer zweiten Festung hat
// jemand das Endportal entzündet und schläft daneben. Weltsamen 7. Geprüft in bp/scripts/tests/lang/altfestung.js.
import { BlockPermutation, BlockVolume, system, world } from "@minecraft/server";

const wait = n => system.waitTicks(n), say = text => console.warn(`[KAW] FESTWELT ${text}`);
/** Die erste Festung beginnt bei -2190 4242, die Ruine steht bei 164 28, die zweite Festung beginnt bei 2322 5106 */
const STAYS = [["overworld", -2330, 4242, 50], ["nether", 262, 40, 40]], LIT = { cx: 145, cz: 319, r: 4 };
const WALLS = ["stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks", "infested_stone_bricks", "end_portal_frame"].map(id => `minecraft:${id}`);
/** Entzündet das Portal der zweiten Festung und stellt ein Bett dazu; merkt sich, was dort steht */
async function settle(dimension) {
  const box = { x0: (LIT.cx - LIT.r) * 16, z0: (LIT.cz - LIT.r) * 16, x1: (LIT.cx + LIT.r) * 16 + 15, z1: (LIT.cz + LIT.r) * 16 + 15 };
  await world.tickingAreaManager.createTickingArea("fest", { dimension, from: { x: box.x0, y: 0, z: box.z0 }, to: { x: box.x1, y: 0, z: box.z1 } });
  await wait(400);
  let stones = 0;
  const frames = [];
  for (let x = box.x0; x <= box.x1; x += 16) for (let z = box.z0; z <= box.z1; z += 16) for (let y = -63; y < 60; y += 32) {
    for (const at of dimension.getBlocks(new BlockVolume({ x, y, z }, { x: x + 15, y: y + 31, z: z + 15 }), { includeTypes: WALLS }, true).getBlockLocationIterator()) {
      stones++;
      if (dimension.getBlock(at).typeId.endsWith("frame")) frames.push(at);
    }
  }
  say(`zweite Festung: ${stones} Mauersteine, ${frames.length} Rahmen bei ${JSON.stringify(frames[0])}`);
  if (frames.length !== 12) return;
  for (const at of frames) dimension.getBlock(at).setPermutation(dimension.getBlock(at).permutation.withState("end_portal_eye_bit", true));
  const [x0, z0, x1, z1] = [Math.min(...frames.map(f => f.x)), Math.min(...frames.map(f => f.z)), Math.max(...frames.map(f => f.x)), Math.max(...frames.map(f => f.z))], { y } = frames[0];
  dimension.fillBlocks(new BlockVolume({ x: x0 + 1, y, z: z0 + 1 }, { x: x1 - 1, y, z: z1 - 1 }), "minecraft:end_portal");
  dimension.setBlockPermutation({ x: x0, y: y + 2, z: z0 }, BlockPermutation.resolve("minecraft:bed"));
  await wait(40);
  world.setDynamicProperty("kawprobe:festung", JSON.stringify({ ...box, stones, y, x: x0 + 2, z: z0 + 2 }));
  world.tickingAreaManager.removeTickingArea("fest");
}
world.afterEvents.worldLoad.subscribe(() => system.run(async () => {
  try {
    const over = world.getDimension("overworld");
    over.runCommand("gamerule domobspawning false");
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
    me.teleport({ x: 8, y: 200, z: 8 }, { dimension: over });
    await settle(over);
  } catch (error) {
    say(`${error} ${error.stack}`);
  }
  await wait(200);
  say("ENDE");
}));
