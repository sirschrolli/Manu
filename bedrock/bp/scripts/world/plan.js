// Plant und baut die Welt vor den Spielern her: Sobald jemand in die Nähe eines noch leeren Feldes kommt, wird gewürfelt, was dort steht (nach den
// Häufigkeiten der Java-Mod je Biom), ein Platz gesucht, geebnet und gebaut – weit genug voraus, dass es beim Ankommen schon immer da war.
import { BiomeTypes, system, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { every, report } from "../core/time.js";
import { landscape, raise, variants, work } from "./build.js";
import { RULES } from "./generated/rules.js";
import { SITES } from "./generated/sites.js";
import { Relief } from "./ground.js";
import { NotNow, trace, withLoaded } from "./load.js";
import { hurrying } from "./pace.js";
import { BUILDING, CELL, enter, entryAt, forward, isSettled, placeById, PLANNED, placesNear, settle, STANDING, strike, worldOf, WORLDS } from "./places.js";
import { Dice } from "./random.js";
import { drowned, greatSeats, lesserSeat, ownerAt, REALM_CELL } from "./realms.js";
import { align, findSpot, reach } from "./spot.js";

/** So viel Rand bleibt in jedem Feld frei – zwei Bauwerke haben also mindestens das Doppelte zwischen sich */
const EDGE = 16;
/** So nah an den Rand eines Feldes muss jemand kommen, damit es bebaut wird: weit genug, dass alles steht, bevor es für sein Gerät zählt (pace.js: CLOSE) */
const NEAR = 208;
/** So weit hält sich eine Art von ihresgleichen fern (Java: fast die halbe Breite ihres Rasters): Nicht drei Schmugglerhöhlen an einem Strand */
const SAME = 800, SAME_DEEP = 560;
/** Um den Einstiegspunkt der Welt bleibt es ruhig */
const CALM = 60;
const queue = new Map(), later = new Map();
let busy = false;

const keyOf = (name, cx, cz) => `${name}/${cx},${cz}`;
const cell = v => Math.floor(v / CELL);
const inner = (cx, cz) => ({ x0: cx * CELL + EDGE, z0: cz * CELL + EDGE, x1: (cx + 1) * CELL - EDGE - 1, z1: (cz + 1) * CELL - EDGE - 1 });

// ------------------------------------------------------------------------------------------------ Was es nur einmal gibt
/** Drachennester, Siegelkreis, Atoll: jedes in seinem Sechstel, so weit draußen wie in Java. Beim ersten Mal gesucht und vorgemerkt. */
const SECTORS = ["fire", "ice", "lightning", "nature", "earth", "water"].map(e => `${e}_dragon_lair`);

/** Die nächste Stelle eines Bioms im Umkreis, ohne etwas zu laden (4 ms, wenn es nah ist; das Spiel verlangt mindestens 128 Blöcke Höhe). */
function biomeNear(dimension, biome, x, z, radius) {
  if (!BiomeTypes.get(biome)) return undefined;
  try {
    return dimension.calculateClosestBiomeFromSeed({ x, y: 64, z }, biome, { boundingSize: { x: radius * 2, y: 128, z: radius * 2 } });
  } catch (error) {
    report(`Biomsuche ${biome}`, error);
    return undefined;
  }
}

/** Die nächste Stelle, an die eine Art gehört: { x, z, d }. Liegt eine näher als `enough`, wird nicht weiter gesucht. (Weit weg dauert jede Frage nach einem
 *  Biom zehn Millisekunden: dann `yield* closely(…)`, das nach jeder abgibt.) */
function* closely(dimension, kind, x, z, radius, enough = 0) {
  let best;
  for (const biome of RULES.homes[kind] ?? []) {
    const at = biomeNear(dimension, biome, x, z, radius), d = at && Math.hypot(at.x - x, at.z - z);
    if (at && (!best || d < best.d)) best = { x: at.x, z: at.z, d };
    if (best?.d <= enough) break;
    yield;
  }
  return best;
}
function closest(...what) {
  const steps = closely(...what);
  for (;;) {
    const { done, value } = steps.next();
    if (done) return value;
  }
}
/** Von der Grenze eines Bioms ein Stück hinein: Ringsum wird nachgesehen, auf welcher Seite es weitergeht. */
function* inside(dimension, kind, { x, z }, step = 64) {
  let dx = 0, dz = 0;
  const good = [];
  for (let k = 0; k < 8; k++) {
    const a = (k * Math.PI) / 4, px = x + Math.cos(a) * step, pz = z + Math.sin(a) * step;
    if ((closest(dimension, kind, px, pz, 64, 12)?.d ?? 99) <= 12) {
      dx += Math.cos(a);
      dz += Math.sin(a);
      good.push([px, pz]);
    }
    yield;
  }
  const far = Math.hypot(dx, dz);
  // (rundum dasselbe Biom: mitten darin)
  if (!good.length || far < 0.5) return { x, z };
  const deep = { x: x + (dx / far) * step, z: z + (dz / far) * step };
  if ((closest(dimension, kind, deep.x, deep.z, 64, 12)?.d ?? 99) <= 12) return deep;
  return { x: good[0][0], z: good[0][1] };
}

function free(name, x, z) {
  const cx = cell(x), cz = cell(z);
  return !isSettled(name, cx, cz) && !entryAt(name, cx, cz) && Math.hypot(x, z) > 160;
}
/** Eine Stelle in diesem Feld, an die eine Art gehört; undefined, wenn das Feld vergeben ist oder dort nichts passt. */
function homeIn(name, dimension, kind, cx, cz, near) {
  if (isSettled(name, cx, cz) || entryAt(name, cx, cz) || promised(name, cx, cz)) return undefined;
  const middle = { x: (cx + 0.5) * CELL, z: (cz + 0.5) * CELL }, from = near ?? middle;
  const at = closest(dimension, kind, from.x, from.z, near ? 64 : 100, 8);
  // nicht zu nah an den Rand des Feldes, dort bliebe kein Platz
  return at && cell(at.x) === cx && cell(at.z) === cz ? { x: Math.max(cx * CELL + 72, Math.min((cx + 1) * CELL - 73, at.x)), z: Math.max(cz * CELL + 72, Math.min((cz + 1) * CELL - 73, at.z)) } : undefined;
}

/** Merkt ein Bauwerk für ein Feld vor; gebaut wird es, wenn jemand in die Nähe kommt. */
export function reserve(name, kind, x, z, extra = {}) {
  return enter(name, cell(x), cell(z), { k: kind, p: [Math.round(x), 64, Math.round(z)], s: PLANNED, ...extra });
}

function* findUnique() {
  const dimension = world.getDimension(WORLDS.overworld), dice = new Dice(0x0e57), base = dice.next() * Math.PI * 2;
  const wanted = [...SECTORS.map((kind, i) => [kind, base + (i * Math.PI) / 3, 0.5]), ["seal_circle", dice.next() * Math.PI * 2, Math.PI], ["sunken_atoll", dice.next() * Math.PI * 2, Math.PI]];
  for (const [kind, angle, wide] of wanted) {
    if (!SITES[kind] || placesNear(dimension, { x: 0, z: 0 }, 6000, kind, true).length) continue;
    const [low, high] = RULES.alone[kind], middle = (low + high) / 2;
    let best;
    // erst im eigenen Sechstel, dann ringsum: Wo liegt das passende Biom in der richtigen Entfernung?
    for (let i = 0; i < 18 && !best; i++) {
      const a = angle + (i < 6 ? (dice.next() - 0.5) * 2 * wide : ((i - 6) * Math.PI) / 6), r = i % 2 ? middle : dice.range(low, high);
      const x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r), found = yield* closely(dimension, kind, x, z, i < 6 ? 640 : 1024);
      if (!found) continue;
      // ein Stück weiter hinein ins Biom, nicht genau auf die Grenze
      const { x: px, z: pz } = yield* inside(dimension, kind, found), far = Math.hypot(px, pz);
      if (far > low * 0.8 && far < high * 1.2 && free("overworld", px, pz)) best = [px, pz];
    }
    // findet sich kein passendes Biom, dann eben irgendwo in der richtigen Entfernung
    for (let i = 0; i < 30 && !best; i++) {
      const a = angle + (dice.next() - 0.5) * 2 * wide, r = dice.range(low, high), x = Math.cos(a) * r, z = Math.sin(a) * r;
      if (free("overworld", x, z)) best = [x, z];
    }
    if (best) reserve("overworld", kind, ...best);
    trace("einmalig", kind, best?.map(Math.round), best ? "" : "ohne Platz");
    yield;
  }
  for (const seat of greatSeats()) {
    if (!entryAt("overworld", cell(seat.x), cell(seat.z))) {
      const found = yield* closely(dimension, "realm_castle", seat.x, seat.z, 768);
      const at = found && free("overworld", found.x, found.z) ? found : seat;
      reserve("overworld", "realm_castle", at.x, at.z, { v: seat.variant, r: seat.id });
    }
  }
}

