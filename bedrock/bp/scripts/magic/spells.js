// Die sieben Zauber des Aetherit-Stabs in drei Stufen. Zahlen, Klänge und Teilchen wie in magic/Spell und magic/fx/SpellProjectile der Java-Mod.
//
//   castSpell(caster, "fire", 2, 1.2)        Stufe 1–3; `scale` ist die Kraft des Stabs (Rang mal Aufladung). Gibt zurück, ob etwas geschah
//   manaCost("fire", 2, charge)              Kosten vor allen Vergünstigungen
//   coolingTime("fire", 2)                   Ruhezeit in Ticks vor dem Rang des Stabs
//
// Auch Wesen dürfen zaubern (Hofmagier, Boss): Dann sagt `castSpell(…, { foe, ally })`, wen es trifft und wem es hilft.
import { BlockVolume } from "@minecraft/server";
import { heal, health } from "../core/combat.js";
import { give } from "../core/effects.js";
import { placeForAWhile } from "../core/temporary.js";
import { growOne } from "../hero/plants.js";
import { ally, aimed, away, body, burn, cone, eyes, fireproof, firm, foe, fx, ground, inflict, isPlayer, near, roll, shove, sight, size, snd, strike, target, under } from "../gear/lib.js";
import { shoot } from "../gear/shots.js";
import { AETHER, arc, beam, bubble, burstOf, circle, crystals, discOf, flatOf, flood, lineOf, pillar, prison, ringOf, shock, sigil, spikes, sprayOf, thunder, vines } from "./fx.js";

/** Farbe, Mana, Ruhezeit (Ticks) */
export const SPELLS = {
  aether_bolt: { color: AETHER, mana: 10, rest: 15 }, fire: { color: 0xff6a1a, mana: 14, rest: 20 }, ice: { color: 0x9fe8ff, mana: 16, rest: 30 },
  lightning: { color: 0xffe94a, mana: 24, rest: 80 }, nature: { color: 0x7fe05a, mana: 30, rest: 160 }, earth: { color: 0xc8a070, mana: 22, rest: 80 },
  water: { color: 0x4fd0f0, mana: 18, rest: 60 },
};
export const ORDER = Object.keys(SPELLS);
export const MOST = 3;
export const numeral = level => "I".repeat(Math.max(1, Math.min(MOST, level)));
const POWER = [1, 1.35, 1.7], REST = [1, 0.85, 0.7];
const at3 = (list, level) => list[Math.max(1, Math.min(MOST, level)) - 1];
export const manaCost = (name, level, charge = 0) => Math.round(SPELLS[name].mana * (1 + 0.2 * (level - 1)) * (1 + 0.5 * Math.max(0, Math.min(1, charge))));
export const coolingTime = (name, level) => SPELLS[name].rest * at3(REST, level);
export const strengthOf = level => at3(POWER, level);
/** Jede Stufe reicht 15 Prozent weiter. */
const range = level => 1 + 0.15 * (level - 1);

const up = (at, y) => ({ x: at.x, y: at.y + y, z: at.z });
const gap = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);
const hand = caster => up(aimed(eyes(caster), caster.getViewDirection(), 1.2), -0.25);
/** Der Kristall des Stabs, rechts vor ihm: Von dort gehen Strahl und Blitz aus. */
function tip(caster) {
  const look = caster.getViewDirection(), long = Math.hypot(look.x, look.z) || 1, at = aimed(eyes(caster), look, 1.1);
  return { x: at.x - (look.z / long) * 0.36, y: at.y - 0.2, z: at.z + (look.x / long) * 0.36 };
}
/** Höhe des Bodens an einer Stelle oder nichts (für die Gestalten, die aus ihm brechen). */
const floorOf = dimension => spot => ground(dimension, spot)?.y;
const flat = look => {
  const long = Math.hypot(look.x, look.z);
  return long > 1e-2 ? { x: look.x / long, y: 0, z: look.z / long } : undefined;
};
/** Dreht eine Richtung um die Hochachse (Grad). */
const turn = (v, degrees) => {
  const a = degrees * Math.PI / 180, c = Math.cos(a), s = Math.sin(a);
  return { x: v.x * c + v.z * s, y: v.y, z: v.z * c - v.x * s };
};
const nearest = (dimension, at, radius, test) => near(dimension, at, radius, radius, test).map(e => ({ e, d: gap(body(e), at) })).filter(({ d }) => d <= radius).sort((a, b) => a.d - b.d).map(({ e }) => e);
/** Wohin er zielt: ein Wesen, sonst die Wand dahinter; `miss`, wenn dort nichts ist. */
function aim({ caster, dimension, enemy }, reach) {
  const entity = target(caster, reach, { test: enemy });
  if (entity) return { entity, at: body(entity, 0.55) };
  const from = eyes(caster), look = caster.getViewDirection(), wall = sight(dimension, from, look, reach);
  return { at: aimed(from, look, wall.d), miss: !wall.block };
}

