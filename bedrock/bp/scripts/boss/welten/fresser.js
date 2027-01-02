// Der Weltenfresser, das stärkste Wesen der Mod: eine kolossale Schlange aus Chaosgestein, versiegelt unter dem Schlund der Welten. Er umkreist den Ring,
// taucht unter ihm hindurch und stößt herab. Sein Kopf ist die verwundbarste Stelle, am meisten bei offenem Rachen; die Glieder sind gepanzert.
// (WorldEaterEntity)
import { AFFLICT, attack, defineBoss, freeze, fx, give, middle, onGround, segmentDistance, toward, unit } from "../core/index.js";
import { emit } from "../../core/bus.js";
import { t } from "../../core/text.js";
import { clamp, dist, flat, rand, randInt } from "../../core/vec.js";
import { SKY, STEADY, crash, did, drag, once, shardAt } from "./common.js";
import { Body, align, face, headOf, headingOf, steer } from "./body.js";
import { clearProps, dart, prop } from "./props.js";

const VOICE = "kingdomsatwar:entity.world_eater", GLOW = 0xff5a1e, HOME = "kingdomsatwar:world_maw";
/** Der Ring des Schlunds: innen und außen. Und seine Bahn darum (in Java 40; hier bleibt er im Blick eines Handys). */
const IN = 11.5, OUT = 27.5, ORBIT = 34;
const LIMBS = 12, wrath = boss => !!boss.data.keep?.wrath;
const center = boss => boss.home;
const maw = (boss, open) => {
  const v = Math.round(clamp(open, 0, 1) * 50) / 50;
  if (boss.data.maw !== v) boss.entity.setProperty("kingdomsatwar:maw", (boss.data.maw = v));
};
/** Wo der Rachen ist. */
const mouth = boss => {
  const h = headOf(boss), d = headingOf(boss);
  return { x: h.x + d.x * 3.6, y: h.y + d.y * 3.6, z: h.z + d.z * 3.6 };
};
/** Weiter hinaus darf er nicht: 56 Blöcke um die Mitte hält core/arena.js seine Welt wach (HOLD), nach allen vier Himmelsrichtungen. Dahinter nähme er keinen Anstoß mehr an und bliebe draußen
 *  stehen (so geschehen: nach einem Leibhieb, für den ganzen Rest des Kampfs). Bis er mit so viel Grad je Tick umgekehrt ist, vergehen noch bis zu acht Blöcke. */
const EDGE = 48, BACK = 24;
/** Fliegt auf `goal` zu. `sharp`: Er wendet wirklich so viel Grad je Tick (body.js) – für alles, wobei er rechtzeitig an einem Ort sein muss. */
function go(boss, goal, speed, turn, sharp = false) {
  const h = headOf(boss), c = center(boss), out = Math.max(Math.abs(h.x - c.x), Math.abs(h.z - c.z)) > EDGE;
  return steer(boss, out ? { x: c.x, y: goal.y, z: c.z } : goal, speed * (wrath(boss) ? 1.18 : 1), out ? Math.max(turn, BACK) : turn, out || sharp);
}
/** So schnell muss er sein, um in `ticks` Ticks dort zu sein. */
const pace = (boss, at, ticks, least) => clamp(dist(headOf(boss), at) / Math.max(1, ticks), least, 2.4);
/** Fliegt nach `at`, so dass er im Tick `by` des Angriffs dort ist, und bleibt dann dort, den Blick auf `look`. (In Bögen träfe er den Fleck nie genau: Ist er fast da, bleibt er – sonst
 *  kreiste er mitten im Einsaugen um seinen eigenen Platz.) Gibt zurück, ob er dort ist. */
