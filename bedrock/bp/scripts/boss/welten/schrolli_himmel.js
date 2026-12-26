// Schrollis Künste in der Luft (alle Gestalten): Lichtspeere, Heiligenschein-Klinge, Säulen des Lichts, Sternenregen, Zepterschlag, Strahl der Schöpfung,
// Weltkugel, Federsturm, Göttliches Urteil, Seraphim, Lichtsprung, Schwingensturm, Sonnenrad, Engelschor, „Es werde Licht!“, stillstehende Zeit, Lichtkäfig.
import { fx, give, middle, over, spin } from "../core/index.js";
import { emit } from "../../core/bus.js";
import { actionbar, t as text } from "../../core/text.js";
import { dist, flat, lerp, rand } from "../../core/vec.js";
import { conceal } from "./common.js";
import { dart, prop, propsOf, touches } from "./props.js";
import { calling } from "./schrolli_seraph.js";
import { freeze, thaw } from "./schrolli_zeit.js";
import {
  AMBER, BOLT, COSMIC, CYAN, DISC, FEATHER, GLOBE, GOLD, HEX, HOLY, SHOT, WHITE, above, almighty, along, around, art, at, burst, circle, dirOf, dust, eyes, falling, fissure, form, gather, glare, grown, headline,
  highRing, hole, hover, inBall, keepNear, lead, light, orbHand, pillar, plus, pull, raised, rake, ray, ring, sample, scepter, slow, snd, sparks, speak, spear, steer, trail, truly, warnPillar, whiten, word, yawTo,
} from "./schrolli_licht.js";

const RAD = Math.PI / 180;

/** Lichtspeere: Hinter ihm erscheinen im Bogen sieben (elf) Speere und fliegen einer nach dem anderen. */
const lances = art("lances", 3, 72, {
  weight: boss => (truly(boss) ? 2 : 3),
  tick(boss, target, t) {
    keepNear(boss, target, 12, 8);
    const count = truly(boss) ? 11 : 7, i = t - 2;
    if (t === 1) snd(boss, "charge", 3, 1.3);
    if (i < 0 || i >= count) return;
    const a = (-78 + 156 * i / (count - 1)) * RAD, p = at(boss, Math.sin(a) * 4.4, 6 + Math.cos(a) * 1.8, -1.4);
    spear(boss, p, target, { wait: 20 + i * 3, damage: 14, speed: truly(boss) ? 2.4 : 2 });
    sparks(boss, p, 6, 0.2, 1);
    snd(boss, "spear", 1.4, 0.8 + i * 0.07, p);
  },
});

/** Heiligenschein-Klinge: Er wirft seinen Heiligenschein; der saust zum Ziel und kehrt zurück (in der Wahren Gestalt zwei). */
const halo = art("halo", 4, 90, {
  weight: 2,
  tick(boss, target, t) {
    keepNear(boss, target, 13, 8);
    if (t === 1) snd(boss, "charge", 2.5, 1.5);
    if (t !== 16) return;
    conceal(boss, "halo");
    const from = at(boss, 0, 5.6, -0.7), m = raised(target.location, 1), to = { x: m.x - from.x, y: m.y - from.y, z: m.z - from.z }, far = Math.min(42, Math.hypot(to.x, to.y, to.z) + 9);
    for (const spread of truly(boss) ? [-24, 24] : [0]) {
      const d = spin(to, spread * RAD), l = Math.hypot(d.x, d.y, d.z) || 1;
      disc(boss, from, { x: from.x + d.x / l * far, y: from.y + d.y / l * far, z: from.z + d.z / l * far }, 1.25, 14);
    }
    snd(boss, "halo", 3, 1);
  },
});
/** Ein Heiligenschein, der durch alles hindurch hinaus- und zurückfliegt; auf jedem Weg trifft er jeden einmal. */
function disc(boss, from, goal, speed, damage) {
  const home = () => boss.point(0, boss.body.height * 0.85, 0), back = p => p.remove();
  const p = light(boss, DISC, from, {
    kind: "scheibe", life: 140, end: back,
    tick(q, i) {
      const aim = q.back ? home() : goal, d = { x: aim.x - q.at.x, y: aim.y - q.at.y, z: aim.z - q.at.z }, l = Math.hypot(d.x, d.y, d.z), step = q.back ? speed * 1.15 : speed;
      if (!q.back && (l < step + 0.2 || i > 44)) {
        q.back = i;
        q.struck = new Set();
      } else if (q.back && (l < 2 || i - q.back > 80)) {
        q.remove();
        if (!propsOf(boss, "scheibe").length) conceal(boss, "halo", false);
        return;
      }
      const f = Math.min(1, step / (l || 1)), next = { x: q.at.x + d.x * f, y: q.at.y + d.y * f, z: q.at.z + d.z * f };
      cut(boss, q, next, damage);
      q.go(next);
      if (i % 2 === 0) fx.ring(q.dimension, "star", q.at, 1.3, { n: 5, ticks: 9, size: 0.24, color: HEX[GOLD] });
    },
  });
  if (p) p.struck = new Set();
}
/** Wen die Scheibe auf diesem Stück streift. */
export function cut(boss, q, next, damage) {
  for (const e of boss.foes.all()) {
    if (q.struck.has(e.id) || !touches(e, q.at, next, 1.3)) continue;
    boss.hit([e], { damage, cause: "magic", push: [0.9, 0.35], from: q.at, once: q.struck });
    sparks(boss, middle(e), 8, 0.3, 3);
  }
}

