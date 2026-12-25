// Der Kraken, Herr des Urmeers: Er liegt im Schlund in der Mitte des Krakenschlunds und steigt empor, sobald jemand den Felsenring betritt. Turmhoch ragen
// Kopf und Mantel aus dem Wasser, ringsum wogen seine Arme; schwer und träge zieht er seine Kreise um den, der ihn weckte. Stärker als Asteria, knapp
// schwächer als Anni – mit Zahlen und Zeiten der Java-Mod (KrakenEntity).
//
// Seine Höhe ist immer die des Wasserspiegels (`boss.home.y`). Taucht er ab, sinkt er wirklich hinunter: `boss.data.sink` sagt, wie tief (0 aufgetaucht,
// 1 ganz unten, kurz unter 0, wenn er aus dem Wasser bricht) – dort unten trifft ihn nichts.
import { attack, defineBoss, forward, fx, give, middle, RAD, smooth, when, wrap, yawOf } from "../core/index.js";
import { mountBelow } from "../../core/riding.js";
import { clamp, flat, rand } from "../../core/vec.js";
import { count, crash, drag, rouse, since, SKY, STEADY } from "./common.js";
import { clearProps, passOn, prop } from "./props.js";

/** So weit um die Mitte schwimmt er (der Felsenring bleibt frei), so weit reicht sein Becken, so tief taucht er ab. */
const POOL = 18, RING = 34, DEPTH = 20;
const SEA = 0x40b8ff, FOAM = 0x60c8ff, INK = 0x12141c, GLOW = 0x5ad8e8;
const VOICE = "kingdomsatwar:entity.kraken";

const wounded = boss => boss.phase >= 2, enraged = boss => boss.phase >= 3;
const level = boss => (boss.home ?? boss.pos).y;
/** Ein Punkt auf dem Wasser über (oder unter) `p`. */
const sea = (boss, p = boss.pos, up = 0) => ({ x: p.x, y: level(boss) + up, z: p.z });
/** Wer schwimmt, den trifft es an der Oberfläche; wer tiefer taucht oder auf einem Felsen steht, dort. */
const surface = (boss, p) => ({ x: p.x, y: p.y < level(boss) && p.y > level(boss) - 2 ? level(boss) : p.y, z: p.z });

const splash = (boss, at, radius, n = 24, speed = 5) => fx.burst(boss.dimension, "water", { x: at.x, y: at.y + 0.5, z: at.z }, { n, radius, speed, lift: 4, size: 0.42, ticks: 22 });
const bubbles = (boss, at, radius, n = 10) => fx.column(boss.dimension, "drop", at, radius, 1, { n, up: 2.6, ticks: 12, size: 0.24, color: 0xbfe8ff });
const foam = (boss, at, radius, more) => fx.ring(boss.dimension, "water", { x: at.x, y: at.y + 0.25, z: at.z }, radius, { n: radius * 3 + 8, ticks: 9, size: 0.34, up: 1.2, ...more });
const ink = (boss, at, radius, n = 16, more) => fx.burst(boss.dimension, "smoke", at, { n, radius, speed: 1.2, size: 0.6, ticks: 24, color: INK, ...more });
/** Eine Wassersäule schießt empor. */
const spout = (boss, at, radius, high, ticks = 24, color = FOAM) => {
  fx.pillar(boss.dimension, at, radius, high, ticks, color);
  fx.column(boss.dimension, "water", at, radius, high * 0.5, { n: 26, up: 9, ticks: 20, size: 0.5 });
};

// ------------------------------------------------------------------------------------------------------------ Schwimmen
/** Seine Fahrt: Richtung und Tempo, wohin er will, wie lange noch, in welchem Sinn er kreist. */
const sail = boss => (boss.data.sail ??= { x: 0, z: 0, left: 0, stroke: 0, turn: 1, goal: undefined });
/** Hält einen Punkt `margin` Blöcke vor dem Rand seines Beckens. */
function basin(boss, p, margin = 0) {
  const c = boss.home, d = flat(p, c), f = d > POOL - margin ? (POOL - margin) / d : 1;
  return { x: c.x + (p.x - c.x) * f, y: c.y, z: c.z + (p.z - c.z) * f };
}
/** Das nächste Ziel: im Bogen um seinen Gegner, gut in Reichweite seiner Arme – ohne Gegner gemächlich um die Mitte. */
function course(boss, target) {
  const v = sail(boss), m = target?.location ?? boss.home;
  if (target && Math.random() < 0.25) v.turn = -v.turn;
  const a = Math.atan2(boss.pos.z - m.z, boss.pos.x - m.x) + v.turn * rand(0.6, target ? 1.3 : 1.1), r = target ? rand(8, 14) : rand(5, 13);
  return basin(boss, { x: m.x + Math.cos(a) * r, z: m.z + Math.sin(a) * r }, 1);
}
/** Ein Schritt mit seiner Fahrt; am Rand seines Beckens gleitet er entlang. Sagt, ob er anstieß. */
function slide(boss) {
  const v = sail(boss), c = boss.home, y = c.y - DEPTH * (boss.data.sink ?? 0), x = boss.pos.x + v.x - c.x, z = boss.pos.z + v.z - c.z, r = Math.hypot(x, z);
  if (r <= POOL) return void boss.glide({ x: c.x + x, y, z: c.z + z });
  const nx = x / r, nz = z / r, out = v.x * nx + v.z * nz;
  if (out > 0) [v.x, v.z] = [v.x - nx * out, v.z - nz * out];
  boss.glide({ x: c.x + nx * POOL, y, z: c.z + nz * POOL });
  return true;
}
/** Schwimmt weiter; `effort`: 1 volle Fahrt, 0 bremsen. Alle anderthalb Sekunden rauscht ein Ruderschlag seiner Arme. */
function swim(boss, target, effort) {
  const v = sail(boss), most = (enraged(boss) ? 0.22 : 0.16) * effort;
  if (most > 0) {
    if (--v.left <= 0 || !v.goal || flat(boss.pos, v.goal) < 3) [v.goal, v.left] = [course(boss, target), rand(80, 140)];
    const x = v.goal.x - boss.pos.x, z = v.goal.z - boss.pos.z, d = Math.hypot(x, z), f = d < 1e-3 ? 0 : most * Math.min(1, d / 6) / d;
    v.x += (x * f - v.x) * 0.045;
    v.z += (z * f - v.z) * 0.045;
  } else brake(boss, 0.88);
  slide(boss);
  if (Math.hypot(v.x, v.z) < 0.096 || ++v.stroke < 34) return;
  v.stroke = 0;
  boss.say("swim", 2.5, rand(0.85, 1.05));
}
function brake(boss, f) {
  const v = sail(boss);
  v.x *= f;
  v.z *= f;
}
/** In voller Fahrt blickt er voraus, sonst zu seinem Ziel. Liegt sein Blick weit neben der Fahrt, dreht er schneller nach – sonst schöbe er sich seitwärts. */
function gaze(boss, target) {
  const v = sail(boss), speed = Math.hypot(v.x, v.z), ahead = { x: boss.pos.x + v.x * 100, z: boss.pos.z + v.z * 100 };
  if (speed > 0.05) boss.turnTo(ahead, 2 + speed * 10 + boss.angleTo(ahead) * 0.05);
  else if (target) boss.turnTo(target.location, 4);
}

