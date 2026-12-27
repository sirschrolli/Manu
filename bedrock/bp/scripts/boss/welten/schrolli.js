// Schrolli der Schöpfer – der letzte Kampf. Ein schwebender Seraph aus Licht und Gold in seinem eigenen Hof, der Schöpfung. Er kämpft in drei Gestalten,
// jede mit eigener, voller Leiste: der Schöpfer, die Wahre Gestalt (der Hof wird zum Firmament), der Allmächtige (im Herzen der Sonne). Nach einigen
// Künsten in der Luft landet er und ficht mit der Klinge aus Licht, dann schwingt er sich wieder empor. (SchrolliEntity)
//
// Werkzeug: schrolli_licht.js; Künste: schrolli_himmel.js, schrolli_klinge.js, schrolli_wahr.js, schrolli_sonne.js; der Altar: schrolli_altar.js.
import { arenaWorld, changeStage, defineBoss, fightAt, fx, setBar } from "../core/index.js";
import { emit } from "../../core/bus.js";
import { everyone } from "../../core/everyone.js";
import { t as text, tell } from "../../core/text.js";
import { report } from "../../core/time.js";
import { dist, flat, rand } from "../../core/vec.js";
import { moment } from "../../story/narrator.js";
import { SKY, conceal, reveal } from "./common.js";
import { clearProps } from "./props.js";
import { FREEZE, RESUME, SKY_ARTS } from "./schrolli_himmel.js";
import { BLADE_ARTS, IMPACT, STUCK, WEHR, parry, settle } from "./schrolli_klinge.js";
import { SUN_ARTS } from "./schrolli_sonne.js";
import { TRUE_ARTS } from "./schrolli_wahr.js";
import {
  COSMIC, EMBER, GOLD, HEX, HOLY, SUN, VOICE, WHITE, above, almighty, circle, curtain, forced, form, gather, glare, grounded, grown, headline, hole, hover, light, pull, raised, ring, shine, snd, sparks, speak, speakOnce,
  steer, stick, toward, truly, walk, whiten, turnBy,
} from "./schrolli_licht.js";

const BARS = ["schrolli", "schrolli_true", "schrolli_almighty"], MUSIC = ["music.creation_battle", "music.creation_true", "music.creation_almighty"];
const WIDTH = 2.4, HEIGHT = 5.8, EYE = 4.9;
/** Was zu ihrer Zeit kommen muss -> Name der Kunst. */
const FORCED = { solar: "solar_judgment", solar2: "solar_judgment" };

// ---------------------------------------------------------------------------------------------------------------- Gestalten
/** Kleidet ihn in seine Gestalt: Aussehen, Größe, Leiste, Musik. */
function dress(boss) {
  const f = form(boss), s = grown(boss);
  boss.pose("true_form", f > 1);
  boss.pose("almighty", f > 2);
  boss.entity.triggerEvent(`kaw:gestalt_${f}`);
  boss.body = { ...boss.body, width: WIDTH * s, height: HEIGHT * s, eye: EYE * s };
  boss.color = [HEX[GOLD], 0xd8a8ff, 0xff9a3a][f - 1];
  boss.data.name = f > 1 ? text(`boss.kingdomsatwar.${BARS[f - 1]}`) : undefined;
  boss.data.music = MUSIC[f - 1];
  setBar(boss, BARS[f - 1]);
  sky(boss, { reveal: f > 1 ? 1 : 0, sunrise: f > 2 ? 1 : 0, eclipse: 0 });
}
/** Der gemalte Himmel der Schöpfung geht mit seinen Gestalten mit (ambience/vault.js). */
const sky = (boss, mood) => emit("sky_mood", { dimension: boss.dimension, ...mood });
/** Die nächste Gestalt: neues Aussehen, neue Leiste, nichts von der alten bleibt. */
export function become(boss, f) {
  const keep = (boss.data.keep ??= {});
  keep.form = f;
  keep.rising = undefined;
  boss.phase = 1;
  boss.lastStand = false;
  boss.dirty = true;
  dress(boss);
}
/** Alles, was er gerade tut, vergeht: Diener, Geschosse, laufende Säulen. */
function calm(boss, ticks) {
  boss.dismiss();
  clearProps(boss);
  boss.jobs = [];
  boss.fury?.stop();
  boss.fury?.reset();
  boss.fury?.hold(ticks);
  shine(boss, false), boss.pose("ascension", false);
  settle(boss, false);
  reveal(boss);
}

