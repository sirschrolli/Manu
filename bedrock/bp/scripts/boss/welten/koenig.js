// Der Zerbrochene König, der letzte König der Alten: ein schwebender Riese aus Sternenmarmor über dem Thron der Leere. Seine Hände schweben frei neben
// ihm und führen jeden Angriff aus. Er ruft Splitterwächter, zürnt unter halber Kraft – und lässt, wenn er fällt, die Welt hinter dem Thron aufreißen.
// (ShatteredKingEntity)
import { attack, defineBoss, fx, give, groundY, height, middle, spin, stands, toward, wallAt, width } from "../core/index.js";
import { pose } from "../../core/body.js";
import { t } from "../../core/text.js";
import { flat, rand } from "../../core/vec.js";
import { SKY, STEADY, crash, groundWave, places, rouse } from "./common.js";
import { clearProps, dart } from "./props.js";

const VOICE = "kingdomsatwar:entity.shattered_king", GUARD = "kingdomsatwar:entity.shard_warden";
const VIOLET = 0xb98cff, RIFT = 0xa070ff, DEEP = 0x6a2ce0, HAND = 12;
const angry = boss => boss.phase >= 2, last = boss => boss.phase >= 3;
const heart = boss => boss.point(0, 3.8, 0.35);
/** Gleitet zu einem Punkt (über dem Platz, zwei bis neun Blöcke hoch) und blickt dabei sein Ziel an. */
function hover(boss, wanted, look, speed = 0.24, step = 5) {
  const p = boss.inside(wanted, boss.reach - 8), y = boss.home.y;
  boss.flyTo({ x: p.x, y: Math.max(y + 2, Math.min(y + 9, wanted.y)) + Math.sin(boss.age * 0.06) * 0.12, z: p.z }, speed, 0.12, { turnRate: 0, floor: 1.5 });
  if (look) boss.turnTo(look, step);
}
const before = (boss, at, far, up = 2.5) => {
  const d = toward(at, boss.pos, { x: 0, y: 0, z: 1 });
  return { x: at.x + d.x * far, y: at.y + up, z: at.z + d.z * far };
};
const art = (name, clip, ticks, more) => attack({ name, clip, ticks, cooldown: 0, where: "air", holds: false, steady: true, weight: 1, turn: 0, ...more });
/** Funken aus Leere auf einem Kreis. */
const rim = (boss, at, r, i) => fx.ring(boss.dimension, i % 2 ? "star" : "void", { ...at, y: at.y + 0.15 }, r, { n: 22, up: 0.6, ticks: 9, size: 0.2, color: i % 2 ? 0xffffff : VIOLET, spin: 40 });

/** Faustschlag: Eine Hand steigt über ihr Ziel, ein Kreis warnt – dann schlägt sie herab. Im Zorn folgt sofort die andere. */
const slam = art("slam", undefined, boss => (angry(boss) ? 70 : 34), {
  weight: 2,
  tick(boss, target, i, run) {
    const k = i % 36, p = run.at;
    if (k === 0) {
      run.at = boss.ground(target.location, 2, 12);
      boss.data.left = !boss.data.left;
      boss.gesture(boss.data.left ? "slam_left" : "slam_right");
      fx.circle(boss.dimension, run.at, 3.6, 22, { color: VIOLET });
      return;
    }
    hover(boss, before(boss, p, 5), p, 0.4, 8);
    if (k === 6) boss.sound(`${GUARD}.charge`, 1.6, 0.6, p);
    if (k < 22 && k % 7 === 3) rim(boss, p, 3.2, k % 2);
    if (k === 22) crash(boss, p, 3.6, HAND * 1.45, { away: 0.7, up: 0.9, dust: "void", color: VIOLET, quake: [26, 0.35, 10], sound: [`${GUARD}.slam`, 3, 0.6] });
  },
});

