// Häuser ohne Keller: Bis 1.0.4 fragte der Weltgenerator für das, was unter einem Haus liegt, tief im Fels nach der Landschaft (tools/kaw/puzzle.py: `_hinge`). Lag dort eine Üppige
// oder eine Tropfsteinhöhle, ließ er den Keller weg – vor allem Tiefen Kerkern fehlt dann alles, worum es geht. Und weil er danach weiterloste, steckt dort unten manchmal der Keller
// eines ganz anderen Bauwerks: eine Gruft ohne Kapelle, das Gewölbe eines Alchemistenturms.
//
//   yield* hollowed(place)      // steht das Haus, aber unter ihm fehlt alles? (anchors.js sieht in Welten von früher nach und merkt es sich: `entry.u`)
//   await dig(place)            // gräbt den Keller nach (yard.js, wenn niemand hinsieht) – aber nur, wenn dort unten noch nie jemand war
import { SITES } from "./generated/sites.js";
import { runnersUp } from "./grid.js";
import { isFirm, isNatural, isSoft } from "./ground.js";
import { trace, withLoaded } from "./load.js";
import { swept } from "./mines.js";
import { work } from "./pace.js";
import { patch } from "./patch.js";
import { Place, STANDING } from "./places.js";
import { belongs, tilesOf } from "./remains.js";
import { Slate } from "./slate.js";
import { glimpse, lived, marksOf, stands } from "./torn.js";

/** Tiefer als so viele Lagen unter der Erde: Dann ist es ein Keller, den der Weltgenerator für sich setzt */
const CELLAR = -6;
/** Die unterste Lage des Hauses über der Erde; bei allem, was im Fels beginnt, liegt sie dreißig Blöcke höher */
const floorOf = kind => (SITES[kind].ground === "rock" ? 30 : -1);
/** Platzhalter um ein Bauwerk (tools/kaw/puzzle.py: RIM); so viele Blöcke höher oder tiefer kann ein fremder Keller sitzen, denn der Generator misst das Land in der Mitte jedes Kastens */
const RIM = 3, OFF = 14;

export function* hollowed(place) {
  if (SITES[place.kind]?.ground !== "land" || place.spec.parts || place.spec.box[1] >= CELLAR) return false;
  const share = list => stands(place.dimension, list) ?? 0.5, below = [...(yield* marksOf(place, -1)).values()].filter(list => !list.plain);
  if (!below.length || !below.every(list => share(list) < 0.1)) return false;
  const above = [...(yield* marksOf(place, Infinity, -1)).values()].filter(list => !list.plain);
  return above.length > 0 && above.every(list => share(list) >= 0.4);
}

/** Wessen Keller könnte statt des richtigen dort unten stecken? */
const others = place => runnersUp(place).filter(({ kind, variant }) => SITES[kind].variants[variant].box?.[1] < floorOf(kind));
/** Der Keller welches anderen Bauwerks steckt unter diesem Haus? Ein Ort an der Stelle, an der es stünde, oder undefined. */
function* stranger(place) {
  for (const { kind, variant, q, x, z } of others(place)) {
    const under = floorOf(kind), shape = new Place("overworld", place.key, { k: kind, v: variant, p: [x, place.y - (under > 0 ? 31 : 0), z], q, s: STANDING });
    const lift = yield* glimpse(shape, yield* marksOf(shape, under), new Set(), [-OFF, OFF]);
    if (lift !== undefined) return new Place("overworld", place.key, { ...shape.entry, p: [x, shape.y + lift, z] });
  }
  return undefined;
}
/** Jede Zelle dieses Kellers: [x, y, z, was dort hingehört] */
function* cellsOf(shape) {
  const top = shape.y + floorOf(shape.kind) - 1;
  for (const tile of tilesOf(shape)) for (let x = tile.x0; x <= tile.x1; x++) for (let z = tile.z0; z <= tile.z1; z++) for (let y = tile.y0; y <= Math.min(tile.y1, top); y++) {
    const id = tile.at(x, y, z);
    if (id) yield [x, y, z, id];
  }
}
/** Kann in diesem Keller schon jemand gewesen sein? Er hat keinen Eingang: Wer hineinwill, muss durch die Mauer, und dann fehlt ein Stein. Nur wenn er an eine Höhle stößt oder ans
 *  Haus darüber, käme man so hinein – das zählt, wenn überhaupt schon jemand hier war (`visited`). Und liegt etwas in einer Truhe, hat sie jemand geöffnet: Bis dahin sieht sie für
 *  Scripts leer aus. Gibt zurück, woran man es sieht. */
