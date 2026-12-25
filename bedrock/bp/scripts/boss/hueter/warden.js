// Der Stundenwächter: ein Uhrwerk in Rüstung auf dem Zifferblatt des Uhrenturms, tief im Abgrund. Seine Zeiger sind Klingen; er hält die Zeit an (wer ihn
// dann ansieht, erstarrt), hängt ein Pendel über sein Ziel und spult sich zurück, wenn ihn niemand stört. Zahlen und Ablauf wie in Java (HourWardenEntity).
import { actionbar, t as text } from "../../core/text.js";
import { full } from "../../gear/armor.js";
import { attack, clear, fx, groundY, spin, toward, wallAt } from "../core/index.js";
import { SKY } from "../welten/common.js";
import { backOf } from "./arts.js";
import { by, fierce, guardian, pace, ripple, tell } from "./guardian.js";
import { flat, footing, height, hold, ill, isPlayer, middle, places, play, rand, sparks } from "./tools.js";

const AMBER = 0xffb347, GOLD = 0xffc86a;
const say = (kind, volume = 2.5, pitch = 1) => [`kingdomsatwar:entity.hour_warden.${kind}`, volume, pitch];
const DUST = { sprite: "glow", color: AMBER };
const wild = boss => boss.phase > 1;
/** Zeitstopp und Pendel ruhen in Java immer gleich lang, auch im Zorn. */
const rested = (boss, name, ticks) => boss.age - (boss.data[name] ?? -9999) >= ticks;
/** Ein Zifferblatt leuchtet am Boden auf. */
const dial = (boss, at, r0, r1, ticks, more) => fx.flat(boss.dimension, "dial", at, r0, r1, ticks, { color: GOLD, angle: rand(0, 360), ...more });
const amber = (boss, at, n = 30, radius = 0.8) => sparks(boss, DUST, at, { n, radius, speed: 3, size: 0.26, ticks: 20 });

/** Er vergeht in Bernsteinlicht und erscheint anderswo. */
function shift(boss, at) {
  play(boss, say("blink"));
  amber(boss, boss.center, 44, 0.9);
  dial(boss, boss.ground(boss.pos, 2, 4), 1.8, 0.4, 12, { spin: -400 });
  boss.place(at);
  dial(boss, at, 0.4, 2.2, 14, { spin: 400 });
  amber(boss, boss.center, 34, 0.8);
}
/** Ein Glockenschlag rollt als Ring davon – springen. */
const toll = (boss, at, from, damage) => {
  dial(boss, at, from, from + 3.5, 12, { spin: 160 });
  ripple(boss, at, { r0: from, r1: 19, speed: 0.6, damage, push: [0.5, 0.55], band: 0.9, color: AMBER, sprite: "glow", cause: "magic" });
};

/** Der Hieb mit einem Zeiger: ein weiter Bogen vor ihm, wer darin steht, fliegt zur Seite. */
function slash(boss, damage, radius, half, side) {
  play(boss, say("sweep", 2.6, side > 0 ? 1 : 1.2));
  const f = boss.forward, a = Math.atan2(f.z, f.x), w = half * Math.PI / 180, right = { x: -f.z, z: f.x };
  fx.flat(boss.dimension, "slash", { ...boss.pos, y: boss.pos.y + 1.3 }, radius * 0.7, radius, 7, { color: GOLD, angle: -boss.yaw });
  fx.sector(boss.dimension, "glow", { ...boss.pos, y: boss.pos.y + 1.2 }, a - w, a + w, radius * 0.6, radius, { n: 44, color: AMBER, ticks: 10, size: 0.24, grow: 2 });
  for (const e of boss.around(boss.pos, radius + 0.3, 4)) {
    if (flat(e.location, boss.pos) > 0.5 && boss.angleTo(e.location) > half + 10) continue;
    boss.hit([e], { damage });
    boss.fling(e, { x: right.x * side * 0.8 + f.x * 0.5, y: 0.35, z: right.z * side * 0.8 + f.z * 0.5 });
  }
}

/**
 * Ein Zahnrad rollt über das Zifferblatt, prallt an Wänden und am Rand ab und zerspringt nach viereinhalb Sekunden. Das Spiel bewegt es (so gleitet es auf
 * jedem Bildschirm), hier wird es nur gelenkt.
 */