/** Wischhieb: Beide Hände fegen im Bogen vor ihm über den Platz. */
const sweep = art("sweep", "sweep", 30, {
  lands: 16, weight: (boss, target, d) => (d < 9 ? 2 : 0),
  tick(boss, target, i) {
    const l = target.location;
    hover(boss, before(boss, l, i < 16 ? 4 : 6, 2), l, i < 6 || i > 16 ? 0.35 : 0.05, i < 7 ? 9 : 1);        // (sobald der Bogen am Boden liegt, steht er)
    if (i === 8) boss.say("sweep", 2, 0.9);
    const f = boss.forward, a = Math.atan2(f.z, f.x), low = { ...boss.pos, y: boss.ground(boss.pos, 1, 8).y + 0.9 };
    if (i === 6) fx.fan(boss.dimension, { ...low, y: low.y - 0.9 }, f, 80, 8.5, 11, { color: VIOLET, inner: 1.5 });
    if (i !== 16) return;
    fx.sector(boss.dimension, "cloud", low, a - 1.35, a + 1.35, 2, 8, { n: 46, ticks: 8, size: 0.6, grow: 6, color: 0xe8dcff });
    fx.sector(boss.dimension, "star", low, a - 1.35, a + 1.35, 3, 8, { n: 24, ticks: 11, size: 0.3 });
    boss.hit(boss.around(low, 8.5, 5).filter(stands(l => flat(l, boss.pos) < 0.5 || boss.angleTo(l) < 81)), { damage: HAND * 1.15, push: [1.3, 0.45] });
  },
});

/** Kronensplitter: zwei Fächer aus Kristall – mit einem Schlag zurückzuschlagen. */
const volley = art("volley", "volley", 36, {
  tick(boss, target, i) {
    hover(boss, boss.pos, target.location, 0.15);
    if (i === 4) boss.sound(`${GUARD}.charge`, 2, 1.2);
    if (i < 18 && i % 4 === 0) fx.ring(boss.dimension, "star", boss.point(0, 6.4, 0), 1.2, { n: 10, spin: 400, ticks: 7, size: 0.24, color: VIOLET });
    if (i !== 18 && i !== 26) return;
    const from = boss.point(0, 6.5, 0.4), m = middle(target, 0.8), aim = { x: m.x - from.x, y: m.y - from.y, z: m.z - from.z }, n = last(boss) ? 9 : angry(boss) ? 7 : 5;
    for (let k = 0; k < n; k++) shard(boss, from, spin(aim, (k - (n - 1) / 2) * 11 * Math.PI / 180));
    boss.sound(`${GUARD}.shoot`, 2, 0.8);
  },
});
const shard = (boss, from, dir) => dart(boss, "kronensplitter", from, dir, 1.05, {
  damage: HAND * 0.85, cause: "entityAttack", life: 60, deflect: true, spark: "star", color: 0xd8c4ff, afflict: e => give(e, "slowness", 30, 1),
  land(p, at) {
    fx.burst(p.dimension, "star", at, { n: 12, radius: 0.2, speed: 4, color: VIOLET, ticks: 12 });
    boss.sound(`kingdomsatwar:entity.warden_shard.hit`, 1, rand(0.9, 1.2), at);
  },
});

/** Schwerkraftbruch: Alle schweben empor – und stürzen, wenn seine Hände zusammenschlagen. */
const gravity = art("gravity", "gravity", 70, {
  weight: boss => (boss.share > 0.7 ? 0 : angry(boss) ? 2 : 1),
  tick(boss, target, i, run) {
    const { dimension } = boss;
    hover(boss, boss.pos, target.location, 0.15);
    if (i === 10) {
      boss.say("gravity", 3, 1);
      run.lifted = boss.around(boss.home, boss.reach, 14);
      for (const e of run.lifted) {
        give(e, "levitation", 42, 2);
        fx.column(dimension, "void", e.location, 0.7, 2, { n: 16, up: 3, ticks: 18, color: VIOLET });
      }
    }
    if (i > 10 && i < 52 && i % 8 === 0) for (const e of run.lifted) if (e.isValid) fx.ring(dimension, "void", e.location, 0.8, { n: 8, up: 2.4, ticks: 10, size: 0.22, color: VIOLET, spin: 180 });
    if (i !== 52) return;
    boss.sound(`${GUARD}.slam`, 3, 0.5);
    boss.shake(40, 0.5, 14);
    fx.burst(dimension, "star", boss.point(0, 6, 1), { n: 36, radius: 0.8, speed: 7, color: 0xffffff });
    for (const e of boss.around(boss.home, boss.reach, 24)) {
      e.removeEffect("minecraft:levitation");
      boss.fling(e, { x: 0, y: -1.2, z: 0 });
    }
  },
});

