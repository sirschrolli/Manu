// Was alle Drachenbosse gemeinsam haben: Kraft, Schritt, Flug, Aufbäumen, Launen, Ei und Siegelsplitter – und ihre gewöhnlichen Angriffe mit den Zahlen
// der Java-Mod (DragonBossEntity, CommonAttacks). Ein Drache ist dann `defineBoss("kingdomsatwar:fire_dragon_boss", dragon("fire", { … }))`.
import { BlockPermutation, BlockVolume, ItemStack } from "@minecraft/server";
import { rememberEgg } from "../../companions/dragon/egg.js";
import { report } from "../../core/time.js";
import { rand, randInt } from "../../core/vec.js";
import { attack, breath, diveBreath, fx, give, hazards, land, leave, nova, skyOf, stomp, strike, sweep, takeOff, uproar, when } from "../core/index.js";

/** Sicht, Kampfplatz und Leine um die Mitte des Nests. */
export const ARENA = 60, LEASH = 84;
/** Das Ei liegt auf festem Grund; über Lava oder Wasser trägt es ein Sockel. */
const PEDESTAL = { fire: "polished_blackstone", ice: "packed_ice", lightning: "copper_block", nature: "moss_block", earth: "polished_deepslate", water: "prismarine_bricks" };
const FLAP = "kingdomsatwar:entity.dragon.flap", BITE = "kingdomsatwar:entity.dragon.bite", STEP = "kingdomsatwar:entity.dragon.step";

/** Schritt der Drachen in Blöcken je Tick: Über 18 Blöcke Abstand eilt er. */
const stride = (boss, d) => 2.158 * boss.body.speed * (d > 18 ? 1.25 : 0.8);

/** `egg: false`: Er hinterlässt weder Ei noch Siegelsplitter. */
export function dragon(element, { attacks, flies = {}, tick, death = {}, slumber = {}, afflict, egg = true, ...more }) {
  return {
    element, bar: element, name: `boss.kingdomsatwar.${element}`, title: `boss.kingdomsatwar.${element}.title`, music: "dragon",
    voice: `kingdomsatwar:entity.${element}_dragon`, difficulty: { Peaceful: 0.75, Easy: 0.75, Normal: 1, Hard: 1.3 },
    others: 0.4, everyHit: true, party: "awaken", reach: ARENA, leash: LEASH, phases: [0.6, 0.3], lastStand: 0.12, stride, stopAt: boss => 5.5 + boss.body.width * 0.5, turnRate: 4.5, pause: [16, 30], xp: 1200,
    transition: { ...uproar({ sprite: element, afflict }), text: phase => `boss.kingdomsatwar.${phase >= 4 ? "last_stand" : phase === 3 ? "enraged" : "angered"}` },
    hazards: hazards(element), sky: skyOf(element),
    flies: flies && { ground: [420, 680], air: [300, 500], height: 18, radius: 26, speed: 0.65, takeOff: takeOff({ sound: [FLAP, 4, 0.45] }), land: land(), ...flies },
    attacks,
    tick(boss) {
      blaze(boss);
      if (boss.fighting || boss.state === "returning") alive(boss);
      tick?.(boss);
    },
    ...more,
    death: {
      ticks: 170, ...death,
      end(boss, players) {
        death.end?.(boss, players);
        if (egg) treasure(boss, element);
      },
    },
    slumber: {
      ticks: 90, vanish: true,
      tick: (boss, t) => t % 6 === 0 && fx.burst(boss.dimension, element, { ...boss.pos, y: boss.pos.y + 3 }, { n: 12, radius: 3.5, speed: 0.6 }),
      ...slumber,
    },
  };
}

const BREATHS = new Set(["breath", "air_breath", "ring", "volley"]);
/**
 * Sein Glühen (Augen, Risse, Adern) pulsiert am Gerät von selbst mit der Wut (tools/kaw/glut.py). Was er gerade tut, erfährt es von hier: 1 er holt zum Odem aus,
 * 2 in voller Kraft (Kristallpanzer, Kettenblitz), 3 er stirbt, 4 er erwacht. (glowLevel in Java)
 */
