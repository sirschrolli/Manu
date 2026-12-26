// Isolde, Erzmagierin des Frosts: Ein Panzer aus Eisklingen fängt ab, was sie trifft, und wächst nach; wer zuschlägt, erstarrt. Fast besiegt, hüllt sie sich
// in einen Kokon und heilt darin – wer ihn rechtzeitig zerschlägt, trifft sie schutzlos.
import { t as text } from "../../core/text.js";
import { cage } from "../../core/shapes.js";
import { soon } from "../../core/time.js";
import { flat, rand } from "../../core/vec.js";
import { AFFLICT, barOf, cool, defineBoss, fanOut, freeze, fx, give, middle, shoot, unit } from "../core/index.js";
import { mage, shatter } from "./common.js";
import { above, ahead, announce, anyone, CLIP, down, gather, lead, mark, plain, rank, TAU, tip, twice, victims, wide } from "./tools.js";

const PALE = 0xd8f4ff;
const WARD = 26, REGROW = 360;
const chill = (e, ticks = 60) => give(e, "slowness", ticks, 1);

/** Kristalle rings um einen Ort. */
function crystals(boss, at, size, ticks) {
  if (cage(boss.dimension, at, { size, ticks })) return;
  for (let i = 0; i < 5; i++) {
    const a = i * TAU / 5;
    fx.stand(boss.dimension, "crystal", { x: at.x + Math.cos(a) * 0.62 * size, y: at.y, z: at.z + Math.sin(a) * 0.62 * size }, { width: size * 1.5, height: size * (1.9 + (i % 2) * 0.5), ticks, rise: 0.12 });
  }
}
function splinters(boss, at, n = 40, speed = 5) {
  fx.burst(boss.dimension, "frost", at, { n, radius: 0.7, speed, lift: -6, size: 0.35, ticks: 18 });
  fx.burst(boss.dimension, "snow", at, { n: n * 0.7, radius: 1, speed: speed * 0.6, size: 0.24, ticks: 26 });
}

/** Festgefroren: Wer im Kreis blieb, kommt drei Sekunden nicht von der Stelle; dann zerspringt das Eis. */
function encase(boss, victim) {
  const at = { ...victim.location };
  boss.sound("GLASS_PLACE", 1.6, 0.6, at);
  boss.sound("PLAYER_HURT_FREEZE", 1.2, 0.8, at);
  crystals(boss, at, 1.15, 64);
  boss.during(64, i => {
    if (!boss.foes.is(victim)) return false;
    if (i % 5 === 0) {
      freeze(victim, 40);
      give(victim, "slowness", 8, 7);
      give(victim, "mining_fatigue", 8, 2);
    }
    const l = victim.location;
    if (Math.hypot(l.x - at.x, l.y - at.y, l.z - at.z) > 0.25) victim.teleport({ x: at.x, y: Math.min(l.y, at.y + 0.15), z: at.z }, { keepVelocity: false });
    if (i % 8 === 0) fx.burst(boss.dimension, "snow", middle(victim), { n: 5, radius: 0.7, speed: 0.4, size: 0.2 });
    return true;
  }, () => {
    boss.sound("GLASS_BREAK", 2, 0.7, at);
    splinters(boss, { ...at, y: at.y + 1 });
    if (boss.fighting && victim.isValid && flat(victim.location, at) < 2) boss.hit([victim], { damage: twice(boss, 7), afflict: e => AFFLICT.freeze(e, 3) });
  });
}