// ------------------------------------------------------------------------------------------------ Ein Feld bebauen
/** Was in einem Feld auf jeden Fall steht: Vorgemerktes oder der Sitz eines Reichs. */
function promised(name, cx, cz) {
  const entry = entryAt(name, cx, cz);
  if (entry && entry.entry.s < STANDING) return entry.entry;
  if (name !== "overworld") return undefined;
  const seat = lesserSeat(Math.floor((cx * CELL) / REALM_CELL), Math.floor((cz * CELL) / REALM_CELL));
  if (seat && cell(seat.x) === cx && cell(seat.z) === cz) return { k: "realm_castle", v: seat.variant, r: seat.id, p: [seat.x, 64, seat.z] };
  return undefined;
}

/** Nimmt einen Rahmen samt Inhalt fort. */
async function plunder(dimension, at) {
  dimension.setBlockType(at, "minecraft:air");
  await system.waitTicks(1);
  for (const item of dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 2 })) item.remove();
}

/** Baut und trägt ein. */
async function construct(name, dimension, cx, cz, kind, spot, relief, extra, more) {
  trace("baue", kind, spot.variant, spot.x, spot.y, spot.z);
  const entry = { k: kind, v: spot.variant, p: [spot.x, spot.y, spot.z], s: BUILDING, ...more };
  enter(name, cx, cz, entry, extra);
  const { lifts } = await raise(kind, { dimension, x: spot.x, y: spot.y, z: spot.z, variant: spot.variant, relief, spread: spot.spread ?? 0 });
  if (lifts) entry.h = lifts;
  entry.s = STANDING;
  const place = enter(name, cx, cz, entry, extra);
  // die Schwingen des Sternenreiters hängen nur in drei von fünf Sternwarten
  if (kind === "starwatch" && Math.random() > 0.6) for (const at of place.marks("elytra")) await plunder(dimension, at);
  emit("place_built", { place });
}