/** Die Bühne wechselt im weißen Licht. Solange sie noch entsteht, steht seine Szene still (`data.waiting`). Fehlt die Kampfwelt, geht es ohne weiter. */
function shift(boss, stage, height) {
  const fight = arenaWorld(boss.dimension) && fightAt(boss.lair);
  if (!fight) return boss.place(raised(boss.arena, height));
  boss.data.waiting = true;
  changeStage(fight, stage, { gather: true, veil: false }).catch(error => report("Schöpfung: Bühne", error)).then(() => {
    boss.data.waiting = false;
    if (boss.valid) boss.place(raised(boss.arena, height));
  });
}
const everybody = boss => boss.dimension.getPlayers({ location: boss.pos, maxDistance: 160 });
/** Die Zeit einer Szene: Sie bleibt stehen, solange die Bühne wechselt (und das Licht hält so lange an). */
function clock(boss, run) {
  if (!boss.data.waiting) return ++run.t;
  if (boss.age % 10 === 0) for (const player of everybody(boss)) whiten(player, { rise: 0, hold: 0.9, fall: 0.9 });
  return undefined;
}
/** Die neue Leiste füllt sich. */
const fill = (boss, k) => boss.health.setCurrentValue(Math.max(1, boss.health.effectiveMax * Math.min(1, k)));
const faceNearest = (boss, step) => {
  const near = boss.foes.all().sort((a, b) => dist(a.location, boss.pos) - dist(b.location, boss.pos))[0];
  if (near) boss.turnTo(near.location, step);
};

/** Statt zu sterben: Er steigt empor, Licht strömt in ihn, seine Gestalt zerbricht – aus dem Blitz tritt die Wahre Gestalt. Dann rollt eine Welle (springen!). */
const SHATTER = 70, WHITEN = 72, SHIFT = 88, REVEAL = 110, FILLED = 180, BLAST = 190;
function ascend(boss) {
  const run = { t: 0 };
  boss.data.keep.rising = 2;
  boss.dirty = true;
  calm(boss, 480);
  boss.perform({
    ticks: 4000, clip: "attack_2",
    tick() {
      const t = clock(boss, run), c = boss.arena, heart = raised(boss.pos, 3);
      if (t === undefined) return;
      if (t === 1) {
        boss.jobs = [];
        snd(boss, "ascend", 6, 1);
        speak(boss, "shattered");
        shine(boss, true, 1);
      }
      if (t < SHATTER) {
        steer(boss, raised(c, 18), 0.05, 0.3);
        if (t % 3 === 0) gather(boss, heart, 9, 9);
        if (t % 10 === 0) {
          glare(boss, raised(boss.pos, rand(3, 5)), HOLY, 4);
          sparks(boss, raised(boss.pos, 3), 24, 1.2, 4, HEX[WHITE]);
        }
      } else boss.vel = { x: 0, y: 0, z: 0 };
      if (t === SHATTER) {
        conceal(boss);
        for (let k = 0; k < 3; k++) glare(boss, heart, WHITE, 8 + k * 4, 10);
        sparks(boss, heart, 60, 3, 12);
        snd(boss, "blast", 6, 0.6);
        boss.shake(80, 0.9, 20);
      }
      // (die Sonne erst nach dem Blitz: Ihr Schein stanzte sonst ein schwarzes Loch hinein, denn auch Durchsichtiges verdeckt auf dem Gerät die Funken dahinter)
      if (t === SHATTER + 12) run.sun = light(boss, SUN, heart, { size: 0.55, kind: "ei", life: 2000 });
      if (t === WHITEN) for (const player of everybody(boss)) curtain(player, "firmament", { rise: 0.6, hold: 1.2, fall: 0.9 });
      if (t === SHIFT) shift(boss, "1", 18);
      if (t > SHATTER && t < REVEAL && t % 3 === 0) {
        run.sun?.go(heart);
        run.sun?.grow(0.55 + (t - SHATTER) / (REVEAL - SHATTER) * 0.95);
        gather(boss, heart, 14, 14, HEX[t % 2 ? COSMIC : WHITE]);
      }
      if (t === REVEAL) {
        run.sun?.remove();
        become(boss, 2);
        fill(boss, 0);
        conceal(boss, "all", false);
        shine(boss, false, 1);
        glare(boss, heart, COSMIC, 14, 12);
        glare(boss, heart, WHITE, 9, 10);
        sparks(boss, heart, 60, 3, 10, HEX[COSMIC]);
        snd(boss, "supernova", 5, 1.2);
        boss.shake(90, 0.9, 20);
        speak(boss, "true_face");
        headline(boss, "§d§l", text("entity.kingdomsatwar.schrolli.true_title"), ["§b", text("boss.kingdomsatwar.schrolli_true.title")], 80, "schrolli_true");
        for (const player of everybody(boss)) moment(player, "boss_schrolli_true");
      }
      if (t > REVEAL && t <= FILLED) {
        if (t % 4 === 0) fill(boss, (t - REVEAL) / (FILLED - REVEAL));
        if (t % 4 === 0) gather(boss, raised(boss.pos, 4), 10, 8, HEX[COSMIC]);
        faceNearest(boss, 8);
      }
      if (t === BLAST) roll(boss, COSMIC, 0.9, 50, 14);
      if (t >= 230) boss.endScene(true);
    },
    end: () => finished(boss, 2),
  });
}
/** Die Welle, mit der eine neue Gestalt beginnt. */
function roll(boss, color, speed, life, damage) {
  const g = boss.ground(boss.arena, 2, 12);
  boss.health.resetToMaxValue();
  snd(boss, "impact", 7, color === EMBER ? 0.5 : 0.6);
  boss.shake(120, 1.1, 24);
  ring(boss, g, { size: 2, speed, life, damage, color });
  glare(boss, raised(g, 1), color, 9);
}