function perch(boss, run, at, i, by, look) {
  run.there = dist(headOf(boss), at) < (run.there ? 9 : 3);
  if (run.there) face(boss, look, 14);
  else go(boss, at, pace(boss, at, by - i, 1), 12, true);
  return run.there;
}
const orbit = (boss, angle, up) => ({ x: center(boss).x + Math.cos(angle) * ORBIT, y: center(boss).y + up, z: center(boss).z + Math.sin(angle) * ORBIT });
const bearing = boss => {
  const h = headOf(boss), c = center(boss);
  return Math.atan2(h.z - c.z, h.x - c.x);
};
const leave = (boss, up = 10, speed = 1) => go(boss, orbit(boss, bearing(boss) + 0.25, up), speed, 8);
const roar = (boss, strength, pitch = 1) => {
  boss.say("roar", 6, pitch);
  boss.shake(90, 0.3 * strength, 24);
};
const near = (boss, radius, tall = 40) => boss.around(center(boss), radius, tall);
const art = (name, ticks, { stop, ...more }) => attack({
  name, ticks, cooldown: 0, where: "air", holds: false, steady: true, again: true, weight: 1, turn: 0,
  stop(boss, run) {
    boss.data.orbit = bearing(boss);
    boss.data.way = Math.random() < 0.5 ? 1 : -1;
    maw(boss, 0.12);
    stop?.(boss, run);
  },
}, more);

/** Biss: Er bäumt sich hoch über dir auf, ein glühender Kreis warnt – dann stößt der Kopf herab. */
const bite = art("bite", 72, {
  weight: 2,
  tick(boss, target, i, run) {
    const c = center(boss);
    if (i < 26) run.at = boss.ground(target.location, 3, 12);
    if (i < 34) {
      const d = toward(c, run.at, { x: 1, y: 0, z: 0 }), above = { x: run.at.x - d.x * 7, y: run.at.y + 15, z: run.at.z - d.z * 7 };
      go(boss, above, pace(boss, above, 28 - i, i < 20 ? 1.4 : 0.6), 12, true);
      maw(boss, clamp((i - 14) / 14, 0.2, 1));
      if (i < 26 && i % 6 === 0) fx.ring(boss.dimension, "flame", { ...run.at, y: run.at.y + 0.15 }, 4, { n: 26, ticks: 9, size: 0.26, up: 0.4 });
      if (i === 26) fx.circle(boss.dimension, run.at, 4.2, 14, { color: GLOW });
      if (i === 16) boss.say("roar", 3, 1.25);
      return;
    }
    if (i < 44 && !run.done) {
      const far = go(boss, { ...run.at, y: run.at.y + 1 }, 2.4, 24, true);
      maw(boss, 1);
      if (far > 3.4 && i < 43) return;
      run.done = true;
      maw(boss, 0);
      fx.blast(boss.dimension, { ...run.at, y: run.at.y + 0.8 }, true);
      crash(boss, run.at, 4.2, wrath(boss) ? 20 : 16, { away: 1.4, up: 0.6, least: 0.5, tall: 3, dust: "dust", color: GLOW, quake: [40, 0.5, 12], sound: [`${VOICE}.bite`, 4, 1] });
      return;
    }
    maw(boss, 0.15);
    leave(boss, 12);
  },
});

