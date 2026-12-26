// Die besonderen Künste der Monster (Java: entity/combat/moves/SpecialMoves): Schreie, Kreise, Risse, Atem und die Kniffe der Kriecher.
import { system } from "@minecraft/server";
import { MEMBERS, MOVES } from "../../data/combat.js";
import { DELAY as LAG } from "../../boss/core/fx.js";
import { over } from "../../core/body.js";
import { effect } from "../../core/combat.js";
import { later } from "../../core/time.js";
import { dist, facing, flat, norm, rand, sub, yawTo } from "../../core/vec.js";
import { arts } from "../fight.js";
import { isEnemy, remember, sees } from "../foes.js";
import { bolt, CALL, cloud, crack, dust, ground, groundDust, groundOr, javaName, shock, slash, snd, sparks, spike, voice, warnRing } from "../fx.js";
import { chill } from "../frost.js";
import { fling, halfWidth, leap, middle, propel } from "../strike.js";
import { zone } from "../zones.js";
import { mouth, teleport } from "./ranged.js";

// ------------------------------------------------------------------------------------------- Kriecher: die Lunte
/** Zündet den Kriecher oder löscht ihn wieder (mit seinen eigenen Ereignissen, darum bläht er sich auch so auf). */
export function swell(f, on) {
  if (!f.mob.isValid || f.mob.typeId !== "minecraft:creeper" || !!f.lit === on) return;
  [f.lit, f.litAt] = [on, system.currentTick];
  f.mob.triggerEvent(on ? "minecraft:start_exploding" : "minecraft:stop_exploding");
}

/** Ruft der Schrei andere? Artgenossen im Umkreis. */
const allies = f => f.dimension.getEntities({ location: f.mob.location, maxDistance: MOVES.ROAR.num.RANGE }).filter(m => m.id !== f.id && MEMBERS[m.typeId] === f.familyName && isEnemy(m) && Math.abs(m.location.y - f.mob.location.y) < 7);
const ROARS = { husk: ["mob.husk.ambient", 0.5], drowned: ["mob.drowned.say", 0.5], zombified_piglin: ["mob.zombiepig.zpigangry", 0.5], vindicator: ["mob.vindicator.celebrate", 0.8], ravager: ["mob.ravager.roar", 1],
  piglin: ["mob.piglin.angry", 0.8], piglin_brute: ["mob.piglin_brute.angry", 0.8], hoglin: ["mob.hoglin.angry", 0.8], zoglin: ["mob.zoglin.angry", 0.8], zombie: ["mob.zombie.say", 0.5], zombie_villager: ["mob.zombie_villager.say", 0.5],
  bandit: ["kingdomsatwar:entity.bandit.ambient", 0.95], bandit_archer: ["kingdomsatwar:entity.bandit.ambient", 0.95], pirate: ["kingdomsatwar:entity.bandit.ambient", 0.9] };

/** Alle in einem Kreis am Boden, die nicht darüber oder darunter sind. */
const circle = (f, at, radius, up = 3) => f.victims(at, radius + 1).filter(v => flat(v.location, at) <= radius + halfWidth(v) && v.location.y - at.y < up && v.location.y - at.y > -1.5);

