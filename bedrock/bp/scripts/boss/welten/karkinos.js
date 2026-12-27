// Karkinos, der Riffkoloss: eine Krabbe, groß wie ein Haus, mit der Kuppel des versunkenen Tempels auf dem Rücken und dem Gezeiten-Speer darin. Er schläft
// im Sand der Lagune des Versunkenen Atolls. Der erste Boss der Mod – mit Zahlen und Zeiten der Java-Mod (ReefColossusEntity).
import { ItemStack } from "@minecraft/server";
import { attack, defineBoss, fx, give, grab, leave, middle, phased, when } from "../core/index.js";
import { t } from "../../core/text.js";
import { flat, rand } from "../../core/vec.js";
import { crash, did, once, places, rouse, SKY, STEADY } from "./common.js";

/** So weit reicht die Lagune, so tief steckt er vergraben. */
const LAGOON = 24, BURIED = 5.3;
const AQUA = 0x5ae8f0;
const smooth = x => x * x * (3 - 2 * x);
const tide = boss => did(boss, "tide");

/** Aufgewühlter Sand. */
const sand = (boss, at, radius, n = 14) => fx.burst(boss.dimension, "dust", { x: at.x, y: at.y + 0.3, z: at.z }, { n, radius, speed: 2.4, lift: 2, size: 0.4, ticks: 18, color: 0xe8d8a8 });
const splash = (boss, at, radius, n = 20) => fx.burst(boss.dimension, "water", { x: at.x, y: at.y + 0.4, z: at.z }, { n, radius, speed: 4, lift: 4, size: 0.35, ticks: 20 });
/** Der Einschlag seiner Scheren: alles bebt, Wasser und Sand spritzen. */
const slam = (boss, at, radius, damage, away, up) => {
  crash(boss, at, radius, damage, { away, up, dust: "water", color: 0x9ae8ff, sound: ["kingdomsatwar:entity.reef_colossus.slam", 3, 0.8] });
  sand(boss, at, radius * 0.5, 26);
};

/** Im Gezeitenzorn schickt jeder Scherenschlag eine Brandungswelle über die Lagune: darüber springen. */
export function surf(boss, at) {
  const hit = new Set(), ticks = 24;
  fx.wave(boss.dimension, at, 2.4, 13, ticks, { color: 0x7ae8ff, sprite: "water" });
  boss.during(ticks + fx.DELAY, i => {
    const r = 2 + (i + 1 - fx.DELAY) * 0.45;               // (sie trifft, wenn man sie bei sich sieht)
    if (r > 2) for (const e of boss.around(at, 14, 1.5)) {
      if (Math.abs(flat(e.location, at) - r) > 0.8 || !e.isOnGround) continue;
      boss.hit([e], { damage: 4.8, push: [0.9, 0.35], from: at, once: hit });
    }
  });
}

/** Seitwärts trippeln wie eine Krabbe, das Ziel immer vor sich. */
function scuttle(boss, target) {
  const d = flat(target.location, boss.pos);
  if (d > 6) return void boss.chase(target, { stopAt: 5, speed: 0.17 });
  const { data } = boss;
  if ((data.side ??= 0) === 0 || boss.age > data.turnAt) {
    data.side = Math.random() < 0.5 ? 1 : -1;
    data.turnAt = boss.age + 40 + Math.random() * 40;
  }
  boss.turnTo(target.location, 8);
  const f = boss.forward, away = d < 3.6 ? 0.06 : 0;
  const next = { x: boss.pos.x + f.z * data.side * 3, z: boss.pos.z - f.x * data.side * 3 };
  if (flat(next, boss.arena) > LAGOON - 3) data.side = -data.side;
  boss.vel = { x: f.z * data.side * 0.1 - f.x * away, y: 0, z: -f.x * data.side * 0.1 - f.z * away };
}

