// Funken, Rauch und fallende Blätter: was in Java jeder Block für sich zeichnet (animateTick). Hier schaut das Spiel einmal je Sekunde nach,
// welche dieser Blöcke um einen Spieler stehen, und verteilt ihre Teilchen auf die nächste Sekunde – so kostet auch ein Feenwald fast nichts.
//
//   near(player)   die zuletzt gefundenen Blöcke: [{ id, at }]
import { BlockVolume } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { particle, sound } from "../core/fx.js";
import { every } from "../core/time.js";
import { chance } from "../core/vec.js";
import { after, look as see } from "./careful.js";
import { next } from "./ground.js";

const WIDE = 10, HIGH = 6, COLUMN = 20;
/** So oft je Sekunde kommt ein Block in Java an die Reihe, wenn man in der Nähe steht. */
const TURNS = 1.2;
/** Mehr Teilchen bekommt niemand je Sekunde zu sehen. */
const MOST = 40;

const r = (from, size) => from + Math.random() * size;
const box = (x, y, z, w, h, d) => () => ({ x: r(x, w), y: r(y, h), z: r(z, d) });
const bed = box(0.2, 0.5, 0.2, 0.6, 0.3, 0.6), all = box(0, 0, 0, 1, 1, 1), top = box(0, 1.03, 0, 1, 0.05, 1), bottom = box(0, -0.06, 0, 1, 0, 1), middle = box(0.3, 0.3, 0.3, 0.4, 0.5, 0.4);
const rise = y => ({ motion: { x: 0, y, z: 0 } });
const air = side => b => next(b, side)?.isAir === true;
const upper = b => b.permutation.getState("minecraft:multi_block_part") === 1;
const wet = b => b.isWaterlogged;
const dust = (color, size = 0.7) => () => ({ color: Array.isArray(color) ? color[Math.random() < 0.5 ? 0 : 1] : color, size });

