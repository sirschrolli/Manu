// Die Tiefe unter dem festen Land der eigenen Welten. In Java reicht der Fels dort bis zum Grundgestein ganz unten, in der Schattenwelt voller Höhlen mit Nachtkristallen und
// Glimmerranken. Hier legt settle.js nur vierzehn Schichten, denn mehr sieht fast nie jemand – wer aber grub, stand nach wenigen Blöcken auf Grundgestein, und wer sich in den
// Bergen und an den Abgründen seitwärts in den Hang grub, brach ins Nichts durch. Darum wächst die Tiefe nach, sobald jemand unter die Erde geht: Chunk für Chunk, der nächste
// zuerst, und erst, wenn der Fels darunter ganz da ist, verschwindet die alte Sohle.
//
// Das geht auch in Welten, die es schon gibt, und es rührt nichts an, was jemand gebaut hat:
//   - Gesetzt wird nur, wo unter der alten Sohle nichts ist (Luft). Liegt dort schon etwas Fremdes, bleibt der ganze Chunk, wie er ist. Vom Land darüber ändert sich nichts;
//     ersetzt wird nur das alte Grundgestein selbst, durch Fels, nie durch Luft.
//   - Jeder Chunk bekommt seine Tiefe genau einmal. Dass er sie hat, steht in ihm selbst: ein Block Grundgestein unter dem neuen Grund, im selben Tick gesetzt, in dem die alte Sohle
//     fällt. So wächst nichts nach, was jemand abgebaut hat, auch nach einem Absturz nicht.
//   - Wo ein Bauwerk tiefer reicht als das Land (Kristallmine), bleiben seine Räume frei; unter Bauwerken öffnet sich nichts.
import { BlockVolume, system, world } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { every, guard } from "../core/time.js";
import { turn, work } from "../world/pace.js";
import { placesNear } from "../world/places.js";
import { Dice } from "../world/random.js";
import { Slate } from "../world/slate.js";
import { DEEPENS } from "./deepens.js";
import { hollows, mouthOf, wind, windAt } from "./hollows.js";
import { block, nearest, NONE, SIDE } from "./piece.js";
import { realmOf } from "./realms.js";
import { adorn, finished, landAt, pieceNow } from "./settle.js";

const own = name => `kingdomsatwar:${name}`, AIR = "minecraft:air", BEDROCK = "minecraft:bedrock";
/**
 * Je Welt: `floor`: das neue Grundgestein, `rock`: Fels, `deep`: der Fels darunter (zwischen Höhe 0 und 8 gehen sie ineinander über), `caves`: mit Höhlen, `ores`: [Erz, Adern je
 * Chunk, Schritte je Ader, von, bis]. Die Erze des oberen Felses liegen schon im Land darüber, je Chunk so viele wie in Java (ores.js): Von ihnen kommt hier unten gut ein Drittel
 * noch einmal dazu. Die des dunklen Felses gibt es in Java nur tief unten – also hier, und zwar alle.
 */
const PLANS = {
  shadow: { floor: -59, rock: own("shadow_stone"), deep: own("deep_shadow_stone"), caves: true,
    ores: [["moonsilver_ore", 0.9, 9, 8, 60], ["dusk_quartz_ore", 0.9, 5, 8, 60], ["nightsteel_ore", 0.7, 6, 8, 60], ["deep_nightsteel_ore", 1.92, 6, -57, -1], ["deep_moonsilver_ore", 0.6, 9, -40, -1],
      ["deep_dusk_quartz_ore", 0.9, 5, -48, -1], ["soul_crystal_ore", 1.6, 4, -57, -1], ["abyssite_ore", 0.5, 1, -57, -28]] },
  fae: { floor: 3, rock: own("faestone"), ores: [["moonstone_ore", 1.2, 4, 5, 60], ["rose_quartz_ore", 0.9, 2, 5, 60]] },
  urmeer: { floor: -29, rock: own("tide_stone"), ores: [["aquamarine_ore", 1.4, 5, -27, 100], ["sea_silver_ore", 0.9, 4, -27, 100]] },
};
/** So viele Schichten kommen auf einmal (gut zwei Millisekunden); so viele Millisekunden je Tick beginnt höchstens ein neuer Schritt */
const SLICE = 8, SHARE = 3;

