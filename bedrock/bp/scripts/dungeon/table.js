// Manuels Spieltisch, wie er in Java aussieht (client/dungeon/DungeonMasterScreen): vier Karten auf violettem Tuch, die gewählte mit goldenem Band. Die höchste Stufe will zweimal angeklickt sein;
// der erste Klick schreibt die Warnung in Rot darunter. Gemalt in tools/kaw/boards_misc.py, die Regeln und die Liste für Finger und einfache Fenster: master.js.
import { board } from "../core/board.js";
import { soundTo } from "../core/fx.js";
import { join, lines, t } from "../core/text.js";

const S = (name, ...args) => t(`screen.kingdomsatwar.dungeon_master.${name}`, ...args);

/** Der erste Klick auf die höchste Stufe: eine Seite blättert, und leise lacht jemand (die Hexe, tief). */
function warn(player, again) {
  soundTo(player, "BOOK_PAGE_TURN", { pitch: 0.8 });
  soundTo(player, "WITCH_AMBIENT", { volume: 0.4, pitch: 0.7 });
  return again(true);
}
/** `chosen`: die Stufe, die gerade gilt, `theme`: was hinter dem Schlund liegt, `effects(stufe)`: ihre Zeilen, `max`: die höchste Stufe. Gibt zurück, was gewählt wurde. */
export function showTable(player, { chosen, theme, effects, max, sure = false }) {
  const again = (more = false) => showTable(player, { chosen, theme, effects, max, sure: more });
  const slots = { dahinter: S("beyond", t(`dungeon.kingdomsatwar.theme.${theme}`)), hinweis: sure ? join("§c", S("confirm")) : S("hint") };
  for (let stage = 0; stage <= max; stage++) Object.assign(slots, {
    [`stufe${stage}`]: S("stage", stage), [`karte${stage}`]: { text: join("§l", S(`stage.${stage}`)), look: stage === chosen ? 3 : 0 }, [`wirkung${stage}`]: lines(...effects(stage).map(parts => join(...parts))),
    [`gewaehlt${stage}`]: stage === chosen && S("chosen"), [`karte${stage}_tipp`]: { run: () => (stage >= max && !sure ? warn(player, again) : stage) },
  });
  return board(player, "spieltisch", { title: S("title"), again: () => again(), slots, quick: [`karte${max}_tipp`] });
}
