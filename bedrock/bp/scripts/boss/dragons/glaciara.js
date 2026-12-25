// Glaciara, die Frostkönigin: schläft zusammengerollt in einem riesigen Eiskristall und sprengt ihn beim Erwachen. Schneller und wendiger als
// Pyrrhon, dafür etwas weniger Leben.
import { BlockVolume } from "@minecraft/server";
import { AFFLICT, attack, defineBoss, eruption, fx, give, middle, placeFor, RAD, rainfall, segmentDistance, shoot, unit, volley, when } from "../core/index.js";
import { clamp, flat, rand } from "../../core/vec.js";
import { bite, breathOf, buffet, claw, diveOf, dragon, fallen, novaOf, roar, tail } from "./common.js";

const chill = seconds => e => AFFLICT.freeze(e, seconds);
const ICE = "minecraft:packed_ice", CRYSTAL = "kingdomsatwar:frost_crystal";

/** Eine Eissäule mit Frostkristall an der Spitze, die nach sechs Sekunden schmilzt. */
function pillar(boss, spot) {
  const tall = 3 + Math.floor(Math.random() * 3);
  for (let y = 0; y < tall; y++) placeFor(boss.dimension, { x: spot.x, y: spot.y + y + 0.1, z: spot.z }, y === tall - 1 ? CRYSTAL : ICE, 120 + y * 4);
  fx.burst(boss.dimension, "frost", { ...spot, y: spot.y + 1.5 }, { n: 18, radius: 0.6, speed: 3 });
  boss.sound("GLASS_BREAK", 2, 0.5, spot);
}

/** Schneesturm: Wer ihr nah ist, wird im Kreis herumgeweht, friert und nimmt Schaden – Abstand halten. */
const blizzard = attack({
  name: "blizzard", clip: "special_1", ticks: 100, cooldown: 280, weight: when(4, { far: 16 }),
  tick(boss, target, t) {
    const { dimension, pos } = boss, radius = 20;
    if (t === 0) fx.circle(dimension, boss.ground(pos), radius, 16, { color: boss.color });
    if (t === 6) boss.say("roar", 5, 1.03);
    if (t < 16 || t > 92) return;
    if (t % 10 === 6) boss.sound("ELYTRA_FLYING", 3, 0.5);
    if (t % 3 === 0) {
      for (const [r, y] of [[5, 1], [10, 2.5], [16, 1.2]]) fx.ring(dimension, r === 10 ? "frost" : "snow", { ...pos, y: pos.y + y }, r, { n: 10 + r, spin: 150, height: 3, size: 0.34, ticks: 14 });
      fx.burst(dimension, "snow", { ...pos, y: pos.y + 4 }, { n: 14, radius: 10, speed: 1, size: 0.2, ticks: 26 });
    }
    if (t % 10) return;
    for (const e of boss.around(pos, radius, 8)) {
      const x = e.location.x - pos.x, z = e.location.z - pos.z, d = Math.max(1, Math.hypot(x, z)), fall = 1 - Math.min(1, d / radius) * 0.5;
      boss.fling(e, { x: -z / d * 0.45 * fall + x / d * 0.1, y: 0.05, z: x / d * 0.45 * fall + z / d * 0.1 });
      boss.hit([e], { damage: 3 * fall, afflict: chill(2) });
    }
  },
});

/**
 * Eisgefängnis: Frost wirbelt um das Ziel, dann schließt sich eine Hülle aus Eis – wer rechtzeitig weiterläuft, zieht den Frost nur hinter sich her. (In Java
 * hält er mit jedem Schritt mit; hier folgt er langsamer, als man rennt.)
 */
