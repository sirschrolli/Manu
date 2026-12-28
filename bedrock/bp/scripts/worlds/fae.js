// Das Feenreich: sanfte Hügel im ewigen Abendlicht, Mondseen, Pilzhaine und darüber schwebende Eilande. Höhen und Gegenden wie in Java (fae/FaeTerrain,
// FaeSurface); der Boden ist hier nur so dick, wie man gräbt.
import { DEEPENS } from "./deepens.js";
import { Noise, ramp } from "./noise.js";
import { columns, COLUMNS, each, Layer, N, nearest, PATCHES, samples, steep, under } from "./piece.js";

const n = (salt, first, ...strengths) => new Noise("fae", salt, first, strengths);
const LAKES = n(1, -9, 1, 0.8, 0.4), ZONE = n(2, -9, 1, 0.5), VEGETATION = n(3, -9, 1, 0.6, 0.3), TEMPERATURE = n(4, -10, 1, 0.7, 0.3), HILLS = n(5, -8, 1, 0.55, 0.25);
const RUGGED = n(6, -9, 1, 0.4), BUMPS = n(7, -6, 1, 0.5), MOUNDS = n(8, -6, 1, 0.3), ISLES = n(9, -6, 1, 1, 0.5), ISLE_MASK = n(10, -8, 1, 0.6), SURFACE = n(11, -5, 1, 1);

const SEA = 61, BASE = 70, ISLE = 132;
/** So viele Schichten liegen mindestens unter dem tiefsten Punkt eines Chunks */
const THICK = 14;
export const lands = ["fae_meadows", "glimmerwood", "fae_mushroom_grove", "moonlit_lakes", "thornwild"];
const [MEADOWS, WOOD, GROVE, LAKE, THORN] = [0, 1, 2, 3, 4];
const own = name => `kingdomsatwar:${name}`;
const rock = { rock: own("faestone"), floor: "minecraft:bedrock" };
export const skins = [
  { top: own("fae_grass"), soil: own("fae_soil"), ...rock }, { top: own("fae_moss"), soil: own("fae_soil"), ...rock }, { top: own("fae_soil"), ...rock },
  { top: "minecraft:sand", ...rock }, { top: "minecraft:clay", soil: own("fae_soil"), ...rock }, { top: own("faestone"), depth: 0, ...rock }, { top: "minecraft:calcite", depth: 0, ...rock },
  // die schwebenden Eilande haben keinen Grund aus Grundgestein
  { top: own("fae_grass"), soil: own("fae_soil"), rock: own("faestone") }, { top: own("fae_moss"), soil: own("fae_soil"), rock: own("faestone") },
];
const [GRASS, MOSS, SOIL, SAND, CLAY, STONE, CALCITE, ISLE_GRASS, ISLE_MOSS] = skins.keys();
/** Gras hat in jeder Gegend seine eigene Farbe (tint.js), auch auf den Eilanden darüber */
const [GRASS_OF, ISLE_GRASS_OF] = [GRASS, ISLE_GRASS].map(n => lands.map((_, k) => skins.push({ ...skins[n], top: `${own("fae_grass")}|kaw:land=${k + 1}` }) - 1));

export function* shape(X, Z) {
  const [lakes, zone, wet, warm, hills, rugged, bumps, mounds, mask, spots] = yield* samples(X, Z, [LAKES, 16], [ZONE, 16], [VEGETATION, 16], [TEMPERATURE, 32], [HILLS, 16],
    [RUGGED, 32], [BUMPS, 4], [MOUNDS, 4], [ISLE_MASK, 16], [SURFACE, 4]);
  const height = new Float32Array(N * N), land = new Uint8Array(N * N);
  let isles = false;
  for (let i = 0; i < N * N; i++) {
    const m = ramp(mounds[i], 0.5, 0.78, 0, 1), basin = ramp(lakes[i], -0.46, -0.2, 14, 0);
    height[i] = (hills[i] * ramp(rugged[i], -0.45, 0.5, 5, 17) + bumps[i] * 2.6) * ramp(lakes[i], -0.5, -0.22, 0.45, 1) + m * m * (3 - 2 * m) * 13 - basin + BASE;
    land[i] = lakes[i] < -0.22 ? LAKE : zone[i] > 0.45 ? THORN : wet[i] > 0.15 ? WOOD : warm[i] < -0.2 ? GROVE : MEADOWS;
    if (mask[i] > 0.35) isles = true;
  }
  yield;
  const ground = new Layer(), exact = columns(height), surface = columns(spots), { top, skin } = ground;
  for (let i = 0; i < COLUMNS; i++) top[i] = Math.floor(exact[i]);
  yield;
  yield* each(i => {
    const h = top[i], here = land[nearest(i)], s = surface[i], p = PATCHES[i];
    if (h < SEA - 1) skin[i] = p > 0.75 ? CLAY : s > -0.2 && s < 0.25 ? SAND : SOIL;
    else if (steep(top, i) > 3) skin[i] = p > 0.8 ? CALCITE : STONE;
    else if (h <= SEA && here === LAKE) skin[i] = SAND;
    else skin[i] = here === GROVE ? (s > -0.35 ? MOSS : GRASS) : here === WOOD ? (p > 0.75 ? MOSS : GRASS) : here === THORN ? (p > 0.35 ? SOIL : GRASS) : GRASS;
    if (skin[i] === GRASS) skin[i] = GRASS_OF[here];
  });
  under(ground, THICK);
  const layers = [ground];
  if (isles) {
    const [shapes] = yield* samples(X, Z, [ISLES, 4]), v = new Float32Array(N * N);
    let any = false;
    for (let i = 0; i < N * N; i++) {
      v[i] = shapes[i] * 1.4 + ramp(mask[i], 0.22, 0.55, -2, 0.35) - 0.25;
      if (v[i] > 0) any = true;
    }
    if (any) layers.push(isle(columns(v), land));
  }
  return { X, Z, layers, land, height, sea: SEA };
}

function isle(v, land) {
  const layer = new Layer();
  for (let i = 0; i < COLUMNS; i++) {
    if (v[i] <= 0) continue;
    layer.top[i] = Math.floor(ISLE + 5.4 * v[i]);
    // unten in Stufen von zwei mal zwei Säulen, damit die Unterseite zapfig aussieht und wenige Quader braucht
    const j = i & ~65;
    layer.low[i] = Math.floor(ISLE - 11 * Math.max(0, v[j]) * (0.7 + 0.3 * PATCHES[j])) & ~1;
    if (layer.low[i] > layer.top[i]) layer.low[i] = layer.top[i];
    layer.skin[i] = PATCHES[i] > 0.5 ? ISLE_MOSS : ISLE_GRASS_OF[land[nearest(i)]];
  }
  return layer;
}
export const realm = { thick: THICK, name: "fae", id: "kingdomsatwar:fae_realm", lands, skins, shape, sea: SEA, fall: DEEPENS ? 1 : 30, high: 110 };
