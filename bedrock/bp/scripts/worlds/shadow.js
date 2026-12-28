// Die Schattenwelt: dunkle Wälder und Moore, Felsnadeln, tiefschwarze Meere, trockene Abgründe voller Kristalle und schwebende Inseln. Großformen und
// Gegenden wie in Java (shadow/ShadowTerrain, ShadowSurface); die Formkurven der Oberwelt sind hier durch einfache ersetzt.
import { DEEPENS } from "./deepens.js";
import { Noise, ramp } from "./noise.js";
import { columns, COLUMNS, each, Layer, N, nearest, PATCHES, sample, samples, steep, under } from "./piece.js";

const n = (salt, first, ...strengths) => new Noise("shadow", salt, first, strengths);
const WARM = n(1, -11, 1.5, 0, 1), WET = n(2, -9, 1, 1), LAND = n(3, -10, 1, 1, 1, 0.5), WORN = n(4, -9, 1, 1, 0, 0.5), RIDGE = n(5, -8, 1, 1.4, 0.7), JAGGED = n(6, -5, 1, 1, 0.6);
const ISLES = n(7, -6, 1, 1, 0.6, 0.3), ISLE_MASK = n(8, -8, 1, 1), SURFACE = n(9, -6, 1, 1, 1), ROLL = n(10, -6, 1, 0.6);

const SEA = 62, ISLE = 172, CHASM = -6;
/** Tiefer als hier beginnen die Schattentiefen: In Java sind es die Höhlen tief unter dem Land, hier der Grund der Kristallschluchten (dort ist auch der Fels schon dunkel) */
const DEPTHS = 20;
/** So viele Schichten liegen mindestens unter dem tiefsten Punkt eines Chunks */
const THICK = 14;
export const lands = ["shadow_forest", "soul_marsh", "glimmer_meadows", "crystal_chasms", "pale_wastes", "shadow_peaks", "shadow_depths", "abyssal_sea", "floating_isles"];
const [FOREST, MARSH, MEADOWS, CHASMS, WASTES, PEAKS, , DEEP, ISLES_LAND] = lands.keys();
const own = name => `kingdomsatwar:${name}`;
// (den dunklen Fels gibt es wie in Java nur tief unten: am Grund der Abgründe und in der Tiefe, die unter dem Land nachwächst – depths.js. Wächst sie nicht, liegt er in den
// untersten Schichten des Landes)
const rock = { rock: own("shadow_stone"), floor: "minecraft:bedrock", deep: [DEEPENS ? 0 : 6, own("deep_shadow_stone"), 6] };
export const skins = [
  { top: own("shadow_grass"), soil: own("shadow_soil"), ...rock }, { top: own("glimmer_moss"), soil: own("shadow_soil"), ...rock }, { top: own("shadow_soil"), ...rock },
  { top: own("shadow_sand"), ...rock }, { top: own("shadow_stone"), depth: 0, ...rock }, { top: own("ash_snow_block"), soil: own("shadow_stone"), ...rock }, { top: "minecraft:gravel", depth: 2, ...rock },
  { top: own("deep_shadow_stone"), depth: 0, ...rock }, { top: `${own("shadow_grass")}|kaw:land=${ISLES_LAND + 1}`, soil: own("shadow_soil"), rock: own("shadow_stone") },
  { top: own("glimmer_moss"), soil: own("shadow_soil"), rock: own("shadow_stone") },
];
const [GRASS, MOSS, SOIL, SAND, STONE, SNOW, GRAVEL, DARK, ISLE_GRASS, ISLE_MOSS] = skins.keys();
/** Gras hat in jeder Gegend seine eigene Farbe (tint.js) */
const GRASS_OF = lands.map((_, k) => skins.push({ ...skins[GRASS], top: `${own("shadow_grass")}|kaw:land=${k + 1}` }) - 1);
const smooth = t => t * t * (3 - 2 * t);

