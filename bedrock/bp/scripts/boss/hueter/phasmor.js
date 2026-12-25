// Phasmor, der Leerwandlerkönig: Er kniet vor seinem Thron im Phasenheiligtum und hält Wache. Seine Klinge kommt aus der Leere: Er steht plötzlich im Rücken,
// umstellt sein Ziel mit Trugbildern (nur eines ist er), hebt Brocken aus dem Boden, reißt Risse auf, die einen in die Höhe spucken, und starrt – wer
// zurückstarrt, verbrennt daran. Wasser bringt ihn aus dem Takt. Bei halbem Leben krönt er sich. Zahlen und Ablauf wie in Java (PhasmorEntity).
import { world } from "@minecraft/server";
import { alive, hurt } from "../../core/combat.js";
import { onDamage } from "../../core/damage.js";
import { guard, soon } from "../../core/time.js";
import { allBosses, attack, defineShot, fx, lob, shoot, toward, wallAt } from "../core/index.js";
import { SKY } from "../welten/common.js";
import { blinkSpot } from "../bricks/magic.js";
import { backOf } from "./arts.js";
import { by, guardian, pace } from "./guardian.js";
import { stance } from "./mini.js";
import { hoist } from "./stones.js";
import { appear, flat, footing, ill, isPlayer, middle, play, rand, roomy, sparks, vanish } from "./tools.js";

const PHASIT = 0x3fe6cc, MIRROR = "kingdomsatwar:phasmor_illusion";
const say = (kind, volume = 2.5, pitch = 1) => [`kingdomsatwar:entity.phasmor.${kind}`, volume, pitch];
const DUST = { sprite: "glow", color: PHASIT }, VOID = { sprite: "shadow", color: 0x8a5cff };
const wild = boss => boss.phase > 1;
const more = (boss, plain, extra = 3) => plain + (wild(boss) ? extra : 0);
const phase = (boss, at) => {
  sparks(boss, DUST, at, { n: 26, radius: 0.8, speed: 3 });
  sparks(boss, VOID, at, { n: 18, radius: 0.7, speed: 2 });
};
/** Er vergeht und steht im selben Augenblick anderswo. */
function shift(boss, at, sound = say("blink", 2.2, 1.25)) {
  phase(boss, boss.center);
  boss.place(at);
  play(boss, sound);
  phase(boss, boss.center);
}
/** Ein Hieb im Bogen vor ihm (halber Winkel in Grad). */
function cleave(boss, range, half, damage, once) {
  const f = boss.forward, a = Math.atan2(f.z, f.x), w = Math.min(180, half) * Math.PI / 180, y = boss.pos.y + 1.5;
  fx.sector(boss.dimension, "glow", { ...boss.pos, y }, a - w, a + w, range * 0.6, range, { n: 40, color: PHASIT, ticks: 9, size: 0.26, grow: 2 });
  fx.flat(boss.dimension, "slash", { ...boss.pos, y }, range * 0.7, range, 7, { color: PHASIT, angle: -boss.yaw });
  boss.hit(boss.around(boss.pos, range + 0.3, 3).filter(e => flat(e.location, boss.pos) < 0.8 || boss.angleTo(e.location) <= half), { damage, push: [0.7, 0.3], once });
}

defineShot("phasenbrocken", {
  entity: "kingdomsatwar:phase_boulder", size: 0.9, radius: 1.7, falls: 0.02, flat: true, trail: "glow", push: 0.6, sound: say("impact", 2.6, 0.95),
  burst: ({ boss }, at) => {
    fx.blast(boss.dimension, at);
    fx.burst(boss.dimension, "dust", at, { n: 30, radius: 0.6, speed: 5, size: 0.4 });
    sparks(boss, DUST, at, { n: 16, radius: 0.5, speed: 4 });
  },
});

