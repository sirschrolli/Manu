// Thalassa, die Herrin der Tiefe: eine Seeschlange, die den See ihrer versunkenen Grotte nie verlässt (nur zum Sprung aus der Tiefe). Wer am Ufer
// steht, den holt sie mit Biss, Strahl und Flutwelle; wer ins Wasser fällt, ist in ihrem Reich.
import { AFFLICT, attack, byDistance, defineBoss, eruption, fx, give, JUMP, middle, segmentDistance, volley, wallAt, when } from "../core/index.js";
import { clamp, dist, flat, rand } from "../../core/vec.js";
import { bite, breathOf, dragon, roar, tail } from "./common.js";

const TAU = Math.PI * 2, BREATH = "kingdomsatwar:entity.dragon.breath.water";
/** Durchnässt: langsamer, und Feuer erlischt. */
const drench = (seconds = 3) => e => {
  AFFLICT.soak(e, seconds);
  e.extinguishFire(false);
};

// ------------------------------------------------------------------------------------------------------------ Der See
/** Mitte, oberster Wasserblock und Halbmesser (der kleinste aus sechzehn Richtungen) des Sees, in dem sie lebt. */
function lake(boss) {
  if (boss.data.lake) return boss.data.lake;
  const { dimension } = boss, home = boss.home ?? boss.pos, x = Math.floor(home.x) + 0.5, z = Math.floor(home.z) + 0.5, start = Math.floor(home.y);
  let y = start, r = 40;
  for (let at = start + 4; at > start - 40; at--) {
    if (!dimension.getBlock({ x, y: at, z })?.isLiquid) continue;
    y = at;
    break;
  }
  const from = { x, y: y + 0.5, z };
  for (let k = 0; k < 16; k++) {
    const a = k * TAU / 16;
    r = Math.min(r, wallAt(dimension, from, { x: Math.cos(a), y: 0, z: Math.sin(a) }, 40) ?? 40);
  }
  boss.data.sea = y + 1;
  return (boss.data.lake = { x, y, z, r: Math.max(6, r) });
}
/** Hält einen Punkt im See: waagerecht `edge` Blöcke vom Ufer, senkrecht zwischen Grund und Oberfläche. */
function within(sea, p, edge) {
  const x = p.x - sea.x, z = p.z - sea.z, d = Math.hypot(x, z), f = Math.min(1, Math.max(1, sea.r - edge) / Math.max(d, 1e-3));
  return { x: sea.x + x * f, y: clamp(p.y, sea.y - 11, sea.y - 1.2), z: sea.z + z * f };
}
const swim = (boss, goal, speed, accel = 0.06) => boss.flyTo(goal, speed * boss.speed, accel, { floor: 0, turnRate: 4 });
/** Zieht Kreise: `part` des Halbmessers. */
function rounds(boss, part, speed) {
  const sea = lake(boss), r = Math.max(4, sea.r * part), a = (boss.circleAngle += speed / r * (boss.phase >= 3 ? 1.3 : 1));
  swim(boss, { x: sea.x + Math.cos(a) * r, y: sea.y - 2.5 + Math.sin(a * 0.7) * 1.5, z: sea.z + Math.sin(a) * r }, speed);
}
const surface = (boss, at = boss.pos) => ({ x: at.x, y: lake(boss).y + 1, z: at.z });
/** Das Wasser spritzt auf. */
function splash(boss, at, size = 1) {
  const { dimension } = boss;
  fx.burst(dimension, "water", { ...at, y: at.y + 0.4 }, { n: 34 * size, radius: size, speed: 5 + size * 2, lift: -9, size: 0.45, ticks: 22 });
  fx.burst(dimension, "cloud", { ...at, y: at.y + 0.3 }, { n: 12 * size, radius: size, speed: 2, lift: 0.5, size: 0.6 });
  fx.flat(dimension, "wave", at, size * 0.8, size * 3.2, 14, { color: 0xd6f4ff });
}

