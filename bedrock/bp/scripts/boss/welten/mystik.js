// MissMystik, die Feen-Zauberkünstlerin: Einst unterhielt sie den Feenhof; seit das Siegel zerbrach, sind ihre Tricks gefährlich geworden. Sie wartet im
// Großen Zauberzylinder ihrer Bühne und schwebt dann in weiten Kreisen um ihr Publikum – Karten, Lichttauben, Spiegelbilder, der Hut, der alles
// verschlingt, und zuletzt das große Finale: Deckung suchen! (MissMystikEntity)
import { attack, clear, defineBoss, fx, give, groundY, middle, phased, stands, toward, unit } from "../core/index.js";
import { play, pose } from "../../core/body.js";
import { t } from "../../core/text.js";
import { dist, flat, rand, randInt } from "../../core/vec.js";
import { STEADY, SKY, conceal, confetti, count, did, flash, once, reveal, shine, since } from "./common.js";
import { clearProps, dart, prop, propsOf } from "./props.js";

const VOICE = "kingdomsatwar:entity.miss_mystik", MAGIC = 0xc88cff, GOLD = 0xffd86a, SMOKE = 0x6a4a9a, PINK = 0xff9ae6;
const SUITS = ["heart", "spade", "diamond", "club"];
const encore = boss => boss.phase >= 2;
const scaled = (boss, damage) => (encore(boss) ? damage * 1.2 : damage);
const slow = (boss, f = 0.8) => void (boss.vel = { x: boss.vel.x * f, y: boss.vel.y * f, z: boss.vel.z * f });
const hand = boss => boss.point(0.5, 1.9, 0.5), wand = boss => boss.point(-0.45, 1.6, 0.9);
/** Eine Stelle am Boden unter ihrem Ziel, wo es in `ticks` Ticks sein wird. */
const lead = (target, ticks = 0) => {
  const l = target.location, v = target.getVelocity();
  return { x: l.x + v.x * ticks, y: l.y, z: l.z + v.z * ticks };
};
const smoke = (boss, at = boss.center, n = 50) => fx.burst(boss.dimension, "smoke", at, { n, radius: 0.9, speed: 1.4, lift: 0.8, size: 0.8, ticks: 24, color: SMOKE });

/** Eine Zauberkarte wirbelt flach dahin und zerplatzt beim Treffer in Funken. */
const card = (boss, from, dir, speed, damage, suit = randInt(0, 3)) => dart(boss, "mystik_card", from, dir, speed, {
  kind: "wurfkarte", damage, look: suit, life: 70, size: 0.25, push: [0.25, 0.08], spark: "star", color: MAGIC, sound: [`${VOICE}.card_hit`, 0.9, rand(1, 1.3)],
  land: (p, at) => fx.burst(p.dimension, "star", at, { n: 8, radius: 0.15, speed: 3, size: 0.2, color: 0xf0c8ff, ticks: 12 }),
});
/** Ein Fächer aus `n` Karten, `spread` Grad nach jeder Seite. */
function fan(boss, target, n, spread) {
  const from = hand(boss), aim = middle({ location: lead(target, dist(from, target.location) / 1.15), getAABB: () => target.getAABB() });
  const d = unit({ x: aim.x - from.x, y: aim.y - from.y, z: aim.z - from.z }), a = Math.atan2(d.z, d.x), l = Math.hypot(d.x, d.z);
  for (let i = 0; i < n; i++) {
    const b = a + (n === 1 ? 0 : (i / (n - 1) - 0.5) * 2 * spread * Math.PI / 180);
    card(boss, from, { x: Math.cos(b) * l, y: d.y, z: Math.sin(b) * l }, 1.15, scaled(boss, 5));
  }
  boss.say("card_throw", 2, rand(1, 1.1));
}

/** In sechs bis neun Blöcken Abstand kreist sie um ihr Publikum, zwei bis vier Blöcke über dem Boden, sanft auf und ab. */
function hover(boss, target) {
  const l = target.location, { data } = boss;
  data.orbit = (data.orbit ?? rand(0, 6.28)) + (encore(boss) ? 0.026 : 0.018);
  // (nie bis an ihre Leine: Steht ihr Gegner am Rand der Insel, zieht sie ihre Kreise nach innen)
  const r = 7.5 + Math.sin(boss.age * 0.021) * 1.5, at = boss.inside({ x: l.x + Math.cos(data.orbit) * r, y: l.y, z: l.z + Math.sin(data.orbit) * r }, boss.def.leash - 4);
  if (boss.age % 4 === 0 || data.floor === undefined) data.floor = groundY(boss.dimension, { ...at, y: l.y + 3 }, 3, 12) ?? l.y;
  boss.flyTo({ ...at, y: Math.max(data.floor, l.y) + 2.6 + Math.sin(boss.age * 0.07) * 0.7 }, encore(boss) ? 0.45 : 0.36, 0.1, { turnRate: 0, floor: 1 });
  boss.turnTo(l, 10);
}
const art = (name, n, ticks, { start, ...more }) => attack({
  name, clip: `attack_${n}`, ticks, cooldown: 0, where: "air", holds: false, steady: true, again: false, weight: 1, turn: ticks, turnRate: 10,
  start(boss, target, run) {
    count(boss, name);
    start?.(boss, target, run);
  },
}, more);

