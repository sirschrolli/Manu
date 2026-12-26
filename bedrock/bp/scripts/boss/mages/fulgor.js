// Fulgor, Erzmagier der Stürme: Er blinzelt doppelt so oft wie die anderen, und wer ihn mit der Klinge trifft, bekommt einen Schlag zurück.
import { soon } from "../../core/time.js";
import { dist, rand } from "../../core/vec.js";
import { AFFLICT, clear, defineBoss, foreseen, fx, middle, unit, wallAt } from "../core/index.js";
import { mage } from "./common.js";
import { orb } from "./missiles.js";
import { anyone, CLIP, down, eyes, follow, gather, lead, mark, nearest, plain, rank, TAU, tip, twice, victims } from "./tools.js";

const YELLOW = 0xfff06a;
const stun = e => AFFLICT.stun(e, 1);
const bolt = (boss, from, to, size = 0.3) => fx.arc(boss.dimension, from, to, { color: YELLOW, size, ticks: 6 });
const sparks = (boss, at, n = 10) => fx.burst(boss.dimension, "spark", at, { n, radius: 0.4, speed: 4, size: 0.3, ticks: 9 });

defineBoss("kingdomsatwar:lightning_mage", mage("lightning", {
  fury: ["beams", "rain"], immune: /lightning/, blinkRest: 60,
  sign: (boss, target, ticks) => follow(boss, target, ticks, n => fx.circle(boss.dimension, boss.ground(foreseen(target), 1.5, 8), 3, n, { color: boss.color, fill: false })),
  /** Ein Blitz auf das Ziel und von dort (ab der zweiten Phase) weiter. Weglaufen hilft nicht, nur eine Wand: Dann schlägt er dort ein. */
  spell(boss, target) {
    const eye = eyes(boss), d = unit(down(eye, middle(target))), wall = clear(boss.dimension, eye, middle(target)) ? undefined : wallAt(boss.dimension, eye, d, 60), power = rank(boss);
    const at = wall === undefined ? boss.ground(target.location, 1.5, 8) : { x: eye.x + d.x * wall, y: eye.y + d.y * wall, z: eye.z + d.z * wall };
    fx.bolt(boss.dimension, at);
    bolt(boss, tip(boss), { ...at, y: at.y + 0.4 });
    boss.sound("LIGHTNING_BOLT_THUNDER", 6, 1, at);
    boss.hit(boss.around(at, 3, 4), { damage: plain(boss, 5), afflict: e => AFFLICT.burn(e, 5) });
    let from = { ...at, y: at.y + 1 };
    for (const e of boss.phase < 2 ? [] : nearest(boss.around(at, boss.phase >= 3 ? 7 : 5, 5).filter(e => wall !== undefined || e.id !== target.id), at).slice(0, boss.phase >= 3 ? 4 : 2)) {
      const to = middle(e);
      bolt(boss, from, to, 0.22);
      boss.hit([e], { damage: plain(boss, 5 * power), afflict: stun });
      from = to;
    }
  },
  strike: {
    name: "ball_lightning", ticks: 40,
    tick(boss, target, t) {
      if (t === 2) boss.sound("BEACON_ACTIVATE", 1.6, 1.8);
      if (t !== 8) return;
      const count = boss.phase >= 3 ? 5 : 3, targets = victims(boss, target, count);
      for (let i = 0; i < count; i++) orb(boss, targets[i % targets.length], i * TAU / count, 26 + i * 4, 0.62, 5.5);
      boss.sound("LIGHTNING_BOLT_THUNDER", 1.2, 1.7);
    },
  },
  trap: {
    name: "arc_beam", ticks: 58,
    tick(boss, target, t) {
      if (t === 0) boss.sound("BEACON_POWER_SELECT", 1.8, 1.6);
      const from = tip(boss), to = middle(target), free = dist(from, to) <= 22 && clear(boss.dimension, from, to);
      if (t < 8) {
        if (free && t % 3 === 1) fx.beam(boss.dimension, from, to, { wide: 0.04, ticks: 4, color: YELLOW, alpha: 0.75 });         // Faden: Dich meint er
        return gather(boss, t, "spark");
      }
      if (!free) return;                                                             // eine Säule dazwischen hält ihn auf
      const next = boss.phase >= 2 ? boss.around(target.location, 7, 4).find(e => e.id !== target.id) : undefined;
      if (t % 3 === 0) {
        bolt(boss, from, to, 0.34);
        if (next) bolt(boss, to, middle(next), 0.24);
      }
      if (t === 8) boss.sound("LIGHTNING_BOLT_IMPACT", 1.4, 1.8, from);
      if (t % 4 || t < 12) return;
      sparks(boss, to, 8);
      boss.hit([target], { damage: 2.4, afflict: t % 12 ? undefined : stun });
      if (next) boss.hit([next], { damage: 1.6 });
      if (t % 12 === 0) boss.sound("LIGHTNING_BOLT_IMPACT", 0.7, 2, to);
    },
  },
  ultimate: {
    ticks: 84,
    tick(boss, target, t) {
      if (t === 10) boss.sound("LIGHTNING_BOLT_THUNDER", 3, 0.7);
      const i = (t - 14) / 8;
      if (i < 0 || !Number.isInteger(i) || i >= 8) return;
      const e = anyone(boss);
      mark(boss, e ? lead(boss, e, 6, 3) : boss.arena, 2.6, 16, at => {
        fx.bolt(boss.dimension, at, undefined, { quiet: true });
        bolt(boss, tip(boss), { ...at, y: at.y + 0.5 }, 0.36);
        boss.sound("LIGHTNING_BOLT_IMPACT", 2, 1, at);
        boss.hit(boss.around(at, 2.6, 4), { damage: 8, afflict: stun });
      });
    },
  },
  more: [{
    // Blitzableiter: Er ruft einen Blitz auf sich selbst herab, der ihn stärkt und sich ringsum entlädt
    name: "surge", clip: CLIP.ultimate, ticks: 34, cooldown: 420, phase: 2, weight: boss => (boss.share < 0.9 ? 4 : 1),
    tick(boss, target, t) {
      const at = tip(boss);
      if (t === 0) {
        boss.sound("BEACON_POWER_SELECT", 2, 1.6);
        boss.sound("LIGHTNING_BOLT_THUNDER", 1, 1.6);
        fx.circle(boss.dimension, boss.ground(boss.pos, 1, 5), 6, 20, { color: YELLOW });
      }
      if (t < 20 && t % 4 === 0) {
        bolt(boss, { x: at.x + rand(-1.5, 1.5), y: at.y + rand(9, 12), z: at.z + rand(-1.5, 1.5) }, at, 0.2);
        sparks(boss, at, 8);
        boss.sound("LIGHTNING_BOLT_IMPACT", 0.6, rand(1.8, 2), at);
      }
      if (t !== 20) return;
      fx.bolt(boss.dimension, boss.ground(boss.pos, 1, 5));
      boss.heal(boss.health.effectiveMax * 0.06);
      sparks(boss, boss.center, 60);
      fx.wave(boss.dimension, boss.ground(boss.pos, 1, 5), 0.8, 6, 9, { color: YELLOW, sprite: "spark" });
      boss.shake(22, 0.5, 10);
      const foes = boss.around(boss.pos, 6, 4);
      for (const e of foes) bolt(boss, at, middle(e), 0.22);
      boss.hit(foes, { damage: twice(boss, 4.5), push: [0.8, 0.3], afflict: stun });
    },
  }],
  struck(boss, hit, damage) {
    const { attacker } = hit;
    if (attacker && !hit.projectile && dist(attacker.location, boss.pos) < 5 && boss.age - (boss.data.shocked ?? -99) > 10) {
      boss.data.shocked = boss.age;
      soon(() => {
        if (!boss.valid || !boss.foes.is(attacker)) return;
        bolt(boss, { ...boss.pos, y: boss.pos.y + 1.6 }, middle(attacker), 0.22);
        boss.hit([attacker], { damage: 3, push: [0.8, 0.3], afflict: stun });
        boss.sound("LIGHTNING_BOLT_IMPACT", 0.8, 1.9, attacker.location);
      }, "Statische Ladung");
    }
    return damage;
  },
}));
