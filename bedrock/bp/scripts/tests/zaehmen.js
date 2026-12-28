// Zähmen ist schwerer, wie in Java 1.1 (dort: Fix11WesenGameTests): im Mittel dreimal so viele Versuche (wo es schon selten war, zweimal), nie mehr als das Doppelte des Mittels, und jeder zählt.
// Unsere Tiere und die von Minecraft; Pferde und ihresgleichen erst beim siebten Mal, wenn sie ihren Reiter hinnehmen wollen.
import { GameMode, ItemStack, system, world } from "@minecraft/server";
import { giveBone, lure, treat, trusting } from "../companions/beasts/vanilla.js";
import { companionsOf, isTame, ownerId } from "../companions/bond.js";
import { offer, petOf } from "../companions/pets.js";
import { RIDES, attempts, graze, judge, mean, share, temperOf } from "../companions/taming.js";
import { health } from "../core/combat.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:", GAME = "minecraft:";
const round = n => Math.round(n * 100) / 100;
const average = list => round(list.reduce((sum, n) => sum + n, 0) / list.length);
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
        await wait(1);
        if (tries === 0 && !tamed(pet)) equal(attempts(pet), 1, `${name}: merkt sich den ersten Versuch`);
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

  // --- Ozelot und Wildkatze: Jeder dritte Fisch bringt sie näher, beim dritten Mal trauen sie ihm
  for (const id of ["kingdomsatwar:wildcat", "minecraft:ocelot"]) {
    const cat = dimension.spawnEntity(id, spot), steps = [];
    await wait(3);
    if (id === "kingdomsatwar:wildcat") {
      cat.triggerEvent("kaw:recall");
      await wait(2);
      ok(!trusting(cat), "Eine scheue Wildkatze gilt als zutraulich");
    }
    let fish = 0;
    for (; fish < 80 && !trusting(cat); fish++) {
      hold(me, "minecraft:cod");
      lure(cat, me);
      if (attempts(cat) !== (steps.at(-1) ?? 0)) steps.push(attempts(cat));
      await wait(1);
    }
    equal([trusting(cat), steps], [true, [1, 2, 0]], `${id}: Vertrauen beim dritten Mal (${fish} Fische)`);
    if (id === "kingdomsatwar:wildcat") {
      // (eine aus der Zeit, als es noch nicht gezählt wurde: Sie vertraute schon, nur steht es nirgends)
      cat.setProperty("kingdomsatwar:trusts", false);
      cat.triggerEvent("kaw:recall");
      await wait(2);
      ok(trusting(cat), "Wer schon vertraute, muss von vorn anfangen");
    }
    told.push(`${id.split(":")[1]} ${fish}`);
    cat.remove();
  }
  console.warn(`[KAW] ZAEHMEN Bissen: ${told.join(" · ")}`);

  // --- Im Kreativmodus gilt die alte Aussicht, und nichts wird gemerkt
  me.setGameMode(GameMode.Creative);
  const small = dimension.spawnEntity("kingdomsatwar:mushroomling", spot);
  await wait(3);
  for (let i = 0; i < 6 && !isTame(small); i++) offer(petOf(small), me, { typeId: "minecraft:red_mushroom" });
  equal(attempts(small), 0, "Im Kreativmodus zählt es mit");
  small.remove();
  hold(me);
}, { seconds: 100 });

// Darauf bauen wir: Das Spiel würfelt nie, bevor jemand sechzig Ticks oben sitzt – so lange entscheiden wir (der Reiter ist im Kreativmodus, damit unsere Regel schweigt)
probe("zaehmen_ritt_roh", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative" }), home = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, spans = [], first = [];
  for (let n = 0; n < 5; n++) {
    const horse = dimension.spawnEntity("minecraft:horse", home), seat = () => horse.getComponent("minecraft:rideable");
    horse.triggerEvent("minecraft:ageable_grow_up");
    await wait(3);
    let asked, start = system.currentTick, rides = 1;
    const listen = world.beforeEvents.entityTamed.subscribe(({ entity }) => entity.id === horse.id && (asked = system.currentTick));
    seat().addRider(me);
    for (let i = 0; i < 400 && !tamed(horse); i++) {
      await wait(1);
      if (asked === undefined && !seat()?.getRiders().length) {              // abgeworfen
        spans.push(system.currentTick - start);
        horse.teleport(home);
        if (seat()?.addRider(me)) start = system.currentTick, rides++;
      }
    }
    world.beforeEvents.entityTamed.unsubscribe(listen);
    if (asked !== undefined) spans.push(asked - start);
    first.push(rides);
    horse.remove();
    await wait(2);
  }
  console.warn(`[KAW] ZAEHMEN roh: Ritte bis zahm ${first.join("/")}, entschieden nach ${spans.join("/")} Ticks`);
  ok(spans.length && Math.min(...spans) >= 55, `Das Spiel entscheidet schon nach ${Math.min(...spans)} Ticks: Es käme uns zuvor`);
}, { seconds: 120 });

