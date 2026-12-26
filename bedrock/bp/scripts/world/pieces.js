// Minecrafts Dorfhäuser wiedererkennen. In einem alten Dorf hat vielleicht längst jemand gebaut – angefasst werden darf nur, was wirklich zum Dorf gehört.
// Darum lernt diese Datei die Häuser erst kennen: Das Spiel stellt jedes irgendwo im Nichts einmal auf (`placeJigsaw`, das kann es von selbst), wir sehen es
// uns an und räumen es wieder weg. Danach wird im Dorf nach genau diesen Häusern gesucht, Block für Block; was nicht passt, ist von jemand anderem.
//
//   const pieces = await learn("plains");                              // 1 bis 2 Millisekunden je Haus, einmal je Spielsitzung
//   const found = yield* recognise(blocks, pieces, rest);              // [{ piece, x, y, z, cells: [[x, y, z, Art] …], hits }]
//
// `blocks`: Map(place(x, y, z) -> Art) aller Blöcke im Dorf, die nicht zum gewachsenen Land gehören.
import { BlockVolume, world } from "@minecraft/server";
import { breath } from "./heal.js";
import { withLoaded } from "./load.js";
import { work } from "./pace.js";

/** Die Werkstatt: weit draußen in der Leere, wo nie jemand hinkommt */
const SHOP = { world: "kingdomsatwar:the_void", x: 20000, y: 100, z: 20000, half: 48 };
/** Sorte -> [Verbindungsstelle, an der das Spiel ansetzt, so oft wird gewürfelt]. (Manches Haus kommt nur einmal in vierhundert Würfen: Ein Eishaus blieb so stehen.) */
const POOLS = { houses: ["building_entrance", 1000], town_centers: ["bottom", 160], decor: ["bottom", 60] };

/** Verwandte Blöcke: Das Spiel würfelt beim Bauen (bemooster Stein, andere Feldfrüchte), und Zeit und Leute verändern manches. */
const KIN = [
  [/^mossy_(cobblestone.*)$/, "$1"], [/^(?:wheat|carrots|potatoes|beetroot|pumpkin_stem|melon_stem)$/, "crop"], [/^stone_stairs$|^mossy_cobblestone_stairs$/, "cobblestone_stairs"],
  [/^(?:farmland|dirt|grass_block|grass_path|coarse_dirt|podzol)$/, "soil"], [/^flowing_(water|lava)$/, "$1"], [/^(?:seagrass|kelp)$/, "water"], [/^lit_(furnace|smoker|blast_furnace)$/, "$1"], [/^colored_torch_.*$/, "torch"],
];
const kins = new Map();
export function kin(id) {
  let found = kins.get(id);
  if (found === undefined) {
    found = id.replace("minecraft:", "");
    for (const [test, to] of KIN) if (test.test(found)) found = found.replace(test, to);
    kins.set(id, found);
  }
  return found;
}
/** Was es ohnehin überall gibt oder was von selbst wächst, beweist nichts */
const COMMON = /^(?:air|soil|water|sand|sandstone|snow|snow_layer|gravel|stone|clay|.*(?:_leaves|_grass|_tulip|_bluet|_daisy|_bush|_mushroom|_orchid)|fern|dandelion|poppy|cornflower|allium|deadbush|cactus|vine|crop|sea_pickle)$/;
const common = new Map();
const plain = what => {
  let found = common.get(what);
  if (found === undefined) common.set(what, (found = COMMON.test(what)));
  return found;
};

/** Ein Ort als Zahl (für Höhen von -64 bis 447 und die ganze Welt) */
export const place = (x, y, z) => ((x + 2097152) * 4194304 + (z + 2097152)) * 512 + (y + 64);
/** … und zurück: [x, y, z] */
export const whence = at => {
  const column = Math.floor(at / 512);
  return [Math.floor(column / 4194304) - 2097152, (at % 512) - 64, (column % 4194304) - 2097152];
};

// ------------------------------------------------------------------------------------------------ Lernen
const learned = new Map();
/** Lernt alle Häuser einer Bauart kennen (plains, desert, savanna, snowy, taiga). `tell(anteil)` erfährt, wie weit es ist. */
export function learn(style, tell = () => {}) {
  if (!learned.has(style)) {
    const lesson = study(style, tell);
    learned.set(style, lesson);
    lesson.catch(() => learned.delete(style));
  }
  return learned.get(style);
}

async function study(style, tell) {
  const dimension = world.getDimension(SHOP.world), { x, z, half } = SHOP, pieces = [];
  await withLoaded(dimension, { x0: x - half - 32, z0: z - half - 32, x1: x + half + 31, z1: z + half + 31 }, () => work((function* () {
    const rest = breath(4), all = Object.values(POOLS).reduce((n, [, rounds]) => n + rounds, 0);
    let done = 0;
    for (const [pool, [joint, rounds]] of Object.entries(POOLS)) {
      // (je öfter nichts Neues kam, desto sicherer ist alles beisammen)
      for (let k = 0, stale = 0; k < rounds && stale < 60 + rounds * 0.3; k++, stale++) {
        const piece = specimen(dimension, style, pool, joint, k);
        if (piece && !pieces.some(other => same(other, piece))) {
          pieces.push(piece);
          stale = 0;
        }
        yield* rest();
        if (k % 20 === 0) tell((done + k) / all);
      }
      done += rounds;
    }
  })(), "Häuser lernen"), "ruine");
  return pieces;
}

