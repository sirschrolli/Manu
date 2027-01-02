// Sucht in einem geladenen Gebiet den besten Platz für ein Bauwerk: eben genug, trocken oder tief genug, nicht auf fremden Bauten.
import { ask } from "../core/bus.js";
import { footprint, gateOf } from "./build.js";
import { SITES } from "./generated/sites.js";
import { isNatural, isSoft, isWater, Relief } from "./ground.js";

/** Meeresspiegel (oberster Wasserblock) und Lavaspiegel */
const SEA = { overworld: 62, urmeer: 95, shadow: 62, fae: 61 };
const LAVA = 31;
/** Wie tief das Wasser sein muss: [mindestens, höchstens] */
const DEPTH = { coral_palace: [20, 60], sunken_temple: [17, 60], sea_dragon: [7, 60], clam_field: [6, 60], water_dragon_lair: [22, 60], pirate_ship: [9, 70],
  cyclops_isle: [5, 27], treasure_isle: [5, 27], sunken_atoll: [14, 38], sea_village: [14, 80], witch_grotto: [12, 80], galleon: [14, 80], research_dome: [12, 80],
  tide_pillars: [18, 60], diving_bell: [24, 80], fisher_isle: [8, 30], drift_raft: [6, 90], kraken_maw: [30, 90], lake_pavilion: [3, 28], island_monastery: [3, 28] };
/** Nur ganz ebenes Land: hier zählt jede Stufe */
const FLAT = { labyrinth: 8, realm_castle: 11, sea_dragon: 7, tide_shrine: 3 };
/** Was in Java seinen Platz im Nether nicht sucht, sondern sich schafft: Eine Hortfeste gräbt sich in den Hang (so viel darf der Höhlenboden darunter auf und ab gehen), Heiligtum und
 *  Aschenesse ragen auch einmal ins Ufer (so viel der Mitte muss offene Lava sein) */
const CAVE = 9, ROUGH = { hortfeste: 18 }, OPEN = 0.7, ASHORE = { flame_sanctuary: 0.5, ash_forge: 0.55 };

/** Rechteck, das eine Spielart am Boden bedeckt. (`span` und `whole` stehen schon in der Tabelle: Dafür müssen nicht alle ihre Bauteile ausgepackt werden, core/packed.js.) */
export function span(spec) {
  if (spec.span) return spec.span;
  if (!spec.parts) return footprint(spec.rows, spec.box);
  const boxes = spec.parts.map(p => footprint(p.rows, p.box));
  return [Math.min(...boxes.map(b => b[0])), Math.min(...boxes.map(b => b[1])), Math.max(...boxes.map(b => b[2])), Math.max(...boxes.map(b => b[3]))];
}

/** Größter Abstand vom Ursprung, den ein Bauwerk irgendwo hat (für das Ladegebiet). */
export function reach(kind, list) {
  let r = 0;
  for (const spec of list ? list.map(i => SITES[kind].variants[i]) : SITES[kind].variants) {
    for (const b of spec.whole ? [spec.whole] : spec.parts ? spec.parts.map(p => p.box) : [spec.box]) r = Math.max(r, -b[0], -b[2], b[3], b[5]);
  }
  return r;
}

/** Die Stellen, die in Frage kommen: erst die gewünschte, dann Ringe darum. `sea`: Am Ufer geht es vor allem vor und zurück, bis die Wasserkante passt. */
function* around(x, z, area, size, sea) {
  yield [x, z];
  if (sea) for (const along of [0, 10, -10, 20, -20]) for (const out of [0, 4, -4, 8, -8, 12, -12, 16, -16, 20, -20]) yield [x + sea[0] * out - sea[1] * along, z + sea[1] * out + sea[0] * along];
  for (const r of [12, 24, 40, 60]) {
    for (let k = 0; k < 8; k++) yield [x + Math.round(Math.cos((k * Math.PI) / 4) * r), z + Math.round(Math.sin((k * Math.PI) / 4) * r)];
  }
  yield [Math.round((area.x0 - size[0] + area.x1 - size[2]) / 2), Math.round((area.z0 - size[1] + area.z1 - size[3]) / 2)];
}

/** Rückt einen Ort so (höchstens acht Blöcke), dass die Kacheln auf dem Raster der Chunks liegen: Dann berührt jede nur halb so viele 16er-Würfel, und die
 *  Geräte der Spieler haben halb so viel neu zu zeichnen. `corner`: wo die erste Kachel beginnt; was nicht in low … high passt, bleibt, wo es ist. */
