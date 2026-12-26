// Blöcke auf Zeit: Eis, Dornen, Barrieren – nach `ticks` steht wieder da, was vorher war, auch nach einem Neustart.
import { BlockPermutation, system, world } from "@minecraft/server";
import { book } from "../../core/store.js";
import { every, guard } from "../../core/time.js";

const placed = book("kaw:temp_blocks", () => ({ list: [] }));

/** Darf hier etwas Vorübergehendes stehen? Nur Luft, Gras und dergleichen. */
export function free(dimension, at) {
  const block = dimension.getBlock(at);
  return !!block && (block.isAir || /(^minecraft:(short_grass|tall_grass|fern|snow_layer|fire|vine|web|dead_bush)$|flower|_bush$|moss_carpet)/.test(block.typeId));
}

/** Setzt einen Block für `ticks` Ticks – nur wo Platz ist, außer mit `force`. */
export function placeFor(dimension, at, id, ticks, states, force = false) {
  const spot = { x: Math.floor(at.x), y: Math.floor(at.y), z: Math.floor(at.z) };
  try {
    const block = dimension.getBlock(spot);
    if (!block || (!force && !free(dimension, spot))) return false;
    const { list } = placed.data;
    const known = list.find(e => e[0] === dimension.id && e[1] === spot.x && e[2] === spot.y && e[3] === spot.z);
    const until = system.currentTick + ticks, laid = BlockPermutation.resolve(id, states);
    if (known) [known[5], known[7]] = [until, laid.type.id];
    else list.push([dimension.id, spot.x, spot.y, spot.z, block.typeId, until, block.permutation.getAllStates(), laid.type.id]);
    block.setPermutation(laid);
    placed.touch();
    return true;
  } catch {
    return false;
  }
}

/** Stellt wieder hin, was vorher dort stand – außer jemand hat inzwischen selbst etwas dorthin gesetzt. */
function restore([dimension, x, y, z, id, , states, laid]) {
  try {
    const block = world.getDimension(dimension).getBlock({ x, y, z });
    if (!block) return false;
    if (!laid || block.typeId === laid || block.isAir || block.isLiquid) block.setPermutation(BlockPermutation.resolve(id, states));
    return true;
  } catch {
    return false;
  }
}

/** Räumt sofort weg, was `filter(ort, kennung)` trifft (ohne: alles). */
export function clearPlaced(filter = () => true) {
  const { list } = placed.data;
  placed.data.list = list.filter(e => !filter({ x: e[1], y: e[2], z: e[3] }, e[0]) || !restore(e));
  placed.touch();
}

every(5, () => {
  const { list } = placed.data;
  if (!list.length) return;
  const now = system.currentTick, due = list.filter(e => e[5] <= now);
  if (!due.length) return;
  const gone = new Set(due.sort((a, b) => b[2] - a[2]).filter(restore));          // von oben nach unten, damit nichts seinen Halt verliert und herabfällt
  if (!gone.size) return;                                                         // (ihre Gegend ist nicht geladen: Dann ändert sich nichts, und nichts wird gespeichert)
  placed.data.list = list.filter(e => !gone.has(e));
  placed.touch();
}, "Blöcke auf Zeit");
// Nach einem Neustart zählt die Uhr der Ticks von vorn: Dann ist alles, was noch steht, abgelaufen
world.afterEvents.worldLoad.subscribe(guard("Blöcke auf Zeit", () => {
  for (const e of placed.data.list) e[5] = 0;
}));

