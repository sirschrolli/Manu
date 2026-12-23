// Sordin, der Kantor der Stille: Er sitzt in der versunkenen Kathedrale an seiner Orgel und spielt, ohne dass ein Ton erklingt. Wer ihm nahe kommt oder Lärm
// macht, weckt ihn. Mit seiner Stimmgabel schickt er Schallstöße (Wolle hält sie auf), Akkorde rollen als Ringe davon, Noten jagen nach, und in der Stille ist
// er unsichtbar. Ein echter Ton – ein Notenblock – bringt ihn aus dem Takt. Zahlen und Ablauf wie in Java (SordinEntity).
import { EquipmentSlot, MolangVariableMap, world } from "@minecraft/server";
import { alive } from "../../core/combat.js";
import { guard } from "../../core/time.js";
import { dist } from "../../core/vec.js";
import { allBosses, attack, clear, fighter, fx, segmentDistance, skyOf, spin } from "../core/index.js";
import { backOf } from "./arts.js";
import { by, guardian, pace, ripple } from "./guardian.js";
import { stance } from "./mini.js";
import { flat, footing, ill, isPlayer, middle, play, rand, reel, sparks } from "./tools.js";

const SCULK = 0x29dfeb, CRYSTAL = 0x9cd8ff;
const say = (kind, volume = 2.5, pitch = 1) => [`kingdomsatwar:entity.sordin.${kind}`, volume, pitch];
const DUST = { sprite: "glow", color: SCULK };
const wild = boss => boss.phase > 1;
const more = (boss, plain, extra = 2) => plain + (wild(boss) ? extra : 0);
/** Die Spitze seiner Stimmgabel. */
const fork = boss => boss.point(0, 2.9, 1.8);
const wave = (boss, at, r0, r1, ticks) => fx.wave(boss.dimension, at, r0, r1, ticks, { color: SCULK, sprite: "glow" });

function cleave(boss, half, damage) {
  const f = boss.forward, a = Math.atan2(f.z, f.x), w = half * Math.PI / 180, y = boss.pos.y + 1.4;
  fx.sector(boss.dimension, "glow", { ...boss.pos, y }, a - w, a + w, 2.4, 4.6, { n: 36, color: SCULK, ticks: 9, size: 0.26, grow: 2 });
  fx.flat(boss.dimension, "slash", { ...boss.pos, y }, 3.2, 4.6, 7, { color: SCULK, angle: -boss.yaw });
  boss.hit(boss.around(boss.pos, 4.9, 3).filter(e => flat(e.location, boss.pos) < 0.8 || boss.angleTo(e.location) <= half), { damage, push: [0.8, 0.35] });
}

/** So weit trägt der Schall: bis ihn Wolle schluckt, höchstens 24 Blöcke. */
function carry(boss, from, dir) {
  for (let d = 1; d < 24; d++) {
    let id;
    try {
      id = boss.dimension.getBlock({ x: from.x + dir.x * d, y: from.y + dir.y * d, z: from.z + dir.z * d })?.typeId;
    } catch {
      return d;
    }
    if (id && /wool|carpet/.test(id)) return d;
  }
  return 24;
}
/** Ein Schallstoß: durch Rüstung hindurch, durch Mauern – nur nicht durch Wolle. */
function sonic(boss, dir) {
  const { dimension } = boss, from = fork(boss), far = carry(boss, from, dir), end = { x: from.x + dir.x * far, y: from.y + dir.y * far, z: from.z + dir.z * far };
  fx.line(dimension, "glow", from, end, { n: far * 3.4, color: SCULK, size: 0.5, ticks: 10, spread: 0.25 });
  for (let d = 1.5; d < far; d += 3) fx.burst(dimension, "glow", { x: from.x + dir.x * d, y: from.y + dir.y * d, z: from.z + dir.z * d }, { n: 9, radius: 0.9, speed: 1, color: CRYSTAL, size: 0.3, ticks: 8 });
  if (far < 24) sparks(boss, { sprite: "cloud", color: 0xf0f0f0 }, end, { n: 16, radius: 0.4, speed: 2 });
  boss.hit(boss.foes.all().filter(e => segmentDistance(middle(e), from, end) < 1.6), { damage: 10, cause: "sonicBoom", afflict: e => boss.fling(e, { x: dir.x * 1.2, y: 0.35, z: dir.z * 1.2 }) });
}

