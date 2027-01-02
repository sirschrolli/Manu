// Mini-Bosse und Dungeonbosse (MiniBossCore in Java). Alle gleichen sich darin: Sie schlafen, bis jemand auf elf Blöcke kommt und sie ihn sehen, schlagen
// zwischen ihren Künsten im Gehen zu, geraten bei 40 % ihres Lebens in Rage (schneller, öfter, eine Kunst mehr) und kehren heim, wenn zwanzig Sekunden
// niemand mehr da ist. Jeder nennt nur, was ihn ausmacht:
//
//   mini("sand_pharaoh", {
//     speed: [0.26, 0.3], color: 0xd8b070, music: "dark",
//     melee: { clip: "swing", damage: 10, afflict: ill("hunger", 120, 1), rage: ill("weakness", 100) },
//     wakes: { sound: […], look: SAND }, rages: { sound: […], look: SAND },
//     attacks: [barrage(…), bind(…), …],
//   });
import { ItemStack } from "@minecraft/server";
import { CLIPS, POSES } from "../../data/looks.js";
import { HITS } from "../../data/voices.js";
import { t } from "../../core/text.js";
import { attack, defineBoss, foreseen, fx, phased, toward } from "../core/index.js";
import { flat, middle, play, rand, sparks } from "./tools.js";

/** Haltungen, die zeigen, dass er wach ist – je nach Modell eine davon („sit“ hebt beim Zyklopen das Sitzen auf, Skelette heben die Arme, dem Chorwächter klafft der Kiefer). */
const AWAKE = ["wake", "awake", "sit", "aggressive", "creepy"];
/** Schaltet eine Haltung, wenn es sie gibt. */
export function stance(boss, name, on = true) {
  if (POSES[boss.name]?.[name] !== undefined) boss.pose(name, on);
}

/** So weit reicht seine Faust (Mitte zu Mitte): sein halber Körper, eine Armlänge und der halbe Gegner. */
const armLength = boss => Math.max(boss.body.width * 0.5 + (boss.def.arm ?? 1.35), boss.berth + 0.6);
const closeBy = boss => Math.max(boss.body.width * 0.5 + 0.9, boss.berth + 0.2);

/** Zurück an seinen Platz, in einer Wolke. */
function home(boss) {
  if (boss.attack) boss.endAttack();
  const cloud = () => fx.burst(boss.dimension, "cloud", boss.center, { n: 24, radius: boss.body.width * 0.6 });
  cloud();
  boss.place(boss.home);
  cloud();
}

/** Der Hieb im Gehen: Er hält ihn nicht auf, und die Künste zählen ihre Pause weiter. */
export const blow = ({ clip = "swing", hit = 5, ticks = 14, damage, push = [0.5, 0.22], afflict, rage, sound = ["PLAYER_ATTACK_STRONG", 1.2, 0.75], landed, name = "hieb", ...more }) => attack({
  name, clip, ticks, cooldown: 0, weight: 0, holds: false,
  start(boss, target, run) {
    run.idle = boss.idle;
  },
  tick(boss, target, t, run) {
    boss.chase(target, { stopAt: closeBy(boss), speed: boss.def.stride(boss), turnRate: 14 });
    if (t !== hit) return;
    // (er geht ihm nach: Daneben geht der Hieb nur, wenn jener auf seinem eigenen Bild schon außer Reichweite ist – im Kreis laufen hilft nicht)
    const l = target.location, there = foreseen(target), d = toward(boss.pos, l), gone = Math.max(0, (there.x - l.x) * d.x + (there.z - l.z) * d.z);
    if (flat(l, boss.pos) + gone > armLength(boss) + 0.35 || Math.abs(l.y - boss.pos.y) > boss.body.height || boss.angleTo(l) > 80) return;
    play(boss, sound);
    boss.hit([target], { damage, push, afflict });
    if (boss.phase > 1) rage?.(target, boss);
    landed?.(boss, target);
  },
  stop(boss, run) {
    const left = Math.max(1, run.idle - boss.t);
    boss.after(1, () => (boss.idle = left));
  },
}, more);