function roll(boss, from, dir, speed, damage) {
  const e = boss.summon("kingdomsatwar:clock_gear", from);
  if (!e) return;
  const { dimension } = boss, v = { x: dir.x * speed, z: dir.z * speed }, hits = new Map();
  let at = { ...from }, ground = from.y, free = 0;
  const heart = () => ({ x: at.x, y: at.y + 0.7, z: at.z });
  const blocked = (x, z) => !clear(dimension, heart(), { x: at.x + x * 2, y: at.y + 0.7, z: at.z + z * 2 });
  const clang = volume => {
    play(boss, say("gear_hit", volume, rand(0.9, 1.2)), at);
    fx.burst(dimension, "spark", heart(), { n: 7, radius: 0.3, speed: 3, size: 0.22, color: GOLD });
    return true;
  };
  boss.during(90, i => {
    if (!e.isValid) return false;
    if (i) at = e.location;
    let turned = !i;
    const c = boss.arena, x = at.x + v.x - c.x, z = at.z + v.z - c.z, d = Math.hypot(x, z), out = d > 0.01 ? (v.x * x + v.z * z) / d : 0;
    if (d > 14.8 && out > 0) {
      v.x -= 2 * out * x / d;
      v.z -= 2 * out * z / d;
      turned = clang(0.6);
    }
    // wie weit der Weg frei ist, sagt ein einziger Strahl; erst kurz vor einer Wand wird jeden Tick nachgesehen
    if ((free -= speed) <= 0) {
      if (blocked(v.x, 0)) [v.x, turned] = [-v.x, clang(0.8)];
      if (blocked(0, v.z)) [v.z, turned] = [-v.z, clang(0.8)];
    }
    if (turned) e.setRotation({ x: 0, y: Math.atan2(-v.x, v.z) * 180 / Math.PI });
    if (turned || (free <= 0 && i % 4 === 0)) free = (wallAt(dimension, heart(), { x: v.x / speed, y: 0, z: v.z / speed }, 14) ?? 14) - speed * 3;
    if (i % 3 === 0) ground = groundY(dimension, { x: at.x + v.x * 2, y: at.y, z: at.z + v.z * 2 }, 1.2, 4);
    if (ground === undefined) return false;
    e.clearVelocity();
    e.applyImpulse({ x: v.x, y: Math.max(-0.6, ground - at.y), z: v.z });
    if (i % 9 === 0) play(boss, say("gears", 0.6, 1.6), at);
    if (i % 6 === 0) fx.burst(dimension, "glow", { x: at.x, y: at.y + 0.3, z: at.z }, { n: 4, radius: 0.3, speed: 0.6, size: 0.16, color: AMBER });
    for (const foe of boss.around(at, 1.1, 1.4)) {
      if (i - (hits.get(foe.id) ?? -99) < 15) continue;
      hits.set(foe.id, i);
      boss.hit([foe], { damage });
      boss.fling(foe, { x: v.x / speed * 0.8, y: 0.35, z: v.z / speed * 0.8 });
      clang(1);
    }
    return true;
  }, () => {
    boss.minions.delete(e.id);
    if (e.isValid) e.remove();
    fx.burst(dimension, "star", heart(), { n: 20, radius: 0.4, speed: 4, color: GOLD, size: 0.3 });
    play(boss, say("gear_hit", 1, 0.7), at);
  });
}