/** Säulen des Lichts: Warnkreise unter allen Gegnern und um sie herum – dann brechen Säulen hervor. Zwei, drei Wellen. */
const pillars = art("pillars", 5, 100, {
  weight: 2,
  tick(boss, target, t) {
    keepNear(boss, target, 14, 10);
    if (t !== 6 && t !== 40 && !(truly(boss) && t === 70)) return;
    snd(boss, "charge", 2.5, 0.9);
    const radius = truly(boss) ? 3.2 : 2.6;
    for (const e of sample(boss, 6)) {
      warnPillar(boss, lead(boss, e, 8), radius, 28, 16, HOLY);
      for (let k = 0; k < 2; k++) warnPillar(boss, around(boss, e.location, 7, 3.5), radius, 28, 16, GOLD);
    }
  },
});

/** Sternenregen: Arme empor – Sterne stürzen auf leuchtende Kreise, über den ganzen Hof. */
const starfall = art("starfall", 6, 112, {
  weight: 2,
  tick(boss, target, t) {
    if (t <= 14) keepNear(boss, target, 14, 10);
    else slow(boss, 0.8);
    if (t === 1) snd(boss, "charge", 3, 1.1);
    if (t < 20 || t > 94 || t % (truly(boss) ? 2 : 3)) return;
    const [e] = Math.random() < 0.6 ? sample(boss, 1) : [];
    let mark;
    if (e) {
      const l = e.location, v = e.getVelocity();
      mark = boss.ground({ x: l.x + v.x * 14 + rand(-3, 3), y: l.y, z: l.z + v.z * 14 + rand(-3, 3) }, 4, 48);
    } else mark = around(boss, boss.arena, 34);
    circle(boss, mark, 2.4, falling(boss, mark, { size: 1.3, damage: 12, radius: 2.6 }), GOLD);
  },
});

