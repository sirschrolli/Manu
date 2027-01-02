// Minecrafts Minen soll es nicht geben, so ist es auch in der Java-Mod. Bedrock kennt keinen Schalter dafür, und nach dem Biom fragt der Erzeuger hier nicht. Darum steckt in jedem
// neuen Chunk der Oberwelt ein Merkstein im Grundgestein (tools/kaw/mines.py). Er tickt, sobald der Chunk zum ersten Mal lebt; dann sieht dieses Script genau einmal nach, ob eine
// Mine hindurchführt, nimmt sie heraus und schließt ihre Gänge mit dem Fels ringsum. Danach ist der Merkstein Grundgestein.
//
// So trifft es nur Land, in dem noch niemand war: In älteren Welten gibt es dort keinen Merkstein, und setzt ein Spieler irgendwo den ersten Block, bevor der Chunk an der Reihe
// war, ist er damit erledigt – auch in den Nachbarn wird nie etwas angerührt, was schon erledigt ist. Liegt ein Stück der Mine in altem Land, bleibt sie ringsum stehen.
import { BlockTypes, BlockVolume, system, world } from "@minecraft/server";
import { block } from "../core/components.js";
import { everyoneIn } from "../core/everyone.js";
import { isNewLand } from "../core/lands.js";
import { guard, report } from "../core/time.js";
import { hasOldLand } from "./era.js";
import { raze } from "./fort.js";
import { SITES } from "./generated/sites.js";
import { tales } from "./grid.js";
import { groundAt, isNatural } from "./ground.js";
import { turn, work } from "./pace.js";
import { CELL, placesNear } from "./places.js";
import { fortHere } from "./vanilla.js";

/** Der Schalter: `false` lässt Minen stehen, der Merkstein wird dann einfach zu Grundgestein. */
export const AWAY = true;
const MARK = "kingdomsatwar:mine_mark", BEDROCK = "minecraft:bedrock", AIR = "minecraft:air", OVERWORLD = "minecraft:overworld";
let kinds;
/** Woran man eine Mine erkennt; was zu ihr gehört; was nur in einer Festung steht (hat sie jemand schon erkundet, bleibt sie, und ihre Türen und Regale gehören keiner Mine) */
const names = () => (kinds ??= Object.fromEntries(Object.entries({
  signs: "rail web oak_fence dark_oak_fence oak_planks dark_oak_planks mob_spawner", sure: "rail oak_fence dark_oak_fence",
  mine: "rail web oak_fence dark_oak_fence oak_planks dark_oak_planks torch mob_spawner iron_chain chain oak_log dark_oak_log",
  keep: "end_portal_frame bookshelf stone_bricks mossy_stone_bricks cracked_stone_bricks infested_stone_bricks iron_bars",
}).map(([key, list]) => [key, list.split(" ").map(name => `minecraft:${name}`).filter(id => BlockTypes.get(id))])));
const PLANKS = /:(?:dark_)?oak_planks$/, FENCE = /:(?:dark_)?oak_fence$/, LOG = /_log$/, LOOSE = /:(?:rail|web|torch)$/, SPAWNER = "minecraft:mob_spawner", COBBLE = /cobblestone$/;
/** Bis hierher reichen Minen; im Tafelland liegen sie auch dicht unter der Oberfläche */
const TOP = 62, MESA_TOP = 126, MESA = /mesa|badlands/;
/** Unter dieser Höhe wächst kein Baum, dessen Stamm man für einen Stützbalken halten könnte */
const NO_TREES = 50;
/** So viele Blöcke je Schritt (von den Gangstücken immer nur eins) */
const PART = 16;

const markOf = (cx, cz) => ({ x: cx * 16 + 8, y: -64, z: cz * 16 + 8 });
/** Wartet dieser Chunk noch? Nicht geladen oder schon erledigt: nein */
const waits = (dimension, cx, cz) => dimension.getBlock(markOf(cx, cz))?.typeId === MARK;
/** Chunks, in denen eine Mine war („cx cz“): Ein Rest ohne Schienen gehört dazu, wenn nebenan eine war */
const mines = new Set();

/** So hoch liegt der Boden mindestens, auf dem dieses Bauwerk steht: an den Ecken seines Kastens gemessen; ist dort nichts geladen, zur Sicherheit 40 */
function footOf(dimension, { x0, z0, x1, z1 }) {
  const all = [[x0, z0], [x1, z0], [x0, z1], [x1, z1]].map(([x, z]) => groundAt(dimension, x, z)?.y);
  return all.includes(undefined) ? 40 : Math.min(...all) - 4;
}

