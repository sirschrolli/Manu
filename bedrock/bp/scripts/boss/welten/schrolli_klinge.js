// Schrolli am Boden, mit der Klinge aus Licht: Landung und Aufschwung, Klingenhieb, Lichtsicheln, Sturmlauf, Klingenwirbel, Himmelssturz, Schwingenwehr samt
// Gegenschlag, die Weltenklinge der Wahren Gestalt und der Sonnenspalter des Allmächtigen. Weiße Hiebe fängt ein Schild ab, goldene nicht.
import { fx, height, over, segmentDistance, stands, width } from "../core/index.js";
import { flat, lerp, rand, randInt } from "../../core/vec.js";
import {
  AMBER, COSMIC, EMBER, GOLD, HEX, HOLY, WHITE, almighty, along, art, at, circle, dirOf, dust, fissure, form, gather, glare, grown, hover, inBall, inCourt, lead, mustRise, pillar, plus, raised, ray, ring, sickle,
  snd, sparks, speakOnce, stance, steer, still, toward, trail, truly, walk, warnPillar, word, yawTo, turnBy,
} from "./schrolli_licht.js";

/** Reichweite der Klinge, waagerecht von seiner Mitte. */
const reach = boss => 7 * grown(boss);
const own = boss => [GOLD, COSMIC, EMBER][form(boss) - 1];
const pale = boss => [HOLY, COSMIC, EMBER][form(boss) - 1];
/** Wechselt die Haltung: am Boden mit Beinen und Klinge, oder schwebend. */
export function settle(boss, down) {
  const s = stance(boss);
  boss.setMode(down ? boss.still : "air");
  boss.pose("ground", down);
  boss.data.low = down;
  if (down) {
    s.low = 0;
    s.budget = 3 + randInt(0, 1) + form(boss) - 1;
  } else s.air = 0;
}

/**
 * Ein Hieb: trifft jeden vor ihm (`half` Grad um seinen Blick), bis `far` Blöcke weit, vom Boden bis über seinen Kopf. `gold`: geht durch alles.
 */
function cut(boss, far, half, damage, { gold, push, yaw = boss.yaw }) {
  const c = boss.pos, near = 1.6 * grown(boss);
  let n = 0;
  const reached = stands((l, e) => {
    const d = flat(l, c), turn = Math.abs(((yawTo(c, l) - yaw) % 360 + 540) % 360 - 180);
    return d <= far + width(e) * 0.5 && l.y >= c.y - 2.5 && (d <= near || turn <= half);
  });
  for (const e of boss.around(c, far + 1, boss.body.height + 1).filter(reached)) {
    const l = e.location;
    n += boss.hit([e], { damage, cause: gold ? "magic" : "entityAttack", push });
    fx.burst(boss.dimension, "star", { x: l.x, y: l.y + height(e) * 0.6, z: l.z }, { n: 7, radius: 0.3, speed: 4, size: 0.24, ticks: 10 });
  }
  return n;
}
/** Alle, die am Boden nah an der Strecke stehen. */
const onLine = (boss, a, b, wide, tall) => boss.foes.all().filter(stands(l => l.y - a.y < tall && l.y > a.y - 2.5 && segmentDistance({ x: l.x, y: a.y, z: l.z }, a, { ...b, y: a.y }) < wide));
/** Wirft sie zur Seite der Strecke. */
function aside(boss, foes, a, b, damage, strength, up, burn = 0) {
  const l = flat(a, b) || 1, side = { x: -(b.z - a.z) / l, z: (b.x - a.x) / l };
  for (const e of foes) {
    const s = (e.location.x - a.x) * side.x + (e.location.z - a.z) * side.z < 0 ? -1 : 1;
    boss.hit([e], { damage, cause: "magic" });
    boss.fling(e, { x: side.x * s * strength, y: up, z: side.z * s * strength });
    if (burn) e.setOnFire(burn, true);
  }
}
/** Dünne Linie am Boden: dort schlägt er gleich hin. */
const mark = (boss, a, b, ticks, color = AMBER, wide = 0.16) => ray(boss, color, raised(a, 0.15), raised(b, 0.15), { width: wide, life: ticks });

