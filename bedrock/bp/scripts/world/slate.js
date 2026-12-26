// Die Schiefertafel: Wer die Welt umgestaltet (roden, ebnen, auffüllen, Landschaft legen), schreibt hierher statt in die Welt. Am Ende kommt jede Chunk-Säule
// genau einmal dran, mit allem, was sich in ihr ändert. Früher änderte sich derselbe 16er-Würfel zwanzig Ticks lang hintereinander, und jedes Mal mussten ihn
// die Geräte der Spieler neu zeichnen – das ruckelte.
//
//   const slate = new Slate(dimension);
//   slate.run(x, z, y0, y1, "minecraft:dirt");     // eine Säule von y0 bis y1; auch eine BlockPermutation oder `slate.number(…)`
//   slate.slab(x0, y0, z0, x1, y1, z1, "minecraft:stone");   // ein Quader innerhalb eines Chunks: kommt im selben Tick wie alles andere, nur billiger
//   slate.at(x, y, z)                               // was hier auf der Tafel steht (undefined: nichts, dort bleibt die Welt, wie sie ist)
//   slate.block({ x, y, z })?.typeId                // was dort stehen wird: erst die Tafel, dann die Welt; undefined = nicht geladen
//   await work(slate.carve(), "Setzen");            // setzt alles (pace.js)
//
// Gemessen auf 1.26.71 (tests/lang/kladde.js): Beschreiben kostet 0,9 µs je Block, Setzen rund 1 µs (Wasser 7 µs). Was leer bleibt, fasst das Spiel nicht an,
// und die Nachbarn reagieren wie immer: Sand rutscht nach, Schnee ohne Boden verschwindet.
import { BlockPermutation, BlockVolume, ListBlockVolume, StructureSaveMode, world } from "@minecraft/server";
import { report } from "../core/time.js";
import { turn } from "./pace.js";

const known = new Map();
/** Ein Block nach seiner Kennung; jeder wird nur einmal aufgelöst (zwei gleiche sind im Spiel dasselbe Objekt). */
const resolve = what => {
  if (typeof what !== "string") return what;
  let found = known.get(what);
  if (!found) known.set(what, (found = BlockPermutation.resolve(what)));
  return found;
};
const LIQUID = /^minecraft:(flowing_)?(water|lava)$/;
/** Höchstens so viele Blöcke kommen in einem Tick in die Welt (gut drei Millisekunden): Eine hohe Säule kommt in Häppchen, aber jeder Würfel nur einmal. */
const BITE = 3000;
let count = 0;

export class Slate {
  constructor(dimension) {
    this.dimension = dimension;
    /** Tiefste und höchste Lage der Welt: Was darüber hinausragt, bleibt weg (ein einziger Block zu hoch, und das Spiel setzte den ganzen Abschnitt nicht) */
    const { min, max } = dimension.heightRange;
    [this.low, this.high] = [min, max - 1];
    /** Chunk-Säule -> { cx, cz, parts: Abschnitt von 16 Lagen -> 4.096 Nummern, slabs: Quader } */
    this.columns = new Map();
    this.blocks = [undefined];
    this.numbers = new Map();
    /** Nummern der Blöcke, in denen Wasser steht (Seegras, Korallen) */
    this.wet = new Map();
  }

  /** Die Nummer eines Blocks auf dieser Tafel (eine Nummer bleibt, was sie ist); `wet`: Wasser steht darin. */
  number(what, wet) {
    if (typeof what === "number") return what;
    const block = resolve(what), numbers = wet ? this.wet : this.numbers;
    let n = numbers.get(block);
    if (n === undefined) numbers.set(block, (n = this.blocks.push(block) - 1));
    return n;
  }

  column(cx, cz, make) {
    const key = (cx + 2097152) * 4194304 + cz + 2097152;
    let column = this.last?.key === key ? this.last : this.columns.get(key);
    if (!column) {
      if (!make) return undefined;
      this.columns.set(key, (column = { key, cx, cz, parts: new Map(), slabs: [] }));
    }
    return (this.last = column);
  }
  cells(cx, cz, part, make) {
    const column = this.column(cx, cz, make);
    let found = column?.parts.get(part);
    if (!found && make) {
      column.parts.set(part, (found = new Uint16Array(4096)));
      found.many = 0;
    }
    return found;
  }

  slab(x0, y0, z0, x1, y1, z1, what) {
    y0 = Math.max(y0, this.low);
    y1 = Math.min(y1, this.high);
    if (y0 <= y1) this.column(x0 >> 4, z0 >> 4, true).slabs.push([new BlockVolume({ x: x0, y: y0, z: z0 }, { x: x1, y: y1, z: z1 }), this.number(what), y0 >> 4, y1 >> 4]);
  }

