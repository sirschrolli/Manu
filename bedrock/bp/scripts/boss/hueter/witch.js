// Die Meerhexe: Verstoßene der Tiefe, Herrin der Grotte im Urmeer. Sie schwebt im Wasser um ihr Ziel, speit Tinte, die nachjagt, dreht Strudel, singt – wer
// sie dabei ansieht, treibt zu ihr hin – und ruft Haie. Zahlen und Ablauf wie in Java (SeaWitchEntity).
import { alive } from "../../core/combat.js";
import { actionbar, t as text } from "../../core/text.js";
import { attack, defineShot, fx, isPlayer, phased, shoot, toward } from "../core/index.js";
import { SKY } from "../welten/common.js";
import { by, fan, fierce, guardian, row, warnRow } from "./guardian.js";
import { both, flat, footing, hold, ill, middle, play, rand, servant, sparks } from "./tools.js";

const GLOW = 0x7af0c8, TIDE = 0x4fd0e8;
const say = (kind, volume = 2.5, pitch = 1) => [`kingdomsatwar:entity.sea_witch.${kind}`, volume, pitch];
const INK = { sprite: "smoke", color: 0x2a2040 };
const lines = key => `message.kingdomsatwar.sea_witch.${key}`;
/** Ein Geschoss, das seinem Ziel mit fester Geschwindigkeit nachjagt (`turn`: wie stark es je Tick einlenkt). */
export const homing = (target, speed, turn) => shot => {
  if (!alive(target)) return;
  const m = middle(target), v = shot.v, l = Math.hypot(v.x, v.y, v.z) || 1;
  const w = { x: m.x - shot.at.x, y: m.y - shot.at.y, z: m.z - shot.at.z }, k = Math.hypot(w.x, w.y, w.z) || 1;
  const n = { x: v.x / l + (w.x / k - v.x / l) * turn, y: v.y / l + (w.y / k - v.y / l) * turn, z: v.z / l + (w.z / k - v.z / l) * turn }, r = Math.hypot(n.x, n.y, n.z) || 1;
  shot.v = { x: n.x / r * speed, y: n.y / r * speed, z: n.z / r * speed };
};
defineShot("tinte", {
  entity: "kingdomsatwar:ink_bolt", cause: "magic", size: 0.6, radius: 1, seconds: 2, guided: true, life: 70, trail: "smoke", push: 0.15, sound: say("ink_hit", 1.4), hit: (e, s) => ill("blindness", s * 20)(e),
  burst: ({ boss }, at) => {
    fx.burst(boss.dimension, "smoke", at, { n: 20, radius: 0.5, speed: 2.6, size: 0.5, color: 0x2a2040 });
    fx.flat(boss.dimension, "ink", footing(boss, at, 1, 2) ?? at, 0.4, 1.3, 40, { color: 0x1c1630, glow: false });
  },
});