/** Landung: ein Warnkreis, der Sturz, der Einschlag (springen!); Beine und Klinge formen sich aus Licht. */
const LAND = 24;
const descend = art("descend", 29, 46, {
  plain: true,
  weight(boss, target) {
    const { air } = stance(boss), l = target.location, near = Math.abs(l.y - boss.ground(l, 3, 48).y) < 4;
    return near ? (air >= 4 ? 1000 : air >= 2 ? 6 : air >= 1 ? 2 : 0) : 0;
  },
  tick(boss, target, t, run) {
    if (t === 1) {
      snd(boss, "wings", 3, 0.8);
      const d = toward(boss, target.location);
      run.mark = inCourt(boss, boss.ground(plus(lead(boss, target, 10), d, -4 * grown(boss)), 4, 48));
      circle(boss, run.mark, 4.5, LAND, AMBER);
    }
    if (t < 8) {
      steer(boss, raised(boss.pos, 2.5), 0.08, 0.4);
      boss.turnTo(run.mark, 12);
      run.from = boss.pos;
      return;
    }
    if (t <= LAND) {
      along(boss, run.from, run.mark, ((t - 8) / (LAND - 8)) ** 2);
      boss.turnTo(run.mark, 20);
      if (t % 2 === 0) fx.burst(boss.dimension, "star", raised(boss.pos, 3), { n: 4, radius: 0.9, speed: 1, size: 0.26, color: HEX[HOLY] });
    }
    if (t === LAND) {
      const m = run.mark;
      settle(boss, true);
      snd(boss, "land", 5, 1);
      snd(boss, "impact", 3, 0.8);
      boss.shake(40, 0.6, 12);
      glare(boss, raised(m, 1), WHITE, 6);
      sparks(boss, raised(m, 0.5), 40, 1.8, 5);
      dust(boss, m, 3);
      boss.hit(inBall(boss, raised(m, 1), 4.5), { damage: 14, cause: "magic", push: [1.1, 0.7], from: m });
      ring(boss, m, { size: 2.5, speed: 0.6, life: 30, damage: 8 });
      for (let k = 0; k < 5; k++) fissure(boss, m, plus(m, dirOf(boss.yaw + 36 + k * 72), 6), GOLD, 0.7, 34);
      speakOnce(boss, "hand");
    }
    if (t === LAND + 3) {                                     // das Zepter wird zur Klinge
      const hand = at(boss, 0.95, 3.6, 1.2);
      snd(boss, "blade", 3, 1);
      glare(boss, hand, WHITE, 3);
      sparks(boss, hand, 24, 0.6, 3);
    }
    if (t > LAND) {
      still(boss);
      boss.turnTo(target.location, 8);
    }
  },
});

/** Aufschwung: Ein Schwingenschlag wirft alles zurück, und er hebt ab. */
const LIFT = 12;
const rise = art("rise", 30, 34, {
  plain: true, where: "ground", weight: (boss, target) => (mustRise(boss, target) ? 1000 : 0),
  tick(boss, target, t) {
    if (t === 1) snd(boss, "blade", 2.5, 0.75);
    boss.turnTo(target.location, 10);
    if (t < LIFT) {
      still(boss);
      if (t % 3 === 0) gather(boss, raised(boss.pos, 1), 5, 5);
      return;
    }
    if (t > LIFT) return hover(boss, target, 11, 8);
    const c = boss.pos;
    settle(boss, false);
    snd(boss, "wings", 4, 0.7);
    boss.hit(inBall(boss, raised(c, 1.5), 8), { damage: 4, cause: "magic", push: [1.4, 0.5], from: c });
    for (let k = 1; k <= 3; k++) fx.ring(boss.dimension, "cloud", raised(c, 0.3 * k), 2.5 * k, { n: 14 * k, grow: 6, ticks: 12, size: 0.6 });
    fx.burst(boss.dimension, "leaf", raised(c, 3), { n: 20, radius: 2, speed: 5, lift: -1, size: 0.28, ticks: 30, color: HEX[HOLY], glow: true });
    boss.vel = { x: 0, y: 0.9, z: 0 };
  },
});