const cast = {
  aether_bolt(ctx) {
    const { caster, dimension, level, power, enemy } = ctx, from = tip(caster), { entity, at } = aim(ctx, 24 * range(level));
    beam(dimension, from, at, AETHER, 0.14 + 0.05 * level, 9 + level);
    lineOf(dimension, "star", from, at, { n: Math.min(24, gap(from, at)), size: 0.16, ticks: 16, spread: 0.12, color: 0xf0e0ff, glow: true });
    snd(dimension, "AMETHYST_BLOCK_RESONATE", caster.location, 1.2, 1.4);
    snd(dimension, "EVOKER_CAST_SPELL", caster.location, 0.6, 1.6);
    if (!entity) return true;
    const middle = body(entity), damage = 6 * power;
    strike(entity, damage, caster, "magic");
    fx(dimension, "GLOW", middle, 15, { x: 0.3, y: 0.4, z: 0.3 }, 0.05);
    if (level < 3) return true;
    const [next] = nearest(dimension, middle, 6, e => e.id !== entity.id && enemy(e));
    if (!next) return true;
    beam(dimension, middle, body(next), AETHER, 0.16, 10);
    strike(next, damage * 0.6, caster, "magic");
    fx(dimension, "GLOW", body(next), 12, { x: 0.3, y: 0.4, z: 0.3 }, 0.05);
    snd(dimension, "AMETHYST_BLOCK_CHIME", next.location, 1, 1.8);
    return true;
  },

  fire(ctx) {
    const { caster, dimension, level, power, enemy } = ctx, look = caster.getViewDirection(), count = level >= 2 ? 3 : 1, side = flat(look) ?? { x: 1, y: 0, z: 0 };
    // (wer ihm schon auf der Pelle sitzt, stünde hinter der Hand, aus der die Flamme kommt, und sie flöge an ihm vorbei: Dann beginnt sie an den Augen)
    const start = target(caster, 1.5, { test: enemy }) ? up(eyes(caster), -0.1) : hand(caster);
    for (let i = 0; i < count; i++) {
      // Im Fächer starten sie nebeneinander – am selben Fleck träfen sie sich gegenseitig
      const off = count === 1 ? 0 : i - 1, dir = turn(look, off * 9), from = { x: start.x + side.z * off * 0.8, y: start.y, z: start.z - side.x * off * 0.8 };
      if (level >= 3 && i === 1) phoenix(ctx, from, dir, 7 * power, nearest(dimension, aimed(eyes(caster), look, 12), 12, enemy)[0]);
      else firebolt(ctx, from, dir, 5 * power);
    }
    snd(dimension, "BLAZE_SHOOT", caster.location, 1, level >= 3 ? 0.8 : 1);
    fx(dimension, "SMALL_FLAME", start, 6 * count, 0.08, 0.02);
    return true;
  },

  ice({ caster, dimension, level, power, enemy }) {
    const from = eyes(caster), look = caster.getViewDirection(), reach = 8 * range(level), dir = flat(look);
    // Ein Hauch: Schnee und Reif, die im Kegel davonfliegen
    sprayOf(dimension, "snow", up(from, -0.3), look, { n: 44, speed: reach * 1.7, spread: reach * 0.42, size: 0.22, ticks: 14, drag: 0.8, lift: -0.4 });
    sprayOf(dimension, "frost", up(from, -0.3), look, { n: 20, speed: reach * 1.5, spread: reach * 0.36, size: 0.42, ticks: 13, drag: 0.8 });
    sprayOf(dimension, "cloud", up(from, -0.3), look, { n: 12, speed: reach * 1.3, spread: reach * 0.3, size: 0.9, ticks: 12, drag: 0.8, color: 0xd8f2ff });
    // Aus dem Boden schießen Kristalle, einer nach dem anderen vom Zaubernden fort
    if (dir) crystals(dimension, { ...caster.location }, dir, { count: 3 + 2 * level, far: reach, size: 0.4 + 0.07 * level, ticks: 16, ground: floorOf(dimension) });
    for (const e of cone(caster, reach, 0.8, enemy)) {
      strike(e, 4 * power, caster, "magic");
      inflict(e, "slowness", 100 + 40 * (level - 1), level >= 3 ? 3 : 2);
      inflict(e, "chilled", 60 + 30 * (level - 1));
      if (level < 3) continue;
      inflict(e, "slowness", 30, 6);
      inflict(e, "mining_fatigue", 30, 2);
      const { h, w } = size(e);
      prison(dimension, e.location, Math.max(0.7, h / 1.9), 30, middle => fx(dimension, "BLOCK", middle, 40, { x: w * 0.7, y: h * 0.45, z: w * 0.7 }, 0.1, { block: "minecraft:packed_ice" }));
      fx(dimension, "BLOCK", body(e), 24, { x: w * 0.4, y: h * 0.4, z: w * 0.4 }, 0.05, { block: "minecraft:packed_ice" });
    }
    freezeWater(caster, dimension, from, look, reach);
    snd(dimension, "POWDER_SNOW_BREAK", caster.location, 1.2, 0.7);
    snd(dimension, "PLAYER_HURT_FREEZE", caster.location, 0.6, 1.4);
    if (level >= 3) snd(dimension, "GLASS_BREAK", caster.location, 0.8, 0.6);
    return true;
  },

  lightning(ctx) {
    const { caster, dimension, level, power, enemy } = ctx, { entity, at, miss } = aim(ctx, 48 * range(level));
    if (miss) {
      snd(dimension, "BEACON_DEACTIVATE", caster.location, 0.6, 1.6);
      return false;
    }
    const foot = ground(dimension, entity ? entity.location : at) ?? at, YELLOW = 0xfff06a;
    // Der Blitz selbst: fünf Schaden und Feuer im Umkreis von drei Blöcken wie in Minecraft – aber er verschont Freunde und zündet keine Häuser an
    thunder(dimension, foot);
    snd(dimension, "LIGHTNING_BOLT_THUNDER", at, 6, roll(0.9, 0.2));
    snd(dimension, "LIGHTNING_BOLT_IMPACT", at, 2, roll(0.6, 0.2));
    arc(dimension, tip(caster), up(at, 0.4), YELLOW, 0.16 + 0.04 * level, 8);
    circle(dimension, up(foot, 0.03), 1.2 + 0.4 * level, 16, YELLOW);
    const struck = near(dimension, foot, 3, 4, enemy);
    if (entity?.isValid && !struck.some(e => e.id === entity.id)) struck.push(entity);
    for (const e of struck) {
      strike(e, 5, caster, "magic");
      burn(e, 8);
    }
    if (level < 2) return true;
    // Von dort springt er weiter
    let from = up(at, 1);
    const chain = nearest(dimension, at, level >= 3 ? 7 : 5, e => e.id !== entity?.id && enemy(e)).slice(0, level >= 3 ? 4 : 2);
    for (const e of chain) {
      const to = body(e);
      arc(dimension, from, to, YELLOW, 0.22, 10);
      // Wen der Blitz schon streifte, ist noch einen halben Augenblick geschützt: Er bekommt, was darüber hinausgeht
      strike(e, 5 * power, caster, "magic");
      inflict(e, "slowness", 20, 5);
      burstOf(dimension, "spark", to, { n: 10, radius: 0.4, speed: 3, ticks: 8, glow: true });
      from = to;
    }
    if (chain.length) snd(dimension, "LIGHTNING_BOLT_IMPACT", at, 1.6, 1.3);
    return true;
  },

  nature({ caster, dimension, level, power, scale, enemy, friend, healed }) {
    const radius = 8 * range(level), at = { ...caster.location };
    sigil(dimension, up(at, 0.02), radius * 0.5, 24, SPELLS.nature.color);
    const life = (2 + 2 * level) * power;
    let helped = 0;
    for (const e of [caster, ...near(dimension, at, radius, radius, e => e.id !== caster.id && friend(e))]) {
      const before = health(e)?.currentValue;
      heal(e, life);
      if (health(e)?.currentValue > before) helped++;
      inflict(e, "regeneration", Math.round((level >= 2 ? 160 : 120) * Math.max(0.6, scale)), level >= 3 ? 2 : 1);
      if (level >= 2) inflict(e, "absorption", 600, level - 2);
      const { h, w } = size(e);
      if (e.id !== caster.id) {
        pillar(dimension, e.location, Math.max(0.45, w * 0.8), h + 0.8, 22, 0x8cf07a);
        fx(dimension, "HAPPY_VILLAGER", body(e, 0.6), 10, { x: 0.4, y: 0.5, z: 0.4 });
      }
      fx(dimension, "CHERRY_LEAVES", up(e.location, h + 0.8), 8, { x: 0.6, y: 0.2, z: 0.6 });
    }
    // auch Heilen lehrt den Stab etwas – aber nur, wenn es jemandem geholfen hat
    if (helped) healed?.(helped);
    ringOf(dimension, "spore", up(at, 0.2), 1.4 + 0.3 * level, { n: 18, up: 1.2, ticks: 20, size: 0.22 });
    discOf(dimension, "leaf", up(at, 0.3), 3, { n: 24, up: 1, ticks: 34, size: 0.24 });
    if (level >= 3) {
      for (const e of near(dimension, at, 6 * range(level), 3, enemy)) {
        const { h, w } = size(e);
        inflict(e, "slowness", 60, 4);
        fx(dimension, "BLOCK", up(e.location, 0.2), 20, { x: 0.4, y: 0.1, z: 0.4 }, 0.05, { block: "minecraft:dirt_with_roots" });
        // Drei Ranken greifen nach ihm und halten, solange er festsitzt
        vines(dimension, e.location, { size: Math.max(0.45, Math.min(1.6, h * 0.36)), far: w * 0.5 + 0.35, ticks: 60 });
      }
      snd(dimension, "ROOTED_DIRT_BREAK", at, 1.2, 0.6);
    }
    const spread = 4 + level, whole = n => Math.floor(Math.random() * (2 * n + 1)) - n;
    for (let i = 0; i < 10 + 4 * (level - 1); i++) sprout(dimension, { x: Math.floor(at.x) + whole(spread), y: Math.floor(at.y + 0.2) + whole(1), z: Math.floor(at.z) + whole(spread) });
    snd(dimension, "AMETHYST_BLOCK_CHIME", at, 1.4, 0.8);
    snd(dimension, "BONE_MEAL_USE", at, 1, 1);
    return true;
  },

  earth({ caster, dimension, level, power, scale, enemy }) {
    const radius = 5 * range(level), at = { ...caster.location }, floor = under(dimension, at);
    const block = floor && !floor.isAir ? floor : undefined;
    for (let r = 1; r <= radius; r += 1.5) ringOf(dimension, "dust", up(at, 0.1), r, { n: r * 7, up: 1.6, ticks: 12, size: 0.34, color: block ? undefined : 0xffffff });
    if (block) fx(dimension, "BLOCK", up(at, 0.15), 40, { x: radius * 0.5, y: 0.1, z: radius * 0.5 }, 0.1, { block });
    shock(dimension, up(at, 0.05), 0.6, radius / 10, 10, SPELLS.earth.color, "dust");
    circle(dimension, up(at, 0.02), radius, 10, SPELLS.earth.color);
    flatOf(dimension, "cracks", at, radius * 0.7, radius * 0.8, 34, { color: 0xffc860, alpha: 0.75, sink: 0.9 });          // der Boden reißt auf und glüht nach
    spikes(dimension, at, { count: 6 + 2 * level, far: Math.min(radius - 0.5, 2.2 + 0.4 * level), size: 0.47 + 0.09 * level, ticks: 20, ground: floorOf(dimension) });
    const knock = 1.4 * (1 + 0.15 * (level - 1)) * Math.max(0.7, scale);
    for (const e of near(dimension, at, radius, 2, enemy)) {
      if (!strike(e, 6 * power, caster, "magic")) continue;
      away(e, at, knock * (1 - firm(e)), 0.5 + 0.1 * (level - 1));          // den Hub mindert die Standfestigkeit nicht
      if (level < 3) continue;
      inflict(e, "slowness", 60, 1);
      inflict(e, "nausea", 60);
      spikes(dimension, e.location, { size: 0.6, ticks: 22 });
      fx(dimension, "BLOCK", up(e.location, 0.8), 24, { x: 0.15, y: 0.6, z: 0.15 }, 0.1, { block: "minecraft:pointed_dripstone" });
    }
    snd(dimension, "GENERIC_EXPLODE", at, 0.7, 0.55);
    snd(dimension, "RAVAGER_STEP", at, 1.2, 0.6);
    if (level >= 3) snd(dimension, "POINTED_DRIPSTONE_LAND", at, 1.4, 0.6);
    return true;
  },

  water({ caster, dimension, level, scale, enemy }) {
    const from = eyes(caster), look = caster.getViewDirection(), reach = 7 * range(level), at = { ...caster.location }, dir = flat(look);
    if (dir) flood(dimension, aimed(at, dir, 1.2), dir, 3 + level, 0.55, Math.round(reach / 0.55));
    sprayOf(dimension, "water", up(from, -0.8), look, { n: 40, speed: reach * 1.6, spread: reach * 0.5, size: 0.34, ticks: 14, drag: 0.6, lift: -3 });
    fx(dimension, "BUBBLE_POP", aimed(up(from, -0.8), look, reach * 0.5), 24, { x: reach * 0.3, y: 0.3, z: reach * 0.3 }, 0.05);
    const knock = 1.8 * (1 + 0.2 * (level - 1)) * Math.max(0.7, scale);
    for (const e of cone(caster, reach, 0.6, enemy)) {
      const force = knock * (1 - firm(e));
      e.extinguishFire(true);
      shove(e, look.x * force, Math.min(0.4, force) + 0.25, look.z * force);          // bis 0,4 vom Stoß, 0,25 dazu
    }
    putOutFire(dimension, from, look, reach);
    caster.extinguishFire(true);
    inflict(caster, "water_breathing", 600);
    if (isPlayer(caster)) give(caster, "dolphins_grace", 200, 0, { quiet: true });
    if (level >= 2) heal(caster, (level >= 3 ? 5 : 3) * scale);
    if (level >= 3) {
      inflict(caster, "resistance", 120);
      bubble(dimension, at, caster.getVelocity());
      snd(dimension, "BUBBLE_COLUMN_UPWARDS_INSIDE", at, 1, 1.2);
    }
    snd(dimension, "GENERIC_SPLASH", at, 1.2, 0.8);
    return true;
  },
};

