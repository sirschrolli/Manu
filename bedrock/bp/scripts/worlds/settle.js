// Das Land der eigenen Welten entsteht vor den Spielern her: Scholle für Scholle (64 × 64 Blöcke), die nächste zuerst, bis zum Dunst am Horizont. Was
// fertig ist, steht in der Welt vermerkt und wird nie wieder angefasst – dort haben vielleicht schon Spieler gebaut.
//
//   await ensure(realm, x, z, 40);        // im Umkreis von 40 Blöcken ist danach alles fertig
//   landAt(realm, x, z)                    // „soul_marsh“; undefined, solange dort noch nichts ist
import { BlockVolume, system, world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { every, report } from "../core/time.js";
import { withLoaded } from "../world/load.js";
import { work } from "../world/pace.js";
import { block, lay, N, SIDE, STEP } from "./piece.js";
import { realmOf } from "./realms.js";

/** So weit vor den Spielern ist das Land fertig (Blöcke); der Dunst endet ein Stück davor (tools/kaw/worlds.py: FAR, NEAR_FAR). */
const REACH = 152, NEAR_REACH = 100;
const NOTHING = 0, GROUND = 1, DONE = 2;
/** Mehr Chunks hält der Bauhof nicht gleichzeitig geladen (das Spiel erlaubt 300) */
const MOST_CHUNKS = 280;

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
}
const cell = v => Math.floor(v / SIDE);
/** Ist das Land an dieser Stelle fertig? */
export const settled = (realm, x, z) => stateOf(realm, cell(x), cell(z)) === DONE;

// ------------------------------------------------------------------------------------------------------------ Die gerechneten Schollen
const pieces = new Map(), KEEP = 60;
/** Die Form einer Scholle (gerechnet wird sie nur einmal, die letzten sechzig bleiben im Gedächtnis). */
export async function pieceOf(realm, sx, sz) {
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
/** Dieselbe Scholle, falls sie schon gerechnet ist. */
export const pieceNow = (realm, sx, sz) => pieces.get(`${realm.name}/${sx},${sz}`)?.piece;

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
  return realm.lands[piece.land[Math.round((x - piece.X) / STEP) * N + Math.round((z - piece.Z) / STEP)]];
}

// ------------------------------------------------------------------------------------------------------------ Setzen
const making = new Map();
/** Legt den Boden einer Scholle (nie zweimal zugleich: Zwei Nachbarn können ihn gleichzeitig brauchen). */
function ground(realm, sx, sz) {
  const key = `${realm.name}/${sx},${sz}`;
  if (stateOf(realm, sx, sz) !== NOTHING) return making.get(key);
  let running = making.get(key);
  if (!running) making.set(key, (running = layGround(realm, sx, sz).finally(() => making.delete(key))));
  return running;
}
async function layGround(realm, sx, sz) {
  const piece = await pieceOf(realm, sx, sz), dimension = world.getDimension(realm.id);
  const done = await work((function* () {
    for (const layer of piece.layers) yield* lay(dimension, piece.X, piece.Z, layer, realm.skins);
    return true;
  })(), "Boden");
  if (!done) throw new Error(`Boden ${realm.name}/${sx},${sz}`);
  mark(realm, sx, sz, GROUND);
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
/** Nach jeder Lage Wasser so viele Ticks Pause: Jeder Wasserblock kommt im Spiel in eine Warteschlange, und je länger sie ist, desto teurer der nächste. */
const SETTLE = 6;
/** Füllt Seen und Meere, Lage für Lage von unten, je Chunk mit so wenigen Quadern wie möglich. */
function* flood(realm, piece) {
  const { X, Z } = piece, { top } = piece.layers[0], dimension = world.getDimension(realm.id), water = block(WATER);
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
  const bottom = Math.min(...low);
  const put = (x0, z0, x1, z1, y) => dimension.fillBlocks(new BlockVolume({ x: X + x0, y, z: Z + z0 }, { x: X + x1, y, z: Z + z1 }), water);
  for (let y = bottom + 1; y <= realm.sea; y++) {
    for (let c = 0; c < 16; c++) {
      if (low[c] >= y) continue;
      const x0 = (c >> 2) * 16, z0 = (c & 3) * 16;
      if (high[c] < y) {
        put(x0, z0, x0 + 15, z0 + 15, y);
        yield;
        continue;
      }
      // am Ufer: Streifen gleicher Breite zusammenfassen
      const open = [];
      for (let x = x0; x < x0 + 16; x++) {
        for (let z = z0; z < z0 + 16; z++) {
          if (depth[x * SIDE + z] >= y) continue;
          let end = z;
          while (end + 1 < z0 + 16 && depth[x * SIDE + end + 1] < y) end++;
          const same = open.find(o => o[1] === z && o[3] === end && o[2] === x - 1);
          if (same) same[2] = x;
          else open.push([x, z, x, end]);
          z = end;
        }
      }
      for (const [a, b, d, e] of open) put(a, b, d, e, y);
      yield;
    }
    yield SETTLE;
  }
  return true;
}

/** Macht eine Scholle fertig: Boden (auch der Nachbarn am Wasser), dann das Wasser. */
async function finish(realm, sx, sz) {
  if (stateOf(realm, sx, sz) === DONE) return;
  const piece = await pieceOf(realm, sx, sz);
  await ground(realm, sx, sz);
  const banks = shores(realm, piece);
  for (const [dx, dz] of banks) await ground(realm, sx + dx, sz + dz);
  if (piece.layers.length && realm.sea !== undefined && !(await work(flood(realm, piece), "Wasser"))) throw new Error(`Wasser ${realm.name}/${sx},${sz}`);
  mark(realm, sx, sz, DONE);
  for (const call of calls) if (call.realm === realm) call.check();
}

// ------------------------------------------------------------------------------------------------------------ Wer Land braucht
const calls = new Set();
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
        for (const [sx, sz] of around(x, z, reach)) if (stateOf(realm, sx, sz) !== DONE) return;
        calls.delete(call);
        done();
      },
    };
    calls.add(call);
    call.check();
    pump();
  });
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