/** Eine Note: Sie steigt aus der Orgel auf seinem Rücken, dann jagt sie ihrem Opfer nach (nur Bild und Rechnung, kein Wesen). */
function note(boss, from, v, target) {
  const { dimension } = boss, at = { ...from }, map = new MolangVariableMap(), tone = rand(0, 1);
  map.setColorRGB("variable.note_color", { red: 0.1 + tone * 0.3, green: 0.8, blue: 0.9 });
  boss.during(90, i => {
    if (i > 6 && alive(target)) {
      const m = middle(target), w = { x: m.x - at.x, y: m.y - at.y, z: m.z - at.z }, l = Math.hypot(w.x, w.y, w.z) || 1;
      for (const k of ["x", "y", "z"]) v[k] += (w[k] / l * 0.42 - v[k]) * 0.12;
      if (l < 0.9) {
        boss.hit([target], { damage: 3, cause: "magic" });
        fx.burst(dimension, "glow", at, { n: 8, radius: 0.2, speed: 2, color: SCULK });
        return false;
      }
    } else for (const k of ["x", "y", "z"]) v[k] *= 0.96;
    const next = { x: at.x + v.x, y: at.y + v.y, z: at.z + v.z };
    if (i > 8 && i % 3 === 0 && !clear(dimension, at, { x: at.x + v.x * 3, y: at.y + v.y * 3, z: at.z + v.z * 3 })) return false;
    Object.assign(at, next);
    if (i % 3) return true;
    try {
      dimension.spawnParticle("minecraft:note_particle", at, map);
    } catch {
      // nicht geladen
    }
    return true;
  });
}

/** Ein echter Ton: Er verliert den Takt (höchstens alle fünfzehn Sekunden). */
function jar(boss) {
  if (!boss.fighting || boss.transition > 0 || boss.age - (boss.data.jarred ?? -999) < 300) return;
  boss.data.jarred = boss.age;
  boss.startAttack(boss.def.attacks.find(a => a.name === "stagger"), boss.target);
  play(boss, say("stagger", 3));
  boss.entity.removeEffect("invisibility");
}
const rings = (block, player) => {
  if (block?.typeId !== "minecraft:noteblock") return;
  for (const boss of allBosses()) {
    if (boss.name !== "sordin" || !boss.valid || boss.dimension.id !== block.dimension.id || flat(boss.pos, block.location) > 40) continue;
    if (boss.state !== "sleep") jar(boss);
    else if (fighter(player)) boss.wake(player);
  }
};
world.afterEvents.playerInteractWithBlock.subscribe(guard("Ein Ton gegen Sordin", ({ block, player, isFirstEvent }) => isFirstEvent !== false && rings(block, player)));
world.afterEvents.entityHitBlock.subscribe(guard("Ein Ton gegen Sordin", ({ hitBlock, damagingEntity }) => isPlayer(damagingEntity) && rings(hitBlock, damagingEntity)));

// Wie der Tiefenhüter hört er auf 24 Blöcke, was sich regt: Schritte und Sprünge (nicht, wer schleicht oder auf den Wollsohlen der Lauscher geht), Blöcke, die
// brechen oder gesetzt werden, Truhen und Türen
const EARSHOT = 24, SOLES = "kingdomsatwar:listener_boots", OPENS = /chest|barrel|door|gate|shulker_box|lever|button|noteblock|bell/;
const soft = player => player.isSneaking || player.getComponent("minecraft:equippable")?.getEquipment(EquipmentSlot.Feet)?.typeId === SOLES;
function hears(player, at) {
  if (!fighter(player)) return;
  for (const boss of allBosses()) if (boss.name === "sordin" && boss.state === "sleep" && boss.valid && boss.dimension.id === player.dimension.id && dist(boss.pos, at) < EARSHOT) boss.wake(player);
}
for (const event of ["playerBreakBlock", "playerPlaceBlock"]) world.afterEvents[event].subscribe(guard("Lärm bei Sordin", ({ player, block }) => hears(player, block.location)));
world.afterEvents.playerInteractWithBlock.subscribe(guard("Lärm bei Sordin", ({ player, block, isFirstEvent }) => isFirstEvent !== false && OPENS.test(block.typeId) && hears(player, block.location)));

