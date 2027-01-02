// Ein Wesen mit allem, was in ihm steckt, als kleines Bauwerk in der Welt aufheben und wieder herausholen (Rucksäcke, Taubenpost) – ohne dass jemand
// anderes mitkommt: Das Spiel nimmt in ein Bauwerk alles mit, was auch nur in seinen Block hineinragt, auch einen Gegenstand, der gerade
// vorbeifliegt, und stellte es beim Herausholen ein zweites Mal hin (gemessen). Nur Spieler nimmt es nie mit.
//
//   lock(name, entity)                      hebt es auf; das Wesen steht danach noch, wo es stand. Wirft, wenn die Gegend nicht geladen ist oder stillsteht (`still(entity)`)
//   unlock(name, dimension, at, isIt)       stellt es hin und gibt das Wesen zurück, für das `isIt` wahr ist (undefined: Es kam keins heraus)
import { StructureSaveMode, world } from "@minecraft/server";

const WHOLE = { includeBlocks: false, includeEntities: true };
const PLAYERS = ["minecraft:player"];
const block = ({ x, y, z }) => ({ x: Math.floor(x), y: Math.floor(y), z: Math.floor(z) });
const middle = ({ x, y, z }) => ({ x: x + 0.5, y: y + 0.1, z: z + 0.5 });
const same = (a, b) => a.x === b.x && a.y === b.y && a.z === b.z;

/** Ein Block, in den niemand sonst auch nur hineinragt: der eigene, sonst einer hoch darüber. */
function freeBlock(entity) {
  const { dimension, location } = entity, here = block(location), { max } = dimension.heightRange;
  const reaches = (other, { x, y, z }) => {
    const { center, extent } = other.getAABB(), touches = (a, b, half) => Math.abs(a - b - 0.5) < half + 0.75;
    return touches(center.x, x, extent.x) && touches(center.y, y, extent.y) && touches(center.z, z, extent.z);
  };
  const crowded = spot => dimension.getEntities({ location: middle(spot), maxDistance: 16, excludeTypes: PLAYERS }).some(other => other.id !== entity.id && reaches(other, spot));
  if (!crowded(here)) return here;
  for (let y = max - 2; y > here.y; y--) if (!crowded({ ...here, y })) return { ...here, y };
  return here;
}

/** Ging eben der Letzte, steht sein Land noch eine Weile da, aber still. Ein Bauwerk bliebe dann leer, ohne jeden Fehler (gemessen: tests/aufheben_still.js) – die Brieftaube samt Post, der ganze
 *  Rucksack wären für immer fort. Wer hier `true` bekommt, lässt alles, wie es ist: Es gilt weiter die vorige Fassung. */
export function still(entity) {
  try {
    return !entity.dimension.isChunkLoaded(entity.location);
  } catch {
    return true;                                             // gar nicht mehr da
  }
}

export function lock(name, entity) {
  if (still(entity)) throw new Error(`„${name}“: Das Land steht still, hier lässt sich nichts aufheben`);
  const home = { ...entity.location }, spot = freeBlock(entity), moved = !same(spot, block(home));
  try {
    if (moved) entity.teleport(middle(spot));
    world.structureManager.createFromWorld(name, entity.dimension, spot, spot, { ...WHOLE, saveMode: StructureSaveMode.World });
  } finally {
    if (moved && entity.isValid) entity.teleport(home);
  }
}

export function unlock(name, dimension, at, isIt) {
  const around = () => dimension.getEntities({ location: at, maxDistance: 12, excludeTypes: PLAYERS }), before = new Set(around().map(found => found.id)), { x, y, z } = block(at);
  const pick = () => {
    let entity;
    for (const found of around()) {
      if (before.has(found.id)) continue;
      if (!entity && isIt(found)) entity = found;
      else found.remove();                                   // geriet beim Aufheben mit hinein: Es gibt es längst
    }
    return entity;
  };
  world.structureManager.place(name, dimension, { x, y, z }, WHOLE);
  const entity = pick();
  if (entity) return entity;
  // Ging eben der letzte Spieler aus dieser Welt und kommt wieder, gibt das Spiel das Land dort gerade frei: Es gilt noch als geladen, aber so kommt kein Wesen heraus,
  // ohne jeden Fehler. Der Befehl schafft es dann meist noch (gemessen mit simulierten Spielern, die selbst kein Land laden: tests/aufheben.js).
  dimension.runCommand(`structure load "${name}" ${x} ${y} ${z} 0_degrees none true false`);
  return pick();
}
