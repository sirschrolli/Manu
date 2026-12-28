// Asteria, die Sternenreiterin: die Letzte ihres Ordens, auf einem gepanzerten Sternenrochen, die Sternenlanze in der Hand. Sie kreist hoch über ihren
// Gegnern und stößt zum Angriff herab; unter halber Kraft sammelt sie das Licht der Sterne – Deckung suchen! (AsteriaEntity)
import { attack, clear, defineBoss, fx, give, groundY, middle, midst, phased, segmentDistance, stands, toward, unit } from "../core/index.js";
import { t } from "../../core/text.js";
import { clamp, dist, flat, rand } from "../../core/vec.js";
import { crescent, fallingStar, flash, shine, SKY, STEADY, swallow } from "./common.js";
import { dart } from "./props.js";

const STAR = 0x9ad8ff, BRIGHT = 0xeaf6ff, HOLE = 0x7c6cff;
const radiant = boss => boss.phase >= 2;
const VOICE = "kingdomsatwar:entity.asteria";
const circle = (boss, target, speed = 1) => boss.circle(target.location, 9 + Math.sin(boss.age * 0.017) * 2, 7 + Math.sin(boss.age * 0.043) * 2, (radiant(boss) ? 0.36 : 0.27) * speed);
const slow = (boss, f = 0.75) => void (boss.vel = { x: boss.vel.x * f, y: boss.vel.y * f, z: boss.vel.z * f });
const hand = (boss, up = 0) => boss.point(-0.85, 2 + up, 0.4);
/** Tief über dem Boden schweben: die Gelegenheit für Nahkämpfer. */
function sink(boss, height, f = 0.75) {
  const g = groundY(boss.dimension, boss.pos, 1, 20) ?? boss.home.y;
  boss.vel = { x: boss.vel.x * f, y: clamp(g + height - boss.pos.y, -0.3, 0.25), z: boss.vel.z * f };
}
const art = (name, n, ticks, more) => attack({ name, clip: `attack_${n}`, ticks, cooldown: 20, where: "air", holds: false, steady: true, again: false, weight: 1, turn: 0, ...more });

/** Tjost: Sternfunken zeigen die Bahn, dann reitet sie im Sturm dicht über dem Boden hindurch – und wendet danach tief. */
const tjost = art("tjost", 2, 78, {
  weight: 2,
  start(boss, target, run) {
    run.dir = toward(boss.pos, target.location, boss.forward);
    run.from = { x: target.location.x - run.dir.x * 16, y: target.location.y + 0.5, z: target.location.z - run.dir.z * 16 };
    run.hit = new Set();
  },
  tick(boss, target, i, run) {
    const { from, dir } = run, { pos, dimension } = boss, on = s => ({ x: from.x + dir.x * s, y: from.y - 0.3, z: from.z + dir.z * s });
    if (i < 24) {
      const d = { x: from.x - pos.x, y: from.y - pos.y, z: from.z - pos.z }, l = Math.hypot(d.x, d.y, d.z), f = l > 3.2 ? 1.6 / l : 0.5;
      boss.vel = { x: d.x * f, y: d.y * f, z: d.z * f };
      boss.turnTo({ x: pos.x + dir.x * 9, y: 0, z: pos.z + dir.z * 9 }, 14);
      if (i === 8) boss.say("cry", 3, 1.25);
      if (i % 6 === 2) for (const side of [-1.9, 0, 1.9]) {
        const s = { x: -dir.z * side, z: dir.x * side }, a = on(0), b = on(34);
        fx.line(dimension, side ? "glow" : "star", { x: a.x + s.x, y: a.y, z: a.z + s.z }, { x: b.x + s.x, y: b.y, z: b.z + s.z }, { n: 34, color: STAR, size: side ? 0.16 : 0.24, ticks: 8, spread: 0.1 });
      }
      return;
    }
    if (i === 24) boss.say("charge", 4, 1);
    if (i < 48 && !run.over) {
      const speed = radiant(boss) ? 1.45 : 1.25;
      boss.vel = { x: dir.x * speed, y: clamp(from.y - pos.y, -0.4, 0.4), z: dir.z * speed };
      const tip = { x: pos.x + dir.x * 3, y: pos.y + 1.4, z: pos.z + dir.z * 3 }, back = { x: pos.x - dir.x, y: pos.y + 1, z: pos.z - dir.z };
      fx.burst(dimension, "star", tip, { n: 5, radius: 0.6, speed: 0.6, color: BRIGHT });
      if (i % 3 === 0) fx.burst(dimension, "glow", boss.center, { n: 6, radius: 1.6, speed: 0.4, color: STAR, size: 0.3, ticks: 12 });
      for (const e of boss.around(pos, 6, 4)) {
        if (run.hit.has(e.id) || segmentDistance(middle(e), back, tip) > 2.5) continue;
        boss.hit([e], { damage: radiant(boss) ? 18 : 15, once: run.hit });
        boss.fling(e, { x: dir.x * 2, y: 0.65, z: dir.z * 2 });
        boss.sound(`${VOICE}.impact`, 2.5, rand(0.9, 1.1), e.location);
        fx.burst(dimension, "star", middle(e), { n: 16, radius: 0.4, speed: 4 });
      }
      if ((pos.x - from.x) * dir.x + (pos.z - from.z) * dir.z > 33) run.over = true;
      return;
    }
    sink(boss, 1.6);
    boss.turnTo(target.location, 6);
  },
});