// ------------------------------------------------------------------------------------------------------------ Ein Chunk
/** Wo die alte Sohle eines Chunks liegt */
const soleOf = (piece, cx, cz) => piece.layers[0].low[((cx & 3) * SIDE + (cz & 3)) * 16];
/** Unter dem neuen Grund: hier steht, dass ein Chunk fertig ist, und daneben, dass wir in ihm begonnen haben */
const markOf = (plan, cx, cz) => ({ x: cx * 16 + 8, y: plan.floor - 1, z: cz * 16 + 8 });
const beginOf = (plan, cx, cz) => ({ x: cx * 16 + 9, y: plan.floor - 1, z: cz * 16 + 8 });

/** Die Bauwerke, die hier tiefer reichen als das alte Land (Kristallmine, Mondbrunnen, Krakenschlund): Ihre Räume bleiben frei. */
function cellars(realm, X, Z, low) {
  return placesNear(realm.id, { x: X + 8, z: Z + 8 }, 120).map(p => p.box).filter(b => b.y0 < low && b.x0 <= X + 15 && b.x1 >= X && b.z0 <= Z + 15 && b.z1 >= Z);
}

/** Der Eingang einer Scholle der Schattenwelt (hollows.js): nur auf trockenem, ebenem Land, weit genug von Wasser und Bauwerken */
export function mouth(realm, piece) {
  if (!DEEPENS || !PLANS[realm.name]?.caves || !piece.layers.length) return undefined;
  if (piece.mouth !== undefined) return piece.mouth || undefined;
  const { top } = piece.layers[0];
  const found = mouthOf(piece.X, piece.Z, (x, z) => {
    const h = top[x * SIDE + z];
    if (h < realm.sea + 2 || h > 110) return false;
    // (näher als zwölf Blöcke am Rand einer Scholle liegt keiner)
    for (let a = -9; a <= 9; a += 3) {
      for (let b = -9; b <= 9; b += 3) {
        const i = (x + a) * SIDE + z + b;
        if (Math.abs(top[i] - h) > 7 || top[i] <= realm.sea || piece.taken?.[i]) return false;
      }
    }
    return true;
  });
  piece.mouth = found ?? false;
  return found;
}

/** Was auf der Tafel in der Luft der Höhlen wächst. (Nur, was in diesem Chunk ausgehöhlt ist, gilt als Luft.) */
class Cave {
  constructor(slate, X, Z, air, rocks) {
    Object.assign(this, { slate, X, Z, air, rocks });
  }
  inside = (x, z) => x >= this.X && z >= this.Z && x < this.X + 16 && z < this.Z + 16;
  empty(x, y, z) {
    return this.inside(x, z) && this.slate.at(x, y, z) === this.air;
  }
  /** Fels (oder schon ein Kristall): Was auf der Tafel nicht steht, ist gewachsener Stein */
  solid(x, y, z) {
    if (!this.inside(x, z)) return false;
    const there = this.slate.at(x, y, z);
    return there === undefined || this.rocks.has(there);
  }
  set = (x, y, z, what) => this.slate.run(x, z, y, y, what);
}
const SIDES = [[1, 0], [-1, 0], [0, 1], [0, -1]];

