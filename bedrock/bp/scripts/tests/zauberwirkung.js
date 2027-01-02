// Wirkt jede der neunzehn Verzauberungen der Mod? Jede einmal ohne und einmal in der höchsten Stufe: an echten Hieben, Schüssen, Sprüngen, Stürzen und Stößen gemessen.
import { ItemStack, world } from "@minecraft/server";
import { enchant, MAGIC } from "../craft/enchant.js";
import { refit } from "../craft/gear.js";
import { magicOf } from "../craft/pieces.js";
import { quit, session } from "../craft/play.js";
import { impale } from "../dungeon/traps.js";
import { castOf, next, reelIn } from "../fishing/cast.js";
import { find } from "../fishing/kinds.js";
import { life, luck, round } from "./lib/fight.js";
import { probe } from "./lib/probe.js";

const SWORD = "minecraft:iron_sword";
/** Ein Stück mit dieser Verzauberung in der höchsten Stufe – ohne Kennung ein blankes. */
const made = (base, id) => (id ? enchant(new ItemStack(base), id, MAGIC[id].max) : new ItemStack(base));

probe("zauber_waffen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container;
  world.gameRules.naturalRegeneration = false;
  me.addEffect("resistance", 99999, { amplifier: 4, showParticles: false });
  /** Jemand, der stehen bleibt. (Manchmal tauscht die Mod ein Ungeheuer gleich nach dem Erscheinen aus: Dann kommt das nächste.) */
  const foe = async (type, tries = 6) => {
    const e = dimension.spawnEntity(type, { x: at.x + 0.5, y: at.y, z: at.z + 4 });
    e.setDynamicProperty("kaw:style", JSON.stringify({ temper: null, move: null, tempo: 1 }));
    await wait(8);
    if (!e.isValid && tries) {
      for (const other of dimension.getEntities({ location: at, maxDistance: 30, excludeTypes: ["minecraft:player"] })) other.remove();
      return foe(type, tries - 1);
    }
    e.getComponent("minecraft:movement")?.setCurrentValue(0);
    return e;
  };
  /** Ein Hieb mit dieser Waffe: Wie viel Leben kostet er? `after`: so lange wird danach noch gezählt; `chance`: so fällt der Zufall in dem Augenblick (0: alles trifft ein). */
  const hit = async (weapon, target, after = 3, chance = undefined) => {
    bag.setItem(0, weapon);
    me.selectedSlotIndex = 0;
    // (jedes Mal wieder an seinen Platz: Vierzehn Hiebe stießen das Kamel sonst über den Rand der Platte)
    const x = at.x + 0.5, y = at.y, z = at.z + 4, health = target.getComponent("minecraft:health");
    target.teleport({ x, y, z });
    me.teleport({ x, y, z: z - 2.3 }, { facingLocation: { x, y: y + 0.8, z } });
    health.setCurrentValue(health.effectiveMax);
    await wait(14);
    const before = health.currentValue, strike = async () => {
      await act("attack", target.id);
      await wait(1);
    };
    await (chance === undefined ? strike() : luck(chance, strike));      // (nur so kurz: Sonst träfe in der ganzen Welt alles ein, was nur manchmal geschieht)
    await wait(after);
    return round(before - life(target));
  };
  const tell = (id, ...values) => console.warn(`[KAW] WIRKUNG ${id}: ${values.join(" -> ")}`);
  try {
    // Drachentöter an einem Lindwurm, und an jemandem, der kein Drache ist
    const worm = await foe("kingdomsatwar:lindworm"), wormed = [await hit(made(SWORD), worm), await hit(made(SWORD, "dragonslayer"), worm)];
    tell("dragonslayer", ...wormed);
    ok(wormed[0] > 0 && wormed[1] - wormed[0] > 4, `Drachentöter III am Lindwurm: ${wormed.join(" -> ")}`);
    worm.remove();
    const camel = await foe("minecraft:camel"), bare = await hit(made(SWORD), camel);
    equal(await hit(made(SWORD, "dragonslayer"), camel), bare, "… am Kamel nichts");
    // Wächterbann: Wächter der Dungeons tragen eine Marke
    const ward = await hit(made(SWORD, "guardian_bane"), camel);
    camel.addTag("kaw_dungeon_boss");
    const warded = await hit(made(SWORD, "guardian_bane"), camel);
    camel.removeTag("kaw_dungeon_boss");
    tell("guardian_bane", bare, warded);
    ok(ward === bare && Math.abs(warded - bare - 7.5) < 0.6, `Wächterbann III: ${bare} -> ${warded} (Java: +7,5)`);
    // Frosthauch und Gift
    await hit(made(SWORD, "frostbite"), camel);
    const cold = camel.getEffect("slowness");
    tell("frostbite", `Langsamkeit ${cold?.amplifier + 1}, ${cold?.duration} Ticks`);
    ok(cold?.amplifier === 1 && cold.duration > 40 && cold.duration <= 90, `Frosthauch II: Langsamkeit ${cold?.amplifier}, ${cold?.duration}`);
    camel.removeEffect("slowness");
    await hit(made(SWORD, "venom"), camel);
    const sick = camel.getEffect("poison");
    tell("venom", `Gift ${sick?.duration} Ticks`);
    ok(sick?.duration > 40 && sick.duration <= 90, `Gift II: ${sick?.duration}`);
    camel.removeEffect("poison");
    // Lebensraub
    const own = me.getComponent("minecraft:health"), healed = async weapon => {
      own.setCurrentValue(10);
      await hit(weapon, camel);
      return round(own.currentValue);
    };
    const thirst = [await healed(made(SWORD)), await healed(made(SWORD, "lifesteal"))];
    tell("lifesteal", ...thirst);
    equal(thirst, [10, 11.5], "Lebensraub III heilt anderthalb");
    // Donnerschlag und Spiegelschlag, wenn der Zufall will
    const flash = [await hit(made(SWORD), camel, 3, 0), await hit(made(SWORD, "thunderstrike"), camel, 3, 0), await hit(made(SWORD, "thunderstrike"), camel, 3, 0.99)];
    tell("thunderstrike", ...flash);
    ok(Math.abs(flash[1] - flash[0] - 4) < 0.6 && Math.abs(flash[2] - bare) < 0.6, `Donnerschlag II: ${flash.join(" / ")} (Java: +4)`);
    const image = [await hit(made(SWORD), camel, 18, 0), await hit(made(SWORD, "mirror_strike"), camel, 18, 0)];
    tell("mirror_strike", ...image);
    ok(Math.abs(image[1] / image[0] - 1.5) < 0.15, `Spiegelschlag III: ${image.join(" -> ")} (Java: die Hälfte dazu)`);
    camel.remove();
    // Rüstungsbrecher an einem Gepanzerten
    const husk = await foe("minecraft:husk");
    for (const [slot, item] of [["head", "diamond_helmet"], ["chest", "diamond_chestplate"], ["legs", "diamond_leggings"], ["feet", "diamond_boots"]]) husk.runCommand(`replaceitem entity @s slot.armor.${slot} 0 ${item}`);
    await wait(4);
    const cut = [await hit(made("minecraft:diamond_axe"), husk), await hit(made("minecraft:diamond_axe", "armor_breaker"), husk)];
    for (const slot of ["head", "chest", "legs", "feet"]) husk.runCommand(`replaceitem entity @s slot.armor.${slot} 0 air`);
    await wait(4);
    const nude = [await hit(made("minecraft:diamond_axe"), husk), await hit(made("minecraft:diamond_axe", "armor_breaker"), husk)];
    tell("armor_breaker", ...cut, "ohne Rüstung", ...nude);
    ok(cut[0] < nude[0] / 2 && Math.abs(cut[1] - cut[0] - 0.36 * nude[0]) < 0.7, `Rüstungsbrecher III an Diamantrüstung: ${cut.join(" -> ")}, ohne Rüstung ${nude.join(" -> ")} (Java: ein gutes Drittel des Hiebs mehr)`);
    ok(Math.abs(nude[1] - nude[0]) < 0.7, "… ohne Rüstung nichts");
    husk.remove();
    // Pfeilhagel
    const shots = [];
    for (const id of [undefined, "volley"]) {
      bag.clearAll();
      bag.setItem(0, made("minecraft:bow", id));
      bag.setItem(1, new ItemStack("minecraft:arrow", 16));
      await wait(20);                                                  // (gleich nach dem Hieb von eben spannt er den Bogen nicht)
      await act("lookAt", { x: at.x - 10, y: at.y + 14, z: at.z - 10 });
      await act("use", 0);
      await wait(26);
      await act("stopUse");
      await wait(3);
      shots.push(dimension.getEntities({ type: "minecraft:arrow" }).length);
      await wait(20);
      dimension.getEntities({ type: "minecraft:arrow" }).forEach(e => e.remove());
    }
    tell("volley", ...shots);
    equal(shots, [1, 3], "Pfeilhagel: drei Pfeile statt einem");
  } finally {
    world.gameRules.naturalRegeneration = true;
  }
}, { seconds: 90 });