const biomeAt = (dimension, x, y, z) => {
  try {
    return dimension.getBiome({ x, y, z })?.id;
  } catch {
    return undefined;
  }
};

/** Bebaut ein Feld; danach gilt es als erledigt. */
async function develop(name, cx, cz) {
  const dimension = world.getDimension(WORLDS[name]), rules = RULES.worlds[name] ?? {}, dice = new Dice(0xce11, cx, cz, name.length);
  const area = inner(cx, cz), sure = promised(name, cx, cz);
  const x = sure?.p[0] ?? cx * CELL + dice.range(72, CELL - 73), z = sure?.p[2] ?? cz * CELL + dice.range(72, CELL - 73);
  const luck = dice.next(), depth = dice.next();
  // erst nur eine Ecke laden: Welches Biom ist das, und was käme hier in Frage?
  let kinds = [], deep;
  const rare = (kind, far = SAME) => !placesNear(dimension, { x, z }, far, kind, true).length;
  await withLoaded(dimension, { x0: x - 8, z0: z - 8, x1: x + 8, z1: z + 8 }, () => {
    const relief = new Relief(dimension), top = relief.at(x, z)?.y ?? 64, biome = biomeAt(dimension, x, top, z);
    const lots = rules.biomes?.[biome];
    if (sure) kinds = [sure.k];
    else if (lots && luck < lots[0] && Math.hypot(x, z) > CALM + 60) kinds = dice.order(lots[1]).filter(kind => rare(kind)).slice(0, 5);
    trace("Feld", cx, cz, biome, "Los", luck.toFixed(2), "von", lots?.[0], kinds.join(","));
    const under = rules.deep?.[biomeAt(dimension, x, -30, z)] ?? rules.deep?.[biome];
    if (under && depth < under[0]) deep = dice.order(under[1]).find(kind => rare(kind, SAME_DEEP));
  });
  // am Ufer: was an die Wasserkante gehört, kommt vor allem anderen
  const shore = sure ? undefined : await work(findShore(dimension, rules.shore, x, z, area, dice, rare), "Ufersuche");
  if (shore) kinds = [shore.kind, ...kinds];
  if (kinds.length || deep) {
    const r = Math.min(124, Math.max(0, ...kinds.slice(0, 4).map(reach)) + 40), mid = shore ?? { x, z }, around = [[mid.x, mid.z, r]];
    // (gegraben wird an der ersten Stelle, auch wenn der Strand woanders liegt)
    if (deep) around.push([x, z, Math.min(124, reach(deep) + 24)]);
    const box = { x0: Math.max(area.x0 - 16, Math.min(...around.map(a => a[0] - a[2]))), z0: Math.max(area.z0 - 16, Math.min(...around.map(a => a[1] - a[2]))),
      x1: Math.min(area.x1 + 16, Math.max(...around.map(a => a[0] + a[2]))), z1: Math.min(area.z1 + 16, Math.max(...around.map(a => a[1] + a[2]))) };
    const within = { x0: Math.max(area.x0, box.x0 + 8), z0: Math.max(area.z0, box.z0 + 8), x1: Math.min(area.x1, box.x1 - 8), z1: Math.min(area.z1, box.z1 - 8) };
    await withLoaded(dimension, box, async () => {
      const relief = new Relief(dimension);
      for (const kind of kinds) {
        // Versprochenes sucht sich erst nebenan etwas Besseres; an Land entsteht es am Ende trotzdem (eine Stammburg gleich hier)
        const must = !sure ? 0 : ["land", "rock"].includes(SITES[kind].ground) && ((sure.m ?? 0) >= MOVES || variants(kind)[sure.v]?.info?.great) ? 2 : 1;
        const spot = await work(findSpot(kind, { dimension, relief, area: within, x: mid.x, z: mid.z, dice, must, variant: sure?.v }), "Platzsuche");
        trace(kind, spot ? `passt (${spot.cost.toFixed(1)})` : "passt hier nicht");
        if (!spot) continue;
        await construct(name, dimension, cx, cz, kind, spot, relief, "", sure?.r && { r: sure.r });
        break;
      }
      if (deep) await dig(name, dimension, cx, cz, deep, x, z, dice, relief);
      if (name === "overworld") await watchtower(dimension, cx, cz, dice, relief, box);
    });
  }
  const left = entryAt(name, cx, cz), zone = left?.standing && SITES[left.kind].zone;
  // die Landschaft um ein Nest reicht über das Feld hinaus: eigens laden
  if (zone) {
    const [x0, , z0, x1, , z1] = zone.box;
    await withLoaded(dimension, { x0: left.x + x0, z0: left.z + z0, x1: left.x + x1, z1: left.z + z1 }, () => landscape(left.kind, { dimension, x: left.x, y: left.y, z: left.z }));
  }
  if (left && left.entry.s < STANDING) {
    // versprochen, aber hier ging es nicht: ein Reich ohne Burg gibt es nicht; alles andere sucht sich das Nachbarfeld
    strike(name, cx, cz);
    if (sure?.r) drowned.add(sure.r);
    else if (sure) await work(move(name, dimension, sure, cx, cz), "Verlegen");
  } else if (sure?.r && !left) drowned.add(sure.r);
  settle(name, cx, cz);
}