arts({
  // Kampfschrei: Artgenossen ringsum werden schneller und stärker und stürzen sich auf dasselbe Ziel
  ROAR: {
    ready: f => f.style.temper === "ANFUEHRER" || allies(f).length > 0,
    begin(f) {
      const call = ROARS[javaName(f.mob)];
      if (call) snd(f.mob, call[0], 2.2, call[1]);
      else voice(f.mob, 2.2, 0.8);
    },
    warn: (f, t) => t % 3 === 0 && dust(f.dimension, f.mob.getHeadLocation(), f.color, { count: 4, wide: 0.3, high: 0.2, size: 1.2 }),
    act(f) {
      const { resistance, speed, strength } = f.art.effects;
      shock(f.dimension, f.mob.location, f.color, { radius: 0.6, growth: 0.55, ticks: 18, high: CALL });
      dust(f.dimension, middle(f.mob), f.color, { count: 24, wide: 0.6, high: 0.4, speed: 1.6, size: 1.5 });
      effect(f.mob, "resistance", ...resistance);
      for (const ally of allies(f)) {
        effect(ally, "speed", ...speed);
        effect(ally, "strength", ...strength);
        if (f.target?.isValid) remember(ally, f.target);
        dust(f.dimension, middle(ally), f.color, { count: 8, wide: 0.3, high: 0.4 });
        dust(f.dimension, middle(ally, 1.15), 0xd01010, { count: 3, wide: 0.25, size: 1.3 });
      }
      return false;
    },
  },

  // Finte: zischt, bläht sich auf – und weicht dann doch zurück
  FEINT: {
    act(f, t) {
      const { mob } = f, { SWELL } = f.art.num;
      if (t === 0) {
        swell(f, true);
        snd(mob, "random.fuse", 1, 0.5);
      }
      if (t === SWELL) {
        swell(f, false);
        snd(mob, "random.fizz", 0.5, 1.8);
        dust(f.dimension, middle(mob), 0xd8d8d0, { count: 8, wide: 0.3, high: 0.3, speed: 0.6 });
      }
      if (t > SWELL && f.target?.isValid && mob.isOnGround) {
        const away = norm({ ...sub(mob.location, f.target.location), y: 0 });
        propel(mob, away.x * 0.22, 0, away.z * 0.22);
      }
      return t < SWELL + 12;
    },
    end: f => swell(f, false),
  },

  // Sprungzünder: springt das Ziel mit brennender Lunte an
  FUSE_LEAP: {
    warn: (f, t) => t % 3 === 0 && groundDust(f.dimension, f.mob.location, 6, 0.3, 0.8),
    act(f, t) {
      const { mob } = f;
      if (t === 0) {
        f.leapTo(Math.min(1.15, leap(Math.max(0.5, flat(mob.location, f.target.location) - 1), 12, mob.isOnGround)), 0.48);
        swell(f, true);
        snd(mob, "random.fuse", 1, 1);
        groundDust(f.dimension, mob.location, 12, 0.4, 1.6);
        return true;
      }
      return !(mob.isOnGround && t > 3) && t < 24;
    },
    end: f => f.distance > 3.2 && swell(f, false),
  },

  // Sporenstoß: übel und langsam
  SPORES: {
    begin(f) {
      swell(f, true);
      snd(f.mob, "mob.puffer_fish.flop", 1, 0.6);
    },
    warn(f, t) {
      if (t === 8) swell(f, false);
      if (t % 2 === 0) dust(f.dimension, middle(f.mob, 1.05), 0x8fd04f, { count: 3, wide: 0.25 });
    },
    act(f) {
      const { mob } = f, { RANGE } = f.art.num, way = f.forward, from = middle(mob, 0.6);
      swell(f, false);
      for (let s = 0.8; s <= RANGE; s += 0.9) {
        const wide = 0.25 + s * 0.3;
        dust(f.dimension, { x: from.x + way.x * s, y: from.y, z: from.z + way.z * s }, s % 1.8 < 0.9 ? 0x8fd04f : 0xb9e07a, { count: 9, wide, high: wide * 0.6, speed: 0.5, size: 1.6, life: 1.6 });
      }
      snd(mob, "mob.puffer_fish.death", 1.2, 0.7);
      for (const victim of f.victims(mob.location, RANGE + 0.5)) {
        if (flat(victim.location, mob.location) > RANGE + 0.5 || !f.inFront(victim, 50) || Math.abs(victim.location.y - mob.location.y) > 2.5) continue;
        effect(victim, "nausea", ...f.art.effects.nausea);
        effect(victim, "slowness", ...f.art.effects.slowness);
        f.strike(victim);
      }
      return false;
    },
    end: f => swell(f, false),
  },

  // Rankenzug: eine Ranke schnellt hervor und zieht das Ziel heran
  VINE: {
    begin: f => snd(f.mob, "place.cave_vines", 1.2, 0.6),
    warn(f, t) {
      if (t % 2) return;
      const from = middle(f.mob), to = middle(f.target, 0.4), far = dist(from, to) * Math.min(1, (t + 1) / (f.windup - 3)), way = norm(sub(to, from));
      for (let s = 0.5; s < far; s += 0.6) dust(f.dimension, { x: from.x + way.x * s, y: from.y + way.y * s + Math.sin(s * 2.2 + t * 0.6) * 0.12, z: from.z + way.z * s }, 0x3f8f2f, { life: 0.5 });
      if (t % 4 === 0) snd(f.mob, "place.vines", 0.6, 0.8);
    },
    act(f) {
      const { mob, target } = f;
      if (f.distance > 11 || !sees(mob, target)) return false;
      const pull = norm({ ...sub(mob.location, target.location), y: 0 }), speed = Math.min(1.9, 0.17 * flat(mob.location, target.location) + 0.3);
      fling(target, pull.x * speed, 0.34, pull.z * speed);
      const from = middle(mob), to = middle(target, 0.4), way = norm(sub(to, from));
      for (let s = 0.4; s < dist(from, to); s += 0.5) dust(f.dimension, { x: from.x + way.x * s, y: from.y + way.y * s, z: from.z + way.z * s }, 0x6fbf3f, { life: 0.7 });
      snd(mob, "entity.fishing_bobber.throw", 1.2, 0.6);
      swell(f, true);
      snd(mob, "random.fuse", 1, 1);
      return false;
    },
  },

  // Fluchkreis: Wer nicht hinaustritt, wird langsam und schwach
  CURSE: {
    begin: f => snd(f.mob, "mob.witch.ambient", 1, 0.7),
    act(f, t) {
      const { RADIUS, DELAY } = f.art.num;
      if (t === 0) {
        f.a = groundOr(f.dimension, f.target.location);
        warnRing(f.dimension, f.a, RADIUS, DELAY + 1, f.color);
        snd(f.mob, "mob.evocation_illager.prepare_wololo", 0.8, 1.4);
      }
      if (t % 4 === 0) sparks(f.dimension, { ...f.a, y: f.a.y + 0.2 }, 0xb070e0, { count: 4, wide: RADIUS * 0.6, rise: 1.2 });
      if (t < DELAY) return true;
      for (const victim of circle(f, f.a, RADIUS)) {
        effect(victim, "slowness", ...f.art.effects.slowness);
        effect(victim, "weakness", ...f.art.effects.weakness);
        f.burn(victim, 3, { cause: "magic" });
      }
      sparks(f.dimension, { ...f.a, y: f.a.y + 0.4 }, f.color, { count: 40, wide: RADIUS * 0.6, high: 0.4, speed: 1, rise: 2, size: 1.4 });
      snd(f.mob, "mob.evocation_illager.cast_spell", 1, 1.2);
      return false;
    },
  },

  // Hinterhalt: Funken verraten den Ort – dann steht er hinter dem Ziel und schlägt zu
  AMBUSH: {
    ready: f => !f.mob.isInWater,
    begin: f => (f.familyName === "SCHATTENPIRSCHER" ? snd(f.mob, "mob.evocation_illager.prepare_wololo", 0.6, 0.6) : snd(f.mob, "mob.endermen.stare", 0.5, 1.4)),
    warn(f, t) {
      const color = f.familyName === "SCHATTENPIRSCHER" ? 0x1c1428 : f.color;
      if (t < f.windup - 6) {
        const back = facing(f.target.getRotation().y), at = f.target.location;
        f.a = { x: at.x - back.x * 2.2, y: at.y, z: at.z - back.z * 2.2 };
      }
      if (t % 2 === 0) {
        (f.familyName === "SCHATTENPIRSCHER" ? dust : sparks)(f.dimension, { ...f.a, y: f.a.y + 1.2 }, color, { count: 3 + t, wide: 0.3, high: 0.8, speed: 0.3, size: 1.3 });
        dust(f.dimension, middle(f.mob), color, { count: 3, wide: 0.3, high: 0.8 });
      }
    },
    act(f, t) {
      const { mob, target } = f;
      if (!target?.isValid) return false;
      const color = f.familyName === "SCHATTENPIRSCHER" ? 0x1c1428 : f.color;
      if (t === 0) {
        const old = middle(mob);
        if (!teleport(mob, f.a)) return false;
        dust(f.dimension, old, color, { count: 30, wide: 0.3, high: 0.9, speed: 0.8, size: 1.6 });
        sparks(f.dimension, middle(mob), color, { count: 24, wide: 0.3, high: 0.9, speed: 0.8, size: 1.3 });
        snd(mob, "mob.endermen.portal", 1, 0.8);
        f.yaw = yawTo(mob.location, target.location);
        mob.setRotation({ x: 0, y: f.yaw });
      }
      if (t === 4 && f.distance <= 3.4) {
        f.strike(target);
        slash(f.dimension, middle(target, 0.6), 0xe0c0ff, 0.9);
      }
      return t < 5;
    },
  },

  // Fangkreis: Fangzähne brechen rings um das Ziel aus dem Boden
  FANGS: {
    begin(f) {
      snd(f.mob, "mob.evocation_illager.prepare_attack", 1, 0.9);
      f.a = groundOr(f.dimension, f.target.location);
    },
    warn(f, t) {
      if (t < 10) f.a = groundOr(f.dimension, f.target.location);
      if (t === 10) warnRing(f.dimension, f.a, f.art.num.RADIUS, f.windup - 9, 0x8a5ae0);
      if (t % 3 === 0) sparks(f.dimension, middle(f.mob, 1), 0x8a5ae0, { count: 4, wide: 0.4, high: 0.2, rise: 1 });
    },
    act(f, t) {
      const c = f.a, r = f.art.num.RADIUS;
      const row = (count, far, turn) => {
        for (let i = 0; i < count; i++) {
          const a = Math.PI * 2 * (i + turn) / count;
          fang(f, { x: c.x + Math.cos(a) * far, y: c.y, z: c.z + Math.sin(a) * far });
        }
      };
      if (t === 0) {
        fang(f, c);
        snd(f.mob, "mob.evocation_illager.cast_spell", 1, 1);
      } else if (t === 2) row(6, r * 0.5, 0);
      else if (t === 4) row(10, r, 0.5);
      return t < 4;
    },
  },

  // Feuerring: breitet sich am Boden aus – darüber springen
  FIRE_RING: {
    ready: f => !!ground(f.dimension, f.mob.location, 7),
    begin: f => snd(f.mob, "mob.blaze.breathe", 2, 0.6),
    warn(f, t) {
      const at = f.mob.location;
      for (let i = 0; i < 2; i++) sparks(f.dimension, { x: at.x + Math.cos(t * 0.9 + i * 3.14) * 1.1, y: at.y + 0.4 + t * 0.03, z: at.z + Math.sin(t * 0.9 + i * 3.14) * 1.1 }, 0xff9a2a, { count: 2, wide: 0.05, size: 1.5 });
    },
    act(f, t) {
      const { LIFE, START, GROWTH } = f.art.num;
      if (t === 0) {
        f.a = ground(f.dimension, f.mob.location, 7);
        if (!f.a) return false;
        shock(f.dimension, f.a, 0xff7a1a, { radius: START, growth: GROWTH, ticks: LIFE });
        snd(f.mob, "item.firecharge.use", 1.4, 0.6);
      }
      const r = START + GROWTH * t, seen = r - GROWTH * LAG;                   // (er trifft, wenn man ihn bei sich sieht)
      if (t % 2 === 0 && t < LIFE) {
        const n = Math.min(16, 6 + Math.floor(r * 1.4)), turn = Math.random() * 6;
        for (let i = 0; i < n; i++) sparks(f.dimension, { x: f.a.x + Math.cos(turn + i / n * 6.283) * r, y: f.a.y + 0.2, z: f.a.z + Math.sin(turn + i / n * 6.283) * r }, 0xff9a2a, { count: 2, wide: 0.15, high: 0.15, rise: 2, size: 1.7, life: 0.5 });
      }
      if (t >= LAG) for (const victim of f.victims(f.a, seen + 1)) {
        const off = Math.abs(flat(victim.location, f.a) - seen), up = victim.location.y - f.a.y;
        if (off > 0.3 + halfWidth(victim) || over(victim, f.a.y, 0.55) || up < -1.5 || f.hit.has(victim.id)) continue;
        f.hit.add(victim.id);
        f.burn(victim, 4);
        victim.setOnFire(3, true);
      }
      return t < LIFE + LAG;
    },
  },

  // Flammensäule: erst ein Glutkreis, dann schießt sie empor
  PILLAR: {
    begin: f => snd(f.mob, "mob.blaze.breathe", 1, 0.6),
    act(f, t) {
      const { RADIUS, DELAY } = f.art.num;
      if (t === 0) {
        f.a = groundOr(f.dimension, f.target.location);
        warnRing(f.dimension, f.a, RADIUS, DELAY + 1, 0xff7a1a);
      }
      if (t % 4 === 0 && t < DELAY) sparks(f.dimension, { ...f.a, y: f.a.y + 0.1 }, 0xff9a2a, { count: 6, wide: RADIUS * 0.7, rise: 2, size: 1.4 });
      if (t < DELAY) return true;
      for (let y = 0; y < 5; y++) sparks(f.dimension, { ...f.a, y: f.a.y + 0.5 + y }, y > 2 ? 0xffd05a : 0xff8a2a, { count: 22, wide: RADIUS * (0.75 - y * 0.08), high: 0.5, rise: 5, speed: 0.6, size: 2.6, life: 1 });
      shock(f.dimension, f.a, 0xff7a1a, { radius: 0.4, growth: 0.25, ticks: 9, high: 0 });
      for (const victim of circle(f, f.a, RADIUS, 5)) {
        f.burn(victim, 5);
        victim.setOnFire(4, true);
        fling(victim, 0, 0.45, 0);
      }
      snd({ dimension: f.dimension, location: f.a }, "item.firecharge.use", 1.6, 0.7);
      snd(f.mob, "mob.blaze.shoot", 1.2, 0.6);
      return false;
    },
  },

  // Schreckensschrei: schwach und langsam
  SCREECH: {
    begin: f => snd(f.mob, "mob.phantom.idle", 2.5, 0.5),
    warn: (f, t) => t % 2 === 0 && dust(f.dimension, f.mob.location, 0x6a5acd, { count: 4, wide: 0.6, high: 0.3, size: 1.2 }),
    act(f) {
      const { RANGE } = f.art.num;
      for (let i = 0; i < 3; i++) shock(f.dimension, { ...f.mob.location, y: f.mob.location.y + 0.3 - i * 0.3 }, 0x8a7aff, { radius: 0.5, growth: 0.45 + i * 0.12, ticks: 14, high: 0 });
      for (const victim of f.victims(f.mob.location, RANGE)) {
        if (dist(victim.location, f.mob.location) > RANGE) continue;
        for (const [id, value] of Object.entries(f.art.effects)) effect(victim, id, ...value);
        shock(f.dimension, victim.location, 0x6a5acd, { radius: 0.4, growth: 0.25, ticks: 14, high: CALL });
      }
      snd(f.mob, "mob.phantom.swoop", 2, 0.5);
      return false;
    },
  },

  // Rauchschwall: eine Rauchwolke, die blendet
  SMOKE: {
    begin: f => snd(f.mob, "mob.ghast.charge", 2.5, 0.6),
    warn: (f, t) => t % 3 === 0 && dust(f.dimension, mouth(f), 0x3c3c3c, { count: 5, wide: 0.7, high: 0.4, size: 3.4 }),
    act(f, t) {
      const { RADIUS } = f.art.num;
      if (t === 0) {
        f.a = groundOr(f.dimension, f.target.location);
        f.b = mouth(f);
        warnRing(f.dimension, f.a, RADIUS, 12, 0x6a6a6a, false);
        snd(f.mob, "mob.ghast.fireball", 2, 0.5);
      }
      for (let i = 0; i < 3; i++) {
        const s = (t + i / 3) / 7;
        dust(f.dimension, { x: f.b.x + (f.a.x - f.b.x) * s, y: f.b.y + (f.a.y + 1 - f.b.y) * s, z: f.b.z + (f.a.z - f.b.z) * s }, 0x3c3c3c, { count: 6, wide: 0.4, high: 0.4, size: 3.2, life: 0.9 });
      }
      if (t < 6) return true;
      snd({ dimension: f.dimension, location: f.a }, "random.fizz", 1.2, 0.5);
      cloud(f.dimension, f.a, RADIUS, 90, 0x3a3a3a, 1.4);
      const { blindness } = f.art.effects;
      zone(f.mob, f.a, {
        radius: RADIUS, ticks: 90,
        show: (z, tick) => tick % 5 === 0 && dust(z.dimension, { ...z.at, y: z.at.y + 0.8 }, 0x4a4a4a, { count: 10, wide: RADIUS * 0.65, high: 0.5, size: 4, life: 1.6, rise: 0.3 }),
        touch: victim => effect(victim, "blindness", ...blindness),
      });
      return false;
    },
  },

  // Erdstoß: ein Riss läuft über den Boden auf das Ziel zu, Felsspitzen brechen hervor
  QUAKE: {
    begin(f) {
      voice(f.mob);
      if (!f.family.own) snd(f.mob, "mob.ravager.bite", 0.5, 0.7);
    },
    warn(f, t) {
      const glow = quakeColor(f);
      if (t % 2 === 0) dust(f.dimension, middle(f.mob, 1.1), f.color, { count: 2, wide: 0.3 });
      if (t !== f.windup - f.art.num.LOCK) return;
      const way = f.forward;
      f.a = f.beside(0, 0.5, 0);
      f.b = way;
      f.d = Math.min(f.art.num.MAX_LENGTH, flat(f.mob.location, f.target.location) + 2.5);
      for (let s = 0.4; s <= f.d; s += 1.1) crack(f.dimension, groundOr(f.dimension, { x: f.a.x + way.x * s, y: f.a.y, z: f.a.z + way.z * s }), glow, 0.75, f.art.num.LOCK + s * 1.5 + 14);
    },
    act(f, t) {
      const { STEP, HALF_WIDTH } = f.art.num, glow = quakeColor(f), crystal = f.familyName === "SPLITTERWAECHTER";
      if (!f.b) return false;
      if (t === 0) {
        groundDust(f.dimension, f.mob.location, 30, 0.6, 2.4);
        shock(f.dimension, f.mob.location, glow, { radius: 0.5, growth: 0.25, ticks: 8 });
        snd(f.mob, "mace.heavy_smash_ground", 1, 0.6);
      }
      if (t % 2) return true;
      const k = t / 2, along = 0.4 + k * STEP;
      if (along > f.d) return false;
      const g = ground(f.dimension, { x: f.a.x + f.b.x * along, y: f.a.y, z: f.a.z + f.b.z * along }, 3);
      if (!g) return false;
      const size = rand(0.75, 1.05), side = rand(-0.4, 0.4);
      spike(f.dimension, g, size, crystal ? 0xc08aff : 0xb0a390, crystal);
      spike(f.dimension, { x: g.x - f.b.z * side, y: g.y, z: g.z + f.b.x * side }, size * 0.6, crystal ? 0xd8b0ff : 0x958877, crystal);
      groundDust(f.dimension, g, 14, 0.35, 2);
      if (k % 2 === 0) snd({ dimension: f.dimension, location: g }, "land.pointed_dripstone", 1, rand(0.6, 0.8));
      for (const victim of circle(f, g, HALF_WIDTH, 1.6)) {
        if (f.hit.has(victim.id)) continue;
        f.hit.add(victim.id);
        if (f.strike(victim)) fling(victim, 0, 0.62, 0);
      }
      return true;
    },
  },

  // Frostatem: eisige Luft in einem Kegel – wer darin steht, erstarrt langsam
  FROST_BREATH: {
    begin(f) {
      voice(f.mob);
      snd(f.mob, "step.powder_snow", 1, 0.6);
    },
    warn(f, t) {
      if (t % 2 === 0) sparks(f.dimension, mouth(f), 0xe6f6ff, { count: 4, wide: 0.15, high: 0.12 });
    },
    act(f, t) {
      const { RANGE, ANGLE, BREATH } = f.art.num, from = mouth(f), goal = f.target?.isValid ? norm(sub(middle(f.target, 0.55), from)) : f.b;
      if (t === 0) {
        f.b = goal ?? f.forward;
        snd(f.mob, "breeze_wind_charge.burst", 0.8, 0.5);
      } else if (goal) f.b = norm({ x: f.b.x + (goal.x - f.b.x) * 0.1, y: f.b.y + (goal.y - f.b.y) * 0.1, z: f.b.z + (goal.z - f.b.z) * 0.1 });
      const way = f.b, tan = Math.tan(ANGLE * Math.PI / 180);
      for (let s = 0.8 + (t % 2) * 0.6; s <= RANGE; s += 1.2) {
        const wide = 0.12 + s * tan * 0.6;
        sparks(f.dimension, { x: from.x + way.x * s, y: from.y + way.y * s, z: from.z + way.z * s }, t % 2 ? 0xffffff : 0xcdeaff, { count: 5, wide, high: wide * 0.8, size: 1.3, life: 0.5, rise: -0.6 });
      }
      if (t % 3 === 0) snd(f.mob, "dig.powder_snow", 0.6, 1.4);
      if (t % 4 === 1) {
        for (const victim of f.victims(f.mob.location, RANGE + 1)) {
          const to = sub(middle(victim, 0.55), from), far = Math.hypot(to.x, to.y, to.z), half = halfWidth(victim);
          if (far > RANGE + half) continue;
          const angle = Math.acos(Math.min(1, Math.max(-1, (to.x * way.x + to.y * way.y + to.z * way.z) / (far || 1)))) * 180 / Math.PI;
          if (far > 0.6 && angle > ANGLE + Math.atan2(half, Math.max(0.5, far)) * 180 / Math.PI) continue;
          effect(victim, "slowness", ...f.art.effects.slowness);
          chill(victim, 45, 40);
          f.burn(victim, 2);
          sparks(f.dimension, middle(victim, 0.6), 0xe6f6ff, { count: 6, wide: 0.3, high: 0.4 });
        }
      }
      return t < BREATH;
    },
  },

  // Blitzschlag: ein knisternder Kreis folgt dem Ziel, dann fährt ein Blitz herab
  LIGHTNING: {
    begin: f => snd(f.mob, "mob.evocation_illager.prepare_attack", 0.9, 1.6),
    warn: f => sparks(f.dimension, middle(f.mob, 1.1), 0xffe45a, { count: 3, wide: 0.3, high: 0.2, speed: 1, life: 0.4 }),
    act(f, t) {
      const { DELAY, FOLLOW, CREEP, RADIUS, DAMAGE } = f.art.num;
      if (t === 0) {
        f.a = groundOr(f.dimension, f.target.location);
        snd(f.mob, "beacon.power", 0.6, 1.8);
      } else if (t < FOLLOW && f.target?.isValid) {
        const goal = groundOr(f.dimension, f.target.location), far = dist(goal, f.a);
        if (far > 0.001) {
          const share = Math.min(1, CREEP / far);
          f.a = { x: f.a.x + (goal.x - f.a.x) * share, y: f.a.y + (goal.y - f.a.y) * share, z: f.a.z + (goal.z - f.a.z) * share };
        }
      }
      // Solange der Kreis wandert, wird er alle paar Ticks neu gezeichnet; dann steht er fest und füllt sich
      if (t < FOLLOW && t % 3 === 0) warnRing(f.dimension, f.a, RADIUS, 5, 0xffe45a, false);
      if (t === FOLLOW) {
        warnRing(f.dimension, f.a, RADIUS, DELAY - FOLLOW + 1, 0xffe45a);
        snd({ dimension: f.dimension, location: f.a }, "beacon.power", 0.7, 2);
      }
      if (t % 3 === 0) {
        for (let i = 0; i < 3; i++) {
          const a = t * 0.35 + i * 2.094;
          sparks(f.dimension, { x: f.a.x + Math.cos(a) * RADIUS, y: f.a.y + 0.15, z: f.a.z + Math.sin(a) * RADIUS }, 0xfff2a0, { count: 2, wide: 0.1, high: 0.1, speed: 1.2, life: 0.4 });
        }
      }
      if (t < DELAY) return true;
      const here = { dimension: f.dimension, location: f.a };
      bolt(f.dimension, f.a, 14);
      bolt(f.dimension, { x: f.a.x + 0.3, y: f.a.y, z: f.a.z - 0.2 }, 11, 0xffe45a);
      shock(f.dimension, f.a, 0xffe45a, { radius: 0.4, growth: 0.22, ticks: 8 });
      sparks(f.dimension, { ...f.a, y: f.a.y + 0.6 }, 0xfff6c8, { count: 36, wide: 0.5, high: 0.5, speed: 4, rise: -4, size: 1.2 });
      groundDust(f.dimension, f.a, 16, 0.5, 2);
      for (const victim of circle(f, f.a, RADIUS)) {
        f.burn(victim, DAMAGE, { cause: "magic" });
        effect(victim, "slowness", ...f.art.effects.slowness);
        sparks(f.dimension, middle(victim), 0xfff6c8, { count: 14, wide: 0.3, high: 0.6, speed: 1.5, life: 0.6 });
      }
      snd(here, "ambient.weather.lightning.impact", 1.2, 1);
      snd(here, "ambient.weather.thunder", 0.5, 1.35);
      return false;
    },
  },
});

const quakeColor = f => (f.familyName === "SPLITTERWAECHTER" ? 0xc08aff : 0xff8a3a);

/** Fangzähne -> Beschwörer: Es sind die von Minecraft; wie hart sie zubeißen, steht in hardness.js. */
const fangs = new Map();
function fang(f, at) {
  const g = groundOr(f.dimension, at);
  try {
    f.dimension.runCommand(`summon evocation_fang ${g.x.toFixed(2)} ${g.y.toFixed(2)} ${g.z.toFixed(2)}`);
    const [born] = f.dimension.getEntities({ type: "minecraft:evocation_fang", location: g, maxDistance: 1, closest: 1 });
    if (!born) return;
    fangs.set(born.id, f.mob);
    later(60, () => fangs.delete(born.id), "Fangzähne");
  } catch {
    // nicht geladen
  }
}
/** Wem dieser Fangzahn gehört (die gewöhnlichen der Beschwörer kennt niemand). */
export const fangOwner = id => fangs.get(id);
