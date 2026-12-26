// Der Rand älteren Landes, wo der Weltgenerator früher anderes setzte als heute (grid.js: `tales`). Auf demselben Fleck kann dann zweierlei stehen: im alten Land ein Stück von dem, was
// eine frühere Lostabelle dort vorsah, gleich daneben im neuen ein Stück von dem, was heute dort stünde. Die Regel:
//   – Was in altem Land steht, hat vielleicht schon jemand gesehen: Es bleibt immer, und was ihm im neuen fehlt, wird ergänzt.
//   – Das andere verschwindet, aber nur aus Chunks, die sicher neu sind (`isFresh`), und nur, wenn noch nie jemand in Sichtweite war (`remember`). Darum wird vorausgesehen.
//   – Im Zweifel bleiben beide. Jedes wird dann nur dort ergänzt, wo das andere nicht steht (yard.js: `repair`).
//   – Steht in altem Land etwas, das der Bauhof gebaut hat (bis 1.0.3 alles), und müsste das neue dort hinein, bliebe es für immer halb: Dann weicht es ebenso.
//   – Stand das frühere schon im Verzeichnis, kennt es jemand. Fehlt ihm nun ein Chunk, den das Spiel nie gesichert hat (er entsteht neu, mit einem Stück des anderen darin), wird es
//     wieder ganz, auch wenn jemand in der Nähe ist – aber erst, wenn er weit genug weg ist, es nicht mit anzusehen.
//
//   await decided(dimension, cx, cz)      // ist für dieses Feld entschieden, was bleibt? (yard.js wartet darauf, bevor er etwas ergänzt)
import { system, world } from "@minecraft/server";
import { everyoneIn } from "../core/everyone.js";
import { book } from "../core/store.js";
import { every, report } from "../core/time.js";
import { register } from "./anchors.js";
import { landAt } from "./climate.js";
import { hasOldLand, isFresh } from "./era.js";
import { PUZZLE } from "./generated/puzzle.js";
import { SITES } from "./generated/sites.js";
import { beside, cornerOf, tales } from "./grid.js";
import { DEEP } from "./layers.js";
import { NotNow, trace, withLoaded } from "./load.js";
import { work } from "./pace.js";
import { CELL, cellPlaces, hasOpenRim, isSettled, Place, placesNear, STANDING, strike } from "./places.js";
import { raze } from "./remains.js";
import { glimpse, marksOf, missing, stands } from "./torn.js";

const OVERWORLD = "minecraft:overworld";
/** So weit wird vorausgesehen; so nah war jemand, dass er etwas gesehen haben kann; wohin er in so vielen Sekunden unterwegs ist, zählt mit */
const AHEAD = 512, SIGHT = 160, SOON = 8;
/** So weit kann ein Bauwerk über sein Feld hinausragen */
const OVER = 100;
/** Nie vor seinen Augen: Näher als so viele Blöcke geschieht nichts, dann wird nach so vielen Ticks wieder nachgesehen */
const EYES = 80, AGAIN = 200;
/** BOTH: beide bleiben (es war schon jemand nah); DONE: eins ist fort; LATER: jetzt nicht */
const BOTH = 1, DONE = 2, LATER = 3;
/** „Feld/Schicht“ -> BOTH, DONE oder LATER; wo es nichts zu entscheiden gab, steht nichts. „Feld/nah“ -> 1: Bevor entschieden war, kam schon jemand in Sichtweite */
const decisions = book("kaw:grenzen", () => ({}));
const wasNear = (cx, cz) => Boolean(decisions.data[`${cx},${cz}/nah`]);
const LAYERS = ["land", "deep"];
/** Hat der Bauhof das Feld in dieser Ausgabe schon erledigt (davor fragt er immer hier), ist es ein für alle Mal entschieden: Was alt ist, bleibt alt, was neu ist, neu. So kostet
 *  altes Land beim nächsten Besuch nichts mehr. */
const closed = (cx, cz) => isSettled("overworld", cx, cz) && !hasOpenRim("overworld", cx, cz) && !LAYERS.some(layer => decisions.data[`${cx},${cz}/${layer}`] === LATER);

