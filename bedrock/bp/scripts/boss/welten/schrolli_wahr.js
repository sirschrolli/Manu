// Die Künste der Wahren Gestalt: Weltenwurf, Supernova (hinter eine Säule!), Urknall, Sternbild, Doppelklinge, Jüngstes Gericht, Augenstrahlen,
// Kometensturz, Weltenriss, Neuschöpfung (durch Schaden unterbrechen!) und das Schwarze Loch.
import { clear, fx, give, middle, wallAt } from "../core/index.js";
import { actionbar, t as text } from "../../core/text.js";
import { dist, flat, lerp, rand, randInt } from "../../core/vec.js";
import { conceal } from "./common.js";
import { touches } from "./props.js";
import { cut } from "./schrolli_himmel.js";
import {
  AMBER, COSMIC, CYAN, DISC, EMBER, GOLD, HEX, HOLY, STAR, SUN, WHITE, WORLDS, above, almighty, along, around, art, at, burst, circle, dirOf, fissure, eyes, gather, glare, grown, headline, hole, hover, inBall,
  keepNear, lead, light, plus, pull, raised, rake, ray, ring, sample, slow, snd, sparks, speak, steer, truly, warnPillar, word, yawTo, turnBy,
} from "./schrolli_licht.js";

const RAD = Math.PI / 180;

/** Glühende Erde: Wer darin steht, brennt. */
export function scorch(boss, p, radius, ticks) {
  circle(boss, p, radius, ticks, EMBER);
  boss.during(ticks, i => {
    if (i % 10) return;
    boss.hit(boss.around(p, radius, 2), { damage: 3 / boss.power, cause: "magic", afflict: e => e.setOnFire(2, true) });
    fx.disc(boss.dimension, "flame", p, radius * 0.8, { n: 12, up: 1.4, ticks: 14, size: 0.4 });
  });
}

/** Weltenwurf: Drei Welten entstehen über ihm – Glut, Eis, Erde oder Leere – und er schleudert sie auf seine Gegner. */
const COLOR = { [WORLDS[0]]: EMBER, [WORLDS[1]]: CYAN, [WORLDS[2]]: GOLD, [WORLDS[3]]: COSMIC };
const planets = art("planets", 19, 132, {
  weight: boss => (truly(boss) ? 3 : 0),
  start(boss, target, run) {
    run.held = [];
    run.first = randInt(0, 3);
  },
  tick(boss, target, t, run) {
    keepNear(boss, target, 14, 10);
    if (t === 6 || t === 18 || t === 30) {
      const k = (t - 6) / 12;
      run.held.push(world_(boss, WORLDS[(k + run.first) % 4], k));
      snd(boss, "planet", 3, 0.8 + k * 0.15);
    }
    if (t !== 46 && t !== 66 && t !== 86) return;
    const k = (t - 46) / 20, foes = boss.foes.all(), prey = foes[k % Math.max(1, foes.length)] ?? target;
    if (!run.held[k]?.valid) return;
    run.held[k].hurl(lead(boss, prey, 16));
    snd(boss, "wings", 3, 0.7);
  },
});
/** Eine Welt: wächst über ihm und kreist; geschleudert fliegt sie im Bogen und schlägt ein. */
function world_(boss, look, slot) {
  const s = grown(boss), orbit = i => {
    const a = (slot * 120 + i * 3) * RAD;
    return { x: boss.pos.x + Math.cos(a) * 4.4 * s, y: boss.pos.y + 6.6 * s + 1.5, z: boss.pos.z + Math.sin(a) * 4.4 * s };
  };
  const p = light(boss, look, orbit(0), {
    size: 0.15, kind: "welt", life: 260,
    tick(q, i) {
      if (!q.v) return q.go(orbit(i));
      q.v.y -= 0.04;
      const next = { x: q.at.x + q.v.x, y: q.at.y + q.v.y, z: q.at.z + q.v.z }, far = Math.hypot(q.v.x, q.v.y, q.v.z);
      const wall = wallAt(q.dimension, q.at, { x: q.v.x / far, y: q.v.y / far, z: q.v.z / far }, far + 0.6);
      if (wall !== undefined || i - q.since > 120 || boss.foes.all().some(e => touches(e, q.at, next, 1.5))) {
        crashing(boss, look, wall === undefined ? next : lerp(q.at, next, Math.min(1, wall / far)));
        return q.remove();
      }
      q.go(next);
      if (i % 2 === 0) fx.burst(q.dimension, { [WORLDS[0]]: "flame", [WORLDS[1]]: "snow", [WORLDS[3]]: "void" }[look] ?? "star", q.at, { n: 6, radius: 1, speed: 0.6, size: 0.45, ticks: 16 });
    },
  });
  if (!p) return undefined;
  p.grow(1);
  p.hurl = mark => {
    const ticks = Math.max(14, Math.round(flat(mark, p.at) / 1.1));
    p.kind = "wurf";
    p.since = p.age;
    p.v = { x: (mark.x - p.at.x) / ticks, y: (mark.y - p.at.y) / ticks + 0.02 * ticks, z: (mark.z - p.at.z) / ticks };
    circle(boss, mark, 5.5, ticks, COLOR[look]);
  };
  return p;
}
/** Der Einschlag einer Welt: je nach Art Glut, Frost, ein gewaltiger Stoß oder Schwerelosigkeit. */
function crashing(boss, look, p) {
  const kind = WORLDS.indexOf(look), color = COLOR[look];
  boss.shake(60, 0.8, 14);
  snd(boss, "impact", 6, rand(0.7, 0.9), p);
  fx.blast(boss.dimension, raised(p, 1), true);
  fx.wave(boss.dimension, boss.ground(p, 3, 12), 2, 15, 24, { color: HEX[color], sprite: "star" });
  burst(boss, raised(p, 0.6), 5.5, 24, color, {
    least: 0.35, away: kind === 2 ? 2 : 0.8, up: kind === 2 ? 0.9 : 0.4, sound: undefined,
    afflict: [e => e.setOnFire(6, true), e => give(e, "slowness", 80, 2), undefined, e => give(e, "levitation", 30, 1)][kind],
  });
  if (kind === 0) scorch(boss, boss.ground(p, 3, 12), 4, 80);
}

