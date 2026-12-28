// Nyxar, der Lichtverschlinger: Er schläft als Schatten auf dem Thron seiner Zitadelle und nimmt beim Erwachen Gestalt an. Der Endgegner der Schattenwelt
// – was er berührt, zehrt und trübt die Sicht, aber nie so, dass man nichts mehr sieht. Statt eines Eis hinterlässt er das Herz der Schatten.
import { ItemStack } from "@minecraft/server";
import { everyone } from "../../core/everyone.js";
import { soundTo } from "../../core/fx.js";
import { book } from "../../core/store.js";
import { entityName, join, t as text, tell, title } from "../../core/text.js";
import { dist, flat, rand } from "../../core/vec.js";
import { AFFLICT, attack, byDistance, clear, defineBoss, eruption, fx, give, groundY, isPlayer, leave, middle, rainfall, spin, toward, volley, when } from "../core/index.js";
import { ARENA, bite, breathOf, buffet, claw, diveOf, dragon, novaOf, tail } from "./common.js";

const VIOLET = 0xb46cff, PALE = 0x8fe3ff, NIGHT = 0x6a2fb8;
const SHRIEK = "kingdomsatwar:entity.nyxar.shriek", BREATH = "kingdomsatwar:entity.nyxar.breath";
const wither = seconds => e => AFFLICT.wither(e, seconds);
/** Seelen, die sich aus einer dunklen Wolke winden (SCULK_SOUL und BOSS_SHADOW). */
const SOUL = 0x58dcea;
function souls(boss, at, n = 14, radius = 2.5, speed = 1.5, more) {
  fx.burst(boss.dimension, "shadow", at, { n: n * 0.8, radius, speed, size: 0.5, ticks: 22, ...more });
  fx.burst(boss.dimension, "soul", at, { n: n * 0.7, radius, speed: speed * 0.7, size: 0.34, ticks: 28, color: SOUL, glow: true, lift: 0.8 });
}
/** Ein Faden aus Seelen zwischen zwei Punkten. */
function thread(boss, from, to, color = VIOLET) {
  fx.line(boss.dimension, "shadow", from, to, { n: 20, spread: 0.45, size: 0.3, ticks: 7 });
  fx.line(boss.dimension, "soul", from, to, { n: 8, spread: 0.4, size: 0.28, ticks: 9, color: SOUL, glow: true });
  fx.line(boss.dimension, "glow", from, to, { n: 14, spread: 0.12, size: 0.18, ticks: 5, color });
}

// ------------------------------------------------------------------------------------------------------------ Seine eigenen Künste
/** Schattenschrei: Ein Ring aus Dunkelheit fegt über den Hof – wer zu nah ist, wird zurückgeworfen, sieht kaum etwas und ist geschwächt. */
const shriek = attack({
  name: "shadow_shriek", clip: "roar", ticks: 46, cooldown: 280, where: "any", weight: when(3, { far: 18 }),
  tick(boss, target, t) {
    const { mouth } = boss;
    if (t === 0) fx.circle(boss.dimension, boss.ground(boss.pos, 2, 40), 18, 14, { color: VIOLET });
    if (t < 14) return void (t % 3 === 0 && souls(boss, mouth, 6, 0.8, 0.4));
    if (t !== 14) return;
    boss.sound(SHRIEK, 8, 0.6, mouth);
    boss.sound("WARDEN_SONIC_BOOM", 5, 0.5, mouth);
    fx.boom(boss.dimension, mouth);
    boss.shake(70, 0.8, 25);
    fx.wave(boss.dimension, boss.ground(boss.pos, 2, 40), 2, 18, 14, { color: VIOLET, sprite: "shadow", height: 1.6 });
    fx.ring(boss.dimension, "shadow", mouth, 1, { n: 40, grow: 22, ticks: 14, size: 0.5 });
    boss.hit(boss.around(boss.pos, 18, 10), {
      push: [1.2, 0.45], afflict: e => give(e, "darkness", 140, 0) && give(e, "weakness", 120, 0) && give(e, "slowness", 40, 1),
    });
  },
});

