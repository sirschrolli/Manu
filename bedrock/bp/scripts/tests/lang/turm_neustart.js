// Der Server hält an, während zwei Erzmagier in der Arkanen Sphäre zu zweit bekämpft werden – auf einem Realm geschieht das jedes Mal, wenn der Letzte geht (hält den Server einmal an:
// „NEUSTART“; allein laufen lassen). Das erste Paar kommt dort zurück, wo es stand: derselbe Kampf, derselbe Magier, ein Sieg, dann ein leerer Saal. Vom zweiten Paar kommt niemand
// wieder: Der Magier sitzt danach wieder in seinem Turm, genau einer, und wer eintritt, bekommt einen Kampf mit einem Magier. (Die Horte: horte_neustart.js)
import { world } from "@minecraft/server";
import { allBosses, arenaWorld, bossIn, endArena, fightOf, fights, inArena, summonBoss, withArea } from "../../boss/core/index.js";
import { hurt } from "../../core/combat.js";
import { steel } from "../lib/boss.js";
import { probe } from "../lib/probe.js";
import { rename } from "../lib/wieder.js";

const NOTE = "kaw_probe:turm", OWN = "kingdomsatwar:", Y = 151, Z = -5199.5;
const TOWERS = [{ element: "fire", x: 9200.5, who: ["Anna", "Bert"] }, { element: "ice", x: 9500.5, who: ["Cora", "Dora"] }];

