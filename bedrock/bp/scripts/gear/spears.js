// Die vier Speere der großen Bosse: Gezeitenspeer, Glutspeer, Sternenlanze, Weltenspeer. Stoßen, Anlauf und Reichweite macht das Spiel (sie
// sind echte Speere); hier steht, was ein Treffer dazu tut und was sie in der Hand geben. Zahlen wie in Java.
import { alive } from "../core/combat.js";
import { later } from "../core/time.js";
import { LOOKS } from "../data/looks.js";
import { burstOf, flatOf, ringOf, sprayOf } from "../magic/fx.js";
import { ability, away, body, burn, burning, count, foe, fx, inflict, inWorld, near, pierce, night, roll, sight, snd, strike, underSky, wet } from "./lib.js";
import { shoot } from "./shots.js";
import { gearItem } from "./use.js";

const up = (at, y) => ({ x: at.x, y: at.y + y, z: at.z });
const third = test => (hit, { player }) => test(player) && (hit.amount *= 4 / 3);

// ------------------------------------------------------------------------------------------- Gezeitenspeer
gearItem("tide_spear", {
  bonus: third(wet),
  hit({ player, target, dimension }) {
    if (!wet(player)) return;
    const at = { ...target.location };
    fx(dimension, "SPLASH", up(at, 0.3), 40, { x: 1.2, y: 0.2, z: 1.2 }, 0.3);
    fx(dimension, "BUBBLE_POP", up(at, 0.5), 20, { x: 1, y: 0.4, z: 1 }, 0.1);
    flatOf(dimension, "wave", at, 0.4, 2.8, 9, { color: 0x7fd8f0 });
    snd(dimension, "TRIDENT_RIPTIDE_1", at, 0.6, 1.3);
    for (const other of near(dimension, at, 2.5, 2.5, e => foe(player, e))) away(other, player.location, 0.6, 0.25);
  },
});
// „In der Hand: schwimmen wie ein Delfin“ steht bei den Werten der Ausrüstung (armor.js).

// ------------------------------------------------------------------------------------------- Glutspeer
const blazing = entity => inWorld(entity, "nether") || burning(entity);
gearItem("glut_spear", {
  bonus: third(blazing),
  hit({ player, target, dimension }) {
    burn(target, 5);
    fx(dimension, "FLAME", body(target), 12, { x: 0.3, y: 0.4, z: 0.3 }, 0.03);
    if (!blazing(player)) return;
    const at = { ...target.location };
    ringOf(dimension, "flame", up(at, 0.15), 2.2, { n: 28, up: 2.4, ticks: 14, size: 0.26 });
    fx(dimension, "LAVA", up(at, 0.3), 6, { x: 0.6, y: 0.1, z: 0.6 });
    snd(dimension, "FIRECHARGE_USE", at, 0.6, 0.8);
    for (const other of near(dimension, at, 2.5, 2.5, e => e.id !== target.id && foe(player, e))) {
      burn(other, 4);
      away(other, at, 0.4, 0.2);
    }
  },
  held: player => inWorld(player, "nether") && inflict(player, "fire_resistance", 60),
});

// ------------------------------------------------------------------------------------------- Sternenlanze
const starlit = entity => inWorld(entity, "the_end") || night(entity.dimension) && underSky(entity);
gearItem("star_lance", {
  bonus: third(starlit),
  hit({ player, target, dimension, stack }) {
    inflict(target, "glowing", 120);
    fx(dimension, "END_ROD", body(target, 0.6), 8, { x: 0.3, y: 0.4, z: 0.3 }, 0.05);
    if (count(player, "star_lance", 3)) return;
    fallingStar(player, body(target), ability(stack, target, starlit(player) ? 8 : 6));
  },
  // wer mit ihr fällt, sinkt wie eine Sternschnuppe
  held(player) {
    if (!player.isGliding && !player.isOnGround && player.getVelocity().y < -0.55) inflict(player, "slow_falling", 30);
  },
});
/** Ein kleiner Stern fällt schräg vom Himmel (StarfallEntity, klein): zwölf Blöcke in elf Ticks – früher zählte er nicht, das Ziel ist vom Hieb noch geschützt. */
export function fallingStar(player, mark, damage) {
  const { dimension } = player, a = Math.random() * Math.PI * 2, from = { x: mark.x + Math.cos(a) * 2.2, y: mark.y + 12, z: mark.z + Math.sin(a) * 2.2 };
  const ticks = 11;
  const way = { x: mark.x - from.x, y: mark.y - from.y, z: mark.z - from.z }, long = Math.hypot(way.x, way.y, way.z), dir = { x: way.x / long, y: way.y / long, z: way.z / long };
  for (const [size, color] of [[1.5, 0x9fc8ff], [0.8, 0xffffff]]) sprayOf(dimension, "star", from, dir, { n: 1, speed: long / ticks * 20, spread: 0, size, ticks, drag: 0, color, glow: true });
  for (const [size, late] of [[1.8, 0], [1.3, 1], [0.9, 2]]) fx(dimension, "END_ROD", up(from, late * 0.5), 2, 0.12, 0, { to: up(mark, late * 0.4), ticks: ticks + late, size });
  later(ticks, () => {
    if (!player.isValid) return;
    snd(dimension, "kingdomsatwar:entity.asteria.star_impact", mark, 1, roll(1.4, 0.25));
    fx(dimension, "END_ROD", up(mark, 0.3), 14, { x: 0.45, y: 0.2, z: 0.45 }, 0.08);
    fx(dimension, "FIREWORK", up(mark, 0.3), 6, 0.27, 0.1);
    burstOf(dimension, "star", mark, { n: 12, radius: 0.2, speed: 5, size: 0.4, ticks: 9, color: 0xb8e2ff, glow: true });
    for (const other of near(dimension, mark, 1.6, 2, e => foe(player, e))) if (strike(other, damage, player, "magic")) away(other, mark, 0.3, 0.2);
  }, "Sternschnuppe");
}