const FROST = 0.2, SHELL = 1.7;
const prison = attack({
  name: "ice_prison", clip: "special_2", ticks: 50, cooldown: 260, turn: 30, where: "any", weight: when(4, { near: 6, far: 30, angle: 60 }),
  start(boss, target, run) {
    run.victim = target;
  },
  tick(boss, target, t, run) {
    const v = boss.foes.is(run.victim) ? run.victim : target, { dimension } = boss, l = v.location, far = run.at ? flat(run.at, l) : 0;
    run.at = far > FROST ? { x: run.at.x + (l.x - run.at.x) / far * FROST, y: l.y, z: run.at.z + (l.z - run.at.z) / far * FROST } : { ...l };
    const { at } = run;
    if (t < 30) {
      if (t % 4 === 0) fx.circle(dimension, boss.ground(at, 1, 6), SHELL, 5, { color: boss.color, fill: t >= 24 });
      if (t % 3 === 0) {
        fx.helix(dimension, "frost", at, { height: 2.2, r0: 1.1, r1: 1.3, angle: t * 0.5, n: 14, size: 0.24, ticks: 8 });
        const mouth = boss.mouth, m = middle(v);
        fx.spray(dimension, "snow", mouth, unit({ x: m.x - mouth.x, y: m.y - mouth.y, z: m.z - mouth.z }), { n: 5, speed: 16, spread: 1, ticks: 12 });
      }
      if (t === 4) boss.sound("PLAYER_HURT_FREEZE", 3, 0.5, boss.mouth);
      return;
    }
    if (t !== 30) return;
    const x = Math.floor(at.x), y = Math.floor(at.y + 0.1), z = Math.floor(at.z), put = (a, b, c) => placeFor(dimension, { x: x + a, y: y + b, z: z + c }, ICE, 80);
    for (const h of [0, 1]) for (const [a, c] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) put(a, h, c);
    put(0, 2, 0);
    if (flat(l, at) <= SHELL) {
      v.clearVelocity?.();
      v.teleport({ x: x + 0.5, y: l.y, z: z + 0.5 });
      boss.hit([v], { damage: 1, afflict: chill(4) });
    }
    boss.sound("GLASS_PLACE", 3, 0.5, at);
    boss.sound("AMETHYST_BLOCK_BREAK", 2, 0.6, at);
    fx.burst(dimension, "frost", { ...at, y: at.y + 1 }, { n: 30, radius: 0.9, speed: 2 });
  },
});

/** Frostlanze: Ein gleißender Strahl schwenkt im weiten Bogen über den Boden. Wen er trifft, der erstarrt; wo er entlangfuhr, liegt Raureif. */
const LOAD = 22, SWING = 44, LANCE = 26;
const lance = attack({
  name: "frost_beam", clip: "breath", ticks: LOAD + SWING + 24, cooldown: 320, phase: 2, turn: LOAD, weight: when(7, { near: 6, far: LANCE, angle: 60, otherwise: 1 }),
  start(boss, target, run) {
    run.side = Math.random() < 0.5 ? 1 : -1;
    run.rime = [];
    run.last = new Map();
  },
  tick(boss, target, t, run) {
    const { dimension, pos, mouth } = boss;
    if (t < LOAD) {
      if (t % 3 === 0) fx.burst(dimension, "frost", mouth, { n: 12, radius: 3.4, speed: -5, ticks: 12, drag: 0 });
      if (t % 6 === 0) boss.sound("AMETHYST_BLOCK_RESONATE", 3, 0.6 + t * 0.03, mouth);
      if (t === LOAD - 1) {
        run.angle = Math.atan2(target.location.z - pos.z, target.location.x - pos.x);
        run.reach = clamp(flat(target.location, pos), 8, LANCE);
      }
      return;
    }
    const i = t - LOAD;
    if (i < SWING) {
      const a = run.angle + 55 * RAD * (2 * i / (SWING - 1) - 1) * run.side;
      const end = boss.ground(boss.inside({ x: pos.x + Math.cos(a) * run.reach, y: pos.y, z: pos.z + Math.sin(a) * run.reach }, boss.reach));
      fx.line(dimension, "glow", mouth, end, { n: 40, color: 0xd8f6ff, size: 0.5, ticks: 3, spread: 0.06 });
      if (i % 2 === 0) {
        fx.line(dimension, "frost", mouth, end, { n: 12, size: 0.35, ticks: 8, spread: 0.4 });
        fx.burst(dimension, "snow", { ...end, y: end.y + 0.3 }, { n: 8, radius: 0.6, speed: 2.4, size: 0.3 });
        run.rime.push(end);
        if (i % 4 === 0) fx.flat(dimension, "disk", end, 0.8, 1.6, 60, { color: 0xbfeaff, alpha: 0.5 });
      }
      if (i % 5 === 0) boss.sound("GLASS_BREAK", 2, 0.5 + Math.random() * 0.3, end);
      if (i === 0) boss.sound("kingdomsatwar:entity.dragon.breath.ice", 5, 0.6, mouth);
      for (const e of boss.around(pos, LANCE + 4, 30)) {
        const near = flat(e.location, end) < 2.2 && Math.abs(e.location.y - end.y) < 2.5;
        if (!near && segmentDistance(middle(e), mouth, end) > 1.5) continue;
        if (t - (run.last.get(e.id) ?? -9) < 6) continue;
        run.last.set(e.id, t);
        boss.hit([e], { damage: 6, afflict: chill(3) });
      }
    }
    if (t % 4 === 0) for (const e of boss.around(pos, LANCE + 4, 30)) if (run.rime.some(p => flat(p, e.location) < 1.6)) give(e, "slowness", 30, 1);
  },
});