/** Wohin jemand unterwegs ist: der Weg der letzten Sekunde, dreimal so weit voraus (auch auf einem Drachen, dessen Reiter sich nicht selbst bewegt). */
const trail = new Map();
function ahead(player) {
  const { x, z } = player.location, before = trail.get(player.id), now = system.currentTick;
  if (!before || before.dimension !== player.dimension.id) {
    trail.set(player.id, { dimension: player.dimension.id, x, z, at: now, dx: 0, dz: 0 });
    return { x, z };
  }
  if (now - before.at >= 20) {
    const pace = 60 / (now - before.at), limit = v => Math.max(-REACH, Math.min(REACH, v * pace));
    Object.assign(before, { dx: limit(x - before.x), dz: limit(z - before.z), x, z, at: now });
  }
  return { x: x + before.dx * 0.6, z: z + before.dz * 0.6 };
}

/** Alle Schollen, die jetzt gebraucht werden, die dringendste zuerst. */
function wanted() {
  const found = new Map();
  const note = (realm, x, z, reach, bonus) => {
    for (const [sx, sz] of around(x, z, reach)) {
      if (stateOf(realm, sx, sz) === DONE) continue;
      const key = `${realm.name}/${sx},${sz}`, d = distance(x, z, sx, sz) - bonus, known = found.get(key);
      if (!known || d < known.d) found.set(key, { realm, sx, sz, d });
    }
  };
  for (const { realm, x, z, reach } of calls) note(realm, x, z, reach, 1000);
  for (const player of everyone()) {
    const realm = player.isValid && realmOf(player.dimension);
    if (!realm) continue;
    const { x, z } = player.location, reach = weak(player) ? NEAR_REACH : REACH, next = ahead(player);
    note(realm, x, z, reach, 0);
    if (Math.hypot(next.x - x, next.z - z) > 24) note(realm, next.x, next.z, reach * 0.7, 20);
  }
  return [...found.values()].sort((a, b) => a.d - b.d);
}

/** Nimmt so viele Schollen auf einmal, wie geladen bleiben dürfen: die dringendste und ihre Nachbarn. */
function batch(list) {
  const { realm } = list[0], edge = realm.sea === undefined ? 16 : SIDE;
  let box;
  const items = [];
  for (const item of list) {
    if (item.realm !== realm) continue;
    const grown = box ? [Math.min(box[0], item.sx), Math.min(box[1], item.sz), Math.max(box[2], item.sx), Math.max(box[3], item.sz)] : [item.sx, item.sz, item.sx, item.sz];
    const wide = ((grown[2] - grown[0] + 1) * SIDE + 2 * edge) / 16, long = ((grown[3] - grown[1] + 1) * SIDE + 2 * edge) / 16;
    if (wide * long > MOST_CHUNKS) continue;
    box = grown;
    items.push(item);
  }
  return { realm, items, area: { x0: box[0] * SIDE - edge, z0: box[1] * SIDE - edge, x1: (box[2] + 1) * SIDE + edge - 1, z1: (box[3] + 1) * SIDE + edge - 1 } };
}

let busy = false;
async function pump() {
  if (busy) return;
  busy = true;
  try {
    for (let failures = 0; failures < 3;) {
      const list = wanted();
      if (!list.length) return;
      const { realm, items, area } = batch(list);
      try {
        await withLoaded(world.getDimension(realm.id), area, async () => {
          // zwei zugleich: Solange das Wasser der einen sich setzt, wächst die andere
          const hands = [0, 1].map(async () => {
            for (let item = items.shift(); item; item = items.shift()) await finish(item.realm, item.sx, item.sz);
          });
          await Promise.all(hands);
        }, "boden");
      } catch (error) {
        failures++;
        report("Land der eigenen Welten", error);
        await system.waitTicks(20);
      }
    }
  } finally {
    busy = false;
  }
}

every(20, () => {
  if (!busy && (calls.size || everyone().some(p => p.isValid && realmOf(p.dimension)))) pump();
}, "Land der eigenen Welten");
world.afterEvents.playerLeave.subscribe(({ playerId }) => trail.delete(playerId));