/** Zepterschlag: Er stürzt herab und schlägt das Zepter in den Boden – ein Ring rollt los (springen!). */
const smite = art("smite", 7, 64, {
  weight: (boss, target, d) => (target.isOnGround || d < 20 ? 2 : 0),
  tick(boss, target, t, run) {
    if (t < 10) {
      steer(boss, raised(boss.pos, 3), 0.08, 0.5);
      boss.turnTo(target.location, 15);
      if (t === 1) snd(boss, "charge", 2.5, 0.8);
      return;
    }
    if (t === 10) {
      run.mark = lead(boss, target, 8);
      run.from = boss.pos;
      circle(boss, run.mark, 4.5, 24, AMBER);
    }
    if (t <= 34) {
      along(boss, run.from, raised(run.mark, 0.2), (Math.max(0, t - 10) / 24) ** 2);
      boss.turnTo(run.mark, 20);
      if (t % 2 === 0) fx.burst(boss.dimension, "star", raised(boss.pos, 3), { n: 4, radius: 0.7, speed: 1, size: 0.24, color: HEX[HOLY] });
    }
    if (t === 34) {
      const m = run.mark;
      snd(boss, "smite", 5, 0.9);
      snd(boss, "impact", 4, 0.8);
      boss.shake(50, 0.7, 14);
      glare(boss, raised(m, 1), WHITE, 6);
      sparks(boss, raised(m, 0.4), 50, 1.4, 6);
      fx.blast(boss.dimension, raised(m, 0.5));
      boss.hit(inBall(boss, raised(m, 1), 4.8), { damage: 22, push: [1.4, 0.6], from: m });
      ring(boss, m, { size: 2, speed: 0.55, life: 34, damage: 10 });
      for (let k = 0; k < 4; k++) fissure(boss, m, plus(m, dirOf(boss.yaw + 45 + k * 90), 9), GOLD, 0.9, 40);
    }
    if (t > 34) t > 40 ? steer(boss, raised(run.mark, 9), 0.06, 0.5) : slow(boss, 0);
  },
});

/** Strahl der Schöpfung: Aus dem Zepter fegt ein Strahl über den Boden (in der Wahren Gestalt zwei, gegenläufig). */
const sunbeam = art("sunbeam", 8, 128, {
  weight: 2,
  tick(boss, target, t, run) {
    hover(boss, target, 14, 10);
    slow(boss, 0.6);
    if (t === 1) {
      snd(boss, "charge", 3, 0.7);
      run.aim = target.location;
      run.dir = Math.random() < 0.5 ? 1 : -1;
      run.base = yawTo(boss.pos, run.aim);
      run.sweep = run.base - 55 * run.dir;
      run.rays = [];
    }
    if (t < 30) {
      boss.turnTo(run.aim, 10);
      if (t % 3 === 0) gather(boss, scepter(boss), 3, 5);
      return;
    }
    const reach = Math.max(8, Math.min(34, flat(boss.pos, run.aim))), g = { ...boss.pos, y: boss.arena.y };
    const spots = [[0, scepter(boss), run.sweep], ...(truly(boss) ? [[1, orbHand(boss), 2 * run.base - run.sweep]] : [])].map(([k, from, a]) => [k, from, boss.ground(plus(g, dirOf(a), reach), 6, 48)]);
    if (t === 30) {
      snd(boss, "beam", 4, 1);
      run.rays = spots.map(([k, from, to]) => ray(boss, k ? COSMIC : HOLY, from, to, { width: k ? 1.1 : 1.3, life: 84 }));
    }
    if (t < 112) {
      run.sweep += run.dir * 110 / 82;
      for (const [k, from, to] of spots) {
        run.rays[k]?.span(from, raised(to, 0.1));
        if (t % 4 === 0) rake(boss, from, to, 1.2, 7, { rest: 4, seen: run.seen, burn: 3 });
        if (t % 2 === 0) fx.burst(boss.dimension, k ? "glow" : "flame", raised(to, 0.3), { n: 5, radius: 0.5, speed: 2, lift: 1, size: 0.36, ticks: 12, color: k ? HEX[COSMIC] : undefined });
      }
      boss.turnTo(plus(boss.pos, dirOf(run.sweep)), 30);
      if ((t - 30) % 20 === 0) snd(boss, "beam", 3, 1);
    }
    if (t === 112) run.rays.forEach(p => p?.remove());
  },
});