/** Nachtkristalle an Böden, Wänden und Decken (CrystalGrowthFeature: vierzig Versuche im Umkreis von sechs Blöcken) */
function crystals(cave, dice, x0, y0, z0) {
  const crystal = block(own("night_crystal")), cluster = block(own("night_crystal_cluster"));
  for (let i = 0; i < 40; i++) {
    let x = x0 + dice.range(-6, 6), y = y0 + dice.range(-6, 6), z = z0 + dice.range(-6, 6);
    if (!cave.empty(x, y, z)) continue;
    if (cave.solid(x, y - 1, z)) {
      if (dice.int(5)) {
        cave.set(x, y, z, cluster);
        continue;
      }
      const high = 2 + dice.int(4);
      let k = 0;
      for (; k < high && cave.empty(x, y + k, z); k++) {
        cave.set(x, y + k, z, crystal);
        if (!k) for (const [a, b] of SIDES) if (!dice.int(3) && cave.empty(x + a, y, z + b)) cave.set(x + a, y, z + b, crystal);
      }
      if (cave.empty(x, y + k, z)) cave.set(x, y + k, z, cluster);
    } else if (cave.solid(x, y + 1, z)) {
      for (let k = dice.int(3); k >= 0 && cave.empty(x, y, z); k--, y--) cave.set(x, y, z, crystal);
    } else {
      const side = SIDES.find(([a, b]) => cave.solid(x + a, y, z + b));
      if (!side) continue;
      for (let k = dice.int(3); k >= 0 && cave.empty(x, y, z); k--, x -= side[0], z -= side[1]) {
        cave.set(x, y, z, crystal);
        if (dice.int(2)) y++;
      }
    }
  }
}
/** Glimmerranken von der Decke (HangingVinesFeature: zwei bis zehn Blöcke lang, die Spitze leuchtet) */
function vines(cave, dice, x0, y0, z0) {
  const strand = block(own("glimmer_vines_plant")), tip = block(own("glimmer_vines"));
  for (let i = 0; i < 8; i++) {
    const x = x0 + dice.range(-4, 4), z = z0 + dice.range(-4, 4), from = y0 + dice.range(-2, 2);
    if (!cave.inside(x, z)) continue;
    let y;
    for (let k = 0; k < 24 && y === undefined; k++) {
      const at = k < 12 ? from - k : from + k - 12;
      if (cave.empty(x, at, z) && cave.empty(x, at - 1, z) && cave.solid(x, at + 1, z)) y = at;
    }
    if (y === undefined) continue;
    const long = 2 + dice.int(9);
    let made = 0;
    while (made < long && cave.empty(x, y - made, z) && cave.empty(x, y - made - 1, z)) made++;
    if (made > 1) cave.slate.run(x, z, y - made + 2, y, strand);
    if (made) cave.set(x, y - made + 1, z, tip);
  }
}