// ------------------------------------------------------------------------------------------------------------ Trugbilder
const mirrors = boss => [...boss.minions].map(id => boss.known(id)).filter(e => e?.typeId === MIRROR);
function dispel(e, boss) {
  if (!e.isValid) return;
  const at = { ...e.location, y: e.location.y + 1.6 };
  boss?.minions.delete(e.id);
  fx.burst(e.dimension, "glow", at, { n: 26, radius: 0.8, speed: 2.5, color: PHASIT });
  fx.sound(e.dimension, say("illusion")[0], at, 1.4, rand(1.5, 1.7));
  e.remove();
}
/** Schon ein Hauch löst sie auf. */
onDamage("Trugbild", 1, hit => {
  if (hit.target.typeId !== MIRROR) return;
  hit.cancel = true;
  const e = hit.target, king = allBosses().find(b => b.minions.has(e.id));
  // (hier darf sich die Welt noch nicht ändern)
  king ? king.after(1, () => dispel(e, king)) : soon(() => e.isValid && e.remove(), "Trugbild");
});
/** Ein Trugbild geht auf sein Opfer zu und schlägt wie er – nur schwächer. */
function mirror(boss, at) {
  const e = boss.summon(MIRROR, at);
  if (!e) return;
  phase(boss, { ...at, y: at.y + 1.6 });
  if (wild(boss)) e.setProperty("kingdomsatwar:poses", 1);
  let victim = boss.target, swing = -1, rest = 20 + Math.round(rand(0, 20));
  boss.during(300, i => {
    if (!e.isValid || !boss.fighting) return false;
    if (i % 20 === 0 && (!alive(victim) || !boss.foes.is(victim))) victim = boss.target;
    if (!alive(victim) || i % 2) return true;
    const l = e.location, t = victim.location, d = flat(l, t), way = toward(l, t);
    if (e.isInWater) return false;
    e.setRotation({ x: 0, y: Math.atan2(-way.x, way.z) * 180 / Math.PI });
    const v = e.getVelocity(), step = swing < 0 && d > 3.2 ? 0.2 : 0;
    e.applyImpulse({ x: way.x * step - v.x, y: step && e.isOnGround && Math.hypot(v.x, v.z) < 0.03 && i > 6 ? 0.42 : 0, z: way.z * step - v.z });
    if (swing < 0) {
      if ((rest -= 2) > 0 || d > 4) return true;
      swing = 0;
      e.playAnimation("animation.kaw.phasmor_illusion.attack_3", { blendOutTime: 0.2 });
      return true;
    }
    swing += 2;
    if (swing === 16) {
      play(boss, say("swing", 1.2, 1.2), l);
      if (d < 4.2 && boss.foes.is(victim)) hurt(victim, 4, boss.entity);
    }
    if (swing >= 32) [swing, rest] = [-1, 30 + Math.round(rand(0, 25))];
    return true;
  }, () => dispel(e, boss));
}

// ------------------------------------------------------------------------------------------------------------ Wasser
/** Wasser bringt ihn aus dem Takt: Er flackert, und seine Trugbilder vergehen. */
function soak(boss) {
  if (!boss.fighting || boss.transition > 0 || boss.attack?.name === "stagger") return;
  boss.startAttack(boss.def.attacks.find(a => a.name === "stagger"), boss.target);
  play(boss, say("stagger"));
  boss.entity.applyDamage(8, { cause: "magic" });
  for (const e of mirrors(boss)) dispel(e, boss);
}
const splash = guard("Wasser auf Phasmor", ({ projectile, location, dimension }) => {
  let id;
  try {
    id = projectile?.typeId;
  } catch {
    // schon zerbrochen
  }
  if (!/^minecraft:(splash|lingering)_potion$/.test(id ?? "")) return;
  for (const boss of allBosses()) if (boss.name === "phasmor" && boss.valid && boss.dimension.id === dimension.id && flat(boss.pos, location) < 4.5 && Math.abs(boss.center.y - location.y) < 4) soak(boss);
});
world.afterEvents.projectileHitBlock.subscribe(splash);
world.afterEvents.projectileHitEntity.subscribe(splash);

