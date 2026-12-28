// Manuel der Dungeon Master: Auf der höchsten Stufe wartet er am Ende des Dungeons, bis ihn jemand anspricht – „Würfelt Initiative!“. Was seine Künste
// anrichten, entscheiden seine Zwanzigseiter: Eine Eins macht ihn selbst verwundbar, eine Zwanzig trifft kritisch. Er baut Fallen, würfelt Begegnungen und
// Flüche und versteckt sich hinter seinem Spielleiterschirm. Zahlen und Ablauf wie in Java (DungeonMasterEntity, MasterDieEntity).
//
// Vor einem Schlund stehen und nach der Stufe fragen darf er auch: `placeManuel(dimension, at, yaw)` stellt ihn dort auf (er kämpft dann nicht), und wer
// ihn anspricht, kommt bei `manuelAtGate((entity, player) => …)` an.
import { emit } from "../../core/bus.js";
import { alive } from "../../core/combat.js";
import { row } from "../../core/shapes.js";
import { actionbar, t as text, tell } from "../../core/text.js";
import { clamp } from "../../core/vec.js";
import { talk } from "../../craft/talk.js";
import { attack, bossOf, clear, defineBoss, fighter, fx, groundY, over, segmentDistance, stands, toward } from "../core/index.js";
import { stance } from "./mini.js";
import { backOf } from "./arts.js";
import { burn, flat, footing, ill, isPlayer, middle, play, rand, servant, sparks } from "./tools.js";

const VIOLET = 0xb07cff, GOLD = 0xffd35a, RED = 0xff3a2a, ID = "kingdomsatwar:dungeon_master", GATE = "kaw:tor";
const SMOKE = { sprite: "smoke", color: 0x4a2e6a };
const voice = (kind, volume = 2, pitch = 1) => [`kingdomsatwar:entity.dungeon_master.${kind}`, volume, pitch];
const key = name => `message.kingdomsatwar.dungeon_master.${name}`;
const laugh = boss => play(boss, voice("laugh", 2.4, rand(0.95, 1.05)));
const clatter = (boss, at = boss.pos, volume = 1.2) => play(boss, [...[0, 1, 2].map(k => ["BONE_BLOCK_HIT", volume, 1.4 + k * 0.15]), ["DECORATED_POT_INSERT", volume, 1.6]], at);
/** Er sagt etwas (im Chat, wie in Java) – allen, die ihn hören. */
const says = (boss, name) => {
  for (const player of boss.dimension.getPlayers({ location: boss.pos, maxDistance: 40 })) tell(player, "§d", text(key("says"), boss.title, text(key(name))));
};
/** Zwölf Sekunden lang hat er eine Natürliche Zwanzig: schneller, härter, und seine Würfel zeigen mindestens zehn. */
const raging = boss => boss.age < (boss.data.lucky ?? 0);
const clumsy = boss => boss.age < (boss.data.fumble ?? 0);
/** Gewöhnliche Gegner der Gruft; ein Dungeon anderer Art nennt seine eigenen (`monsters` bei startBossRoom). */
const CROWD = ["minecraft:zombie", "minecraft:zombie", "minecraft:skeleton", ...["crypt_crawler", "crypt_crawler", "bone_caller", "wailing_spirit"].map(id => `kingdomsatwar:${id}`)];
const dice = boss => (boss.data.dice ??= new Set());
const crowd = boss => boss.minionCount() - [...dice(boss)].filter(id => boss.minions.has(id)).length;

/** Steht er da und wartet (mit Knopf zum Ansprechen am Handy)? */
function waits(boss, on, gate = false) {
  stance(boss, "waits", on && !gate);
  stance(boss, "gate", on && gate);
  boss.entity.triggerEvent(on ? "kaw:wartet_an" : "kaw:wartet_aus");
}
const atGate = boss => boss.entity.hasTag(GATE);