// ------------------------------------------------------------------------------------------------------------ Seine Künste
/**
 * Eine Kunst: `drift` – so viel Fahrt macht er dabei noch (false: sie bewegt ihn selbst); die Ticks zählen wie in der Java-Mod ab 1. Keine zweimal
 * hintereinander, und jede zählt mit (er taucht nicht ständig ab).
 */
const art = ({ name, drift = 0, start, tick, stop, ...more }) => attack({
  name, clip: name, again: false, holds: false, steady: true, cooldown: 0, ...more,
  start(boss, target, run) {
    count(boss, name);
    start?.(boss, target, run);
  },
  tick(boss, target, i, run) {
    if (drift !== false) swim(boss, target, drift);
    tick(boss, target, i + 1, run);
  },
  stop(boss, run) {
    sail(boss).goal = undefined;
    stop?.(boss, run);
  },
});
/** Liegt der Punkt links von ihm? Danach richtet sich, welcher Arm zuschlägt. */
const leftOf = (boss, p) => {
  const f = boss.forward;
  return f.x * (p.z - boss.pos.z) - f.z * (p.x - boss.pos.x) < 0;
};

/** Tentakelschlag: Blasen zeigen, wo der Fangarm niederfährt – er zielt nach, bis der Warnkreis steht. */
const SLAM = 3.8, ARM = 21;
function under(boss, p) {
  const d = flat(p, boss.pos), f = d > ARM ? ARM / d : 1;             // weiter reicht der Arm nicht
  return surface(boss, { x: boss.pos.x + (p.x - boss.pos.x) * f, y: p.y, z: boss.pos.z + (p.z - boss.pos.z) * f });
}
const slam = art({
  name: "slam", clip: "", ticks: 52, drift: 0.45, weight: 2,
  start: (boss, target) => boss.gesture(leftOf(boss, target.location) ? "slam_left" : "slam_right"),
  tick(boss, target, t, run) {
    if (t <= 14) {
      run.at = under(boss, target.location);
      boss.turnTo(target.location, 8);
    }
    if (t === 6) boss.say("sweep", 3, 0.7);
    if (t < 26 && t % 3 === 0) {
      foam(boss, run.at, SLAM, { up: 0.4 });
      bubbles(boss, run.at, SLAM * 0.6, 8);
    }
    if (t === 14) fx.circle(boss.dimension, run.at, SLAM, 12, { color: SEA, sprite: "water" });
    if (t !== 26) return;
    crash(boss, run.at, SLAM, 18.75, { away: 1.3, up: 0.55, least: 0.45, dust: "water", color: FOAM, quake: [30, 0.45, 14], sound: [`${VOICE}.slam`, 4, 0.8] });
    splash(boss, run.at, SLAM * 0.5, 40, 7);
  },
});