// ------------------------------------------------------------------------------------------------------------ Seine Künste
/** Scherenschlag: Die Brecherschere steigt, ein Ring warnt, sie schmettert herab – danach steckt sie kurz fest (dann trifft man ihn härter). */
const claw = attack({
  name: "slam", clip: "slam", ticks: 46, cooldown: 20, again: false, holds: false, steady: true, weight: when(4, { far: 9 }),
  start(boss, target, run) {
    run.at = boss.ground(target.location, 2, 8);
    fx.circle(boss.dimension, run.at, 3.5, 20, { color: AQUA, sprite: "water" });
  },
  tick(boss, target, i, { at }) {
    if (i < 14 && flat(boss.pos, at) > 5.4) boss.chase({ location: at }, { stopAt: 5, speed: 0.24, turnRate: 10 });
    else boss.stop();
    if (i < 26) boss.turnTo(at, 10);
    if (i === 4) boss.say("clack", 2, 0.8);
    if (i === 20) {
      slam(boss, at, 3.5, 12, 0.8, 0.6);
      if (tide(boss)) surf(boss, at);
    }
    if (i === 26) boss.data.stuck = true;
    if (i > 26 && i % 6 === 0) fx.ring(boss.dimension, "star", boss.point(0, 4.6, 0), 1.2, { n: 7, spin: 200, ticks: 10, size: 0.25 });
  },
  stop: boss => void (boss.data.stuck = false),
});

/** Zangengriff: Er stürmt vor, packt zu, kneift zweimal und schleudert die Beute weit fort. */
const pinch = grab({
  name: "grab", clip: "grab", hit: 12, reach: 7.4, angle: 38, spot: [-1.1, 1.1, 4.5], hold: 20, squeeze: 0, damage: 1, throw: [1.1, 0.95], ticks: 44, cooldown: 60, again: false, holds: false,
  sound: ["kingdomsatwar:entity.giant_crab.pinch", 3, 0.5], weight: when(4, { far: 9, angle: 70, otherwise: 1 }),
  tick(boss, target, i, run) {
    if (i >= 4 && i <= 12 && flat(target.location, boss.pos) > 4) boss.walk(0.42);
    else boss.stop();
    if (i === 12 && run.victim) boss.hit([run.victim], { damage: 4 });
    if (i === 32) {
      boss.gesture("fling");
      if (run.thrown) boss.say("clack", 2, 1);
    }
    run.thrown = !!run.victim;
  },
  holding(boss, victim, i) {
    if (i !== 8 && i !== 15) return;
    boss.hit([victim], { damage: 2.8 });
    boss.sound("kingdomsatwar:entity.giant_crab.pinch", 2, 0.7);
  },
});

/** Blasenstrahl: Aus dem Maul schießt Wasser, das seinem Ziel langsam folgt, zurückdrängt und verlangsamt. */
const JET = 13;
const jet = attack({
  name: "jet", clip: "jet", ticks: 76, cooldown: 30, again: false, steady: true, weight: when(4, { far: 18, near: 6, otherwise: 1.5 }),
  tick(boss, target, i) {
    boss.turnTo(target.location, i < 18 ? 8 : 2.4);
    boss.head = boss.yaw;
    const from = boss.point(0, 1.5, 2.6), f = boss.forward, dir = { x: f.x, y: -0.08, z: f.z };
    if (i === 2) boss.say("roar", 2, 1.3);
    if (i < 18) {
      if (i % 3) return;
      fx.burst(boss.dimension, "water", from, { n: 4, radius: 0.5, speed: 0.6 });
      return void fx.beam(boss.dimension, from, { x: from.x + dir.x * JET, y: from.y + dir.y * JET, z: from.z + dir.z * JET }, { wide: 0.07, ticks: 4, color: AQUA });
    }
    if (i === 18 || i === 44) boss.say("jet", 3, i === 18 ? 1 : 0.9);
    if (i >= 66) return;
    fx.spray(boss.dimension, "water", from, dir, { n: 9, speed: 20, spread: 1.6, size: 0.6, ticks: 14, drag: 0.2 });
    if (i % 4 === 0) splash(boss, { x: from.x + dir.x * JET, y: from.y - 1.2, z: from.z + dir.z * JET }, 1, 8);
    if (i % 3) return;
    for (const e of boss.around(boss.pos, JET + 4, 5)) {
      const m = middle(e), x = m.x - from.x, y = m.y - from.y, z = m.z - from.z, along = x * dir.x + y * dir.y + z * dir.z;
      if (along < 0 || along > JET || Math.hypot(x - dir.x * along, y - dir.y * along, z - dir.z * along) > 1.3 + along * 0.06) continue;
      boss.hit([e], { damage: 2.4, afflict: v => (v.extinguishFire(false), give(v, "slowness", 40, 0)) });
      boss.fling(e, { x: dir.x * 0.55, y: 0.12, z: dir.z * 0.55 });
    }
  },
});