/** Ruf der Wächter: Splitterwächter erheben sich aus dem Platz. Sie vergehen mit ihm. */
const summon = art("summon", "summon", 50, {
  weight: 0,
  tick(boss, target, i) {
    hover(boss, boss.pos, target.location, 0.15);
    if (i !== 20) return;
    boss.sound(`${GUARD}.awaken`, 3, 0.8);
    const wanted = Math.min((boss.data.keep?.calls ?? 1) >= 2 ? 3 : 2, 5 - boss.minionCount());
    for (const at of places(boss, wanted, 4.5, 8.5, boss.home)) {
      fx.burst(boss.dimension, "dust", { ...at, y: at.y + 0.5 }, { n: 26, radius: 0.7, speed: 4, color: 0xe8e0ff });
      fx.column(boss.dimension, "void", at, 0.8, 3, { n: 20, up: 3, color: VIOLET });
      const guard = boss.summon("kingdomsatwar:shard_warden", at);
      if (!guard) continue;
      pose(guard, "open");
      boss.after(12, () => rouse(guard, target));
    }
  },
});

/** Sternenstrahl: Aus seinem Herzen fegt ein Strahl in weitem Bogen über den Platz – hinter einer Säule ist man sicher, und wer springt, wenn er kommt, ist darüber. */
const LONG = 26, LOAD = 30;
/**
 * Trifft dieser Strahl (`h`: sein Anfang, `d`: seine Richtung, `far`: so weit kommt er) dieses Wesen? Verglichen wird seine Höhe an der Stelle, wo es steht: Über den Kopf hinweg
 * trifft er nicht, und wer in der Luft ist und die Füße darüber hat, dem fegt er unter ihnen durch. Nah am König ist er schmaler, sonst bräuchte er dort länger, um
 * vorbeizulaufen, als ein Sprung dauert; ganz nah, unter ihm (UNDER), geht er wie in Java über einen hinweg.
 */
