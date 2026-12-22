// Himmelsereignisse: Blutmond, Finsternis, Meteoriten – vom Kalender bis zum Lohn, auch über ein Neuladen hinweg.
import { world } from "@minecraft/server";
import { on } from "../core/bus.js";
import { marked } from "../core/screen.js";
import { bloodMoonDay, clock, clockAhead, DAY, day, eclipseDay, time } from "../events/clock.js";
import { bloodMoonKills, empower, isBloodMoon, odds, TAG } from "../events/bloodmoon.js";
import { coverage, isEclipse } from "../events/eclipse.js";
import { findSite, isSite, meteorNight, strike } from "../events/meteors.js";
import { launch } from "../events/flight.js";
import { checkNow, once, pretendReload, running } from "../events/frame.js";
import { blockLight, summonAround } from "../events/monsters.js";
import { fogOf, veilOf } from "../events/veil.js";
import { probe } from "./lib/probe.js";

const first = (test, from = 1) => {
  for (let d = from; d < from + 2000; d++) if (test(d)) return d;
  throw new Error("kein solcher Tag");
};
/** Stellt die Uhr und lässt die Ereignisse nachsehen. */
export const jump = async (d, t, wait, ticks = 25) => {
  world.setAbsoluteTime(d * DAY + t);
  await wait(ticks);
};
export const listen = (...names) => {
  const heard = [];
  for (const name of names) on(name, data => heard.push(name === "feat" ? `${data.id}${data.step ? `/${data.step}` : ""}` : `${name}:${data.phase}${data.resumed ? ":resumed" : ""}`));
  return heard;
};
/** Ein Wesen, das auch bleibt (selten verschwindet ein eben erschienenes Monster im nächsten Tick wieder). */
export const fresh = async (dimension, id, at, wait) => {
  for (let i = 0; i < 4; i++) {
    const entity = dimension.spawnEntity(id, at);
    entity.addEffect("slowness", 600, { amplifier: 10, showParticles: false });
    await wait(7);
    if (entity.isValid) return entity;
    console.warn(`[KAW] ${id} ist gleich wieder fort`);
  }
  throw new Error(`${id} bleibt nicht`);
};
/** Er schaut das Wesen an und tippt es an (ohne hinzusehen, trifft ein simulierter Spieler es nicht). */
export const tap = async (act, entity) => {
  await act("lookAtEntity", entity.id);
  await act("interactEntity", entity.id);
};
const life = entity => entity.getComponent("minecraft:health");