/** Eingraben: Er versinkt im Sand (dort trifft ihn nichts), wühlt sich unter sein Ziel – der Boden bebt – und bricht hervor. */
const burrow = attack({
  name: "burrow", clip: "burrow", ticks: 104, cooldown: 120, again: false, holds: false, steady: true, weight: when(1.4, { near: 5 }),
  start(boss) {
    boss.say("burrow", 3, 1);
    boss.setMode("ghost");
    boss.data.sink = 0;
  },
  tick(boss, target, i, run) {
    const { data, pos } = boss;
    const floor = at => boss.ground({ x: at.x, y: pos.y + BURIED * data.sink + 1, z: at.z }, 3, 10).y;
    const slide = (x, z) => boss.glide({ x, y: floor({ x, z }) - BURIED * data.sink, z });
    if (i <= 20) {
      const y = pos.y + BURIED * data.sink;
      data.sink = i / 20;
      boss.glide({ x: pos.x, y: y - BURIED * data.sink, z: pos.z });
      if (i % 2 === 0) sand(boss, { ...pos, y }, 2.4, 10);
      return;
    }
    const up = { x: pos.x, y: floor(pos), z: pos.z };
    if (i < 70) {
      const goal = boss.inside(target.location, LAGOON - 3), d = flat(goal, pos), f = d < 0.3 ? 0 : Math.min(0.34, d) / d;
      slide(pos.x + (goal.x - pos.x) * f, pos.z + (goal.z - pos.z) * f);
      if (i % 2 === 0) sand(boss, up, 1.1, 8);
      if (i % 10 === 0) boss.sound("kingdomsatwar:entity.reef_colossus.burrow", 1.6, 0.7, up);
      return;
    }
    if (i === 70) {
      run.at = boss.ground(boss.inside(target.location, LAGOON - 2), 3, 8);
      fx.circle(boss.dimension, run.at, 3.4, 16, { color: AQUA, sprite: "dust" });
      fx.shake(boss.dimension, run.at, 24, 0.3, 16);
    }
    if (i < 86) {
      slide(pos.x + (run.at.x - pos.x) * 0.35, pos.z + (run.at.z - pos.z) * 0.35);
      if (i % 2 === 0) sand(boss, run.at, 2.6, 14);
      return;
    }
    if (i === 86) {
      boss.gesture("erupt");
      boss.say("erupt", 4, 0.9);
      slam(boss, run.at, 3.4, 13.6, 0.6, 1.2);
      sand(boss, run.at, 3, 60);
    }
    data.sink = Math.max(0, 1 - (i - 85) / 6);
    boss.glide({ x: run.at.x, y: run.at.y - BURIED * data.sink, z: run.at.z });
    if (i === 92) boss.setMode("ground");
  },
  stop(boss) {
    if (boss.mode === "ghost") {
      const { pos, data } = boss, y = boss.ground({ x: pos.x, y: pos.y + BURIED * data.sink + 1, z: pos.z }, 3, 10).y;
      boss.setMode("ground");
      boss.place({ x: pos.x, y, z: pos.z });
    }
    boss.data.sink = 0;
  },
});