/** Alles unter der alten Sohle eines Chunks. Gibt wahr zurück, wenn hier nichts mehr zu tun ist, und falsch, wenn es gerade nicht ging. */
function* deepen(realm, plan, piece, cx, cz) {
  const dimension = world.getDimension(realm.id), X = cx * 16, Z = cz * 16, low = soleOf(piece, cx, cz), { floor } = plan, rooms = cellars(realm, X, Z, low);
  const spared = (x, z, margin = 0) => rooms.some(b => x >= b.x0 - margin && x <= b.x1 + margin && z >= b.z0 - margin && z <= b.z1 + margin);
  // Die alte Sohle muss liegen, wo sie hingehört. (Sonst entstand dieses Land einmal in einer anderen Form – oder jemand hat sie weggezaubert: Dann bleibt alles, wie es ist)
  for (const [a, b] of [[1, 1], [14, 2], [2, 13], [13, 14], [8, 7]]) {
    if (spared(X + a, Z + b)) continue;
    const there = dimension.getBlock({ x: X + a, y: low, z: Z + b });
    if (!there) return false;
    if (there.typeId !== BEDROCK) return true;
  }
  // Rechtecke, die keinen Keller berühren (ohne Keller: der ganze Chunk)
  const parts = [];
  if (!rooms.length) parts.push([X, Z, X + 15, Z + 15]);
  else for (let x = X; x < X + 16; x++) {
    for (let z = Z, from; z <= Z + 16; z++) {
      const free = z < Z + 16 && !spared(x, z);
      if (free) from ??= z;
      else if (from !== undefined) parts.push([x, from, x, z - 1]), from = undefined;
    }
  }
  const rock = block(plan.rock), deep = plan.deep && block(plan.deep), slate = new Slate(dimension), dice = new Dice(0xdeb7, cx, cz, realm.name.length);
  // (was von einem abgebrochenen Versuch stammen kann)
  const ours =[AIR, BEDROCK, plan.rock, ...(deep ? [plan.deep] : []), ...plan.ores.map(([name]) => own(name)), ...["night_crystal", "night_crystal_cluster", "glimmer_vines", "glimmer_vines_plant"].map(own)];
  const foreign = { excludeTypes: ours }, notAir = { excludeTypes: [AIR] }, anyAir = { includeTypes: [AIR] };
  /**
   * Fels in einen Quader voller Luft; falsch, wenn dort etwas Fremdes steht. (Mit einem Filter „nur Luft“ bleibt beim ersten Mal alles leer, solange es den 16er-Würfel noch nicht gibt:
   * So fehlten in jedem acht Schichten. Darum erst nachsehen, dann ohne Filter füllen – mit Filter nur, wo ein abgebrochener Versuch schon etwas hinterließ.)
   */
  const fill = (volume, what) => {
    if (!dimension.containsBlock(volume, notAir)) dimension.fillBlocks(volume, what);
    else if (dimension.containsBlock(volume, foreign)) return false;
    else dimension.fillBlocks(volume, what, { blockFilter: anyAir });
    return true;
  };

  // Steht hier unten auch nur ein einziger Block, war jemand da (bisher brach man an den Abgründen ins Nichts durch, und mancher baute sich dort einen Steg): Dann bleibt der ganze
  // Chunk, wie er ist. Nur wo wir selbst schon begonnen hatten, geht es weiter
  if (dimension.getBlock(beginOf(plan, cx, cz))?.typeId !== BEDROCK) {
    for (let y = floor; y < low; y += 16) {
      for (const [x0, z0, x1, z1] of parts) if (dimension.containsBlock(new BlockVolume({ x: x0, y, z: z0 }, { x: x1, y: Math.min(low - 1, y + 15), z: z1 }), notAir)) return true;
      yield;
    }
    dimension.setBlockType(beginOf(plan, cx, cz), BEDROCK);
  }

  // Der Fels, von unten herauf in Schichten, die an den Würfeln des Spiels enden
  for (let y = floor; y < low;) {
    const end = Math.min(low - 1, y === floor ? floor : (y | (SLICE - 1))), what = y === floor ? block(BEDROCK) : deep && y < 8 ? deep : rock;
    if (y === floor || (y & 15) === 0) yield* turn(dimension, X + 8, Z + 8, 1);
    for (const [x0, z0, x1, z1] of parts) if (!fill(new BlockVolume({ x: x0, y, z: z0 }, { x: x1, y: end, z: z1 }), what)) return true;
    yield;
    // zwischen 0 und 8 reicht der dunkle Fels je Säule verschieden hoch
    if (deep && y < 8 && end >= 1) {
      for (let x = X; x < X + 16; x++) for (let z = Z; z < Z + 16; z++) if (!spared(x, z)) slate.run(x, z, Math.max(y, 1 + dice.int(6)), Math.min(end, 7), rock);
      yield;
    }
    y = end + 1;
  }
  // Wo ein Keller liegt: von unten bis zu seinem Boden und von oben bis zu seiner Decke
  if (rooms.length) {
    const start = Math.max(floor + 1, Math.min(...rooms.map(b => b.y0)) - 1), air = (x, y, z) => dimension.getBlock({ x, y, z })?.isAir;
    const stone = (x, z, from, to) => {
      if (deep) slate.run(x, z, from, Math.min(to, 4), deep);
      slate.run(x, z, deep ? Math.max(from, 5) : from, to, rock);
    };
    for (let x = X; x < X + 16; x++) {
      for (let z = Z; z < Z + 16; z++) {
        if (!spared(x, z)) continue;
        let below = start, above = low - 1;
        while (below < low && air(x, below, z)) below++;
        slate.run(x, z, floor, floor, BEDROCK);
        stone(x, z, floor + 1, below - 1);
        // (Führt hier ein Schacht hinab, ist die Sohle durchbrochen: Der bleibt offen)
        if (below >= low || dimension.getBlock({ x, y: low, z })?.typeId !== BEDROCK) continue;
        while (above > below && air(x, above, z)) above--;
        stone(x, z, above + 1, low - 1);
      }
      yield;
    }
  }

  // Erze: Ein Schritt nach dem anderen durch den Fels
  for (const [name, each, size, from, to] of plan.ores) {
    const ore = block(own(name)), high = Math.min(to, low - 1);
    for (let k = Math.floor(each + dice.next()); k > 0 && high > from; k--) {
      let x = X + dice.int(16), y = dice.range(from, high), z = Z + dice.int(16);
      for (let i = 0; i < size; i++) {
        if (x >= X && z >= Z && x < X + 16 && z < Z + 16 && y >= from && y <= high && !spared(x, z, 2)) slate.run(x, z, y, y, ore);
        const way = dice.int(6), step = way & 1 ? 1 : -1;
        if (way < 2) x += step;
        else if (way < 4) y += step;
        else z += step;
      }
    }
  }
  yield;

  if (plan.caves) {
    // (zwei Schichten Fels bleiben unter der alten Sohle: So verliert nichts, was darüber steht, seinen Halt)
    const air = block(AIR), cuts = yield* hollows(X, Z, low - 3), cave = new Cave(slate, X, Z, air, new Set([rock, deep, block(own("night_crystal"))]));
    const dig = (x, z, from, to) => {
      if (!spared(x, z, 2)) slate.run(x, z, from, to, air);
    };
    for (let k = 0; k < cuts.length; k += 3) dig(X + (cuts[k] >> 4), Z + (cuts[k] & 15), cuts[k + 1], cuts[k + 2]);
    yield;
    // Der Eingang aus dem Land darüber – wenn es ihn dort gibt (in älterem Land nicht)
    const way = mouth(realm, piece);
    if (way) {
      const [x, z] = windAt(way, low + 1), over = dimension.getBlock({ x, y: low + 1, z });
      if (!over) return false;
      if (over.isAir) wind(way, way.foot, low, (x, z, from, to) => cave.inside(x, z) && dig(x, z, from, to));
    }
    if (cuts.length) {
      // (Java würfelt je Chunk sechs Stellen irgendwo in der Tiefe; zwei, drei davon liegen an einer Höhle, und nur dort wächst etwas)
      for (let k = 2 + dice.int(2); k > 0; k--) {
        const c = dice.int(cuts.length / 3) * 3;
        crystals(cave, dice, X + (cuts[c] >> 4), dice.range(cuts[c + 1], cuts[c + 2]), Z + (cuts[c] & 15));
        yield;
      }
      for (let k = 0; k < 13; k++) {
        vines(cave, dice, X + dice.int(16), dice.range(-56, low), Z + dice.int(16));
        if (k % 4 === 3) yield;
      }
    }
  }
  yield* slate.carve();

  // Zuletzt, in einem einzigen Tick: Die alte Sohle wird Fels wie der über ihr, und der Chunk ist gezeichnet
  yield* turn(dimension, X + 8, Z + 8, 1);
  const over = deep && dimension.getBlock({ x: X + 1, y: low + 1, z: Z + 1 })?.typeId === plan.deep ? deep : rock;
  dimension.fillBlocks(new BlockVolume({ x: X, y: low, z: Z }, { x: X + 15, y: low, z: Z + 15 }), over, { blockFilter: { includeTypes: [BEDROCK] } });
  dimension.setBlockType(markOf(plan, cx, cz), BEDROCK);
  // Fiel gerade jemand durch das Nichts, das hier war, steckt er jetzt im Fels
  for (const player of dimension.getPlayers()) {
    const { x, y, z } = player.location;
    if (x < X || z < Z || x >= X + 16 || z >= Z + 16 || y >= low || y <= floor) continue;
    for (const up of [0, 1]) {
      const at = { x: Math.floor(x), y: Math.floor(y) + up, z: Math.floor(z) }, there = dimension.getBlock(at);
      if (there?.typeId === plan.rock || there?.typeId === plan.deep) there.setType(AIR);
    }
  }
  return true;
}

