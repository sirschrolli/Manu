// Zähmen ist schwerer, wie in Java 1.1 (dort: Fix11WesenGameTests): im Mittel dreimal so viele Versuche (wo es schon selten war, zweimal), nie mehr als das Doppelte des Mittels, und jeder zählt.
// Unsere Tiere und die von Minecraft; Pferde und ihresgleichen erst beim siebten Mal, wenn sie ihren Reiter hinnehmen wollen.
import { GameMode, ItemStack, system, world } from "@minecraft/server";
import { giveBone, treat, warms } from "../companions/beasts/vanilla.js";
import { companionsOf, isTame, ownerId } from "../companions/bond.js";
import { offer, petOf } from "../companions/pets.js";
import { RIDES, attempts, mean, share } from "../companions/taming.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:", GAME = "minecraft:";
const round = n => Math.round(n * 100) / 100;
const tamed = pet => pet.hasComponent("minecraft:is_tamed");
const hold = (me, id, n = 64) => me.getComponent("minecraft:equippable").setEquipment("Mainhand", id ? new ItemStack(id, n) : undefined);
const held = me => me.getComponent("minecraft:equippable").getEquipment("Mainhand")?.amount ?? 0;

probe("zaehmen_zahlen", async ({ ok, equal }) => {
  for (const odds of [3, 4, 5, 6, 10]) {
    const middle = mean(odds), rounds = 20000;
    equal(middle, (odds <= 4 ? 3 : 2) * odds, `Mittel bei 1 zu ${odds}`);
    let sum = 0, most = 0;
    for (let i = 0; i < rounds; i++) {
      let attempt = 1;
      while (Math.random() >= share(attempt, odds)) attempt++;
      sum += attempt;
      most = Math.max(most, attempt);
    }
    ok(Math.abs(sum / rounds - middle) < middle * 0.12, `bei 1 zu ${odds} im Mittel ${round(sum / rounds)} Versuche statt ${middle}`);
    ok(most <= 2 * middle, `bei 1 zu ${odds} einmal ${most} Versuche, höchstens ${2 * middle} dürften es sein`);
  }
});

