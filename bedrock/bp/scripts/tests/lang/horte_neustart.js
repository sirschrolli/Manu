// Der Server hält an, während in zwei Kampfwelten zu zweit gekämpft wird – so ist es auf einem Realm jedes Mal, wenn der Letzte geht (hält den Server einmal an: „NEUSTART“; allein laufen
// lassen). Das erste Paar kommt dort zurück, wo es stand: derselbe Kampf, derselbe Boss, ein Sieg, dann Ruhe. Vom zweiten Paar kommt niemand wieder: Der Kampf ist verloren, und wenn sie
// später doch an den Hort treten, gibt es genau einen neuen Kampf mit einem Boss.
import { world } from "@minecraft/server";
import { allBosses, arenaWorld, bossIn, endArena, fightAt, fightOf, fights, inArena, victories, withArea } from "../../boss/core/index.js";
import { phaseOf, watch } from "../../boss/welten/lairs.js";
import { stage, steel } from "../lib/boss.js";
import { probe } from "../lib/probe.js";
import { rename } from "../lib/wieder.js";

const NOTE = "kaw_probe:horte", OWN = "kingdomsatwar:", Y = 150, Z = -4800;
const LAIRS = [{ name: "stage_hat", boss: "miss_mystik", x: 9600, dy: 0, at: [6, 0], who: ["Anna", "Bert"] }, { name: "error_core", boss: "anni_troll", x: 9900, dy: 1, at: [6, 0], who: ["Cora", "Dora"] }];