/** Dasselbe Haus noch einmal? Heuhaufen, Melonen und Wasser liegen jedes Mal ein wenig anders. */
function same(a, b) {
  if (a.pool !== b.pool || a.size[1] !== b.size[1] || Math.min(a.size[0], a.size[2]) !== Math.min(b.size[0], b.size[2]) || Math.max(a.size[0], a.size[2]) !== Math.max(b.size[0], b.size[2])) return false;
  let off = 0;
  for (const what of new Set([...Object.keys(a.many), ...Object.keys(b.many)])) if (!plain(what) && !HEAPS.test(what)) off += Math.abs((a.many[what] ?? 0) - (b.many[what] ?? 0));
  return off <= 2;
}
const HEAPS = /^(?:hay_block|melon_block|pumpkin|carved_pumpkin|lit_pumpkin|blue_ice|packed_ice|torch|water|lava|cobblestone)$/;

/** Stellt ein Haus auf, sieht es sich an und räumt es wieder weg. Welches kommt, hängt nur an der Stelle. */
function specimen(dimension, style, pool, joint, k) {
  const { half } = SHOP, x = SHOP.x - half + ((k * 7) % (2 * half)), z = SHOP.z - half + ((k * 13 + (k >> 4)) % (2 * half));
  let box;
  try {
    box = world.structureManager.placeJigsaw(`minecraft:village/${style}/${pool}`, `minecraft:${joint}`, 1, dimension, { x, y: SHOP.y, z }, { includeEntities: false });
  } catch {
    return undefined;                                                      // (nicht jedes Stück hat diese Verbindungsstelle)
  }
  const { min, max } = box, volume = new BlockVolume(min, max), cells = [], many = {};
  try {
    if (volume.getCapacity() > 32768) return undefined;
    for (const at of dimension.getBlocks(volume, { excludeTypes: ["minecraft:air"] }, true).getBlockLocationIterator()) {
      const what = kin(dimension.getBlock(at).typeId);
      cells.push([at.x - min.x, at.y - min.y, at.z - min.z, what]);
      many[what] = (many[what] ?? 0) + 1;
    }
  } finally {
    dimension.fillBlocks(volume, "minecraft:air", { ignoreChunkBoundErrors: true });
  }
  // (Ein Baum auf dem Dorfplatz gehört zum Bauplan und bleibt trotzdem stehen)
  const tree = Object.entries(many).some(([what, n]) => what.endsWith("_leaves") && n > 12);
  return cells.length ? { pool, style, tree, size: [max.x - min.x + 1, max.y - min.y + 1, max.z - min.z + 1], cells, many } : undefined;
}

// ------------------------------------------------------------------------------------------------ Wiedererkennen
/** Dasselbe Haus, eine Vierteldrehung weiter */
const turned = ({ size: [w, h, l], cells, ...rest }) => ({ ...rest, size: [l, h, w], cells: cells.map(([x, y, z, what]) => [l - 1 - z, y, x, what]) });

/** So viele Blöcke einer Art taugen je Haus als Anker (gleichmäßig verteilt): Steht das Haus zum größten Teil noch, trifft einer davon auf jeden Fall. */
const ANCHORS = 9;
/**
 * Sucht jedes gelernte Haus im Dorf: an jeder Stelle, an der sein seltenster Block vorkommt, und in allen vier Richtungen. Neben einem Wald sind das leicht
 * hunderttausend Stellen. Darum liegt das Dorf dafür als Raster aus Zahlen da: Eine davon zu lesen, kostet einen Bruchteil dessen, was eine Map verlangt.
 */
