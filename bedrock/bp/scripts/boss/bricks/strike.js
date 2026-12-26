// Mit dem Körper: Hieb, Rundumschlag, Ansturm, Sprung.
import { flat } from "../../core/vec.js";
import { stands } from "../core/foes.js";
import { circle, fan, lane, line, ring } from "../core/fx.js";
import { forward, wallAt, yawOf } from "../core/space.js";
import { attack, noise, spotOf, when } from "./base.js";
import { shockwave } from "./ground.js";

/**
 * Hieb: trifft in den Ticks `hit` alle im Umkreis `radius` um einen Punkt am Körper (`spot`: "mouth" oder [x, y, z]) – oder, mit `arc`, alle im Bogen vor
 * sich (halber Winkel in Grad, `radius` ist dann die Reichweite). `warn`: so viele Ticks vorher leuchtet die Fläche am Boden, und von da an dreht er sich
 * nicht mehr mit. `who(boss, target)`: wen er trifft, wenn beides nicht passt; dann zeichnet `mark(boss, ticks)` die Fläche.
 */
export const strike = ({ hit = 12, spot = "mouth", radius = 3.6, tall = 4, arc, damage = 10, push = [0.8, 0.3], afflict, sound, dust, warn = 0, who, mark, ...more }) => {
  const hits = [hit].flat();
  const area = boss => (arc ? { ...boss.pos } : spotOf(boss, spot));
  return attack({
    ticks: Math.max(...hits) + 12, lands: hits[0], cooldown: 30, turn: Math.max(0, hits[0] - (warn ? warn - 1 : 3)), weight: when(6, { far: radius + 4, angle: arc ?? 50 }),
    tick(boss, target, t) {
      for (const h of hits) {
        if (warn && t === Math.max(0, h - warn)) {
          const c = area(boss), floor = boss.ground(c);
          if (mark) mark(boss, warn + 2);
          else if (arc) fan(boss.dimension, floor, boss.forward, arc, radius, warn + 2, { color: boss.color, inner: boss.body.width * 0.4 });
          else circle(boss.dimension, floor, radius, warn, { color: boss.color });
        }
        if (t !== h) continue;
        const c = area(boss);
        noise(boss, sound, c);
        if (dust) ring(boss.dimension, dust, boss.ground(c), radius * 0.7, { n: 22, grow: 5, size: 0.4 });
        const foes = who ? who(boss, target) : arc ? boss.around(c, radius, tall).filter(stands(l => boss.angleTo(l) <= arc || flat(l, c) < boss.body.width * 0.5)) : boss.around(c, radius, tall);
        boss.hit(foes, { damage, push, afflict });
      }
    },
  }, more);
};

/**
 * Rundumschlag (Schwanz, Kette, Wirbelklinge): Der Boss dreht sich von Tick `from` bis `to` um `step` Grad je Tick; was die Punkte am Körper streifen,
 * wird einmal getroffen. `points`: [[x, y, z], …] oder eine Funktion des Bosses.
 */
export const sweep = ({ from = 10, to = 24, step = 15, points = [[0, 1, -3]], radius = 2.6, tall = 3, damage = 10, push = [2.2, 0.6], afflict, sound = ["PLAYER_ATTACK_SWEEP", 3, 0.3], trail, ...more }) => attack({
  ticks: to + 12, cooldown: 70, weight: (boss, target, d, a) => (d > 15 ? 0 : a > 100 ? 9 : boss.around(boss.pos, 12, 4).length >= 3 ? 4 : 0.5),
  start(boss, target, run) {
    run.side = Math.random() < 0.5 ? 1 : -1;
    run.once = new Set();
  },
  tick(boss, target, t, run) {
    if (t === 0) {
      // so weit fegt es herum: vom Punkt, der am weitesten draußen ist, nach dieser Seite
      run.points = typeof points === "function" ? points(boss) : points;
      const far = run.points.map(p => boss.point(...p)).sort((a, b) => flat(b, boss.pos) - flat(a, boss.pos))[0], whole = step * (to - from);
      const mid = yawOf({ x: far.x - boss.pos.x, z: far.z - boss.pos.z }) + run.side * whole / 2;
      if (whole < 340) fan(boss.dimension, boss.ground(boss.pos), forward(mid), whole / 2 + 10, flat(far, boss.pos) + radius, from + 6, { color: boss.color, inner: boss.body.width * 0.5 });
      else circle(boss.dimension, boss.ground(boss.pos), flat(far, boss.pos) + radius, from, { color: boss.color });
    }
    if (t < from || t >= to) return;
    boss.yaw += step * run.side;
    if (t === from + 1) noise(boss, sound);
    for (const p of run.points) {
      const at = boss.point(...p);
      boss.hit(boss.around(at, radius, tall), { damage, push, afflict, once: run.once });
      if (trail && t % 2 === 0) ring(boss.dimension, trail, boss.ground(at), 1, { n: 5, grow: 3, size: 0.4 });
    }
  },
}, more);