/** Gruft, Aquädukt und Abtei beginnen dreißig Blöcke unter der Oberfläche, und der Meeresgrund liegt auch so tief */
const SUNK = 36;
/** Was von uns in diesem Chunk steht (auch, was der Weltgenerator eben erst gesetzt hat und noch in keinem Verzeichnis steht): Kästen [x0, y0, z0, x1, y1, z1].
 *  `close`: unter einem Bauwerk an der Oberfläche nur so tief, wie es wirklich reicht */
function* ours(dimension, x, z, close = false) {
  const out = [], near = (b, y0, y1) => b.x0 <= x + 17 && b.x1 >= x - 2 && b.z0 <= z + 17 && b.z1 >= z - 2 && out.push([b.x0 - 2, y0 - 2, b.z0 - 2, b.x1 + 2, y1 + 3, b.z1 + 2]);
  const known = placesNear(dimension, { x: x + 8, z: z + 8 }, 140, undefined, true);
  for (const place of known) near(place.box, place.y + (place.spec?.box?.[1] ?? -20), place.y + (place.spec?.box?.[4] ?? 60));
  for (let cx = Math.floor((x - 224) / CELL); cx <= Math.floor((x + 96) / CELL); cx++) for (let cz = Math.floor((z - 224) / CELL); cz <= Math.floor((z + 96) / CELL); cz++) {
    for (const layer of ["land", "deep"]) {
      for (const found of yield* tales(dimension, layer, cx, cz)) {
        if (known.some(place => place.standing && place.kind === found.kind && Math.abs(place.x - found.x) < 12 && Math.abs(place.z - found.z) < 12)) continue;
        const spec = SITES[found.kind].variants[found.variant], parts = spec.parts ?? [spec], low = Math.min(...parts.map(p => p.box[1])), high = Math.max(...parts.map(p => p.box[4]));
        const { ground } = SITES[found.kind], sunk = ground === "rock" || (ground === "seabed" && !close) ? SUNK : 0;
        // (an der Oberfläche weiß die Vorhersage die Höhe nicht: lieber etwas mehr verschonen)
        if (found.y === undefined) near(found.box, (close ? footOf(dimension, found.box) : 40) + low - sunk, 320);
        else near(found.box, found.y + low, found.y + high);
      }
    }
  }
  return out;
}

/** Ist dieser Abschnitt ringsum von Fels umschlossen? Dann der Stein, der dort am häufigsten ist; sonst (er führt durch eine offene Höhle) undefined. */
function rockAround(dimension, [x0, y0, z0, x1, y1, z1]) {
  const count = new Map();
  let firm = 0, seen = 0;
  const look = (x, y, z) => {
    if ((x + y + z) & 1) return;
    const id = dimension.getBlock({ x, y, z })?.typeId;
    if (!id) return;
    seen++;
    if (!isNatural(id) || /water|lava/.test(id)) return;
    firm++;
    if (!/_ore$|dirt|gravel|sand$|clay|grass|bedrock|moss|mud/.test(id)) count.set(id, (count.get(id) ?? 0) + 1);
  };
  for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) {
    look(x, y0 - 1, z);
    look(x, y1 + 1, z);
  }
  const wide = x1 - x0 > z1 - z0;      // die Längsseiten des Gangs
  for (let y = y0; y <= y1; y++) {
    if (wide) for (let x = x0; x <= x1; x++) for (const z of [z0 - 1, z1 + 1]) look(x, y, z);
    else for (let z = z0; z <= z1; z++) for (const x of [x0 - 1, x1 + 1]) look(x, y, z);
  }
  if (!seen || firm < seen * 0.62) return undefined;
  return [...count].sort((a, b) => b[1] - a[1])[0]?.[0] ?? (y0 < 0 ? "minecraft:deepslate" : "minecraft:stone");
}

/** Ist das wirklich eine Mine? Schienen, oder Pfosten und Balken; ein einzelnes Brett zählt nur, wenn nebenan eine ist oder war. */
function isMine(dimension, cx, cz, at, low, high) {
  let rails = 0, posts = 0, beams = 0;
  for (const [, id] of at.values()) {
    if (id === "minecraft:rail") rails++;
    else if (FENCE.test(id)) posts++;
    else if (PLANKS.test(id)) beams++;
  }
  if (rails || (posts > 2 && beams > 1)) return true;
  for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) {
    if (!dx && !dz) continue;
    if (mines.has(`${cx + dx} ${cz + dz}`)) return true;
    const x = (cx + dx) * 16, z = (cz + dz) * 16;
    if (waits(dimension, cx + dx, cz + dz) && dimension.containsBlock(new BlockVolume({ x, y: low, z }, { x: x + 15, y: high, z: z + 15 }), { includeTypes: names().sure }, true)) return true;
  }
  return false;
}