/** Splittersturm: Ein Kranz aus zwölf Eiskristallen dreht sich immer schneller und schießt nach allen Seiten davon; die zweite Welle trifft die Lücken, die dritte zielt. */
const SHARDS = 12;
const shards = attack({
  name: "shard_nova", clip: "ring", ticks: 76, cooldown: 260, weight: when(6, { far: 20, otherwise: 3 }),
  start(boss, target, run) {
    run.spin = Math.random() * 2 * Math.PI;
  },
  tick(boss, target, t, run) {
    const { dimension, pos } = boss, radius = 4.5 + Math.min(t, 24) * 0.12;
    const spot = (i, shift) => {
      const a = run.spin + shift + i * 2 * Math.PI / SHARDS;
      return { x: pos.x + Math.cos(a) * radius, y: pos.y + 1.4, z: pos.z + Math.sin(a) * radius };
    };
    const wave = shift => {
      for (let i = 0; i < SHARDS; i++) {
        const p = spot(i, shift);
        shoot(boss, "ice_spear", p, { x: p.x - pos.x, y: 0, z: p.z - pos.z }, 0.95, 9);
      }
      boss.sound("GLASS_BREAK", 4, 0.55);
      boss.sound("TRIDENT_THROW", 4, 0.6);
    };
    if (t <= 26) {
      run.spin += 0.04 + t * 0.006;
      if (t % 3 === 0) for (let i = 0; i < SHARDS; i++) fx.stand(dimension, "crystal", { ...spot(i, 0), y: pos.y + 0.7 }, { width: 0.8, height: 1.3, ticks: 5, rise: 0.02, sink: 0.05 });
      if (t % 6 === 0) boss.sound("AMETHYST_CLUSTER_PLACE", 3, 0.7 + t * 0.03);
    }
    if (t === 28) wave(0);
    if (t === 42 && boss.phase >= 2) wave(Math.PI / SHARDS);
    if (t === 56 && boss.phase >= 3) {
      for (const e of boss.around(pos, 34, 20)) {
        const m = middle(e), d = unit({ x: m.x - pos.x, y: m.y - pos.y - 1.4, z: m.z - pos.z });
        shoot(boss, "ice_spear", { x: pos.x + d.x * radius, y: pos.y + 1.4 + d.y * radius, z: pos.z + d.z * radius }, d, 1.15, 9);
      }
      boss.sound("GLASS_BREAK", 4, 0.7);
    }
  },
});

/**
 * Eiswirbel: Sie dreht sich einmal (ab der zweiten Phase anderthalbmal) um sich selbst und speit Frost. Wer vor dem Kegel herläuft, entgeht ihm: Er beginnt
 * nicht auf dem Ziel, sondern ein Stück daneben (ASIDE Grad), und solange sie ausholt, zeigen ein Fächer am Boden, wo, und Linien davor, wohin sie sich dreht.
 */
