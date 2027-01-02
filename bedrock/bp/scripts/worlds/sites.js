// Bauwerke in den eigenen Welten. Das Land kennt sie, bevor es entsteht: Je Feld von 256 Blöcken wird einmal gewürfelt, was dort steht (nach den
// Häufigkeiten der Java-Mod, wie world/plan.js in der Oberwelt), der beste Platz aus den gerechneten Höhen gesucht und das Gelände gleich passend
// gerechnet – eben unter dem Haus, sanft ringsum, eine Grube unter dem, was tief im Meer steht. Gebaut wird, sobald alle seine Schollen fertig sind.
import { world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { report } from "../core/time.js";
import { raise } from "../world/build.js";
import { RULES } from "../world/generated/rules.js";
import { SITES } from "../world/generated/sites.js";
import { distances } from "../world/ground.js";
import { trace, withLoaded } from "../world/load.js";
import { work } from "../world/pace.js";
import { patch } from "../world/patch.js";
import { BUILDING, CELL, enter, entryAt, isSettled, PLANNED, placesNear, settle, STANDING } from "../world/places.js";
import { PRIVATE } from "../world/plan.js";
import { Dice } from "../world/random.js";
import { recent } from "../world/recent.js";
import { bearing, HOW, rounds, samples, thrown } from "../world/rings.js";
import { span } from "../world/spot.js";
import { gaps } from "../world/torn.js";
import { N, NONE, PATCHES, SIDE, STEP, under } from "./piece.js";
import { REALMS, realmOf } from "./realms.js";
import { tint } from "./tint.js";

/** So viel Rand bleibt in jedem Feld frei */
const EDGE = 18;
/** Schollen je Feld */
const PER = CELL / SIDE;
/** Was in Java auf einer festen Höhe schwebt (Ursprung des Musters) */
const HEIGHTS = { void_throne: [140], world_eater_hoard: [140], clock_tower: [104, 112, 120, 128], star_web: [96, 112, 128, 144], sky_hermitage: [184] };
/** Was im Meer eine Grube braucht: so tief unter der Oberfläche liegt ihr Grund, so weit ist sie */
const PITS = { kraken_maw: [37, 44] };
const cellOf = v => Math.floor(v / CELL);
const smooth = t => t * t * (3 - 2 * t);
const box = spec => spec.box ?? spec.whole ?? [0, 1, 2].map(i => Math.min(...spec.parts.map(p => p.box[i]))).concat([3, 4, 5].map(i => Math.max(...spec.parts.map(p => p.box[i]))));

// ------------------------------------------------------------------------------------------------------------ Würfeln
/** Rohe Schollen eines Kastens (ohne Bauwerke), als Auskunft über Höhen: `top(x, z, lage)`, `land(x, z)` */
async function survey(realm, raw, x0, z0, x1, z1) {
  const pieces = new Map(), wanted = [];
  for (let sx = Math.floor(x0 / SIDE); sx <= Math.floor(x1 / SIDE); sx++) for (let sz = Math.floor(z0 / SIDE); sz <= Math.floor(z1 / SIDE); sz++) wanted.push([sx, sz]);
  // (alle zugleich: Nacheinander kostete jede zwei Ticks, und darauf wartet, wer gerade reist)
  await Promise.all(wanted.map(async ([sx, sz]) => pieces.set(`${sx},${sz}`, await raw(realm, sx, sz))));
  const at = (x, z) => pieces.get(`${Math.floor(x / SIDE)},${Math.floor(z / SIDE)}`);
  return {
    top(x, z, layer = 0) {
      const p = at(x, z), h = p?.layers[layer]?.top[(x - p.X) * SIDE + z - p.Z];
      return h === NONE ? undefined : h;
    },
    /** Der höchste Boden irgendeiner Lage unter `most` */
    ground(x, z, most = 999) {
      const p = at(x, z);
      let best;
      for (const l of p?.layers ?? []) {
        const h = l.top[(x - p.X) * SIDE + z - p.Z];
        if (h !== NONE && h <= most && (best === undefined || h > best)) best = h;
      }
      return best;
    },
    land(x, z) {
      const p = at(x, z);
      return p && realm.lands[p.land[Math.round((x - p.X) / STEP) * N + Math.round((z - p.Z) / STEP)]];
    },
    /** Treibt hier eine Insel, die eine Gegend für sich ist (nur in der Schattenwelt; die des Feenreichs gehören zu dem Land darunter)? */
    above(x, z) {
      const p = at(x, z);
      return p?.above !== undefined && this.top(x, z, 1) !== undefined ? realm.lands[p.above] : undefined;
    },
  };
}

function* points([x0, z0, x1, z1], x, z, n = 7) {
  for (let i = 0; i <= n; i++) for (let j = 0; j <= n; j++) yield [Math.round(x + x0 + ((x1 - x0) * i) / n), Math.round(z + z0 + ((z1 - z0) * j) / n)];
}
/** Die Mitte einer Zahlenreihe und wie weit sie auseinanderliegt (ohne die äußersten) */
function middle(list) {
  list.sort((a, b) => a - b);
  return [list[list.length >> 1], list[Math.floor((list.length - 1) * 0.92)] - list[Math.floor((list.length - 1) * 0.08)]];
}

/** Je Untergrund: Wie gut passt das Bauwerk hierher? { y: Ursprung, cost } oder nichts */
const TESTS = {
  land({ realm, look, size, x, z }) {
    const heights = [];
    let gaps = 0, wet = 0, n = 0;
    for (const [px, pz] of points(size, x, z)) {
      const h = realm.sea === undefined ? look.ground(px, pz) : look.top(px, pz);
      n++;
      if (h === undefined) gaps++;
      else if (realm.sea !== undefined && h <= realm.sea) wet++;
      else heights.push(h);
    }
    if (heights.length < n * 0.5 || wet > n * 0.25) return undefined;
    const [h, spread] = middle(heights);
    return { y: h + 1, cost: spread + (wet * 30 + gaps * 14) / n };
  },
  seabed({ realm, look, spec, size, x, z }) {
    const heights = [];
    for (const [px, pz] of points(size, x, z)) heights.push(look.top(px, pz));
    const [h, spread] = middle(heights), high = box(spec)[4];
    if (h > realm.sea - 5) return undefined;
    // was höher ist als das Wasser tief, bekommt eine Senke
    return { y: Math.min(h + 1, realm.sea - high - 1), cost: spread + Math.max(0, h + 1 + high - realm.sea) / 6 };
  },
  water({ realm, look, size, x, z }) {
    let shallow = 0, n = 0;
    for (const [px, pz] of points(size, x, z)) {
      n++;
      if (look.top(px, pz) > realm.sea - 4) shallow++;
    }
    return shallow > n * 0.12 ? undefined : { y: realm.sea + 1, cost: shallow };
  },
  air({ kind, realm, dice }) {
    const heights = HEIGHTS[kind] ?? [realm.home - 14, realm.home, realm.home + 16];
    return { y: dice.pick(heights), cost: 0 };
  },
  /** An der Kante einer Insel: vorne nichts, hinten fester Grund */
  edge({ look, spec, x, z }) {
    const [sx, sz] = [[0, 1], [-1, 0], [0, -1], [1, 0]][spec.turn ?? 0], heights = [];
    let open = 0;
    for (let along = -8; along <= 8; along += 4) {
      for (const out of [9, 14, 20]) if (look.ground(x + sx * out - sz * along, z + sz * out + sx * along) === undefined) open++;
      for (const back of [-2, -7, -12]) {
        const h = look.ground(x + sx * back - sz * along, z + sz * back + sx * along);
        if (h !== undefined) heights.push(h);
      }
    }
    if (open < 11 || heights.length < 11) return undefined;
    const [h, spread] = middle(heights);
    return spread > 9 ? undefined : { y: h + 1, cost: 30 - open - heights.length + spread };
  },
};
TESTS.rock = TESTS.coast = TESTS.land;

/** Sucht im Feld den besten Platz für eine Art; ringsum in immer weiteren Kreisen. */
async function find(realm, raw, kind, cx, cz, x, z, dice, must) {
  const site = SITES[kind], ground = site.ground, list = site.variants.map((_, i) => [i, dice.next()]).sort((a, b) => a[1] - b[1]).map(e => e[0]);
  const area = { x0: cx * CELL + EDGE, z0: cz * CELL + EDGE, x1: (cx + 1) * CELL - EDGE, z1: (cz + 1) * CELL - EDGE };
  let best;
  for (const variant of ground === "edge" ? list : list.slice(0, 1)) {
    const spec = site.variants[variant], size = ground === "air" || ground === "water" ? [0, 2, 3, 5].map(i => box(spec)[i]) : span(spec);
    const clamp = (v, low, high) => Math.max(low, Math.min(high, v));
    for (const r of [0, 24, 48, 80]) {
      const spots = Array.from({ length: r ? 8 : 1 }, (_, k) => [clamp(Math.round(x + Math.cos(k * Math.PI / 4) * r), area.x0 - size[0], area.x1 - size[2]), clamp(Math.round(z + Math.sin(k * Math.PI / 4) * r), area.z0 - size[1], area.z1 - size[3])]);
      const xs = spots.map(s => s[0]), zs = spots.map(s => s[1]);
      const look = await survey(realm, raw, Math.max(cx * CELL, Math.min(...xs) + size[0] - 20), Math.max(cz * CELL, Math.min(...zs) + size[1] - 20), Math.min((cx + 1) * CELL - 1, Math.max(...xs) + size[2] + 20), Math.min((cz + 1) * CELL - 1, Math.max(...zs) + size[3] + 20));
      for (const [px, pz] of spots) {
        const found = TESTS[ground]?.({ kind, realm, look, spec, size, x: px, z: pz, dice });
        if (found && (!best || found.cost + r / 20 < best.cost)) best = { x: px, z: pz, y: found.y, variant, cost: found.cost + r / 20 };
      }
      if (best && best.cost < 5 + r / 12) return best;
    }
  }
  // was versprochen ist, steht notfalls genau dort (das Gelände richtet sich danach)
  return best && (must || best.cost < 16) ? best : must ? { x: Math.round(x), z: Math.round(z), y: (realm.sea ?? realm.home) + 2, variant: 0, cost: 99 } : undefined;
}

const planning = new Map();
/** Was steht in diesem Feld? Ein Place mit genauem Platz (auch wenn es noch nicht gebaut ist) oder nichts. `raw`: gibt rohe Schollen. */
export function siteOf(realm, cx, cz, raw) {
  const key = `${realm.name}/${cx},${cz}`;
  let running = planning.get(key);
  if (!running) {
    running = plan(realm, cx, cz, raw).catch(error => void report(`Bauplatz ${key}`, error));
    planning.set(key, running);
  }
  return running;
}
async function plan(realm, cx, cz, raw) {
  const { name } = realm, known = entryAt(name, cx, cz);
  if (isSettled(name, cx, cz)) return known;
  const dice = new Dice(0x517e, cx, cz, name.length), must = known?.entry, rules = RULES.worlds[name];
  const x = must?.p[0] ?? cx * CELL + dice.range(56, CELL - 57), z = must?.p[2] ?? cz * CELL + dice.range(56, CELL - 57), luck = dice.next();
  let kinds = must ? [must.k] : [];
  if (!must && rules) {
    // schwebende Inseln der Schattenwelt haben ihr eigenes Los
    const look = await survey(realm, raw, x, z, x, z);
    for (const land of [look.above(x, z), look.land(x, z)]) {
      const lots = land && rules.biomes[`kingdomsatwar:${land}`];
      if (lots && luck < lots[0]) kinds.push(...dice.order(lots[1]).slice(0, lots[2] ?? 3));
      if (kinds.length) break;
    }
  }
  let place;
  for (const kind of kinds) {
    if (!SITES[kind]) continue;
    const spot = await find(realm, raw, kind, cx, cz, x, z, dice, Boolean(must));
    trace(kind, spot ? "passt" : "passt hier nicht", name);
    if (!spot) continue;
    place = enter(name, cx, cz, { k: kind, v: spot.variant, p: [spot.x, spot.y, spot.z], s: PLANNED });
    break;
  }
  settle(name, cx, cz);
  return place;
}

// ------------------------------------------------------------------------------------------------------------ Das Gelände anpassen
/** Ändert eine rohe Scholle so, dass das Bauwerk hineinpasst; merkt sich, wo nichts wachsen darf (`piece.taken`). */
export function adapt(realm, piece, place) {
  const { spec } = place, site = SITES[place.kind], b = box(spec), X = piece.X, Z = piece.Z;
  const near = (margin) => place.x + b[0] - margin < X + SIDE && place.x + b[3] + margin >= X && place.z + b[2] - margin < Z + SIDE && place.z + b[5] + margin >= Z;
  if (!near(30)) return;
  const taken = (piece.taken ??= new Uint8Array(SIDE * SIDE));
  if (site.ground === "air") {
    // Freiraum: eine Ellipse um den Kasten, am Rand ausgefranst
    const mx = place.x + (b[0] + b[3]) / 2, mz = place.z + (b[2] + b[5]) / 2, rx = (b[3] - b[0]) / 2 + 4, rz = (b[5] - b[2]) / 2 + 4;
    for (let i = 0; i < SIDE * SIDE; i++) {
      const d = Math.hypot((X + (i >> 6) - mx) / rx, (Z + (i & 63) - mz) / rz) + PATCHES[i] * 0.06;
      if (d > 1.12) continue;
      for (const { top, low } of piece.layers) if (top[i] !== NONE && top[i] >= place.y + b[1] - 3 && low[i] <= place.y + b[4] + 3) top[i] = NONE;
    }
    return;
  }
  if (site.ground === "water") {
    const { top } = piece.layers[0], [deep, wide] = PITS[place.kind] ?? [];
    for (let i = 0; i < SIDE * SIDE; i++) {
      const x = X + (i >> 6) - place.x, z = Z + (i & 63) - place.z;
      if (inside(b, x, z, 1)) taken[i] = 1;
      if (!deep) continue;
      const floor = realm.sea - deep, far = Math.max(0, Math.hypot(x, z) - wide), reach = 8 + Math.abs(top[i] - floor) * 0.7;
      if (far < reach) top[i] = Math.round(floor + (top[i] - floor) * smooth(far / reach));
    }
    if (deep) under(piece.layers[0], realm.thick);
    return;
  }
  const sea = site.ground === "seabed", floor = place.y - 1, floating = realm.sea === undefined;
  // die Lage, auf der es steht: in Leere und Abgrund die, deren Höhe am besten passt
  const layer = floating ? piece.layers.map(l => [l, closest(l, floor)]).sort((p, q) => p[1] - q[1])[0]?.[0] : piece.layers[0];
  const part = spec.parts?.[0] ?? spec, field = distances(part.rows ?? square(b), 24), { top, low, skin } = layer ?? {};
  if (!layer) return;
  let changed = false;
  for (let i = 0; i < SIDE * SIDE; i++) {
    const gx = X + (i >> 6) - place.x - field.x0, gz = Z + (i & 63) - place.z - field.z0;
    if (gx < 0 || gz < 0 || gx >= field.wide || gz >= field.long) continue;
    // (halbe Blöcke)
    const d = field.cells[gz * field.wide + gx] / 2, old = top[i];
    if (d <= 3) taken[i] = 1;
    if (floating) {
      // eine Insel, die unter dem Bauwerk fehlt, wächst dort nach
      if (site.ground === "edge") continue;
      if (d <= 2.5 + PATCHES[i]) {
        top[i] = floor;
        low[i] = Math.min(old === NONE ? 999 : low[i], floor - 5 - Math.round(PATCHES[i] * 2 + (2.5 - d)));
        changed = true;
      } else if (old !== NONE && d < 9 && Math.abs(old - floor) < 12) {
        top[i] = Math.max(low[i], Math.round(floor + (old - floor) * smooth(d / 9)));
        changed = true;
      }
      if (old === NONE && top[i] !== NONE) skin[i] = nearSkin(layer, i);
      continue;
    }
    const reach = Math.min(24, 8 + Math.abs(old - floor) * (sea ? 0.9 : 0.8));
    if (d >= reach) continue;
    const next = Math.round(floor + (old - floor) * smooth(d / reach));
    if (next === old) continue;
    top[i] = next;
    if (!sea && next > realm.sea && old <= realm.sea) skin[i] = 0;
    changed = true;
  }
  if (changed && !floating) under(layer, realm.thick);
}
const inside = (b, x, z, margin) => x >= b[0] - margin && x <= b[3] + margin && z >= b[2] - margin && z <= b[5] + margin;
/** Ein rechteckiger Grundriss in der Form von `rows` */
const square = b => [b[2], ...Array.from({ length: b[5] - b[2] + 1 }, () => [b[0], b[3]]).flat()];
/** Wie weit liegt eine Lage im Mittel von dieser Höhe entfernt? */
function closest({ top }, y) {
  let sum = 0, n = 0;
  for (let i = 0; i < top.length; i += 7) if (top[i] !== NONE) sum += Math.abs(top[i] - y), n++;
  return n ? sum / n : 500;
}
/** Die Haut der nächsten vorhandenen Säule (für nachgewachsenes Land) */
function nearSkin({ top, skin }, i) {
  for (let r = 1; r < 12; r++) for (const j of [i - r, i + r, i - r * SIDE, i + r * SIDE]) if (j >= 0 && j < top.length && top[j] !== NONE) return skin[j];
  return 0;
}

/** Alle Schollen, die ein Bauwerk berührt: [sx, sz] */
export function* ground(place) {
  const b = place.box;
  for (let sx = Math.floor(b.x0 / SIDE); sx <= Math.floor(b.x1 / SIDE); sx++) for (let sz = Math.floor(b.z0 / SIDE); sz <= Math.floor(b.z1 / SIDE); sz++) yield [sx, sz];
}

// ------------------------------------------------------------------------------------------------------------ Bauen
/** Muss hier noch jemand bauen – oder nachsehen (`entry.a`: Es stand eben erst, als das Spiel abstürzte)? */
export const due = ({ entry }) => entry.s < STANDING || entry.a === 1;
/** Baut ein Bauwerk, dessen Land fertig ist. */
export async function build(realm, place) {
  const b = place.box, dimension = world.getDimension(realm.id), { entry } = place, [cx, cz] = place.key.split(",").map(Number);
  if (!due(place)) return;
  await withLoaded(dimension, { x0: b.x0 - 4, z0: b.z0 - 4, x1: b.x1 + 4, z1: b.z1 + 4 }, async () => {
    const { gone, all } = (entry.a && await work(gaps(place), "Nachsehen")) || {};
    if (gone) trace("nach dem Absturz", place.id, place.kind, "fehlen", gone.size, "von", all, "Chunks");
    if (gone?.size === 0) return;
    if (gone?.size < all) entry.f = await patch(place, gone, Infinity);
    else {
      entry.s = BUILDING;
      delete entry.n;
      await raise(place.kind, { dimension, x: place.x, y: place.y, z: place.z, variant: entry.v, level: false });
    }
    await work(tint(realm, dimension, { ...b, y0: place.y + box(place.spec)[1], y1: place.y + box(place.spec)[4] }), "Farbe der Gegend");
  }, "boden");
  const stood = entry.s >= STANDING;
  delete entry.a;
  if (!stood) entry.s = STANDING;
  const built = enter(realm.name, cx, cz, entry);
  recent(`ort/${built.id}`);
  if (!stood) emit("place_built", { place: built });
}

// ------------------------------------------------------------------------------------------------------------ Suchen und Vormerken
/** Zitadelle und Schlund: der erste Platz von innen nach außen, der ganz in der richtigen Landschaft liegt, wie in Java (world/rings.js). Ohne einen solchen: der erste freie. */
async function innermost(realm, raw, kind) {
  const homes = RULES.homes[kind], angle = bearing(kind), pieces = new Map();
  const fits = async ([x, z]) => {
    const key = `${Math.floor(x / SIDE)},${Math.floor(z / SIDE)}`;
    if (!pieces.has(key)) pieces.set(key, await survey(realm, raw, x, z, x, z));
    return homes.includes(`kingdomsatwar:${pieces.get(key).land(x, z)}`);
  };
  let spare;
  for (const pass of [0, 1]) {
    for (const [x, z] of rounds(kind, angle, pass)) {
      if (isSettled(realm.name, cellOf(x), cellOf(z)) || entryAt(realm.name, cellOf(x), cellOf(z))) continue;
      spare ??= [x, z];
      let good = await fits([x, z]);
      for (const at of samples(kind, x, z)) good &&= await fits(at);
      if (good) return [x, z];
    }
  }
  return spare;
}
/** Merkt beim ersten Laden der Welt vor, was es in den eigenen Welten nur einmal gibt: Zitadelle, Thron, Hort, Schlund. */
export async function reserveUnique(raw) {
  for (const kind of Object.keys(RULES.alone)) {
    const realm = realmOf(SITES[kind]?.world);
    if (!realm || placesNear(realm.id, { x: 0, z: 0 }, 9000, kind, true).length) continue;
    const at = HOW[kind] ? await innermost(realm, raw, kind) : thrown(kind);
    if (at) enter(realm.name, cellOf(at[0]), cellOf(at[1]), { k: kind, p: [at[0], 64, at[1]], s: PLANNED });
  }
}

/** Das nächste Bauwerk einer Art in einer eigenen Welt; steht keines, wird im nächsten passenden Feld eins versprochen. */
async function nearestOwn(realm, raw, kind, location, within) {
  // (nachgesehen wird in jedem Feld an einer anderen Stelle: Immer in der Mitte träfe das Rauschen, das die Gegenden verteilt, je nach Startwert der Welt jedes
  // Mal denselben Punkt seines Gitters – manche Gegend fände sich dann nie)
  const known = placesNear(realm.id, location, within, kind, true)[0];
  if (known || RULES.alone[kind] || SITES[kind]?.world !== realm.name) return known ?? placesNear(realm.id, location, 20000, kind, true)[0];
  const homes = RULES.homes[kind] ?? [], cx = cellOf(location.x), cz = cellOf(location.z);
  for (let r = 0; r <= 10; r++) {
    for (let i = -r; i <= r; i++) {
      for (let j = -r; j <= r; j++) {
        if (Math.max(Math.abs(i), Math.abs(j)) !== r || isSettled(realm.name, cx + i, cz + j) || entryAt(realm.name, cx + i, cz + j)) continue;
        const dice = new Dice(0x2ea2, cx + i, cz + j), x = (cx + i) * CELL + dice.range(72, CELL - 73), z = (cz + j) * CELL + dice.range(72, CELL - 73), look = await survey(realm, raw, x, z, x, z);
        if ([look.above(x, z), look.land(x, z)].some(land => homes.includes(`kingdomsatwar:${land}`))) return enter(realm.name, cx + i, cz + j, { k: kind, p: [x, 64, z], s: PLANNED });
      }
    }
  }
  return undefined;
}
/** Meldet die eigenen Welten bei world/plan.js ab: Dort baut nur, was hier steht. */
export function takeOver(raw) {
  for (const realm of REALMS) PRIVATE.set(realm.name, (kind, location, within) => nearestOwn(realm, raw, kind, location, within));
}
export { PER };