// ------------------------------------------------------------------------------------------------ der Würfel
const FALL = 0.06, SHOW = 16;
function throwDie(boss, target, spread = 0) {
  const { dimension } = boss, at = boss.point(-0.3, 2, 0.4), v = target.getVelocity(), l = target.location;
  const to = { x: l.x + v.x * 10 + rand(-spread, spread), y: l.y + 0.2, z: l.z + v.z * 10 + rand(-spread, spread) }, time = clamp(flat(at, to) / 0.75, 12, 30);
  const w = { x: (to.x - at.x) / time, y: (to.y - at.y + 0.5 * FALL * time * time) / time, z: (to.z - at.z) / time };
  const e = boss.summon("kingdomsatwar:master_die", at);
  if (!e) return;
  dice(boss).add(e.id);
  play(boss, ["SNOWBALL_THROW", 1.4, 0.5]);
  let bounces = 0, rolled = 0, since = 0;
  boss.during(130, i => {
    if (!e.isValid) return false;
    if (rolled) return ++since < SHOW;
    w.y -= FALL;
    const next = { x: at.x + w.x, y: at.y + w.y, z: at.z + w.z }, ground = w.y < 0 ? groundY(dimension, { x: next.x, y: at.y + 0.2, z: next.z }, 0.3, 1.6) : undefined;
    const floor = ground !== undefined && next.y <= ground, wall = !clear(dimension, { ...at, y: at.y + 0.3 }, { x: next.x + w.x, y: at.y + 0.3, z: next.z + w.z });
    if (floor) next.y = ground;
    if (wall) [next.x, next.z] = [at.x, at.z];
    if (floor || wall) {
      bounces++;
      clatter(boss, at, 0.8);
      [w.x, w.y, w.z] = [w.x * (wall ? -0.4 : 0.6), Math.abs(w.y) * 0.42, w.z * (wall ? -0.4 : 0.6)];
    }
    Object.assign(at, next);
    e.teleport(at);
    if (i % 3 === 0) fx.burst(dimension, "glow", { ...at, y: at.y + 0.3 }, { n: 3, radius: 0.15, speed: 0.4, size: 0.18, color: VIOLET });
    const touched = boss.around(at, 0.95, 0.9).length > 0;
    if (!touched && bounces < 2 && i < 70) return true;
    rolled = 1 + Math.floor(Math.random() * 20);
    if (raging(boss)) rolled = Math.max(rolled, 10);
    const rest = groundY(dimension, { ...at, y: at.y + 0.3 }, 0.3, 4);
    if (rest !== undefined) at.y = rest;
    e.teleport(at);
    e.setProperty("kingdomsatwar:lies", true);
    e.nameTag = `§l${rolled === 20 ? "§6" : rolled === 1 ? "§7" : rolled >= 15 ? "§c" : "§d"}${rolled}`;
    play(boss, ["NOTE_BLOCK_BELL", 1.4, 0.5 + rolled * 0.05], at);
    if (rolled > 1) fx.circle(dimension, at, reachOf(rolled), SHOW, { color: rolled === 20 ? GOLD : VIOLET });
    return true;
  }, () => {
    dice(boss).delete(e.id);
    boss.minions.delete(e.id);
    if (e.isValid) e.remove();
    if (rolled) burst(boss, at, rolled);
  });
}
const reachOf = n => (n >= 20 ? 5 : 1.8 + n * 0.12);
/** Was die Zahl anrichtet. */
function burst(boss, at, n) {
  const { dimension } = boss;
  if (boss.state === "dying") return;
  if (n === 1) {
    boss.data.fumble = boss.age + 60;
    says(boss, "fumble");
    play(boss, [["FIRE_EXTINGUISH", 1.2, 0.7]], at);
    boss.say("hurt", 1.8, 0.9);
    sparks(boss, { sprite: "smoke", color: 0x8a8a90 }, at, { n: 14, radius: 0.2, speed: 1 });
    return;
  }
  const crit = n >= 20, r = reachOf(n), damage = crit ? 18 : 3 + n * 0.55;
  play(boss, ["GENERIC_EXPLODE", crit ? 2.4 : 1.2, crit ? 0.7 : 1.2], at);
  fx.wave(dimension, at, 0.3, r, 7, { color: crit ? GOLD : VIOLET, sprite: crit ? "flame" : "star" });
  fx.burst(dimension, crit ? "flame" : "star", { ...at, y: at.y + 0.4 }, { n: crit ? 70 : 28, radius: 0.5, speed: r * 2.4, size: 0.4, color: crit ? undefined : VIOLET });
  if (crit) {
    fx.blast(dimension, { ...at, y: at.y + 0.5 });
    boss.shake(24, 0.8, 14);
    says(boss, "crit");
  }
  for (const e of boss.around(at, r + 0.3, 2.4)) {
    const f = 1 - 0.5 * Math.min(1, Math.max(0, flat(e.location, at) - 0.3) / r);
    boss.hit([e], { damage: damage * f, cause: "magic", push: [0.6, 0.35], from: at, afflict: crit ? burn(4) : undefined });
  }
}