/** Weltenhunger: Vom Rand des Rings saugt er alles an, dann schnappt er zu. Schleichen hält dagegen. */
const devour = art("devour", 104, {
  start(boss, target, run) {
    const c = center(boss), d = toward(c, target.location, { x: 1, y: 0, z: 0 });
    run.at = { x: c.x + d.x * (OUT + 5), y: c.y + 3, z: c.z + d.z * (OUT + 5) };
  },
  tick(boss, target, i, run) {
    const { dimension } = boss, c = center(boss);
    if (i < 80) perch(boss, run, run.at, i, 26, { ...c, y: c.y + 1.5 });
    if (i < 26) return void maw(boss, 0.4);
    if (i < 80) {
      maw(boss, 1);
      const m = mouth(boss), d = headingOf(boss);
      if (i === 28) {
        boss.say("inhale", 4, 1);
        // hier schnappt er zu (vielleicht dreht er sich gerade noch: Es zählt, wo sein Rachen steht, wenn er zur Mitte blickt)
        const s = toward(run.at, c, { x: 1, y: 0, z: 0 });
        fx.circle(dimension, boss.ground({ x: run.at.x + s.x * 4.4, y: run.at.y, z: run.at.z + s.z * 4.4 }, 2, 12), 6, 52, { color: GLOW });
      }
      if (i % 5 === 0) {
        for (const k of [6, 13]) fx.burst(dimension, "cloud", { x: m.x + d.x * k, y: m.y + d.y * k, z: m.z + d.z * k }, { n: 14, radius: k * 0.5, speed: -k * 0.9, drag: 0, ticks: 10, size: 0.45, color: 0xe8c8b0 });
        fx.spray(dimension, "cloud", { x: m.x + d.x * 22, y: m.y + d.y * 22, z: m.z + d.z * 22 }, { x: -d.x, y: -d.y, z: -d.z }, { n: 16, speed: 24, spread: 5, size: 0.5, ticks: 16 });
      }
      for (const e of near(boss, OUT + 10)) {
        const p = middle(e), x = m.x - p.x, y = m.y - p.y, z = m.z - p.z, l = Math.hypot(x, y, z);
        if (l > 28 || l < 0.5) continue;
        const f = (e.isSneaking ? 0.035 : 0.095) * (wrath(boss) ? 1.2 : 1) * (1 - l / 34) * 1.7 / l;
        boss.fling(e, { x: x * f, y: y * f * 0.5, z: z * f });
      }
      return;
    }
    if (i === 80) {
      const m = mouth(boss);
      maw(boss, 0);
      boss.say("snap", 4, 1);
      boss.shake(40, 0.45, 10);
      fx.blast(dimension, m);
      for (const e of near(boss, OUT + 12)) {
        if (dist(middle(e), m) > 6) continue;
        const d = unit({ x: e.location.x - m.x, y: 0, z: e.location.z - m.z });
        boss.hit([e], { damage: wrath(boss) ? 26 : 22, afflict: v => give(v, "darkness", 80, 0) && give(v, "blindness", 30, 0) });
        boss.fling(e, { x: d.x * 1.2, y: 0.5, z: d.z * 1.2 });
      }
      return;
    }
    leave(boss, 8);
  },
});

/** Weltenspucke: Brocken verschlungener Welten – Glut setzt in Brand, Frost lähmt, End lässt schweben, Schatten blendet. */
const WORLDS = [
  { color: 0xff6a1a, trail: "flame", pitch: 0.9, act: e => AFFLICT.burn(e, 5) }, { color: 0x9adcff, trail: "frost", pitch: 1.25, act: e => (freeze(e, 20), give(e, "slowness", 80, 2)) },
  { color: 0xc08cff, trail: "void", pitch: 1.1, act: e => give(e, "levitation", 40, 1) }, { color: 0x5ae0e8, trail: "shadow", pitch: 0.9, act: e => give(e, "blindness", 80, 0) },
];
const spit = art("spit", 62, {
  weight: 2,
  tick(boss, target, i) {
    const c = center(boss), m = middle(target), d = toward(c, m, { x: 1, y: 0, z: 0 }), n = wrath(boss) ? 5 : 4, k = (i - 20) / 8;
    if (i < 18) go(boss, { x: c.x + d.x * (OUT + 6), y: c.y + 12, z: c.z + d.z * (OUT + 6) }, 1.4, 9);
    else face(boss, m, 12);
    maw(boss, i >= 16 && k < n ? 0.85 : 0.25);
    if (k < 0 || !Number.isInteger(k) || k >= n) return;
    const world = (k + randInt(0, 1)) % 4, { color, trail, pitch, act } = WORLDS[world], from = mouth(boss), v = target.getVelocity();
    const to = { x: m.x + v.x * 10 - from.x, y: m.y - from.y, z: m.z + v.z * 10 - from.z }, l = Math.hypot(to.x, to.y, to.z), damage = wrath(boss) ? 11 : 9;
    boss.say("spit", 3, rand(0.9, 1.1));
    dart(boss, "weltenbrocken", from, { x: to.x / l * 1.5, y: to.y / l * 1.5 + l * 0.0115, z: to.z / l * 1.5 }, 1.5, {
      falls: 0.03, size: 0.7, life: 120, look: world, hurts: false, spark: trail, color,
      land(p, at) {
        fx.blast(p.dimension, { ...at, y: at.y + 0.3 });
        fx.burst(p.dimension, "dust", { ...at, y: at.y + 0.3 }, { n: 30, radius: 0.8, speed: 5, size: 0.4, color });
        fx.wave(p.dimension, { ...at, y: at.y + 0.1 }, 0.5, 3, 7, { color, sprite: trail });
        boss.sound(`${VOICE}.chunk`, 2.5, pitch, at);
        for (const e of boss.foes.all()) {
          const far = dist(middle(e), at);
          if (far < 3.4) boss.hit([e], { damage: damage * (1 - far / 6.8), afflict: act });
        }
      },
    });
  },
});

