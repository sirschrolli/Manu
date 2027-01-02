// Großbaustellen: Stimmt jeder Abschnitt der Königsburg, und gibt es jeden ihrer Blöcke in jeder Drehung? Eine lange Halle wird vermessen, in Abschnitten
// wieder aufgebaut (gedreht), steht genau wie das Vorbild – und eine halb fertige verschwindet ganz, wenn man sie aufgibt.
import { BlockVolume, ItemStack, system } from "@minecraft/server";
import { answers, probe } from "./lib/probe.js";
import { hall, sweep, wrongIn } from "./lib/halle.js";
import { endTown, newTown } from "./lib/siedlung.js";
import { job } from "../core/time.js";
import { copy, forget } from "../town/architect.js";
import { cover } from "../town/areas.js";
import { bounds, plan } from "../town/plans.js";
import { castle } from "../town/royal.js";
import { cancelSite, startSite } from "../town/sites.js";
import { openTown } from "../town/windows.js";
import { finishNow, lack, workOf } from "../town/work.js";

const say = text => console.warn(`[KAW] ${text}`);
probe("town_great", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 6, z: at.z + 0.5 } });
  // ---- die Königsburg
  const royal = castle(), need = [0, 0, 0], pieces = new Set(), shout = console.error;
  let blocks = 0, columns = 0, outside = 0, errors = 0, slowest = 0;
  console.error = (...words) => (errors++, shout(...words));
  for (let k = 0; k < royal.parts.length; k++) {
    const start = Date.now(), part = royal.parts[k], sheet = part.sheet();
    slowest = Math.max(slowest, Date.now() - start);
    part.need.forEach((n, m) => (need[m] += n));
    columns += sheet.foot.length;
    if (sheet.n !== part.n) outside++;
    for (let i = 0; i < sheet.n; i++) {
      const piece = sheet.piece(i);
      if (!piece.air) blocks++;
      if (sheet.x[i] < royal.box[0] || sheet.x[i] > royal.box[3] || sheet.y[i] < royal.box[1] || sheet.y[i] > royal.box[4] || sheet.z[i] < royal.box[2] || sheet.z[i] > royal.box[5]) outside++;
      if (!pieces.has(piece)) for (let r = 0; r < 4; r++) pieces.add(piece), piece.permutation(r);
    }
    if (k % 6 === 5) await wait(1);
  }
  console.error = shout;
  say(`Königsburg: ${royal.parts.length} Abschnitte, ${blocks} Blöcke, ${pieces.size} verschiedene, ${columns} Säulen, längstes Aufschlagen ${slowest} ms`);
  equal(blocks, royal.n, "Blöcke der Königsburg");
  equal(need, royal.cost, "Baustoffe der Königsburg");
  equal(outside, 0, "Stellen außerhalb");
  equal(errors, 0, "Blöcke, die es nicht gibt");
  equal(royal.precious, [["kingdomsatwar:throne", 1]], "Kostbares");
  ok(copy(me, "royal"), "Keine Abschrift der Königsburg");

  // ---- die Halle
  dimension.runCommand(`fill ${at.x - 26} ${at.y - 1} ${at.z - 26} ${at.x + 26} ${at.y - 1} ${at.z + 26} stone`);
  me.getComponent("minecraft:inventory").container.addItem(new ItemStack("minecraft:paper", 4));
  const id = await hall(me, dimension, at, wait), own = id && plan("custom", 0, id);
  if (!ok(own, "Kein Plan")) return;
  equal(own.parts?.map(p => p.corner[0]), [-21, -5, 11], "Abschnitte");
  equal(own.beds.length, 1, "Betten");
  const model = wrongIn(dimension, { type: "custom", d: 0, plan: id, r: 0, at: [at.x, at.y, at.z] });
  ok(!model.length, `Das Vorbild weicht ab: ${model.slice(0, 4).join(" | ")}`);
  say(`Halle: ${own.parts.map(p => `${p.n} (${p.need})`).join(", ")}, zusammen ${own.cost}`);
  equal(own.parts.reduce((sum, p) => sum.map((n, m) => n + p.need[m]), [0, 0, 0]), own.cost, "Baustoffe");
  sweep(dimension, at);
  const town = newTown(me, dimension, { x: at.x + 16, y: at.y, z: at.z + 16 });
  for (const r of [1, 2]) {
    const site = startSite(town, { type: "custom", d: 0, plan: id, r, at: [at.x, at.y, at.z] });
    ok(site.fast, "Eine Großbaustelle beginnt abschnittsweise");
    equal([...lack(town, site)], own.cost, "Es fehlt");
    if (r === 1) {
      cover(town);
      answers(me, ["gui.kingdomsatwar.town.projects", "Halle", "kaw.town.back", "kaw.town.back", null]);
      await openTown(me, town);
    }
    job(finishNow(town, site), "Probe");
    for (let i = 0; i < 60 && town.sites.includes(site); i++) await wait(5);
    await wait(20);
    const built = town.buildings[0], bad = built ? wrongIn(dimension, built) : ["kein Gebäude"];
    ok(!bad.length, `Drehung ${r}: Der Nachbau weicht ab: ${bad.slice(0, 5).join(" | ")}`);
    const box = bounds({ type: "custom", d: 0, plan: id, r, at: [at.x, at.y, at.z] });
    let spilled = 0;
    for (const _ of dimension.getBlocks(new BlockVolume({ x: box.x0, y: box.y0, z: box.z0 }, { x: box.x1, y: box.y1, z: box.z1 }), { includeTypes: ["minecraft:flowing_water"] }, true).getBlockLocationIterator()) spilled += _ ? 1 : 0;
    equal(spilled, 0, "Ausgelaufenes Wasser");
    town.buildings.length = 0;
    sweep(dimension, at);
  }
  // ---- aufgegeben, als der zweite Abschnitt halb stand: Es bleibt nichts zurück
  const site = startSite(town, { type: "custom", d: 0, plan: id, r: 0, at: [at.x, at.y, at.z] }), work = workOf(town, site);
  for (let part = 0; part < 2; part++) {
    while (!work.clear) for (const _ of work.survey()) if (_) say(_);
    work.sweep();
    for (let i = 0; i < work.total * (part ? 0.5 : 1); i++) work.apply(i, false);
    if (!part) work.next();
    await wait(2);
  }
  ok(site.part === 1 && work.fraction > 0.35 && work.fraction < 0.65, `Fortschritt ${site.part} ${work.fraction}`);
  equal(cancelSite(me, town, site), "clearing", "Aufgeben");
  const rest = town.sites[0];
  equal([rest.kind, rest.part, rest.from], ["clear", 1, 1], "Der Rest");
  job(finishNow(town, rest), "Probe");
  for (let i = 0; i < 60 && town.sites.length; i++) await wait(5);
  await wait(10);
  let left = 0;
  for (let x = -22; x <= 23; x++) for (let z = -5; z <= 5; z++) for (let y = 0; y < 6; y++) if (!dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + z }).isAir) left++;
  equal([town.sites.length, left], [0, 0], "Baustellen und Blöcke danach");
  endTown(town);
  forget(id);
  dimension.runCommand(`fill ${at.x - 26} ${at.y - 1} ${at.z - 26} ${at.x + 26} ${at.y - 1} ${at.z + 26} air`);
  dimension.runCommand(`fill ${at.x - 16} ${at.y - 1} ${at.z - 16} ${at.x + 16} ${at.y - 1} ${at.z + 16} stone`);
  dimension.runCommand("kill @e[type=item]");
  await system.waitTicks(2);
}, { seconds: 90 });
