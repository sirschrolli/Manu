// Pyrrhon, der Aschenfürst: steigt beim Erwachen aus dem Lavasee seines Kraters. Das Muster für einen vollständigen Boss (siehe boss/README.md).
import { AFFLICT, attack, defineBoss, eruption, fx, over, rainfall, RAD, volley, when } from "../core/index.js";
import { flat, rand } from "../../core/vec.js";
import { bite, breathOf, buffet, claw, diveOf, dragon, fallen, novaOf, roar, tail, trample } from "./common.js";

const burn = seconds => e => AFFLICT.burn(e, seconds);

// ------------------------------------------------------------------------------------------------------------ Seine eigenen Künste
/**
 * Feuerwirbel: Zwei (in der letzten Phase drei) Wirbel aus Flammen wandern langsam auf die Gegner zu. Wer hineingerät, wird hineingezogen, angehoben
 * und brennt – wer rennt, entkommt ihnen.
 */
const TALL = 9, REACH = 2.6;
const tornado = attack({
  name: "fire_tornado", clip: "roar", ticks: 160, cooldown: 420, phase: 2, turn: 10, weight: when(6, { near: 8, otherwise: 3 }),
  start(boss, target, run) {
    const n = boss.phase >= 3 ? 3 : 2;
    run.list = Array.from({ length: n }, (_, i) => {
      const side = n === 2 ? (i ? 7 : -7) : (i - 1) * 8;
      return { at: boss.ground(boss.inside(boss.point(side, 1, 9 - Math.abs(side) * 0.3), boss.reach - 4)), wobble: i * 2.1 };
    });
  },
  tick(boss, target, t, { list }) {
    const { dimension } = boss;
    if (t === 4) {
      boss.say("roar", 6, 1.07);
      boss.shake(50, 0.25, 20);
    }
    const power = Math.min(1, t / 24) * (t > 145 ? (160 - t) / 15 : 1);
    const foes = boss.foes.all();
    for (const whirl of list) {
      if (t === 2) boss.sound("FIRECHARGE_USE", 3, 0.5, whirl.at);
      if (t % 15 === 0) boss.sound("BLAZE_BURN", 2.5, 0.6 + whirl.wobble * 0.1, whirl.at);
      if (t >= 24 && t <= 145) {
        if (t % 20 === 4 || !foes.includes(whirl.prey)) whirl.prey = foes.reduce((best, e) => (!best || flat(e.location, whirl.at) < flat(best.location, whirl.at) ? e : best), undefined);
        const d = whirl.prey && { x: whirl.prey.location.x - whirl.at.x, z: whirl.prey.location.z - whirl.at.z }, l = d && Math.hypot(d.x, d.z);
        if (l > 0.2) {
          const sway = Math.sin((t + whirl.wobble * 10) * 0.21) * 0.4, x = d.x / l * 0.13, z = d.z / l * 0.13;
          whirl.at = boss.inside({ x: whirl.at.x + x - z * sway, y: whirl.at.y, z: whirl.at.z + z + x * sway }, boss.reach - 2);
          if (t % 4 === 0) whirl.at = boss.ground(whirl.at, 3, 12);
        }
      }
      if (t % 2 === 0 && power > 0.02) {
        // drei dichte Arme aus kleinen Flammen, darin ein engerer aus Glut, der andersherum läuft; oben Rauch, am Fuß ein Kranz
        fx.helix(dimension, "flame", whirl.at, { height: TALL * power, r0: 0.45, r1: 2.4 * power + 0.3, angle: t * 0.45 + whirl.wobble, n: 60, size: 0.26, ticks: 12, up: 0.8 });
        if (t % 4 === 0) {
          fx.helix(dimension, "flame", whirl.at, { height: TALL * 0.8 * power, r0: 0.2, r1: 1.2 * power + 0.2, turns: 2.4, spin: -600, angle: -t * 0.58 - whirl.wobble, n: 34, size: 0.22, ticks: 12, up: 0.8 });
          fx.burst(dimension, "smoke", { ...whirl.at, y: whirl.at.y + TALL * power }, { n: 6, radius: 1.3 * power, speed: 0.6, lift: 0.8, size: 0.5, ticks: 30 });
        }
        if (t % 6 === 0) {
          fx.ring(dimension, "flame", { ...whirl.at, y: whirl.at.y + 0.1 }, 1.4 * power + 0.6, { n: 16, spin: 260, size: 0.24 });
          fx.burst(dimension, "flame", { ...whirl.at, y: whirl.at.y + 0.5 }, { n: 1, radius: 0.3, speed: 0.2, size: 0.8, ticks: 16 });
        }
      }
      for (const e of foes) {
        const l = e.location, x = whirl.at.x - l.x, z = whirl.at.z - l.z, d = Math.hypot(x, z), y = l.y - whirl.at.y;
        if (d > REACH + 1.5 || y < -1 || y > TALL) continue;
        const pull = (d > REACH ? 0.05 : 0.08) * power, ix = d < 1e-3 ? 0 : x / d, iz = d < 1e-3 ? 0 : z / d;
        boss.fling(e, { x: ix * pull - iz * 0.09 * power, y: d < REACH ? 0.07 * power : 0, z: iz * pull + ix * 0.09 * power });
        if (d < REACH && t % 10 === 0) boss.hit([e], { damage: 5 * power, afflict: burn(4) });
      }
    }
    if (t === 150) for (const whirl of list) {
      boss.sound("FIRE_EXTINGUISH", 2, 0.6, whirl.at);
      fx.spatter(boss.dimension, { ...whirl.at, y: whirl.at.y + 0.5 }, 12, 0.8);
    }
  },
});

