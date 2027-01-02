// Ignara, die Flammenpriesterin: Hüterin des ewigen Feuers mitten im Lavameer. Sie schwebt betend vor ihrem Altar; geweckt schwingt sie die Flammenpeitsche,
// holt damit ein, lässt Glut über den Boden rollen, Säulen aufbrechen und Feueropal regnen. Bei halbem Leben steigt sie als Phönix auf: schneller, härter, und
// wer ihr zu nahe kommt, verbrennt. Zahlen und Ablauf wie in Java (IgnaraEntity).
import { attack, defineShot, fx, over, shoot, stands, toward } from "../core/index.js";
import { SKY } from "../welten/common.js";
import { by, guardian, ripple } from "./guardian.js";
import { stance } from "./mini.js";
import { burn, clampTo, flat, floorOf, ill, middle, play, rand, reel, servant, sparks } from "./tools.js";

const FLAME = 0xff7a1e, HOVER = 0.6, ARENA = 17;
const say = (kind, volume = 2.5, pitch = 1) => [`kingdomsatwar:entity.ignara.${kind}`, volume, pitch];
const FIRE = { sprite: "flame" };
const wild = boss => boss.phase > 1;
const more = (boss, plain, extra = 3) => plain + (wild(boss) ? extra : 0);
/** Die Hand mit der Peitsche. */
const hand = boss => boss.point(-0.7, 1.9, 0.8);
const ground = (boss, p) => ({ x: p.x, y: floorOf(boss), z: p.z });
/** Eine Säule aus Feuer bricht aus dem Boden. */
const column = (boss, at, radius, height = 6) => {
  fx.pillar(boss.dimension, at, radius, height, 18, FLAME);
  fx.spatter(boss.dimension, { ...at, y: at.y + 0.3 }, 8, 0.8);
  sparks(boss, FIRE, { ...at, y: at.y + 0.4 }, { n: 16, radius: radius * 0.6, speed: 4, lift: 3 });
};
/** Sie schwebt um ihr Ziel, gut fünf Blöcke Abstand, und nie aus dem Heiligtum hinaus. */
function hover(boss, target, scale = 1) {
  const { pos } = boss, l = target.location, away = toward(l, pos, boss.forward), side = (boss.data.side ??= 1);
  if (Math.random() < 1 / 160) boss.data.side = -side;
  const goal = boss.inside({ x: l.x + away.x * 5.5 - away.z * side * 2.2, y: 0, z: l.z + away.z * 5.5 + away.x * side * 2.2 }, ARENA - 3), d = flat(goal, pos);
  const speed = Math.min((wild(boss) ? 0.26 : 0.17) * scale, d * 0.25), k = d > 0.3 ? speed / d : 0;
  boss.vel = { x: (goal.x - pos.x) * k, y: clampTo((floorOf(boss) + HOVER + Math.sin(boss.age * 0.08) * 0.15 - pos.y) * 0.2, 0.35), z: (goal.z - pos.z) * k };
}
/** Steigt oder sinkt auf `high` Blöcke über dem Boden. */
const rise = (boss, high, most = 0.3) => void (boss.vel = { x: 0, y: clampTo((floorOf(boss) + HOVER + high - boss.pos.y) * 0.25, most), z: 0 });

defineShot("opalsplitter", {
  entity: "kingdomsatwar:opal_shard", size: 0.5, radius: 1.8, seconds: 3, flat: true, trail: "flame", push: 0, sound: say("shard", 1.2, 1.4), hit: (e, s) => burn(s)(e),
  burst: ({ boss }, at) => fx.burst(boss.dimension, "flame", at, { n: 18, radius: 0.4, speed: 4 }),
});