/** Supernova: Eine Sonne wächst über ihm – wer nicht hinter einer Säule Schutz sucht oder weit genug flieht, verbrennt. */
const NOVA = 140;
const supernova = art("supernova", 20, 178, {
  weight: 0,
  tick(boss, target, t, run) {
    above(boss, t > NOVA ? 10 : 22, 0.06, 0.6);
    turnBy(boss, 2);
    if (t === 1) {
      speak(boss, "sun");
      snd(boss, "charge", 5, 0.5);
      headline(boss, "§6§l", word("nova"), ["§e", word("nova.hint")], 60);
    }
    if (t === 10) run.sun = light(boss, SUN, at(boss, 0, 9, 0), { size: 0.6, kind: "sonne", life: 140 });
    if (t > 10 && t < NOVA) {
      const k = (t - 10) / 130, p = at(boss, 0, 9 + 3 * k, 0);
      run.sun?.go(p);
      if (t % 4 === 0) {
        run.sun?.grow(0.6 + 5.4 * k * k);
        gather(boss, p, 16, 16, HEX[GOLD]);
      }
      if (t % 20 === 0) {
        circle(boss, boss.ground(boss.arena, 2, 12), 40, 20, AMBER);
        snd(boss, "tick", 3, 0.6 + k);
      }
      if (t === 76) snd(boss, "charge", 5, 0.9);
      if (t === 122) boss.pose("flash");
    }
    if (t !== NOVA) return;
    const p = run.sun?.valid ? run.sun.at : at(boss, 0, 12, 0);
    boss.pose("flash", false);
    snd(boss, "supernova", 8, 1);
    boss.shake(120, 1.2, 30);
    for (let k = 0; k < 4; k++) glare(boss, { x: p.x + rand(-3, 3), y: p.y + rand(-3, 3), z: p.z + rand(-3, 3) }, k % 2 ? AMBER : WHITE, 16, 12);
    sparks(boss, p, 60, 5, 22);
    fx.wave(boss.dimension, boss.ground(boss.arena, 2, 12), 4, 60, 40, { color: HEX[WHITE], sprite: "star" });
    for (const e of boss.foes.all()) {
      const eye = middle(e, 0.9), d = dist(eye, p), f = d < 40 ? 1 : Math.max(0, 1 - (d - 40) / 70);
      if (!clear(boss.dimension, p, eye)) {
        if (e.typeId === "minecraft:player") actionbar(e, "§a", word("nova.covered"));
        continue;
      }
      if (f) boss.hit([e], { damage: 60 * f, cause: "magic", push: [1.5 * f, 0.5 * f], from: p, afflict: v => v.setOnFire(5, true) });
    }
    run.sun?.remove();
  },
  stop: boss => boss.pose("flash", false),
});

