// Funken, Rauch und fallende Blätter: was in Java jeder Block für sich zeichnet (animateTick). Hier schaut das Spiel einmal je Sekunde nach,
// welche dieser Blöcke um einen Spieler stehen, und verteilt ihre Teilchen auf die nächste Sekunde – so kostet auch ein Feenwald fast nichts.
//
//   around(player)   die zuletzt gefundenen Blöcke: [{ id, at }]
import { BlockVolume } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { particle, soundTo } from "../core/fx.js";
import { every } from "../core/time.js";
import { chance } from "../core/vec.js";
import { after, look as see, near } from "./careful.js";
import { FACES as SIDES, next, STEP } from "./ground.js";

const WIDE = 10, HIGH = 6, COLUMN = 20;
/** So oft je Sekunde kommt ein Block in Java an die Reihe: Das Spiel würfelt dort je Tick 667 Orte bis 16 Blöcke und 667 bis 32 Blöcke um den Spieler, und nahe bei ihm liegen
 *  sie dichter – vor einem Tor zweieinhalbmal, unmittelbar neben einem gut dreimal, in zehn Blöcken Abstand nur noch jede zweite Sekunde. */
function turns(dx, dy, dz) {
  const a = Math.abs(dx), b = Math.abs(dy), c = Math.abs(dz), part = (reach, k) => k * Math.max(0, reach - a) * Math.max(0, reach - b) * Math.max(0, reach - c);
  return part(16, 7.95e-4) + part(32, 1.242e-5);
}
/** Mehr Teilchen bekommt niemand je Sekunde zu sehen. */
const MOST = 70;
/** Aus einer Erwartung (2,4) wird eine Anzahl (zwei, manchmal drei). */
const some = n => Math.floor(n) + (Math.random() < n % 1 ? 1 : 0);

