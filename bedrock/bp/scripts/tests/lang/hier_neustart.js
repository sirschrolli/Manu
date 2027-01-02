// Der Server hält an, während an vier Plätzen gekämpft wurde und am fünften der Drache gerade stirbt (hält den Server einmal an: „NEUSTART“; allein laufen lassen). Danach kommen dieselben
// beiden zurück: An jedem Platz steht genau der eine, mit dem Leben, das ihm blieb, und der Sterbende stirbt zu Ende – mit Sieg und Beute für beide (tests/lib/hier.js).
import { Entity, world } from "@minecraft/server";
import { allBosses, victories, withArea } from "../../boss/core/index.js";
import { AWAY, PLACES, Y } from "../lib/hier.js";
import { stage, steel } from "../lib/boss.js";
import { probe } from "../lib/probe.js";

const NOTE = "kaw_probe:hier", OWN = "kingdomsatwar:", NAMES = ["feuer", "stein", "siegel", "kokon", "natur"];
// Ein Probenspieler bekommt nach jedem Start eine neue Kennung, ein echter behält seine: Wo an einem Wesen die alte steht, liest das Addon hier die neue
const heirs = new Map(), stored = Entity.prototype.getDynamicProperty;
Entity.prototype.getDynamicProperty = function (key) {
  const value = stored.call(this, key);
  return typeof value === "string" ? [...heirs].reduce((text, [old, id]) => text.split(old).join(id), value) : value;
};

probe("hier_neustart", async ({ ok, equal, player, dimension, wait }) => {
  const saved = JSON.parse(world.getDynamicProperty(NOTE) ?? "null"), pair = [(await player({ name: "Anna" })).me, (await player({ name: "Bert" })).me], bodies = pair.map(steel);
  const heal = () => bodies.forEach(body => body.heal()), away = () => pair.forEach(me => me.teleport(AWAY));
  const at = i => ({ x: 9000.5 + 300 * i, y: Y, z: -3599.5 }), ctx = i => ({ dimension, x: 9000 + 300 * i, z: -3600, at: at(i), pair });
  const step = i => pair.forEach((me, k) => me.teleport({ x: at(i).x + (k ? -1 : 1) * PLACES[NAMES[i]].step, y: Y, z: at(i).z }));
  const own = name => allBosses().filter(b => b.id === OWN + PLACES[name].boss);
  const until = async (ticks, done) => {
    for (let k = 0; k < ticks && !done(); k += 5) await wait(5), heal();
    return done();
  };
  heal();
  if (!saved) {
    const ids = {};
    for (const [i, name] of NAMES.entries()) {
      const spec = PLACES[name], ground = await stage(dimension, { x: 9000 + 300 * i, y: Y, z: -3600, size: 34 });
      const place = spec.build(ctx(i));
      await wait(80);
      step(i);
      spec.wake?.(pair, place);
      if (!ok(await until(500, () => own(name)[0]?.fighting), `${name}: kämpft nicht`)) return;
      const [boss] = own(name);
      ids[name] = boss.entity.id;
      pair.forEach(me => boss.join(me, true));
      boss.health.setCurrentValue(boss.health.effectiveMax * 0.7);
      await wait(5);
      ground.drop();                                         // (sonst wäre das Land gleich nach dem Start wieder da, ehe jemand kommt)
      if (name !== "natur") {
        away();
        ok(await until(400, () => !own(name).length), `${name}: wird nicht entladen`);
        continue;
      }
      world.setDynamicProperty(NOTE, JSON.stringify({ ids, pair: pair.map(me => me.id) }));
      Object.assign(boss, { phase: 4, lastStand: true });
      boss.health.setCurrentValue(1);
      boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: pair[0] });
      await wait(3);
      equal(boss.state, "dying", "er stirbt gerade");
      console.warn("[KAW] NEUSTART");
      await wait(2000);
    }
    return;
  }
  world.setDynamicProperty(NOTE, undefined);
  saved.pair.forEach((old, i) => heirs.set(old, pair[i].id));
  for (const [i, name] of NAMES.entries()) {
    const spec = PLACES[name], ID = OWN + spec.boss, { awake = 1, after = 2 } = spec;
    const place = spec.look(ctx(i));
    await withArea(dimension, at(i), 24, async () => {
      step(i);
      await wait(20);
    });
    let most = 0;
    for (let k = 0; k < 80; k++) await wait(1), (most = Math.max(most, own(name).length)), k % 10 || heal();
    const [boss] = own(name), share = boss?.share;
    console.warn(`[KAW] ${name} nach dem Neustart: ${boss?.state}, ${Math.round(share * 100)} %, Kennung ${boss?.entity.id} (vorher ${saved.ids[name]})`);
    if (name !== "natur") {
      equal([most, boss?.entity.id === saved.ids[name], place.state()], [1, true, awake], `${name}: nach dem Neustart (Bosse, derselbe, Zustand)`);
      ok(share > 0.65 && share < 0.95, `${name}: Sein Leben stimmt nicht mehr (${share})`);
      if (!boss) continue;
      ok(await until(200, () => boss.fighting), `${name}: kämpft nicht weiter (${boss.state})`);
      Object.assign(boss, { phase: 4, lastStand: true });
      boss.health.setCurrentValue(1);
      boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: pair[0] });
    }
    await until(500, () => !own(name).length);
    await wait(10);
    equal([own(name).length, place.state(), pair.map(me => victories(me, ID))], [0, after, [1, 1]], `${name}: besiegt (Bosse, Zustand, Siege)`);
    const goods = dimension.getEntities({ type: "minecraft:item", location: at(i), maxDistance: 80 }).length, bag = pair[1].getComponent("minecraft:inventory").container;
    ok(goods > 0 && bag.emptySlotsCount < bag.size, `${name}: Es fehlt Beute (${goods} am Boden, ${bag.size - bag.emptySlotsCount} im Gepäck)`);
    if (name === "natur") {
      const column = Array.from({ length: 12 }, (_, k) => dimension.getBlock({ ...at(i), y: Y - 2 + k })?.typeId);
      ok(column.includes(`${OWN}nature_dragon_egg`), `natur: kein Ei auf dem Nest (${column.slice(0, 5)})`);
    }
    bag.clearAll();
    place.clear();
    away();
    await wait(20);
  }
}, { seconds: 400 });