/** Kartenfächer: fünf leuchtende Karten im Bogen, in der Zugabe sieben und gleich noch drei. */
const cards = art("cards", 2, 34, {
  weight: 2, turnRate: 12,
  tick(boss, target, i) {
    slow(boss);
    if (i === 4) boss.say("card_trick", 1.5, 1.6);
    if (i < 14 && i % 4 === 0) fx.burst(boss.dimension, "star", hand(boss), { n: 4, radius: 0.35, speed: -0.6, color: MAGIC, ticks: 9 });
    if (i === 14) fan(boss, target, encore(boss) ? 7 : 5, encore(boss) ? 30 : 24);
    if (i === 23 && encore(boss)) fan(boss, target, 3, 10);
  },
});

/** Lichttauben: ein Fingerschnippen, sie flattern auf, kreisen – und stürzen sich nacheinander auf ihr Ziel. Zur Seite springen hilft. */
const doves = art("doves", 3, 46, {
  weight: boss => (propsOf(boss, "taube").length > 3 ? 0 : encore(boss) ? 2 : 1),
  tick(boss, target, i) {
    slow(boss);
    if (i < 12 && i % 3 === 0) fx.burst(boss.dimension, "star", wand(boss), { n: 3, radius: 0.1, speed: 0.6, size: 0.24, color: 0xffffff });
    if (i !== 12) return;
    const n = encore(boss) ? 8 : 6, c = hand(boss);
    boss.say("doves", 2.5, 1);
    confetti(boss.dimension, { ...c, y: c.y + 0.4 }, 24, 0.3, 4);
    for (let k = 0; k < n; k++) {
      const a = k * Math.PI * 2 / n + rand(0, 0.3);
      dove(boss, target, { x: c.x + Math.cos(a) * 0.6, y: c.y + 0.4 + rand(0, 0.4), z: c.z + Math.sin(a) * 0.6 }, { x: Math.cos(a) * 0.45, y: 0.3 + rand(0, 0.2), z: Math.sin(a) * 0.45 }, 14 + k * 3);
    }
  },
});
function dove(boss, target, at, v, hunt) {
  const poof = p => {
    fx.burst(p.dimension, "star", p.at, { n: 10, radius: 0.2, speed: 2, color: 0xffffff, ticks: 14 });
    fx.burst(p.dimension, "cloud", p.at, { n: 4, radius: 0.2, speed: 0.8, size: 0.3 });
    p.remove();
  };
  prop(boss, "light_dove", at, {
    kind: "taube", life: 110, v, end: poof,
    tick(p, i) {
      const { v } = p;
      if (i < hunt || !target.isValid) Object.assign(v, { x: v.x * 0.9 - v.z * 0.06, y: v.y * 0.9 + 0.012, z: v.z * 0.9 + v.x * 0.06 });
      else {
        const m = middle(target, 0.75), d = unit({ x: m.x - p.at.x, y: m.y - p.at.y, z: m.z - p.at.z });
        for (const k of ["x", "y", "z"]) v[k] += (d[k] * 0.62 - v[k]) * 0.12;
      }
      p.fly(v);
      p.aim(v, true);
      if (i % 4 === 0) fx.burst(p.dimension, "star", p.at, { n: 1, radius: 0.1, speed: 0.2, size: 0.18, color: 0xf4ecff });
      const struck = boss.foes.all().find(e => dist(middle(e), p.to) < 1.15);
      if (struck) {
        boss.hit([struck], { damage: scaled(boss, 3), cause: "magic", afflict: e => give(e, "glowing", 80, 0) });
        return poof(p);
      }
      const block = i > 6 && p.dimension.getBlock(p.to);
      if (block && !block.isAir && !block.isLiquid && groundY(p.dimension, p.to, 0.4, 1) !== undefined) poof(p);
    },
  });
}

/** Verschwindetrick: eine Rauchwolke, und sie ist fort. Funken zeigen, wo sie wiederkommt – hinter ihrem Ziel, den Zauberstab voran. Zehn Ticks vor dem Stich steht
 *  der Ort fest und trägt einen Ring: Wer dann losläuft, ist weg. */