/** Sternenregen: Lichtringe zeigen, wo die Sterne einschlagen. */
const starfall = art("starfall", 3, 66, {
  turn: 66, turnRate: 8,
  tick(boss, target, i) {
    const f = boss.forward, l = target.location;
    boss.flyTo({ x: l.x - f.x * 8, y: l.y + 10, z: l.z - f.z * 8 }, 0.4, 0.08, { turnRate: 0 });
    if (i === 24) boss.say("starfall", 3.5, 1);
    if (i !== 6) return;
    boss.say("cry", 3, 1.4);
    const n = radiant(boss) ? 10 : 6, marks = [boss.ground(l, 2, 12)];
    for (const e of boss.around(boss.pos, 24, 24)) if (e.id !== target.id && marks.length < n) marks.push(boss.ground(e.location, 2, 12));
    for (let k = 0; k < 40 && marks.length < n; k++) {
      const a = rand(0, Math.PI * 2), r = rand(2.5, 8.5), at = boss.ground({ x: l.x + Math.cos(a) * r, y: l.y, z: l.z + Math.sin(a) * r }, 3, 12);
      if (marks.every(m => flat(m, at) > 2.4)) marks.push(at);
    }
    marks.forEach((at, k) => fallingStar(boss, at, { wait: 20 + k * 2, damage: radiant(boss) ? 12 : 10, color: STAR, sound: [`${VOICE}.star_impact`, 2.2, rand(0.9, 1.15)] }));
  },
});