/** Leibhieb: Eine glühende Bahn zeigt, wo sein Leib gleich über den Ring fegt. */
const RUN = 46;
const sweep = art("sweep", 118, {
  start(boss, target, run) {
    const c = center(boss), l = target.location, d = toward(c, l, { x: 0, y: 0, z: 1 }), off = clamp(flat(l, c), -20, 20), h = headOf(boss);
    let s = { x: -d.z, z: d.x };
    const mid = { x: c.x + d.x * off, z: c.z + d.z * off };
    if ((h.x - mid.x) * s.x + (h.z - mid.z) * s.z > 0) s = { x: -s.x, z: -s.z };      // von der Seite, auf der er gerade ist
    run.at = { x: mid.x, y: c.y + 2.2, z: mid.z };
    run.dir = { x: s.x, y: 0, z: s.z };
    run.hit = new Set();
  },
  tick(boss, target, i, run) {
    const { at, dir } = run, { dimension } = boss, h = headOf(boss), on = (s, up = 0) => ({ x: at.x + dir.x * s, y: at.y + up, z: at.z + dir.z * s });
    const along = (h.x - at.x) * dir.x + (h.z - at.z) * dir.z, far = OUT + 8;
    maw(boss, i < RUN ? 0.3 : 0.7);
    if (i === 20) roar(boss, 1);
    if (i < RUN && i % 6 === 0) for (const side of [-2, 0, 2]) {
      const s = { x: -dir.z * side, z: dir.x * side }, a = on(-far), b = on(far), y = center(boss).y + 0.2;
      fx.line(dimension, side ? "glow" : "flame", { x: a.x + s.x, y, z: a.z + s.z }, { x: b.x + s.x, y, z: b.z + s.z }, { n: side ? 40 : 60, ticks: 9, size: side ? 0.22 : 0.4, spread: 0.3, up: 0.3, color: side ? GLOW : undefined });
    }
    if (i < RUN && !run.ready) {                          // weit draußen Anlauf nehmen
      run.ready = go(boss, on(-far - 10, 5), 1.9, 13, true) < 6;
      return;
    }
    if (along < far && i < 104) {
      if (i < RUN && along > -far - 4) face(boss, on(0), 14);
      else go(boss, on(Math.max(along + 9, -far + 4)), 1.75, 13, true);
      if (along > -far && !run.loud) {
        run.loud = true;
        boss.say("sweep", 4, 1);
      }
    } else leave(boss, 10, 1.1);
    if (i < RUN - 8) return;
    for (const e of boss.data.leib.touching(near(boss, OUT + 14, 12), 2.5, 2.8)) {
      if (run.hit.has(e.id)) continue;
      const d = toward(h, e.location);
      boss.hit([e], { damage: wrath(boss) ? 15 : 12, once: run.hit });
      boss.fling(e, { x: d.x * 1.6, y: 0.8, z: d.z * 1.6 });
    }
  },
});

