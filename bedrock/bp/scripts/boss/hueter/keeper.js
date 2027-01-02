// Der Steinhüter: Hüter des alten Mondsteinbruchs im Feenreich, ein Berg aus Mondstein und Kristall. Bei halbem Leben zieht er sich einen Panzer aus Kristall
// über – bricht man ihn, taumelt er. Zahlen und Ablauf wie in Java (StoneKeeperEntity).
import { attack, defineShot, foreseen, fx, leap, midst, shoot, toward, wallAt } from "../core/index.js";
import { SKY } from "../welten/common.js";
import { by, fan, fierce, guardian, pace, ripple, row, warnRow } from "./guardian.js";
import { hoist, hurl } from "./stones.js";
import { both, flat, footing, ill, play, rand, sparks } from "./tools.js";

const MOON = 0xa8d4ff;
const say = (kind, volume = 2.5, pitch = 1) => [`kingdomsatwar:entity.stone_keeper.${kind}`, volume, pitch];
const CRYSTAL = { sprite: "frost", color: 0xffffff };
defineShot("mondbrocken", {
  entity: "kingdomsatwar:keeper_boulder", size: 1.4, radius: 2.8, falls: 0.05, trail: "dust", push: 1.1, sound: ["GENERIC_EXPLODE", 2, 0.6],
  burst({ boss, split }, at) {
    fx.blast(boss.dimension, { ...at, y: at.y + 0.4 });
    fx.burst(boss.dimension, "dust", at, { n: 40, radius: 0.9, speed: 6, size: 0.5, ticks: 20 });
    fx.burst(boss.dimension, "frost", at, { n: 20, radius: 0.6, speed: 5, size: 0.4 });
    fx.wave(boss.dimension, at, 0.5, 3, 8, { color: MOON, sprite: "dust" });
    play(boss, say("shatter", 2.6), at);
    for (let i = 0; split && i < 5; i++) {
      const a = i * Math.PI * 0.4 + rand(0, 0.5);
      shoot(boss, "splitter", { x: at.x, y: at.y + 0.8, z: at.z }, { x: Math.cos(a) * 0.4, y: rand(0.42, 0.54), z: Math.sin(a) * 0.4 }, 0.64, 4);
    }
  },
});
const armored = boss => boss.data.armor > 0;