/** Sternbild: Fünf Sterne um ihr Ziel, Linien aus Licht verbinden sie Zug um Zug; wer drinnen bleibt, wenn es zerspringt, schwebt hilflos empor. */
const constellation = art("constellation", 4, 66, {
  turn: 66, turnRate: 6,
  tick(boss, target, i, run) {
    const { dimension } = boss, radius = 4.2;
    circle(boss, target, 0.5);
    if (i === 4) {
      run.at = boss.ground(target.location, 2, 12);
      const base = rand(0, Math.PI * 2);
      run.stars = Array.from({ length: 5 }, (_, k) => ({ x: run.at.x + Math.cos(base + k * 1.2566) * radius, y: run.at.y + 1, z: run.at.z + Math.sin(base + k * 1.2566) * radius }));
      boss.sound(`${VOICE}.constellation`, 3, 1, run.at);
      fx.circle(dimension, run.at, radius, 42, { color: STAR });
    }
    if (!run.stars) return;
    if (i >= 4 && i < 46 && i % 4 === 0) {
      const drawn = Math.min(5, Math.floor((i - 4) / 6) + 1);
      run.stars.forEach((p, k) => {
        fx.burst(dimension, "star", p, { n: 4, radius: 0.15, speed: 0.4, color: BRIGHT, size: 0.32, ticks: 9 });
        if (k < drawn) fx.line(dimension, "glow", p, run.stars[(k + 1) % 5], { n: 16, color: STAR, size: 0.16, ticks: 6, spread: 0.02 });
      });
    }
    if (i === 34) boss.sound(`${VOICE}.constellation`, 3, 1.5, run.at);
    if (i !== 46) return;
    boss.sound(`${VOICE}.star_impact`, 3, 1.2, run.at);
    for (const p of run.stars) fx.burst(dimension, "star", p, { n: 20, radius: 0.3, speed: 5, color: BRIGHT, ticks: 18 });
    fx.column(dimension, "star", run.at, radius, 4, { n: 40, up: 4, ticks: 18, color: STAR });
    const inside = boss.around(run.at, radius + 0.3, 3);
    boss.hit(boss.around(run.at, radius + 1.8, 3).filter(stands((l, e) => !inside.includes(e) && run.stars.some(p => dist(midst(l, e), p) < 1.8))), { damage: 7, cause: "magic" });
    boss.hit(inside, { damage: radiant(boss) ? 10 : 8, cause: "magic", afflict: e => give(e, "levitation", 40, 1) });
  },
});

/** Komet: Sie schleudert die Lanze; die zerplatzt in Sternenlicht und kehrt in ihre Hand zurück. Bis dahin schwebt sie tief. */
const comet = art("comet", 5, 58, {
  turn: 58, turnRate: 10, weight: (boss, target) => (dist(target.location, boss.pos) < 11 ? 1 : 3),
  tick(boss, target, i) {
    const { dimension } = boss;
    if (i < 18) {
      slow(boss);
      if (i === 4) boss.say("cry", 2.5, 1.5);
      if (i % 3 === 0) fx.burst(dimension, "star", hand(boss, 1), { n: 5, radius: 0.6, speed: -0.6, color: BRIGHT });
      if (i > 5 && i % 4 === 0) fx.line(dimension, "glow", hand(boss, 0.8), middle(target, 0.7), { n: 26, color: STAR, size: 0.1, ticks: 5, spread: 0.02 });
      return;
    }
    if (i === 18) {
      const from = hand(boss, 0.8), v = target.getVelocity(), m = middle(target, 0.6), n = Math.min(20, dist(from, m) / 1.7);
      const to = { x: m.x + v.x * n, y: m.y + 0.012 * n * n * 0.5, z: m.z + v.z * n };
      boss.say("comet_throw", 3.5, 1);
      dart(boss, "sternenlanze", from, { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z }, 1.7, {
        damage: radiant(boss) ? 15 : 12, falls: 0.012, size: 0.5, radius: 3.2, push: [1, 0.4], cause: "magic", spark: "star", color: BRIGHT, sound: [`${VOICE}.comet_impact`, 3, 1],
        afflict: e => give(e, "glowing", 160, 0),
        land(p, at) {
          fx.burst(dimension, "star", { ...at, y: at.y + 0.4 }, { n: 50, radius: 0.6, speed: 7, color: BRIGHT, ticks: 20 });
          fx.flat(dimension, "wave", at, 0.5, 3.8, 9, { color: STAR });
          fx.line(dimension, "glow", at, boss.point(-0.85, 2.6, 0), { n: 40, color: BRIGHT, size: 0.25, ticks: 12, spread: 0.08 });
        },
      });
    }
    if (i === 44) {
      fx.burst(dimension, "star", hand(boss, 0.8), { n: 24, radius: 0.3, speed: 3, color: BRIGHT });
      boss.sound(`${VOICE}.impact`, 1.6, 1.6);
    }
    sink(boss, 2.2);
  },
});

