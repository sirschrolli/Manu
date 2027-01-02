// Proben für das, was die besonderen Wesen sonst noch tun: Meerestiere im Becken, karge Beute und Münzen, Kobolde aus dem Boden, das Feen-Irrlicht als
// Führer – und im friedlichen Spiel sind alle Monster fort.
import { Difficulty, world } from "@minecraft/server";
import { afterDamage } from "../core/damage.js";
import { stat } from "../core/stats.js";
import { job } from "../core/time.js";
import { emerge } from "../mobs/beasts/burrows.js";
import { enter, placesNear, strike } from "../world/places.js";
import { probe } from "./lib/probe.js";

let log = [];
afterDamage("Probe mehr", hit => log.push({ to: hit.target.id, by: hit.attacker?.id, amount: hit.amount }));

probe("Meer, Beute und Boden", async ({ ok, player, dimension, at, wait }) => {
  const { x, y, z } = at, time = world.getTimeOfDay();
  world.setTimeOfDay(18000);
  const until = async (test, ticks, step = 4) => {
    for (let t = 0; t < ticks; t += step) {
      if (test()) return t || 1;
      await wait(step);
    }
    return test() ? ticks : 0;
  };
  const box = (a, b, c, d, e, f, id) => dimension.runCommand(`fill ${x + a} ${y + b} ${z + c} ${x + d} ${y + e} ${z + f} ${id}`);

  // --- Meerestiere in einem Becken
  for (const wall of [[-12, 0, -12, 12, 9, -12], [-12, 0, 12, 12, 9, 12], [-12, 0, -12, -12, 9, 12], [12, 0, -12, 12, 9, 12]]) box(...wall, "glass");
  box(-11, 0, -11, 11, 7, 11, "water");
  await wait(10);
  const spot = { x: x + 0.5, y: y + 3, z: z + 0.5 };
  const { me } = await player({ at: spot }), life = me.getComponent("minecraft:health");
  me.addEffect("health_boost", 24000, { amplifier: 60, showParticles: false });
  me.addEffect("water_breathing", 24000, { showParticles: false });
  await wait(2);
  life.resetToMaxValue();
  for (const [name, far, ticks] of [["shark", 7, 420], ["anglerfish", 6, 320], ["glow_jellyfish", 1, 160]]) {
    const mob = dimension.spawnEntity(`kingdomsatwar:${name}`, { x: spot.x + far, y: spot.y + 0.5, z: spot.z });
    log = [];
    const took = await until(() => {
      // (die Qualle weicht nicht aus und jagt nicht: Wer sie berührt, den nesselt sie)
      if (!log.length) me.teleport(name === "glow_jellyfish" ? mob.location : spot);
      return log.some(h => h.to === me.id && h.by === mob.id);
    }, ticks);
    ok(took, `${name} erwischt einen Schwimmer (${took} T)`);
    mob.remove();
    life.resetToMaxValue();
  }
  const manta = dimension.spawnEntity("kingdomsatwar:manta_ray", { x: spot.x + 2, y: spot.y, z: spot.z });
  ok(await until(() => (me.teleport(spot), stat(me, "swim") > 0), 80), "neben einem Mantarochen schwimmt man schneller");
  manta.remove();
  box(-12, 0, -12, 12, 9, 12, "air");
  await wait(20);
  me.teleport({ x: x + 0.5, y, z: z + 0.5 });
  const crab = dimension.spawnEntity("kingdomsatwar:giant_crab", { x: x + 4.5, y, z: z + 0.5 });
  await wait(6);
  log = [];
  crab.applyDamage(1, { damagingEntity: me, cause: "entityAttack" });
  const bites = await until(() => log.some(h => h.to === me.id && h.by === crab.id), 240);
  ok(bites, `die Riesenkrabbe wehrt sich (${bites} T)`);
  crab.remove();

  // --- Karge Beute: gut ein Drittel bleibt aus, bei jedem Zehnten steckt eine Münze
  const found = {};
  for (let round = 0; round < 5; round++) {
    const mobs = Array.from({ length: 24 }, (_, i) => dimension.spawnEntity("minecraft:zombie", { x: x - 11 + i % 8 * 3, y, z: z - 12 + Math.floor(i / 8) * 4 }));
    await wait(3);
    for (const mob of mobs) if (mob.isValid) mob.applyDamage(400, { damagingEntity: me, cause: "entityAttack" });
    await wait(7);
    for (const e of dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 40 })) {
      const id = e.getComponent("minecraft:item").itemStack.typeId;
      found[id] = (found[id] ?? 0) + 1;
      e.remove();
    }
  }
  const flesh = found["minecraft:rotten_flesh"] ?? 0, coins = found["kingdomsatwar:bronze_coin"] ?? 0;
  ok(flesh > 30 && flesh < 74, `Beute von 120 Untoten: ${flesh} Haufen Fleisch (ohne die Regel achtzig)`);
  ok(coins > 1 && coins < 30, `Beute von 120 Untoten: ${coins} Münzen`);

  // --- Feen-Irrlicht: führt zum Bauwerk und erlischt dort
  enter("overworld", 0, 0, { k: "fae_market", v: 0, p: [x + 12, y, z], s: 3 });
  me.teleport({ x: x - 13, y, z: z + 0.5 });
  const wisp = dimension.spawnEntity("kingdomsatwar:fae_wisp", { x: x - 9, y: y + 2, z: z + 0.5 });
  // (erst sieht es sich vierzehn Sekunden lang nach Ruinentruhen um, dann nimmt es das nächste Bauwerk)
  const seen = [];
  const led = await until(() => {
    if (wisp.isValid) seen.push([wisp.location.x - x, wisp.location.y - y, wisp.location.z - z].map(Math.round).join("/"));
    // (solange es noch sucht, schwebt es umher: Der Spieler folgt ihm auch zur Seite, sonst wartet es zu weit weg auf ihn)
    if (wisp.isValid && Math.hypot(wisp.location.x - me.location.x, wisp.location.z - me.location.z) > 6) me.teleport({ x: Math.max(x - 14, Math.min(x + 12, wisp.location.x - 4)), y, z: Math.max(z - 14, Math.min(z + 14, wisp.location.z)) });
    return !wisp.isValid;
  }, 900, 10);
  ok(led && me.location.x > x, `das Irrlicht führt zum Bauwerk (${led} T; Irrlicht ${seen.filter((s, i) => i % 9 === 0)}, Spieler ${Math.round(me.location.x - x)}; nah: ${placesNear(dimension, { x: x - 9, y: y + 2, z }, 112).slice(0, 4).map(q => `${q.kind} ${q.x},${q.y},${q.z}`)})`);
  if (wisp.isValid) wisp.remove();
  strike("overworld", 0, 0);

  // --- Kobold: gräbt sich in der Tiefe aus dem Boden, nie vor den Augen des Spielers
  box(-16, 4, -16, 16, 4, 16, "stone");
  for (const wall of [[-16, 0, -16, 16, 3, -16], [-16, 0, 16, 16, 3, 16], [-16, 0, -16, -16, 3, 16], [16, 0, -16, 16, 3, 16]]) box(...wall, "stone");
  me.teleport({ x: x + 0.5, y, z: z + 0.5 }, { rotation: { x: 0, y: 0 } });
  await until(() => dimension.getSkyLightLevel(me.location) === 0, 200, 10);
  let kobold;
  job(function* () {
    kobold = yield* emerge(me);
  }());
  await until(() => kobold, 80);
  const view = me.getViewDirection(), way = kobold?.isValid && { x: kobold.location.x - me.location.x, z: kobold.location.z - me.location.z };
  ok(way && (way.x * view.x + way.z * view.z) / Math.hypot(way.x, way.z) < 0.4, `ein Kobold gräbt sich hinter dem Rücken heraus (Licht ${dimension.getSkyLightLevel(me.location)})`);
  if (kobold?.isValid) kobold.remove();
  box(-16, 0, -16, 16, 4, 16, "air");

  // --- Im friedlichen Spiel gibt es keine Monster
  const wolf = dimension.spawnEntity("kingdomsatwar:werewolf", { x: x + 9, y, z }), ghoul = dimension.spawnEntity("kingdomsatwar:grave_warden", { x: x - 9, y, z }), cow = dimension.spawnEntity("minecraft:cow", { x, y, z: z + 9 });
  const before = world.getDifficulty();
  // (alle zwei Sekunden geht jemand herum und sieht nach; alle zehn Sekunden stellt die Mod wieder auf „Schwer“, hero/rules/hardness.js – fällt das dazwischen, dann noch einmal)
  await until(() => {
    if (world.getDifficulty() !== Difficulty.Peaceful) world.setDifficulty(Difficulty.Peaceful);
    return !wolf.isValid && !ghoul.isValid;
  }, 160);
  world.setDifficulty(before);
  ok(!wolf.isValid && !ghoul.isValid && cow.isValid, `friedlich: Monster fort, Tiere noch da (Werwolf ${wolf.isValid}, Grabwächter ${ghoul.isValid}, Kuh ${cow.isValid})`);
  world.setTimeOfDay(time);
}, { seconds: 150 });