const r = (from, size) => from + Math.random() * size;
const box = (x, y, z, w, h, d) => () => ({ x: r(x, w), y: r(y, h), z: r(z, d) });
const bed = box(0.2, 0.5, 0.2, 0.6, 0.3, 0.6), all = box(0, 0, 0, 1, 1, 1), top = box(0, 1.03, 0, 1, 0.05, 1), bottom = box(0, -0.06, 0, 1, 0, 1), middle = box(0.3, 0.3, 0.3, 0.4, 0.5, 0.4);
const rise = y => ({ motion: { x: 0, y, z: 0 } });
const air = side => b => next(b, side)?.isAir === true;
const upper = b => b.permutation.getState("minecraft:multi_block_part") === 1;
const wet = b => b.isWaterlogged;
const phase = (...names) => b => names.includes(b.permutation.getState("kaw:phase"));
const lit = b => b.permutation.getState("kaw:lit") === true;
const element = b => b.permutation.getState("kaw:element");
const always = () => true;
/** Irgendwo im Schleier eines Tors, das längs der x- oder z-Achse steht */
const veil = b => (b.permutation.getState("kaw:axis") === "z" ? { x: r(0.35, 0.3), y: Math.random(), z: Math.random() } : { x: Math.random(), y: Math.random(), z: r(0.35, 0.3) });
/** Eine Seite des Blocks, die an Luft grenzt */
const seam = b => {
  const side = SIDES[Math.floor(Math.random() * 6)];
  if (next(b, side)?.isAir !== true) return undefined;
  const s = STEP[side], along = v => 0.5 + v * 0.55 + (v ? 0 : (Math.random() - 0.5) * 0.8);
  return { x: along(s.x), y: along(s.y), z: along(s.z) };
};
/** Steht über dem Block in dieser Höhe Wasser? (Blasensäule der heißen Quellen) */
const near_water = (b, y) => near(b, 0, Math.floor(y), 0)?.typeId === "minecraft:water";
/** Farbe der sechs Elemente und ihr Teilchen (Java: DragonType) */
const COLORS = { fire: 0xff6a1a, ice: 0x9fe8ff, lightning: 0xffe94a, nature: 0x7fe05a, earth: 0xc8a070, water: 0x4fd0f0 };
const MOTES = { fire: "flame", ice: "snowflake", lightning: "electric_spark", nature: "spore_blossom_air", earth: "dust_plume", water: "splash" };
const mote = b => MOTES[element(b)];
const dust = (color, size = 0.7) => () => ({ color: Array.isArray(color) ? color[Math.random() < 0.5 ? 0 : 1] : color, size });
const either = (rare, one, other) => () => (Math.random() < 1 / rare ? one : other);
/** Ein Punkt im Modell (sechzehntel Blöcke), das wie der Block nach Norden, Osten … gedreht ist */
const pointed = at => b => {
  const [x, y, z] = at(b), way = b.permutation.getState("minecraft:cardinal_direction");
  const [a, c] = way === "east" ? [16 - z, x] : way === "south" ? [16 - x, 16 - z] : way === "west" ? [z, 16 - x] : [x, z];
  return { x: a / 16, y: y / 16, z: c / 16 };
};
const pulled = b => b.permutation.getState("kaw:pulled") === true;
/** Die Flammen der Leuchter: an der Kerze, an der Fackel, an den acht Dochten des Kronleuchters */
const candle = pointed(b => (pulled(b) ? [8, 11.2, 7.1] : [8, 13.8, 10])), torch = pointed(b => (pulled(b) ? [8, 9.8, 6.3] : [8, 11.3, 8.4]));
const WICKS = [[2.5, 12.8, 8], [13.5, 12.8, 8], [8, 12.8, 2.5], [8, 12.8, 13.5], [4, 11.55, 4], [12, 11.55, 4], [4, 11.55, 12], [12, 11.55, 12]].map(([x, y, z]) => ({ x: x / 16, y: y / 16 + 0.05, z: z / 16 }));
const wick = () => WICKS[Math.floor(Math.random() * WICKS.length)];
/** Wasser zieht zum Gezeitentor hin: das Wellenzeichen beginnt anderthalb Blöcke davor */
const drawn = b => {
  const at = veil(b), side = Math.random() < 0.5 ? 1.2 : -1.2;
  return b.permutation.getState("kaw:axis") === "z" ? { ...at, x: at.x + side } : { ...at, z: at.z + side };
};
/** Ein Kreis (Halbmesser von … bis) um die Mitte des Blocks */
const round = (from, to, y, high) => () => {
  const a = Math.random() * Math.PI * 2, wide = r(from, to - from);
  return { x: 0.5 + Math.cos(a) * wide, y: r(y, high), z: 0.5 + Math.sin(a) * wide };
};

