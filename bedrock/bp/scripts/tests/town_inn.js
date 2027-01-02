// Die Herberge: Zimmer mieten, nur im eigenen Bett schlafen, ausgeruht aufwachen; Reisende kehren abends ein, erzählen, zeichnen Karten, schlafen und
// ziehen am Morgen weiter; der Söldner folgt für einen Tag und kämpft.
import { world } from "@minecraft/server";
import { answers, probe } from "./lib/probe.js";
import { give, total } from "../core/coins.js";
import { level } from "../core/effects.js";
import { bodyOf } from "../core/mind.js";
import { dist } from "../core/vec.js";
import { goal } from "../finds/maps.js";
import { beds, free, refusal, registers, roomOf, watch } from "../town/inn.js";
import { arrive, forgetArrivals, guests, meet } from "../town/travelers.js";

const K = "kingdomsatwar:", say = text => console.warn(`[KAW] ${text}`);
function bed(dimension, at) {
  dimension.runCommand(`setblock ${at.x} ${at.y} ${at.z} bed ["direction"=2,"head_piece_bit"=true]`);
  dimension.runCommand(`setblock ${at.x} ${at.y} ${at.z + 1} bed ["direction"=2,"head_piece_bit"=false]`);
}
const keys = player => {
  const bag = player.getComponent("minecraft:inventory").container;
  return [...Array(bag.size).keys()].map(i => bag.getItem(i)).filter(item => item?.typeId === `${K}room_key`);
};