/** Die Frostwelle, mit der Kokon oder Eis zerspringt. */
function frostwave(boss, damage, radius, seconds) {
  boss.sound("GLASS_BREAK", 2.2, 0.5);
  boss.sound("AMETHYST_CLUSTER_BREAK", 2, 0.6);
  splinters(boss, boss.center, 80, 9);
  fx.wave(boss.dimension, boss.ground(boss.pos, 1, 5), 0.8, radius, 9, { color: PALE, sprite: "frost" });
  boss.hit(boss.around(boss.pos, radius, 3.5), { damage: twice(boss, damage), push: [0.8, 0.3], afflict: e => (seconds && AFFLICT.freeze(e, seconds), chill(e)) });
}
const cocoon = {
  ticks: 100, clip: CLIP.shield,
  tick(boss, t) {
    const { dimension, health } = boss;
    if (t === 0) {
      crystals(boss, boss.ground(boss.pos, 1, 5), 1.7, 100);
      boss.sound("GLASS_PLACE", 2, 0.6);
      boss.sound("AMETHYST_BLOCK_RESONATE", 2, 0.7);
      splinters(boss, boss.center, 50, 2);
      boss.announce("§b", text("boss.kingdomsatwar.mage.cocoon", boss.title));
      return;
    }
    if (t % 10 === 0) {
      boss.heal(health.effectiveMax * 0.015);
      fx.burst(dimension, "snow", boss.center, { n: 12, radius: 1, speed: 0.5 });
      boss.sound("AMETHYST_BLOCK_CHIME", 1.4, 1.2 + t * 0.006);
    }
    if (t % 20 === 0) for (const e of boss.around(boss.pos, 4, 3)) cool(e, 30, 40), chill(e, 30);
  },
  /** Das Eis fängt jeden Schlag ab, bis es genug hat. */
  hurt(boss, hit) {
    if ((boss.scene.left -= hit.amount) > 0) {
      soon(() => {
        if (!boss.valid) return;
        boss.sound("GLASS_HIT", 1.4, rand(0.8, 1.1));
        splinters(boss, boss.center, 14, 4);
      }, "Kokon");
      return 0;
    }
    soon(() => boss.valid && boss.scene && boss.endScene(), "Kokon");
    return 0;
  },
  end(boss, whole) {
    boss.armor(false);
    boss.data.regrow = REGROW;
    if (whole) {
      frostwave(boss, 6, 6, 2);
      boss.announce("§b", text("boss.kingdomsatwar.mage.cocoon_free"));
      return;
    }
    frostwave(boss, 4, 4, 0);
    shatter(boss, "boss.kingdomsatwar.mage.cocoon_broken");
  },
};

