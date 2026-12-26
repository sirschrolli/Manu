// Wo bleibt dem Baumeister die Zeit? Zwei Baumeister bauen ein Haus; die Probe schreibt mit, wie lange jeder geht, klettert, holt und setzt, und
// meldet jede Pause ohne gesetzten Block. Läuft nur, wenn man sie nennt: --proben town_builder
import { system, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { endTown, newTown, storage } from "../lib/siedlung.js";
import { bodyOf } from "../../core/mind.js";
import { course, tally as steps, trouble, walking } from "../../core/walk.js";
import { citizensOf, spawnCitizen } from "../../town/citizens.js";
import { rescues } from "../../town/catchup.js";
import { tally } from "../../town/jobs/builder.js";
import { startSite } from "../../town/sites.js";
import { today } from "../../town/state.js";
import { workOf } from "../../town/work.js";

const say = text => console.warn(`[KAW] ${text}`);
const HOUSES = [["house", 8, 0], ["house", 3, 1], ["tavern", 1, 2], ["smithy", 1, 3]];
// Zum Schluss Feierabend mitten im Bau: Er klettert herunter, statt von oben zu verschwinden

probe("town_builder", async ({ ok, player, dimension, at, wait }) => {
  world.setTimeOfDay(1000);
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 14, z: at.z + 0.5 } });
  await wait(60);
  for (let y = at.y - 6; y < at.y; y++) dimension.runCommand(`fill ${at.x - 40} ${y} ${at.z - 40} ${at.x + 40} ${y} ${at.z + 40} ${y === at.y - 1 ? "grass_block" : "stone"}`);
  const town = newTown(me, dimension, { x: at.x - 12, y: at.y, z: at.z }, "Bauhof");
  for (let i = 0; i < 2; i++) {
    const p = spawnCitizen(town, "builder");
    if (p) p.fed = today() + 5;
  }
  await wait(30);
  trouble.tell = (walk, what) => say(`Mühe: ${what}, von ${JSON.stringify(walk.from ?? walk.entity.location)} nach ${JSON.stringify(walk.to)}, ${walk.reached}`);
  rescues.tell = () => say("angeschoben");
  for (const [type, d, r] of HOUSES) {
    world.setTimeOfDay(1000);
    const shelf = HOUSES.findIndex(h => h[0] === type && h[1] === d);
    storage(town, dimension, { x: at.x - 12 + shelf, y: at.y, z: at.z + 2 }, [["iron_ingot", 64], ...Array(12).fill(["cobblestone", 64]), ...Array(14).fill(["oak_planks", 64])]);
    const site = startSite(town, { type, d, r, at: [at.x + 6, at.y, at.z] }), work = workOf(town, site), start = system.currentTick, from = { ...tally }, time = {};
    let last = -1, since = start, longest = 0, told = 0;
    while (town.sites.includes(site) && system.currentTick - start < 6000) {
      await wait(2);
      world.setTimeOfDay(1000);
      for (const body of citizensOf(town)) time[body.phase ?? "?"] = (time[body.phase ?? "?"] ?? 0) + 2;
      const now = work.site.n * 1000 + work.done.size + (work.clear?.length ?? 0) * 0.001;
      if (now !== last) longest = Math.max(longest, system.currentTick - since), last = now, since = system.currentTick, told = 0;
      else if (system.currentTick - since > 80 * (told + 1)) {
        told++;
        say(`Pause seit ${system.currentTick - since} bei ${work.site.n}+${work.done.size}/${work.total}, Front ${work.front.slice(0, 2).map(f => `${f.i}@${f.x - site.at[0]} ${f.y - site.at[1]} ${f.z - site.at[2]} ${work.piece(f.i)?.id.slice(10)}`)}: ` + citizensOf(town).map(b => {
          const p = b.entity.location, c = course(b.entity);
          return `${b.phase} bei ${(p.x - site.at[0]).toFixed(1)} ${(p.y - site.at[1]).toFixed(1)} ${(p.z - site.at[2]).toFixed(1)}${walking(b.entity) ? ` geht nach ${(c.to.x - site.at[0]).toFixed(1)} ${(c.to.y - site.at[1]).toFixed(1)} ${(c.to.z - site.at[2]).toFixed(1)} Punkt ${c.index}/${c.points?.length} erreichbar ${c.reached} sucht ${!!c.pending} verloren ${c.lost && system.currentTick - c.lost} steht ${c.stuck}` : ""}`;
        }).join(" | "));
      }
    }
    const took = system.currentTick - start;
    say(`${type}/${d}: ${work.total} Schritte in ${took} Ticks (${(took / work.total).toFixed(1)} je Schritt), längste Pause ${longest}, ${JSON.stringify(Object.fromEntries(Object.entries(tally).map(([k, n]) => [k, n - from[k]])))}, Zeit ${JSON.stringify(time)}`);
    ok(!town.sites.includes(site), `${type}/${d} wird nicht fertig (${work.fraction})`);
    ok(longest < 400, `${type}/${d}: ${longest} Ticks lang kein Block`);   // (beide zugleich am Lager und zurück: gut zweihundert)
    for (let y = at.y; y < at.y + 30; y += 6) dimension.runCommand(`fill ${at.x - 6} ${y} ${at.z - 14} ${at.x + 20} ${Math.min(y + 5, at.y + 30)} ${at.z + 14} air`);
    dimension.runCommand(`fill ${at.x - 6} ${at.y - 6} ${at.z - 14} ${at.x + 20} ${at.y - 2} ${at.z + 14} stone`);
    dimension.runCommand(`fill ${at.x - 6} ${at.y - 1} ${at.z - 14} ${at.x + 20} ${at.y - 1} ${at.z + 14} grass_block`);
    town.buildings.length = 0;
    await wait(20);
  }
  // Feierabend oben auf dem Bau
  storage(town, dimension, { x: at.x - 8, y: at.y, z: at.z + 2 }, [...Array(12).fill(["cobblestone", 64]), ...Array(14).fill(["oak_planks", 64])]);
  world.setTimeOfDay(1000);
  startSite(town, { type: "house", d: 8, r: 0, at: [at.x + 6, at.y, at.z] });
  const high = () => citizensOf(town).filter(b => b.entity.location.y > at.y + 2.5);
  for (let i = 0; i < 1500 && high().length < 1; i++) await wait(2);
  await wait(20);
  world.setTimeOfDay(11500);
  let jumped = 0, before = new Map(citizensOf(town).map(b => [b.id, b.entity.location]));
  for (let i = 0; i < 160; i++) {
    await wait(1);
    for (const b of citizensOf(town)) {
      const p = b.entity.location, q = before.get(b.id);
      if (Math.hypot(p.x - q.x, p.y - q.y, p.z - q.z) > 2) jumped++;
      before.set(b.id, p);
    }
  }
  ok(!high().length && !jumped, `Zum Feierabend: ${high().length} noch oben, ${jumped} Sprünge`);
  say(`Gehen ${JSON.stringify(steps)}, angeschoben ${rescues.count}-mal`);
  ok(!rescues.count, `Die Baustelle musste ${rescues.count}-mal angeschoben werden`);
  trouble.tell = rescues.tell = undefined;
  endTown(town);
  ok(bodyOf(me) === undefined, "–");
}, { seconds: 900 });
