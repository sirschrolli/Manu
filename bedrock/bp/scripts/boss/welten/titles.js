// Ehrentitel: Wer beim Sieg über den Weltenfresser dabei war, ist Weltenretter (golden); wer den Schöpfer bezwang, Gottbezwinger (violett) – für immer, vor
// dem Namen. Der höhere ersetzt den anderen. Beim Sieg erscheint der Titel groß auf dem Bildschirm, und alle erfahren davon. (WorldSavior, Godslayer)
import { world } from "@minecraft/server";
import { on } from "../../core/bus.js";
import { everyone } from "../../core/everyone.js";
import { playerBook } from "../../core/store.js";
import { join, t, tell, title } from "../../core/text.js";
import { guard, later } from "../../core/time.js";
import { nameTitle } from "../../hero/names.js";
import { fx } from "../core/index.js";

/** Boss -> [Titel, wie er heißt, Farbe des Titels, Farbe des Beinamens] – der höchste zuletzt */
const TITLES = { "kingdomsatwar:world_eater": ["world_savior", ["Weltenretter", "World Savior"], "§6", "§e"], "kingdomsatwar:schrolli": ["godslayer", ["Gottbezwinger", "Godslayer"], "§d", "§e"] };
const won = playerBook("kaw:boss_titel", () => ({}));

/** Trägt dieser Spieler den Titel („world_savior“, „godslayer“)? */
export const honoured = (player, name) => !!won.of(player)[name];

function wear(player) {
  const german = (player.clientSystemInfo?.locale ?? "de_DE").startsWith("de");
  const highest = Object.values(TITLES).filter(([name]) => honoured(player, name)).pop();
  if (highest) nameTitle(player, "ehrentitel", highest[2] + highest[1][german ? 0 : 1], { before: true });
}

/** Diese Spieler haben ihn (`id`: der Boss) bezwungen. */
export function honour(id, players) {
  const found = TITLES[id];
  if (!found) return;
  const [name, , color, pale] = found;
  for (const player of players) {
    if (!player.isValid) continue;
    const first = !honoured(player, name);
    won.of(player)[name] = 1;
    won.touch(player);
    wear(player);
    later(60, () => {
      if (!player.isValid) return;
      title(player, join(`${color}§l`, t(`title.kingdomsatwar.${name}`)), join(pale, t(`title.kingdomsatwar.${name}.sub`)), { fadeIn: 20, stay: 120, fadeOut: 40 });
      fx.sound(player.dimension, "UI_TOAST_CHALLENGE_COMPLETE", player.location, 1, 1);
    }, "Ehrentitel");
    if (first) for (const other of everyone()) tell(other, "§e", t(`message.kingdomsatwar.${name}`, player.name));
  }
}
on("boss_defeated", ({ id, players }) => honour(id, players));
world.afterEvents.playerSpawn.subscribe(guard("Ehrentitel", ({ player }) => player.isValid && wear(player)));