probe("horte_neustart", async ({ ok, equal, player, dimension, wait }) => {
  if (!world.structureManager.get("kaw:arena/arcane_sphere_fire_0")) return console.warn("[KAW] PROBE horte_neustart übersprungen: Die Bühnen fehlen im Paket");
  const saved = JSON.parse(world.getDynamicProperty(NOTE) ?? "null"), pairs = [];
  for (const { who } of LAIRS) pairs.push([(await player({ name: who[0] })).me, (await player({ name: who[1] })).me]);
  const bodies = pairs.flat().map(steel), heal = () => bodies.forEach(body => body.heal());
  const spotOf = lair => ({ x: lair.x, y: Y + lair.dy, z: Z }), idOf = lair => `${dimension.id}|${lair.x},${Y + lair.dy},${Z}`, own = lair => allBosses().filter(b => b.id === OWN + lair.boss);
  const running = lair => fights().filter(f => f.lair === idOf(lair)), core = lair => dimension.getBlock(spotOf(lair));
  const step = (lair, pair) => pair.forEach((me, i) => me.teleport({ x: lair.x + 0.5 + (i ? -1 : 1) * lair.at[0], y: Y, z: Z + 0.5 + lair.at[1] }, { dimension }));
  const look = async (lair, ticks, done = () => false) => {
    let most = 0, bosses = 0;
    for (let k = 0; k < ticks && !done(); k += 2) {
      await wait(2);
      most = Math.max(most, running(lair).length);
      bosses = Math.max(bosses, own(lair).length);
      if (k % 10 === 0) heal();
    }
    return { most, bosses, done: !!done() };
  };
  const both = (lair, pair) => pair.every(me => running(lair).some(fight => inArena(me, fight) && fightOf(me) === fight));
  /** Beide treten an den Hort (sein Land ist geladen), bis sie drüben vor dem Boss stehen. */
  const begin = async (lair, pair, text) => {
    step(lair, pair);
    await wait(10);
    watch(core(lair)), watch(core(lair));
    const seen = await look(lair, 900, () => both(lair, pair) && own(lair).some(b => arenaWorld(b.dimension)));
    await wait(60);
    return equal([seen.most, seen.bosses, seen.done, own(lair).length], [1, 1, true, 1], `${lair.name}, ${text} (Kämpfe, Bosse, beide drüben, Bosse danach)`);
  };
  heal();
  if (!saved) {
    const places = [];
    for (const lair of LAIRS) {
      places.push(await stage(dimension, { x: lair.x, y: Y, z: Z, size: 34 }));
      dimension.runCommand(`setblock ${lair.x} ${Y + lair.dy} ${Z} ${OWN}${lair.name}`);
    }
    await wait(40);
    for (const [i, lair] of LAIRS.entries()) if (!await begin(lair, pairs[i], "vor dem Neustart")) return;
    places.forEach(place => place.drop());
    for (const lair of LAIRS) {
      const [boss] = own(lair);
      for (let k = 0; k < 80 && !boss.fighting; k++) await wait(5), heal();
      boss.health.setCurrentValue(boss.health.effectiveMax * 0.7);
    }
    await wait(20);
    world.setDynamicProperty(NOTE, JSON.stringify(LAIRS.map((lair, i) => ({ boss: own(lair)[0].entity.id, pair: pairs[i].map(me => me.id) }))));
    await wait(20);
    console.warn("[KAW] NEUSTART");
    await wait(2000);
    return;
  }

  world.setDynamicProperty(NOTE, undefined);
  const [one, two] = LAIRS, [pair, late] = pairs, fight = fightAt(idOf(one)), lost = fightAt(idOf(two));
  if (!ok(fight && lost, `nach dem Neustart fehlt ein Kampf (${fights().map(f => f.lair)})`)) return;
  // Das erste Paar: Wer dort abgemeldet war, wo gekämpft wurde, steht wieder dort (ein echter Spieler von selbst, ein Probenspieler bekommt eine neue Kennung und wird hingestellt)
  const sphere = world.getDimension(OWN + fight.world);
  await withArea(sphere, fight.center, 32, async () => {
    pair.forEach((me, i) => me.teleport({ x: fight.center.x + (i ? -7.5 : 8.5), y: fight.center.y + 1, z: fight.center.z + 4.5 }, { dimension: sphere }));
    await wait(20);
    saved[0].pair.forEach((old, i) => rename(fight, old, pair[i].id));
    await wait(20);
  });
  let seen = await look(one, 200);
  const [foe] = own(one);
  equal([seen.most, seen.bosses, both(one, pair), foe?.entity.id === saved[0].boss, bossIn(fight) === foe], [1, 1, true, true, true], `${one.name}: nach dem Neustart (Kämpfe, Bosse, beide drüben, derselbe Boss, er gehört zum Kampf)`);
  if (foe) {
    for (let k = 0; k < 60 && !foe.fighting; k++) await wait(5), heal();
    ok(foe.fighting && foe.share > 0.5 && foe.share < 0.95, `${one.name}: Er kämpft nicht weiter (${foe.state}, Leben ${foe.share})`);
    const had = victories(pair[0], OWN + one.boss);
    foe.data.keep = { ...(foe.data.keep ?? {}), v2: 1, crashed: 1, finale: 1 };
    foe.health.setCurrentValue(1);
    foe.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: pair[0] });
    await look(one, 1200, () => !running(one).length);
    await wait(40);
    ok(pair.every(me => me.dimension.id === dimension.id), `${one.name}: nach dem Sieg nicht daheim (${pair.map(me => me.dimension.id)})`);
    equal(victories(pair[0], OWN + one.boss) - had, 1, `${one.name}: Siege`);
    await withArea(dimension, spotOf(one), 24, async () => {
      step(one, pair);
      seen = await look(one, 240);
      equal([seen.most, seen.bosses, phaseOf(core(one))], [0, 0, 2], `${one.name}: zwölf Sekunden nach dem Sieg (Kämpfe, Bosse, Zustand)`);
    });
  }

  // Das zweite Paar bleibt eine Minute fort (vorgespult): verloren, drüben bleibt keiner zurück
  if (running(two).includes(lost)) lost.empty = 1190;
  seen = await look(two, 400, () => !running(two).length);
  ok(seen.done, `${two.name}: Der verlassene Kampf endet nicht`);
  await wait(40);
  const there = world.getDimension(OWN + lost.world);
  await withArea(there, lost.center, 32, async () => {
    await wait(60);
    equal([own(two).length, there.getEntities({ type: OWN + two.boss, location: lost.center, maxDistance: 90 }).length], [0, 0], `${two.name}: am Kampfplatz (Bosse, Wesen)`);
  });
  await withArea(dimension, spotOf(two), 24, async () => {
    pairs[1].forEach((me, i) => me.teleport({ x: two.x + 15.5, y: Y, z: Z + 2 * i }, { dimension }));
    seen = await look(two, 260);
    equal([seen.most, seen.bosses, phaseOf(core(two))], [0, 0, 0], `${two.name}: Der Hort ruht wieder (Kämpfe, Bosse, Zustand)`);
    await begin(two, late, "der neue Kampf");
  });
  for (const f of [...fights()]) await endArena(f, false);
}, { seconds: 400 });