/** Ungefähr in welcher Höhe der Generator ein Bauwerk ansetzte, und wie weit darunter und darüber man es suchen muss (auf altem Land zählen auch Baumkronen) */
export function* levelOf(dimension, { kind, y, start: [x, z] }) {
  const { ground, variants } = SITES[kind];
  if (y !== undefined) return [y + 1 - Math.min(...variants.map(v => v.box[1])), [-4, 4]];
  if (ground === "water") return [63, [-2, 2]];
  if (ground === "seabed") return [63, [-56, 1]];
  return [((yield* landAt(dimension, x, z))?.y ?? 70) + (ground === "rock" ? -30 : 1), [-32, 8]];
}
const keysOf = function* ({ x0, z0, x1, z1 }) {
  for (let cx = x0 >> 4; cx <= x1 >> 4; cx++) for (let cz = z0 >> 4; cz <= z1 >> 4; cz++) yield `${cx},${cz}`;
};
/** Das Stück eines Kastens, das in diesem Chunk liegt */
const part = (box, key) => {
  const [cx, cz] = key.split(",").map(Number);
  return { x0: Math.max(box.x0, cx * 16), z0: Math.max(box.z0, cz * 16), x1: Math.min(box.x1, cx * 16 + 15), z1: Math.min(box.z1, cz * 16 + 15) };
};
const meets = (a, b) => a.x0 <= a.x1 && a.z0 <= a.z1 && a.x0 <= b.x1 && a.x1 >= b.x0 && a.z0 <= b.z1 && a.z1 >= b.z0;
const away = ({ x0, z0, x1, z1 }) => Math.min(...everyoneIn(OVERWORLD).map(({ location: { x, z } }) => Math.hypot(Math.max(x0 - x, 0, x - x1), Math.max(z0 - z, 0, z - z1))));

/** Steht in diesen Chunks etwas davon? { shape: Place, keys: Set der Chunks, in denen man es erkennt, marks } oder undefined. Alles muss geladen sein. */
export function* found(dimension, told, cx, cz, keys) {
  const { kind, variant, q, x, z } = told, known = [...cellPlaces("overworld", cx, cz)].find(p => p.standing && p.kind === kind && (p.entry.v ?? 0) === variant && Math.hypot(p.x - x, p.z - z) < 12);
  let shape = known, marks;
  if (known) marks = yield* marksOf(known);
  else {
    const [y, range] = yield* levelOf(dimension, told), guess = new Place("overworld", `${cx},${cz}`, { k: kind, v: variant, p: [x, y, z], q, s: STANDING });
    marks = yield* marksOf(guess);
    const lift = yield* glimpse(guess, marks, new Set([...marks.keys()].filter(key => !keys.has(key))), range);
    if (lift === undefined) return undefined;
    shape = new Place("overworld", `${cx},${cz}`, { ...guess.entry, p: [x, y + lift, z] });
    marks = yield* marksOf(shape);
  }
  const there = new Set([...marks].filter(([key, list]) => keys.has(key) && !missing(stands(dimension, list) ?? 0, list)).map(([key]) => key));
  return there.size ? { shape, known, marks, keys: there } : undefined;
}

