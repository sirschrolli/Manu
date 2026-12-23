// Das Land der eigenen Welten entsteht vor den Spielern her: Scholle für Scholle (64 × 64 Blöcke), die nächste zuerst, bis zum Dunst am Horizont. Was
// fertig ist, steht in der Welt vermerkt und wird nie wieder angefasst – dort haben vielleicht schon Spieler gebaut.
//
//   await ensure(realm, x, z, 40);        // im Umkreis von 40 Blöcken ist danach alles fertig
//   landAt(realm, x, z)                    // „soul_marsh“; undefined, solange dort noch nichts ist
import { BlockVolume, system, world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { every, report } from "../core/time.js";
import { NotNow, withLoaded } from "../world/load.js";
import { hurry, hurrying, work } from "../world/pace.js";
import { STANDING, entryAt, isSettled } from "../world/places.js";
import { block, lay, N, SIDE, STEP } from "./piece.js";
import { realmOf } from "./realms.js";
import { adapt, build, ground as groundOf, PER, reserveUnique, siteOf, takeOver } from "./sites.js";

/** So weit vor den Spielern ist das Land fertig (Blöcke); der Dunst endet ein Stück davor (tools/kaw/worlds.py: FAR, NEAR_FAR). */
const REACH = 152, NEAR_REACH = 100;
/** Zustände einer Scholle; BARE: Boden und Wasser stehen, nur Erze und Bewuchs fehlen noch */
const NOTHING = 0, GROUND = 1, DONE = 2, BARE = 3;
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
}
const cell = v => Math.floor(v / SIDE);
/** Kann man an dieser Stelle stehen (oder schwimmen)? */
export const settled = (realm, x, z) => stateOf(realm, cell(x), cell(z)) >= DONE;

// ------------------------------------------------------------------------------------------------------------ Die gerechneten Schollen
const pieces = new Map(), KEEP = 80;
/** Die rohe Form einer Scholle, ohne Bauwerke (gerechnet wird sie nur einmal, die letzten achtzig bleiben im Gedächtnis). */
async function rawOf(realm, sx, sz) {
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
/** Nach jeder Lage Wasser so viele Ticks Pause: Jeder Wasserblock kommt im Spiel in eine Warteschlange, und je länger sie ist, desto teurer der nächste.
 *  Wartet jemand auf seine Ankunft, zählt die Zeit mehr als die Rechenleistung. */
const SETTLE = 6, SETTLE_FAST = 1;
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
    yield hurrying() ? SETTLE_FAST : SETTLE;
  }
  return true;
}

const extras = [];
/** Was nach Boden und Wasser noch dazukommt (Erze, Bewuchs, Bauwerke): `adorn("Erze", function* (realm, piece) { … })`, der Reihe nach. */
export const adorn = (name, fn) => void extras.push([name, fn]);

const tell = realm => {
  for (const call of calls) if (call.realm === realm) call.check();
};
/** Macht eine Scholle fertig: Boden (auch der Nachbarn am Wasser), das Wasser, dann alles, was darin und darauf ist. Im Meer kommt der Bewuchs erst in einem
 *  zweiten Durchgang: Wer im Boot fährt, braucht zuerst Wasser vor dem Bug. */
async function finish(realm, sx, sz) {
  if (stateOf(realm, sx, sz) === DONE) return;
  const piece = await pieceOf(realm, sx, sz);
  if (stateOf(realm, sx, sz) !== BARE) {
    await ground(realm, sx, sz);
    const banks = shores(realm, piece);
    for (const [dx, dz] of banks) await ground(realm, sx + dx, sz + dz);
    if (piece.layers.length && realm.sea !== undefined && !(await work(flood(realm, piece), "Wasser"))) throw new Error(`Wasser ${realm.name}/${sx},${sz}`);
    mark(realm, sx, sz, BARE);
    tell(realm);
    if (realm.hasty) return;
  }
  for (const [name, fn] of extras) await work(fn(realm, piece), name);
  mark(realm, sx, sz, DONE);
  tell(realm);
}

