// Was sich mit seinen Nachbarn verbindet: Mauern, bleiverglaste Scheiben, Tische und die Hüte der Riesenpilze. Zäune und Treppen verbindet das Spiel.
//
//   "kingdomsatwar:links": { "kind": "wall" | "pane" | "table" | "mushroom" }
import { block } from "../core/components.js";
import { FACES, firm, lower, next, OPPOSITE, right, set, short, SIDES, upper } from "./ground.js";

/** Daran schließt nichts an, obwohl es volle Flächen hat. */
const ALONE = /(leaves|leaves_flowered|barrier|carved_pumpkin|lit_pumpkin|pumpkin|melon_block|shulker_box)$/;
const WALL = /_wall$/, PANE = /(_pane|_bars)$/;

function joins(from, side) {
  const to = next(from, side);
  if (!to || to.isAir || to.isLiquid) return false;
  const id = to.typeId;
  if (WALL.test(id) || PANE.test(id)) return true;
  if (/_fence_gate$/.test(id) || id === "minecraft:fence_gate") {      // ein Tor steht quer zur Mauer
    const front = upper(to.permutation.getState("minecraft:cardinal_direction") ?? "north");
    return WALL.test(from.typeId) && (front === right(side) || front === OPPOSITE[right(side)]);
  }
  return !ALONE.test(id) && firm(to, OPPOSITE[side]);
}

const state = side => `minecraft:connection_${lower(side)}`;
const linked = (b, side) => b.permutation.getState(state(side)) === true;
/** Ende, Ecke oder einzelner Pfosten: Dann steht der Pfosten von selbst. */
const corner = on => !SIDES.some(s => on[s]) || on.North !== on.South || on.West !== on.East;
/** Was auf dem Pfosten sitzt und ihn stehen lässt. */
const CROWN = /(torch|lantern|banner|sign|pressure_plate|candle|_head|_skull|flower_pot|end_rod|chain|_fence|chandelier)$/;

const KINDS = {
  wall(b) {
    const on = Object.fromEntries(SIDES.map(s => [s, joins(b, s)])), above = next(b, "Up");
    let tall = false, post = false;
    if (above && WALL.test(above.typeId)) {
      const up = Object.fromEntries(SIDES.map(s => [s, linked(above, s)]));
      tall = SIDES.some(s => on[s] && up[s]);
      post = above.permutation.getState("kaw:post") === true || corner(up);
    } else if (above && !above.isAir && !above.isLiquid) {
      const cover = firm(above, "Down");
      tall = cover && SIDES.some(s => on[s]);
      post = !cover && CROWN.test(above.typeId);
    }
    set(b, { ...Object.fromEntries(SIDES.map(s => [state(s), on[s]])), "kaw:tall": tall, "kaw:post": post && !corner(on) });
  },
  pane(b) {
    set(b, Object.fromEntries(SIDES.map(s => [state(s), joins(b, s)])));
  },
  table(b) {
    set(b, Object.fromEntries(SIDES.map(s => [`kaw:${lower(s)}`, next(b, s)?.typeId === b.typeId])));
  },
  /** Zwischen zwei Stücken desselben Pilzes verschwindet die Haut; sie kommt nicht wieder. */
  mushroom(b) {
    const gone = {};
    for (const face of FACES) if (next(b, face)?.typeId === b.typeId) gone[`kaw:${lower(face)}`] = false;
    set(b, gone);
  },
};

block("kingdomsatwar:links", {
  onPlace: ({ block: b, previousBlock }, { params }) => previousBlock.type.id !== b.typeId && KINDS[params.kind](b),
  onNeighborChanged: ({ block: b }, { params }) => KINDS[params.kind](b),
});
export const relink = b => (short(b.typeId).endsWith("_wall") ? KINDS.wall(b) : undefined);