/** So oft darf etwas Vorgemerktes in ein Nachbarfeld ausweichen; danach entsteht es, wo es ist, und das Gelände muss sich fügen. */
const MOVES = 2;
/** Verlegt etwas Vorgemerktes in das nächste freie Feld – wenn es geht, in eines mit dem richtigen Biom. */
function* move(name, dimension, entry, cx, cz) {
  const [x, , z] = entry.p, more = { m: (entry.m ?? 0) + 1, ...(entry.v === undefined ? {} : { v: entry.v }) };
  let spare;
  for (let r = 1; r <= 4; r++) {
    const ring = [];
    for (let i = -r; i <= r; i++) for (let j = -r; j <= r; j++) if (Math.max(Math.abs(i), Math.abs(j)) === r) ring.push([cx + i, cz + j]);
    ring.sort((a, b) => Math.hypot((a[0] + 0.5) * CELL - x, (a[1] + 0.5) * CELL - z) - Math.hypot((b[0] + 0.5) * CELL - x, (b[1] + 0.5) * CELL - z));
    for (const [a, b] of ring) {
      if (isSettled(name, a, b) || entryAt(name, a, b) || promised(name, a, b)) continue;
      spare ??= { x: (a + 0.5) * CELL, z: (b + 0.5) * CELL };
      const at = homeIn(name, dimension, entry.k, a, b);
      yield;
      if (at) return void forward(name, cx, cz, reserve(name, entry.k, at.x, at.z, more));
    }
  }
  if (spare) forward(name, cx, cz, reserve(name, entry.k, spare.x, spare.z, more));
}

