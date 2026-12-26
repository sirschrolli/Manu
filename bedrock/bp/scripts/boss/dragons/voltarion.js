// Voltarion, der Sturmbringer: ein Wyvern, der hoch im Sturm über seinem Gipfel schläft und beim Erwachen mit einem gewaltigen Blitz herabfährt.
// Fliegt viel und lange, ist schnell, aber weniger zäh.
import { world } from "@minecraft/server";
import { AFFLICT, attack, clear, defineBoss, fx, isPlayer, middle, segmentDistance, shockwave, spin, unit, volley, wallAt, when } from "../core/index.js";
import { dist, rand, randInt } from "../../core/vec.js";
import { bite, breathOf, buffet, diveOf, dragon, fallen, novaOf, tail } from "./common.js";

const stun = seconds => e => AFFLICT.stun(e, seconds);
const PALE = 0xe8f4ff, VIOLET = 0xb98cff;
const storm = (boss, kind, ticks) => {
  if (boss.dimension.id === "minecraft:overworld") world.getDimension("overworld").setWeather(kind, ticks);
};
const flash = (boss, at) => fx.flat(boss.dimension, "glow", at, 5, 2, 7, { color: PALE, alpha: 1 });

/** Kettenblitz: Ein dünner Faden zeigt, wen er sucht; dann springt er vom Ziel auf bis zu vier weitere Gegner über, jedes Mal etwas schwächer. Hinter Fels schlägt er in den Fels. */
const chain = attack({
  name: "chain_lightning", clip: "special_1", ticks: 46, cooldown: 160, turn: 22, where: "any", weight: when(6, { far: 34 }),
  tick(boss, target, t) {
    const { dimension, mouth } = boss;
    if (t < 22) {
      if (t % 3 === 0) {
        fx.burst(dimension, "spark", mouth, { n: 6, radius: 0.9, speed: 1.6 });
        fx.beam(dimension, mouth, middle(target, 0.6), { wide: 0.03 + t * 0.003, ticks: 4, color: PALE });
      }
      if (t % 6 === 0) boss.sound("BEACON_AMBIENT", 2, 1.6, mouth);
      return;
    }
    if (t > 22) return void (t < 30 && fx.burst(dimension, "spark", mouth, { n: 4, radius: 0.6, speed: 1 }));
    boss.sound("LIGHTNING_BOLT_THUNDER", 4, 1.3, mouth);
    boss.sound("LIGHTNING_BOLT_IMPACT", 3, 1, mouth);
    const goal = middle(target, 0.6);
    if (!clear(dimension, mouth, goal)) {
      const d = unit({ x: goal.x - mouth.x, y: goal.y - mouth.y, z: goal.z - mouth.z }), far = wallAt(dimension, mouth, d, 40) ?? 40, at = { x: mouth.x + d.x * far, y: mouth.y + d.y * far, z: mouth.z + d.z * far };
      fx.arc(dimension, mouth, at, { sprite: "spark", color: PALE, size: 0.4, ticks: 7 });
      return void fx.burst(dimension, "spark", at, { n: 24, radius: 0.4, speed: 6 });
    }
    const links = [target];
    while (links.length < 5) {
      const last = links.at(-1), next = boss.around(last.location, 12, 6).filter(e => !links.includes(e)).sort((a, b) => dist(a.location, last.location) - dist(b.location, last.location))[0];
      if (!next) break;
      links.push(next);
    }
    let from = mouth, damage = 12;
    for (const e of links) {
      const to = middle(e, 0.6);
      fx.arc(dimension, from, to, { sprite: "spark", color: PALE, size: 0.4, ticks: 7 });
      fx.burst(dimension, "spark", to, { n: 12, radius: 0.3, speed: 5 });
      boss.hit([e], { damage, afflict: stun(2) });
      from = to;
      damage *= 0.8;
    }
  },
});