/** Schwingenschlag: Eine Druckwelle wirft alle fort und bläst Pfeile aus der Luft. */
const wingbeat = art("wingbeat", 6, 42, {
  turn: 42, turnRate: 10, weight: (boss, target) => (dist(target.location, boss.pos) < 11 ? 2 : 0),
  tick(boss, target, i) {
    slow(boss, 0.7);
    if (i === 6) {
      boss.say("wingbeat", 1.5, 0.7);
      fx.circle(boss.dimension, boss.ground(boss.pos, 1, 14), 9.5, 14, { color: STAR });
    }
    if (i !== 20) return;
    boss.say("wingbeat", 4, 1);
    const c = { ...boss.pos, y: boss.pos.y + 0.6 };
    fx.ring(boss.dimension, "cloud", c, 1.6, { n: 40, grow: 16, ticks: 12, size: 0.7 });
    fx.ring(boss.dimension, "star", { ...c, y: c.y + 0.4 }, 2, { n: 30, grow: 13, ticks: 14, color: BRIGHT });
    for (const e of boss.around(c, 9.5, 9)) {
      const d = dist(middle(e), c), away = toward(c, e.location, boss.forward), power = 0.8 + 2 * Math.max(0, 1 - d / 9.5);
      if (d > 10.5) continue;
      boss.hit([e], { damage: 6 });
      boss.fling(e, { x: away.x * power, y: 0.55, z: away.z * power });
    }
    for (const shot of boss.dimension.getEntities({ location: c, maxDistance: 9.5, families: ["projectile"] })) {
      const d = unit({ x: shot.location.x - c.x, y: shot.location.y - c.y, z: shot.location.z - c.z });
      shot.clearVelocity();
      shot.applyImpulse({ x: d.x * 1.4, y: d.y * 1.4 + 0.3, z: d.z * 1.4 });
    }
  },
});

/** Schwarzes Loch: Es saugt alles an, immer stärker; wer noch im Kreis steht, wenn es in sich zusammenstürzt, den trifft die Lichtwelle. */
const OPEN = 16, COLLAPSE = 76, PULL = 15, BLAST = 5.5;
const hole = art("black_hole", 9, 96, {
  weight: (boss, target) => (dist(target.location, boss.pos) < 28 ? 1 : 0), cooldown: 240,
  tick(boss, target, i, run) {
    const { dimension } = boss;
    circle(boss, target, 0.6);
    if (i === 4) {
      run.floor = boss.ground(target.location, 2, 12);
      run.at = { ...run.floor, y: run.floor.y + 2.2 };
      fx.circle(dimension, run.floor, BLAST, COLLAPSE - 4, { color: HOLE });
      boss.sound(`${VOICE}.black_hole`, 4, 1, run.at);
    }
    if (!run.at) return;
    const c = run.at;
    boss.turnTo(c, 10);
    if (i < OPEN) return void (i % 3 === 0 && fx.line(dimension, "star", hand(boss), c, { n: 24, color: STAR, size: 0.16, ticks: 7, spread: 0.15 }));
    if (i < COLLAPSE) {
      const k = (i - OPEN) / (COLLAPSE - OPEN), pull = (radiant(boss) ? 0.045 : 0.035) + 0.055 * k;
      if (i === OPEN) {
        run.hole = fx.vortex(dimension, c, 5.2, COLLAPSE - OPEN + 6, HOLE);
        flash(dimension, c, 0x8e7cff, 4);
      }
      if (!run.hole && (i - OPEN) % 6 === 0) {
        fx.flat(dimension, "swirl", { ...c, y: c.y - 0.1 }, 5.4, 4.6, 9, { color: HOLE, spin: -420, alpha: 0.9 });
        fx.flat(dimension, "swirl", { ...c, y: c.y + 0.12 }, 3, 2.4, 9, { color: 0xc4b8ff, spin: -640, alpha: 0.9 });
        fx.burst(dimension, "shadow", c, { n: 14, radius: 0.5, speed: 0.2, size: 1, ticks: 9, color: 0x060210, glow: false });
        fx.ring(dimension, "glow", c, 1.25, { n: 20, spin: 600, ticks: 8, size: 0.24, color: 0xf0ecff });
      }
      // Pfeile und andere Geschosse biegen in den Wirbel ab und vergehen im Kern
      if (i % 2 === 0) for (const shot of dimension.getEntities({ location: c, maxDistance: PULL, families: ["projectile"] })) swallow(boss, shot, c);
      if (i % 8 === 0) fx.ring(dimension, "star", { ...run.floor, y: run.floor.y + 0.4 }, PULL * 0.8, { n: 26, grow: -12, up: 2.4, spin: 120, ticks: 18, color: STAR, size: 0.2 });
      for (const e of boss.around(c, PULL, 12)) {
        const m = middle(e), d = { x: c.x - m.x, y: c.y - m.y, z: c.z - m.z }, l = Math.hypot(d.x, d.y, d.z);
        if (l < 0.05 || l > PULL) continue;
        const f = pull * (0.35 + 0.65 * (1 - l / PULL)) / l;
        boss.fling(e, { x: d.x * f, y: d.y * f * 0.6, z: d.z * f });
        if (l < 2.7 && (i - OPEN) % 8 === 0) boss.hit([e], { damage: radiant(boss) ? 5 : 4, cause: "magic", afflict: v => give(v, "slowness", 24, 1) });
      }
      if (i === COLLAPSE - 8) boss.sound(`${VOICE}.collapse`, 5, 1, c);
      return;
    }
    if (i !== COLLAPSE) return;
    fx.burst(dimension, "star", c, { n: 90, radius: 0.4, speed: 11, color: 0xe4dcff, ticks: 20 });
    fx.pillar(dimension, run.floor, 1.8, 18, 18, 0xc4b8ff);
    fx.wave(dimension, run.floor, 0.8, BLAST + 1.2, 12, { color: HOLE, sprite: "star" });
    fx.shake(dimension, c, 24, 0.5, 12);
    boss.hit(boss.around(run.floor, BLAST + 0.3, 6), { damage: radiant(boss) ? 15 : 12, push: [1.3, 0.7], from: run.floor, cause: "magic" });
  },
});

