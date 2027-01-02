// Rüstung aus Drachenschuppen (DragonScaleArmorItem): Wer alle vier Teile derselben Art trägt, erhält die Kraft ihres Elements – still, solange er
// sie trägt. Feuer: Feuerresistenz · Eis: Schnelligkeit · Blitz: große Schnelligkeit · Natur: Regeneration · Erde: Resistenz · Wasser: Atem und Gunst
// des Meeres. Jedes Teil aus Eisschuppen schützt vor Frost.
import { world } from "@minecraft/server";
import { everyone } from "../../core/everyone.js";
import { onDamage } from "../../core/damage.js";
import { every } from "../../core/time.js";

const PIECE = /^kingdomsatwar:(fire|ice|lightning|nature|earth|water)_dragon_scale_(helmet|chestplate|leggings|boots)$/;
const SLOTS = ["Head", "Chest", "Legs", "Feet"];
const GIFTS = { fire: [["fire_resistance", 0]], ice: [["speed", 0]], lightning: [["speed", 1]], nature: [["regeneration", 0]], earth: [["resistance", 0]], water: [["water_breathing", 0], ["conduit_power", 0]] };
const LONG = 400, SOON = 100;

const pieces = player => {
  const worn = player.getComponent("minecraft:equippable");
  return worn ? SLOTS.map(slot => PIECE.exec(worn.getEquipment(slot)?.typeId ?? "")?.[1]) : [];
};
/** Die Art, deren vollständigen Satz der Spieler trägt (oder nichts). */
export function fullSet(player) {
  const [first, ...rest] = pieces(player);
  return first && rest.every(e => e === first) ? first : undefined;
}

const given = new Map();
export function refresh(player) {
  const element = fullSet(player), before = given.get(player.id);
  if (before && before !== element) {
    for (const [id, level] of GIFTS[before]) {
      const now = player.getEffect(id);
      if (now && now.duration <= LONG && now.amplifier === level) player.removeEffect(id);
    }
    given.delete(player.id);
  }
  if (!element) return;
  given.set(player.id, element);
  // (lang und selten erneuert: Regeneration heilte sonst bei jedem Auffrischen zusätzlich)
  for (const [id, level] of GIFTS[element]) {
    const now = player.getEffect(id);
    if (!now || now.amplifier < level || now.amplifier === level && now.duration < SOON) player.addEffect(id, LONG, { amplifier: level, showParticles: false });
  }
}
every(20, () => everyone().forEach(refresh), "Drachenschuppen");
world.afterEvents.playerLeave.subscribe(event => given.delete(event.playerId));

onDamage("Eisschuppen", 110, hit => {
  if (hit.cause === "freezing" && hit.target.typeId === "minecraft:player" && pieces(hit.target).includes("ice")) hit.cancel = true;
});
