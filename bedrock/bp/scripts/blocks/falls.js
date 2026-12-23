// Asche, Geröll und Sand der Mod rutschen nach wie Sand: Fehlt der Boden, fällt der Block Stück für Stück, immer schneller, bis er liegt.
import { system } from "@minecraft/server";
import { block } from "../core/components.js";
import { particle, sound } from "../core/fx.js";
import { report } from "../core/time.js";
import { next, yields } from "./ground.js";

/** Wer gerade fällt (damit ihn kein zweiter Anstoß noch einmal wirft). */
const falling = new Set();
const keyOf = b => `${b.dimension.id} ${b.x} ${b.y} ${b.z}`;
/** Fällt er da hinein? (Eine liegende Schicht zerdrückt er, auf ihr liegen bleibt er nicht.) */
const gives = b => !!b && b.typeId !== "minecraft:snow_layer" && yields(b);

function step(b, speed) {
  try {
    const below = next(b, "Down");
    if (!gives(below)) {
      if (speed > 0) sound(b.dimension, "use.sand", b.center(), { volume: 0.7, pitch: 0.8 });
      // was auf ihm lag, rutscht nach
      const above = next(b, "Up");
      if (above) start(above);
      return;
    }
    const { permutation } = b, wet = b.isWaterlogged;
    b.setType(wet ? "minecraft:water" : "minecraft:air");
    below.setPermutation(permutation);
    const above = next(b, "Up");
    if (above) start(above);
    system.runTimeout(() => step(below, speed + 1), speed < 3 ? 2 : 1);
  } catch (error) {
    if (!/unloaded|LocationInUnloaded|boundar/i.test(String(error))) report("Fallender Block", error);
  }
}

const FALLS = /^kingdomsatwar:(ash_block|rubble|abyssal_sand|shadow_sand|drift_sand)$/;
function start(b) {
  const key = keyOf(b);
  if (!FALLS.test(b.typeId) || falling.has(key) || !gives(next(b, "Down"))) return;
  falling.add(key);
  system.runTimeout(() => {
    falling.delete(key);
    try {
      if (!b.isValid || !FALLS.test(b.typeId)) return;
      particle(b.dimension, "block", { ...b.center(), y: b.y }, { block: b.typeId, count: 4, spread: 0.3 });
      step(b, 0);
    } catch (error) {
      if (!/unloaded|LocationInUnloaded/i.test(String(error))) report("Fallender Block", error);
    }
  }, 2);
}

block("kingdomsatwar:falls", {
  onPlace: ({ block: b }) => start(b),
  onNeighborChanged: ({ block: b }) => start(b),
});