/** Schaut jemand in seine Augen (und trägt keinen Kürbis)? */
function stares(boss, e) {
  if (!isPlayer(e) || flat(e.location, boss.pos) > 26 || (flat(e.location, boss.pos) > 0.5 && boss.angleTo(e.location) > 75)) return false;
  if (e.getComponent("minecraft:equippable")?.getEquipment("Head")?.typeId === "minecraft:carved_pumpkin") return false;
  const from = e.getHeadLocation(), v = e.getViewDirection();
  const looks = [boss.pos.y + boss.body.eye, boss.pos.y + boss.body.height * 0.55].some(y => {
    const w = { x: boss.pos.x - from.x, y: y - from.y, z: boss.pos.z - from.z };
    return (v.x * w.x + v.y * w.y + v.z * w.z) / (Math.hypot(w.x, w.y, w.z) || 1) > 0.86;
  });
  return looks && boss.sees(e);
}
/** Der Riss spuckt sein Opfer sieben Blöcke höher wieder aus (niedriger, wenn dort eine Decke ist). */
function swallow(e) {
  const l = e.location, free = wallAt(e.dimension, { x: l.x, y: l.y + 1.7, z: l.z }, { x: 0, y: 1, z: 0 }, 7.6) ?? 7.6, up = Math.min(7, free - 0.4);
  if (up > 1) e.teleport({ x: l.x, y: l.y + up, z: l.z }, { keepVelocity: false });
}