/** Schattensprung: Er zerfließt, gleitet als Schatten über den Boden (eine Seelenspur verrät, wohin) und schlägt hinter seinem Ziel zu. */
const FLOW = 12, RISE = 30, STRIKE = 38, DEEP = 16;
function behind(boss, target) {
  const l = target.location, away = toward(boss.pos, l, boss.forward);
  for (const far of [9, 7, 5]) {
    for (const side of [0, 0.6, -0.6]) {
      const d = spin(away, side), at = { x: l.x + d.x * far, y: l.y, z: l.z + d.z * far }, y = groundY(boss.dimension, at, 3, 8);
      if (y !== undefined && Math.abs(y - l.y) <= 4 && flat(at, boss.arena) < ARENA - 6) return { ...at, y };
    }
  }
  return { ...boss.pos };
}
const step = attack({
  name: "shadow_step", clip: "special_1", ticks: 58, cooldown: 240, steady: true, holds: false, away: true, weight: (boss, target, d, a) => (d > 12 ? 6 : a > 100 ? 4 : 1.5),
  tick(boss, target, t, run) {
    boss.stop();
    if (t < FLOW) {
      if (t % 2 === 0) souls(boss, boss.point(0, 2, 0), 12, 3, 0.5);
      if (t === 2) {
        boss.sound("WARDEN_DIG", 4, 0.8);
        boss.sound("SCULK_CATALYST_BLOOM", 3, 0.5);
      }
      return;
    }
    if (t === FLOW) {
      run.from = { ...boss.pos };
      run.to = behind(boss, target);
      souls(boss, boss.point(0, 2, 0), 40, 3, 4);
      boss.sound("SOUL_ESCAPE", 4, 0.5, run.from);
      boss.setMode("ghost");                                             // der Leib ist fort, nur sein Schatten gleitet
      boss.place({ ...run.from, y: run.from.y - DEEP });
      fx.circle(boss.dimension, run.to, 4, RISE - FLOW, { color: VIOLET, fill: false });
    }
    if (t < RISE) {
      const u = (t - FLOW) / (RISE - FLOW), at = boss.ground({ x: run.from.x + (run.to.x - run.from.x) * u, y: Math.max(run.from.y, run.to.y), z: run.from.z + (run.to.z - run.from.z) * u }, 3, 12);
      fx.flat(boss.dimension, "glow", at, 2.6, 1.8, 14, { color: 0x1a0a2a, glow: false, alpha: 0.95 });
      souls(boss, { ...at, y: at.y + 0.3 }, 8, 1, 0.5);
      if (t % 6 === 0) boss.sound("SCULK_BLOCK_SPREAD", 2, 0.5, at);
      return;
    }
    if (t === RISE) {
      run.up = true;
      boss.place(run.to);
      boss.setMode("ground");
      boss.turnTo(target.location, 360);
      boss.head = boss.yaw;
      souls(boss, boss.point(0, 3, 0), 60, 4, 5);
      boss.sound("WARDEN_EMERGE", 4, 1.2);
      boss.say("roar", 5, 1.12);
      boss.shake(30, 0.4, 10);
      fx.circle(boss.dimension, boss.ground(boss.point(0, 0, 5)), 6, STRIKE - RISE, { color: VIOLET });
    }
    if (t !== STRIKE) return;
    const front = boss.point(0, 1.5, 5);
    boss.sound("PLAYER_ATTACK_SWEEP", 3, 0.5, front);
    fx.ring(boss.dimension, "shadow", front, 2, { n: 26, grow: 12, spin: 200, ticks: 9, size: 0.5 });
    boss.hit(boss.around(front, 6, 4), { damage: 16, push: [0.9, 0.35], afflict: wither(3) });
  },
  stop(boss, run) {
    if (!run.to || run.up) return;
    boss.place(run.from);                                                // unterbrochen: nie unter der Erde stecken bleiben
    boss.setMode("ground");
  },
});

/** Schattenklauen: Unter jedem Gegner sammelt sich Dunkelheit, dann greifen Klauen daraus empor. */
const claws = eruption({
  name: "shadow_claws", element: "shadow", waves: 3, first: 12, warn: 16, gap: 24, radius: 1.9, tall: 3, damage: 12, up: 0.9, extra: 3, range: 36, phase: 2, cooldown: 210, quake: 0.5,
  weight: when(5, { far: 36 }), sound: ["WARDEN_ATTACK_IMPACT", 4, 0.5], afflict: wither(3),
  show(boss, at) {
    const turn = rand(0, 6.28);
    for (let k = 0; k < 5; k++) {
      const a = turn + k * 1.257, x = Math.cos(a), z = Math.sin(a);
      fx.line(boss.dimension, "shadow", { x: at.x + x * 1.5, y: at.y, z: at.z + z * 1.5 }, { x: at.x + x * 0.4, y: at.y + 3.6, z: at.z + z * 0.4 }, { n: 12, spread: 0.12, size: 0.42, ticks: 13 });
    }
    fx.stand(boss.dimension, "crystal", at, { width: 3.4, height: 3.8, ticks: 16, rise: 0.08, color: NIGHT });
    souls(boss, { ...at, y: at.y + 0.6 }, 12, 0.7, 2);
    boss.sound("WARDEN_ATTACK_IMPACT", 2, 0.8, at);
    boss.sound("SOUL_ESCAPE", 2, 0.6, at);
  },
});

