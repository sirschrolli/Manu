// Wie viel Rüstung ein Wesen am Leib trägt. Das Spiel sagt es den Scripts nicht, darum steht hier, was die Teile wert sind.
import { GEAR } from "../data/gear.js";

const SLOTS = ["Head", "Chest", "Legs", "Feet"];
/** Rüstungen von Minecraft: Helm, Brustpanzer, Beinschutz, Stiefel. */
const VANILLA = { leather: [1, 3, 2, 1], golden: [2, 5, 3, 1], copper: [2, 4, 3, 1], chainmail: [2, 5, 4, 1], iron: [2, 6, 5, 2], turtle: [2], diamond: [3, 8, 6, 3], netherite: [3, 8, 6, 3] };

/** Rüstungspunkte eines Gegenstands. */
export function armorOf(id, slot = 0) {
  if (id.startsWith("kingdomsatwar:")) return GEAR[id.slice(14)]?.armor ?? 0;
  return VANILLA[id.slice(10).split("_")[0]]?.[slot] ?? 0;
}

/** Alle Rüstungspunkte (jeder hält 4 % ab, höchstens 80 %). */
export function armorPoints(entity) {
  const worn = entity.getComponent("minecraft:equippable");
  if (!worn) return 0;
  return SLOTS.reduce((sum, slot, i) => sum + armorOf(worn.getEquipment(slot)?.typeId ?? "minecraft:", i), 0);
}

/** Welcher Anteil eines Hiebs durch die Rüstung kommt. Der Schaden in `onDamage` ist schon damit gerechnet. */
export const armorLets = points => 1 - Math.min(0.8, points * 0.04);