/** Der Weg zum Allmächtigen: Ein Schwarzes Loch verschlingt ihn, gleißendes Licht – aus der Sonne tritt er hervor, und eine Flammenwelle rollt. */
const COLLAPSE = 84, TURN = 104, BIRTH = 150, FULL = 226, WAVE = 240;
function transcend(boss) {
  const run = { t: 0 };
  boss.data.keep.rising = 3;
  boss.dirty = true;
  calm(boss, 560);
  boss.perform({
    ticks: 4000, clip: "attack_39",
    tick() {
      const t = clock(boss, run), c = boss.arena, top = raised(c, 30), heart = raised(boss.pos, 4);
      if (t === undefined) return;
      if (t === 1) {
        boss.jobs = [];
        snd(boss, "ascend", 6, 0.6);
        speak(boss, "transcend");
        shine(boss, true, 1);
        sky(boss, { eclipse: 1 });                                       // das Schwarze Loch verdunkelt den Himmel
        run.hole = hole(boss, top, { size: 2, life: COLLAPSE + 4 });
      }
      if (t < COLLAPSE) {
        const k = t / COLLAPSE;
        steer(boss, raised(c, 20 + 8 * k), 0.05, 0.35);
        if (t % 6 === 0) run.hole?.grow(2 + 10 * k * k);
        if (t % 3 === 0) gather(boss, top, 18 + 10 * k, 16, HEX[t % 2 ? GOLD : COSMIC]);
        if (t % 20 === 0) {
          snd(boss, "charge", 4, 0.4 + k * 0.4);
          circle(boss, boss.ground(c, 2, 12), 38, 20, COSMIC);
        }
        // der Sog zieht alle sanft zur Mitte, ohne Schaden
        if (t > 40 && t % 2 === 0) for (const e of boss.foes.all()) if (flat(e.location, c) > 3) pull(boss, e, { ...c, y: e.location.y + 0.9 }, 0.008 * (t - 40), 0);
      }
      if (t === COLLAPSE) {
        conceal(boss);
        run.hole?.remove();
        glare(boss, heart, COSMIC, 10, 10);
        for (let k = 0; k < 3; k++) glare(boss, top, WHITE, 10 + k * 5, 12);
        sparks(boss, top, 60, 5, 16, HEX[COSMIC]);
        snd(boss, "supernova", 7, 0.5);
        boss.shake(120, 1.1, 26);
        for (const player of everybody(boss)) curtain(player, "sun_heart", { rise: 0.8, hold: 1.4, fall: 1.2 });
      }
      if (t === TURN) shift(boss, "2", 16);
      if (t > COLLAPSE) boss.vel = { x: 0, y: 0, z: 0 };
      if (t === TURN + 1) run.sun = light(boss, SUN, heart, { size: 0.4, kind: "ei", life: 2000 });
      if (t > TURN + 1 && t < BIRTH) {
        if (t % 3 === 0) {
          run.sun?.go(heart);
          run.sun?.grow(0.4 + (t - TURN) / (BIRTH - TURN) * 2);
          gather(boss, heart, 16, 14, HEX[EMBER]);
        }
        if (t % 12 === 0) sparks(boss, heart, 18, 2.4, 7, HEX[EMBER]);          // (kein großes Licht um die Sonne: siehe ascend)
      }
      if (t === BIRTH) {
        run.sun?.remove();
        become(boss, 3);
        fill(boss, 0);
        conceal(boss, "all", false);
        shine(boss, false, 1);
        for (const [color, size] of [[EMBER, 16], [GOLD, 12], [WHITE, 9]]) glare(boss, heart, color, size, 12);
        sparks(boss, heart, 60, 4, 12);
        fx.burst(boss.dimension, "flame", heart, { n: 60, radius: 3, speed: 9, size: 0.8, ticks: 26 });
        snd(boss, "supernova", 7, 1.3);
        boss.shake(120, 1, 24);
        speak(boss, "almighty");
        headline(boss, "§6§l", text("boss.kingdomsatwar.schrolli_almighty"), ["§e", text("boss.kingdomsatwar.schrolli_almighty.title")], 90, "schrolli_almighty");
        for (const player of everybody(boss)) moment(player, "boss_schrolli_almighty");
      }
      if (t > BIRTH && t <= FULL) {
        if (t % 4 === 0) fill(boss, (t - BIRTH) / (FULL - BIRTH));
        if (t % 4 === 0) gather(boss, raised(boss.pos, 5), 12, 9, HEX[GOLD]);
        faceNearest(boss, 8);
      }
      if (t === WAVE) {
        roll(boss, EMBER, 0.95, 54, 16);
        fx.wave(boss.dimension, boss.ground(c, 2, 12), 1.4, 44, 48, { color: HEX[GOLD], sprite: "flame" });
      }
      if (t >= 290) boss.endScene(true);
    },
    end: () => finished(boss, 3),
  });
}
/** Am Ende einer Verwandlung – auch wenn sie abbrach: Er ist ganz in seiner neuen Gestalt. */
function finished(boss, f) {
  boss.data.waiting = false;
  if (form(boss) < f) become(boss, f);
  boss.health.resetToMaxValue();
  shine(boss, false);
  if (boss.data.hidden) conceal(boss, "all", false);
  clearProps(boss, "ei");
  boss.idle = f > 2 ? 14 : 16;
}