/** Finsternis: Er löscht das Licht, und aus seinem Leib lösen sich Irrlichter, die jeden verfolgen – wer läuft, entkommt ihnen. */
const DARK = 24;
const eclipse = attack({
  name: "eclipse", clip: "special_2", ticks: 170, cooldown: 560, phase: 2, where: "any", weight: 4,
  start(boss, target, run) {
    run.orbs = [];
  },
  tick(boss, target, t, run) {
    const { dimension } = boss, body = boss.point(0, 4, 0);
    if (t < DARK) {
      if (t % 3 === 0) souls(boss, body, 14, 4, 0.6);
      if (t === 4) boss.say("roar", 6, 0.92);
      return;
    }
    if (t === DARK) {
      boss.sound("WARDEN_SONIC_BOOM", 6, 0.4, body);
      boss.sound("BEACON_DEACTIVATE", 6, 0.5, body);
      boss.shake(80, 0.7, 30);
      souls(boss, body, 80, 6, 9);
      fx.wave(dimension, boss.ground(boss.pos, 2, 40), 2, 30, 24, { color: NIGHT, sprite: "shadow", height: 3 });
      const foes = boss.around(boss.arena, ARENA, 40);
      for (const e of foes) give(e, "darkness", 260, 0);
      run.orbs = foes.flatMap(e => [e, e]).slice(0, 12).map((prey, i) => ({ prey, wait: i * 6, age: 0, at: body }));
    }
    for (const orb of run.orbs) {
      orb.age++;
      if (orb.age < orb.wait) {
        const a = (t + orb.wait * 7) * 0.2;                             // kreist noch um ihn
        orb.at = { x: body.x + Math.cos(a) * 4, y: body.y + Math.sin(a * 0.7) * 1.5, z: body.z + Math.sin(a) * 4 };
      } else if (boss.foes.is(orb.prey)) {
        const goal = middle(orb.prey), d = dist(goal, orb.at);
        if (d < 1.3) {
          orb.gone = true;
          souls(boss, orb.at, 20, 0.6, 3);
          boss.sound("SCULK_SHRIEKER_SHRIEK", 1, 1.6, orb.at);
          boss.hit(boss.around(orb.at, 2, 2), { damage: 6, cause: "magic", afflict: wither(2) });
          continue;
        }
        const f = Math.min(0.34 * (1 + 0.004 * orb.age), d) / d;
        orb.at = { x: orb.at.x + (goal.x - orb.at.x) * f, y: orb.at.y + (goal.y - orb.at.y) * f, z: orb.at.z + (goal.z - orb.at.z) * f };
      } else orb.gone = true;
      fx.burst(dimension, "shadow", orb.at, { n: 2, radius: 0.15, speed: 0.2, size: 0.45, ticks: 12 });
      if (t % 2 === 0) fx.burst(dimension, "glow", orb.at, { n: 1, radius: 0, speed: 0, size: 0.6, ticks: 4, color: 0xd8b8ff });
      if ((t + orb.wait) % 16 === 0) boss.sound("SOUL_ESCAPE", 0.8, 1.4, orb.at);
    }
    run.orbs = run.orbs.filter(orb => !orb.gone);
  },
});