// ------------------------------------------------------------------------------------------------------------ Ihre eigenen Künste
/** Flutwelle: Sie bäumt sich auf und schlägt aufs Wasser – eine Welle rollt über See und Ufer hinaus und reißt alles mit. */
const FAR = 22;
const flood = attack({
  name: "tidal_wave", clip: "ring", ticks: 60, cooldown: 220, weight: (boss, target, d) => (boss.around(boss.pos, FAR, 8).length >= 2 ? 7 : d < FAR ? 3 : 0),
  start(boss, target, run) {
    run.hit = new Set();
    boss.data.rise = 3;
  },
  tick(boss, target, t, run) {
    const { dimension } = boss;
    if (t === 4) boss.say("roar", 5, 1.03);
    if (t < 20) {
      if (t % 3 === 0) fx.burst(dimension, "water", boss.point(0, 5, 3), { n: 10, radius: 1.8, speed: 0.6, lift: -7, ticks: 16 });
      return;
    }
    if (t === 20) {
      run.c = surface(boss);
      boss.sound("GENERIC_SPLASH", 6, 0.4, run.c);
      boss.sound("PLAYER_SPLASH_HIGH_SPEED", 6, 0.4, run.c);
      boss.shake(50, 0.8, 18);
      splash(boss, run.c, 3);
      fx.wave(dimension, run.c, 2, FAR, 27, { color: boss.color, sprite: "water", height: 1.6 });
    }
    const r = 2 + (t - 20) * 0.75;
    if (r > FAR) return;
    if (t % 2 === 0) {
      // der Kamm der Welle, auch über das Ufer hinweg
      const n = Math.min(26, Math.round(6 + r * 1.3)), turn = rand(0, TAU);
      for (let k = 0; k < n; k++) {
        const a = turn + k * TAU / n, at = boss.ground({ x: run.c.x + Math.cos(a) * r, y: run.c.y, z: run.c.z + Math.sin(a) * r }, 3, 6);
        fx.burst(dimension, k % 3 ? "water" : "cloud", { ...at, y: at.y + 0.7 }, { n: 3, radius: 0.5, speed: 1.4, lift: 1, size: 0.6, ticks: 10 });
      }
    }
    if (t % 4 === 0) boss.sound("AMBIENT_UNDERWATER_EXIT", 2.5, 0.5, run.c);
    const front = r - fx.DELAY * 0.75;                     // (sie trifft, wenn man sie bei sich sieht)
    if (front > 2) boss.hit(boss.around(run.c, front + 1.2, 6).filter(e => flat(e.location, run.c) > front - 1.6), { damage: 12, once: run.hit, push: [1.6, 0.55], from: run.c, afflict: e => e.extinguishFire(false) });
  },
  stop(boss) {
    boss.data.rise = 0;
  },
});

/** Strudel: Sie kreist immer schneller, das Wasser dreht sich mit und zieht alle zur Mitte und hinab – am Ufer nur, wer nah am Wasser steht. */
const whirlpool = attack({
  name: "whirlpool", clip: "erupt", ticks: 120, cooldown: 360, phase: 2, holds: false, steady: true, weight: 5,
  start(boss, target, run) {
    const sea = lake(boss);
    run.a = Math.atan2(boss.pos.z - sea.z, boss.pos.x - sea.x);
  },
  tick(boss, target, t, run) {
    const { dimension } = boss, sea = lake(boss), c = { x: sea.x, y: sea.y + 1, z: sea.z };
    const power = clamp(t / 30, 0, 1) * (t > 100 ? (120 - t) / 20 : 1), r = Math.max(4, sea.r * 0.45);
    run.a += 0.03 + 0.07 * power;
    swim(boss, { x: sea.x + Math.cos(run.a) * r, y: sea.y - 2.5, z: sea.z + Math.sin(run.a) * r }, 0.5 + 0.4 * power, 0.12);
    if (t === 6) {
      boss.sound("BUBBLE_COLUMN_WHIRLPOOL_AMBIENT", 5, 0.5, c);
      boss.say("roar", 5, 1.05);
    }
    if (t % 10 === 0) boss.sound("BUBBLE_COLUMN_WHIRLPOOL_INSIDE", 4, 0.6, c);
    if (t % 12 === 0 && power > 0.1) {
      fx.flat(dimension, "swirl", c, sea.r * 1.05, sea.r * 0.8, 16, { color: boss.color, spin: 200 + 260 * power, alpha: 0.75 * power + 0.2 });
      fx.flat(dimension, "swirl", { ...c, y: c.y + 0.05 }, sea.r * 0.55, sea.r * 0.35, 16, { color: 0xd6f4ff, spin: 320 + 300 * power, alpha: 0.6 * power });
      for (let k = 1; k <= 4; k++) fx.ring(dimension, k % 2 ? "water" : "cloud", { ...c, y: c.y + 0.2 }, sea.r * k / 4, { n: 10 + k * 6, grow: -sea.r * 0.3, spin: 90 + 120 * power, up: 0.4, ticks: 14, size: 0.4 });
    }
    if (power < 0.2) return;
    for (const e of boss.around(c, sea.r + 4, 12)) {
      const x = c.x - e.location.x, z = c.z - e.location.z, d = Math.hypot(x, z), wet = e.isInWater;
      if (d < 0.1 || (!wet && d > sea.r + 2)) continue;
      const pull = (wet ? 0.09 : 0.06) * power / d, swirl = (wet ? 0.12 : 0.04) * power / d;
      boss.fling(e, { x: x * pull - z * swirl, y: wet ? -0.05 * power : 0, z: z * pull + x * swirl });
      if (wet && t % 20 === 0) boss.hit([e], { damage: 4, afflict: v => give(v, "slowness", 40, 1) });
    }
  },
});

