// Piraten (Java: entity/pirate): Sie halten zusammen – sieht einer einen Feind, kommen alle in seiner Nähe. Ihr Kapitän trägt einen Namen und hetzt die ganze
// Mannschaft auf den ersten, den er entdeckt. Ergeben würde sich keiner. Bucht und Schiff mit ihren Schätzen stellt world/ in die Welt.
import { emit } from "../../core/bus.js";
import { alive, nearestPlayer } from "../../core/combat.js";
import { everyone } from "../../core/everyone.js";
import { all, kind } from "../../core/kinds.js";
import { clear } from "../../core/ray.js";
import { book } from "../../core/store.js";
import { t, tell } from "../../core/text.js";
import { guard } from "../../core/time.js";
import { pick } from "../../core/vec.js";
import { world } from "@minecraft/server";
import { placeAt } from "../../world/places.js";

const PIRATE = "kingdomsatwar:pirate", CAPTAIN = "kingdomsatwar:pirate_captain", CALL = 28;
/** Namensschilder kann das Spiel nicht übersetzen. */
const NAMES = ["Kapitän Rotbart", "Kapitän Einauge", "Kapitän Haifischzahn", "Kapitän Pulverfass", "Kapitän Salzbart", "Kapitän Kielholer", "Kapitän Krummsäbel", "Kapitän Galgenstrick"];
const christen = captain => {
  if (!captain.nameTag) captain.nameTag = pick(NAMES);
};
const shout = (captain, key) => {
  const line = t("pirate.kingdomsatwar.shout", { text: captain.nameTag || "Kapitän" }, t(`pirate.kingdomsatwar.shout.${key}.${Math.floor(Math.random() * 3)}`));
  for (const player of everyone()) if (player.dimension.id === captain.dimension.id && Math.hypot(player.location.x - captain.location.x, player.location.z - captain.location.z) < CALL) tell(player, "§6", line);
};
const shouted = new Set();
kind(CAPTAIN, {
  every: 10,
  spawn: christen,
  load: christen,
  tick(captain) {
    if (shouted.has(captain.id)) return;
    const player = nearestPlayer(captain.dimension, captain.location, 20);
    if (!player || ["Creative", "Spectator"].includes(player.getGameMode()) || !clear(captain.dimension, captain.getHeadLocation(), player.getHeadLocation())) return;
    shouted.add(captain.id);
    if (shouted.size > 100) shouted.clear();
    shout(captain, "spotted");
    rally(captain, player);
  },
  die: captain => shout(captain, "death"),
});
/** Hetzt die Mannschaft auf jemanden: Ein Hieb, der nicht wehtut, macht jeden zornig – ihr Ziel wählt das Spiel danach selbst. */
export function rally(captain, player) {
  for (const mate of all(PIRATE)) {
    if (mate.dimension.id !== captain.dimension.id || !alive(mate) || Math.hypot(mate.location.x - captain.location.x, mate.location.y - captain.location.y, mate.location.z - captain.location.z) > CALL) continue;
    mate.applyDamage(0.01, { cause: "entityAttack", damagingEntity: player });
  }
}
// Der vergrabene Schatz: Den Fortschritt bekommt wie in Java, wer ihn als Erster öffnet – die Truhe gibt es nur einmal, gleich wer die Karte hatte
const plundered = book("kaw:treasure_isles", () => ({}));
/** `place`: die Insel. Gibt zurück, ob er der Erste war. */
export function plunder(player, place) {
  if (place?.kind !== "treasure_isle" || plundered.data[place.id] || player.getGameMode() === "Spectator") return false;
  plundered.data[place.id] = 1;
  plundered.touch();
  emit("feat", { player, id: "adventure/pirate_treasure" });
  return true;
}
world.afterEvents.playerInteractWithBlock.subscribe(guard("Piratenschatz", ({ player, block }) => {
  if (/chest|barrel/.test(block.typeId)) plunder(player, placeAt(player.dimension, block.location));
}));