const UNDER = 3.5;
function sears(e, { h, d, far }) {
  const l = e.location, long = Math.hypot(d.x, d.z), x = l.x - h.x, z = l.z - h.z, along = (x * d.x + z * d.z) / long;
  if (along < UNDER || along > far * long + 1 || Math.abs(x * d.z - z * d.x) / long > Math.min(0.6 + width(e) * 0.5, along * 0.11)) return false;
  const high = h.y + d.y / long * along - l.y;                    // so hoch über seinen Füßen
  return high < height(e) + 0.2 && high > (e.isOnGround ? -0.5 : 0.1);
}
const beam = art("beam", "beam", 110, {
  phase: 2, cooldown: 200, weight: boss => (last(boss) ? 2 : 1),
  start(boss, target, run) {
    run.from = boss.yaw - 100;
    run.drop = steep(boss, target);
    run.past = [];
  },
  tick(boss, target, i, run) {
    const { dimension } = boss, h = heart(boss);
    boss.vel = { x: boss.vel.x * 0.8, y: (Math.min(boss.pos.y, boss.home.y + 4) - boss.pos.y) * 0.1, z: boss.vel.z * 0.8 };
    if (i === 2) boss.sound(`${GUARD}.charge`, 3, 0.5);
    if (i < LOAD) {
      boss.turnTo(ahead(boss.pos, run.from), 12);
      if (i % 4 === 0) fx.burst(dimension, "void", h, { n: 12, radius: 2.4, speed: -5, drag: 0, ticks: 9, color: VIOLET });
      if (i % 5 === 0) fx.line(dimension, "glow", h, on(h, run.from, run.drop, 15), { n: 26, size: 0.12, ticks: 6, spread: 0.02, color: VIOLET });
      return;
    }
    if (i === LOAD) boss.say("beam", 3, 1);
    const yaw = run.from + (i - LOAD) / (110 - LOAD) * 200;
    boss.yaw = boss.head = yaw;
    if (i % 2) {
      // Er trifft, wenn man ihn bei sich sieht: Gezeichnet wird er an den geraden Ticks, dieser hier ist drei Ticks alt (einen weniger als DELAY: Er braucht länger, um an einem
      // vorbeizulaufen, als eine Welle; mit vier käme im eigenen Spiel wieder herunter, wer rechtzeitig sprang – tests/springen.js)
      const [seen] = run.past;
      if (run.past.length > 1) boss.hit(boss.foes.all().filter(e => sears(e, seen)), { damage: HAND * 0.9, cause: "magic", afflict: e => give(e, "slowness", 30, 1) });
      return;
    }
    if (target.isOnGround) run.drop += Math.max(-0.02, Math.min(0.02, steep(boss, target) - run.drop));   // er senkt den Strahl auf die Entfernung seines Ziels (und folgt keinem Sprung)
    const d = slope(yaw, run.drop), far = wallAt(dimension, h, d, LONG) ?? LONG, end = { x: h.x + d.x * far, y: h.y + d.y * far, z: h.z + d.z * far };
    fx.line(dimension, "glow", h, end, { n: far * 2.6, size: 0.75, ticks: 4, spread: 0.05, color: RIFT });
    fx.line(dimension, "glow", h, end, { n: far * 2.2, size: 0.34, ticks: 4, spread: 0.02, color: 0xffffff });
    if (i % 4 === 0) fx.burst(dimension, "star", end, { n: 7, radius: 0.3, speed: 3, color: VIOLET });
    run.past = [...run.past, { h, d, far }].slice(-2);
  },
});
const ahead = (p, yaw) => ({ x: p.x - Math.sin(yaw * Math.PI / 180) * 9, y: p.y, z: p.z + Math.cos(yaw * Math.PI / 180) * 9 });
/** Neigung des Strahls (Blöcke hinab je Block nach vorn), mit der er sein Ziel an den Füßen streift: Wer im rechten Augenblick springt, entgeht ihm. */
const steep = (boss, target) => Math.max(0.2, Math.min(2.4, (heart(boss).y - target.location.y - 0.2) / Math.max(UNDER, flat(target.location, boss.pos))));
const slope = (yaw, drop) => {
  const a = yaw * Math.PI / 180, l = Math.hypot(1, drop);
  return { x: -Math.sin(a) / l, y: -drop / l, z: Math.cos(a) / l };
};
const on = (h, yaw, drop, far) => {
  const d = slope(yaw, drop);
  return { x: h.x + d.x * far, y: h.y + d.y * far, z: h.z + d.z * far };
};