const WINDUP = 14, SPIN = 56, ASIDE = 55;
const whirl = attack({
  name: "frost_spin", clip: "breath", ticks: WINDUP + SPIN + 12, cooldown: 320, turn: 4, weight: when(6, { far: 16, otherwise: 2 }),
  start(boss, target, run) {
    run.turn = (Math.random() < 0.5 ? 1 : -1) * (boss.phase >= 2 ? 540 : 360) / SPIN;
    run.last = new Map();
  },
  tick(boss, target, t, run) {
    const { dimension } = boss;
    if (t === 0) boss.say("roar", 5, 1.3);
    if (t === 4) {
      const l = target.location, way = Math.sign(run.turn);
      run.yaw = Math.atan2(l.z - boss.pos.z, l.x - boss.pos.x) - way * ASIDE * RAD;
      const at = boss.ground(boss.pos), on = (a, r) => ({ x: at.x + Math.cos(a) * r, y: at.y + 0.13, z: at.z + Math.sin(a) * r }), look = a => ({ x: Math.cos(a), z: Math.sin(a) });
      fx.fan(dimension, at, look(run.yaw), 16, 15, WINDUP - 2, { color: boss.color, inner: 3 });
      for (const k of [1, 2, 3]) {
        const a = run.yaw + way * (16 + k * 13) * RAD;
        fx.beam(dimension, on(a, 4), on(a, 14), { wide: 0.1, ticks: WINDUP - 2, color: boss.color, seam: true, alpha: 0.95 - k * 0.2 });
      }
    }
    if (t < WINDUP) {
      if (t % 3 === 0) fx.burst(dimension, "frost", boss.mouth, { n: 8, radius: 1, speed: 0.6 });
      if (t >= 4) boss.turnTo({ x: boss.pos.x + Math.cos(run.yaw) * 9, y: boss.pos.y, z: boss.pos.z + Math.sin(run.yaw) * 9 }, 12);
      return;
    }
    if (t >= WINDUP + SPIN) return;
    boss.yaw += run.turn;
    boss.head = boss.yaw;
    const mouth = boss.mouth, d = boss.forward;
    if (t === WINDUP) {
      boss.sound("kingdomsatwar:entity.dragon.breath.ice", 5, 1.3, mouth);
      boss.sound("POWDER_SNOW_BREAK", 4, 0.5, mouth);
    }
    const floor = boss.ground({ x: boss.pos.x + d.x * 11, y: boss.pos.y, z: boss.pos.z + d.z * 11 }, 3, 8);
    const dir = unit({ x: floor.x - mouth.x, y: floor.y - mouth.y, z: floor.z - mouth.z });
    fx.spray(dimension, "frost", mouth, dir, { n: 8, speed: 22, spread: 3.2, size: 0.5, ticks: 13 });
    if (t % 2 === 0) fx.burst(dimension, "snow", { ...floor, y: floor.y + 0.3 }, { n: 8, radius: 1.4, speed: 1.4, size: 0.35 });
    if (t % 8 === 0) boss.sound("POWDER_SNOW_STEP", 3, 0.6, floor);
    for (const e of boss.cone(mouth, dir, 15, 16)) {
      if (t - (run.last.get(e.id) ?? -99) < 12) continue;
      run.last.set(e.id, t);
      boss.hit([e], { damage: 9, afflict: chill(3) });
    }
  },
});

