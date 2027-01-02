// Der Tiefe Kerker unter dem Hungerturm: Wer eine neue Ebene betritt, sieht ihren Namen groß im Bild, darunter, wie tief er ist. Auf den Treppen dazwischen
// bleibt die alte Ebene gemerkt; erst wer den Kerker verlässt, sieht beim Wiederkommen alles von vorn.
import { world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { t, title } from "../core/text.js";
import { every } from "../core/time.js";
import { placeOf } from "../world/places.js";

/** Boden jeder Ebene unter dem des Turms, und so hoch reichen ihre Räume. */
const FLOOR = [-14, -23, -32, -41], HEADROOM = 6;
/** Auf welcher Ebene man so tief steht (−1: im Turm, auf einer Treppe). */
export const level = down => FLOOR.findIndex(floor => down >= floor && down < floor + HEADROOM);
/** Spieler -> { id (Kerker), level } */
const last = new Map();
/** Sagt die Ebene an, wenn sie neu ist; gibt sie zurück. */
export function look(player, place) {
  if (place?.kind !== "deep_dungeon") return void last.delete(player.id);
  const now = level(Math.floor(player.location.y + 0.1) - place.y), before = last.get(player.id);
  if (now < 0 || (before?.id === place.id && before.level === now)) return now;
  last.set(player.id, { id: place.id, level: now });
  title(player, { rawtext: [{ text: "§6" }, t(`dungeon.kingdomsatwar.deep_dungeon.level.${now}`)] }, { rawtext: [{ text: "§7" }, t(`dungeon.kingdomsatwar.deep_dungeon.depth.${now}`)] }, { fadeIn: 10, stay: 50, fadeOut: 20 });
  if (now === FLOOR.length - 1) emit("feat", { player, id: "adventure/deep_dungeon_bottom" });
  return now;
}
every(20, () => {
  for (const player of everyone()) if (player.isValid && player.getGameMode() !== "Spectator" && (last.has(player.id) || player.dimension.id === "minecraft:overworld")) look(player, placeOf(player));
}, "Tiefer Kerker");
world.afterEvents.playerLeave.subscribe(({ playerId }) => last.delete(playerId));