export function align(v, corner, low, high) {
  const near = Math.round((v + corner) / 16) * 16 - corner;
  return [near, near < v ? near + 16 : near - 16].find(n => n >= low && n <= high) ?? v;
}
/** Am Ufer, an Kanten und in Höhlen zählt jeder Block, da wird nicht gerückt. */
const LOOSE = new Set(["land", "rock", "seabed", "water", "air"]);

/** Himmelsrichtungen der vier Drehungen: wohin zeigt die Seeseite (im Muster nach Süden)? */
export const SEAWARD = [[0, 1], [-1, 0], [0, -1], [1, 0]];

/** Welche Spielarten einer Art probiert werden, in dieser Reihenfolge. An Ufern und Kanten jede (es sind Drehungen), sonst reichen zwei. `fitting`: Nur diese
 *  gehören in die Landschaft (grid.js: `looks`). */
export function shapes(kind, dice, variant, fitting) {
  if (variant !== undefined) return [variant];
  const { ground, variants } = SITES[kind], order = (fitting ?? [...variants.keys()]).map(i => [i, dice.next()]).sort((a, b) => a[1] - b[1]).map(e => e[0]);
  return ground === "coast" || ground === "edge" ? order : order.slice(0, 2);
}

/**
 * Der beste Platz: { x, y, z, variant, cost } oder undefined. `area`: worin das ganze Bauwerk liegen muss; `x`, `z`: Wunsch; `must`: Das Bauwerk ist
 * versprochen (Burg, Nest, vorgemerkt) – dann zählt das beste, was es gibt (Stufen: `land`). `list`: welche Spielarten in Frage kommen (`shapes`).
 * `origin`: worin der Ursprung liegen muss; `taken`: Kästen, in die nichts hineinragen darf.
 */
export function* findSpot(kind, { dimension, relief, area, x, z, dice, must = 0, variant, list = shapes(kind, dice, variant), origin, taken = [] }) {
  const site = SITES[kind], test = TESTS[site.ground] ?? land;
  let best;
  for (const v of list) {
    const spec = site.variants[v], size = span(spec);
    if (area.x1 - area.x0 < size[2] - size[0] || area.z1 - area.z0 < size[3] - size[1]) continue;
    for (const [cx, cz] of around(x, z, area, size, site.ground === "coast" && SEAWARD[spec.turn ?? 0])) {
      let px = Math.max(area.x0 - size[0], Math.min(area.x1 - size[2], cx)), pz = Math.max(area.z0 - size[1], Math.min(area.z1 - size[3], cz));
      if (spec.tiles && LOOSE.has(site.ground) && site.world !== "nether") {
        px = align(px, spec.tiles[0][0], area.x0 - size[0], area.x1 - size[2]);
        pz = align(pz, spec.tiles[0][2], area.z0 - size[1], area.z1 - size[3]);
      }
      if (origin && (px < origin.x0 || px > origin.x1 || pz < origin.z0 || pz > origin.z1)) continue;
      if (taken.some(b => px + size[0] <= b.x1 && px + size[2] >= b.x0 && pz + size[1] <= b.z1 && pz + size[3] >= b.z0)) continue;
      // (Wo jemand siedelt, baut die Welt nichts – auch nichts Versprochenes: Seine Felder und Wege sehen aus wie gewachsenes Land.)
      if (ask("claimed", { dimension, x0: px + size[0], z0: pz + size[1], x1: px + size[2], z1: pz + size[3] })) continue;
      const found = yield* test({ kind, site, spec, size, dimension, relief, x: px, z: pz, must });
      yield;
      if (!found) continue;
      const cost = found.cost + Math.hypot(px - x, pz - z) / 40;
      if (!best || cost < best.cost) best = { x: px, z: pz, y: found.y, variant: v, cost, spread: found.spread ?? 0 };
      if (best.cost < 2.5) return best;
    }
  }
  return best;
}

/** Wie hoch käme es genau hier zu stehen? `size`: sein (gedrehter) Grundriss um x, z. { y, … } oder undefined, wo es gar nicht geht (ein Wrack an Land) */
export function* levelAt(kind, variant, { dimension, relief, x, z, size }) {
  const site = SITES[kind];
  return yield* (TESTS[site.ground] ?? land)({ kind, site, spec: site.variants[variant], size, dimension, relief, x, z, must: 2 });
}

