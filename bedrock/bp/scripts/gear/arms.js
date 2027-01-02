// Von außen gesehen hebt das Spiel die Arme nur für seine eigenen Waffen: Es fragt, ob jemand „bow“, „crossbow“ oder „shield“ hält. Wer unsere trägt, bekommt
// die Haltung von hier, als Bewegung auf dem Spieler (rp/animations/arme): Bogen spannen, Armbrust laden und anlegen, zum Wurf ausholen, zaubern, Schild heben.
//
// Die Bewegung läuft die ganze Zeit, solange er das Stück in der Hand hat, und tut nichts, bis er es benutzt – das rechnet jedes Gerät selbst, also ohne
// Verzug, und nie in der eigenen Sicht (variable.is_first_person). Alle paar Sekunden geht sie noch einmal hinaus, für alle, die gerade dazukommen.
import { world } from "@minecraft/server";
import { guard } from "../core/time.js";
import { whileWorn } from "./armor.js";
import { short } from "./lib.js";

const MAIN = {
  // (Wurf- und Frostspeer trägt man wie einen Speer: Der Arm schwingt beim Gehen nicht mit und folgt dem Blick)
  star_bow: "bow", rime_bow: "bow", meteor_crossbow: "crossbow", javelin: "spear", frost_spear: "spear", storm_trident: "raise", draconium_warhammer: "raise",
  steel_buckler: "guard_right", dragon_shield: "guard_right", tower_shield: "guard_right", mirror_shield: "guard_right",
};
const main = name => MAIN[name] ?? (name?.startsWith("aetherit_staff") ? "cast" : undefined);
const off = name => (main(name) === "guard_right" ? "guard_left" : undefined);

/** Spieler -> { right, left }: welche Haltung gerade bereitliegt. */
const poses = new Map();
export const poseOf = player => poses.get(player.id) ?? {};
function play(player, clip, side) {
  player.playAnimation(`animation.kaw.arms.${clip}`, { controller: `kaw_arm_${side}`, blendOutTime: 0.1 });
  poses.set(player.id, { ...poseOf(player), [side]: clip });
}
for (const [side, slot, clip] of [["right", "main", main], ["left", "off", off]]) {
  whileWorn("Arme", 60, own => !!clip(own[slot]), (player, own) => play(player, clip(own[slot]), side), player => play(player, "none", side));
}
/** Eine Geste des rechten Arms, solange man etwas tut, das kein Gerät von selbst weiß: Die Schriftrolle liest man mit gehobener Hand. */
export const gesture = (player, clip) => play(player, clip, "right");
/** Die Geste endet – außer er hat inzwischen etwas anderes bereit. */
export const lower = (player, clip) => void (player.isValid && poseOf(player).right === clip && play(player, "none", "right"));
/** Gleich beim Greifen und beim Ausholen, nicht erst nach drei Sekunden. */
const now = (player, name) => main(name) && play(player, main(name), "right");
world.afterEvents.playerHotbarSelectedSlotChange.subscribe(guard("Arme", ({ player, itemStack }) => now(player, short(itemStack?.typeId))));
world.afterEvents.itemStartUse.subscribe(guard("Arme", ({ source, itemStack }) => now(source, short(itemStack?.typeId))));
world.afterEvents.playerLeave.subscribe(({ playerId }) => poses.delete(playerId));
