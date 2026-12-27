// Ritter Kuno von Rabenfels, Herr der Raubritterburg. Er hält Hof zu Pferd unter seinem Rabenbanner. Sein Lanzenritt bricht an einem gehobenen Schild –
// dann wankt er. Bei halbem Leben wirft ihn das Ross ab, und er kämpft zu Fuß weiter, mit Streitkolben und Schild. Zahlen wie in Java (RobberKnightEntity).
import { ItemStack, world } from "@minecraft/server";
import { onDamage } from "../../core/damage.js";
import { guard } from "../../core/time.js";
import { wear } from "../../gear/lib.js";
import { blocking, breakShield, disableShield } from "../../mobs/shield.js";
import { attack, fx, over, stands, toward } from "../core/index.js";
import { SKY } from "../welten/common.js";
import { guardian, pace } from "./guardian.js";
import { flat, footing, ill, isPlayer, places, play, rand, servant, sparks } from "./tools.js";
import { stance } from "./mini.js";
import { carries } from "../../mobs/shield.js";

const GOLD = 0xe4c254, RED = 0xc03a2a;
const say = (kind, volume = 2.5, pitch = 1) => [`kingdomsatwar:entity.robber_knight.${kind}`, volume, pitch];
const horse = (kind, volume = 2, pitch = 0.9) => [`HORSE_${kind}`, volume, pitch];
const DUST = { sprite: "dust", color: 0xd8c8a4 };
const riding = boss => !boss.data.foot;
const cloud = (boss, at, n = 20, radius = 0.8) => sparks(boss, DUST, { ...at, y: at.y + 0.3 }, { n, radius, speed: 2.4, size: 0.4 });

const SADDLE = { width: 1.7, height: 3.3, eye: 2.95, mouth: [0, 2.6, 1.6] }, FOOT = { width: 0.9, height: 2.4, eye: 2.1, mouth: [0, 1.9, 0.9] };
/** Zu Fuß (oder wieder im Sattel): Gestalt, Trefferkasten und Augenhöhe wechseln mit. */
function dismount(boss, on = true) {
  boss.data.foot = on;
  stance(boss, "mounted", on);                            // (die Haltung heißt in den Aufzeichnungen umgekehrt)
  Object.assign(boss.body, on ? FOOT : SADDLE);
  boss.entity.triggerEvent(on ? "kaw:zu_fuss" : "kaw:zu_pferd");
}

const STEED = "kingdomsatwar:warhorse", SADDLED = "kaw:kunos_rappe";
/** Sein Rappe flieht, gesattelt und herrenlos: Wer will, reitet ihn zu. Nur beim ersten Sturz. */
function bolt(boss) {
  boss.data.keep = { ...boss.data.keep, thrown: true };
  const { dimension } = boss, back = { x: -boss.forward.x, z: -boss.forward.z };
  const e = dimension.spawnEntity(STEED, boss.pos, { initialRotation: boss.yaw + 180, initialPersistence: true });
  e.setProperty("kingdomsatwar:look", 2);
  e.setDynamicProperty(SADDLED, true);
  e.triggerEvent("kaw:stray");
  play(boss, horse("GALLOP", 1.6, 1));
  boss.during(50, i => {
    if (!e.isValid) return false;
    const v = e.getVelocity();
    if (i > 2 && e.isOnGround) e.applyImpulse({ x: back.x * 0.42 - v.x, y: Math.hypot(v.x, v.z) < 0.1 && i > 8 ? 0.45 : 0, z: back.z * 0.42 - v.z });
    if (i % 6 === 0) cloud(boss, e.location, 6, 0.5);
    return true;
  });
}

// Fällt der Rappe, bleibt sein Sattel liegen
world.afterEvents.entityDie.subscribe(guard("Kunos Rappe", ({ deadEntity: e }) => {
  if (e.isValid && e.getDynamicProperty(SADDLED)) e.dimension.spawnItem(new ItemStack("minecraft:saddle"), { ...e.location, y: e.location.y + 0.8 });
}), { entityTypes: [STEED] });

/** Ein Schlag im Bogen vor ihm (halber Winkel in Grad; 180: rundum). */
const swing = (boss, range, half, damage, push, more) =>
  boss.hit(boss.around(boss.pos, range + 0.3, 2.6).filter(stands(l => flat(l, boss.pos) < 0.8 || boss.angleTo(l) <= half)), { damage, push: [push, 0.3 + push * 0.15], from: boss.pos, ...more });
