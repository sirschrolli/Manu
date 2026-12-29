// Wie ein Belagerungsgerät um ein Hindernis herumfindet: eine kleine Wegsuche (A*) auf dem Gelände ringsum. Es ist drei Blöcke breit, nimmt eine Stufe hinauf und
// höchstens drei hinab, wälzt Laub nieder und meidet Wasser und Abgründe. Lenken muss ein Soldat danach nur noch von Punkt zu Punkt (engine.js, `steer`).
import { job } from "../../core/time.js";

/** Laub, Ranken und Gestrüpp: Das walzt ein Gerät nieder. */
export const BRUSH = /leaves|vine|bamboo|cactus|azalea|mangrove_roots|reeds|berry_bush|hanging_moss|cocoa/;
const LOW = /grass$|tall_grass|fern|flower|torch|sapling|bush|vine|snow_layer|carpet|rail|button|lever|sign|banner|dandelion|poppy|leaf_litter|petals|mushroom$|web/;
/** Zäune, Mauern, Gitter und Tore: Da kommt es auch dann nicht hinauf, wenn sie nur einen Block hoch sind. */
const TALL = /fence|_wall$|bars$|pane$|_gate$|(?<!trap)door$|portcullis|_grate$/;
export const solid = block => !!block && !block.isAir && !block.isLiquid && !LOW.test(block.typeId);
export const tall = block => solid(block) && TALL.test(block.typeId);

const FREE = 0, FIRM = 1, HIGH = 2, WET = 3;
/** So viele Stellen sieht er sich höchstens an, so weit (Blöcke) ringsum; so tief darf es hinabgehen. */
const MOST = 900, WIDE = 34, DROP = 3;
const STEPS = [[1, 0], [-1, 0], [0, 1], [0, -1], [1, 1], [1, -1], [-1, 1], [-1, -1]];

/** Das Gelände ringsum, wie es ein Gerät von der halben Breite `half` sieht. Jeder Block wird nur einmal nachgesehen. */
class Ground {
  constructor(dimension, { x, z }, half) {
    Object.assign(this, { dimension, half, x0: Math.floor(x) - 64, z0: Math.floor(z) - 64, blocks: new Map(), sorts: new Map(), places: new Map() });
  }
  at(x, y, z) {
    const key = ((x - this.x0) * 128 + z - this.z0) * 512 + y + 64;
    let sort = this.blocks.get(key);
    if (sort !== undefined) return sort;
    const block = this.dimension.getBlock({ x, y, z }), id = block?.typeId;              // (nicht geladen: kein Weg)
    sort = block ? this.sorts.get(id) : FIRM;
    if (sort === undefined) this.sorts.set(id, sort = block.isLiquid ? WET : !solid(block) || BRUSH.test(id) ? FREE : TALL.test(id) ? HIGH : FIRM);
    this.blocks.set(key, sort);
    return sort;
  }
  /** Die Höhe des Bodens in einer Säule für einen, der von `level` kommt; undefined: Wand, Wasser, Abgrund. */
  column(x, z, level) {
    for (const y of [level + 1, level + 2]) if (this.at(x, y, z) === FIRM || this.at(x, y, z) === HIGH) return undefined;
    for (let y = level; y >= level - 1 - DROP; y--) {
      const sort = this.at(x, y, z);
      if (sort === FREE) continue;
      return sort === WET || sort === HIGH && y === level ? undefined : y + 1;
    }
    return undefined;
  }
  /** Auf welcher Höhe stünde das Gerät mit seiner Mitte bei (x, z), käme es von `level`? undefined: dort hat es keinen Platz. */
  stand(x, z, level) {
    const ax = Math.floor(x - this.half), bx = Math.floor(x + this.half), az = Math.floor(z - this.half), bz = Math.floor(z + this.half);
    const key = (((ax - this.x0) * 128 + az - this.z0) * 4 + (bx - ax > 2 ? 2 : 0) + (bz - az > 2 ? 1 : 0)) * 512 + level + 64;
    if (this.places.has(key)) return this.places.get(key);
    let top = -999;
    for (let cx = ax; cx <= bx && top !== undefined; cx++) {
      for (let cz = az; cz <= bz; cz++) {
        const high = this.column(cx, cz, level);
        if (high === undefined) {
          top = undefined;
          break;
        }
        top = Math.max(top, high);
      }
    }
    this.places.set(key, top);
    return top;
  }
  /** Kommt es von dort `far` Blöcke weit geradewegs auf `to` zu? Gibt die Höhe am Ende zurück, sonst undefined. */
  line(from, to, far) {
    const whole = Math.hypot(to.x - from.x, to.z - from.z), n = Math.ceil(far / 0.5);
    let level = from.y;
    for (let i = 1; i <= n && level !== undefined; i++) level = this.stand(from.x + (to.x - from.x) / whole * far * i / n, from.z + (to.z - from.z) / whole * far * i / n, level);
    return level;
  }
}