/**
 * Zaubert. `scale`: Kraft des Stabs (Rang mal Aufladung); `foe`, `ally`: für Wesen, die zaubern; `healed(n)`: So viele Verletzte hat die Heilende Blüte wirklich geheilt.
 */
export function castSpell(caster, name, level = 1, scale = 1, { foe: enemy = e => foe(caster, e), ally: friend = e => ally(caster, e), healed } = {}) {
  const step = Math.max(1, Math.min(MOST, level)), { dimension } = caster;
  if (!cast[name]({ caster, dimension, level: step, scale, power: at3(POWER, step) * scale, enemy, friend, healed })) return false;
  sigil(dimension, up(caster.location, 0.03), 0.9 + 0.2 * step, 14, SPELLS[name].color);
  return true;
}

// ------------------------------------------------------------------------------------------- Feuerblitz und Phönix
/** Seine Gestalten (tools/kaw/spells.py): 0 Phönix, 1 Frostlanze, 2 Feuerblitz. */
const SHOT = "kingdomsatwar:spell_projectile", PHOENIX = 0, FIREBOLT = 2;
const flame = (dimension, at, n, spread, speed) => fx(dimension, "kingdomsatwar:boss_flame", at, n, spread, speed);
const scorch = (victim, damage, caster) => !fireproof(victim) && strike(victim, damage, caster, "magic");