/** Zeigt den Bogen am Boden an. */
function warn(boss, range, half, ticks) {
  const at = { ...boss.ground(boss.pos, 2, 4), y: boss.pos.y };
  if (half < 170) fx.fan(boss.dimension, at, boss.forward, half, range + 0.2, ticks, { color: GOLD });
  else fx.circle(boss.dimension, at, range + 0.2, ticks, { color: GOLD });
}
const slash = (boss, range, height = 1.1) => fx.flat(boss.dimension, "slash", { ...boss.pos, y: boss.pos.y + height }, range * 0.6, range, 7, { color: 0xfff0c8, angle: -boss.yaw });

/** Die Bolzen des Hagels sind nur zu sehen: Was sie treffen, sagt das Zeichen am Boden. */
const bolts = new Set();
onDamage("Bolzenhagel", 1, hit => {
  if (hit.projectile && bolts.has(hit.projectile.id)) hit.cancel = true;
});
function hail(boss, marks) {
  const flying = [];
  for (const m of marks) {
    for (let i = 0; i < 2; i++) {
      const e = boss.dimension.spawnEntity("minecraft:arrow", { x: m.x + rand(-0.6, 0.6), y: m.y + 13, z: m.z + rand(-0.6, 0.6) }), flight = e.getComponent("minecraft:projectile");
      flight.owner = boss.entity;
      flight.shoot({ x: 0, y: -2.6, z: 0 }, { uncertainty: 0 });
      bolts.add(e.id);
      flying.push(e);
    }
  }
  boss.during(50, () => true, () => {
    for (const e of flying) {
      try {
        bolts.delete(e.id);
        if (e.isValid) e.remove();
      } catch {
        // schon fort
      }
    }
  });
}

/** Am gehobenen Schild zersplittert die Lanze. */
function shatter(boss, player, dir) {
  const { dimension } = boss, tip = { x: boss.pos.x + dir.x * 2.7, y: boss.pos.y + 1.7, z: boss.pos.z + dir.z * 2.7 };
  wear(player, 12, carries(player, "Offhand") ? "Offhand" : "Mainhand");
  disableShield(player, 3);
  boss.join(player);
  boss.fling(player, { x: dir.x * 0.9, y: 0.25, z: dir.z * 0.9 });
  play(boss, [say("lance_break", 2.6), ["SHIELD_BLOCK", 1.6, 0.7]], tip);
  fx.burst(dimension, "pixel", tip, { n: 46, radius: 0.5, speed: 6, color: 0x5a3a1e, size: 0.3, ticks: 24, lift: -6 });
  fx.burst(dimension, "star", tip, { n: 20, radius: 0.4, speed: 5, color: GOLD, size: 0.35 });
  boss.shake(16, 0.5, 10);
  boss.startAttack(boss.def.attacks.find(a => a.name === "stagger"), player);
}
/** Er hält Abstand zu dem, was ihm zu nah ist. */
const mounted = (near, middle, far) => (boss, target, d) => (riding(boss) ? (d < 5.5 ? near : d < 16 ? middle : far) : 0);
const afoot = (near, middle, far) => (boss, target, d) => (riding(boss) ? 0 : d < 4.2 ? near : d < 10 ? middle : far);

