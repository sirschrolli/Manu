// Was durch Wände zu sehen sein soll: Bedrock kennt keinen leuchtenden Umriss. Statt dessen schwebt an der Stelle ein Zeichen, das nur dieser
// Spieler sieht und das kein Block verdeckt – für Feinde (Echo der Lauscher, Seelenklang, Augenringe) und für Erze (Erzspürer).
//
//   markEntity(player, entity, 50, { color: 0x9cd8ff })       geht mit dem Wesen mit
//   markPlace(player, dimension, ort, 160, { color, glyph: "ore", size: 1.6 })
import { TextPrimitive, system, world } from "@minecraft/server";
import { GLYPHS } from "../data/magic.js";
import { rgb } from "../core/fx.js";
import { report } from "../core/time.js";
import { size as sizeOf } from "./lib.js";

/** Höchstens so viele Zeichen für alle zusammen (das Spiel erlaubt 1.000, andere Themen zeichnen auch). */
const MOST = 420;
/** „Spieler|Ziel“ -> { shape, until } */
const marks = new Map();

function sweep() {
  const now = system.currentTick;
  for (const [key, { until }] of marks) if (until <= now) marks.delete(key);
}
function put(key, player, dimension, at, ticks, { color = 0xffffff, glyph = "foe", size = 1 }, entity) {
  const old = marks.get(key), now = system.currentTick;
  try {
    if (old && old.until > now) {
      old.shape.timeLeft = ticks / 20;
      old.until = now + ticks;
      return true;
    }
    if (marks.size >= MOST) sweep();
    if (marks.size >= MOST) return false;
    const shape = new TextPrimitive(at, GLYPHS[glyph] ?? "\u25C6");
    shape.depthTest = false;
    shape.visibleTo = [player];
    shape.color = { ...rgb(color), alpha: 0.9 };
    shape.scale = size;
    shape.backgroundColorOverride = { red: 0, green: 0, blue: 0, alpha: 0 };
    shape.maximumRenderDistance = 64;
    shape.timeLeft = ticks / 20;
    if (entity) shape.attachedTo = entity;
    world.primitiveShapesManager.addText(shape, dimension);
    marks.set(key, { shape, until: now + ticks });
    return true;
  } catch (error) {
    report("Zeichen", error);
    return false;
  }
}

export const markEntity = (player, entity, ticks, look = {}) =>
  put(`${player.id}|${entity.id}`, player, entity.dimension, { x: 0, y: sizeOf(entity).h * 0.55, z: 0 }, ticks, look, entity);
export const markPlace = (player, dimension, at, ticks, look = {}) =>
  put(`${player.id}|${Math.floor(at.x)},${Math.floor(at.y)},${Math.floor(at.z)}`, player, dimension, at, ticks, { glyph: "ore", ...look });
/** Wie viele Zeichen gerade stehen (für die Proben). */
export const markCount = player => {
  sweep();
  return [...marks.keys()].filter(key => key.startsWith(`${player.id}|`)).length;
};
export function clearMarks(playerId) {
  for (const [key, { shape }] of marks) {
    if (!key.startsWith(`${playerId}|`)) continue;
    marks.delete(key);
    try {
      shape.remove();
    } catch {
      // schon erloschen
    }
  }
}
world.afterEvents.playerLeave.subscribe(({ playerId }) => clearMarks(playerId));
