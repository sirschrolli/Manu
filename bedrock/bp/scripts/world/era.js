// Gibt es in dieser Welt Land, das älter ist als die Bauwerke, die der Weltgenerator heute setzt? Dort steht nichts von ihm (Welten bis 1.0.3) oder etwas, das er nach einer
// früheren Lostabelle gesetzt hat (grid.js), und an seinem Rand schneidet er Bauwerke ab (torn.js).
import { world } from "@minecraft/server";
import { book } from "../core/store.js";
import { PUZZLE } from "./generated/puzzle.js";
import { reopen, reservePromised } from "./places.js";

/** { old, edition, before, kept } – ob es älteres Land gibt (beim ersten Start festgestellt), nach welcher Lostabelle neues entsteht, nach welchen früheren welches entstand, und
 *  ob Versprochenes aus ihnen sein Feld schon freihält (seit 1.0.7) */
const era = book("kaw:zeitalter", () => ({}));
export const hasOldLand = () => Boolean(era.data.old);
/** Frühere Lostabellen, nach denen in dieser Welt Land entstanden ist, die jüngste zuerst */
export const formerEditions = () => era.data.before ?? [];
/** Hat diese Fassung den Chunk erzeugt? Der Weltgenerator dreht dafür einen Block Grundgestein in der untersten Lage um; niemand sieht es ihm an (tools/kaw/puzzle.py).
 *  undefined: nicht geladen */
export const isFresh = (dimension, cx, cz) => {
  const block = dimension.getBlock({ x: cx * 16 + PUZZLE.edition, y: -64, z: cz * 16 + 4 });
  return block && block.permutation.getState("infiniburn_bit") === true;
};

world.afterEvents.worldLoad.subscribe(() => {
  const { data } = era;
  if (data.old === undefined) data.old = world.getDynamicPropertyIds().some(id => id.startsWith("kaw:orte/")) || world.getAbsoluteTime() > 1200;
  // (1.0.4 merkte sich die Tabelle noch nicht; davor setzte der Weltgenerator nichts: In einer Welt von damals ist `old` eben erst wahr geworden)
  else if ((data.edition ?? 1) !== PUZZLE.edition) {
    data.before = [data.edition ?? 1, ...formerEditions()];
    data.old = true;
    reopen("overworld", data.before[0]);
  } else if (data.old && data.before && !data.kept) reservePromised("overworld");
  else return;
  data.kept = 1;
  data.edition = PUZZLE.edition;
  era.now();
});
