// Das Fenster des Glasbläsertischs wie in Java (client/glass/GlassBenchScreen): links Scheiben und zwei Farbstoffe, in der Mitte die zwölf Muster – jedes schon in den Farben, die bereitliegen –,
// rechts die fertigen Fenster. Gemalt in tools/kaw/boards_craft.py; geblasen wird in glass.js.
import { ART, board } from "../core/board.js";
import { iconOf } from "../core/icons.js";
import { join, lines, t } from "../core/text.js";
import { BATCH, PATTERNS } from "../data/recipes_glass.js";
import { creative, nameOf, slots } from "./bag.js";
import { colorName, dyeItem, DYES } from "./dyes.js";
import { blow, GLASS, windowName } from "./glass.js";
import { place, satchel } from "./satchel.js";

const W = (id, ...args) => t(`gui.kingdomsatwar.glass_bench.${id}`, ...args);
const colorOf = id => /^minecraft:(\w+)_dye$/.exec(id)?.[1], dyes = new Set(Object.keys(DYES).map(dyeItem));

/** `state`: glass – die Kennung der Scheiben, ground und figure – die beiden Farben, pattern – das Muster, note – was eben geschah. */
export function showGlass(player, block, state = {}) {
  const free = creative(player), again = (more = {}) => showGlass(player, block, { ...state, note: undefined, ...more });
  const bag = slots(player).filter(slot => slot.hasItem() && (GLASS.includes(slot.typeId) || dyes.has(slot.typeId))).map(slot => ({ id: slot.typeId, n: slot.amount }));
  if (free) for (const id of [GLASS[0], ...dyes]) if (!bag.some(one => one.id === id)) bag.push({ id, n: 1 });
  // Eingelegt ist ein Stapel Scheiben und von jedem Farbstoff ein Stück; was nicht mehr da ist, liegt auch nicht mehr im Fach
  const glass = bag.find(one => one.id === state.glass), panes = glass?.n ?? 0, laid = {};
  if (glass) glass.n = 0;
  for (const spot of ["ground", "figure"]) {
    const from = state[spot] && bag.find(one => one.id === dyeItem(state[spot]) && (free || one.n > 0));
    if (!from) continue;
    if (!free) from.n--;
    laid[spot] = state[spot];
  }
  const { ground, figure } = laid, pattern = PATTERNS.find(p => p.id === state.pattern), now = { glass: glass?.id, ground, figure };
  const dye = (name, spot) => place(name, laid[spot] ? { icon: iconOf(dyeItem(laid[spot])), tip: lines(nameOf(dyeItem(laid[spot])), join("§7", W(spot))), run: () => again({ [spot]: undefined }) } : { tip: W(spot) });
  const slot = {
    ...place("scheibe", glass ? { icon: iconOf(glass.id), n: free ? 1 : panes, tip: nameOf(glass.id), run: () => again({ glass: undefined }) } : { tip: W("glass") }),
    ...dye("grund", "ground"), ...dye("motiv", "figure"),
  };
  for (const p of PATTERNS) {
    const chosen = p === pattern;
    slot[`muster_${p.id}`] = { icon: `${ART}glas/${p.id}_grund_${ground ?? p.ground}`, text: chosen ? windowName(p.id) : lines(windowName(p.id), join("§7", W("choose"))), look: chosen ? 3 : 0, run: chosen ? undefined : () => again({ ...now, pattern: p.id }) };
    slot[`muster_${p.id}_motiv`] = { icon: `${ART}glas/${p.id}_motiv_${figure ?? p.figure}` };
  }
  if (pattern && glass && ground && figure) {
    const count = free ? BATCH : Math.min(BATCH, panes);
    Object.assign(slot, place("ergebnis", {
      icon: `${ART}glas/${pattern.id}_grund_${ground}`, over: { motiv: `${ART}glas/${pattern.id}_motiv_${figure}` }, n: count, tip: lines(windowName(pattern.id), join("§7", t("kaw.window.colors", colorName(ground), colorName(figure)))),
      run: () => {
        const { ok, text } = blow(player, block, pattern.id, ground, figure, [glass.id]);
        return again({ ...now, note: { text, look: ok ? 0 : 4 } });
      },
    }));
  }
  // Ein Farbstoff aus dem Gepäck kommt ins erste leere Fach; sind beide voll, löst er das Motiv ab
  const goods = bag.filter(one => one.n > 0).map(({ id, n }) => ({
    icon: iconOf(id), n, tip: nameOf(id), run: () => again(GLASS.includes(id) ? { ...now, glass: id } : { ...now, [ground ? "figure" : "ground"]: colorOf(id) }),
  }));
  return board(player, "glasbank", { title: t("container.kingdomsatwar.glass_bench"), again: () => showGlass(player, block), quick: goods.map((_, i) => `tasche${i}_tipp`), slots: { ...slot, ...satchel(goods), meldung: state.note } });
}