/** Rissatem (unter drei Vierteln): Hoch über dem Schlund fegt ein Strahl aus Glut in Kreisen über den Ring, mal enger, mal weiter – nicht hinter jemandem her. */
const breath = art("breath", 124, {
  weight: boss => (boss.share < 0.75 ? 2 : 0),
  start(boss, target, run) {
    run.angle = Math.atan2(target.location.z - center(boss).z, target.location.x - center(boss).x);
  },
  tick(boss, target, i, run) {
    const c = center(boss), { dimension } = boss;
    if (i < 34) {
      perch(boss, run, { x: c.x - Math.cos(run.angle) * 9, y: c.y + 20, z: c.z - Math.sin(run.angle) * 9 }, i, 28, c);
      maw(boss, clamp((i - 14) / 16, 0.2, 1));
      if (i === 16) boss.say("breath", 5, 1);
      if (i > 18 && i % 3 === 0) fx.burst(dimension, "flame", mouth(boss), { n: 10, radius: 0.7, speed: 1.5, size: 0.6 });
      return;
    }
    if (i < 104) {
      const k = (i - 34) / 70, a = run.angle + k * Math.PI * 2.9, r = 13 + 5 * Math.sin(k * Math.PI * 3), at = { x: c.x + Math.cos(a) * r, y: c.y + 0.1, z: c.z + Math.sin(a) * r };
      face(boss, at, 16);
      maw(boss, 1);
      if (i % 2) return;
      const m = mouth(boss);
      fx.line(dimension, "glow", m, at, { n: 46, size: 1.1, ticks: 4, spread: 0.12, color: 0xff6a20 });
      fx.line(dimension, "flame", m, at, { n: 40, size: 0.8, ticks: 6, spread: 0.45 });
      if (i % 4) return;
      boss.hit(near(boss, OUT + 8).filter(e => segmentDistance(middle(e), m, at) < 1.9), { damage: wrath(boss) ? 8 : 7, afflict: e => AFFLICT.burn(e, 3) });
      fx.burst(dimension, "flame", { ...at, y: at.y + 0.3 }, { n: 12, radius: 0.8, speed: 4, lift: 3, size: 0.5 });
      fx.flat(dimension, "glow", at, 2.2, 1.2, 14, { color: GLOW });
      return;
    }
    leave(boss);
  },
});

/** Schwerkraftsturz (unter 70 von hundert): Alle schweben empor – Schleichen hält am Boden –, dann kehrt die Schwere mit aller Wucht zurück. */
const gravity = art("gravity", 100, {
  cooldown: 600, weight: boss => (boss.share < 0.7 ? 1 : 0),
  tick(boss, target, i, run) {
    const c = center(boss), { dimension } = boss;
    if (i < 66) perch(boss, run, { ...c, y: c.y + 26 }, i, 24, c);
    else leave(boss, 14);
    maw(boss, i > 12 && i < 66 ? 0.8 : 0.2);
    if (i === 12) {
      boss.say("gravity", 5, 1);
      roar(boss, 0.6);
    }
    if (i > 16 && i < 66) {
      for (const e of near(boss, OUT + 6)) {
        if (e.isSneaking) continue;
        const v = e.getVelocity();
        drag(e, { x: v.x * 0.95, y: Math.min(0.36, Math.max(0, v.y) + 0.18), z: v.z * 0.95 });
        if (i % 8 === 0) fx.ring(dimension, "void", e.location, 0.7, { n: 7, up: 2.4, ticks: 9, size: 0.22, color: 0xff7aa0 });
      }
      if (i % 8 === 0) fx.disc(dimension, "void", { ...c, y: c.y + 0.2 }, OUT * 0.9, { n: 60, up: 2.6, ticks: 18, size: 0.3, color: 0xff7aa0 });
    }
    if (i !== 66) return;
    boss.say("roar", 5, 0.7);
    boss.shake(50, 0.4, 14);
    for (const e of near(boss, OUT + 6)) if (e.location.y > c.y + 1.2) boss.fling(e, { x: 0, y: -1.6 - e.getVelocity().y, z: 0 });
  },
});

/** Ruf der Welten (bei zwei und einem Drittel): Risse reißen auf, Zerrlinge und Rissjäger springen hervor. */
const call = art("call", 64, {
  weight: 0,
  tick(boss, target, i, run) {
    const c = center(boss), k = (i - 20) / 9;
    perch(boss, run, { ...c, y: c.y + 22 }, i, 20, target.location);
    maw(boss, i > 10 && i < 50 ? 0.9 : 0.2);
    if (i === 10) {
      boss.say("call", 5, 1);
      roar(boss, 0.8);
    }
    if (k < 0 || !Number.isInteger(k) || k >= (wrath(boss) ? 4 : 3) || boss.minionCount() >= 7) return;
    const a = rand(0, Math.PI * 2), r = rand(IN + 3, OUT - 4), at = boss.ground({ x: c.x + Math.cos(a) * r, y: c.y + 1, z: c.z + Math.sin(a) * r }, 2, 8);
    fx.column(boss.dimension, "void", at, 0.8, 3, { n: 40, up: 3, ticks: 20, color: 0xff5a8a });
    fx.flat(boss.dimension, "cracks", at, 0.4, 2, 26, { color: GLOW });
    boss.sound(`${VOICE}.rift`, 2, 1, at);
    boss.summon(k % 3 === 0 ? "kingdomsatwar:distortling" : "kingdomsatwar:rift_hound", at, e => void (e.target = target));
  },
});

