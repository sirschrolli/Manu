// Probe: Reittiere – zähmen, satteln, beladen, reiten (Weg gemessen), Ansturm des Mammuts, Flug und Sturzflug des Greifen, Tauchen mit der Schildkröte.
import { ItemStack } from "@minecraft/server";
import { hasPose } from "../core/body.js";
import { on } from "../core/bus.js";
import { alive, health } from "../core/combat.js";
import { probe } from "./lib/probe.js";
import { companionsOf, ownerId } from "../companions/bond.js";
import { pretend, press } from "../companions/inputs.js";
import { FOLLOW, petOf, tame } from "../companions/pets.js";
import { mountOf, ridingOn } from "../companions/ride.js";
import { harness } from "../companions/beasts/horse.js";
import { stampede } from "../companions/beasts/mammoth.js";

const say = (...x) => console.warn("[KAW] Reiten:", ...x.map(v => (typeof v === "string" ? v : JSON.stringify(v, (k, n) => (typeof n === "number" ? Math.round(n * 100) / 100 : n)))));
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const feats = [], news = [];
on("feat", ({ id }) => feats.push(id));
on("rode", ({ id }) => news.push(id));

probe("Reittiere", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container;
  const hold = (id, n = 1) => {
    me.selectedSlotIndex = 0;
    bag.setItem(0, id ? new ItemStack(id, n) : undefined);
  };
  const until = async (test, ticks, step = 5) => {
    for (let i = 0; i < ticks; i += step) {
      if (test()) return true;
      await wait(step);
    }
    return !!test();
  };
  const tap = async beast => {
    await act("lookAtEntity", beast.id);
    await act("interactEntity", beast.id);
    await wait(5);
  };
  // ---- Am Boden
  for (const [id, hp, packs, seats] of [["minecraft:donkey", [15, 30], true, 1], ["minecraft:mule", [15, 30], true, 1], ["kingdomsatwar:primeval_elk", [40, 56], true, 1], ["kingdomsatwar:mammoth", [64, 76], true, 2]]) {
    const name = id.split(":")[1];
    me.teleport({ x: 0.5, y: at.y, z: -14.5 }, { rotation: { x: 0, y: 0 } });
    const beast = dimension.spawnEntity(id, { x: 0.5, y: at.y, z: -11.5 }, { initialRotation: 0 });
    beast.triggerEvent("minecraft:ageable_grow_up");
    await wait(3);
    const life = health(beast).effectiveMax;
    ok(life >= hp[0] && life <= hp[1], `${name}: Leben ${life}`);
    const taming = beast.getComponent("minecraft:tamemount");
    if (!ok(!!taming, `${name}: lässt sich nicht durch Aufsitzen zähmen`)) {
      beast.remove();
      continue;
    }
    // wild: aufsitzen geht, lenken nicht
    hold();
    await tap(beast);
    ok(ridingOn(me)?.id === beast.id, `${name}: wild kann man nicht aufsitzen`);
    // (wer oben sitzt, muss es sich siebenmal verdienen, zaehmen.js: Hier wird es ihm geschenkt)
    beast.getComponent("minecraft:rideable").ejectRiders();
    await wait(3);
    taming.tameToPlayer(true, me);
    await wait(6);                                                         // (das Buch der Gefährten trägt es drei Ticks später ein)
    ok(beast.hasComponent("minecraft:is_tamed") && ownerId(beast) === me.id && companionsOf(me).some(([key]) => key === beast.id), `${name}: zahm, aber niemandes Gefährte`);
    beast.teleport({ x: 0.5, y: at.y, z: -11.5 }, { rotation: { x: 0, y: 0 } });
    me.teleport({ x: 0.5, y: at.y, z: -14.5 });
    hold("minecraft:saddle");
    await tap(beast);
    ok(beast.hasComponent("minecraft:is_saddled") && !bag.getItem(0), `${name}: Sattel sitzt nicht (${bag.getItem(0)?.typeId})`);
    if (packs) {
      hold("minecraft:chest");
      await tap(beast);
      ok(beast.hasComponent("minecraft:is_chested") && beast.getComponent("minecraft:inventory").container.size >= 16, `${name}: keine Packtaschen`);
      beast.getComponent("minecraft:inventory").container.setItem(1, new ItemStack("minecraft:oak_planks", 64));
    }
    equal(beast.getComponent("minecraft:rideable").seatCount, seats, `${name}: Plätze`);
    hold();
    beast.teleport({ x: 0.5, y: at.y, z: -11.5 }, { rotation: { x: 0, y: 0 } });
    me.teleport({ x: 0.5, y: at.y, z: -14.5 }, { rotation: { x: 0, y: 0 } });
    await wait(2);
    await tap(beast);
    if (ok(ridingOn(me)?.id === beast.id, `${name}: gesattelt kann man nicht aufsitzen`)) {
      const start = { ...beast.location };
      me.setRotation({ x: 0, y: 0 });
      await act("walk", 0, 1, 1);
      await wait(30);
      const way = flat(start, beast.location);
      await act("stop");
      say(name, `${way.toFixed(1)} Blöcke in 32 Ticks, Leben ${life.toFixed(0)}, Sitz`, { y: me.location.y - beast.location.y, z: me.location.z - beast.location.z });
      ok(way > 4, `${name}: trägt mich nur ${way.toFixed(1)} Blöcke weit`);
      ok(news.includes(id), `${name}: Aufsitzen nicht angesagt`);
    }
    if (name === "mammoth") {
      const foes = [-1.5, 0.5, 2.5].map(x => dimension.spawnEntity("minecraft:zombie", { x, y: at.y, z: beast.location.z + 5 }));
      for (const f of foes) f.addEffect("slowness", 200, { amplifier: 6 });
      await wait(12);                                                        // (die Härte der Welt macht sie erst zäher)
      for (const f of foes) for (const slot of ["head", "chest", "legs", "feet"]) f.runCommand(`replaceitem entity @s slot.armor.${slot} 0 air`);      // (mancher trägt eine Rüstung)
      beast.teleport({ x: 0.5, y: at.y, z: beast.location.z }, { rotation: { x: 0, y: 0 } });      // (beim Reiten kam es ein Stück zur Seite)
      await wait(1);
      const front = beast.location.z + 5;
      foes.forEach((f, i) => f.teleport({ x: -0.9 + i * 1.4, y: at.y, z: front }));
      const lives = foes.map(f => health(f).currentValue);
      stampede(beast, me, true);
      const place = () => foes.map(f => (f.isValid ? `${f.location.x.toFixed(1)},${(f.location.z - front).toFixed(1)}` : "–"));
      const stood = place();
      ok(hasPose(beast, "charge") && await until(() => foes.every((f, i) => !alive(f) || health(f).currentValue <= lives[i] - 7 && Math.hypot(f.location.x - (-0.9 + i * 1.4), f.location.z - front) > 0.4), 44, 2),
        `Mammut: trampelt nicht nieder (${foes.map(f => (alive(f) ? health(f).currentValue : 0))} von ${lives}; sie standen ${stood.join(" ")}, jetzt ${place().join(" ")}, Mammut ${beast.location.x.toFixed(1)},${(beast.location.z - front).toFixed(1)} Richtung ${beast.getRotation().y.toFixed(0)})`);
      ok(feats.includes("adventure/mammoth_stampede"), "Mammut: Fortschritt fehlt");
      for (const f of foes) if (f.isValid) f.remove();
    }
    beast.getComponent("minecraft:rideable").ejectRiders();
    await wait(2);
    beast.remove();
    await wait(1);
    for (const e of dimension.getEntities({ location: at, maxDistance: 30, type: "minecraft:item" })) e.remove();
  }
  // ---- Pferd im Stahlharnisch; das Schlachtross eines gefallenen Lanzenreiters
  me.teleport({ x: 0.5, y: at.y, z: -14.5 }, { rotation: { x: 0, y: 0 } });
  const horse = dimension.spawnEntity("minecraft:horse", { x: 0.5, y: at.y, z: -12 });
  horse.triggerEvent("minecraft:ageable_grow_up");
  await wait(3);
  horse.getComponent("minecraft:tamemount").tameToPlayer(true, me);
  await wait(4);
  hold("kingdomsatwar:steel_barding");
  ok(harness(horse, me) && !bag.getItem(0) && horse.getComponent("minecraft:inventory").container.getItem(1)?.typeId === "kingdomsatwar:steel_barding", "Pferd: der Harnisch sitzt nicht");
  hold("kingdomsatwar:mithril_barding");
  ok(harness(horse, me) && bag.getItem(0)?.typeId === "kingdomsatwar:steel_barding", "Pferd: der alte Harnisch kommt nicht zurück");
  const bare = health(horse).currentValue;
  horse.applyDamage(8, { cause: "entityAttack", damagingEntity: me });
  await wait(1);
  ok(bare - health(horse).currentValue < 5.5, `Pferd: Mithril hält nur ${8 - bare + health(horse).currentValue} von 8 ab`);
  horse.remove();
  hold();
  const steed = dimension.spawnEntity("kingdomsatwar:warhorse", { x: 0.5, y: at.y, z: -12 }, { initialRotation: 0 });
  steed.triggerEvent("kaw:saddle");
  steed.triggerEvent("kaw:free");
  await wait(3);
  steed.getComponent("minecraft:rideable").addRider(me);
  await wait(3);
  const gate = { ...steed.location };
  me.setRotation({ x: 0, y: 0 });
  await act("walk", 0, 1, 1);
  await wait(30);
  ok(flat(gate, steed.location) > 9, `Schlachtross: trägt seinen Herrn nur ${flat(gate, steed.location).toFixed(1)} Blöcke weit`);
  await act("stop");
  steed.getComponent("minecraft:rideable").ejectRiders();
  await wait(2);
  steed.remove();
  // ---- Die Herde hilft
  me.teleport({ x: 14.5, y: at.y, z: 14.5 });
  const herd = [-4, 4].map(x => dimension.spawnEntity("kingdomsatwar:mammoth", { x, y: at.y, z: -6 }));
  for (const m of herd) m.triggerEvent("minecraft:ageable_grow_up");
  const wolf = dimension.spawnEntity("minecraft:husk", { x: 0, y: at.y, z: 2 });
  await wait(12);
  herd[0].applyDamage(1, { cause: "entityAttack", damagingEntity: wolf });
  const tough = health(wolf).currentValue;
  ok(await until(() => !alive(wolf) || health(wolf).currentValue <= tough - 14, 160), "Mammut: die Herde wehrt sich nicht (zwei Treffer)");
  for (const e of [...herd, wolf]) if (e.isValid) e.remove();
  // ---- Greif: Sattel, abheben, fliegen, im Sturzflug zuschlagen, landen
  me.teleport({ x: 0.5, y: at.y, z: -14.5 }, { rotation: { x: 0, y: 0 } });
  const griffin = dimension.spawnEntity("kingdomsatwar:griffin", { x: 0.5, y: at.y, z: -12 }, { initialRotation: 0 });
  griffin.triggerEvent("minecraft:ageable_grow_up");
  await wait(2);
  tame(petOf(griffin), me, FOLLOW);
  await wait(3);
  hold("minecraft:saddle");
  await tap(griffin);
  ok(griffin.hasComponent("minecraft:is_saddled") && !bag.getItem(0), "Greif: Sattel sitzt nicht");
  hold();
  await wait(3);
  await tap(griffin);
  if (ok(ridingOn(me)?.id === griffin.id && !!mountOf(griffin), "Greif: aufsitzen")) {
    me.setRotation({ x: 0, y: 0 });
    await act("walk", 0, 1, 1);
    await wait(4);
    pretend(me, { jump: true });
    await wait(3);
    ok(mountOf(griffin).air && hasPose(griffin, "fly"), "Greif: hebt nicht ab");
    pretend(me, { forward: 1 });
    const start = { ...griffin.location };
    let top = 0;
    for (let i = 0; i < 70; i++) {
      me.setRotation({ x: i < 45 ? -55 : 0, y: 0 });
      await wait(1);
      top = Math.max(top, Math.hypot(...Object.values(griffin.getVelocity())));
    }
    say("Greif flog", flat(start, griffin.location), "Blöcke in 70 Ticks, Höhe", griffin.location.y - start.y, "schnellster Tick", top);
    ok(flat(start, griffin.location) > 25 && griffin.location.y - start.y > 14, "Greif: fliegt nicht");
    // Sturzflug auf einen Zombie
    await act("stop");
    const prey = dimension.spawnEntity("minecraft:zombie", { x: 0.5, y: at.y, z: 6.5 });
    prey.addEffect("fire_resistance", 900);
    prey.addEffect("slowness", 900, { amplifier: 6 });
    griffin.teleport({ x: 0.5, y: at.y + 19, z: -6 }, { rotation: { x: 0, y: 0 } });
    await wait(12);
    const whole = health(prey).currentValue;
    await act("walk", 0, 1, 1);
    for (let i = 0; i < 60 && alive(prey) && health(prey).currentValue >= whole; i++) {
      const a = griffin.location, b = prey.location;                        // immer auf ihn zu
      me.setRotation({ x: Math.atan2(a.y - b.y - 0.6, Math.max(0.3, b.z - a.z)) * 180 / Math.PI, y: 0 });
      await wait(1);
    }
    ok(!alive(prey) || health(prey).currentValue < whole - 5, `Greif: der Sturzflug trifft nicht (${alive(prey) ? health(prey).currentValue : 0}, ${JSON.stringify(griffin.location)})`);
    ok(feats.includes("adventure/griffin_dive"), "Greif: Fortschritt fehlt");
    if (prey.isValid) prey.remove();
    await act("stop");
    griffin.teleport({ x: 0.5, y: at.y + 7, z: 0.5 });
    pretend(me, { sneak: true });
    ok(await until(() => !mountOf(griffin)?.air, 120, 2), "Greif: landet nicht");
    pretend(me);
    griffin.getComponent("minecraft:rideable").ejectRiders();
    await wait(4);
    ok(!hasPose(griffin, "ridden") && health(me).currentValue === 20, `Greif: Absteigen (${health(me).currentValue})`);
  }
  griffin.remove();
  // ---- Riesenschildkröte: ein Becken, zwei Blöcke tiefer als die Platte
  dimension.runCommand(`fill -6 ${at.y} -14 6 ${at.y + 7} 14 glass hollow`);
  dimension.runCommand(`fill -5 ${at.y + 1} -13 5 ${at.y + 6} 13 water`);
  const turtle = dimension.spawnEntity("kingdomsatwar:giant_turtle", { x: 0.5, y: at.y + 3, z: -9 }, { initialRotation: 0 });
  turtle.triggerEvent("minecraft:ageable_grow_up");
  await wait(2);
  tame(petOf(turtle), me, FOLLOW);
  turtle.triggerEvent("kaw:saddle_on");
  await wait(4);
  equal(turtle.getComponent("minecraft:rideable")?.seatCount, 2, "Schildkröte: Plätze");
  me.teleport({ x: 0.5, y: at.y + 3, z: -9 });
  turtle.getComponent("minecraft:rideable")?.addRider(me);
  await wait(8);
  ok(ridingOn(me)?.id === turtle.id && !!me.getEffect("water_breathing"), "Schildkröte: aufsitzen und atmen");
  me.setRotation({ x: 0, y: 0 });
  await act("walk", 0, 1, 1);
  const from = { ...turtle.location };
  let swam = 0, fast = 0;
  for (let i = 0; i < 60 && turtle.location.z < 9; i++) {
    me.setRotation({ x: 0, y: 0 });
    await wait(1);
    fast = Math.max(fast, Math.hypot(...Object.values(turtle.getVelocity())));
    swam = flat(from, turtle.location);
  }
  say("Schildkröte schwamm", swam, "Blöcke, schnellster Tick", fast, "Höhe", turtle.location.y - from.y);
  ok(swam > 8, `Schildkröte: schwimmt nur ${swam.toFixed(1)} Blöcke weit`);
  await act("stop");
  turtle.getComponent("minecraft:rideable").ejectRiders();
  await wait(6);
  turtle.applyDamage(4, { cause: "entityAttack", damagingEntity: me });
  await wait(12);
  ok(hasPose(turtle, "hiding"), "Schildkröte: versteckt sich nicht");
  const shell = health(turtle).currentValue;
  turtle.applyDamage(10, { cause: "entityAttack", damagingEntity: me });
  await wait(2);
  ok(Math.abs(shell - health(turtle).currentValue - 10 * 0.3) < 1.2, `Schildkröte: Panzer hält ${shell - health(turtle).currentValue} von 10 durch`);
  turtle.remove();
  dimension.runCommand(`fill -6 ${at.y} -14 6 ${at.y + 7} 14 air`);
  press(me, "jump");
}, { seconds: 90 });