probe("zaehmen_gemuet", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), spot = { x: at.x + 0.5, y: at.y, z: at.z + 5.5 }, told = [];
  // --- Ritt für Ritt gerechnet, ohne zu warten: im Mittel 17 beim Pferd (Lama 11, Mammut 21), nie unter sieben
  for (const [id, wanted] of [["minecraft:horse", 17], ["minecraft:llama", 11], ["kingdomsatwar:mammoth", 21]]) {
    const counts = [];
    for (let n = 0; n < 12; n++) {
      const mount = dimension.spawnEntity(id, spot);
      mount.triggerEvent("minecraft:ageable_grow_up");
      await wait(2);
      let rides = 0, own = false;
      while (!own && rides < 60) own = judge(mount, me), rides++;
      await wait(2);
      counts.push(rides);
      if (n === 0) ok(tamed(mount) && ownerId(mount) === me.id && !attempts(mount) && !temperOf(mount), `${id}: gehört ihm nicht, oder es zählt weiter`);
      mount.remove();
    }
    ok(Math.min(...counts) >= RIDES && Math.abs(average(counts) - wanted) < wanted * 0.3, `${id}: ${counts} Ritte, im Mittel ${average(counts)} statt ${wanted}`);
    told.push(`${id.split(":")[1]} ${average(counts)} (${Math.min(...counts)} bis ${Math.max(...counts)})`);
  }
  // --- Futter hebt das Gemüt, bis es nicht höher geht, und heilt
  const llama = dimension.spawnEntity("minecraft:llama", spot);
  llama.triggerEvent("minecraft:ageable_grow_up");
  await wait(2);
  const life = health(llama);
  life.setCurrentValue(life.effectiveMax);
  const steps = [];
  for (let i = 0; i < 7; i++) {
    hold(me, "minecraft:hay_block");
    steps.push(graze(llama, me, { typeId: "minecraft:hay_block" }) ? temperOf(llama) : -held(me));
  }
  equal(steps, [6, 12, 18, 24, 30, -64, -64], "Lama und Heuballen: Gemüt nach jedem");
  life.setCurrentValue(5);
  ok(graze(llama, me, { typeId: "minecraft:hay_block" }) && Math.round(life.currentValue) === 15, `Ein Heuballen heilt das Lama nicht um zehn (${life.currentValue})`);
  ok(!graze(llama, me, { typeId: "minecraft:bone" }), "Ein Lama frisst Knochen");
  llama.remove();
  hold(me);
  console.warn(`[KAW] ZAEHMEN Ritte gerechnet: ${told.join(" · ")}`);
}, { seconds: 60 });

// Vier Reiter, vier Tiere, wirklich geritten: Sie werfen ab, und erst beim siebten Mal gehört eines einem
probe("zaehmen_ritte", async ({ ok, equal, player, dimension, at, wait }) => {
  const told = [], asked = new Map();
  const count = world.beforeEvents.entityTamed.subscribe(({ entity, cancel }) => void asked.set(entity.id, [...(asked.get(entity.id) ?? []), cancel]));
  await Promise.all([["minecraft:horse", -8, -8], ["minecraft:llama", 8, -8], ["minecraft:donkey", -8, 8], ["kingdomsatwar:mammoth", 8, 8]].map(async ([id, dx, dz], n) => {
    await wait(n * 12);
    const { me } = await player(), home = { x: at.x + dx + 0.5, y: at.y, z: at.z + dz + 0.5 }, mount = dimension.spawnEntity(id, home), name = id.split(":")[1];
    mount.triggerEvent("minecraft:ageable_grow_up");
    await wait(3);
    let rides = 0, most = 0, on = 0, longest = 0;
    for (let i = 0; i < 3200 && mount.isValid && !tamed(mount); i++) {
      const seat = mount.getComponent("minecraft:rideable");
      if (!seat?.getRiders().length) {
        on = 0;
        if (mount.location.y < at.y - 2 || Math.hypot(mount.location.x - home.x, mount.location.z - home.z) > 6) mount.teleport(home);
        if (seat?.addRider(me)) rides++;
      } else longest = Math.max(longest, ++on);
      most = Math.max(most, attempts(mount));
      await wait(1);
    }
    const rode = !!mount.getComponent("minecraft:rideable")?.getRiders().some(one => one.id === me.id);
    await wait(5);
    ok(tamed(mount) && ownerId(mount) === me.id && companionsOf(me).some(([key]) => key === mount.id), `${name}: nach ${rides} Ritten nicht zahm (Vertrauen ${attempts(mount)}, Gemüt ${temperOf(mount)}, gefragt ${asked.get(mount.id)})`);
    ok(rides >= RIDES && most === RIDES - 1 && longest < 60, `${name}: ${rides} Ritte, höchstes Vertrauen ${most}, der längste Ritt ${longest} Ticks`);
    ok(rode, `${name}: Beim letzten Mal wirft es ihn trotzdem ab`);
    told.push(`${name} ${rides} (gefragt ${(asked.get(mount.id) ?? []).join(",") || "nie"})`);
    if (mount.isValid) mount.remove();
  }));
  world.beforeEvents.entityTamed.unsubscribe(count);
  console.warn(`[KAW] ZAEHMEN Ritte: ${told.join(" · ")}`);
}, { seconds: 185 });