guardian("sordin", {
  color: SCULK, element: "sound", music: "dark", xp: 500, arena: 30, leash: 44, wakeAt: 10, wakeTall: 12, dust: DUST, sound: { away: say("hush", 1.6, 1.2) }, stride: pace(1, 1.25), stopAt: 3.6, pause: [20, 38], turnRate: 12,
  fury: { element: "sound", attacks: ["waves", "beams"], voice: "fortissimo" },
  sky: skyOf("shadow", { tier: 2, color: SCULK, sprite: "glow", rider: (victim, boss) => (ill("nausea", 120)(victim), reel(boss, victim, 1)) }),
  guard: (boss, hit) => {
    if (boss.entity.getEffect("invisibility")) boss.after(1, () => boss.valid && boss.entity.removeEffect("invisibility"));
    return boss.attack?.name === "stagger" ? hit.amount * 1.3 : undefined;
  },
  onReset: boss => stance(boss, "fortissimo", false),
  onLoad: boss => stance(boss, "fortissimo", boss.state !== "sleep" && wild(boss)),
  tick(boss) {
    const { age, state } = boss;
    if (state !== "sleep") return void (age % 16 === 0 && sparks(boss, DUST, boss.center, { n: 3, radius: 0.9, speed: 0.4, lift: 0.5, ticks: 24, size: 0.18 }));
    if (age % 140 === 30) play(boss, say("organ", 1.4, rand(0.9, 1.1)));
    if (age % 20 === 0) sparks(boss, DUST, boss.point(0, 2, -0.6), { n: 3, radius: 0.6, speed: 0.3, lift: 0.6, ticks: 26, size: 0.18 });
    if (age % 8) return;
    for (const player of boss.players(EARSHOT)) {
      const v = player.getVelocity();
      if (Math.hypot(v.x, v.z) > 0.06 && (player.isOnGround || player.isJumping) && !soft(player)) return hears(player, player.location);
    }
  },
  awaken: {
    ticks: 80,
    tick(boss, i) {
      if (i === 4) play(boss, say("awaken", 3));
      if (i === 52) {
        play(boss, say("fork", 2.6));
        sparks(boss, DUST, boss.point(0, 2.4, 0.8), { n: 50, radius: 0.5, speed: 5 });
      }
      if (i !== 72) return;
      play(boss, say("swing", 2.2, 0.85));
      wave(boss, boss.ground(boss.pos), 1, 10, 18);
    },
  },
  rage: {
    ticks: 76, clip: "attack_8", text: "boss.kingdomsatwar.angered",
    tick(boss, i) {
      if (i === 6) play(boss, say("fortissimo", 3.5));
      if (i > 10 && i < 40 && i % 6 === 0) fx.ring(boss.dimension, "glow", { ...boss.pos, y: boss.pos.y + 1.4 }, 4, { n: 18, grow: -8, spin: 120, ticks: 10, color: SCULK, size: 0.24 });
      if (i !== 40) return;
      stance(boss, "fortissimo");
      boss.shake(40, 0.9, 20);
      wave(boss, boss.ground(boss.pos), 1, 13, 16);
      sparks(boss, DUST, boss.center, { n: 90, radius: 1, speed: 9, size: 0.45, ticks: 24 });
      boss.hit(boss.around(boss.pos, 9, 4), { damage: 5, cause: "sonicBoom", push: [1.6, 0.55] });
    },
  },
  attacks: [
    attack({
      name: "swing", clip: "attack_3", ticks: 30, cooldown: 0, turn: 13, turnRate: 14, again: false, weight: by(2, 0, 0, 5, 12),
      tick(boss, target, t) {
        if (t === 6) {
          play(boss, say("swing", 1.8, rand(0.95, 1.05)));
          const f = boss.forward, a = Math.atan2(f.z, f.x);
          for (const r of [2.4, 3.5, 4.6]) fx.sector(boss.dimension, "glow", { ...boss.pos, y: boss.pos.y + 0.15 }, a - 1.1, a + 1.1, r - 0.2, r, { n: 16, color: SCULK, ticks: 8, size: 0.18 });
        }
        if (t !== 14) return;
        play(boss, say("fork", 1.6, 1.25));
        cleave(boss, 63, more(boss, 10));
      },
    }),
    // Schallstoß: Die Bahn flimmert, dann bricht er los – Wolle davor hilft
    attack({
      name: "sonic", clip: "attack_4", ticks: 50, cooldown: 0, turn: 20, turnRate: 14, steady: true, again: false, weight: by(1, 2, 2, 5, 12),
      tick(boss, target, t, run) {
        if (t === 10) play(boss, say("fork", 2));
        if (t <= 20) {
          const from = fork(boss), m = middle(target, 0.85), w = { x: m.x - from.x, y: m.y - from.y, z: m.z - from.z }, l = Math.hypot(w.x, w.y, w.z) || 1, dir = { x: w.x / l, y: w.y / l, z: w.z / l };
          run.aims = wild(boss) ? [dir, spin(dir, 0.28), spin(dir, -0.28)] : [dir];
        }
        if (t > 14 && t < 27 && t % 3 === 0) {
          const from = fork(boss);
          for (const d of run.aims) fx.line(boss.dimension, "glow", { x: from.x + d.x, y: from.y + d.y, z: from.z + d.z }, { x: from.x + d.x * 23, y: from.y + d.y * 23, z: from.z + d.z * 23 }, { n: 30, color: CRYSTAL, size: 0.14, ticks: 4, spread: 0.05 });
        }
        if (t !== 27) return;
        play(boss, say("sonic", 3));
        boss.shake(24, 0.5, 10);
        for (const dir of run.aims) sonic(boss, dir);
      },
    }),
    // Akkord: drei Ringe (fortissimo vier) – springen
    attack({
      name: "chord", clip: "attack_5", ticks: 60, cooldown: 0, turn: 10, again: false, weight: (boss, target, d) => (d < 12 ? 1 : 0) + (wild(boss) ? 1 : 0),
      start: boss => fx.castCircle(boss.dimension, boss.ground(boss.pos), 2.2, 14, SCULK),
      tick(boss, target, t) {
        const beat = [14, 28, 42, ...(wild(boss) ? [54] : [])].indexOf(t);
        if (beat < 0) return;
        play(boss, say("chord", 2.6, [0.8, 1, 1.2, 1.6][beat]));
        ripple(boss, boss.ground(boss.pos), { r0: 1, r1: 13.6, speed: 0.42, damage: 6, push: [0.6, 0.3], color: SCULK, sprite: "glow" });
      },
    }),
    // Noten: Sie steigen auf und jagen nach
    attack({
      name: "notes", clip: "attack_6", ticks: 60, cooldown: 0, turn: 40, again: false, weight: (boss, target, d) => (d < 5 ? 0 : 1) + (wild(boss) ? 1 : 0),
      tick(boss, target, t) {
        if (t === 10) play(boss, say("notes", 2.6));
        const every = wild(boss) ? 2 : 3, i = (t - 12) / every;
        if (!Number.isInteger(i) || i < 0 || i >= (wild(boss) ? 12 : 8)) return;
        const side = (i % 7 - 3) * 0.32, r = { x: Math.cos(boss.yaw * Math.PI / 180), z: Math.sin(boss.yaw * Math.PI / 180) }, f = boss.forward;
        note(boss, boss.point(side, 4.2 - Math.abs(3 - i % 7) * 0.15, -0.5), { x: r.x * side * 0.25 - f.x * 0.05, y: 0.35, z: r.z * side * 0.25 - f.z * 0.05 }, target);
      },
    }),
    // Stille: Es wird dunkel, er verschwindet – und steht hinter einem
    attack({
      name: "silence", clip: "attack_7", ticks: 70, cooldown: 0, turn: 0, holds: false, steady: true, away: true, again: false, weight: 1,
      tick(boss, target, t) {
        if (t === 8) {
          play(boss, say("hush", 2.6));
          for (const e of boss.around(boss.pos, 24, 12)) if (isPlayer(e)) ill("darkness", 100)(e);
        }
        if (t === 12) {
          sparks(boss, DUST, boss.center, { n: 40, radius: 1, speed: 2 });
          boss.entity.addEffect("invisibility", 32, { amplifier: 0, showParticles: false });
          boss.fury?.hold(50);
        }
        if (t > 12 && t < 40) return void boss.chase(target, { stopAt: 5, speed: boss.def.stride(boss) * 1.3, turnRate: 20 });
        boss.vel = { x: 0, y: 0, z: 0 };
        if (t === 40) {
          const at = backOf(boss, target, 2.6);
          if (at) boss.place(at);
          boss.turnTo(target.location, 360);
          fx.circle(boss.dimension, boss.ground(boss.pos), 4.4, 14, { color: SCULK });
        }
        if (t === 44) {
          boss.entity.removeEffect("invisibility");
          sparks(boss, DUST, boss.center, { n: 40, radius: 1, speed: 3 });
          play(boss, say("swing", 2, 0.8));
        }
        if (t > 44 && t < 54) boss.turnTo(target.location, 12);
        if (t !== 54) return;
        play(boss, say("fork", 1.8, 1.3));
        cleave(boss, 57, 12);
      },
      stop: boss => boss.valid && boss.entity.removeEffect("invisibility"),
    }),
    // Widerhall: Wo man eben stand, bricht der Schall auf – in Bewegung bleiben
    attack({
      name: "echo", clip: "attack_10", ticks: 70, cooldown: 0, turn: 50, again: false, weight: by(0, 1, 1, 5, 12),
      tick(boss, target, t) {
        const { dimension } = boss;
        if (t === 8) {
          play(boss, say("chord", 2.6, 1.8));
          fx.ring(dimension, "glow", { ...boss.pos, y: boss.pos.y + 0.1 }, 1, { n: 40, grow: 12, ticks: 30, color: SCULK, size: 0.22 });
        }
        if (![14, 26, 38, ...(wild(boss) ? [50] : [])].includes(t)) return;
        const near = boss.around(boss.pos, 24, 8).sort((a, b) => (a.id === target.id ? -1 : b.id === target.id ? 1 : flat(a.location, boss.pos) - flat(b.location, boss.pos))).slice(0, 3);
        for (const e of near) {
          const at = footing(boss, e.location) ?? { ...e.location };
          fx.circle(dimension, at, 2, 12, { color: CRYSTAL });
          play(boss, ["SCULK_CLICKING", 1.4, 1.3], at);
          boss.after(12, () => {
            wave(boss, at, 0.4, 2.4, 6);
            fx.column(dimension, "glow", at, 1.2, 1.6, { n: 26, up: 5, color: SCULK, ticks: 12 });
            play(boss, ["WARDEN_SONIC_BOOM", 1.2, 1.6], at);
            boss.hit(boss.around(at, 2.3, 2.5), { damage: 6, cause: "sonicBoom", push: [0, 0.35], from: at, afflict: ill("slowness", 30) });
          });
        }
      },
    }),
    // Ein echter Ton hat ihn getroffen
    attack({
      name: "stagger", clip: "attack_9", ticks: 60, cooldown: 0, weight: 0, turn: 0, steady: true,
      tick: (boss, target, t) => t % 6 === 0 && sparks(boss, { sprite: "star", color: CRYSTAL }, boss.point(0, boss.body.height + 0.2, 0), { n: 6, radius: 0.8, speed: 1.2 }),
    }),
  ],
  death: {
    ticks: 100,
    tick(boss, i) {
      if (i === 1) play(boss, say("death", 4));
      if (i % 6 === 0) sparks(boss, DUST, boss.center, { n: 12, radius: 1, speed: 1.6, lift: 1.4 });
      if (i % 20 === 10) {
        play(boss, say("chord", 2, 1.2 - i * 0.007));
        wave(boss, boss.ground(boss.pos), 0.6, 5, 14);
      }
    },
    end(boss) {
      play(boss, say("organ", 3, 0.6));
      wave(boss, boss.ground(boss.pos), 1, 14, 22);
      sparks(boss, DUST, boss.center, { n: 90, radius: 1.2, speed: 7, size: 0.5, ticks: 30 });
    },
  },
});
