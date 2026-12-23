// Großbaustellen: Ein eigener Plan ab vierzig Blöcken Breite wird in Abschnitten von 16 × 16 Säulen gebaut, einer nach dem anderen von der Vorderseite nach
// hinten – räumen, Fundament, Mauern, Einzelheiten. So bleibt der Baumeister in der Nähe, geladen sein muss nur der Abschnitt, an dem er arbeitet, und niemand
// muss eine Viertelmillion Blöcke auf einmal ansehen.
//
// Manches gehört zu einem späteren Abschnitt, als seine Stelle sagt: was an der Wand des Nachbarn hängt (eine Fackel, ein halbes Bett) – und Wasser: Es kommt
// erst, wenn ringsum alles steht, sonst liefe es davon. (Die Königsburg teilt tools/kaw/town.py genauso auf.)
//
//   plan.parts[k] = { corner: [x, z], n, columns, need: [Holz, Stein, Metall], goods: [[Kennung, Zahl]], sheet() }
//   sheet()       = { box, n, x, y, z, piece(i), foot, yard }      ein Blatt des Plans, wie plans.js einen ganzen Plan kennt
export const PART = 16;
/** Ab dieser Breite oder Tiefe ist ein eigener Plan eine Großbaustelle. */
const WIDE = 40;
export const isGreat = ({ type, box }) => type === "custom" && Math.max(box[3] - box[0], box[5] - box[2]) + 1 >= WIDE;

/** Was erst hält, wenn die Wand dahinter oder der Boden darunter steht: kommt nie vor seinen Nachbarn. */
export const HANGS = /torch|ladder|door|lantern|chain|candle|carpet|banner|bed$|_sign|button|lever|plate|rail$|flower_pot|sapling|bell|vine|tripwire|water|wheat|carrots|potatoes|beetroot|grass$|fern|tulip|bush|flower|poppy|dandelion|orchid|allium|bluet|daisy|lily|peony|lilac|barley|cabbage|onion|garlic|tomato|hops|grape|chandelier|gravel|sand$|:(glow_)?frame$|skull|_head$|cocoa|lichen|amethyst_bud|coral_fan|snow_layer/;
export const hanging = piece => (piece.hangs ??= HANGS.test(piece.id));

/** Welche Stellen eines Kastens belegt sind: ein Bit je Stelle. */
export class Grid {
  constructor([x0, y0, z0, x1, y1, z1]) {
    Object.assign(this, { x0, y0, z0, wide: x1 - x0 + 1, high: y1 - y0 + 1, deep: z1 - z0 + 1 });
    this.bits = new Uint8Array((this.wide * this.high * this.deep >> 3) + 1);
  }

  index(x, y, z) {
    const i = x - this.x0, j = y - this.y0, k = z - this.z0;
    return i < 0 || j < 0 || k < 0 || i >= this.wide || j >= this.high || k >= this.deep ? -1 : (j * this.deep + k) * this.wide + i;
  }

  add(x, y, z) {
    const n = this.index(x, y, z);
    if (n >= 0) this.bits[n >> 3] |= 1 << (n & 7);
  }

  has(x, y, z) {
    const n = this.index(x, y, z);
    return n >= 0 && (this.bits[n >> 3] >> (n & 7)) % 2 === 1;
  }
}

/** Wie ein Kasten aufgeteilt ist: Reihe um Reihe von vorn nach hinten, hin und her. */
export function layout([x0, , z0, x1, , z1]) {
  const wide = Math.ceil((x1 - x0 + 1) / PART), deep = Math.ceil((z1 - z0 + 1) / PART), column = (n, j) => (j % 2 ? wide - 1 - n : n);
  return {
    wide, deep, count: wide * deep,
    /** Der Abschnitt einer Stelle; −1: außerhalb. */
    of: (x, z) => (x < x0 || x > x1 || z < z0 || z > z1 ? -1 : Math.floor((z - z0) / PART) * wide + column(Math.floor((x - x0) / PART), Math.floor((z - z0) / PART))),
    corner: n => [x0 + column(n % wide, Math.floor(n / wide)) * PART, z0 + Math.floor(n / wide) * PART],
  };
}
const SIDES = [[1, 0], [-1, 0], [0, 1], [0, -1]];

/**
 * Zu welchem Abschnitt eine Stelle gehört. `solid` und `loose`: was fest steht und was hängt; `mates`: wo die anderen Teile dieses Blocks stehen.
 */
export function sorter(box, solid, loose) {
  const { of, count, corner } = layout(box);
  // der letzte Nachbar, an dem dieser Block hängen könnte
  const own = (x, y, z) => SIDES.reduce((best, [dx, dz]) => {
    const other = of(x + dx, z + dz);
    return other > best && solid.has(x + dx, y, z + dz) ? other : best;
  }, of(x, z));
  return {
    count, corner, of,
    goal(x, y, z, { wet, hangs, mates }) {
      let best = of(x, z);
      if (wet) {
        for (const dx of [-PART, 0, PART]) for (const dz of [-PART, 0, PART]) best = Math.max(best, of(x + dx, z + dz));
        return best;
      }
      if (!hangs) return best;
      best = own(x, y, z);
      // eine Kette, eine Ranke: alles, was übereinander hängt, zugleich
      for (const step of [1, -1]) for (let k = y + step; loose.has(x, k, z); k += step) best = Math.max(best, own(x, k, z));
      for (const [dx, dy, dz] of mates) best = Math.max(best, own(x + dx, y + dy, z + dz));
      return best;
    },
  };
}

/** Der Kasten eines Blatts: sein Abschnitt und einer ringsum (dort kann hängen, was zu ihm gehört). */
export const sheetBox = ([x, z], [, y0, , , y1]) => [x - PART, y0, z - PART, x + 2 * PART - 1, y1, z + 2 * PART - 1];