/** Klingenhieb: schräge Schnitte (ein Schild fängt sie ab), zuletzt ein Spaltschlag: Eine goldene Linie zeigt ihn an, der Boden reißt auf. */
const strike = art("strike", 31, 80, {
  where: "ground", clip: "", weight: (boss, target, d) => (d < 10 * grown(boss) ? 4 : 0),
  start: boss => boss.gesture(truly(boss) ? "attack_31_wahr" : "attack_31"),
  tick(boss, target, t) {
    const hits = truly(boss) ? [16, 30, 44, 62] : [18, 36, 60], last = hits[hits.length - 1], far = reach(boss), i = hits.indexOf(t);
    if (t <= last && t < last - 14) {
      const lunge = hits.some(h => t >= h - 8 && t < h), d = flat(boss.pos, target.location);
      walk(boss, toward(boss, target.location), d > far * 0.55 ? (lunge ? 0.45 : 0.18) : 0);
      boss.turnTo(target.location, lunge ? 16 : 9);
    } else still(boss);
    if (hits.slice(0, -1).includes(t + 7)) snd(boss, "swing", 2, 1);
    if (t === last - 14) {
      snd(boss, "swing", 2, 0.8);
      mark(boss, boss.ground(boss.pos, 2, 12), boss.ground(plus(boss.pos, boss.forward, far + 12), 4, 24), 14);
    }
    if (i < 0) return;
    if (t !== last) {
      const right = i % 2 === 0;
      cut(boss, far, 75, 16, { push: [0.9, 0.35] });
      trail(boss, { tilt: right ? 24 : -24, right, up: 3.1 });
      snd(boss, "slash", 2.5, 1 + i * 0.04);
      return;
    }
    cut(boss, far + 1, 26, 22, { gold: true, push: [1.2, 0.6] });
    const tip = boss.ground(plus(boss.pos, boss.forward, far * 0.9), 4, 24), end = boss.ground(plus(boss.pos, boss.forward, far + 12), 4, 24);
    for (const e of onLine(boss, tip, end, 1.5, 1.2)) {
      boss.hit([e], { damage: 14, cause: "magic" });
      boss.fling(e, { x: 0, y: 0.7, z: 0 });
    }
    fissure(boss, tip, end, own(boss), 1.2, 40);
    fx.wave(boss.dimension, tip, 1, 8, 14, { color: HEX[GOLD], sprite: "star" });
    glare(boss, raised(tip, 0.6), WHITE, 4);
    sparks(boss, raised(tip, 0.4), 34, 1, 6);
    dust(boss, tip, 1.5, 10);
    trail(boss, { tilt: 90, up: 3.4 });
    boss.shake(30, 0.5, 10);
    snd(boss, "slash", 3, 0.85);
    snd(boss, "impact", 3, 0.9);
  },
});

/** Lichtsicheln: Aus der Klinge lösen sich Sicheln aus Licht und gleiten über den Boden – springen! */
const slashes = art("slashes", 32, 74, {
  where: "ground", clip: "", weight: (boss, target, d) => (d < 10 * grown(boss) ? 2 : 3),
  start: boss => boss.gesture(truly(boss) ? "attack_32_wahr" : "attack_32"),
  tick(boss, target, t) {
    const times = truly(boss) ? [16, 30, 44, 58] : [18, 34, 50], i = times.indexOf(t);
    walk(boss, toward(boss, target.location), flat(boss.pos, target.location) < 7 ? -0.16 : 0);
    boss.turnTo(target.location, 12);
    if (times.includes(t + 6)) snd(boss, "swing", 1.8, 1);
    if (i < 0) return;
    const yaw = yawTo(boss.pos, lead(boss, target, 6)), from = boss.ground(plus(boss.pos, dirOf(yaw), 2 * grown(boss)), 2, 12), right = i % 2 === 0;
    for (const k of truly(boss) ? [-1, 0, 1] : [0]) sickle(boss, raised(from, 0.1), yaw + k * 22, { span: truly(boss) ? 9 : 8, color: pale(boss) });
    trail(boss, { tilt: right ? 6 : -6, right, up: 1.3, size: 0.95 });
    snd(boss, "slash", 2.5, 0.95);
  },
});