guardian("stone_keeper", {
  key: "keeper", color: MOON, element: "earth", music: "beast", xp: 300, rest: 5, arena: 27, low: 6, high: Infinity, leash: 34, wakeAt: 11, dust: { sprite: "dust" }, sound: { away: say("shatter", 2.5, 0.8), sleep: say("ambient", 2, 0.6) },
  stride: pace(1, 1.15), stopAt: 3.2,
  fury: { element: "earth", attacks: ["rain", "lines"], voice: "roar" }, sky: SKY.keeper,
  awaken: {
    ticks: 70,
    start: boss => play(boss, say("awaken", 3.5)),
    tick(boss, i) {
      if (i > 8 && i < 40 && i % 4 === 0) fx.ring(boss.dimension, "dust", boss.pos, 1.6, { n: 12, grow: 2, up: 1.4, ticks: 16 });
      if (i === 38) {
        play(boss, say("roar", 4));
        boss.shake(40, 0.8, 26);
        fx.wave(boss.dimension, boss.ground(boss.pos), 1, 9, 14, { color: MOON, sprite: "dust" });
        fx.burst(boss.dimension, "frost", boss.center, { n: 60, radius: 1.6, speed: 6, size: 0.45 });
      }
    },
  },
  // Kristallpanzer: Er schluckt sechzig von hundert, bis siebzig Schaden an ihm hängen blieben – dann taumelt er
  rage: {
    ticks: 52, clip: "attack_10", text: "boss.kingdomsatwar.angered",
    tick(boss, i) {
      if (i === 4) play(boss, say("armor", 3.5));
      if (i % 4 === 0 && i < 40) fx.ring(boss.dimension, "frost", { ...boss.pos, y: boss.pos.y + i * 0.09 }, 2.4, { n: 16, grow: -3, up: 1, ticks: 12, size: 0.4 });
      if (i !== 40) return;
      boss.data.armor = 70;
      play(boss, say("roar", 4, 0.9));
      boss.shake(40, 0.7, 20);
      for (let k = 0; k < 6; k++) fx.stand(boss.dimension, "crystal", boss.point(Math.cos(k * 1.05) * 1.5, 0, Math.sin(k * 1.05) * 1.5), { width: 1.6, height: 3.2, ticks: 30 });
      // wer zu nah steht, den stoßen die Kristalle fort
      boss.hit(boss.around(boss.pos, 4.5, 3), { damage: 5, push: [1.1, 0.4] });
    },
  },
  signature: () => "beam",
  guard(boss, hit) {
    if (boss.attack?.name === "stagger") return hit.amount * 1.5;
    if (!armored(boss)) return undefined;
    boss.data.armor -= hit.amount;                          // (der volle Schaden, ehe Panzer und Rüstung ihn mindern: nach siebzig zerspringt er)
    boss.after(1, () => {
      sparks(boss, CRYSTAL, boss.center, { n: 12, radius: 1.4, speed: 4 });
      play(boss, ["AMETHYST_BLOCK_HIT", 2, 0.7]);
      if (boss.data.armor > 0 || boss.state !== "fight") return;
      boss.data.armor = 0;
      play(boss, say("shatter", 4));
      fx.burst(boss.dimension, "frost", boss.center, { n: 90, radius: 1.8, speed: 9, size: 0.6, ticks: 24 });
      boss.startAttack(boss.def.attacks.find(a => a.name === "stagger"));
    });
    return hit.amount * 0.4;
  },
  tick(boss) {
    if (armored(boss) && boss.age % 12 === 0) fx.ring(boss.dimension, "frost", { ...boss.pos, y: boss.pos.y + 0.4 }, 1.7, { n: 10, up: 3, spin: 60, ticks: 16, size: 0.3 });
  },
  onReset: boss => (boss.data.armor = 0),
  attacks: [
    // Hammerschlag vor sich
    attack({
      name: "smash", clip: "attack_3", ticks: 36, lands: 16, cooldown: 40, turn: 8, again: false, weight: by(4, 0, 0, 5.6),
      start(boss, target, run) {
        run.at = undefined;
      },
      tick(boss, target, t, run) {
        if (t === 4) play(boss, say("roar", 1.6, 1.3));
        if (t === 7) {
          run.at = footing(boss, boss.point(0, 0.5, 2.8)) ?? boss.point(0, 0, 2.8);
          fx.circle(boss.dimension, run.at, 3.4, 9, { color: MOON, sprite: "dust" });
        }
        if (t !== 16) return;
        play(boss, say("smash", 3.5), run.at);
        boss.shake(30, 0.8, 14);
        fx.wave(boss.dimension, run.at, 0.6, 3.8, 7, { color: MOON, sprite: "dust" });
        fx.flat(boss.dimension, "cracks", run.at, 2.2, 4.2, 40, { color: MOON, angle: rand(0, 360) });
        fx.fissure(boss.dimension, { ...run.at, y: run.at.y + 0.05 }, { x: run.at.x + boss.forward.x * 4.5, y: run.at.y, z: run.at.z + boss.forward.z * 4.5 }, 34, { color: 0x8ec8ff, width: 0.7, late: 0, ground: p => footing(boss, p)?.y });
        boss.hit(boss.around(run.at, 3.4, 3), { damage: fierce(boss, 12), push: [1, 0.5], from: boss.pos });
      },
    }),
    // Stampfen: Der Ring läuft über den Boden – springen
    attack({
      name: "stomp", clip: "attack_4", ticks: 36, cooldown: 80, turn: 10, again: false, weight: by(2, 2, 0, 5.6, 10),
      start: boss => fx.castCircle(boss.dimension, boss.ground(boss.pos), 3, 16, MOON),
      tick(boss, target, t) {
        if (t !== 16) return;
        const c = boss.ground(boss.pos);
        play(boss, say("stomp", 3.5));
        boss.shake(36, 0.8, 16);
        ripple(boss, c, { r0: 1.6, r1: 10.3, speed: 0.62, damage: fierce(boss, 8), push: [0.7, 0.55], sprite: "dust" });
      },
    }),
    // Brocken aus dem Boden
    attack({
      name: "boulder", clip: "attack_5", ticks: 54, cooldown: 90, turn: 34, turnRate: 12, again: false, weight: by(0, 2, 4, 5.6, 11),
      tick(boss, target, t, run) {
        if (t === 8) {
          play(boss, say("dig", 3));
          fx.burst(boss.dimension, "dust", boss.point(0, 0.4, 2), { n: 34, radius: 1, speed: 4, size: 0.45 });
        }
        if (t === 14) run.rock = hoist(boss, "kingdomsatwar:keeper_boulder", b => b.point(0, Math.min(4.3, 0.8 + (b.t - 14) * 0.35), b.t < 24 ? 1.8 - (b.t - 14) * 0.15 : 0.3));
        if (t !== 36) return;
        run.rock?.drop();
        play(boss, say("throw", 3));
        hurl(boss, "mondbrocken", boss.point(0, 4.2, 0.8), target, 1.15, fierce(boss, 10), { split: boss.phase > 1 });
      },
      stop: (boss, run) => run.rock?.drop(),
    }),
    // Kristallreihe: eine auf das Ziel zu, im Zorn drei im Fächer
    attack({
      name: "crystals", clip: "attack_6", ticks: 52, cooldown: 110, turn: 8, again: false, weight: by(1, 3, 3, 5.6, 14),
      tick(boss, target, t, run) {
        if (t === 4) play(boss, say("roar", 1.8, 1.15));
        if (t === 5) {
          run.from = boss.ground(boss.pos);
          run.dirs = fan(toward(boss.pos, target.location, boss.forward), boss.phase > 1 ? 3 : 1, 24);
          for (const dir of run.dirs) warnRow(boss, run.from, dir, 18, 14);
        }
        if (t !== 16) return;
        play(boss, [say("smash", 3), say("crystal", 3)]);
        boss.shake(30, 0.6, 12);
        for (const dir of run.dirs) row(boss, run.from, dir, { count: 12, step: 1.45, every: 2, first: 2.2, shape: "crystal", sprite: "frost", damage: fierce(boss, 8, 1), up: 0.8, size: 1.1, afflict: ill("slowness", 40, 1), sound: () => say("crystal", 1.4, rand(0.85, 1.15)) });
      },
    }),
    // Mondsteinkäfig: Ein Kranz aus Kristallen bricht um das Ziel hervor, eine Lücke bleibt (im Zorn enger, eine Säule aus Licht zeigt sie) – dann schließt er sich
    attack({
      name: "cage", clip: "attack_12", ticks: 58, cooldown: 200, turn: 12, again: false, weight: by(0, 2, 2, 4.5, 16),
      tick(boss, target, t, run) {
        if (t === 4) {
          run.at = footing(boss, target.location) ?? { ...target.location };
          run.n = boss.phase > 1 ? 16 : 14;
          run.gap = Math.floor(rand(0, run.n));
          fx.circle(boss.dimension, run.at, 3.2, 10, { color: MOON, sprite: "dust" });
          play(boss, [say("dig", 2.5, 1.1), say("roar", 2, 1.25)]);
        }
        if (t === 14) {
          play(boss, say("smash", 2.4, 1.3));
          play(boss, [say("crystal", 3, 0.7), ["AMETHYST_CLUSTER_PLACE", 2.5, 0.6]], run.at);
          for (let i = 0; i < run.n; i++) {
            if (i === run.gap) continue;
            const a = i * Math.PI * 2 / run.n, at = footing(boss, { x: run.at.x + Math.cos(a) * 3.2, y: run.at.y + 0.5, z: run.at.z + Math.sin(a) * 3.2 });
            if (at) fx.stand(boss.dimension, "crystal", at, { width: 1.7, height: 2.3 + (i % 3) * 0.35, ticks: 32 });
          }
          const g = run.gap * Math.PI * 2 / run.n;
          fx.column(boss.dimension, "glow", { x: run.at.x + Math.cos(g) * 3.2, y: run.at.y, z: run.at.z + Math.sin(g) * 3.2 }, 0.6, 1.8, { n: 16, color: MOON, ticks: 30 });
          run.once = new Set();
        }
        // wer sich zwischen den Kristallen hindurchzwängt, schneidet sich
        if (t > 14 && t < 44 && t % 3 === 0) {
          for (const e of boss.around(run.at, 3.9, 3)) {
            const d = flat(e.location, run.at), slot = ((Math.round(Math.atan2(e.location.z - run.at.z, e.location.x - run.at.x) / (Math.PI * 2 / run.n)) % run.n) + run.n) % run.n;
            if (d < 2.5 || slot === run.gap || run.once.has(e.id)) continue;
            run.once.add(e.id);
            boss.hit([e], { damage: fierce(boss, 4, 1), push: [-0.5, 0.15], from: run.at, afflict: ill("slowness", 40, 1) });
          }
        }
        if (t === 34) fx.circle(boss.dimension, run.at, 3, 10, { color: 0xff6a50 });
        if (t !== 44) return;
        play(boss, [say("smash", 3), say("shatter", 2.5), ["AMETHYST_BLOCK_BREAK", 3, 0.5]], run.at);
        boss.shake(28, 0.7, 12);
        for (let i = 0; i < 6; i++) fx.stand(boss.dimension, "crystal", { x: run.at.x + Math.cos(i) * 1.1, y: run.at.y, z: run.at.z + Math.sin(i) * 1.1 }, { width: 1.8, height: 2.8, ticks: 14, rise: 0.05 });
        fx.burst(boss.dimension, "frost", { ...run.at, y: run.at.y + 0.8 }, { n: 30, radius: 1.6, speed: 6, size: 0.4 });
        fx.burst(boss.dimension, "dust", run.at, { n: 40, radius: 1.4, speed: 5 });
        boss.hit(boss.around(run.at, 3, 3), { damage: fierce(boss, 12, 3), push: [0.2, 0.6], from: run.at, afflict: ill("slowness", 60, 2) });
      },
    }),
    // Sprung auf das Ziel
    leap({
      name: "leap", clip: "attack_8", aim: 14, air: 18, high: 6, radius: 4.6, damage: 10, launch: 0.7, cooldown: 140, again: false, dust: "dust", color: MOON, weight: by(0, 1, 3, 6, 11), sound: say("smash", 4, 0.85), away: true,
      start: boss => play(boss, say("roar", 2.2, 1.2)),
      landed(boss) {
        boss.gesture("attack_9");
        fx.flat(boss.dimension, "cracks", boss.ground(boss.pos), 3, 5.5, 40, { color: MOON });
      },
    }),
    // Kristallstrahl (Zorn): Er schwenkt langsam – seitlich laufen, bis er versiegt
    attack({
      name: "beam", clip: "attack_7", ticks: 82, cooldown: 260, phase: 2, turn: 0, steady: true, again: false, weight: by(1, 2, 3, 5, 12),
      start: boss => play(boss, say("beam_charge", 3.5)),
      tick(boss, target, t, run) {
        const from = boss.mouth, m = midst(foreseen(target), target);
        const want = Math.atan2(m.z - from.z, m.x - from.x), limit = (t < 30 ? 9 : t < 34 ? 0 : 3.5) * Math.PI / 180;
        run.a ??= want;
        const turn = Math.atan2(Math.sin(want - run.a), Math.cos(want - run.a));
        run.a += Math.max(-limit, Math.min(limit, turn));
        const l = Math.max(1, Math.hypot(m.x - from.x, m.z - from.z)), dy = Math.max(-0.5, Math.min(0.5, (m.y - from.y) / l));
        const n = Math.hypot(1, dy), dir = { x: Math.cos(run.a) / n, y: dy / n, z: Math.sin(run.a) / n };
        boss.turnTo({ x: from.x + dir.x * 9, y: 0, z: from.z + dir.z * 9 }, 12);
        const far = Math.max(1.5, wallAt(boss.dimension, from, dir, 26) ?? 26);
        const to = { x: from.x + dir.x * far, y: from.y + dir.y * far, z: from.z + dir.z * far };
        if (t < 34) {
          if (t % 3 === 0) {
            fx.line(boss.dimension, "glow", from, to, { n: far * 1.4, color: MOON, size: 0.12, ticks: 4, spread: 0.02 });
            fx.burst(boss.dimension, "glow", from, { n: 4, radius: 1.3, speed: -1.6, color: MOON, size: 0.3, ticks: 9 });
          }
          return;
        }
        if (t > 70) return;
        if (t === 34) play(boss, say("beam", 4));
        if (t % 2 === 0) fx.line(boss.dimension, "glow", from, to, { n: far * 2.6, color: MOON, size: 0.6, ticks: 3, spread: 0.12 });
        if (t % 4 === 0) {
          fx.burst(boss.dimension, "frost", to, { n: 8, speed: 4, size: 0.35 });
          const near = e => {
            const p = midst(foreseen(e), e), s = Math.max(0, Math.min(far, (p.x - from.x) * dir.x + (p.y - from.y) * dir.y + (p.z - from.z) * dir.z));
            return Math.hypot(p.x - from.x - dir.x * s, (p.y - from.y - dir.y * s) * 0.6, p.z - from.z - dir.z * s) < 1.05;
          };
          boss.hit(boss.foes.all().filter(near), { damage: 5, cause: "magic", push: [0.25, 0.05], from, afflict: both(ill("glowing", 60), ill("slowness", 40)) });
        }
      },
    }),
    // Der Panzer ist gebrochen: Er taumelt
    attack({
      name: "stagger", clip: "attack_11", ticks: 64, cooldown: 0, weight: 0, turn: 0, steady: true,
      start: boss => play(boss, say("hurt", 3.5, 0.7)),
      tick: (boss, target, t) => t % 12 === 0 && fx.ring(boss.dimension, "star", boss.point(0, boss.body.height + 0.3, 0), 1.2, { n: 8, spin: 220, ticks: 12, size: 0.28, color: 0xffe08a }),
    }),
  ],
  death: {
    ticks: 70,
    tick(boss, i) {
      if (i === 1) play(boss, say("death", 4));
      if (i % 5 === 0) {
        fx.burst(boss.dimension, "dust", boss.center, { n: 18, radius: 1.5, speed: 3 });
        fx.burst(boss.dimension, "frost", boss.center, { n: 10, radius: 1.3, speed: 4 });
      }
      if (i === 35) play(boss, ["AMETHYST_BLOCK_BREAK", 3, 0.5]);
      if (i === 56) boss.shake(40, 0.9, 20);
    },
    end(boss) {
      play(boss, say("shatter", 4, 0.8));
      fx.blast(boss.dimension, boss.center, true);
      fx.burst(boss.dimension, "dust", boss.center, { n: 90, radius: 1.8, speed: 7, size: 0.7, ticks: 28 });
      fx.burst(boss.dimension, "frost", boss.center, { n: 70, radius: 1.4, speed: 9, size: 0.5, ticks: 26 });
    },
  },
});