// ------------------------------------------------------------------------------------------- Weltenspeer
const COLORS = [0xff6a1a, 0x9adcff, 0xe8e0a0, 0x6a5ae0], SPARKS = ["FLAME", "SNOWFLAKE", "END_ROD", "SOUL_FIRE_FLAME"], KINDS = ["glut", "frost", "end", "shadow"];
const ROCK = ["minecraft:netherrack", "minecraft:packed_ice", "minecraft:end_stone", "minecraft:blackstone"], GLOW = [0xff6a1a, 0x9adcff, 0xc08cff, 0x5ae0e8];
gearItem("world_spear", {
  bonus: third(player => inWorld(player, "the_abyss", "the_void")),
  hit({ player, target, dimension, stack }) {
    // Glut brennt, Frost lähmt, End hebt, Schatten blendet – in dieser Folge; der vierte Treffer ruft einen Brocken
    const kind = (count(player, "world_spear", 4) + 3) % 4, at = body(target, 0.6);
    fx(dimension, SPARKS[kind], at, 12, { x: 0.35, y: 0.45, z: 0.35 }, 0.04);
    fx(dimension, "dust", at, 10, { x: 0.4, y: 0.5, z: 0.4 }, 0, { color: COLORS[kind], size: 1.3 });
    if (alive(target)) MARKS[kind](target);
    if (kind === 3) fallingChunk(player, target, kind, ability(stack, target, 10));
  },
});
const MARKS = [
  e => burn(e, 4),
  e => inflict(e, "slowness", 60, 1) && inflict(e, "chilled", 60),
  e => inflict(e, "levitation", 20, 1),
  e => inflict(e, "blindness", 60) && inflict(e, "weakness", 80),
];
const BLOWS = [
  e => burn(e, 5),
  e => inflict(e, "slowness", 80, 2) && inflict(e, "chilled", 80),
  e => inflict(e, "levitation", 40, 1),
  e => inflict(e, "blindness", 80),
];
/** Ein Brocken einer der vier Welten stürzt auf das Ziel (WorldChunkEntity). */
function fallingChunk(player, victim, kind, damage) {
  const { dimension } = player, mark = body(victim), way = { x: (Math.random() - 0.5) * 3, y: 13, z: (Math.random() - 0.5) * 3 }, long = Math.hypot(way.x, way.y, way.z);
  const dir = { x: way.x / long, y: way.y / long, z: way.z / long }, room = Math.max(1.5, sight(dimension, up(mark, 0.6), dir, 13).d - 1.2);
  const from = { x: mark.x + dir.x * room, y: mark.y + dir.y * room, z: mark.z + dir.z * room };
  fx(dimension, "REVERSE_PORTAL", from, 30, 0.6, 0.08);
  snd(dimension, "kingdomsatwar:entity.world_eater.rift", from, 1, 1.4);
  const land = (at, chunk) => {
    fx(dimension, "BLOCK", up(at, 0.3), 50, { x: 0.8, y: 0.4, z: 0.8 }, 0.2, { block: ROCK[kind] });
    fx(dimension, "EXPLOSION", up(at, 0.3));
    ringOf(dimension, "glow", up(at, 0.2), 2.4, { n: 24, color: GLOW[kind], ticks: 14, size: 0.3 });
    snd(dimension, "kingdomsatwar:entity.world_eater.chunk", at, 2.5, [0.9, 1.25, 1.1, 0.9][kind]);
    for (const other of near(dimension, at, 3.2, 3.2, e => foe(player, e))) {
      const c = body(other), d = Math.hypot(c.x - at.x, c.y - at.y, c.z - at.z);
      if (d > 3.2 || !pierce(other, damage * (1 - d / 6.4), player, chunk) || !alive(other)) continue;
      BLOWS[kind](other);
    }
  };
  const look = Math.max(0, LOOKS.world_chunk?.findIndex(names => names.some(n => n.startsWith(KINDS[kind]))) ?? kind);
  const shot = shoot("kingdomsatwar:world_chunk", player, from, { x: -dir.x * 1.25, y: -dir.y * 1.25, z: -dir.z * 1.25 }, {
    life: 40, gravity: 0, inertia: 1, look, trail: at => fx(dimension, SPARKS[kind], at, 3, 0.3, 0.02),
    strike: (entity, chunk, at) => land(at, chunk), ground: (at, block, face, chunk) => land(at, chunk), end: (at, chunk) => land(at, chunk),
  });
  if (!shot) land(mark);
}