function limit(kind, size, must) {
  if (must) return kind === "realm_castle" ? 26 : 60;
  return FLAT[kind] ?? Math.min(10, 5 + Math.max(size[2] - size[0], size[3] - size[1]) / 14);
}
/** `must`: 0 nur, wo es gut passt; 1 versprochen (das Beste, was sich hier findet); 2 auf jeden Fall hier, das Gelände muss sich fügen */
function* land({ kind, site, spec, size, relief, x, z, must }) {
  const step = Math.max(4, Math.round((size[2] - size[0]) / 10));
  const s = yield* relief.scan(x + size[0], z + size[1], x + size[2], z + size[3], step);
  if (!s.n) return undefined;
  if (must < 2) {
    if (s.none > s.n * (must ? 0.5 : 0.05) || s.water > (must ? 0.35 : 0.12) || s.built > (must ? 0.25 : 0.03) || s.spread > limit(kind, size, must)) return undefined;
  }
  const floor = Math.max(s.middle, SEA[site.world] ?? -64);
  let cost = s.spread + s.water * (must ? 60 : 12) + s.built * (must ? 150 : 60);
  if (kind === "realm_castle") {
    const way = yield* approach(relief, x, z, spec, floor);
    if (must < 2 && way > PASSABLE && spec.info?.great) return undefined;  // (ein kleineres Reich ginge sonst unter, statt umzuziehen: Dort zählen nur die Kosten)
    cost += way;
  }
  return { y: floor + 1 - (site.ground === "rock" ? 31 : 0), cost, spread: s.spread };
}
/** Die Zufahrt einer Burg: Vor ihrem Tor sollen Rammbock, Turm und Heer heranfahren können. 0 ist eine Wiese auf Höhe des Hofs; See, Schlucht und Steilhang vor dem
 *  Tor kosten so viel, dass die Burg lieber ein Stück weiter steht. Der Übergang ins Gelände (sieben bis sechzehn Blöcke) gleicht etwas aus. */
const PASSABLE = 16;
function* approach(relief, x, z, spec, floor) {
  const g = gateOf(spec), strip = (from, to) => {
    const a = [x + g.x * (g.out + from), z + g.z * (g.out + from)], b = [x + g.x * (g.out + to), z + g.z * (g.out + to)], w = g.x ? [0, 8] : [8, 0];
    return relief.scan(Math.min(a[0], b[0]) - w[0], Math.min(a[1], b[1]) - w[1], Math.max(a[0], b[0]) + w[0], Math.max(a[1], b[1]) + w[1], 4);
  };
  const near = yield* strip(3, 15), far = yield* strip(16, 28);
  if (!near.n) return 0;                                                  // nicht geladen: Darüber weiß man nichts
  const steep = part => (part.n ? Math.max(0, Math.abs(part.middle - floor) - 4) * 2 : 0);
  return Math.max(near.water, far.n ? far.water * 0.7 : 0) * 40 + Math.max(steep(near), steep(far) * 0.7);
}

function* seabed({ kind, site, spec, size, relief, x, z, must }) {
  const s = yield* relief.scan(x + size[0], z + size[1], x + size[2], z + size[3], Math.max(4, Math.round((size[2] - size[0]) / 8)));
  if (!s.n || s.none) return undefined;
  const [least, most] = DEPTH[kind] ?? [Math.min(spec.box[4] + 2, 24), 90], depth = SEA[site.world] - s.middle;
  if (depth < least * (must ? 0.6 : 1) || depth > most || s.water < (must ? 0.6 : 0.98) || s.spread > (must ? 26 : 9)) return undefined;
  // was höher ist als das Wasser tief, sinkt ein Stück in den Grund, statt aus dem Meer zu ragen
  const y = Math.max(s.middle - 9, Math.min(s.middle + 1, SEA[site.world] - spec.box[4] - 1));
  return { y, cost: s.spread + Math.max(0, least - depth) };
}

function* water({ kind, site, spec, size, relief, x, z, must }) {
  const s = yield* relief.scan(x + size[0], z + size[1], x + size[2], z + size[3], Math.max(4, Math.round((size[2] - size[0]) / 7)));
  const sea = SEA[site.world], [least, most] = DEPTH[kind] ?? [6, 90];
  if (!s.n || s.none || s.water < (must ? 0.7 : 0.98)) return undefined;
  const depth = sea - s.middle;
  if (depth < least * (must ? 0.6 : 1) || depth > most * (must ? 1.6 : 1)) return undefined;
  return { y: sea + 1, cost: Math.abs(depth - (least + Math.min(most, 24)) / 2) / 6 };
}