/** Block -> [Teilchen (oder eine Wahl), einmal in so vielen Zügen (0.5: zwei je Zug), wo im Block, Angaben, Bedingung]; mehrere sind erlaubt. */
const SPARKS = {
  glowcap: [["glow", 9, bed, rise(0.015)]], ghostcap: [["glow", 9, bed, rise(0.015)]], lantern_mushroom: [["glow", 9, bed, rise(0.015)]],
  moonbell: [["fae_spark", 5, bed, rise(0.015)]], fae_rose: [["fae_spark", 9, bed, rise(0.015)]], starlace: [["fae_spark", 4, box(0.2, 0.4, 0.2, 0.6, 0.5, 0.6), rise(-0.01), upper]],
  star_blossom: [["glow", 24, bed, rise(0.008)]], void_bloom: [["end_rod", 14, box(0.35, 0.7, 0.35, 0.3, 0, 0.3), rise(0.012)]],
  life_blossom: [["spore_blossom_air", 4, box(0.3, 0.7, 0.3, 0.4, 0, 0.4), rise(0.02)], ["happy_villager", 12, box(0.4, 0.8, 0.4, 0.2, 0, 0.2)]],
  soul_reeds: [["glow", 20, box(0.2, 0.5, 0.2, 0.6, 0.4, 0.6), rise(0.012), upper]], moon_fern: [["glow", 16, box(0.15, 0.45, 0.15, 0.7, 0.45, 0.7), rise(0.01), upper]],
  amber_cluster: [["dust", 14, box(0.2, 0.3, 0.2, 0.6, 0.6, 0.6), dust(0xffc65a)]], storm_crystal: [["dust", 14, box(0.2, 0.3, 0.2, 0.6, 0.6, 0.6), dust(0x5ac8f0)]],
  night_crystal_cluster: [["dust", 14, box(0.2, 0.3, 0.2, 0.6, 0.6, 0.6), dust(0xb98cff)]], void_crystal_cluster: [["dust", 14, box(0.2, 0.3, 0.2, 0.6, 0.6, 0.6), dust(0x8a7aff)]],
  glow_coral: [["bubble", 6, middle, rise(0.04), wet], ["dust", 16, middle, dust(0x5ae0e0, 0.6), b => !wet(b)]], sea_grape_plant: [["bubble", 30, box(0.3, 0.7, 0.3, 0.4, 0, 0.4), rise(0.04), b => b.permutation.getState("kaw:age") === 3]], tube_worms: [["bubble", 60, box(0.3, 0.8, 0.3, 0.4, 0, 0.4), rise(0.03)]], glow_algae: [["glow", 90, box(0, 0.15, 0, 1, 0, 1), rise(0.02)]],
  ...Object.fromEntries(["purple", "red", "green", "orange"].map(c => [`${c}_sea_anemone`, [["bubble", 40, box(0.4, 0.45, 0.4, 0.2, 0, 0.2), rise(0.04)]]])),
  moon_lily: [["fae_spark", 6, box(0.3, 0.2, 0.3, 0.4, 0, 0.4), rise(0.02)]], star_cocoon: [["end_rod", 18, box(0.3, 0.1, 0.3, 0.4, 0, 0.4), rise(-0.01)]],
  star_web: [["end_rod", 14, all, rise(-0.004)]], stardust: [["wax_off", 40, top, rise(0.02), air("Up")]], crystal_foliage: [["end_rod", 30, bottom, rise(-0.02), air("Down")]],
  star_vines: [["end_rod", 30, middle, rise(-0.01)]], glow_vines: [["glow", 30, middle, rise(-0.01)]], glimmer_vines: [["glow", 30, middle, rise(-0.01)]],
  ember_vent: [["campfire_cosy_smoke", 1, box(0.3, 1, 0.3, 0.4, 0.5, 0.4), rise(0.06), air("Up")], ["lava", 4, box(0.5, 1, 0.5, 0, 0, 0), undefined, air("Up")],
    ["large_smoke", 3, box(0.35, 1, 0.35, 0.3, 0, 0.3), rise(0.04), air("Up")], ["flame", 6, box(0.35, 1.05, 0.35, 0.3, 0, 0.3), rise(0.03), air("Up")]],
  hydrothermal_vent: [["vent_smoke", 0.5, box(0.35, 1.02, 0.35, 0.3, 0, 0.3), rise(0.07), b => near_water(b, 1)], ["campfire_cosy_smoke", 1, box(0.3, 1.02, 0.3, 0.4, 0, 0.4), rise(0.05), air("Up")], ["bubble_column_up", 0.6, b => { const y = r(1, 9); return near_water(b, y) ? { x: r(0.2, 0.6), y, z: r(0.2, 0.6) } : undefined; }, rise(0.3), always]],
  charged_stormstone: [["electric_spark", 10, top, rise(0.05), air("Up")]], icicle: [["snowflake", 40, box(0.45, 0.1, 0.45, 0.1, 0, 0.1), rise(-0.02), air("Down")]],
  quicksand: [["block", 12, top, { block: "kingdomsatwar:quicksand", motion: { x: 0, y: 0.08, z: 0 } }, air("Up")]], quagmire: [["block", 12, top, { block: "kingdomsatwar:quagmire", motion: { x: 0, y: 0.08, z: 0 } }, air("Up")]],
  heart_crystal_formation: [["dust", 3, box(0.25, 0.3, 0.25, 0.5, 0.6, 0.5), dust([0xff3b5c, 0xffb3c1], 0.6)], ["heart", 40, box(0.5, 1, 0.5, 0, 0, 0), rise(0.02)]],
  mana_crystal_formation: [["dust", 3, box(0.25, 0.3, 0.25, 0.5, 0.6, 0.5), dust([0x4fa8ff, 0xb8e4ff], 0.6)], ["enchant", 6, box(0.2, 1.2, 0.2, 0.6, 0.3, 0.6)]],
  lava_crust: [["small_flame", 6, top, rise(0.01)], ["smoke", 6, top, rise(0.02), b => b.permutation.getState("kaw:age") >= 2]],
  // (der Hauch um den Schwebekristall füllt seine Kugel von sieben Blöcken, die Funken des Hubkristalls seine Säule)
  float_crystal: [["dust", 0.5, round(1, 6.6, -3, 7), dust(0x9ad4ff, 0.8)], ["end_rod", 3, box(0, 0.8, 0, 1, 0, 1), rise(0.01)]],
  lift_crystal: [["dust", 0.33, round(0, 2.5, 0.5, 20), () => ({ color: 0xff7aa0, size: 0.8, motion: { x: 0, y: 0.12, z: 0 } })], ["reverse_portal", 2, box(0.5, 0.6, 0.5, 0, 0, 0), rise(0.25)]],
  ancient_leaves: [["tinted_leaves", 50, bottom, { color: 0x2f6a32 }, air("Down")]], rose_glimmer_leaves: [["cherry_leaves", 17, bottom, undefined, air("Down")]],
  bone_bloom: [["small_flame", 40, box(0.3, 0.75, 0.3, 0.4, 0.2, 0.4), rise(0.02)]],
  azure_glimmer_leaves: [["end_rod", 250, bottom, rise(-0.02), air("Down")]], enderwood_leaves: [["reverse_portal", 100, bottom, rise(-0.02), air("Down")]],
  // Tore, Altäre und Siegel
  void_rift: [["reverse_portal", 0.5, veil, rise(0.01), always], ["end_rod", 4, all]], abyss_rift: [[either(3, "flame", "smoke"), 0.5, veil, rise(0.02), always], ["lava", 5, all]],
  fae_portal: [["fae_spark", 0.5, veil, rise(0.02), always]],
  tide_gate: [["sea_glow", 1, veil, rise(0.02), always], ["nautilus", 3, drawn, undefined, always], ["bubble", 4, veil, rise(0.05), wet], ["splash", 5, veil, undefined, b => !wet(b)]],
  shadow_portal: [["reverse_portal", 0.5, box(0, 0.8, 0, 1, 0.1, 1), rise(0.1)], ["squid_ink", 3, box(0, 0.9, 0, 1, 0, 1), rise(0.12)]],
  dungeon_gate: [[either(2, "reverse_portal", "soul"), 0.5, veil, rise(0), always]], dungeon_exit: [["end_rod", 0.5, veil, rise(0.01), always]],
  arcane_barrier: [["dust", 3, top, b => ({ color: COLORS[element(b)], size: 0.8 }), always], ["enchant", 6, box(0, 1.1, 0, 1, 0.3, 1)]],
  chandelier: [["smoke", 0.8, wick]], candle_sconce: [["smoke", 3.3, candle, undefined, always]], torch_sconce: [["smoke", 1, torch, undefined, always], ["flame", 1, torch, undefined, always]],
  crystal_ball: [["enchant", 3, box(0.2, 0.8, 0.2, 0.6, 0.4, 0.6)], ["witch", 10, box(0.35, 0.55, 0.35, 0.3, 0, 0.3)]],
  embedded_tide_spear: [["sea_glow", 3, box(0.7, 1.6, 0.3, 0.6, 0.6, 0.4), rise(0.02)], ["end_rod", 12, box(0.9, 1.9, 0.5, 0, 0, 0), rise(0.03)]],
  ancient_mirror: [["end_rod", 5, box(0.2, 0.15, 0.2, 0.6, 0.8, 0.6), rise(0.004), b => !b.permutation.getState("kaw:cracked")]], return_mirror: [["wax_on", 3, box(0.2, 0.15, 0.2, 0.6, 0.8, 0.6), rise(0.004)]],
  moth_cocoon: [["fae_spark", 3, box(-0.05, 0.2, -0.05, 1.1, 1.4, 1.1), rise(0.015)], ["end_rod", 14, box(0.5, 1.9, 0.5, 0, 0, 0), rise(0.03)]],
  seal_shard: [["end_rod", 2, box(0.1, 1.6, 0.1, 0.8, 1, 0.8), rise(0.015)], ["dust", 1, box(-0.1, 1.2, -0.1, 1.2, 1.5, 1.2), dust(0xb27cff, 0.9)]], seal_plate: [["enchant", 24, box(0, 1.6, 0, 1, 1, 1)]],
  seal_rune: [[b => (Math.random() < 1 / 3 ? mote(b) : "end_rod"), 5, box(-0.1, -0.1, -0.1, 1.2, 1.2, 1.2), rise(0.015), lit]], waystone: [["enchant", 4, box(0.2, 1.6, 0.2, 0.6, 0.6, 0.6)], ["end_rod", 10, box(0.35, 1.05, 0.35, 0.3, 0, 0.3), rise(0.02)]],
  world_eater_trophy: [["small_flame", 3, box(0.3, 0.66, 0.3, 0.4, 0, 0.4), rise(0.012)], ["smoke", 7, box(0.4, 0.71, 0.4, 0.2, 0, 0.2), rise(0.02)], ["lava", 18, box(0.5, 0.9, 0.5, 0, 0, 0)]],
  // (die glühenden Nähte des Abgrunds: ein Flämmchen, öfter ein Rauchfaden)
  world_seam: [[either(3, "small_flame", "smoke"), 4, seam, rise(0.02), always]], revive_shrine: [[either(5, "end_rod", "enchant"), 3, box(0.32, 1.2, 0.32, 0.35, 0, 0.35), rise(0.03), lit]],
  sacrifice_altar: [["dust", 4, box(0.3, 0.85, 0.3, 0.4, 0, 0.4), () => ({ color: 0xc01828, size: 0.8 }), lit]], wishing_well: [["bubble_pop", 3, box(0.2, 0.7, 0.2, 0.6, 0, 0.6), rise(0.01), b => b.permutation.getState("kaw:wishes") > 0]],
  flame_altar: [["flame", 1, box(0.25, 1, 0.25, 0.5, 0, 0.5), rise(0.05), phase("praying", "awake")], ["lava", 4, box(0.25, 1, 0.25, 0.5, 0, 0.5), undefined, phase("praying", "awake")], ["smoke", 3, box(0.25, 1.6, 0.25, 0.5, 0, 0.5), rise(0.04), phase("praying", "awake")], ["smoke", 6, box(0.25, 1, 0.25, 0.5, 0, 0.5), rise(0.03), phase("defeated")]],
  creator_altar: [["divine_spark", 0.5, round(0.3, 0.8, 1.5, 0.6), rise(0.03), phase("armed", "awake")], ["end_rod", 4, box(0.35, 1.8, 0.35, 0.3, 0, 0.3), rise(0.04), phase("armed")], ["end_rod", 1, box(0.35, 1.8, 0.35, 0.3, 0, 0.3), rise(0.12), phase("awake")], ["divine_spark", 6, box(0.1, 1, 0.1, 0.8, 0, 0.8), rise(0.01), phase("empty")]],
  glut_anvil: [["small_flame", 2, box(0.05, 1.05, 0.05, 0.9, 0, 0.9), rise(0.015), phase("dormant", "awake")], ["lava", 5, box(0.5, 1.1, 0.5, 0, 0, 0), undefined, phase("dormant", "awake")], ["smoke", 4, box(0.2, 1.15, 0.2, 0.6, 0, 0.6), rise(0.03), phase("dormant", "awake")], ["smoke", 6, box(0.1, 1.05, 0.1, 0.8, 0, 0.8), rise(0.02), phase("cold")]],
  keeper_stone: [["fae_spark", 1, box(0.1, 1.05, 0.1, 0.8, 0, 0.8), rise(0.03), phase("sleeping", "awake")], ["fae_spark", 10, box(0.1, 1.05, 0.1, 0.8, 0, 0.8), rise(0.03), phase("defeated")], ["end_rod", 3, box(0.5, 1.1, 0.5, 0, 0, 0), rise(0.06), phase("awake")]], soul_bell: [["soul_fire_flame", 2, box(0.3, 0.2, 0.3, 0.4, 0, 0.4), rise(-0.02), phase("sleeping", "awake")], ["soul", 6, box(0.3, 0.1, 0.3, 0.4, 0, 0.4), rise(-0.03), phase("sleeping", "awake")], ["smoke", 10, box(0.3, 0.25, 0.3, 0.4, 0, 0.4), rise(-0.01), phase("defeated")]],
  stage_hat: [["fae_spark", 1, box(0.25, 1.45, 0.25, 0.5, 0.3, 0.5), rise(0.03), phase("waiting", "show")], ["fae_spark", 12, box(0.25, 1.45, 0.25, 0.5, 0, 0.5), rise(0.01), phase("empty")], ["end_rod", 4, round(0.75, 0.75, 0.3, 0.3), rise(0.01), phase("waiting", "show")]],
  starstone: [["end_rod", 1.5, box(0.3, 0.9, 0.3, 0.4, 0.3, 0.4), rise(0.04), phase("dormant", "awake")], ["end_rod", 10, box(0.25, 1.1, 0.25, 0.5, 0, 0.5), rise(0.01), phase("dim")], ["firework", 3, round(0.8, 0.8, 0.6, 0.8), undefined, phase("dormant", "awake")]],
  witch_cauldron: [["bubble_pop", 1, box(0.22, 0.8, 0.22, 0.56, 0, 0.56), rise(0.03), phase("sleeping", "awake")], ["glow", 2, box(0.22, 0.85, 0.22, 0.56, 0, 0.56), rise(0.04), phase("sleeping", "awake")], ["glow_squid_ink", 3, box(0.5, 1, 0.5, 0, 0, 0), rise(0.04), phase("awake")], ["squid_ink", 8, box(0.22, 0.7, 0.22, 0.56, 0, 0.56), rise(0.01), phase("defeated")]],
  weaver_nest: [["end_rod", 4, box(0.15, 0.4, 0.15, 0.7, 0, 0.7), rise(0.02), phase("sleeping", "awake")], ["dust", 3, box(0.15, 0.3, 0.15, 0.7, 0, 0.7), () => ({ color: 0xb8d4ff, size: 0.7 }), phase("sleeping", "awake")], ["dust", 12, box(0.15, 0.4, 0.15, 0.7, 0, 0.7), dust(0x6a7088, 0.8), phase("defeated")]],
  void_throne: [["dust", 3, box(0.1, 1, 0.1, 0.8, 1, 0.8), () => ({ color: 0x3fe6cc, size: 0.8 }), phase("guarded", "awake")], ["portal", 5, box(0.1, 1, 0.1, 0.8, 1, 0.8), undefined, phase("guarded", "awake")], ["ash", 8, box(0.1, 1.2, 0.1, 0.8, 0, 0.8), undefined, phase("defeated")]],
  clock_heart: [["dust", 5, box(0.2, 1.05, 0.2, 0.6, 0, 0.6), () => ({ color: 0xf0b040, size: 0.8 }), phase("sleeping", "awake")], ["wax_on", 4, box(0.2, 1.1, 0.2, 0.6, 0, 0.6), rise(0.03), phase("awake")], ["dust", 14, box(0.2, 1.05, 0.2, 0.6, 0, 0.6), dust(0x6e5a44, 0.8), phase("defeated")]],
  organ_desk: [["dust", 5, box(0.15, 1.2, 0.15, 0.7, 0.6, 0.7), () => ({ color: 0x1fd6c8, size: 0.7 }), phase("guarded", "awake")], ["note", 16, box(0.15, 1.4, 0.15, 0.7, 0, 0.7), undefined, phase("guarded", "awake")], ["ash", 10, box(0.15, 1.4, 0.15, 0.7, 0, 0.7), undefined, phase("silenced")]],
  serpent_altar: [["wax_on", 6, box(0.25, 1.1, 0.25, 0.5, 0.3, 0.5), undefined, phase("sleeping")], ["dust", 2, box(0.3, 1.3, 0.3, 0.4, 0, 0.4), () => ({ color: 0x7cff4a, size: 0.8 }), phase("awake")], ["dust", 10, box(0.2, 0.9, 0.2, 0.6, 0, 0.6), dust(0xe8b830, 0.6), phase("fallen")]],
  arena_seal: [["small_gust", 2, box(-0.7, 1.2, -0.7, 2.4, 1.6, 2.4), undefined, phase("ready")]], error_core: [["glitch_pixel", 0.6, box(0.05, 0.05, 0.05, 0.9, 0.9, 0.9), rise(0.03), phase("waiting", "running")], ["glitch_pixel", 14, box(0.2, 0.5, 0.2, 0.6, 0, 0.6), rise(0.01), phase("crashed")]],
  raven_banner: [["ash", 12, box(0.2, 1.6, 0.2, 0.6, 0, 0.6), undefined, phase("fallen")]],
  seal_socket: [["enchant", 8, box(0.1, 0.8, 0.1, 0.8, 0.4, 0.8), undefined, b => !b.permutation.getState("kaw:filled")], [mote, 3, pointed(() => [8, 7.2, -0.8]), rise(0.03), b => b.permutation.getState("kaw:filled")]],
  shadow_leaves: [["tinted_leaves", 100, bottom, { color: 0x4a3a6a }, air("Down")]], abysswood_leaves: [["glow", 50, bottom, rise(-0.01)]], pearlwood_leaves: [["end_rod", 330, bottom, rise(-0.01)]],
};
const TYPES = [...Object.keys(SPARKS), "spider_eggs"].map(name => `kingdomsatwar:${name}`);
/** Selten ein Geräusch dazu: Block -> [Klang, einmal in so vielen Zügen, Lautstärke, Tonhöhe von, bis] – die Tore summen, Kerzen knistern. (Die Kristallkugel klingt in
 *  events/fortune.js, der Fehlerkern in boss/welten/lairs.js.) */
