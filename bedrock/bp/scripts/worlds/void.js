// Die Leere: treibende Inseln aus Leerenstein, Sternenstaub und Reste vergangener Welten, dazwischen nichts. Nach Java (voidrealm/VoidTerrain, VoidSurface).
import { Noise, ramp } from "./noise.js";
import { columns, COLUMNS, each, Layer, N, nearest, PATCHES, samples } from "./piece.js";

const n = (salt, first, ...strengths) => new Noise("void", salt, first, strengths);
const SHAPE = n(1, -6, 1, 1, 0.55, 0.3), MASK = n(2, -9, 1, 0.7, 0.3), HEIGHT = n(3, -9, 1, 0.5), HIGH = n(4, -5, 1, 0.8, 0.4), HIGH_MASK = n(5, -7, 1, 0.6), REMNANT = n(6, -7, 1, 0.5);
const ZONE = n(7, -8, 1, 0.6), WARM = n(8, -10, 1, 0.7, 0.3), WET = n(9, -9, 1, 0.6, 0.3), SURFACE = n(10, -5, 1, 1);

const HIGH_AT = 196;
export const lands = ["void_expanse", "void_crystal_forest", "void_stardust_fields", "void_ruins", "void_shard_cliffs", "void_world_remnants"];
const [EXPANSE, FOREST, FIELDS, RUINS, CLIFFS, REMNANTS] = lands.keys();
const own = name => `kingdomsatwar:${name}`, stone = own("void_stone");
export const skins = [
  { top: own("void_moss"), soil: stone, depth: 1, rock: stone }, { top: stone, depth: 0, rock: stone }, { top: own("stardust"), depth: 2, rock: stone },
  { top: "minecraft:grass_block", soil: "minecraft:dirt", rock: stone }, { top: "minecraft:snow", soil: "minecraft:packed_ice", rock: stone },
  { top: "minecraft:sand", soil: "minecraft:sandstone", rock: stone },
];
const [MOSS, STONE, DUST, GRASS, SNOW, SAND] = skins.keys();

export function* shape(X, Z) {
  const [mask, height, form, zone, warm, wet, highMask] = yield* samples(X, Z, [MASK, 16], [HEIGHT, 32], [SHAPE, 4], [ZONE, 16], [WARM, 32], [WET, 16], [HIGH_MASK, 16]);
  const v = new Float32Array(N * N), land = new Uint8Array(N * N);
  let any = false, high = false;
  for (let i = 0; i < N * N; i++) {
    v[i] = form[i] * 1.15 + ramp(mask[i], -0.2, 0.32, -1.4, 0.5) - 0.14;
    const t = warm[i], w = wet[i];
    land[i] = mask[i] < -0.22 ? EXPANSE : zone[i] > 0.42 ? REMNANTS : t < -0.15 ? (w < 0.1 ? CLIFFS : FOREST) : t > 0.15 ? (w < 0.15 ? FIELDS : RUINS) : w < 0 ? RUINS : FOREST;
    if (v[i] > 0) any = true;
    if (highMask[i] > 0.2) high = true;
  }
  const layers = [];
  if (any) {
    const [spots, remains] = yield* samples(X, Z, [SURFACE, 4], [REMNANT, 16]);
    const layer = new Layer(), exact = columns(v), center = columns(height), surface = columns(spots), remnant = columns(remains), { top, low, skin } = layer;
    yield;
    yield* each(i => {
      const s = exact[i];
      if (s <= 0) return;
      const j = i & ~65, c = 105 + 55 * center[i], here = land[nearest(i)], p = PATCHES[i];
      top[i] = Math.floor(c + 4.5 * s);
      low[i] = Math.min(top[i], Math.floor(105 + 55 * center[j] - 20 * Math.max(0, exact[j]) * (0.8 + 0.25 * PATCHES[j])) & ~1);
      skin[i] = here === FIELDS ? (surface[i] > -0.45 ? DUST : STONE) : here === REMNANTS ? (remnant[i] < -0.18 ? GRASS : remnant[i] > 0.22 ? SNOW : SAND)
        : here === CLIFFS ? (p > 0.9 ? MOSS : STONE) : here === EXPANSE || here === RUINS ? (surface[i] > 0.05 ? MOSS : STONE) : surface[i] > -0.4 ? MOSS : STONE;
    });
    layers.push(layer);
  }
  if (high) {
    const [splinters] = yield* samples(X, Z, [HIGH, 4]), layer = new Layer(), s = new Float32Array(N * N);
    let some = false;
    for (let i = 0; i < N * N; i++) if ((s[i] = splinters[i] + ramp(highMask[i], 0.15, 0.5, -1.6, 0.25) - 0.2) > 0) some = true;
    if (some) {
      const exact = columns(s);
      for (let i = 0; i < COLUMNS; i++) {
        if (exact[i] <= 0) continue;
        layer.top[i] = Math.floor(HIGH_AT + 6 * exact[i]);
        layer.low[i] = Math.min(layer.top[i], Math.floor(HIGH_AT - 12 * Math.max(0, exact[i & ~65])) & ~1);
        layer.skin[i] = PATCHES[i] > 0.6 ? MOSS : STONE;
      }
      layers.push(layer);
    }
  }
  return { X, Z, layers, land, floating: true };
}
export const realm = { name: "void", id: "kingdomsatwar:the_void", lands, skins, shape, fall: -40, home: 105 };
