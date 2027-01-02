// Noctua, die Mottenkönigin: ein riesiger Mondfalter, der im Mondhain des Feenreichs in einem Kokon schläft, bis ihn jemand mit Feenstaub weckt. Sie
// kreist hoch über ihren Gegnern; wer ihrem Sturzflug ausweicht, bringt sie zu Fall. Zahlen und Zeiten der Java-Mod (MothQueenEntity).
import { afflicted } from "../../core/effects.js";
import { actionbar, t } from "../../core/text.js";
import { dist, flat, rand } from "../../core/vec.js";
import { attack, defineBoss, fighter, fx, give, middle, phased, segmentDistance, unit } from "../core/index.js";
import { crash, once, SKY, STEADY } from "./common.js";
import { aimFlyer, flyer } from "./flyers.js";

const MOON = 0xe8eeff, ROSE = 0xffb8e8, SILK = 0xf6f0e2;
flyer("kingdomsatwar:moon_moth", { bite: 2.5, life: 600, color: ROSE });

const wild = boss => boss.phase >= 2;
/** Sie kreist in sechs bis neun Blöcken Höhe um ihr Ziel. */
const circle = (boss, target, speed = 1) => boss.circle(target.location, 9 + Math.sin(boss.age * 0.02) * 2, 6 + Math.sin(boss.age * 0.05) * 1.5, (wild(boss) ? 0.34 : 0.26) * speed);
const pause = boss => boss.vel = { x: boss.vel.x * 0.7, y: boss.vel.y * 0.7, z: boss.vel.z * 0.7 };
const whisper = (boss, key) => boss.around(boss.pos, 40, 30).filter(e => e.typeId === "minecraft:player").forEach(p => actionbar(p, "§d", t(`message.kingdomsatwar.moth_queen.${key}`)));
/** Alle ihre Künste geschehen in der Luft, und sie bewegt sich dabei selbst. */
const art = (name, n, ticks, more) => attack({ name, clip: `attack_${n}`, ticks, cooldown: 20, where: "air", holds: false, steady: true, again: false, weight: 1, turn: 999, turnRate: 12, ...more });

/** Flügelsturm: Sie hält inne und schlägt dreimal gewaltig – alles vor ihr wird zurückgeworfen. */
const gust = art("gust", 2, 44, {
  weight: (boss, target) => (dist(target.location, boss.pos) > 18 ? 0 : 1),
  tick(boss, target, i) {
    pause(boss);
    if (i === 2) fx.fan(boss.dimension, boss.ground(boss.pos, 1, 14), boss.forward, 75, 18, 34, { color: ROSE, inner: 2 });
    if (i !== 12 && i !== 24 && i !== 36) return;
    const from = boss.center, m = middle(target), dir = unit({ x: m.x - from.x, y: m.y - from.y, z: m.z - from.z });
    boss.say("gust", 3, 0.9 + i * 0.005);
    for (const e of boss.cone(from, dir, 18, 75)) {
      boss.hit([e], { damage: 2 });
      const p = middle(e), away = unit({ x: p.x - from.x, y: p.y - from.y, z: p.z - from.z });
      boss.fling(e, { x: away.x * 1.3, y: Math.max(0, away.y * 1.3) + 0.45, z: away.z * 1.3 });
    }
    for (const spread of [3, 6]) fx.spray(boss.dimension, "cloud", from, dir, { n: 14, speed: 15, spread, size: 0.6 });
    fx.spray(boss.dimension, "star", from, dir, { n: 12, speed: 12, spread: 5, size: 0.2, color: ROSE });
  },
});

/** Schuppenwolke: Über dem Ziel rieselt glitzernder Staub herab – wer darin steht, wird schwach und langsam. */
const scales = art("scales", 3, 56, {
  tick(boss, target, i) {
    boss.flyTo({ x: target.location.x, y: target.location.y + 7, z: target.location.z }, 0.55, 0.12);
    if (i < 14 || i % 4) return;
    if (i % 12 === 0) boss.say("scales", 2, 1);
    const at = { x: boss.pos.x, y: target.location.y, z: boss.pos.z }, radius = wild(boss) ? 6 : 5;
    fx.column(boss.dimension, "snow", at, radius, 6, { n: 34, up: -1.4, ticks: 22, size: 0.16, color: 0xf0ecff });
    fx.column(boss.dimension, "star", at, radius, 5, { n: 10, up: -1, ticks: 18, size: 0.18, color: ROSE });
    if (i % 8 === 6) fx.ring(boss.dimension, "glow", { ...boss.ground(at, 1, 8), y: boss.ground(at, 1, 8).y + 0.15 }, radius, { n: 30, ticks: 10, size: 0.16, color: ROSE });
    boss.hit(boss.around(at, radius, 5), { damage: 1.5, cause: "magic", afflict: e => (give(e, "weakness", 80, 0), give(e, "slowness", 60, 1)) });
  },
});