  /** Diese Pflanze verschwindet, bevor irgendetwas anderes gesetzt wird (ground.js: weed). Was dort sonst auf der Tafel steht, kommt danach trotzdem. */
  pluck(x, y, z, fluid) {
    if (y < this.low || y > this.high) return;
    const column = this.column(x >> 4, z >> 4, true);
    (column.weeds ??= new Map()).get(fluid)?.push({ x, y, z }) ?? column.weeds.set(fluid, [{ x, y, z }]);
  }

  run(x, z, from, to, what, wet) {
    from = Math.max(from, this.low);
    to = Math.min(to, this.high);
    if (to < from) return;
    const n = this.number(what, wet), foot = ((x & 15) << 8) | ((z & 15) << 4);
    for (let y = from; y <= to;) {
      const part = y >> 4, end = Math.min(to, part * 16 + 15), cells = this.cells(x >> 4, z >> 4, part, true);
      cells.fill(n, foot + (y & 15), foot + (end & 15) + 1);
      cells.many += end - y + 1;
      y = end + 1;
    }
  }

  at(x, y, z) {
    const n = this.cells(x >> 4, z >> 4, y >> 4)?.[((x & 15) << 8) | ((z & 15) << 4) | (y & 15)];
    return n ? this.blocks[n] : undefined;
  }

  block({ x, y, z }) {
    const own = this.at(x, y, z);
    if (own) return { typeId: own.type.id, permutation: own, isAir: own.type.id === "minecraft:air", isLiquid: LIQUID.test(own.type.id) };
    try {
      return this.dimension.getBlock({ x, y, z });
    } catch {
      return undefined;
    }
  }

  /** Setzt alles, Säule für Säule. Wie viele je Sekunde, sagt `turn` (pace.js): nahe an Spielern nur wenige. Danach ist die Tafel wieder leer. */
  *carve() {
    const columns = [...this.columns.values()];
    this.columns.clear();
    this.last = undefined;
    for (const { cx, cz, parts, slabs, weeds } of columns) {
      const layers = [...parts.keys()].sort((a, b) => a - b);
      let first = { slabs, weeds };
      // von unten nach oben; Abschnitte übereinander kommen zusammen, solange es nicht zu viel wird (dazwischen bleibt nichts Unberührtes)
      for (let i = 0; i < layers.length || first?.slabs.length || first?.weeds;) {
        let n = i < layers.length ? 1 : 0, many = parts.get(layers[i])?.many ?? 0;
        while (n && layers[i + n] === layers[i] + n && many + parts.get(layers[i + n]).many <= BITE) many += parts.get(layers[i + n++]).many;
        yield* this.place(cx, cz, layers.slice(i, i + n).map(part => parts.get(part)), layers[i], first);
        first = undefined;
        i += n;
        yield;
      }
    }
  }

  /** Setzt einige Abschnitte einer Säule, die übereinander liegen – in einem einzigen Tick mit dem, was vorher kommt: erst die Pflanzen fort, dann die Quader. */
  *place(cx, cz, list, low, { slabs = [], weeds } = {}) {
    const { structureManager } = world, { dimension, blocks } = this, id = `kaw:tafel_${++count}`, at = { x: 0, y: 0, z: 0 }, wet = new Set(this.wet.values());
    const piece = list.length ? structureManager.createEmpty(id, { x: 16, y: 16 * list.length, z: 16 }, StructureSaveMode.Memory) : undefined;
    try {
      let written = 0;
      for (const [k, cells] of list.entries()) {
        for (let c = 0; c < 4096; c++) {
          const n = cells[c];
          if (!n) continue;
          at.x = c >> 8;
          at.y = k * 16 + (c & 15);
          at.z = (c >> 4) & 15;
          if (wet.size && wet.has(n)) piece.setBlockPermutation(at, blocks[n], true);
          else piece.setBlockPermutation(at, blocks[n]);
          if (++written % 600 === 0) yield;
        }
        yield;
      }
      const touched = new Set(list.map((_, k) => low + k));
      for (const [, , from, to] of slabs) for (let part = from; part <= to; part++) touched.add(part);
      for (const plants of weeds?.values() ?? []) for (const { y } of plants) touched.add(y >> 4);
      yield* turn(dimension, cx * 16 + 8, cz * 16 + 8, touched.size);
      // (die obersten zuerst: So fällt keine, weil ihr die untere Hälfte fehlt)
      for (const [fluid, plants] of weeds ?? []) dimension.fillBlocks(new ListBlockVolume(plants.sort((a, b) => b.y - a.y)), fluid, { ignoreChunkBoundErrors: true });
      for (const [volume, n] of slabs) dimension.fillBlocks(volume, blocks[n]);
      if (piece) structureManager.place(piece, dimension, { x: cx * 16, y: low * 16, z: cz * 16 }, { includeEntities: false });
    } catch (error) {
      report("Tafel", error);
    } finally {
      if (piece) structureManager.delete(id);
    }
  }
}