/** Die Weltkugel: Er schleudert sie; wo sie anhält, wird sie zum Sog – und zerbirst in Licht. */
const PULL = 46;
const orb = art("orb", 9, 110, {
  weight: 2,
  tick(boss, target, t) {
    keepNear(boss, target, 12, 8);
    if (t === 1) snd(boss, "charge", 2.5, 1);
    if (t !== 18) return;
    conceal(boss, "orb");
    snd(boss, "orb", 3, 1.2);
    const mark = raised(lead(boss, target, 12), 1.8);
    light(boss, GLOBE, orbHand(boss), {
      kind: "kugel", life: 200,
      tick(q, i) {
        if (!q.since) {
          const d = { x: mark.x - q.at.x, y: mark.y - q.at.y, z: mark.z - q.at.z }, l = Math.hypot(d.x, d.y, d.z);
          if (l > 1.2 && i < 60) return q.fly({ x: d.x / l * 1.1, y: d.y / l * 1.1, z: d.z / l * 1.1 });
          q.since = i;
          q.grow(1.8);
          hole(boss, q.at, { size: 3.2, life: PULL + 2, kind: "sog" });
          circle(boss, boss.ground(q.at, 1, 24), 5.5, PULL, AMBER);
          snd(boss, "orb", 3.5, 0.7, q.at);
        }
        const k = (i - q.since) / PULL;
        if (i % 2 === 0) for (const e of inBall(boss, q.at, 13)) pull(boss, e, q.at, (0.03 + 0.07 * k) * (0.4 + 0.6 * (1 - dist(middle(e), q.at) / 13)) * 2, 0.5);
        if (i % 4 === 0) gather(boss, q.at, 7, 8);
        if (k < 1) return;
        burst(boss, q.at, 5.5, 20, WHITE);
        q.remove();
        conceal(boss, "orb", false);
      },
      end: () => conceal(boss, "orb", false),
    });
  },
});

/** Federsturm: die Schwingen weit – drei Wellen goldener Federn fächern auf die Gegner zu. */
const feathers = art("feathers", 10, 80, {
  weight: 2,
  tick(boss, target, t) {
    keepNear(boss, target, 12, 7);
    if (t === 1) snd(boss, "wings", 3, 0.8);
    if (t !== 18 && t !== 32 && t !== 46 && !(truly(boss) && t === 60)) return;
    const count = truly(boss) ? 18 : 14, m = raised(target.location, 1);
    for (let k = 0; k < count; k++) {
      const from = at(boss, (k % 2 ? -1 : 1) * rand(1.6, 5.6), rand(4.4, 6), -0.4), d = { x: m.x - from.x, y: m.y - from.y, z: m.z - from.z }, way = Math.max(1, Math.hypot(d.x, d.z));
      const f = spin({ x: d.x / way, y: d.y / way + rand(-0.06, 0.06), z: d.z / way }, (-50 + 100 * k / (count - 1) + rand(-3, 3)) * RAD);
      dart(boss, SHOT, from, f, 1.3, { kind: "feder", look: FEATHER, damage: 6, cause: "entityAttack", push: [0.2, 0.12], size: 0.3, life: 50,
        land: (p, end, foe) => foe && fx.burst(p.dimension, "star", end, { n: 5, radius: 0.1, speed: 2, size: 0.22, ticks: 10, color: HEX[GOLD] }) });
    }
    snd(boss, "feathers", 3, rand(0.9, 1.1));
  },
});