// ---------------------------------------------------------------------------------------------------------------- Kampf
/** Zwischen den Künsten: in der Luft kreisen, am Boden auf das Ziel zu schreiten. Was zu seiner Zeit kommen muss, kommt sofort. */
function move(boss, target) {
  const due = forced(boss);
  if (grounded(boss)) {
    const reach = 5.2 * grown(boss), speed = truly(boss) ? 0.34 : 0.28, l = target.location, d = flat(l, boss.pos), f = toward(boss, l);
    const go = d > reach + 1 ? speed : d < reach - 2.5 ? -speed * 0.45 : 0, side = Math.sin(boss.age * 0.035) * speed * 0.35;
    walk(boss, { x: f.x * go - f.z * side, z: f.z * go + f.x * side });
    boss.turnTo(l, 14);
    if (due) boss.idle = Math.min(boss.idle, 1);
    return;
  }
  hover(boss, target, 11, 8);
  boss.turnTo(target.location, 12);
  if (!due) return;
  boss.data.keep.done = `${boss.data.keep.done ?? ""}${due};`;
  boss.dirty = true;
  boss.idle = 20;
  boss.force(FORCED[due] ?? due, target);
}
/** Pausen wie in Java: je schwächer, desto kürzer; in der Wahren Gestalt kaum, am Boden dichter. */
function pause(boss) {
  const f = form(boss), k = boss.share, low = grounded(boss) ? [k > 0.7 ? 18 : 12, 8, 5][f - 1] : [k > 0.7 ? 30 : k > 0.4 ? 22 : 16, 12, 8][f - 1];
  return [low, low + (boss.lastAttack === "descend" ? 6 : 12)];
}
/** Was er an Wendepunkten sagt. */
const SAYS = [[[0.7, "dust"], [0.4, "enough"]], [[0.5, "stars"]], [[0.5, "sun_heart"]]];
function milestones(boss) {
  for (const [share, line] of SAYS[form(boss) - 1]) if (boss.share < share && !boss.data.said?.[line]) return speakOnce(boss, line);
}