/** Die Flüche, die er würfeln kann (zehn Sekunden, für alle in der Halle). */
const CURSES = [["slowness", 200, 1, "leaden_limbs"], ["weakness", 200, 1, "feeble"], ["darkness", 200, 0, "eternal_night"], ["hunger", 200, 2, "wolf_hunger"], ["mining_fatigue", 200, 1, "lame_arms"],
  ["nausea", 100, 0, "spoiled_potions"]];

defineBoss(ID, {
  start: "sleep", name: "boss.kingdomsatwar.dungeon_master", bar: "dungeon_master", voice: "kingdomsatwar:entity.dungeon_master", color: VIOLET, element: "void", music: "magic", xp: 450,
  reach: 40, leash: 46, tall: 24, patience: 600, phases: [0.6, 0.25], chain: false, tempo: () => 1, even: true, turnRate: 12,
  pause(boss) {
    const ticks = [34, 26, 18][boss.phase - 1] / (raging(boss) ? 2 : 1);
    return [ticks, ticks];
  },
  power: boss => [1, 1.1, 1.2][boss.phase - 1] * (raging(boss) ? 1.25 : 1),
  // ein Würfelwurf entscheidet, wer beginnt: Er lacht, dann geht es los
  awaken: {
    ticks: 30,
    start(boss) {
      waits(boss, false);
      boss.yaw = boss.head = boss.entity.getRotation().y;
      boss.gesture("attack_10");
      laugh(boss);
      says(boss, "challenge");
    },
    tick(boss, i) {
      if (boss.target?.isValid) boss.turnTo(boss.target.location, 12);
      if (i % 6 === 0) fx.ring(boss.dimension, "glow", { ...boss.pos, y: boss.pos.y + 0.3 }, 0.8, { n: 12, grow: 3, up: 1, ticks: 14, color: VIOLET });
    },
  },
  transition: {
    ticks: 30, clip: "attack_10",
    tick(boss, i, phase) {
      if (i === 0) {
        says(boss, phase === 2 ? "phase2" : "phase3");
        if (phase === 2) laugh(boss);
        else boss.gesture("attack_8");
      }
      if (i % 6 === 0) fx.ring(boss.dimension, "glow", { ...boss.pos, y: boss.pos.y + 0.3 }, 0.8, { n: 14, grow: 4, up: 1.4, ticks: 14, color: phase === 2 ? VIOLET : GOLD });
      if (phase === 3 && i === 20) lucky(boss);
    },
  },
  // er hält Abstand: nicht zu weit, nicht zu nah
  move(boss, target) {
    const d = flat(target.location, boss.pos), v = 0.28 * (raging(boss) ? 1.25 : 1), speed = 2.16 * v * v;
    if (d > 9) return void boss.chase(target, { stopAt: 8, speed, turnRate: 12 });
    boss.turnTo(target.location, 14);
    if (d >= 2.5) return boss.stop();
    const away = toward(target.location, boss.pos, { x: -boss.forward.x, y: 0, z: -boss.forward.z }), to = { x: boss.pos.x + away.x * 1.5, y: boss.pos.y + 1, z: boss.pos.z + away.z * 1.5 };
    boss.vel = clear(boss.dimension, { ...boss.pos, y: boss.pos.y + 1 }, to) ? { x: away.x * speed * 0.8, y: 0, z: away.z * speed * 0.8 } : { x: 0, y: 0, z: 0 };
    return undefined;
  },
  tick(boss) {
    const { age, state } = boss;
    if (state === "sleep") {
      // er wartet und sieht dem Nächsten entgegen
      if (age % 4) return;
      if (age % 100 === 0) sparks(boss, { sprite: "glow", color: VIOLET }, boss.point(-0.55, 1.7, 0.3), { n: 5, radius: 0.25, speed: 0.4, size: 0.16 });
      const near = age % 8 === 0 && boss.dimension.getPlayers({ location: boss.pos, maxDistance: 12, closest: 1 })[0];
      if (near) boss.data.guest = near;
      const { guest } = boss.data;
      if (!guest?.isValid || flat(guest.location, boss.pos) > 13) return;
      boss.turnTo(guest.location, 16);
      boss.entity.setRotation({ x: 0, y: boss.yaw });
      return;
    }
    if (state !== "fight") return;
    if (raging(boss)) {
      if (age % 4 === 0 && !boss.attack && boss.idle > 1) boss.idle -= 4;
      if (age % 12 === 0) fx.ring(boss.dimension, "glow", { ...boss.pos, y: boss.pos.y + 0.2 }, 0.8, { n: 10, up: 2.2, spin: 120, ticks: 14, size: 0.18, color: GOLD });
    } else if (age % 30 === 0) sparks(boss, { sprite: "glow", color: VIOLET }, boss.point(-0.55, 1.7, 0.3), { n: 3, radius: 0.2, speed: 0.3, size: 0.15 });
    if (clumsy(boss) && age % 8 === 0) fx.ring(boss.dimension, "star", boss.point(0, 2.5, 0), 0.6, { n: 6, spin: 240, ticks: 10, size: 0.2, color: 0xc8c8d0 });
  },
  // hinter dem Schirm: Von vorn prallen Geschosse ab, Hiebe tun ein Drittel; nach einer Eins trifft ihn alles härter
  guard(boss, hit) {
    let { amount } = hit;
    if (boss.attack?.name === "screen" && boss.t >= 8) {
      const from = (hit.projectile ?? hit.attacker)?.location;
      if (from && boss.angleTo(from) < 72) {
        if (hit.projectile) {
          hit.cancel = true;
          boss.after(1, () => play(boss, ["SHIELD_BLOCK", 1.2, 0.8]));
          return undefined;
        }
        amount *= 0.3;
      }
    }
    return clumsy(boss) ? amount * 1.5 : amount;
  },
  goHome(boss) {
    sparks(boss, SMOKE, boss.center, { n: 40, radius: 0.6, speed: 1.6, size: 0.7 });
    boss.place(boss.home);
    sparks(boss, SMOKE, boss.center, { n: 40, radius: 0.6, speed: 1.6, size: 0.7 });
    says(boss, "reset");
    boss.setState("slumber");
  },
  slumber: { ticks: 2 },
  placed: atGate,                                          // (vor einem Schlund kämpft er nicht, auch wenn ihn dort kein Bauwerk gesetzt hat)
  onSpawn: boss => waits(boss, true, atGate(boss)),
  onReset(boss) {
    Object.assign(boss.data, { lucky: 0, fumble: 0 });
    stance(boss, "screen", false);
    waits(boss, true, atGate(boss));
  },
  onLoad(boss) {
    stance(boss, "screen", false);
    waits(boss, boss.state === "sleep", atGate(boss));
  },
  // in seiner Halle (startBossRoom): Er kündigt sich an und wartet, bis ihn jemand anspricht
  settle(boss, players, { monsters } = {}) {
    if (monsters?.length) boss.data.keep = { ...boss.data.keep, monsters };
    laugh(boss);
    sparks(boss, SMOKE, boss.center, { n: 60, radius: 0.7, speed: 2, size: 0.8 });
    for (const player of players) tell(player, "§d", text(key("waiting")));
  },
  enter: () => undefined,
  attacks: [
    // das Regelbuch auf den Kopf
    attack({
      name: "melee", clip: "attack_9", ticks: 16, lands: 8, cooldown: 0, turn: 5, turnRate: 16, again: false, weight: (boss, target, d) => (d <= 4 ? 3 : 0),
      tick(boss, target, t) {
        if (t === 1) fx.fan(boss.dimension, boss.pos, boss.forward, 60, 3.6, 8, { color: VIOLET });
        if (t !== 8 || !stands(l => flat(l, boss.pos) <= 3.6)(target)) return;
        play(boss, [["PLAYER_ATTACK_STRONG", 1.6, 0.7], ["BOOK_PUT", 1.6, 0.7]]);
        boss.hit([target], { damage: 14, push: [0.9, 0.3] });
      },
    }),
    // der Wurf: im letzten Akt gleich zwei Würfel
    attack({
      name: "die", clip: "attack_1", ticks: 28, cooldown: 0, turn: 15, turnRate: 14, again: false, weight: (boss, target, d) => (d <= 4 ? 0 : d <= 13 ? 3 : 2),
      tick(boss, target, t) {
        if (t === 4) clatter(boss);
        if (t !== 16) return;
        throwDie(boss, target);
        if (boss.phase >= 3) throwDie(boss, target, 3);
      },
    }),
    // Fallen: Linien durch die Halle glühen rot, dann schnellen Stacheln heraus
    attack({
      name: "traps", clip: "attack_2", ticks: 48, cooldown: 0, turn: 30, again: false, weight: (boss, target, d) => (d <= 4 ? 1 : d <= 13 ? 2 : 0),
      tick(boss, target, t, run) {
        const { dimension } = boss;
        if (t === 8) {
          play(boss, ["ILLUSIONER_CAST_SPELL", 2, 0.8]);
          const c = footing(boss, target.location) ?? { ...target.location }, n = boss.phase >= 2 ? 4 : 3, first = rand(0, Math.PI);
          run.lines = Array.from({ length: n }, (_, k) => {
            const a = first + k * Math.PI / n, end = s => ({ x: c.x + Math.cos(a) * s, y: c.y, z: c.z + Math.sin(a) * s });
            return [end(-9), end(9)];
          });
          for (const [a, b] of run.lines) {
            for (const side of [-0.45, 0.45]) {
              const w = toward(a, b), s = { x: -w.z * side, z: w.x * side };
              fx.line(dimension, "glow", { x: a.x + s.x, y: a.y + 0.14, z: a.z + s.z }, { x: b.x + s.x, y: b.y + 0.14, z: b.z + s.z }, { n: 44, color: RED, size: 0.17, ticks: 30, spread: 0.04 });
            }
          }
          run.c = c;
        }
        if (t > 8 && t < 38 && t % 8 === 0) for (const [a, b] of run.lines) fx.line(dimension, "glow", { ...a, y: a.y + 0.2 }, { ...b, y: b.y + 0.2 }, { n: 20, color: RED, size: 0.24, ticks: 9, spread: 0.3 });
        if (t !== 38 || !run.lines) return;
        play(boss, [["TRIDENT_RIPTIDE_1", 2, 0.6], ["ANVIL_LAND", 0.7, 1.6]], run.c);
        for (const [a, b] of run.lines) {
          const w = toward(a, b), ground = p => footing(boss, { ...p, y: a.y + 0.5 }, 1, 3)?.y;
          if (row(dimension, a, Math.atan2(-w.x, w.z) * 180 / Math.PI, { count: 12, step: flat(a, b) / 11, size: 0.65, ticks: 16, tint: 0xc8ccd8, ground })) continue;
          for (let s = 0; s <= 12; s++) {
            const p = { x: a.x + (b.x - a.x) * s / 12, y: a.y + 0.5, z: a.z + (b.z - a.z) * s / 12 }, at = footing(boss, p, 1, 3);
            if (at) fx.stand(dimension, "spike", at, { width: 1.3, height: 1.7, ticks: 16, rise: 0.04, color: 0xc8ccd8 });
          }
        }
        const level = p => ({ ...p, y: 0 });
        const caught = boss.around(run.c, 10, 3).filter(stands(l => l.y - run.c.y < 1.6 && run.lines.some(([a, b]) => segmentDistance(level(l), level(a), level(b)) < 0.85)));
        boss.hit(caught, { damage: 11, cause: "magic", push: [0, 0.55] });
      },
    }),
    // Zufallsbegegnung: Kreise aus Rauch, dann stehen Gegner darin
    attack({
      name: "encounter", clip: "attack_3", ticks: 38, cooldown: 0, turn: 30, again: false, weight: boss => (crowd(boss) < 6 ? (boss.phase === 1 ? 1 : 2) : 0),
      tick(boss, target, t, run) {
        if (t === 4) {
          play(boss, voice("chant", 2));
          const n = Math.min(6 - crowd(boss), boss.phase === 1 ? 2 : 3), first = rand(0, Math.PI * 2), l = target.location;
          run.spots = Array.from({ length: n }, (_, k) => {
            const a = first + k * Math.PI * 2 / n + rand(-0.4, 0.4);
            return footing(boss, boss.inside({ x: l.x + Math.cos(a) * 5, y: l.y + 0.5, z: l.z + Math.sin(a) * 5 }, boss.reach - 2));
          }).filter(Boolean);
          for (const at of run.spots) {
            fx.circle(boss.dimension, at, 1, 26, { color: VIOLET });
            fx.flat(boss.dimension, "glyph", at, 1.3, 1.3, 26, { color: VIOLET, spin: 90 });
          }
        }
        if (t !== 30) return;
        play(boss, voice("cast", 2));
        const list = boss.data.keep?.monsters ?? CROWD;
        for (const at of run.spots) {
          servant(boss, list[Math.floor(Math.random() * list.length)], at, target);
          sparks(boss, SMOKE, { ...at, y: at.y + 0.8 }, { n: 24, radius: 0.4, speed: 1.6, size: 0.6 });
        }
      },
    }),
    // ein Fluch für alle in der Halle
    attack({
      name: "curse", clip: "attack_4", ticks: 38, cooldown: 0, phase: 2, turn: 26, again: false, weight: 1,
      tick(boss, target, t) {
        if (t === 4) play(boss, ["BOOK_PAGE_TURN", 2, 0.8]);
        if (t % 6 === 0 && t < 26) fx.ring(boss.dimension, "glow", boss.point(0, 1.8, 0.6), 0.9, { n: 12, spin: 260, ticks: 8, size: 0.18, color: VIOLET });
        if (t !== 26) return;
        const [effect, ticks, level, title] = CURSES[Math.floor(Math.random() * CURSES.length)];
        clatter(boss);
        play(boss, voice("cast", 2, 0.95));
        for (const e of boss.around(boss.pos, 32, 12)) {
          ill(effect, ticks, level)(e);
          fx.burst(boss.dimension, "glow", middle(e, 1), { n: 16, radius: 0.4, speed: 1.4, color: VIOLET });
          if (!isPlayer(e)) continue;
          boss.join(e);
          boss.data.hits = (boss.data.hits ?? 0) + 1;
          actionbar(e, "§d", text(key("curse"), text(`dungeon.kingdomsatwar.bane.${title}`)));
        }
      },
    }),
    // das Regelbuch auf den Boden: Ein Ring läuft hinaus – springen
    attack({
      name: "slam", clip: "attack_5", ticks: 36, cooldown: 0, turn: 10, again: false, weight: (boss, target, d) => (d <= 4 ? 3 : d <= 7 ? 2 : 0),
      start: boss => fx.circle(boss.dimension, boss.ground(boss.pos, 2, 4), 7.5, 16, { color: RED }),
      tick(boss, target, t, run) {
        if (t === 16) {
          run.at = boss.ground(boss.pos, 2, 4);
          run.once = new Set();
          play(boss, [["ANVIL_LAND", 2, 0.5], ["GENERIC_EXPLODE", 1, 1.2]]);
          boss.shake(20, 0.6, 12);
          fx.flat(boss.dimension, "cracks", run.at, 1.2, 2.4, 40, { color: VIOLET });
          fx.wave(boss.dimension, run.at, 1, 7.5, 14, { color: 0xe8dcff, sprite: "cloud" });
        }
        const age = t - 16 - fx.DELAY, r = 1 + age / 14 * 6.5;            // (er trifft, wenn man ihn bei sich sieht)
        if (age < 0 || age > 14) return;
        boss.hit(boss.around(run.at, r + 0.6, 1.5).filter(e => Math.abs(flat(e.location, run.at) - r) <= 0.6 && !over(e, run.at.y, 0.5)), { damage: 12, push: [0.8, 0.45], from: run.at, once: run.once });
      },
    }),
    // sein Zug: in einer Rauchwolke hinter das Ziel
    attack({
      name: "move", clip: "attack_6", ticks: 20, lands: 12, cooldown: 0, turn: 0, again: false, weight: (boss, target, d) => (d > 13 ? 3 : boss.phase >= 2 && d > 8 ? 1 : 0),
      tick(boss, target, t) {
        if (t === 6) {
          const at = backOf(boss, target, 2.2);
          if (at) {
            sparks(boss, SMOKE, boss.center, { n: 40, radius: 0.6, speed: 1.6, size: 0.7 });
            boss.place(at);
            sparks(boss, SMOKE, boss.center, { n: 40, radius: 0.6, speed: 1.6, size: 0.7 });
            play(boss, ["ILLUSIONER_MIRROR_MOVE", 1.8, 0.9]);
          }
          boss.turnTo(target.location, 360);
        }
        if (t !== 12 || !stands(l => flat(l, boss.pos) <= 3.8)(target)) return;
        play(boss, ["PLAYER_ATTACK_SWEEP", 1.6, 0.8]);
        fx.flat(boss.dimension, "slash", { ...boss.pos, y: boss.pos.y + 1.1 }, 1.4, 3.4, 7, { color: VIOLET, angle: -boss.yaw });
        boss.hit([target], { damage: 8.4 });
      },
    }),
    // der Schirm: Von vorn kommt nichts durch, und ab und zu fliegt ein Würfel darüber
    attack({
      name: "screen", clip: "attack_7", ticks: 120, cooldown: 0, phase: 2, turn: 120, turnRate: 2.2, steady: true, again: false, weight: (boss, target, d) => (d > 4 ? 2 : 0),
      start: boss => stance(boss, "screen", true),
      tick(boss, target, t) {
        if (t === 8) play(boss, [["WOODEN_TRAPDOOR_OPEN", 2, 0.6], ["ARMOR_EQUIP_IRON", 1.5, 0.7]]);
        if (t > 12 && t < 112 && t % 32 === 0) throwDie(boss, target);
        if (t === 118) play(boss, ["WOODEN_TRAPDOOR_CLOSE", 2, 0.6]);
      },
      stop: boss => stance(boss, "screen", false),
    }),
    // eine Natürliche Zwanzig – für ihn (nur beim Wechsel in den letzten Akt, siehe transition)
    attack({
      name: "nat20", clip: "attack_8", ticks: 30, cooldown: 0, phase: 3, weight: 0, turn: 20,
      tick(boss, target, t) {
        if (t === 4) clatter(boss, boss.point(0, 2.6, 0), 1.4);
        if (t === 20) lucky(boss);
      },
    }),
  ],
  // Er sinkt auf ein Knie, verneigt sich – und vergeht in violettem Rauch
  death: {
    ticks: 70,
    tick(boss, i) {
      if (i === 1) {
        boss.say("death", 3);
        says(boss, "defeated");
        for (const player of boss.players(40)) emit("feat", { player, id: "adventure/dungeon_master" });
      }
      if (i % 5 === 0) sparks(boss, { sprite: "glow", color: VIOLET }, boss.center, { n: 8, radius: 0.7, speed: 0.8, lift: 0.8 });
      if (i === 24) clatter(boss);
    },
    end(boss) {
      sparks(boss, SMOKE, boss.center, { n: 80, radius: 0.8, speed: 2, size: 0.9, ticks: 34 });
      sparks(boss, { sprite: "star", color: GOLD }, boss.center, { n: 40, radius: 0.7, speed: 4 });
      play(boss, ["ILLUSIONER_MIRROR_MOVE", 1.6, 0.8]);
    },
  },
});
function lucky(boss) {
  boss.data.lucky = boss.age + 240;
  play(boss, [["PLAYER_LEVELUP", 2.4, 0.6], ["TOTEM_USE", 1, 1.4]]);
  fx.burst(boss.dimension, "star", boss.center, { n: 90, radius: 0.8, speed: 6, color: GOLD, size: 0.45 });
  fx.wave(boss.dimension, boss.ground(boss.pos, 2, 4), 0.5, 5, 10, { color: GOLD, sprite: "star" });
  says(boss, "nat20");
}

// ------------------------------------------------------------------------------------------------ ansprechen
let ask;
/** Wer Manuel vor einem Schlund anspricht (be_dungeon: die Wahl der Stufe). */
export const manuelAtGate = fn => void (ask = fn);
/** Stellt ihn vor einen Schlund: Er winkt heran, kämpft nicht und ist unverwundbar. */
export function placeManuel(dimension, at, yaw = 0) {
  const entity = dimension.spawnEntity(ID, at, { initialRotation: yaw });
  entity.addTag(GATE);
  const boss = bossOf(entity);
  if (boss) {
    boss.home = { ...at };
    boss.yaw = yaw;
    waits(boss, true, true);
  }
  return entity;
}
talk(ID, (entity, player) => {
  const boss = bossOf(entity);
  if (entity.hasTag(GATE)) return void ask?.(entity, player);
  if (!boss || boss.state !== "sleep" || !alive(player)) return;
  if (!fighter(player)) return void actionbar(player, "§d", text(key("no_creative")));
  boss.awaken();
  boss.target = player;
});