/** Der Hieb mit der Peitsche: ein weiter Bogen aus Flammen. */
function lash(boss, side) {
  play(boss, say("lash", 2.4, side > 0 ? 1 : 1.15));
  const f = boss.forward, a = Math.atan2(f.z, f.x);
  fx.sector(boss.dimension, "flame", { ...boss.pos, y: floorOf(boss) + 1.2 }, a - 1.2, a + 1.2, 2, 6.8, { n: 70, size: 0.4, ticks: 12, spin: side * 90 });
  fx.flat(boss.dimension, "slash", { ...boss.pos, y: floorOf(boss) + 1.2 }, 5, 6.8, 7, { color: 0xffb060, angle: -boss.yaw });
  boss.hit(boss.around(boss.pos, 7.1, 3).filter(stands(l => flat(l, boss.pos) < 0.6 || boss.angleTo(l) < 73)), { damage: more(boss, 12), push: [0.6, 0.25], afflict: burn(5) });
}
/** Drei Kreise unter den Gegnern, zwei daneben; nach 26 Ticks brechen Säulen daraus hervor. */
function pillars(boss, target) {
  play(boss, say("charge", 2, 1.1));
  const near = boss.around(boss.pos, 24, 8).sort((a, b) => flat(a.location, boss.pos) - flat(b.location, boss.pos)).slice(0, 3).map(e => ground(boss, e.location));
  const spots = near.length ? near : [ground(boss, target.location)], [main] = spots;
  for (let i = 0; i < 2; i++) {
    const a = rand(0, Math.PI * 2);
    spots.push({ x: main.x + Math.cos(a) * 3.2, y: main.y, z: main.z + Math.sin(a) * 3.2 });
  }
  for (const at of spots) fx.circle(boss.dimension, at, 1.7, 26, { color: FLAME });
  boss.after(26, () => {
    play(boss, say("pillar", 3.2, rand(0.9, 1.1)));
    for (const at of spots) {
      column(boss, at, 1.45);
      boss.hit(boss.around(at, 2, 6), { damage: 12, push: [0, 0.9], from: at, afflict: burn(5) });
    }
  });
}