/** Armfeger: Die vier Arme einer Seite fegen von hinten nach vorn übers Wasser; wer dort nah ist, fliegt davon. */
const SWEEP = 17, FROM = 12, TO = 24;
const sweep = art({
  name: "sweep", clip: "", ticks: 44, drift: 0.25, weight: when(2, { far: SWEEP - 1 }),
  start(boss, target, run) {
    run.side = leftOf(boss, target.location) ? -1 : 1;
    run.hit = new Set();
    boss.gesture(run.side < 0 ? "sweep_left" : "sweep_right");
  },
  tick(boss, target, t, { side, hit }) {
    const at = f => side * (160 - 170 * clamp(f, 0, 1));                // von hinten bis knapp über die Mitte vorn
    if (t === 8) boss.say("sweep", 4, 0.6);
    // die Seite, über die sie gleich fegen, schäumt auf
    if (t < FROM && t % 3 === 1) fx.sector(boss.dimension, "water", sea(boss, boss.pos, 0.2), (boss.yaw + at(0) + 90) * RAD, (boss.yaw + at(1) + 90) * RAD, 5, SWEEP, { n: 40, ticks: 9, size: 0.3, up: 0.6 });
    if (t < FROM || t > TO) return;
    const a0 = at((t - 1 - FROM) / (TO - FROM)), a1 = at((t - FROM) / (TO - FROM)), d = forward(boss.yaw + a1);
    fx.line(boss.dimension, "water", sea(boss, { x: boss.pos.x + d.x * 5, z: boss.pos.z + d.z * 5 }, 0.6), sea(boss, { x: boss.pos.x + d.x * SWEEP, z: boss.pos.z + d.z * SWEEP }, 0.6), { n: 34, ticks: 12, size: 0.5, spread: 0.7, up: 3 });
    for (const e of boss.around(sea(boss), SWEEP, 5)) {
      const x = e.location.x - boss.pos.x, z = e.location.z - boss.pos.z, far = Math.hypot(x, z), rel = wrap(yawOf({ x, z }) - boss.yaw);
      if (hit.has(e.id) || far < 2 || rel < Math.min(a0, a1) - 12 || rel > Math.max(a0, a1) + 12) continue;
      boss.hit([e], { damage: 12, once: hit });
      // weg von ihm und in Fegerichtung
      boss.fling(e, { x: x / far * 1.1 + d.z * side * 0.7, y: 0.6, z: z / far * 1.1 - d.x * side * 0.7 });
    }
  },
});

/** Würgegriff: Ein Fangarm schnellt vor, packt zu und zieht seine Beute zum Schnabel. Wer ihn hart genug trifft, befreit sie – sonst beißt er zu. */
const GRASP = 19, CATCH = 10, BITE = 60, FREE = 24;
const grab = art({
  name: "grab", clip: "", ticks: 72, weight: when(1, { far: GRASP }),
  start: (boss, target) => boss.gesture(leftOf(boss, target.location) ? "grab" : "grab_right"),
  tick(boss, target, t, run) {
    const beak = boss.point(0, 2, 5.5);
    if (t <= CATCH) boss.turnTo(target.location, 12);
    if (t === 4) boss.say("grab", 3, 0.8);
    if (t < CATCH && t % 2) fx.line(boss.dimension, "drop", sea(boss, beak, 0.3), surface(boss, target.location), { n: 24, ticks: 8, size: 0.26, spread: 0.5, up: 1.4, color: 0xbfe8ff });
    if (t === CATCH) {
      if (flat(target.location, boss.pos) > GRASP || Math.abs(target.location.y - level(boss)) > 10) return;
      run.victim = target;
      run.hurt = 0;
      mountBelow(target)?.getComponent("minecraft:rideable")?.ejectRider(target);
      boss.hit([target], { damage: 4.5 });
      splash(boss, middle(target), 0.6);
    }
    const { victim } = run;
    if (!victim) return void (t > CATCH + 10 && boss.endAttack());      // daneben
    if (!boss.foes.is(victim)) return void (run.victim = undefined);
    const l = victim.location;
    if (t > CATCH && t < BITE) {
      drag(victim, { x: (beak.x - l.x) * 0.12, y: clamp((beak.y - l.y) * 0.12, -0.3, 0.3) + 0.03, z: (beak.z - l.z) * 0.12 });
      if (t % 4 === 0) fx.ring(boss.dimension, "water", middle(victim), 0.9, { n: 8, spin: 240, ticks: 7, size: 0.26 });
      if (t % 20 === 0) boss.hit([victim], { damage: 3 });
      if (run.hurt < FREE) return;
      // befreit: Der Fangarm zuckt zurück
      const f = boss.forward;
      boss.sound(`${VOICE}.hurt`, 4, 1.2);
      drag(victim, { x: f.x * 0.8, y: 0.5, z: f.z * 0.8 });
      run.victim = undefined;
      boss.endAttack();
      boss.idle += 20;
    } else if (t === BITE) {
      const d = forward(boss.yaw + (Math.random() < 0.5 ? 46 : -46));
      boss.hit([victim], { damage: 18 });
      boss.sound(`${VOICE}.bite`, 3, 0.8, l);
      drag(victim, { x: d.x * 1.8, y: 1, z: d.z * 1.8 });
      run.victim = undefined;
    }
  },
});

/** Tintenwolke: Er bäumt sich zurück und speit Tinte dorthin, wo sein Ziel ist – sie blendet und lähmt, solange sie im Wasser steht. */
const inky = art({
  name: "ink", ticks: 40, drift: 0.45, weight: 1,
  tick(boss, target, t) {
    if (t < 18) {
      boss.turnTo(target.location, 8);
      if (t > 8) ink(boss, boss.point(0, 2, 4.5), 0.5, 3, { speed: 0.4, size: 0.4, ticks: 10 });
      return;
    }
    if (t !== 18) return;
    const at = surface(boss, target.location), from = boss.point(0, 2, 4.5);
    boss.say("ink", 4, 0.6);
    fx.line(boss.dimension, "smoke", from, { ...at, y: at.y + 0.6 }, { n: 44, ticks: 16, size: 0.6, spread: 0.4, color: INK });
    ink(boss, { ...at, y: at.y + 1 }, 2.4, 50, { speed: 2.4, size: 0.9, ticks: 34 });
    boss.during(160, i => {
      const r = 4.5 - 0.005 * i;
      if (i % 8 === 0) fx.disc(boss.dimension, "smoke", { ...at, y: at.y + 0.2 }, r, { n: 34, up: 0.5, ticks: 22, size: 0.75, color: INK });
      if (i % 20 === 0) for (const e of boss.around(at, r, 2.5)) {
        give(e, "blindness", 70);
        give(e, "slowness", 90, 1);
      }
    });
  },
});

