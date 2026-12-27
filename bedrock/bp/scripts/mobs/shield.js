// Schilde: Wer einen hebt (duckt sich mit Schild in der Hand), kann ihn für eine Weile verlieren.
import { mountBelow } from "../core/riding.js";

/** Hebt er einen Schild, wenn er einen hat? Geduckt – und im Sattel von selbst: Dort hieße Ducken absteigen, und auch der von Minecraft geht in Bedrock beim Reiten hoch. */
export const raises = player => player.isSneaking || !!mountBelow(player);
/** Ist das ein Schild? Der von Minecraft und die vier der Waffenkammer, also auch der Stahl-Buckler (Java: alles mit BLOCKS_ATTACKS). */
export const isShield = id => /(shield|buckler)$/.test(id ?? "");
export const carries = (player, slot) => isShield(player.getComponent("minecraft:equippable")?.getEquipment(slot)?.typeId);
export const hasShield = victim => victim.typeId === "minecraft:player" && (carries(victim, "Offhand") || carries(victim, "Mainhand"));
export const blocking = victim => hasShield(victim) && raises(victim) && victim.getItemCooldown("shield") <= 0;

/** Macht jeden Schild unbrauchbar, ob gehoben oder nicht. */
export function disableShield(victim, seconds) {
  if (!victim.isValid || !hasShield(victim)) return false;
  victim.startItemCooldown("shield", Math.round(seconds * 20));
  victim.dimension.playSound("random.break", victim.location, { volume: 0.8, pitch: 0.9 });
  return true;
}
/** Bricht nur einen Schild, der gerade gehoben ist. */
export const breakShield = (victim, seconds) => blocking(victim) && disableShield(victim, seconds);