/** Blitzfeld: Sieben Sekunden lang steht er in einem Kreis aus Blitzen – hinaus, solange die Funken sich erst sammeln. */
const field = attack({
  name: "lightning_field", clip: "ring", ticks: 150, cooldown: 320, phase: 2, weight: (boss, target, d) => (boss.around(boss.pos, 9, 5).length >= 2 ? 7 : d < 9 ? 4 : 0),
  tick(boss, target, t) {
    const { dimension, pos } = boss, c = { x: pos.x, y: pos.y + 0.3, z: pos.z }, radius = 9;
    if (t === 0) fx.circle(dimension, pos, radius, 24, { color: boss.color, sprite: "spark" });
    if (t === 2) boss.sound("BEACON_POWER_SELECT", 3, 1.4);
    if (t < 24 || t > 140) return;
    if (t % 4 === 0) fx.ring(dimension, "spark", { ...c, y: c.y + (t % 12) * 0.2 }, radius, { n: 34, spin: 120, ticks: 9 });
    if (t % 5 === 0) {
      const a = rand(0, 2 * Math.PI), r = rand(0, radius);
      fx.arc(dimension, boss.point(0, 4, 0), { x: c.x + Math.cos(a) * r, y: c.y + rand(0, 3), z: c.z + Math.sin(a) * r }, { sprite: "spark", color: PALE, ticks: 5 });
    }
    if (t % 10) return;
    boss.sound("LIGHTNING_BOLT_IMPACT", 1.5, 1.6);
    for (const e of boss.around(c, radius, 5)) {
      fx.arc(dimension, boss.point(0, 4, 0), middle(e), { sprite: "spark", color: PALE, ticks: 6 });
      boss.hit([e], { damage: 4, afflict: stun(1) });
    }
  },
});

/** Sturzflug: Er steigt hoch auf (der Kreis folgt dem Ziel), dann fährt er wie ein Blitz herab und schlägt eine Welle. */
const dive = attack({
  name: "dive_charge", clip: "air_breath", ticks: 90, cooldown: 220, where: "air", holds: false, steady: true, weight: 6,
  start(boss, target, run) {
    run.spot = { ...target.location };
  },
  tick(boss, target, t, run) {
    const { dimension, pos } = boss;
    if (t < 30) {
      const floor = boss.ground(run.spot, 4, 20).y, d = unit({ x: pos.x - run.spot.x, y: 0, z: pos.z - run.spot.z }, { x: 1, y: 0, z: 0 });
      boss.flyTo({ x: run.spot.x + d.x * 20, y: floor + 22, z: run.spot.z + d.z * 20 }, 0.9, 0.12, { turnRate: 0 });
      boss.turnTo(run.spot, 8);
      run.spot = boss.ground(target.location, 3, 12);
      if (t % 6 === 0) fx.circle(dimension, run.spot, 5, 7, { color: boss.color, fill: false });
      if (t === 28) boss.say("roar", 6, 1.05);
      return;
    }
    if (!run.landed) {
      const to = { x: run.spot.x - pos.x, y: run.spot.y + 0.5 - pos.y, z: run.spot.z - pos.z }, d = Math.hypot(to.x, to.y, to.z), f = Math.min(2.2, d) / Math.max(d, 0.01);
      if (t === 30) fx.circle(dimension, run.spot, 9, 12, { color: boss.color });
      boss.vel = { x: to.x * f, y: to.y * f, z: to.z * f };
      boss.turnTo(run.spot, 20);
      fx.burst(dimension, "spark", { ...pos, y: pos.y + 2 }, { n: 10, radius: 1.6, speed: 2 });
      if (d >= 3 && t <= 70) return;
      run.landed = true;
      run.top = run.spot.y + 16;
      const hit = { x: pos.x, y: run.spot.y, z: pos.z };
      fx.bolt(dimension, hit, PALE);
      boss.sound("LIGHTNING_BOLT_THUNDER", 5, 0.9, hit);
      boss.sound("GENERIC_EXPLODE", 4, 0.7, hit);
      boss.shake(60, 1, 20);
      shockwave(boss, hit, 9, 16, { launch: 0.9, dust: "spark", color: 0xfff0a0, afflict: stun(2) });
      boss.vel = { x: 0, y: 0.6, z: 0 };
      return;
    }
    const d = boss.forward;
    boss.flyTo({ x: pos.x + d.x * 6, y: run.top, z: pos.z + d.z * 6 }, 0.6, 0.08);
  },
});