function firebolt({ caster, dimension, level, enemy }, from, dir, damage) {
  const hit = (at, direct) => {
    flame(dimension, at, 14, 0.25, 0.05);
    fx(dimension, "SMOKE", at, 8, 0.15, 0.02);
    if (level < 3) return;
    // Stufe drei: Er zerbirst in einer Feuerwolke
    fx(dimension, "EXPLOSION", at);
    flame(dimension, at, 30, { x: 1, y: 0.6, z: 1 }, 0.06);
    snd(dimension, "GENERIC_EXPLODE", at, 0.9, 1.3);
    for (const e of near(dimension, at, 3, 3, e => e.id !== direct?.id && enemy(e))) {
      if (gap(e.location, at) > 3) continue;
      burn(e, 4);
      scorch(e, damage * 0.6, caster);
    }
  };
  shoot(SHOT, caster, from, { x: dir.x * 1.35, y: dir.y * 1.35, z: dir.z * 1.35 }, {
    life: 70, gravity: 0, inertia: 1, look: FIREBOLT, canHit: enemy,
    trail: at => (flame(dimension, up(at, 0.1), 1, 0.05, 0), Math.random() < 0.5 && fx(dimension, "SMOKE", up(at, 0.1))),
    strike(victim, shot, at) {
      burn(victim, 5);
      scorch(victim, damage, caster);
      hit(at, victim);
    },
    ground: at => hit(at),
  });
}