/** Mondsicheln: Jeder Hieb der Lanze sendet eine Sichel dicht über den Boden (strahlend: drei) – zur Seite treten oder darüber springen. */
const crescents = art("crescent", 10, 60, {
  weight: (boss, target) => (dist(target.location, boss.pos) < 28 ? 2 : 1), turn: 60, turnRate: 14,
  tick(boss, target, i) {
    const l = target.location, away = toward(l, boss.pos, boss.forward);
    boss.flyTo({ x: l.x + away.x * 9, y: l.y + 4.5, z: l.z + away.z * 9 }, 0.55, 0.12, { turnRate: 0 });
    const k = (i - 14) / 12;
    if ((i + 6 - 14) % 12 === 0 && i < 38) fx.burst(boss.dimension, "star", hand(boss), { n: 9, radius: 0.5, speed: 0.6, color: BRIGHT, size: 0.36 });
    if (k < 0 || k > 2 || !Number.isInteger(k)) return;
    boss.say("crescent", 3, 0.92 + k * 0.07);
    const v = target.getVelocity(), f = boss.forward, from = { x: boss.pos.x + f.x * 1.5, y: boss.pos.y, z: boss.pos.z + f.z * 1.5 };
    const floor = { ...from, y: groundY(boss.dimension, from, 1, 14) ?? l.y };
    fx.line(boss.dimension, "glow", hand(boss), { ...floor, y: floor.y + 0.8 }, { n: 16, color: BRIGHT, size: 0.3, ticks: 7 });
    const a = Math.atan2(l.z + v.z * 5 - from.z, l.x + v.x * 5 - from.x), hit = new Set();
    for (const s of radiant(boss) ? [-24, 0, 24] : [0]) {
      const b = a + s * Math.PI / 180;
      crescent(boss, floor, { x: Math.cos(b), z: Math.sin(b) }, { damage: radiant(boss) ? 10 : 8, color: 0xa8dcff, hit });
    }
  },
});

