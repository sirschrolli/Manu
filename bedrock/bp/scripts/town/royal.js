// Die Königsburg (Dragon Architect): zwei Mauerringe, ein Graben, Bergfried, Palas, Garten und eine ganze Stadt auf 300 × 300 Blöcken. Sie steht als fertiger
// Bauplan unter „Eigene Baupläne“; die Baumeister bauen sie Abschnitt für Abschnitt (parts.js).
import { BlockPermutation } from "@minecraft/server";
import { ROYAL } from "../data/town_royal.js";
import { t } from "../core/text.js";
import { PART, sheetBox } from "./parts.js";
import { number, piece } from "./plans.js";

export const CASTLE = "royal";
const REACH = 3 * PART;

/** Ein Blatt aus den Ziffern: je Lauf Stelle (drei), wie viele nach rechts (eine), Block (zwei). */
function sheet([cx, cz, n, , cells, foot]) {
  const x = new Int16Array(n), y = new Int16Array(n), z = new Int16Array(n), p = new Uint16Array(n), y0 = ROYAL.box[1];
  let i = 0;
  for (let at = 0; at < cells.length; at += 6) {
    const cell = number(cells, at, 3), long = number(cells, at + 3, 1) + 1, block = number(cells, at + 4, 2);
    const px = cx - PART + cell % REACH, pz = cz - PART + Math.floor(cell / REACH) % REACH, py = y0 + Math.floor(cell / (REACH * REACH));
    for (let k = 0; k < long; k++, i++) [x[i], y[i], z[i], p[i]] = [px + k, py, pz, block];
  }
  const columns = Array.from({ length: foot.length / 2 }, (_, k) => {
    const cell = number(foot, k * 2, 2);
    return [cx + cell % PART, cz + Math.floor(cell / PART)];
  });
  return { box: sheetBox([cx, cz], ROYAL.box), n, x, y, z, piece: k => piece(p[k]), foot: columns, yard: [] };
}

let plan;
export function castle() {
  return plan ??= {
    type: "custom", d: 0, id: CASTLE, name: t("gui.kingdomsatwar.town.import.royal"), box: ROYAL.box, cost: ROYAL.cost, price: 9 + Math.floor(ROYAL.n / 8), n: ROYAL.n, sample: ROYAL.sample,
    base: BlockPermutation.resolve(ROYAL.base), baseMaterial: 1, beds: ROYAL.beds, door: ROYAL.door, marks: [], at: {}, print: `${CASTLE}/${ROYAL.n}`,
    precious: ROYAL.parts.flatMap(([, , , , , , goods]) => Object.entries(goods ?? {})),
    parts: ROYAL.parts.map(raw => ({ corner: [raw[0], raw[1]], n: raw[2], columns: raw[5].length / 2, need: raw[3], goods: Object.entries(raw[6] ?? {}), sheet: () => sheet(raw) })),
  };
}