/** Risse der Leere: Er reißt den Boden auf; aus den Rissen bricht kurz darauf Säule um Säule die Leere hervor. Neben den Rissen ist man sicher. */
const rift = art("rift", "rift", 64, {
  start: (boss, target, run) => void Object.assign(run, { lines: [], hit: new Set() }),
  tick(boss, target, i, run) {
    const { dimension } = boss;
    hover(boss, i < 18 ? before(boss, target.location, 8) : boss.pos, target.location, 0.2, i < 18 ? 5 : 2);
    if (i === 4) boss.say("rift", 3, 1);
    if (i === 18) {
      const o = boss.ground(boss.point(0, 0, 4), 1, 10), l = target.location, d = toward(o, l, boss.forward), n = angry(boss) ? 5 : 3, far = flat(l, o);
      boss.shake(30, 0.35, 10);
      fx.burst(dimension, "dust", { ...o, y: o.y + 0.3 }, { n: 34, radius: 1.2, speed: 5, lift: 2 });
      for (let k = 0; k < n; k++) {
        const s = k - (n - 1) / 2, dir = spin(d, s * 21 * Math.PI / 180), points = [];
        let wobble = 0, y = o.y;
        for (let r = 1; r <= 22; r += 1.6) {
          wobble = Math.max(-1, Math.min(1, wobble + rand(-0.45, 0.45))) * (s === 0 && Math.abs(r - far) < 3 ? 0.35 : 1);
          const p = { x: o.x + dir.x * r - dir.z * wobble, y, z: o.z + dir.z * r + dir.x * wobble }, g = groundY(dimension, p, 1.6, 2.6);
          if (g === undefined || g > y + 1.1) break;                  // eine Säule, Wand oder Kante
          points.push({ ...p, y: (y = g) });
        }
        if (points.length > 1) run.lines.push([{ ...o }, ...points]);
      }
      for (const line of run.lines) {
        for (let j = 3; j < line.length + 2; j += 3) fx.line(dimension, "glow", up(line[j - 3]), up(line[Math.min(j, line.length - 1)]), { n: 20, size: 0.3, ticks: 20 + j, spread: 0.1, color: RIFT });
        for (let j = 2; j < line.length; j += 3) fx.flat(dimension, "cracks", line[j], 0.6, 1.9, 24 + j, { color: RIFT, angle: j * 70 });
      }
    }
    const k = i - 36;
    if (k < 0) return;
    for (const line of run.lines) {
      const p = line[k + 1];
      if (!p) continue;
      fx.stand(dimension, "pillar", p, { width: 2, height: 4.5, ticks: 13, color: DEEP, glow: true, alpha: 0.95 });
      if (k % 2 === 0) fx.burst(dimension, "void", { ...p, y: p.y + 0.6 }, { n: 8, radius: 0.4, speed: 4, lift: 3, color: VIOLET });
      if (k === 0) boss.sound(`${VOICE}.erupt`, 2.5, rand(0.9, 1.1), p);
      boss.hit(boss.around(p, 1.55, 4).filter(e => e.location.y > p.y - 0.6), { damage: HAND * 0.95, once: run.hit, cause: "magic", push: [0, 1.05], afflict: e => give(e, "slowness", 40, 1) });
    }
  },
});
const up = p => ({ x: p.x, y: p.y + 0.12, z: p.z });

/** Leerenbeben: Beide Fäuste fahren in den Boden, Ringe aus Leere rollen über den ganzen Platz. Darüber springen! */
const quake = art("quake", "quake", 74, {
  start: (boss, target, run) => void (run.hit = new Set()),
  tick(boss, target, i, run) {
    hover(boss, i < 20 ? before(boss, target.location, 6) : { ...boss.pos, y: boss.home.y + 2.5 }, i < 14 ? target.location : undefined, i < 14 ? 0.24 : 0.08);
    if (i === 1) boss.say("quake", 4, 1);
    if (i === 14) {
      run.at = boss.ground(boss.point(0, 0, 3.5), 1, 10);
      fx.circle(boss.dimension, run.at, 3, 9, { color: VIOLET });
    }
    const k = (i - 22) / 10;
    if (k < 0 || !Number.isInteger(k) || k >= (angry(boss) ? 4 : 3)) return;
    const hit = new Set();
    if (k === 0) {
      boss.shake(48, 0.9, 18);
      fx.blast(boss.dimension, { ...run.at, y: run.at.y + 0.4 });
      fx.burst(boss.dimension, "void", { ...run.at, y: run.at.y + 0.4 }, { n: 50, radius: 1.4, speed: 7, color: VIOLET });
      boss.hit(boss.around(run.at, 2.5, 2.5), { damage: HAND * 1.1, push: [0, 0.6], once: hit });
    } else boss.shake(40, 0.4, 8);
    boss.sound(`${GUARD}.slam`, k ? 2.5 : 4, k ? 0.6 + k * 0.08 : 0.5, run.at);
    groundWave(boss, run.at, { from: 1.2, to: 24, speed: 0.55, damage: HAND * 0.8, up: 0.45, out: 0.75, cause: "magic", color: VIOLET, sprite: "void", hit, tall: 0.9 });
  },
});

