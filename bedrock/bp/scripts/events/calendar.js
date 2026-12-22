// Der Kalender: Ein Jahr hat vier Jahreszeiten zu je acht Tagen, von Vollmond zu Vollmond; es beginnt mit dem Frühling am ersten Tag einer Welt.
// Nur Rechnung – was die Jahreszeiten bewirken, steht in seasons.js.
import { day } from "./clock.js";

export const DAYS = 8;
export const SEASONS = ["spring", "summer", "autumn", "winter"];
/** Farbe im Text und Zeichen im Kalender. */
export const SEASON_COLOR = { spring: "§a", summer: "§e", autumn: "§6", winter: "§b" };

export const seasonOf = d => SEASONS[Math.floor((((d % (DAYS * 4)) + DAYS * 4) % (DAYS * 4)) / DAYS)];
/** Der wievielte Tag der Jahreszeit (ab 0). */
export const dayInSeason = d => ((d % DAYS) + DAYS) % DAYS;
export const season = () => seasonOf(day());
/** Der Tag, an dem die nächste solche Jahreszeit beginnt. */
export function nextStart(name, from = day()) {
  let d = Math.floor(from / DAYS) * DAYS;
  do d += DAYS; while (seasonOf(d) !== name);
  return d;
}
