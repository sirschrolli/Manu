// Gibt es in dieser Welt Land, das älter ist als die Bauwerke des Weltgenerators? Dort steht nichts von ihm, und an seinem Rand schneidet er sie ab (torn.js).
import { world } from "@minecraft/server";
import { book } from "../core/store.js";

/** { old } – wird beim ersten Start mit dieser Fassung ein für alle Mal festgestellt */
const era = book("kaw:zeitalter", () => ({}));
export const hasOldLand = () => Boolean(era.data.old);

world.afterEvents.worldLoad.subscribe(() => {
  if (era.data.old !== undefined) return;
  era.data.old = world.getDynamicPropertyIds().some(id => id.startsWith("kaw:orte/")) || world.getAbsoluteTime() > 1200;
  era.touch();
});