export function* recognise(blocks, pieces, rest) {
  const numbers = new Map(), where = [undefined], spots = [], from = [Infinity, Infinity, Infinity], to = [-Infinity, -Infinity, -Infinity], found = [];
  for (const piece of pieces) for (const what of Object.keys(piece.many)) if (!plain(what) && !numbers.has(what)) {
    numbers.set(what, where.length);
    where.push([]);
  }
  for (const [at, what] of blocks) {
    const number = numbers.get(what);
    if (!number) continue;
    const [x, y, z] = whence(at);
    spots.push(x, y, z, number);
    for (const [i, v] of [x, y, z].entries()) {
      if (v < from[i]) from[i] = v;
      if (v > to[i]) to[i] = v;
    }
    if (spots.length % 2000 === 0) yield* rest();
  }
  if (!spots.length) return [];
  // (der Rand ist so breit wie das größte Haus: Was über eine Kante hinausragt, trifft auf Leere und nicht auf die nächste Reihe)
  const tall = Math.max(...pieces.map(piece => piece.size[1])), broad = Math.max(...pieces.map(piece => Math.max(piece.size[0], piece.size[2])));
  const high = to[1] - from[1] + 1 + tall, long = to[2] - from[2] + 1 + broad, grid = new (where.length < 256 ? Uint8Array : Uint16Array)((to[0] - from[0] + 1 + broad) * long * high);
  for (let i = 0; i < spots.length; i += 4) {
    const at = ((spots[i] - from[0] + broad) * long + spots[i + 2] - from[2] + broad) * high + spots[i + 1] - from[1] + tall;
    grid[at] = spots[i + 3];
    where[spots[i + 3]].push(at);
    if (i % 4000 === 0) yield* rest();
  }
  const count = what => where[numbers.get(what)].length;
  let looked = 0;
  for (const piece of pieces) {
    const telling = piece.cells.filter(cell => !plain(cell[3])).length;
    if (telling < 4) continue;
    // Gibt es im ganzen Dorf genug von seinen Blöcken? Sonst muss man gar nicht erst suchen (ein Wald voller Stämme sieht jeder Hausecke ähnlich)
    const need = telling < 12 ? 0.74 : telling < 40 ? 0.8 : 0.6;
    if (Object.entries(piece.many).reduce((n, [what, many]) => n + (plain(what) ? 0 : Math.min(many, count(what))), 0) < telling * need) continue;
    // Woran man es am schnellsten erkennt: an den Arten, die hier wie dort am seltensten sind (fehlt der einen Laterne ihr Kopf, verrät sie ihr Pfahl)
    const signs = Object.entries(piece.many).map(([what, n]) => [what, plain(what) ? 0 : Math.min(n, ANCHORS) * count(what)]).filter(([, n]) => n).sort((a, b) => a[1] - b[1]).slice(0, telling < 12 ? 3 : 2).map(([what]) => numbers.get(what));
    let shape = piece;
    for (let turn = 0; turn < 4; turn++, shape = turned(shape)) {
      const goods = [], kinds = [], tried = new Set();
      for (const [x, y, z, what] of shape.cells) if (!plain(what)) {
        goods.push((x * long + z) * high + y);
        kinds.push(numbers.get(what));
      }
      // Erst eine Stichprobe, dann das ganze Haus. In der Stichprobe kommt zuerst, was selten ist: So fällt das Falsche am schnellsten durch.
      const step = Math.max(1, Math.floor(goods.length / 14)), sample = goods.map((away, i) => [away, kinds[i]]).filter((_, i) => i % step === 0).sort((a, b) => where[a[1]].length - where[b[1]].length);
      const aways = sample.map(one => one[0]), wants = sample.map(one => one[1]), many = aways.length, may = Math.floor(many - many * (need - 0.1) + 1e-9), most = Math.floor(goods.length * (1 - need) + 1e-9);
      yield* rest();
      for (const sign of signs) {
        const cells = goods.filter((_, i) => kinds[i] === sign), every = Math.max(1, cells.length / ANCHORS);
        for (let k = 0; k < cells.length; k += every) {
          const anchor = cells[Math.floor(k)];
          for (const at of where[sign]) {
            const base = at - anchor;
            if (++looked % 64 === 0) yield* rest();
            let miss = 0;
            for (let i = 0; i < many; i++) if (grid[base + aways[i]] !== wants[i] && ++miss > may) break;
            if (miss > may || tried.has(base)) continue;
            tried.add(base);
            miss = 0;
            for (let i = 0; i < goods.length; i++) if (grid[base + goods[i]] !== kinds[i] && ++miss > most) break;
            if (miss <= most) found.push({ piece, shape, base, hits: goods.length - miss, share: 1 - miss / goods.length });
          }
        }
      }
    }
  }
  // Mehrere Häuser passen auf dieselbe Stelle? Das mit den meisten Treffern gewinnt. (Außer es passt haargenau und bringt Neues: Ein Dorfplatz wird mit einem
  // seiner Nachbarhäuser gelernt, und im Dorf steht daneben vielleicht ein anderes)
  found.sort((a, b) => b.hits * b.share - a.hits * a.share);
  const used = new Set(), out = [];
  for (const { piece, shape, base, hits, share } of found) {
    const column = Math.floor(base / high), y = (base % high) + from[1] - tall, z = (column % long) + from[2] - broad, x = Math.floor(column / long) + from[0] - broad;
    const cells = shape.cells.map(([dx, dy, dz, what]) => [x + dx, y + dy, z + dz, what]), mine = cells.filter(cell => blocks.get(place(cell[0], cell[1], cell[2])) === cell[3]).map(cell => place(cell[0], cell[1], cell[2]));
    const fresh = mine.reduce((n, at) => n + (used.has(at) ? 0 : 1), 0);
    if (fresh < mine.length * 0.6 && !(share >= 0.92 && fresh >= 4) && !(piece.pool === "town_centers" && fresh >= 15)) continue;
    for (const at of mine) used.add(at);
    out.push({ piece, x, y, z, size: shape.size, cells, hits, share });
    yield* rest();
  }
  return out;
}
/** Für Proben */
export const lessons = learned;