/** Supernova: Unter halber Kraft sammelt sie das Licht der Sterne – wer hinter einer Mauer steht, ist geschützt. Danach strahlt sie. */
const NOVA = 20;
const supernova = art("supernova", 7, 104, {
  weight: 0, cooldown: 1e6,
  tick(boss, target, i) {
    const { dimension } = boss, h = boss.home;
    if (i < 64) boss.flyTo({ x: h.x, y: h.y + 13, z: h.z }, 0.75, 0.2, { turnRate: 0 });
    else slow(boss, 0.5);
    boss.turnTo(target.location, 4);
    if (i === 2) {
      boss.say("supernova_charge", 5, 1);
      boss.announce("§b", t("entity.kingdomsatwar.asteria.supernova"));
    }
    const c = { ...boss.pos, y: boss.pos.y + 1.4 };
    if (i < 64) {
      if (i % 4 === 0) fx.burst(dimension, "star", c, { n: 12, radius: 7, speed: -9, drag: 0, ticks: 15, color: BRIGHT });
      if (i % 6 === 0) fx.burst(dimension, "glow", c, { n: 5, radius: 0.3 + i / 60, speed: 0.4, size: 0.5 + i / 60, color: 0xb8e2ff, ticks: 9 });
      if (i % 12 === 0) for (const e of boss.around(c, NOVA, 24)) if (clear(dimension, c, middle(e, 0.9))) fx.line(dimension, "glow", c, middle(e, 0.9), { n: 20, color: 0xb8e2ff, size: 0.08, ticks: 7, spread: 0.02 });
      return;
    }
    if (i !== 64) return;
    boss.say("supernova", 6, 1);
    boss.shake(48, 0.9, 20);
    fx.burst(dimension, "star", c, { n: 90, radius: 0.6, speed: 20, drag: 0.4, color: 0xffffff, ticks: 24, size: 0.45 });
    fx.burst(dimension, "glow", c, { n: 60, radius: 1, speed: 13, color: 0xb8e2ff, ticks: 18, size: 0.9 });
    for (const e of boss.around(c, NOVA, 30)) {
      const eye = middle(e, 0.9);
      if (dist(eye, c) > NOVA || !clear(dimension, c, eye)) continue;
      boss.hit([e], { damage: 16, cause: "magic", push: [1.2, 0.4], from: c, afflict: v => give(v, "blindness", 60, 0) });
    }
    boss.data.nova = true;
  },
});