/** Zorn (einmal, bei halber Kraft): Der Ring bricht – sein äußerer Rand stürzt ins Nichts. */
const rage = art("wrath", 70, {
  weight: 0,
  tick(boss, target, i, run) {
    const c = center(boss);
    perch(boss, run, { ...c, y: c.y + 30 }, i, 16, c);
    maw(boss, i > 14 && i < 54 ? 1 : 0.3);
    if (i === 16) {
      (boss.data.keep ??= {}).wrath = 1;
      boss.dirty = true;
      roar(boss, 2);
      boss.shake(120, 0.7, 40);
      boss.announce("§c", t("message.kingdomsatwar.world_eater.wrath"));
      emit("sky_mood", { dimension: boss.dimension, flare: 1 });         // alle Risse am Himmel flammen auf
      for (const e of near(boss, 90)) give(e, "darkness", 50, 0);
    }
    if (i < 22 || i >= 52 || i % 2) return;
    for (let k = 0; k < 3; k++) crumble(boss, rand(0, Math.PI * 2), OUT + rand(-3, 0.5));
  },
});
/** Ein Stück vom Rand bricht weg (nur in seiner Kampfwelt – sie vergeht danach). */
function crumble(boss, angle, r) {
  const c = center(boss), { dimension } = boss, at = { x: Math.floor(c.x + Math.cos(angle) * r), y: Math.floor(c.y) - 1, z: Math.floor(c.z + Math.sin(angle) * r) };
  if (dimension.id === HOME) {
    for (let y = 1; y >= -2; y--) {
      const block = dimension.getBlock({ ...at, y: at.y + y });
      if (block && !block.isAir && !/seal|bedrock|barrier/.test(block.typeId)) block.setType("minecraft:air");
    }
  }
  const p = { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 }, v = { x: Math.cos(angle) * 0.12, y: 0.1, z: Math.sin(angle) * 0.12 };
  fx.burst(dimension, "dust", p, { n: 18, radius: 0.8, speed: 3, size: 0.5, color: 0x5a4a4e });
  if (Math.random() < 0.34) prop(boss, "weltenbrocken", p, { kind: "brocken", life: 40, tick: q => { v.y -= 0.05; q.fly(v); } })?.look(randInt(0, 3));
}

/** Er umkreist den Ring; nach drei Runden taucht er unter ihm hindurch und durch den Schlund wieder empor. */
function circle(boss) {
  const { data } = boss, c = center(boss);
  maw(boss, 0.12);
  if (data.dive !== undefined) {
    const goal = { ...c, y: c.y + (data.dive ? 26 : -26) };
    if (go(boss, goal, 1.05, 7.5) < 5 && ++data.dive > 1) {
      data.dive = undefined;
      data.orbit = bearing(boss);
    }
    return;
  }
  data.way ??= 1;
  data.orbit = (data.orbit ?? bearing(boss)) + data.way * 0.95 / ORBIT;
  data.turns = (data.turns ?? 0) + 0.95 / ORBIT;
  go(boss, orbit(boss, data.orbit + data.way * 0.4, 6 + 8 * Math.sin(data.orbit * 2 + Math.floor(data.turns / 6.28))), 0.95, 7);
  if (data.turns < 19 || !boss.target) return;
  data.turns = 0;
  data.dive = 0;
}

function grow(boss) {
  const limbs = [];
  for (let i = 0; i < LIMBS; i++) limbs.push({ name: "weltenglied", back: 5.4 + i * 3.9, tall: 4.4, look: (i * 7 + 1) % 4, share: 0.55, lead: limbs[i - 1] });
  limbs.push({ name: "weltenschwanz", back: 5.4 + (LIMBS - 1) * 3.9 + 4.2, tall: 3.4, share: 0.8, lead: limbs[LIMBS - 1] });
  boss.data.leib?.remove();
  boss.data.leib = new Body(boss, { up: 2.25, limbs });
}