/** Sturmlauf: Eine goldene Linie zeigt den Weg – dann stürmt er hindurch, die Klinge voran; hinter ihm bricht die Spur auf. */
const dash = art("dash", 33, 66, {
  where: "ground", clip: "", weight: (boss, target, d) => (d < 10 * grown(boss) ? (d >= 5 ? 1 : 0) : d < 28 ? 4 : 3),
  start: boss => boss.gesture(truly(boss) ? "attack_33_wahr" : "attack_33"),
  tick(boss, target, t, run) {
    const second = truly(boss) && t >= 34, go = second ? 42 : 20, end = second ? 52 : 31, { dimension } = boss;
    if (t === 1) snd(boss, "charge", 2.5, 0.8);
    if (t === go - 8) {
      const start = boss.pos, d = toward(boss, lead(boss, target, 6)), long = Math.max(12, Math.min(26, flat(start, target.location) + 7));
      boss.turnTo(plus(start, d, 5), 360);
      run.from = start;
      run.to = inCourt(boss, boss.ground(plus(start, d, long), 4, 48));
      run.hit = new Set();
      mark(boss, boss.ground(start, 2, 12), run.to, 8 + end - go, GOLD);
      circle(boss, run.to, 2.5, 8, AMBER);
    }
    if (t < go || t > end) {
      still(boss);
      if (t < 12 || (truly(boss) && t > 31 && t < 34)) boss.turnTo(lead(boss, target, 6), 14);
      return;
    }
    if (t === go) {
      snd(boss, "dash", 4, 1);
      glare(boss, raised(boss.pos, 2), WHITE, 5);
      dust(boss, boss.pos, 2, 10);
    }
    const k = (t - go) / (end - go), next = lerp(run.from, run.to, k), a = raised(boss.pos, 1), b = raised(next, 1), wide = 2.6 * grown(boss);
    boss.glide(next);
    for (const e of boss.foes.all()) {
      if (run.hit.has(e.id) || segmentDistance(raised(e.location, 0.5), a, b) > wide) continue;
      const dx = run.to.x - run.from.x, dz = run.to.z - run.from.z, l = Math.hypot(dx, dz) || 1, s = (e.location.x - run.from.x) * -dz + (e.location.z - run.from.z) * dx < 0 ? -1 : 1;
      boss.hit([e], { damage: 18, once: run.hit });
      boss.fling(e, { x: -dz / l * s * 1.3, y: 0.55, z: dx / l * s * 1.3 });
    }
    fx.burst(dimension, "star", raised(next, 2), { n: 8, radius: 1, speed: 1, size: 0.3, ticks: 14, color: HEX[own(boss)] });
    if (t !== end) return;
    snd(boss, "slash", 3, 0.9);
    const p = boss.ground(run.from, 2, 12), q = run.to, len = flat(p, q);
    fissure(boss, p, q, own(boss), 1, 34, 8);
    for (let d = 3; d < len; d += 3.5) warnPillar(boss, boss.ground(lerp(p, q, d / len), 4, 24), 1.6, 14, 12, pale(boss), 12);
  },
});