const vanish = art("vanish", 4, 46, {
  turn: 0, weight: (boss, target, d) => (d > 7 || Math.random() < 0.5 ? 1 : 0),
  tick(boss, target, i, run) {
    const { dimension } = boss;
    if (i < 9) {
      slow(boss, 0.7);
      boss.yaw += 30;
      return;
    }
    if (i === 9) {
      boss.say("vanish", 2.5, 1);
      smoke(boss);
      confetti(dimension, boss.point(0, 1.5, 0), 30, 0.5, 4);
      conceal(boss);
      boss.vel = { x: 0, y: 0, z: 0 };
    }
    if (i === 21 && run.at) fx.circle(dimension, boss.ground(run.at, 2, 6), 3.4, 10, { color: MAGIC });
    if (i < 27) {
      const look = target.getViewDirection(), back = toward({ x: 0, z: 0 }, { x: -look.x, z: -look.z }, boss.forward), l = target.location;
      const at = { x: l.x + back.x * 2.4, y: l.y + 1, z: l.z + back.z * 2.4 };
      if (i < 21 || !run.at) run.at = { ...at, y: (groundY(dimension, at, 2, 6) ?? l.y) + 0.6 };
      if (i >= 17 && i % 2 === 1) {
        fx.column(dimension, "star", run.at, 0.35, 1.8, { n: 8, up: 0.6, size: 0.22, color: GOLD, ticks: 8 });
        fx.burst(dimension, "star", { ...run.at, y: run.at.y + 1.2 }, { n: 4, radius: 0.4, speed: 0.3, color: MAGIC });
      }
      return;
    }
    if (i === 27) {
      boss.place(run.at);
      boss.turnTo(target.location, 360);
      conceal(boss, "all", false);
      boss.say("reappear", 2.5, 1);
      confetti(dimension, boss.point(0, 1.5, 0), 40, 0.5, 4);
      flash(dimension, boss.point(0, 1.4, 0), 0xe8b8ff);
      return;
    }
    slow(boss, 0.6);
    boss.turnTo(target.location, 20);
    if (i !== 31) return;
    const tip = wand(boss), f = boss.forward;
    fx.burst(dimension, "star", tip, { n: 14, radius: 0.2, speed: 4, color: 0xffffff });
    const n = boss.hit(boss.around(tip, 2.4, 2.4), { damage: scaled(boss, 10), afflict: e => give(e, "slowness", 30, 1) || boss.fling(e, { x: f.x * 1.2, y: 0.35, z: f.z * 1.2 }) });
    if (n) boss.say("stab", 1.8, 1.3);
  },
  stop: boss => conceal(boss, "all", false),
});

/** Spiegelkabinett: Plötzlich schweben vier MissMystiks um ihr Ziel (Zugabe: fünf), eine ist echt. Wer sie trifft, entlarvt alle. */
const mirrors = art("mirrors", 5, 38, {
  turn: 0, weight: boss => (since(boss, "mirrors") > 3 && !propsOf(boss, "bild").length ? 1 : 0),
  tick(boss, target, i) {
    const { dimension } = boss;
    slow(boss, 0.7);
    if (i < 18) {
      boss.yaw += 20;
      if (i % 3 === 0) fx.ring(dimension, "star", boss.center, 1.1, { n: 10, spin: 240, height: 1.6, ticks: 9, size: 0.2, color: 0xffffff });
      if (i === 4) boss.say("mirrors", 2.5, 1);
      return;
    }
    if (i > 18) return void boss.turnTo(target.location, 10);
    const n = encore(boss) ? 5 : 4, mine = randInt(0, n - 1), base = rand(0, Math.PI * 2), l = target.location;
    smoke(boss, boss.center, 30);
    for (let k = 0; k < n; k++) {
      const a = base + k * Math.PI * 2 / n, spot = { x: l.x + Math.cos(a) * 7, y: l.y + 2, z: l.z + Math.sin(a) * 7 };
      const at = { ...spot, y: (groundY(dimension, spot, 2, 8) ?? l.y) + 2.2 };
      confetti(dimension, { ...at, y: at.y + 1.4 }, 16, 0.4, 3);
      fx.column(dimension, "star", at, 0.4, 2.4, { n: 10, up: 0.8, color: 0xffffff });
      if (k === mine) {
        boss.place(at);
        boss.data.orbit = a;
        boss.turnTo(l, 360);
      } else image(boss, target, at, a);
    }
  },
});
function image(boss, target, at, angle) {
  let next = randInt(30, 60), thrown = 0;
  const p = prop(boss, "mystik_image", at, {
    kind: "bild", life: 240, end: shatter, v: { x: 0, y: 0, z: 0 }, orbit: angle,
    tick(p, i) {
      if (!target.isValid) return shatter(p);
      const l = target.location, { v } = p;
      p.orbit += encore(boss) ? 0.022 : 0.016;
      const to = { x: l.x + Math.cos(p.orbit) * 7, y: Math.max(p.floor ?? l.y, l.y) + 2.2 + Math.sin(i * 0.08) * 0.4, z: l.z + Math.sin(p.orbit) * 7 };
      if (i % 8 === 1) p.floor = groundY(p.dimension, { ...to, y: l.y + 3 }, 3, 10) ?? l.y;
      for (const k of ["x", "y", "z"]) v[k] += (Math.max(-0.4, Math.min(0.4, (to[k] - p.at[k]) * 0.2)) - v[k]) * 0.12;
      p.fly(v);
      p.aim(middle(target, 0.8));
      if (--next <= 0) {
        next = (encore(boss) ? 40 : 55) + randInt(0, 25);
        thrown = i;
        play(p.entity, "attack_2", { quiet: true, stop: "query.anim_time > 1.5" });
      }
      if (thrown && i === thrown + 14) {
        const from = { ...p.at, y: p.at.y + 1.9 }, m = middle(target);
        card(boss, from, { x: m.x - from.x, y: m.y - from.y, z: m.z - from.z }, 1.15, 3);
        boss.sound(`${VOICE}.card_throw`, 1.2, 1.2, p.at);
      }
    },
    hit(p, { attacker }) {
      shatter(p, true);
      if (!attacker?.isValid || dist(attacker.location, p.at) > 6 || !boss.foes.is(attacker)) return;
      boss.hit([attacker], { damage: 3, push: [0.9, 0.35], from: p.at, cause: "magic" });
    },
  });
  if (p) pose(p.entity, "flap");
}
/** Zerspringt wie ein Spiegel. */
function shatter(p, loud = false) {
  const c = { ...p.at, y: p.at.y + 1.4 };
  fx.burst(p.dimension, "star", c, { n: 26, radius: 0.7, speed: 4, color: 0xffffff, ticks: 16 });
  confetti(p.dimension, c, loud === true ? 28 : 12, 0.4, 4);
  if (loud === true) p.boss.sound(`${VOICE}.mirrors`, 2, 1.5, p.at);
  p.remove();
}