// ------------------------------------------------------------------------------------------------------------ Im Land selbst
/** Höher reicht keine Höhle (hollows.js); Land, dessen Sohle darüber liegt, bleibt ganz */
const HIGHEST = 48;
/** Wie hoch eine Höhle unter jedem Feld von 4 × 4 Säulen reichen darf: unter Wasser bleiben vier Blöcke Grund, auch ein Stück daneben; sonst darf sie im Hang münden. */
function roofs(realm, piece) {
  const { top } = piece.layers[0], wet = new Int16Array(256).fill(999), out = new Int16Array(256);
  for (let i = 0; i < SIDE * SIDE; i++) {
    const x = i >> 6, z = i & 63, edge = x < 4 || z < 4 || x > 59 || z > 59, c = (x >> 2) * 16 + (z >> 2);
    if (top[i] < realm.sea + (edge ? 3 : 0) && top[i] < wet[c] && !realm.dry(piece, i)) wet[c] = top[i];
  }
  for (let a = 0; a < 16; a++) {
    for (let b = 0; b < 16; b++) {
      let least = 999;
      for (let i = Math.max(0, a - 1); i <= Math.min(15, a + 1); i++) for (let j = Math.max(0, b - 1); j <= Math.min(15, b + 1); j++) least = Math.min(least, wet[i * 16 + j]);
      out[a * 16 + b] = least - 4;
    }
  }
  return out;
}
/**
 * Was die Höhlen vom Land selbst wegnehmen, während es entsteht: Sie öffnen sich in den Wänden der Abgründe, und hier und da führt ein Gang vom Waldboden hinab. Land, das schon
 * steht, bleibt, wie es ist – dort hat vielleicht jemand gebaut –, und wo ein Bauwerk hinkommt (`taken`), öffnet sich nichts.
 */