defineBoss("kingdomsatwar:world_eater", {
  name: "boss.kingdomsatwar.world_eater", bar: "world_eater", music: "beast", element: "void", color: 0xff5a3a, voice: VOICE,
  berth: 0, reach: 70, tall: 50, phases: [0.66, 0.5, 0.33], pause: boss => (wrath(boss) ? [24, 44] : [40, 70]), chain: false, patience: 600, xp: 500, ...STEADY,
  attacks: [bite, spit, devour, sweep, breath, gravity, call, rage],
  move(boss) {
    boss.setMode("air");
    circle(boss);
  },
  onPhase(boss, phase) {
    const name = phase === 3 ? "wrath" : "call";
    if (!did(boss, `phase${phase}`)) once(boss, `phase${phase}`, () => boss.after(2, () => boss.force(name)));
  },
  fury: { element: "void", attacks: ["pull", "waves"], voice: "roar" }, sky: SKY.maw,
  guard: (boss, hit) => hit.amount * (!hit.handed && boss.data.maw > 0.6 ? 1.5 : 1),      // der offene Rachen (nicht, was die Glieder weiterreichen)
  linger: circle,
  /** Er taucht weit unter den Ring. Verliert er ihn ganz (core/home.js), bricht er wieder durch den Schlund empor. */
  deep: 60,
  comeBack(boss) {
    const c = center(boss);
    boss.setMode("air");
    boss.place({ x: c.x, y: Math.max(boss.dimension.heightRange.min + 4, c.y - 30), z: c.z });
    boss.data.heading = { x: 0, y: 1, z: 0 };
    boss.data.leib?.reset();
    boss.data.dive = 1;
    roar(boss, 1.2, 0.9);
  },
  onLoad(boss) {
    boss.data.maw = undefined;
    grow(boss);
  },
  onReset(boss) {
    boss.data.keep = undefined;
  },
  tick(boss) {
    const { leib } = boss.data;
    if (!leib || boss.state === "sleep") return;
    align(boss);
    leib.follow();
    if (boss.age % 6) return;
    const part = leib.parts[randInt(0, Math.max(0, leib.parts.length - 1))];
    if (part) fx.burst(boss.dimension, "flame", { x: part.at.x + rand(-1.5, 1.5), y: part.at.y + rand(-1.5, 1.5), z: part.at.z + rand(-1.5, 1.5) }, { n: 3, radius: 0.4, speed: 0.6, lift: -1, size: 0.35 });
    if (boss.data.maw > 0.3) fx.burst(boss.dimension, "flame", mouth(boss), { n: 3, radius: 0.6, speed: 0.4, size: 0.4 });
  },
  lootAt(boss) {                                          // die Beute liegt im Norden auf dem Ring
    const c = center(boss), at = { x: c.x, y: c.y + 1, z: c.z - (IN + OUT) / 2 };
    return onGround(boss.dimension, at, 3, 12, c.y + 0.5);
  },

  // Der Abgrund grollt, die sieben Kronensplitter zerspringen nacheinander – dann bricht er durch den Schlund empor und brüllt
  scene: false,                                             // (er kommt aus dem Abgrund, mal hier, mal dort)
  awaken: {
    ticks: 160,
    start(boss) {
      const c = center(boss);
      boss.setMode("air");
      boss.place({ x: c.x, y: Math.max(boss.dimension.heightRange.min + 4, c.y - 36), z: c.z });
      boss.data.heading = { x: 0, y: 1, z: 0 };
      grow(boss);
      boss.sound(`${VOICE}.awaken`, 6, 1, c);
    },
    tick(boss, i) {
      const c = center(boss), { dimension } = boss, k = (i - 10) / 12;
      if (k >= 0 && k < 7 && Number.isInteger(k)) {
        const at = shardAt(c, k), p = { x: at.x + 0.5, y: at.y + 0.8, z: at.z + 0.5 }, block = dimension.getBlock(at);
        if (block?.typeId === "kingdomsatwar:seal_shard") block.setType("minecraft:air");
        fx.burst(dimension, "star", p, { n: 36, radius: 0.5, speed: 6, color: 0xb98cff, ticks: 20 });
        boss.sound(`${VOICE}.shatter`, 3, 0.8 + k * 0.06, p);
        fx.shake(dimension, c, 90, 0.25 + k * 0.04, 10);
      }
      // Lichtketten von den noch heilen Splittern zum Siegelstern
      if (i < 84 && i % 8 === 0) for (let s = Math.max(0, Math.ceil(k)); s < 7; s++) {
        const at = shardAt(c, s);
        fx.line(dimension, "glow", { x: at.x + 0.5, y: at.y + 1, z: at.z + 0.5 }, { x: c.x, y: c.y + 16, z: c.z }, { n: 26, size: 0.2, ticks: 10, spread: 0.03, color: 0xb98cff });
      }
      if (i < 84) {
        boss.vel = { x: 0, y: 0, z: 0 };
        if (i % 5 === 0) fx.column(dimension, "flame", { ...c, y: c.y - 6 }, IN * 0.6, 4, { n: 34, up: 5, ticks: 22, size: 0.6 });
        return;
      }
      maw(boss, i > 120 ? 1 : 0.4);
      const rising = i < 138;
      go(boss, rising ? { ...c, y: c.y + 30 } : orbit(boss, 0, 10), rising ? 1.3 : 1, 9);
      const h = headOf(boss);
      if (Math.abs(h.y - c.y) < 5) {
        fx.burst(dimension, "dust", { ...h, y: c.y }, { n: 40, radius: 4, speed: 7, lift: 4, size: 0.7, color: 0x5a4a4e });
        fx.burst(dimension, "flame", { ...h, y: c.y }, { n: 30, radius: 3, speed: 6, lift: 5, size: 0.6 });
      }
      if (i === 126) roar(boss, 2);
      if (i === 159) boss.data.orbit = bearing(boss);
    },
  },
  goHome(boss) {
    circle(boss);
    if (boss.stateTicks > 100) boss.setState("slumber");
  },
  // Er sinkt zurück in den Schlund
  slumber: {
    ticks: 90, vanish: true,
    tick(boss) {
      const c = center(boss), h = headOf(boss), over = flat(h, c) < 6;
      go(boss, over || h.y < c.y ? { ...c, y: c.y - 40 } : { ...c, y: c.y + 12 }, 1.6, 12);
    },
  },
  onFall(boss) {
    boss.setMode("air");
    clearProps(boss, "brocken");
    clearProps(boss, "weltenbrocken");
    roar(boss, 1, 0.8);
  },
  // Er windet sich, Glied um Glied zerbirst vom Schwanz zum Kopf, dann zerspringt der Kopf
  death: {
    ticks: 170,
    tick(boss, i) {
      const h = headOf(boss), d = headingOf(boss), { dimension } = boss;
      steer(boss, { x: h.x + d.x * 0.5 + Math.sin(i * 0.4) * 0.6, y: h.y + d.y * 0.5 - 0.25, z: h.z + d.z * 0.5 + Math.cos(i * 0.4) * 0.6 }, 0.12, 12);
      maw(boss, 0.5 + 0.5 * Math.sin(i * 0.5));
      if (i === 1) {
        boss.say("death", 6, 1);
        boss.dismiss();
        boss.shake(120, 0.6, 60);
      }
      if (i >= 10 && (i - 10) % 9 === 0) boss.data.leib.burst((at, limb) => {
        const color = [0x6aa84f, 0x8a2a2a, 0xe0dca0, 0xa0d0f0][limb.look ?? 0];
        fx.blast(dimension, at, true);
        fx.burst(dimension, "dust", at, { n: 50, radius: 1.6, speed: 8, size: 0.7, color, ticks: 26 });
        fx.burst(dimension, "dust", at, { n: 40, radius: 1.6, speed: 6, size: 0.8, color: 0x4a3e42, ticks: 26 });
        fx.burst(dimension, "flame", at, { n: 20, radius: 1.2, speed: 5, size: 0.5 });
        boss.sound(`${VOICE}.crumble`, 4, rand(0.9, 1.1), at);
      });
      if (i !== 158) return;
      boss.shake(120, 0.8, 30);
      fx.blast(dimension, h, true);
      fx.burst(dimension, "star", h, { n: 90, radius: 3, speed: 14, ticks: 30, size: 0.45 });
      fx.burst(dimension, "flame", h, { n: 80, radius: 2.4, speed: 10, ticks: 26, size: 0.7 });
    },
  },
});