guardian("robber_knight", {
  color: GOLD, element: "steel", music: "warrior", xp: 450, arena: 30, low: 10, high: 16, leash: 40, wakeAt: 14, wakeTall: 12, dust: DUST, sound: { away: horse("GALLOP", 2, 0.8) }, stride: pace(1.15, 1), stopAt: boss => (riding(boss) ? 4.4 : 2.4), pause: boss => (riding(boss) ? [18, 34] : [14, 28]),
  fury: { element: "steel", attacks: ["rain", "lines"], voice: "horn", pitch: 1 }, sky: SKY.raven,
  onSpawn: boss => dismount(boss, false),
  onReset: boss => dismount(boss, false),
  onLoad: boss => dismount(boss, boss.state !== "sleep" && boss.phase > 1),
  tick(boss) {
    if (riding(boss) && boss.state === "fight" && boss.age % 7 === 0 && Math.hypot(boss.vel.x, boss.vel.z) > 0.12) play(boss, horse("GALLOP", 0.9, 0.9));
    else if (riding(boss) && boss.age % 200 === 0) play(boss, horse("BREATHE", 1.2, 0.9));
  },
  guard(boss, hit) {
    const { attack: now } = boss;
    if (now?.name === "stagger") return hit.amount * 1.3;
    if (now?.name !== "wall" || boss.t < 8 || boss.t > 62) return undefined;
    const from = (hit.projectile ?? hit.attacker)?.location;
    if (!from || boss.angleTo(from) > 70) return undefined;
    // der Schildwall: Von vorn geht nichts durch
    hit.cancel = true;
    boss.after(1, () => {
      play(boss, ["SHIELD_BLOCK", 1.4, rand(0.8, 1)]);
      fx.burst(boss.dimension, "spark", boss.point(0, 1.4, 0.9), { n: 10, radius: 0.3, speed: 4, size: 0.24, color: 0xfff0c8 });
    });
    return undefined;
  },
  awaken: {
    ticks: 70,
    start: boss => play(boss, horse("ANGRY", 2.4, 0.8)),
    tick(boss, i) {
      if (i === 20) play(boss, say("awaken", 3.5));
      if (i !== 44) return;
      play(boss, say("stomp", 3));
      boss.shake(30, 0.6, 14);
      fx.wave(boss.dimension, boss.ground(boss.pos), 1, 8, 12, { color: GOLD, sprite: "dust" });
      cloud(boss, boss.point(0, 0, 1.2), 40, 1.6);
    },
  },
  // das Ross steigt und wirft ihn ab; er zieht den Streitkolben
  rage: {
    ticks: 64, clip: "attack_10", text: "boss.kingdomsatwar.angered",
    tick(boss, i) {
      if (i === 4) play(boss, horse("ANGRY", 3, 0.7));
      if (i === 20) {
        const fresh = !boss.data.keep?.thrown;
        play(boss, say("fall", 2.6));
        cloud(boss, boss.point(0, 0, -1.2), 50, 1.4);
        boss.shake(26, 0.6, 12);
        dismount(boss);
        if (fresh) bolt(boss);
      }
      if (i === 50) play(boss, say("swing", 1.8, 0.8));
    },
  },
  attacks: [
    // Lanzenritt: Anlauf nehmen, dann geradeaus – ein gehobener Schild bricht die Lanze
    attack({
      name: "charge", clip: "attack_3", ticks: 76, cooldown: 60, holds: false, steady: true, turn: 0, again: false, weight: mounted(1, 3, 2),
      start(boss, target, run) {
        run.once = new Set();
        boss.fury?.hold(60);
      },
      tick(boss, target, t, run) {
        const { dimension } = boss;
        if (t < 16) {
          const d = flat(target.location, boss.pos);
          if (t === 3) play(boss, horse("ANGRY", 2, 0.85));
          if (d < 9 && t < 11) {
            // zu nah: erst fort, um Anlauf zu nehmen
            const away = toward(target.location, boss.pos, boss.forward);
            boss.turnTo({ x: boss.pos.x + away.x * 5, y: 0, z: boss.pos.z + away.z * 5 }, 40);
            boss.vel = { x: away.x * 0.42, y: 0, z: away.z * 0.42 };
            return;
          }
          boss.vel = { x: 0, y: 0, z: 0 };
          boss.turnTo(target.location, 40);
          run.dir = toward(boss.pos, target.location, boss.forward);
          if (t % 3 === 0) {
            const at = boss.ground(boss.pos, 2, 4), side = { x: -run.dir.z, z: run.dir.x };
            for (const s of [-1.1, 1.1]) {
              const from = { x: at.x + side.x * s, y: at.y + 0.15, z: at.z + side.z * s };
              fx.line(dimension, "glow", from, { x: from.x + run.dir.x * 20, y: from.y, z: from.z + run.dir.z * 20 }, { n: 34, color: GOLD, size: 0.17, ticks: 5, spread: 0.04 });
            }
          }
          if (t === 15) {
            run.from = { ...boss.pos };
            play(boss, say("charge", 2.8));
          }
          return;
        }
        const { dir } = run, last = run.last;
        run.last = { ...boss.pos };
        boss.vel = { x: dir.x * 0.8, y: 0, z: dir.z * 0.8 };
        boss.turnTo({ x: boss.pos.x + dir.x * 9, y: 0, z: boss.pos.z + dir.z * 9 }, 40);
        if (t % 3 === 0) {
          play(boss, horse("GALLOP", 1.6, rand(0.8, 0.9)));
          cloud(boss, boss.pos, 8, 0.6);
        }
        const rammed = stands(l => {
          const x = l.x - boss.pos.x, z = l.z - boss.pos.z, along = x * dir.x + z * dir.z, side = Math.abs(x * dir.z - z * dir.x);
          return along > 0.6 && along < 4.6 && side < 1.35 || Math.hypot(x, z) <= 1.5;
        });
        for (const e of boss.around(boss.pos, 4.8, 3)) {
          if (run.once.has(e.id) || !rammed(e)) continue;
          run.once.add(e.id);
          if (isPlayer(e) && blocking(e)) {
            const look = e.getViewDirection();
            if ((look.x * -dir.x + look.z * -dir.z) / (Math.hypot(look.x, look.z) || 1) > 0.3) return shatter(boss, e, dir);
          }
          boss.hit([e], { damage: 14 });
          boss.fling(e, { x: dir.x * 1.8, y: 0.6, z: dir.z * 1.8 });
          play(boss, say("lance_hit", 2));
          fx.burst(dimension, "star", { ...e.location, y: e.location.y + 1.2 }, { n: 14, radius: 0.3, speed: 5, color: GOLD });
        }
        run.stuck = last && flat(last, boss.pos) < 0.2 ? (run.stuck ?? 0) + 1 : 0;
        if (run.stuck < 3 && flat(boss.pos, run.from) < 22 && t < 56) return;
        if (run.stuck >= 3) {
          play(boss, say("stomp", 1.8, 0.8));
          cloud(boss, boss.point(0, 0, 1.2), 20, 0.8);
        }
        boss.data.dir = dir;
        boss.startAttack(boss.def.attacks.find(a => a.name === "halt"), target);
      },
    }),
    // … und er hält an: Das Ross steigt kurz
    attack({
      name: "halt", clip: "attack_4", ticks: 30, cooldown: 0, weight: 0, holds: false, turn: 0,
      tick(boss, target, t) {
        const dir = boss.data.dir ?? boss.forward, slow = Math.max(0, 1 - t / 8) * 0.48;
        boss.vel = { x: dir.x * slow, y: 0, z: dir.z * slow };
        if (t === 2) play(boss, horse("ANGRY", 1.8, 0.9));
        if (t === 20) cloud(boss, boss.point(0, 0, 1.2), 14, 0.8);
      },
    }),
    // Lanzenstich aus dem Sattel
    attack({
      name: "thrust", clip: "attack_5", ticks: 26, lands: 12, cooldown: 20, turn: 10, turnRate: 14, again: false, weight: (boss, target, d) => (riding(boss) ? (d < 5.5 ? 2 : d < 7 ? 1 : 0) : 0),
      tick(boss, target, t) {
        if (t === 4) warn(boss, 5.6, 28, 9);
        if (t === 6) play(boss, say("swing", 1.6, 1.2));
        if (t !== 12) return;
        const tip = boss.point(0, 1.7, 5.4);
        fx.line(boss.dimension, "star", boss.point(0.4, 1.9, 1.6), tip, { n: 20, color: 0xfff0c8, size: 0.22, ticks: 6, spread: 0.08 });
        const n = boss.hit(boss.around(boss.pos, 5.9, 3).filter(stands(l => flat(l, boss.pos) < 1 || boss.angleTo(l) <= 28)), { damage: 9, push: [0.9, 0.3] });
        if (n) play(boss, say("lance_hit", 1.6, 1.15), tip);
      },
    }),
    // Das Ross steigt und schlägt auf: Wer am Boden steht, wird getroffen
    attack({
      name: "trample", clip: "attack_6", ticks: 40, cooldown: 50, turn: 10, again: false, weight: mounted(2, 0, 0),
      tick(boss, target, t) {
        if (t === 5) play(boss, horse("ANGRY", 2.4, 0.8));
        if (t === 6) fx.circle(boss.dimension, boss.ground(boss.pos), 5.5, 16, { color: GOLD, sprite: "dust" });
        // (er trifft, wenn man ihn bei sich sieht)
        if (t === 22 + fx.DELAY) boss.hit(boss.around(boss.pos, 5.6, 1.3).filter(e => !over(e, boss.pos.y, 1.2)), { damage: 8, push: [0.9, 0.55] });
        if (t !== 22) return;
        play(boss, say("stomp", 2.6, 0.9));
        boss.shake(24, 0.7, 12);
        cloud(boss, boss.point(0, 0, 1.2), 44, 1.6);
        fx.wave(boss.dimension, boss.ground(boss.pos), 1, 5.8, 10, { color: GOLD, sprite: "dust" });
      },
    }),
    // Hornruf: Seine Leute kommen gelaufen
    attack({
      name: "horn", clip: "attack_7", ticks: 42, cooldown: 600, turn: 30, again: false, weight: boss => (boss.minionCount() < 4 && boss.age > (boss.data.horn ?? 0) ? 1.5 : 0),
      tick(boss, target, t, run) {
        if (t === 10) {
          boss.data.horn = boss.age + 600;
          play(boss, say("horn", 4));
          fx.ring(boss.dimension, "glow", boss.mouth, 0.4, { n: 24, grow: 9, ticks: 16, color: GOLD, size: 0.22 });
          run.spots = places(boss, boss.pos, Math.min(2, 4 - boss.minionCount()), 5, 9);
          for (const at of run.spots) fx.circle(boss.dimension, at, 0.8, 7, { color: GOLD });
        }
        if (t !== 16) return;
        run.spots.forEach((at, i) => {
          servant(boss, `minecraft:${i % 2 ? "pillager" : "vindicator"}`, at, target);
          fx.burst(boss.dimension, "cloud", { ...at, y: at.y + 1 }, { n: 18, radius: 0.4, speed: 1.6 });
        });
      },
    }),
    // Bolzenhagel: fünf rote Zeichen, dann hageln dort die Bolzen seiner Schützen nieder
    attack({
      name: "volley", clip: "attack_8", ticks: 50, cooldown: 110, turn: 14, again: false, weight: (boss, target, d) => (riding(boss) ? (d < 5.5 ? 0 : d < 16 ? 1 : 2) : d < 4.2 ? 0 : d < 10 ? 1 : 2),
      tick(boss, target, t, run) {
        if (t === 10) {
          const c = target.location, first = rand(0, Math.PI * 2);
          run.marks = [footing(boss, c) ?? { ...c }];
          for (let i = 0; i < 4; i++) {
            const a = first + i * Math.PI / 2 + rand(0, 0.6), r = rand(2.2, 3.6), p = { x: c.x + Math.cos(a) * r, y: c.y + 0.5, z: c.z + Math.sin(a) * r };
            run.marks.push(footing(boss, p) ?? { ...p, y: c.y });
          }
          for (const m of run.marks) fx.circle(boss.dimension, m, 1.6, 24, { color: RED });
          play(boss, ["CROSSBOW_LOADING_END", 2.4, 0.8]);
        }
        if (t === 24) play(boss, ["CROSSBOW_SHOOT", 3, 0.7]);
        if (t === 30) hail(boss, run.marks);
        if (t !== 35) return;
        const once = new Set();
        for (const m of run.marks) {
          fx.burst(boss.dimension, "dust", { ...m, y: m.y + 0.2 }, { n: 12, radius: 0.7, speed: 2.4, size: 0.3 });
          play(boss, ["ARROW_HIT", 1.2, rand(0.8, 1.1)], m);
          boss.hit(boss.around(m, 1.8, 2.5), { damage: 5, once });
        }
      },
    }),
    // Die Lanze ist gebrochen: Er wankt im Sattel, dann reicht ihm sein Knappe eine neue
    attack({
      name: "stagger", clip: "attack_9", ticks: 60, cooldown: 0, weight: 0, turn: 0, steady: true,
      tick(boss, target, t) {
        if (t === 4) play(boss, horse("ANGRY", 2, 1.1));
        if (t % 12 === 0) fx.ring(boss.dimension, "star", boss.point(0, boss.body.height + 0.2, 0), 0.8, { n: 7, spin: 220, ticks: 12, size: 0.24, color: 0xffe08a });
      },
    }),
    // zu Fuß: Kolbenschlag, der Boden reißt in einer Linie auf
    attack({
      name: "smash", clip: "attack_11", ticks: 38, cooldown: 25, turn: 16, turnRate: 12, again: false, weight: afoot(2, 1, 0),
      tick(boss, target, t) {
        if (t === 8) play(boss, say("swing", 1.8, 0.8));
        if (t === 9) warn(boss, 4.4, 50, 12);
        if (t !== 20) return;
        play(boss, say("smash", 2.6));
        boss.shake(22, 0.6, 10);
        const f = boss.forward;
        for (let i = 1; i <= 4; i += 1.5) fx.flat(boss.dimension, "cracks", boss.ground({ x: boss.pos.x + f.x * i, y: boss.pos.y + 0.5, z: boss.pos.z + f.z * i }, 1, 3), 0.7, 1.2, 34, { color: GOLD, angle: rand(0, 360) });
        cloud(boss, boss.point(0, 0, 2), 34, 1.2);
        swing(boss, 4.4, 50, 13, 0.7, { afflict: ill("slowness", 40, 1) });
      },
    }),
    // Wirbel: zweimal herum
    attack({
      name: "whirl", clip: "attack_12", ticks: 48, cooldown: 60, turn: 6, holds: false, again: false, weight: afoot(2, 0, 0),
      tick(boss, target, t) {
        if (t === 1) fx.circle(boss.dimension, boss.ground(boss.pos), 3.9, 17, { color: GOLD });
        if (t < 8 || t > 40) return void (boss.vel = { x: 0, y: 0, z: 0 });
        boss.yaw += 22.5;
        boss.head = boss.yaw;
        const way = toward(boss.pos, target.location, boss.forward);
        boss.vel = { x: way.x * 0.08, y: 0, z: way.z * 0.08 };
        if (t % 8 === 0) {
          play(boss, say("whirl", 1.8, 0.9 + (t - 8) * 0.01));
          slash(boss, 3.9);
        }
        if (t === 18 || t === 34) swing(boss, 3.9, 180, 8, 0.9);
      },
    }),
    // Schildstoß: ein Satz nach vorn, wer getroffen wird, fliegt
    attack({
      name: "bash", clip: "attack_13", ticks: 28, lands: 12, cooldown: 60, turn: 12, turnRate: 14, holds: false, again: false, weight: afoot(1, 1, 0),
      start: (boss, target, run) => (run.once = new Set()),
      tick(boss, target, t, run) {
        const f = boss.forward;
        if (t === 4) warn(boss, 4.6, 40, 8);
        if (t === 6) play(boss, say("step", 1.6, 0.8));
        boss.vel = t >= 10 && t <= 15 ? { x: f.x * 0.6, y: 0, z: f.z * 0.6 } : { x: 0, y: 0, z: 0 };
        if (t < 12 || t > 15) return;
        for (const e of boss.around(boss.pos, 2.9, 2.4).filter(stands(l => flat(l, boss.pos) <= 0.7 || boss.angleTo(l) <= 72))) {
          if (run.once.has(e.id)) continue;
          run.once.add(e.id);
          if (isPlayer(e)) breakShield(e, 5);
          play(boss, say("bash", 2.2));
          fx.burst(boss.dimension, "star", { ...e.location, y: e.location.y + 1 }, { n: 12, radius: 0.3, speed: 4, color: 0xfff0c8 });
          boss.hit([e], { damage: 6, afflict: ill("slowness", 60, 1) });
          boss.fling(e, { x: f.x * 1.8, y: 0.5, z: f.z * 1.8 });
        }
      },
    }),
    // Schildwall: Von vorn trifft ihn nichts – herumlaufen
    attack({
      name: "wall", clip: "attack_14", ticks: 70, cooldown: 160, turn: 70, turnRate: 3.4, holds: false, steady: true, again: false, weight: afoot(1, 2, 1),
      tick(boss, target, t) {
        if (t === 8) play(boss, [say("step", 1.8, 0.7), ["SHIELD_BLOCK", 0.8, 0.6]]);
        const near = flat(target.location, boss.pos) < 2.6;
        if (t > 8 && t < 62 && !near) boss.walk(pace(0.55, 0.55)(boss));
        else boss.vel = { x: 0, y: 0, z: 0 };
        if (t > 8 && t < 62 && t % 10 === 0) {
          const f = boss.forward, a = Math.atan2(f.z, f.x);
          fx.sector(boss.dimension, "glow", { ...boss.pos, y: boss.pos.y + 0.15 }, a - 1.2, a + 1.2, 1.5, 1.7, { n: 16, color: 0xfff0c8, ticks: 11, size: 0.16 });
        }
        // wer sich am Schild festläuft, wird fortgestoßen
        if (t !== 63) return;
        play(boss, say("bash", 1.8, 0.9));
        swing(boss, 3, 60, 4, 0.9);
      },
    }),
  ],
  death: {
    ticks: 90,
    tick(boss, i) {
      if (i === 1) play(boss, say("death", 4));
      if (i === 20) {
        play(boss, say("fall", 2, 0.8));
        cloud(boss, boss.pos, 30, 1);
      }
      if (i > 40 && i % 8 === 0) cloud(boss, boss.pos, 8, 0.8);
    },
    end(boss) {
      sparks(boss, { sprite: "smoke", color: 0x4a4038 }, boss.pos, { n: 50, radius: 1, speed: 2.4, size: 0.7, ticks: 30 });
      sparks(boss, { sprite: "star", color: GOLD }, boss.pos, { n: 40, radius: 0.8, speed: 4, size: 0.4 });
    },
  },
});