/** Strudel: Er dreht sich immer schneller um sich selbst, das Wasser kreist und zieht alles zu ihm – zuletzt schießt es in der Mitte hoch. */
const WHIRL = 26, SPIN = 16, BURST = 112;
const whirl = art({
  name: "whirl", ticks: 130, weight: boss => (wounded(boss) ? 1 : 0),
  start: boss => boss.say("whirl", 4, 0.8),
  tick(boss, target, t) {
    const { dimension } = boss, c = sea(boss);
    if (t >= SPIN && t < BURST) {
      boss.yaw = wrap(boss.yaw + 6);
      if (t % 8 === 0) fx.flat(dimension, "swirl", sea(boss, c, 0.1), WHIRL, 7, 14, { color: 0x7ad8ff, spin: -200, alpha: 0.5 });
      if (t % 6 === 0) fx.ring(dimension, "water", sea(boss, c, 0.4), rand(12, 24), { n: 36, grow: -9, spin: 120, ticks: 18, size: 0.42 });
      if (t % 10 === 0) boss.sound("BUBBLE_COLUMN_WHIRLPOOL_AMBIENT", 3, 0.6);
      for (const e of boss.around(c, WHIRL, 6)) {
        const x = c.x - e.location.x, z = c.z - e.location.z, d = Math.hypot(x, z);
        if (d < 1) continue;
        const pull = 0.035 + 0.03 * (1 - d / WHIRL);
        boss.fling(e, { x: (x * pull - z * 0.03) / d, y: 0, z: (z * pull + x * 0.03) / d });
      }
    }
    if (t === SPIN) fx.castCircle(dimension, c, WHIRL, BURST - SPIN, SEA);
    if (t === BURST - 20) fx.circle(dimension, sea(boss, c, 0.05), 8, 20, { color: SEA, sprite: "water" });
    if (t !== BURST) return;
    spout(boss, c, 6.5, 18, 26);
    splash(boss, c, 5, 60, 9);
    boss.say("wave", 4, 1);
    boss.hit(boss.around(c, 8, 12), { damage: 15, push: [1.2, 1.1], from: c });
    boss.shake(40, 0.4, 16);
  },
});

/** Ruf der Tiefe: Er brüllt, und Haie kommen aus der Tiefe – bei zwei Dritteln und einem Drittel seiner Kraft. */
function water(boss) {
  let at;
  for (let i = 0; i < 12; i++) {
    const a = Math.random() * Math.PI * 2, r = rand(12, 22);
    at = sea(boss, { x: boss.pos.x + Math.cos(a) * r, z: boss.pos.z + Math.sin(a) * r }, -2);
    if (boss.dimension.getBlock(at)?.isLiquid) return at;
  }
  return { ...at, y: level(boss) + 0.2 };
}
const call = art({
  name: "call", clip: "roar", ticks: 60, weight: 0,
  start: boss => boss.say("roar", 5, 0.9),
  tick(boss, target, t) {
    if (t === 4 || t === 14) fx.wave(boss.dimension, sea(boss, boss.pos, 0.3), 5, 20, 16, { color: SEA, sprite: "water" });
    if (t !== 24) return;
    for (let i = enraged(boss) ? 3 : 2; i--;) {
      const at = water(boss), shark = boss.summon("kingdomsatwar:shark", at);
      bubbles(boss, at, 0.8, 20);
      if (shark) boss.after(8, () => rouse(shark, target));
    }
  },
});

/** Flutwelle (in der Raserei): Alle Arme schlagen aufs Wasser, eine Welle läuft als Ring nach außen. Abtauchen oder auf einen Felsen! */
const FLOOD = 30;
const wave = art({
  name: "wave", ticks: 60, weight: boss => (enraged(boss) ? 2 : 0),
  tick(boss, target, t) {
    if (t === 8) boss.say("roar", 4, 1.1);
    if (t < 30 && t % 5 === 0) fx.ring(boss.dimension, "drop", sea(boss, boss.pos, 0.4), 9, { n: 26, grow: -7, ticks: 14, size: 0.3, color: 0xbfe8ff });
    if (t !== 30) return;
    const c = sea(boss), hit = new Set(), ticks = Math.ceil((FLOOD - 4) / 0.9);
    boss.say("wave", 5, 0.7);
    boss.shake(50, 0.55, 24);
    splash(boss, c, 5, 50, 8);
    fx.wave(boss.dimension, sea(boss, c, 0.2), 4, FLOOD, ticks, { color: FOAM, sprite: "water", height: 1.8 });
    boss.during(ticks, i => {
      const r = 4 + (i + 1) * 0.9;
      if (i % 3 === 0) fx.ring(boss.dimension, "cloud", sea(boss, c, 0.5), r, { n: 30, grow: 14, ticks: 8, size: 0.7, up: 0.6 });
      const front = r - fx.DELAY * 0.9;                    // (sie trifft, wenn man sie bei sich sieht)
      for (const e of boss.around(c, r + 1.6, 4)) if (Math.abs(flat(e.location, c) - front) < 1.6) boss.hit(hit.has(e.id) ? [] : [e], { damage: 13.5, push: [1.6, 0.7], from: c, once: hit });
    });
  },
});