const NOISES = {
  ember_vent: [["LAVA_POP", 30, 0.5, 0.8, 1.1], ["FIRE_AMBIENT", 60, 0.7, 0.6, 0.9]], hydrothermal_vent: [["BUBBLE_COLUMN_UPWARDS_AMBIENT", 80, 0.5, 0.6, 0.8]],
  shadow_portal: [["PORTAL_AMBIENT", 60, 0.4, 0.5, 0.7]], fae_portal: [["kingdomsatwar:block.fae_portal.ambient", 90, 0.5, 0.9, 1.1]], void_rift: [["PORTAL_AMBIENT", 80, 0.35, 0.45, 0.6]],
  abyss_rift: [["PORTAL_AMBIENT", 70, 0.35, 0.3, 0.4], ["DEEPSLATE_BREAK", 160, 0.6, 0.4, 0.6]], tide_gate: [["CONDUIT_AMBIENT_SHORT", 110, 0.6, 0.8, 1]],
  dungeon_gate: [["PORTAL_AMBIENT", 90, 0.25, 0.6, 0.6]], dungeon_exit: [["PORTAL_AMBIENT", 120, 0.25, 1.4, 1.4]],
  chandelier: [["CANDLE_AMBIENT", 2.5, 1, 0.3, 1]], candle_sconce: [["CANDLE_AMBIENT", 5.9, 1, 0.3, 1]],
};