/** Klingenwirbel: Er wirbelt um sich und rückt dabei vor; zuletzt rollt ein Ring (springen!). */
const FROM = 16, TO = 46;
const whirl = art("whirl", 34, 64, {
  where: "ground", weight: (boss, target, d) => (d < 10 * grown(boss) ? 2 : 0),
  tick(boss, target, t, run) {
    const r = reach(boss) * 1.05, { dimension } = boss;
    if (t === 1) {
      snd(boss, "charge", 2, 0.9);
      circle(boss, boss.ground(boss.pos, 2, 12), r, FROM + 2, AMBER);
    }
    if (t < FROM) {
      still(boss);
      boss.turnTo(target.location, 10);
      if (t % 4 === 0) gather(boss, at(boss, 1.6, 3, 0.6), 3, 4);
      return;
    }
    if (t < TO) {
      turnBy(boss, truly(boss) ? 36 : 30);
      walk(boss, toward(boss, target.location), flat(boss.pos, target.location) > 3 ? 0.24 : 0);
      if ((t - FROM) % 5 === 0) {
        for (const e of boss.around(boss.pos, r + 0.4, boss.body.height)) {
          if (e.location.y < boss.pos.y - 2 || (run.seen.get(e.id) ?? 0) > t) continue;
          run.seen.set(e.id, t + 9);
          boss.hit([e], { damage: 10, push: [0.9, 0.3] });
        }
        trail(boss, { tilt: rand(-6, 6), right: false, up: 2.5 });
        fx.ring(dimension, "star", raised(boss.pos, 2.5 * grown(boss)), r * 0.85, { n: 26, ticks: 9, size: 0.3, spin: -500, color: HEX[own(boss)] });
      }
      if ((t - FROM) % 12 === 0) snd(boss, "whirl", 2.5, 1);
      return;
    }
    if (t === TO) {
      const g = boss.ground(boss.pos, 2, 12);
      ring(boss, g, { size: 2, speed: 0.6, life: 30, damage: 10, color: own(boss) });
      snd(boss, "impact", 3, 0.9);
      glare(boss, raised(g, 1), WHITE, 5);
      dust(boss, g, 2.5, 14);
    }
    still(boss);
    boss.turnTo(target.location, 6);
  },
});

