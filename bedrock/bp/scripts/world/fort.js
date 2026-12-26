// Minecrafts Festung mit dem Endportal gibt es in neuem Land nicht, so ist es auch in der Java-Mod: Bei uns trägt der Sternensturz das Portal, und dorthin fliegen die Enderaugen
// (eye.js). Bedrock hat keinen Schalter dafür, und nach dem Biom fragt der Erzeuger hier nicht. Wo eine liegt, sagt der Weltsamen (`fortNear` in vanilla.js); tickt der Merkstein
// eines Chunks zum ersten Mal (mines.js), verschwindet, was in diesem Chunk von ihr steckt, und ihre Gänge und Säle schließen sich mit Fels.
//
// Jeder Chunk kommt für sich allein dran. Das geht, weil jeder Gang und jeder Saal Boden und Decke aus Mauerwerk hat: In jeder Säule gehört alles dazwischen zu ihr.
import { BlockTypes, BlockVolume } from "@minecraft/server";
import { turn } from "./pace.js";

let kinds;
/** Das Mauerwerk; und was in den Sälen steht (Türen, Gitter, Bücher, der Rahmen des Portals …) – fehlt irgendwo die Decke, weil eine Höhle hindurchführt, wird es einzeln geholt */
const names = () => (kinds ??= Object.fromEntries(Object.entries({
  walls: "stone_bricks mossy_stone_bricks cracked_stone_bricks chiseled_stone_bricks infested_stone_bricks infested_mossy_stone_bricks infested_cracked_stone_bricks infested_chiseled_stone_bricks",
  stuff: "end_portal_frame end_portal iron_bars iron_door wooden_door bookshelf ladder torch web chest mob_spawner oak_planks oak_fence stone_button wooden_button stone_pressure_plate "
    + "stone_brick_stairs stone_brick_slab stone_brick_double_slab stone_stairs smooth_stone_slab smooth_stone_double_slab normal_stone_slab normal_stone_double_slab smooth_stone",
}).map(([key, list]) => [key, list.split(" ").map(name => `minecraft:${name}`).filter(id => BlockTypes.get(id))])));
const AIR = "minecraft:air", GUARDED = /:(?:chest|mob_spawner)$/, COBBLE = /cobblestone$/;
/** Zwischen diesen Höhen liegen Festungen; in so vielen Lagen wird auf einmal nachgesehen */
const LOW = -63, HIGH = 80, SLICE = 24;
/** So hoch ist der höchste Saal innen: Liegt mehr zwischen zwei Mauersteinen einer Säule, gehören sie zu verschiedenen Gängen */
const TALLEST = 11;
/** Bis hierher ist der Fels Tiefenschiefer */
const DEEP = 3;

/** Säulen mit demselben Stück zusammengefasst: so wenige Quader wie möglich -> [x0, z0, x1, z1] (0 bis 15) */
function* slabs(cells) {
  for (let i = 0; i < 256; i++) {
    if (!cells[i]) continue;
    const a = i >> 4, c = i & 15;
    let c1 = c, a1 = a;
    while (c1 < 15 && cells[a * 16 + c1 + 1]) c1++;
    for (let next = a + 1; next < 16; next++) {
      let whole = true;
      for (let k = c; k <= c1 && whole; k++) whole = cells[next * 16 + k] === 1;
      if (!whole) break;
      a1 = next;
    }
    for (let k = a; k <= a1; k++) cells.fill(0, k * 16 + c, k * 16 + c1 + 1);
    yield [a, c, a1, c1];
  }
}

/** Nimmt aus einem Chunk heraus, was darin von einer Festung steckt. `spared(ort)`: gehört uns; `gone()`: Der Chunk gehört inzwischen jemandem, sofort aufhören.
 *  Gibt zurück, wie viele Mauersteine es waren. */
export function* raze(dimension, cx, cz, spared = () => false, gone = () => false) {
  const x = cx * 16, z = cz * 16, { walls, stuff } = names(), columns = new Map();
  let found = 0, low = 999, high = -999;
  for (let y = LOW; y <= HIGH; y += SLICE) {
    const slice = new BlockVolume({ x, y, z }, { x: x + 15, y: Math.min(y + SLICE - 1, HIGH), z: z + 15 });
    if (dimension.containsBlock(slice, { includeTypes: walls }, true)) {
      for (const at of dimension.getBlocks(slice, { includeTypes: walls }, true).getBlockLocationIterator()) {
        if (spared(at)) continue;
        const key = (at.x - x) * 16 + at.z - z, column = columns.get(key);
        if (column) column.push(at.y);
        else columns.set(key, [at.y]);
        found++;
        low = Math.min(low, at.y);
        high = Math.max(high, at.y);
      }
    }
    yield;
  }
  if (!found || gone()) return 0;
  // Je Säule: von welchem Boden bis zu welcher Decke? Gleiche Stücke nebeneinander werden ein Quader.
  const pieces = new Map();
  for (const [key, ys] of columns) {
    ys.sort((a, b) => a - b);
    for (let i = 0, from = ys[0]; i < ys.length; i++) {
      if (ys[i + 1] - ys[i] <= TALLEST) continue;
      for (const [y0, y1] of [[from, Math.min(ys[i], DEEP)], [Math.max(from, DEEP + 1), ys[i]]]) {
        if (y0 > y1) continue;
        const name = y0 * 1000 + y1;
        let cells = pieces.get(name);
        if (!cells) pieces.set(name, (cells = Object.assign(new Uint8Array(256), { y0, y1 })));
        cells[key] = 1;
      }
      from = ys[i + 1];
    }
  }
  yield* turn(dimension, x + 8, z + 8, (high >> 4) - (low >> 4) + 1);
  for (const cells of pieces.values()) {
    const { y0, y1 } = cells, rock = y1 <= DEEP ? "minecraft:deepslate" : "minecraft:stone";
    let work = 0;
    for (const [a0, c0, a1, c1] of slabs(cells)) {
      dimension.fillBlocks(new BlockVolume({ x: x + a0, y: y0, z: z + c0 }, { x: x + a1, y: y1, z: z + c1 }), rock);
      if ((work += 60 + (a1 - a0 + 1) * (c1 - c0 + 1) * (y1 - y0 + 1)) < 1200) continue;
      work = 0;
      yield;
      if (gone()) return found;
    }
    yield;
    if (gone()) return found;
  }
  // Was eine Höhle ohne Decke übrig ließ
  for (let y = Math.max(LOW, low - 2); y <= high + 8; y += SLICE) {
    const slice = new BlockVolume({ x, y, z }, { x: x + 15, y: Math.min(y + SLICE - 1, high + 8), z: z + 15 });
    if (dimension.containsBlock(slice, { includeTypes: stuff }, true)) {
      for (const at of [...dimension.getBlocks(slice, { includeTypes: stuff }, true).getBlockLocationIterator()]) {
        if (spared(at)) continue;
        const block = dimension.getBlock(at);
        // (Truhe und Käfig auf Bruchstein: ein Verlies, das bleibt)
        if (!block || (GUARDED.test(block.typeId) && COBBLE.test(block.below()?.typeId ?? ""))) continue;
        block.setType(AIR);
      }
    }
    yield;
  }
  for (const thing of dimension.getEntities({ type: "minecraft:item", location: { x, y: low, z }, volume: { x: 16, y: high - low + 8, z: 16 } })) {
    const id = thing.getComponent("minecraft:item")?.itemStack.typeId;
    if ((walls.includes(id) || stuff.includes(id)) && !spared(thing.location)) thing.remove();
  }
  return found;
}