/** Hut-Trick: Der Zylinder landet kopfüber, wächst und saugt alles in sich hinein – ein Knall wirft alle in die Luft, acht Karten fliegen heraus. */
const PULL = 7.5, BURST = 48;
const hatTrick = art("hat", 6, 110, {
  turnRate: 8,
  tick(boss, target, i, run) {
    if (i < 12) return slow(boss, 0.7);
    if (i === 12) {
      const from = boss.point(0, 2.5, 0), land = boss.ground(lead(target, 10), 2, 10);
      conceal(boss, "hat");
      boss.say("hat_throw", 2, 1);
      run.hat = throwHat(boss, from, land);
      return;
    }
    hover(boss, target);
    if (encore(boss) && i % 30 === 0) fan(boss, target, 1, 0);
    if (!run.hat?.valid) boss.endAttack();
  },
  stop(boss, run) {
    run.hat?.remove();
    conceal(boss, "hat", false);
    fx.burst(boss.dimension, "star", boss.point(0, 2.6, 0), { n: 10, radius: 0.3, speed: 1, color: MAGIC });
  },
});
const throwHat = (boss, from, land) => prop(boss, "magic_hat", from, {
  kind: "hut", life: 240,
  tick(p, i) {
    const { dimension } = p;
    if (i <= 16) {                                       // im Bogen, sich überschlagend
      const k = i / 16;
      p.go({ x: from.x + (land.x - from.x) * k, y: from.y + (land.y - from.y) * k + Math.sin(k * Math.PI) * 3, z: from.z + (land.z - from.z) * k });
      if (i % 3 === 0) fx.burst(dimension, "star", p.at, { n: 2, radius: 0.2, speed: 0.3, color: MAGIC });
      if (i < 16) return;
      p.stage(1);
      boss.sound(`${VOICE}.vortex`, 2.5, 1, land);
      fx.flat(dimension, "circle", land, PULL * 0.5, PULL, BURST, { color: MAGIC, spin: 160, alpha: 0.9 });
      fx.circle(dimension, land, 3.8, BURST, { color: PINK });
      return;
    }
    const s = i - 16;
    if (s < BURST) {
      for (const e of boss.around(land, PULL, 3)) {
        const d = flat(e.location, land);
        if (d < 0.4) continue;
        const f = (0.035 + 0.05 * (1 - d / PULL) + s * 0.0008) / d;
        boss.fling(e, { x: (land.x - e.location.x) * f, y: 0, z: (land.z - e.location.z) * f });
      }
      if (s % 5 === 0) {
        fx.ring(dimension, "star", { ...land, y: land.y + 0.3 }, PULL * 0.95, { n: 24, grow: -14 - s * 0.1, spin: 160 + s * 3, up: 1, ticks: 11, size: 0.24, color: s % 2 ? MAGIC : PINK });
        fx.flat(dimension, "swirl", land, 4.5, 3.4, 7, { color: MAGIC, spin: -300 - s * 8, alpha: 0.7 });
      }
      return;
    }
    if (s === BURST) {
      const c = { ...land, y: land.y + 0.8 };
      boss.sound(`${VOICE}.tada`, 3, 1.4, land);
      confetti(dimension, c, 80, 0.5, 9);
      flash(dimension, c, PINK, 3.4);
      fx.wave(dimension, land, 0.5, 4.6, 7, { color: PINK, sprite: "star" });
      boss.hit(boss.around(land, 4.1, 2.8), { damage: scaled(boss, 8), cause: "magic", afflict: e => boss.fling(e, { x: 0, y: 1.05, z: 0 }) });
      for (let k = 0; k < 8; k++) card(boss, c, { x: Math.cos(k * Math.PI / 4), y: 0.06, z: Math.sin(k * Math.PI / 4) }, 0.8, 4, k % 4);
      return;
    }
    if (s < 54) return;
    if (s === 54) {
      p.stage(0);
      boss.sound(`${VOICE}.hat_throw`, 1.5, 1.3, land);
    }
    const head = boss.point(0, 2.6, 0), d = { x: head.x - p.at.x, y: head.y - p.at.y, z: head.z - p.at.z }, l = Math.hypot(d.x, d.y, d.z), f = Math.min(1.1, 0.3 + (s - 54) * 0.06) / l;
    if (l < 1) return p.remove();
    p.fly({ x: d.x * f, y: d.y * f, z: d.z * f });
  },
});