/**
 * Magmaspalten: Er stampft, und von seinen Pranken reißen glühende Spalten sternförmig über den Boden – eine genau auf das Ziel zu. Einen Herzschlag
 * später bricht aus jeder eine Wand aus Flammen: vorher zur Seite treten.
 */
const IMPACT = 16, LENGTH = 24, ERUPT = IMPACT + LENGTH + 6;
const fissures = attack({
  name: "magma_fissures", clip: "stomp", ticks: ERUPT + 26, cooldown: 300, turn: 12, weight: when(6, { far: 26, otherwise: 2 }),
  start(boss, target, run) {
    run.aim = Math.atan2(target.location.z - boss.pos.z, target.location.x - boss.pos.x);
    run.hit = new Set();
    run.cracks = [];
  },
  tick(boss, target, t, run) {
    const { dimension, pos } = boss, { cracks } = run;
    if (t === IMPACT) {
      boss.sound("GENERIC_EXPLODE", 4, 0.5);
      boss.say("roar", 5, 1.14);
      boss.shake(60, 0.6, 25);
      fx.ring(dimension, "dust", pos, 5, { n: 40, grow: 6, up: 2, size: 0.6, ticks: 20 });
      for (let i = boss.phase === 1 ? 5 : boss.phase === 2 ? 6 : 8; i > 0; i--) cracks.push([]);
      // jede reißt einen Block je Tick weit auf und glüht, bis sie aufbricht
      cracks.forEach((_, i) => {
        const a = run.aim + i * 2 * Math.PI / cracks.length, on = r => ({ x: pos.x + Math.cos(a) * r, y: pos.y + 0.04, z: pos.z + Math.sin(a) * r });
        let far = 4 + LENGTH;
        while (far > 6 && flat(on(far), boss.arena) > boss.reach) far--;
        fx.fissure(dimension, on(4), on(far), ERUPT - IMPACT + 12, { color: 0xff7a20, width: 0.75, late: 0, grow: far - 4, ground: p => boss.ground(p, 2.5, 6)?.y });
      });
    }
    const step = t - IMPACT;
    if (step > 0 && step <= LENGTH) {
      cracks.forEach((crack, i) => {
        const a = run.aim + i * 2 * Math.PI / cracks.length + Math.sin(step * 0.7 + i) * 0.06, r = 4 + step;
        const at = boss.ground({ x: pos.x + Math.cos(a) * r, y: crack.at(-1)?.y ?? pos.y, z: pos.z + Math.sin(a) * r }, 2.5, 6);
        if (flat(at, boss.arena) > boss.reach) return;
        crack.push(at);
        if (step % 3 === i % 3) fx.burst(dimension, "flame", { ...at, y: at.y + 0.2 }, { n: 4, radius: 0.35, speed: 0.5, lift: 1.5 });
        if (step % 6 === i % 6) fx.burst(dimension, "smoke", { ...at, y: at.y + 0.3 }, { n: 2, radius: 0.3, speed: 0.3, lift: 0.8, size: 0.5 });
        if (step % 4 === i % 4) fx.spatter(dimension, at, 2, 0.3);
      });
      if (step % 4 === 0) boss.sound("LAVA_POP", 3, 0.6);
    }
    // die Glut pulsiert, bis die Spalten aufbrechen
    if (step > LENGTH && t < ERUPT && step % 3 === 0) for (const crack of cracks) if (crack.length > 1) fx.line(dimension, "flame", crack[0], crack.at(-1), { n: crack.length * 0.6, size: 0.24, ticks: 8, up: 0.5, spread: 0.25 });
    if (t === ERUPT) {
      boss.sound("FIRECHARGE_USE", 5, 0.4);
      boss.sound("GENERIC_EXPLODE", 3, 0.8);
    }
    if (t < ERUPT || t >= ERUPT + 10) return;
    if ((t - ERUPT) % 3 === 0) {
      for (const crack of cracks) {
        if (crack.length < 2) continue;
        // eine Wand aus Flammenzungen, dazwischen ballt sich die Glut
        fx.line(dimension, "flame", crack[0], crack.at(-1), { n: crack.length * 2.4, size: 0.34, ticks: 13, up: 5 + (t - ERUPT) * 0.4, spread: 0.4 });
        fx.line(dimension, "flame", crack[0], crack.at(-1), { n: crack.length * 0.4, size: 0.95, ticks: 15, up: 2.6, spread: 0.3 });
      }
    }
    for (const e of boss.around(pos, 4 + LENGTH + 2, 6)) {
      const l = e.location;
      if (run.hit.has(e.id) || !cracks.some(crack => crack.some(p => flat(p, l) < 1.4 && Math.abs(l.y - p.y) < 2))) continue;
      boss.hit([e], { damage: 13, once: run.hit, push: [0, 0.85], afflict: burn(6) });
    }
  },
});