/** Rammstoß: Er saugt Wasser in den Mantel – Warnkreise zeigen die Bahn –, dann schießt er quer durchs Becken und überrollt, was ihm im Weg ist. */
const WINDUP = 24, DASH = 16, RUSH = 5.5;
const charge = art({
  name: "charge", ticks: 66, drift: false, weight: (boss, target, d) => (d > 8 ? 2 : 1),
  start(boss, target, run) {
    run.hit = new Set();
    run.dir = boss.forward;
    boss.say("charge", 4.5, 0.9);
  },
  tick(boss, target, t, run) {
    const v = sail(boss), d = flat(target.location, boss.pos), { dimension } = boss;
    if (t < WINDUP - 8 && d > 0.1) run.dir = { x: (target.location.x - boss.pos.x) / d, z: (target.location.z - boss.pos.z) / d };
    const { dir } = run;
    if (t < WINDUP + DASH) boss.turnTo({ x: boss.pos.x + dir.x * 10, z: boss.pos.z + dir.z * 10 }, t < WINDUP ? 9 : 4);
    if (t < WINDUP) {
      brake(boss, 0.8);
      slide(boss);
      if (t % 4 === 0) fx.ring(dimension, "drop", sea(boss, boss.pos, 0.5), 10, { n: 26, grow: -13, ticks: 10, size: 0.28, color: 0xbfe8ff });
      if (t !== WINDUP - 10) return;
      const far = flat(boss.pos, basin(boss, { x: boss.pos.x + dir.x * 16, z: boss.pos.z + dir.z * 16 }));
      for (let s = 4; s <= far + 2; s += 4.5) fx.circle(dimension, sea(boss, { x: boss.pos.x + dir.x * s, z: boss.pos.z + dir.z * s }, 0.05), RUSH * 0.75, 10, { color: SEA, sprite: "water" });
      return;
    }
    if (t >= WINDUP + DASH) {
      brake(boss, 0.86);
      return void slide(boss);
    }
    if (t === WINDUP) {
      run.left = 16;
      boss.shake(30, 0.35, 12);
      splash(boss, sea(boss), 3, 40);
    }
    const step = Math.min(1.1, run.left);
    run.left -= step;
    [v.x, v.z] = [dir.x * step, dir.z * step];
    if (slide(boss)) run.left = 0;
    // Bugwelle vor ihm, der Strahl hinter ihm
    splash(boss, sea(boss, { x: boss.pos.x + dir.x * 5.5, z: boss.pos.z + dir.z * 5.5 }), 2.5, 12, 6);
    if (t % 2) fx.spray(dimension, "water", sea(boss, { x: boss.pos.x - dir.x * 5, z: boss.pos.z - dir.z * 5 }, 0.8), { x: -dir.x, y: 0.25, z: -dir.z }, { n: 14, speed: 12, spread: 3, size: 0.55 });
    for (const e of boss.around(sea(boss), RUSH, 7)) {
      if (run.hit.has(e.id)) continue;
      const side = (e.location.x - boss.pos.x) * -dir.z + (e.location.z - boss.pos.z) * dir.x >= 0 ? 1.2 : -1.2;
      boss.hit([e], { damage: 19.5, once: run.hit });
      boss.fling(e, { x: -dir.z * side + dir.x * 0.9, y: 0.6, z: dir.x * side + dir.z * 0.9 });
      boss.sound(`${VOICE}.slam`, 2.5, 1.1, e.location);
    }
  },
});

/** Ausbruch aus der Tiefe: Er taucht ab – nur Blasen und ein dunkler Schatten verraten ihn –, ein Blasenring warnt, dann bricht er unter seinem Ziel hervor. */
const DIVE = 22, WARN = 64, ERUPT = 82, BREACH = 6.5;
const breach = art({
  name: "breach", clip: "dive", ticks: 112, drift: false, weight: boss => (since(boss, "breach") >= 3 ? 1 : 0),
  start: boss => boss.say("dive", 4.5, 0.9),
  tick(boss, target, t, run) {
    const { data, dimension } = boss, v = sail(boss), c = run.at ?? sea(boss);
    if (t <= DIVE) {
      data.sink = smooth(t / DIVE);
      brake(boss, 0.85);
      if (t % 3 === 0) {
        foam(boss, sea(boss), 6 + t * 0.12);
        bubbles(boss, sea(boss), 5, 14);
      }
      return void slide(boss);
    }
    if (t < WARN) {
      const goal = basin(boss, target.location), x = goal.x - boss.pos.x, z = goal.z - boss.pos.z, d = Math.hypot(x, z), f = d < 1e-3 ? 0 : Math.min(0.55, d * 0.18) / d;
      data.sink = 1;
      v.x += (x * f - v.x) * 0.25;
      v.z += (z * f - v.z) * 0.25;
      slide(boss);
      if (d > 0.5) boss.turnTo(goal, 6);
      if (t % 3 === 0) {
        bubbles(boss, sea(boss), 2.6, 12);
        fx.flat(dimension, "fill", sea(boss, boss.pos, 0.04), 4.6, 4.6, 5, { color: 0x0a1420, alpha: 0.5, glow: false });
      }
      return;
    }
    if (t === WARN) {
      run.at = sea(boss);
      fx.circle(dimension, sea(boss, boss.pos, 0.05), BREACH, ERUPT - WARN, { color: SEA, sprite: "water" });
      boss.say("dive", 3.5, 0.6);
    }
    if (t < ERUPT) {
      brake(boss, 0.6);
      slide(boss);
      if (t % 3 === 0) {
        bubbles(boss, c, BREACH, 20);
        foam(boss, c, BREACH * rand(0.5, 1), { up: 2.4 });
      }
      return;
    }
    if (t === ERUPT) erupt(boss);
    const e = t - ERUPT;
    data.sink = e < 5 ? 1 - 1.3 * (e + 1) / 5 : e < 22 ? -0.3 * (1 - smooth((e - 5) / 17)) : 0;
    slide(boss);
  },
});
function erupt(boss) {
  const c = sea(boss);
  boss.gesture("breach");
  boss.sound(`${VOICE}.breach`, 5, 0.9, c);
  spout(boss, c, BREACH, 20, 26);
  fx.wave(boss.dimension, sea(boss, c, 0.15), 2, BREACH * 1.8, 14, { color: FOAM, sprite: "water" });
  splash(boss, sea(boss, c, 2), 5, 70, 10);
  fx.shake(boss.dimension, c, 60, 0.7, 30);
  for (const e of boss.around(c, BREACH + 0.5, 12)) if (e.location.y > c.y - 8) boss.hit([e], { damage: 22.5, push: [0.9, 1.35], from: c });
}