// ------------------------------------------------------------------------------------------- Ein kleiner Haufen: das Beste liegt oben
function put(heap, one) {
  let i = heap.push(one) - 1;
  while (i) {
    const up = i - 1 >> 1;
    if (heap[up].guess <= one.guess) break;
    heap[i] = heap[up];
    i = up;
  }
  heap[i] = one;
}
function pop(heap) {
  const top = heap[0], one = heap.pop();
  if (heap.length) {
    let i = 0;
    for (;;) {
      let child = 2 * i + 1;
      if (child >= heap.length) break;
      if (child + 1 < heap.length && heap[child + 1].guess < heap[child].guess) child++;
      if (heap[child].guess >= one.guess) break;
      heap[i] = heap[child];
      i = child;
    }
    heap[i] = one;
  }
  return top;
}

/** Sucht: bis zu einer Stelle, von der aus es geradewegs weitergeht (bis `stop` Blöcke vor das Ziel). */
function* seek(dimension, start, goal, half, stop, found) {
  const ground = new Ground(dimension, start, half), sx = Math.floor(start.x), sz = Math.floor(start.z), best = new Map(), heap = [];
  const left = node => Math.hypot(goal.x - node.x, goal.z - node.z), whole = left(start);
  const first = { x: sx + 0.5, z: sz + 0.5, y: Math.floor(start.y + 0.1), cost: 0 };
  let end, near = first, looked = 0;
  first.guess = left(first);
  put(heap, first);
  best.set(0, 0);
  const keyOf = (x, z) => (x - first.x) * 256 + z - first.z;
  while (heap.length && looked < MOST) {
    const node = pop(heap);
    if (node.cost > best.get(keyOf(node.x, node.z))) continue;
    if (++looked % 6 === 0) yield;
    const far = left(node), free = far - stop;
    if (far < left(near)) near = node;
    // von hier aus geradeaus? Bis ans Ziel – oder, ist es noch weit, wenigstens ein gutes Stück und näher als zuvor
    if (free <= 0.3 || (free <= 12 || far < whole - 1) && ground.line(node, goal, Math.min(free, 12)) !== undefined) {
      end = node;
      break;
    }
    const around = STEPS.map(([dx, dz]) => ground.stand(node.x + dx, node.z + dz, node.y)), tight = around.slice(0, 4).filter(top => top === undefined).length * 0.4;
    for (const [i, [dx, dz]] of STEPS.entries()) {
      const top = around[i], x = node.x + dx, z = node.z + dz;
      if (top === undefined || Math.abs(x - first.x) > WIDE || Math.abs(z - first.z) > WIDE) continue;
      // schräg nur, wo es an beiden Ecken vorbeikommt
      if (dx && dz && (around[dx > 0 ? 0 : 1] === undefined || around[dz > 0 ? 2 : 3] === undefined)) continue;
      const cost = node.cost + (dx && dz ? 1.414 : 1) + tight + (top > node.y ? 1.5 * (top - node.y) : 0.5 * (node.y - top)), key = keyOf(x, z);
      if (cost >= (best.get(key) ?? Infinity)) continue;
      best.set(key, cost);
      const next = { x, z, y: top, cost, from: node };
      next.guess = cost + left(next);
      put(heap, next);
    }
  }
  // ganz herum führt kein Weg: wenigstens so nah heran, wie es geht
  end ??= left(near) < whole - 2 ? near : undefined;
  if (!end) return found(undefined);
  const path = [], points = [];
  for (let node = end; node; node = node.from) path.unshift(node);
  // Was sich geradewegs verbinden lässt, wird ein einziges Stück
  let at = { x: start.x, z: start.z, y: first.y };
  for (let i = 0; i < path.length; i++) {
    while (i + 1 < path.length && ground.line(at, path[i + 1], Math.hypot(path[i + 1].x - at.x, path[i + 1].z - at.z)) === path[i + 1].y) i++;
    at = path[i];
    points.push({ x: at.x, z: at.z });
    yield;
  }
  found(points, looked);
}

/** Sucht den Weg für `g` nach `goal`, nach und nach in den nächsten Ticks; `found(punkte)` bekommt die Wendepunkte – oder nichts, wenn es keinen gibt. */
export function search(g, goal, stop, found) {
  const { entity, type } = g, start = { ...entity.location };
  job((function* () {
    let done = false;
    const tell = (points, looked) => (done = true, found(points, looked));
    try {
      yield* seek(entity.dimension, start, goal, type.wide / 2 + 0.03, stop, tell);
    } finally {
      if (!done) found(undefined);                                           // (das Land wurde entladen, das Gerät zerbrach)
    }
  })(), "Weg eines Belagerungsgeräts");
}