/** Am Ufer: vorne Wasser, hinten Land. */
function* coast({ site, spec, relief, x, z, must }) {
  const [sx, sz] = SEAWARD[spec.turn ?? 0], sea = SEA[site.world];
  let wet = 0, dry = 0, n = 0, high = 0;
  for (let along = -14; along <= 14; along += 7) {
    yield;
    for (const out of [10, 16, 22]) {
      const g = relief.at(x + sx * out - sz * along, z + sz * out + sx * along);
      if (g?.water >= 1) wet++;
      n++;
    }
    for (const back of [-4, -12]) {
      const g = relief.at(x + sx * back - sz * along, z + sz * back + sx * along);
      if (g && !g.water && isNatural(g.id)) {
        dry++;
        high += g.y - sea;
      }
    }
  }
  if (wet < n * (must ? 0.5 : 0.75) || dry < (must ? 4 : 7) || high / Math.max(1, dry) > 14) return undefined;
  return { y: sea + 1, cost: (n - wet) + (10 - dry) };
}

/** An der Kante einer Insel: vorne nichts, hinten fester Grund. */
function* edge({ spec, relief, x, z, must }) {
  const [sx, sz] = SEAWARD[spec.turn ?? 0];
  let open = 0, firm = 0, sum = 0;
  for (let along = -8; along <= 8; along += 4) {
    yield;
    for (const out of [9, 14, 20]) if (!relief.at(x + sx * out - sz * along, z + sz * out + sx * along)) open++;
    for (const back of [-2, -7, -12]) {
      const g = relief.at(x + sx * back - sz * along, z + sz * back + sx * along);
      if (g) {
        firm++;
        sum += g.y;
      }
    }
  }
  if (open < (must ? 8 : 12) || firm < (must ? 8 : 13)) return undefined;
  return { y: Math.round(sum / firm) + 1, cost: 15 - open + 15 - firm };
}

/** Schwebend über einer Insel */
function* air({ size, relief, x, z }) {
  const s = yield* relief.scan(x + size[0], z + size[1], x + size[2], z + size[3], 8);
  if (s.n < 3) return undefined;
  return { y: Math.min(200, s.high + 30), cost: s.none / 4 };
}

/** Lavameer der Unterwelt: die Oberfläche muss offen sein – wo Brücken bis in den Fels reichen (tools/kaw/pflege_esse.py), nur in der Mitte (`info.core`: wie weit).
 *  `info.lift`: So hoch über dem Boden des Musters liegt sein eigener Lavasee. */
function* lava({ kind, spec, size: whole, dimension, x, z, must }) {
  const { core, lift = 0 } = spec.info ?? {}, size = core ? [-core, -core, core, core] : whole;
  let good = 0, n = 0;
  for (let i = 0; i < 4; i++) {
    yield;
    for (let j = 0; j < 4; j++) {
      const px = Math.round(x + size[0] + ((size[2] - size[0]) * i) / 3), pz = Math.round(z + size[1] + ((size[3] - size[1]) * j) / 3);
      n++;
      try {
        if (!dimension.getBlock({ x: px, y: LAVA, z: pz })?.typeId.includes("lava")) continue;
        let free = 0;
        for (const y of [33, 36, 40, 45]) if (dimension.getBlock({ x: px, y, z: pz })?.isAir) free++;
        if (free >= 3) good++;
      } catch { /* nicht geladen */ }
    }
  }
  if (good < n * (must ? 0.35 : ASHORE[kind] ?? OPEN)) return undefined;
  return { y: LAVA + 1 - lift, cost: n - good + Math.max(0, spec.box[4] - 40) / 10 };
}

/** Der Boden einer Höhle in der Unterwelt: fester Fels, darüber Luft. */
export function caveFloor(dimension, x, z, high, low = 32) {
  let free = 0;
  for (let y = high; y >= low; y--) {
    const block = dimension.getBlock({ x, y, z });
    if (!block) return undefined;
    if (block.isAir || isSoft(block.typeId)) free++;
    else if (free >= 7 && !block.isLiquid) return { y, free };
    else free = 0;
  }
  return undefined;
}

function* cave({ kind, spec, size, dimension, relief, x, z, must }) {
  try {
    const middle = caveFloor(dimension, x, z, 100);
    if (!middle || middle.y < 32) return undefined;
    const tall = Math.min(14, spec.box[4]);
    if (!must && middle.free < tall) return undefined;
    // das Gelände dieser Höhle, nicht die Decke der Unterwelt
    relief.from = middle.y + 7;
    relief.columns.clear();
    const s = yield* relief.scan(x + size[0], z + size[1], x + size[2], z + size[3], 6);
    if (!s.n || s.none > s.n || s.spread > (must ? 24 : ROUGH[kind] ?? CAVE)) return undefined;
    return { y: s.middle + 1, cost: s.spread + Math.max(0, tall - middle.free) + (s.middle <= LAVA ? 20 : 0) };
  } catch {
    return undefined;
  }
}

const TESTS = { land: params => (params.site.world === "nether" ? cave(params) : land(params)), rock: land, seabed, water, coast, edge, air, lava };
export { isWater, Relief };