function* openings(realm, piece, only) {
  if (!PLANS[realm.name]?.caves || !piece.layers.length) return true;
  const { layers: [{ top }], X, Z } = piece, slate = new Slate(world.getDimension(realm.id)), way = mouth(realm, piece), site = piece.taken?.slice();
  const lose = i => void ((piece.taken ??= new Uint8Array(SIDE * SIDE))[i] = 1);          // (wo der Boden fehlt, wächst auch nichts)
  let roof;
  for (let c = 0; c < 16; c++) {
    const cx = (X >> 4) + (c >> 2), cz = (Z >> 4) + (c & 3), sole = soleOf(piece, cx, cz);
    if (only && !only.has(`${cx},${cz}`)) continue;
    if (sole < HIGHEST) {
      roof ??= roofs(realm, piece);
      const cuts = yield* hollows(cx * 16, cz * 16, HIGHEST);
      for (let k = 0; k < cuts.length; k += 3) {
        const x = (c >> 2) * 16 + (cuts[k] >> 4), z = (c & 3) * 16 + (cuts[k] & 15), i = x * SIDE + z;
        if (site?.[i] || top[i] === NONE) continue;
        const from = Math.max(sole + 1, cuts[k + 1]), to = Math.min(cuts[k + 2], roof[(x >> 2) * 16 + (z >> 2)]);
        if (from <= Math.min(to, top[i])) slate.run(X + x, Z + z, from, Math.min(to, top[i]), AIR);
        if (to >= top[i] && from <= top[i]) lose(i);
      }
      yield;
    }
    if (way && Math.abs(way.x - cx * 16 - 8) < 20 && Math.abs(way.z - cz * 16 - 8) < 20) {
      wind(way, sole + 1, top[(way.x - X) * SIDE + way.z - Z] + 3, (x, z, from, to) => {
        const i = (x - X) * SIDE + z - Z;
        if (x >> 4 !== cx || z >> 4 !== cz || site?.[i]) return;
        slate.run(x, z, from, Math.min(to, top[i]), AIR);
        if (to >= top[i] && from <= top[i] + 1) lose(i);
      });
      yield;
    }
  }
  yield* slate.carve();
  return true;
}
if (DEEPENS) adorn("Höhlen", openings);

// ------------------------------------------------------------------------------------------------------------ Wer hinabsteigt
/** Chunks, an denen nichts mehr zu tun ist; was noch an der Reihe ist: Schlüssel -> { realm, cx, cz, far, at } */
const done = new Set(), queue = new Map();
/** So nah über der alten Sohle beginnt es; so viele Ticks gilt ein Wunsch */
const ABOVE = 10, STALE = 60;
const AROUND = [];
for (let x = -2; x <= 2; x++) for (let z = -2; z <= 2; z++) AROUND.push([x, z, Math.max(Math.abs(x), Math.abs(z))]);

/** Ist dieser Spieler unter der Erde (oder in einem Abgrund, in dessen Wänden sich Höhlen öffnen)? Dann braucht das Land um ihn herum seine Tiefe. */
export function look(player) {
  const realm = realmOf(player.dimension), plan = PLANS[realm?.name];
  if (!plan) return;
  const { x, y, z } = player.location, px = Math.floor(x), pz = Math.floor(z), piece = pieceNow(realm, px >> 6, pz >> 6);
  // (nach einem Neustart muss die Form des Landes erst wieder gerechnet werden: landAt stößt das an)
  if (!piece) return void landAt(realm, px, pz);
  const i = (px - piece.X) * SIDE + pz - piece.Z, { top, low } = piece.layers[0], beneath = y < low[i] + 2;
  if (y >= top[i] - 1 && !(plan.caves && y < HIGHEST && piece.dry[nearest(i)])) return;
  for (const [dx, dz, ring] of AROUND) {
    // (nur in Höhlen sieht man so weit, dass der zweite Ring gebraucht wird)
    if (ring > (beneath && plan.caves ? 2 : 1)) continue;
    const cx = (px >> 4) + dx, cz = (pz >> 4) + dz, key = `${realm.name}/${cx},${cz}`;
    if (done.has(key)) continue;
    const there = pieceNow(realm, cx >> 2, cz >> 2);
    if (!there) landAt(realm, cx * 16, cz * 16);
    else if (beneath || soleOf(there, cx, cz) > y - ABOVE) queue.set(key, { realm, plan, cx, cz, key, piece: there, far: Math.hypot(cx * 16 + 8 - x, cz * 16 + 8 - z), at: system.currentTick });
  }
  if (queue.size) guard("Tiefe", dig)();
}