/** Göttliches Urteil: Ein Kreis heftet sich an ein Ziel; ist er gefüllt, fährt das Urteil herab – sein Schaden verteilt sich auf alle, die darin stehen. */
const judgment = art("judgment", 11, 100, {
  weight: boss => (boss.share < 0.7 || truly(boss) ? 2 : 0),
  tick(boss, target, t, run) {
    keepNear(boss, target, 14, 10);
    const { dimension } = boss;
    if (t === 8) {
      run.who = target;
      snd(boss, "judgment", 4, 0.7);
      const own = target.typeId === "minecraft:player";
      for (const player of boss.players(160)) actionbar(player, "§6", player.id === target.id ? word("judged_you") : text("entity.kingdomsatwar.schrolli.judged", own ? target.name : text(`entity.${target.typeId}.name`)));
    }
    if (t >= 8 && t < 64 && run.who.isValid) {
      const l = run.who.location, p = boss.ground(l, 1, 12), k = (t - 8) / 56;
      if (t % 4 === 0) {
        fx.flat(dimension, "circle", p, 3.2, 3.2, 6, { color: HEX[GOLD], alpha: 0.95, angle: t * 3, sink: 0.05 });
        fx.flat(dimension, "fill", raised(p, 0.03), 3.2 * k, 3.2 * Math.min(1, k + 0.07), 6, { color: HEX[HOLY], alpha: 0.5, sink: 0.05, glow: false });
        fx.ring(dimension, "star", raised(l, 2.5), 0.6, { n: 8, ticks: 7, size: 0.2, spin: 200, color: HEX[GOLD] });
      }
    }
    if (t === 64) {
      run.mark = boss.ground(run.who.isValid ? run.who.location : boss.target.location, 1, 12);
      circle(boss, run.mark, 3.4, 7, WHITE);
    }
    if (t !== 70) return;
    const m = run.mark, inside = boss.around(m, 3.5, 6);
    boss.hit(inside, { damage: 36 / Math.max(1, inside.length), cause: "magic" });
    for (const e of inside) boss.fling(e, { x: 0, y: 0.6, z: 0 });
    fx.pillar(dimension, m, 3.4, 60, 24, HEX[WHITE]);
    glare(boss, raised(m, 1.5), WHITE, 7);
    sparks(boss, raised(m, 1), 60, 1.8, 6);
    boss.shake(40, 0.6, 12);
    snd(boss, "judgment", 5, 1, m);
    emit("sky_mood", { dimension, flare: 1 });
    snd(boss, "pillar", 5, 0.6, m);
  },
});

/** Seraphim: Aus Licht formen sich Seraphlinge, die ihm beistehen. */
const seraphs = art("seraphs", 12, 64, {
  weight: boss => (boss.minionCount() < (truly(boss) ? 5 : 3) ? 1 : 0),
  tick(boss, target, t, run) {
    keepNear(boss, target, 13, 9);
    if (t === 1) {
      snd(boss, "choir", 3, 1.2);
      const count = Math.max(0, Math.min(truly(boss) ? 5 : 3, 8 - boss.minionCount()));
      run.points = Array.from({ length: count }, (_, k) => plus(boss.pos, dirOf(boss.yaw + k * 360 / count), 5.5, 2 + k % 2));
    }
    if (t < 30 && t % 5 === 0) for (const p of run.points) gather(boss, p, 2, 5, HEX[GOLD]);
    if (t !== 30) return;
    for (const p of run.points) calling(boss, p, target);
  },
});

/** Lichtsprung: Er zerfällt in Licht, erscheint hinter seinem Ziel, ein Fächer zeigt den Hieb, dann fegt er mit dem Zepter. (In Java steht er nur vier Ticks da, ehe er trifft.) */
const REAPPEAR = 10;
const blink = art("blink", 13, 48, {
  weight: 2,
  tick(boss, target, t) {
    if (t < 4) boss.turnTo(target.location, 20);
    if (t < REAPPEAR) slow(boss, t < 4 ? 0.8 : 0);
    if (t === 4) {
      boss.pose("flash");
      conceal(boss);
      glare(boss, raised(boss.pos, 3), WHITE, 7);
      sparks(boss, raised(boss.pos, 3), 50, 1.4, 5);
      snd(boss, "blink", 3, 1);
    }
    if (t === REAPPEAR) {
      boss.pose("flash", false);
      const l = target.location, look = target.getViewDirection?.() ?? dirOf(target.getRotation().y), d = Math.hypot(look.x, look.z) || 1;
      const p = raised(boss.ground(boss.inside({ x: l.x - look.x / d * 3.8 * grown(boss), y: l.y, z: l.z - look.z / d * 3.8 * grown(boss) }, 60), 4, 48), 0.3);
      boss.place(p, yawTo(p, l));
      conceal(boss, "all", false);
      glare(boss, raised(p, 3), WHITE, 7);
      snd(boss, "blink", 3, 1.4, p);
      fx.fan(boss.dimension, p, boss.forward, 82, 6 * grown(boss), 11, { color: HEX[GOLD], inner: 1 });
    }
    if (t === 20) {
      trail(boss, { tilt: 8, up: 1.4 });
      boss.hit(inBall(boss, raised(boss.pos, 1), 6 * grown(boss)).filter(e => flat(e.location, boss.pos) < 0.6 || boss.angleTo(e.location) < 82), { damage: 18, push: [1.3, 0.45] });
      snd(boss, "smite", 3, 1.4);
    }
    if (t > REAPPEAR) t > 24 ? steer(boss, raised(boss.pos, 6), 0.06, 0.45) : slow(boss, 0);
  },
});

