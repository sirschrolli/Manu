// Marena, Erzmagierin der Gezeiten: An ihrer Wasserhülle gleiten viele Geschosse ab, und wer sie bedrängt, den spült eine Welle fort.
import { wave as surge } from "../../core/shapes.js";
import { soon } from "../../core/time.js";
import { dist, flat, rand } from "../../core/vec.js";
import { AFFLICT, defineBoss, fx, give, middle, shoot, spin, unit } from "../core/index.js";
import { mage } from "./common.js";
import { ahead, announce, anyone, down, gather, lead, mark, TAU, tip, toward, twice, victims, wide } from "./tools.js";

const RAD = Math.PI / 180, FOAM = 0xd6f4ff;
const drench = seconds => e => (AFFLICT.soak(e, seconds), e.extinguishFire(false));
function splash(boss, at, size = 1) {
  fx.burst(boss.dimension, "water", { ...at, y: at.y + 0.3 }, { n: 26 * size, radius: 0.6 * size, speed: 4 + size, lift: -8, size: 0.4, ticks: 20 });
  fx.burst(boss.dimension, "cloud", { ...at, y: at.y + 0.3 }, { n: 8 * size, radius: 0.6 * size, speed: 1.6, size: 0.45, color: FOAM });
}
/** Eine Wasserblase um ein Wesen, solange man sie alle vier Ticks neu zeichnet. */
const bubble = (boss, e, size = 2.8) => fx.stand(boss.dimension, "sphere", { ...e.location, y: e.location.y + 0.9 - size / 2 }, { width: size, height: size, ticks: 6, rise: 0.02, sink: 0.05, color: 0x9fe8ff, alpha: 0.85 });

/** Eine Flutwelle, acht Blöcke breit, rollt durch den Saal und reißt mit, wen sie erfasst. */
const WIDTH = 8, PACE = 0.5;
function wave(boss, from, dir) {
  const { dimension } = boss, side = { x: -dir.z, z: dir.x }, hit = new Set();
  // als Ganzes, mit Gischt auf dem Kamm; ist dafür kein Platz mehr, aus lauter Tropfen
  const whole = surge(dimension, from, Math.atan2(-dir.x, dir.z) / RAD, { width: WIDTH, far: PACE * 44, ticks: 44 });
  for (let i = -3; i <= 3 && !whole; i++) {
    const at = { x: from.x + side.x * i * WIDTH / 7, y: from.y + 0.4, z: from.z + side.z * i * WIDTH / 7 };
    fx.spray(dimension, "water", at, dir, { n: 9, speed: PACE * 20, spread: 0.6, size: 0.7, ticks: 44, drag: 0 });
    fx.spray(dimension, "cloud", { ...at, y: at.y + 0.9 }, dir, { n: 4, speed: PACE * 20, spread: 0.5, size: 0.5, ticks: 44, drag: 0, color: FOAM });
  }
  boss.during(44, i => {
    if (!boss.fighting) return false;
    const c = { x: from.x + dir.x * PACE * i, y: from.y, z: from.z + dir.z * PACE * i };
    if (i % 4 === 0) {
      const high = whole ? 2.2 : 0.5, edge = k => ({ x: c.x + side.x * WIDTH / 2 * k, y: c.y + high, z: c.z + side.z * WIDTH / 2 * k });
      fx.line(dimension, whole ? "cloud" : "water", edge(-1), edge(1), { n: whole ? 12 : 22, up: whole ? 0.5 : 1.6, size: whole ? 0.4 : 0.55, ticks: 9, spread: 0.5, ...(whole ? { color: FOAM } : {}) });
    }
    if (i < fx.DELAY) return true;
    const seen = { x: c.x - dir.x * PACE * fx.DELAY, y: c.y, z: c.z - dir.z * PACE * fx.DELAY };            // (sie trifft, wo man sie sieht)
    for (const e of boss.around(seen, WIDTH * 0.6, 3)) {
      const x = e.location.x - seen.x, z = e.location.z - seen.z;
      if (hit.has(e.id) || Math.abs(x * dir.x + z * dir.z) > 1.3 || Math.abs(x * side.x + z * side.z) > WIDTH / 2) continue;
      hit.add(e.id);
      boss.hit([e], { damage: twice(boss, 8), afflict: drench(3) });
      boss.fling(e, { x: dir.x * 1.4, y: 0.45, z: dir.z * 1.4 });
    }
    return true;
  });
}