guardian("phasmor", {
  color: PHASIT, element: "void", music: "dark", xp: 500, arena: 17, leash: 40, wakeAt: 14, wakeTall: 10, dust: DUST, sound: { away: say("blink", 2, 0.8) }, stride: pace(1, 1.25), stopAt: 3.4, pause: [20, 38], turnRate: 14,
  fury: { element: "void", attacks: ["pull", "sectors"], voice: "awaken" },
  sky: SKY.phase,
  // Geschosse trifft er zur Hälfte nicht: Er ist schon anderswo
  guard(boss, hit) {
    if (!hit.projectile || boss.attack?.name === "stagger" || boss.transition > 0 || Math.random() < 0.5) return undefined;
    const from = hit.attacker?.isValid ? hit.attacker.location : boss.point(0, 0, 4), d = toward(boss.pos, from, boss.forward);
    for (let i = 0; i < 8; i++) {
      const r = rand(3, 6) * (Math.random() < 0.5 ? 1 : -1), at = footing(boss, boss.inside({ x: boss.pos.x - d.z * r, y: boss.pos.y + 0.5, z: boss.pos.z + d.x * r }, 16));
      if (!at || !roomy(boss, at)) continue;
      hit.cancel = true;
      boss.after(1, () => boss.fighting && shift(boss, at, say("blink", 1.6, 1.3)));
      break;
    }
    return undefined;
  },
  onReset: boss => stance(boss, "crowned", false),
  onLoad: boss => stance(boss, "crowned", boss.state !== "sleep" && wild(boss)),
  tick(boss) {
    const { age, state } = boss;
    if (state === "sleep") {
      if (age % 160 === 40) play(boss, say("guard", 1.2, rand(0.95, 1.05)));
      if (age % 16 === 0) sparks(boss, DUST, boss.point(0, 1, 0.95), { n: 2, radius: 0.15, speed: 0.4, ticks: 20, size: 0.18 });
      return;
    }
    if (age % 14 === 0) sparks(boss, DUST, boss.center, { n: 3, radius: 0.9, speed: 0.4, lift: -0.4, ticks: 24, size: 0.2 });
    if (age % 10 === 0 && boss.fighting && boss.entity.isInWater) {
      soak(boss);
      boss.after(48, () => boss.fighting && boss.entity.isInWater && boss.home && shift(boss, boss.home));
    }
  },
  awaken: {
    ticks: 80,
    tick(boss, i) {
      if (i === 4) play(boss, say("awaken", 3));
      if (i === 30) {
        play(boss, say("swing", 2, 0.7));
        sparks(boss, DUST, boss.point(0, 0.4, 1.2), { n: 34, radius: 0.4, speed: 4, lift: 3 });
      }
      if (i === 46) {
        play(boss, say("crown", 2.6, 1.15));
        phase(boss, boss.center);
        fx.wave(boss.dimension, boss.ground(boss.pos), 1, 9, 14, { color: PHASIT, sprite: "glow" });
      }
      if (i === 68) play(boss, say("slash", 2.2, 0.85));
    },
  },
  // Er krönt sich
  rage: {
    ticks: 72, clip: "attack_9", text: "boss.kingdomsatwar.angered",
    tick(boss, i) {
      if (i === 10) play(boss, say("awaken", 3.2, 0.8));
      if (i < 34 && i % 5 === 0) fx.ring(boss.dimension, "glow", { ...boss.pos, y: boss.pos.y + 1 }, 3.4, { n: 18, grow: -6, up: 3, spin: 200, ticks: 12, color: PHASIT, size: 0.26 });
      if (i !== 34) return;
      stance(boss, "crowned");
      play(boss, say("crown", 3, 0.9));
      for (const e of mirrors(boss)) dispel(e, boss);
      boss.shake(30, 0.6, 14);
      sparks(boss, DUST, boss.point(0, boss.body.height, 0), { n: 90, radius: 0.8, speed: 7, size: 0.4, ticks: 24 });
      fx.wave(boss.dimension, boss.ground(boss.pos), 1, 6, 10, { color: PHASIT, sprite: "glow" });
      boss.hit(boss.around(boss.pos, 5.5, 3), { push: [1.4, 0.5] });
    },
  },
  attacks: [
    attack({
      name: "slash", clip: "attack_3", ticks: 32, cooldown: 0, turn: 14, turnRate: 14, again: false, weight: by(2, 1, 0, 5.5, 12),
      tick(boss, target, t) {
        if (t === 6) {
          play(boss, say("swing", 1.8, rand(0.95, 1.05)));
          const f = boss.forward, a = Math.atan2(f.z, f.x);
          for (const r of [2.2, 3.7, 5.2]) fx.sector(boss.dimension, "glow", { ...boss.pos, y: boss.pos.y + 0.15 }, a - 1.15, a + 1.15, r - 0.2, r, { n: 18, color: PHASIT, ticks: 9, size: 0.18 });
        }
        if (t !== 15) return;
        play(boss, say("slash", 2.4));
        cleave(boss, 5.2, 66, more(boss, 11));
      },
    }),
    // Phasensprung in den Rücken: Wo er zerfließt, steht schon fest, wohin (ein Ring zeigt es) – wer sofort losläuft, dem fährt die Klinge ins Leere
    attack({
      name: "blink", clip: "attack_4", ticks: 40, cooldown: 0, turn: 0, steady: true, away: true, again: false, weight: by(1, 2, 1, 5.5, 12),
      tick(boss, target, t, run) {
        if (t === 8) {
          play(boss, say("blink", 2.2));
          phase(boss, boss.center);
          vanish(boss, 8);
          run.at = backOf(boss, target, 2.6) ?? blinkSpot(boss, target, { near: 2, far: 3.6 });
          if (run.at) fx.circle(boss.dimension, run.at, 4.4, 11, { color: PHASIT });
        }
        if (t === 14) {
          if (run.at) shift(boss, run.at);
          appear(boss);
          boss.turnTo(target.location, 360);
        }
        if (t === 16) play(boss, say("swing", 2, 1.1));
        if (t !== 19) return;
        play(boss, say("slash", 2.6, 1.1));
        cleave(boss, 4.4, 57, more(boss, 13));
      },
      stop: appear,
    }),
    // Trugbilder: Sie umstellen das Ziel, und einer von ihnen ist er
    attack({
      name: "illusions", clip: "attack_5", ticks: 44, cooldown: 0, turn: 16, steady: true, away: true, again: false, weight: boss => (mirrors(boss).length < 2 ? 1 : 0),
      tick(boss, target, t) {
        if (t === 6) play(boss, say("illusion", 2.4));
        if (t !== 16) return;
        const n = Math.min(wild(boss) ? 4 : 3, 6 - mirrors(boss).length) + 1, first = rand(0, Math.PI * 2), mine = Math.floor(rand(0, n)), l = target.location;
        for (let i = 0; i < n; i++) {
          const a = first + i * Math.PI * 2 / n, at = footing(boss, boss.inside({ x: l.x + Math.cos(a) * 5, y: l.y + 0.5, z: l.z + Math.sin(a) * 5 }, 16));
          if (!at || !roomy(boss, at)) continue;
          if (i === mine) shift(boss, at), boss.turnTo(l, 360);
          else mirror(boss, at);
        }
      },
    }),
    // Brocken aus dem Boden kreisen um ihn, dann wirft er sie nacheinander
    attack({
      name: "hurl", clip: "attack_6", ticks: 64, cooldown: 0, turn: 48, turnRate: 12, again: false, weight: by(0, 1, 2, 5.5, 12),
      tick(boss, target, t, run) {
        if (t === 8) {
          play(boss, say("lift", 2.4));
          fx.flat(boss.dimension, "cracks", boss.ground(boss.pos), 1.6, 3.4, 40, { color: PHASIT });
          run.rocks = [0, 1, 2].map(i => hoist(boss, "kingdomsatwar:phase_boulder", b => {
            const a = i * Math.PI * 2 / 3 + b.age * 0.12, up = Math.min(1, (b.age - run.born) / 12);
            return { x: b.pos.x + Math.cos(a) * 2.6, y: b.pos.y + b.body.height * 0.92 * up + Math.sin(b.age * 0.2 + i * 2) * 0.25, z: b.pos.z + Math.sin(a) * 2.6 };
          }));
        }
        const i = [26, 36, 46].indexOf(t), rock = run.rocks?.[i];
        if (!rock) return;
        const e = rock.entity, from = e?.isValid ? { ...e.location } : boss.mouth;
        rock.drop();
        const foes = boss.around(boss.pos, 24, 10), aim = foes[Math.floor(Math.random() * foes.length)] ?? target, m = middle(aim), v = aim.getVelocity();
        const to = { x: m.x + v.x * 6, y: m.y, z: m.z + v.z * 6 }, throwIt = lob(from, to, Math.max(4, Math.round(Math.hypot(to.x - from.x, to.y - from.y, to.z - from.z) / 1.25)), 0.02);
        play(boss, say("throw", 2.2, rand(0.9, 1.1)));
        shoot(boss, "phasenbrocken", from, throwIt, Math.hypot(throwIt.x, throwIt.y, throwIt.z), more(boss, 8, 2));
      },
      start: (boss, target, run) => void (run.born = boss.age + 8),
      stop: (boss, run) => run.rocks?.forEach(rock => rock.drop()),
    }),
    // Risse: Wer im Kreis bleibt, den spuckt die Leere hoch in der Luft wieder aus
    attack({
      name: "rifts", clip: "attack_7", ticks: 56, cooldown: 0, turn: 14, again: false, weight: 1,
      tick(boss, target, t, run) {
        if (t === 8) play(boss, say("swing", 1.8, 0.8));
        if (t === 14) {
          play(boss, say("rift_open", 2.6));
          const near = boss.around(boss.pos, 22, 8).sort((a, b) => flat(a.location, boss.pos) - flat(b.location, boss.pos)).slice(0, wild(boss) ? 4 : 3).map(e => footing(boss, e.location) ?? { ...e.location });
          run.spots = near.length ? near : [{ ...target.location }];
          const [main] = run.spots;
          for (let i = 0; i < (wild(boss) ? 2 : 1); i++) {
            const a = rand(0, Math.PI * 2);
            run.spots.push({ x: main.x + Math.cos(a) * 3.4, y: main.y, z: main.z + Math.sin(a) * 3.4 });
          }
          for (const at of run.spots) {
            fx.circle(boss.dimension, at, 1.8, 26, { color: PHASIT });
            fx.flat(boss.dimension, "swirl", at, 0.4, 2, 26, { color: PHASIT, spin: 320 });
          }
        }
        if (t !== 40 || !run.spots) return;
        play(boss, say("rift_erupt", 3, rand(0.9, 1.1)));
        for (const at of run.spots) {
          fx.pillar(boss.dimension, at, 1.3, 5, 14, PHASIT);
          fx.helix(boss.dimension, "glow", at, { height: 5, r0: 1.8, r1: 0.6, n: 30, ticks: 10, color: PHASIT });
          boss.hit(boss.around(at, 2.1, 2.5), { damage: more(boss, 9, 2), afflict: swallow });
        }
      },
    }),
    // Der Blick: Wer ihm in die Augen sieht, dem brennt er sich ein – wegsehen
    attack({
      name: "gaze", clip: "attack_11", ticks: 84, cooldown: 0, turn: 84, turnRate: 8, steady: true, again: false, weight: by(0, 1, 1, 5.5, 12),
      tick(boss, target, t) {
        const { dimension } = boss, eyes = { ...boss.point(0, 0, 0.45), y: boss.pos.y + boss.body.eye };
        if (t === 2) {
          play(boss, say("ambient", 2.8, 0.85));
          fx.ring(dimension, "glow", { ...boss.pos, y: boss.pos.y + 0.1 }, 1.2, { n: 40, grow: 10, ticks: 30, color: PHASIT, size: 0.24 });
        }
        if (t < 20) return void (t % 4 === 0 && sparks(boss, DUST, eyes, { n: 8, radius: 1.6, speed: -3, ticks: 10, size: 0.18 }));
        if (t === 20) play(boss, say("rift_open", 2.4, 1.5));
        if (t > 72 || (t - 20) % (wild(boss) ? 8 : 10)) return;
        play(boss, ["AMETHYST_BLOCK_RESONATE", 2, 0.5], eyes);
        sparks(boss, DUST, eyes, { n: 10, radius: 0.3, speed: 1.4, size: 0.3 });
        for (const e of boss.around(boss.pos, 26, 12)) {
          if (!stares(boss, e)) continue;
          fx.line(dimension, "glow", eyes, { ...e.getHeadLocation() }, { n: 44, color: PHASIT, size: 0.26, ticks: 9, spread: 0.05 });
          play(boss, ["ENDER_EYE_DEATH", 1.4, 0.6], e.location);
          boss.hit([e], { damage: more(boss, 4, 1), cause: "magic", afflict: ill("darkness", 70) });
        }
      },
    }),
    // Phasensturm (gekrönt): fünf Sprünge, jeder mit einem Rundschlag. Wo er gleich steht, glüht der Boden zehn Ticks vorher auf – wer hinausläuft, entgeht ihm
    attack({
      name: "storm", clip: "attack_8", ticks: 84, cooldown: 0, phase: 2, turn: 0, steady: true, away: true, again: false, weight: 2,
      tick(boss, target, t, run) {
        const next = t / 14, i = (t - 8) / 14;
        if (Number.isInteger(next) && next < 5) {
          const foes = boss.around(boss.pos, 22, 8);
          run.aim = foes[Math.floor(Math.random() * foes.length)] ?? target;
          run.at = blinkSpot(boss, run.aim, { near: 1.8, far: 3.2 });
          fx.circle(boss.dimension, run.at ?? boss.ground(boss.pos), 3.8, 10, { color: PHASIT });
        }
        if (Number.isInteger(i) && i >= 0 && i < 5) {
          if (run.at) shift(boss, run.at, say("blink", 2, rand(1.1, 1.4)));
          if (run.aim?.isValid) boss.turnTo(run.aim.location, 360);
        }
        if ((t - 10) % 14 || t < 10 || t > 66) return;
        play(boss, say("slash", 2.2, 1.2));
        cleave(boss, 3.8, 181, 8);
      },
    }),
    // Vom Wasser getroffen: Er flackert und kann sich nicht wehren
    attack({
      name: "stagger", clip: "attack_10", ticks: 50, cooldown: 0, weight: 0, turn: 0, steady: true,
      tick: (boss, target, t) => t % 5 === 0 && [sparks(boss, { sprite: "water" }, boss.center, { n: 8, radius: 0.8, speed: 1.4 }), sparks(boss, DUST, boss.center, { n: 5, radius: 1, speed: 2 })],
    }),
  ],
  death: {
    ticks: 90,
    tick(boss, i) {
      if (i === 1) {
        play(boss, say("death", 4));
        for (const e of mirrors(boss)) dispel(e, boss);
      }
      if (i % 4 === 0) phase(boss, { ...boss.center, y: boss.pos.y + boss.body.height * rand(0.2, 0.9) });
      if (i % 24 === 12) play(boss, say("blink", 1.6, 1.4 - i * 0.008));
    },
    end(boss) {
      play(boss, say("rift_erupt", 3, 0.7));
      fx.pillar(boss.dimension, boss.ground(boss.pos), 1.4, 7, 20, PHASIT);
      sparks(boss, DUST, boss.center, { n: 90, radius: 1.2, speed: 8, size: 0.5, ticks: 30 });
      sparks(boss, VOID, boss.center, { n: 60, radius: 1, speed: 5, ticks: 26 });
    },
  },
});