/** Die Bahn eines Ansturms am Boden, so weit er kommt: bis zur Wand, an der er zerschellt. `fixed`: Jetzt steht sie fest und leuchtet so viele Ticks; sonst zwei Linien, die dem Ziel folgen. */
function course(boss, { dir, length }, half, color, fixed) {
  const { dimension, pos } = boss, far = wallAt(dimension, { ...pos, y: pos.y + 1 }, dir, length) ?? length;
  const from = boss.ground(pos), to = boss.ground({ x: pos.x + dir.x * far, y: pos.y, z: pos.z + dir.z * far });
  if (fixed) return lane(dimension, from, to, half, fixed, { color });
  for (const side of [-half, half]) {
    const x = -dir.z * side, z = dir.x * side;
    line(dimension, "glow", { x: from.x + x, y: from.y + 0.15, z: from.z + z }, { x: to.x + x, y: to.y + 0.15, z: to.z + z }, { color, size: 0.16, ticks: 5 });
  }
}

/**
 * Ansturm: `aim` Ticks lang zielt er (zwei Linien am Boden folgen dem Ziel; ab Tick `lock`, sonst vier vor dem Start, steht die Bahn fest, und Lichter laufen darauf), dann rennt er bis zu `run` Ticks geradeaus, `speed` Blöcke je Tick, und rammt jeden auf
 * seinem Weg einmal. Prallt er gegen eine Wand, hält er `stun` Ticks inne (`wall(boss)` für eigene Folgen).
 */
export const charge = ({ aim = 18, lock = aim - 4, run: far = 26, speed = 0.9, wide, tall = 3.5, damage = 12, push = [1.8, 0.6], afflict, trail = "dust", sound, step, stun = 30, wall, over = 4, color, ...more }) => attack({
  ticks: aim + far + stun, cooldown: 160, holds: false, steady: true, weight: when(5, { near: 6, far: speed * far + 2, angle: 90 }),
  start(boss, target, run) {
    run.once = new Set();
    run.phase = "aim";
  },
  tick(boss, target, t, run) {
    const reach = (wide ?? boss.body.width * 0.5 + 0.6);
    if (run.phase === "aim") {
      boss.stop();
      if (t < lock) {
        boss.turnTo(target.location, 14);
        run.dir = boss.forward;
        run.length = Math.min(speed * far, flat(target.location, boss.pos) + over);
      }
      if (t === lock || (t < lock && t % 4 === 0)) course(boss, run, reach, color ?? boss.color, t === lock && aim - lock + 2 + Math.ceil(run.length / speed));
      if (t < aim) return;
      run.phase = "run";
      run.left = Math.ceil(run.length / speed);
      noise(boss, sound);
    }
    if (run.phase !== "run") return boss.stop();
    const last = run.last;
    run.last = boss.pos;
    boss.walk(speed);
    boss.hit(boss.around(boss.point(0, 0, boss.body.width * 0.4), reach + 0.4, tall), { damage, push, afflict, once: run.once });
    if (trail && t % 2 === 0) ring(boss.dimension, trail, boss.pos, reach * 0.8, { n: 8, grow: 2, up: 1, size: 0.45, ticks: 14 });
    if (step && t % 5 === 0) noise(boss, step);
    const stuck = last && flat(last, boss.pos) < speed * 0.3;
    run.stuck = stuck ? (run.stuck ?? 0) + 1 : 0;
    if (run.stuck >= 3) {
      boss.shake(24, 0.5, 10);
      wall?.(boss, run);
      run.phase = "stunned";
      boss.t = aim + far;                                  // die übrige Zeit steht er benommen da
    } else if (--run.left <= 0) boss.endAttack();
  },
}, more);

/**
 * Sprung: `aim` Ticks Anlauf, dann in `air` Ticks im Bogen auf das Ziel (ein Kreis zeigt, wo er landet); beim Aufprall eine Welle. `count`: so oft
 * hintereinander. `spot(boss, target)`: eigener Landeplatz.
 */
