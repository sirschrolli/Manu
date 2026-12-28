// Das Land kennen, bevor es entsteht: Landschaft und Höhe des Bodens an jeder Stelle, allein aus dem Weltsamen – ohne einen Chunk zu laden oder zu erzeugen.
// Die Suche des Spiels nach einem Biom beginnt an der gefragten Stelle selbst und nennt die Höhe des Bodens gleich mit (gefunden von be_siedlung, auf den Block
// genau). Man muss nur nach dem richtigen Biom fragen; darum stehen die, die zuletzt gestimmt haben, vorn. Teuer ist nur ein Treffer, denn dafür rechnet das Spiel
// das Land dort aus: rund 4 ms. Eine Frage, die nicht trifft, kostet in einem Kasten von 128 Blöcken 0,04 ms (kleiner nimmt das Spiel keinen), in einem von 256
// das Doppelte, in einem von 512 zehnmal so viel. Darum: nur wenige Stellen befragen, nach jedem Treffer abgeben, Antworten merken.
//
//   yield* landAt(dimension, x, z)                       // { biome: „minecraft:plains“, y: 66 } – y: oberste Schicht des Bodens, bei Wasser dessen Spiegel
//   yield* biomeOf(dimension, x, z)                      // „minecraft:plains“
//   yield* closest(dimension, biome, x, z, 800)          // die nächste Stelle eines dieser Biome: { x, z, d }
//
// (Steht das Land schon, zählen bei der Höhe Baumkronen mit: Dann lieber nachsehen, ground.js)
import { BiomeTypes, system } from "@minecraft/server";
import { PUZZLE } from "./generated/puzzle.js";
import { RULES } from "./generated/rules.js";
import { worldOf } from "./places.js";

/** Kästen für „was ist hier?“ und für die Suche */
const TIGHT = { boundingSize: { x: 128, y: 128, z: 128 } }, TALL = { boundingSize: { x: 128, y: 256, z: 128 } }, CORNER = 64, STEP = 256, WIDE = { boundingSize: { x: STEP, y: 128, z: STEP } };
export const SEAS = ["ocean", "deep_ocean", "cold_ocean", "deep_cold_ocean", "lukewarm_ocean", "deep_lukewarm_ocean", "warm_ocean", "frozen_ocean", "deep_frozen_ocean"].map(b => `minecraft:${b}`);
/** Landschaften, in denen nichts von uns steht: Auch sie muss die Antwort kennen */
const EXTRA = ["minecraft:birch_forest_mutated", "minecraft:mushroom_island", "minecraft:mushroom_island_shore", "minecraft:frozen_river", "minecraft:river"];
let waiting = 0, base = 1;
/** Nach jedem Schritt so viele Ticks Pause: Eine Suche hat Zeit, ein Kampf nicht (Proben, die viele Felder durchrechnen, setzen 0) */
export const tempo = { get rest() { return waiting ? 0 : base; }, set rest(ticks) { base = ticks; } };
/** Steht jemand davor und wartet (beim Händler, am Kartentisch), entfallen die Pausen; mehr als acht Millisekunden je Tick werden es trotzdem nicht (pace.js). */
export async function eagerly(promise) {
  waiting++;
  try {
    return await promise;
  } finally {
    waiting--;
  }
}

/** Zwischen beidem: Ein Auftrag sucht sein Ziel. Niemand steht davor, aber es soll nicht lange dauern – das Dreifache des üblichen Maßes. */
export async function briskly(promise) {
  brisk++;
  try {
    return await promise;
  } finally {
    brisk--;
  }
}
/** Wartet gerade jemand auf eine Antwort? (Dann tritt auch die Suche nach den einmaligen Orten nicht zurück, siehe yard.js) */
export const awaited = () => waiting + brisk > 0;
/** … und wie viele es sind (town/landmap.js misst selbst zügig, will aber jedem anderen den Vortritt lassen) */
export const asking = () => waiting + brisk;
/** So viele Millisekunden je Tick darf das Fragen im Hintergrund kosten, alle Suchen zusammen. (Vorher fragte jede für sich einmal je Tick: Beim Reiten waren das acht bis
 *  elf Millisekunden, der größte Posten aller Scripts.) */