/** Schwingensturm: Alle sechs Schwingen schlagen zugleich – ein Sturm wirft alles fort (Vorsicht am Rand!). */
const gale = art("gale", 14, 66, {
  weight: (boss, target, d) => (d < 14 ? 2 : 0),
  tick(boss, target, t) {
    keepNear(boss, target, 9, 5);
    if (t === 1) snd(boss, "wings", 3, 0.6);
    if (t < 30 && t % 4 === 0) gather(boss, raised(boss.pos, 4), 7, 7);
    if (t === 14) fx.circle(boss.dimension, boss.ground(boss.pos, 2, 48), 22, 16, { color: HEX[GOLD] });
    if (t !== 30) return;
    const c = boss.pos, g = boss.ground(c, 2, 48);
    snd(boss, "wings", 6, 0.5);
    snd(boss, "blast", 4, 0.5);
    boss.shake(40, 0.6, 14);
    for (const e of inBall(boss, c, 22)) {
      boss.hit([e], { damage: 6, cause: "magic", push: [0.6 + 2 * (1 - dist(e.location, c) / 22), 0.55], from: c });
    }
    for (let k = 1; k <= 3; k++) fx.ring(boss.dimension, "cloud", raised(g, 0.4 * k), 3 * k, { n: 18 * k, grow: 9, ticks: 14, size: 0.7 });
    fx.burst(boss.dimension, "leaf", raised(c, 4), { n: 40, radius: 3, speed: 7, lift: -1, size: 0.3, ticks: 34, color: HEX[HOLY], glow: true });
    fx.wave(boss.dimension, g, 2, 22, 20, { color: HEX[WHITE], sprite: "cloud" });
  },
});

/** Sonnenrad: Über der Mitte drehen sich sechs (acht) Strahlen dicht über dem Boden – springen oder ausweichen. */
const WHEEL = 36;
const sunwheel = art("sunwheel", 15, 172, {
  weight: boss => (boss.share < 0.7 || truly(boss) ? 1 : 0),
  tick(boss, target, t, run) {
    const hub = raised(boss.arena, 0.6), spokes = truly(boss) ? 8 : 6, end = k => plus(hub, dirOf(run.sweep + k * 360 / spokes), WHEEL);
    above(boss, 10, 0.06, 0.5);
    if (t === 1) {
      snd(boss, "charge", 4, 0.6);
      run.sweep = Math.random() * 360;
      run.dir = Math.random() < 0.5 ? 1 : -1;
      run.rays = [];
    }
    if (t === 12) for (let k = 0; k < spokes; k++) ray(boss, GOLD, hub, end(k), { width: 0.15, life: 18, kind: "strahl" });
    if (t === 30) {
      snd(boss, "beam", 5, 0.8);
      run.rays = Array.from({ length: spokes }, (_, k) => ray(boss, k % 2 ? GOLD : HOLY, hub, end(k), { width: 0.8, life: 124 }));
    }
    if (t > 30 && t < 152) {
      if (truly(boss) && t === 91) run.dir = -run.dir;
      run.sweep += run.dir * (truly(boss) ? 1.7 : 1.2);
      run.rays.forEach((p, k) => p?.span(hub, end(k)));
      (run.past ??= []).push(run.sweep);
      const was = run.past.at(-1 - fx.DELAY);            // (ein Strahl trifft, wenn man ihn bei sich sieht)
      if (was !== undefined) for (const e of boss.around(hub, WHEEL + 1, 3)) {
        const l = e.location;
        if (over(e, boss.arena.y, 1) || (run.seen.get(e.id) ?? 0) > t) continue;                      // drübergesprungen
        const d = flat(l, hub), a = yawTo(hub, l), off = Math.min(...Array.from({ length: spokes }, (_, k) => Math.abs((((a - was - k * 360 / spokes) % 360) + 540) % 360 - 180)));
        if (d > 1 && Math.sin(Math.min(90, off) * RAD) * d > 0.65) continue;                 // (so breit wie gezeichnet, samt dem Spieler: Sonst liefe er länger unter einem durch, als ein Sprung dauert)
        run.seen.set(e.id, t + 10);
        boss.hit([e], { damage: 9, cause: "magic" });
        boss.fling(e, { x: 0, y: 0.6, z: 0 });
      }
      boss.turnTo(plus(boss.pos, dirOf(run.sweep)), 30);
      if ((t - 30) % 30 === 0) snd(boss, "beam", 3, 0.8);
    }
    if (t === 152) run.rays.forEach(p => p?.remove());
  },
});

