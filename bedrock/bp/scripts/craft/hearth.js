// Die drei Kochstellen selbst: welcher Block welche ist, ihr Feuer (es brennt eine halbe Minute, solange gekocht wird länger) und was man davon sieht und hört.
// Gekocht wird in kitchen.js (die Gerichte mit Rezept) und home.js (die einfache Küche). Regeln: Java kitchen/KitchenStationBlock.
import { particle, sound } from "../core/fx.js";
import { stat } from "../core/stats.js";
import { every } from "../core/time.js";
import { rand } from "../core/vec.js";
import { busy } from "./play.js";
import { front, loaded, setState } from "./station.js";

/** Block -> Kochstelle, wie die Gerichte sie nennen */
export const STATIONS = { kitchen_stove: "stove", bake_oven: "oven", cutting_board: "board" };
export const stationOf = block => STATIONS[block?.typeId.slice(14)];
/** Wie viel gnädiger die Minispiele durch Kochkunst werden (Talentbaum). */
export const ease = player => 1 + stat(player, "cooking_leeway");

/** Kochstellen, die brennen: Ort -> bis wann (Ticks) */
const fires = new Map();
const placeKey = (dimension, at) => `${dimension.id}|${at.x},${at.y},${at.z}`;
const BURN = 600;
let clock = 0;

export function kindle(block) {
  if (block.permutation.getState("kaw:lit") === undefined || block.typeId === "kingdomsatwar:cutting_board") return;
  if (!block.permutation.getState("kaw:lit")) {
    setState(block, "kaw:lit", true);
    sound(block.dimension, "FIRECHARGE_USE", block.center(), { volume: 0.5, pitch: 1.3 });
  }
  fires.set(placeKey(block.dimension, block.location), { dimension: block.dimension.id, at: block.location, type: block.typeId, until: clock + BURN });
}

/** Was man sieht: Flamme in der Feuertür, Dampf aus dem Topf, Rauch aus dem Kamin. */
function burn(fire, block) {
  const at = block.bottomCenter(), f = front(block), side = { x: -f.z, z: f.x }, dimension = block.dimension;
  if (Math.random() < 0.2) sound(dimension, "block.furnace.lit", at, { volume: 0.8 });
  if (fire.type.endsWith("stove")) {
    particle(dimension, "small_flame", { x: at.x + f.x * 0.53 + side.x * rand(-0.15, 0.15), y: at.y + 0.25, z: at.z + f.z * 0.53 + side.z * rand(-0.15, 0.15) });
    particle(dimension, "white_smoke", { x: at.x - f.x * 0.22 + side.x * 0.22 + rand(-0.1, 0.1), y: at.y + 1.22, z: at.z - f.z * 0.22 + side.z * 0.22 + rand(-0.1, 0.1) }, { motion: { x: 0, y: 0.02, z: 0 } });
  } else {
    particle(dimension, "flame", { x: at.x + f.x * 0.4 + side.x * rand(-0.12, 0.12), y: at.y + 0.33, z: at.z + f.z * 0.4 + side.z * rand(-0.12, 0.12) });
    particle(dimension, "smoke", { x: at.x - f.x * 0.2 + side.x * 0.2, y: at.y + 1.3, z: at.z - f.z * 0.2 + side.z * 0.2 }, { motion: { x: 0, y: 0.04, z: 0 } });
  }
}
every(10, () => {
  clock += 10;
  for (const [key, fire] of fires) {
    const block = loaded(fire.dimension, fire.at);
    if (!block) continue;
    if (block.typeId !== fire.type) fires.delete(key);
    else if (clock >= fire.until && !busy(block.dimension, fire.at)) {
      fires.delete(key);
      setState(block, "kaw:lit", false);
    } else burn(fire, block);
  }
}, "Kochfeuer");
/** Nur nach dem Laden der Welt nötig: Ein Feuer, von dem keiner mehr weiß, geht aus. */
export function forgotten(block) {
  if (block.permutation.getState("kaw:lit") && !fires.has(placeKey(block.dimension, block.location))) setState(block, "kaw:lit", false);
}

/** Das Feuer flammt auf, das Messer klopft: Es geht los. */
export const starts = (dimension, at, name) => sound(dimension, name === "board" ? "dig.wood" : name === "oven" ? "block.furnace.lit" : "FIRECHARGE_USE", at, { volume: 0.6, pitch: 1.1 });
/** Fertig: Klang und Rauch über der Kochstelle; ab köstlich funkelt es. Gibt den Ort darüber zurück. */
export function served(dimension, at, name, quality = 0) {
  const above = { x: at.x + 0.5, y: at.y + 1.1, z: at.z + 0.5 };
  sound(dimension, name === "board" ? "block.itemframe.add_item" : "block.furnace.lit", above, { volume: 0.8, pitch: 1.2 });
  particle(dimension, "white_smoke", above, { count: 6, spread: { x: 0.2, y: 0.1, z: 0.2 }, speed: 0.01 });
  if (quality >= 2) {
    particle(dimension, "happy_villager", { ...above, y: above.y + 0.1 }, { count: 8 + quality * 4, spread: { x: 0.35, y: 0.2, z: 0.35 } });
    sound(dimension, "random.levelup", above, { volume: 0.4, pitch: 1.4 });
  }
  return above;
}