function phoenix({ caster, dimension, enemy }, from, dir, damage, goal) {
  const burst = (at, direct) => {
    pillar(dimension, up(at, -0.6), 1.5, 5, 16, 0xff8a2a);
    circle(dimension, up(at, -0.55), 3, 26, 0xff5a1a);
    fx(dimension, "EXPLOSION", at, 2, { x: 0.6, y: 0.3, z: 0.6 });
    flame(dimension, at, 50, { x: 1.4, y: 0.8, z: 1.4 }, 0.1);
    fx(dimension, "LAVA", at, 10, { x: 0.8, y: 0.3, z: 0.8 }, 0.1);
    snd(dimension, "GENERIC_EXPLODE", at, 1.6, 1.1);
    snd(dimension, "BLAZE_SHOOT", at, 1.4, 0.5);
    for (const e of near(dimension, at, 4, 4, enemy)) {
      const d = gap(body(e), at), own = e.id === direct?.id;
      if (d > 4 && !own) continue;
      const share = own ? 1 : Math.max(0.5, 1 - d / 4);
      scorch(e, damage * share, caster);
      burn(e, 4);
      away(e, at, 0.8 * share, 0.4 * share);
    }
  };
  const start = goal ? 0.72 : 0.9;                          // (wer ein Ziel hat, fliegt träge los)
  shoot(SHOT, caster, from, { x: dir.x * start, y: dir.y * start, z: dir.z * start }, {
    life: 130, gravity: 0, inertia: 1, look: PHOENIX, canHit: enemy,
    trail(at) {
      flame(dimension, at, 2, { x: 0.4, y: 0.25, z: 0.4 }, 0.02);
      if (Math.random() < 0.33) fx(dimension, "LAVA", at);
    },
    // Er sucht sein Ziel, erst träge, dann immer enger
    steer(shot, v, t) {
      if (!goal?.isValid) return undefined;
      const at = shot.location, to = body(goal), want = { x: to.x - at.x, y: to.y - at.y, z: to.z - at.z }, far = Math.hypot(want.x, want.y, want.z), now = Math.hypot(v.x, v.y, v.z) || 1;
      if (far < 1.3) {
        burst({ ...at }, goal);
        return false;
      }
      const k = t < 8 ? 0.05 : t < 24 ? 0.11 : 0.18, speed = 0.9 * (t < 12 ? 0.8 : 1 + Math.min(0.5, t * 0.01));
      const next = { x: v.x / now * (1 - k) + want.x / far * k, y: v.y / now * (1 - k) + want.y / far * k, z: v.z / now * (1 - k) + want.z / far * k }, long = Math.hypot(next.x, next.y, next.z) || 1;
      return { x: next.x / long * speed, y: next.y / long * speed, z: next.z / long * speed };
    },
    strike: (victim, shot, at) => burst(at, victim),
    ground: at => burst(at),
    end: at => burst(at),
  });
}

