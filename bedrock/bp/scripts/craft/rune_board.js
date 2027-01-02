// Das Fenster der Runenschmiede wie in Java (client/rune/RuneForgeScreen): oben die Tafel mit der Rune des eingelegten Steins, darunter Stück, Stein und Ergebnis, und was es kostet – oder warum
// es nicht geht. Gemalt in tools/kaw/boards_craft.py; eingesetzt wird in runes.js.
import { ART, board } from "../core/board.js";
import { iconOf } from "../core/icons.js";
import { join, lines, t } from "../core/text.js";
import { RUNES as SIGNS } from "../data/craft_glyphs.js";
import { RUNES } from "../data/recipes_rune.js";
import { creative, nameOf } from "./bag.js";
import { isArmor, isCursed, isWeapon, pictureOf, runeOf } from "./pieces.js";
import { fits, runeCost, runeOfStone, runeTitle, setRune, TINT } from "./runes.js";
import { belongings, place, satchel } from "./satchel.js";

const F = (id, ...args) => t(`gui.kingdomsatwar.rune_forge.${id}`, ...args), effect = id => join("§7", t(`rune.kingdomsatwar.${id}.effect`));

/** `state`: piece – der Platz des Stücks, stone – die Rune des Steins, note – was eben geschah. */
export function showRunes(player, block, state = {}) {
  const again = (more = {}) => showRunes(player, block, { ...state, note: undefined, ...more });
  const things = belongings(player, stack => isWeapon(stack) || isArmor(stack) || !!runeOfStone(stack)), stones = things.filter(({ stack }) => runeOfStone(stack)), pieces = things.filter(({ stack }) => !runeOfStone(stack));
  const piece = pieces.find(({ key }) => key === state.piece), stone = stones.find(({ stack }) => runeOfStone(stack) === state.stone), id = stone && state.stone;
  const old = piece && runeOf(piece.stack), cost = runeCost(player), rich = creative(player) || player.level >= cost;
  const problem = !piece || !id ? undefined : isCursed(piece.stack) ? "cursed" : !fits(piece.stack, id) ? (RUNES[id].kind === "weapon" ? "weapon_only" : "armor_only") : old === id ? "same" : undefined;
  // ein Stück, wie es im Fach liegt: mit einer Rune trägt es sie klein oben links
  const shown = (stack, rune = runeOf(stack)) => ({ icon: pictureOf(stack.typeId), over: RUNES[rune] ? { rune: `${ART}runen/zeichen_${rune}` } : undefined, tip: lines(nameOf(stack.typeId), ...(RUNES[rune] ? [runeTitle(rune), effect(rune)] : [])) });
  const slot = {
    ...place("stueck", piece && { ...shown(piece.stack), run: () => again({ piece: undefined }) }),
    ...place("stein", stone && { icon: iconOf(stone.stack.typeId), n: stone.stack.amount, tip: lines(nameOf(stone.stack.typeId), effect(id)), run: () => again({ stone: undefined }) }),
    ...(id ? { rune: { icon: `${ART}runen/${id}` }, name: join(TINT[id], t(`rune.kingdomsatwar.${id}`), " – ", t(`rune.kingdomsatwar.${id}.meaning`)), wirkung: t(`rune.kingdomsatwar.${id}.effect`) } : { hinweis: F("hint") }),
  };
  if (problem) Object.assign(slot, { kreuz: { icon: `${ART}runen/kreuz` }, kosten: join("§c", F(problem)) });
  else if (piece && id) {
    Object.assign(slot, {
      pfeil: { icon: `${ART}runen/pfeil_${id}` }, kosten: join(rich ? "§a" : "§c", F("cost", cost)), ersetzt: old && F("replaces", join(TINT[old], SIGNS[old], " ", t(`rune.kingdomsatwar.${old}`))),
      ...place("ergebnis", { ...shown(piece.stack, id), run: rich ? () => {
        const done = setRune(player, block, piece.slot, stone.slot);
        return again(done ? { piece: undefined, note: { text: runeTitle(id) } } : {});
      } : undefined }),
    });
  }
  // erst die Steine, dann die Stücke; was eingelegt ist, liegt nicht mehr im Gepäck
  const goods = [
    ...stones.filter(one => one !== stone).map(({ stack }) => ({ icon: iconOf(stack.typeId), n: stack.amount, tip: lines(nameOf(stack.typeId), runeTitle(runeOfStone(stack)), effect(runeOfStone(stack))), run: () => again({ stone: runeOfStone(stack) }) })),
    ...pieces.filter(one => one !== piece).map(({ key, stack }) => ({ ...shown(stack), run: () => again({ piece: key }) })),
  ];
  return board(player, "runen", { title: t("container.kingdomsatwar.rune_forge"), again: () => showRunes(player, block), quick: goods.map((_, i) => `tasche${i}_tipp`), slots: { ...slot, ...satchel(goods), meldung: state.note } });
}
