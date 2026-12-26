// Spiegelbilder: Jedes trägt die Rüstung des Spielers, den es spiegelt, und führt einen Gegenstand aus seinem Inventar – in der anderen Hand, und
// sein Name steht in Spiegelschrift. Alles sind nur Abschriften: Beim Zerspringen fällt nichts davon („minecraft:equipment“ in bp/entities/dungeon.patch.json).
// Seine Gestalt ist eine schlichte Figur (rp/entity/mirror_image.entity.json) – die Haut eines Spielers bekommt in Bedrock kein anderes Wesen zu sehen.
import { EquipmentSlot } from "@minecraft/server";
import { later } from "../../core/time.js";
import { weaponDamage } from "../../hero/powers.js";

const WORN = [EquipmentSlot.Head, EquipmentSlot.Chest, EquipmentSlot.Legs, EquipmentSlot.Feet];
const SLOTS = { Head: "slot.armor.head", Chest: "slot.armor.chest", Legs: "slot.armor.legs", Feet: "slot.armor.feet", Mainhand: "slot.weapon.mainhand" };
/** Womit es kämpft: Davon hängt ab, wie es die Arme hält (Eigenschaft kingdomsatwar:weapon) und ob es schießt. */
export const WEAPON = { MELEE: 0, BOW: 1, CROSSBOW: 2, TRIDENT: 3 };
/** So hart trifft sein Pfeil (Grundschaden zwei, mal dem Tempo von 1,6, aufgerundet) und sein geworfener Dreizack. */
const ARROW = 4, TRIDENT = 8;

export const weaponOf = item => (/crossbow$/.test(item?.typeId) ? WEAPON.CROSSBOW : /(^|[:_])bow$/.test(item?.typeId) ? WEAPON.BOW : /trident$/.test(item?.typeId) ? WEAPON.TRIDENT : WEAPON.MELEE);

/** Ein Name in Spiegelschrift. */
export const mirrorWriting = name => [...name].reverse().join("");

function wear(image, slot, item) {
  const equippable = image.getComponent("minecraft:equippable");
  if (equippable) return void equippable.setEquipment(slot, item);
  // (das Spiegelbild hat diese Schnittstelle heute nicht, auf dem Server gemessen: Der Befehl bringt Art und Haltbarkeit, Verzauberungen und Farbe fehlen)
  const damage = item?.getComponent("minecraft:durability")?.damage ?? 0;
  image.runCommand(`replaceitem entity @s ${SLOTS[slot]} 0 ${item?.typeId ?? "air"} 1 ${damage}`);
}

/** Zieht einem Spiegelbild die Rüstung des Spielers an und gibt ihm diesen einen Gegenstand in die Hand (ohne: leere Hände). */
export function dress(image, player, item) {
  const worn = player.getComponent("minecraft:equippable");
  for (const slot of WORN) wear(image, slot, worn.getEquipment(slot)?.clone());
  let held = item?.clone();
  if (held) held.amount = 1;
  wear(image, EquipmentSlot.Mainhand, held);
  const kind = weaponOf(held);
  image.setProperty("kingdomsatwar:weapon", kind);
  image.setDynamicProperty(HELD, held?.typeId);
  image.setDynamicProperty("kaw:schaden", kind === WEAPON.MELEE ? weaponDamage(held) : kind === WEAPON.TRIDENT ? TRIDENT : ARROW);
  // (ein Verbündeter vom Ring der Spiegelbilder weiß schon, wie er kämpft: hero/worn_effects.js)
  if (!image.getDynamicProperty("kaw:owner")) image.triggerEvent(FIGHTS[kind]);
}
/** So viel Leben wie der Spieler, den es spiegelt, mindestens zwanzig – und wie jeder Feind mit der Härte der Mod das Doppelte (in Java legt sie es beim Betreten der Welt darauf). */
export function enliven(image, player) {
  const want = 2 * Math.max(20, Math.round(player.getComponent("minecraft:health").effectiveMax));
  later(4, () => {
    if (!image.isValid) return;
    image.removeEffect("health_boost");
    const life = image.getComponent("minecraft:health"), steps = Math.ceil((want - life.defaultValue) / 4);
    if (steps > 0) image.addEffect("health_boost", 2e7, { amplifier: Math.min(255, steps - 1), showParticles: false });
    later(1, () => image.isValid && life.setCurrentValue(Math.min(life.effectiveMax, want)), "Leben eines Spiegelbilds");
  }, "Leben eines Spiegelbilds");
}
const HELD = "kaw:fuehrt", FIGHTS = { [WEAPON.MELEE]: "kaw:foe", [WEAPON.BOW]: "kaw:foe_bow", [WEAPON.CROSSBOW]: "kaw:foe_bow", [WEAPON.TRIDENT]: "kaw:foe_trident" };
/** Die Kennung dessen, was es führt – undefined: leere Hände. */
export const heldBy = image => image.getDynamicProperty(HELD);
