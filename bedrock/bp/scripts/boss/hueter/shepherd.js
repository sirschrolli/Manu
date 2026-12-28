// Der Seelenhirte: Hüter der Verlorenen, Wächter des Seelenpferchs in der Schattenwelt. Hirtenstab und Laterne, Irrlichter, eine Glocke, deren Klang man
// überspringt, und ein Pferch aus Seelenfeuer. Zahlen und Ablauf wie in Java (SoulShepherdEntity).
import { attack, defineShot, fx, phased, shoot, spin, stands, toward } from "../core/index.js";
import { SKY } from "../welten/common.js";
import { backOf } from "./arts.js";
import { by, fierce, guardian, pace, ripple } from "./guardian.js";
import { appear, both, burn, flat, footing, ill, middle, play, rand, sparks, vanish } from "./tools.js";
import { homing } from "./witch.js";

const SOUL = 0x7ae8dc;
const say = (kind, volume = 2.5, pitch = 1) => [`kingdomsatwar:entity.soul_shepherd.${kind}`, volume, pitch];
const FIRE = { sprite: "fire", color: SOUL, glow: true }, FOG = { sprite: "smoke", color: 0x8ab8b4 }, SOULS = { sprite: "soul", color: 0x9af0e8, glow: true };
/** Die Laterne an der Krücke. */
const lantern = boss => boss.point(-0.87, 3.1, 1.3);
defineShot("irrlicht", {
  entity: "kingdomsatwar:soul_wisp", cause: "magic", size: 0.7, radius: 1.1, seconds: 2, guided: true, life: 90, trail: undefined, push: 0.3, sound: say("wisp_hit", 1.6), hit: (e, s) => ill("wither", s * 20)(e),
  burst: ({ boss }, at) => fx.burst(boss.dimension, "fire", at, { n: 22, radius: 0.4, speed: 3.4, color: SOUL, glow: true }),
  fly: shot => shot.age % 4 === 0 && fx.burst(shot.boss.dimension, "fire", shot.at, { n: 4, radius: 0.2, speed: 0.3, size: 0.26, ticks: 14, color: SOUL, glow: true }),
});
/** Die Glocke: ein Ring aus Klang. */
const toll = (boss, damage) => {
  play(boss, say("bell", 4, 0.95));
  boss.shake(30, 0.4, 14);
  sparks(boss, SOULS, boss.center, { n: 20, radius: 0.9, speed: 1.6, lift: 0.6, ticks: 26 });
  ripple(boss, boss.ground(boss.pos), { r0: 1.4, r1: 14.4, speed: 0.72, damage, push: [0.4, 0.45], color: SOUL, sprite: "fire", cause: "magic", afflict: both(ill("slowness", 80, 1), ill("weakness", 80)) });
};