probe("zauber_ruestung", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container, body = me.getComponent("minecraft:equippable"), health = me.getComponent("minecraft:health");
  const home = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, tell = (id, ...values) => console.warn(`[KAW] WIRKUNG ${id}: ${values.join(" -> ")}`);
  const wear = async (slot, stack) => {
    body.setEquipment(slot, stack);
    refit(me);                                                         // was ein Script anlegt, meldet das Spiel nicht
    await wait(8);
  };
  /** Dasselbe einmal in einem blanken Stück und einmal in einem verzauberten; danach ist der Platz wieder leer. */
  const both = async (slot, base, id, measure) => {
    const found = [];
    for (const magic of [undefined, id]) {
      await wear(slot, made(base, magic));
      found.push(await measure());
    }
    await wear(slot, undefined);
    tell(id, ...found);
    return found;
  };
  world.gameRules.naturalRegeneration = false;
  try {
    // Drachenschuppe: was von Drachen kommt
    const worm = dimension.spawnEntity("kingdomsatwar:lindworm", { x: at.x + 13, y: at.y, z: at.z + 13 }), cow = dimension.spawnEntity("minecraft:cow", { x: at.x - 13, y: at.y, z: at.z + 13 });
    for (const e of [worm, cow]) e.addEffect("slowness", 9999, { amplifier: 9, showParticles: false });
    const struck = by => async () => {
      health.setCurrentValue(20);
      await wait(12);
      me.applyDamage(8, { cause: "entityAttack", damagingEntity: by });
      await wait(2);
      const lost = round(20 - health.currentValue);
      me.teleport(home);
      return lost;
    };
    const scaled = await both("Chest", "minecraft:iron_chestplate", "dragonscale", struck(worm)), other = await both("Chest", "minecraft:iron_chestplate", "dragonscale", struck(cow));
    ok(Math.abs(scaled[1] / scaled[0] - 0.6) < 0.08 && Math.abs(other[1] - other[0]) < 0.2, `Drachenschuppe IV: vom Lindwurm ${scaled.join(" -> ")} (Java: 40 % weniger), von einer Kuh ${other.join(" -> ")}`);
    worm.remove();
    cow.remove();
    health.setCurrentValue(20);
    // Tempo
    const pace = () => Math.round(me.getComponent("minecraft:movement").currentValue * 1e4) / 1e3;
    equal(await both("Feet", "minecraft:iron_boots", "windstride", pace), [1, 1.12], "Windschritt II: zwölf Hundertstel schneller");
    equal(await both("Feet", "minecraft:iron_boots", "weight_curse", pace), [1, 0.95], "Fluch der Schwere: fünf Hundertstel langsamer");
    // Fester Stand: derselbe Stoß
    const pushed = async () => {
      me.teleport(home);
      me.addEffect("resistance", 60, { amplifier: 3, showParticles: false });
      const by = dimension.spawnEntity("minecraft:cow", { x: home.x, y: home.y, z: home.z + 2.7 });
      await wait(15);
      const from = me.location;
      me.applyDamage(4, { cause: "entityAttack", damagingEntity: by });
      await wait(14);
      by.remove();
      return Math.round(Math.hypot(me.location.x - from.x, me.location.z - from.z) * 100) / 100;
    };
    const stood = await both("Chest", "minecraft:iron_chestplate", "steadfast", pushed);
    ok(stood[0] > 1.5 && Math.abs(stood[1] / stood[0] - 0.5) < 0.15, `Standfest III: ${stood.join(" -> ")} Blöcke zurückgestoßen (Java: 45 % weniger)`);
    // Lebenskraft: Herzen gibt das Spiel nur paarweise; was dazwischen liegt, rechnet core/stats.js als milderen Schaden – es zählt, wie viel er aushält
    const lasts = async () => {
      me.removeEffect("resistance");
      health.setCurrentValue(health.effectiveMax);
      await wait(12);
      const before = health.currentValue;
      me.applyDamage(10, { cause: "magic" });
      await wait(2);
      return Math.round(health.effectiveMax * 10 / (before - health.currentValue));
    };
    equal(await both("Chest", "minecraft:iron_chestplate", "vitality", lasts), [20, 26], "Lebenskraft III: hält drei Herzen mehr aus");
    // Eulenauge: nur im Dunkeln
    const sees = async () => (await wait(45), !!me.getEffect("night_vision"));
    world.setTimeOfDay(18000);
    await wait(30);
    const night = await both("Head", "minecraft:iron_helmet", "owl_eye", sees);
    world.setTimeOfDay(6000);
    await wait(30);
    equal([night, await both("Head", "minecraft:iron_helmet", "owl_eye", sees)], [[false, true], [false, false]], "Eulenauge: Nachtsicht in der Nacht, am Tag nicht");
    // Sprungkraft: höher hinauf, und tiefer hinab ohne Schaden
    const leap = async () => {
      me.teleport(home);
      await wait(45);                                                  // (Sprungkraft gibt core/stats.js alle zwei Sekunden neu)
      let top = 0;
      await act("jump");
      for (let i = 0; i < 16; i++) {
        top = Math.max(top, me.location.y - at.y);
        await wait(1);
      }
      return Math.round(top * 100) / 100;
    };
    const high = await both("Feet", "minecraft:iron_boots", "leaping", leap);
    ok(high[0] > 1.1 && high[0] < 1.4 && high[1] > high[0] + 0.4, `Sprungkraft II: ${high.join(" -> ")} Blöcke hoch`);
    const fall = async () => {
      health.setCurrentValue(20);
      me.teleport({ ...home, y: at.y + 7 });
      await wait(40);
      return round(20 - health.currentValue);
    };
    const deep = await both("Feet", "minecraft:iron_boots", "leaping", fall);
    ok(deep[0] >= 3 && deep[1] <= deep[0] - 2, `… und ein Sturz aus sieben Blöcken: ${deep.join(" -> ")}`);
    // Fallengespür: Stacheln
    const spiked = async () => {
      health.setCurrentValue(20);
      me.removeEffect("slowness");
      await wait(24);
      impale(me);
      await wait(2);
      return [20 - health.currentValue, !!me.getEffect("slowness")];
    };
    const spikes = await both("Feet", "minecraft:iron_boots", "trap_sense", spiked);
    ok(spikes[0][0] > 2.5 && Math.abs(spikes[1][0] / spikes[0][0] - 0.5) < 0.06 && spikes[0][1] && !spikes[1][1], `Fallengespür II: halber Schaden, und Stacheln halten nicht fest: ${JSON.stringify(spikes)}`);
  } finally {
    world.gameRules.naturalRegeneration = true;
    world.setTimeOfDay(1000);
  }

  // Drillmeister: Die Zone ist größer
  dimension.runCommand("fill 3 117 -5 13 119 5 stone");
  dimension.runCommand("fill 4 118 -4 12 119 4 water");
  dimension.runCommand("fill 3 116 -5 13 116 5 stone");
  me.teleport(home);
  const zone = async id => {
    bag.clearAll();
    bag.setItem(0, made("minecraft:fishing_rod", id));
    me.selectedSlotIndex = 0;
    await wait(8);
    await act("lookAt", { x: 7, y: 120.4, z: 0.5 });
    await act("use", 0);
    for (let i = 0; i < 40 && (castOf(me)?.state ?? "fly") === "fly"; i++) await wait(2);
    if (!castOf(me)) return 0;
    castOf(me).left = 2;
    for (let i = 0; i < 60 && castOf(me)?.state !== "bite"; i++) await wait(2);
    next.species = find("river_perch");
    await act("use", 0);
    await wait(4);
    const size = session(me)?.game.state?.().size ?? 0;
    quit(me);
    await wait(4);
    if (castOf(me)) reelIn(castOf(me), true);
    await wait(10);
    return Math.round(size * 1000) / 1000;
  };
  const zones = [await zone(undefined), await zone("angler")];
  tell("angler", ...zones);
  ok(zones[0] > 0.15 && Math.abs(zones[1] / zones[0] - 1.3) < 0.12, `Drillmeister III: Fangzone ${zones.join(" -> ")} (Java: drei Zehntel größer)`);

  // Grabesruhe: bleibt beim Tod bei ihm, das andere nicht
  bag.clearAll();
  await wait(4);
  world.gameRules.keepInventory = false;
  bag.setItem(3, made("minecraft:diamond_sword", "grave_rest"));
  bag.setItem(4, new ItemStack("minecraft:diamond_axe"));
  await wait(4);
  me.kill();
  await wait(10);
  if (life(me) <= 0) await act("respawn");
  for (let i = 0; i < 60 && life(me) <= 0; i++) await wait(2);
  await wait(20);
  const kept = bag.getItem(3), names = Array.from({ length: bag.size }, (_, i) => bag.getItem(i)?.typeId).filter(id => /diamond/.test(id));
  tell("grave_rest", names.join(" "));
  equal([names, magicOf(kept)], [["minecraft:diamond_sword"], { grave_rest: 1 }], "Grabesruhe: Das Schwert bleibt bei ihm, die Axt nicht");
}, { seconds: 150 });