probe("Blutmond", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const before = world.getAbsoluteTime();
  const heard = listen("blood_moon", "feat");
  const d = first(bloodMoonDay);
  ok(d >= 8 && d % 8 === 0, `Blutmond an Tag ${d}`);
  await jump(d, 11150, wait);
  ok(!isBloodMoon(), "scheint schon am Nachmittag");
  // (jeder Wiedergänger hat etwas mehr oder weniger Leben als der nächste: darum derselbe vorher und nachher)
  const plain = await fresh(dimension, "minecraft:zombie", { x: at.x + 6.5, y: at.y, z: at.z + 0.5 }, wait), usual = life(plain).effectiveMax;
  empower(plain);
  await wait(3);
  const more = life(plain).effectiveMax;
  ok(Math.abs(more - usual * 1.4) <= 2 && life(plain).currentValue === more, `40 % mehr Leben: ${usual} -> ${life(plain).currentValue}/${more}`);
  plain.remove();
  // ihm selbst soll in dieser Nacht nichts zustoßen
  const shield = on => (on ? me.addEffect("resistance", 6000, { amplifier: 4, showParticles: false }) : me.removeEffect("resistance"));
  shield(true);
  await jump(d, 11210, wait);
  ok(!once("blood_moon:warn", d), "keine Warnung vor Sonnenuntergang");
  await jump(d, 12610, wait);
  ok(isBloodMoon(), "geht nicht auf");
  equal(heard, ["blood_moon:start"], "Meldung zum Aufgang");
  equal([fogOf(me), veilOf(me), marked(me, "kaw:evS")], ["blood_moon", "rot", "rot"], "Dunst und Tönung");
  // stärkere Monster
  const zombie = await fresh(dimension, "minecraft:zombie", { x: at.x + 6.5, y: at.y, z: at.z + 0.5 }, wait);
  ok(zombie.hasTag(TAG), "Monster ist nicht gestärkt");
  const bite = async () => {
    life(me).resetToMaxValue();
    me.applyDamage(4, { cause: "entityAttack", damagingEntity: zombie });
    await wait(1);
    return life(me).effectiveMax - life(me).currentValue;
  };
  shield(false);
  const strong = await bite();
  zombie.removeTag(TAG);
  await wait(12);
  const share = strong / (await bite());
  ok(Math.abs(share - 1.25) < 0.01, `ein Viertel mehr Schaden: ${share}`);
  shield(true);
  zombie.addTag(TAG);
  // Nachschub im Dunkeln, nicht unter der Fackel
  await jump(d, 15000, wait, 5);
  world.gameRules.doMobSpawning = true;
  dimension.setBlockType({ x: at.x - 8, y: at.y, z: at.z - 8 }, "minecraft:torch");
  await wait(10);
  equal([blockLight(dimension, { x: at.x + 10, y: at.y, z: at.z + 10 }), blockLight(dimension, { x: at.x - 9, y: at.y, z: at.z - 8 }) > 5], [0, true], "Licht der Fackel");
  const crowd = summonAround(me, { count: 3, near: 6, far: 14, tries: 60 });
  world.gameRules.doMobSpawning = false;
  equal(crowd.length, 3, "Monster erscheinen");
  await wait(6);
  ok(crowd.every(mob => mob.isValid && mob.hasTag(TAG)), `auch sie sind gestärkt: ${crowd.map(m => m.isValid && m.typeId)}`);
  crowd.forEach(mob => mob.isValid && mob.remove());
  // niemand schläft
  const bed = { x: at.x + 2, y: at.y, z: at.z + 1 };
  dimension.runCommand(`setblock ${bed.x} ${bed.y} ${bed.z} bed ["direction"=0]`);
  await act("interactBlock", bed);
  await wait(15);
  ok(!me.isSleeping, "schläft unter dem Blutmond");
  dimension.runCommand(`fill ${bed.x - 1} ${bed.y} ${bed.z - 1} ${bed.x + 1} ${bed.y} ${bed.z + 1} air`);
  // Beute und Zählung
  odds.shard = 1;
  zombie.applyDamage(500, { cause: "entityAttack", damagingEntity: me });
  await wait(5);
  odds.shard = 0.05;
  equal(bloodMoonKills(me), 1, "besiegte Monster");
  const drops = dimension.getEntities({ type: "minecraft:item", location: zombie.isValid ? zombie.location : { x: at.x + 6, y: at.y, z: at.z }, maxDistance: 8 }).map(e => e.getComponent("minecraft:item").itemStack.typeId);
  ok(drops.includes("kingdomsatwar:blood_moon_shard"), `Splitter fehlt: ${drops}`);
  // neu geladen: Er scheint weiter, aber ohne neue Ansage
  pretendReload();
  await wait(25);
  equal(heard.at(-1), "blood_moon:start:resumed", "nach dem Neuladen");
  equal(bloodMoonKills(me), 1, "Zählung übersteht das Neuladen");
  await jump(d, 23410, wait);
  ok(!isBloodMoon(), "geht nicht unter");
  equal([fogOf(me), veilOf(me)], ["", ""], "Dunst bleibt");
  equal(heard.slice(-2), ["adventure/blood_moon", "blood_moon:end"], "Lohn und Ende");
  await jump(d + 8, 12610, wait, 5);
  world.setAbsoluteTime(before);
  await wait(25);
}, { seconds: 45 });