/** Engelschor: Ringe aus Klang – goldene dicht über dem Boden (springen!), türkise in Kopfhöhe (ducken!). */
const choir = art("choir", 16, 108, {
  weight: boss => (boss.share < 0.7 || truly(boss) ? 2 : 0),
  tick(boss, target, t) {
    keepNear(boss, target, 10, 6);
    const i = (truly(boss) ? [20, 34, 48, 62, 76, 90] : [20, 38, 56, 74]).indexOf(t);
    if (i < 0) return;
    const high = i % 2 === 1, g = boss.ground(boss.pos, 2, 48);
    if (high) highRing(boss, g, { size: 2, speed: 0.6, life: 52, damage: 12 });
    else ring(boss, g, { size: 2, speed: 0.6, life: 52, damage: 12 });
    snd(boss, "choir", 4, high ? 1.35 : 0.8);
  },
});

/** „Es werde Licht!“: Wer im Augenblick des Blitzes zu ihm hinsieht, ist geblendet und verbrannt. Wegsehen schützt. */
const FLASH = 56;
const word_ = art("word", 17, 86, {
  weight: boss => (boss.share < 0.4 || truly(boss) ? 2 : 0),
  tick(boss, target, t) {
    above(boss, 12, 0.05, 0.45);
    boss.turnTo(target.location, 8);
    if (t === 1) {
      boss.pose("flash");
      snd(boss, "charge", 4, 0.5);
    }
    if (t < FLASH && t % 3 === 0) gather(boss, raised(boss.pos, 4), 12, 12);
    if (t === 26) {
      speak(boss, "light");
      headline(boss, "§e§l", word("line.light"), ["§6", word("look_away")], 30);
    }
    if (t === FLASH) {
      const e = eyes(boss);
      for (let k = 0; k < 3; k++) glare(boss, e, WHITE, 9 + k * 3, 10);
      sparks(boss, e, 60, 2, 12, HEX[WHITE]);
      snd(boss, "word", 6, 1);
      for (const foe of boss.foes.all()) {
        if (foe.typeId !== "minecraft:player") {
          boss.hit([foe], { damage: 8, cause: "magic", afflict: v => give(v, "blindness", 60) });
          continue;
        }
        const head = foe.getHeadLocation(), look = foe.getViewDirection(), d = { x: e.x - head.x, y: e.y - head.y, z: e.z - head.z }, l = Math.hypot(d.x, d.y, d.z) || 1;
        if ((look.x * d.x + look.y * d.y + look.z * d.z) / l > 0.45 && boss.sees(foe)) {
          boss.hit([foe], { damage: 14, cause: "magic", afflict: v => give(v, "blindness", 100) && give(v, "slowness", 60, 1) });
          whiten(foe, { rise: 0, hold: 0.8, fall: 1.6 });
          actionbar(foe, "§e", word("blinded"));
        } else actionbar(foe, "§a", word("looked_away"));
      }
    }
    if (t === 62) boss.pose("flash", false);
  },
  stop: boss => boss.pose("flash", false),
});