/** So weit (Chunks) reicht eine Mine höchstens */
const SPAN = 5;
const MESAS = ["mesa", "mesa_plateau_stone", "mesa_bryce", "mesa_plateau"].map(name => `minecraft:${name}`), HIGH = ["minecraft:dark_oak_fence", "minecraft:rail"];
/** (unter 128 nimmt das Spiel keinen Kasten: climate.js) */
const AROUND = { boundingSize: { x: 256, y: 128, z: 256 } };
/** Reicht eine Mine des Tafellands bis hierher? Ihre Gänge machen an seinem Rand nicht halt: In der Savanne und am Fluss daneben liegen sie genauso hoch, dicht unter dem Gras und
 *  in den Hängen offen. (Gefragt wird der Weltsamen – das Tafelland selbst ist vielleicht noch gar nicht geladen.) */
function besideMesa(dimension, x, z) {
  if (!dimension.containsBlock(new BlockVolume({ x, y: TOP + 1, z }, { x: x + 15, y: MESA_TOP, z: z + 15 }), { includeTypes: HIGH }, true)) return false;
  return MESAS.some(id => {
    try {
      return !!dimension.calculateClosestBiomeFromSeed({ x: x + 8, y: 64, z: z + 8 }, id, AROUND);
    } catch {
      return false;                                        // (dieses Biom gibt es in dieser Welt nicht)
    }
  });
}
/** Kennt diese Mine schon jemand? In einer Welt, die es vor den Merksteinen gab, kann ein Stück von ihr in altem Land liegen. Dann bleibt sie auch hier stehen, sonst endeten die
 *  Gänge, durch die jemand geht, plötzlich im Fels. Gesucht wird von Chunk zu Chunk, solange Pfosten oder Schienen darin sind. */
function* isKnown(dimension, cx, cz, low, high) {
  const open = [[cx, cz]], seen = new Set([`${cx} ${cz}`]);
  for (let from = open.pop(); from; from = open.pop()) {
    for (let a = from[0] - 1; a <= from[0] + 1; a++) for (let b = from[1] - 1; b <= from[1] + 1; b++) {
      if (seen.has(`${a} ${b}`) || Math.abs(a - cx) > SPAN || Math.abs(b - cz) > SPAN) continue;
      seen.add(`${a} ${b}`);
      const x = a * 16, z = b * 16, fresh = isNewLand(dimension, { x: x + 8, y: 64, z: z + 8 });
      if (fresh === undefined || !dimension.containsBlock(new BlockVolume({ x, y: low, z }, { x: x + 15, y: high, z: z + 15 }), { includeTypes: names().sure }, true)) continue;
      if (!fresh) return true;
      open.push([a, b]);
    }
    yield;
  }
  return false;
}

/** Die Gänge: Alle fünf Blöcke steht ein Bogen aus zwei Pfosten und einem Balken; dazwischen ist der Gang drei breit und drei hoch. -> Kästen [x0, y0, z0, x1, y1, z1] */
function pieces(dimension, cx, cz, at) {
  const idAt = (a, b, c) => at.get(`${a} ${b} ${c}`)?.[1] ?? (a >> 4 === cx && c >> 4 === cz ? undefined : dimension.getBlock({ x: a, y: b, z: c })?.typeId) ?? "", out = new Map();
  for (const [p, id] of at.values()) {
    if (!PLANKS.test(id) || !FENCE.test(idAt(p.x, p.y - 1, p.z))) continue;
    for (const [dx, dz] of [[2, 0], [-2, 0], [0, 2], [0, -2]]) {
      if (!PLANKS.test(idAt(p.x + dx, p.y, p.z + dz)) || !FENCE.test(idAt(p.x + dx, p.y - 1, p.z + dz))) continue;
      const mx = p.x + dx / 2, mz = p.z + dz / 2, a = dx ? 1 : 2, b = dx ? 2 : 1;
      out.set(`${mx} ${p.y} ${mz} ${a}`, [mx - a, p.y - 2, mz - b, mx + a, p.y, mz + b]);
    }
  }
  return [...out.values()];
}