const found = new Map();
export const around = player => found.get(player.id) ?? [];

function scan(player) {
  const { x, y, z } = player.location, { dimension } = player, { min, max } = dimension.heightRange, list = [];
  const cx = Math.floor(x), cy = Math.floor(y), cz = Math.floor(z);
  const look = (from, to, includeTypes) => {
    if (from.y > to.y) return;
    for (const at of dimension.getBlocks(new BlockVolume(from, to), { includeTypes }, true).getBlockLocationIterator()) {
      const id = see(dimension, at)?.typeId;
      if (id) list.push({ id, at });
      if (list.length >= 600) return;
    }
  };
  look({ x: cx - WIDE, y: Math.max(min, cy - HIGH + 1), z: cz - WIDE }, { x: cx + WIDE, y: Math.min(max - 1, cy + HIGH + 1), z: cz + WIDE }, TYPES);
  look({ x: cx - 3, y: Math.max(min, cy - COLUMN), z: cz - 3 }, { x: cx + 3, y: Math.min(max - 1, cy - HIGH), z: cz + 3 }, ["kingdomsatwar:lift_crystal", "kingdomsatwar:hydrothermal_vent"]);
  found.set(player.id, list);
  let left = MOST;
  const start = Math.floor(Math.random() * list.length);
  for (let i = 0; i < list.length && left > 0; i++) {
    const { id, at } = list[(start + i) % list.length], often = turns(at.x - cx, at.y - cy, at.z - cz);
    for (const [what, rare, where, options, only] of SPARKS[id.slice(14)] ?? []) {
      for (let n = some(often / rare); n > 0; n--) {
        left--;
        after(1 + Math.floor(Math.random() * 19), () => {
          const b = only && see(dimension, at);
          if (only && !(b && only(b))) return;
          const p = where(b);
          if (p) particle(dimension, typeof what === "function" ? what(b) : what, { x: at.x + p.x, y: at.y + p.y, z: at.z + p.z }, typeof options === "function" ? options(b) : options);
        }, "Funken");
      }
    }
  }
  // (jeder hört seine eigenen, wie in Java: Stehen zwei vor demselben Tor, summt es deshalb nicht doppelt so oft)
  for (const { id, at } of list) {
    for (const [what, rare, volume, low, high] of NOISES[id.slice(14)] ?? []) {
      if (!chance(turns(at.x - cx, at.y - cy, at.z - cz) / rare)) continue;
      after(1 + Math.floor(Math.random() * 19), () => soundTo(player, what, { volume, pitch: r(low, high - low), at: { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 } }), "Leise Klänge");
    }
  }
}