/** Urknall: Ein Wirbel in der Mitte zieht alles an – dann zerbirst alles in einem neuen Anfang. */
const BANG = 110;
const genesis = art("genesis", 21, 158, {
  weight: boss => (truly(boss) && (boss.data.sinceBang ?? 99) > 5 ? 1 : 0),
  start: boss => (boss.data.sinceBang = 0),
  tick(boss, target, t) {
    const g = boss.ground(boss.arena, 2, 12), hub = raised(g, 2);
    above(boss, 12, 0.06, 0.6);
    if (t === 1) {
      speak(boss, "beginning");
      snd(boss, "charge", 5, 0.4);
    }
    if (t === 24) {
      hole(boss, raised(g, 3), { size: 6, life: 88 });
      circle(boss, g, 14, 86, EMBER);
      snd(boss, "orb", 6, 0.5);
    }
    if (t >= 30 && t < BANG) {
      const k = (t - 30) / 80;
      if (t % 2 === 0) for (const e of boss.foes.all()) {
        const d = dist(middle(e), hub);
        if (d < 56 && d > 0.6) pull(boss, e, hub, (0.025 + 0.085 * k) * (0.6 + 0.4 * (1 - d / 56)) * 2);
      }
      if (t % 4 === 0) gather(boss, hub, 18, 18, HEX[t % 8 ? COSMIC : WHITE]);
      if (t % 20 === 0) snd(boss, "orb", 4, 0.5 + k * 0.5);
    }
    if (t !== BANG) return;
    snd(boss, "supernova", 7, 1.3);
    boss.shake(100, 1.1, 26);
    for (let k = 0; k < 4; k++) glare(boss, raised(hub, k), k % 2 ? WHITE : COSMIC, 12, 10);
    sparks(boss, hub, 60, 4, 18, HEX[COSMIC]);
    fx.wave(boss.dimension, g, 2, 45, 36, { color: HEX[COSMIC], sprite: "star" });
    for (const e of boss.foes.all()) {
      const f = 1 - flat(e.location, hub) / 24;
      if (f > 0) boss.hit([e], { damage: 34 * (0.35 + 0.65 * f), cause: "magic", push: [0.5 + 2.4 * f, 0.6], from: hub });
    }
  },
});

/** Sternbild: Sterne erscheinen um das Ziel, dünne Linien zeigen, wo – dann verbinden sie Strahlen aus Licht. */
const constellation = art("constellation", 22, 128, {
  weight: boss => (truly(boss) ? 2 : 0),
  tick(boss, target, t, run) {
    keepNear(boss, target, 15, 11);
    if (t === 8) {
      // die erste Linie geht nah an ihm vorbei: Stehenbleiben hilft nicht
      const l = target.location, a = rand(0, 360), first = [a, a + rand(165, 195)].map(turn => raised(boss.ground(plus(l, dirOf(turn), rand(4, 8)), 4, 24), rand(0.7, 1.5)));
      run.stars = [...first, ...Array.from({ length: 7 }, () => raised(around(boss, l, 14, 2), rand(0.7, 2.6)))];
      for (const p of run.stars) light(boss, STAR, p, { size: 1, kind: "stern", life: 104 });
      snd(boss, "star", 3, 1.2);
    }
    if (t === 40 || t === 56) {
      const warn = t === 40, p = run.stars, pairs = [...p.slice(1).map((b, i) => [p[i], b]), [p[0], p[4]], [p[2], p[7]], [p[3], p[8]]];
      run.rays = pairs.map(([a, b], i) => ray(boss, i % 2 ? CYAN : COSMIC, a, b, { width: warn ? 0.12 : 0.75, life: warn ? 16 : 54 }));
      snd(boss, warn ? "charge" : "beam", 3, warn ? 1.4 : 1.2);
    }
    if (t > 56 && t < 110) for (const p of run.rays) if (p?.valid) rake(boss, p.from, p.till, 0.45, 14, { rest: 12, seen: run.seen });
    if (t === 110) for (const p of run.stars) {
      glare(boss, p, CYAN, 2.4);
      sparks(boss, p, 8, 0.3, 3, HEX[CYAN]);
    }
  },
});