/** Himmelssturz: Er springt hoch hinauf, hängt über seinem Ziel und stürzt mit der Klinge voran hinab. Danach steckt sie im Boden – jetzt zuschlagen! */
const LEAP = 10, APEX = 30, FALL = 40;
export const IMPACT = 46, STUCK = 74;
const plunge = art("plunge", 35, 86, {
  where: "ground", weight: 2,
  tick(boss, target, t, run) {
    if (t === 1) snd(boss, "wings", 2.5, 0.9);
    if (t < LEAP) {
      still(boss);
      return boss.turnTo(target.location, 12);
    }
    if (t === LEAP) {
      const s = boss.pos, l = target.location;
      run.from = s;
      run.top = { x: s.x + (l.x - s.x) * 0.6, y: s.y + 14, z: s.z + (l.z - s.z) * 0.6 };
      snd(boss, "wings", 4, 0.7);
      dust(boss, s, 2.5, 14);
      fx.ring(boss.dimension, "cloud", raised(s, 0.3), 3, { n: 22, grow: 7, ticks: 12, size: 0.6 });
    }
    if (t === APEX - 6) {
      run.mark = inCourt(boss, lead(boss, target, 14));
      circle(boss, run.mark, truly(boss) ? 6.5 : 5.5, IMPACT - t, AMBER);
    }
    if (t <= APEX) {
      const k = (t - LEAP) / (APEX - LEAP);
      along(boss, run.from, run.top, 1 - (1 - k) ** 2);
      boss.turnTo(target.location, 10);
    } else if (t < FALL) {
      boss.glide(raised(run.top, Math.sin((t - APEX) * 0.4) * 0.3));
      boss.turnTo(run.mark, 14);
      if (t % 3 === 0) gather(boss, at(boss, 0, 7, 0.6), 4, 6);
    } else if (t <= IMPACT) {
      along(boss, run.top, run.mark, ((t - FALL) / (IMPACT - FALL)) ** 2);
      fx.burst(boss.dimension, "star", raised(boss.pos, 4), { n: 8, radius: 1, speed: 1, size: 0.3, ticks: 10, color: HEX[HOLY] });
    }
    if (t === IMPACT) {
      const m = run.mark, n = truly(boss) ? 10 : 6, cracks = truly(boss) ? 8 : 6;
      snd(boss, "impact", 5, 0.7);
      snd(boss, "land", 4, 0.85);
      snd(boss, "slash", 3, 0.8);
      boss.shake(60, 0.9, 16);
      glare(boss, raised(m, 1), WHITE, 8);
      sparks(boss, raised(m, 0.5), 60, 1.8, 7, HEX[own(boss)]);
      fx.blast(boss.dimension, raised(m, 0.5));
      dust(boss, m, 3.5, 20);
      boss.hit(inBall(boss, raised(m, 1), truly(boss) ? 6.5 : 5.5), { damage: 26, cause: "magic", push: [1.2, 0.9], from: m });
      ring(boss, m, { size: 2.5, speed: 0.6, life: 40, damage: 10, color: own(boss) });
      for (let k = 0; k < cracks; k++) fissure(boss, m, plus(m, dirOf(boss.yaw + k * 360 / cracks), 9), own(boss), 1, 50);
      for (let k = 0; k < n; k++) warnPillar(boss, boss.ground(plus(m, dirOf(k * 360 / n + 15), 8.5), 4, 24), 1.8, 16, 14, pale(boss), 14);
      boss.announce("§6", word("stuck"));
    }
    if (t <= IMPACT) return;
    still(boss);
    if (t > STUCK) boss.turnTo(target.location, 6);
    else if (t % 4 === 0) sparks(boss, at(boss, 0.3, 0.4, 2.4), 3, 0.2, 1);
  },
});

/** Schwingenwehr: Was von vorn kommt, pariert er (und schlägt zurück); von hinten ist er ungeschützt. Zuletzt stößt er die Schwingen nach vorn. */
export const WEHR = 76;
const guard = art("guard", 36, WEHR, {
  where: "ground", weight: (boss, target, d) => (d < 10 * grown(boss) ? 2 : 0),
  tick(boss, target, t) {
    if (t === 1) {
      snd(boss, "guard", 3, 1);
      boss.announce("§e", word("guard"));
    }
    still(boss);
    boss.turnTo(target.location, 2.5);
    if (t % 5 === 0 && t < WEHR - 8) for (const k of [-3, -1, 1, 3]) fx.burst(boss.dimension, "star", plus(boss.pos, dirOf(boss.yaw + k * 16), 2.8 * grown(boss), (1.2 + Math.abs(k) * 0.5) * grown(boss)), { n: 2, radius: 0.3, speed: 0.4, size: 0.24, ticks: 12, color: HEX[HOLY] });
    if (t !== WEHR - 8) return;
    snd(boss, "wings", 3.5, 0.8);
    cut(boss, reach(boss) * 0.9, 70, 8, { gold: true, push: [1.6, 0.4] });
    fx.spray(boss.dimension, "cloud", at(boss, 0, 2, 2), boss.forward, { n: 26, speed: 9, spread: 5, size: 0.8, ticks: 14 });
  },
});
/** Die Klinge fängt den Hieb, Funken sprühen – und er schlägt zurück. */
export function parry(boss, attacker) {
  if (!boss.fighting || boss.attack?.name !== "guard" || !attacker.isValid) return;
  const p = at(boss, -0.2, 3.2, 1.6);
  snd(boss, "parry", 3, 1);
  glare(boss, p, WHITE, 4);
  sparks(boss, p, 34, 0.7, 7);
  boss.push(attacker, boss.pos, 0.5, 0.2);
  boss.data.foe = attacker;
  boss.force("counter", boss.target ?? attacker);
}
/** Gegenschlag: blitzschnell zum Angreifer und ein weiter, goldener Hieb. */
const counter = art("counter", 37, 30, {
  plain: true, where: "ground", weight: 0,
  tick(boss, target, t) {
    const foe = boss.data.foe?.isValid ? boss.data.foe : target;
    if (t <= 8) {
      walk(boss, toward(boss, foe.location), flat(boss.pos, foe.location) > reach(boss) * 0.6 ? 0.6 : 0);
      boss.turnTo(foe.location, t === 1 ? 360 : 30);
    } else still(boss);
    if (t === 5) snd(boss, "swing", 2.5, 1);
    if (t !== 8) return;
    cut(boss, reach(boss) + 0.5, 110, 20, { gold: true, push: [1.6, 0.5] });
    trail(boss, { right: false, tilt: -4, up: 3, color: WHITE });
    snd(boss, "slash", 3, 0.9);
    glare(boss, at(boss, 0, 3, 2), WHITE, 4);
  },
});