probe("zaehmen_futter", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), spot = { x: at.x + 0.5, y: at.y, z: at.z + 5.5 }, told = [];
  me.isSneaking = true;                                                      // (die Scheuen nehmen nur etwas von dem, der sich duckt)
  // --- Unsere Tiere: Futter, bis 1.0 einer von so vielen
  const ours = { raven: ["minecraft:gold_nugget", 5], owl: ["minecraft:rabbit", 5], griffin: ["minecraft:rabbit", 6], bloodhound: ["minecraft:beef", 4], truffle_pig: ["minecraft:brown_mushroom", 3],
    "minecraft:fox": ["minecraft:chicken", 5], snow_leopard: ["minecraft:mutton", 3], ember_salamander: ["minecraft:magma_cream", 3], mushroomling: ["minecraft:red_mushroom", 3], mimic: ["minecraft:gold_ingot", 3],
    giant_turtle: ["minecraft:seagrass", 5], carrier_pigeon: ["minecraft:wheat_seeds", 3] };
  for (const [name, [food, odds]] of Object.entries(ours)) {
    const counts = [];
    let kept;
    for (let n = 0; n < 4; n++) {
      const pet = dimension.spawnEntity(name.includes(":") ? name : OWN + name, spot);
      pet.triggerEvent("minecraft:ageable_grow_up");
      await wait(2);
      let tries = 0;
      for (; tries < 60 && !isTame(pet); tries++) {
        hold(me, food);
        offer(petOf(pet), me, { typeId: food });
        if (held(me) !== 63) {
          ok(false, `${name}: nimmt „${food}“ nicht (${held(me)})`);
          break;
        }
        if (tries === 2 && !isTame(pet)) kept = attempts(pet);
      }
      counts.push(tries);
      if (n === 0) ok(isTame(pet) && ownerId(pet) === me.id && companionsOf(me).some(([id]) => id === pet.id), `${name}: gehört ihm nicht`);
      pet.remove();
    }
    ok(kept === undefined || kept === 3, `${name}: merkt sich ${kept} statt 3 Versuche`);
    ok(Math.max(...counts) <= 2 * mean(odds), `${name}: nach ${counts} Bissen, höchstens ${2 * mean(odds)} dürften es sein`);
    told.push(`${name} ${counts.join("/")}`);
  }
  // --- Minecrafts Tiere, die sonst selbst würfeln; der Wolf zählt zehn bis zwanzig Knochen
  for (const [name, food, most] of [["cat", "cod", 18], ["parrot", "wheat_seeds", 40], ["nautilus", "pufferfish", 18]]) {
    const counts = [];
    for (let n = 0; n < 6; n++) {
      const pet = dimension.spawnEntity(GAME + name, spot);
      if (name === "nautilus") pet.triggerEvent("minecraft:spawn_wild_adult");
      await wait(2);
      if (pet.hasComponent("minecraft:is_baby") && name === "nautilus") {
        pet.remove();
        continue;
      }
      let tries = 0;
      for (; tries < 60 && !tamed(pet); tries++) {
        hold(me, GAME + food);
        treat(pet, me, { typeId: GAME + food });
        if (!ok(held(me) === 63, `${name}: nimmt „${food}“ nicht`)) break;
        if (tries === 0 && !tamed(pet)) equal(attempts(pet), 1, `${name}: merkt sich den ersten Versuch`);
        await wait(1);
      }
      counts.push(tries);
      ok(tamed(pet) && ownerId(pet) === me.id, `${name}: gehört ihm nicht (nach ${tries})`);
      pet.remove();
    }
    ok(counts.length && Math.max(...counts) <= most, `${name}: nach ${counts} Bissen, höchstens ${most} dürften es sein`);
    told.push(`${name} ${counts.join("/")}`);
  }
  const bones = [];
  for (let n = 0; n < 4; n++) {
    const wolf = dimension.spawnEntity("minecraft:wolf", spot);
    wolf.triggerEvent("minecraft:ageable_grow_up");
    await wait(2);
    let tries = 0;
    for (; tries < 30 && !tamed(wolf); tries++) {
      hold(me, "minecraft:bone");
      giveBone(wolf, me);
      await wait(1);
    }
    bones.push(tries);
    wolf.remove();
  }
  ok(bones.every(n => n >= 10 && n <= 20), `Wolf: nach ${bones} Knochen, zehn bis zwanzig sollten es sein`);
  told.push(`Wolf ${bones.join("/")}`);
  console.warn(`[KAW] ZAEHMEN Bissen: ${told.join(" · ")}`);

  // --- Im Kreativmodus gilt die alte Aussicht, und nichts wird gemerkt
  me.setGameMode(GameMode.Creative);
  const small = dimension.spawnEntity("kingdomsatwar:mushroomling", spot);
  await wait(3);
  for (let i = 0; i < 6 && !isTame(small); i++) offer(petOf(small), me, { typeId: "minecraft:red_mushroom" });
  equal(attempts(small), 0, "Im Kreativmodus zählt es mit");
  small.remove();
  hold(me);
}, { seconds: 90 });

// Was das Spiel tut, wenn man ihm das Zureiten verbietet (nur zum Nachlesen im Protokoll; der Reiter ist im Kreativmodus, damit unsere Regel schweigt)
probe("zaehmen_ritt_roh", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative" }), horse = dimension.spawnEntity("minecraft:horse", { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }), log = [];
  horse.triggerEvent("minecraft:ageable_grow_up");
  await wait(3);
  const born = system.currentTick, seat = () => horse.getComponent("minecraft:rideable");
  let asked = 0, rides = 0, threw = 0, sat = false;
  const forbid = world.beforeEvents.entityTamed.subscribe(event => {
    if (event.entity.id !== horse.id) return;
    asked++;
    const tick = system.currentTick, on = seat()?.getRiders().length;
    if (asked < 4) event.cancel = true;
    system.run(() => log.push(`${tick - born}: gefragt (oben ${on}), gleich danach oben ${seat()?.getRiders().length}, zahm ${tamed(horse)}`));
  });
  for (let i = 0; i < 1500 && !tamed(horse) && horse.isValid; i++) {
    const on = !!seat()?.getRiders().length;
    if (sat && !on) threw++;
    if (!on) {
      if (horse.location.y < at.y - 2 || Math.hypot(horse.location.x - at.x, horse.location.z - at.z) > 11) horse.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
      if (seat()?.addRider(me)) rides++;
    }
    sat = true;
    await wait(1);
  }
  world.beforeEvents.entityTamed.unsubscribe(forbid);
  console.warn(`[KAW] ZAEHMEN roh: ${rides} Ritte, ${threw} Mal abgeworfen, ${asked} Mal gefragt, zahm ${tamed(horse)}, gehört ihm ${ownerId(horse) === me.id} | ${log.join(" | ")}`);
  ok(asked >= 1, "Das Spiel fragt nicht, bevor es ein Pferd zahm macht");
  horse.remove();
}, { seconds: 100 });