export function mini(name, { speed: [calm, wild], melee, attacks, voice = `kingdomsatwar:entity.${name}`, wakes = {}, rages = {}, aura, snore, weapon, immune: hates = [], death, onReset, ...more }) {
  // (klingt sein Treffer schon nach ihm selbst, ambience/voices.js, schlägt er nicht noch einmal denselben Ton an)
  const fist = melee && blow(HITS[name] ? { ...melee, sound: null } : melee), every = melee?.every ?? 20;
  return defineBoss(`kingdomsatwar:${name}`, {
    start: "sleep", voice, xp: 120, chain: false, immune: false, perAlly: 0, solo: true,
    wake: { radius: 11, height: 8 }, reach: 32, tall: 24, patience: 400,
    phases: [0.4], pause: phased([36, 60], [22, 46]), recharge: phased(1, 2 / 3), turnRate: 12, power: () => 1, tempo: () => 1, even: true,
    /** Blöcke je Tick wie ein Wesen in Java, das mit 1,1-fachem Tempo angreift; Langsamkeit bremst ihn. */
    stride(boss) {
      const v = 1.1 * (boss.phase > 1 ? wild : calm), slow = boss.entity.getEffect("slowness");
      return 2.16 * v * v * (slow ? Math.max(0.4, 0.85 - 0.15 * slow.amplifier) : 1);
    },
    move(boss, target) {
      const near = boss.chase(target, { stopAt: closeBy(boss), speed: boss.def.stride(boss), turnRate: 12 });
      if (!fist || boss.age < (boss.data.next ?? 0) || near > armLength(boss) || Math.abs(target.location.y - boss.pos.y) > boss.body.height || boss.angleTo(target.location) > 60) return;
      boss.data.next = boss.age + every;
      boss.startAttack(fist, target);
    },
    awaken: {
      ticks: 24,
      start(boss) {
        boss.yaw = boss.head = boss.entity.getRotation().y;
        for (const pose of AWAKE) stance(boss, pose);
        play(boss, wakes.sound);
        if (wakes.look) sparks(boss, wakes.look, boss.center, { n: 60, radius: boss.body.width * 0.7, speed: 3.5, size: 0.4, ticks: 22 });
        if (wakes.clip) boss.gesture(wakes.clip);
        wakes.run?.(boss);
        boss.announce("§6", t("miniboss.kingdomsatwar.awake", boss.title));
      },
      tick(boss, i) {
        const near = boss.foes.all().sort((a, b) => flat(a.location, boss.pos) - flat(b.location, boss.pos))[0];
        if (near) boss.turnTo(near.location, 10);
        wakes.tick?.(boss, i);
      },
    },
    onPhase(boss) {
      boss.announce("§c§l", t("miniboss.kingdomsatwar.enraged", boss.title));
      stance(boss, "enraged");
      play(boss, rages.sound);
      boss.shake(20, 0.35, 12);
      if (rages.look) sparks(boss, rages.look, boss.center, { n: 90, radius: boss.body.width, speed: 6, size: 0.5, ticks: 24 });
      fx.wave(boss.dimension, boss.ground(boss.pos, 2, 4), 0.5, boss.body.width + 2.5, 8, { color: boss.color, sprite: rages.look?.sprite ?? "cloud" });
      const cry = rages.clip ?? wakes.clip;
      if (cry) boss.gesture(cry);
      rages.run?.(boss);
      boss.idle = Math.min(boss.idle, 10);
    },
    tick(boss) {
      const { age, state } = boss;
      if (state === "sleep") {
        if (snore && age % 110 === 0) play(boss, snore);
        return;
      }
      // ins Leere gestürzt (schwebende Inseln, Schluchten): Er steht wieder an seinem Platz
      if (age % 10 === 0 && boss.fighting && boss.home && boss.pos.y < boss.home.y - 10 && !boss.entity.isOnGround && !boss.entity.isInWater) home(boss);
      if (hates.length && age % 20 === 0) for (const effect of hates) boss.entity.removeEffect(effect);
      if (aura && age % (aura.every ?? 14) === 0) sparks(boss, aura, boss.center, { n: 3, radius: boss.body.width * 0.7, speed: 0.4, lift: aura.lift ?? -0.6, ticks: 26, size: aura.size ?? 0.22 });
    },
    comeBack: home,
    // allein gelassen: sofort zurück an seinen Platz, geheilt, und er schläft wieder ein
    goHome(boss) {
      if (flat(boss.pos, boss.home) > 3) home(boss);
      boss.setState("slumber");
    },
    slumber: { ticks: 2 },
    onReset(boss) {
      for (const pose of [...AWAKE, "enraged"]) stance(boss, pose, false);
      boss.data.next = 0;
      onReset?.(boss);
    },
    onLoad(boss) {
      const awake = boss.state !== "sleep";
      for (const pose of AWAKE) stance(boss, pose, awake);
      stance(boss, "enraged", awake && boss.phase > 1);
    },
    extra: weapon && (() => (Math.random() < weapon.chance ? [new ItemStack(weapon.id)] : [])),
    death: {
      ticks: CLIPS[name]?.death ?? 24,
      tick(boss, i) {
        if (i === 1) boss.say("death", 3, 1);
        if (i % 6 === 0) sparks(boss, rages.look ?? wakes.look ?? { sprite: "cloud", color: boss.color }, boss.center, { n: 14, radius: boss.body.width * 0.6, speed: 2.4, size: 0.35 });
        death?.(boss, i);
      },
      end(boss) {
        fx.burst(boss.dimension, "cloud", boss.center, { n: 30, radius: boss.body.width * 0.6, speed: 2.5, size: 0.4 });
      },
    },
    ...more,
    attacks: fist ? [fist, ...attacks] : attacks,
  });
}

/** Die Waffe in seiner Hand leuchtet kurz auf (für Künste ohne eigene Geste). */
export const flare = (boss, look, at = boss.point(-boss.body.width * 0.4, boss.body.height * 0.6, boss.body.width * 0.5)) => sparks(boss, look, at, { n: 5, radius: 0.25, speed: 0.6 });
export { middle, rand };