/** Weltenklinge: Sie wächst zu einer Klinge aus Weltall. Ein Rundschlag dicht über dem Boden (springen!), dann spaltet ein Hieb den Hof (ausweichen!). */
const WIDE = 22, SWEEP = 44, SWEPT = 62, WARN = 70, CHOP = 86, ERUPT = 98;
const worldBlade = art("world_blade", 38, 134, {
  where: "ground", weight: boss => (truly(boss) && stance(boss).low >= 1 ? 2 : 0),
  tick(boss, target, t, run) {
    still(boss);
    if (t === 1) {
      snd(boss, "charge", 4, 0.6);
      speakOnce(boss, "world_blade");
    }
    if (t === 6) snd(boss, "blade", 4, 0.7);
    if (t === 16) circle(boss, boss.ground(boss.pos, 2, 12), WIDE, SWEEP - 16, AMBER);
    if (t < SWEEP) {
      boss.turnTo(target.location, 6);
      if (t > 6 && t % 3 === 0) gather(boss, at(boss, 0.6, 14, 0.8), 5, 7, HEX[COSMIC]);
      return;
    }
    const c = boss.pos;
    if (t === SWEEP) {
      snd(boss, "beam", 3, 0.7);
      run.hit = new Set();
      run.path = [];
      run.blade = ray(boss, COSMIC, raised(c, 1), plus(c, boss.forward, WIDE, 1), { width: 1.1, life: SWEPT - SWEEP });
      // (sie trifft, wenn man sie bei sich sieht)
      boss.during(SWEPT - SWEEP + fx.DELAY, i => {
        const f = run.path[i - fx.DELAY];
        if (f) for (const e of boss.around(c, WIDE, 3)) {
          const l = e.location, d = flat(l, c);
          if (run.hit.has(e.id) || over(e, c.y, 1) || (d > 2 && ((l.x - c.x) * f.x + (l.z - c.z) * f.z) / d < 0.9)) continue;                // zu weit – oder drübergesprungen
          boss.hit([e], { damage: 20, cause: "magic", push: [1, 0.5], once: run.hit });
        }
      });
    }
    if (t < SWEPT) {
      turnBy(boss, 20);
      const f = boss.forward;
      run.path.push(f);
      run.blade?.span(raised(c, 1), plus(c, f, WIDE, 1));
      fx.line(boss.dimension, "star", plus(c, f, 3, 1), plus(c, f, WIDE, 1), { n: 16, size: 0.32, ticks: 9, spread: 0.2, color: HEX[t % 2 ? COSMIC : WHITE] });
      if ((t - SWEEP) % 6 === 0) snd(boss, "whirl", 3, 0.8);
      return;
    }
    if (t < WARN) boss.turnTo(target.location, 14);
    if (t === WARN) {
      run.a = boss.ground(c, 2, 12);
      run.b = boss.ground(plus(c, boss.forward, 34), 6, 48);
      mark(boss, run.a, run.b, CHOP - WARN, AMBER, 0.2);
      snd(boss, "swing", 3, 0.7);
    }
    if (t === CHOP) {
      const { a, b } = run, hit = plus(a, boss.forward, reach(boss));
      snd(boss, "slash", 4, 0.7);
      snd(boss, "impact", 5, 0.6);
      boss.shake(70, 0.9, 18);
      aside(boss, onLine(boss, a, b, 1.9, 3), a, b, 24, 1.2, 0.6);
      fissure(boss, a, b, COSMIC, 1.6, 60, ERUPT - CHOP);
      glare(boss, raised(hit, 1), WHITE, 7);
      sparks(boss, raised(hit, 0.5), 50, 1.5, 7, HEX[COSMIC]);
      dust(boss, hit, 2.5, 16);
      trail(boss, { tilt: 90, up: 3.4, size: 1.6 });
    }
    if (t === ERUPT) rip(boss, run.a, run.b, { first: 4, step: 3, radius: 1.8, height: 16, damage: 14, colors: [COSMIC, WHITE] });
  },
});
/** Aus einem Riss bricht Licht: Säulen in einer Reihe. */
function rip(boss, a, b, { first, step, radius, height: tall, damage, colors }) {
  const len = flat(a, b);
  for (let d = first, i = 0; d <= len; d += step, i++) pillar(boss, boss.ground(lerp(a, b, d / len), 4, 24), radius, tall, damage, colors[i % 2]);
}

