// Manuels Spieltisch, wie er in Java aussieht (client/dungeon/DungeonMasterScreen): vier Karten auf violettem Tuch, die gewählte mit goldenem Band. Die höchste Stufe will zweimal angeklickt sein;
// der erste Klick schreibt die Warnung in Rot darunter. Gemalt in tools/kaw/boards_misc.py, die Regeln und die Liste für Finger und einfache Fenster: master.js.
import { board } from "../core/board.js";
import { join, lines, t } from "../core/text.js";

const S = (name, ...args) => t(`screen.kingdomsatwar.dungeon_master.${name}`, ...args);

/** `chosen`: die Stufe, die gerade gilt, `theme`: was hinter dem Schlund liegt, `effects(stufe)`: ihre Zeilen, `max`: die höchste Stufe. Gibt zurück, was gewählt wurde. */
export function showTable(player, { chosen, theme, effects, max, sure = false }) {
  const again = (more = false) => showTable(player, { chosen, theme, effects, max, sure: more });
  const slots = { dahinter: S("beyond", t(`dungeon.kingdomsatwar.theme.${theme}`)), hinweis: sure ? join("§c", S("confirm")) : S("hint") };
  for (let stage = 0; stage <= max; stage++) Object.assign(slots, {
    [`stufe${stage}`]: S("stage", stage), [`karte${stage}`]: { text: join("§l", S(`stage.${stage}`)), look: stage === chosen ? 3 : 0 }, [`wirkung${stage}`]: lines(...effects(stage).map(parts => join(...parts))),
    [`gewaehlt${stage}`]: stage === chosen && S("chosen"), [`karte${stage}_tipp`]: { run: () => (stage >= max && !sure ? again(true) : stage) },
  });
  return board(player, "spieltisch", { title: S("title"), again: () => again(), slots, quick: [`karte${max}_tipp`] });
}
