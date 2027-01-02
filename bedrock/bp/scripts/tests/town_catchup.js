// Nach Stunden zurück: Wird nachgeholt, was geschehen wäre? Dazu Steuern, Aufstand, Ausbessern, Abreißen, Zuzug und die Werkzeuge der Spielleiter.
import { world } from "@minecraft/server";
import { answers, probe } from "./lib/probe.js";
import { endTown, newTown, raise, storage } from "./lib/siedlung.js";
import { openAdmin } from "../core/admin.js";
import { job } from "../core/time.js";
import { run, workTicks } from "../town/catchup.js";
import { bodyOfPerson, citizensOf, spawnCitizen } from "../town/citizens.js";
import { outlook, settleIn } from "../town/life.js";
import { newDay, rise, setTax } from "../town/reign.js";
import { startSite } from "../town/sites.js";
import { now, tier, today } from "../town/state.js";
import { countItem, stock, sum } from "../town/storage.js";
import { bounds, planOf, spot } from "../town/plans.js";
import { demolish, repair } from "../town/upkeep.js";
import { finishNow, workOf } from "../town/work.js";
import { townAdmin } from "../town/admin.js";

const finish = generator => new Promise(resolve => job((function* () { resolve(yield* generator); })()));

probe("town_catchup", async ({ ok, equal, player, dimension, at, wait }) => {
  equal([workTicks(0, 24000, 500, 9000), workTicks(1000, 3000, 500, 9000), workTicks(9000, 24000, 500, 9000), workTicks(0, 240000, 500, 9000)], [8500, 2000, 0, 17000], "Arbeitszeit zwischen zwei Zeitpunkten");
  world.setTimeOfDay(5000);
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 9, z: at.z + 0.5 } });
  const town = newTown(me, dimension, { x: at.x, y: at.y, z: at.z });
  storage(town, dimension, { x: at.x + 2, y: at.y, z: at.z }, [...Array(8).fill(["oak_log", 64]), ...Array(8).fill(["cobblestone", 64]), ["iron_ingot", 30], ["bread", 64]]);
  const field = await raise(town, { type: "field", d: 0, r: 0, at: [at.x - 9, at.y, at.z + 9] }, wait);
  const builder = spawnCitizen(town, "builder"), farmer = spawnCitizen(town, "farmer");
  for (const p of [builder, farmer]) p.fed = today();
  const site = startSite(town, { type: "house", d: 8, r: 0, at: [at.x + 7, at.y, at.z + 8] });
  await wait(30);
  // ein halber Arbeitstag Abwesenheit
  const before = site.n, wood = stock(town)[0], result = await finish(run(town, now() - 6000, now()));
  console.warn(`[KAW] nachgeholt: ${JSON.stringify(result)}, Schritt ${before} -> ${site.n + workOf(town, site).done.size}, Holz ${wood} -> ${stock(town)[0]}`);
  ok(result.built >= 300 && result.items >= 15, `Zu wenig nachgeholt: ${JSON.stringify(result)}`);
  ok(stock(town)[0] < wood, "Nachgeholtes Bauen kostet nichts");
  // fertigstellen (Spielleiter) und abreißen: Das Haus verschwindet, die Hälfte der Baustoffe kommt zurück
  await finish(finishNow(town, site));
  equal(town.buildings.map(b => b.type), ["field", "house"], "Haus fertig");
  const house = town.buildings[1], p = planOf(house);
  ok(builder.bed && farmer.bed, "Die neuen Betten sind nicht verteilt");
  // Schaden: ein Loch in der Wand -> ausbessern
  let holes = 0;
  for (let i = 0; i < p.n && holes < 40; i++) if (p.y[i] === 3 && !p.piece(i).air && !p.piece(i).plant) dimension.getBlock(spot(house, [p.x[i], p.y[i], p.z[i]])).setType("minecraft:air"), holes++;
  equal(await repair(me, town, house), "repair", "Ausbessern lassen");
  await finish(finishNow(town, town.sites[0]));
  equal(await repair(me, town, house), "whole", "Nach dem Ausbessern ist alles ganz");
  equal(demolish(me, town, house), "demolish", "Abreißen lassen");
  equal(town.buildings.length, 1, "Das Haus gehört beim Abriss noch zur Siedlung");
  await finish(finishNow(town, town.sites[0]));
  const box = bounds(house);
  let left = 0;
  for (let i = 0; i < p.n; i++) if (p.y[i] > 0 && dimension.getBlock(spot(house, [p.x[i], p.y[i], p.z[i]])).typeId === p.piece(i).id && !p.piece(i).air) left++;
  equal(left, 0, `Vom abgerissenen Haus stehen noch Blöcke (${JSON.stringify(box)})`);
  // Steuern und Stimmung
  setTax(town, "crushing");
  town.rule.day = today() - 1;
  const mood = town.rule.mood;
  newDay(town);
  equal([town.rule.treasury, town.rule.mood], [town.people.length * 4, mood - 6], "Steuern und Stimmung am nächsten Morgen");
  // Zuzug
  equal(outlook(town).state, "no_bed", "Ohne Bett kein Zuzug");
  void settleIn, field;
  // Spielleiter
  answers(me, ["kaw.town.admin", "kaw.town.admin.tier", "tier.hamlet"]);
  await openAdmin(me);
  await wait(10);
  equal([tier(town), town.people.length], [1, 4], "Stufe gesetzt");
  answers(me, ["kaw.town.admin.supply"]);
  await townAdmin(me);
  ok(sum(town).stock[1] >= 896 && countItem(town, "minecraft:bread") >= 128, `Versorgt: ${sum(town).stock}`);
  // Aufstand
  await wait(30);
  ok(rise(town), "Kein Aufstand trotz vier Leuten");
  await wait(40);
  ok(citizensOf(town).filter(b => b.doing === "aufstand").length >= 2, "Niemand macht beim Aufstand mit");
  setTax(town, "none");
  await wait(40);
  ok(!town.rule.rebels.length && citizensOf(town).every(b => b.doing !== "aufstand"), "Ohne Steuern geht der Aufstand weiter");
  void bodyOfPerson;
  endTown(town);
}, { seconds: 75 });