/** Panzerwirbel: Zurückgezogen in seine Kuppel rollt er dreimal quer über den Platz – Pfeile prallen ab; danach ist er benommen. */
const FIRST = 14, CHARGE = 30;
const roll = attack({
  name: "roll", clip: "roll", ticks: FIRST + 3 * CHARGE + 26, cooldown: 160, again: false, holds: false, steady: true, weight: (boss, target, d) => (boss.share < 0.85 && d > 3 ? 1.6 : 0),
  tick(boss, target, i, run) {
    if (i < FIRST) return boss.stop();
    const k = Math.floor((i - FIRST) / CHARGE), c = (i - FIRST) % CHARGE;
    if (k >= 3) {
      boss.stop();
      if (boss.data.rolling) {
        boss.data.rolling = false;
        boss.data.stuck = true;
        boss.say("hurt", 2, 0.75);
      }
      if (i % 6 === 0) fx.ring(boss.dimension, "star", boss.point(0, 4.6, 0), 1.4, { n: 9, spin: 260, ticks: 10, size: 0.28 });
      return;
    }
    boss.data.rolling = true;
    if (c === 0) {
      const d = { x: target.location.x - boss.pos.x, z: target.location.z - boss.pos.z }, l = Math.hypot(d.x, d.z) || 1;
      run.dir = { x: d.x / l, z: d.z / l };
      run.hit = new Set();
      run.bounced = false;
      boss.say("roll", 3, 1);
      // die Bahn leuchtet auf, ehe er schnell wird
      const g = boss.ground(boss.pos), wide = boss.body.width * 0.5 + 0.9;
      fx.lane(boss.dimension, { x: g.x + run.dir.x * wide, y: g.y, z: g.z + run.dir.z * wide }, { x: g.x + run.dir.x * 16, y: g.y, z: g.z + run.dir.z * 16 }, wide, 18, { color: AQUA });
    }
    boss.yaw += 38;
    const { dir } = run;
    if (c >= 24 || run.bounced) return void (boss.vel = { x: boss.vel.x * 0.6, y: 0, z: boss.vel.z * 0.6 });
    const speed = Math.min(0.66, 0.2 + c * 0.06), last = run.last;
    run.last = boss.pos;
    boss.vel = { x: dir.x * speed, y: 0, z: dir.z * speed };
    if (i % 2 === 0) sand(boss, boss.pos, 1.8, 8);
    if (c > 4 && last && (flat(last, boss.pos) < speed * 0.3 || flat(boss.pos, boss.arena) > LAGOON - 2)) {
      boss.say("slam", 2, 1.2);
      boss.shake(20, 0.25, 8);
      boss.vel = { x: -dir.x * 0.3, y: 0, z: -dir.z * 0.3 };
      run.bounced = true;                                     // abgeprallt: gleich nimmt er neuen Anlauf
    }
    for (const e of boss.around(boss.pos, boss.body.width * 0.5 + 0.9, 3.5)) boss.hit([e], { damage: 9.6, push: [1.4, 0.5], once: run.hit });
  },
  stop: boss => Object.assign(boss.data, { rolling: false, stuck: false }),
});

/** Ruf der Brut: Er klappert mit beiden Scheren, und Riesenkrabben brechen aus dem Sand (bei zwei Dritteln und einem Drittel seiner Kraft). */
const brood = attack({
  name: "summon", clip: "summon", ticks: 46, cooldown: 400, weight: 0, steady: true,
  tick(boss, target, i) {
    if (i === 6 || i === 16) boss.say("clack", 3, 0.7);
    if (i !== 24) return;
    boss.say("erupt", 2, 1.4);
    for (const at of places(boss, did(boss, "brood2") ? 4 : 3, 5, 9)) {
      sand(boss, at, 0.8, 20);
      const crab = boss.summon("kingdomsatwar:giant_crab", at);
      if (!crab) continue;
      crab.getComponent("minecraft:underwater_movement")?.setCurrentValue(0.2);        // auf dem Grund der Lagune so flink wie an Land
      boss.after(8, () => rouse(crab, target));
    }
  },
});

/** Gezeitenzorn: Er bäumt sich auf, der Speer in seiner Kuppel erwacht. */
const spear = boss => boss.point(1.75, 7, 0.75);
const wrath = attack({
  name: "tide", clip: "tide", ticks: 50, cooldown: 1e6, weight: 0, steady: true,
  tick(boss, target, i) {
    if (i === 4) boss.say("tide", 4, 0.8);
    if (i !== 18) return;
    once(boss, "tide");
    boss.say("roar", 4, 0.8);
    boss.shake(48, 0.6, 30);
    fx.burst(boss.dimension, "glow", spear(boss), { n: 50, radius: 1.2, speed: 3, color: AQUA, ticks: 24 });
    splash(boss, boss.pos, 4, 50);
    boss.announce("§b§l", t("message.kingdomsatwar.reef_colossus.tide"));
    for (const e of boss.around(boss.pos, 6, 4)) boss.hit([e], { damage: 2, push: [1.2, 0.4] });
  },
});