// ------------------------------------------------------------------------------------------------------------ Bauwerke
const builds = new Map(), broken = new Set();
/** Das Bauwerk, das auf dieser Scholle stehen soll (sobald sein Platz feststeht). */
function siteHere(realm, sx, sz) {
  const cx = Math.floor(sx / PER), cz = Math.floor(sz / PER), site = isSettled(realm.name, cx, cz) ? entryAt(realm.name, cx, cz) : undefined;
  return site && site.entry.s < STANDING && [...groundOf(site)].some(([a, b]) => a === sx && b === sz) ? site : undefined;
}
/** Ist der ganze Grund eines Bauwerks fertig, kommt es auf die Bauliste. */
function checkSite(realm, sx, sz) {
  const site = siteHere(realm, sx, sz);
  if (site && !builds.has(site.id) && !broken.has(site.id) && [...groundOf(site)].every(([a, b]) => stateOf(realm, a, b) === DONE)) builds.set(site.id, [realm, site]);
  return site;
}

// ------------------------------------------------------------------------------------------------------------ Wer Land braucht
const calls = new Set();
/** Jemand wartet auf seine Ankunft: Was gerade in Arbeit ist, wird noch fertig, dann kommt er dran. */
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
        for (const [sx, sz] of around(x, z, reach)) if (stateOf(realm, sx, sz) < DONE || (!realm.hasty && stateOf(realm, sx, sz) === BARE)) return;
        calls.delete(call);
        done();
      },
    };
    calls.add(call);
    call.check();
    if (calls.has(call)) restless = true;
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
const URGENT = -1000, LATER = 70;
/** So nah darf jemand dem unfertigen Land kommen, bevor es eilt */
const BRINK = 56;
/** Alle Schollen, die jetzt gebraucht werden, die dringendste zuerst. */
function wanted() {
  const found = new Map();
  const add = (realm, sx, sz, d) => {
    const state = stateOf(realm, sx, sz);
    if (state === DONE) return;
    if (realm.hasty && state === BARE) {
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
    // wer unterwegs ist, bekommt zuerst den Weg vor sich
    if (Math.hypot(next.x - x, next.z - z) > 24) {
      note(realm, (x + next.x) / 2, (z + next.z) / 2, 48, 64);
      note(realm, next.x, next.z, 64, 56);
    }
  }
  return [...found.values()].sort((a, b) => a.d - b.d);
}

/** Was eine Scholle geladen braucht: sich selbst mit einem Chunk Rand (Bäume ragen hinüber) und die Nachbarn, deren Boden ihr Wasser halten muss. */
async function needs(realm, sx, sz) {
  const area = [sx * SIDE - 16, sz * SIDE - 16, (sx + 1) * SIDE + 15, (sz + 1) * SIDE + 15];
  area.banks = [];
  for (const [dx, dz] of shores(realm, await pieceOf(realm, sx, sz))) {
    if (stateOf(realm, sx + dx, sz + dz) !== NOTHING) continue;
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
    if (item.realm !== realm || (urgent && item.d > URGENT / 2)) continue;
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
async function pump() {
  if (busy) return;
  busy = true;
  try {
    for (let failures = 0; failures < 3;) {
      const list = wanted();
      if (builds.size && !calls.size) {
        const [id, [realm, site]] = builds.entries().next().value;
        await build(realm, site).catch(error => {
          if (error instanceof NotNow) return;
          report(`Bauwerk ${site.kind}`, error);
          broken.add(id);
        });
        builds.delete(id);
        continue;
      }
      if (!list.length) return;
      try {
        restless = false;
        const { realm, items, area, urgent } = await batch(list);
        // jemand steht fast schon am Rand des Landes: jetzt darf es etwas mehr kosten
        const pressing = list[0].d < BRINK ? hurry : promise => promise;
        await pressing(withLoaded(world.getDimension(realm.id), area, async () => {
          // mehrere zugleich: Solange das Wasser der einen sich setzt, wächst die andere
          const hands = Array.from({ length: realm.sea === undefined ? 2 : 12 }, async () => {
            for (let item = items.shift(); item; item = restless ? undefined : items.shift()) await (item.only ? ground : finish)(item.realm, item.sx, item.sz);
          });
          await Promise.all(hands);
        }, urgent ? "ankunftsland" : "boden"));
      } catch (error) {
        failures++;
        if (!(error instanceof NotNow)) report("Land der eigenen Welten", error);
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
takeOver(rawOf);
world.afterEvents.worldLoad.subscribe(() => void reserveUnique(rawOf).catch(error => report("Einmaliges der eigenen Welten", error)));