probe("town_inn", async ({ ok, equal, player, dimension, at, wait }) => {
  const day = 24000 * 20;
  world.setAbsoluteTime(day + 9000);
  dimension.runCommand("weather clear");                                  // (bei Gewitter darf man auch am Tag schlafen, und eine frühere Probe ließ eines zurück)
  forgetArrivals();
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z + 1.5 } });
  me.runCommand("clear @s");
  const register = { x: at.x, y: at.y, z: at.z - 1 }, rooms = [-6, -4, -2, 2].map(x => ({ x: at.x + x, y: at.y, z: at.z - 8 }));
  dimension.setBlockType(register, `${K}inn_register`);

  // Ohne Betten, ohne Geld
  await act("lookAt", { x: register.x + 0.5, y: register.y + 0.5, z: register.z + 0.5 });
  await act("interactBlock", register, "South");
  await wait(3);
  ok(!roomOf(me), "Ein Zimmer ohne Betten");
  for (const room of rooms) bed(dimension, room);
  equal(beds(dimension, register).length, 4, "Betten des Gästebuchs");
  await act("lookAt", { x: register.x + 0.5, y: register.y + 0.5, z: register.z + 0.5 });
  await act("interactBlock", register, "South");
  await wait(3);
  ok(!roomOf(me), "Ein Zimmer ohne Geld");
  give(me, 20);
  await act("lookAt", { x: register.x + 0.5, y: register.y + 0.5, z: register.z + 0.5 });
  await act("interactBlock", register, "South");
  await wait(3);
  const mine = roomOf(me);
  ok(mine?.n === 1 && mine.at[0] === rooms[0].x, `Zimmer: ${JSON.stringify(mine)}`);
  equal(total(me), 14, "Ein Zimmer kostet sechs Bronze");
  equal(keys(me).length, 1, "Zimmerschlüssel");
  ok(!free(dimension, mine.at) && free(dimension, beds(dimension, register)[1]), "Belegt ist nur das gemietete Bett");
  await act("lookAt", { x: register.x + 0.5, y: register.y + 0.5, z: register.z + 0.5 });
  await act("interactBlock", register, "South");
  await wait(3);
  equal(total(me), 14, "Zweimal bezahlt");

  // Schlafen: nur im eigenen Bett, am Tag darf jeder darauf tippen
  ok(!refusal(me, rooms[1]), "Am Tag stört es niemanden");
  world.setAbsoluteTime(day + 13000);
  ok(refusal(me, rooms[1]) && refusal(me, { ...rooms[2], z: rooms[2].z + 1 }), "In einem fremden Gästebett darf man schlafen");
  ok(!refusal(me, rooms[0]) && !refusal(me, { ...rooms[0], z: rooms[0].z + 1 }), "Im eigenen darf man nicht schlafen");
  me.teleport({ x: rooms[0].x + 0.5, y: at.y + 0.6, z: rooms[0].z + 0.5 });
  watch(me, true);
  watch(me, false);
  ok(!level(me, "well_rested"), "Wer nachts aufsteht, ist nicht ausgeruht");
  watch(me, true);
  world.setAbsoluteTime(day + 24000);
  watch(me, false);
  await wait(4);
  ok(level(me, "well_rested") > 0 && !roomOf(me) && !keys(me).length, `Ausgeruht ${level(me, "well_rested")}, Zimmer ${JSON.stringify(roomOf(me))}, Schlüssel ${keys(me).length}`);

  // Von selbst: Abends findet die Herberge sich selbst und merkt sich den Tag (ob dabei jemand kommt, entscheidet der Zufall)
  registers.clear();
  world.gameRules.doMobSpawning = true;                                   // (wer das abgeschaltet hat, bekommt auch keine Gäste)
  world.setAbsoluteTime(day + 24000 + 11200);
  me.teleport({ x: at.x + 3.5, y: at.y, z: at.z + 5.5 });
  for (let i = 0; i < 30 && !registers.size; i++) await wait(10);
  equal([...registers.keys()].join(), `${register.x},${register.y},${register.z}`, "Gefundene Gästebücher");
  await wait(20);
  world.gameRules.doMobSpawning = false;
  await wait(105);
  for (const { entity } of guests(register)) entity.remove();
  await wait(5);
  forgetArrivals();
  // Am Abend kehren Reisende ein – einmal, höchstens drei
  const came = arrive(dimension, register, { count: 3, anywhere: true });
  equal(came.length, 3, "Reisende");
  if (!came.length) return;
  equal(arrive(dimension, register, { count: 3, anywhere: true }).length, 0, "Am selben Abend kommt noch jemand");
  await wait(10);
  const all = came.map(bodyOf), sorts = new Set(all.map(b => b.trip.kind));
  ok(sorts.size === 3 && new Set(all.map(b => b.trip.bed.join())).size === 3, `Arten ${[...sorts]}, Betten ${all.map(b => b.trip.bed)}`);
  ok(came.every(e => e.nameTag.includes(" ")), `Namen: ${came.map(e => e.nameTag)}`);
  ok(came.every(e => dist(e.location, register) > 9), "Sie sollten von draußen kommen");
  for (let i = 0; i < 24 && !came.every(e => dist(e.location, register) < 8.5); i++) await wait(20);
  ok(came.every(e => dist(e.location, register) < 8.5), `Nicht alle fanden hinein: ${came.map(e => dist(e.location, register).toFixed(1))}`);

  // Sie erzählen, zeichnen Karten und handeln
  give(me, 200);
  for (const body of all) {
    const { entity, trip } = body;
    me.teleport({ x: entity.location.x + 1.2, y: at.y, z: entity.location.z + 1.2 });
    const money = total(me);
    answers(me, [trip.kind === "mercenary" ? "kaw.trade.bye" : "rumor", "kaw.trade.bye"]);
    await meet(entity, me);
    await wait(6);
    ok(trip.news?.line, `${trip.kind} erzählt nichts`);
    say(`${trip.kind}: ${JSON.stringify(trip.news)}`.slice(0, 380));
    if (!trip.news?.goal || trip.kind === "mercenary") continue;
    const bag = me.getComponent("minecraft:inventory").container, map = [...Array(bag.size).keys()].map(i => bag.getItem(i)).find(item => item?.typeId === `${K}map_rumor` && goal(item)?.x === trip.news.goal.x);
    ok(map && total(me) < money, `Keine Karte von: ${trip.kind}, Münzen ${money} -> ${total(me)}`);
  }

  // Nacht: Sie schlafen in ihren Betten; am Morgen ziehen sie weiter
  me.teleport({ x: at.x + 8.5, y: at.y, z: at.z + 10.5 });
  world.setAbsoluteTime(day + 24000 + 12600);
  let lying = 0;
  for (let i = 0; i < 30 && lying < 3; i++) {
    await wait(20);
    lying = all.filter(b => b.resting === 1 && dist(b.entity.location, { x: b.trip.bed[0] + 0.5, y: at.y, z: b.trip.bed[2] + 0.5 }) < 1.8).length;
  }
  equal(lying, 3, "Reisende im Bett");
  equal(beds(dimension, register).filter(one => free(dimension, one)).length, 1, "Freie Betten in der Nacht");

  // Der Söldner wird angeheuert, sobald er wach ist
  world.setAbsoluteTime(day + 48000 + 100);
  await wait(60);
  const hired = all.find(b => b.trip.kind === "mercenary"), others = all.filter(b => b !== hired);
  ok(all.every(b => b.resting !== 1), "Am Morgen schläft noch jemand");
  me.teleport({ x: hired.entity.location.x + 1.5, y: at.y, z: hired.entity.location.z + 1.5 });
  give(me, 200);
  const money = total(me);
  answers(me, ["hire.offer", "kaw.trade.bye"]);
  await meet(hired.entity, me);
  await wait(10);
  ok(hired.trip.lord === me.id && total(me) < money, `Angeheuert: ${hired.trip.lord}, Münzen ${money} -> ${total(me)}`);
  equal(hired.entity.getComponent("minecraft:health").effectiveMax, 30, "Leben des Söldners");
  me.teleport({ x: at.x - 10.5, y: at.y, z: at.z + 10.5 });
  for (let i = 0; i < 20 && dist(hired.entity.location, me.location) >= 6; i++) await wait(10);
  ok(dist(hired.entity.location, me.location) < 6, `Er folgt nicht: ${dist(hired.entity.location, me.location).toFixed(1)}`);
  const zombie = dimension.spawnEntity("minecraft:husk", { x: me.location.x + 3, y: at.y, z: me.location.z });
  zombie.addEffect("slowness", 600, { amplifier: 3 });
  for (let i = 0; i < 30 && zombie.isValid && zombie.getComponent("minecraft:health")?.currentValue > 0; i++) await wait(10);
  const his = hired.entity.isValid ? hired.entity : undefined;
  ok(!zombie.isValid || zombie.getComponent("minecraft:health").currentValue <= 0, `Er besiegt keinen Wüstenzombie: ${hired.doing}, lebt ${his?.getComponent("minecraft:health")?.currentValue}, bei ${his && zombie.isValid && dist(his.location, zombie.location).toFixed(1)}`);
  if (zombie.isValid) zombie.remove();
  // seit Java 1.1.4 auch gegen Creeper: Zischt der, springt er zurück, und dann schlägt er weiter zu
  const creeper = dimension.spawnEntity("minecraft:creeper", { x: me.location.x + 5, y: at.y, z: me.location.z - 1 });
  let boom = false;
  const bang = world.afterEvents.explosion.subscribe(({ source }) => void (boom ||= source?.typeId === "minecraft:creeper"));
  me.runCommand("gamemode creative @s");
  for (let i = 0; i < 90 && creeper.isValid && creeper.getComponent("minecraft:health")?.currentValue > 0; i++) await wait(10);
  world.afterEvents.explosion.unsubscribe(bang);
  ok(!boom && (!creeper.isValid || creeper.getComponent("minecraft:health").currentValue <= 0), `Der Söldner und der Creeper: ${boom ? "geknallt" : `er lebt noch, ${hired.doing}`}`);
  if (creeper.isValid) creeper.remove();

  // Die anderen brechen auf und sind bald fort
  world.setAbsoluteTime(day + 48000 + 2500);
  me.runCommand("gamemode spectator @s");
  await wait(60);
  ok(others.every(b => !b.entity.isValid || b.trip.gone), `Sie brechen nicht auf: ${others.map(b => `${b.doing} ${b.trip.gone} geht ${b.trip.leave}`)}, es ist ${world.getAbsoluteTime()}`);
  for (let i = 0; i < 30 && others.some(b => b.entity.isValid); i++) await wait(20);
  ok(others.every(b => !b.entity.isValid), "Sie sind noch da");
  equal(guests(register).length, 0, "Gäste am nächsten Tag");
  // Der Tag des Söldners ist um
  world.setAbsoluteTime(day + 72000 + 1000);
  await wait(60);
  ok(!hired.trip.lord && hired.trip.gone, `Der Söldner bleibt: ${hired.doing}, da ${hired.entity.isValid}, bis ${hired.trip.until}, es ist ${world.getAbsoluteTime()}`);
  for (const body of all) if (body.entity.isValid) body.entity.remove();
  dimension.setBlockType(register, "minecraft:air");
  world.setAbsoluteTime(day + 6000);
}, { seconds: 150 });