// ------------------------------------------------------------------------------------------- Was mit der Welt geschieht
/** Stehendes Wasser im Hauch gefriert für ein paar Sekunden: Darauf kann man gehen. */
function freezeWater(caster, dimension, from, look, range_) {
  const c = caster.location, reach = Math.ceil(range_ - 2), x0 = Math.floor(c.x), y0 = Math.floor(c.y), z0 = Math.floor(c.z);
  for (const at of blocksOf(dimension, { x: x0 - reach, y: y0 - 2, z: z0 - reach }, { x: x0 + reach, y: y0 + 1, z: z0 + reach }, ["minecraft:water"])) {
    const to = { x: at.x + 0.5 - from.x, y: at.y + 0.5 - from.y, z: at.z + 0.5 - from.z }, far = Math.hypot(to.x, to.y, to.z);
    if (far > range_ - 0.5 || (to.x * look.x + to.y * look.y + to.z * look.z) / (far || 1) < 0.7) continue;
    const block = dimension.getBlock(at);
    if (block?.permutation.getState("liquid_depth") !== 0 || !block.above()?.isAir) continue;
    placeForAWhile(dimension, at, "minecraft:frosted_ice", 60 + Math.floor(Math.random() * 60), undefined, "minecraft:water");
  }
}
/** Die Woge löscht Feuer in ihrem Weg. */
function putOutFire(dimension, from, look, reach) {
  const r = Math.ceil(reach - 1), x0 = Math.floor(from.x), y0 = Math.floor(from.y - 1.6), z0 = Math.floor(from.z);
  let hiss = 0;
  for (const at of blocksOf(dimension, { x: x0 - r, y: y0 - 1, z: z0 - r }, { x: x0 + r, y: y0 + 2, z: z0 + r }, ["minecraft:fire", "minecraft:soul_fire", "kingdomsatwar:wildfire"])) {
    const to = { x: at.x + 0.5 - from.x, y: at.y + 0.5 - from.y, z: at.z + 0.5 - from.z }, far = Math.hypot(to.x, to.y, to.z);
    if (far > reach || (to.x * look.x + to.y * look.y + to.z * look.z) / (far || 1) <= 0.5) continue;
    dimension.setBlockType(at, "minecraft:air");
    if (hiss++ < 4) {
      snd(dimension, "FIRE_EXTINGUISH", at, 0.5, roll(2.2, 0.6));
      fx(dimension, "LARGE_SMOKE", { x: at.x + 0.5, y: at.y + 0.4, z: at.z + 0.5 }, 4, 0.25, 0.01);
    }
  }
}
/** Alle Blöcke dieser Arten zwischen zwei Ecken – ein einziger Aufruf statt tausend. */
function blocksOf(dimension, a, b, types) {
  try {
    return [...dimension.getBlocks(new BlockVolume(a, b), { includeTypes: types }, true).getBlockLocationIterator()];
  } catch {
    return [];          // zum Teil nicht geladen
  }
}

const GREEN = ["short_grass", "short_grass", "short_grass", "fern", "dandelion", "poppy", "azure_bluet"];
/** Wie Knochenmehl: Eine Pflanze wächst zwei bis vier Stufen, auf Gras sprießen Halme und Blumen. */
function sprout(dimension, at) {
  let block;
  try {
    block = dimension.getBlock(at);
  } catch {
    return false;
  }
  if (!block || block.isAir) return false;
  let grown = false;
  if (block.typeId === "minecraft:grass_block") {
    for (const [x, z] of [[0, 0], [1, 0], [0, -1], [-1, 1]]) {
      const ground_ = block.offset({ x, y: 0, z }), above = ground_?.above();
      if (ground_?.typeId !== "minecraft:grass_block" || !above?.isAir || Math.random() < 0.4) continue;
      above.setType(`minecraft:${GREEN[Math.floor(Math.random() * GREEN.length)]}`);
      grown = true;
    }
  } else for (let i = 0; i < 2 + Math.floor(Math.random() * 3); i++) grown = growOne(block) || grown;
  if (grown) fx(dimension, "minecraft:crop_growth_emitter", { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 });
  return grown;
}
