// Schilde: Wer einen hebt (duckt sich mit Schild in der Hand), kann ihn für eine Weile verlieren.
export const carries = (player, slot) => /shield$/.test(player.getComponent("minecraft:equippable")?.getEquipment(slot)?.typeId ?? "");
export const hasShield = victim => victim.typeId === "minecraft:player" && (carries(victim, "Offhand") || carries(victim, "Mainhand"));
export const blocking = victim => hasShield(victim) && victim.isSneaking && victim.getItemCooldown("shield") <= 0;

/** Macht jeden Schild unbrauchbar, ob gehoben oder nicht. */
export function disableShield(victim, seconds) {
  if (!victim.isValid || !hasShield(victim)) return false;
  victim.startItemCooldown("shield", Math.round(seconds * 20));
  victim.dimension.playSound("random.break", victim.location, { volume: 0.8, pitch: 0.9 });
  return true;
}
/** Bricht nur einen Schild, der gerade gehoben ist. */
export const breakShield = (victim, seconds) => blocking(victim) && disableShield(victim, seconds);