/**
 * Flammensicheln: Er schlägt Sicheln aus Feuer über den Boden – eine genau auf das Ziel zu, die anderen schräg daneben (ab der zweiten Phase fünf).
 * Wer im rechten Moment springt, lässt sie unter sich hindurch.
 */
const RELEASE = 15, LIFE = 36, SPEED = 0.8, SPAN = 9;
const crescents = attack({
  name: "flame_crescents", clip: "claw", ticks: RELEASE + LIFE + 4, cooldown: 260, turn: RELEASE - 2,
  weight: (boss, target, d, a) => (d > 5 && d < 28 ? (a < 70 ? 7 : 3) : 1),
  tick(boss, target, t, run) {
    const { dimension } = boss;
    if (t < RELEASE) {
      if (t % 4 === 0) fx.burst(dimension, "flame", boss.point(-2, 1.5, 5), { n: 6, radius: 0.7, speed: 0.6 });
      return;
    }
    if (t === RELEASE) {
      const base = Math.atan2(target.location.z - boss.pos.z, target.location.x - boss.pos.x), n = boss.phase >= 2 ? 5 : 3;
      const from = boss.ground({ x: boss.pos.x + Math.cos(base) * 3, y: boss.pos.y, z: boss.pos.z + Math.sin(base) * 3 });
      run.sweeps = Array.from({ length: n }, (_, i) => {
        const a = base + (i - (n - 1) / 2) * 22 * RAD, d = { x: Math.cos(a), z: Math.sin(a) };
        return { a, at: from, d, hit: new Set(), seen: fx.blade(dimension, from, d, { span: SPAN, speed: SPEED, ticks: LIFE, color: 0xff6a1e, ground: p => boss.ground(p, 2, 4)?.y }) };
      });
      boss.sound("FIRECHARGE_USE", 5, 0.5);
      boss.sound("BLAZE_SHOOT", 4, 0.6);
      fx.burst(dimension, "flame", { ...from, y: from.y + 0.5 }, { n: 34, radius: 1.5, speed: 2.4, lift: 1 });
    }
    const i = t - RELEASE;
    if (i > LIFE) return;
    for (const sweep of run.sweeps) {
      const { d } = sweep;
      sweep.at = boss.ground({ x: sweep.at.x + d.x * SPEED, y: sweep.at.y, z: sweep.at.z + d.z * SPEED }, 2, 4);
      // Flammen an der Schneide (ohne Klinge – zu viele Gestalten auf einmal – sind sie größer)
      if (i % 3 === 0) {
        const side = (x, up = 0.3) => fx.edge(sweep.at, d, SPAN, x, up);
        for (const [a, b] of [[-0.9, -0.3], [-0.3, 0.3], [0.3, 0.9]]) fx.line(dimension, sweep.seen ? "flame" : "fire", side(a), side(b), { n: sweep.seen ? 4 : 7, size: sweep.seen ? 0.34 : 0.7, ticks: 9, up: 1.6, spread: 0.18 });
        fx.burst(dimension, "star", side(rand(-0.9, 0.9), 0.9), { n: 2, radius: 0.25, speed: 0.4, size: 0.2, ticks: 14, color: 0xffb060 });
      }
      // (sie trifft, wo man sie sieht)
      const seen = { x: sweep.at.x - d.x * SPEED * fx.DELAY, y: sweep.at.y, z: sweep.at.z - d.z * SPEED * fx.DELAY };
      if (i >= fx.DELAY) for (const e of boss.around(seen, SPAN / 2 + 1.5, 4)) {
        const l = e.location, x = l.x - seen.x, z = l.z - seen.z, across = (x * -d.z + z * d.x) / (SPAN / 2), bow = Math.max(0, 1 - across * across), along = x * d.x + z * d.z - fx.BULGE * bow;
        if (Math.abs(across) > 1.07 || along < -1.3 || along > 0.9 || over(e, seen.y, 1.1)) continue;
        boss.hit([e], { damage: 12, once: sweep.hit, push: [0.9, 0.35], from: { x: l.x - d.x, y: l.y, z: l.z - d.z }, afflict: burn(5) });
      }
    }
  },
});