/** Schwerterkiste: eine Kiste aus Licht, ringsum acht Schwerter – hinaus, bevor sie zustoßen! In der Zugabe zwei Kisten. */
const swords = art("swords", 7, 56, {
  tick(boss, target, i, run) {
    slow(boss);
    const { dimension } = boss;
    if (i === 6) {
      const l = target.location, side = () => (Math.random() < 0.5 ? 3.5 : -3.5);
      const other = boss.foes.all().find(e => e.id !== target.id && flat(e.location, l) < 16);
      run.boxes = [l, ...(encore(boss) ? [other?.location ?? { x: l.x + side(), y: l.y, z: l.z + side() }] : [])].map(p => boss.ground(p, 2, 10));
      boss.say("swords", 2.5, 1);
      run.boxes.forEach(box => {
        prop(boss, "lichtkiste", box, { kind: "kiste", life: 28, tick: (p, k) => k === 17 && p.stage(1) });
        for (let k = 0; k < 8; k++) {
          const a = k * Math.PI / 4 + Math.PI / 8, up = 1 + (k % 2) * 0.7, from = { x: box.x + Math.cos(a) * 3.4, y: box.y + up, z: box.z + Math.sin(a) * 3.4 };
          const s = prop(boss, "magic_sword", from, {
            kind: "schwert", life: 38,
            tick(p, n) {
              const f = Math.max(0, Math.min(1, (n - 26) / 3)) * 0.82;
              p.go({ x: from.x + (box.x - from.x) * f, y: from.y, z: from.z + (box.z - from.z) * f });
            },
            end: p => fx.burst(p.dimension, "star", p.at, { n: 5, radius: 0.3, speed: 1, color: MAGIC }),
          });
          s?.aim({ ...box, y: from.y });
        }
      });
    }
    if (i !== 32 || !run.boxes) return;
    boss.sound(`${VOICE}.stab`, 3, 0.9, run.boxes[0]);
    const struck = new Set();
    for (const box of run.boxes) {
      flash(dimension, { ...box, y: box.y + 1.2 }, 0xd8b8ff, 3);
      fx.burst(dimension, "star", { ...box, y: box.y + 1.2 }, { n: 30, radius: 0.6, speed: 6, color: GOLD });
      boss.hit(boss.foes.all().filter(stands(l => Math.abs(l.x - box.x) < 1.9 && Math.abs(l.z - box.z) < 1.9 && l.y > box.y - 0.6 && l.y < box.y + 3.2)), { damage: scaled(boss, 13), once: struck, cause: "magic" });
    }
  },
});

/** Rampenlicht (Zugabe): Drei Lichtkegel jagen ihre Zuschauer, etwas langsamer, als man rennt – ein Ring warnt, dann brennen sie zu und blenden. */
const spotlight = art("spotlight", 8, 112, {
  phase: 2, turnRate: 8,
  tick(boss, target, i, run) {
    const { home, dimension } = boss, l = target.location, stage = boss.data.stage;
    const over = stage ? { x: home.x, y: Math.max(home.y, l.y) + 5, z: home.z + 4 } : { x: l.x + boss.forward.x * -6, y: l.y + 6, z: l.z + boss.forward.z * -6 };
    boss.flyTo(over, 0.4, 0.1, { turnRate: 0, floor: 2 });
    if (i === 4) {
      boss.say("spotlight", 3, 1);
      const seen = boss.around(boss.pos, 28, 24).filter(e => e.typeId === "minecraft:player" || e.id === target.id), watchers = seen.length ? seen : [target];
      run.spots = [0, 1, 2].map(k => {
        const who = watchers[k % watchers.length].location, a = rand(0, Math.PI * 2), at = boss.ground({ x: who.x + Math.cos(a) * 5, y: who.y, z: who.z + Math.sin(a) * 5 }, 3, 10);
        const spot = { at, cone: prop(boss, "lichtkegel", at, { kind: "kegel", life: 120, tick: p => p.go(spot.at) }) };
        return spot;
      });
    }
    run.spots?.forEach((spot, k) => {
      const strike = 44 + k * 20;
      if (i < strike - 14) {
        const who = boss.foes.all().filter(e => flat(e.location, spot.at) < 24).sort((a, b) => flat(a.location, spot.at) - flat(b.location, spot.at))[0] ?? target;
        const d = flat(who.location, spot.at), step = Math.min(d, encore(boss) ? 0.2 : 0.17);
        if (d > 0.02) spot.at = { x: spot.at.x + (who.location.x - spot.at.x) / d * step, y: spot.at.y, z: spot.at.z + (who.location.z - spot.at.z) / d * step };
        if (i % 4 === k) {
          spot.at = boss.ground({ ...spot.at, y: spot.at.y + 0.5 }, 2.5, 8);
          fx.flat(dimension, "glow", spot.at, 2.1, 2.1, 5, { color: 0xffe9b0, alpha: 0.55, sink: 0.3 });
        }
      } else if (i === strike - 14) fx.circle(dimension, spot.at, 1.9, 14, { color: 0xffe89a, sprite: "star" });
      else if (i === strike) {
        boss.sound(`${VOICE}.firework`, 2.5, 1.3, spot.at);
        fx.pillar(dimension, spot.at, 1.9, 12, 9, 0xfff0c8);
        fx.burst(dimension, "star", { ...spot.at, y: spot.at.y + 1 }, { n: 36, radius: 0.8, speed: 5, color: 0xfff6d8 });
        confetti(dimension, { ...spot.at, y: spot.at.y + 1 }, 20, 0.5, 5);
        boss.hit(boss.around(spot.at, 2.1, 3.2), { damage: scaled(boss, 9), cause: "magic", afflict: e => give(e, "blindness", 30, 0) });
        spot.cone?.remove();
      }
    });
  },
  stop: (boss, run) => run.spots?.forEach(spot => spot.cone?.remove()),
});