/** Mottenschwarm: ein schriller Ruf, dann stürzen sich Mondfalter auf die Gegner. */
const swarm = art("swarm", 4, 34, {
  weight: boss => (boss.minionCount() < 7 ? 1 : 0),
  tick(boss, target, i) {
    pause(boss);
    if (i === 6) boss.say("screech", 3, 1.2);
    if (i !== 14) return;
    const n = Math.min(wild(boss) ? 5 : 3, 10 - boss.minionCount());
    for (let k = 0; k < n; k++) {
      const a = k * Math.PI * 2 / n, at = { x: boss.pos.x + Math.cos(a) * 2, y: boss.center.y, z: boss.pos.z + Math.sin(a) * 2 };
      const moth = boss.summon("kingdomsatwar:moon_moth", at, e => aimFlyer(e, target));
      if (moth) fx.burst(boss.dimension, "star", at, { n: 10, radius: 0.3, speed: 1, color: ROSE });
    }
  },
});

/** Ein Strahl aus Mondlicht fällt an dieser Stelle herab. */
function moonbeam(boss, at, damage, radius = 2.3, once) {
  boss.sound("kingdomsatwar:entity.moth_queen.beam", 2.5, 0.95, at);
  fx.pillar(boss.dimension, at, 1.3, 16, 16, MOON);
  fx.burst(boss.dimension, "star", { ...at, y: at.y + 1 }, { n: 22, radius: 0.9, speed: 2, color: ROSE });
  boss.hit(boss.around(at, radius, 3.5), { damage, cause: "magic", once, afflict: e => give(e, "glowing", 100, 0) });
}

/** Mondstrahl: leuchtende Kreise, wo die Gegner stehen, dann fallen Strahlen aus Mondlicht hinein. */
const beam = art("beam", 5, 64, {
  tick(boss, target, i, run) {
    circle(boss, target, 0.5);
    if (i === 4) {
      boss.say("beam_charge", 3, 1);
      const marked = [target, ...boss.around(boss.pos, 32, 30).filter(e => e.id !== target.id && e.typeId === "minecraft:player")];
      run.at = Array.from({ length: wild(boss) ? 4 : 3 }, (_, k) => {
        const { x, y, z } = marked[k % marked.length].location, s = k < marked.length ? 0 : 4;
        return boss.ground({ x: x + rand(-s, s), y, z: z + rand(-s, s) }, 3, 10);
      });
      for (const at of run.at) fx.circle(boss.dimension, at, 2.3, 32, { color: MOON, sprite: "star" });
    }
    if (i !== 36) return;
    const hit = new Set();
    for (const at of run.at) moonbeam(boss, at, wild(boss) ? 11 : 9, 2.4, hit);
  },
});