/** Flutlanzen (im Zorn): Blasenringe zeigen, wo gleich Wassersäulen auf seine Feinde herabstürzen. */
const lances = attack({
  name: "lance", clip: "lance", ticks: 60, cooldown: 60, turn: 34, again: false, steady: true, weight: boss => (tide(boss) ? 3 : 0),
  tick(boss, target, i, run) {
    if (i === 6) {
      boss.say("tide", 2.5, 1.2);
      run.at = [target, ...boss.around(boss.arena, LAGOON + 4, 12).filter(e => e.id !== target.id).slice(0, 5)].map(e => boss.ground(e.location, 2, 12));
      for (let k = 0; k < 2; k++) {
        const a = rand(0, Math.PI * 2);
        run.at.push(boss.ground({ x: target.location.x + Math.cos(a) * 3.5, y: target.location.y, z: target.location.z + Math.sin(a) * 3.5 }, 2, 12));
      }
      for (const at of run.at) fx.circle(boss.dimension, at, 2.3, 30, { color: AQUA, sprite: "water" });
    }
    if (i > 24 && i < 36 && i % 3 === 0) for (const at of run.at) fx.column(boss.dimension, "drop", { ...at, y: at.y + 3 }, 0.8, 5, { n: 8, up: -6, ticks: 12 });
    if (i !== 36) return;
    const hit = new Set();
    for (const at of run.at) {
      boss.sound("kingdomsatwar:entity.reef_colossus.lance", 2, rand(0.9, 1.1), at);
      fx.pillar(boss.dimension, at, 1.1, 10, 16, 0x60c8ff);
      splash(boss, at, 1.4, 24);
      boss.hit(boss.around(at, 2.4, 3), { damage: 8.8, push: [0, 0.4], once: hit, afflict: e => give(e, "slowness", 50, 1) });
    }
  },
});

/** Mahlstrom: Er dreht sich immer schneller; ein Strudel zieht alle im weiten Kreis zu ihm – dann bricht eine Wassersäule los. */
const REACH = 14;
const maelstrom = attack({
  name: "maelstrom", clip: "tide", ticks: 76, cooldown: 140, again: false, steady: true, weight: when(1.4, { far: 12 }),
  tick(boss, target, i, run) {
    const c = boss.pos, { dimension } = boss;
    if (i === 2) boss.say("roar", 3, 0.9);
    if (i === 12) {
      boss.say("tide", 3.5, 1.2);
      run.at = boss.ground(c);
      fx.flat(dimension, "circle", run.at, 3, REACH, 52, { color: 0x40b8ff, spin: 140, alpha: 0.8 });
    }
    if (i >= 12 && i < 62) {
      boss.yaw += 6 + 16 * Math.min(1, (i - 12) / 20);
      if ((i - 12) % 24 === 0) boss.say("jet", 2.5, 0.7);
      if (i % 4 === 0) {
        fx.flat(dimension, "swirl", run.at, REACH, 5, 12, { color: 0x7ad8ff, spin: -240, alpha: 0.55 });
        fx.ring(dimension, "water", { ...run.at, y: run.at.y + 0.3 }, REACH * 0.8, { n: 26, grow: -9, spin: 150, ticks: 16, size: 0.4 });
      }
      for (const e of boss.around(c, REACH, 5)) {
        const x = c.x - e.location.x, z = c.z - e.location.z, d = Math.hypot(x, z);
        if (d < 1e-3) continue;
        const ix = x / d, iz = z / d, pull = 0.035 + 0.05 * (1 - d / REACH);
        boss.fling(e, { x: ix * pull - iz * 0.045, y: 0, z: iz * pull + ix * 0.045 });
        if (d < 4.2 && i % 8 === 0) {
          boss.hit([e], { damage: 3.6 });
          boss.fling(e, { x: -iz * 0.6, y: 0.2, z: ix * 0.6 });
        }
      }
    }
    if (i === 48) fx.circle(dimension, run.at, 7.5, 14, { color: AQUA });
    if (i !== 62) return;
    fx.pillar(dimension, run.at, 3.4, 11, 22, 0x60c8ff);
    boss.say("lance", 3.5, 0.7);
    slam(boss, run.at, 7.5, 8, 1.3, 1.1);
  },
});