// ------------------------------------------------------------------------------------------------------------ Der Boss
defineBoss("kingdomsatwar:fire_dragon_boss", dragon("fire", {
  afflict: burn(4),
  attacks: [
    bite(20, 11.5), claw(14), tail(12), buffet(6), roar(24), trample(10), breathOf("fire", 6, 20, { afflict: burn(5) }), diveOf("fire", 7, { afflict: burn(5) }), volley({ name: "volley", shot: "fireball", count: 4, damage: 9 }),
    rainfall({ name: "meteor_rain", shot: "meteor", where: "air", phase: 2, damage: 14, at: { 8: boss => (boss.say("roar", 6, 0.97), boss.shake(70, 0.4, 30)) } }),
    eruption({ name: "eruption", phase: 2, damage: 12, waves: 2, afflict: burn(6) }), novaOf("fire", 12, 20, { afflict: burn(5) }),
    tornado, fissures, crescents,
  ],
  signature: (boss, phase) => (phase >= 3 ? "meteor_rain" : "eruption"),
  fury: { element: "fire", attacks: ["sectors", "lines"] },

  // Der Lavasee brodelt, dann steigt er auf, brüllt, und Asche regnet über den Krater
  awaken: {
    ticks: 170,
    start(boss) {
      boss.setMode("ghost");
      boss.place({ x: boss.home.x, y: boss.home.y - 11, z: boss.home.z });
      boss.gesture("state_awakening");
    },
    tick(boss, t) {
      const { dimension, home } = boss, rise = Math.min(1, Math.max(0, (t - 50) / 70));
      boss.glide({ x: home.x, y: home.y - 11 * (1 - rise) ** 3, z: home.z });
      if (t < 50) {
        if (t % 4 === 0) fx.disc(dimension, "flame", { ...home, y: home.y + 0.3 }, 5, { n: 14, up: 1.6, ticks: 16, size: 0.4 });
        if (t % 8 === 0) {
          fx.burst(dimension, "smoke", { ...home, y: home.y + 1 }, { n: 8, radius: 3, speed: 0.8, size: 0.8, ticks: 30 });
          boss.sound("LAVA_POP", 3, 0.5, home);
          boss.sound("LAVA_AMBIENT", 3, 0.6, home);
        } else if (t % 8 === 4) fx.spatter(dimension, { ...home, y: home.y + 0.2 }, 10, 4.5);
        if (t === 30) boss.say("ambient", 5, 0.95);
        return;
      }
      if (t === 50) {
        boss.sound("GENERIC_EXPLODE", 5, 0.5, home);
        fx.blast(dimension, { ...home, y: home.y + 1 }, true);
        fx.column(dimension, "fire", home, 3, 6, { n: 80, up: 9, size: 0.8, ticks: 26 });
        fx.spatter(dimension, { ...home, y: home.y + 2 }, 60, 3.5);
      }
      if (t < 125) {
        if (t % 3 === 0) fx.burst(dimension, "flame", { ...boss.pos, y: boss.pos.y + 2 }, { n: 16, radius: 3.5, speed: 1.4, lift: 2 });
        if (t % 6 === 0) boss.sound("LAVA_POP", 3, 0.4, home);
        return;
      }
      if (t === 132) {
        boss.say("roar", 8, 0.92);
        boss.shake(90, 0.9, 35);
      }
      if (t > 132 && t % 3 === 0) {
        const a = rand(0, 2 * Math.PI), r = rand(0, 26);
        fx.burst(dimension, "smoke", { x: home.x + Math.cos(a) * r, y: home.y + 16, z: home.z + Math.sin(a) * r }, { n: 8, radius: 4, speed: 0.4, lift: -1.6, size: 0.18, ticks: 60, color: 0xc8c0b8 });
      }
    },
  },

  death: fallen({ sparks: "flame" }),
}));