export function* shape(X, Z) {
  const [warm, wet, inland, worn, ridge, roll, mask, spots] = yield* samples(X, Z, [WARM, 32], [WET, 16], [LAND, 16], [WORN, 16], [RIDGE, 8], [ROLL, 4], [ISLE_MASK, 16], [SURFACE, 8]);
  const height = new Float32Array(N * N), land = new Uint8Array(N * N), dry = new Uint8Array(N * N);
  let jagged, isles = false;
  for (let i = 0; i < N * N; i++) {
    const c = inland[i], e = worn[i], w = Math.abs(ridge[i]), folded = 1 - Math.abs(3 * w - 2);
    // Täler, Hänge und Kämme wie die Falten der Oberwelt (−1 im Tal, +1 auf dem Kamm)
    const mountain = ramp(e, -0.55, -0.22, 1, 0) * ramp(c, -0.12, 0.12, 0, 1), hill = ramp(e, -0.3, 0.45, 1, 0.12);
    let h = c < -0.19 ? ramp(c, -0.42, -0.19, 50, 61) + roll[i] * 2 : ramp(c, -0.19, 0.4, 64, 74) + roll[i] * (1.5 + 5 * hill) + Math.max(0, folded) * 13 * hill * ramp(c, -0.19, 0, 0, 1);
    if (mountain > 0) {
      jagged ??= sample(JAGGED, X, Z);
      h += mountain * (18 + 44 * Math.max(0, folded + 0.35) + Math.max(0, jagged[i]) * 62 * ramp(folded, -0.4, 0.3, 0.2, 1));
    }
    // in den Tälern: warme Gegenden reißen auf, kühle versumpfen
    const valley = ramp(w, 0, 0.085, 1, 0) * ramp(c, -0.16, -0.04, 0, 1), torn = valley * ramp(warm[i], -0.08, 0.06, 0, 1), river = valley - torn;
    if (torn > 0) h += (CHASM + roll[i] * 3 - h) * smooth(Math.min(1, torn * 1.7));
    if (river > 0) h += (58 + roll[i] - h) * smooth(Math.min(1, river * 1.5));
    dry[i] = torn > 0.05 ? 1 : 0;
    height[i] = h;
    land[i] = c < -0.19 ? DEEP : torn > 0.25 ? CHASMS : river > 0.25 || (e > 0.42 && wet[i] > 0.05) ? MARSH : mountain > 0.35 ? PEAKS : wet[i] > 0.1 ? FOREST : wet[i] > -0.35 ? MEADOWS : WASTES;
    if (land[i] === MARSH && river <= 0.25) height[i] = 63.2 + (h - 63) * 0.18;
    if (mask[i] > 0.1 && mountain === 0) isles = true;
  }
  yield;
  const ground = new Layer(), exact = columns(height), surface = columns(spots), { top, skin } = ground;
  for (let i = 0; i < COLUMNS; i++) top[i] = Math.floor(exact[i]);
  yield;
  yield* each(i => {
    const h = top[i], at = nearest(i), here = land[at], s = surface[i], p = PATCHES[i];
    if (here === DEEP || (h < SEA - 1 && !dry[at])) skin[i] = here === MARSH ? (p > 0.4 ? GRAVEL : SOIL) : s > 0.5 ? GRAVEL : SAND;
    else if (h < 8) skin[i] = p > 0.6 ? STONE : DARK;
    else if (steep(top, i) > 3) skin[i] = STONE;
    else if (here === WASTES) skin[i] = SAND;
    else if (here === PEAKS) skin[i] = h > 118 ? SNOW : h > 96 ? (p > 0.1 ? STONE : GRASS) : p > 0.9 ? STONE : GRASS;
    else if (h <= SEA && here !== MARSH && !dry[at]) skin[i] = SAND;
    else if (here === FOREST) skin[i] = p > 0.85 ? MOSS : p < -1 ? SOIL : GRASS;
    else if (here === MARSH) skin[i] = p > 0.6 ? MOSS : p < -0.8 ? SOIL : GRASS;
    else if (here === CHASMS) skin[i] = h < 40 ? STONE : p > 0.7 ? MOSS : GRASS;
    else skin[i] = GRASS;
    if (skin[i] === GRASS) skin[i] = GRASS_OF[here];
  });
  under(ground, THICK);
  const layers = [ground];
  if (isles) {
    const [shapes] = yield* samples(X, Z, [ISLES, 4]), v = new Float32Array(N * N);
    let any = false;
    for (let i = 0; i < N * N; i++) {
      v[i] = shapes[i] * 1.5 + ramp(mask[i], 0, 0.42, -2, 0.3) + ramp(worn[i], -0.5, -0.3, -2, 0) - 0.2;
      if (v[i] > 0) any = true;
    }
    if (any) layers.push(isle(columns(v)));
  }
  return { X, Z, layers, land, height, sea: SEA, dry, above: ISLES_LAND };
}

function isle(v) {
  const layer = new Layer();
  for (let i = 0; i < COLUMNS; i++) {
    if (v[i] <= 0) continue;
    const j = i & ~65;
    layer.top[i] = Math.floor(ISLE + 10 * v[i]);
    layer.low[i] = Math.min(layer.top[i], Math.floor(ISLE - 22 * Math.max(0, v[j]) * (0.75 + 0.25 * PATCHES[j])) & ~1);
    layer.skin[i] = PATCHES[i] > 0.7 ? ISLE_MOSS : ISLE_GRASS;
  }
  return layer;
}
/** Steht in dieser Säule Wasser? (nicht in den Abgründen) */
const dry = (piece, i) => piece.dry[nearest(i)] === 1;
export const realm = { thick: THICK, name: "shadow", id: "kingdomsatwar:shadow_world", lands, skins, shape, sea: SEA, dry, fall: DEEPENS ? -60 : -58, high: 150, deep: DEPTHS, depths: lands.indexOf("shadow_depths") };