export const leap = ({ aim = 12, air = 18, high = 5, radius = 5, damage = 12, launch = 0.7, afflict, count = 1, pause = 8, spot, sound = ["MACE_SMASH_GROUND_HEAVY", 2.5, 0.8], dust = "dust", color, landed, clips = {}, ...more }) => attack({
  ticks: count * (aim + air + pause) + 4, cooldown: 160, holds: false, steady: true, weight: when(4, { near: 5, far: 22 }),
  tick(boss, target, t, run) {
    const i = t % (aim + air + pause);
    if (t >= count * (aim + air + pause)) return boss.stop();
    if (i < aim) {
      boss.stop();
      boss.turnTo(target.location, 12);
      return;
    }
    if (i === aim) {
      if (t > aim && clips.again) boss.gesture(clips.again);
      const v = target.getVelocity?.() ?? { x: 0, z: 0 }, l = target.location;
      const wish = spot?.(boss, target) ?? { x: l.x + v.x * air * 0.5, y: l.y, z: l.z + v.z * air * 0.5 };
      run.to = boss.ground(boss.inside(wish, boss.reach - 2), 4, 20);
      run.from = { ...boss.pos };
      run.mode = boss.mode;
      boss.setMode("water");                                 // schwerelos: Den Bogen führt das Script
      circle(boss.dimension, run.to, radius, air, { color: color ?? boss.color });
      boss.fury?.hold(air + 10);
    }
    if (i < aim + air) {
      const f = (i - aim + 1) / air;
      const at = { x: run.from.x + (run.to.x - run.from.x) * f, y: run.from.y + (run.to.y - run.from.y) * f + high * 4 * f * (1 - f), z: run.from.z + (run.to.z - run.from.z) * f };
      boss.vel = { x: at.x - boss.pos.x, y: at.y - boss.pos.y, z: at.z - boss.pos.z };
      if (i < aim + 4) boss.turnTo(run.to, 20);
      return;
    }
    if (i === aim + air) {
      boss.setMode(run.mode === "water" ? "water" : boss.still);
      boss.vel = { x: 0, y: 0, z: 0 };
      boss.shake(30, 0.6, 12);
      noise(boss, sound);
      shockwave(boss, boss.pos, radius, damage, { launch, dust, afflict });
      landed?.(boss, target, run);
    }
    boss.stop();
  },
  stop(boss, run) {
    if (run.mode && boss.mode !== run.mode) boss.setMode(run.mode === "water" ? "water" : boss.still);
  },
}, more);

/**
 * Griff: Ein Fächer zeigt `warn` Ticks vorher, wie weit er langt; dann packt er das Ziel (Reichweite `reach` bei Tick `hit`), hält es `hold` Ticks fest (alle zehn Ticks `squeeze` Schaden) und schleudert es fort
 * (`throw`: [Stoß, Höhe]). Wer in der Zeit genug Schaden macht (`free`, Anteil seines Lebens), kommt los.
 */
export const grab = ({ hit = 14, reach = 4.5, angle = 60, spot = [0, 1.6, 2.2], hold = 40, squeeze = 3, damage = 8, throw: [far, up] = [2, 0.8], free = 0.03, sound, afflict, holding, warn = 9, ...more }) => attack({
  ticks: hit + hold + 14, lands: hit, cooldown: 260, turn: Math.max(2, hit - warn + 1), steady: true, weight: when(4, { far: reach, angle }),
  tick(boss, target, t, run) {
    if (t === Math.max(0, hit - warn)) fan(boss.dimension, boss.ground(boss.pos), boss.forward, angle, reach + 0.5, Math.min(hit, warn) + 1, { color: boss.color, inner: boss.body.width * 0.4 });
    if (t === hit) {
      noise(boss, sound);
      const c = boss.pos;
      run.victim = boss.around(c, reach + 0.5, 3).filter(stands(l => boss.angleTo(l) <= angle)).sort((a, b) => flat(a.location, c) - flat(b.location, c))[0];
      run.share = boss.share;
      if (!run.victim) boss.t = hit + hold;                 // daneben: Er steht offen da
      return;
    }
    const { victim } = run;
    if (!victim) return;
    if (!victim.isValid || !boss.foes.is(victim) || run.share - boss.share > free) return void (run.victim = undefined);
    if (t < hit + hold) {
      const p = spotOf(boss, spot, victim), l = victim.location;
      const v = victim.getVelocity();
      try {
        victim.applyImpulse({ x: (p.x - l.x) * 0.5 - v.x, y: (p.y - l.y) * 0.5 - v.y, z: (p.z - l.z) * 0.5 - v.z });
      } catch {
        // reitet gerade
      }
      if ((t - hit) % 10 === 0 && squeeze) boss.hit([victim], { damage: squeeze });
      holding?.(boss, victim, t - hit);
      return;
    }
    boss.hit([victim], { damage, afflict });
    const d = boss.forward;
    boss.fling(victim, { x: d.x * far, y: up, z: d.z * far });
    run.victim = undefined;
  },
}, more);