probe("turm_neustart", async ({ ok, equal, player, dimension, wait }) => {
  if (!world.structureManager.get("kaw:arena/arcane_sphere_fire_0")) return console.warn("[KAW] PROBE turm_neustart übersprungen: Die Bühnen fehlen im Paket");
  const saved = JSON.parse(world.getDynamicProperty(NOTE) ?? "null"), pairs = [];
  for (const { who } of TOWERS) pairs.push([(await player({ name: who[0] })).me, (await player({ name: who[1] })).me]);
  const bodies = pairs.flat().map(steel), heal = () => bodies.forEach(body => body.heal());
  const idOf = tower => `${OWN}${tower.element}_mage`, home = tower => ({ x: tower.x, y: Y, z: Z }), own = tower => allBosses().filter(b => b.id === idOf(tower));
  const sitting = tower => dimension.getEntities({ type: idOf(tower), location: home(tower), maxDistance: 24 }), running = tower => fights().filter(f => f.lair?.mage === tower.element);
  const place = (tower, pair, dx, dz) => pair.forEach((me, i) => me.teleport({ x: tower.x + (i ? -dx : dx), y: Y, z: Z + dz + (dx > 8 ? 2 * i : 0) }, { dimension }));
  const both = (tower, pair) => pair.every(me => running(tower).some(fight => inArena(me, fight) && fightOf(me) === fight));
  const look = async (tower, ticks, done = () => false) => {
    let most = 0, bosses = 0;
    for (let k = 0; k < ticks && !done(); k += 2) {
      await wait(2);
      most = Math.max(most, running(tower).length);
      bosses = Math.max(bosses, own(tower).filter(b => arenaWorld(b.dimension)).length);
      if (k % 10 === 0) heal();
    }
    return { most, bosses, done: !!done() };
  };
  /** Beide treten vor ihn hin (sein Turm ist geladen), bis sie drüben vor ihm stehen. */
  const begin = async (tower, pair, text) => {
    place(tower, pair, 4, 3);
    const seen = await look(tower, 600, () => both(tower, pair) && own(tower).some(b => arenaWorld(b.dimension)));
    await wait(60);
    return equal([seen.most, seen.bosses, seen.done, own(tower).length], [1, 1, true, 1], `${tower.element}, ${text} (Kämpfe, Magier, beide drüben, Magier danach)`);
  };
  const win = async (tower, pair) => {
    const boss = bossIn(running(tower)[0] ?? {});
    for (let k = 0; k < 80 && boss && !boss.fighting; k++) await wait(5), heal();
    // (sein Schild nimmt ihm einige Treffer ab, und jede Phase will erlebt sein)
    for (let k = 0; k < 30 && boss?.valid && boss.state !== "dying"; k++) hurt(boss.entity, 1e5, pair[0]), await wait(12);
    await look(tower, 1200, () => !running(tower).length);
    await wait(40);
  };
  heal();
  if (!saved) {
    for (const [i, tower] of TOWERS.entries()) {
      await withArea(dimension, home(tower), 24, async () => {
        dimension.runCommand(`fill ${Math.floor(tower.x) - 15} ${Y - 1} ${Math.floor(Z) - 15} ${Math.floor(tower.x) + 15} ${Y - 1} ${Math.floor(Z) + 15} stone`);
        place(tower, pairs[i], 13, 0);
        await wait(20);
        summonBoss(idOf(tower), dimension, home(tower), { home: home(tower), yaw: 0, awaken: false });
        await wait(20);
        equal(sitting(tower).length, 1, `${tower.element}: vorher sitzt einer im Saal`);
        await begin(tower, pairs[i], "vor dem Neustart");
      });
    }
    for (const tower of TOWERS) {
      const [boss] = own(tower);
      if (!ok(boss, `${tower.element}: kein Magier`)) return;
      for (let k = 0; k < 80 && !boss.fighting; k++) await wait(5), heal();
      boss.health.setCurrentValue(boss.health.effectiveMax * 0.8);
    }
    await wait(20);
    world.setDynamicProperty(NOTE, JSON.stringify(TOWERS.map((tower, i) => ({ boss: own(tower)[0].entity.id, pair: pairs[i].map(me => me.id) }))));
    await wait(20);
    console.warn("[KAW] NEUSTART");
    await wait(2000);
    return;
  }

  world.setDynamicProperty(NOTE, undefined);
  const [one, two] = TOWERS, [pair, late] = pairs, [fight] = running(one), [lost] = running(two);
  if (!ok(fight && lost, `nach dem Neustart fehlt ein Kampf (${JSON.stringify(fights().map(f => f.lair))})`)) return;
  // Das erste Paar steht wieder, wo es stand (ein echter Spieler von selbst; ein Probenspieler bekommt eine neue Kennung und wird hingestellt)
  const sphere = world.getDimension(OWN + fight.world);
  await withArea(sphere, fight.center, 32, async () => {
    pair.forEach((me, i) => me.teleport({ x: fight.center.x + (i ? -7.5 : 8.5), y: fight.center.y + 1, z: fight.center.z + 4.5 }, { dimension: sphere }));
    await wait(20);
    saved[0].pair.forEach((old, i) => rename(fight, old, pair[i].id));
    await wait(20);
  });
  let seen = await look(one, 200);
  const [foe] = own(one);
  equal([seen.most, seen.bosses, both(one, pair), foe?.entity.id === saved[0].boss, bossIn(fight) === foe], [1, 1, true, true, true], `${one.element}: nach dem Neustart (Kämpfe, Magier, beide drüben, derselbe, er gehört zum Kampf)`);
  await win(one, pair);
  ok(pair.every(me => me.dimension.id === dimension.id), `${one.element}: nach dem Sieg nicht daheim (${pair.map(me => me.dimension.id)})`);
  await withArea(dimension, home(one), 24, async () => {
    place(one, pair, 4, 3);
    seen = await look(one, 240);
    equal([seen.most, seen.bosses, sitting(one).length], [0, 0, 0], `${one.element}: zwölf Sekunden nach dem Sieg (Kämpfe, Magier drüben, im Saal)`);
  });

  // Das zweite Paar bleibt eine Minute fort (vorgespult): Er hat gewonnen und sitzt wieder da
  if (running(two).includes(lost)) lost.empty = 1190;
  seen = await look(two, 400, () => !running(two).length);
  ok(seen.done, `${two.element}: Der verlassene Kampf endet nicht`);
  await wait(200);
  await withArea(dimension, home(two), 24, async () => {
    place(two, late, 13, 0);
    await wait(100);
    equal([sitting(two).length, own(two).length, running(two).length], [1, 1, 0], `${two.element}: Er sitzt wieder in seinem Turm (im Saal, Magier überhaupt, Kämpfe)`);
    if (await begin(two, late, "der neue Kampf")) await win(two, late);
    seen = await look(two, 200);
    equal([seen.most, seen.bosses, sitting(two).length], [0, 0, 0], `${two.element}: nach dem Sieg (Kämpfe, Magier drüben, im Saal)`);
  });
  for (const f of [...fights()]) await endArena(f, false);
}, { seconds: 400 });