/** Seelenraub: Von bis zu drei Gegnern fließen Seelenfäden in sein Maul; er heilt sich daran. Wer weit genug läuft, zerreißt den Faden. */
const drain = attack({
  name: "soul_drain", clip: "breath", ticks: 82, cooldown: 320, phase: 2, turn: 14, weight: when(4, { far: 18 }),
  start(boss, target, run) {
    run.victims = [];
  },
  tick(boss, target, t, run) {
    const { mouth } = boss;
    if (t < 16) {
      if (t % 3 === 0) souls(boss, mouth, 6, 0.8, 0.4);
      if (t === 2) boss.sound("SCULK_SHRIEKER_SHRIEK", 3, 0.5, mouth);
      // dünne Fäden zeigen, nach wem er greift: Wer jetzt Abstand sucht, entgeht ihm
      if (t % 4 === 3) for (const e of byDistance(boss.around(boss.pos, 18, 8), boss.pos).slice(0, 3)) fx.beam(boss.dimension, mouth, middle(e, 0.6), { wide: 0.05, ticks: 5, color: VIOLET, alpha: 0.75 });
      return;
    }
    if (t === 16) {
      run.victims = byDistance(boss.around(boss.pos, 18, 8), boss.pos).slice(0, 3);
      boss.sound(BREATH, 4, 0.6, mouth);
    }
    if (t > 74) return;
    run.victims = run.victims.filter(e => boss.foes.is(e) && dist(e.location, boss.pos) <= 22);
    for (const e of run.victims) {
      const chest = middle(e, 0.6);
      if (t % 3 === 0) thread(boss, chest, mouth);
      if (t % 12 !== 4) continue;
      const hits = boss.data.hits ?? 0;
      boss.hit([e], { damage: 3.5, cause: "magic", afflict: v => give(v, "slowness", 30, 1) });
      if ((boss.data.hits ?? 0) > hits) boss.mend(7);
      boss.sound("SOUL_ESCAPE", 1.2, 0.8, chest);
    }
    if (t % 20 === 0 && run.victims.length) boss.sound("WARDEN_HEARTBEAT", 3, 0.7, mouth);
  },
});

/** Seelenfesseln: Ketten schnellen zu bis zu vier Gegnern, die er sieht, und ziehen sie heran. Eine Säule dazwischen oder genug Abstand zerreißt sie. */
const WINDUP = 16, HOLD = 50;
const chains = attack({
  name: "soul_chains", clip: "roar", ticks: WINDUP + HOLD + 10, cooldown: 320, where: "any", weight: when(6, { near: 6, far: 22, otherwise: 2 }),
  start(boss, target, run) {
    run.bound = [];
  },
  tick(boss, target, t, run) {
    const chest = boss.point(0, boss.body.height * 0.55, boss.body.width * 0.35), free = e => clear(boss.dimension, chest, middle(e, 0.8));
    if (t < WINDUP) {
      if (t % 2 === 0) souls(boss, chest, 7, 1.2, -1.2, { ticks: 12 });
      if (t === 2) boss.sound("SCULK_SHRIEKER_SHRIEK", 5, 0.6, chest);
      return;
    }
    if (t === WINDUP) {
      run.bound = boss.around(boss.pos, 22, 16).filter(free).slice(0, 4);
      for (const e of run.bound) {
        thread(boss, chest, middle(e, 0.8), PALE);
        boss.sound("CHAIN_PLACE", 3, 0.6, e.location);
      }
      boss.sound("WARDEN_SONIC_CHARGE", 4, 0.8, chest);
      return;
    }
    const held = t - WINDUP;
    if (held < HOLD) {
      run.bound = run.bound.filter(e => {
        const holds = boss.foes.is(e) && dist(e.location, boss.pos) <= 26 && (held % 4 || free(e));
        if (!holds && e.isValid) {
          fx.burst(boss.dimension, "star", middle(e), { n: 16, radius: 0.4, speed: 3, color: PALE });
          boss.sound("CHAIN_BREAK", 3, 0.7, e.location);
        }
        return holds;
      });
      for (const e of run.bound) {
        const to = middle(e, 0.6), d = toward(e.location, boss.pos);
        if (held % 3 === 0) {
          fx.line(boss.dimension, "pixel", chest, to, { n: 46, spread: 0.03, size: 0.16, ticks: 5, color: 0x4a1a7a });
          fx.line(boss.dimension, "glow", chest, to, { n: 8, spread: 0.05, size: 0.24, ticks: 5, color: PALE });
        }
        boss.fling(e, { x: d.x * 0.055, y: 0, z: d.z * 0.055 });
        if (held % 5 === 0) give(e, "slowness", 12, 1);
      }
      if (held % 10 === 0 && run.bound.length) boss.sound("CHAIN_STEP", 2.5, 0.5, chest);
      return;
    }
    if (held !== HOLD || !run.bound.length) return;
    for (const e of run.bound) {
      thread(boss, middle(e, 0.6), chest, PALE);
      souls(boss, middle(e), 14, 0.4, 2.5);
    }
    boss.hit(run.bound, { damage: 14, afflict: e => (AFFLICT.wither(e, 4), give(e, "darkness", 80, 0)) });
    boss.sound("SOUL_ESCAPE", 5, 0.6, chest);
    boss.say("roar", 4, 1.15);
  },
});

