// Die weiße Fahne: Wer ein weißes Banner in einer Hand hält, kommt zum Verhandeln – den lassen die Krieger der Reiche in Ruhe. Welche Farbe ein Banner hat,
// verrät in Bedrock nur ein Befehl; darum wird zweimal in der Sekunde nachgesehen, und nur bei dem, der eines trägt.
import { everyone } from "../../core/everyone.js";
import { every } from "../../core/time.js";

const WHITE = 15, flags = new Set();
const holds = (player, slot, place) => player.getComponent("minecraft:equippable")?.getEquipment(slot)?.typeId === "minecraft:banner"
  && player.runCommand(`testfor @s[hasitem={item=minecraft:banner,data=${WHITE},location=${place}}]`).successCount > 0;
export function look(player) {
  const up = holds(player, "Mainhand", "slot.weapon.mainhand") || holds(player, "Offhand", "slot.weapon.offhand");
  if (up) flags.add(player.id);
  else flags.delete(player.id);
  return up;
}
every(10, () => {
  for (const player of everyone()) if (player.isValid) look(player);
}, "Weiße Fahne");
export const whiteFlag = playerId => flags.has(playerId);
