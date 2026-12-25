// Gorvan, Erzmagier des Gesteins: Seine Haut ist aus Stein (ein Viertel weniger Schaden), und wer ihn aus der Ferne beschießt, den packt eine Faust aus dem Boden.
import { actionbar, t as text } from "../../core/text.js";
import { soon } from "../../core/time.js";
import { dist, rand } from "../../core/vec.js";
import { defineBoss, fx, give, isPlayer, shockwave, shoot, spin } from "../core/index.js";
import { mage } from "./common.js";
import { gather, lead, mark, plain, rank, standing, TAU, tip, toward, victims, wide } from "./tools.js";

const RAD = Math.PI / 180;
const dust = (boss, at, n = 14) => fx.burst(boss.dimension, "dust", { ...at, y: at.y + 0.4 }, { n, radius: 0.6, speed: 4, lift: -7, size: 0.42 });
const spike = (boss, at, size, ticks) => fx.stand(boss.dimension, "spike", at, { width: size * 2.2, height: size * 3.2, ticks, rise: 0.1 });

/** Eine Faust aus Fels schlägt aus dem Kreis und schleudert hoch, wer darin steht. */
function fist(boss, at, radius, damage, up, quiet) {
  fx.stand(boss.dimension, "fist", at, { width: 3, height: 4, ticks: 32, rise: 0.1 });
  dust(boss, at, 30);
  boss.sound("GENERIC_EXPLODE", 1.6, 0.5, at);
  boss.sound("ANVIL_LAND", 0.8, 0.5, at);
  if (!quiet) boss.shake(18, 0.6, 14);
  boss.hit(standing(boss, at, radius, 3.5), { damage, push: [0, up], from: at, afflict: e => give(e, "nausea", 70, 0) });
}