/** Nimmt aus einem Chunk heraus, was darin von einer Mine steckt. `gone()`: Der Chunk gehört inzwischen jemandem, sofort aufhören.
 *  Gibt zurück: { found, filled } – so viele Blöcke, so viele geschlossene Gangstücke; `later`: Es ist noch nicht klar, was hier verschwinden soll. */
export function* sweep(dimension, cx, cz, gone = () => false) {
  const x = cx * 16, z = cz * 16, { signs, mine, keep } = names(), done = { found: 0, filled: 0 };
  const mesa = MESA.test(dimension.getBiome({ x: x + 8, y: 70, z: z + 8 })?.id ?? "") || besideMesa(dimension, x, z);
  // Reicht eine Festung hierher, verschwindet sie zuerst (fort.js)
  const fort = fortHere(dimension, cx, cz, waits);
  if (fort === undefined) return { ...done, later: true };
  if (fort) {
    const own = yield* ours(dimension, x, z, true), spared = p => own.some(b => p.x >= b[0] && p.x <= b[3] && p.y >= b[1] && p.y <= b[4] && p.z >= b[2] && p.z <= b[5]);
    done.fort = yield* raze(dimension, cx, cz, spared, gone);
    if (gone()) return done;
  }
  for (const [low, high] of mesa ? [[-63, TOP], [TOP + 1, MESA_TOP]] : [[-63, TOP]]) {
    const all = new BlockVolume({ x, y: low, z }, { x: x + 15, y: high, z: z + 15 });
    if (!dimension.containsBlock(all, { includeTypes: signs }, true)) continue;
    yield;
    const own = yield* ours(dimension, x, z), spared = p => own.some(b => p.x >= b[0] && p.x <= b[3] && p.y >= b[1] && p.y <= b[4] && p.z >= b[2] && p.z <= b[5]);
    yield;
    if (gone()) return done;
    if (dimension.containsBlock(all, { includeTypes: keep }, true)) {
      let fort = false;
      for (const p of dimension.getBlocks(all, { includeTypes: keep }, true).getBlockLocationIterator()) if ((fort = !spared(p))) break;
      if (fort) continue;
    }
    const at = new Map();
    for (const p of dimension.getBlocks(all, { includeTypes: mine }, true).getBlockLocationIterator()) if (!spared(p)) at.set(`${p.x} ${p.y} ${p.z}`, [p, dimension.getBlock(p).typeId]);
    // Ein Stamm gehört nur in der Tiefe dazu, ein Käfig nur, wenn er nicht auf den Bruchsteinen eines Verlieses steht
    for (const [k, [p, id]] of at) if (LOG.test(id) ? p.y >= NO_TREES : id === SPAWNER && COBBLE.test(dimension.getBlock({ x: p.x, y: p.y - 1, z: p.z })?.typeId ?? "")) at.delete(k);
    if (!at.size || !isMine(dimension, cx, cz, at, low, high)) continue;
    if (hasOldLand() && (yield* isKnown(dimension, cx, cz, low, high))) continue;
    if (mines.size > 4000) mines.clear();
    mines.add(`${cx} ${cz}`);
    yield;
    const holes = [AIR, "minecraft:water", "minecraft:flowing_water", ...mine], sections = pieces(dimension, cx, cz, at);
    // (jeder Würfel, in dem sich etwas ändert, wird auf den Geräten in der Nähe neu gezeichnet: warten, bis sie Luft haben)
    yield* turn(dimension, x + 8, z + 8, new Set([...at.values()].map(([p]) => p.y >> 4)).size);
    for (let i = 0; i < sections.length; i++) {
      yield;
      if (gone()) return done;
      const [x0, y0, z0, x1, y1, z1] = sections[i];
      // (niemand wird eingemauert)
      if (everyoneIn(dimension.id).some(({ location: at }) => at.x > x0 - 1 && at.x < x1 + 2 && at.y > y0 - 2 && at.y < y1 + 1 && at.z > z0 - 1 && at.z < z1 + 2)) continue;
      const rock = !(own.length && spared({ x: x0, y: y0, z: z0 })) && rockAround(dimension, sections[i]);
      if (!rock) continue;
      // Ragt das Stück in einen Chunk, der schon erledigt oder nicht geladen ist: nur unseren Teil
      const free = [x0, x1].every(a => [z0, z1].every(c => (a >> 4 === cx && c >> 4 === cz) || waits(dimension, a >> 4, c >> 4)));
      const [a0, a1, c0, c1] = free ? [x0, x1, z0, z1] : [Math.max(x0, x), Math.min(x1, x + 15), Math.max(z0, z), Math.min(z1, z + 15)];
      if (a0 <= a1 && c0 <= c1) dimension.fillBlocks(new BlockVolume({ x: a0, y: y0, z: c0 }, { x: a1, y: y1, z: c1 }), rock, { blockFilter: { includeTypes: holes } });
      done.filled++;
    }
    // Der Rest, Block für Block: erst, was lose aufliegt (sonst fiele es als Gegenstand herunter), dann das Holz
    const rest = [...at.values()].sort((a, b) => LOOSE.test(b[1]) - LOOSE.test(a[1]));
    for (let i = 0; i < rest.length; i++) {
      if (i % PART === 0) {
        yield;
        if (gone()) return done;
      }
      const [p, id] = rest[i], now = dimension.getBlock(p);
      if (now?.typeId === id) now.setType(AIR);
    }
    done.found += at.size;
    // Truhen auf Schienen, und was beim Räumen doch abfiel
    for (const thing of dimension.getEntities({ location: { x, y: low, z }, volume: { x: 16, y: high - low, z: 16 } })) {
      const loose = thing.typeId === "minecraft:item" && mine.includes(thing.getComponent("minecraft:item")?.itemStack.typeId);
      if ((loose || thing.typeId === "minecraft:chest_minecart") && !spared(thing.location)) thing.remove();
    }
    yield;
  }
  return done;
}

