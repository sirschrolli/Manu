// Was einen Halt braucht, bricht ab, sobald er fehlt, und lässt sich ohne ihn gar nicht erst setzen. Pflanzen, die nur bestimmten Boden mögen,
// regelt das Spiel selbst (minecraft:placement_filter); hier steht, was an jeder festen Fläche hält.
//
//   "kingdomsatwar:holds": { "side": "down" }        volle Fläche darunter        "center"  Mitte darunter      "body"  etwas mit Körper darunter
//                          "up", "upcenter", "upany"  darüber                    "behind"  Wand im Rücken      "face"  die Fläche, an die er gesetzt ist
//                          "hang"                     steht oder hängt (kaw:hanging)         "layer"  Asche und Schnee       "kelp"  Tang
//   dazu  "same": true   auch an seinesgleichen (Ranken, Eiszapfen)    "leaves": true  auch an Laub    "water": true  nur im Wasser    "afloat": true  auch auf dem Wasser (Blüten)
import { brick } from "./careful.js";
import { bodied, carries, drop, firm, heading, isLeaves, left, lower, next, OPPOSITE, right, short, upper } from "./ground.js";

const plain = id => short(id).replace(/_plant$/, "");
const kin = (a, id) => !!a && plain(a.typeId) === plain(id);

const RULES = {
  down: b => firm(next(b, "Down"), "Up"),
  center: b => carries(next(b, "Down"), "Up"),
  body: b => bodied(next(b, "Down")),
  any: b => !next(b, "Down")?.isAir,
  up: b => firm(next(b, "Up"), "Down"),
  upcenter: b => carries(next(b, "Up"), "Down"),
  upany: b => {
    const above = next(b, "Up");
    return !above || !(above.isAir || above.isLiquid);
  },
  behind: (b, p) => {
    const front = upper(p.getState("minecraft:cardinal_direction"));
    return firm(next(b, OPPOSITE[front]), front);
  },
  face: (b, p) => {
    const out = upper(p.getState("minecraft:block_face"));
    return firm(next(b, OPPOSITE[out]), out);
  },
  hang: (b, p) => (p.getState("kaw:hanging") ? carries(next(b, "Up"), "Down") || next(b, "Up")?.typeId === "minecraft:web" : carries(next(b, "Down"), "Up")),
  layer: b => {
    const below = next(b, "Down");
    if (!below) return true;
    if (/^minecraft:(ice|packed_ice|barrier)$/.test(below.typeId)) return false;
    return firm(below, "Up") || isLeaves(below.typeId) || below.permutation.getState("kaw:layers") === 8;
  },
  kelp: (b, p) => {
    const below = next(b, "Down");
    return !below || kin(below, p.type.id) || firm(below, "Up") && below.typeId !== "minecraft:magma";
  },
};

/** Hält ein Block mit diesem Zustand an dieser Stelle? */
export function holds(block_, permutation, { side, same, leaves, water, afloat }) {
  if (water && !(block_.isWaterlogged || block_.typeId === "minecraft:water")) return false;
  if (RULES[side](block_, permutation)) return true;
  if (afloat && /^minecraft:(flowing_)?water$/.test(next(block_, "Down")?.typeId)) return true;
  if (!same && !leaves) return false;
  const at = next(block_, side.startsWith("up") ? "Up" : "Down");
  return !!at && (same && kin(at, permutation.type.id) || !!leaves && isLeaves(at.typeId));
}

/** Der Zustand, mit dem er hier hält (Laternen hängen oder stehen, Leuchter suchen sich eine Wand), oder nichts. */
function fitting(event, params) {
  const { block: at, permutationToPlace: wanted, face, player } = event;
  if (params.side === "hang") {
    const first = face === "Down";
    for (const hanging of [first, !first]) {
      const one = wanted.withState("kaw:hanging", hanging);
      if (holds(at, one, params)) return one;
    }
    return undefined;
  }
  if (params.side === "behind") {
    const look = player ? heading(player) : "North", ways = [OPPOSITE[look], left(look), right(look), look];
    for (const front of face === "Up" || face === "Down" ? ways : [face, ...ways]) {
      const one = wanted.withState("minecraft:cardinal_direction", lower(front));
      if (holds(at, one, params)) return one;
    }
    return undefined;
  }
  return holds(at, wanted, params) ? wanted : undefined;
}

brick("kingdomsatwar:holds", {
  beforeOnPlayerPlace(event, { params }) {
    const fits = fitting(event, params);
    if (!fits) event.cancel = true;
    else if (fits !== event.permutationToPlace) event.permutationToPlace = fits;
  },
  onNeighborChanged({ block: at }, { params }) {
    if ((at.permutation.getState("minecraft:multi_block_part") ?? 0) > 0) return;      // die oberen Teile hängen am untersten
    if (!holds(at, at.permutation, params)) drop(at);
  },
});