/** Doppelklinge: Zwei Heiligenscheine kreisen in einer Spirale – weit hinaus und wieder zurück. */
const twins = art("twin_halos", 23, 124, {
  weight: boss => (truly(boss) ? 2 : 0),
  tick(boss, target, t, run) {
    if (t === 1) {
      run.mark = boss.ground(lerp(target.location, boss.pos, 0.5), 6, 48);
      snd(boss, "charge", 3, 1.6);
    }
    steer(boss, raised(run.mark, 9), 0.06, 0.6);
    boss.turnTo(target.location, 10);
    if (t !== 16) return;
    conceal(boss, "halo");
    snd(boss, "halo", 4, 0.8);
    const c = raised(run.mark, 1.1), LIFE = 94;
    for (const phase of [0, 180]) {
      const way = i => {
        const r = 3 + 18 * Math.sin(Math.PI * Math.min(1, i / LIFE)), a = (phase + i * 7) * RAD;
        return { x: c.x + Math.cos(a) * r, y: c.y, z: c.z + Math.sin(a) * r };
      };
      const p = light(boss, DISC, way(0), {
        kind: "scheibe", life: LIFE,
        tick(q, i) {
          const next = way(i);
          if (i % 14 === 0) q.struck = new Set();
          cut(boss, q, next, 16);
          q.go(next);
          if (i % 12 === 0) snd(boss, "halo", 1.2, 1.4, next);
          if (i % 2 === 0) fx.ring(q.dimension, "star", q.at, 1.3, { n: 5, ticks: 9, size: 0.24, color: HEX[GOLD] });
        },
        end: () => conceal(boss, "halo", false),
      });
      if (p) p.struck = new Set();
    }
  },
});

/** Das Jüngste Gericht: hoch über dem Hof ruft er einen Regen aus Säulen des Lichts herab – überall. */
const apocalypse = art("apocalypse", 24, 212, {
  weight: 0,
  tick(boss, target, t) {
    above(boss, 24, 0.06, 0.6);
    turnBy(boss, 1.5);
    if (t === 1) {
      speak(boss, "last_judgment");
      headline(boss, "§c§l", word("apocalypse"), undefined, 50);
      snd(boss, "judgment", 6, 0.5);
    }
    if (t < 30 || t > 190 || t % 3) return;
    const [e] = Math.random() < 0.4 ? sample(boss, 1) : [], spot = e ? around(boss, e.location, 4) : around(boss, boss.arena, 42);
    warnPillar(boss, spot, 2.6, 24, 18, t % 2 ? COSMIC : GOLD, 40);
  },
});

