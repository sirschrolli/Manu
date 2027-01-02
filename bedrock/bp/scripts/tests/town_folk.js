// Die Leute der Dörfer: Tagesablauf mit eigenem Bett und Arbeitsplatz, Flucht, Handel gegen Münzen, Gerüchte; Umbrer tauschen, das Meervolk und der
// fahrende Händler handeln im selben Fenster.
import { ItemStack, world } from "@minecraft/server";
import { answers, probe } from "./lib/probe.js";
import { emit } from "../core/bus.js";
import { bloodMoonDay, day, eclipseDay } from "../events/clock.js";
import { isFeastDay } from "../events/festival.js";
import { count, give, total } from "../core/coins.js";
import { lookKeys } from "../core/body.js";
import { bodyOf } from "../core/mind.js";
import { offersOf, shop } from "../core/trade.js";
import { barter, offersFor as bartersOf } from "../town/umbrer.js";
import { offersFor, openShop } from "../town/shop.js";
import { line } from "../town/rumors.js";
import { points } from "../town/reputation.js";

const K = "kingdomsatwar:";
const say = text => console.warn(`[KAW] ${text}`);

/** Ein Bett (Kopfteil bei `at`, Fußteil südlich davon). */
function bed(dimension, at) {
  dimension.runCommand(`setblock ${at.x} ${at.y} ${at.z} bed ["direction"=2,"head_piece_bit"=true]`);
  dimension.runCommand(`setblock ${at.x} ${at.y} ${at.z + 1} bed ["direction"=2,"head_piece_bit"=false]`);
}