/** Blasenfalle: Schillernde Blasen schließen bis zu drei Gegner ein – sie schweben empor und verlieren Luft, bis die Blase platzt. */
const BUBBLE = 64;
function trap(boss, e) {
  boss.sound("kingdomsatwar:entity.reef_colossus.jet", 1.5, 2, e.location);
  boss.during(BUBBLE, i => {
    if (!e.isValid || !boss.foes.is(e)) return false;
    if (i % 5 === 0) {
      give(e, "levitation", 8, 1);
      give(e, "slowness", 10, 3);
    }
    if (i % 4 === 0) {
      const m = middle(e);
      for (const [r, y] of [[1.15, 0], [0.85, 0.75], [0.85, -0.75]]) fx.ring(boss.dimension, "glow", { x: m.x, y: m.y + y, z: m.z }, r, { n: 12, spin: 60, ticks: 6, size: 0.16, color: 0x9ae8ff });
    }
    if (i % 16 === 8) boss.hit([e], { damage: 0.96, cause: "drowning" });
    return true;
  }, () => {
    if (!e.isValid) return;
    e.removeEffect("levitation");
    boss.sound("kingdomsatwar:entity.reef_colossus.lance", 1.2, 1.8, e.location);
    splash(boss, middle(e), 0.8, 26);
  });
}
const bubbles = attack({
  name: "bubbles", clip: "jet", ticks: 44, cooldown: 160, turn: 40, turnRate: 10, again: false, steady: true, weight: when(1.4, { near: 4, far: 24 }),
  tick(boss, target, i, run) {
    const m = boss.point(0, 1.5, 2.6);
    if (i === 2) boss.say("roar", 2, 1.5);
    if (i < 14) return void (i % 3 === 0 && fx.burst(boss.dimension, "water", m, { n: 5, radius: 0.5, speed: 0.6 }));
    if (i === 14) {
      boss.say("jet", 2.5, 1.6);
      run.prey = [target, ...boss.around(boss.pos, 22, 10).filter(e => e.id !== target.id && e.typeId === "minecraft:player")].slice(0, 3);
    }
    if (i < 24) {
      for (const e of run.prey) {
        if (!e.isValid) continue;
        const p = middle(e), f = (i - 14) / 10;
        fx.burst(boss.dimension, "glow", { x: m.x + (p.x - m.x) * f, y: m.y + (p.y - m.y) * f, z: m.z + (p.z - m.z) * f }, { n: 7, radius: 0.6, speed: 0.3, size: 0.24, ticks: 7, color: 0x9ae8ff });
      }
    }
    if (i === 24) for (const e of run.prey) if (e.isValid && boss.foes.is(e) && flat(e.location, boss.pos) < 30) trap(boss, e);
  },
});