/** Sturzflug: Trifft sie, fliegt das Ziel davon – weicht es aus, prallt sie auf den Boden und liegt benommen da. */
const dive = art("dive", 6, 50, {
  turn: 10,
  tick(boss, target, i, run) {
    const { pos, vel } = boss;
    if (i < 12) {
      boss.vel = { x: vel.x * 0.8, y: Math.min(0.3, vel.y * 0.8 + 0.06), z: vel.z * 0.8 };
      if (i === 2) {
        run.at = boss.ground(target.location, 2, 10);
        fx.circle(boss.dimension, run.at, 2.4, 14, { color: ROSE });
      }
      if (i < 8 && i > 2) run.at = boss.ground(target.location, 2, 10);
      if (i === 10) {
        run.dir = unit({ x: run.at.x - pos.x, y: run.at.y + 0.4 - pos.y, z: run.at.z - pos.z });
        boss.say("dive", 3, 1);
      }
      return;
    }
    if (i >= 36 || run.hit) return void (boss.vel = { x: vel.x * 0.85, y: Math.min(0.55, vel.y * 0.85 + 0.12), z: vel.z * 0.85 });
    const { dir } = run, speed = wild(boss) ? 1.5 : 1.25;
    boss.turnTo({ x: pos.x + dir.x, y: 0, z: pos.z + dir.z }, 40);
    boss.vel = { x: dir.x * speed, y: dir.y * speed, z: dir.z * speed };
    if (i % 2 === 0) fx.burst(boss.dimension, "star", boss.center, { n: 7, radius: 1.4, speed: 0.6, color: ROSE });
    const next = { x: pos.x + dir.x * speed, y: pos.y + dir.y * speed, z: pos.z + dir.z * speed };
    for (const e of boss.around(boss.center, 3.4, 3)) {
      if (segmentDistance(middle(e), { ...pos, y: pos.y + 1.2 }, { ...next, y: next.y + 1.2 }) > 2.4) continue;
      boss.hit([e], { damage: wild(boss) ? 10 : 8 });
      boss.fling(e, { x: dir.x * 1.4, y: 0.6, z: dir.z * 1.4 });
      if (e.id === target.id || e.typeId === "minecraft:player") run.hit = true;
    }
    if (run.hit) return;
    const floor = boss.ground(next, 2, 6).y;
    if (next.y > floor + 0.5) return;
    boss.sound("WIND_CHARGE_BURST", 2, 0.6);
    crash(boss, { ...pos, y: floor }, 3.6, 4, { dust: "cloud", away: 0.5, up: 0.3, color: ROSE });
    boss.force("stunned", target);
  },
});

/** Benommen: Sie liegt drei Sekunden am Boden und nimmt das Anderthalbfache. */
const stunned = attack({
  name: "stunned", clip: "attack_8", ticks: 60, cooldown: 0, weight: 0, where: "any", steady: true,
  start: boss => boss.setMode("ground"),
  tick: (boss, target, i) => i % 6 === 0 && fx.ring(boss.dimension, "star", boss.point(0, 2.6, 0), 1.2, { n: 8, spin: 230, ticks: 10, size: 0.24, color: 0xffe08a }),
  stop(boss) {
    boss.setMode("air");
    boss.vel = { x: 0, y: 0.5, z: 0 };
    boss.say("gust", 2.5, 1.2);
  },
});

/** Schlaflied: Sie singt – wer sie dabei ansieht, wird schwer und schläfrig. */
const lullaby = art("lullaby", 7, 70, {
  tick(boss, target, i) {
    pause(boss);
    if (i === 4) {
      boss.say("lullaby", 3.5, 1);
      if (!boss.data.sang) whisper(boss, "lullaby");
      boss.data.sang = true;
    }
    if (i % 8 === 4) {
      fx.flat(boss.dimension, "wave", { ...boss.pos, y: boss.pos.y - 0.4 }, 1, 9, 26, { color: ROSE, alpha: 0.5 });
      fx.burst(boss.dimension, "glow", boss.center, { n: 6, radius: 2, speed: 1, lift: 1.2, color: 0xd8b0ff, ticks: 30, size: 0.3 });
    }
    if (i < 22 || i % 10) return;
    for (const e of boss.around(boss.pos, 22, 20)) {
      const look = e.getViewDirection?.(), head = e.getHeadLocation?.() ?? middle(e, 0.8), c = boss.center;
      const to = unit({ x: c.x - head.x, y: c.y - head.y, z: c.z - head.z });
      if (!look || look.x * to.x + look.y * to.y + look.z * to.z < 0.55) continue;
      const fresh = !afflicted(e);
      give(e, "slowness", 70, 2);
      give(e, "mining_fatigue", 70, 1);
      give(e, "darkness", 70, 0);
      give(e, "nausea", 100, 0);
      if (fresh) boss.join(e);
      fx.line(boss.dimension, "glow", c, head, { n: 14, color: 0xd8b0ff, size: 0.14, ticks: 10 });
    }
  },
});