/** Entscheidet eine Schicht eines Felds: Nummer der Entscheidung, oder undefined, wenn dort nicht zweierlei steht. */
async function choose(dimension, cx, cz, layer) {
  const [now, ...before] = (await work(tales(dimension, layer, cx, cz), "Vorhersage")).filter(told => told.natural);
  // (das Neueste steht vorn: Setzt diese Fassung hier nichts, gibt es nichts zu entscheiden)
  if (now?.edition !== PUZZLE.edition) return undefined;
  const others = placesNear(dimension, { x: (now.box.x0 + now.box.x1) / 2, z: (now.box.z0 + now.box.z1) / 2 }, 320, undefined, true)
    .filter(p => p.standing && DEEP.has(p.kind) === DEEP.has(now.kind) && meets(p.box, now.box) && !(p.kind === now.kind && Math.hypot(p.x - now.x, p.z - now.z) < 12));
  if (!before.length && !others.length) return undefined;
  const all = [now, ...before].map(told => told.box), box = { x0: Math.min(...all.map(b => b.x0)), z0: Math.min(...all.map(b => b.z0)), x1: Math.max(...all.map(b => b.x1)), z1: Math.max(...all.map(b => b.z1)) };
  const known = [...cellPlaces("overworld", cx, cz)].some(p => p.standing && p.entry.e !== undefined && before.some(was => p.kind === was.kind && (p.entry.v ?? 0) === was.variant));
  const watched = () => (known ? away(now.box) < EYES && LATER : (wasNear(cx, cz) || away(now.box) < SIGHT) && BOTH);
  if (watched()) return watched();
  return withLoaded(dimension, { x0: box.x0 - 16, z0: box.z0 - 16, x1: box.x1 + 16, z1: box.z1 + 16 }, async () => {
    // (die Anker melden sich, und Pflanzen und Marken kommen als Letztes)
    await system.waitTicks(60);
    const fresh = new Set([...keysOf(box)].filter(key => isFresh(dimension, ...key.split(",").map(Number)))), old = new Set([...keysOf(box)].filter(key => !fresh.has(key)));
    if (!old.size || !fresh.size) return undefined;
    // (was in altem Land steht, die jüngste Fassung zuerst; alles davon bleibt)
    let was, there;
    for (const told of before) if ((there = await work(found(dimension, told, cx, cz, old), "Rand"))) {
      was = told;
      break;
    }
    const rival = there ? undefined : others.find(p => [...old].some(key => meets(part(now.box, key), p.box)));
    const here = (there || rival) && (await work(found(dimension, now, cx, cz, fresh), "Rand"));
    if (!here) return undefined;
    if (watched()) return watched();
    trace("Rand", `${cx},${cz}`, there ? `${was.kind}/${was.variant}` : rival.kind, there?.keys.size ?? "vom Bauhof", "bleibt", `${now.kind}/${now.variant}`, here.keys.size, "weicht");
    // (wo nie jemand war, kann auch niemand wohnen: Schienen und Truhen darin sind dann aus einer Mine von Minecraft)
    const gone = await raze(here.shape, fresh, there?.known ?? there?.shape, { untouched: !wasNear(cx, cz) });
    if (!gone) return BOTH;
    if (here.known) strike("overworld", cx, cz, here.known.key.split("/")[1]);
    if (!there) return DONE;
    // Was im neuen Teil fehlt, ergänzt der Bauhof
    const place = there.known ?? register("overworld", { kind: was.kind, variant: was.variant, q: was.q, cx, cz, origin: there.shape });
    if (place) {
      for (const key of fresh) if (there.marks.has(key) && !place.entry.c?.includes(key) && missing(stands(dimension, there.marks.get(key)) ?? 0, there.marks.get(key))) (place.entry.c ??= []).push(key);
      place.save();
    }
    return DONE;
  }, "rand");
}

