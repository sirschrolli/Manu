// Was alle Drachenbosse gemeinsam haben: Kraft, Schritt, Flug, Aufbäumen, Launen, Ei und Siegelsplitter – und ihre gewöhnlichen Angriffe mit den Zahlen
// der Java-Mod (DragonBossEntity, CommonAttacks). Ein Drache ist dann `defineBoss("kingdomsatwar:fire_dragon_boss", dragon("fire", { … }))`.
import { BlockPermutation, ItemStack } from "@minecraft/server";
import { report } from "../../core/time.js";
import { randInt } from "../../core/vec.js";
import { attack, breath, diveBreath, fx, give, hazards, land, leave, nova, segmentDistance, skyOf, stomp, strike, sweep, takeOff, uproar, when } from "../core/index.js";

/** Sicht, Kampfplatz und Leine um die Mitte des Nests. */
export const ARENA = 60, LEASH = 84;
/** Das Ei liegt auf festem Grund; über Lava oder Wasser trägt es ein Sockel. */
const PEDESTAL = { fire: "polished_blackstone", ice: "packed_ice", lightning: "copper_block", nature: "moss_block", earth: "polished_deepslate", water: "prismarine_bricks" };
const FLAP = "kingdomsatwar:entity.dragon.flap", BITE = "kingdomsatwar:entity.dragon.bite", STEP = "kingdomsatwar:entity.dragon.step";

/** Schritt der Drachen in Blöcken je Tick: Über 18 Blöcke Abstand eilt er. */
const stride = (boss, d) => 2.158 * boss.body.speed * (d > 18 ? 1.25 : 0.8);

export function dragon(element, { attacks, flies = {}, tick, death = {}, slumber = {}, afflict, ...more }) {
  return {
    element, bar: element, name: `boss.kingdomsatwar.${element}`, title: `boss.kingdomsatwar.${element}.title`, music: "dragon",
    voice: `kingdomsatwar:entity.${element}_dragon`, difficulty: { Peaceful: 0.75, Easy: 0.75, Normal: 1, Hard: 1.3 },
    reach: ARENA, leash: LEASH, phases: [0.6, 0.3], lastStand: 0.12, stride, stopAt: boss => 5.5 + boss.body.width * 0.5, turnRate: 4.5, pause: [16, 30], xp: 1200,
    transition: { ...uproar({ sprite: element, afflict }), text: phase => `boss.kingdomsatwar.${phase >= 4 ? "last_stand" : phase === 3 ? "enraged" : "angered"}` },
    hazards: hazards(element), sky: skyOf(element),
    flies: flies && { ground: [420, 680], air: [300, 500], height: 18, radius: 26, speed: 0.65, takeOff: takeOff({ sound: [FLAP, 4, 0.45] }), land: land(), ...flies },
    attacks,
    tick(boss) {
      if (boss.fighting || boss.state === "returning") alive(boss);
      tick?.(boss);
    },
    ...more,
    death: {
      ticks: 170, ...death,
      end(boss, players) {
        death.end?.(boss, players);
        treasure(boss, element);
      },
    },
    slumber: {
      ticks: 90, vanish: true,
      tick: (boss, t) => t % 6 === 0 && fx.burst(boss.dimension, element, { ...boss.pos, y: boss.pos.y + 3 }, { n: 12, radius: 3.5, speed: 0.6 }),
      ...slumber,
    },
  };
}

/** Kleine Regungen: Flügelschläge, Funken der Wut, Launen in ruhigen Momenten (Schnauben, Kopfschütteln, Gähnen …). */
function alive(boss) {
  const { data, dimension } = boss;
  if (boss.flying && boss.age % 33 === 0) boss.sound(FLAP, 3, 0.55, boss.center);
  if (boss.phase >= 2 && boss.age % (boss.phase >= 3 ? 4 : 8) === 0) {
    const zones = boss.body.zones, zone = zones[randInt(0, zones.length - 1)], at = (boss.flying && zone.air) || zone.at;
    fx.burst(dimension, boss.def.element, boss.point(...at), { n: 2, radius: zone.w * 0.45, speed: 0.4, lift: 1.4, size: 0.32 });
  }
  if (boss.attack || boss.transition > 0 || boss.age < (data.mood ?? 60)) return;
  data.mood = boss.age + 90 + randInt(0, 90);
  const choice = boss.flying ? [6, 2, 1] : [1, 1, 2, 3, 3, 4, 5, 5, 6], mood = choice[randInt(0, choice.length - 1)];
  boss.gesture(`mood_${mood}`);
  if (mood === 1) fx.spray(dimension, "smoke", boss.mouth, boss.forward, { n: 8, speed: 4, spread: 1.2, size: 0.4 });
}

/** Der Platz für das Ei: vom Nest aus nach oben ins Freie, dann hinab auf den Boden. */
function eggSpot(boss, element) {
  const { dimension } = boss, at = { x: Math.floor(boss.arena.x), y: Math.floor(boss.arena.y), z: Math.floor(boss.arena.z) };
  const block = y => dimension.getBlock({ x: at.x, y, z: at.z });
  for (let i = 0; i < 32 && block(at.y) && !block(at.y).isAir; i++) at.y++;
  for (let i = 0; i < 32 && block(at.y - 1)?.isAir; i++) at.y--;
  if (block(at.y - 1)?.isLiquid) block(at.y - 1).setPermutation(BlockPermutation.resolve(`minecraft:${PEDESTAL[element]}`));
  return at;
}

