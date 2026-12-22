// Der Abgrund: Platten zerbrochener Welten, schräg ineinander verkeilt, und Brocken dazwischen – Gras der Oberwelt neben Nethergestein und Endstein,
// zusammengehalten von glühenden Weltennähten. Nach Java (abyss/AbyssTerrain, AbyssSurface): Dort ist das ein Raum voller Rauschen, hier sind es drei
// gewellte Lagen übereinander und Klumpen – das kostet ein Zwanzigstel.
import { Noise, ramp } from "./noise.js";
import { columns, COLUMNS, Layer, N, nearest, PATCHES, sample } from "./piece.js";

const n = (salt, first, ...strengths) => new Noise("abyss", salt, first, strengths);
const SHEETS = [0, 1, 2].map(k => n(1 + k, -7, 1, 0.5, 0.15)), CHOPS = [0, 1, 2].map(k => n(4 + k, -5, 1, 0.6, 0.3)), BLOB = n(7, -6, 1, 0.8, 0.4), MASK = n(8, -8, 1, 0.6, 0.3);
const WARM = n(9, -9, 1, 0.7, 0.3), WET = n(10, -9, 1, 0.6, 0.3), SURFACE = n(11, -4, 1, 1);

export const lands = ["abyss_seam", "abyss_ember_falls", "abyss_fractured_lands", "abyss_shadow_chasm", "abyss_star_wreck"];
const [SEAM, EMBER, LANDS, CHASM, WRECK] = lands.keys();
const own = name => `kingdomsatwar:${name}`;
export const skins = [
  { top: "minecraft:grass_block", soil: "minecraft:dirt", rock: "minecraft:stone" }, { top: own("shadow_grass"), soil: own("shadow_soil"), rock: own("shadow_stone") },
  { top: "minecraft:netherrack", rock: "minecraft:netherrack" }, { top: "minecraft:crimson_nylium", soil: "minecraft:netherrack", rock: "minecraft:netherrack" },
  { top: "minecraft:blackstone", soil: "minecraft:basalt", rock: "minecraft:blackstone" }, { top: "minecraft:magma", depth: 0, rock: "minecraft:netherrack" },
  { top: "minecraft:end_stone", rock: "minecraft:end_stone" }, { top: own("astral_marble"), rock: "minecraft:end_stone" }, { top: own("void_stone"), rock: own("void_stone") },
  { top: own("chaos_stone"), rock: own("chaos_stone") }, { top: own("world_seam"), depth: 2, rock: own("chaos_stone") }, { top: "minecraft:stone", depth: 0, rock: "minecraft:stone" },
  { top: own("void_moss"), soil: own("void_stone"), depth: 1, rock: own("void_stone") },
];
const [GRASS, SHADE, NETHER, CRIMSON, BLACK, MAGMA, END, MARBLE, VOID, CHAOS, GLOW, STONE, MOSS] = skins.keys();
/** Mitten der drei Lagen; so weit wellen sie sich, so dick sind sie oben und unten */
const LEVELS = [78, 122, 166], WAVE = 30, UP = 3, DOWN = 5;

export function shape(X, Z) {
  const mask = sample(MASK, X, Z, 16), warm = sample(WARM, X, Z, 16), wet = sample(WET, X, Z, 16), land = new Uint8Array(N * N), blob = sample(BLOB, X, Z), surface = columns(sample(SURFACE, X, Z));
  for (let i = 0; i < N * N; i++) land[i] = warm[i] < -0.12 ? (wet[i] > 0 ? LANDS : CHASM) : warm[i] > 0.12 ? (wet[i] < 0 ? EMBER : WRECK) : SEAM;
  const layers = [];
  LEVELS.forEach((level, k) => {
    const sheet = sample(SHEETS[k], X, Z, 8), chop = sample(CHOPS[k], X, Z), v = new Float32Array(N * N), middle = new Float32Array(N * N);
    let any = false;
    for (let i = 0; i < N * N; i++) {
      const gate = ramp(mask[i] * (k === 1 ? 1 : -1) + 0.12, -0.25, 0.25, -1.2, 0.25);
      // Platten, vom Hieb zerteilt; in der mittleren Lage dazu dicke Klumpen
      const plate = 0.42 + Math.min(gate, ramp(chop[i], -0.2, 0.3, -0.9, 0.35)), lump = k === 1 ? blob[i] * 1.3 + gate - 0.55 : -1;
      v[i] = Math.max(plate, lump * 1.4);
      middle[i] = level + WAVE * sheet[i];
      if (v[i] > 0) any = true;
    }
    if (!any) return;
    const layer = new Layer(), exact = columns(v), center = columns(middle), { top, low, skin } = layer;
    for (let i = 0; i < COLUMNS; i++) {
      const s = exact[i];
      if (s <= 0) continue;
      const j = i & ~65, p = PATCHES[i], q = surface[i], here = land[nearest(i)];
      top[i] = Math.floor(center[i] + UP * Math.min(1.6, s * 2));
      low[i] = Math.min(top[i], Math.floor(center[j] - DOWN * Math.min(3, Math.max(0, exact[j]) * 2.4) * (0.8 + 0.3 * PATCHES[j])));
      skin[i] = here === LANDS ? (p > 0.95 ? STONE : GRASS) : here === CHASM ? SHADE : here === EMBER ? (p > 1.05 ? MAGMA : q > 0.35 ? CRIMSON : q < -0.45 ? BLACK : NETHER)
        : here === WRECK ? (q > 0.4 ? MARBLE : q < -0.4 ? (p > 0.3 ? MOSS : VOID) : END)
          : Math.abs(q) < 0.07 ? GLOW : q > 0.5 ? GRASS : q > 0.25 ? SHADE : q < -0.5 ? NETHER : q < -0.3 ? END : CHAOS;
    }
    layers.push(layer);
  });
  return { X, Z, layers, land, floating: true };
}
export const world = { name: "abyss", id: "kingdomsatwar:the_abyss", biomes: lands, skins, shape };