// Das Pendel: 26 Ticks lang hängt es ausgelenkt da, dann drei halbe Schwünge zu je 20 Ticks (das Bild schwingt genauso: tools/kaw/hueter.py)
const HANG = 26, HALF = 20, SWINGS = 3, LONG = 14, WIDE = 52 * Math.PI / 180;
function pendulum(boss, ground, dir, damage) {
  const pivot = { x: ground.x, y: ground.y + 0.6 + LONG, z: ground.z }, end = HANG + SWINGS * HALF, across = { x: -dir.z, z: dir.x };
  const e = boss.summon("kingdomsatwar:clock_pendulum", pivot);
  if (!e) return;
  e.setRotation({ x: 0, y: Math.atan2(-dir.x, dir.z) * 180 / Math.PI });
  const { dimension } = boss, hits = new Map();
  const edge = far => ({ x: ground.x + dir.x * far, y: ground.y + 0.15, z: ground.z + dir.z * far });
  boss.during(end + 12, i => {
    if (!e.isValid) return false;
    // die Bahn am Boden: eine Linie aus Bernstein, so breit wie die Klinge
    if (i % 10 === 0 && i < end - 8) {
      for (const side of [-2.7, 2.7]) {
        const [a, b] = [edge(-8), edge(8)].map(p => ({ x: p.x + across.x * side, y: p.y, z: p.z + across.z * side }));
        fx.line(dimension, "glow", a, b, { n: 26, color: AMBER, size: 0.18, ticks: 12, spread: 0.05 });
      }
    }
    if (i === HANG) play(boss, say("pendulum", 3, 0.8), ground);
    if (i < HANG || i > end) return true;
    const s = i - HANG, a = WIDE * Math.cos(Math.PI * s / HALF), half = Math.floor(s / HALF), way = half % 2 ? 1 : -1;
    if (s % HALF === HALF / 2) play(boss, say("pendulum", 2.5), ground);
    const blade = { x: pivot.x + dir.x * LONG * Math.sin(a), y: pivot.y - LONG * Math.cos(a), z: pivot.z + dir.z * LONG * Math.sin(a) };
    for (const foe of boss.around(blade, 3.2, 3)) {
      const m = middle(foe), x = m.x - blade.x, z = m.z - blade.z;
      if (Math.abs(x * dir.x + z * dir.z) > 1.6 || Math.abs(x * across.x + z * across.z) > 2.7 || Math.abs(m.y - blade.y) > 1.6 + height(foe) / 2 || hits.get(foe.id) === half) continue;
      hits.set(foe.id, half);
      boss.hit([foe], { damage });
      boss.fling(foe, { x: dir.x * way * 1.3, y: 0.45, z: dir.z * way * 1.3 });
      fx.burst(dimension, "star", m, { n: 12, radius: 0.3, speed: 4, color: GOLD });
    }
    return true;
  }, () => {
    boss.minions.delete(e.id);
    if (e.isValid) e.remove();
  });
}

/** Die Zeit steht still um jemanden – um einen Zeitwächter (voller Satz) nur kurz. */
function freeze(boss, victim) {
  const ticks = isPlayer(victim) && full(victim, "timewarden") ? 18 : 50;
  play(boss, say("frozen", 1.6), victim.location);
  if (isPlayer(victim)) {
    boss.join(victim);
    actionbar(victim, "§6", text("message.kingdomsatwar.hour_warden.frozen"));
  }
  ill("mining_fatigue", ticks, 3)(victim);
  const at = { ...victim.location, y: victim.location.y + 0.05 };
  dial(boss, at, 1.1, 1.1, ticks + 2, { spin: 30 });
  boss.data.frozen = victim;
  hold(boss, victim, ticks, {
    tick: (e, i) => i % 8 === 0 && fx.ring(boss.dimension, "glow", { ...at, y: at.y + 0.9 }, 0.85, { n: 10, spin: 160, ticks: 9, size: 0.16, color: AMBER }),
    end: () => boss.data.frozen === victim && (boss.data.frozen = undefined),
  });
}

/** Eine Sanduhr: Fünf Sekunden rinnt der Sand, dann birst sie. */
function hourglass(boss, at) {
  const { dimension } = boss;
  fx.circle(dimension, at, 3.2, 100, { color: AMBER });
  fx.stand(dimension, "glass", at, { width: 1.7, height: 2.7, ticks: 100, rise: 0.4 });
  boss.during(100, i => {
    if (i % 5 === 0) fx.burst(dimension, "dust", { ...at, y: at.y + 2.4 }, { n: 5, radius: 0.12, speed: 0.3, lift: -4, size: 0.18, ticks: 18, color: 0xf0d890 });
    if (i % 10 === 0) for (const e of boss.around(at, 3.2, 3)) ill("slowness", 20, 1)(e);
  }, () => {
    if (!boss.valid || boss.state !== "fight") return;
    play(boss, say("hourglass_burst"), at);
    fx.blast(dimension, { ...at, y: at.y + 0.6 });
    fx.burst(dimension, "dust", { ...at, y: at.y + 0.5 }, { n: 50, radius: 1.4, speed: 5, size: 0.45, color: 0xf0d890 });
    fx.wave(dimension, at, 0.6, 3.5, 7, { color: AMBER, sprite: "dust" });
    boss.hit(boss.around(at, 3.4, 3), { damage: fierce(boss, 12), cause: "magic", push: [0, 0.5], from: at });
  });
}

