import { ItemStack, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { burns, life, round, stage } from "./lib/fight.js";
import { onDamage } from "../core/damage.js";
const say = (...parts) => console.warn(`[KAW] MESSUNG ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
let log = false;
onDamage("test9", 299, h => log && say("Schaden", h.target.typeId, round(h.amount), h.cause, h.attacker?.typeId, h.projectile?.typeId, h.scripted));
probe("gear_speere", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  world.setTimeOfDay(6000);
  const strike = async (target, rest = 24) => {
    await s.face(target);
    await wait(rest);
    const before = life(target);
    await act("attack", target.id);
    await wait(2);
    return round(before - life(target));
  };
  // Glutspeer: brennend ein Drittel härter
  let cow = await s.dummy(3);
  await s.hold("glut_spear");
  const cold = await strike(cow);
  ok(burns(cow) > 40, "Glutspeer setzt in Brand");
  await s.reset();
  cow = await s.dummy(3);
  cow.addEffect("fire_resistance", 999);
  await s.hold("glut_spear");
  me.setOnFire(10, true);
  const hot = await strike(cow, 14);
  say("Glutspeer kalt", cold, "brennend", hot);
  ok(hot > cold * 1.2, `Glutspeer brennend: ${hot} statt ${cold} mal 4/3`);
  await s.reset();
  // Sternenlanze: nachts unter dem Himmel, jeder dritte Treffer ruft einen Stern
  world.setTimeOfDay(18000);
  cow = await s.dummy(3);
  await s.hold("star_lance");
  const lance = [];
  for (let i = 0; i < 3; i++) lance.push(await strike(cow));
  let before = life(cow);
  await wait(14);
  say("Sternenlanze", lance, "Stern", round(before - life(cow)));
  ok(before - life(cow) >= 5, `Sternschnuppe: ${round(before - life(cow))}`);
  world.setTimeOfDay(6000);
  await s.reset();
  // Weltenspeer: vier Welten, dann ein Brocken
  cow = await s.dummy(3);
  await s.hold("world_spear");
  const worlds = [];
  for (let i = 0; i < 4; i++) {
    worlds.push([await strike(cow), burns(cow), cow.getEffects().map(e => e.typeId.slice(10)).filter(e => !/slowness|health/.test(e))]);
    cow.extinguishFire(false);
  }
  before = life(cow);
  log = true;
  await wait(18);
  log = false;
  say("Weltenspeer", worlds, "Brocken", round(before - life(cow)));
  ok(before - life(cow) >= 4, `Weltbrocken: ${round(before - life(cow))}`);
  await s.reset();
  // Gezeitenspeer im Regen
  dimension.setWeather("Rain", 600);
  await wait(30);
  cow = await s.dummy(3);
  await s.hold("tide_spear");
  say("Gezeitenspeer im Regen", await strike(cow));
  dimension.setWeather("Clear", 6000);
  await s.reset();

  // Bögen
  const shoot = async (name, ticks, sneak = false) => {
    const target = await s.dummy(10);
    await s.hold(name);
    s.bag.setItem(1, new ItemStack("minecraft:arrow", 32));
    await s.face(target);
    if (sneak) await act("sneak", true);
    const had = life(target);
    log = true;
    await act("use", 0);
    await wait(ticks);
    await act("stopUse");
    if (/crossbow/.test(name)) {
      await wait(4);
      await act("use", 0);
      await wait(2);
      await act("stopUse");
    }
    await wait(12);
    log = false;
    say(name, "Schaden", round(had - life(target)), "brennt", burns(target), target.getEffects().map(e => `${e.typeId.slice(10)}${e.amplifier}`), "Rest", s.cooldown(name));
    return target;
  };
  let target = await shoot("star_bow", 24);
  ok(life(target) < 105, "Sternenbogen trifft");
  await s.reset();
  target = await shoot("star_bow", 24, true);
  ok(s.cooldown("star_bow") > 100, `Netzpfeil: Rest ${s.cooldown("star_bow")}`);
  await s.reset();
  target = await shoot("rime_bow", 24);
  ok(!!target.getEffect("slowness"), "Reifbogen kühlt");
  await s.reset();
  target = await shoot("meteor_crossbow", 45);
  ok(burns(target) > 20, "Meteorarmbrust brennt");
  await s.reset();

  // Sturmdreizack: werfen, Böe, kommt zurück
  target = await s.dummy(8);
  before = life(target);
  await s.hold("storm_trident");
  await s.face(target);
  log = true;
  await act("use", 0);
  await wait(14);
  await act("stopUse");
  await wait(2);
  const away = s.bag.getItem(0)?.typeId;
  await wait(50);
  log = false;
  say("Dreizack", "Schaden", round(before - life(target)), "in der Luft:", away ?? "leer", "zurück:", s.bag.getItem(0)?.typeId, "Abnutzung", s.damageOf());
  ok(before - life(target) >= 8 && !away && s.bag.getItem(0)?.typeId === "kingdomsatwar:storm_trident", "Sturmdreizack kehrt zurück");
  await s.reset();
  // Frostspeer werfen und stechen
  target = await s.dummy(8);
  before = life(target);
  await s.hold("frost_spear");
  await s.face(target);
  await act("use", 0);
  await wait(22);
  await act("stopUse");
  await wait(14);
  say("Frostspeer geworfen", round(before - life(target)), target.getEffects().map(e => `${e.typeId.slice(10)}${e.amplifier}`), "Hand", s.bag.getItem(0)?.typeId ?? "leer");
  ok(before > life(target), "Frostspeer trifft");
  await s.reset();
}, { seconds: 240 });