function* traces(shape, visited) {
  const { dimension, box } = shape, top = shape.y + floorOf(shape.kind) - 1, wide = box.x1 - box.x0 + 1, long = box.z1 - box.z0 + 1, mask = new Uint8Array(wide * long * (top - box.y0 + 1));
  const at = (x, y, z) => (x < box.x0 || x > box.x1 || z < box.z0 || z > box.z1 || y < box.y0 || y > top ? -1 : ((y - box.y0) * long + z - box.z0) * wide + x - box.x0);
  let n = 0;
  for (const [x, y, z] of cellsOf(shape)) {
    if (++n % 600 === 0) yield;
    mask[at(x, y, z)] = 1;
  }
  for (const [x, y, z, id] of cellsOf(shape)) {
    if (++n % 200 === 0) yield;
    const block = dimension.getBlock({ x, y, z });
    if (visited && !isFirm(block)) {
      for (const [dx, dy, dz] of SIDES) {
        if (mask[at(x + dx, y + dy, z + dz)]) continue;
        const beside = dimension.getBlock({ x: x + dx, y: y + dy, z: z + dz });
        if (beside && !isFirm(beside)) return `offen ${x},${y},${z}`;
      }
    }
    if (id === "minecraft:air" || isNatural(id) || isSoft(id) || FLEETING.test(id)) continue;
    if (block?.typeId !== id) return `${id} fehlt ${x},${y},${z}`;
    const bag = BAGS.test(id) && block.getComponent("minecraft:inventory")?.container;
    if (bag && bag.emptySlotsCount < bag.size) return `${id} ist geöffnet ${x},${y},${z}`;
  }
  return undefined;
}
const SIDES = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]];
const BAGS = /chest|barrel|shulker/;
const FLEETING = /candle|fire|torch|web|sign|banner|skull|hush|anchor|water|lava|stairs|slab|wall|fence|pane|bars|chain|carpet|lantern/;
/** Schließt diesen Keller mit Fels, dicht unter der Oberfläche mit Erde. */
function* fill(shape, surface) {
  const slate = new Slate(shape.dimension);
  let n = 0;
  for (const [x, y, z] of cellsOf(shape)) {
    if (++n % 300 === 0) yield;
    slate.run(x, z, y, y, y < 0 ? "minecraft:deepslate" : y >= surface - 3 ? "minecraft:dirt" : "minecraft:stone");
  }
  yield* slate.carve();
}

export async function dig(place) {
  const { entry, dimension, box } = place, keys = new Set(), all = [box, ...others(place).map(told => told.box)];
  for (let cx = box.x0 >> 4; cx <= box.x1 >> 4; cx++) for (let cz = box.z0 >> 4; cz <= box.z1 >> 4; cz++) keys.add(`${cx},${cz}`);
  const wide = { x0: Math.min(...all.map(b => b.x0)) - RIM, z0: Math.min(...all.map(b => b.z0)) - RIM, x1: Math.max(...all.map(b => b.x1)) + RIM, z1: Math.max(...all.map(b => b.z1)) + RIM };
  const touched = await withLoaded(dimension, wide, async () => {
    await swept(dimension, [...keys]);
    const other = await work(stranger(place), "Nachsehen"), theirs = other && belongs(other), own = belongs(place);
    const sign = (other && (await work(traces(other, place.entry.w?.length > 0), "Nachsehen"))) || (await work(lived(dimension, [{ ...box, y1: place.y - 4 }], (x, y, z, id) => own(x, y, z, id) || Boolean(theirs?.(x, y, z, id))), "Nachsehen"));
    if (sign) return void trace("unten war schon jemand", place.kind, other?.kind ?? "", sign);
    if (other) {
      trace("fremder Keller", other.kind, other.entry.v, other.x, other.y, other.z, "unter", place.kind);
      await work(fill(other, place.y - 1), "Keller schließen");
    }
    return patch(place, keys, -1);
  }, "bau");
  delete entry.u;
  if (touched) entry.f = touched;
  place.save();
  trace(touched ? "Keller gegraben" : "bleibt ohne Keller", place.kind, place.x, place.z);
  return place;
}