guardian("soul_shepherd", {
  color: SOUL, element: "shadow", music: "dark", xp: 450, rest: 8, pause: phased([20, 36], [12, 24]), arena: 27, low: 8, high: Infinity, leash: 34, wakeAt: 12, dust: FOG, sound: { away: say("fog", 2.5, 0.9), sleep: say("ambient", 2, 0.7) }, stride: pace(1, 1.2), stopAt: 3.4,
  fury: { element: "shadow", attacks: ["lines", "pull"], voice: "fury", pitch: 1 }, sky: SKY.ash,
  tick(boss) {
    if (boss.state === "sleep" || boss.age % 10) return;
    sparks(boss, FIRE, lantern(boss), { n: 2, radius: 0.2, speed: 0.3, lift: 0.8, size: 0.2 });
    if (boss.age % 20 === 0) sparks(boss, SOULS, boss.center, { n: 2, radius: 1, speed: 0.2, lift: 0.5, ticks: 26 });
  },
  awaken: {
    ticks: 72,
    start: boss => play(boss, say("awaken", 3)),
    tick(boss, i) {
      if (i > 8 && i < 44 && i % 4 === 0) fx.ring(boss.dimension, "fire", boss.pos, 2.4, { n: 12, grow: -2, up: 1.6, spin: 120, ticks: 16, color: SOUL, glow: true });
      if (i !== 44) return;
      play(boss, say("bell", 4, 0.85));
      fx.wave(boss.dimension, boss.ground(boss.pos), 1, 10, 15, { color: SOUL, sprite: "fire" });
      sparks(boss, SOULS, boss.center, { n: 40, radius: 1.4, speed: 2, lift: 0.6, ticks: 28 });
    },
  },
  // Er läutet dreimal im Zorn: drei Ringe zum Überspringen
  rage: {
    ticks: 56, clip: "attack_11", text: "message.kingdomsatwar.soul_shepherd.fury",
    tick(boss, i) {
      if (i === 1) play(boss, say("fury", 4));
      if (i === 10 || i === 26 || i === 42) toll(boss, 6);
    },
  },
  attacks: [
    // Hirtenhaken: Er reißt das Ziel zu sich heran – und schlägt nach
    attack({
      name: "hook", clip: "attack_3", ticks: 42, cooldown: 60, turn: 30, turnRate: 14, again: false, weight: by(0, 2, 3),
      tick(boss, target, t, run) {
        if (t === 4) play(boss, say("hook", 2.5));
        if (t < 12 && t % 3 === 0) fx.line(boss.dimension, "glow", lantern(boss), middle(target), { n: 14, color: SOUL, size: 0.1, ticks: 4, spread: 0.02 });
        if (t === 12 && flat(target.location, boss.pos) < 18 && boss.sees(target)) {
          fx.line(boss.dimension, "fire", lantern(boss), middle(target), { n: 40, color: SOUL, glow: true, size: 0.32, ticks: 12, spread: 0.1 });
          const d = flat(target.location, boss.pos), way = toward(target.location, boss.pos), k = Math.min(2.2, 0.6 + d * 0.11);
          boss.fling(target, { x: way.x * k, y: 0.42, z: way.z * k });
          ill("slowness", 40, 1)(target);
          boss.join(target);
          run.hooked = target.id;
        }
        if (t !== 24 || run.hooked !== target.id || flat(target.location, boss.pos) > 4.6) return;
        fx.flat(boss.dimension, "slash", { ...boss.pos, y: boss.pos.y + 1.2 }, 2, 4.2, 7, { color: SOUL, angle: -boss.yaw });
        boss.hit([target], { damage: fierce(boss, 9), push: [0.6, 0.28] });
      },
    }),
    // Laternenschwung: ein weiter Bogen aus Seelenfeuer
    attack({
      name: "lantern", clip: "attack_4", ticks: 30, lands: 14, cooldown: 35, turn: 7, again: false, weight: by(2, 1, 0),
      tick(boss, target, t) {
        const a = Math.atan2(boss.forward.z, boss.forward.x), at = { ...boss.ground(boss.pos), y: boss.pos.y + 0.2 };
        if (t === 5) {
          play(boss, say("lantern", 2.5));
          fx.fan(boss.dimension, boss.pos, boss.forward, 78, 6, 10, { color: SOUL });
        }
        if (t !== 14) return;
        fx.sector(boss.dimension, "fire", { ...at, y: at.y + 0.6 }, a - 1.36, a + 1.36, 1.4, 5.8, { n: 60, color: SOUL, glow: true, size: 0.5, ticks: 16, height: 1.2, grow: 2 });
        boss.hit(boss.around(boss.pos, 5.8, 3).filter(stands(l => flat(l, boss.pos) < 1.2 || boss.angleTo(l) < 78)), { damage: fierce(boss, 10), push: [0.9, 0.3], afflict: burn(5) });
      },
    }),
    // Irrlichter: Sie steigen aus der Laterne und suchen sich ihr Opfer
    attack({
      name: "wisps", clip: "attack_5", ticks: 44, cooldown: 80, turn: 34, again: false, weight: by(0, 1, 2),
      tick(boss, target, t) {
        if (t === 6) play(boss, say("wisps", 2.5));
        const every = boss.phase > 1 ? 4 : 6;
        if (t < 12 || t > 32 || (t - 12) % every) return;
        const a = rand(0, Math.PI * 2), born = boss.age, chase = homing(target, 0.5, 0.11);
        shoot(boss, "irrlicht", lantern(boss), { x: Math.cos(a) * 0.35, y: rand(0.3, 0.45), z: Math.sin(a) * 0.35 }, 0.42, fierce(boss, 6, 1), {
          guide(shot) {
            // erst sammeln, dann jagen
            if (boss.age - born < 10) shot.v = { x: shot.v.x * 0.9, y: shot.v.y * 0.9, z: shot.v.z * 0.9 };
            else chase(shot);
          },
        });
      },
    }),
    attack({
      name: "bell", clip: "attack_6", ticks: 40, cooldown: 90, turn: 10, again: false, weight: by(1, 1, 0),
      start: boss => fx.castCircle(boss.dimension, boss.ground(boss.pos), 2.6, 14, SOUL),
      tick: (boss, target, t) => t === 14 && toll(boss, 8),
    }),
    // Nebelgang: Er löst sich auf und steht im Rücken des Ziels
    attack({
      name: "fog", clip: "attack_7", ticks: 36, cooldown: 120, turn: 0, away: true, again: false, weight: by(1, 1, 1),
      tick(boss, target, t) {
        if (t === 4) {
          play(boss, say("fog", 2.5));
          sparks(boss, FOG, boss.center, { n: 50, radius: 1, speed: 2.4, size: 0.7 });
          sparks(boss, SOULS, boss.center, { n: 14, radius: 1, speed: 1.2, lift: 0.6, ticks: 24 });
        }
        if (t === 8) vanish(boss, 14);
        if (t > 8 && t < 20 && t % 3 === 0) sparks(boss, FOG, boss.center, { n: 8, radius: 1, speed: 1, size: 0.6 });
        if (t === 20) {
          const at = backOf(boss, target, 2.4);
          if (at) boss.place(at);
          appear(boss);
          boss.turnTo(target.location, 360);
          sparks(boss, FOG, boss.center, { n: 50, radius: 1, speed: 3, size: 0.7 });
          sparks(boss, SOULS, boss.center, { n: 14, radius: 1, speed: 1.2, lift: 0.6, ticks: 24 });
        }
        if (t !== 24 || flat(target.location, boss.pos) > 4) return;
        play(boss, say("hook", 2, 1.2));
        boss.hit([target], { damage: fierce(boss, 9), push: [0.7, 0.3], afflict: ill("blindness", 30) });
      },
      stop: appear,
    }),
    // Seelenpferch: ein Zaun aus Feuer um das Ziel, drei Sekunden lang
    attack({
      name: "pen", clip: "attack_8", ticks: 40, cooldown: 220, turn: 22, again: false, weight: boss => (boss.data.pen > boss.age ? 0 : 1),
      tick(boss, target, t, run) {
        if (t === 4) {
          run.at = footing(boss, target.location) ?? { ...target.location };
          play(boss, say("pen", 3, 0.9));
          fx.circle(boss.dimension, run.at, 4, 18, { color: SOUL, sprite: "fire" });
        }
        if (t !== 22) return;
        const { at } = run;
        boss.data.pen = boss.age + 60;
        play(boss, say("pen", 3, 1.2), at);
        for (let i = 0; i < 14; i++) {
          const a = i * Math.PI / 7, p = footing(boss, { x: at.x + Math.cos(a) * 4, y: at.y + 0.5, z: at.z + Math.sin(a) * 4 }) ?? { x: at.x + Math.cos(a) * 4, y: at.y, z: at.z + Math.sin(a) * 4 };
          fx.stand(boss.dimension, i % 2 ? "pillar" : "shade", p, { width: 1.5, height: i % 2 ? 2.6 : 2.1, ticks: 60, color: SOUL, glow: i % 2 === 1, alpha: 0.9, rise: 0.3 });
        }
        boss.during(60, i => {
          if (i % 12 === 0) fx.ring(boss.dimension, "fire", at, 4, { n: 36, up: 1.8, ticks: 16, color: SOUL, glow: true, size: 0.32 });
          if (i % 4) return;
          for (const e of boss.around(at, 5, 2.8)) {
            if (Math.abs(flat(e.location, at) - 4) > 0.85) continue;
            boss.hit([e], { damage: 3, cause: "magic", push: [-0.55, 0.15], from: at, afflict: burn(3) });
          }
        });
      },
    }),
    // Stabschlag vor sich
    attack({
      name: "crash", clip: "attack_9", ticks: 32, cooldown: 45, turn: 8, again: false, weight: by(2, 0, 0, 5),
      tick(boss, target, t, run) {
        if (t === 5) {
          run.at = footing(boss, boss.point(0, 0.5, 2.4)) ?? boss.point(0, 0, 2.4);
          run.dir = { ...boss.forward };
          fx.circle(boss.dimension, run.at, 3, 11, { color: SOUL });
          play(boss, say("hook", 1.6, 0.6));
        }
        if (t !== 16) return;
        play(boss, say("crash", 3.5, 0.95), run.at);
        boss.shake(26, 0.6, 12);
        fx.wave(boss.dimension, run.at, 0.5, 3.4, 7, { color: 0x8ef0e4, sprite: "fire" });
        fx.fissure(boss.dimension, { ...run.at, y: run.at.y + 0.05 }, { x: run.at.x + run.dir.x * 3.5, y: run.at.y, z: run.at.z + run.dir.z * 3.5 }, 30, { color: 0x6fe8d8, width: 0.6, late: 0, ground: p => footing(boss, p)?.y });
        sparks(boss, SOULS, { ...run.at, y: run.at.y + 0.3 }, { n: 24, radius: 0.8, speed: 1.6, lift: 1.2, ticks: 24 });
        boss.hit(boss.around(run.at, 3, 2.5), { damage: fierce(boss, 13), push: [0.7, 0.62], from: boss.pos });
      },
    }),
    // Seelensturm (Zorn): Er zieht alle zu sich – wer zu nah kommt, verdorrt
    attack({
      name: "storm", clip: "attack_10", ticks: 72, cooldown: 260, phase: 2, turn: 0, steady: true, again: false, weight: 1.5,
      start(boss) {
        fx.circle(boss.dimension, boss.ground(boss.pos), 3.5, 14, { color: SOUL });
        play(boss, say("storm", 3.5));
      },
      tick(boss, target, t) {
        if (t === 6) fx.vortex(boss.dimension, { ...boss.pos, y: boss.pos.y + 1.2 }, 3.2, 60, 0x6fe8d8);
        if (t < 10 || t > 64) return;
        if (t % 5 === 0) fx.helix(boss.dimension, "fire", boss.pos, { height: 5, r0: 1.6, r1: 5, spin: 420, angle: t * 0.35, n: 40, ticks: 7, color: SOUL, glow: true, size: 0.4 });
        for (const e of boss.around(boss.pos, 8, 3)) {
          const way = toward(e.location, boss.pos), s = spin(way, Math.PI / 2);
          if (flat(e.location, boss.pos) > 0.8) boss.fling(e, { x: way.x * 0.07 + s.x * 0.04, y: 0, z: way.z * 0.07 + s.z * 0.04 });
          if (t % 10 === 0 && flat(e.location, boss.pos) < 3.5) boss.hit([e], { damage: 4, cause: "magic", afflict: ill("wither", 60) });
        }
      },
    }),
  ],
  death: {
    ticks: 70,
    tick(boss, i) {
      if (i % 4 === 0) {
        sparks(boss, SOULS, boss.center, { n: 5, radius: 1, speed: 1, lift: 1, ticks: 26 });
        sparks(boss, FOG, boss.pos, { n: 8, radius: 1.2, speed: 1, size: 0.6 });
      }
      if (i === 35) play(boss, say("bell", 2.5, 0.6));
      if (i === 60) play(boss, say("death", 4));
    },
    end(boss) {
      sparks(boss, FOG, boss.center, { n: 70, radius: 1.6, speed: 4, size: 0.9, ticks: 34 });
      sparks(boss, SOULS, boss.center, { n: 60, radius: 1.4, speed: 3, lift: 0.8, ticks: 34 });
      for (let i = 0; i < 4; i++) fx.stand(boss.dimension, "shade", boss.point(rand(-2, 2), rand(0, 1), rand(-2, 2)), { width: 1.4, height: 2, ticks: 40, rise: 0.6, sink: 1, color: SOUL, glow: true, alpha: 0.7 });
    },
  },
});
