// Das Urmeer: ein Ozean ohne Ufer mit Tangwäldern, Perlengründen, Riffen, Gräben und wenigen Inseln. Nach Java (urmeer/UrmeerTerrain, UrmeerSurface), nur
// weniger als halb so tief: Wasser zu setzen ist auf Bedrock teurer als jeder Stein.
import { DEEPENS } from "./deepens.js";
import { Noise, ramp } from "./noise.js";
import { columns, COLUMNS, each, Layer, N, nearest, PATCHES, samples, steep, under } from "./piece.js";

const n = (salt, first, ...strengths) => new Noise("urmeer", salt, first, strengths);
const REEF = n(1, -9, 1, 0.6, 0.3), ISLANDS = n(2, -9, 1, 0.7, 0.35), TRENCH = n(3, -9, 1, 0.5, 0.25), WET = n(4, -8, 1, 0.5), HILLS = n(5, -7, 1, 0.55, 0.25), SWELL = n(6, -5, 1, 0.5);
const SPIRES = n(7, -4, 1, 0.4), SURFACE = n(8, -5, 1, 1);

const SEA = 95, SHALLOW = 0.36, LEAST = 60;
/** So viele Schichten liegen mindestens unter dem tiefsten Punkt eines Chunks */
const THICK = 7;
export const lands = ["urmeer_deep", "urmeer_trench", "urmeer_glow_depths", "urmeer_kelp_forest", "urmeer_pearl_grounds", "urmeer_reef", "urmeer_coral_garden", "urmeer_isles"];
const [DEEP, TRENCHES, GLOW, KELP, PEARLS, REEFS, CORALS, ISLES] = lands.keys();
const own = name => `kingdomsatwar:${name}`;
const rock = { rock: own("tide_stone"), floor: "minecraft:bedrock" };
export const skins = [
  { top: "minecraft:sand", depth: 2, ...rock }, { top: "minecraft:gravel", depth: 2, ...rock }, { top: "minecraft:clay", depth: 1, ...rock }, { top: "minecraft:calcite", depth: 1, ...rock },
  { top: "minecraft:smooth_sandstone", depth: 1, ...rock }, { top: own("abyssal_sand"), depth: 2, rock: own("abyssal_stone"), floor: "minecraft:bedrock" },
  { top: own("abyssal_stone"), depth: 0, rock: own("abyssal_stone"), floor: "minecraft:bedrock" }, { top: own("tide_stone"), depth: 0, ...rock },
  { top: "minecraft:grass_block", soil: "minecraft:dirt", ...rock }, { top: "minecraft:sand", soil: "minecraft:sandstone", ...rock },
];
const [SAND, GRAVEL, CLAY, CALCITE, SMOOTH, BLACK_SAND, BLACK_STONE, STONE, GRASS, BEACH] = skins.keys();

export function* shape(X, Z) {
  const [reef, islands, trench, wet, hills, swell, spires, spots] = yield* samples(X, Z, [REEF, 16], [ISLANDS, 16], [TRENCH, 16], [WET, 16], [HILLS, 8], [SWELL, 4], [SPIRES, 4], [SURFACE, 4]);
  const height = new Float32Array(N * N), land = new Uint8Array(N * N);
  for (let k = 0; k < N * N; k++) {
    const r = ramp(reef[k], 0.16, 0.36, 0, 1), i = ramp(islands[k], 0.39, 0.59, 0, 1), t = ramp(trench[k], -0.48, -0.33, 1, 0);
    let base = hills[k] * 11 * (1 - 0.7 * r) + swell[k] * 2.6 + 36 * r + 58 * i + 0.6 * i * hills[k] * 11 - 70 * t * (1 - i) + 56;
    const spire = ramp(spires[k], 0.6, 0.68, 0, 1);
    if (spire > 0 && r > 0.2 && i < 0.1) base += spire * Math.max(0, 89 - base) * 0.8;
    // unter Wasser ist alles flacher als in Java, über Wasser gleich
    height[k] = base < SEA ? Math.max(LEAST, SEA - (SEA - base) * SHALLOW - 1.5) : base;
    land[k] = islands[k] > 0.47 ? ISLES : trench[k] < -0.36 ? (wet[k] > 0.05 ? GLOW : TRENCHES) : reef[k] > 0.26 ? REEFS : reef[k] > 0.16 ? CORALS : wet[k] > 0.2 ? KELP : wet[k] < -0.24 ? PEARLS : DEEP;
  }
  yield;
  const ground = new Layer(), exact = columns(height), surface = columns(spots), { top, skin } = ground;
  for (let i = 0; i < COLUMNS; i++) top[i] = Math.floor(exact[i]);
  yield;
  yield* each(i => {
    const h = top[i], here = land[nearest(i)], s = surface[i], p = PATCHES[i], sharp = steep(top, i);
    if (h > SEA) skin[i] = sharp > 3 ? STONE : h <= SEA + 2 ? BEACH : GRASS;
    else if (h >= SEA - 3 && here === ISLES) skin[i] = BEACH;
    else if (here === TRENCHES || here === GLOW) skin[i] = sharp > 2 || p > 0.6 ? BLACK_STONE : BLACK_SAND;
    else if (sharp > 3) skin[i] = STONE;
    else if (here === REEFS || here === CORALS) skin[i] = p > 0.5 ? CALCITE : s > 0.3 ? SMOOTH : SAND;
    else if (here === PEARLS) skin[i] = p > 0.9 ? CALCITE : SAND;
    else if (here === KELP) skin[i] = s > 0.1 ? GRAVEL : p > 0.8 ? CLAY : SAND;
    else skin[i] = s > 0.35 ? GRAVEL : p > 0.95 ? CLAY : SAND;
  });
  under(ground, THICK);
  return { X, Z, layers: [ground], land, height, sea: SEA };
}
export const realm = { thick: THICK, name: "urmeer", id: "kingdomsatwar:urmeer", lands, skins, shape, sea: SEA, fall: DEEPENS ? -30 : 30, rings: 1, hasty: true };
