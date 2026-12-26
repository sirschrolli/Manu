// Schrift, die über jemandem oder über einem Ort schwebt: „Fehlt: 40 Holz“ über dem Baumeister, „Feierabend“ gibt es nicht – nur, was der
// Spieler wissen muss. Jede Schrift hat einen Namen; dieselbe noch einmal zu rufen, verlängert sie nur.
import { TextPrimitive, system, world } from "@minecraft/server";
import { join } from "../core/text.js";

const signs = new Map();

function remove(name) {
  const sign = signs.get(name);
  if (!sign) return;
  signs.delete(name);
  try {
    world.primitiveShapesManager.removeText(sign.shape);
  } catch {
    // mit der Welt oder dem Wesen verschwunden
  }
}

/** Lässt `text` für `ticks` über einem Wesen (`over`: Entity) oder Ort (`over`: { dimension, at }) schweben; `high`: wie weit darüber. */
export function sign(name, over, text, { ticks = 100, high = 2.35, distance = 40, scale = 0.8 } = {}) {
  const spoken = JSON.stringify(text), old = signs.get(name);
  if (old && old.spoken === spoken && old.over === (over.id ?? undefined)) {
    old.until = system.currentTick + ticks;
    return;
  }
  remove(name);
  try {
    const entity = over.id ? over : undefined, dimension = entity ? entity.dimension : over.dimension;
    const shape = new TextPrimitive(entity ? { x: 0, y: high, z: 0 } : { x: over.at.x, y: over.at.y + high, z: over.at.z }, join(text));
    if (entity) shape.attachedTo = entity;
    shape.maximumRenderDistance = distance;
    shape.scale = scale;
    shape.depthTest = false;
    world.primitiveShapesManager.addText(shape, dimension);
    signs.set(name, { shape, spoken, over: over.id ?? undefined, until: system.currentTick + ticks });
  } catch {
    // nicht geladen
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