/** Gewitter: Blitze schlagen um seine Gegner ein, jeder zwanzig Ticks vorher angekündigt. */
const thunder = attack({
  name: "thunderstorm", clip: "rain", ticks: 120, cooldown: 280, where: "air", phase: 2, weight: 6,
  tick(boss, target, t) {
    const { dimension } = boss;
    if (t === 6) {
      boss.say("roar", 6, 1.03);
      boss.sound("LIGHTNING_BOLT_THUNDER", 4, 0.6);
      storm(boss, "Thunder", 900);
    }
    if (t < 16 || t > 96 || t % 6) return;
    const foes = boss.foes.all(), c = boss.arena;
    let at;
    if (foes.length && Math.random() < 0.8) {
      const l = foes[randInt(0, foes.length - 1)].location;
      at = { x: l.x + rand(-1.5, 1.5), y: l.y, z: l.z + rand(-1.5, 1.5) };
    } else {
      const a = rand(0, 2 * Math.PI), r = rand(4, 28);
      at = { x: c.x + Math.cos(a) * r, y: c.y + 4, z: c.z + Math.sin(a) * r };
    }
    at = boss.ground(at, 5, 20);
    fx.circle(dimension, at, 2.4, 20, { color: boss.color });
    boss.after(20, () => {
      fx.bolt(dimension, at, PALE);
      boss.hit(boss.around(at, 2.6, 4), { damage: 12, afflict: stun(2) });
    });
  },
});

/** Donnerschrei: betäubt alle, die nah sind. */
const cry = attack({
  name: "thunder_roar", clip: "roar", ticks: 44, cooldown: 260, where: "any", weight: when(3, { far: 16 }),
  at: {
    1: boss => fx.circle(boss.dimension, boss.ground(boss.pos), 16, 13, { color: boss.color }),
    14(boss) {
      const { dimension, mouth, pos } = boss;
      boss.sound(`${boss.def.voice}.roar`, 8, 1, mouth);
      boss.sound("LIGHTNING_BOLT_THUNDER", 6, 0.7, mouth);
      boss.shake(70, 0.9, 25);
      flash(boss, { ...pos, y: pos.y + 0.2 });
      for (let r = 3; r <= 16; r += 4) fx.ring(dimension, "spark", { ...pos, y: pos.y + 0.5 }, r, { n: r * 4, grow: 8 });
      boss.hit(boss.around(pos, 16, 8), { push: [1.3, 0.5], afflict: stun(3) });
    },
  },
});

/** Kugelblitze: Drei bis fünf Kugeln treiben langsam auf ihre Gegner zu. Berührung oder Ablauf: ein Blitz schlägt ein. Haken schlagen hilft. */
const orbs = attack({
  name: "ball_lightning", clip: "volley", ticks: 170, cooldown: 360, turn: 12, weight: when(6, { near: 7, otherwise: 2 }),
  start(boss, target, run) {
    run.orbs = [];
  },
  tick(boss, target, t, run) {
    const { dimension } = boss, n = 2 + boss.phase, foes = boss.foes.all();
    if (t >= 12 && t < 12 + n * 4 && (t - 12) % 4 === 0) {
      const i = (t - 12) / 4, d = spin(boss.forward, (i - (n - 1) / 2) * 0.45), { mouth } = boss;
      run.orbs.push({ at: mouth, v: { x: d.x * 0.45, y: 0.06, z: d.z * 0.45 }, prey: foes[i % Math.max(1, foes.length)] ?? target, born: t });
      boss.sound("kingdomsatwar:entity.dragon.breath.lightning", 3, 1.3, mouth);
      boss.sound("FIREWORK_ROCKET_LAUNCH", 3, 0.6, mouth);
    }
    for (const orb of run.orbs) {
      if (orb.done) continue;
      if (!foes.includes(orb.prey)) orb.prey = foes[0];
      if (orb.prey) {
        const goal = middle(orb.prey, 0.6), d = unit({ x: goal.x - orb.at.x, y: goal.y + Math.sin((t + orb.born) * 0.3) * 0.3 - orb.at.y, z: goal.z - orb.at.z });
        for (const a of ["x", "y", "z"]) orb.v[a] = orb.v[a] * 0.9 + d[a] * 0.02;
      }
      orb.at = { x: orb.at.x + orb.v.x, y: orb.at.y + orb.v.y, z: orb.at.z + orb.v.z };
      if (t % 2 === 0) {
        fx.burst(dimension, "glow", orb.at, { n: 2, radius: 0.1, speed: 0.1, size: 0.9, ticks: 4, color: 0xf4f0ff });
        fx.burst(dimension, "spark", orb.at, { n: 3, radius: 0.7, speed: 1, size: 0.3, ticks: 7 });
      }
      if ((t + orb.born) % 14 === 0) {
        fx.arc(dimension, orb.at, boss.ground({ x: orb.at.x + rand(-1.5, 1.5), y: orb.at.y, z: orb.at.z + rand(-1.5, 1.5) }), { sprite: "spark", color: PALE });
        boss.sound("FIREWORK_ROCKET_TWINKLE", 1.2, 1.6, orb.at);
      }
      if (!(orb.prey && dist(middle(orb.prey), orb.at) < 1.4) && t - orb.born <= 130 && t < 168) continue;
      orb.done = true;
      fx.bolt(dimension, boss.ground(orb.at), PALE);
      fx.burst(dimension, "spark", orb.at, { n: 30, radius: 0.8, speed: 7 });
      boss.hit(boss.around(orb.at, 2.8, 3), { damage: 12, push: [0.6, 0.3], from: orb.at, afflict: stun(1) });
    }
  },
});