/** Blasenkäfig: Um einen (in der letzten Phase zwei) Gegner schließt sich eine Blase und hebt ihn hoch. Nach drei Sekunden platzt sie. */
const HOLD = 22, POP = 82;
const prison = attack({
  name: "bubble_prison", clip: "special_1", ticks: 90, cooldown: 300, phase: 2, where: "any", turn: 20, steady: true, weight: when(5, { far: 30 }),
  start(boss, target, run) {
    run.victims = [];
  },
  tick(boss, target, t, run) {
    const { dimension } = boss;
    if (t === 4) boss.say("ambient", 4, 1.05);
    if (t === HOLD) {
      const others = byDistance(boss.around(target.location, 18, 10).filter(e => e.id !== target.id), target.location);
      run.victims = [target, ...others.slice(0, boss.phase >= 3 ? 1 : 0)];
      for (const e of run.victims) {
        give(e, "levitation", 60, 1);
        give(e, "slowness", 70, 3);
        boss.sound("BUBBLE_COLUMN_UPWARDS_INSIDE", 3, 0.8, e.location);
      }
    }
    if (t <= HOLD || t > POP) return;
    for (const e of run.victims) {
      if (!e.isValid) continue;
      const c = middle(e);
      if (t < POP) {
        if (t % 2) continue;
        // die schimmernde Blase: drei Ringe, die umeinander laufen
        for (const [up, r] of [[-0.75, 0.95], [0, 1.35], [0.75, 0.95]]) fx.ring(dimension, "drop", { ...c, y: c.y + up }, r, { n: 9, spin: 260, up: 0, ticks: 5, size: 0.2, color: 0xbfeeff });
        if (t % 10 === 0) e.extinguishFire(false);
        continue;
      }
      e.removeEffect("levitation");
      splash(boss, { ...c, y: c.y - 0.4 }, 1.4);
      boss.sound("BUBBLE_COLUMN_BUBBLE_POP", 4, 0.5, c);
      boss.sound("GENERIC_SPLASH", 3, 0.8, c);
      boss.hit([e], { damage: 10 });
    }
  },
  stop(boss, run) {
    if (boss.t < POP) for (const e of run.victims) if (e.isValid) e.removeEffect("levitation");
  },
});

