// Ehrentitel: Wer beim Sieg über den Weltenfresser dabei war, ist Weltenretter; wer den Schöpfer bezwang, Gottbezwinger – für immer, golden hinter dem
// Namen. Beim Sieg erscheint der Titel groß auf dem Bildschirm, und alle erfahren davon. (WorldSavior, Godslayer)
import { world } from "@minecraft/server";
import { on } from "../../core/bus.js";
import { everyone } from "../../core/everyone.js";
import { playerBook } from "../../core/store.js";
import { join, t, tell, title } from "../../core/text.js";
import { guard, later } from "../../core/time.js";
import { nameTitle } from "../../hero/names.js";
import { fx } from "../core/index.js";

const TITLES = { "kingdomsatwar:world_eater": ["world_savior", ["Weltenretter", "World Savior"]], "kingdomsatwar:schrolli": ["godslayer", ["Gottbezwinger", "Godslayer"]] };
const won = playerBook("kaw:boss_titel", () => ({}));

/** Trägt dieser Spieler den Titel („world_savior“, „godslayer“)? */
export const honoured = (player, name) => !!won.of(player)[name];

function wear(player) {
  const german = (player.clientSystemInfo?.locale ?? "de_DE").startsWith("de");
  for (const [name, words] of Object.values(TITLES)) if (honoured(player, name)) nameTitle(player, name, `§6${words[german ? 0 : 1]}`);
}

on("boss_defeated", ({ id, players }) => {
  const found = TITLES[id];
  if (!found) return;
  const [name] = found;
  for (const player of players) {
    if (!player.isValid) continue;
    const first = !honoured(player, name);
    won.of(player)[name] = 1;
    won.touch(player);
    wear(player);
    later(60, () => {
      if (!player.isValid) return;
      title(player, join("§6§l", t(`title.kingdomsatwar.${name}`)), join("§e", t(`title.kingdomsatwar.${name}.sub`)), { fadeIn: 20, stay: 100, fadeOut: 40 });
      fx.sound(player.dimension, "UI_TOAST_CHALLENGE_COMPLETE", player.location, 1, 1);
    }, "Ehrentitel");
    if (first) for (const other of everyone()) tell(other, "§e", t(`message.kingdomsatwar.${name}`, player.name));
  }
});
world.afterEvents.playerSpawn.subscribe(guard("Ehrentitel", ({ player }) => player.isValid && wear(player)));