// Vier Reiter, vier Tiere: Erst beim siebten Mal gehört es einem
probe("zaehmen_ritte", async ({ ok, equal, player, dimension, at, wait }) => {
  const told = [], asked = new Map();
  const count = world.beforeEvents.entityTamed.subscribe(({ entity, cancel }) => void asked.set(entity.id, [...(asked.get(entity.id) ?? []), cancel]));
  await Promise.all([["minecraft:horse", -8, -8], ["minecraft:llama", 8, -8], ["minecraft:donkey", -8, 8], ["kingdomsatwar:mammoth", 8, 8]].map(async ([id, dx, dz], n) => {
    await wait(n * 12);
    const { me } = await player(), home = { x: at.x + dx + 0.5, y: at.y, z: at.z + dz + 0.5 }, mount = dimension.spawnEntity(id, home), name = id.split(":")[1];
    mount.triggerEvent("minecraft:ageable_grow_up");
    await wait(3);
    let rides = 0, most = 0;
    for (let i = 0; i < 3000 && mount.isValid && !tamed(mount); i++) {
      const seat = mount.getComponent("minecraft:rideable");
      if (!seat?.getRiders().length) {
        if (mount.location.y < at.y - 2 || Math.hypot(mount.location.x - home.x, mount.location.z - home.z) > 6) mount.teleport(home);
        if (seat?.addRider(me)) rides++;
      }
      most = Math.max(most, attempts(mount));
      await wait(1);
    }
    await wait(5);
    const list = asked.get(mount.id) ?? [];
    ok(tamed(mount) && ownerId(mount) === me.id && companionsOf(me).some(([key]) => key === mount.id), `${name}: nach ${rides} Ritten nicht zahm (Vertrauen ${attempts(mount)}, gefragt ${list.length})`);
    equal([list.length, list.filter(cancel => cancel).length, most, attempts(mount)], [RIDES, RIDES - 1, RIDES - 1, 0], `${name}: gefragt, verboten, gemerkt, danach vergessen`);
    told.push(`${name} ${rides}`);
    if (mount.isValid) mount.remove();
  }));
  world.beforeEvents.entityTamed.unsubscribe(count);
  console.warn(`[KAW] ZAEHMEN Ritte: ${told.join(" · ")}`);
}, { seconds: 175 });

probe("zaehmen_katzen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  // --- Die Wildkatze: Das Spiel würfelt je Fisch, wir zählen bis drei
  const cat = dimension.spawnEntity("kingdomsatwar:wildcat", { x: at.x + 0.5, y: at.y, z: at.z + 2.5 });
  cat.triggerEvent("minecraft:ageable_grow_up");
  cat.addEffect("slowness", 4000, { amplifier: 20, showParticles: false });
  await wait(3);
  let fish = 0, accepts = 0, trusted = 0;
  const heard = world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => {
    if (entity.id !== cat.id) return;
    if (eventId === "kaw:accepts") accepts++;
    if (eventId === "kaw:trust") trusted++;
  });
  for (; fish < 70 && !trusted; fish++) {
    hold(me, "minecraft:cod", 60);
    cat.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 2.5 });
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { facingLocation: cat.location });
    await act("lookAtEntity", cat.id);
    await act("interactEntity", cat.id);
    await wait(3);
  }
  world.afterEvents.dataDrivenEntityTrigger.unsubscribe(heard);
  console.warn(`[KAW] ZAEHMEN Wildkatze: ${fish} Fische, ${accepts} Mal gemocht, vertraut ${trusted}`);
  equal([accepts, trusted], [3, 1], "Wildkatze: Vertrauen beim dritten Mal");
  cat.remove();
  // --- Der Ozelot des Spiels
  const ocelot = dimension.spawnEntity("minecraft:ocelot", { x: at.x + 0.5, y: at.y, z: at.z + 3.5 });
  await wait(3);
  const steps = [];
  for (let i = 0; i < 3; i++) warms(ocelot, me), steps.push(attempts(ocelot));
  equal([steps, ocelot.getDynamicProperty("kaw:trusts")], [[1, 2, 0], true], "Ozelot: Vertrauen beim dritten Mal");
  ocelot.remove();
}, { seconds: 60 });
