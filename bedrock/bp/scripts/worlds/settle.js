// Das Land der eigenen Welten entsteht vor den Spielern her: Scholle für Scholle (64 × 64 Blöcke), die nächste zuerst, bis zum Dunst am Horizont. Was
// fertig ist, steht in der Welt vermerkt und wird nie wieder angefasst – dort haben vielleicht schon Spieler gebaut.
//
//   await ensure(realm, x, z, 40);        // im Umkreis von 40 Blöcken ist danach alles fertig
//   landAt(realm, x, z)                    // „soul_marsh“; undefined, solange dort noch nichts ist
import { system, world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { every, guard, report } from "../core/time.js";
import { NotNow, trace, withLoaded } from "../world/load.js";
import { hurry, hurrying, work } from "../world/pace.js";
import { entryAt, isSettled, placesNear } from "../world/places.js";
import { doubts, recent } from "../world/recent.js";
import { Slate } from "../world/slate.js";
import { ores, sprinkle, veins } from "./ores.js";
import { lay, N, NONE, SIDE, STEP } from "./piece.js";
import { realmOf } from "./realms.js";
import { adapt, build, due, ground as groundOf, PER, reserveUnique, siteOf, takeOver } from "./sites.js";

/** So weit vor den Spielern ist das Land fertig (Blöcke); der Dunst endet ein Stück davor (tools/kaw/worlds.py: FAR, NEAR_FAR). */
const REACH = 152, NEAR_REACH = 100;
/** Zustände einer Scholle (stehen in gespeicherten Welten): GROUND Boden, BARE Boden und Wasser – beides aus älteren Fassungen, noch ohne Erze –, LAID Boden
 *  samt Erzen, WET dazu das Wasser, nur der Bewuchs fehlt, DONE fertig; DOUBT war fertig, als das Spiel abstürzte: Ob das Land wirklich da ist, wird erst noch nachgesehen (`examine`) */
const NOTHING = 0, GROUND = 1, DONE = 2, BARE = 3, LAID = 4, WET = 5, DOUBT = 6;
const isWet = state => state === BARE || state === WET;
/** Mehr Chunks hält das Land nicht gleichzeitig geladen (das Spiel erlaubt dem Paket 300; Bauhof, Siedlungen und Kämpfe brauchen auch welche); so viele
 *  lässt es den anderen, und so viele braucht es mindestens: eine Scholle mit ihrem Rand */
const MOST_CHUNKS = 200, SPARE = 48, LEAST_CHUNKS = 36;

// ------------------------------------------------------------------------------------------------------------ Was schon steht
/** Je 32 × 32 Schollen ein Blatt: eine Ziffer je Scholle */
const SHEET = 32, sheets = new Map();
function sheet(realm, sx, sz) {
  const key = `kaw:boden/${realm.name}/${Math.floor(sx / SHEET)},${Math.floor(sz / SHEET)}`;
  let found = sheets.get(key);
  if (!found) {
    const saved = world.getDynamicProperty(key);
    found = { key, cells: Uint8Array.from({ length: SHEET * SHEET }, (_, i) => (typeof saved === "string" ? Number(saved[i]) || 0 : 0)) };
    sheets.set(key, found);
  }
  return found;
}
const slot = (sx, sz) => (sx & (SHEET - 1)) * SHEET + (sz & (SHEET - 1));
const stateOf = (realm, sx, sz) => sheet(realm, sx, sz).cells[slot(sx, sz)];
function mark(realm, sx, sz, state) {
  const { key, cells } = sheet(realm, sx, sz);
  cells[slot(sx, sz)] = state;
  world.setDynamicProperty(key, cells.join(""));
  if (state !== NOTHING && state !== DOUBT) recent(`boden/${realm.name}/${sx},${sz}`);
}
/** Nach einem Absturz ist das Land älter als das, was hier darüber steht: Eben Fertiges ist fraglich, eben Begonnenes entsteht von vorn. (`list`: für Proben) */
export function distrust(list = doubts("boden/")) {
  for (const at of list) {
    const [name, sx, sz] = at.split(/[/,]/), realm = realmOf(name), spot = [realm, Number(sx), Number(sz)];
    if (!realm) continue;
    regained.delete(`${name}/${sx},${sz}`);
    mark(...spot, [DONE, DOUBT].includes(stateOf(...spot)) ? DOUBT : NOTHING);
  }
}
const cell = v => Math.floor(v / SIDE);
/** Ist diese Scholle ganz fertig? */
export const finished = (realm, sx, sz) => stateOf(realm, sx, sz) === DONE;
/** Kann man an dieser Stelle stehen (oder schwimmen)? */
export const settled = (realm, x, z) => {
  const state = stateOf(realm, cell(x), cell(z));
  return state === DONE || isWet(state);
};

// ------------------------------------------------------------------------------------------------------------ Die gerechneten Schollen
const pieces = new Map(), KEEP = 80;
/** Die rohe Form einer Scholle, ohne Bauwerke (gerechnet wird sie nur einmal, die letzten achtzig bleiben im Gedächtnis). */
export async function rawOf(realm, sx, sz) {
  const key = `${realm.name}/${sx},${sz}`;
  let entry = pieces.get(key);
  if (entry) pieces.delete(key);
  else entry = { made: work(realm.shape(sx * SIDE, sz * SIDE), "Gelände").then(piece => (entry.piece = piece)) };
  pieces.set(key, entry);
  if (pieces.size > KEEP) pieces.delete(pieces.keys().next().value);
  const piece = await entry.made;
  if (!piece) {
    pieces.delete(key);
    throw new Error(`Scholle ${key} lässt sich nicht rechnen`);
  }
  return piece;
}
/** Die Form einer Scholle, wie sie gesetzt wird: Wo ein Bauwerk hinkommt, ist das Land schon danach geformt. */
export async function pieceOf(realm, sx, sz) {
  const piece = await rawOf(realm, sx, sz);
  if (!piece.ready) {
    const site = await siteOf(realm, Math.floor(sx / PER), Math.floor(sz / PER), rawOf);
    if (site && !piece.ready) adapt(realm, piece, site);
    piece.ready = true;
  }
  return piece;
}
/** Dieselbe Scholle, falls sie schon gerechnet ist. */
export const pieceNow = (realm, sx, sz) => {
  const piece = pieces.get(`${realm.name}/${sx},${sz}`)?.piece;
  return piece?.ready ? piece : undefined;
};

/** In welcher Gegend liegt diese Stelle? undefined, wo noch kein Land ist (oder es nach einem Neustart erst wieder gerechnet wird). */
export function landAt(realm, x, z, y) {
  const sx = cell(x), sz = cell(z);
  if (stateOf(realm, sx, sz) === NOTHING) return undefined;
  const piece = pieceNow(realm, sx, sz);
  if (!piece) {
    pieceOf(realm, sx, sz).catch(error => report("Gegend", error));
    return undefined;
  }
  if (piece.above !== undefined && y > realm.high) return realm.lands[piece.above];
  // (unter der alten Sohle beginnt die Tiefe: depths.js)
  if (realm.depths !== undefined && (y < realm.deep || y < piece.layers[0].low[(Math.floor(x) - piece.X) * SIDE + Math.floor(z) - piece.Z])) return realm.lands[realm.depths];
  return realm.lands[piece.land[Math.round((x - piece.X) / STEP) * N + Math.round((z - piece.Z) / STEP)]];
}

// ------------------------------------------------------------------------------------------------------------ Setzen
/** Was gerade entsteht, mit seinem Versprechen: nie zweimal zugleich. Hat es Zeit (`ease`), und jetzt braucht es ein Reisender, ist es damit vorbei. */
function once(running, realm, sx, sz, ease, start) {
  const key = `${realm.name}/${sx},${sz}`;
  let own = running.get(key);
  if (!own) running.set(key, (own = { ease, done: start().finally(() => running.delete(key)) }));
  else if (!ease && own.ease) own.ease.on = false;
  return own.done;
}
const making = new Map(), finishing = new Map();
/** Legt den Boden einer Scholle (zwei Nachbarn können ihn gleichzeitig brauchen). */
function ground(realm, sx, sz, ease) {
  if (!groundless(realm, sx, sz)) return making.get(`${realm.name}/${sx},${sz}`)?.done;
  return once(making, realm, sx, sz, ease, () => (stateOf(realm, sx, sz) === DOUBT ? regain(realm, sx, sz, ease) : layGround(realm, sx, sz, ease)));
}
async function layGround(realm, sx, sz, ease, only) {
  const piece = await pieceOf(realm, sx, sz), dimension = world.getDimension(realm.id);
  const done = await work((function* () {
    const slate = new Slate(dimension), ore = yield* veins(realm, piece);
    // Chunk für Chunk, jeder mit allem, was in ihm liegt
    for (let chunk = 0; chunk < 16; chunk++) {
      if (only && !only.has(chunkOf(piece, chunk))) continue;
      for (const layer of piece.layers) yield* lay(slate, piece.X, piece.Z, layer, realm.skins, chunk);
      sprinkle(slate, ore[chunk]);
      yield* slate.carve();
    }
    return true;
  })(), "Boden", ease);
  if (!done) throw new Error(`Boden ${realm.name}/${sx},${sz}`);
  if (!only) mark(realm, sx, sz, LAID);
}

const wetAt = (realm, piece, i) => realm.sea !== undefined && piece.layers[0].top[i] < realm.sea && !realm.dry?.(piece, i);
/** Nachbarn, an die das Wasser dieser Scholle grenzt: Ihr Boden muss zuerst da sein, sonst liefe das Meer ins Nichts. */
function shores(realm, piece) {
  if (realm.sea === undefined) return [];
  const sides = [[-1, 0, k => k], [1, 0, k => (SIDE - 1) * SIDE + k], [0, -1, k => k * SIDE], [0, 1, k => k * SIDE + SIDE - 1]];
  return sides.filter(([, , at]) => {
    for (let k = 0; k < SIDE; k++) if (wetAt(realm, piece, at(k))) return true;
    return false;
  });
}

const WATER = "minecraft:water";
/** So viele Lagen Wasser kommen auf einmal in einen Chunk; weniger ließe jeden Würfel noch öfter neu zeichnen. Danach so viele Ticks Pause: Jeder Wasserblock
 *  kommt in die Warteschlange seines Chunks, das Spiel arbeitet je Tick nur rund fünfzig davon ab, und jeder neue sucht sie ganz durch (tests/lang/
 *  kladde_wasser.js) – ein frischer Schub kostet drei Millisekunden, einer in eine volle Schlange bis zu vierzig. Ganz abwarten lohnt trotzdem nicht: Dann
 *  holt ein Boot das Land ein (gemessen mit tests/lang/rennen_welten.js). Wartet jemand auf seine Ankunft, zählt die Zeit noch mehr. */
const LAYERS = 4, SETTLE = 6, SETTLE_FAST = 1;
/** Füllt Seen und Meere von unten herauf, je Chunk vier Lagen auf einmal. */
function* flood(realm, piece, only) {
  const { X, Z } = piece, { top } = piece.layers[0], slate = new Slate(world.getDimension(realm.id));
  const depth = new Int16Array(SIDE * SIDE), low = [], high = [];
  for (let cx = 0; cx < 4; cx++) {
    for (let cz = 0; cz < 4; cz++) {
      let least = 999, most = -999;
      for (let x = cx * 16; x < cx * 16 + 16; x++) {
        for (let z = cz * 16; z < cz * 16 + 16; z++) {
          const i = x * SIDE + z, h = wetAt(realm, piece, i) ? top[i] : 999;
          depth[i] = h;
          least = Math.min(least, h);
          most = Math.max(most, h);
        }
      }
      low.push(least);
      high.push(most);
    }
    yield;
  }
  for (let y = Math.min(...low) + 1; y <= realm.sea;) {
    const end = Math.min(realm.sea, y | (LAYERS - 1));
    for (let c = 0; c < 16; c++) {
      if (low[c] >= end || (only && !only.has(chunkOf(piece, c)))) continue;
      const x0 = (c >> 2) * 16, z0 = (c & 3) * 16, whole = Math.max(y, high[c] + 1);        // ab hier ist im ganzen Chunk Wasser
      slate.slab(X + x0, whole, Z + z0, X + x0 + 15, end, Z + z0 + 15, WATER);
      if (whole > y) {
        for (let x = x0; x < x0 + 16; x++) for (let z = z0; z < z0 + 16; z++) slate.run(X + x, Z + z, Math.max(y, depth[x * SIDE + z] + 1), Math.min(end, whole - 1), WATER);
      }
      yield* slate.carve();
    }
    y = end + 1;
    yield hurrying() ? SETTLE_FAST : SETTLE;
  }
  return true;
}

const extras = [];
/** Was nach Boden, Erzen und Wasser noch dazukommt (Bewuchs): `adorn("Bewuchs", function* (realm, piece, only) { … })`, der Reihe nach. `only`: Nur in diesen Chunks („cx,cz“) darf es
 *  etwas setzen – nach einem Absturz fehlen einzelne (`examine`). `wide`: Es ragt in die Nachbarschollen hinein. */
export const adorn = (name, fn, wide = false) => void extras.push([name, fn, wide]);

const tell = realm => {
  for (const call of calls) if (call.realm === realm) call.check();
};
/** Macht eine Scholle fertig: Boden (auch der Nachbarn am Wasser), das Wasser, dann alles, was darin und darauf ist. Im Meer kommt der Bewuchs erst in einem
 *  zweiten Durchgang: Wer im Boot fährt, braucht zuerst Wasser vor dem Bug. */
async function complete(realm, sx, sz, ease) {
  if (stateOf(realm, sx, sz) === DONE) return;
  const piece = await pieceOf(realm, sx, sz);
  if (stateOf(realm, sx, sz) === DOUBT) await examine(realm, sx, sz, piece, ease);
  else await finishUp(realm, sx, sz, piece, ease);
}
async function finishUp(realm, sx, sz, piece, ease) {
  if (!isWet(stateOf(realm, sx, sz))) {
    // (ist es inzwischen eilig geworden, dann auch für die Nachbarn)
    const now = () => (ease?.on ? ease : undefined);
    await ground(realm, sx, sz, now());
    const banks = shores(realm, piece);
    for (const [dx, dz] of banks) await ground(realm, sx + dx, sz + dz, now());
    if (piece.layers.length && realm.sea !== undefined && !(await work(flood(realm, piece), "Wasser", ease))) throw new Error(`Wasser ${realm.name}/${sx},${sz}`);
    mark(realm, sx, sz, stateOf(realm, sx, sz) === GROUND ? BARE : WET);
    tell(realm);
    if (realm.hasty) return;
  }
  if (stateOf(realm, sx, sz) === BARE) await work(ores(realm, piece), "Erze", ease);
  glade(realm, piece);
  for (const [name, fn] of extras) await work(fn(realm, piece), name, ease);
  seal(realm, piece);
  mark(realm, sx, sz, DONE);
  tell(realm);
}
/** Wo gleich jemand ankommt, bleibt eine Lichtung: Dort steht bald sein Tor – mitten in einer Baumkrone, aus der es ein Stück herausschneidet, sähe das nicht gut aus. */
const GLADE = 6;
function glade(realm, piece) {
  for (const { realm: own, x, z } of [...calls, ...dreams]) {
    const cx = Math.floor(x) - piece.X, cz = Math.floor(z) - piece.Z;
    if (own !== realm || cx < -GLADE || cz < -GLADE || cx >= SIDE + GLADE || cz >= SIDE + GLADE) continue;
    piece.taken ??= new Uint8Array(SIDE * SIDE);
    for (let a = Math.max(0, cx - GLADE); a <= Math.min(SIDE - 1, cx + GLADE); a++) {
      for (let b = Math.max(0, cz - GLADE); b <= Math.min(SIDE - 1, cz + GLADE); b++) if (Math.hypot(a - cx, b - cz) <= GLADE) piece.taken[a * SIDE + b] = 1;
    }
  }
}

// ------------------------------------------------------------------------------------------------------------ Nach einem Absturz
const chunkOf = ({ X, Z }, chunk) => `${(X >> 4) + (chunk >> 2)},${(Z >> 4) + (chunk & 3)}`;
/** Das Siegel: ein unsichtbarer Block ganz unten in der Welt, in jedem Chunk einer, sobald seine Scholle fertig ist. Das Spiel sichert ihn mit dem Chunk zusammen. Fehlt er nach einem
 *  Absturz, ist der Chunk, der da geladen wurde, älter als seine Fertigstellung: leer, oder noch ohne Wasser und Bewuchs. */
export const SEAL = "minecraft:light_block_0";
/** Wo es liegt: { x, y, z }, unter festem Land – so stößt niemand darauf, der von oben nach dem Boden sucht. undefined: In diesem Chunk ist kein Land. */
export function sealAt({ X, Z, layers }, chunk, low) {
  for (let i = 0; i < 256; i++) {
    const x = (chunk >> 2) * 16 + (i >> 4), z = (chunk & 3) * 16 + (i & 15), at = x * SIDE + z;
    if (layers.some(l => l.top[at] !== NONE) && layers.every(l => l.top[at] === NONE || l.low[at] > low)) return { x: X + x, y: low, z: Z + z };
  }
  return undefined;
}
function seal(realm, piece) {
  const dimension = world.getDimension(realm.id);
  for (let chunk = 0; chunk < 16; chunk++) {
    const at = sealAt(piece, chunk, dimension.heightRange.min);
    if (at) dimension.setBlockType(at, SEAL);
  }
}
/** Die Chunks („cx,cz“) einer geladenen Scholle, in denen das Siegel fehlt */
function unsealed(realm, piece) {
  const dimension = world.getDimension(realm.id), gone = new Set();
  for (let chunk = 0; chunk < 16; chunk++) {
    const at = sealAt(piece, chunk, dimension.heightRange.min), found = at && dimension.getBlock(at);
    if (at && !found) throw new NotNow("Die Scholle ist nicht geladen");
    if (at && found.typeId !== SEAL) gone.add(chunkOf(piece, chunk));
  }
  return gone;
}
/** Fragliche Schollen, deren Boden inzwischen wieder da ist (sie halten das Wasser ihrer Nachbarn) */
const regained = new Set();
/** Hat diese Scholle noch keinen Boden? */
const groundless = (realm, sx, sz) => {
  const state = stateOf(realm, sx, sz);
  return state === NOTHING || (state === DOUBT && !regained.has(`${realm.name}/${sx},${sz}`));
};
async function regain(realm, sx, sz, ease) {
  const gone = unsealed(realm, await pieceOf(realm, sx, sz));
  if (gone.size) await layGround(realm, sx, sz, ease, gone);
  regained.add(`${realm.name}/${sx},${sz}`);
}
/** Diese Scholle war fertig, als das Spiel abstürzte. Was von ihr nicht auf die Platte kam, entsteht noch einmal, Chunk für Chunk; auf ihm war noch niemand. Der Rest bleibt, wie er ist. */
async function examine(realm, sx, sz, piece, ease) {
  const gone = unsealed(realm, piece);
  if (gone.size) {
    trace("nach dem Absturz", `${realm.name}/${sx},${sz}`, "fehlen", gone.size, "Chunks");
    await ground(realm, sx, sz, ease);
    for (const [dx, dz] of shores(realm, piece)) await ground(realm, sx + dx, sz + dz, ease);
    if (piece.layers.length && realm.sea !== undefined && !(await work(flood(realm, piece, gone), "Wasser", ease))) throw new Error(`Wasser ${realm.name}/${sx},${sz}`);
    for (const [name, fn] of extras) await work(fn(realm, piece, gone), name, ease);
    // (was von nebenan hereinragt: Baumkronen, Felsen)
    for (const [dx, dz] of AROUND) {
      const edge = [...gone].some(key => {
        const [cx, cz] = key.split(",").map(Number), a = cx & 3, b = cz & 3;
        return (!dx || a === (dx < 0 ? 0 : 3)) && (!dz || b === (dz < 0 ? 0 : 3));
      });
      if (!edge || stateOf(realm, sx + dx, sz + dz) !== DONE) continue;
      const next = await pieceOf(realm, sx + dx, sz + dz);
      for (const [name, fn, wide] of extras) if (wide) await work(fn(realm, next, gone), name, ease);
    }
    seal(realm, piece);
  }
  mark(realm, sx, sz, DONE);
  tell(realm);
}
const AROUND = [[-1, -1], [-1, 0], [-1, 1], [0, -1], [0, 1], [1, -1], [1, 0], [1, 1]];
const finish = (realm, sx, sz, ease) => once(finishing, realm, sx, sz, ease, () => complete(realm, sx, sz, ease));

// ------------------------------------------------------------------------------------------------------------ Bauwerke
const builds = new Map(), broken = new Set();
/** Das Bauwerk, das auf dieser Scholle stehen soll (sobald sein Platz feststeht). */
function siteHere(realm, sx, sz) {
  const cx = Math.floor(sx / PER), cz = Math.floor(sz / PER), site = isSettled(realm.name, cx, cz) ? entryAt(realm.name, cx, cz) : undefined;
  return site && due(site) && [...groundOf(site)].some(([a, b]) => a === sx && b === sz) ? site : undefined;
}
/** Ist der ganze Grund eines Bauwerks fertig, kommt es auf die Bauliste. */
function checkSite(realm, sx, sz) {
  const site = siteHere(realm, sx, sz);
  if (site && !builds.has(site.id) && !broken.has(site.id) && [...groundOf(site)].every(([a, b]) => stateOf(realm, a, b) === DONE)) builds.set(site.id, [realm, site]);
  return site;
}

// ------------------------------------------------------------------------------------------------------------ Wer Land braucht
const calls = new Set();
/** Wohin bald jemand kommt: { realm, x, z, reach, alive() } – das Land dort entsteht schon, aber erst, wenn sonst niemand etwas braucht. */
const dreams = new Set();
export const dream = own => void (dreams.size < 4 && dreams.add(own));
/** Jemand braucht dringend Land: Was gerade in Arbeit ist, wird noch fertig, dann kommt es dran. */
let restless = false;
/** Abstand einer Stelle zum nächsten Punkt einer Scholle */
const distance = (x, z, sx, sz) => Math.hypot(Math.max(sx * SIDE - x, 0, x - (sx + 1) * SIDE), Math.max(sz * SIDE - z, 0, z - (sz + 1) * SIDE));
function* around(x, z, reach) {
  for (let sx = cell(x - reach); sx <= cell(x + reach); sx++) {
    for (let sz = cell(z - reach); sz <= cell(z + reach); sz++) if (distance(x, z, sx, sz) <= reach) yield [sx, sz];
  }
}

/** Sorgt dafür, dass im Umkreis von `reach` Blöcken alles fertig ist, und wartet darauf. Geht allen anderen vor. */
export function ensure(realm, x, z, reach = 40) {
  return new Promise(done => {
    const call = {
      realm, x, z, reach,
      check() {
        // (mitten im Meer sieht niemand den Grund: Dort darf der Tang noch wachsen, wenn man schon da ist)
        for (const [sx, sz] of around(x, z, reach)) if (stateOf(realm, sx, sz) !== DONE && !(realm.hasty && isWet(stateOf(realm, sx, sz)))) return;
        calls.delete(call);
        done();
      },
    };
    calls.add(call);
    call.check();
    if (!calls.has(call)) return;
    restless = true;
    rush();
  });
}

/** Wie weit ist es im Umkreis von `reach` Blöcken? 0 noch nichts, 1 fertig */
export function progress(realm, x, z, reach) {
  let sum = 0, n = 0;
  for (const [sx, sz] of around(x, z, reach)) {
    const state = stateOf(realm, sx, sz);
    sum += state === DONE || (realm.hasty && isWet(state)) ? 1 : isWet(state) ? 0.7 : state === NOTHING ? 0 : 0.4;
    n++;
  }
  return n ? sum / n : 1;
}
const toBox = (x, z, b) => Math.hypot(Math.max(b.x0 - x, 0, x - b.x1), Math.max(b.z0 - z, 0, z - b.z1));
/** Das nächste Bauwerk im Umkreis, das erst noch entsteht (sein Platz steht fest) */
export const siteNear = (realm, x, z, reach) => placesNear(realm.id, { x, z }, reach, undefined, true).find(site => due(site) && !broken.has(site.id) && isSettled(realm.name, ...site.key.split("/")[0].split(",").map(Number)));
/** So viele Blöcke weit (höchstens `most`) ist rings um diese Stelle alles fertig, das Land und die Bauwerke darauf. Davor endet der Dunst (air.js): Niemand
 *  sieht zu, wie etwas entsteht. */
export function clearing(realm, x, z, most) {
  let free = most;
  for (const [sx, sz] of around(x, z, most)) {
    const state = stateOf(realm, sx, sz);
    if (state !== DONE && !(realm.hasty && isWet(state))) {
      free = Math.min(free, distance(x, z, sx, sz));
      continue;
    }
    const site = siteHere(realm, sx, sz);
    if (site && !broken.has(site.id)) free = Math.min(free, toBox(x, z, site.box));
  }
  return free;
}

/** Schwache Geräte sehen nicht so weit und bekommen weniger Land auf einmal. */
export function weak(player) {
  try {
    const { platformType, memoryTier, maxRenderDistance } = player.clientSystemInfo;
    return platformType === "Mobile" || memoryTier <= 2 || maxRenderDistance < 10;
  } catch {
    return false;
  }
}

/** Wohin jemand unterwegs ist: der Weg der letzten Sekunde, achtmal so weit voraus (auch im Boot und auf einem Drachen, dessen Reiter sich nicht selbst
 *  bewegt). */
const trail = new Map();
function ahead(player) {
  const { x, z } = player.location, before = trail.get(player.id), now = system.currentTick;
  if (!before || before.dimension !== player.dimension.id) {
    trail.set(player.id, { dimension: player.dimension.id, x, z, at: now, dx: 0, dz: 0 });
    return { x, z };
  }
  if (now - before.at >= 20) {
    const pace = 160 / (now - before.at), limit = v => Math.max(-REACH, Math.min(REACH, v * pace));
    Object.assign(before, { dx: limit(x - before.x), dz: limit(z - before.z), x, z, at: now });
  }
  return { x: x + before.dx, z: z + before.dz };
}

/** Vorsprung für den, der auf seine Ankunft wartet; so viele Blöcke weiter weg zählt, was nur noch Bewuchs braucht */
const URGENT = -1000, LATER = 110;
/** Erst wenn alle, die schon dort sind, ihr Land haben: Vorausland, und der Grund eines Bauwerks, dem jemand näher kommt (so weit im Voraus) */
const DREAM = 400, SITE = 200, FORESIGHT = 280;
/** So nah an einem Bauplatz darf der Bau mehr Zeit kosten */
const CLOSE = 96;
/** Zählt `wanted` so weit, wird gleich jemand auf dieser Scholle ankommen. */
const soon = d => d >= DREAM && d < DREAM + 48;
/** So nah darf jemand dem unfertigen Land kommen, bevor es eilt; auf dem Meer weiter, denn ein Boot ist schneller und Wasser kostet mehr als Stein */
const BRINK = 56, BRINK_SEA = 104;
/** Darunter (so zählt `wanted`) fehlt etwas auf dem Weg der nächsten acht Sekunden: Dann beginnt kein Bauwerk, und wer dort unterwegs ist, bekommt eigene Hände.
 *  (Nachgerechnet: Bei -40 blieben im Boot noch 64 Blöcke voraus, im Wald 24, bei 0 sind es 88 und 72.) */
const SCARCE = 0;
/** Alle Schollen, die jetzt gebraucht werden, die dringendste zuerst. */
function wanted() {
  const found = new Map();
  const add = (realm, sx, sz, d) => {
    const state = stateOf(realm, sx, sz);
    if (state === DONE) return;
    if (realm.hasty && isWet(state)) {
      if (d < URGENT / 2) return;
      d += LATER;
    }
    const key = `${realm.name}/${sx},${sz}`, known = found.get(key);
    if (!known || d < known.d) found.set(key, { realm, sx, sz, d });
  };
  const note = (realm, x, z, reach, bonus) => {
    for (const [sx, sz] of around(x, z, reach)) {
      const d = distance(x, z, sx, sz) - bonus, site = checkSite(realm, sx, sz);
      add(realm, sx, sz, d);
      // ein Bauwerk entsteht im Ganzen: Sein übriger Grund ist genauso dringend
      if (site && !bonus) for (const [a, b] of groundOf(site)) add(realm, a, b, d + 1);
    }
  };
  for (const { realm, x, z, reach } of calls) note(realm, x, z, reach, -URGENT);
  for (const player of everyone()) {
    const realm = player.isValid && realmOf(player.dimension);
    if (!realm) continue;
    const { x, z } = player.location, reach = weak(player) ? NEAR_REACH : REACH, next = ahead(player);
    note(realm, x, z, reach, 0);
    // Das nächste Bauwerk soll stehen, bevor er es sehen könnte – solange er sich umsieht. (Wer unterwegs ist, braucht zuerst Land: Gemessen gingen ihm sonst, weil
    // links und rechts des Weges gebaut wurde, im Boot die Schollen aus.)
    const moving = Math.hypot(next.x - x, next.z - z) > 24;
    for (const site of moving ? [] : placesNear(realm.id, { x, z }, FORESIGHT, undefined, true)) {
      if (!due(site) || !isSettled(realm.name, ...site.key.split("/")[0].split(",").map(Number)) || broken.has(site.id)) continue;
      const d = toBox(x, z, site.box), plot = [...groundOf(site)];
      for (const [a, b] of plot) add(realm, a, b, SITE + d);
      checkSite(realm, ...plot[0]);
    }
    // wer unterwegs ist, bekommt zuerst den Weg vor sich
    if (moving) {
      note(realm, (x + next.x) / 2, (z + next.z) / 2, 48, 64);
      note(realm, next.x, next.z, 64, 56);
    }
  }
  for (const own of dreams) {
    if (own.alive()) note(own.realm, own.x, own.z, own.reach, -DREAM);
    else dreams.delete(own);
  }
  return [...found.values()].sort((a, b) => a.d - b.d);
}

/** Was eine Scholle geladen braucht: sich selbst mit einem Chunk Rand (Bäume ragen hinüber) und die Nachbarn, deren Boden ihr Wasser halten muss. */
async function needs(realm, sx, sz) {
  const area = [sx * SIDE - 16, sz * SIDE - 16, (sx + 1) * SIDE + 15, (sz + 1) * SIDE + 15];
  area.banks = [];
  for (const [dx, dz] of shores(realm, await pieceOf(realm, sx, sz))) {
    if (!groundless(realm, sx + dx, sz + dz)) continue;
    area.banks.push([sx + dx, sz + dz]);
    area[0] = Math.min(area[0], (sx + dx) * SIDE);
    area[1] = Math.min(area[1], (sz + dz) * SIDE);
    area[2] = Math.max(area[2], (sx + dx + 1) * SIDE - 1);
    area[3] = Math.max(area[3], (sz + dz + 1) * SIDE - 1);
  }
  return area;
}
const chunks = ([x0, z0, x1, z1]) => ((x1 - x0 + 1) / 16) * ((z1 - z0 + 1) / 16);
/** Nimmt so viele Schollen auf einmal, wie geladen bleiben dürfen: die dringendste und ihre Nachbarn. Wartet jemand auf seine Ankunft, dann nur, was er
 *  braucht. Hält gerade ein anderer viel geladen, wird der Stapel kleiner, statt zu warten. */
async function batch(list) {
  const { realm } = list[0], items = [], urgent = list[0].d < URGENT / 2, { chunkCount, maxChunkCount } = world.tickingAreaManager;
  const most = Math.max(LEAST_CHUNKS, Math.min(MOST_CHUNKS, maxChunkCount - chunkCount - (urgent ? 0 : SPARE)));
  let box;
  // (eilt es, dann lieber wenige auf einmal: Der Nächste schaut schon wieder von woanders)
  for (const item of list.slice(0, list[0].d < 0 && !urgent ? 6 : 14)) {
    // (kommt gleich jemand, dann zuerst nur, worauf er stehen wird: Schon das Rechnen der übrigen Schollen dauert leise im Hintergrund etliche Sekunden)
    if (item.realm !== realm || (urgent && item.d > URGENT / 2) || (soon(list[0].d) && !soon(item.d))) continue;
    const a = await needs(realm, item.sx, item.sz);
    // zu eng für die Scholle samt ihren Ufern: erst den Boden eines Nachbarn, für sich allein
    if (!box && a.banks.length && chunks(a) > most) {
      const [[sx, sz]] = a.banks;
      return { realm, items: [{ realm, sx, sz, only: true }], urgent, area: { x0: sx * SIDE, z0: sz * SIDE, x1: (sx + 1) * SIDE - 1, z1: (sz + 1) * SIDE - 1 } };
    }
    const grown = box ? [Math.min(box[0], a[0]), Math.min(box[1], a[1]), Math.max(box[2], a[2]), Math.max(box[3], a[3])] : a;
    if (box && chunks(grown) > most) continue;
    box = grown;
    items.push(item);
  }
  return { realm, items, urgent, area: { x0: box[0], z0: box[1], x1: box[2], z1: box[3] } };
}

let busy = false;
/** Die Schollen, an denen gerade gearbeitet wird */
let current = new Set();
/** Das Bauwerk, das gerade entsteht ({ realm, site, done: sein Versprechen, urged: jemand ist nah }): Es braucht viele Sekunden, darum wächst nebenher weiter, was
 *  jemand dringend braucht. */
let rising;
/** … und was für eines es ist (für Proben) */
export const raising = () => rising?.site.kind;
/** Vergisst Bauplätze, von denen inzwischen alle weit weg sind: Kommt wieder jemand, stehen sie wieder auf der Liste. */
function forget() {
  for (const [id, [realm, site]] of builds) {
    if (id !== rising?.site.id && !everyone().some(p => p.isValid && realmOf(p.dimension) === realm && toBox(p.location.x, p.location.z, site.box) < FORESIGHT)) builds.delete(id);
  }
}
function raise() {
  const [id, [realm, site]] = builds.entries().next().value;
  rising = { realm, site, urged: false, done: build(realm, site).catch(error => {
    if (error instanceof NotNow) return;
    report(`Bauwerk ${site.kind}`, error);
    broken.add(id);
  }).finally(() => {
    builds.delete(id);
    rising = undefined;
  }) };
}
/** Kommt ihm jemand nah, darf es mehr Zeit kosten: Er steht solange im Nebel davor. */
function urge({ realm, site, urged, done }) {
  if (urged || !everyone().some(p => p.isValid && realmOf(p.dimension) === realm && toBox(p.location.x, p.location.z, site.box) < CLOSE)) return;
  rising.urged = true;
  hurry(done, true);
}
const name = ({ realm, sx, sz }) => `${realm.name}/${sx},${sz}`;
/** Arbeitet den nächsten Stapel ab: lädt die Gegend, dann mehrere Hände zugleich. `calm`: Es kann warten, wenn jemand auf seine Ankunft wartet (die übrigen haben
 *  auch beim Laden ihre eigene Reihe). */
async function serve(list, calm) {
  const { realm, items, area, urgent } = await batch(list);
  if (calm) current = new Set(items.map(name));
  // jemand steht fast schon am Rand des Landes, oder gleich kommt jemand: jetzt darf es etwas mehr kosten
  const pressing = list[0].d < (realm.hasty ? BRINK_SEA : BRINK) || soon(list[0].d) ? promise => hurry(promise, !urgent) : promise => promise;
  await pressing(withLoaded(world.getDimension(realm.id), area, async () => {
    // mehrere zugleich: Solange das Wasser der einen sich setzt, wächst die andere
    const hands = Array.from({ length: realm.sea === undefined ? 2 : 12 }, async () => {
      for (let item = items.shift(); item; item = calm && restless ? undefined : items.shift()) await (item.only ? ground : finish)(item.realm, item.sx, item.sz, calm ? { on: true } : undefined);
    });
    await Promise.all(hands);
  }, calm ? "boden" : "ankunftsland"));
}
async function failed(error) {
  if (!(error instanceof NotNow)) report("Land der eigenen Welten", error);
  await system.waitTicks(20);
}

let rushing = false;
/** Wer auf seine Ankunft wartet oder fast am Ende des Landes steht, hat eigene Hände: Er muss nicht warten, bis fertig ist, was sonst gerade entsteht. */
async function rush() {
  if (rushing) return;
  rushing = true;
  try {
    for (let failures = 0; failures < 3;) {
      const list = wanted().filter(item => item.d < (calls.size ? URGENT / 2 : SCARCE));
      if (!list.length) return;
      await serve(list, false).catch(error => (failures++, failed(error)));
    }
  } finally {
    rushing = false;
  }
}

async function pump() {
  if (busy) return;
  busy = true;
  try {
    for (let failures = 0; failures < 3;) {
      // (solange jemand im Dunkeln wartet, beginnt hier nichts Neues)
      if (calls.size) {
        await system.waitTicks(4);
        continue;
      }
      // Wird jemandem das Land vor den Füßen knapp, oder kommt gleich jemand, dessen Platz noch fehlt, geht das vor
      const list = wanted(), first = list[0]?.d;
      forget();
      if (!soon(first) && !(first < SCARCE) && (rising || builds.size)) {
        if (!rising) raise();
        urge(rising);
        for (let i = 0; i < 5 && rising && !calls.size; i++) await Promise.race([rising.done, system.waitTicks(4)]);
        await system.waitTicks(1);
        continue;
      }
      if (!list.length) return;
      restless = false;
      await serve(list, true).catch(error => (failures++, failed(error)));
    }
  } finally {
    busy = false;
  }
}

every(20, () => {
  if (!calls.size && !dreams.size && !everyone().some(p => p.isValid && realmOf(p.dimension))) return;
  if (calls.size) return void rush();
  if (!busy) return void pump();
  // Fährt jemand los, während noch die ganze Umgebung an der Reihe ist: Was begonnen ist, wird fertig, dann kommt das Land vor ihm
  if (restless) return;
  const [first] = wanted();
  if (first?.d < SCARCE && !current.has(name(first))) restless = true, rush();
}, "Land der eigenen Welten");
world.afterEvents.playerLeave.subscribe(({ playerId }) => trail.delete(playerId));
takeOver(rawOf);
world.afterEvents.worldLoad.subscribe(() => {
  guard("Land nach einem Absturz", () => distrust())();
  reserveUnique(rawOf).catch(error => report("Einmaliges der eigenen Welten", error));
});