/** Sucht in der Nähe einen Strand, ohne etwas zu laden. */
function* findShore(dimension, lots, x, z, area, dice, rare) {
  if (!lots) return undefined;
  for (const [biome, [chance, list]] of Object.entries(lots)) {
    const at = biomeNear(dimension, biome, x, z, 128);
    yield;
    if (!at || at.x < area.x0 + 24 || at.x > area.x1 - 24 || at.z < area.z0 + 24 || at.z > area.z1 - 24) continue;
    const kind = dice.next() < chance ? dice.order(list).find(k => rare(k)) : undefined;
    if (kind) return { kind, x: Math.round(at.x), z: Math.round(at.z) };
  }
  return undefined;
}

/** Tief im Fels: braucht keinen Platz an der Oberfläche. */
async function dig(name, dimension, cx, cz, kind, x, z, dice, relief) {
  const [low, high] = RULES.depths[kind], variant = dice.int(variants(kind).length), spec = variants(kind)[variant], b = spec.box;
  // ganz im eigenen Feld: Nur das ist geladen
  const fit = (v, c, low, high, corner) => {
    const least = c * CELL + 2 - low, most = (c + 1) * CELL - 3 - high;
    return align(Math.max(least, Math.min(most, v)), corner, least, most);
  };
  x = fit(x, cx, b[0], b[3], spec.tiles[0][0]);
  z = fit(z, cz, b[2], b[5], spec.tiles[0][2]);
  const top = relief.survey(x - 16, z - 16, x + 16, z + 16, 8);
  if (!top.n) return;
  const y = Math.min(dice.range(low, high), top.low - spec.box[4] - 10);
  if (y + spec.box[1] < -58) return;
  await construct(name, dimension, cx, cz, kind, { x, y, z, variant }, relief, "t");
}

