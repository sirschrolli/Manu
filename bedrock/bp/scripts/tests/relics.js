// Probe: jedes Totem in der zweiten Hand und beim Tod, das Zweite Leben, die Äpfel der Macht.
import { ItemStack } from "@minecraft/server";
import { on } from "../core/bus.js";
import { give, level } from "../core/effects.js";
import { stat } from "../core/stats.js";
import { TOTEMS } from "../items/relics.js";
import { probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:";

probe("totems", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const gear = me.getComponent("minecraft:equippable"), life = me.getComponent("minecraft:health");
  let by, deaths = 0;
  on("saved", data => data.player.id === me.id && (by = data.by));
  const { world } = await import("@minecraft/server");
  const watch = world.afterEvents.entityDie.subscribe(e => { if (e.deadEntity.id === me.id) deaths++; });
  const effects = () => me.getEffects().map(e => e.typeId.replace("minecraft:", ""));
  const NEEDS = { ember: "fire_resistance", frost: "resistance", storm: "haste", stone: "absorption", grove: "regeneration", tide: "water_breathing", shadow: "invisibility", void: "slow_falling", creator: "absorption" };
  for (const [name, kind] of Object.entries(TOTEMS)) {
    // in der zweiten Hand
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    gear.setEquipment("Offhand", new ItemStack(`${MOD}totem_${name}`));
    await wait(24);
    for (const [key, value] of Object.entries(kind.stats ?? {})) ok(Math.abs(stat(me, key) - value) < 1e-6, `${name}: ${key} ${stat(me, key)} statt ${value}`);
    // (Nachtsicht nur, wo es dunkel ist, siehe core/dark.js: am hellen Tag bliche sie den Himmel aus)
    const sight = kind.aura === "night_vision", hour = world.getTimeOfDay();
    for (const [time, seen] of sight ? [[6000, false], [18000, true], [6000, false]] : []) {
      world.setTimeOfDay(time);
      await wait(60);
      ok(!!me.getEffect("night_vision") === seen, `${name}: ${seen ? "nachts keine Nachtsicht" : "Nachtsicht am hellen Tag"}`);
    }
    if (sight) world.setTimeOfDay(hour);
    else if (kind.aura) ok(me.getEffect(kind.aura), `${name}: ${kind.aura} in der zweiten Hand`);
    ok(me.hasTag("kaw_dim_52") === !!kind.unseen, `${name}: ${kind.unseen ? "Feinde bemerken ihn zu früh" : "verbirgt, was es nicht soll"}`);
    // ein Feind daneben, dann der tödliche Treffer
    const foe = dimension.spawnEntity("minecraft:husk", { x: at.x + 3.5, y: at.y, z: at.z + 0.5 });
    foe.addEffect("slowness", 400, { amplifier: 5, showParticles: false });
    await wait(4);
    const before = foe.getComponent("minecraft:health").currentValue;
    by = undefined;
    me.applyDamage(200, { cause: "entityAttack", damagingEntity: foe });
    await wait(3);
    equal(by, name, `${name}: hält den Tod auf`);
    const wanted = kind.health < 0 ? life.effectiveMax : Math.min(life.effectiveMax, kind.health);
    ok(Math.abs(life.currentValue - wanted) <= 2.1, `${name}: ${life.currentValue} Leben statt ${wanted}`);
    ok(effects().includes(NEEDS[name]), `${name}: ${NEEDS[name]} (${effects()})`);
    const left = gear.getEquipment("Offhand");
    if (kind.charges) {
      equal(left?.getComponent("minecraft:durability").damage, 1, `${name}: kehrt mit einer Ladung weniger zurück`);
      ok(JSON.stringify(left?.getRawLore() ?? []).match(/totem\.kingdomsatwar\.charges/) && /"2".*"3"/.test(JSON.stringify(left.getRawLore())), `${name}: 2 von 3 Ladungen stehen daran (${JSON.stringify(left?.getRawLore())})`);
    }
    else ok(!left, `${name}: verbraucht`);
    if (!["grove", "void", "shadow"].includes(name)) ok(!foe.isValid || foe.getComponent("minecraft:health").currentValue < before, `${name}: die Nova trifft (${foe.isValid ? foe.getComponent("minecraft:health").currentValue : 0}/${before})`);
    if (name === "shadow") ok(foe.getEffect("weakness"), "shadow: Feinde erlahmen");
    if (foe.isValid) foe.remove();
    gear.setEquipment("Offhand");
    await wait(24);
    me.runCommand("effect @s clear");
    life.resetToMaxValue();
    await wait(4);
  }
  // auch in der rechten Hand, und das des Schöpfers genau dreimal
  me.selectedSlotIndex = 0;
  gear.setEquipment("Mainhand", new ItemStack(`${MOD}totem_creator`));
  for (let i = 0; i < 3; i++) {
    by = undefined;
    me.applyDamage(500, { cause: "fall" });
    await wait(14);
    equal(by, "creator", `Schöpfer, ${i + 1}. Mal`);
  }
  ok(!gear.getEquipment("Mainhand"), "nach dem dritten Mal zerfällt es");
  // aus dem Nichts rettet nur das Totem der Leere
  life.resetToMaxValue();
  gear.setEquipment("Offhand", new ItemStack(`${MOD}totem_void`));
  me.teleport({ x: at.x + 2.5, y: at.y, z: at.z + 2.5 });
  await wait(24);
  by = undefined;
  me.teleport({ x: at.x + 2.5, y: -90, z: at.z + 2.5 });
  for (let i = 0; i < 40 && !by; i++) await wait(3);
  await wait(4);
  equal(by, "void", "aus dem Nichts gerettet");
  ok(Math.hypot(me.location.x - at.x - 2.5, me.location.y - at.y, me.location.z - at.z - 2.5) < 3, `wieder auf festem Boden (${JSON.stringify(me.location)})`);
  // das Zweite Leben: einmal, mit allen Herzen
  await wait(14);
  me.runCommand("effect @s clear");
  gear.setEquipment("Offhand");
  give(me, "second_life", 12000, 0);
  me.addEffect("poison", 600);
  by = undefined;
  me.applyDamage(300, { cause: "entityAttack" });
  await wait(4);
  equal([by, level(me, "second_life"), !!me.getEffect("poison")], ["second_life", 0, false], "Zweites Leben: gerettet, verbraucht, kein Gift mehr");
  ok(life.currentValue >= life.effectiveMax - 0.1, `mit allen Herzen (${life.currentValue})`);
  equal(deaths, 0, "kein einziges Mal gestorben");
  world.afterEvents.entityDie.unsubscribe(watch);
  // und ohne alles stirbt er wie jeder andere
  me.runCommand("effect @s clear");
  await wait(12);
  me.applyDamage(300, { cause: "entityAttack" });
  await wait(6);
  ok(life.currentValue <= 0, "ohne Totem ist er tot");
  await act("respawn");
}, { seconds: 90 });

probe("power apples", async ({ ok, player, wait }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container;
  me.selectedSlotIndex = 0;
  const NEEDS = { dragon_apple: ["regeneration", "absorption", "resistance", "strength", "fire_resistance"], star_apple: ["speed", "haste", "jump_boost", "night_vision"],
    shadow_apple: ["invisibility", "strength", "night_vision"], immortal_apple: ["absorption", "health_boost", "resistance", "speed"] };
  for (const [id, wanted] of Object.entries(NEEDS)) {
    me.runCommand("effect @s clear");
    bag.setItem(0, new ItemStack(MOD + id, 1));
    await wait(3);
    await act("use", 0);
    await wait(40);
    const have = me.getEffects().map(e => e.typeId.replace("minecraft:", ""));
    ok(wanted.every(w => have.includes(w)), `${id}: ${wanted.filter(w => !have.includes(w))} fehlt (hat ${have})`);
    ok(!bag.getItem(0), `${id}: aufgegessen`);
    if (id === "immortal_apple") ok(level(me, "second_life") === 1, "das Zweite Leben");
  }
}, { seconds: 40 });
