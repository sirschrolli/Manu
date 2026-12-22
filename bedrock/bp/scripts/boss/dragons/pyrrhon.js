// Pyrrhon, der Aschenfürst: steigt beim Erwachen aus dem Lavasee seines Kraters. Das Muster für einen vollständigen Boss (siehe boss/README.md).
import { AFFLICT, attack, defineBoss, eruption, fx, rainfall, RAD, volley, when } from "../core/index.js";
import { flat, rand } from "../../core/vec.js";
import { bite, breathOf, buffet, claw, diveOf, dragon, novaOf, roar, sink, tail, trample } from "./common.js";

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
        fx.helix(dimension, "fire", whirl.at, { height: TALL * power, r0: 0.45, r1: 2.4 * power + 0.3, angle: t * 0.45 + whirl.wobble, n: 22, size: 0.55, ticks: 7, up: 1 });
        if (t % 6 === 0) {
          fx.ring(dimension, "flame", { ...whirl.at, y: whirl.at.y + 0.1 }, 1.4 * power + 0.6, { n: 10, spin: 260 });
          fx.burst(dimension, "smoke", { ...whirl.at, y: whirl.at.y + TALL * power }, { n: 4, radius: 1.2, speed: 0.8, size: 0.8, ticks: 26 });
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
    if (t === 150) for (const whirl of list) boss.sound("FIRE_EXTINGUISH", 2, 0.6, whirl.at);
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
    }
    const step = t - IMPACT;
    if (step > 0 && step <= LENGTH) {
      cracks.forEach((crack, i) => {
        const a = run.aim + i * 2 * Math.PI / cracks.length + Math.sin(step * 0.7 + i) * 0.06, r = 4 + step;
        const at = boss.ground({ x: pos.x + Math.cos(a) * r, y: crack.at(-1)?.y ?? pos.y, z: pos.z + Math.sin(a) * r }, 2.5, 6);
        if (flat(at, boss.arena) > boss.reach) return;
        crack.push(at);
        if (step % 2 === 0) fx.flat(dimension, "cracks", at, 0.7, 1.3, ERUPT - t + 8, { color: 0xff7a20, angle: Math.random() * 360 });
        if (step % 3 === i % 3) fx.burst(dimension, "flame", { ...at, y: at.y + 0.2 }, { n: 3, radius: 0.4, speed: 0.5, lift: 1.5 });
      });
      if (step % 4 === 0) boss.sound("LAVA_POP", 3, 0.6);
    }
    if (t === ERUPT) {
      boss.sound("FIRECHARGE_USE", 5, 0.4);
      boss.sound("GENERIC_EXPLODE", 3, 0.8);
    }
    if (t < ERUPT || t >= ERUPT + 10) return;
    if ((t - ERUPT) % 3 === 0) {
      for (const crack of cracks) {
        if (crack.length < 2) continue;
        fx.line(dimension, "fire", crack[0], crack.at(-1), { n: crack.length * 1.6, size: 0.7, ticks: 13, up: 5 + (t - ERUPT) * 0.4, spread: 0.45 });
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
        const a = base + (i - (n - 1) / 2) * 22 * RAD;
        return { a, at: from, d: { x: Math.cos(a), z: Math.sin(a) }, hit: new Set() };
      });
      boss.sound("FIRECHARGE_USE", 4, 0.6);
      boss.sound("PLAYER_ATTACK_SWEEP", 4, 0.5);
    }
    const i = t - RELEASE;
    if (i > LIFE) return;
    for (const sweep of run.sweeps) {
      const { d } = sweep;
      sweep.at = boss.ground({ x: sweep.at.x + d.x * SPEED, y: sweep.at.y, z: sweep.at.z + d.z * SPEED }, 2, 4);
      // die Mitte läuft voraus, die Enden bleiben zurück
      if (i % 2 === 0) {
        const side = x => ({ x: sweep.at.x - d.z * x * SPAN / 2 - d.x * 1.6 * x * x, y: sweep.at.y + 0.3, z: sweep.at.z + d.x * x * SPAN / 2 - d.z * 1.6 * x * x });
        for (const [a, b] of [[-1, -0.35], [-0.35, 0.35], [0.35, 1]]) fx.line(dimension, "fire", side(a), side(b), { n: 6, size: 0.7, ticks: 6, up: 2.2, spread: 0.12 });
      }
      for (const e of boss.around(sweep.at, SPAN / 2 + 1, 3)) {
        const l = e.location, x = l.x - sweep.at.x, z = l.z - sweep.at.z, across = (x * -d.z + z * d.x) / (SPAN / 2), along = x * d.x + z * d.z + 1.6 * across * across;
        if (Math.abs(across) > 1.05 || along < -1.3 || along > 0.9 || l.y - sweep.at.y > 1.1) continue;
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
        }
        if (t === 30) boss.say("ambient", 5, 0.95);
        return;
      }
      if (t === 50) {
        boss.sound("GENERIC_EXPLODE", 5, 0.5, home);
        fx.blast(dimension, { ...home, y: home.y + 1 }, true);
        fx.column(dimension, "fire", home, 3, 6, { n: 80, up: 9, size: 0.8, ticks: 26 });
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

  death: {
    tick(boss, t) {
      const { dimension } = boss, body = { x: boss.pos.x, y: boss.pos.y + 3 * sink(t), z: boss.pos.z };
      if (t === 1) boss.say("death", 8, 0.95);
      if (t < 60) {
        if (t % 3 === 0) fx.burst(dimension, "flame", body, { n: 16, radius: 3, speed: 1.4 });
        if (t % 10 === 0) {
          const at = { x: body.x + rand(-4, 4), y: body.y + rand(0, 3), z: body.z + rand(-4, 4) };
          fx.blast(dimension, at);
          boss.sound("GENERIC_EXPLODE", 2, 0.9, at);
        }
        if (t === 30) boss.say("hurt", 6, 0.9);
      } else if (t < 130) {
        if (t % 5 === 0) fx.burst(dimension, "smoke", { ...body, y: body.y + 1.5 }, { n: 14, radius: 3.4, speed: 0.8, lift: 1.4, size: 0.7, ticks: 32 });
      } else {
        if (t % 4 === 0) fx.burst(dimension, "fire", body, { n: 20, radius: 4, speed: 1.6 });
        if (t === 160) {
          fx.blast(dimension, body, true);
          fx.burst(dimension, "star", body, { n: 80, radius: 3, speed: 8, color: 0xffd080, ticks: 34 });
          boss.sound("GENERIC_EXPLODE", 6, 0.6, body);
          boss.sound("TOTEM_USE", 3, 0.6, body);
        }
      }
    },
  },
}));
