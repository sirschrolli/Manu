// Der Marktstand (auslegen, Kundschaft, Kasse, abbauen) und der Kartentisch mit seiner Karawane (Dörfer auf der Karte, Aufbruch, Heimkehr, Überfall).
import { ItemStack, world } from "@minecraft/server";
import { answers, probe } from "./lib/probe.js";
import { ask, emit } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { give, total } from "../core/coins.js";
import { bodyOf } from "../core/mind.js";
import { dist } from "../core/vec.js";
import { reserve } from "../world/plan.js";
import { CELL, placeById, strike } from "../world/places.js";
import { customers, hurry as nextCustomer, openStall, stallAt, visitorOf } from "../town/stall.js";
import { check, demand, dispatch, drawing, hurry, leg, openTable, revenue, risk, tableAt, villages } from "../town/maptable.js";

const K = "kingdomsatwar:", say = text => console.warn(`[KAW] ${text}`);
const tap = async (act, wait, at) => {
  await act("lookAt", { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 });
  await act("interactBlock", at, "South");
  await wait(4);
};

probe("town_market", async ({ ok, equal, player, dimension, at, wait }) => {
  world.setTimeOfDay(3000);
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z + 2.5 } }), bag = me.getComponent("minecraft:inventory").container;
  me.runCommand("clear @s");
  const drops = () => dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 14 }).map(e => e.getComponent("minecraft:item").itemStack);

  // Aufstellen: Er gehört dem, der ihn hinstellt
  bag.setItem(0, new ItemStack(`${K}market_stall`));
  me.selectedSlotIndex = 0;
  await act("useOnBlock", 0, { x: at.x, y: at.y - 1, z: at.z }, "Up");
  await wait(5);
  const spot = { x: at.x, y: at.y, z: at.z }, key = `minecraft:overworld|${at.x},${at.y},${at.z}`, own = stallAt(dimension, spot);
  equal(dimension.getBlock({ ...spot, y: at.y + 1 })?.typeId, `${K}market_stall`, "Die Markise");
  equal(own.o, me.id, "Besitzer des Stands");
  // Auslegen: nur Marktware
  bag.setItem(0, new ItemStack("minecraft:wheat", 64));
  bag.setItem(1, new ItemStack("minecraft:diamond", 3));
  bag.setItem(2, new ItemStack("minecraft:white_wool", 40));
  answers(me, ["kaw.town.stall.add", "wheat", [40], "kaw.town.stall.add", "wool", [36], "kaw.town.stall.close"]);
  await openStall(me, key);
  ok(own.g.length === 2 && own.g.reduce((sum, shelf) => sum + shelf.n, 0) === 76, `Auslage: ${JSON.stringify(own.g)}`);
  // Umfärben
  bag.setItem(3, new ItemStack("minecraft:blue_dye", 2));
  me.selectedSlotIndex = 3;
  await tap(act, wait, spot);
  equal(dimension.getBlock({ ...spot, y: at.y + 1 }).permutation.getState("kaw:color"), "blue", "Farbe der Markise");
  me.selectedSlotIndex = 8;

  // Kundschaft: Drei Dorfleute, einer kommt, sieht sich um und kauft
  const place = { id: "markt", kind: "village_timber", data: {}, save() {}, people: () => [] };
  const folk = [[-8, 6], [8, 6], [7, -8]].map(([x, z], i) => {
    const entity = dimension.spawnEntity(`${K}villager`, { x: at.x + x, y: at.y, z: at.z + z }, { initialPersistence: true });
    emit("person_placed", { entity, place, occasion: "beruf:peasant", details: { home: { x: at.x, y: at.y - 1, z: at.z }, variant: i } });
    return entity;
  });
  await wait(30);
  equal(customers(dimension, spot).length, 3, "Kundschaft in der Nähe");
  nextCustomer(key);
  await wait(25);
  const buyer = visitorOf(key);
  ok(buyer?.doing === "besorgung" || buyer?.errand, `Es kommt niemand: ${folk.map(e => bodyOf(e)?.doing)}`);
  // (gleich nachsehen: Hat er gekauft, geht er wieder an die Arbeit und ist nach einer Sekunde schon vier Blöcke weiter)
  for (let i = 0; i < 300 && !own.sold; i++) await wait(2);
  ok(own.sold === 1 && own.till > 0, `Verkauft: ${own.sold}, Kasse ${own.till}`);
  ok(buyer && dist(buyer.entity.location, spot) < 2.6, "Der Kunde stand nicht am Stand");
  await wait(25);
  ok(buyer?.doing !== "besorgung", `Er geht nicht wieder: ${buyer?.doing}`);
  const till = own.till;
  answers(me, ["kaw.town.stall.cash", "kaw.town.stall.close"]);
  await openStall(me, key);
  ok(total(me) === till && !own.till, `Kasse geleert: ${total(me)} von ${till}`);
  // Nachts ist zu
  world.setTimeOfDay(14000);
  nextCustomer(key);
  await wait(45);
  equal(own.sold, 1, "Nachts verkauft");
  world.setTimeOfDay(3000);
  for (const entity of folk) entity.remove();
  // Trichter: einer von der Seite legt nach (nur, was der Markt nimmt), einer darunter leert die Kasse
  const hopperAt = (x, y, facing) => {
    const found = dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z });
    found.setType("minecraft:hopper");
    found.setPermutation(found.permutation.withState("facing_direction", facing));
    return found.getComponent("minecraft:inventory").container;
  };
  const aside = hopperAt(1, 0, 4);
  aside.setItem(0, new ItemStack("minecraft:diamond", 2));
  aside.setItem(1, new ItemStack("minecraft:bread", 7));
  own.till = 95;
  const under = hopperAt(0, -1, 0);
  await wait(260);
  const purse = [...Array(under.size).keys()].map(i => under.getItem(i)).filter(Boolean).reduce((sum, stack) => ({ ...sum, [stack.typeId.replace(K, "")]: stack.amount }), {});
  equal([own.g.find(({ id }) => id === "minecraft:bread")?.n, aside.getItem(0)?.amount, aside.getItem(1)?.amount], [7, 2, undefined], "Trichter legt Brot nach, Diamanten nicht");
  equal([own.till, purse], [0, { gold_coin: 1, silver_coin: 1, bronze_coin: 5 }], "Trichter holt die Münzen");
  own.g.splice(own.g.findIndex(({ id }) => id === "minecraft:bread"), 1);
  dimension.setBlockType({ ...spot, x: at.x + 1 }, "minecraft:air");
  dimension.setBlockType({ ...spot, y: at.y - 1 }, "minecraft:stone");
  await wait(5);
  dimension.runCommand("kill @e[type=item]");
  // Abbauen: Die Ware liegt da
  const left = own.g.reduce((sum, shelf) => sum + shelf.n, 0), kept = [...Array(bag.size).keys()].map(i => bag.getItem(i)).filter(s => s && /wheat|wool/.test(s.typeId)).reduce((n, s) => n + s.amount, 0);
  dimension.setBlockType({ ...spot, y: at.y + 1 }, "minecraft:air");
  dimension.setBlockType(spot, "minecraft:air");
  await wait(25);
  // (was dem Spieler vor die Füße fällt, hat er schon aufgehoben)
  const held = [...Array(bag.size).keys()].map(i => bag.getItem(i)).filter(Boolean), sum = all => all.filter(s => /wheat|wool/.test(s.typeId)).reduce((n, s) => n + s.amount, 0);
  equal(sum(drops()) + sum(held) - kept, left, "Waren am Boden");
  dimension.runCommand("kill @e[type=item]");

  // ---- Kartentisch
  dimension.setBlockType(spot, `${K}map_table`);
  const table = tableAt(dimension, spot, me);
  dimension.runCommand(`fill ${at.x + 2} ${at.y - 1} ${at.z - 28} ${at.x + 44} ${at.y - 1} ${at.z + 6} stone`);      // eine Straße dorthin
  const far = [[520, -300], [-1700, 900]].map(([x, z]) => reserve("overworld", "village_timber", x, z));
  table.scouted = true;
  // Auch hier: ein Trichter legt Ladung nach, einer darunter leert die Kasse
  const load = hopperAt(1, 0, 4), chest = hopperAt(0, -1, 0);
  load.setItem(0, new ItemStack("minecraft:wheat", 5));
  table.till = 10;
  await wait(140);
  equal([table.g.map(({ id, n }) => [id, n]), table.till, chest.getItem(0)?.typeId, chest.getItem(1)?.typeId], [[["minecraft:wheat", 5]], 0, `${K}silver_coin`, `${K}bronze_coin`], "Trichter am Kartentisch");
  table.g.length = 0;
  dimension.setBlockType({ ...spot, x: at.x + 1 }, "minecraft:air");
  dimension.setBlockType({ ...spot, y: at.y - 1 }, "minecraft:stone");
  const all = villages(dimension, spot);
  ok(all.length >= 2 && far.every(p => all.some(q => q.id === p.id)), `Dörfer: ${all.map(p => p.id)}`);
  equal(demand(far[0]).length, 2, "Gesuchte Warengruppen");
  ok(risk(3000, true) < risk(3000, false) && risk(4000, false) === 0.25, "Überfallgefahr");
  const plain = revenue([{ id: "minecraft:wheat", n: 64 }], 0, []), wide = revenue([{ id: "minecraft:wheat", n: 64 }], 2000, ["grain"]);
  ok(Math.abs(plain - 11.2) < 0.01 && Math.abs(wide - plain * 1.5) < 0.01, `Erlös ${plain} und ${wide}`);
  ok(Math.abs(revenue([{ id: "minecraft:wheat", n: 64 }, { id: "minecraft:wheat", n: 64 }], 0, []) - plain * 1.85) < 0.01, "Sättigung");
  // Laden und aufbrechen
  bag.setItem(0, new ItemStack("minecraft:bread", 64));
  give(me, 50);
  const money = total(me), nearest = all.findIndex(p => p.id === far[0].id);
  answers(me, ["hint.1", nearest, "kaw.town.table.load", "bread", [64], "map_table.dispatch", "kaw.town.stall.close"]);
  await openTable(me, key);
  ok(table.trip?.to && !table.g.length && total(me) < money, `Fahrt: ${JSON.stringify(table.trip)}, Ladung ${table.g.length}, Münzen ${money} -> ${total(me)}`);
  if (!table.trip) return;
  equal(leg(table.trip), 0, "Unterwegs");
  await wait(10);
  const leaders = () => dimension.getEntities({ type: `${K}caravan_leader` }), llamas = () => dimension.getEntities({ type: "minecraft:trader_llama" });
  const from = leaders()[0]?.location;
  ok(leaders().length === 1 && llamas().length === 2, `Karawane: ${leaders().length} Führer, ${llamas().length} Lamas`);
  await wait(120);
  const p = leaders()[0]?.location, there = llamas()[0]?.location;
  ok(p && from && dist(p, from) > 4, `Sie zieht nicht los: ${p && dist(p, from).toFixed(1)}`);
  ok(p && there && dist(p, there) < 9, `Die Lamas kommen nicht mit: ${p && there && dist(p, there).toFixed(1)}`);
  for (const one of leaders()) one.remove();
  await wait(5);
  equal(llamas().length, 0, "Lamas ohne Führer");
  equal(drops().filter(s => s.typeId === "minecraft:lead").length, 0, "Leinen am Boden");
  // Heimkehr, sichtbar: Sie taucht auf, kommt zum Tisch, die Kasse klingelt
  table.trip.robbed = false;
  const { pay } = table.trip;
  hurry(key);
  check(key, table);
  await wait(5);
  ok(table.by > gameTime() && leaders().length === 1, `Heimkehr: ${table.by}, ${leaders().length} Führer`);
  for (let i = 0; i < 40 && table.trip; i++) await wait(20);
  ok(!table.trip && table.till === pay && table.trips === 1, `Kasse ${table.till} statt ${pay}`);
  say(`Karawane: ${JSON.stringify(table.last)}, Führer steht bei ${leaders()[0] && dist(leaders()[0].location, spot).toFixed(1)}`);
  for (const one of leaders()) one.remove();
  // Überfall: nur die Hälfte
  table.g = [{ id: "minecraft:bread", n: 64 }];
  ok(dispatch(me, key), "Zweite Fahrt");
  table.trip.robbed = true;
  const half = Math.floor(table.trip.pay / 2), before = table.till;
  for (const one of leaders()) one.remove();
  me.teleport({ x: at.x + 0.5, y: at.y + 60, z: at.z + 0.5 });
  hurry(key);
  check(key, table);
  ok(!table.trip && table.till === before + half, `Überfall: ${table.till - before} statt ${half}`);
  // Die Bande wird gesucht: Steckbrief am Tisch, Lager auf der Karte, und der Söldner weiß davon
  await wait(3);
  equal(drops().filter(s => s.typeId === `${K}wanted_poster`).length, 1, "Steckbriefe am Tisch");
  const camp = ask("camps", { from: spot, radius: 4000 }, [])[0], wanted = ask("wanted", { from: spot, radius: 4000 });
  // (liegt es dicht am Tisch oder an einem Dorf, verdeckt deren Zeichen auf der Karte das Lager)
  const cell = p => `${Math.round((p.x - spot.x) / 480)},${Math.round((p.z - spot.z) / 480)}`, hidden = camp && ["0,0", ...all.map(cell)].includes(cell(camp));
  ok(camp?.name && wanted?.x === camp.x && (hidden || drawing(spot, all, far[0].id).join("").includes("§c")), `Lager: ${JSON.stringify(camp)}, gesucht ${JSON.stringify(wanted)}`);
  // aufräumen
  dimension.runCommand(`fill ${at.x + 17} ${at.y - 1} ${at.z - 28} ${at.x + 44} ${at.y - 1} ${at.z + 6} air`);
  dimension.runCommand(`fill ${at.x + 2} ${at.y - 1} ${at.z - 28} ${at.x + 16} ${at.y - 1} ${at.z - 17} air`);
  dimension.setBlockType(spot, "minecraft:air");
  await wait(5);
  dimension.runCommand("kill @e[type=item]");
  for (const one of far) strike("overworld", Math.floor(one.x / CELL), Math.floor(one.z / CELL));
  ok(!placeById(far[0].id), "Aufgeräumt");
}, { seconds: 120 });