let digging = false;
/** Einer nach dem anderen, der nächste zuerst */
async function dig() {
  if (digging) return;
  digging = true;
  try {
    while (queue.size) {
      const { realm, plan, cx, cz, key, piece, at } = [...queue.values()].reduce((a, b) => (b.far < a.far ? b : a));
      queue.delete(key);
      if (system.currentTick - at > STALE || !finished(realm, cx >> 2, cz >> 2)) continue;
      const mark = world.getDimension(realm.id).getBlock(markOf(plan, cx, cz));
      if (!mark) continue;
      if (mark.typeId === BEDROCK || (await work(gently(deepen(realm, plan, piece, cx, cz)), "Tiefe"))) done.add(key);
    }
  } finally {
    digging = false;
  }
}
/** Dasselbe, aber nur ein paar Millisekunden je Tick – und ohne Aufhebens, wenn die Gegend inzwischen nicht mehr geladen ist: Dann kommt es beim nächsten Mal. */
function* gently(steps) {
  let tick, begun;
  try {
    for (;;) {
      if (tick !== system.currentTick) [tick, begun] = [system.currentTick, Date.now()];
      const { done: over, value } = steps.next();
      if (over) return value;
      yield value ?? (Date.now() - begun >= SHARE ? 1 : undefined);
    }
  } catch (error) {
    if (/unloaded|outofworld/i.test(String(error))) return false;
    throw error;
  }
}
/** Nur für Proben: Was über die Chunks gemerkt ist, wird vergessen wie bei einem Neustart. */
export const forget = () => done.clear();

/** Je Chunk einige Stellen, an denen man in seinen Höhlen stehen kann; nur die zuletzt gefragten bleiben im Gedächtnis */
const floors = new Map(), KNOWN = 120, SOME = 8;
function floorsOf(realm, cx, cz, key) {
  let found = floors.get(key);
  if (found) return found;
  const piece = pieceNow(realm, cx >> 2, cz >> 2);
  if (!piece) return [];
  const steps = hollows(cx * 16, cz * 16, soleOf(piece, cx, cz) - 3), high = [];
  let step;
  do step = steps.next(); while (!step.done);
  // (niedriger als vier Blöcke passt kaum jemand hinein)
  for (let k = 0; k < step.value.length; k += 3) if (step.value[k + 2] - step.value[k + 1] >= 3) high.push(k);
  found = [];
  for (let n = Math.min(SOME, high.length); n > 0; n--) {
    const [k] = high.splice(Math.floor(Math.random() * high.length), 1), i = step.value[k];
    found.push({ x: cx * 16 + (i >> 4), y: step.value[k + 1], z: cz * 16 + (i & 15) });
  }
  floors.set(key, found);
  if (floors.size > KNOWN) floors.delete(floors.keys().next().value);
  return found;
}
/** Ein Höhlenboden in der Tiefe, so weit von hier (für alle, die dort unten erscheinen sollen: Ringsum ist sonst fast nur Fels) */
answer("cave", ({ dimension, location, near, far }) => {
  const realm = realmOf(dimension);
  if (!DEEPENS || !PLANS[realm?.name]?.caves) return undefined;
  const angle = Math.random() * Math.PI * 2, wide = near + Math.random() * (far - near), cx = Math.floor(location.x + Math.cos(angle) * wide) >> 4, cz = Math.floor(location.z + Math.sin(angle) * wide) >> 4;
  const key = `${realm.name}/${cx},${cz}`, spots = done.has(key) ? floorsOf(realm, cx, cz, key).filter(s => Math.abs(s.y - location.y) < 24) : [];
  return spots.length ? spots[Math.floor(Math.random() * spots.length)] : undefined;
});

if (DEEPENS) {
  every(10, () => {
    for (const player of everyone()) if (player.isValid && player.dimension.id.startsWith("kingdomsatwar:")) look(player);
  }, "Wer unter die Erde geht");
  // Wer sich seitwärts in einen Hang gräbt, ist schneller, als alle zehn Ticks jemand nachsieht
  world.afterEvents.playerBreakBlock.subscribe(({ player }) => {
    if (player.isValid && player.dimension.id.startsWith("kingdomsatwar:")) guard("Tiefe", look)(player);
  });
}