probe("Finsternis", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  const before = world.getAbsoluteTime();
  const heard = listen("eclipse", "feat");
  const d = first(eclipseDay);
  ok(d >= 10 && d % 8 === 4, `Finsternis an Tag ${d}`);
  await jump(d, 700, wait);
  ok(!once("eclipse:warn", d), "die Sterndeuter schweigen");
  await jump(d, 4300, wait);
  ok(coverage() > 0.9 && coverage() < 1, `bedeckt: ${coverage()}`);
  ok(/^dunkel/.test(veilOf(me)), `Dämmerung: ${veilOf(me)}`);
  await jump(d, 4405, wait, 60);
  ok(isEclipse(), "sie beginnt nicht");
  equal([Math.floor(world.getTimeOfDay() / 100), Math.floor(time() / 100), day(), clockAhead()], [174, 44, d, 13000], "Uhr der Welt auf Nacht, die wahre Zeit bleibt");
  equal([fogOf(me), veilOf(me)], ["eclipse", ""], "Dunst");
  const zombie = dimension.spawnEntity("minecraft:zombie", { x: at.x + 5.5, y: at.y, z: at.z + 5.5 });
  await wait(30);
  ok(zombie.isValid && !zombie.getComponent("minecraft:onfire"), "Untote brennen");
  zombie.remove();
  pretendReload();
  await wait(25);
  equal(heard.at(-1), "eclipse:start:resumed", "nach dem Neuladen");
  equal(clockAhead(), 13000, "nach dem Neuladen geht die Uhr weiter vor");
  world.setAbsoluteTime(d * DAY + 5605 + 13000);
  await wait(35);
  ok(!isEclipse(), "sie endet nicht");
  equal([Math.floor(world.getTimeOfDay() / 100), clockAhead(), Math.floor(clock() / DAY)], [56, 0, d], "die Uhr der Welt steht wieder richtig");
  equal(heard.slice(-2), ["adventure/eclipse", "eclipse:end"], "Lohn und Ende");
  // Uhr mittendrin verstellt: kein falscher Sprung zurück
  await jump(d, 4405, wait, 60);
  equal(clockAhead(), 13000, "zweites Mal");
  world.setAbsoluteTime((d + 1) * DAY + 1000);
  await wait(35);
  equal([Math.floor(world.getAbsoluteTime() / 1000), clockAhead()], [(d + 1) * 24 + 1, 0], "verstellte Uhr bleibt, wie sie gestellt wurde");
  world.setAbsoluteTime(before);
  await wait(25);
}, { seconds: 40 });

probe("Meteorit", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  const before = world.getAbsoluteTime();
  const heard = listen("meteor", "feat");
  const d = first(meteorNight);
  await jump(d, 13010, wait);
  equal(heard, ["adventure/meteor_shower", "meteor:start"], "Sternschnuppen");
  me.teleport({ x: at.x + 14.5, y: at.y, z: at.z + 14.5 });
  dimension.runCommand(`fill ${at.x - 9} ${at.y - 7} ${at.z - 9} ${at.x + 9} ${at.y - 1} ${at.z + 9} dirt`);
  ok(isSite(dimension, at), "die Wiese gilt nicht als Einschlagstelle");
  const planks = { x: at.x + 5, y: at.y - 1, z: at.z };
  dimension.setBlockType(planks, "minecraft:oak_planks");
  ok(!isSite(dimension, at), "Gebautes würde zerstört");
  dimension.setBlockType(planks, "minecraft:dirt");
  ok(!findSite(dimension, { x: at.x + 1000, y: 0, z: at.z }, 48, 150), "Einschlag, wo nichts geladen ist");
  // die Flugbahn: genau und pünktlich
  const rock = dimension.spawnEntity("kingdomsatwar:meteorite", { x: at.x + 8, y: at.y + 30, z: at.z });
  let landed = false, worst = 0;
  const path = age => ({ x: at.x + 8 - age * 0.4, y: at.y + 30 - age * 1.2, z: at.z });
  launch(rock, { ticks: 20, at: path, trail: (here, age) => rock.isValid && age > 1 && (worst = Math.max(worst, Math.hypot(rock.location.x - here.x, rock.location.y - here.y))), land: () => (landed = true) });
  await wait(24);
  ok(landed, "kommt nicht an");
  ok(worst < 0.8, `weicht ${worst.toFixed(2)} von der Bahn ab`);
  rock.remove();
  strike(dimension, { x: at.x, y: at.y, z: at.z });
  await wait(20);
  let stones = 0, ground = 0;
  for (let x = -6; x <= 6; x++) for (let y = -5; y <= 2; y++) for (let z = -6; z <= 6; z++) {
    const id = dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + z })?.typeId;
    if (id === "kingdomsatwar:meteorite") stones++;
    if (/coarse_dirt|blackstone|basalt|gravel|magma/.test(id)) ground++;
  }
  ok(stones >= 3 && stones <= 5, `${stones} Blöcke Meteorit`);
  ok(ground > 30, `nur ${ground} Blöcke verbrannter Grund`);
  equal(dimension.getBlock({ x: at.x + 1, y: at.y - 1, z: at.z + 1 }).typeId, "minecraft:air", "Krater in der Mitte");
  await jump(d, 22810, wait);
  equal(heard.at(-1), "meteor:end", "Ende der Nacht");
  dimension.runCommand(`fill ${at.x - 9} ${at.y - 7} ${at.z - 9} ${at.x + 9} ${at.y - 2} ${at.z + 9} air`);
  ok(!running("meteor"), "läuft weiter");
  checkNow();
  world.setAbsoluteTime(before);
  await wait(5);
}, { seconds: 30 });