/** Die Zeit steht still: Alle erstarren; er stellt Speere um jeden – wenn die Zeit weiterläuft, fliegen sie (weglaufen!). */
export const FREEZE = 20, RESUME = 84;
const timestop = art("timestop", 18, 132, {
  weight: boss => ((boss.share < 0.4 || truly(boss)) && (boss.data.sinceTime ?? 99) > 6 ? 1 : 0),
  start: boss => (boss.data.sinceTime = 0),
  tick(boss, target, t, run) {
    keepNear(boss, target, 12, 8);
    if (t === 1) {
      speak(boss, "time");
      snd(boss, "charge", 3, 0.5);
    }
    if (t === FREEZE) {
      snd(boss, "timestop", 6, 1);
      run.who = boss.foes.all();
      for (const e of run.who) freeze(e, RESUME - FREEZE);
      boss.announce("§7", word("time_stands"));
    }
    if (t > FREEZE && t < RESUME) {
      if ((t - FREEZE) % 10 === 0) snd(boss, "tick", 3, 1);
      const step = t - FREEZE - 6, per = truly(boss) ? 8 : 6, k = step / 4;
      if (step >= 0 && step % 4 === 0 && k < per) {
        run.who.slice(0, 6).forEach((e, n) => {
          if (!e.isValid) return;
          const a = (k * 360 / per + n * 37) * RAD, l = e.location, p = { x: l.x + Math.cos(a) * 5.5, y: l.y + 1.6 + k % 3 * 0.8, z: l.z + Math.sin(a) * 5.5 };
          spear(boss, p, e, { wait: RESUME + 6 + k * 3 - t, damage: 10, speed: 1.9 });
          sparks(boss, p, 5, 0.2, 1);
        });
        snd(boss, "spear", 1.5, 0.6 + k * 0.08);
      }
    }
    if (t !== RESUME) return;
    run.who.forEach(thaw);
    run.who = undefined;
    snd(boss, "time_resume", 6, 1);
    boss.announce("§6", word("time_runs"));
  },
  stop: (boss, run) => run.who?.forEach(thaw),
});

/** Lichtkäfig: Um jeden Gegner wachsen acht Stäbe und werden dicker – wer noch darin steht, wenn er sich schließt, verbrennt; dann zieht er sich zusammen. */
const CAGE = 3.4, SET = 10, LOCK = 48, CLOSE = 58;
const cage = art("light_cage", 40, 100, {
  weight: boss => (boss.share < 0.85 || truly(boss) ? 2 : 0),
  tick(boss, target, t, run) {
    keepNear(boss, target, 13, 9);
    if (t === 1) snd(boss, "charge", 3, 1.25);
    if (t === SET) {
      run.spots = sample(boss, almighty(boss) ? 8 : 6).map(e => boss.ground(e.location, 1, 24));
      run.bars = run.spots.map(c => {
        circle(boss, c, CAGE, LOCK - SET, HOLY);
        snd(boss, "pillar", 1.2, 1.6, c);
        return prop(boss, "lichtkaefig", c, { kind: "kaefig", life: CLOSE - SET + 4 });
      });
    }
    if (t === LOCK) {
      snd(boss, "halo", 3.5, 1.7);
      run.spots.forEach((c, i) => {
        if (run.bars[i]?.valid) run.bars[i].stage(1);
        glare(boss, raised(c, 2), GOLD, 5);
        boss.hit(boss.around(c, CAGE - 0.15, 4.5).filter(e => e.location.y > c.y - 1), { damage: 14, cause: "magic", afflict(e) {
          e.setOnFire(3, true);
          give(e, "slowness", 40, 2);
        } });
      });
    }
    if (t === CLOSE) for (const c of run.spots) pillar(boss, c, 2.2, 20, 14, HOLY);
  },
});

export const SKY_ARTS = [lances, halo, pillars, starfall, smite, sunbeam, orb, feathers, judgment, seraphs, blink, gale, sunwheel, choir, word_, timestop, cage];