/** Augenstrahlen: Aus seinen Augen fahren zwei Strahlen über den Boden, gegenläufig, mal nah, mal fern. */
const eyeBeams = art("eye_beams", 25, 138, {
  weight: boss => (truly(boss) ? 2 : 0),
  tick(boss, target, t, run) {
    hover(boss, target, 15, 11);
    slow(boss, 0.6);
    if (t === 1) {
      snd(boss, "charge", 4, 1);
      run.aim = target.location;
    }
    boss.turnTo(run.aim, t < 30 ? 10 : 4);
    if (t < 30) {
      if (t % 4 === 0) glare(boss, eyes(boss), t % 8 ? COSMIC : CYAN, 1.2 + t * 0.04, 5);
      return;
    }
    // sie fegen von beiden Seiten herüber, wandern dabei vor und zurück – und kreuzen sich dort, wo sein Ziel stand
    const k = (t - 30) / 88, far = Math.max(6, Math.min(30, flat(boss.pos, run.aim)) + 7 * Math.sin((t - 74) * 0.09)), from = eyes(boss), g = { ...boss.pos, y: boss.arena.y }, base = yawTo(boss.pos, run.aim);
    const ends = [base - 70 + 140 * k, base + 70 - 140 * k].map(a => boss.ground(plus(g, dirOf(a), far), 6, 48));
    if (t === 30) {
      snd(boss, "beam", 5, 1.3);
      run.rays = ends.map((b, i) => ray(boss, i ? CYAN : COSMIC, from, b, { width: 1, life: 90 }));
    }
    if (t < 118) ends.forEach((b, i) => {
      run.rays[i]?.span(from, raised(b, 0.1));
      if (t % 4 === 0) rake(boss, from, b, 1.5, 9, { rest: 4, seen: run.seen, burn: 3 });
      if (t % 2 === 0) fx.burst(boss.dimension, "glow", raised(b, 0.3), { n: 5, radius: 0.5, speed: 2, lift: 1, size: 0.36, ticks: 12, color: HEX[i ? CYAN : COSMIC] });
    });
    if (t === 118) run.rays.forEach(p => p?.remove());
  },
});

/** Kometensturz: Er schießt in den Himmel – ein Kreis am Boden – und stürzt wie ein Komet darauf herab. */
const comet = art("comet", 26, 118, {
  weight: boss => (truly(boss) ? 2 : 0),
  tick(boss, target, t, run) {
    const { dimension } = boss;
    if (t < 36) {
      boss.vel = { x: 0, y: Math.min(1.6, 0.3 + t * 0.06), z: 0 };
      if (t === 1) snd(boss, "wings", 5, 0.6);
      if (t % 2 === 0) fx.burst(dimension, "star", boss.pos, { n: 8, radius: 0.9, speed: 1, size: 0.32, color: HEX[HOLY] });
      return;
    }
    if (t === 36) {
      run.mark = lead(boss, target, 14);
      run.from = raised(run.mark, 48);
      boss.place(run.from);
      circle(boss, run.mark, 6.5, 34, EMBER);
      if (target.typeId === "minecraft:player") actionbar(target, "§6", word("comet"));
      return;
    }
    if (t <= 70) {
      along(boss, run.from, raised(run.mark, 0.3), ((t - 36) / 34) ** 2);
      fx.burst(dimension, "flame", raised(boss.pos, 3), { n: 12, radius: 1.3, speed: 1.4, size: 0.7, ticks: 20 });
      fx.burst(dimension, "star", raised(boss.pos, 3), { n: 5, radius: 1, speed: 1, size: 0.36, ticks: 20 });
      if (t === 50) snd(boss, "star", 5, 0.5);
    }
    if (t === 70) {
      const m = run.mark;
      snd(boss, "impact", 7, 0.6);
      snd(boss, "blast", 5, 0.7);
      boss.shake(90, 1.1, 22);
      glare(boss, raised(m, 1), AMBER, 9);
      glare(boss, raised(m, 2), WHITE, 7);
      fx.blast(dimension, raised(m, 0.5), true);
      sparks(boss, raised(m, 0.5), 60, 2.4, 9, HEX[EMBER]);
      for (const e of inBall(boss, raised(m, 1), 7.5)) {
        const d = flat(e.location, m), close = d < 3.2;
        boss.hit([e], { damage: close ? 34 : 20 * Math.max(0.1, 1 - d / 7.5), cause: close ? undefined : "magic", push: [2 * (1 - d / 8) + 0.3, 0.7], from: m });
      }
      ring(boss, m, { size: 3, speed: 0.7, life: 40, damage: 12, color: EMBER });
      for (let k = 0; k < 6; k++) fissure(boss, m, plus(m, dirOf(k * 60 + 15), 11), EMBER, 1.1, 50);
    }
    if (t > 70) t > 76 ? steer(boss, raised(run.mark, 10), 0.06, 0.6) : slow(boss, 0);
  },
});