/** Schattenregen: Hoch über dem Hof ruft er Seelenpfeile aus dem Himmel – dunkle Kreise zeigen, wo sie einschlagen. */
const rain = rainfall({
  name: "shadow_rain", shot: "soul_bolt", from: 20, to: 106, every: 3, height: 28, speed: 1.05, damage: 12, radius: 2.4, aimed: 0.68, scatter: 5, phase: 3, where: "air", cooldown: 320, weight: 6,
  at: {
    8(boss) {
      boss.sound(SHRIEK, 7, 0.5);
      boss.say("roar", 5, 1);
      boss.shake(70, 0.35, 25);
    },
  },
});

// ------------------------------------------------------------------------------------------------------------ Sein Ende
const story = book("kaw:nyxar", () => ({ falls: 0 }));
/** Das Herz der Schatten schwebt, wo er zusammenbrach; alle erfahren es, und wer beim ersten Sieg im Thronhof war, sieht das Ende der Geschichte. */
function ending(boss) {
  const { dimension, home } = boss, spot = boss.ground({ ...boss.pos, y: home.y + 1 }, 3, 8), first = !story.data.falls++;
  story.touch();
  leave(dimension, new ItemStack("kingdomsatwar:shadow_heart"), { ...spot, y: spot.y + 1.6 }, { precious: true });
  souls(boss, { ...spot, y: spot.y + 1.6 }, 40, 0.5, 1.5);
  for (const [r, tall] of [[1.2, 40], [2.4, 26]]) fx.pillar(dimension, home, r, tall, 90, r < 2 ? 0xfff4ff : 0xd8b8ff);
  fx.column(dimension, "star", home, 0.6, 34, { n: 80, up: 1, ticks: 70, size: 0.4, color: 0xffffff });
  boss.sound("BEACON_ACTIVATE", 4, 0.6, home);
  boss.sound("AMETHYST_BLOCK_CHIME", 3, 0.5, home);
  const say = key => text(`message.kingdomsatwar.story.${key}`);
  for (const player of everyone()) tell(player, "§6", text("message.kingdomsatwar.story.nyxar_fallen", join("§d", entityName(boss.id), "§6")));
  if (!first) return;
  for (const player of dimension.getPlayers({ location: home, maxDistance: 120 })) {
    title(player, join("§6", say("ending_title")), join("§7", say("ending_subtitle")), { fadeIn: 30, stay: 120, fadeOut: 50 });
    tell(player, "§d§o", say("ending"));
    soundTo(player, "UI_TOAST_CHALLENGE_COMPLETE", { volume: 1, pitch: 0.8 });
  }
}