defineBoss("kingdomsatwar:water_mage", mage("water", {
  fury: ["pull", "sectors"], immune: /drown/, reach: 7,
  sign: (boss, target, ticks) => announce(boss, target, 7 * wide(boss), 0.6, ticks),
  /** Woge: drängt alles vor ihr zurück; ab der zweiten Phase heilt sie sich dabei. */
  spell(boss, target) {
    const reach = 7 * wide(boss), { from, dir, foes } = ahead(boss, target, reach, 0.6), low = { ...from, y: from.y - 0.8 };
    fx.spray(boss.dimension, "water", low, dir, { n: 40, speed: reach * 1.7, spread: reach * 0.5, size: 0.45, ticks: 14, lift: -3 });
    fx.spray(boss.dimension, "cloud", low, dir, { n: 14, speed: reach * 1.4, spread: reach * 0.4, size: 0.55, ticks: 13, color: FOAM });
    boss.hit(foes, { damage: 2, push: [1.8 * wide(boss), 0.5], afflict: drench(2) });
    if (boss.phase >= 2) boss.mend(boss.phase >= 3 ? 5 : 3);
    boss.sound("GENERIC_SPLASH", 1.2, 0.8);
  },
  strike: {
    name: "tidal_wave", ticks: 36,
    tick(boss, target, t, run) {
      if (t === 2) {
        boss.sound("BUBBLE_COLUMN_UPWARDS_INSIDE", 2, 0.6);
        const base = toward(boss, target), foot = boss.ground(boss.pos, 1, 5);
        run.ways = (boss.phase >= 3 ? [-40, 0, 40] : [0]).map(turn => spin(base, turn * RAD)).map(d => ({ d, from: { x: foot.x + d.x * 1.5, y: foot.y, z: foot.z + d.z * 1.5 } }));
        for (const { d, from } of run.ways) fx.lane(boss.dimension, from, { x: from.x + d.x * PACE * 40, y: from.y, z: from.z + d.z * PACE * 40 }, WIDTH / 2, 20, { color: boss.color });
      }
      if (t < 12) return gather(boss, t, "water");
      if (t !== 12) return;
      for (const { d, from } of run.ways) wave(boss, from, d);
      boss.sound("GENERIC_SPLASH", 2.4, 0.5);
      boss.sound("PLAYER_SPLASH_HIGH_SPEED", 2, 0.6);
    },
  },
  trap: {
    name: "bubble_prison", ticks: 20,
    tick(boss, target, t) {
      if (t !== 2) return;
      boss.say("cast", 1.6, 1.05);
      for (const victim of victims(boss, target, boss.phase >= 3 ? 2 : 1)) {
        mark(boss, lead(boss, victim), 1.5, 16, at => {
          if (!boss.foes.is(victim) || flat(victim.location, at) > 1.7) {
            splash(boss, at);
            return boss.sound("GENERIC_SPLASH", 1, 1.4, at);
          }
          // gefangen: Die Blase hebt ihn empor, er ringt nach Luft
          boss.sound("BUBBLE_COLUMN_UPWARDS_INSIDE", 1.6, 1, at);
          give(victim, "levitation", 44, 0);
          give(victim, "slowness", 60, 3);
          boss.during(60, i => {
            if (!victim.isValid || !boss.foes.is(victim)) return false;
            if (i % 4 === 0) bubble(boss, victim);
            if (i % 10 === 5) boss.hit([victim], { damage: twice(boss, 1.8) });
            return true;
          }, () => {
            if (!victim.isValid) return;
            victim.removeEffect("levitation");
            splash(boss, middle(victim), 1.4);
            boss.sound("BUBBLE_POP", 2, 0.6, victim.location);
            boss.sound("GENERIC_SPLASH", 1.2, 1.2, victim.location);
          });
        });
      }
    },
  },
  ultimate: {
    ticks: 90,
    tick(boss, target, t) {
      const { dimension, arena } = boss;
      if (t === 12) {
        boss.sound("BUBBLE_COLUMN_WHIRLPOOL_INSIDE", 3, 0.6, arena);
        fx.circle(dimension, arena, 4, 70, { color: boss.color });
      }
      if (t >= 12 && t < 80) {
        if (t % 12 === 0) {
          fx.flat(dimension, "swirl", arena, 10, 7, 18, { color: boss.color, spin: 340, alpha: 0.8 });
          for (let k = 1; k <= 3; k++) fx.ring(dimension, k % 2 ? "water" : "cloud", { ...arena, y: arena.y + 0.2 }, k * 3.2, { n: 12 + k * 6, grow: -4, spin: 160, up: 0.5, ticks: 14, size: 0.4 });
        }
        for (const e of boss.around(arena, 12, 5)) {
          const x = arena.x - e.location.x, z = arena.z - e.location.z, d = Math.hypot(x, z);
          if (d > 0.8) boss.fling(e, { x: x / d * 0.06 - z / d * 0.04, y: 0, z: z / d * 0.06 + x / d * 0.04 });
          if (t % 20 === 0) boss.hit([e], { damage: 2.5, afflict: drench(2) });
        }
        const e = t % 15 === 0 && anyone(boss), from = tip(boss);
        if (e) shoot(boss, "bubble", from, unit(down(from, middle(e))), 0.8, 6);
      }
      if (t !== 82) return;
      fx.pillar(dimension, arena, 1.8, 8, 24, 0x4fb8f0);
      fx.column(dimension, "water", arena, 1.4, 7, { n: 60, up: 8, ticks: 22, size: 0.55 });
      boss.hit(boss.around(arena, 4, 5), { damage: 7, push: [0.6, 1.2], from: arena });
      boss.sound("GENERIC_SPLASH", 3, 0.5, arena);
    },
  },
  struck(boss, hit, damage) {
    const { data } = boss, { attacker } = hit;
    if (hit.projectile) {
      if (Math.random() >= 0.4) return damage;
      soon(() => {                                          // das Geschoss gleitet an ihrer Wasserhülle ab
        if (!boss.valid) return;
        fx.stand(boss.dimension, "sphere", { ...boss.pos, y: boss.pos.y - 0.4 }, { width: 3.4, height: 3.4, ticks: 8, rise: 0.02, sink: 0.2, color: 0x7fe0ff });
        boss.sound("GENERIC_SPLASH", 1, 1.6);
      }, "Wasserhülle");
      return 0;
    }
    if (!attacker || dist(attacker.location, boss.pos) > 5) return damage;
    if (boss.age - (data.pushedAt ?? 0) > 60) data.pushes = 0;
    data.pushedAt = boss.age;
    data.pushes = (data.pushes ?? 0) + 1;
    if (data.pushes >= 3 && boss.age - (data.waved ?? -999) >= 200) {
      data.pushes = 0;
      data.waved = boss.age;
      soon(() => {
        if (!boss.valid || !boss.fighting) return;
        const foot = boss.ground(boss.pos, 1, 5);
        fx.wave(boss.dimension, foot, 0.8, 5, 9, { color: boss.color, sprite: "water", height: 1.4 });
        for (let k = 0; k < 6; k++) splash(boss, { x: foot.x + Math.cos(k * TAU / 6) * 2.4, y: foot.y, z: foot.z + Math.sin(k * TAU / 6) * 2.4 }, 0.7);
        boss.sound("GENERIC_SPLASH", 2, 0.6);
        boss.sound("PLAYER_SPLASH_HIGH_SPEED", 1.6, rand(0.75, 0.85));
        boss.hit(boss.around(boss.pos, 5, 3.5), { damage: twice(boss, 4), push: [1.6, 0.45], afflict: e => give(e, "slowness", 40, 1) });
      }, "Gegenwelle");
    }
    return damage;
  },
}));