/**
 * „Zieh eine Karte!“ – eine riesige Karte schwebt über dem Ziel und dreht sich um: Herz heilt sie, Pik fällt wie ein Fallbeil, Karo lässt Splitter auf
 * neun Ringe regnen, Kreuz verflucht alle ringsum.
 */
const FLIP = 30;
const trick = art("card_trick", 9, 66, {
  weight: boss => (since(boss, "card_trick") > 3 ? 2 : 0),
  tick(boss, target, i, run) {
    slow(boss);
    const { dimension } = boss;
    if (i === 4) {
      run.at = boss.ground(target.location, 2, 10);
      run.suit = boss.data.suit ?? randInt(0, 3);
      if (boss.data.suit === undefined && encore(boss) && run.suit === 0) run.suit = 1;       // in der Zugabe heilt sie sich nicht mehr
      const at = { ...run.at, y: run.at.y + 4.2 };
      run.card = prop(boss, "schaukarte", at, { kind: "karte", life: 64, yaw: target.getRotation().y + 180, tick: (p, n) => n === FLIP - 5 && p.stage(1) });
      if (run.suit) run.card?.look(run.suit);
      boss.say("card_trick", 3, 1);
      boss.announce("§d", t("entity.kingdomsatwar.miss_mystik.pick_a_card"));
    }
    if (!run.at) return;
    const c = run.at, high = { ...c, y: c.y + 5.4 }, suit = SUITS[run.suit], n = i - FLIP;
    if (n < 0 && i % 6 === 0) fx.burst(dimension, "star", high, { n: 5, radius: 1.2, speed: 0.4, lift: -0.6, color: MAGIC, size: 0.22 });
    if (n === 0) {
      boss.sound(`${VOICE}.tada`, 2, 1.3, c);
      confetti(dimension, high, 30, 0.8, 4);
    }
    if (suit === "heart" && n > 0 && n <= 20 && n % 2 === 0) {
      boss.heal(boss.health.effectiveMax * 0.006);
      if (n % 4 === 0) fx.line(dimension, "glow", high, boss.point(0, 1.6, 0), { n: 18, color: 0xff5a78, size: 0.3, ticks: 8, spread: 0.15 });
    }
    if (suit === "spade") {
      if (n === 2) fx.circle(dimension, c, 2.5, 16, { color: 0xc8a0ff });
      if (n > 2 && n <= 18) run.card?.go({ ...c, y: c.y + 4.2 - 4 * ((n - 2) / 16) ** 2 });
      if (n === 18) {
        boss.sound(`${VOICE}.stab`, 3, 0.7, c);
        fx.wave(dimension, c, 0.4, 3, 6, { color: 0xe8d8ff, sprite: "star" });
        fx.burst(dimension, "star", { ...c, y: c.y + 0.4 }, { n: 34, radius: 1.2, speed: 6, color: 0xffffff });
        boss.shake(20, 0.4, 8);
        boss.hit(boss.around(c, 2.7, 3), { damage: scaled(boss, 14), cause: "magic" });
        run.card?.remove();
      }
    }
    if (suit === "diamond") {
      if (n === 4) {
        const base = rand(0, Math.PI * 2);
        run.hit = new Set();
        run.marks = Array.from({ length: 9 }, (_, k) => {
          const r = k ? 3.2 : 0, a = base + k * Math.PI / 4, at = boss.ground({ x: c.x + Math.cos(a) * r, y: c.y, z: c.z + Math.sin(a) * r }, 2, 8), wait = 12 + (k % 3) * 3;
          fx.circle(dimension, at, 1.25, wait, { color: 0xff7ab0 });
          return { at, when: 4 + wait };
        });
      }
      for (const { at, when } of run.marks ?? []) {
        if (n === when - 5) fx.line(dimension, "star", high, { ...at, y: at.y + 0.2 }, { n: 16, color: 0xff7ab0, size: 0.34, ticks: 6, spread: 0.05 });
        if (n !== when) continue;
        fx.burst(dimension, "star", { ...at, y: at.y + 0.3 }, { n: 12, radius: 0.3, speed: 4, color: 0xffb0d0 });
        boss.sound(`${VOICE}.card_hit`, 1.4, rand(1, 1.3), at);
        boss.hit(boss.around(at, 1.4, 2), { damage: scaled(boss, 6), once: run.hit, cause: "magic" });
      }
    }
    if (suit === "club" && n === 6) {
      boss.say("laugh", 2.5, 0.8);
      fx.ring(dimension, "smoke", { ...c, y: c.y + 0.4 }, 1, { n: 40, grow: 9, ticks: 14, size: 0.7, color: 0x5a2a86 });
      fx.flat(dimension, "wave", c, 1, 6.4, 13, { color: 0x9a4ad0 });
      for (const e of boss.around(c, 6, 3)) give(e, "slowness", 120, 1) && give(e, "weakness", 120, 0) && give(e, "glowing", 120, 0);
      boss.data.cursed = boss.age;
    }
  },
  stop: (boss, run) => run.card?.remove(),
});