/** Blitzkäfig: Um seine Gegner fahren Blitze in den Boden und spannen einen Käfig mit einer Lücke auf der ihm abgewandten Seite – hinaus, ehe die Mitte getroffen wird. */
const POSTS = 8, WIDE = 4.5, STRIKE = 72;
const cage = attack({
  name: "storm_cage", clip: "erupt", ticks: STRIKE + 20, cooldown: 380, phase: 2, weight: 5,
  start(boss, target, run) {
    run.cages = [];
    run.zapped = new Map();
  },
  tick(boss, target, t, run) {
    const { dimension } = boss, { cages } = run;
    if (t === 12) {
      const caught = [target];
      for (const e of boss.foes.all()) if (caught.length < (boss.phase >= 3 ? 3 : 2) && caught.every(c => c !== e && dist(c.location, e.location) >= WIDE * 2)) caught.push(e);
      for (const e of caught) {
        const c = boss.ground(e.location, 2, 10), away = Math.atan2(c.z - boss.pos.z, c.x - boss.pos.x);
        const posts = Array.from({ length: POSTS }, (_, i) => boss.ground({ x: c.x + Math.cos(i * Math.PI / 4) * WIDE, y: c.y, z: c.z + Math.sin(i * Math.PI / 4) * WIDE }, 3, 6));
        cages.push({ c, posts, gap: ((Math.round(away / (Math.PI / 4)) % POSTS) + POSTS) % POSTS });
        fx.circle(dimension, c, WIDE - 0.3, STRIKE - 12, { color: VIOLET });
      }
      boss.sound("LIGHTNING_BOLT_THUNDER", 6, 0.7);
    }
    if (t >= 12 && t < 12 + POSTS) for (const own of cages) if (t - 12 !== own.gap) fx.bolt(dimension, own.posts[t - 12], VIOLET, { height: 12, quiet: t % 3 !== 0 });
    if (t >= 12 + POSTS && t < STRIKE) {
      for (const { c, posts, gap } of cages) {
        for (let i = 0; i < POSTS; i++) {
          if (i === gap) continue;
          if (t % 8 === 0) fx.column(dimension, "glow", posts[i], 0.12, 3, { n: 7, up: 0.4, ticks: 10, size: 0.28, color: VIOLET });
          const next = (i + 1) % POSTS;
          if (next === gap) continue;
          if (t % 6 === i % 6) fx.arc(dimension, { ...posts[i], y: posts[i].y + 1 + (t % 2) * 0.8 }, { ...posts[next], y: posts[next].y + 1.4 }, { sprite: "spark", color: PALE, ticks: 6, jag: 0.6 });
          for (const e of boss.around(c, WIDE + 1.5, 3)) {
            const l = e.location, p = { x: l.x, y: 0, z: l.z };
            if (segmentDistance(p, { ...posts[i], y: 0 }, { ...posts[next], y: 0 }) >= 0.7 || t - (run.zapped.get(e.id) ?? -99) < 10) continue;
            run.zapped.set(e.id, t);
            const d = unit({ x: c.x - l.x, y: 0, z: c.z - l.z });
            boss.hit([e], { damage: 5.6 });
            boss.fling(e, { x: d.x * 0.5, y: 0.2, z: d.z * 0.5 });
          }
        }
      }
      if (t % 10 === 0 && cages.length) boss.sound("BEACON_AMBIENT", 2.5, 1.9, cages[0].c);
    }
    if (t !== STRIKE) return;
    for (const { c } of cages) {
      fx.bolt(dimension, c, PALE, { quiet: true });
      fx.burst(dimension, "spark", { ...c, y: c.y + 1 }, { n: 40, radius: 2, speed: 8 });
      boss.hit(boss.around(c, WIDE - 0.3, 4), { damage: 16, afflict: stun(2) });
      boss.sound("LIGHTNING_BOLT_IMPACT", 6, 0.6, c);
    }
  },
});