guardian("sea_witch", {
  color: GLOW, element: "water", music: "magic", xp: 400, rest: 8, floats: true, arena: 24, low: 24, high: 24, leash: 30, wakeAt: 10, dust: INK, sound: { away: say("laugh", 2, 1.1), sleep: say("ambient", 1.5, 0.8) }, pause: phased([24, 40], [14, 26]),
  fury: { element: "water", attacks: ["rain", "pull"], voice: "fury", pitch: 1 }, sky: SKY.reef,
  // sie umkreist ihr Ziel schwebend
  move(boss, target) {
    const { data } = boss, wild = boss.phase > 1;
    data.side ??= 1;
    if (Math.random() < 1 / 150) data.side = -data.side;
    data.orbit = (data.orbit ?? 0) + (wild ? 0.032 : 0.022) * data.side;
    const r = wild ? 6 : 7.5, l = target.location;
    const goal = boss.inside({ x: l.x + Math.cos(data.orbit) * r, y: l.y + 1.4 + Math.sin(boss.age * 0.05) * 1.3, z: l.z + Math.sin(data.orbit) * r }, boss.reach - 3);
    boss.flyTo(goal, wild ? 0.4 : 0.32, 0.17, { floor: 0.7, turnRate: 0 });
    boss.turnTo(l, 12);
  },
  tick(boss) {
    const { age, state } = boss;
    if (state === "sleep") {
      // in Trance dreht sie sich langsam über ihrem Kessel
      if (age % 2 === 0) boss.entity.setRotation({ x: 0, y: (boss.yaw = (boss.yaw + 1.2) % 360) });
      return;
    }
    if (age % 12 === 0) sparks(boss, { sprite: "glow", color: GLOW }, boss.center, { n: 3, radius: 0.8, speed: 0.4, lift: 0.8, ticks: 26, size: 0.16 });
    // im Zorn zieht Tinte hinter ihr her
    if (boss.phase > 1 && age % 5 === 0) sparks(boss, INK, boss.center, { n: 4, radius: 0.5, speed: 0.3, ticks: 40, size: 0.55 });
  },
  awaken: {
    ticks: 70,
    start: boss => play(boss, say("awaken", 3)),
    tick(boss, i) {
      boss.vel = { x: 0, y: i < 36 ? 0.03 : 0, z: 0 };
      if (i > 6 && i < 40 && i % 4 === 0) fx.helix(boss.dimension, "bubble", { ...boss.pos, y: boss.pos.y - 0.4 }, { height: 4, r0: 1.6, r1: 0.6, n: 26, ticks: 9 });
      if (i !== 40) return;
      play(boss, say("laugh", 4));
      fx.wave(boss.dimension, boss.ground(boss.pos), 1, 8, 12, { color: GLOW, sprite: "water" });
      fx.ring(boss.dimension, "smoke", boss.center, 0.8, { n: 40, grow: 7, ticks: 18, color: 0x2a2040, size: 0.5 });
    },
  },
  rage: {
    ticks: 60, clip: "attack_11", text: lines("fury"),
    tick(boss, i) {
      if (i === 1) play(boss, say("fury", 4));
      if (i < 20 && i % 3 === 0) fx.ring(boss.dimension, "smoke", boss.center, 3.4, { n: 16, grow: -9, ticks: 9, color: 0x2a2040 });
      if (i !== 20) return;
      boss.shake(40, 0.8, 20);
      fx.wave(boss.dimension, boss.ground(boss.pos), 1, 14, 16, { color: 0x5ae8b8, sprite: "smoke" });
      for (const y of [0.2, 0.5, 0.8]) fx.ring(boss.dimension, "smoke", { ...boss.pos, y: boss.pos.y + boss.body.height * y }, 1, { n: 34, grow: 15, ticks: 18, color: 0x2a2040, size: 0.6 });
      for (const e of boss.around(boss.pos, 14, 14)) boss.hit([e], { damage: 6, cause: "magic", push: [1.6 * (1 - flat(e.location, boss.pos) / 16), 0.25], afflict: ill("darkness", 80) });
    },
  },
  attacks: [
    // Tinte: drei Kugeln (im Zorn fünf), die nachjagen und blenden
    attack({
      name: "ink", clip: "attack_3", ticks: 40, cooldown: 40, turn: 40, turnRate: 12, again: false, weight: by(1, 2, 3),
      tick(boss, target, t) {
        if (t === 6) play(boss, say("cast", 2));
        if (![12, 18, 24, ...(boss.phase > 1 ? [15, 21] : [])].includes(t)) return;
        const from = boss.point(-0.5, boss.body.height + 0.1, 0.5), m = middle(target, 0.8);
        play(boss, say("ink", 1.6, rand(0.9, 1.2)));
        fx.burst(boss.dimension, "smoke", from, { n: 10, radius: 0.3, speed: 1.6, color: 0x2a2040 });
        shoot(boss, "tinte", from, { x: m.x - from.x + rand(-1, 1), y: m.y - from.y + rand(-0.5, 0.5), z: m.z - from.z + rand(-1, 1) }, 0.6, 7, { guide: homing(target, 0.6, 0.07) });
      },
    }),
    // Strudel: Er bleibt fast drei Sekunden stehen, dreht und zieht
    attack({
      name: "whirlpool", clip: "attack_4", ticks: 64, cooldown: 120, turn: 18, again: false, weight: by(0, 2, 1),
      tick(boss, target, t, run) {
        if (t === 5) {
          run.radius = 3.6 * (boss.phase > 1 ? 1.25 : 1);
          run.at = footing(boss, target.location, 2, 8) ?? { ...target.location };
          fx.circle(boss.dimension, run.at, run.radius, 13, { color: TIDE, sprite: "water" });
          play(boss, say("cast", 2, 0.8));
        }
        if (t !== 18) return;
        const { at, radius: r } = run;
        play(boss, say("whirlpool", 3), at);
        fx.vortex(boss.dimension, { x: at.x, y: at.y + 0.6, z: at.z }, r, 58, 0x2fb8d0);
        boss.during(56, i => {
          if (i % 6 === 0) fx.helix(boss.dimension, "bubble", at, { height: 3.4, r0: 0.6, r1: r, turns: 1.4, spin: 460, angle: i, n: 24, ticks: 8, size: 0.34 });
          for (const e of boss.around(at, r * 1.8, r * 1.4)) {
            const d = flat(e.location, at), way = toward(e.location, at), y = Math.max(-0.04, Math.min(0.03, (at.y + 0.6 - e.location.y) * 0.02));
            boss.fling(e, { x: way.x * 0.07 - way.z * 0.09, y, z: way.z * 0.07 + way.x * 0.09 });
            if (i % 10 === 9 && d < r) boss.hurt(e, fierce(boss, 3, 1), "magic");
          }
        });
      },
    }),
    // Lied: Wer sie ansieht, treibt zu ihr hin – und wer dann nah bei ihr ist, bekommt ihre Krallen
    attack({
      name: "song", clip: "attack_5", ticks: 84, cooldown: 220, turn: 84, turnRate: 6, steady: true, again: false, weight: by(0, 1, 2),
      start(boss, target, run) {
        run.charmed = new Set();
        play(boss, say("song", 4));
        fx.castCircle(boss.dimension, boss.ground(boss.pos), 2.6, 78, 0x9affd8);
        for (const e of boss.around(boss.pos, 20, 14)) if (isPlayer(e)) actionbar(e, "§b", text(lines("song")));
      },
      tick(boss, target, t, run) {
        if (t % 8 === 0) fx.ring(boss.dimension, "glow", boss.center, 1, { n: 16, grow: 9, ticks: 20, size: 0.24, color: 0x9affd8, height: 0.4 });
        if (t >= 14 && t <= 76 && t % 2 === 0) {
          const voice = { ...boss.pos, y: boss.pos.y + boss.body.eye };
          for (const e of boss.around(boss.pos, 18, 14)) {
            if (!isPlayer(e)) continue;
            const head = e.getHeadLocation(), w = { x: voice.x - head.x, y: voice.y - head.y, z: voice.z - head.z }, d = Math.hypot(w.x, w.y, w.z), v = e.getViewDirection();
            if (d < 1 || (v.x * w.x + v.y * w.y + v.z * w.z) / d < 0.55 || !boss.sees(e)) continue;
            if (!run.charmed.has(e.id)) {
              run.charmed.add(e.id);
              ill("nausea", 120)(e);
              boss.join(e);
            }
            if (d > 3) boss.fling(e, { x: w.x / d * 0.13, y: w.y / d * 0.06, z: w.z / d * 0.13 });
          }
        }
        if (t !== 78) return;
        play(boss, say("laugh", 2, 1.2));
        boss.hit(boss.around(boss.pos, 4.4, 4).filter(e => run.charmed.has(e.id)), { damage: 8, push: [0.6, 0.3], afflict: ill("slowness", 40, 1) });
      },
    }),
    // Blase: Sie schließt das Ziel ein (im Zorn noch einen) und presst ihm die Luft ab
    attack({
      name: "bubble", clip: "attack_6", ticks: 40, cooldown: 160, turn: 14, turnRate: 14, again: false, weight: by(1, 1, 0),
      tick(boss, target, t, run) {
        if (t === 2) {
          const other = boss.phase > 1 && boss.around(boss.pos, 24, 16).find(e => isPlayer(e) && e.id !== target.id);
          run.spots = [target, ...(other ? [other] : [])].map(e => footing(boss, e.location, 2, 6) ?? { ...e.location });
          for (const at of run.spots) fx.circle(boss.dimension, at, 1.8, 10, { color: 0x8ae8ff, sprite: "water" });
        }
        if (t !== 12) return;
        play(boss, say("bubble", 2.5));
        for (const e of new Map(run.spots.flatMap(at => boss.around(at, 1.8, 3)).map(e => [e.id, e])).values()) {
          if (isPlayer(e)) actionbar(e, "§b", text(lines("bubble")));
          const tall = (middle(e, 1).y - e.location.y) * 1.45;
          fx.stand(boss.dimension, "sphere", { ...e.location, y: e.location.y - 0.3 }, { width: tall, height: tall, ticks: 52, rise: 0.2, sink: 0.1, glow: true, color: 0x9ae8ff });
          ill("mining_fatigue", 50, 2)(e);
          boss.join(e);
          hold(boss, e, 50, {
            tick: (v, i) => i % 10 === 0 && fx.burst(boss.dimension, "bubble", middle(v), { n: 6, radius: 0.6, speed: 0.6, lift: 1.4 }),
            end(v) {
              fx.burst(boss.dimension, "water", middle(v), { n: 30, radius: 0.8, speed: 4 });
              fx.burst(boss.dimension, "bubble", middle(v), { n: 16, radius: 0.8, speed: 1.6 });
              play(boss, say("bubble", 1.6, 1.6), v.location);
              boss.hurt(v, fierce(boss, 5), "magic");
            },
          });
        }
      },
    }),
    // Haie
    attack({
      name: "sharks", clip: "attack_7", ticks: 44, cooldown: 500, turn: 22, again: false, weight: boss => (boss.minionCount() < 2 ? 2 : 0),
      tick(boss, target, t) {
        if (t === 8) play(boss, say("summon", 3));
        if (t !== 22) return;
        const n = Math.min(boss.phase > 1 ? 3 : 2, 3 - boss.minionCount());
        for (let i = 0; i < n; i++) {
          const a = rand(0, Math.PI * 2), wish = boss.inside({ x: boss.pos.x + Math.cos(a) * 3, y: boss.pos.y + rand(0.8, 1.6), z: boss.pos.z + Math.sin(a) * 3 }, boss.reach - 2);
          servant(boss, "kingdomsatwar:shark", wish, target);
          sparks(boss, INK, wish, { n: 18, radius: 0.6, speed: 2 });
          fx.stand(boss.dimension, "fin", footing(boss, wish, 2, 8) ?? wish, { width: 1.4, height: 1.4, ticks: 16 });
        }
      },
    }),
    // Korallen brechen aus dem Grund
    attack({
      name: "coral", clip: "attack_8", ticks: 46, cooldown: 90, turn: 6, again: false, weight: by(0, 2, 1),
      tick(boss, target, t, run) {
        if (t === 4) {
          run.from = footing(boss, boss.pos, 1, 14);
          if (!run.from) return;
          run.dirs = fan(toward(boss.pos, target.location, boss.forward), boss.phase > 1 ? 3 : 1, 24);
          for (const dir of run.dirs) warnRow(boss, run.from, dir, 17, 16, 0xff8a9a);
          play(boss, say("cast", 2, 0.7));
        }
        if (t !== 16 || !run.from) return;
        play(boss, say("coral", 2.5));
        for (const dir of run.dirs) row(boss, run.from, dir, { count: 10, step: 1.6, every: 2, first: 1.6, shape: "coral", sprite: "water", damage: fierce(boss, 9, 1), up: 0.85, afflict: ill("slowness", 40, 1) });
      },
    }),
    // Fluch der Tiefe (Zorn): Wer im Kreis bleibt, wird schwach, und sie heilt sich daran
    attack({
      name: "curse", clip: "attack_9", ticks: 52, cooldown: 260, phase: 2, turn: 0, again: false, weight: 1,
      start(boss) {
        play(boss, say("curse", 3));
        fx.castCircle(boss.dimension, boss.ground(boss.pos), 4, 34, 0x8a4ada);
        fx.circle(boss.dimension, boss.ground(boss.pos), 14, 30, { color: 0x8a4ada });
      },
      tick(boss, target, t) {
        if (t % 6 === 0 && t < 30) fx.ring(boss.dimension, "shadow", boss.ground(boss.pos), 13.6, { n: 24, grow: -14, ticks: 14, height: 1 });
        if (t !== 30) return;
        const caught = boss.around(boss.pos, 14, 14).filter(isPlayer);
        for (const e of caught) {
          boss.hurt(e, 4, "magic");
          both(ill("weakness", 200), ill("mining_fatigue", 200, 1), ill("hunger", 200, 1))(e);
          fx.stand(boss.dimension, "skull", e.location, { width: 1.6, height: 1.8, ticks: 18, color: 0xb07aff, glow: true });
          actionbar(e, "§5", text(lines("curse")));
        }
        boss.mend(12 * caught.length);
      },
    }),
    // Schwanzhieb
    attack({
      name: "tail", clip: "attack_10", ticks: 26, lands: 12, cooldown: 30, turn: 6, again: false, weight: by(3, 0, 0, 5),
      start: boss => fx.circle(boss.dimension, boss.ground(boss.pos), 4.8, 12, { color: TIDE }),
      tick(boss, target, t) {
        if (t === 8) play(boss, say("tail", 2.5));
        if (t !== 12) return;
        fx.ring(boss.dimension, "water", { ...boss.pos, y: boss.pos.y + 0.5 }, 1.5, { n: 40, grow: 14, spin: 300, ticks: 8, size: 0.45 });
        fx.flat(boss.dimension, "slash", { ...boss.pos, y: boss.pos.y + 0.4 }, 3.4, 4.8, 8, { color: TIDE, spin: -500 });
        boss.hit(boss.around(boss.pos, 4.8, 4), { damage: fierce(boss, 11), push: [1.1, 0.4] });
      },
    }),
  ],
  death: {
    ticks: 60,
    tick(boss, i) {
      if (i === 1) play(boss, say("death", 4));
      boss.vel = { x: 0, y: -0.02, z: 0 };
      if (i % 4 === 0) fx.burst(boss.dimension, "smoke", boss.center, { n: 14, radius: 0.8, speed: 2, color: 0x2a2040, size: 0.5 });
      if (i % 9 === 0) sparks(boss, { sprite: "glow", color: GLOW }, boss.center, { n: 16, radius: 0.8, speed: 2, lift: 2 });
    },
    end: boss => fx.burst(boss.dimension, "smoke", boss.center, { n: 90, radius: 1.4, speed: 5, color: 0x2a2040, size: 0.8, ticks: 30 }),
  },
});