guardian("ignara", {
  color: FLAME, element: "fire", music: "magic", xp: 450, rest: 5, floats: true, arena: ARENA, low: 9, high: 9, leash: 36, wakeAt: 12, wakeTall: 10, dust: FIRE, sound: { away: say("pillar", 2, 1.3) }, turnRate: 12,
  fury: { element: "fire", attacks: ["beams", "pull"], voice: "call", pitch: 0.95 },
  sky: SKY.priest,
  move(boss, target) {
    hover(boss, target);
    boss.turnTo(target.location, 12);
  },
  onReset(boss) {
    stance(boss, "phoenix", false);
    boss.data.calls = 0;
  },
  onLoad: boss => stance(boss, "phoenix", boss.state !== "sleep" && wild(boss)),
  tick(boss) {
    const { age, state } = boss;
    if (state === "sleep") {
      if (age % 140 === 30) play(boss, say("pray", 1.2, rand(0.95, 1.05)));
      return;
    }
    if (age % (wild(boss) ? 6 : 12) === 0) sparks(boss, FIRE, boss.point(0, 0.3, 0), { n: 4, radius: 0.7, speed: 0.4, lift: 0.8, ticks: 18, size: 0.24 });
    // als Phönix verbrennt sie, wer ihr zu nahe kommt
    if (!boss.fighting || !wild(boss) || age % 20 || boss.transition > 0) return;
    fx.ring(boss.dimension, "flame", { ...boss.pos, y: boss.pos.y + 0.3 }, 2.6, { n: 16, up: 0.8, ticks: 14, size: 0.26 });
    boss.hit(boss.around(boss.pos, 3, 2.5), { damage: 2, cause: "fireTick", afflict: burn(2) });
  },
  awaken: {
    ticks: 70,
    tick(boss, i) {
      rise(boss, i < 40 ? i / 40 * 1.2 : Math.max(0, 1.2 - (i - 40) / 25 * 1.2), 0.25);
      if (i === 4) play(boss, say("awaken", 3));
      if (i > 10 && i < 44 && i % 5 === 0) fx.ring(boss.dimension, "flame", boss.pos, 2.4, { n: 12, grow: -2, up: 1.6, spin: 120, ticks: 16 });
      if (i === 30) play(boss, say("swing", 2, 0.8));
      if (i !== 44) return;
      play(boss, say("lash", 3, 0.9));
      sparks(boss, FIRE, boss.center, { n: 90, radius: 1, speed: 6, size: 0.45 });
      fx.wave(boss.dimension, ground(boss, boss.pos), 1, 9, 14, { color: FLAME, sprite: "flame" });
    },
  },
  // die Phönixgestalt
  rage: {
    ticks: 70, clip: "attack_9", text: "boss.kingdomsatwar.angered",
    tick(boss, i) {
      rise(boss, i < 26 ? i / 26 * 4 : Math.max(0, 4 - (i - 30) / 30 * 4));
      if (i === 2) play(boss, say("charge", 3, 0.7));
      if (i < 26 && i % 4 === 0) fx.ring(boss.dimension, "flame", boss.center, 4, { n: 20, grow: -5, spin: 160, height: 1.6, ticks: 14, size: 0.4 });
      if (i !== 26) return;
      stance(boss, "phoenix");
      play(boss, say("phoenix", 4));
      boss.shake(36, 0.8, 18);
      sparks(boss, FIRE, boss.center, { n: 90, radius: 1.4, speed: 9, size: 0.6, ticks: 24 });
      sparks(boss, { sprite: "star", color: 0xffe0a0 }, boss.center, { n: 40, radius: 1, speed: 6 });
      fx.spatter(boss.dimension, boss.center, 30, 1.5);
      fx.wave(boss.dimension, ground(boss, boss.pos), 1, 7, 12, { color: FLAME, sprite: "flame" });
      boss.hit(boss.around(boss.pos, 7, 7), { damage: 10, push: [1.2, 0.6], afflict: burn(6) });
    },
  },
  attacks: [
    // Peitschenhieb: ein weiter Bogen, als Phönix zwei
    attack({
      name: "lash", clip: "attack_3", ticks: 32, lands: 12, cooldown: 0, turn: 6, turnRate: 14, again: false, weight: by(2, 1, 0, 6, 12),
      tick(boss, target, t) {
        if (t === 4) play(boss, say("swing", 1.8, rand(1, 1.1)));
        if (t > 12 && t < 15 && wild(boss)) boss.turnTo(target.location, 40);
        if (t === 4 || (t === 14 && wild(boss))) fx.fan(boss.dimension, { ...boss.pos, y: floorOf(boss) }, boss.forward, 70, 7, 9, { color: FLAME });
        if (t === 12) lash(boss, 1);
        if (t === 22 && wild(boss)) lash(boss, -1);
      },
    }),
    // Flammenschlinge: Sie holt ein, was sie erwischt – und schlägt zu
    attack({
      name: "snare", clip: "attack_4", ticks: 56, cooldown: 0, turn: 34, turnRate: 14, steady: true, again: false, weight: by(0, 1, 2, 6, 12),
      tick(boss, target, t, run) {
        if (t === 2) play(boss, say("swing", 2, 0.8));
        if (t < 16) {
          if (t % 4 === 0) fx.ring(boss.dimension, "flame", { ...hand(boss), y: hand(boss).y + 1.2 }, 1.5, { n: 8, spin: 300, ticks: 6, size: 0.24 });
          if (t > 5 && t % 3 === 0) fx.line(boss.dimension, "glow", hand(boss), middle(target), { n: 16, color: FLAME, size: 0.1, ticks: 4, spread: 0.02 });
          return;
        }
        if (t === 16) {
          play(boss, say("lash", 2.5, 0.85));
          if (flat(target.location, boss.pos) < 18 && boss.sees(target)) {
            run.caught = target;
            boss.join(target);
            burn(2)(target);
          }
        }
        const { caught } = run;
        if (t < 34 && caught?.isValid) {
          if (t % 2 === 0) fx.line(boss.dimension, "flame", hand(boss), middle(caught), { n: 30, size: 0.3, ticks: 4, spread: 0.06 });
          const d = flat(caught.location, boss.pos);
          if (d <= 2.4) return;
          reel(boss, caught, Math.min(1.25, 0.35 + d * 0.08), 0.12);
          ill("slowness", 20, 2)(caught);
        }
        if (t !== 34) return;
        play(boss, say("lash", 3, 1.2));
        sparks(boss, FIRE, { ...boss.point(0, 0, 1.8), y: floorOf(boss) + 1 }, { n: 34, radius: 0.9, speed: 4 });
        boss.hit(boss.around(boss.pos, 3.6, 3), { damage: more(boss, 14), push: [0.9, 0.55], afflict: burn(4) });
      },
    }),
    // Lavawoge: ein Ring aus Glut rollt davon – springen
    attack({
      name: "wave", clip: "attack_5", ticks: 50, cooldown: 0, turn: 10, again: false, weight: by(1, 1, 0, 6, 12),
      start: boss => fx.castCircle(boss.dimension, ground(boss, boss.pos), 2.4, 18, FLAME),
      tick(boss, target, t) {
        if (t === 6) play(boss, say("charge", 2, 0.9));
        if (t !== 18 && !(t === 30 && wild(boss))) return;
        play(boss, say("wave", 3.5, t === 18 ? 0.9 : 1.05));
        boss.shake(28, 0.5, 12);
        fx.spatter(boss.dimension, ground(boss, boss.pos), 18, 1);
        ripple(boss, ground(boss, boss.pos), { r0: 1.5, r1: 15.8, speed: 0.55, damage: more(boss, 9, 2), push: [0.5, 0.7], color: FLAME, sprite: "flame", afflict: burn(4) });
      },
    }),
    // Feuersäulen
    attack({
      name: "pillars", clip: "attack_6", ticks: 62, cooldown: 0, turn: 32, again: false, weight: 1,
      tick: (boss, target, t) => (t === 6 || (t === 36 && wild(boss))) && pillars(boss, target),
    }),
    // Flammenkranz: Ein Ring aus Flammen zieht sich um das Ziel zusammen – hinausspringen
    attack({
      name: "wreath", clip: "attack_11", ticks: 62, cooldown: 0, turn: 48, again: false, weight: 1,
      tick(boss, target, t) {
        if (t === 4) play(boss, say("charge", 2.2, 0.8));
        if (t !== 12) return;
        const { dimension } = boss, c = ground(boss, target.location), once = new Set();
        play(boss, say("pillar", 2.6, 1.25), c);
        fx.wave(dimension, c, 5.5, 0.8, 36, { color: FLAME, sprite: "flame" });
        fx.ring(dimension, "flame", c, 5.5, { n: 60, up: 2.4, ticks: 14, size: 0.45 });
        fx.circle(dimension, c, 1.6, 36, { color: FLAME });
        boss.during(36, i => {
          const r = 5.5 - 4.7 * i / 36, seen = r + 4.7 * fx.DELAY / 36;                  // (er trifft, wo man ihn sieht)
          if (i % 6 === 0) fx.ring(dimension, "flame", c, r, { n: 10 + r * 6, grow: -2.6, up: 0.9, ticks: 10, size: 0.34 });
          if (i % 12 === 0) play(boss, ["FIRE_AMBIENT", 2, 0.8], c);
          if (i >= fx.DELAY) for (const e of boss.around(c, seen + 0.8, 3)) {
            if (once.has(e.id) || Math.abs(flat(e.location, c) - seen) > 0.7 || over(e, c.y)) continue;
            once.add(e.id);
            boss.hit([e], { damage: more(boss, 4, 2), afflict: burn(4) });
          }
        }, () => {
          if (!boss.valid || boss.state !== "fight") return;
          play(boss, say("pillar", 3.2, 0.8), c);
          column(boss, c, wild(boss) ? 2 : 1.5, 6.5);
          boss.hit(boss.around(c, wild(boss) ? 2.5 : 1.9, 6), { damage: more(boss, 13), push: [0, 0.8], from: c, afflict: burn(6) });
        });
      },
    }),
    // Opalregen: Splitter aus Feueropal stürzen herab
    attack({
      name: "opal_rain", clip: "attack_7", ticks: 66, cooldown: 0, turn: 60, again: false, weight: by(0, 1, 2, 6, 12),
      tick(boss, target, t) {
        if (t === 6) play(boss, say("charge", 2, 1.3));
        const step = wild(boss) ? 2 : 3;
        if (t < 20 || t > 56 || (t - 20) % step) return;
        const foes = boss.around(boss.pos, 22, 8), aim = foes[Math.floor(Math.random() * foes.length)] ?? target, l = aim.location, v = aim.getVelocity();
        const to = ground(boss, { x: l.x + v.x * 8 + rand(-1.5, 1.5), z: l.z + v.z * 8 + rand(-1.5, 1.5) }), from = { x: to.x + rand(-1, 1), y: to.y + rand(11, 14), z: to.z + rand(-1, 1) };
        fx.circle(boss.dimension, to, 1.4, 12, { color: FLAME });
        shoot(boss, "opalsplitter", from, { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z }, 1.05, more(boss, 7, 2));
        if ((t - 20) % (step * 3) === 0) play(boss, say("shard", 1.6, rand(0.9, 1.2)));
      },
    }),
    // Ruf der Glutgeister: höchstens dreimal je Kampf
    attack({
      name: "call", clip: "attack_8", ticks: 36, cooldown: 0, turn: 18, again: false, weight: boss => ((boss.data.calls ?? 0) < 3 && boss.share < 0.8 && boss.minionCount() < 2 ? 1 : 0),
      tick(boss, target, t) {
        if (t === 4) play(boss, say("call", 3));
        if (t !== 18) return;
        boss.data.calls = (boss.data.calls ?? 0) + 1;
        for (const side of [-1, 1]) {
          const at = { ...boss.point(side * 3, 0, 0), y: floorOf(boss) + 1.2 };
          servant(boss, "minecraft:blaze", at, target);
          sparks(boss, FIRE, at, { n: 40, radius: 0.6, speed: 3, lift: 2 });
        }
      },
    }),
    // Phönixsturz: aus der Höhe in einer Linie durch das Heiligtum
    attack({
      name: "dive", clip: "attack_10", ticks: 46, cooldown: 0, phase: 2, turn: 12, turnRate: 20, holds: false, steady: true, away: true, again: false, weight: 2,
      start: (boss, target, run) => void (run.once = new Set()),
      tick(boss, target, t, run) {
        if (t <= 12) {
          const d = boss.forward;
          rise(boss, t / 12 * 5, 0.45);
          Object.assign(boss.vel, { x: -d.x * 0.08, z: -d.z * 0.08 });
          if (t === 2) play(boss, say("phoenix", 2.5, 1.25));
          if (t === 6) {
            const f = toward(boss.pos, target.location, boss.forward), far = flat(target.location, boss.pos) + 3;
            for (const s of [-1.4, 1.4]) {
              const a = { x: boss.pos.x - f.z * s, y: floorOf(boss) + 0.15, z: boss.pos.z + f.x * s };
              fx.line(boss.dimension, "glow", a, { x: a.x + f.x * far, y: a.y, z: a.z + f.z * far }, { n: far * 2.2, color: FLAME, size: 0.2, ticks: 12, spread: 0.05 });
            }
          }
          if (t < 12) return;
          const l = target.location, over = toward(boss.pos, l, d);
          run.from = { ...boss.pos };
          run.to = boss.inside({ x: l.x + over.x * 3, y: 0, z: l.z + over.z * 3 }, ARENA - 2);
          run.to.y = floorOf(boss) + HOVER;
          run.dir = toward(run.from, run.to, d);
          play(boss, say("dive", 3.5));
          return;
        }
        if (t <= 26) {
          const k = (t - 12) / 14, s = k * k * (3 - 2 * k), down = 1 - (1 - k) ** 3, { from, to } = run;
          boss.glide({ x: from.x + (to.x - from.x) * s, y: from.y + (to.y - from.y) * down, z: from.z + (to.z - from.z) * s });
          if (t % 2 === 0) column(boss, ground(boss, boss.pos), 0.7, 2.5);
          boss.hit(boss.around(boss.pos, boss.body.width * 0.5 + 1.5, 3), { damage: 14, push: [0, 0.5], once: run.once, afflict: e => (burn(6)(e), boss.fling(e, { x: run.dir.x, y: 0, z: run.dir.z })) });
          return;
        }
        if (t === 27) play(boss, say("wave", 2, 1.3));
        hover(boss, target, 0.3);
      },
    }),
  ],
  death: {
    ticks: 80,
    tick(boss, i) {
      if (i === 1) {
        play(boss, say("death", 3.5));
        sparks(boss, FIRE, boss.center, { n: 90, radius: 1.2, speed: 5 });
      }
      boss.vel = { x: 0, y: i < 60 ? 0.025 : 0, z: 0 };
      if (i % 5 === 0) sparks(boss, i % 10 ? { sprite: "smoke", color: 0x5a4a44 } : FIRE, boss.center, { n: 12, radius: 0.9, speed: 1.4, lift: 1 });
      if (i === 40) play(boss, ["FIRE_EXTINGUISH", 3, 0.6]);
    },
    end(boss) {
      play(boss, ["FIRE_EXTINGUISH", 3, 0.4]);
      sparks(boss, { sprite: "smoke", color: 0x4a4440 }, boss.center, { n: 90, radius: 1.2, speed: 3, size: 0.7, ticks: 34 });
      sparks(boss, FIRE, boss.center, { n: 60, radius: 1, speed: 6, lift: -2 });
      sparks(boss, { sprite: "star", color: 0xffc070 }, boss.center, { n: 30, radius: 0.8, speed: 7 });
      fx.spatter(boss.dimension, boss.center, 30, 1);
    },
  },
});