/** Das große Finale: Raketen regnen auf leuchtende Ringe, dann ein letzter Knall – wer sie sehen kann, den trifft er. In Deckung! */
const BLAST = 112, WIDE = 16;
const finale = art("finale", 10, 132, {
  weight: 0, turnRate: 6,
  start: (boss, target, run) => void (run.center = boss.data.stage ? boss.home : boss.ground(boss.pos, 1, 14)),
  tick(boss, target, i, run) {
    const { dimension } = boss, s = run.center, want = boss.data.stage ? { x: s.x, y: s.y + 6, z: s.z + 4.5 } : { ...s, y: s.y + 7.5 };
    boss.flyTo(want, 0.5, 0.25, { turnRate: 0, floor: 0 });
    if (i === 2) {
      boss.say("drumroll", 4, 1);
      boss.announce("§6", t("entity.kingdomsatwar.miss_mystik.finale"));
    }
    if (i >= 22 && i < 96 && i % 6 === 4) {
      const a = rand(0, Math.PI * 2), rocket = { x: s.x + Math.cos(a) * 9, y: s.y + 1, z: s.z + Math.sin(a) * 9 }, top = { ...rocket, y: rocket.y + 9 };
      fx.line(dimension, "spark", rocket, top, { n: 22, size: 0.24, ticks: 9, up: 1, color: GOLD });
      boss.after(6, () => {
        fx.burst(dimension, "star", top, { n: 34, radius: 0.3, speed: 9, lift: -2, color: [PINK, GOLD, 0x9ad8ff][i % 3], ticks: 22 });
        confetti(dimension, top, 16, 1, 5);
      });
      boss.sound(`${VOICE}.firework`, 3, rand(0.9, 1.2), rocket);
      const watchers = boss.around(s, 22, 12);
      for (let k = 0; k < 2; k++) {
        const b = rand(0, Math.PI * 2), r = rand(3, 13), who = watchers.length && Math.random() < 0.67 ? watchers[randInt(0, watchers.length - 1)] : undefined;
        const at = boss.ground(who ? lead(who, 12) : { x: s.x + Math.cos(b) * r, y: s.y, z: s.z + Math.sin(b) * r }, 3, 12);
        fx.circle(dimension, at, 2, 20, { color: PINK });
        boss.after(20, () => {
          fx.burst(dimension, "star", { ...at, y: at.y + 0.5 }, { n: 20, radius: 0.6, speed: 5, color: PINK });
          flash(dimension, { ...at, y: at.y + 0.6 }, PINK, 1.8);
          boss.hit(boss.around(at, 2.2, 2.4), { damage: 7, cause: "magic" });
        });
      }
    }
    const c = boss.point(0, 1.4, 0);
    if (i === BLAST - 20) boss.say("tada", 4, 0.8);
    if (i > BLAST - 22 && i < BLAST && i % 3 === 0) {
      fx.burst(dimension, "star", c, { n: 18, radius: 7, speed: -8, drag: 0, ticks: 15, color: PINK });
      fx.burst(dimension, "glow", c, { n: 3, radius: 0.2, speed: 0.2, size: 0.8 + (i - BLAST + 22) / 14, color: 0xffd8f4, ticks: 6 });
    }
    if (i !== BLAST) return;
    boss.say("firework", 6, 0.6);
    boss.shake(40, 0.8, 16);
    flash(dimension, c, 0xffffff, 7, 9);
    fx.burst(dimension, "star", c, { n: 90, radius: 0.5, speed: 17, drag: 0.5, color: PINK, ticks: 26, size: 0.4 });
    confetti(dimension, c, 160, 2, 14);
    for (const e of boss.around(boss.pos, WIDE, 20)) {
      const eye = middle(e, 0.9);
      if (dist(eye, c) <= WIDE && clear(dimension, c, eye)) boss.hit([e], { damage: 13, push: [1.1, 0.45], from: c, cause: "magic" });
    }
    boss.data.blasted = boss.age;
  },
});

const dispel = boss => propsOf(boss, "bild").forEach(p => shatter(p));