/** Geysirfeld: Er schlägt aufs Wasser, rings um seine Feinde brodelt es – dann schießen Geysire empor. Verwundet lässt er gleich ein zweites Feld folgen. */
const JET = 2.4, BOIL = 20;
const geyser = art({
  name: "geyser", ticks: 88, drift: 0.25, weight: boss => (wounded(boss) ? 2 : 1),
  tick(boss, target, t, run) {
    const { dimension } = boss;
    if (t < 14) boss.turnTo(target.location, 8);
    if (t === 10) {
      const f = boss.forward;
      boss.say("slam", 3.5, 0.85);
      splash(boss, sea(boss, { x: boss.pos.x + f.x * 7, z: boss.pos.z + f.z * 7 }), 3, 44, 7);
      boss.shake(30, 0.3, 10);
    }
    if (t === 14 || t === 46 && wounded(boss)) {
      const l = target.location, more = enraged(boss) ? 5 : 3, a0 = Math.random() * Math.PI * 2;
      run.at = [sea(boss, l)];
      for (let i = 0; i < more; i++) {
        const a = a0 + i * Math.PI * 2 / more + rand(-0.3, 0.3), r = rand(3.6, 7);
        run.at.push(sea(boss, { x: l.x + Math.cos(a) * r, z: l.z + Math.sin(a) * r }));
      }
      // auch unter den anderen im Ring brodelt es
      for (const e of boss.around(boss.home, RING, 24).filter(e => e.id !== target.id && e.typeId === "minecraft:player").slice(0, 3)) run.at.push(sea(boss, e.location));
      for (const at of run.at) fx.circle(dimension, sea(boss, at, 0.05), JET, BOIL, { color: SEA, sprite: "water" });
      boss.sound("BUBBLE_COLUMN_UPWARDS_AMBIENT", 3, 0.7, run.at[0]);
      run.when = t + BOIL;
    }
    if (t < run.when && t % 4 === 0) for (const at of run.at) bubbles(boss, at, JET * 0.7, 6);
    if (t !== run.when) return;
    const hit = new Set();
    run.at.forEach((at, i) => {
      fx.pillar(dimension, at, JET * 0.8, 13, 24, 0x7fd8ff, i > 2);
      splash(boss, sea(boss, at, 1), JET * 0.5, 16, 8);
      if (i < 3) boss.sound(`${VOICE}.geyser`, 3, rand(0.9, 1.1), at);
      for (const e of boss.around(at, JET + 0.4, 14)) if (e.location.y > at.y - 3 && !hit.has(e.id)) {
        boss.hit([e], { damage: 13.5, once: hit });
        boss.fling(e, { x: rand(-0.2, 0.2), y: 1.3, z: rand(-0.2, 0.2) });
      }
    });
  },
});