const SHARE = 1, BRISK = 3, MOST = 60;
let spent = 0, since = 0, brisk = 0;
/** Für Messungen: Fragen, Treffer und Millisekunden seit dem Start */
export const tally = { asked: 0, hits: 0, ms: 0 };
function ask(dimension, biome, x, z, box, y = 64) {
  const start = Date.now();
  let found;
  try {
    found = dimension.calculateClosestBiomeFromSeed({ x, y, z }, biome, box);
  } catch {
    // (dieses Biom gibt es in dieser Welt nicht)
  }
  const took = Date.now() - start;
  // (was jemand in Eile verbraucht hat, müssen die anderen nicht minutenlang absitzen)
  spent = Math.min(MOST, spent + took);
  tally.asked++;
  tally.ms += took;
  if (found) tally.hits++;
  return found;
}
/** Vor jeder teuren Frage: warten, bis das gemeinsame Maß wieder reicht. Steht jemand davor und wartet, geht es gleich weiter. */
function* patience() {
  while (!waiting && base) {
    const now = system.currentTick, share = brisk ? BRISK : SHARE;
    spent = Math.max(0, spent - (now - since) * share);
    since = now;
    if (spent < 1) return;
    yield Math.min(20, Math.ceil(spent / share));
  }
}
// Wie das Spiel antwortet (geeicht an erzeugtem Land: tests/lang/dunkel.js, tests/lang/kathedrale.js): Es prüft zuerst die Mitte des Kastens, dann ein Netz von der untersten Ecke
// an, Schicht für Schicht, und gibt den ersten Treffer zurück – mit der Höhe des Bodens darüber, nicht mit seiner eigenen. Der Kasten ist wenigstens 128 Blöcke groß, und was unter
// die Welt reicht, schneidet es ab: Dann verrutscht seine Mitte. An der Oberfläche liegt die gefragte Stelle darum in der Mitte (`here`), tief im Fels in der untersten Ecke (`deep`).

/** Fragt nach einem Biom genau hier: die Höhe des Bodens, oder undefined */
function here(dimension, biome, x, z, y) {
  const at = ask(dimension, biome, x, z, TIGHT, y);
  return at && at.x === x && at.z === z ? at.y : undefined;
}
/** Liegt dieses Biom hier tief im Fels? (Ein hoher Kasten: Seine Mitte liegt über dem Land, von dort antwortet keine Höhle. Ein „Ja“ kann von weiter oben in derselben Säule kommen.) */
function deep(dimension, biome, x, z, y, box = TALL) {
  const at = ask(dimension, biome, x + CORNER, z + CORNER, box, y + box.boundingSize.y / 2);
  return Boolean(at && at.x === x && at.z === z);
}

/** Liegen in Höhlen: Gefragt wird in Höhe 64, und unter einem Berg antwortet dort vielleicht so eine statt der Landschaft darüber */
const DARK = "minecraft:deep_dark", CAVES = new Set([DARK, "minecraft:lush_caves", "minecraft:dripstone_caves", "minecraft:sulfur_caves"]);
const known = new Map(), lists = new Map();
/** Nach so vielen Fragen (oder einem Treffer) gibt eine Suche für den Tick ab */
const STEPS = 16;
let asked = 0;
/** Alle Biome einer Welt; die häufigsten Treffer der letzten Zeit zuerst */
function list(name) {
  let found = lists.get(name);
  if (!found) {
    const { biomes = {}, shore = {} } = RULES.worlds[name] ?? {}, ours = [...Object.keys(biomes), ...Object.keys(shore)];
    if (name === "overworld") ours.push(...Object.values(PUZZLE.layers).flatMap(({ order }) => order.flatMap(lot => lot[3] ?? [])), ...EXTRA);
    // (und zuletzt alle übrigen, die das Spiel kennt)
    found = [...new Set([...ours, ...BiomeTypes.getAll().map(type => type.id).filter(id => !id.startsWith("kingdomsatwar:mc_"))])].filter(id => BiomeTypes.get(id));
    lists.set(name, found);
  }
  return found;
}

/** Welches Biom liegt tief im Fels? Eine Höhle, das Tiefe Dunkel – oder dasselbe wie oben */
function* below(dimension, x, z, y) {
  let perhaps;
  for (const cave of CAVES) {
    if (!deep(dimension, cave, x, z, y)) continue;
    // (das Tiefe Dunkel reicht immer bis ganz hinunter; eine andere Höhle liegt vielleicht erst vierundsechzig Blöcke höher)
    if (cave === DARK || here(dimension, cave, x, z, y + CORNER) === undefined) return cave;
    perhaps = cave;
  }
  yield tempo.rest;
  const above = (yield* landAt(dimension, x, z))?.biome;
  return above && (!perhaps || deep(dimension, above, x, z, y, TIGHT)) ? above : perhaps;
}