probe("town_folk", async ({ ok, equal, player, dimension, at, wait }) => {
  world.setTimeOfDay(2000);
  while (isFeastDay(day()) || bloodMoonDay(day()) || eclipseDay(day())) world.setAbsoluteTime(world.getAbsoluteTime() + 24000);      // (an einem Festtag arbeitet niemand, unter dem Blutmond schläft keiner)
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z + 6.5 } });
  me.runCommand("clear @s");
  // Ein Haus mit Tür: drinnen Bett und Räucherofen, draußen der Platz
  for (let x = -12; x <= -6; x++) for (let z = -12; z <= -6; z++) if (x === -12 || x === -6 || z === -12 || z === -6) for (let y = 0; y < 3; y++) dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + z }).setType("minecraft:oak_planks");
  dimension.runCommand(`setblock ${at.x - 9} ${at.y} ${at.z - 6} wooden_door ["minecraft:cardinal_direction"="south","upper_block_bit"=false]`);
  dimension.runCommand(`setblock ${at.x - 9} ${at.y + 1} ${at.z - 6} wooden_door ["minecraft:cardinal_direction"="south","upper_block_bit"=true]`);
  dimension.runCommand(`setblock ${at.x - 9} ${at.y + 2} ${at.z - 6} oak_planks`);
  bed(dimension, { x: at.x - 11, y: at.y, z: at.z - 11 });
  dimension.getBlock({ x: at.x - 7, y: at.y, z: at.z - 11 }).setType("minecraft:smoker");
  const place = { id: "probe", kind: "village_timber", data: {}, save() {}, people: () => [] };
  const home = { x: at.x, y: at.y - 1, z: at.z };
  const person = (occasion, x, z, details) => {
    const entity = dimension.spawnEntity(`${K}villager`, { x: at.x + x, y: at.y, z: at.z + z }, { initialPersistence: true });
    emit("person_placed", { entity, place, occasion, details: { home, ...details } });
    return entity;
  };
  const baker = person("beruf:baker", 3.5, 3.5, { variant: 2, bed: { x: at.x - 11, y: at.y, z: at.z - 11 }, work: { x: at.x - 8, y: at.y, z: at.z - 11 } });
  const peasant = person("beruf:peasant", 5.5, 3.5, { variant: 0 });
  await wait(10);
  const body = bodyOf(baker);
  if (!ok(body?.folk.job === "baker" && body.woman && lookKeys(baker).includes("baker/2"), `Die Bäckerin ist ${JSON.stringify(body?.folk)}`)) return;
  ok(place.data.name && body.folk.village === place.data.name && baker.nameTag && peasant.nameTag && baker.nameTag !== peasant.nameTag, `Namen: ${place.data.name}, ${baker.nameTag}, ${peasant.nameTag}`);
  await wait(260);
  const p = baker.location;
  ok(body.doing === "arbeit" && Math.hypot(p.x - at.x + 7.5, p.z - at.z + 10.5) < 1.6, `Sie arbeitet nicht an ihrem Ofen: ${body.doing} bei ${(p.x - at.x).toFixed(1)} ${(p.z - at.z).toFixed(1)}`);
  ok(baker.runCommand("testfor @s[hasitem={item=bread,location=slot.weapon.mainhand}]").successCount > 0, "Sie hat kein Brot in der Hand");

  // Handel: verkaufen und kaufen, dann ein Gerücht
  const list = offersFor(me, baker), sells = list.find(o => o.give), buys = list.find(o => o.get && !o.special);
  me.teleport({ x: at.x - 9.5, y: at.y, z: at.z - 9.5 });
  me.getComponent("minecraft:inventory").container.addItem(new ItemStack(sells.give[0], Math.min(64, sells.give[1] * 2)));
  give(me, 60);
  const money = total(me), had = count(me, buys.get[0]);
  answers(me, [list.indexOf(sells) + 1, [1], list.indexOf(buys) + 1, [1], "kaw.trade.bye"]);
  await act("lookAtEntity", baker.id);
  await act("interactEntity", baker.id);
  await wait(30);
  ok(count(me, buys.get[0]) === had + buys.get[1] && total(me) !== money, `Handel: ${count(me, buys.get[0]) - had} von ${buys.get[0]}, Münzen ${money} -> ${total(me)}`);
  equal(shop(baker).n, 2, "Geschäfte gezählt");
  ok(points(me) >= 2, `Ansehen ${points(me)}`);
  ok(body.doing === "bedienen", `Sie bedient nicht: ${body.doing}`);
  ok([0, 30, 60, 90].every(roll => line(body, roll).translate?.startsWith("villager.kingdomsatwar.rumor.")), "Gerüchte");

  // Gefahr: Er läuft davon (er sieht sich alle zwei Sekunden um)
  const his = peasant.location, zombie = dimension.spawnEntity("minecraft:zombie", { x: his.x + (his.x > at.x ? -5 : 5), y: at.y, z: his.z }), scared = bodyOf(peasant);
  zombie.addEffect("slowness", 400, { amplifier: 6 });
  let fled = false;
  for (let i = 0; i < 40 && !fled; i++) {
    await wait(5);
    fled = scared.doing === "fliehen";
  }
  ok(fled, `Der Tagelöhner fürchtet keinen Zombie: ${scared.doing}`);
  zombie.remove();

  // Nacht: ins eigene Bett – und am Morgen wieder heraus
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 6.5 });
  body.customer = undefined;
  body.fear = 0;
  world.setTimeOfDay(11600);
  await wait(200);
  world.setTimeOfDay(12600);
  await wait(100);
  const q = baker.location;
  ok(body.resting === 1 && Math.hypot(q.x - at.x + 10.5, q.z - at.z + 10) < 1, `Sie liegt nicht im Bett: ${body.doing} ${body.resting} bei ${(q.x - at.x).toFixed(1)} ${(q.y - at.y).toFixed(1)} ${(q.z - at.z).toFixed(1)}`);
  await act("interactEntity", baker.id);
  world.setTimeOfDay(23600);
  await wait(60);
  ok(!body.resting && body.doing !== "schlafen", `Sie steht nicht auf: ${body.doing}`);
  // sehr spät noch draußen: auf der Stelle ins Bett
  baker.teleport({ x: at.x + 12, y: at.y, z: at.z + 12 });
  world.setTimeOfDay(18500);
  await wait(60);
  ok(body.resting === 1, `Um Mitternacht liegt sie nicht im Bett: ${body.doing}`);
  world.setTimeOfDay(2000);
  baker.remove(), peasant.remove();

  // Umbrer: Mondsilber gegen Ware
  const umbrer = dimension.spawnEntity(`${K}umbrer`, { x: at.x + 2.5, y: at.y, z: at.z + 6.5 });
  emit("person_placed", { entity: umbrer, place, occasion: "bewohner", details: { home, job: "moonsmith" } });
  await wait(10);
  const smith = bodyOf(umbrer), i = bartersOf(smith).findIndex(o => o.get[0] === `${K}moon_lantern`), deal = bartersOf(smith)[i];
  equal(barter(me, smith, i), "message.kingdomsatwar.trade.missing_items", "Tausch ohne Mondsilber");
  me.getComponent("minecraft:inventory").container.addItem(new ItemStack(deal.cost[0][0], 64));
  equal(barter(me, smith, i), "done", "Tausch");
  equal([count(me, `${K}moon_lantern`), count(me, deal.cost[0][0])], [deal.get[1], 64 - deal.cost[0][1]], "Mondlaternen");
  for (let n = 1; n < deal.uses; n++) barter(me, smith, i);
  equal(barter(me, smith, i), "kaw.town.trade.sold_out", "Ware ausgetauscht");
  umbrer.remove();

  // Meerjungfrau: jeder Beruf in jeder Farbe; die Gärtnerin kennt die Rezepte des Meeres
  const maid = dimension.spawnEntity(`${K}mermaid`, { x: at.x + 2.5, y: at.y, z: at.z + 6.5 });
  emit("person_placed", { entity: maid, place, occasion: "bewohner", details: { job: "coral_gardener", look: "lagoon" } });
  await wait(5);
  ok(lookKeys(maid).includes("coral_gardener/lagoon"), `Meerjungfrau: ${lookKeys(maid)}`);
  ok(offersFor(me, maid).some(o => o.special?.startsWith("recipe:")), "Die Korallengärtnerin verkauft kein Rezept");
  maid.remove();

  // Der fahrende Händler nimmt Münzen
  const peddler = dimension.spawnEntity("minecraft:wandering_trader", { x: at.x + 2.5, y: at.y, z: at.z + 6.5 });
  await wait(10);
  ok(peddler.nameTag, "Der fahrende Händler hat keinen Namen");
  const wares = offersFor(me, peddler), cheap = wares.findIndex(o => o.get && o.pay < 8);
  give(me, 40);
  const purse = total(me);
  answers(me, [cheap, [1], "kaw.trade.bye"]);
  // (Sein Fenster von Minecraft kann ein simulierter Spieler nicht öffnen, darum kommt sein Antippen nie an; den Laden prüfen wir ohne Umweg)
  openShop(me, peddler);
  await wait(20);
  ok(total(me) < purse, `Beim fahrenden Händler nichts bezahlt (${wares.length} Waren)`);
  say(`Händler: ${peddler.nameTag}, ${wares.length} Waren; Bäcker ${offersOf("villager/baker").length}`);
  dimension.getEntities({ families: ["trader_llama"] }).forEach(e => e.remove());
  peddler.remove();
}, { seconds: 90 });