/** Block -> [Teilchen, einmal in so vielen Zügen, wo im Block, Angaben, Bedingung]; mehrere sind erlaubt. */
const SPARKS = {
  glowcap: [["glow", 9, bed, rise(0.015)]], ghostcap: [["glow", 9, bed, rise(0.015)]], lantern_mushroom: [["glow", 9, bed, rise(0.015)]],
  moonbell: [["fae_spark", 5, bed, rise(0.015)]], fae_rose: [["fae_spark", 9, bed, rise(0.015)]], starlace: [["fae_spark", 4, box(0.2, 0.4, 0.2, 0.6, 0.5, 0.6), rise(-0.01), upper]],
  star_blossom: [["glow", 24, bed, rise(0.008)]], void_bloom: [["end_rod", 14, box(0.35, 0.7, 0.35, 0.3, 0, 0.3), rise(0.012)]],
  life_blossom: [["spore_blossom_air", 4, box(0.3, 0.7, 0.3, 0.4, 0, 0.4), rise(0.02)], ["happy_villager", 12, box(0.4, 0.8, 0.4, 0.2, 0, 0.2)]],
  soul_reeds: [["glow", 20, box(0.2, 0.5, 0.2, 0.6, 0.4, 0.6), rise(0.012), upper]], moon_fern: [["glow", 16, box(0.15, 0.45, 0.15, 0.7, 0.45, 0.7), rise(0.01), upper]],
  amber_cluster: [["dust", 14, box(0.2, 0.3, 0.2, 0.6, 0.6, 0.6), dust(0xffc65a)]], storm_crystal: [["dust", 14, box(0.2, 0.3, 0.2, 0.6, 0.6, 0.6), dust(0x5ac8f0)]],
  night_crystal_cluster: [["dust", 14, box(0.2, 0.3, 0.2, 0.6, 0.6, 0.6), dust(0xb98cff)]], void_crystal_cluster: [["dust", 14, box(0.2, 0.3, 0.2, 0.6, 0.6, 0.6), dust(0x8a7aff)]],
  glow_coral: [["bubble", 6, middle, rise(0.04), wet]], tube_worms: [["bubble", 60, box(0.3, 0.8, 0.3, 0.4, 0, 0.4), rise(0.03)]], glow_algae: [["glow", 90, box(0, 0.15, 0, 1, 0, 1), rise(0.02)]],
  ...Object.fromEntries(["purple", "red", "green", "orange"].map(c => [`${c}_sea_anemone`, [["bubble", 40, box(0.4, 0.45, 0.4, 0.2, 0, 0.2), rise(0.04)]]])),
  moon_lily: [["fae_spark", 6, box(0.3, 0.2, 0.3, 0.4, 0, 0.4), rise(0.02)]], star_cocoon: [["end_rod", 18, box(0.3, 0.1, 0.3, 0.4, 0, 0.4), rise(-0.01)]],
  star_web: [["end_rod", 14, all, rise(-0.004)]], stardust: [["wax_off", 40, top, rise(0.02), air("Up")]], crystal_foliage: [["end_rod", 30, bottom, rise(-0.02), air("Down")]],
  star_vines: [["end_rod", 30, middle, rise(-0.01)]], glow_vines: [["glow", 30, middle, rise(-0.01)]], glimmer_vines: [["glow", 30, middle, rise(-0.01)]],
  ember_vent: [["campfire_cosy_smoke", 1, box(0.3, 1, 0.3, 0.4, 0.5, 0.4), rise(0.06), air("Up")], ["lava", 4, box(0.5, 1, 0.5, 0, 0, 0), undefined, air("Up")],
    ["flame", 6, box(0.35, 1.05, 0.35, 0.3, 0, 0.3), rise(0.03), air("Up")]],
  hydrothermal_vent: [["vent_smoke", 1, box(0.35, 1.02, 0.35, 0.3, 0, 0.3), rise(0.07)], ["bubble_column_up", 2, box(0.25, 1.02, 0.25, 0.5, 0, 0.5), rise(0.05)]],
  charged_stormstone: [["electric_spark", 10, top, rise(0.05), air("Up")]], icicle: [["snowflake", 40, box(0.45, 0.1, 0.45, 0.1, 0, 0.1), rise(-0.02), air("Down")]],
  quicksand: [["block", 12, top, { block: "kingdomsatwar:quicksand", motion: { x: 0, y: 0.08, z: 0 } }, air("Up")]], quagmire: [["block", 12, top, { block: "kingdomsatwar:quagmire", motion: { x: 0, y: 0.08, z: 0 } }, air("Up")]],
  heart_crystal_formation: [["dust", 3, box(0.25, 0.3, 0.25, 0.5, 0.6, 0.5), dust([0xff3b5c, 0xffb3c1], 0.6)], ["heart", 40, box(0.5, 1, 0.5, 0, 0, 0), rise(0.02)]],
  mana_crystal_formation: [["dust", 3, box(0.25, 0.3, 0.25, 0.5, 0.6, 0.5), dust([0x4fa8ff, 0xb8e4ff], 0.6)], ["enchant", 6, box(0.2, 1.2, 0.2, 0.6, 0.3, 0.6)]],
  lava_crust: [["small_flame", 6, top, rise(0.01)]], float_crystal: [["dust", 1, box(-2, -1, -2, 5, 3, 5), dust(0x9ad4ff, 0.8)]], lift_crystal: [["dust", 1, box(-1.5, 0, -1.5, 4, 8, 4), () => ({ color: 0xff7aa0, size: 0.8, motion: { x: 0, y: 0.12, z: 0 } })]],
  ancient_leaves: [["tinted_leaves", 50, bottom, { color: 0x2f6a32 }, air("Down")]], rose_glimmer_leaves: [["cherry_leaves", 17, bottom, undefined, air("Down")]],
  azure_glimmer_leaves: [["end_rod", 250, bottom, rise(-0.02), air("Down")]], enderwood_leaves: [["reverse_portal", 100, bottom, rise(-0.02), air("Down")]],
  shadow_leaves: [["tinted_leaves", 100, bottom, { color: 0x4a3a6a }, air("Down")]], abysswood_leaves: [["glow", 50, bottom, rise(-0.01)]], pearlwood_leaves: [["end_rod", 330, bottom, rise(-0.01)]],
};
const TYPES = [...Object.keys(SPARKS), "spider_eggs"].map(name => `kingdomsatwar:${name}`);
/** Selten ein Geräusch dazu: Block -> [Klang, einmal in so vielen Zügen, Lautstärke, Tonhöhe] */
const NOISES = {
  ember_vent: [["LAVA_POP", 30, 0.5, 0.9], ["FIRE_AMBIENT", 60, 0.7, 0.7]], hydrothermal_vent: [["BUBBLE_COLUMN_UPWARDS_AMBIENT", 80, 0.5, 0.7]],
};

const found = new Map();
export const near = player => found.get(player.id) ?? [];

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
  look({ x: cx - 3, y: Math.max(min, cy - COLUMN), z: cz - 3 }, { x: cx + 3, y: Math.min(max - 1, cy - HIGH), z: cz + 3 }, ["kingdomsatwar:lift_crystal"]);
  found.set(player.id, list);
  let left = MOST;
  const start = Math.floor(Math.random() * list.length);
  for (let i = 0; i < list.length && left > 0; i++) {
    const { id, at } = list[(start + i) % list.length], name = id.slice(14);
    for (const [what, rare, where, options, only] of SPARKS[name] ?? []) {
      if (!chance(TURNS / rare)) continue;
      left--;
      after(1 + Math.floor(Math.random() * 19), () => {
        const b = only && see(dimension, at);
        if (only && !(b && only(b))) return;
        const p = where();
        particle(dimension, what, { x: at.x + p.x, y: at.y + p.y, z: at.z + p.z }, typeof options === "function" ? options() : options);
      }, "Funken");
    }
    for (const [what, rare, volume, pitch] of NOISES[name] ?? []) if (chance(TURNS / rare)) sound(dimension, what, at, { volume, pitch: pitch + Math.random() * 0.2 });
  }
}

every(20, () => {
  const here = everyone();
  here.forEach((player, i) => {
    if (player.isValid) after(i % 20, () => player.isValid && scan(player), "Funken");
  });
  if (found.size > here.length) for (const id of found.keys()) if (!here.some(p => p.id === id)) found.delete(id);
}, "Funken");
