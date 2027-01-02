// Leuchten durch Wände: In Java umrandet das Spiel ein Wesen, in Bedrock schwebt dafür ein Zeichen über ihm – durch alles hindurch und nur für
// den, der es sehen soll.
import { TextPrimitive, world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { color } from "./light.js";

/** Spieler|Wesen -> Zeichen */
const shown = new Map();
const height = entity => {
  try {
    return entity.getAABB().extent.y * 2;
  } catch {
    return 1.8;
  }
};

/** Zeigt `player` für `ticks`, wo `entity` ist. Ein neues Zeichen verlängert das alte. */
export function reveal(player, entity, ticks, tint = 0xFFD24A) {
  if (!alive(entity)) return;
  const key = `${player.id}|${entity.id}`, old = shown.get(key);
  if (old?.timeLeft > 0) {
    old.timeLeft = Math.max(old.timeLeft, ticks / 20);
    return;
  }
  const mark = new TextPrimitive({ x: 0, y: height(entity) + 0.45, z: 0, dimension: entity.dimension }, "◆");
  mark.attachedTo = entity;
  mark.visibleTo = [player];
  mark.depthTest = false;
  mark.scale = 1.2;
  mark.timeLeft = ticks / 20;
  mark.color = { ...color(tint), alpha: 1 };
  mark.backgroundColorOverride = { red: 0, green: 0, blue: 0, alpha: 0 };
  mark.maximumRenderDistance = 96;
  world.primitiveShapesManager.addText(mark);
  shown.set(key, mark);
  if (shown.size > 300) for (const [k, m] of shown) if (!(m.timeLeft > 0)) shown.delete(k);
}
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => {
  for (const [key, mark] of shown) {
    if (!key.endsWith(`|${removedEntityId}`)) continue;
    mark.remove();
    shown.delete(key);
  }
});
/** Zeigt er das gerade (für Proben)? */
export const revealed = (player, entity) => (shown.get(`${player.id}|${entity.id}`)?.timeLeft ?? 0) > 0;