/** In diesem Augenblick zerspringt der Kristall. */
const SHATTER = 88;
defineBoss("kingdomsatwar:ice_dragon_boss", dragon("ice", {
  afflict: chill(3),
  flies: { air: [220, 420] },
  attacks: [
    bite(17, 11), claw(12), tail(11), buffet(6), roar(24), breathOf("ice", 5, 21, { mist: "snow", afflict: chill(3), inhale: ["PLAYER_HURT_FREEZE", 2, 0.5] }), diveOf("ice", 6, { afflict: chill(3) }),
    volley({ name: "volley", shot: "ice_spear", count: 5, damage: 8, sound: ["GLASS_BREAK", 3, 0.8] }), blizzard, prison,
    eruption({ name: "ice_spikes", phase: 2, waves: 2, warn: 15, radius: 1.9, range: 34, extra: 4, damage: 11, up: 1, cooldown: 190, afflict: chill(3), show: pillar, sound: ["GLASS_BREAK", 3, 0.4], weight: when(5, { far: 34 }) }),
    rainfall({ name: "icicle_rain", shot: "icicle", where: "air", phase: 2, to: 98, every: 4, height: 30, speed: 1.1, damage: 12, radius: 2.4, aimed: 0.75, scatter: 6, around: 24, cooldown: 300,
      at: { 8: boss => (boss.say("roar", 6, 1), boss.sound("AMETHYST_BLOCK_RESONATE", 4, 0.5), boss.shake(70, 0.3, 25)) } }),
    novaOf("ice", 11, 20, { afflict: chill(3) }), lance, shards, whirl,
  ],
  signature: (boss, phase) => (phase >= 3 ? "icicle_rain" : "blizzard"),
  fury: { element: "ice", attacks: ["beams", "sectors"] },

  // Bis der Kristall zerspringt, ist von ihr nichts zu sehen
  awaken: {
    ticks: 175,
    start(boss) {
      boss.setMode("ghost");
      boss.place({ x: boss.home.x, y: boss.home.y - 26, z: boss.home.z });
      boss.gesture("state_awakening");
    },
    tick(boss, t) {
      const { dimension, home } = boss, c = { x: home.x, y: home.y, z: home.z };
      boss.vel = { x: 0, y: 0, z: 0 };
      if (t < SHATTER) {
        if (t % 6 === 0) {
          fx.ring(dimension, "frost", { ...c, y: c.y + 0.3 }, 3 + t * 0.12, { n: 22, up: 0.6 });
          fx.burst(dimension, "star", { ...c, y: c.y + 4 }, { n: 8, radius: 2.6, speed: 0.6, color: 0xcff4ff, ticks: 24 });
        }
        if (t % 12 === 0) boss.sound("AMETHYST_BLOCK_CHIME", 3, 0.4 + t * 0.006, c);
        if (t % 20 === 10) {
          boss.sound("GLASS_HIT", 3, 0.5, c);
          fx.burst(dimension, "frost", { ...c, y: c.y + 4 }, { n: 18, radius: 3, speed: 2 });
        }
        if (t === 40) boss.sound(`${boss.def.voice}.ambient`, 5, 0.95, c);
        return;
      }
      if (t === SHATTER) {
        const x = Math.floor(c.x), y = Math.floor(c.y), z = Math.floor(c.z);
        dimension.fillBlocks(new BlockVolume({ x: x - 10, y: y - 1, z: z - 10 }, { x: x + 10, y: y + 21, z: z + 10 }), "minecraft:air", { blockFilter: { includeTypes: [CRYSTAL] }, ignoreChunkBoundErrors: true });
        boss.place(home);
        for (const noise of [["GLASS_BREAK", 6, 0.4], ["AMETHYST_CLUSTER_BREAK", 5, 0.5], ["GENERIC_EXPLODE", 4, 0.7]]) boss.sound(...noise, c);
        fx.burst(dimension, "frost", { ...c, y: c.y + 4 }, { n: 90, radius: 5, speed: 9, size: 0.55, ticks: 26 });
        for (let i = 0; i < 12; i++) fx.burst(dimension, "frost", { x: c.x + rand(-7, 7), y: c.y + rand(1, 16), z: c.z + rand(-7, 7) }, { n: 10, radius: 1.2, speed: 4, lift: -5 });
        fx.wave(dimension, c, 2, 14, 16, { color: 0xcff4ff, sprite: "snow" });
        boss.shake(90, 1, 25);
        boss.hit(boss.around(c, 9, 6), { push: [1.6, 0.6], from: c, afflict: chill(3) });
      }
      if (t < 130) {
        if (t % 4 === 0) fx.burst(dimension, "snow", { ...c, y: c.y + 3 }, { n: 14, radius: 4, speed: 2, ticks: 24 });
        return;
      }
      if (t === 134) {
        boss.say("roar", 8, 0.95);
        boss.shake(90, 0.8, 30);
      }
      if (t > 134 && t % 3 === 0) {
        const a = rand(0, 2 * Math.PI), r = rand(0, 26);
        fx.burst(dimension, "snow", { x: c.x + Math.cos(a) * r, y: c.y + 15, z: c.z + Math.sin(a) * r }, { n: 10, radius: 4, speed: 0.5, lift: -2, size: 0.22, ticks: 60 });
      }
    },
  },
  death: fallen({ sparks: "frost", mist: "snow", crack: ["GLASS_BREAK", 2, 0.7], last: [["GLASS_BREAK", 6, 0.5], ["TOTEM_USE", 3, 0.7]], glow: 0xcff4ff }),
}));