/** Schwingenwehr, abgelenkte Geschosse, Taumeln, die steckende Klinge, die Neuschöpfung. */
function guard(boss, hit) {
  const now = boss.attack?.name, t = boss.t, { attacker, projectile } = hit;
  if (boss.data.hidden || (now === "timestop" && t >= FREEZE && t < RESUME)) return 0;
  // kein Trank wirkt auf ihn: weder Gift und Verdorren noch ein Wurftrank des Schadens
  if (hit.cause === "wither" || (hit.cause === "magic" && !attacker) || /potion/.test(projectile?.isValid ? projectile.typeId : "")) return 0;
  const from = projectile?.location ?? attacker?.location, bounce = () => {
    const p = projectile?.isValid ? { ...projectile.location } : raised(boss.pos, 3);
    boss.after(1, () => {
      sparks(boss, p, 12, 0.3, 4);
      boss.sound("AMETHYST_BLOCK_RESONATE", 1.6, 1.2, p);
    });
    return 0;
  };
  if (now === "guard" && t >= 3 && t < WEHR - 7 && from) {
    if (boss.angleTo(from) > 100) hit.amount *= 1.3;
    else if (projectile) return bounce();
    else if (attacker && boss.foes.is(attacker)) {
      boss.after(1, () => parry(boss, attacker));
      return 0;
    }
  }
  if (truly(boss) && projectile && Math.random() < (almighty(boss) ? 0.25 : 0.15)) return bounce();
  let { amount } = hit;
  if (now === "stunned") amount *= 1.5;
  if (now === "plunge" && t >= IMPACT - 1 && t < STUCK) amount *= 1.3;
  if (now === "recreation") boss.data.channel = (boss.data.channel ?? 0) + Math.min(amount, boss.body.health * 0.05);
  return amount;
}

/** Licht rieselt von den Schwingen; die Wahre Gestalt schimmert, der Allmächtige glüht. */
function shimmer(boss) {
  const { dimension, age } = boss, s = grown(boss), f = form(boss);
  if (age % 7 === 0) fx.burst(dimension, "star", boss.point(rand(1.2, 4.7) * s * (Math.random() < 0.5 ? 1 : -1), rand(2.6, 4.6) * s, -0.4), { n: 2, radius: 0.3, speed: 0.3, lift: -0.4, size: 0.24, ticks: 26, color: HEX[GOLD] });
  if (f === 2 && age % 6 === 0) fx.burst(dimension, "glow", raised(boss.pos, rand(1, 7)), { n: 2, radius: 2.2, speed: 0.3, size: 0.22, ticks: 20, color: HEX[age % 12 ? COSMIC : WHITE] });
  if (f === 3 && age % 5 === 0) fx.burst(dimension, "flame", raised(boss.pos, rand(1, 8)), { n: 3, radius: 2.4, speed: 0.4, lift: 1.4, size: 0.4, ticks: 20 });
  if (!grounded(boss) && age % 12 === 0) {
    const g = boss.ground(boss.pos, 0, 16);
    if (boss.pos.y - g.y < 14) fx.ring(dimension, "star", g, rand(1.5, 4), { n: 6, up: 0.6, ticks: 16, size: 0.18, color: HEX[HOLY] });
  }
}