function blaze(boss) {
  const { attack, data } = boss;
  const now = boss.state === "dying" ? 3 : boss.state === "awakening" ? 4 : boss.armored || (attack?.name === "chain_lightning" && boss.t < 22) ? 2 : BREATHS.has(attack?.clip) ? 1 : 0;
  if (data.glut === now) return;
  data.glut = now;
  boss.entity.setProperty("kingdomsatwar:glut", now);
}

/** Kleine Regungen: Flügelschläge, Funken der Wut, Launen in ruhigen Momenten (Schnauben, Kopfschütteln, Gähnen …). */
function alive(boss) {
  const { data, dimension } = boss;
  if (boss.flying && boss.age % 33 === 0) boss.sound(FLAP, 3, 0.55, boss.center);
  if (boss.phase >= 2 && boss.age % (boss.phase >= 3 ? 4 : 8) === 0) {
    const zones = boss.body.zones ?? [], zone = zones[randInt(0, zones.length - 1)], at = (boss.flying && zone?.air) || zone?.at;
    if (zone) fx.burst(dimension, boss.def.element, boss.point(...at), { n: 2, radius: zone.w * 0.45, speed: 0.4, lift: 1.4, size: 0.32 });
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
    const block = dimension.getBlock(egg);
    block?.setPermutation(BlockPermutation.resolve(`kingdomsatwar:${element}_dragon_egg`));
    if (block) rememberEgg(block);                                           // (wie in Java brütet es auch hier, wenn es ihm auf dem Nest gefällt)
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

/** Der Hügel, unter dem er schlief, bricht auf: Erde und Wurzeln über ihm verschwinden, der Boden darunter bleibt bewachsen. */
export function openMound(boss, radius, top, { floor = "minecraft:moss_block", sparks = ["dust", "leaf"] } = {}) {
  const { dimension, home } = boss, x = Math.floor(home.x), y = Math.floor(home.y), z = Math.floor(home.z), r = Math.ceil(radius);
  try {
    for (let b = -r; b <= r; b++) {
      const wide = Math.floor(Math.sqrt(Math.max(0, radius * radius - b * b)));
      dimension.fillBlocks(new BlockVolume({ x: x - wide, y, z: z + b }, { x: x + wide, y: y + top, z: z + b }), "minecraft:air", { ignoreChunkBoundErrors: true, blockFilter: { excludeTypes: ["minecraft:bedrock", "kingdomsatwar:dragon_lair_core"] } });
    }
    if (floor) dimension.fillBlocks(new BlockVolume({ x: x - r + 2, y: y - 1, z: z - r + 2 }, { x: x + r - 2, y: y - 1, z: z + r - 2 }), floor, { ignoreChunkBoundErrors: true, blockFilter: { includeTypes: ["minecraft:air", "minecraft:dirt", "minecraft:dirt_with_roots"] } });
  } catch (error) {
    report("Hügel", error);
  }
  for (let i = 0; i < 12; i++) {
    const a = i / 12 * 2 * Math.PI;
    fx.spray(dimension, sparks[i % sparks.length], { x: home.x + Math.cos(a) * radius * 0.5, y: home.y + top * 0.5, z: home.z + Math.sin(a) * radius * 0.5 }, { x: Math.cos(a) * 0.7, y: 0.7, z: Math.sin(a) * 0.7 },
      { n: 12, speed: 12, spread: 5, size: 0.75, lift: -18, drag: 0.2, ticks: 30 });
  }
}

// ------------------------------------------------------------------------------------------------------------ Die gewöhnlichen Angriffe
/** So weit um das Maul beißt er zu: waagerecht, und nach oben wie nach unten. */
const JAWS = { radius: 3.6, tall: 4 };
/** Der Boden leuchtet nur, wo der Biss bis hinab reicht: bei Terragon und Thalassa. Die anderen tragen den Kopf wie in Java so hoch, dass sie nur den erwischen, der erhöht steht oder springt. */
const snap = (boss, ticks) => {
  const { mouth } = boss, floor = boss.ground(mouth);
  if (mouth.y - JAWS.tall < floor.y + 1.8) fx.circle(boss.dimension, floor, JAWS.radius, ticks, { color: boss.color });
};
export const bite = (damage, reach, more) => strike({
  name: "bite", clip: "bite", ticks: 24, cooldown: 30, turn: 5, hit: 12, warn: 8, mark: snap, ...JAWS, damage, push: [0.8, 0.3], lunge: 2.5, sound: [BITE, 3, 0.5],
  weight: when(7, { far: reach, angle: 45 }), at: { 6: boss => boss.say("roar", 1.6, 1.1) }, ...more,
});
export const claw = (damage, more) => strike({
  name: "claw", clip: "claw", ticks: 26, cooldown: 40, turn: 5, hit: 13, warn: 9, spot: [0, 1.2, 5.2], radius: 4.2, tall: 3.5, damage, push: [1.3, 0.35], sound: ["PLAYER_ATTACK_SWEEP", 2.5, 0.4], dust: "dust",
  weight: when(5, { far: 9.5, angle: 55 }), ...more,
});
/** `points`: die Glieder des Schwanzes (aus den Trefferzonen, deren Name mit „tail“, „club“, „blade“ oder „fluke“ beginnt). */
export const tail = (damage, more) => sweep({
  name: "tail_sweep", clip: "tail_sweep", ticks: 36, from: 10, to: 24, step: 15, radius: 2.6, tall: 3, damage, push: [2.2, 0.6],
  points: boss => boss.body.zones.filter(z => /^(tail|club|blade|fluke)/.test(z.name)).map(z => z.at), ...more,
});
export const buffet = (damage, more) => attack({
  name: "wing_buffet", clip: "wing_buffet", ticks: 32, lands: 16, cooldown: 120, turn: 7,
  weight: (boss, target, d, a) => (d < 16 && a < 50 ? (boss.around(boss.point(0, 0, 7), 7, 4).length >= 2 ? 6 : 2) : 0),
  at: {
    6: boss => fx.fan(boss.dimension, boss.ground(boss.pos), boss.forward, 50, 19, 12, { color: boss.color, inner: boss.body.width * 0.5 }),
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
      for (let r = 4; r <= 12; r += 4) fx.ring(boss.dimension, "cloud", { ...boss.feet, y: boss.feet.y + 0.3 }, r, { grow: 6, n: r * 5 });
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

/**
 * Der Tod eines Drachen (170 Ticks): Er bricht zusammen, zerfällt und vergeht bei Tick 160 in einem letzten Ausbruch. `sparks`, `mist`: Funken zu Beginn und
 * danach, `crack`: Klang der kleinen Ausbrüche, `last`: Klänge des letzten, `tick(boss, t, mitte)`: was sonst noch geschieht.
 */
export const fallen = ({ sparks, mist = "smoke", crack = ["GENERIC_EXPLODE", 2, 0.9], last = [["GENERIC_EXPLODE", 6, 0.6], ["TOTEM_USE", 3, 0.6]], glow = 0xffd080, tick } = {}) => ({
  tick(boss, t) {
    const { dimension } = boss, body = { x: boss.pos.x, y: boss.pos.y + 3 * sink(t), z: boss.pos.z };
    if (t === 1) boss.say("death", 8, 0.95);
    if (t < 60) {
      if (t % 3 === 0) fx.burst(dimension, sparks, body, { n: 16, radius: 3, speed: 1.4 });
      if (t % 10 === 0) {
        const at = { x: body.x + rand(-4, 4), y: body.y + rand(0, 3), z: body.z + rand(-4, 4) };
        fx.blast(dimension, at);
        boss.sound(...crack, at);
      }
      if (t === 30) boss.say("hurt", 6, 0.9);
    } else if (t < 130) {
      if (t % 5 === 0) fx.burst(dimension, mist, { ...body, y: body.y + 1.5 }, { n: 14, radius: 3.4, speed: 0.8, lift: 1.2, size: 0.6, ticks: 32 });
    } else {
      if (t % 4 === 0) fx.burst(dimension, sparks, body, { n: 20, radius: 4, speed: 1.6 });
      if (t === 160) {
        fx.blast(dimension, body, true);
        fx.burst(dimension, "star", body, { n: 80, radius: 3, speed: 8, color: glow, ticks: 34 });
        for (const noise of last) boss.sound(...noise, body);
      }
    }
    tick?.(boss, t, body);
  },
});