// ------------------------------------------------------------------------------------------------------------ Tentakelkäfig
/** Zeiten eines Arms (KrakenTentacleEntity): So lange bricht er hervor, bis dahin zieht der Käfig sich zusammen, jetzt schlagen sie zu, dann versinken sie. */
const RISE = 14, CLOSED = 54, CRUSH = 62, SINK = 70, LIFE = 86, WIDE = 8, TIGHT = 2.6, CUT = 8;
/** Sieben Arme brechen im Kreis aus dem Wasser (einer fehlt – die Lücke), kreisen und ziehen sich zusammen. Ein harter Schlag trennt einen ab. */
function spring(boss, c) {
  const { dimension } = boss, gap = Math.floor(Math.random() * 8), spin = (Math.random() < 0.5 ? 1 : -1) * (enraged(boss) ? 2.4 : 1.8) * RAD, a0 = Math.random() * Math.PI * 2, arms = [];
  for (let i = 0; i < 8; i++) {
    if (i === gap) continue;
    const last = new Map(), where = age => {
      const r = WIDE + (TIGHT - WIDE) * smooth((age - RISE) / (CLOSED - RISE)), a = a0 + i * Math.PI / 4 + spin * Math.min(age, CRUSH);
      return { x: c.x + Math.cos(a) * r, y: c.y - 0.5, z: c.z + Math.sin(a) * r };
    }, at = where(0);
    const arm = prop(boss, "kraken_tentacle", at, {
      kind: "arm", life: LIFE, yaw: yawOf({ x: c.x - at.x, z: c.z - at.z }),
      tick(p, age) {
        if (p.cut) return;
        p.go(where(age));
        p.face(yawOf({ x: c.x - p.to.x, z: c.z - p.to.z }));
        if (age === 2) splash(boss, sea(boss, p.at), 0.8, 16);
        else if (age > RISE && age < SINK && age % 7 === i % 7) fx.burst(dimension, "drop", { x: p.at.x, y: p.at.y + rand(2, 6), z: p.at.z }, { n: 3, radius: 0.6, speed: 0.3, lift: -6, size: 0.2 });
        if (age < RISE / 2 || age > CRUSH - 4) return;
        // wer ihn berührt, wird zurück in den Käfig gestoßen
        for (const e of boss.around({ ...p.at, y: p.at.y + 3.5 }, 1.5, 4)) {
          if (age - (last.get(e.id) ?? -99) < 15) continue;
          last.set(e.id, age);
          boss.hit([e], { damage: 6 });
          boss.push(e, { x: 2 * e.location.x - c.x, y: 0, z: 2 * e.location.z - c.z }, 0.9, 0.35);
          boss.sound(`${VOICE}.grab`, 1.5, 1.3, e.location);
        }
      },
      hit(p, hit) {
        if (p.cut || p.age < 4 || p.age >= SINK) return;
        const m = { x: p.at.x, y: p.at.y + 3, z: p.at.z }, off = hit.amount >= CUT;
        ink(boss, m, off ? 1 : 0.5, off ? 26 : 8);
        boss.sound(`${VOICE}.hurt`, off ? 3 : 1.2, off ? 1.25 : 1.6, m);
        if (!off) return;
        // abgeschlagen: Der Arm zuckt zurück und versinkt – und der Kraken spürt es
        p.cut = true;
        p.stage(1);
        p.life = p.age + 14;
        splash(boss, sea(boss, p.at), 0.9, 20);
        passOn(p, hit, 0.5);
      },
    });
    if (arm) arms.push(arm);
  }
  fx.castCircle(dimension, sea(boss, c, 0.1), WIDE, CRUSH, SEA);
  boss.sound(`${VOICE}.tentacle`, 4.5, 0.9, c);
  boss.after(CRUSH - 14, () => arms.some(p => p.valid && !p.cut) && fx.circle(dimension, sea(boss, c, 0.05), 3.4, 14, { color: SEA, sprite: "water" }));
  boss.after(CRUSH, () => crush(boss, c, arms.filter(p => p.valid && !p.cut).length));
}
/** Sie schlagen in der Mitte zusammen – je mehr man abgeschlagen hat, desto schwächer. */
function crush(boss, c, alive) {
  if (!alive) return;
  const strength = 0.4 + 0.6 * alive / 7;
  boss.sound(`${VOICE}.slam`, 5, 0.7, c);
  splash(boss, sea(boss, c, 0.5), 2.5, 60, 8);
  fx.wave(boss.dimension, sea(boss, c, 0.15), 1, 7, 10, { color: FOAM, sprite: "water" });
  fx.shake(boss.dimension, c, 30, 0.5 * strength, 16);
  for (const e of boss.around(c, 3.4, 8)) if (e.location.y > c.y - 3) {
    boss.hit([e], { damage: 24 * strength, afflict: v => give(v, "slowness", 60, 2) });
    drag(e, { x: 0, y: -0.4, z: 0 });
  }
}
const cage = art({
  name: "cage", ticks: 102, drift: 0.25, weight: boss => (enraged(boss) ? 2 : wounded(boss) ? 1 : 0),
  start: boss => boss.say("grab", 3.5, 0.6),
  tick(boss, target, t, run) {
    if (t < 12) {
      boss.turnTo(target.location, 8);
      run.at = sea(boss, target.location);
      if (t % 4 === 1) foam(boss, run.at, WIDE, { up: 0.4 });
    }
    if (t === 12) spring(boss, run.at);
  },
});

// ------------------------------------------------------------------------------------------------------------ Der Boss
/** Ringsum schäumt das Wasser; schwimmt er, schiebt er eine Bugwelle vor sich her und zieht Kielwasser hinter sich. */
function wash(boss) {
  const v = sail(boss), speed = Math.hypot(v.x, v.z), { dimension, pos } = boss, a = Math.random() * Math.PI * 2, r = rand(5.5, 8.5), f = boss.forward;
  fx.burst(dimension, "water", sea(boss, { x: pos.x + Math.cos(a) * r, z: pos.z + Math.sin(a) * r }, 0.4), { n: 4, radius: 0.8, speed: 1.6, lift: 1, size: 0.3 });
  if (boss.age % 12 === 0) fx.burst(dimension, "glow", { x: pos.x + rand(-4, 4), y: pos.y + rand(3, 14), z: pos.z + rand(-4, 4) }, { n: 2, radius: 0.5, speed: 0.2, lift: 0.4, size: 0.18, ticks: 30, color: GLOW });
  if (speed < 0.03) return;
  const p = (along, side) => sea(boss, { x: pos.x + f.x * along - f.z * side, z: pos.z + f.z * along + f.x * side }, 0.35);
  fx.line(dimension, "water", p(6.4, -4.5), p(6.4, 4.5), { n: 4 + speed * 40, ticks: 12, size: 0.36, spread: 0.6, up: 1.4 });
  fx.burst(dimension, "cloud", p(-rand(7, 12), rand(-3.5, 3.5)), { n: 3, radius: 1.2, speed: 0.3, size: 0.6, ticks: 20 });
}

