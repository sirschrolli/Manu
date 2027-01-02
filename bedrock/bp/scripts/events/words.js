// Wörter und Farben für die Texte der Ereignisse.
import { NAMES } from "../data/events.js";
import { t } from "../core/text.js";

/** Die Farbzeichen von Bedrock, die sich zum Lesen eignen. */
const CODES = [["§f", 0xffffff], ["§7", 0xc6c6c6], ["§6", 0xffaa00], ["§9", 0x5555ff], ["§a", 0x55ff55], ["§b", 0x55ffff], ["§c", 0xff5555], ["§d", 0xff55ff], ["§e", 0xffff55], ["§g", 0xddd605], ["§h", 0xe3d4d1],
  ["§p", 0xdeb12d], ["§n", 0xb4684d], ["§q", 0x47a036], ["§s", 0x2cbaa8], ["§u", 0x9a5cc6], ["§i", 0xcecaca], ["§v", 0xeb7114]];
const parts = value => [value >> 16 & 255, value >> 8 & 255, value & 255];

/** Das Farbzeichen, das 0xRRGGBB am nächsten kommt. */
export function tint(color) {
  const [r, g, b] = parts(color);
  let best = CODES[0][0], least = Infinity;
  for (const [code, value] of CODES) {
    const [x, y, z] = parts(value), d = (r - x) ** 2 * 2 + (g - y) ** 2 * 3 + (b - z) ** 2;
    if (d < least) [best, least] = [code, d];
  }
  return best;
}
export const rgb = value => ({ red: (value >> 16 & 255) / 255, green: (value >> 8 & 255) / 255, blue: (value & 255) / 255 });

/** Wirkung, wie Java sie nennt -> Schlüssel des Namens in Bedrock; was es dort nicht gibt, heißt `kaw.events.effect.<id>`. */
const EFFECTS = {
  speed: "moveSpeed", slowness: "moveSlowdown", haste: "digSpeed", mining_fatigue: "digSlowDown", strength: "damageBoost", weakness: "weakness", health_boost: "healthBoost", fire_resistance: "fireResistance",
  water_breathing: "waterBreathing", night_vision: "nightVision", resistance: "resistance", regeneration: "regeneration", invisibility: "invisibility", absorption: "absorption", saturation: "saturation",
  slow_falling: "slowFalling", conduit_power: "conduitPower", hunger: "hunger",
};
export const effectName = id => t(EFFECTS[id] ? `potion.${EFFECTS[id]}` : `kaw.events.effect.${id}`);

/** Ein kleiner Balken aus zehn Strichen. */
export const bar = (share, full, empty = "§8", length = 12) => {
  const on = Math.round(Math.max(0, Math.min(1, share)) * length);
  return `${full}${"|".repeat(on)}${empty}${"|".repeat(length - on)}`;
};

/** Ein Name in der Sprache dieses Spielers (deutsch oder englisch) – für das, was über Köpfen und an Gegenständen steht: Das übersetzt das Spiel nicht. */
export const spoken = (key, player) => NAMES[key]?.[(player?.clientSystemInfo?.locale ?? "de").startsWith("de") ? 0 : 1] ?? "";
/** Eine Nachricht, ausgeschrieben in der Sprache dieses Spielers (die Texte dazu stehen in data/events.js) – für Bücher: Eine Seite fasst 256 Zeichen, und bei einer Nachricht zählen
 *  ihre Bausteine mit. */
export function written(message, player) {
  if (typeof message === "string") return message;
  if (message.text !== undefined) return String(message.text);
  if (message.rawtext) return message.rawtext.map(part => written(part, player)).join("");
  const given = message.with ?? [], args = (Array.isArray(given) ? given : given.rawtext ?? []).map(part => written(part, player));
  let next = 0;
  return (spoken(message.translate, player) || message.translate).replace(/%%|%(?:(\d+)\$)?s/g, (all, n) => (all === "%%" ? "%" : args[n ? n - 1 : next++] ?? ""));
}