const running = new Map(), later = new Map();
/** Steht in diesem Feld noch aus, was bleibt? */
export const pending = (cx, cz) => later.has(`${cx},${cz}`);
/** Entscheidet ein Feld, wenn es noch offen ist. In Welten ohne älteres Land ist das sofort erledigt. */
export function decided(dimension, cx, cz) {
  if (!hasOldLand() || !beside(cx, cz) || closed(cx, cz)) return Promise.resolve();
  const field = `${cx},${cz}`;
  if (later.get(field) > system.currentTick) return Promise.resolve();
  let task = running.get(field);
  if (!task) {
    task = (async () => {
      for (const layer of LAYERS) {
        const key = `${field}/${layer}`, before = decisions.data[key];
        if (before && before !== LATER) continue;
        let how;
        try {
          how = await choose(dimension, cx, cz, layer);
        } catch (error) {
          // (gerade ist zu viel anderes geladen: später noch einmal. Ging etwas schief, bleibt beides)
          if (error instanceof NotNow) how = LATER;
          else {
            report("Rand des alten Landes", error);
            how = BOTH;
          }
        }
        if (how) decisions.data[key] = how;
        else delete decisions.data[key];
        if (how !== before) decisions.touch();
        if (how === LATER) {
          later.set(field, system.currentTick + AGAIN);
          running.delete(field);
          return;
        }
      }
      later.delete(field);
      // (steht fest, was bleibt, braucht niemand mehr zu wissen, wer in der Nähe war)
      if (!wasNear(cx, cz)) return;
      delete decisions.data[`${field}/nah`];
      decisions.touch();
    })();
    running.set(field, task);
  }
  return task;
}
/** Für Proben: was hier entschieden wurde */
export const decision = (cx, cz, layer) => decisions.data[`${cx},${cz}/${layer}`] ?? 0;
/** Stehen auf demselben Fleck zwei Bauwerke des Generators? Dann das andere */
export const twin = place => {
  const corner = cornerOf(place.kind, place.entry.v ?? 0, place.turn, place), [cx, cz] = place.key.split("/")[0].split(",").map(Number);
  return corner && [...cellPlaces("overworld", cx, cz)].find(p => p.id !== place.id && p.standing && DEEP.has(p.kind) === DEEP.has(place.kind) && cornerOf(p.kind, p.entry.v ?? 0, p.turn, p) === corner);
};

const cell = v => Math.floor(v / CELL);
/** Merkt sich, welche noch offenen Felder jemand schon gesehen haben kann */
function remember({ location: { x, z } }) {
  const far = SIGHT + OVER;
  for (let cx = cell(x - far); cx <= cell(x + far); cx++) for (let cz = cell(z - far); cz <= cell(z + far); cz++) {
    const field = `${cx},${cz}`;
    if ((running.has(field) && !later.has(field)) || wasNear(cx, cz) || !beside(cx, cz) || closed(cx, cz)) continue;
    if (Math.hypot(Math.max(cx * CELL - x, 0, x - (cx + 1) * CELL), Math.max(cz * CELL - z, 0, z - (cz + 1) * CELL)) >= far) continue;
    decisions.data[`${field}/nah`] = 1;
    decisions.touch();
  }
}
/** Wer war vor etwa einer Sekunde wo? { x, z, tick, dx, dz } (Blöcke je Sekunde) */
const trail = new Map();
let busy = false;
async function look() {
  const players = everyoneIn(OVERWORLD), now = system.currentTick;
  if (!players.length || !hasOldLand()) return;
  for (const player of players) remember(player);
  if (busy) return;
  let best, low = Infinity;
  for (const player of players) {
    const { x, z } = player.location, last = trail.get(player.id), time = last ? (now - last.tick) / 20 : 0, pace = v => (time > 0 && time < 5 ? v / time : 0);
    const [dx, dz] = last ? [pace(x - last.x), pace(z - last.z)] : [0, 0], goes = Math.hypot(dx, dz) < 60 ? SOON : 0;
    trail.set(player.id, { x, z, tick: now });
    for (const [px, pz] of [[x, z], [x + dx * goes, z + dz * goes]]) {
      for (let cx = cell(px - AHEAD); cx <= cell(px + AHEAD); cx++) for (let cz = cell(pz - AHEAD); cz <= cell(pz + AHEAD); cz++) {
        if (running.has(`${cx},${cz}`) || later.get(`${cx},${cz}`) > now) continue;
        const d = Math.hypot((cx + 0.5) * CELL - px, (cz + 0.5) * CELL - pz);
        if (d < low && beside(cx, cz) && !closed(cx, cz)) [best, low] = [[cx, cz], d];
      }
    }
  }
  if (!best) return;
  busy = true;
  try {
    await decided(players[0].dimension, ...best);
  } finally {
    busy = false;
  }
}
world.afterEvents.playerLeave.subscribe(({ playerId }) => trail.delete(playerId));
world.afterEvents.worldLoad.subscribe(() => every(20, look, "Rand des alten Landes"));