const FORM = 90;
defineBoss("kingdomsatwar:shadow_dragon_boss", dragon("shadow", {
  color: VIOLET, egg: false, afflict: wither(2),
  flies: { ground: [260, 420], air: [240, 360], height: 16 },
  attacks: [
    bite(20, 12), claw(14), tail(13), buffet(8), shriek, breathOf("shadow", 6, 23, { mist: "smoke", afflict: wither(2), inhale: ["SCULK_SHRIEKER_SHRIEK", 2, 0.6], sound: [BREATH, 4, 0.8] }),
    diveOf("shadow", 7, { afflict: wither(2), sound: [BREATH, 4, 0.8] }), volley({ name: "volley", shot: "soul_bolt", count: 6, damage: 8, sound: ["SOUL_ESCAPE", 3, 0.7] }),
    step, claws, eclipse, drain, rain, novaOf("shadow", 13, 24, { afflict: wither(2) }), chains,
  ],
  signature: (boss, phase) => (phase >= 3 ? "shadow_rain" : "eclipse"),
  fury: { element: "shadow", attacks: ["beams", "rain"] },   // Stimme 0,9 wie alle Drachen (FuryVoice: DragonBossEntity zuerst)
  // Verdorren, Gift und fremde Zauber tun ihm nichts; Feuer trifft ihn härter
  guard(boss, hit) {
    if (/wither|magic|poison/i.test(hit.cause) && !isPlayer(hit.attacker)) return 0;
    return /fire|lava|magma/.test(hit.cause) ? hit.amount * 1.25 : undefined;
  },

  awaken: {
    ticks: 200,
    start(boss) {
      boss.setMode("ghost");
      boss.place({ ...boss.home, y: boss.home.y - DEEP });
      boss.gesture("state_awakening");
      boss.sound("WARDEN_EMERGE", 6, 0.5, boss.home);
      boss.sound("SCULK_SHRIEKER_SHRIEK", 4, 0.4, boss.home);
    },
    tick(boss, t) {
      const { dimension, home } = boss;
      if (t === 20) boss.place(home);
      boss.vel = { x: 0, y: 0, z: 0 };
      if (t < FORM) {
        // Schatten sammeln sich in immer engeren Kreisen über dem Thronhof
        const k = t / FORM, r = 14 * (1 - k) + 1.5;
        for (let i = 0; t % 2 === 0 && i < 4; i++) {
          const a = t * 0.35 + i * Math.PI / 2;
          souls(boss, { x: home.x + Math.cos(a) * r, y: home.y + 0.5 + k * 6, z: home.z + Math.sin(a) * r }, 5, 0.3, 0.3);
        }
        if (t % 6 === 0) fx.ring(dimension, "shadow", { ...home, y: home.y + 0.2 }, 2 + k * 12, { n: 26, grow: -8, ticks: 16, size: 0.45 });
        if (t % 24 === 1) fx.flat(dimension, "disk", home, 9 * k + 2, 9 * k + 4, 30, { color: NIGHT, spin: -160, alpha: 0.4 + k * 0.5 });
        if (t % 20 === 10) boss.sound("WARDEN_HEARTBEAT", 5, 0.6, home);
        return;
      }
      if (t === FORM) {
        boss.say("roar", 8, 0.9);
        souls(boss, { ...home, y: home.y + 4 }, 90, 6, 8);
        fx.wave(dimension, home, 2, 14, 14, { color: VIOLET, sprite: "shadow", height: 2 });
        boss.shake(90, 1.1, 30);
        boss.hit(boss.around(home, 12, 6), { push: [1.4, 0.6], from: home, afflict: e => give(e, "darkness", 80, 0) });
      } else if (t < 160) {
        if (t % 5 === 0) souls(boss, boss.point(0, 4, 0), 9, 3.5, 0.9);
      } else if (t === 168) {
        boss.say("roar", 8, 0.97);
        boss.shake(90, 0.8, 30);
        fx.ring(dimension, "shadow", { ...home, y: home.y + 0.3 }, 10, { n: 50, grow: 6, ticks: 16, size: 0.5 });
      }
    },
  },
  // Er zerfließt zu Schatten, die zum Thron zurückkriechen
  slumber: {
    tick(boss, t) {
      if (t % 4 === 0) souls(boss, boss.point(0, 3, 0), 12, 4, 0.6);
      if (t === 12) boss.sound("WARDEN_DIG", 5, 0.6);
    },
  },
  // Die Schatten weichen von ihm, Licht bricht hervor
  death: {
    tick(boss, t) {
      const { dimension } = boss, body = boss.point(0, 3 * (1 - 0.55 * Math.max(0, Math.min(1, (t - 30) / 50))), 0);
      if (t === 1) boss.say("death", 8, 0.95);
      if (t < 130) {
        if (t % 4 === 0) souls(boss, body, 14, 3.6, 1.6);
        if (t % 10 === 0) fx.burst(dimension, "star", { x: body.x + rand(-4, 4), y: body.y + rand(0, 3), z: body.z + rand(-4, 4) }, { n: 14, radius: 0.8, speed: 2 + t * 0.02, color: 0xf0e0ff, ticks: 20 });
        if (t === 30 || t === 90) boss.say("hurt", 6, 0.9);
      } else if (t === 160) {
        fx.flat(dimension, "glow", boss.ground(boss.pos, 2, 6), 4, 16, 16, { color: 0xf0e0ff, alpha: 1 });
        fx.burst(dimension, "star", body, { n: 90, radius: 4, speed: 10, color: 0xffffff, ticks: 40, size: 0.45 });
        souls(boss, body, 80, 5, 7);
        boss.sound("TOTEM_USE", 4, 0.7);
        boss.sound("BEACON_POWER_SELECT", 4, 0.5);
      }
    },
    end: ending,
  },
}));
