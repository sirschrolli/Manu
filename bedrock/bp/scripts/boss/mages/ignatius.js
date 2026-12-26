// Ignatius, Erzmagier der Flammen: Wer ihm zu nahe kommt, fängt Feuer. Der erste tödliche Schlag verbrennt ihn – und aus der Asche steigt er wieder auf.
import { t as text } from "../../core/text.js";
import { AFFLICT, defineBoss, fanOut, fx, middle, shoot, spin, unit } from "../core/index.js";
import { mage } from "./common.js";
import { phoenix } from "./missiles.js";
import { above, anyone, beside, CLIP, down, gather, lead, mark, plain, rank, standing, tip, toward, twice, victims } from "./tools.js";

const RAD = Math.PI / 180;
const burn = seconds => e => AFFLICT.burn(e, seconds);

/** Phönixe, je einer auf ein eigenes Ziel, im Fächer. */
function flight(boss, targets, count, from, fan, speed, lift) {
  for (let i = 0; i < count; i++) {
    const goal = targets[i % targets.length], d = spin(goal ? toward(boss, goal) : boss.forward, (i - (count - 1) / 2) * fan * RAD);
    phoenix(boss, goal, { x: from.x + d.x * 0.8, y: from.y + 0.2, z: from.z + d.z * 0.8 }, { x: d.x, y: lift, z: d.z }, speed, 9);
  }
}

/** Wiedergeburt: zweieinhalb Sekunden in Flammen, dann steht er mit einem Drittel seiner Kraft wieder auf. */
const ashes = {
  ticks: 50, clip: CLIP.change,
  tick(boss, t) {
    const { dimension } = boss, foot = boss.ground(boss.pos, 1, 5);
    if (t === 0) {
      fx.pillar(dimension, foot, 1.5, 8, 50, 0xff7a22);
      fx.circle(dimension, foot, 6, 50, { color: 0xff5a1a });
      boss.sound("BLAZE_DEATH", 2, 0.5);
      boss.sound("FIRECHARGE_USE", 2, 0.6);
      boss.announce("§6", text("boss.kingdomsatwar.mage.rebirth_burn"));
    }
    if (t % 3 === 0) fx.column(dimension, "fire", foot, 0.9, 2.4, { n: 16, up: 3, ticks: 14, size: 0.55 });
    if (t % 8 === 0) {
      fx.ring(dimension, "flame", { ...foot, y: foot.y + 0.15 }, 1 + t / 12, { n: 22, size: 0.4 });
      boss.sound("BLAZE_BURN", 1.6, 0.6);
    }
  },
  end(boss, whole) {
    if (!whole) return;
    const { dimension, health, center } = boss;
    health.setCurrentValue(health.effectiveMax * 0.3);
    boss.say("cast", 2, 0.9);
    boss.sound("BLAZE_SHOOT", 2, 0.5);
    boss.shake(26, 0.7, 16);
    fx.burst(dimension, "flame", center, { n: 90, radius: 1.4, speed: 11, ticks: 22 });
    fx.wave(dimension, boss.ground(boss.pos, 1, 5), 0.8, 6, 10, { color: 0xff8a30, sprite: "flame" });
    boss.hit(boss.around(boss.pos, 6, 4), { damage: twice(boss, 8), push: [1.3, 0.45], afflict: burn(4) });
    flight(boss, boss.foes.all(), 2, center, 80, 0.45, 0.6);
    boss.announce("§6", text("boss.kingdomsatwar.mage.rebirth"));
  },
};

defineBoss("kingdomsatwar:fire_mage", mage("fire", {
  fury: ["rain", "waves"], immune: /fire|lava|magma|campfire/,
  /** Feuerblitze: einer, ab der zweiten Phase drei im Fächer – in der letzten ist der mittlere ein Phönix. */
  spell(boss, target) {
    const from = tip(boss), d = unit(down(from, middle(target)));
    fanOut(from, d, boss.phase >= 2 ? 3 : 1, 9, 0.9).forEach(({ at, dir }, i) => {
      if (boss.phase >= 3 && i === 1) phoenix(boss, target, at, dir, 0.72, plain(boss, 7 * rank(boss)));
      else shoot(boss, "firebolt", at, dir, 1.35, plain(boss, 5 * rank(boss)));
    });
    boss.sound("BLAZE_SHOOT", 1, boss.phase >= 3 ? 0.8 : 1, from);
  },
  strike: {
    name: "phoenix_flight", clip: CLIP.missiles, ticks: 34,
    tick(boss, target, t) {
      if (t === 2) {
        boss.say("cast", 1.8, 0.95);
        boss.sound("BLAZE_AMBIENT", 1.6, 0.6);
      }
      if (t < 16) return gather(boss, t, "flame");
      if (t !== 16) return;
      const from = tip(boss);
      flight(boss, victims(boss, target, boss.phase), boss.phase, from, 50, 0.5, 0.4);
      boss.sound("BLAZE_SHOOT", 2, 0.55, from);
      boss.sound("PHANTOM_FLAP", 2, 0.6, from);
      fx.burst(boss.dimension, "flame", from, { n: 24, radius: 0.4, speed: 3 });
    },
  },
  trap: {
    name: "flame_pillars", ticks: 56,
    tick(boss, target, t) {
      if (t === 0) boss.say("chant", 1.8, 1);
      if (t !== 4 && !(t === 30 && boss.phase >= 3)) return;
      const spots = boss.foes.all().slice(0, 3).flatMap(e => (boss.phase >= 2 ? [lead(boss, e, 10), beside(boss, e, 3)] : [lead(boss, e, 10)]));
      boss.sound("FIRECHARGE_USE", 1.6, 0.6);
      for (const spot of spots) {
        mark(boss, spot, 1.8, 26, at => {
          fx.pillar(boss.dimension, at, 1.35, 6.5, 26, 0xff7a22);
          fx.column(boss.dimension, "flame", at, 1.1, 3, { n: 30, up: 6, ticks: 18, size: 0.5 });
          boss.sound("BLAZE_SHOOT", 1.6, 0.6, at);
          boss.sound("FIRECHARGE_USE", 1.2, 0.7, at);
          boss.hit(standing(boss, at, 1.9, 5), { damage: twice(boss, 10), push: [0, 0.55], from: at, afflict: burn(5) });
        });
      }
    },
  },
  ultimate: {
    ticks: 80,
    tick(boss, target, t) {
      const e = t >= 16 && t <= 72 && t % 6 === 0 && anyone(boss);
      if (!e) return;
      const at = lead(boss, e, 6, 5), from = above(boss, at, 20, 3);
      fx.circle(boss.dimension, at, 2.4, 20, { color: boss.color });
      shoot(boss, "meteor", from, down(from, at), 1, 9);
      if (t % 18 === 0) boss.sound("BLAZE_SHOOT", 2, 0.5);
    },
  },
  tick(boss) {
    if (boss.age % 10 === 0) fx.ring(boss.dimension, "flame", boss.ground(boss.pos, 1, 5), 3.2, { n: 14, size: 0.3, up: 0.6, spin: 40 });
    if (boss.age % 20 === 0) boss.hit(boss.around(boss.pos, 3.2, 3), { damage: 1.5, afflict: burn(2) });
  },
  refuseDeath(boss) {
    if (boss.data.keep?.reborn || boss.scene) return !!boss.scene;
    boss.data.keep = { reborn: true };
    boss.dirty = true;
    boss.health.setCurrentValue(1);
    boss.dazed = 0;
    boss.perform({ ...ashes });
    return true;
  },
}));