/** Sprung aus der Tiefe: Sie taucht ab, holt Schwung und schießt in hohem Bogen über den See; beim Eintauchen schlägt Gischt über das Ufer. */
const GATHER = 24, JUMP_TICKS = 40;
const leap = attack({
  name: "depth_leap", clip: "special_2", ticks: 84, cooldown: 260, holds: false, steady: true, weight: (boss, target, d) => (d > 8 ? 4 : 1),
  tick(boss, target, t, run) {
    const { dimension, pos } = boss, sea = lake(boss), l = target.location;
    if (t < GATHER) {
      const x = sea.x - l.x, z = sea.z - l.z, d = Math.hypot(x, z) || 1;
      swim(boss, within(sea, { x: sea.x + x / d * sea.r * 0.6, y: sea.y - 10, z: sea.z + z / d * sea.r * 0.6 }, 3), 0.6, 0.15);
      if (t % 4 === 0) fx.burst(dimension, "drop", { ...pos, y: pos.y + 1.5 }, { n: 10, radius: 1.6, speed: 0.6, lift: 3 });
      if (t === GATHER - 1) {
        run.from = { ...pos };
        run.to = within(sea, { x: l.x, y: sea.y - 1.5, z: l.z }, 4);
        run.mark = surface(boss, run.to);
        fx.circle(dimension, run.mark, 8, JUMP_TICKS, { color: boss.color });
        boss.say("roar", 5, 1.08);
      }
      return;
    }
    const k = t - GATHER, { from, to } = run;
    if (!to) return;
    if (k <= JUMP_TICKS) {
      const u = k / JUMP_TICKS;
      boss.glide({ x: from.x + (to.x - from.x) * u, y: from.y + (to.y - from.y) * u + (sea.y + 9 - Math.max(from.y, to.y)) * 4 * u * (1 - u), z: from.z + (to.z - from.z) * u });
      boss.turnTo(to, 12);
      if (Math.abs(pos.y - sea.y) < 1.5) splash(boss, surface(boss), 2);
      if (pos.y > sea.y + 1 && k % 2 === 0) fx.burst(dimension, "water", { ...pos, y: pos.y + 1.5 }, { n: 12, radius: 2.4, speed: 0.6, lift: -9, ticks: 22 });
      if (k === 6) boss.sound("PLAYER_SPLASH_HIGH_SPEED", 6, 0.5);
      if (pos.y > sea.y + 2) for (const e of boss.around(pos, 3.5, 6)) boss.push(e, pos, 1, 0.4);     // was unter ihrem Flug steht, wird umgerissen
      return;
    }
    if (!run.landed) {
      run.landed = true;
      boss.vel = { x: 0, y: -0.2, z: 0 };
      const at = surface(boss);
      boss.sound("GENERIC_SPLASH", 7, 0.35, at);
      boss.sound("GENERIC_EXPLODE", 3, 0.6, at);
      boss.shake(60, 1, 20);
      splash(boss, at, 4);
      fx.wave(dimension, at, 2, 9, 10, { color: boss.color, sprite: "water", height: 1.6 });
      boss.hit(boss.around(at, 8, 6), { damage: 18, push: [1.4, 0.6], from: at });
    }
    swim(boss, within(sea, { ...pos, y: pos.y - 2 }, 3), 0.2, 0.1);
  },
});

/** Geysirfeld: Unter jedem Gegner brodelt es, einen Herzschlag später schießt dort ein Geysir empor und schleudert ihn hoch. */
const geysers = eruption({
  name: "geyser_field", first: 10, waves: boss => (boss.phase >= 2 ? 3 : 2), gap: 30, warn: 16, radius: 1.9, tall: 6, extra: 0, lead: 10, most: 4, range: 66, damage: 12, up: 1.15, cooldown: 300, where: "any", weight: 6, quake: 0,
  sound: ["BUBBLE_COLUMN_WHIRLPOOL_AMBIENT", 5, 0.6], afflict: drench(3),
  show(boss, at) {
    const { dimension } = boss;
    fx.pillar(dimension, at, 0.9, 10, 14, 0xd6f4ff);
    fx.pillar(dimension, at, 1.5, 8, 12, boss.color);
    fx.column(dimension, "water", at, 0.8, 5, { n: 40, up: 9, ticks: 16, size: 0.5 });
    fx.burst(dimension, "cloud", { ...at, y: at.y + 9 }, { n: 14, radius: 1, speed: 3, lift: -8, size: 0.6, ticks: 20 });
    boss.sound("GENERIC_SPLASH", 4, 0.5, at);
    boss.sound("BUBBLE_COLUMN_UPWARDS_INSIDE", 4, 0.6, at);
  },
});