defineBoss("kingdomsatwar:ice_mage", mage("ice", {
  fury: ["sectors", "beams"], immune: /freez/, reach: 8,
  sign: (boss, target, ticks) => announce(boss, target, 8 * wide(boss), 0.8, ticks),
  /** Frosthauch: ein Kegel aus Reif; in der letzten Phase friert er fest. */
  spell(boss, target) {
    const { dimension } = boss, reach = 8 * wide(boss), { from, dir, foes } = ahead(boss, target, reach, 0.8);
    fx.spray(dimension, "snow", from, dir, { n: 40, speed: reach * 1.7, spread: reach * 0.42, size: 0.24, ticks: 14, drag: 0.8 });
    fx.spray(dimension, "frost", from, dir, { n: 20, speed: reach * 1.5, spread: reach * 0.36, size: 0.42, ticks: 13, drag: 0.8 });
    fx.spray(dimension, "cloud", from, dir, { n: 10, speed: reach * 1.3, spread: reach * 0.3, size: 0.9, ticks: 12, drag: 0.8, color: PALE });
    boss.hit(foes, { damage: plain(boss, 4 * rank(boss)), cause: "freezing", afflict(e) {
      freeze(e, 60 + 60 * boss.phase);
      give(e, "slowness", 60 + 40 * boss.phase, boss.phase >= 3 ? 3 : 2);
      if (boss.phase >= 3) give(e, "slowness", 30, 6), give(e, "mining_fatigue", 30, 2);
    } });
    boss.sound("POWDER_SNOW_BREAK", 1.2, 0.7);
    boss.sound("PLAYER_HURT_FREEZE", 0.6, 1.4);
  },
  strike: {
    name: "frost_lances", clip: CLIP.missiles, ticks: 28,
    tick(boss, target, t) {
      if (t === 2) boss.sound("AMETHYST_BLOCK_RESONATE", 1.8, 1.4);
      if (t < 14) return gather(boss, t, "snow");
      if (t !== 14) return;
      const from = tip(boss), m = middle(target), v = target.getVelocity(), d = unit({ x: m.x + v.x * 6 - from.x, y: m.y - from.y, z: m.z + v.z * 6 - from.z });
      for (const { at, dir } of boss.phase >= 3 ? fanOut(from, d, 7, 8) : fanOut(from, d, 5, 9)) shoot(boss, "ice_lance", at, dir, 1.45, 6);
      boss.sound("TRIDENT_THROW", 2, 1.3, from);
      boss.sound("GLASS_BREAK", 1.4, 1.8, from);
    },
  },
  trap: {
    name: "crystal_prison", ticks: 24,
    tick(boss, target, t) {
      if (t !== 2) return;
      boss.say("cast", 1.6, 1.05);
      for (const victim of victims(boss, target, boss.phase >= 3 ? 2 : 1)) {
        mark(boss, lead(boss, victim), 1.5, 18, at => {
          if (boss.foes.is(victim) && flat(victim.location, at) <= 1.7) return encase(boss, victim);
          splinters(boss, { ...at, y: at.y + 0.5 }, 24, 3);
          boss.sound("POWDER_SNOW_BREAK", 1.2, 1.2, at);
        });
      }
    },
  },
  ultimate: {
    ticks: 90,
    tick(boss, target, t) {
      const { dimension, arena } = boss;
      if (t === 12) {
        boss.sound("POWDER_SNOW_STEP", 2.5, 0.5, arena);
        boss.sound("ELYTRA_FLYING", 0.8, 1.6, arena);
      }
      if (t >= 10 && t % 6 === 0) {
        fx.ring(dimension, "snow", { ...arena, y: arena.y + 0.5 }, rand(3, 10), { n: 40, spin: 120, height: 4.5, up: -1.5, ticks: 22, size: 0.24 });
        fx.ring(dimension, "cloud", { ...arena, y: arena.y + 0.4 }, rand(4, 9), { n: 14, spin: 150, height: 3, ticks: 18, size: 0.8, color: PALE });
      }
      if (t >= 14 && t % 20 === 0) boss.hit(boss.around(arena, 12, 6), { damage: 2, afflict: e => AFFLICT.freeze(e, 2) });
      const e = t >= 16 && t <= 80 && t % 7 === 0 && anyone(boss);
      if (!e) return;
      const at = lead(boss, e, 6, 3), from = above(boss, at, 16);
      fx.circle(dimension, at, 1.8, 15, { color: boss.color });
      shoot(boss, "icicle", from, down(from, at), 1.1, 7);
    },
  },
  // Der Frostpanzer: fängt Schaden ab, zerbricht, wächst nach
  tick(boss) {
    const { data } = boss;
    if (!data.keep?.cocoon && boss.share < 0.25) {
      data.keep = { cocoon: true };
      boss.dirty = true;
      boss.dazed = 0;
      boss.armor(true);
      return boss.perform({ ...cocoon, left: barOf(boss) * 0.08 });
    }
    if (data.ward > 0) {
      if (boss.age % 10 === 0) fx.ring(boss.dimension, "frost", boss.center, 1.25, { n: Math.ceil(data.ward / (WARD * boss.power) * 6) * 2, spin: 130, height: 0.5, ticks: 12, size: 0.34 });
      return;
    }
    if (data.ward !== undefined && --data.regrow > 0) return;
    data.ward = WARD * boss.power;
    boss.armor(true);
    boss.sound("AMETHYST_BLOCK_RESONATE", 1.6, 1.6);
    boss.sound("GLASS_PLACE", 1.4, 1.2);
    splinters(boss, boss.center, 26, 1.5);
  },
  struck(boss, hit, damage) {
    const { data } = boss, { attacker } = hit;
    if (attacker && !hit.projectile) soon(() => attacker.isValid && AFFLICT.freeze(attacker, 2) && chill(attacker, 40), "Frostpanzer");
    if (!(data.ward > 0)) return damage;
    data.ward -= damage;
    const broken = data.ward <= 0, left = broken ? -data.ward : 0;
    if (broken) data.regrow = REGROW;
    soon(() => {
      if (!boss.valid) return;
      boss.sound(broken ? "GLASS_BREAK" : "GLASS_HIT", broken ? 1.8 : 1.2, broken ? 0.8 : rand(1.4, 1.7));
      splinters(boss, boss.center, broken ? 40 : 10, broken ? 6 : 3);
      if (broken) boss.armor(false);
    }, "Frostpanzer");
    return left;
  },
  onReset(boss) {
    boss.data.keep = boss.data.ward = undefined;
  },
}));