/** Mondfinsternis: Dunkelheit legt sich über alle; dann fallen Strahlen aus Mondlicht dorthin, wo ihre Gegner gleich sein werden. */
const eclipse = art("eclipse", 9, 92, {
  cooldown: 200,
  tick(boss, target, i) {
    circle(boss, target, 0.35);
    boss.vel.y += 0.012;
    if (i === 4) {
      boss.say("lullaby", 3.5, 0.6);
      whisper(boss, "eclipse");
      for (const e of boss.around(boss.pos, 40, 30)) give(e, "darkness", 88, 0);
      fx.burst(boss.dimension, "star", boss.center, { n: 50, radius: 2.4, speed: 2, color: ROSE });
    }
    const step = wild(boss) ? 8 : 12;
    if (i < 14 || i > 72 || (i - 14) % step) return;
    const marked = boss.around(boss.pos, 32, 30).filter(e => e.typeId === "minecraft:player" || e.id === target.id);
    const e = marked[(i - 14) / step % Math.max(1, marked.length)] ?? target, v = e.getVelocity(), l = e.location;
    const at = boss.ground({ x: l.x + v.x * 8, y: l.y, z: l.z + v.z * 8 }, 3, 8);
    fx.circle(boss.dimension, at, 2.2, 16, { color: 0xcfdcff });
    boss.after(16, () => moonbeam(boss, at, wild(boss) ? 11 : 9, 2.3));
  },
});

/** Seidenkokon: Ein Faden schnellt auf ihr Ziel; wer dann noch in ihrem Blick steht, wird eingesponnen. In Rage auch ein zweiter. */
function spin(boss, e) {
  boss.sound("kingdomsatwar:entity.moth_queen.beam_charge", 1.6, 1.6, e.location);
  if (e.typeId === "minecraft:player") actionbar(e, "§d", t("message.kingdomsatwar.moth_queen.cocoon"));
  const damage = wild(boss) ? 3 : 2;
  boss.during(70, i => {
    if (!e.isValid || !boss.foes.is(e)) return false;
    if (i % 5 === 0) {
      give(e, "slowness", 10, 5);
      give(e, "weakness", 10, 1);
      give(e, "mining_fatigue", 10, 2);
    }
    if (i % 4 === 0) fx.helix(boss.dimension, "snow", e.location, { height: 2, r0: 0.75, r1: 0.6, turns: 3, n: 24, size: 0.2, ticks: 7, angle: i * 0.3, color: SILK });
    if (i % 20 === 10) boss.hit([e], { damage, cause: "magic" });
    return true;
  }, () => {
    if (!e.isValid) return;
    boss.sound("kingdomsatwar:entity.moth_queen.gust", 1, 1.8, e.location);
    fx.burst(boss.dimension, "cloud", middle(e), { n: 18, radius: 0.5, speed: 2, color: SILK });
  });
}
const cocoon = art("cocoon", 10, 48, {
  tick(boss, target, i, run) {
    pause(boss);
    if (i === 4) boss.say("screech", 2.5, 1.5);
    if (i === 10) run.prey = [target, ...(wild(boss) ? boss.around(boss.pos, 28, 24).filter(e => e.id !== target.id && fighter(e)) : [])].slice(0, 2);
    if (i >= 10 && i < 18 && i % 2 === 0) for (const e of run.prey) if (e.isValid) fx.line(boss.dimension, "glow", boss.center, middle(e, 0.6), { n: 44, color: SILK, size: 0.12, ticks: 4, spread: 0.03 });
    if (i === 18) for (const e of run.prey) if (e.isValid && boss.foes.is(e) && dist(e.location, boss.pos) < 34 && boss.sees(e)) spin(boss, e);
  },
});