/** Nach dem Sieg liegt auf dem Nest ein reines Drachenei, darüber glänzt der Siegelsplitter. */
function treasure(boss, element) {
  const { dimension } = boss;
  try {
    const egg = eggSpot(boss, element), at = { x: egg.x + 0.5, y: egg.y, z: egg.z + 0.5 };
    dimension.getBlock(egg)?.setPermutation(BlockPermutation.resolve(`kingdomsatwar:${element}_dragon_egg`));
    fx.pillar(dimension, at, 1.2, 14, 60, fx.COLORS[element]);
    fx.burst(dimension, element, { ...at, y: at.y + 1 }, { n: 50, radius: 1.2, speed: 1.5, ticks: 30 });
    boss.sound("BEACON_ACTIVATE", 2, 0.7, at);
    boss.sound("AMETHYST_BLOCK_CHIME", 2, 0.6, at);
    leave(dimension, new ItemStack(`kingdomsatwar:${element}_seal_shard`), { ...at, y: at.y + 1.6 }, { precious: true });
    fx.burst(dimension, "star", { ...at, y: at.y + 1.6 }, { n: 24, radius: 0.3, speed: 1.2, ticks: 30 });
  } catch (error) {
    report(`Ei ${element}`, error);
  }
}

// ------------------------------------------------------------------------------------------------------------ Die gewöhnlichen Angriffe
/** Der Kopf schnappt von oben nach vorn: Getroffen wird, wer auf der Bahn zwischen Brust und Maul steht. (In Java schwebt der Treffer am Maul über den Köpfen.) */
const jaws = boss => {
  const m = boss.mouth, a = boss.point(0, 0, 3), flat = p => ({ x: p.x, y: 0, z: p.z });
  return boss.around(boss.pos, 20, 8).filter(e => segmentDistance(flat(e.location), flat(a), flat(m)) < 3.2);
};
export const bite = (damage, reach, more) => strike({
  name: "bite", clip: "bite", ticks: 24, cooldown: 30, turn: 9, hit: 12, who: jaws, damage, push: [0.8, 0.3], lunge: 2.5, sound: [BITE, 3, 0.5],
  weight: when(7, { far: reach, angle: 45 }), at: { 6: boss => boss.say("roar", 1.6, 1.1) }, ...more,
});
export const claw = (damage, more) => strike({
  name: "claw", clip: "claw", ticks: 26, cooldown: 40, turn: 8, hit: 13, spot: [0, 1.2, 5.2], radius: 4.2, tall: 3.5, damage, push: [1.3, 0.35], sound: ["PLAYER_ATTACK_SWEEP", 2.5, 0.4], dust: "dust",
  weight: when(5, { far: 9.5, angle: 55 }), ...more,
});
/** `points`: die Glieder des Schwanzes (aus den Trefferzonen, deren Name mit „tail“, „club“, „blade“ oder „fluke“ beginnt). */
export const tail = (damage, more) => sweep({
  name: "tail_sweep", clip: "tail_sweep", ticks: 36, from: 10, to: 24, step: 15, radius: 2.6, tall: 3, damage, push: [2.2, 0.6],
  points: boss => boss.body.zones.filter(z => /^(tail|club|blade|fluke)/.test(z.name)).map(z => z.at), ...more,
});
export const buffet = (damage, more) => attack({
  name: "wing_buffet", clip: "wing_buffet", ticks: 32, cooldown: 120, turn: 12,
  weight: (boss, target, d, a) => (d < 16 && a < 50 ? (boss.around(boss.point(0, 0, 7), 7, 4).length >= 2 ? 6 : 2) : 0),
  at: {
    16(boss) {
      const from = boss.point(0, 1, 2), dir = boss.forward;
      boss.sound(FLAP, 4, 0.4);
      boss.hit(boss.cone(from, dir, 18, 50), { damage, push: [2.6, 0.7], from });
      for (let i = 0; i < 3; i++) fx.spray(boss.dimension, "cloud", { ...from, y: from.y + i }, dir, { n: 16, speed: 18, spread: 6, size: 0.7 });
    },
  },
}, more);
export const roar = (radius, more) => attack({
  name: "roar", clip: "roar", ticks: 44, cooldown: 420, where: "any", weight: 0.6,
  at: {
    12(boss) {
      boss.say("roar", 6, 0.95);
      boss.shake(50, 0.45, 25);
      for (const e of boss.around(boss.pos, radius, 10)) {
        give(e, "slowness", 50, 1);
        give(e, "weakness", 80, 0);
      }
      for (let r = 4; r <= 12; r += 4) fx.ring(boss.dimension, "cloud", { ...boss.pos, y: boss.pos.y + 0.3 }, r, { grow: 6, n: r * 5 });
    },
  },
}, more);
export const trample = (damage, more) => stomp({ name: "stomp", damage, radius: 10, launch: 0.9, phase: 2, at: { 20: boss => boss.sound(STEP, 4, 0.4) }, ...more });

/** Alles, was zum Element gehört: Odem am Boden und im Sturzflug, Ring. `mist`: Rauch dazwischen, `afflict`: Folge des Treffers. */
export const breathOf = (element, damage, range, { mist = "smoke", afflict, ...more } = {}) => breath({
  name: "breath", sprite: element, mist, damage, range, afflict, sound: [`kingdomsatwar:entity.dragon.breath.${element}`, 4, 0.6], ...more,
});
export const diveOf = (element, damage, { afflict, ...more } = {}) => diveBreath({ sprite: element, damage, afflict, sound: [`kingdomsatwar:entity.dragon.breath.${element}`, 4, 0.6], ...more });
export const novaOf = (element, damage, radius, { afflict, ...more } = {}) => nova({ name: "nova_ring", sprite: element, damage, radius, phase: 3, afflict, ...more });

/** Im Tod sackt der Körper zusammen: von 1 auf 0,45. */
export const sink = t => 1 - 0.55 * Math.max(0, Math.min(1, (t - 30) / 50));