/** Weltenriss: Sechs Risse laufen strahlenförmig von ihm aus über den Boden – dann bricht Licht aus ihnen. Zweimal. */
const split = art("world_split", 27, 100, {
  weight: boss => (truly(boss) ? 2 : 0),
  tick(boss, target, t, run) {
    keepNear(boss, target, 9, 7);
    if (t === 1) snd(boss, "charge", 3, 0.7);
    if (t === 24 || t === 58) {
      const g = boss.ground(boss.pos, 2, 48), base = yawTo(g, target.location) + (t === 58 ? 30 : 0);
      run.lines = Array.from({ length: 6 }, (_, k) => [g, boss.ground(plus(g, dirOf(base + k * 60), 28), 6, 48)]);
      run.lines.forEach(([a, b], k) => fissure(boss, a, b, k % 2 ? HOLY : COSMIC, 1.3, 44));
      snd(boss, "impact", 3, 1.2);
    }
    if (t !== 38 && t !== 72) return;
    for (const [a, b] of run.lines) {
      for (const e of boss.foes.all()) {
        const l = e.location, x = b.x - a.x, z = b.z - a.z, s = x * x + z * z || 1, k = Math.max(0, Math.min(1, ((l.x - a.x) * x + (l.z - a.z) * z) / s));
        if (l.y > a.y + 1.5 || l.y < a.y - 2 || Math.hypot(l.x - a.x - x * k, l.z - a.z - z * k) > 1.4) continue;
        boss.hit([e], { damage: 16, cause: "magic" });
        boss.fling(e, { x: 0, y: 0.9, z: 0 });
      }
      for (let s = 0.12; s < 1; s += 0.2) fx.column(boss.dimension, "star", lerp(a, b, s), 0.7, 3, { n: 12, up: 6, ticks: 16, size: 0.34, color: HEX[HOLY] });
    }
    snd(boss, "pillar", 4, 1.1);
  },
});

/** Neuschöpfung: Er erschafft sich neu, seine Leiste füllt sich. Genug Schaden unterbricht ihn: Er stürzt, taumelt und nimmt dann mehr Schaden. */
const recreation = art("recreation", 28, 172, {
  weight: 0,
  start(boss, target, run) {
    boss.data.channel = 0;
    run.limit = boss.body.health * 0.035 * Math.max(1, boss.foes.all().filter(e => e.typeId === "minecraft:player").length);
  },
  tick(boss, target, t, run) {
    above(boss, 6, 0.06, 0.5);
    if (t === 1) {
      speak(boss, "anew");
      boss.pose("flash"), boss.pose("ascension");
      snd(boss, "heal", 5, 0.8);
    }
    if (boss.data.channel >= run.limit) {
      if (!run.broken) boss.after(1, () => boss.fighting && boss.force("stunned"));
      run.broken = true;
      return;
    }
    if (t >= 20 && t <= 150) {
      if (t % 10 === 0) {
        boss.heal(boss.health.effectiveMax * 0.012);
        snd(boss, "heal", 2.5, 1 + (t - 20) / 260);
        boss.announce("§d", text("entity.kingdomsatwar.schrolli.recreation", Math.min(99, Math.round(boss.data.channel / run.limit * 100))));
        const g = boss.ground(boss.arena, 2, 12);
        fx.flat(boss.dimension, "circle", g, 7, 7, 12, { color: HEX[COSMIC], spin: 60, alpha: 0.95 });
        fx.flat(boss.dimension, "fill", raised(g, 0.03), 7 * (t - 20) / 130, 7 * (t - 10) / 130, 12, { color: HEX[COSMIC], alpha: 0.4, glow: false });
      }
      if (t % 3 === 0) gather(boss, raised(boss.pos, 4), 10, 10, HEX[COSMIC]);
    }
    if (t === 152) glare(boss, raised(boss.pos, 4), COSMIC, 9);
  },
  stop(boss) {
    boss.pose("flash", false), boss.pose("ascension", false);
  },
});
/** Unterbrochen: Er stürzt zu Boden, kniet und ist verwundbarer. */
const stunned = art("stunned", 48, 80, {
  plain: true, where: "any", weight: 0,
  tick(boss, target, t, run) {
    const g = boss.ground(boss.pos, 2, 48);
    if (t === 1) {
      snd(boss, "stun", 5, 1);
      speak(boss, "impossible");
      boss.announce("§6", word("stunned"));
    }
    boss.vel = { x: 0, y: Math.max(g.y - boss.pos.y, -Math.min(1.2, 0.2 + t * 0.06)), z: 0 };
    if (!run.down && boss.pos.y - g.y < 0.4) {
      run.down = true;
      boss.shake(40, 0.6, 12);
      snd(boss, "land", 4, 0.8);
      fx.ring(boss.dimension, "dust", raised(g, 0.2), 2, { n: 26, grow: 6, up: 1.5, size: 0.6, ticks: 18 });
    }
    if (t % 6 === 0) fx.burst(boss.dimension, "spark", raised(boss.pos, 3.5), { n: 6, radius: 1, speed: 2, size: 0.3 });
  },
});