/** Königssturz: Unter dir glimmt ein großer Kreis, er steigt hoch darüber auf – und stürzt mit seinem ganzen Gewicht hinein. */
const RISE = 11;
const fall = art("crash", "crash", 56, {
  start(boss, target, run) {
    run.at = boss.ground(target.location, 2, 12);
    fx.circle(boss.dimension, run.at, 4, 34, { color: VIOLET });
    boss.say("roar", 2.5, 1.25);
  },
  tick(boss, target, i, run) {
    const { at } = run, { pos, dimension } = boss;
    if (i < 30) {
      const d = { x: at.x - pos.x, y: at.y + RISE - pos.y, z: at.z - pos.z }, l = Math.hypot(d.x, d.y, d.z), f = l < 0.05 ? 0 : Math.min(0.75, l * 0.2) / l;
      boss.vel = { x: d.x * f, y: d.y * f, z: d.z * f };
      if (i % 6 === 0) rim(boss, at, 4, i / 6);
      if (i === 22) boss.sound(`${GUARD}.charge`, 3, 0.5);
      if (i >= 20 && i % 3 === 0) fx.burst(dimension, "void", boss.center, { n: 14, radius: 3, speed: -6, drag: 0, ticks: 9, color: VIOLET });
      return;
    }
    if (i < 34) {
      boss.vel = { x: (at.x - pos.x) * 0.6, y: -Math.max((pos.y - at.y) / (34 - i), 0.6), z: (at.z - pos.z) * 0.6 };
      return void fx.burst(dimension, "star", boss.point(0, 4, 0), { n: 8, radius: 1, speed: 1, color: 0xffffff });
    }
    if (i === 34) {
      const hit = new Set();
      boss.vel = { x: 0, y: 0, z: 0 };
      boss.shake(44, 0.9, 16);
      fx.blast(dimension, { ...at, y: at.y + 0.6 }, true);
      crash(boss, at, 4, HAND * 1.7, { away: 1.1, up: 0.9, dust: "void", color: VIOLET, quake: null, sound: [`${VOICE}.quake`, 4, 0.7], once: hit });
      groundWave(boss, at, { from: 4, to: 14.8, speed: 0.6, damage: HAND * 0.7, up: 0.45, out: 0.75, cause: "magic", color: VIOLET, sprite: "void", hit, tall: 0.9 });
      return;
    }
    if (i > 42) hover(boss, { ...pos, y: at.y + 2.5 }, target.location);
    else boss.stop();
  },
});

/** Unter 70, 45 und 20 von hundert ruft er seine Wächter. */
function calls(boss) {
  const keep = (boss.data.keep ??= {}), limit = [0.7, 0.45, 0.2][keep.calls ?? 0];
  if (limit === undefined || boss.share >= limit || boss.attack || !boss.target) return;
  keep.calls = (keep.calls ?? 0) + 1;
  boss.dirty = true;
  boss.force("summon");
}

