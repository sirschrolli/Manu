// Die Sternenweberin: Spinnerin der Leere. Schlafend hängt sie hoch über ihrem Gelege im Netz; erwacht lässt sie sich fallen. Fäden, die einholen, ein
// Sternbild, dessen Linien aufflammen, Sterne vom Himmel, und im Zorn die Spindel: vier Fäden, die sich drehen – man überspringt sie. Zahlen und Ablauf wie
// in Java (StarWeaverEntity).
import { attack, defineShot, free, fx, give, lob, over, phased, placeFor, segmentDistance, shoot, spin, stands, toward } from "../core/index.js";
import { SKY } from "../welten/common.js";
import { by, fierce, guardian, pace } from "./guardian.js";
import { flat, footing, hold, ill, middle, play, rand, servant, sparks } from "./tools.js";
import { stance } from "./mini.js";

const STAR = 0xb8d4ff, SILK = 0xe4f0ff, HANG = 7;
const say = (kind, volume = 2.5, pitch = 1) => [`kingdomsatwar:entity.star_weaver.${kind}`, volume, pitch];
const DUST = { sprite: "star", color: STAR };
const feet = boss => ({ ...boss.pos, y: boss.pos.y + 0.1 });
/** Das Netz, das nach einem Schuss liegen bleibt. */
function spinWeb(boss, at) {
  fx.flat(boss.dimension, "web", at, 0.6, 2.4, 70, { color: SILK });
  for (const [x, z] of [[0, 0], [1, 0], [-1, 0], [0, 1], [0, -1]]) {
    const spot = footing(boss, { x: at.x + x, y: at.y + 0.5, z: at.z + z }, 1, 2);
    if (spot && Math.random() < 0.8 && free(boss.dimension, spot)) placeFor(boss.dimension, spot, "minecraft:web", 100);
  }
}
defineShot("sternennetz", {
  entity: "kingdomsatwar:star_web_shot", size: 0.7, radius: 1.8, seconds: 3, falls: 0.05, trail: "star", push: 0.1, sound: say("web", 1.6, 1.4), hit: (e, s) => give(e, "slowness", s * 20, 2),
  burst({ boss }, at) {
    sparks(boss, DUST, at, { n: 24, radius: 0.8, speed: 3 });
    spinWeb(boss, footing(boss, at, 1, 3) ?? at);
  },
});
/** Sie landet: eine Druckwelle, bei `damage` trifft sie alle ringsum. */
function landing(boss, damage) {
  play(boss, say("drop", 3.5, 0.9));
  boss.shake(40, 0.9, 20);
  const at = boss.ground(boss.pos, 3, 6);
  fx.wave(boss.dimension, at, 1, 7, 10, { color: STAR, sprite: "star" });
  fx.flat(boss.dimension, "cracks", at, 2.6, 4.8, 40, { color: STAR });
  if (damage) boss.hit(boss.around(at, 4.4, 3), { damage, push: [1, 0.6], from: at });
}