// ------------------------------------------------------------------------------------------------------------ Der Boss
defineBoss("kingdomsatwar:reef_colossus", {
  name: "boss.kingdomsatwar.reef", title: "boss.kingdomsatwar.reef.title", bar: "reef", music: "beast", element: "water", voice: "kingdomsatwar:entity.reef_colossus",
  reach: LAGOON + 8, tall: 18, keen: true, phases: [0.66, 0.4], pause: phased([34, 52], [28, 46], [22, 40]), patience: 600, xp: 300, ...STEADY, move: scuttle, deep: BURIED + 5,
  attacks: [claw, pinch, jet, burrow, roll, brood, wrath, lances, maelstrom, bubbles],
  onPhase: (boss, phase) => boss.after(2, () => boss.force(phase === 2 ? "summon" : "tide")),
  fury: { element: "water", attacks: ["lines", "sectors"] }, sky: SKY.reef,

  /** In der Kuppel prallen Pfeile ab und Schläge richten wenig aus; festgesteckt oder benommen trifft man ihn härter. Vergraben trifft ihn nichts. */
  guard(boss, hit) {
    if (boss.data.sink > 0.5) return void (hit.cancel = true);
    if (boss.data.rolling) {
      if (!hit.projectile) return hit.amount * 0.25;
      boss.after(1, () => boss.sound("SHIELD_BLOCK", 1.5, 0.8));
      return void (hit.cancel = true);
    }
    return boss.data.stuck ? hit.amount * 1.5 : hit.amount;
  },
  tick(boss) {
    if (boss.fighting && boss.share < 0.33 && !boss.attack && once(boss, "brood2")) boss.force("summon");
    if (tide(boss) && boss.age % 6 === 0 && !boss.data.sink) fx.burst(boss.dimension, "glow", spear(boss), { n: 3, radius: 0.4, speed: 0.6, lift: 1, color: AQUA, size: 0.24 });
  },

  // Er steckt ganz im Sand und bricht hervor; am Ende sein Gebrüll
  awaken: {
    ticks: 80,
    start(boss) {
      boss.setMode("ghost");
      boss.place({ x: boss.home.x, y: boss.home.y - BURIED, z: boss.home.z });
      boss.gesture("awaken");
      boss.say("burrow", 4, 0.8);
    },
    tick(boss, i) {
      const { home } = boss, rise = smooth(Math.min(1, Math.max(0, (i - 14) / 46)));
      boss.glide({ x: home.x, y: home.y - BURIED * (1 - rise), z: home.z });
      if (i % 3 === 0) {
        sand(boss, home, 2.8, 18);
        fx.column(boss.dimension, "water", home, 2.4, 1, { n: 8, up: 3 });
      }
      if (i === 14 || i === 34) {
        boss.say("erupt", 3, 0.8);
        boss.shake(48, 0.4, 20);
      }
      if (i === 62) {
        boss.say("roar", 4, 0.9);
        boss.shake(60, 0.55, 30);
      }
    },
  },
  // Niemand mehr in der Lagune: Er gräbt sich wieder ein
  slumber: {
    ticks: 40, vanish: true,
    tick(boss, i) {
      if (i === 1) {
        boss.setMode("ghost");
        boss.gesture("burrow");
        boss.say("burrow", 3, 0.8);
      }
      boss.vel = { x: 0, y: -BURIED / 30, z: 0 };
      if (i % 2 === 0) sand(boss, boss.home, 3, 20);
    },
  },

  // Im Tod sackt er zusammen; in einem von fünf Kämpfen bricht der Gezeiten-Speer aus der Kuppel, sonst zerspringt er
  onFall: boss => void (boss.data.spear = Math.random() < 0.2),
  death: {
    ticks: 100,
    tick(boss, i) {
      const { dimension, pos } = boss;
      if (i === 1) boss.say("death", 4, 1);
      if (i % 5 === 0) {
        sand(boss, pos, 2.4, 14);
        fx.burst(dimension, "dust", { ...pos, y: pos.y + 3.2 }, { n: 8, radius: 1.6, speed: 2, color: 0x7ad0c0 });
      }
      if (i === 55) {
        const tip = spear(boss);
        fx.burst(dimension, "glow", tip, { n: 60, radius: 1, speed: 4, color: AQUA, ticks: 26 });
        boss.sound("kingdomsatwar:entity.reef_colossus.tide", 3, boss.data.spear ? 1.3 : 0.8, tip);
        if (boss.data.spear) {
          boss.sound("TRIDENT_RETURN", 3, 0.8, tip);
          leave(dimension, new ItemStack("kingdomsatwar:tide_spear"), tip)?.applyImpulse({ x: rand(-0.08, 0.08), y: 0.5, z: rand(-0.08, 0.08) });
        } else {
          boss.sound("AMETHYST_CLUSTER_BREAK", 3, 0.7, tip);
          fx.burst(dimension, "frost", tip, { n: 40, radius: 0.6, speed: 5, ticks: 24 });
        }
      }
      if (i === 96) {
        boss.shake(48, 0.5, 24);
        splash(boss, { ...pos, y: pos.y + 1 }, 3, 80);
        fx.blast(dimension, { ...pos, y: pos.y + 2 }, true);
      }
    },
  },
});
