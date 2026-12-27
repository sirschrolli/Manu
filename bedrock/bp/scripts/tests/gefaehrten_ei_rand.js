// Ein Drachenei ganz unten in der Welt, gleich über dem Grundgestein (Nachprüfung vom 27.12.2026): Es sucht ringsum nach Wärme, auch unter dem Boden der Welt. Das darf weder ihm noch den
// Eiern danach in der Liste das Brüten verderben.
import { BlockVolume } from "@minecraft/server";
import { brood, rememberEgg } from "../companions/dragon/egg.js";
import { probe } from "./lib/probe.js";

probe("Gefährten: Drachenei am Boden der Welt", async ({ equal, player, dimension, wait }) => {
  const { me } = await player(), { min } = dimension.heightRange, home = { ...me.location };
  const box = new BlockVolume({ x: -4, y: min, z: -4 }, { x: 4, y: min + 8, z: 4 }), room = new BlockVolume({ x: -3, y: min + 1, z: -3 }, { x: 3, y: min + 7, z: 3 });
  dimension.fillBlocks(box, "minecraft:stone");
  dimension.fillBlocks(room, "minecraft:air");
  me.teleport({ x: 0.5, y: min + 1, z: 2.5 });
  const eggs = {};
  for (const [name, x, y, kind, warm] of [["Feuer ganz unten", -2, min + 1, "fire", "magma"], ["Erde ganz unten", 0, min + 1, "earth", "stone"], ["Feuer weiter oben", 2, min + 5, "fire", "magma"]]) {
    dimension.setBlockType({ x, y, z: -2 }, `minecraft:${warm}`);
    const block = (eggs[name] = dimension.getBlock({ x, y, z: -1 }));
    if (y > min + 1) dimension.setBlockType({ x, y: y - 1, z: -1 }, "minecraft:stone");
    block.setType(`kingdomsatwar:${kind}_dragon_egg`);
    rememberEgg(block);
  }
  await wait(2);
  let error;
  try {
    brood(1e6);                                                               // (jedes reißt jetzt gewiss einmal)
  } catch (e) {
    error = `${e?.constructor?.name}: ${e?.message}`;
  }
  const cracks = Object.fromEntries(Object.entries(eggs).map(([name, block]) => [name, block.permutation.getState("kaw:hatch")]));
  console.warn("[KAW] Ei am Boden der Welt:", JSON.stringify(cracks), "Fehler:", error ?? "keiner");
  equal([cracks, error], [{ "Feuer ganz unten": 1, "Erde ganz unten": 1, "Feuer weiter oben": 1 }, undefined], "Risse nach einmal Brüten");
  for (const block of Object.values(eggs)) block.setType("minecraft:air");
  brood(0);                                                                   // (vergisst sie)
  dimension.fillBlocks(room, "minecraft:stone");
  me.teleport(home);
}, { seconds: 20 });
