// Wörter, die das Spiel nicht selbst übersetzt (Namen über Köpfen), und kurze Wege für die Texte der Dungeons.
import { everyone } from "../core/everyone.js";
import { actionbar, t, tell } from "../core/text.js";

export const inGerman = () => (everyone()[0]?.clientSystemInfo?.locale ?? "de_DE").startsWith("de");
/** Ein Text der Dungeons: „boss_slain“ -> message.kingdomsatwar.dungeon.boss_slain. */
export const word = (key, ...args) => t(`message.kingdomsatwar.dungeon.${key}`, ...args);
/** Eine kurze Zeile über der Schnellleiste, in einer Farbe („§c“). */
export const hint = (player, color, key, ...args) => actionbar(player, color, word(key, ...args));
/** Eine Zeile im Chat. */
export const say = (player, color, key, ...args) => tell(player, color, word(key, ...args));