defineBoss("kingdomsatwar:miss_mystik", {
  name: "boss.kingdomsatwar.mystic", title: "boss.kingdomsatwar.mystic.title", bar: "mystic", music: "magic", element: "light", color: MAGIC, voice: VOICE,
  reach: 40, tall: 24, leash: 40, phases: [0.6, 0.3], pause: phased([28, 46], [16, 30]), chain: false, patience: 600, rest: 5, xp: 350, ...STEADY,
  attacks: [cards, doves, vanish, mirrors, hatTrick, swords, spotlight, trick, finale],
  move(boss, target) {
    boss.setMode("air");
    hover(boss, target);
    boss.pose("speed", Math.hypot(boss.vel.x, boss.vel.z) > 0.25);
    if (encore(boss) && boss.idle > 32 && boss.idle < 100) boss.idle = randInt(16, 30);
  },
  onPhase(boss, phase) {
    if (phase === 2) {
      boss.say("tada", 3, 1.15);
      confetti(boss.dimension, boss.point(0, 2.6, 0), 60, 1.2, 7);
      boss.announce("§d", t("entity.kingdomsatwar.miss_mystik.encore"));
      boss.after(2, () => boss.force("spotlight"));
    } else if (!did(boss, "finale")) once(boss, "finale", () => boss.after(2, () => boss.force("finale")));
  },
  fury: { element: "light", attacks: ["sectors", "beams"], voice: "laugh" }, sky: SKY.mystik,
  guard(boss, hit) {
    if (boss.data.hidden) return 0;
    if (hit.projectile && Math.random() < (encore(boss) ? 0.4 : 0.28)) {       // eine Karte schnappt den Pfeil aus der Luft
      const at = { ...hit.projectile.location };
      boss.after(1, () => {
        fx.burst(boss.dimension, "star", at, { n: 10, radius: 0.2, speed: 3, color: 0xffffff });
        confetti(boss.dimension, at, 12, 0.2, 3);
        boss.sound(`${VOICE}.card_hit`, 1.4, 1.4, at);
      });
      return 0;
    }
    return boss.attack === finale && boss.t < 24 ? hit.amount * 0.5 : hit.amount;
  },
  onHurt: boss => propsOf(boss, "bild").length && boss.after(1, () => {
    boss.say("mirrors", 2.5, 0.7);
    dispel(boss);
  }),
  onLoad: reveal,
  onReset: reveal,
  linger(boss) {                                          // ohne Zuschauer schwebt sie über der Bühne
    const { home, data } = boss;
    data.orbit = (data.orbit ?? 0) + 0.015;
    boss.flyTo({ x: home.x + Math.cos(data.orbit) * 4, y: home.y + 3.5 + Math.sin(boss.age * 0.05) * 0.5, z: home.z + Math.sin(data.orbit) * 4 }, 0.25, 0.1, { turnRate: 6 });
  },
  tick(boss) {
    if (boss.age % 10 === 0) shine(boss, encore(boss));
    if (boss.state === "sleep" || boss.data.hidden || boss.age % (encore(boss) ? 5 : 8)) return;
    fx.burst(boss.dimension, "star", boss.point(rand(-1.3, 1.3), 1.4 + rand(0, 0.8), -0.3), { n: 1, radius: 0.1, speed: 0.1, lift: -0.5, ticks: 22, size: 0.18, color: encore(boss) ? PINK : MAGIC });
  },

  // Trommelwirbel, Funken wirbeln um den Zylinder – dann ein Knall, Konfetti, und sie springt heraus, wirbelt empor und verbeugt sich
  awaken: {
    ticks: 74,
    start(boss) {
      boss.setMode("air");
      boss.pose("flap");
      conceal(boss);
      boss.place({ ...boss.home, y: boss.home.y + 0.2 });
      boss.sound(`${VOICE}.drumroll`, 3.5, 1, boss.home);
      boss.gesture("attack_1");
    },
    tick(boss, i) {
      const { dimension, home } = boss;
      if (i < 32) {
        boss.vel = { x: 0, y: 0, z: 0 };
        if (i % 3 === 0) fx.ring(dimension, "star", { ...home, y: home.y + 0.4 + i * 0.03 }, 1.3 - i * 0.02, { n: 9, spin: 420, ticks: 7, size: 0.24, color: i % 2 ? GOLD : MAGIC });
        return;
      }
      if (i === 32) {
        const c = { ...home, y: home.y + 1.4 };
        conceal(boss, "all", false);
        boss.say("tada", 4, 1);
        boss.vel = { x: 0, y: 0.55, z: 0 };
        confetti(dimension, c, 120, 0.6, 9);
        flash(dimension, c, PINK, 4);
        fx.burst(dimension, "star", c, { n: 40, radius: 0.4, speed: 6, color: GOLD });
        smoke(boss, c, 30);
        return;
      }
      if (i < 48) {
        boss.vel = { x: 0, y: boss.vel.y * 0.82, z: 0 };
        boss.yaw += 24;
        return;
      }
      slow(boss, 0.5);
      const near = boss.foes.all()[0];
      if (near) boss.turnTo(near.location, 14);
      if (i === 54) boss.say("laugh", 3, 1);
    },
  },
  goHome: boss => boss.setState("slumber"),
  // Niemand mehr da: Sie verbeugt sich, verschwindet in einer Rauchwolke und kehrt in ihren Zylinder zurück
  slumber: {
    ticks: 46, vanish: true,
    tick(boss, i) {
      if (i === 1) boss.gesture("attack_11");
      if (i === 4) boss.say("laugh", 2, 0.9);
      if (i !== 30) return;
      boss.say("vanish", 2.5, 1);
      smoke(boss);
      confetti(boss.dimension, boss.point(0, 1.6, 0), 30, 0.5, 4);
      conceal(boss);
      dispel(boss);
    },
  },
  onFall(boss) {
    boss.setMode("air");
    reveal(boss);
    dispel(boss);
    clearProps(boss);
  },
  // Ihre letzte Verbeugung: Sie sinkt zur Bühne, verneigt sich – Applaus – und vergeht in einem Regen aus Konfetti
  death: {
    ticks: 70,
    tick(boss, i) {
      const { dimension } = boss, g = groundY(dimension, boss.pos, 1, 8) ?? boss.pos.y - 0.8;
      boss.vel = { x: 0, y: Math.max(-0.12, Math.min(0.05, g + 0.8 - boss.pos.y)), z: 0 };
      if (i === 1) boss.gesture("attack_11");
      if (i % 5 === 0) fx.burst(dimension, "star", boss.center, { n: 6, radius: 0.8, speed: 0.4, color: i % 2 ? GOLD : MAGIC });
      if (i === 20) boss.say("applause", 4, 1);
      if (i !== 66) return;
      boss.say("tada", 3.5, 1.2);
      confetti(dimension, boss.point(0, 1.6, 0), 200, 1.6, 11);
      smoke(boss, boss.center, 60);
      flash(dimension, boss.center, PINK, 4);
      conceal(boss);
    },
  },
});