defineBoss("kingdomsatwar:schrolli", {
  name: "boss.kingdomsatwar.schrolli", title: "boss.kingdomsatwar.schrolli.title", bar: "schrolli", music: MUSIC[0], element: "light", color: HEX[GOLD], voice: VOICE,
  reach: 96, tall: 90, phases: [0.7, 0.4], pause, chain: false, patience: 1200, party: "awaken", perAlly: 0.25, xp: 1000, cap: 0.05, floats: true, cause: "entityAttack", tempo: () => 1, even: true,
  power: boss => [1, 1.35, 1.6][form(boss) - 1],
  attacks: [...SKY_ARTS, ...BLADE_ARTS, ...TRUE_ARTS, ...SUN_ARTS],
  move, guard,
  fury: { element: "light", attacks: ["rain", "sectors"], voice: "word", pitch: 1 }, sky: SKY.creator,

  /** Beim ersten tödlichen Treffer steigt er in die Wahre Gestalt auf, beim zweiten wird er zum Allmächtigen. Erst beim dritten Mal vergeht er. */
  refuseDeath(boss) {
    if (form(boss) > 2) return false;
    (boss.data.keep ??= {});
    boss.health.setCurrentValue(1);
    if (boss.data.keep.rising) return true;
    if (truly(boss)) transcend(boss);
    else ascend(boss);
    return true;
  },
  onSpawn: boss => (boss.data.keep = {}),
  onLoad(boss) {
    const keep = (boss.data.keep ??= {});
    reveal(boss);
    if (keep.rising) {                                       // mitten in der Verwandlung gespeichert: Sie ist geschehen
      become(boss, keep.rising);
      boss.health.resetToMaxValue();
    } else dress(boss);
    settle(boss, false);
  },
  onReset(boss) {
    boss.data.keep = {};
    boss.data.said = boss.data.stance = boss.data.recent = undefined;
    clearProps(boss);
    reveal(boss);
    dress(boss);
  },
  tick(boss) {
    if (boss.state === "sleep" || boss.data.hidden) return;
    const low = grounded(boss) && boss.fighting && !boss.scene;
    if (low !== !!boss.data.low) settle(boss, low);
    // am Boden hält er die Füße auf den Steinen (außer im Sprung und im Sturz)
    if (low && !(boss.attack?.name === "plunge" && boss.t <= IMPACT)) stick(boss);
    if (boss.state === "dying") return;
    shimmer(boss);
  if (boss.age % 20 === 0) for (const { typeId } of boss.entity.getEffects()) boss.entity.removeEffect(typeId);
    if (boss.age % 20 === 0 && boss.fighting && !boss.scene) milestones(boss);
    if (boss.attack && boss.t === 1 && boss.data.counted !== boss.attack) {
      boss.data.counted = boss.attack;
      boss.data.sinceTime = (boss.data.sinceTime ?? 99) + 1;
      boss.data.sinceBang = (boss.data.sinceBang ?? 99) + 1;
    }
    if (!boss.attack) boss.data.counted = undefined;
  },
  /** Ohne Gegner: über der Mitte schweben und sich langsam erholen. Draußen in der Welt geht er nach einer Minute. */
  linger(boss) {
    const a = boss.age * 0.01, c = boss.arena;
    if (grounded(boss)) settle(boss, false);
    steer(boss, { x: c.x + Math.cos(a) * 6, y: c.y + 12 + Math.sin(boss.age * 0.03) * 1.5, z: c.z + Math.sin(a) * 6 }, 0.05, 0.35);
    if (boss.alone > 200 && boss.age % 20 === 0) boss.heal(boss.health.effectiveMax * 0.02);
  },
  goHome: boss => boss.setState("slumber"),
  /** Fort von seinem Hof (core/home.js): Eine Säule aus Licht, und er schwebt wieder darüber. */
  comeBack(boss) {
    const c = boss.arena;
    glare(boss, raised(boss.pos, 3), WHITE, 6);
    settle(boss, false);
    boss.place(raised(c, 12));
    fx.pillar(boss.dimension, c, 3, 40, 30, HEX[HOLY]);
    glare(boss, raised(boss.pos, 3), WHITE, 8);
    snd(boss, "wings", 4, 0.7);
  },
  lootAt(boss) {
    // im Hof: vor dem Thron
    const c = boss.arena;
    return raised(arenaWorld(boss.dimension) ? boss.ground({ x: c.x, y: c.y + 6, z: c.z - 26 }, 2, 12) : boss.ground(boss.pos, 4, 48), 0.5);
  },

  // In einer Säule aus Licht schwebt er aus dem Himmel herab, entfaltet die Schwingen, hebt das Zepter und spricht
  awaken: {
    ticks: 150,
    start(boss) {
      const c = boss.arena;
      dress(boss);
      settle(boss, false);
      boss.place(raised(c, 44));
      boss.gesture("attack_1");
      boss.pose("flash");
      snd(boss, "awaken", 6, 1, raised(c, 6));
      fx.pillar(boss.dimension, c, 4, 60, 102, HEX[HOLY]);
      circle(boss, c, 7, 92, GOLD);
      speak(boss, "awaken");
    },
    tick(boss, i) {
      const c = boss.arena, t = i;
      if (t <= 92) {
        const k = t / 92;
        boss.glide(raised(c, 44 - 35 * (1 - (1 - k) ** 3)));
        turnBy(boss, (1 - k) * 6);
        if (t % 4 === 0) gather(boss, raised(boss.pos, 3), 6, 7);
        if (t === 5) shine(boss, false, 1);
        if (t === 84) shine(boss, true);
      } else boss.vel = { x: 0, y: 0, z: 0 };
      if (t === 92) {
        shine(boss, false);
        snd(boss, "blast", 5, 0.7);
        glare(boss, raised(boss.pos, 4), WHITE, 10, 10);
        sparks(boss, raised(boss.pos, 4), 60, 2.6, 5);
        fx.wave(boss.dimension, c, 2, 42, 40, { color: HEX[GOLD], sprite: "star" });
        speak(boss, "creator");
      }
      if (t > 60) faceNearest(boss, 6);
    },
    end: boss => boss.setMode("air"),
  },
  // Niemand mehr da: Er steigt in einer Säule aus Licht empor und ist fort
  slumber: {
    ticks: 64, vanish: true,
    tick(boss, i) {
      if (i === 1) {
        snd(boss, "ascend", 4, 1.4);
        fx.pillar(boss.dimension, boss.ground(boss.pos, 2, 48), 3, 60, 60, HEX[HOLY]);
      }
      boss.vel = { x: 0, y: 0.25 + i * 0.02, z: 0 };
      if (i === 63) glare(boss, raised(boss.pos, 3), WHITE, 8);
    },
  },
  onFall(boss) {
    clearProps(boss);
    boss.jobs = [];
    boss.setMode("air");
    shine(boss, false);
    snd(boss, "death", 6, 1);
    speak(boss, "defeated");
  },
  // Risse aus Licht brechen aus ihm, die Räder lösen sich, er sinkt langsam herab und spricht ein letztes Mal; dann steigt eine Säule in den Himmel
  death: {
    ticks: 260,
    tick(boss, i) {
      const heart = raised(boss.pos, boss.body.height * 0.55), { dimension } = boss;
      boss.vel = { x: 0, y: i < 200 && boss.pos.y > boss.arena.y + 1 ? -0.02 : 0, z: 0 };
      if (i % 8 === 0 && i < 244) {
        const p = { x: heart.x + rand(-1.5, 1.5), y: heart.y + rand(-2, 2), z: heart.z + rand(-1.5, 1.5) };
        glare(boss, p, [HOLY, COSMIC, EMBER][form(boss) - 1], 3 + i / 60, 8);
        sparks(boss, p, 12 + i / 10, 0.5, 5);
        snd(boss, "blast", 1.5 + i / 100, 1.4 - i / 400, p);
      }
      if (i === 120) speak(boss, "farewell");
      if (i === 200) sky(boss, { flare: 1, reveal: 0, sunrise: 0, eclipse: 0 });
      if (i === 108) shine(boss, true, 2);
      if (i === 200) {
        fx.pillar(dimension, boss.ground(boss.pos, 2, 48), 5, 90, 60, HEX[WHITE]);
        snd(boss, "ascend", 6, 0.8);
      }
      if (i > 200 && i < 244 && i % 3 === 0) gather(boss, heart, 10, 14);
      if (i !== 244) return;
      for (const [color, size] of [[GOLD, 16], [WHITE, 11]]) glare(boss, heart, color, size, 14);
      sparks(boss, heart, 60, 4, 16);
      fx.burst(dimension, "star", heart, { n: 60, radius: 2, speed: 12, size: 0.5, ticks: 40, color: HEX[GOLD] });
      fx.wave(dimension, boss.ground(boss.pos, 2, 48), 2, 60, 44, { color: HEX[WHITE], sprite: "star" });
      snd(boss, "supernova", 6, 1.4);
      boss.shake(120, 1, 26);
      conceal(boss);
      for (const player of everybody(boss)) whiten(player, { rise: 0.1, hold: 0.3, fall: 1.6 });
    },
    end(boss) {
      for (const player of everyone()) tell(player, "§6", text("message.kingdomsatwar.schrolli.defeated"));
    },
  },
});
