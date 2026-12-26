// Eine Siedlung gründen, ein Lager einrichten, einen Baumeister anheuern und ein Haus bauen lassen.
import { ItemStack, system, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { endTown } from "./lib/siedlung.js";
import { give, total } from "../core/coins.js";
import { bodyOfPerson, citizensOf, spawnCitizen } from "../town/citizens.js";
import { tally } from "../town/jobs/builder.js";
import { bounds, plan, planOf, spot, stands } from "../town/plans.js";
import { check, placeSite } from "../town/sites.js";
import { ownTown, P } from "../town/state.js";
import { stock } from "../town/storage.js";
import { signed } from "../town/signs.js";
import { lack, workOf } from "../town/work.js";
import { tally as steps } from "../core/walk.js";

// true: ein ganzes Haus Block für Block, samt Warten auf Holz und der ersten Nacht (vier Minuten; am 22.12.2026 fehlerfrei: 646 Blöcke in 4.660 Ticks)
const LONG = false;

probe("town", async ({ ok, equal, player, dimension, at, wait }) => {
  world.setTimeOfDay(1000);
  const { me, act } = await player({ at: { x: at.x - 11.5, y: at.y, z: at.z - 12.5 } });
  me.runCommand("clear @s");
  // gründen: das Banner auf den Boden setzen
  const bag = me.getComponent("minecraft:inventory").container;
  bag.setItem(0, new ItemStack("kingdomsatwar:town_banner"));
  await act("useOnBlock", 0, { x: at.x - 12, y: at.y - 1, z: at.z - 14 }, "Up");
  await wait(10);
  const town = ownTown(me.id);
  if (!ok(town, "Das Banner gründet keine Siedlung")) return;
  equal(town.banner, [at.x - 12, at.y, at.z - 14], "Ort des Banners");
  ok(dimension.getBlock({ x: at.x - 12, y: at.y + 1, z: at.z - 14 }).typeId === "kingdomsatwar:town_banner", "Die obere Hälfte des Banners fehlt");
  // Lager: zwei Truhen neben dem Banner
  for (const [dx, goods] of [[2, [["oak_planks", 64], ["oak_log", 64], ["oak_log", 32]]], [3, [["cobblestone", 64], ["cobblestone", 64], ["cobblestone", 64], ["cobblestone", 64], ["cobblestone", 64], ["iron_ingot", 20], ["bread", 40]]]]) {
    const chest = dimension.getBlock({ x: at.x - 12 + dx, y: at.y, z: at.z - 15 });
    chest.setType("minecraft:barrel");
    for (const [id, n] of goods) chest.getComponent("minecraft:inventory").container.addItem(new ItemStack(`minecraft:${id}`, n));
  }
  await wait(5);
  equal(stock(town), [448, 320, 20], "Baustoffe im Lager");
  // anheuern
  const builder = spawnCitizen(town, "builder");
  ok(builder, "Kein Baumeister");
  await wait(20);
  ok(citizensOf(town).length === 1, `Bürger wach: ${citizensOf(town).length}`);
  // bauen
  give(me, 200);
  const money = total(me), b = { type: "house", d: 8, r: 2, at: [at.x + 3, at.y, at.z + 4] };
  equal(check(town, { ...b, at: [at.x - 10, at.y, at.z - 10] }, dimension), "overlap", "Bauen auf dem Banner");
  equal(check(town, { ...b, at: [at.x + 60, at.y, at.z] }, dimension), "outside", "Bauen außerhalb");
  equal(placeSite(me, b), "placed", "Haus bauen");
  equal(money - total(me), 54, "Preis des Hauses");
  const site = town.sites[0], start = system.currentTick;
  let last = -1, told = start, waited = false;
  while (town.sites.length && system.currentTick - start < (LONG ? 9000 : 900)) {
    await wait(20);
    if (site.wait !== undefined && !waited) {
      // es fehlen ein paar Bretter: Er sagt es und wartet – bis wir welche bringen
      waited = true;
      ok(signed(`lack ${town.id}`) && signed(`lack ${bodyOfPerson(builder).id}`), "Über Banner und Baumeister steht nicht, was fehlt");
      console.warn(`[KAW] ${system.currentTick - start}: wartet auf ${site.wait}, fehlt ${lack(town, site)}`);
      dimension.getBlock({ x: at.x - 10, y: at.y, z: at.z - 15 }).getComponent("minecraft:inventory").container.addItem(new ItemStack("minecraft:oak_planks", 64));
    }
    if (system.currentTick - told >= 400) {
      told = system.currentTick;
      const body = bodyOfPerson(builder), p = body?.entity.location;
      console.warn(`[KAW] ${system.currentTick - start}: ${site.n}/${workOf(town, site).total} ${body?.doing} bei ${p && [p.x - at.x, p.y - at.y, p.z - at.z].map(n => n.toFixed(1))} trägt ${builder.mat} Lager ${stock(town)} ${JSON.stringify(tally)}`);
      if (site.n === last) console.warn(`[KAW]   steht: nächster Schritt ${JSON.stringify(workOf(town, site).at(site.n))} ${workOf(town, site).piece(site.n)?.id}`);
      last = site.n;
    }
  }
  console.warn(`[KAW] Haus: ${town.sites.length ? "nicht fertig" : "fertig"} nach ${system.currentTick - start} Ticks, ${JSON.stringify(tally)}, Wege ${JSON.stringify(steps)}`);
  if (LONG) {
    ok(waited, "Er hätte auf Holz warten müssen (5 zu wenig)");
    ok(!town.sites.length, "Das Haus wird nicht fertig");
    const p = plan("house", 8);
    const wrong = new Map();
    for (let i = 0; i < p.n; i++) {
      const block = dimension.getBlock(spot(b, [p.x[i], p.y[i], p.z[i]]));
      if (!stands(block, p.piece(i), b.r)) wrong.set(`${p.piece(i).id} ist ${block.typeId}`, (wrong.get(`${p.piece(i).id} ist ${block.typeId}`) ?? 0) + 1);
    }
    ok(!wrong.size, `Falsch gebaut: ${JSON.stringify([...wrong])}`);
    equal(town.buildings.length, 1, "Gebäude der Siedlung");
    ok(builder.bed, "Der Baumeister hat kein Bett bekommen");
    let left = 0;
    const box = bounds(b);
    for (let x = box.x0 - 6; x <= box.x1 + 6; x++) for (let y = box.y0; y <= box.y1 + 3; y++) for (let z = box.z0 - 6; z <= box.z1 + 6; z++) if (dimension.getBlock({ x, y, z })?.typeId === "kingdomsatwar:builder_scaffold") left++;
    equal(left, 0, "Gerüste bleiben stehen");
    // Nacht: Er geht ins Bett
    world.setTimeOfDay(12600);
    await wait(400);
    const body = bodyOfPerson(builder), p2 = body.entity.location, bed = P(builder.bed);
    ok(body.resting === 1 && Math.hypot(p2.x - bed.x - 0.5, p2.z - bed.z - 0.5) < 1.2, `Er liegt nicht im Bett, sondern ist bei ${[p2.x - at.x, p2.y - at.y, p2.z - at.z].map(n => n.toFixed(1))} (${body.doing})`);
    world.setTimeOfDay(0);
    await wait(100);
    ok(!body.resting, "Er steht morgens nicht auf");
  }
  void planOf;
  endTown(town);                                                          // (sonst dürfte daneben niemand mehr gründen)
}, { seconds: LONG ? 480 : 90 });