defineBoss("kingdomsatwar:shattered_king", {
  name: "boss.kingdomsatwar.void", title: "boss.kingdomsatwar.void.title", bar: "void", music: "dark", element: "void", color: 0xd8c4ff, voice: VOICE,
  reach: 32, tall: 24, keen: true, phases: [0.5, 0.25], pause: boss => (last(boss) ? [14, 28] : angry(boss) ? [20, 34] : [30, 48]), chain: false, patience: 600, xp: 500, ...STEADY,
  attacks: [slam, volley, rift, quake, fall, sweep, gravity, beam, summon],
  move(boss, target) {
    boss.setMode("air");
    hover(boss, before(boss, target.location, 6), target.location);
    calls(boss);
  },
  onPhase(boss, phase) {
    if (phase !== 2) return;
    boss.say("roar", 4, 0.85);
    boss.shake(48, 1.2, 40);
    fx.burst(boss.dimension, "void", heart(boss), { n: 90, radius: 2.5, speed: 9, color: VIOLET, ticks: 24 });
    boss.announce("§d", t("message.kingdomsatwar.shattered_king.wrath"));
    boss.idle = 30;
  },
  fury: { element: "void", attacks: ["lines", "rain"], voice: "roar" }, sky: SKY.void,
  linger: boss => hover(boss, { ...boss.home, y: boss.home.y + 5 }),
  onReset: boss => void (boss.data.keep = undefined),
  tick(boss) {
    if (boss.state === "sleep" || boss.age % 5) return;
    const f = boss.forward, h = heart(boss);
    fx.burst(boss.dimension, "star", { x: h.x + f.x * 0.4, y: h.y, z: h.z + f.z * 0.4 }, { n: 2, radius: 0.3, speed: 0.4, size: 0.2, ticks: 18, color: angry(boss) ? RIFT : 0xffffff });
    if (boss.age % 10 === 0) fx.burst(boss.dimension, "void", boss.point(rand(-1.2, 1.2), rand(0, 1.4), rand(-1, 1)), { n: 2, radius: 0.4, speed: 0.3, lift: -0.8, ticks: 20, size: 0.24, color: DEEP });
  },

  // Die Trümmer fliegen von allen Seiten zusammen, Leib, Hände und Krone fügen sich – dann ein Schrei
  awaken: {
    ticks: 74,
    start(boss) {
      boss.setMode("air");
      boss.gesture("awaken");
      boss.say("awaken", 4, 1);
    },
    tick(boss, i) {
      const { dimension } = boss, c = boss.point(0, 3, 0);
      boss.vel = { x: 0, y: 0.035, z: 0 };
      if (i % 5 === 0) {
        fx.burst(dimension, "void", c, { n: 16, radius: 9, speed: -11, drag: 0, ticks: 15, color: VIOLET });
        fx.burst(dimension, "dust", c, { n: 12, radius: 7, speed: -8, drag: 0, ticks: 15, size: 0.5, color: 0xf0ecff });
      }
      const near = boss.foes.all()[0];
      if (near) boss.turnTo(near.location, 4);
      if (i !== 56) return;
      boss.say("roar", 4, 0.9);
      boss.shake(60, 0.6, 30);
      fx.burst(dimension, "star", c, { n: 60, radius: 1.6, speed: 7, ticks: 22 });
      fx.wave(dimension, boss.ground(boss.pos, 1, 8), 1, 12, 14, { color: VIOLET, sprite: "void" });
    },
  },
  goHome(boss) {
    boss.setMode("air");
    hover(boss, { ...boss.home, y: boss.home.y + 3 });
    if (boss.stateTicks > 60) boss.setState("slumber");
  },
  // Niemand mehr auf dem Platz: Er zerfällt wieder zu Trümmern
  slumber: {
    ticks: 50, vanish: true,
    tick(boss, i) {
      if (i === 1) boss.say("death", 2, 1.3);
      if (i % 4 === 0) fx.burst(boss.dimension, "dust", boss.point(0, 6 - i / 10, 0), { n: 12, radius: 1.4, speed: 3, size: 0.5, color: 0xf0ecff });
      if (i === 46) fx.burst(boss.dimension, "void", boss.center, { n: 90, radius: 1.8, speed: 6, color: VIOLET, ticks: 24 });
    },
  },
  onFall(boss) {
    boss.setMode("air");
    clearProps(boss);
    boss.gesture("gravity");
  },
  // Stück für Stück zerfällt er; der Thron bleibt leer
  death: {
    ticks: 80,
    tick(boss, i) {
      const { dimension } = boss, c = boss.point(0, 3, 0);
      boss.vel = { x: 0, y: 0.01, z: 0 };
      if (i === 1) boss.say("death", 4, 1);
      if (i === 40) boss.dismiss();
      if (i % 4 === 0) {
        fx.burst(dimension, "dust", c, { n: 16, radius: 1.8, speed: 4, size: 0.55, color: 0xf0ecff });
        fx.burst(dimension, "void", c, { n: 8, radius: 1.5, speed: 2, color: VIOLET });
      }
      if (i % 16 === 0) boss.shake(40, 0.3, 8);
      if (i !== 77) return;
      boss.shake(60, 0.8, 30);
      fx.blast(dimension, c, true);
      fx.burst(dimension, "star", c, { n: 90, radius: 2, speed: 11, ticks: 28 });
      fx.burst(dimension, "void", c, { n: 90, radius: 2.4, speed: 8, color: VIOLET, ticks: 30 });
    },
  },
});
