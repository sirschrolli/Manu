// Schrift, die über jemandem oder über einem Ort schwebt: „Fehlt: 40 Holz“ über dem Baumeister, „Feierabend“ gibt es nicht – nur, was der
// Spieler wissen muss. Jede Schrift hat einen Namen; dieselbe noch einmal zu rufen, verlängert sie nur.
import { TextPrimitive, system, world } from "@minecraft/server";
import { join } from "../core/text.js";

const signs = new Map();
const CLEAR = { red: 0, green: 0, blue: 0, alpha: 0 };

function remove(name) {
  const sign = signs.get(name);
  if (!sign) return;
  signs.delete(name);
  for (const shape of sign.shapes) {
    try {
      world.primitiveShapesManager.removeText(shape);
    } catch {
      // mit der Welt oder dem Wesen verschwunden
    }
  }
}

/**
 * Lässt `text` für `ticks` über einem Wesen (`over`: Entity) oder Ort (`over`: { dimension, at }) schweben; `high`: wie weit darüber. `picture`: ein Bildzeichen, das groß
 * über der Zeile steht (wie in Java das Brot über dem Hungrigen). `players`: nur diese sehen es; `color`: { red, green, blue, alpha } der Schrift; `bare`: ohne dunklen Grund.
 */
export function sign(name, over, text, { ticks = 100, high = 2.35, distance = 40, scale = 0.8, picture, players, color, bare = false } = {}) {
  const spoken = JSON.stringify([text, picture, color]), old = signs.get(name), at = over.id ? undefined : { ...over.at };
  if (old && old.spoken === spoken && old.over === (over.id ?? undefined) && move(old, at, high, scale)) {
    old.until = system.currentTick + ticks;
    return;
  }
  remove(name);
  const shapes = [];
  try {
    const entity = over.id ? over : undefined, dimension = entity ? entity.dimension : over.dimension;
    for (const [words, y, size, clear] of [[join(text), high, scale, bare], picture && [picture, high + scale * 0.5, scale * 1.5, true]].filter(Boolean)) {
      const shape = new TextPrimitive(entity ? { x: 0, y, z: 0 } : { x: at.x, y: at.y + y, z: at.z }, words);
      if (entity) shape.attachedTo = entity;
      if (players) shape.visibleTo = players;
      if (color) shape.color = color;
      if (clear) shape.backgroundColorOverride = CLEAR;
      shape.maximumRenderDistance = distance;
      shape.scale = size;
      shape.depthTest = false;
      world.primitiveShapesManager.addText(shape, dimension);
      shapes.push(shape);
    }
  } catch {
    // nicht geladen
  }
  if (shapes.length) signs.set(name, { shapes, spoken, at, scale, over: over.id ?? undefined, until: system.currentTick + ticks });
}
/** Dieselbe Schrift an einem anderen Ort oder in einer anderen Größe: Sie rückt dorthin, statt zu verschwinden und neu zu kommen. false: Sie ist nicht mehr da. */
function move(old, at, high, scale) {
  const { shapes } = old, heights = [high, high + scale * 0.5];
  try {
    if (at && ["x", "y", "z"].some(axis => at[axis] !== old.at[axis]) || at && scale !== old.scale) shapes.forEach((shape, i) => shape.setLocation({ x: at.x, y: at.y + heights[i], z: at.z }));
    // (kleine Unterschiede sieht niemand: Jede Änderung geht als Paket hinaus)
    if (Math.abs(scale / old.scale - 1) > 0.04) shapes.forEach((shape, i) => (shape.scale = i ? scale * 1.5 : scale)), old.scale = scale;
    old.at = at;
    return true;
  } catch {
    return false;
  }
}
export const unsign = name => remove(name);
export const signed = name => signs.has(name);

system.runInterval(() => {
  for (const [name, sign] of signs) if (system.currentTick > sign.until) remove(name);
}, 20);
world.afterEvents.entityRemove.subscribe(event => {
  for (const [name, sign] of signs) if (sign.over === event.removedEntityId) remove(name);
});