/** Wasserschlangen: Drei (in der letzten Phase fünf) Schlangen aus Wasser springen in hohem Bogen aus dem See auf ihre Gegner zu. */
const FLIGHT = 26;
const serpents = attack({
  name: "water_serpents", clip: "volley", ticks: 86, cooldown: 320, phase: 2, where: "any", turn: 60, weight: (boss, target, d) => (d > 6 ? 6 : 2),
  start(boss, target, run) {
    run.list = [];
  },
  tick(boss, target, t, { list }) {
    const { dimension, pos } = boss, i = (t - 12) / 8;
    if (i >= 0 && Number.isInteger(i) && i < (boss.phase >= 3 ? 5 : 3)) {
      const foes = boss.foes.all(), prey = foes[i % foes.length] ?? target, a = rand(0, TAU);
      const from = surface(boss, { x: pos.x + Math.cos(a) * 5, z: pos.z + Math.sin(a) * 5 });
      list.push({ from, to: boss.ground(prey.location, 3, 12), prey, age: 0 });
      boss.sound("GENERIC_SPLASH", 3, 0.7, from);
      boss.sound(BREATH, 2.5, 1.2, from);
      splash(boss, from, 1);
    }
    for (const s of list) {
      if (s.age > FLIGHT) continue;
      const u = s.age / FLIGHT;
      if (u <= 0.5 && s.prey.isValid) {
        const l = s.prey.location;                                 // im Steigen folgt sie ihm noch ein wenig
        s.to = { x: s.to.x + (l.x - s.to.x) * 0.15, y: s.to.y, z: s.to.z + (l.z - s.to.z) * 0.15 };
      }
      if (s.age === FLIGHT / 2) {
        s.to = boss.ground({ ...s.to, y: s.to.y + 1 }, 3, 12);
        fx.circle(dimension, s.to, 2.4, FLIGHT / 2, { color: boss.color });
      }
      const head = { x: s.from.x + (s.to.x - s.from.x) * u, y: s.from.y + (s.to.y - s.from.y) * u + Math.sin(u * Math.PI) * 8 + 0.6, z: s.from.z + (s.to.z - s.from.z) * u };
      if (s.last) fx.line(dimension, "water", s.last, head, { n: 9, spread: 0.3, size: 0.75, ticks: 10 });
      if (s.age % 2 === 0) fx.burst(dimension, "cloud", head, { n: 4, radius: 0.35, speed: 0.5, size: 0.45, ticks: 12 });
      s.last = head;
      if (s.age++ < FLIGHT) continue;
      splash(boss, s.to, 1.8);
      boss.sound("PLAYER_SPLASH_HIGH_SPEED", 4, 0.7, s.to);
      boss.hit(boss.around(s.to, 2.4, 3), { damage: 13, push: [0.9, 0.35], from: s.to, afflict: drench(3) });
    }
  },
});

/** Hydroklinge: ein dünner Strahl, knapp über dem Grund, einmal quer im Bogen (ab der zweiten Phase hin und zurück) – darüber springen. */
const WINDUP = 16, SWEEP = 30, NEAR = 3, RANGE = 18, ARC = 150 * Math.PI / 180;
const blade = attack({
  name: "hydro_blade", clip: "breath", ticks: WINDUP + 2 * SWEEP + 10, cooldown: 280, turn: WINDUP - 2, where: "any", weight: (boss, target, d) => (d > 4 && d < RANGE ? 7 : 1),
  start(boss, target, run) {
    run.last = new Map();
    run.side = Math.random() < 0.5 ? 1 : -1;
  },
  tick(boss, target, t, run) {
    const { dimension, pos, mouth } = boss;
    if (t < WINDUP) {
      if (t % 2 === 0) fx.burst(dimension, "drop", mouth, { n: 5, radius: 1.2, speed: -2, size: 0.25, ticks: 9 });
      if (t === WINDUP - 4) run.aim = Math.atan2(target.location.z - pos.z, target.location.x - pos.x);
      return;
    }
    const k = t - WINDUP;
    if (k >= SWEEP * (boss.phase >= 2 ? 2 : 1)) return void (k < 2 * SWEEP && (boss.t = WINDUP + 2 * SWEEP));
    if (k % SWEEP === 0) {
      boss.sound(BREATH, 5, 1.5, mouth);
      boss.sound("TRIDENT_RIPTIDE_3", 4, 0.7, mouth);
    }
    const back = k >= SWEEP, u = (k % SWEEP + 1) / SWEEP, a = run.aim + run.side * ((back ? 1 - u : u) - 0.5) * ARC, d = { x: Math.cos(a), z: Math.sin(a) };
    const spot = r => boss.ground({ x: pos.x + d.x * r, y: pos.y + 1, z: pos.z + d.z * r }, 4, 8), lift = p => ({ ...p, y: p.y + 0.5 });
    const near = lift(spot(NEAR)), far = lift(spot(RANGE));
    fx.line(dimension, "water", mouth, near, { n: 14, spread: 0.08, size: 0.35, ticks: 3 });
    fx.line(dimension, "glow", near, far, { n: 40, spread: 0.05, size: 0.24, ticks: 3, color: 0xd6f4ff });
    fx.line(dimension, "water", near, far, { n: 18, spread: 0.2, size: 0.45, ticks: 6 });
    if (k % 3 === 0) fx.burst(dimension, "cloud", far, { n: 6, radius: 0.5, speed: 2, size: 0.5 });
    if (k % 6 === 0) boss.sound("GENERIC_SPLASH", 2.5, 1.4, far);
    const turn = run.side * (back ? -1 : 1), low = p => ({ x: p.x, y: 0, z: p.z });
    for (const e of boss.around(pos, RANGE + 2, 6)) {
      const l = e.location;
      if (segmentDistance(low(l), low(near), low(far)) > 1.2 || t - (run.last.get(e.id) ?? -99) < 15 || l.y - boss.ground({ ...l, y: l.y + 0.5 }, 1, 5).y > JUMP) continue;
      run.last.set(e.id, t);
      boss.hit([e], { damage: 13, afflict: drench(4) });
      boss.fling(e, { x: -d.z * turn * 1.1, y: 0.3, z: d.x * turn * 1.1 });
      splash(boss, l, 0.7);
    }
  },
});

