// Wohin etwas liegt: gerundete Entfernung und Himmelsrichtung statt Zahlen (wie Compass.java: Koordinaten bekommt kein Spieler zu sehen).
import { t } from "../core/text.js";

const NAMES = ["north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"];
/** 0 Norden, 1 Nordosten, 2 Osten … (Norden ist −z). */
export const octant = (dx, dz) => ((Math.round(Math.atan2(dx, -dz) * 4 / Math.PI) % 8) + 8) % 8;
/** „Nordosten“ */
export const direction = (dx, dz) => t(`direction.kingdomsatwar.${NAMES[octant(dx, dz)]}`);
/** „NO“ */
export const short = (dx, dz) => t(`direction.kingdomsatwar.short.${NAMES[octant(dx, dz)]}`);
/** „nordöstlich“ */
export const towards = (dx, dz) => t(`reign.kingdomsatwar.compass.${NAMES[octant(dx, dz)]}`);
/** Auf zehn Blöcke genau, ab hundert auf fünfzig. */
export function rough(dx, dz) {
  const d = Math.hypot(dx, dz), step = d >= 100 ? 50 : 10;
  return Math.max(step, Math.round(d / step) * step);
}