/** Blitzgitter: Drei gleichlaufende Linien aus Licht legen sich über den Boden, gut eine Sekunde später schlagen Blitze an ihnen ein; ab der zweiten Phase folgt ein zweites quer dazu. */
const WAVES = [14, 46], WARN = 22, HALF = 16;
const grid = attack({
  name: "lightning_grid", clip: "rain", ticks: WAVES[1] + WARN + 14, cooldown: 300, where: "any", weight: 6,
  start(boss, target, run) {
    run.lines = [];
  },
  tick(boss, target, t, run) {
    const { dimension } = boss;
    const w = WAVES.indexOf(t);
    if (w === 0 || (w === 1 && boss.phase >= 2)) {
      const c = boss.ground(target.location, 2, 12);
      let axis = unit({ x: c.x - boss.pos.x, y: 0, z: c.z - boss.pos.z }, { x: 1, y: 0, z: 0 });
      if (w) axis = { x: -axis.z, y: 0, z: axis.x };
      for (const k of [-5, 0, 5]) {
        const m = { x: c.x - axis.z * k, y: c.y, z: c.z + axis.x * k };
        run.lines.push({ a: { x: m.x - axis.x * HALF, y: c.y, z: m.z - axis.z * HALF }, b: { x: m.x + axis.x * HALF, y: c.y, z: m.z + axis.z * HALF }, born: t });
      }
      boss.sound("BEACON_ACTIVATE", 4, 1.6, c);
      boss.say("roar", 5, 1.2);
    }
    for (const { a, b, born } of run.lines) {
      const age = t - born, at = f => ({ x: a.x + (b.x - a.x) * f, y: a.y + 0.15, z: a.z + (b.z - a.z) * f });
      if (age < WARN && age % 5 === 0) fx.line(dimension, "glow", at(0), at(1), { n: 40, color: age > WARN - 8 ? 0xffffff : VIOLET, size: 0.24, ticks: 7, spread: 0.1 });
      if (age === WARN - 8) boss.sound("BEACON_POWER_SELECT", 3, 1.8, at(0.5));
      if (age !== WARN) continue;
      for (const f of [0.2, 0.55, 0.9]) fx.bolt(dimension, at(f), PALE, { quiet: f !== 0.55 });
      fx.line(dimension, "spark", { ...at(0), y: a.y + 0.6 }, { ...at(1), y: a.y + 0.6 }, { n: 50, size: 0.45, ticks: 8, spread: 0.5 });
      for (const e of boss.around(at(0.5), HALF + 2, 8)) {
        const l = e.location;
        if (l.y - a.y >= 3 || segmentDistance({ x: l.x, y: 0, z: l.z }, { ...a, y: 0 }, { ...b, y: 0 }) > 1.6) continue;
        boss.hit([e], { damage: 13, afflict: stun(1) });
      }
    }
  },
});