/** Schwarzes Loch: Es wandert seinem Ziel nach und zieht alles an; wer in seinen Kern gerät, wird zermalmt. Am Ende zerbirst es weithin. */
const LAST = 124, PULL = 24;
const blackHole = art("black_hole", 41, 150, {
  weight: boss => (almighty(boss) ? 2 : truly(boss) ? 1 : 0),
  tick(boss, target, t, run) {
    keepNear(boss, target, 17, 12);
    if (t === 1) {
      snd(boss, "orb", 5, 0.45);
      run.mark = raised(lead(boss, target, 14), 3);
      run.hole = hole(boss, run.mark, { size: 1, life: LAST + 6 });
    }
    if (t < LAST) {
      const k = Math.min(1, t / 34);
      if (t % 5 === 0 && t <= 35) run.hole?.grow(1 + 4.8 * k);
      if (t > 24) {
        const want = raised(boss.ground(target.location, 3, 24), 3), d = dist(want, run.mark), step = almighty(boss) ? 0.14 : 0.1;
        if (d > 0.3) run.mark = lerp(run.mark, want, Math.min(step, d) / d);
        run.hole?.go(run.mark);
      }
      if (t > 16 && t % 2 === 0) for (const e of boss.foes.all()) {
        const d = dist(middle(e), run.mark);
        if (d > PULL) continue;
        pull(boss, e, run.mark, (0.03 + 0.055 * k) * (0.5 + 0.5 * (1 - d / PULL)) * 2);
        if (d > 3.4 || (run.seen.get(e.id) ?? 0) > t) continue;
        run.seen.set(e.id, t + 10);
        boss.hit([e], { damage: 7, cause: "magic", afflict: v => give(v, "slowness", 30, 1) });
      }
      if (t % 4 === 0) gather(boss, run.mark, 10 + 8 * k, 12, HEX[COSMIC]);
      if (t % 24 === 0) snd(boss, "orb", 3, 0.5 + k * 0.3, run.mark);
      if (t === LAST - 20) {
        circle(boss, boss.ground(run.mark, 1, 24), 10, 20, COSMIC);
        snd(boss, "charge", 4, 1.4);
      }
    }
    if (t !== LAST) return;
    run.hole?.remove();
    boss.shake(70, 0.9, 18);
    fx.wave(boss.dimension, boss.ground(run.mark, 1, 24), 2, 35, 30, { color: HEX[COSMIC], sprite: "star" });
    snd(boss, "supernova", 5, 1.5, run.mark);
    burst(boss, run.mark, 10, 26, COSMIC, { least: 0.35, away: 2, up: 0.6, sound: undefined });
  },
});

export const TRUE_ARTS = [planets, supernova, genesis, constellation, twins, apocalypse, eyeBeams, comet, split, recreation, stunned, blackHole];