/** Blütenregen unter Blauregen: Statt Tausende Blätter zu zählen, geht der Blick ein paarmal je Sekunde irgendwo um den Spieler nach oben. */
const PETALS = new Map([["violet", 0xb79af2], ["white", 0xf4f8ff], ["pink", 0xf7a8cd]].flatMap(([c, color]) =>
  ["leaves", "vines", "vines_plant"].map(part => [`kingdomsatwar:${c}_wisteria_${part}`, color])));
function petals(player) {
  const { dimension, location: { x, y, z } } = player;
  let seen = 0;
  for (let i = 0; i < 10; i++) {
    if (i === 3 && !seen) return;                                         // hier steht kein Blauregen
    const turn = Math.random() * Math.PI * 2, far = 1.5 + Math.random() * 11;
    let hit;
    try {
      hit = dimension.getBlockFromRay({ x: x + Math.cos(turn) * far, y: y + 1, z: z + Math.sin(turn) * far }, { x: 0, y: 1, z: 0 }, { maxDistance: 14, includePassableBlocks: true })?.block;
    } catch {
      continue;                                                           // dort ist noch nichts geladen
    }
    const color = PETALS.get(hit?.typeId);
    if (color === undefined) continue;
    seen++;
    const at = { x: hit.x + Math.random(), y: hit.y - 0.05, z: hit.z + Math.random() };
    after(1 + Math.floor(Math.random() * 19), () => particle(dimension, "tinted_leaves", at, { color }), "Blüten");
  }
}

every(20, () => {
  const here = everyone();
  here.forEach((player, i) => {
    if (player.isValid) after(i % 20, () => {
      if (!player.isValid) return;
      scan(player);
      petals(player);
    }, "Funken");
  });
  if (found.size > here.length) for (const id of found.keys()) if (!here.some(p => p.id === id)) found.delete(id);
}, "Funken");
