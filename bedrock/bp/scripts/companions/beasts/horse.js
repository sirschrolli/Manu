// Pferde und ihre Harnische (Java: Bardings). Zähmen, Satteln und Reiten macht das Spiel selbst; unsere Rossharnische nimmt es aber nicht von allein an:
// Wer einem zahmen Pferd einen hinhält, legt ihn ihm an. Er liegt dann im Rüstungsplatz des Pferdes – sein Schutz zählt, und im Fenster des Pferdes
// (geduckt antippen) kann man ihn wieder herausnehmen. Zu sehen ist er über dem Fell (tools/kaw/entity_table.py: own_armor).
import { hand as handTo } from "../../core/coins.js";
import { sound } from "../../core/fx.js";
import { kind } from "../../core/kinds.js";
import { later } from "../../core/time.js";
import { horseBreed } from "../breeds.js";
import { touch } from "../touch.js";
import { isYoung } from "../pets.js";

const HORSE = "minecraft:horse", SLOT = 1;

/**
 * Die Rasse macht den Unterschied (Java: FarmHorse.applyBreedBuild): Kaltblüter sind schwer und langsam, Falben flink, Ponys gemächlich. Nummer aus horseBreed -> Tempo.
 * (Leben und Sprungkraft lost das Spiel bei der Geburt aus, daran kann ein Script nichts ändern.)
 */
export const BREED_PACE = { 6: 0.84, 7: 1.05, 8: 0.9 };
const GAIT = "kaw:gait";
/** Wer eben zur Welt kam, bekommt das Tempo seiner Rasse, für immer. Pferde aus älteren Welten bleiben, wie ihr Herr sie kennt. */
export function breedPace(horse) {
  const legs = horse.getComponent("minecraft:movement"), share = BREED_PACE[horseBreed(horse)];
  if (!legs || !share || horse.getDynamicProperty(GAIT)) return;
  const goal = legs.currentValue * share;
  legs.setCurrentValue(goal);
  horse.setDynamicProperty(GAIT, goal);
}
kind(HORSE, {
  // (sein Fell bekommt es erst einen Augenblick nach dem Erscheinen)
  spawn: (horse, cause) => (cause === "Spawned" || cause === "Born") && later(3, () => horse.isValid && breedPace(horse), "Pferderasse"),
  load(horse) {
    const goal = horse.getDynamicProperty(GAIT), legs = goal && horse.getComponent("minecraft:movement");
    if (legs && Math.abs(legs.currentValue - goal) > 1e-3) legs.setCurrentValue(goal);
  },
});

/** Der Klang beim Anlegen. */
export const BARDINGS = { "kingdomsatwar:chain_barding": "armor.equip_chain", "kingdomsatwar:steel_barding": "armor.equip_iron", "kingdomsatwar:mithril_barding": "armor.equip_diamond" };

/** Legt den Harnisch in der Hand an; den alten bekommt der Spieler zurück. */
export function harness(horse, player) {
  const hand = player.getComponent("minecraft:equippable")?.getEquipmentSlot("Mainhand"), item = hand?.getItem(), pack = horse.getComponent("minecraft:inventory")?.container;
  if (!BARDINGS[item?.typeId] || !pack || pack.size <= SLOT) return false;
  const old = pack.getItem(SLOT);
  pack.setItem(SLOT, item);
  if (player.getGameMode() !== "Creative") hand.setItem(old);
  else if (old) handTo(player, old);
  sound(horse.dimension, BARDINGS[item.typeId], horse.location, { volume: 1 });
  return true;
}
touch(HORSE, [{
  name: "barding", when: ({ entity, item }) => !!BARDINGS[item?.typeId] && entity.hasComponent("minecraft:is_tamed") && !isYoung(entity),
  run: ({ entity, player }) => harness(entity, player),
}]);