/** Wachtürme an den Grenzen der Reiche: auf den Ecken der Felder, wo sonst nichts steht. */
async function watchtower(dimension, cx, cz, dice, relief, box) {
  const x = cx * CELL, z = cz * CELL;
  if (x < box.x0 + 8 || z < box.z0 + 8 || dice.next() < 0.4 || Math.hypot(x, z) < 200) return;
  const own = ownerAt(x, z);
  if (!own || [[96, 0], [-96, 0], [0, 96], [0, -96]].every(([a, b]) => ownerAt(x + a, z + b)?.id === own.id)) return;
  const design = own.design.split("/")[1], fits = variants("realm_tower").map((v, i) => [v, i]).filter(([v]) => v.name.startsWith(`watch/${design}_`));
  if (!fits.length) return;
  const spot = await work(findSpot("realm_tower", { dimension, relief, area: { x0: x - 14, z0: z - 14, x1: x + 14, z1: z + 14 }, x, z, dice, variant: dice.pick(fits)[1] }), "Wachturm");
  if (spot) await construct("overworld", dimension, cx, cz, "realm_tower", spot, relief, "w", { r: own.id });
}

// ------------------------------------------------------------------------------------------------ Der Bauhof
/** Sieht nach, wer wo ist, und stellt leere Felder in die Schlange. */
function look() {
  for (const player of everyone()) {
    const name = worldOf(player.dimension);
    if (!name || !RULES.worlds[name] || PRIVATE.has(name)) continue;
    const { x, z } = player.location;
    for (let cx = cell(x - NEAR); cx <= cell(x + NEAR); cx++) {
      for (let cz = cell(z - NEAR); cz <= cell(z + NEAR); cz++) {
        const key = keyOf(name, cx, cz);
        if (!queue.has(key) && !isSettled(name, cx, cz) && (later.get(key) ?? 0) < system.currentTick) queue.set(key, [name, cx, cz]);
      }
    }
  }
}
/** Welten, die ihr Gelände selbst erzeugen, bauen ihre Bauwerke gleich mit (worlds/sites.js): Name -> Suche nach dem nächsten Bauwerk einer Art */
export const PRIVATE = new Map();

/** Das Feld, das einem Spieler am nächsten liegt; was keiner mehr braucht, fällt heraus. */
function next() {
  const players = everyone();
  let best, low = Infinity;
  for (const [key, [name, cx, cz]] of queue) {
    const d = Math.min(...players.filter(p => worldOf(p.dimension) === name).map(p => Math.hypot((cx + 0.5) * CELL - p.location.x, (cz + 0.5) * CELL - p.location.z)));
    if (d > 700) queue.delete(key);
    else if (d < low) {
      low = d;
      best = key;
    }
  }
  return best;
}

async function pump() {
  // (wartet jemand auf seine Ankunft in einer anderen Welt, hat das Vorrang)
  if (busy || hurrying()) return;
  const key = next();
  if (!key) return;
  busy = true;
  try {
    await develop(...queue.get(key));
  } catch (error) {
    // gerade zu viel los: in einer Minute noch einmal
    if (error instanceof NotNow) {
      later.set(key, system.currentTick + 1200);
      trace("später", key, error.message);
    } else {
      report(`Feld ${key}`, error);
      settle(...queue.get(key));
    }
  } finally {
    queue.delete(key);
    busy = false;
    system.run(pump);
  }
}

/** Baut ein Feld sofort (für Proben und Befehle). */
export async function settleCell(name, cx, cz) {
  while (busy) await system.waitTicks(5);
  busy = true;
  try {
    if (!isSettled(name, cx, cz)) await develop(name, cx, cz);
  } finally {
    queue.delete(keyOf(name, cx, cz));                                     // stand es schon in der Schlange, käme sonst ein zweites Bauwerk daneben
    busy = false;
  }
}

/** Weiter sucht das Spiel nicht nach einem Biom (breitere Kästen lehnt es ab). */
const FARTHEST = 3200;
/**
 * Das nächste Bauwerk einer Art: eins, das schon steht oder vorgemerkt ist – sonst wird im nächsten passenden Biom eins vorgemerkt, das genau dort
 * entsteht, sobald jemand hinkommt. So führt eine Karte oder ein Auftrag nie ins Leere. Gibt einen Place zurück (oder undefined).
 */