/** Mondlichtspirale: Ein Strahl wandert vom Ziel in einer Spirale nach außen – wer nach innen springt, wo er schon war, ist sicher. */
const spiral = art("spiral", 11, 90, {
  tick(boss, target, i, run) {
    circle(boss, target, 0.3);
    if (i === 4) {
      run.at = boss.ground(target.location, 3, 8);
      run.turn = rand(0, Math.PI * 2);
      run.hit = new Map();
      boss.say("beam_charge", 3, 1.25);
      fx.circle(boss.dimension, run.at, 1.6, 12, { color: MOON });
    }
    if (i < 16 || i > 80) return;
    const { at, hit } = run, f = (i - 16) / 64, reach = wild(boss) ? 13 : 11, r = 0.6 + (reach - 0.6) * f, a = run.turn + f * (wild(boss) ? 3 : 2.5) * Math.PI * 2;
    if (i === 16) boss.sound("kingdomsatwar:entity.moth_queen.beam", 2.5, 1.2, at);
    const spot = boss.ground({ x: at.x + Math.cos(a) * r, y: at.y, z: at.z + Math.sin(a) * r }, 3, 6), last = run.last ?? spot;
    run.last = spot;
    if (i % 2 === 0) {
      fx.line(boss.dimension, "glow", boss.center, spot, { n: 46, color: MOON, size: 0.4, ticks: 3, spread: 0.06 });
      fx.pillar(boss.dimension, spot, 0.5, 1.8, 10, MOON);
    }
    if (i % 3 === 0) boss.sound("AMETHYST_BLOCK_CHIME", 1.6, 0.8 + f * 0.8, spot);
    for (const e of boss.around(spot, 6, 3)) {
      const feet = { x: e.location.x, y: spot.y, z: e.location.z };
      if (segmentDistance(feet, { ...last, y: spot.y }, spot) > 1.5 || i - (hit.get(e.id) ?? -99) < 12) continue;
      hit.set(e.id, i);
      boss.hit([e], { damage: wild(boss) ? 8 : 6, cause: "magic", afflict: v => give(v, "glowing", 60, 0) });
    }
  },
});

defineBoss("kingdomsatwar:moth_queen", {
  name: "boss.kingdomsatwar.moth", title: "boss.kingdomsatwar.moth.title", bar: "moth", music: "beast", element: "light", color: ROSE, voice: "kingdomsatwar:entity.moth_queen",
  reach: 44, tall: 30, phases: [0.5], pause: phased([34, 54], [22, 42]), patience: 100, rest: 8, restAfter: 600, xp: 300, ...STEADY,
  attacks: [gust, scales, swarm, beam, dive, stunned, lullaby, eclipse, cocoon, spiral],
  move: (boss, target) => (boss.setMode("air"), circle(boss, target), boss.turnTo(target.location, 12)),
  fury: { element: "light", attacks: ["rain", "sectors"], voice: "screech" }, sky: SKY.moth,
  guard: (boss, hit) => (boss.attack?.name === "stunned" ? hit.amount * 1.5 : hit.amount),
  onPhase(boss) {
    boss.pose("enraged");
    boss.say("screech", 4, 0.8);
    fx.burst(boss.dimension, "star", boss.center, { n: 70, radius: 2.6, speed: 4, color: ROSE, ticks: 26 });
    once(boss, "wild");
  },
  tick: boss => boss.state !== "sleep" && boss.age % 5 === 0 && fx.burst(boss.dimension, "star", boss.center, { n: wild(boss) ? 4 : 2, radius: 3, speed: 0.2, lift: -0.4, size: 0.16, ticks: 26, color: ROSE }),

  // Der Kokon reißt auf, sie steigt empor und entfaltet die Flügel
  awaken: {
    ticks: 80,
    start(boss) {
      boss.setMode("air");
      boss.gesture("attack_1");
    },
    tick(boss, i) {
      boss.vel = { x: 0, y: i < 50 ? 0.06 : 0, z: 0 };
      if (i % 4 === 0) fx.burst(boss.dimension, "star", boss.center, { n: 12, radius: 2.4, speed: 0.8, color: ROSE });
      if (i === 2) boss.say("awaken", 3, 1);
      if (i === 60) boss.say("screech", 4, 1);
    },
  },
  // Ohne Gegner kreist sie über dem Mondhain und heilt
  goHome(boss) {
    boss.setMode("air");
    boss.circle(boss.home, 8, 9, 0.12);
    if (boss.stateTicks > 6000) boss.setState("slumber");
  },
  slumber: { ticks: 40, vanish: true, tick: boss => boss.age % 4 === 0 && fx.burst(boss.dimension, "star", boss.center, { n: 20, radius: 2.4, speed: 1, color: ROSE }) },
  death: {
    ticks: 40,
    tick(boss, i) {
      if (i === 1) {
        boss.say("death", 4, 1);
        fx.burst(boss.dimension, "star", boss.center, { n: 90, radius: 2.6, speed: 5, color: ROSE, ticks: 34 });
      }
      if (i % 4 === 0) fx.burst(boss.dimension, "snow", boss.center, { n: 12, radius: 2.4, speed: 0.8, lift: -0.6, ticks: 34 });
      if (i === 36) fx.burst(boss.dimension, "star", boss.center, { n: 60, radius: 1.6, speed: 6, color: MOON, ticks: 24 });
    },
  },
});