const RISE = 100;
defineBoss("kingdomsatwar:water_dragon_boss", dragon("water", {
  flies: null, swims: true, afflict: drench(3),
  attacks: [
    bite(20, 13), tail(15), roar(18), breathOf("water", 6, 24, { mist: "cloud", push: [0.35, 0.1], afflict: drench(3), inhale: ["BUBBLE_COLUMN_UPWARDS_AMBIENT", 3, 0.6] }),
    volley({ shot: "bubble", count: 6, damage: 7, name: "volley", sound: ["GENERIC_SPLASH", 3, 0.9] }), flood, whirlpool, prison, leap, geysers, serpents, blade,
  ],
  signature: (boss, phase) => (phase >= 3 ? "tidal_wave" : "whirlpool"),
  fury: { element: "water", attacks: ["pull", "waves"] },

  // Auf das Ziel zu, bis dicht ans Ufer, der Kopf darüber; ist es zu weit weg, zieht sie Kreise
  move(boss, target) {
    const sea = lake(boss), l = target.location, wet = target.isInWater;
    if (!wet && flat(l, sea) >= sea.r + 9) return rounds(boss, 0.55, 0.3);
    const goal = wet ? within(sea, { x: l.x, y: l.y - 1, z: l.z }, 2) : within(sea, { x: l.x, y: sea.y - 1.6, z: l.z }, 3.5);
    if (flat(goal, boss.pos) > 2.5) return swim(boss, goal, 0.42);
    boss.vel = { x: boss.vel.x * 0.85, y: (goal.y - boss.pos.y) * 0.1, z: boss.vel.z * 0.85 };
    boss.turnTo(l, 5);
  },
  linger: boss => rounds(boss, 0.45, 0.2),
  /** Ihr Platz ist der ganze See, vom Grund bis zum Spiegel (core/home.js). */
  deep: boss => Math.max(6, boss.home.y - lake(boss).y + 14),
  comeBack(boss) {
    const { x, y, z } = lake(boss);
    splash(boss, surface(boss), 2);
    boss.place({ x, y: y - 4, z });
    boss.vel = { x: 0, y: 0.2, z: 0 };
    splash(boss, surface(boss), 3);
    boss.say("roar", 5, 1.03);
  },
  goHome(boss) {
    const sea = lake(boss), goal = { x: sea.x, y: sea.y - 9, z: sea.z };
    if (dist(boss.pos, goal) > 3 && boss.stateTicks < 1200) return swim(boss, goal, 0.35);
    boss.vel = { x: boss.vel.x * 0.8, y: boss.vel.y * 0.8, z: boss.vel.z * 0.8 };
    if (boss.share >= 0.99) boss.setState("slumber");
  },

  // Ein Strudel bildet sich, dann steigt sie aus der Tiefe
  awaken: {
    ticks: 180,
    start(boss) {
      const sea = lake(boss);
      boss.setMode("ghost");
      boss.place({ x: sea.x, y: sea.y - 11, z: sea.z });
      boss.gesture("state_awakening");
    },
    tick(boss, t) {
      const { dimension } = boss, sea = lake(boss), c = { x: sea.x, y: sea.y + 1, z: sea.z };
      const u = clamp((t - 20) / (RISE - 20), 0, 1), y = sea.y - 11 + (11 - 1.4) * u * u * (3 - 2 * u);
      boss.glide({ x: sea.x, y, z: sea.z });
      if (t < RISE) {
        boss.yaw += 3;
        boss.head = boss.yaw;
        const r = 2 + t * 0.08;
        if (t % 12 === 0) fx.flat(dimension, "swirl", c, r * 1.4, r * 1.7, 16, { color: boss.color, spin: 160 + t * 2, alpha: 0.3 + t / 200 });
        if (t % 4 === 0) {
          fx.ring(dimension, "water", c, r, { n: 20, spin: 140, up: 0.8, ticks: 12, size: 0.4 });
          fx.helix(dimension, "drop", { ...c, y: c.y - 4 }, { height: 4, r0: r * 0.5, r1: r, n: 16, angle: t * 0.35, up: 2, ticks: 12, size: 0.25 });
        }
        if (t % 20 === 0) {
          boss.sound("BUBBLE_COLUMN_WHIRLPOOL_AMBIENT", 4, 0.5, c);
          boss.sound("CONDUIT_AMBIENT", 3, 0.5, c);
        }
        if (t === 40) boss.sound(`${boss.def.voice}.ambient`, 5, 0.95, c);
        return;
      }
      if (t === RISE) {
        boss.sound("GENERIC_SPLASH", 6, 0.4, c);
        boss.sound("PLAYER_SPLASH_HIGH_SPEED", 6, 0.5, c);
        splash(boss, c, 5);
        fx.wave(dimension, c, 2, 14, 14, { color: boss.color, sprite: "water", height: 1.4 });
        fx.pillar(dimension, c, 3, 9, 20, 0xd6f4ff);
        boss.shake(80, 1, 25);
        boss.hit(boss.around(c, 14, 8), { push: [1.3, 0.6], from: c });
      } else if (t === 132) {
        boss.say("roar", 8, 0.95);
        boss.sound("ELDER_GUARDIAN_CURSE", 3, 0.6);
        boss.shake(90, 0.9, 30);
        splash(boss, boss.mouth, 1.6);
      } else if (t % 4 === 0) fx.burst(dimension, "water", { ...boss.pos, y: boss.pos.y + 4 }, { n: 12, radius: 2.4, speed: 0.5, lift: -8, ticks: 20 });
    },
    end: boss => boss.setMode("water"),
  },
  // Sie taucht ab in die Tiefe
  slumber: {
    ticks: 90,
    tick(boss, t) {
      const sea = lake(boss);
      boss.vel = { x: 0, y: boss.pos.y > sea.y - 11 ? -0.15 : 0, z: 0 };
      if (t % 5 === 0) fx.burst(boss.dimension, "drop", { ...boss.pos, y: boss.pos.y + 2 }, { n: 10, radius: 2.2, speed: 0.5, lift: 3, ticks: 24 });
    },
  },
  // Sie windet sich, erschlafft und sinkt auf den Grund
  death: {
    tick(boss, t) {
      const { dimension } = boss, sea = lake(boss), c = { x: sea.x, y: sea.y + 1, z: sea.z }, body = { ...boss.pos, y: boss.pos.y + 1.5 };
      boss.vel = { x: 0, y: t >= 50 && t < 150 && boss.pos.y > sea.y - 10.5 ? -0.08 : 0, z: 0 };
      if (t === 1) boss.say("death", 8, 0.95);
      if (t < 50) {
        if (t % 4 === 0) splash(boss, surface(boss, { x: body.x + rand(-3, 3), z: body.z + rand(-3, 3) }), 1.4);
        if (t % 8 === 0) boss.sound("GENERIC_SPLASH", 3, 0.5);
      } else if (t < 150) {
        if (t % 4 === 0) fx.burst(dimension, "drop", body, { n: 12, radius: 2.6, speed: 0.5, lift: 3.5, ticks: 26 });
        if (t % 6 === 0) fx.burst(dimension, "water", surface(boss, { x: body.x + rand(-2, 2), z: body.z + rand(-2, 2) }), { n: 5, radius: 0.5, speed: 1.4, lift: -4 });
      } else if (t === 155) {
        fx.pillar(dimension, c, 2.6, 12, 30, 0xd6f4ff);
        fx.burst(dimension, "star", { ...c, y: c.y + 1.5 }, { n: 60, radius: 3, speed: 5, color: 0xbfeeff, ticks: 34 });
        splash(boss, c, 4);
        boss.sound("CONDUIT_ACTIVATE", 4, 0.8, c);
        boss.sound("TOTEM_USE", 3, 0.8, c);
      }
    },
  },
}));