defineBoss("kingdomsatwar:kraken", {
  name: "boss.kingdomsatwar.kraken", title: "boss.kingdomsatwar.kraken.title", bar: "kraken", music: "beast", element: "water", voice: VOICE, color: GLOW,
  reach: RING, tall: 24, phases: [0.67, 0.34], chain: false, patience: 600, xp: 550, floats: true, berth: 0, ...STEADY,
  /** Wie in Java: 32, verwundet 26, in der Raserei 18 Ticks und bis zu 16 mehr. (Das Gerüst kürzt Pausen mit sinkendem Leben; das ist hier ausgeglichen.) */
  pause(boss) {
    const low = [32, 26, 18][boss.phase - 1] / (1 - 0.8 * boss.rage);
    return [low, low + 16 / (1 - 0.65 * boss.rage)];
  },
  attacks: [slam, sweep, grab, inky, whirl, call, wave, charge, breach, geyser, cage],
  fury: { element: "water", attacks: ["beams", "rain"], voice: "roar" }, sky: SKY.reef,
  onPhase(boss) {
    boss.pose("enraged", enraged(boss));
    boss.after(1, () => boss.force("call"));
  },
  move(boss, target) {
    swim(boss, target, 1);
    gaze(boss, target);
  },
  linger(boss) {
    swim(boss, undefined, 0.5);
    gaze(boss);
  },

  /** Tief unten trifft ihn nichts. Hält er jemanden fest, zählt jeder Treffer für dessen Freiheit. */
  guard(boss, hit) {
    if (boss.data.sink > 0.4) return void (hit.cancel = true);
    if (boss.run.victim) boss.run.hurt += hit.raw;
    return hit.amount;
  },
  tick(boss) {
    const { data } = boss, v = sail(boss), swims = Math.hypot(v.x, v.z) > 0.05 && !(data.sink > 0.5);
    if (swims !== data.swims) boss.pose("swim", (data.swims = swims));
    // unterbrochen in der Tiefe: Er kommt wieder herauf
    if (data.sink && boss.fighting && boss.attack?.name !== "breach") data.sink = Math.abs(data.sink) < 0.02 ? 0 : data.sink * 0.85;
    if (boss.age % 4 === 0 && !(data.sink > 0.5) && boss.state !== "sleep") wash(boss);
  },

  // Er liegt tief im Schlund: Blasen, Beben, dann bricht er in einer Wassersäule durch die Oberfläche und brüllt
  awaken: {
    ticks: 100,
    start(boss) {
      // (aus dem Ei unter Wasser gerufen: Auch dann steigt er an der Oberfläche empor)
      for (let i = 0; i < 90 && boss.dimension.getBlock(boss.home)?.isLiquid; i++) boss.home.y = Math.floor(boss.home.y) + 1;
      boss.setMode("ghost");
      Object.assign(boss.data, { sink: 1, sea: boss.home.y });         // (auch die Zornangriffe geschehen auf dem Wasser, nicht am Meeresgrund)
      boss.place({ ...boss.home, y: boss.home.y - DEPTH }, 180);
      boss.sound(`${VOICE}.rise`, 5, 0.8, boss.home);
    },
    tick(boss, t) {
      const { dimension, home } = boss;
      boss.data.sink = 1 - smooth((t - 10) / 60);
      slide(boss);
      if (t % 3 === 0 && t < 80) {
        bubbles(boss, home, 5, 22);
        foam(boss, home, 6 + t * 0.08);
      }
      if (t === 10) fx.castCircle(dimension, home, 11, 70, SEA);
      if (t === 30) {
        boss.sound(`${VOICE}.wave`, 4, 0.7, home);
        fx.shake(dimension, home, 64, 0.45, 30);
      }
      if (t === 56) {
        spout(boss, home, 7, 14, 22);
        splash(boss, { ...home, y: home.y + 2 }, 6, 70, 9);
      }
      if (t !== 72) return;
      boss.gesture("roar");
      boss.sound(`${VOICE}.roar`, 5, 0.8, home);
      fx.shake(dimension, home, 70, 0.6, 36);
    },
    end: boss => void (boss.data.sink = 0),
  },
  // Niemand mehr im Ring: Er sinkt zurück in den Schlund
  goHome: boss => boss.setState("slumber"),
  slumber: {
    ticks: 40, vanish: true,
    tick(boss, t) {
      if (t === 1) {
        boss.say("wave", 3, 1.2);
        boss.gesture("dive");
        clearProps(boss);
      }
      boss.data.sink = smooth(t / 40);
      brake(boss, 0.8);
      slide(boss);
      if (t % 4 === 0) bubbles(boss, sea(boss), 4, 24);
    },
  },
  onLoad(boss) {
    boss.data.sea = level(boss);
    boss.data.sink = clamp((level(boss) - boss.pos.y) / DEPTH, 0, 1);
    boss.pose("enraged", enraged(boss));
  },

  // Im Tod erschlaffen seine Arme, und er sinkt in einer Wolke aus Tinte hinab; die Beute treibt auf dem Wasser
  onFall(boss) {
    clearProps(boss);
    brake(boss, 0);
    boss.data.fell = Math.max(0, boss.data.sink ?? 0);
  },
  lootAt: boss => sea(boss, boss.pos, 0.6),
  death: {
    ticks: 110,
    tick(boss, t) {
      boss.data.sink = Math.max(boss.data.fell ?? 0, t / 110 * 0.9);
      slide(boss);
      if (t === 1) boss.say("death", 5, 0.9);
      if (t % 4 === 0) {
        ink(boss, sea(boss, boss.pos, 2), 3, 14);
        bubbles(boss, sea(boss), 3.4, 14);
      }
      if (t === 55) boss.dismiss();
      if (t !== 104) return;
      const c = sea(boss);
      spout(boss, c, 7, 10, 22);
      splash(boss, c, 5, 70, 8);
      fx.shake(boss.dimension, c, 60, 0.5, 24);
    },
  },
});