defineBoss("kingdomsatwar:asteria", {
  name: "boss.kingdomsatwar.star", title: "boss.kingdomsatwar.star.title", bar: "star", music: "magic", element: "light", color: STAR, voice: VOICE,
  reach: 44, tall: 40, phases: [0.5], pause: phased([26, 46], [14, 28]), patience: 100, rest: 6, xp: 500, ...STEADY,
  attacks: [tjost, starfall, constellation, comet, wingbeat, hole, crescents, supernova],
  move(boss, target) {
    boss.setMode("air");
    circle(boss, target);
    boss.pose("climb", boss.vel.y > 0.12);
  },
  onPhase: boss => boss.after(2, () => boss.force("supernova")),
  fury: { element: "light", attacks: ["beams", "pull"], voice: "cry", pitch: 0.95 }, sky: SKY.star,
  tick(boss) {
    if (boss.age % 10 === 0) shine(boss, radiant(boss) && boss.attack?.name !== "supernova");
    if (boss.state !== "sleep" && boss.age % (radiant(boss) ? 4 : 7) === 0) fx.burst(boss.dimension, "star", boss.point(rand(-4, 4), 0.6, rand(-1, 1)), { n: 2, radius: 0.3, speed: 0.2, lift: -0.5, ticks: 26, size: 0.18, color: BRIGHT });
  },

  // In einer Säule aus Sternenlicht stößt sie in weiter Spirale vom Himmel herab
  awaken: {
    ticks: 90,
    start(boss) {
      const a = (boss.data.angle = rand(0, Math.PI * 2)), { home } = boss;
      boss.setMode("air");
      boss.pose("flap");
      boss.place({ x: home.x + Math.cos(a) * 12, y: home.y + 36, z: home.z + Math.sin(a) * 12 });
      boss.gesture("attack_1");
      boss.sound(`${VOICE}.descent`, 4, 1, home);
    },
    tick(boss, i) {
      const { home, pos, dimension } = boss, k = Math.min(1, i / 72), ease = 1 - (1 - k) ** 2, r = 12 - 6 * ease, a = boss.data.angle + k * 4.4;
      if (i <= 72) {
        const d = { x: home.x + Math.cos(a) * r - pos.x, y: home.y + 36 - 27 * ease - pos.y, z: home.z + Math.sin(a) * r - pos.z }, l = Math.hypot(d.x, d.y, d.z), f = l > 3 ? 3 / l : 0.6;
        boss.vel = { x: d.x * f, y: d.y * f, z: d.z * f };
        boss.turnTo({ x: pos.x + d.x * 9, y: 0, z: pos.z + d.z * 9 }, 12);
        if (i % 4 === 0 && i <= 60) fx.column(dimension, "star", home, 0.7, Math.max(3, pos.y - home.y), { n: 26, up: 2, ticks: 16, color: BRIGHT, size: 0.26 });
        if (i % 20 === 1) fx.stand(dimension, "pillar", home, { width: 2.4, height: 34, ticks: 22, color: 0xb8e2ff, glow: true, alpha: 0.7 });
      } else {
        slow(boss, 0.6);
        const near = boss.foes.all()[0];
        if (near) boss.turnTo(near.location, 10);
      }
      if (i !== 76) return;
      boss.say("cry", 4.5, 1);
      fx.burst(dimension, "star", boss.center, { n: 50, radius: 1.4, speed: 5, color: BRIGHT, ticks: 22 });
    },
  },
  goHome(boss) {
    boss.setMode("air");
    boss.circle(boss.home, 11, 14, 0.14);
    if (boss.stateTicks > 500) boss.setState("slumber");
  },
  // Niemand mehr da: Sie steigt in einer Lichtsäule in den Himmel
  slumber: {
    ticks: 70, vanish: true,
    tick(boss, i) {
      if (i === 1) {
        boss.gesture("attack_8");
        boss.say("descent", 4, 1.3);
      }
      boss.vel = { x: 0, y: Math.min(1.6, 0.15 + i * 0.03), z: 0 };
      if (i % 2 === 0) fx.burst(boss.dimension, "star", boss.center, { n: 9, radius: 1.2, speed: 0.6, color: BRIGHT });
    },
  },
  onFall: boss => boss.setMode("air"),
  // Sie sinkt in einer langsamen Spirale hinab und vergeht in Sternenlicht
  death: {
    ticks: 80,
    tick(boss, i) {
      const { dimension, center } = boss;
      if (i === 1) {
        boss.say("death", 4, 1);
        fx.burst(dimension, "star", center, { n: 60, radius: 1.8, speed: 3, color: STAR });
      }
      boss.yaw += 4;
      const f = boss.forward, g = groundY(dimension, boss.pos, 1, 6), low = g !== undefined && boss.pos.y < g + 0.8;
      boss.vel = { x: f.x * (low ? 0.07 : 0.22), y: low ? 0 : -0.07, z: f.z * (low ? 0.07 : 0.22) };
      if (i % 3 === 0) fx.burst(dimension, "star", center, { n: 9, radius: 2, speed: 0.8, lift: 1, color: i % 2 ? STAR : BRIGHT, ticks: 26 });
      if (i === 40) boss.say("constellation", 3, 0.6);
      if (i === 78) {
        boss.say("supernova", 3, 1.6);
        fx.burst(dimension, "star", center, { n: 90, radius: 1, speed: 9, color: BRIGHT, ticks: 26 });
        fx.burst(dimension, "glow", center, { n: 30, radius: 1, speed: 4, color: STAR, size: 0.7 });
      }
    },
  },
});