export async function nearest(kind, dimension, location, { within = 1500, reach: far = FARTHEST } = {}) {
  const name = worldOf(dimension);
  if (PRIVATE.has(name)) return PRIVATE.get(name)(kind, location, within);
  const known = placesNear(dimension, location, within, kind, true)[0];
  if (known || !name || !SITES[kind] || RULES.alone[kind]) return known ?? placesNear(dimension, location, 20000, kind, true)[0];
  return work((function* () {
    const seen = new Set(), most = Math.min(far, 8192);
    let best;
    const consider = (cx, cz, near) => {
      const key = `${cx},${cz}`;
      if (seen.has(key)) return false;
      const at = homeIn(name, dimension, kind, cx, cz, near);
      // (was näher am Rand lag, darf mit seiner Mitte noch einmal)
      if (at || !near) seen.add(key);
      const d = at && Math.hypot(at.x - location.x, at.z - location.z);
      if (at && d <= most && (!best || d < best.d)) best = { ...at, d };
      return Boolean(at);
    };
    // erst das Einfache: von hier aus das nächste jeder Art Land; meist ist dort (oder gleich daneben) noch ein Feld frei
    for (const size of [768, 1536, FARTHEST]) {
      if (size > most && size !== 768) break;
      for (const biome of RULES.homes[kind] ?? []) {
        const at = biomeNear(dimension, biome, location.x, location.z, size);
        yield;
        if (best?.d < RING / 2) break;
        if (!at || consider(cell(at.x), cell(at.z), at)) continue;
        for (const [i, j] of AROUND) if (consider(cell(at.x) + i, cell(at.z) + j)) break;
        yield;
        if (best?.d < RING / 2) break;
      }
      if (best) return reserve(name, kind, best.x, best.z);
    }
    // alles vergeben: in Ringen um den Ort, von jedem Punkt aus das nächste passende Biom, und dort ein freies Feld
    for (let ring = 1; ring * RING <= most; ring++) {
      if (best && best.d < (ring - 1) * RING) break;
      const count = ring * 6;
      for (let k = 0; k < count; k++) {
        const a = (k / count) * Math.PI * 2, x = location.x + Math.cos(a) * ring * RING, z = location.z + Math.sin(a) * ring * RING;
        for (const biome of RULES.homes[kind] ?? []) {
          const at = biomeNear(dimension, biome, x, z, RING * 0.6);
          yield;
          if (!at || consider(cell(at.x), cell(at.z), at)) continue;
          for (const [i, j] of AROUND) {
            if (consider(cell(at.x) + i, cell(at.z) + j)) break;
            yield;
          }
          if (best?.d < RING / 2) break;
        }
      }
    }
    return best && reserve(name, kind, best.x, best.z);
  })(), "Suche");
}
/** Abstand der Punkte, von denen aus gesucht wird; die Nachbarn eines Feldes */
const RING = 768, AROUND = [[1, 0], [-1, 0], [0, 1], [0, -1], [1, 1], [-1, -1], [1, -1], [-1, 1]];

/** Baut etwas Vorgemerktes sofort und gibt den fertigen Ort zurück – auch wenn es ein Feld weiter ziehen musste. */
export async function realize(place) {
  let now = place;
  for (let i = 0; i < 20 && now && !now.standing && !PRIVATE.has(now.world); i++) {
    await settleCell(now.world, cell(now.x), cell(now.z));
    now = placeById(place.id);
  }
  return now;
}

/** Sucht die einmaligen Orte sofort (für Proben). */
export const prepareUnique = () => work(findUnique(), "Einmaliges");

let ready = false;
world.afterEvents.worldLoad.subscribe(() => {
  every(20, () => {
    if (!everyone().length) return;
    if (!ready) {
      ready = true;
      work(findUnique(), "Einmaliges").then(() => every(40, look, "Bauhof"));
    }
    pump();
  }, "Bauhof");
});