/** Sonnenspalter: Drei Linien aus Glut zeigen den Weg – dann reißt die Erde auf, und Säulen aus Glut brechen hervor. Danach steht er kurz still. */
const sunCleave = art("sun_cleave", 47, 84, {
  where: "ground", weight: boss => (almighty(boss) ? (stance(boss).low >= 1 ? 4 : 2) : 0),
  tick(boss, target, t, run) {
    still(boss);
    if (t === 1) snd(boss, "charge", 4, 0.7);
    if (t < 16) boss.turnTo(target.location, 12);
    if (t > 4 && t < 34 && t % 3 === 0) gather(boss, at(boss, 0.6, 9, 0.6), 4, 6, HEX[EMBER]);
    if (t === 16) {
      run.a = boss.ground(boss.pos, 2, 12);
      run.ends = [-24, 0, 24].map(turn => boss.ground(plus(run.a, dirOf(boss.yaw + turn), 36), 6, 48));
      for (const b of run.ends) mark(boss, run.a, b, 18, EMBER, 0.24);
      snd(boss, "swing", 3, 0.6);
    }
    if (t === 34) {
      const { a } = run, hit = plus(a, boss.forward, reach(boss)), done = new Set();
      snd(boss, "slash", 4, 0.6);
      snd(boss, "impact", 6, 0.5);
      boss.shake(80, 1, 20);
      for (const b of run.ends) {
        const foes = onLine(boss, a, b, 2, 3).filter(e => !done.has(e.id));
        foes.forEach(e => done.add(e.id));
        aside(boss, foes, a, b, 22, 1.1, 0.6, 4);
        fissure(boss, a, b, EMBER, 1.5, 60, 10);
      }
      glare(boss, raised(hit, 1), WHITE, 7);
      sparks(boss, raised(hit, 0.5), 60, 1.6, 8, HEX[EMBER]);
      fx.wave(boss.dimension, hit, 2, 20, 26, { color: HEX[EMBER], sprite: "flame" });
      dust(boss, hit, 2.8, 18);
      trail(boss, { tilt: 90, up: 3.4, size: 1.2 });
    }
    if (t === 44) for (const b of run.ends) rip(boss, run.a, b, { first: 5, step: 3.5, radius: 1.8, height: 14, damage: 12, colors: [EMBER, GOLD] });
  },
});

export const BLADE_ARTS = [descend, rise, strike, slashes, dash, whirl, plunge, guard, counter, worldBlade, sunCleave];