defineBoss("kingdomsatwar:earth_mage", mage("earth", {
  fury: ["waves", "lines"], immune: /stalactite|stalagmite|fallingBlock|anvil/, reach: 5.5,
  sign: (boss, target, ticks) => fx.circle(boss.dimension, boss.ground(boss.pos, 1, 5), 5 * wide(boss), ticks, { color: boss.color }),
  /** Erdstoß: schleudert alle in der Nähe von ihm fort. */
  spell(boss) {
    const at = boss.ground(boss.pos, 1, 5), radius = 5 * wide(boss);
    fx.wave(boss.dimension, at, 0.6, radius, 9, { color: boss.color, sprite: "dust" });
    for (let k = 0; k < 6 + 2 * boss.phase; k++) {
      const a = k * TAU / (6 + 2 * boss.phase) + rand(0, 0.2);
      spike(boss, boss.ground({ x: at.x + Math.cos(a) * 2.8, y: at.y + 0.5, z: at.z + Math.sin(a) * 2.8 }, 1.5, 4), 0.55, 18);
    }
    boss.hit(boss.around(boss.pos, radius, 3), { damage: plain(boss, 6 * rank(boss)), push: [1.4 * wide(boss), 0.6], from: at, afflict: e => boss.phase >= 3 && give(e, "slowness", 60, 1) && give(e, "nausea", 60, 0) });
    boss.sound("GENERIC_EXPLODE", 0.7, 0.55);
    boss.sound("RAVAGER_STEP", 1.2, 0.6);
  },
  strike: {
    name: "stone_spikes", ticks: 50,
    tick(boss, target, t, run) {
      if (t === 2) {
        boss.say("cast", 1.6, 0.9);
        run.from = boss.ground(boss.pos, 1, 5);
        run.hit = new Set();
        run.dirs = (boss.phase >= 3 ? [-20, 0, 20] : [0]).map(turn => spin(toward(boss, target), turn * RAD));
        for (const d of run.dirs) fx.lane(boss.dimension, { x: run.from.x + d.x, y: run.from.y, z: run.from.z + d.z }, { x: run.from.x + d.x * 21, y: run.from.y, z: run.from.z + d.z * 21 }, 1.3, 26, { color: boss.color });
      }
      if (t < 10) return gather(boss, t, "dust");
      if (t === 10) boss.shake(24, 0.4, 30);
      const i = (t - 10) / 2;
      if (!Number.isInteger(i) || i >= 16) return;
      for (const d of run.dirs) {
        const far = 1.8 + i * 1.3, at = boss.ground({ x: run.from.x + d.x * far + rand(-0.2, 0.2), y: run.from.y + 0.5, z: run.from.z + d.z * far + rand(-0.2, 0.2) }, 2, 6);
        if (Math.abs(at.y - run.from.y) > 3) continue;
        spike(boss, at, rand(0.85, 1.2), 30);
        dust(boss, at, 7);
        if (i % 2 === 0) boss.sound("POINTED_DRIPSTONE_LAND", 1.3, rand(0.5, 0.7), at);
        boss.hit(standing(boss, at, 1.35, 3), { damage: 9, once: run.hit, push: [0, 0.75], from: at, afflict: e => give(e, "slowness", 40, 1) });
      }
    },
  },
  trap: {
    name: "stone_fist", ticks: 34,
    tick(boss, target, t) {
      if (t === 0) boss.say("cast", 1.6, 0.95);
      if (t === 4) for (const victim of victims(boss, target, boss.phase >= 2 ? 2 : 1)) mark(boss, lead(boss, victim, 6), 2.1, 22, at => fist(boss, at, 2.3, 12, 1.25));
    },
  },
  ultimate: {
    ticks: 70,
    tick(boss, target, t) {
      if (t === 14 || t === 28 || t === 42) {
        const from = tip(boss);
        for (const e of boss.foes.all().slice(0, 6)) {
          const l = e.location, x = l.x - from.x, z = l.z - from.z, far = Math.max(1, Math.hypot(x, z)), time = 10 + far;
          fx.circle(boss.dimension, lead(boss, e), 2.2, time, { color: boss.color });
          const v = { x: x / time, y: (l.y + 0.5 - from.y) / time + 0.025 * time, z: z / time };             // im Bogen, über Hindernisse hinweg
          shoot(boss, "boulder", from, v, Math.hypot(v.x, v.y, v.z), 8);
        }
        boss.sound("STONE_BREAK", 2, 0.5);
      }
      const foot = boss.ground(boss.pos, 1, 5);
      if (t === 38) fx.circle(boss.dimension, foot, 9, 20, { color: boss.color });
      if (t >= 46 && t < 58 && t % 3 === 0) fx.ring(boss.dimension, "dust", foot, 1 + (t - 46) * 0.7, { n: 26, size: 0.4 });
      if (t !== 58) return;
      for (let i = 0; i < 12; i++) {
        const a = i * TAU / 12 + rand(0, 0.2);
        spike(boss, boss.ground({ x: foot.x + Math.cos(a) * 4.5, y: foot.y + 0.5, z: foot.z + Math.sin(a) * 4.5 }, 2, 6), rand(0.7, 1), 26);
      }
      shockwave(boss, foot, 9, 8, { launch: 0.9, dust: "dust", color: boss.color });
      boss.sound("GENERIC_EXPLODE", 2.5, 0.5);
      boss.shake(30, 0.8, 24);
    },
  },
  struck(boss, hit, damage) {
    const { attacker, projectile } = hit, { data } = boss;
    soon(() => boss.valid && dust(boss, boss.center, 8), "Steinhaut");
    if (attacker && projectile && dist(attacker.location, boss.pos) >= 9 && boss.age - (data.warded ?? -999) >= 160) {
      data.warded = boss.age;
      soon(() => {
        if (!boss.valid || !boss.foes.is(attacker)) return;
        boss.say("cast", 1.4, 0.95);
        mark(boss, lead(boss, attacker), 1.9, 16, at => fist(boss, at, 2, 10, 1.1, true));
        if (isPlayer(attacker)) actionbar(attacker, "§6", text("boss.kingdomsatwar.mage.earthward"));
      }, "Erdwacht");
    }
    return damage * 0.75;
  },
}));