/** Landschaft und Höhe an einer Stelle: { biome, y }. `depth`: in dieser Höhe im Fels, dort liegen eigene (Tropfsteinhöhlen, das Tiefe Dunkel); `top`: Es ist die Höhe des Bodens */
export function* landAt(dimension, x, z, depth, top = false) {
  const name = worldOf(dimension);
  [x, z] = [Math.floor(x), Math.floor(z)];
  const key = `${name}${x},${z},${depth ?? ""}${top ? "o" : ""}`, before = known.get(key);
  if (before) return before;
  yield* patience();
  if (depth !== undefined && !top) {
    const biome = yield* below(dimension, x, z, depth), found = biome && { biome, y: depth };
    if (found) known.set(key, found);
    return found;
  }
  // (eine Abschrift: Zwischen zwei Schritten ordnet vielleicht eine andere Suche die Liste um, dann ginge eins verloren)
  const order = list(name), biomes = order.slice();
  let found;
  for (let i = 0; i < biomes.length && !found; i++) {
    if (++asked % STEPS === 0) yield tempo.rest;
    const biome = biomes[i], y = here(dimension, biome, x, z, depth);
    if (y !== undefined) {
      if (depth === undefined && CAVES.has(biome)) {
        const above = yield* landAt(dimension, x, z, y, true);
        found = { biome: above?.biome ?? biome, y: y - 1 };
        break;
      }
      found = { biome, y: y - 1 };
      // (was gerade getroffen hat, trifft nebenan wahrscheinlich wieder)
      if (i) order.unshift(...order.splice(order.indexOf(biome), 1));
    }
  }
  if (known.size > 6000) known.clear();
  if (found) known.set(key, found);
  yield tempo.rest;
  return found;
}
/** Das Biom bei x, z – an der Oberfläche oder tief im Fels */
export function* biomeOf(dimension, x, z, depth) {
  return (yield* landAt(dimension, x, z, depth))?.biome;
}
/** Ist hier eins dieser Biome? (Billiger als `biomeOf`, wenn es nur um wenige geht. Tief im Fels heißt „ja“ nur: Es ist möglich.) */
export const among = (dimension, biomes, x, z, depth) => {
  [x, z] = [Math.floor(x), Math.floor(z)];
  return biomes.some(biome => (depth === undefined ? here(dimension, biome, x, z) !== undefined : !CAVES.has(biome) || deep(dimension, biome, x, z, depth)));
};

/** Liegt irgendwo in dem Kasten von 256 Blöcken um diese Stelle eins dieser Biome? (Ein Fleck, der schmaler ist als 64 Blöcke, kann der Frage entgehen.) */
export function* nearby(dimension, biomes, x, z) {
  yield* patience();
  for (const biome of biomes) {
    if (ask(dimension, biome, Math.floor(x), Math.floor(z), WIDE)) {
      yield tempo.rest;
      return true;
    }
    if (++asked % STEPS === 0) yield tempo.rest;
  }
  return false;
}
/** Liegt an jeder dieser Stellen ([x, z]) eins dieser Biome? Nach der ersten, für die es nicht stimmt, ist Schluss. */
export function* everywhere(dimension, biomes, spots) {
  for (const [x, z] of spots) {
    yield* patience();
    if (!among(dimension, biomes, x, z)) return false;
    yield tempo.rest;
  }
  return true;
}

/** Die Kästen eines Rings um die Mitte: [i, j] */
export function* ring(r) {
  if (!r) yield [0, 0];
  for (let i = -r; i <= r; i++) for (let j = -r; j <= r; j += Math.abs(i) === r || !r ? 1 : 2 * r) if (r) yield [i, j];
}

/** Die nächste Stelle, an der eins dieser Biome liegt, höchstens `radius` Blöcke weit: { x, z, d }. */
export function* closest(dimension, biomes, x, z, radius) {
  let best;
  [x, z] = [Math.floor(x), Math.floor(z)];
  for (let r = 0; (r - 0.5) * STEP <= radius; r++) {
    if (best && best.d < (r - 0.5) * STEP) break;
    for (const [i, j] of ring(r)) {
      yield* patience();
      for (const biome of biomes) {
        const at = ask(dimension, biome, x + i * STEP, z + j * STEP, WIDE), d = at && Math.hypot(at.x - x, at.z - z);
        if (at && d <= radius && (!best || d < best.d)) best = { x: at.x, z: at.z, d };
        if (at) yield tempo.rest;
        if (++asked % STEPS === 0) yield tempo.rest;
      }
    }
  }
  return best;
}
/** Von der Grenze eines Bioms ein Stück hinein: Ringsum wird nachgesehen, auf welcher Seite es weitergeht. */
export function* deeper(dimension, biomes, { x, z }, step = 64) {
  let dx = 0, dz = 0;
  const good = [];
  for (let k = 0; k < 8; k++) {
    yield* patience();
    const a = (k * Math.PI) / 4, px = x + Math.cos(a) * step, pz = z + Math.sin(a) * step;
    if (among(dimension, biomes, px, pz)) {
      dx += Math.cos(a);
      dz += Math.sin(a);
      good.push([px, pz]);
    }
    if (k % 3 === 2) yield tempo.rest;
  }
  const far = Math.hypot(dx, dz);
  // (rundum dasselbe Biom: mitten darin)
  if (!good.length || far < 0.5) return { x, z };
  const deep = { x: x + (dx / far) * step, z: z + (dz / far) * step };
  return among(dimension, biomes, deep.x, deep.z) ? deep : { x: good[0][0], z: good[0][1] };
}