guardian("hour_warden", {
  color: AMBER, element: "steel", music: "beast", xp: 700, arena: 18, leash: 30, wakeAt: 13, dust: DUST, sound: { away: say("blink", 2.5, 0.9) }, stride: pace(1, 1.2), stopAt: 3.6, pause: [16, 32],
  fury: { element: "steel", attacks: ["beams", "sectors"], voice: "fury" }, sky: SKY.time,
  tick: boss => boss.state !== "sleep" && boss.age % 16 === 0 && sparks(boss, DUST, boss.center, { n: 3, radius: 1.1, speed: 0.4, lift: 0.5, ticks: 24, size: 0.16 }),
  onReset: boss => Object.assign(boss.data, { rewinds: 0, taken: 0, frozen: undefined, stopped: undefined, hung: undefined, rewound: undefined }),
  // das Uhrwerk zieht sich auf, dann schlägt die Glocke
  awaken: {
    ticks: 72,
    start(boss) {
      play(boss, say("awaken", 3.5));
      amber(boss, boss.center, 30, 1);
    },
    tick(boss, i) {
      if (i > 4 && i < 36 && i % 6 === 0) dial(boss, boss.ground(boss.pos), 2.4, 2.4, 8, { spin: 200 + i * 12, alpha: 0.7 });
      if (i !== 36) return;
      play(boss, say("toll", 4));
      boss.shake(40, 0.6, 20);
      fx.wave(boss.dimension, boss.ground(boss.pos), 1, 11, 16, { color: AMBER, sprite: "glow" });
      amber(boss, boss.point(0, 3.4, 0), 60, 1.2);
    },
  },
  // die zwölfte Stunde
  rage: {
    ticks: 30, clip: "attack_12", text: "message.kingdomsatwar.hour_warden.fury",
    tick(boss, i) {
      if (i === 1) play(boss, say("fury", 4));
      if (i !== 14) return;
      boss.shake(40, 0.6, 16);
      amber(boss, boss.point(0, 3.4, 0), 80, 1.6);
      dial(boss, boss.ground(boss.pos), 1, 7, 18, { spin: 260 });
    },
  },
  signature: () => "tolls",
  guard(boss, hit) {
    if (boss.attack?.name === "stagger") return hit.amount * 1.25;
    if (boss.attack?.name !== "rewind") return undefined;
    boss.data.taken = (boss.data.taken ?? 0) + hit.amount;
    if (boss.data.taken < boss.tough * boss.health.effectiveMax * 0.05) return undefined;
    // aus dem Takt gebracht: Er taumelt
    boss.data.taken = -9999;
    boss.after(1, () => {
      if (boss.state !== "fight" || boss.transition > 0) return;
      boss.startAttack(boss.def.attacks.find(a => a.name === "stagger"));
      play(boss, say("stagger", 3.5));
      fx.burst(boss.dimension, "spark", boss.center, { n: 50, radius: 1, speed: 6, size: 0.35, color: GOLD });
      tell(boss, "hour_warden.stagger", "§e");
    });
    return undefined;
  },
  attacks: [
    // Zeigerhieb; im Zorn schlägt der Stundenzeiger nach
    attack({
      name: "sweep", clip: "attack_3", ticks: 28, cooldown: 0, turn: 9, turnRate: 12, again: false, weight: by(3, 0, 0, 5.2),
      tick(boss, target, t) {
        if (t === 4) {
          play(boss, say("step", 1.5, 0.8));
          const f = boss.forward, a = Math.atan2(f.z, f.x);
          for (const r of [2, 3.8, 5.6]) fx.sector(boss.dimension, "glow", { ...boss.pos, y: boss.pos.y + 0.15 }, a - 1.4, a + 1.4, r - 0.2, r, { n: 20, color: AMBER, ticks: 9, size: 0.18 });
        }
        if (t === 12) slash(boss, wild(boss) ? 19 : 16, 5.6, 75, 1);
        if (t === 21 && wild(boss)) slash(boss, 10.4, 4.6, 70, -1);
      },
    }),
    // Stundenschlag: beide Zeiger ins Zifferblatt, ein Glockenschlag rollt davon
    attack({
      name: "strike", clip: "attack_4", ticks: 44, cooldown: 0, turn: 0, again: false, weight: by(2, 1, 0, 5.2),
      tick(boss, target, t, run) {
        if (t === 2) {
          const near = flat(target.location, boss.pos) < 6.5, dir = near ? toward(boss.pos, target.location, boss.forward) : boss.forward;
          const far = near ? Math.min(3.4, Math.max(2.4, flat(target.location, boss.pos))) : 3.2, at = { x: boss.pos.x + dir.x * far, y: boss.pos.y + 0.5, z: boss.pos.z + dir.z * far };
          run.at = footing(boss, at) ?? { ...at, y: boss.pos.y };
          fx.circle(boss.dimension, run.at, 3.2, 18, { color: AMBER });
          play(boss, say("gears", 1.4, 0.6));
        }
        if (t < 20 && run.at) boss.turnTo(run.at, 14);
        if (t !== 20) return;
        play(boss, say("strike", 4), run.at);
        boss.shake(34, 0.8, 14);
        fx.blast(boss.dimension, { ...run.at, y: run.at.y + 0.3 });
        fx.flat(boss.dimension, "cracks", run.at, 2, 3.8, 36, { color: AMBER, angle: rand(0, 360) });
        amber(boss, { ...run.at, y: run.at.y + 0.4 }, 40, 1);
        boss.hit(boss.around(run.at, 3.4, 2.5), { damage: wild(boss) ? 23 : 20, push: [0.6, 0.7], from: run.at });
        toll(boss, run.at, 1.6, 9);
      },
    }),
    // Zahnräder: Sie rollen und prallen ab
    attack({
      name: "gears", clip: "attack_5", ticks: 40, cooldown: 0, turn: 24, turnRate: 12, again: false, weight: by(0, 2, 2, 5.2),
      tick(boss, target, t) {
        if (t === 6) play(boss, say("gears"));
        if (t < 14 || t > 24 || (t - 14) % 5) return;
        const k = (t - 14) / 5, dir = spin(toward(boss.pos, target.location, boss.forward), (k - 1) * (wild(boss) ? 24 : 18) * Math.PI / 180);
        const from = { x: boss.pos.x + dir.x * 1.6, y: boss.pos.y + 0.1, z: boss.pos.z + dir.z * 1.6 };
        roll(boss, from, dir, wild(boss) ? 0.62 : 0.52, wild(boss) ? 11 : 9);
        play(boss, say("gears", 1.8, 1.2 + k * 0.1));
        amber(boss, { ...from, y: from.y + 0.8 }, 10, 0.3);
      },
    }),
    // Zeitstopp: Die Uhr tickt immer schneller – dann wegsehen
    attack({
      name: "time_stop", clip: "attack_6", ticks: 78, cooldown: 0, turn: 34, turnRate: 12, steady: true, away: true, again: false,
      weight: (boss, target, d) => (rested(boss, "stopped", 400) && d < 26 ? (d < 5.2 ? 0 : 1) + (wild(boss) ? 1 : 0) : 0),
      tick(boss, target, t, run) {
        if (t === 2) {
          boss.data.stopped = boss.age;
          tell(boss, "hour_warden.stop_warning", "§6");
          boss.fury?.hold(70);
        }
        if (t < 34) {
          if (t % (t < 12 ? 8 : t < 24 ? 4 : 2) === 0) play(boss, say("ambient", 1.6, 1 + t * 0.02));
          if (t % 6 === 0) {
            fx.ring(boss.dimension, "glow", boss.point(0, 3.6, 0), 1, { n: 12, spin: 300, ticks: 8, size: 0.2, color: AMBER });
            dial(boss, boss.ground(boss.pos), 3.4, 3.4, 8, { spin: 120 + t * 22, alpha: 0.4 + t * 0.015 });
          }
          return;
        }
        if (t === 34) {
          play(boss, say("time_stop", 4));
          fx.wave(boss.dimension, boss.ground(boss.pos), 1, 26, 22, { color: GOLD, sprite: "glow" });
          dial(boss, boss.ground(boss.pos), 2, 9, 26, { spin: -30 });
          const eye = boss.point(0, 3, 0);
          for (const e of boss.around(boss.pos, 26, 8)) {
            if (isPlayer(e)) {
              const from = e.getHeadLocation(), look = e.getViewDirection(), x = eye.x - from.x, y = eye.y - from.y, z = eye.z - from.z, l = Math.hypot(x, y, z) || 1;
              if ((look.x * x + look.y * y + look.z * z) / l < Math.cos(55 * Math.PI / 180) || !boss.sees(e)) continue;
            } else if (flat(e.location, boss.pos) > 10) continue;
            freeze(boss, e);
          }
          return;
        }
        const { frozen } = boss.data;
        if (!frozen?.isValid) return;
        if (t === 40) {
          const at = backOf(boss, frozen, 2.4);
          if (at) shift(boss, at);
          run.struck = frozen;
        }
        if (t > 40) boss.turnTo(frozen.location, 40);
        if (t !== 52 || run.struck !== frozen || flat(frozen.location, boss.pos) > 4.6) return;
        play(boss, say("sweep", 2.6, 0.8));
        fx.flat(boss.dimension, "slash", { ...boss.pos, y: boss.pos.y + 1.3 }, 2, 4.4, 7, { color: GOLD, angle: -boss.yaw });
        boss.hit([frozen], { damage: wild(boss) ? 16 : 14 });
      },
    }),
    // Pendel: hoch über dem Ziel, es schwingt dreimal über den Boden
    attack({
      name: "pendulum", clip: "attack_7", ticks: 60, cooldown: 0, turn: 30, again: false,
      weight: (boss, target, d) => (rested(boss, "hung", 200) ? (d < 5.2 ? 0 : d < 11 ? 1 : 2) + (wild(boss) ? 1 : 0) : 0),
      tick(boss, target, t) {
        if (t !== 8) return;
        boss.data.hung = boss.age;
        play(boss, say("pendulum", 3, 0.7));
        pendulum(boss, footing(boss, target.location, 2, 8) ?? { ...target.location }, toward(boss.pos, target.location, boss.forward), wild(boss) ? 18 : 15);
      },
    }),
    // Sanduhren: Der Kreis füllt sich fünf Sekunden lang
    attack({
      name: "hourglass", clip: "attack_8", ticks: 44, cooldown: 0, turn: 14, again: false, weight: (boss, target, d) => (d < 11 && rested(boss, "sand", 104) ? 1 : 0),
      tick(boss, target, t) {
        if (t !== 16) return;
        boss.data.sand = boss.age;
        play(boss, say("hourglass", 3));
        const near = boss.around(boss.pos, 20, 6).sort((a, b) => flat(a.location, boss.pos) - flat(b.location, boss.pos)).slice(0, wild(boss) ? 4 : 3);
        const spots = near.map(e => footing(boss, e.location) ?? { ...e.location });
        if (spots.length < 2) spots.push(...places(boss, target.location, 2 - spots.length + (wild(boss) ? 1 : 0), 4, 8, { apart: 4 }));
        for (const at of spots) hourglass(boss, at);
      },
    }),
    // Zeitsprung in den Rücken; wo er stand, hallt sein Schlag nach
    attack({
      name: "blink", clip: "attack_9", ticks: 36, cooldown: 0, turn: 5, away: true, again: false, weight: by(1, 2, 2, 5.2),
      tick(boss, target, t, run) {
        if (t === 6) {
          const at = backOf(boss, target, 2.6), old = boss.ground(boss.pos, 2, 4);
          if (at) {
            shift(boss, at);
            fx.circle(boss.dimension, old, 3, 14, { color: AMBER });
            boss.after(15, () => {
              play(boss, say("sweep", 2, 0.7), old);
              fx.wave(boss.dimension, old, 0.6, 3.2, 7, { color: AMBER, sprite: "glow" });
              boss.hit(boss.around(old, 3.2, 3), { damage: 10, cause: "magic" });
            });
          }
          fx.sector(boss.dimension, "glow", { ...boss.pos, y: boss.pos.y + 0.15 }, 0, Math.PI * 2, 4.2, 4.5, { n: 30, color: GOLD, ticks: 9, size: 0.18 });
        }
        if (t > 6 && t < 15) boss.turnTo(target.location, 40);
        if (t !== 15 || flat(target.location, boss.pos) > 4.8) return;
        play(boss, say("sweep", 2.6, 1.15));
        fx.flat(boss.dimension, "slash", { ...boss.pos, y: boss.pos.y + 1.3 }, 2, 4.6, 7, { color: GOLD, angle: -boss.yaw });
        boss.hit([target], { damage: wild(boss) ? 14 : 12, push: [0.7, 0.3] });
      },
    }),
    // Rückspulen: Seine Zeiger rasen rückwärts, er heilt – bis ihn jemand hart genug trifft
    attack({
      name: "rewind", clip: "attack_10", ticks: 84, cooldown: 0, turn: 0, steady: true, again: false,
      weight: boss => (boss.share < 0.65 && (boss.data.rewinds ?? 0) < 2 && rested(boss, "rewound", 900) ? 3 : 0),
      start(boss) {
        boss.data.rewinds = (boss.data.rewinds ?? 0) + 1;
        boss.data.rewound = boss.age;
        boss.data.taken = 0;
        play(boss, say("rewind", 3.5));
        tell(boss, "hour_warden.rewind", "§6");
      },
      tick(boss, target, t) {
        if (t === 40) play(boss, say("rewind", 2.5, 1.2));
        if (t < 12 || t >= 72 || t % 4) return;
        boss.heal(boss.health.effectiveMax * 0.01);
        fx.ring(boss.dimension, "glow", { ...boss.pos, y: boss.pos.y + 0.4 }, 2.4, { n: 14, grow: -3, up: 2, spin: -260, ticks: 14, size: 0.24, color: AMBER });
        if (t % 12 === 0) dial(boss, boss.ground(boss.pos), 2.6, 2.6, 14, { spin: -420 });
      },
    }),
    attack({
      name: "stagger", clip: "attack_11", ticks: 56, cooldown: 0, weight: 0, turn: 0, steady: true,
      tick: (boss, target, t) => t % 6 === 0 && [fx.burst(boss.dimension, "spark", boss.center, { n: 7, radius: 0.7, speed: 3, size: 0.26, color: GOLD }), sparks(boss, { sprite: "smoke", color: 0x807468 }, boss.center, { n: 4, radius: 0.6, speed: 0.8 })],
    }),
    // Die zwölf Schläge: Jeder dritte rollt als Ring davon, der letzte am stärksten
    attack({
      name: "tolls", clip: "attack_13", ticks: 128, cooldown: 600, phase: 2, turn: 0, steady: true, again: false, weight: 0,
      start: boss => boss.fury?.hold(120),
      tick(boss, target, t) {
        const n = (t - 6) / 9 + 1;
        if (!Number.isInteger(n) || n < 1 || n > 12) return;
        play(boss, say("toll", 4, n === 12 ? 0.8 : 1));
        amber(boss, boss.point(0, 3.6, 0), 14, 0.9);
        const at = boss.ground(boss.pos);
        if (n % 3 === 2) fx.castCircle(boss.dimension, at, 2.6, 9, AMBER);
        if (n % 3 === 0) toll(boss, at, 1.2, n === 12 ? 14 : 9);
      },
    }),
  ],
  // sein Uhrwerk läuft aus: Er sinkt auf die Knie und zerspringt in Zahnräder
  death: {
    ticks: 100,
    tick(boss, i) {
      if (i === 1) {
        boss.gesture("attack_10");
        play(boss, say("death", 4));
      }
      if (i % 6 === 0) sparks(boss, { sprite: "smoke", color: 0x807468 }, boss.center, { n: 5, radius: 0.8, speed: 0.8 });
      if (i < 50 && i % 5 === 0) fx.burst(boss.dimension, "spark", boss.center, { n: 5, radius: 0.8, speed: 3, size: 0.24, color: GOLD });
      if (i % 20 === 0 && i < 90) play(boss, say("ambient", 1.6, 1 - i * 0.006));
    },
    end(boss) {
      play(boss, say("toll", 4, 0.6));
      fx.blast(boss.dimension, boss.center, true);
      amber(boss, boss.center, 90, 1.6);
      fx.burst(boss.dimension, "star", boss.center, { n: 60, radius: 1.2, speed: 8, color: GOLD, size: 0.5, ticks: 26 });
      dial(boss, boss.ground(boss.pos), 1, 8, 24, { spin: 90 });
      for (let i = 0; i < 5; i++) fx.stand(boss.dimension, "saw", boss.ground(boss.point(rand(-2.4, 2.4), 0.5, rand(-2.4, 2.4))), { width: rand(1.2, 2), height: rand(1.2, 2), ticks: 60, rise: 0.05 });
    },
  },
});