const DOWN = 80;
defineBoss("kingdomsatwar:lightning_dragon_boss", dragon("lightning", {
  afflict: stun(1),
  flies: { ground: [220, 360], air: [380, 560], height: 20 },
  attacks: [
    bite(18, 12), tail(14), buffet(8), cry, breathOf("lightning", 5, 22, { mist: null, afflict: stun(1), inhale: ["BEACON_AMBIENT", 2, 1.8] }), diveOf("lightning", 6, { afflict: stun(1) }),
    volley({ name: "volley", shot: "spark", count: 6, damage: 8, sound: ["FIREWORK_ROCKET_LAUNCH", 3, 0.7] }), chain, field, dive, thunder, novaOf("lightning", 12, 22, { afflict: stun(1) }), orbs, cage, grid,
  ],
  signature: (boss, phase) => (phase >= 3 ? "thunderstorm" : "chain_lightning"),
  fury: { element: "lightning", attacks: ["beams", "rain"] },
  // Blitze stärken ihn eher, als dass sie ihm schaden; Feuer schreckt ihn nur aus der Hand eines Spielers
  guard: (boss, hit) => (hit.cause === "lightning" || (/fire|lava|magma/.test(hit.cause) && !isPlayer(hit.attacker)) ? 0 : undefined),

  // Ein Gewitter zieht auf, dann fährt er mit einem gewaltigen Blitz herab
  awaken: {
    ticks: 180,
    start(boss) {
      boss.setMode("ghost");
      boss.place({ x: boss.home.x, y: boss.home.y + 60, z: boss.home.z });
      boss.gesture("state_awakening");
      storm(boss, "Rain", 6000);
    },
    tick(boss, t) {
      const { dimension, home: c } = boss;
      boss.vel = { x: 0, y: 0, z: 0 };
      if (t < DOWN) {
        if (t % 12 === 4) {
          const a = rand(0, 2 * Math.PI), r = rand(24, 44);
          fx.bolt(dimension, boss.ground({ x: c.x + Math.cos(a) * r, y: c.y + 20, z: c.z + Math.sin(a) * r }, 6, 60), PALE);
        }
        if (t % 5 === 0) {
          fx.ring(dimension, "spark", { ...c, y: c.y + 0.2 }, 2 + t * 0.08, { n: 18, up: 0.6 });
          fx.disc(dimension, "spark", { ...c, y: c.y + 0.4 }, 13, { n: 12, up: 1, ticks: 14 });
        }
        if (t === 40) boss.sound("LIGHTNING_BOLT_THUNDER", 6, 0.5, c);
        return;
      }
      if (t === DOWN) {
        boss.place(c);
        for (let i = 0; i < 4; i++) fx.bolt(dimension, { x: c.x + rand(-1.5, 1.5), y: c.y, z: c.z + rand(-1.5, 1.5) }, PALE, { height: 30, quiet: i > 0 });
        boss.sound("LIGHTNING_BOLT_THUNDER", 8, 0.6);
        boss.sound("GENERIC_EXPLODE", 5, 0.6);
        flash(boss, c);
        fx.burst(dimension, "spark", { ...c, y: c.y + 3 }, { n: 90, radius: 4, speed: 12, size: 0.5, ticks: 22 });
        fx.wave(dimension, c, 2, 14, 14, { color: 0xfff0a0, sprite: "spark" });
        boss.shake(90, 1.2, 25);
        boss.hit(boss.around(c, 12, 6), { push: [1.5, 0.6], from: c });
      } else if (t < 128) {
        if (t % 4 === 0) fx.burst(dimension, "spark", { ...boss.pos, y: boss.pos.y + 4 }, { n: 8, radius: 3, speed: 1.6 });
        if (t % 9 === 0) {
          fx.arc(dimension, { ...boss.pos, y: boss.pos.y + 5 }, { x: boss.pos.x + rand(-6, 6), y: boss.pos.y, z: boss.pos.z + rand(-6, 6) }, { sprite: "spark", color: PALE });
          boss.sound("LIGHTNING_BOLT_IMPACT", 1.5, 1.5);
        }
      } else if (t === 132) {
        boss.say("roar", 8, 0.95);
        boss.sound("LIGHTNING_BOLT_THUNDER", 6, 0.8);
        boss.shake(90, 0.9, 30);
        for (const x of [8, -8]) fx.bolt(dimension, boss.ground({ x: c.x + x, y: c.y + 2, z: c.z }, 4, 12), PALE);
      }
    },
  },
  // Er kehrt in den Sturm zurück
  slumber: {
    tick(boss, t) {
      if (t === 1) boss.setMode("ghost");
      if (t === 20) boss.say("roar", 6, 1.05);
      if (t > 18) boss.vel = { x: 0, y: 0.25 + (t - 18) * 0.05, z: 0 };
      if (t % 5 === 0) fx.burst(boss.dimension, "spark", { ...boss.pos, y: boss.pos.y + 3 }, { n: 10, radius: 3, speed: 1.6 });
      if (t === 58) fx.bolt(boss.dimension, boss.ground(boss.pos, 1, 60), PALE);
    },
    ticks: 60,
  },
  death: fallen({
    sparks: "spark", mist: "spark", crack: ["LIGHTNING_BOLT_IMPACT", 2, 0.8], last: [["LIGHTNING_BOLT_THUNDER", 8, 0.5], ["GENERIC_EXPLODE", 5, 0.6], ["TOTEM_USE", 3, 0.7]], glow: PALE,
    tick(boss, t) {
      if (t < 130 && t % 15 === 0) {
        const a = rand(0, 2 * Math.PI), r = rand(4, 16);
        fx.bolt(boss.dimension, boss.ground({ x: boss.pos.x + Math.cos(a) * r, y: boss.pos.y + 3, z: boss.pos.z + Math.sin(a) * r }), PALE);
      }
      if (t === 160) storm(boss, "Clear", 12000);                      // es klart auf
    },
  }),
}));