/** Chunks, die an die Reihe kommen, einer nach dem anderen; „cx cz“ -> { dimension, cx, cz, gone } */
const queue = new Map();
let busy = false;
/** Für Proben: was bisher geschah; `hold.on` lässt die Merksteine warten */
export const tally = { chunks: 0, mines: 0, found: 0, filled: 0, forts: 0 }, hold = { on: false };
function* clear() {
  while (queue.size) {
    const [key, one] = queue.entries().next().value, { dimension, cx, cz } = one;
    try {
      const { found, filled, fort = 0, later } = AWAY && waits(dimension, cx, cz) ? yield* sweep(dimension, cx, cz, () => one.gone) : { found: 0, filled: 0 };
      if (later) {
        // (der Merkstein bleibt und meldet sich in zwei, drei Sekunden wieder)
        queue.delete(key);
        yield;
        continue;
      }
      if (waits(dimension, cx, cz)) dimension.setBlockType(markOf(cx, cz), BEDROCK);
      tally.chunks++;
      tally.mines += found ? 1 : 0;
      tally.found += found;
      tally.filled += filled;
      tally.forts += fort;
    } catch (error) {
      // (schon wieder fort: Der Merkstein bleibt und meldet sich beim nächsten Mal)
      if (!/Unloaded|OutOfWorld/.test(String(error))) {
        report("Mine", error);
        dimension.getBlock(markOf(cx, cz))?.setType(BEDROCK);
      }
    }
    queue.delete(key);
    yield;
  }
}
block(MARK, { onTick: ({ block: { location: { x, z } }, dimension }) => {
  const cx = x >> 4, cz = z >> 4, key = `${cx} ${cz}`;
  if (hold.on || queue.has(key)) return;
  queue.set(key, { dimension, cx, cz, gone: false });
  if (busy) return;
  busy = true;
  work(clear(), "Minen").finally(() => (busy = false));
} });
/** Wartet (höchstens zwanzig Sekunden), bis in diesen Chunks („cx,cz“, geladen) nachgesehen ist, ob eine Mine hindurchführt: Ihre Schienen und Balken sind dann fort und sehen nicht
 *  mehr nach jemandem aus, der hier wohnt (torn.js: `lived`) */
export async function swept(dimension, keys) {
  for (let i = 0; i < 40 && keys.some(key => waits(dimension, ...key.split(",").map(Number))); i++) await system.waitTicks(10);
}
// Hier baut schon jemand: Der Chunk ist erledigt, für immer – das steht in der Welt selbst, nicht nur im Gedächtnis
world.afterEvents.playerPlaceBlock.subscribe(guard("Minen: hier wird gebaut", ({ block: { location: { x, z } }, dimension }) => {
  if (dimension.id !== OVERWORLD) return;
  const cx = x >> 4, cz = z >> 4, one = queue.get(`${cx} ${cz}`);
  if (one) one.gone = true;
  if (waits(dimension, cx, cz)) dimension.setBlockType(markOf(cx, cz), BEDROCK);
}));