guardian("star_weaver", {
  color: STAR, element: "light", music: "beast", xp: 600, rest: 10, pause: phased([18, 34], [10, 22]), arena: 19, leash: 32, wakeAt: 14, dust: DUST, sound: { away: say("thread", 2.5, 0.8), sleep: say("thread", 2, 0.7) }, stride: pace(1.05, 1.25), stopAt: 3.2, turnRate: 14,
  wake: { radius: 14, height: 15, sight: false },
  fury: { element: "light", attacks: ["lines", "rain"], voice: "fury", pitch: 1 }, sky: SKY.star,
  // im Schlaf hängt sie über ihrem Gelege und dreht sich langsam
  onSpawn: boss => hangUp(boss), onReset: boss => hangUp(boss), onLoad: boss => (boss.state === "sleep" ? hangUp(boss) : stance(boss, "hang", false)),
  tick(boss) {
    if (boss.state === "sleep") {
      if (boss.age % 2 === 0) boss.entity.setRotation({ x: 0, y: (boss.yaw = (boss.yaw + 1.2) % 360) });
      if (boss.age % 40 === 0) sparks(boss, DUST, boss.center, { n: 6, radius: 1.6, speed: 0.4, lift: -0.8, ticks: 34 });
      return;
    }
    if (boss.age % 14 === 0) sparks(boss, DUST, boss.center, { n: 3, radius: 1.4, speed: 0.4, lift: -0.5, ticks: 26, size: 0.2 });
    // weit weg: ein Satz auf das Ziel zu
    const { target } = boss;
    if (!boss.fighting || boss.attack || !target?.isValid || boss.age % 6 || boss.age < (boss.data.leapt ?? 0)) return;
    const d = flat(target.location, boss.pos);
    if (d < 8 || d > 18 || !boss.entity.isOnGround || Math.random() > 0.2) return;
    boss.data.leapt = boss.age + 70;
    play(boss, say("step", 2, 0.7));
    boss.startAttack(boss.def.attacks.find(a => a.name === "leap"), target);
  },
  awaken: {
    ticks: 64,
    start(boss) {
      play(boss, say("awaken", 3.5));
      boss.setMode("water");
      sparks(boss, DUST, boss.center, { n: 40, radius: 1.6, speed: 2 });
    },
    tick(boss, i) {
      if (i < 10) boss.vel = { x: 0, y: 0, z: 0 };
      else if (i === 10) {
        stance(boss, "hang", false);
        boss.setMode("ground");
        boss.jump(-0.6);
      } else if (!boss.data.landed && (boss.entity.isOnGround || i === 40)) {
        boss.data.landed = true;
        landing(boss, 0);
      }
    },
    end: boss => (boss.data.landed = false),
  },
  rage: {
    ticks: 36, clip: "attack_12", text: "message.kingdomsatwar.star_weaver.fury",
    tick(boss, i) {
      if (i === 1) play(boss, say("fury", 4));
      if (i !== 12) return;
      boss.shake(40, 0.8, 20);
      fx.wave(boss.dimension, boss.ground(boss.pos), 1, 14, 16, { color: STAR, sprite: "star" });
      sparks(boss, DUST, boss.center, { n: 90, radius: 1.6, speed: 9, size: 0.5 });
    },
  },
  signature: () => "spindle",
  attacks: [
    // Biss
    attack({
      name: "bite", clip: "attack_3", ticks: 22, lands: 11, cooldown: 25, turn: 6, turnRate: 14, holds: false, again: false, weight: by(3, 0, 0),
      tick(boss, target, t) {
        const d = boss.forward;
        boss.vel = t >= 6 && t < 10 && flat(target.location, boss.pos) > 2.4 ? { x: d.x * 0.45, y: 0, z: d.z * 0.45 } : { x: 0, y: 0, z: 0 };
        if (t === 4) fx.fan(boss.dimension, boss.pos, d, 60, 5.2, 8, { color: STAR });
        if (t !== 11) return;
        play(boss, say("bite", 2.5));
        boss.hit(boss.around(boss.pos, 4.6, 3).filter(stands(l => boss.angleTo(l) < 60)), { damage: fierce(boss, 13), push: [0.5, 0.22], afflict: ill("poison", 80, 1) });
      },
    }),
    // Faden: Er klebt am Ziel, dann holt sie es ein
    attack({
      name: "thread", clip: "attack_4", ticks: 44, cooldown: 90, turn: 44, turnRate: 12, steady: true, again: false, weight: by(0, 1, 2),
      tick(boss, target, t, run) {
        if (t === 5) play(boss, say("thread", 2.5));
        if (t < 12 && t % 3 === 0) fx.line(boss.dimension, "glow", boss.mouth, middle(target), { n: 16, color: SILK, size: 0.08, ticks: 4, spread: 0.02 });
        if (t === 12 && flat(target.location, boss.pos) < 22 && boss.sees(target)) {
          run.reeled = target;
          ill("slowness", 40, 2)(target);
          boss.join(target);
        }
        const { reeled } = run;
        if (!reeled?.isValid || t < 12) return;
        if (t <= 32) {
          const m = boss.mouth, l = reeled.location, d = flat(m, l);
          if (t % 2 === 0) fx.line(boss.dimension, "glow", m, middle(reeled), { n: 26, color: SILK, size: 0.14, ticks: 3, spread: 0.02 });
          if (d > 2.4) {
            const way = toward(l, m), k = Math.min(0.9, 0.3 + d * 0.05), v = reeled.getVelocity();
            boss.fling(reeled, { x: way.x * k - v.x, y: reeled.isOnGround ? 0.18 : 0, z: way.z * k - v.z });
          }
        }
        if (t !== 34 || flat(reeled.location, boss.pos) > 4.8) return;
        play(boss, say("bite", 2.5, 1.1));
        boss.hit([reeled], { damage: fierce(boss, 9), push: [0.6, 0.25], afflict: ill("poison", 60) });
      },
    }),
    // Netzschuss: eines, im Zorn drei
    attack({
      name: "web", clip: "attack_5", ticks: 30, cooldown: 70, turn: 12, turnRate: 12, again: false, weight: by(0, 2, 1),
      tick(boss, target, t) {
        if (t === 4) play(boss, say("web", 2.5));
        if (t < 12 && t % 3 === 0) sparks(boss, { sprite: "cloud", color: SILK }, boss.mouth, { n: 4, radius: 0.4, speed: -0.8 });
        if (t !== 12) return;
        const from = boss.mouth, v = target.getVelocity(), side = spin(toward(boss.pos, target.location), Math.PI / 2), l = target.location;
        for (const s of boss.phase > 1 ? [0, 3, -3] : [0]) {
          const to = { x: l.x + v.x * 8 + side.x * s, y: l.y + 0.3, z: l.z + v.z * 8 + side.z * s }, d = flat(from, to), speed = Math.min(1.6, 0.8 + d * 0.06);
          const throwIt = lob(from, to, Math.max(6, Math.round(d / speed)), 0.05);
          fx.circle(boss.dimension, footing(boss, to) ?? to, 1.8, Math.max(8, Math.round(d / speed)), { color: SILK });
          shoot(boss, "sternennetz", from, throwIt, Math.hypot(throwIt.x, throwIt.y, throwIt.z), 5);
        }
      },
    }),
    // Sternbild: Stern um Stern leuchtet auf, dann flammen die Linien dazwischen
    attack({
      name: "constellation", clip: "attack_6", ticks: 72, cooldown: 130, turn: 10, again: false, weight: by(1, 1, 0),
      start(boss, target, run) {
        const c = target.location, n = boss.phase > 1 ? 7 : 6, first = rand(0, Math.PI * 2);
        run.stars = [];
        for (let i = 0; i < n; i++) {
          const a = first + i * Math.PI * 2 / n + rand(-0.25, 0.25), r = 4.6 * rand(0.75, 1.15), p = { x: c.x + Math.cos(a) * r, y: c.y + 0.5, z: c.z + Math.sin(a) * r };
          run.stars.push(footing(boss, p, 3, 6) ?? { ...p, y: c.y });
        }
        run.stars.push(footing(boss, c, 2, 6) ?? { ...c });
      },
      tick(boss, target, t, run) {
        const { stars } = run, { dimension } = boss, up = p => ({ ...p, y: p.y + 0.45 }), flare = 20 + stars.length * 4;
        if (t === 4) play(boss, say("constellation", 3));
        const k = (t - 6) / 4;
        if (Number.isInteger(k) && k >= 0 && k < stars.length) {
          fx.burst(dimension, "star", up(stars[k]), { n: 10, radius: 0.2, speed: 1.6, color: STAR });
          fx.flat(dimension, "glow", stars[k], 1, 0.8, flare - t, { color: STAR });
        }
        // die Linien bis zum letzten Stern, der schon leuchtet
        if (t > 9 && t < flare && t % 5 === 0) for (let i = 1; i < Math.min(stars.length, k + 1); i++) fx.line(dimension, "glow", up(stars[i - 1]), up(stars[i]), { n: 11, color: 0x9ab8ee, size: 0.14, ticks: 7, spread: 0.04 });
        if (t !== flare) return;
        play(boss, say("constellation", 3.5, 1.4));
        for (let i = 1; i < stars.length; i++) fx.line(dimension, "star", up(stars[i - 1]), up(stars[i]), { n: 34, color: SILK, size: 0.6, ticks: 12, spread: 0.3 });
        const once = new Set();
        for (let i = 1; i < stars.length; i++) {
          const [a, b] = [stars[i - 1], stars[i]], low = Math.min(a.y, b.y);
          const hit = boss.foes.all().filter(stands(l => l.y - low < 2.4 && l.y - low > -1.2 && segmentDistance({ ...l, y: 0 }, { ...a, y: 0 }, { ...b, y: 0 }) < 0.95));
          boss.hit(hit, { damage: fierce(boss, 12), cause: "magic", push: [0, 0.5], once, afflict: ill("glowing", 100) });
        }
      },
    }),
    // Sternenfall
    attack({
      name: "starfall", clip: "attack_7", ticks: 66, cooldown: 130, turn: 10, again: false, weight: (boss, target, d) => (d < 4.6 ? 0 : d < 11 ? 1 : 2) + (boss.phase > 1 ? 1 : 0),
      tick(boss, target, t) {
        if (t === 4) play(boss, say("starfall", 3));
        if (t % 8 === 0 && t < 44) fx.column(boss.dimension, "star", boss.point(0, 1.4, 0), 0.8, 2, { n: 12, up: 7, color: STAR, ticks: 16 });
        const every = boss.phase > 1 ? 3 : 4;
        if (t < 10 || t > 42 || (t - 10) % every) return;
        const foes = boss.foes.all(), l = (foes[Math.floor(Math.random() * foes.length)] ?? target).location, r = Math.random() < 0.35 ? 0 : rand(1.5, 5), a = rand(0, Math.PI * 2);
        const at = footing(boss, { x: l.x + Math.cos(a) * r, y: l.y + 0.5, z: l.z + Math.sin(a) * r }, 3, 6);
        if (!at) return;
        const { dimension } = boss;
        fx.circle(dimension, at, 2.4, 20, { color: STAR });
        boss.after(14, () => fx.line(dimension, "star", { x: at.x + 3, y: at.y + 16, z: at.z + 2 }, at, { n: 34, color: SILK, size: 0.7, ticks: 7, spread: 0.3 }));
        boss.after(20, () => {
          fx.burst(dimension, "star", { ...at, y: at.y + 0.4 }, { n: 30, radius: 0.5, speed: 6, color: STAR, size: 0.45 });
          fx.wave(dimension, at, 0.4, 2.6, 6, { color: STAR, sprite: "star" });
          boss.sound("AMETHYST_BLOCK_BREAK", 1.8, rand(0.6, 0.9), at);
          boss.hit(boss.around(at, 2.4, 3), { damage: fierce(boss, 10), push: [0.4, 0.4], from: at });
        });
      },
    }),
    // Kokon: Wer nah steht, wird eingesponnen
    attack({
      name: "cocoon", clip: "attack_8", ticks: 56, cooldown: 170, turn: 12, again: false, weight: by(2, 0, 0, 6),
      tick(boss, target, t, run) {
        if (t === 4) {
          run.at = footing(boss, target.location) ?? { ...target.location };
          fx.circle(boss.dimension, run.at, 1.9, 10, { color: SILK });
          play(boss, say("cocoon", 2.5));
        }
        if (t !== 14) return;
        for (const e of boss.around(run.at, 1.9, 3)) {
          const tall = middle(e, 1).y - e.location.y, last = boss.phase > 1 ? 60 : 50;
          fx.line(boss.dimension, "glow", boss.mouth, middle(e), { n: 22, color: SILK, size: 0.16, ticks: 8, spread: 0.1 });
          fx.stand(boss.dimension, "cocoon", e.location, { width: tall * 0.8, height: tall * 1.12, ticks: last, color: SILK, rise: 0.5, sink: 0.2 });
          boss.join(e);
          hold(boss, e, last, { tick: (v, i) => i % 10 === 9 && boss.hit([v], { damage: 3, cause: "magic", afflict: ill("weakness", 60) }) });
        }
      },
    }),
    // Brut: Sternspinnlinge aus ihren Spinndrüsen
    attack({
      name: "brood", clip: "attack_9", ticks: 40, cooldown: 260, turn: 30, again: false, weight: boss => (boss.minionCount() < 4 ? 1 : 0),
      tick(boss, target, t) {
        if (t === 5) play(boss, say("brood", 2.5));
        if ((t !== 14 && t !== 22 && t !== 30) || boss.minionCount() >= 6) return;
        const from = boss.point(0, 0.6, -2.9), a = rand(0, Math.PI * 2);
        const e = servant(boss, "kingdomsatwar:star_spiderling", from, target);
        e?.applyImpulse({ x: Math.cos(a) * 0.35, y: 0.35, z: Math.sin(a) * 0.35 });
        sparks(boss, DUST, from, { n: 14, radius: 0.4, speed: 2 });
      },
    }),
    // Fall aus der Höhe: Sie zieht sich am Faden hoch, schwebt über das Ziel und lässt los
    attack({
      name: "drop", clip: "attack_10", ticks: 88, cooldown: 200, turn: 0, holds: false, steady: true, away: true, again: false, weight: by(0, 1, 1),
      start(boss, target, run) {
        run.top = Math.max(boss.pos.y, boss.home?.y ?? boss.pos.y) + 10;
        boss.setMode("water");
      },
      tick(boss, target, t, run) {
        const { dimension } = boss;
        if (t === 2) {
          play(boss, say("thread", 2.5, 0.8));
          boss.fury?.hold(80);
        }
        if (t < 46 && t % 4 === 0) fx.line(dimension, "glow", { ...boss.pos, y: boss.pos.y + 1.6 }, { ...boss.pos, y: boss.pos.y + 14 }, { n: 20, color: SILK, size: 0.12, ticks: 6, spread: 0.02 });
        if (t < 22) return void (boss.vel = { x: 0, y: boss.pos.y < run.top ? 0.45 : 0, z: 0 });
        if (t === 22) {
          run.mark = footing(boss, boss.inside(target.location, boss.def.reach - 9), 3, 12) ?? { ...boss.home };
          fx.circle(dimension, run.mark, 3.6, 28, { color: STAR, sprite: "star" });
        }
        if (t < 46) {
          const d = flat(boss.pos, run.mark), way = toward(boss.pos, run.mark), step = Math.min(0.55, d * 0.5);
          boss.vel = d > 0.2 ? { x: way.x * step, y: 0, z: way.z * step } : { x: 0, y: 0, z: 0 };
          return;
        }
        if (t === 46) play(boss, say("drop", 2, 1.3));
        if (run.down) return void (boss.vel = { x: 0, y: 0, z: 0 });
        const left = boss.pos.y - run.mark.y;
        boss.vel = { x: 0, y: -Math.min(1.6, left), z: 0 };
        if (left > 0.3 && t < 72) return;
        run.down = true;
        boss.setMode("ground");
        landing(boss, fierce(boss, 16));
      },
      stop: boss => boss.setMode("ground"),
    }),
    // Spindel (Zorn): vier leuchtende Fäden drehen sich um sie
    attack({
      name: "spindle", clip: "attack_11", ticks: 150, cooldown: 420, phase: 2, turn: 0, steady: true, again: false, weight: 1,
      start(boss, target, run) {
        run.angle = rand(0, Math.PI / 2);
        run.hits = new Map();
        run.at = boss.ground(boss.pos);
        play(boss, say("spindle", 3.5));
        fx.circle(boss.dimension, run.at, 14.5, 24, { color: STAR });
        boss.fury?.hold(150);
      },
      tick(boss, target, t, run) {
        if (t < 10 || t > 144) return;
        run.angle += (t < 30 ? 1.2 + (t - 10) * 0.05 : 2.4) * Math.PI / 180;
        boss.yaw = run.angle * 180 / Math.PI + 45;
        boss.head = boss.yaw;
        const c = { ...run.at, y: run.at.y + 0.45 };
        if (t % 3 === 0) for (let i = 0; i < 4; i++) {
          const a = run.angle + i * Math.PI / 2;
          fx.line(boss.dimension, "glow", { x: c.x + Math.cos(a) * 1.4, y: c.y, z: c.z + Math.sin(a) * 1.4 }, { x: c.x + Math.cos(a) * 14.5, y: c.y, z: c.z + Math.sin(a) * 14.5 }, { n: 26, color: SILK, size: 0.24, ticks: 4, spread: 0.04 });
        }
        if (t % 24 === 0) play(boss, say("spindle", 1.4, 1.6));
        (run.past ??= []).push(run.angle);
        const seen = run.past.at(-1 - fx.DELAY);           // (ein Faden trifft, wenn man ihn bei sich sieht)
        if (t < 16 || seen === undefined) return;
        for (const e of boss.around(run.at, 14.9, 2)) {
          const l = e.location, x = l.x - c.x, z = l.z - c.z, d = Math.hypot(x, z);
          if (d < 1.6 || over(e, run.at.y, 0.85) || t - (run.hits.get(e.id) ?? -99) < 12) continue;
          const turn = Math.atan2(z, x) - seen, off = Math.abs(Math.atan2(Math.sin(turn * 4), Math.cos(turn * 4))) / 4 * d;
          if (off > 0.45 + 0.3) continue;                  // (in Java 1,05: Näher als neun Blöcke liefe der Faden länger unter einem durch, als ein Sprung dauert)
          run.hits.set(e.id, t);
          boss.hit([e], { damage: 8, cause: "magic" });
          boss.fling(e, { x: -z / d * 0.7, y: 0.42, z: x / d * 0.7 });
        }
      },
    }),
    // Satz auf das Ziel zu (kein eigener Angriff – nur, um heranzukommen)
    attack({
      name: "leap", clip: undefined, ticks: 16, cooldown: 0, weight: 0, turn: 3, holds: false, steady: true,
      start(boss, target, run) {
        const d = flat(target.location, boss.pos);
        run.idle = boss.idle;
        run.dir = toward(boss.pos, target.location, boss.forward);
        run.speed = Math.min(1.1, Math.max(0.35, (d - 3) / 14));
        boss.jump(0.62);
      },
      tick(boss, target, t, run) {
        const land = t > 4 && boss.entity.isOnGround;
        boss.vel = land ? { x: 0, y: 0, z: 0 } : { x: run.dir.x * run.speed, y: 0, z: run.dir.z * run.speed };
        if (!land || run.done) return;
        run.done = true;
        play(boss, say("step", 2.4, 0.8));
        fx.ring(boss.dimension, "star", feet(boss), 1.4, { n: 20, grow: 4, color: STAR, ticks: 10 });
      },
      stop: (boss, run) => boss.after(1, () => (boss.idle = Math.max(1, run.idle - 16))),
    }),
  ],
  death: {
    ticks: 80,
    tick(boss, i) {
      if (i === 1) {
        stance(boss, "hang");
        play(boss, say("hurt", 3, 0.7));
      }
      if (i % 5 === 0) sparks(boss, DUST, boss.center, { n: 14, radius: 1.6, speed: 1.6, lift: 1.5 });
      if (i === 70) play(boss, say("death", 4));
    },
    end: boss => sparks(boss, DUST, boss.center, { n: 90, radius: 2, speed: 8, size: 0.6, ticks: 34 }),
  },
});
/** Hinauf ins Netz. */
function hangUp(boss) {
  stance(boss, "hang");
  boss.setMode("water");
  const home = boss.home ?? boss.pos;
  boss.place({ x: home.x, y: home.y + HANG, z: home.z }, boss.yaw);
}
