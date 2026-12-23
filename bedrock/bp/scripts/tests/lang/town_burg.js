// Drei Baumeister auf einer Großbaustelle: erst die lange Halle (drei Abschnitte), dann einzelne Abschnitte der Königsburg – ein bewohnter, einer mit Wasser –,
// jeder in einer anderen Richtung. Kommen sie voran, bleibt nichts aus, stehen Betten, Fackeln und Wasser richtig? (Läuft nur, wenn man sie nennt.)
import { BlockVolume, system, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { hall, sweep, wrongIn } from "../lib/halle.js";
import { endTown, newTown, storage } from "../lib/siedlung.js";
import { forget } from "../../town/architect.js";
import { rescues } from "../../town/catchup.js";
import { citizensOf, spawnCitizen } from "../../town/citizens.js";
import { spot, stands } from "../../town/plans.js";
import { CASTLE, castle } from "../../town/royal.js";
import { startSite } from "../../town/sites.js";
import { today } from "../../town/state.js";
import { workOf } from "../../town/work.js";

const say = text => console.warn(`[KAW] ${text}`);
probe("town_burg", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 14, z: at.z + 0.5 } });
  me.addEffect("slow_falling", 20000, { amplifier: 0, showParticles: false });
  world.setTimeOfDay(1200);
  dimension.runCommand(`fill ${at.x - 27} ${at.y - 5} ${at.z - 27} ${at.x + 27} ${at.y - 1} ${at.z + 27} stone`);
  const id = await hall(me, dimension, at, wait);
  sweep(dimension, at, 27);
  const town = newTown(me, dimension, { x: at.x + 24, y: at.y, z: at.z + 24 });
  for (let i = 0; i < 2; i++) storage(town, dimension, { x: at.x + 23 - i, y: at.y, z: at.z + 26 }, [...Array(9).fill(["oak_log", 64]), ...Array(14).fill(["cobblestone", 64]), ["iron_ingot", 64], ["iron_ingot", 64], ["kingdomsatwar:throne", 1]]);
  for (let i = 0; i < 3; i++) spawnCitizen(town, "builder").fed = today() + 5;
  await wait(20);
  /** Lässt sie bauen, bis `done()` stimmt; gibt die Ticks zurück. */
  const build = async (name, done, most) => {
    const site = town.sites[0], start = system.currentTick;
    let last = "", since = start, longest = 0, where = "";
    while (!done() && system.currentTick - start < most) {
      await wait(5);
      world.setTimeOfDay(3000);
      const work = workOf(town, site), state = `${work.part} ${site.n} ${work.done.size} ${work.clear?.length}`;
      if (state !== last) last = state, since = system.currentTick;
      else if (system.currentTick - since > longest) {
        longest = system.currentTick - since;
        where = `${work.part}: ${site.n}+${work.done.size}/${work.total}, Front ${work.front.slice(0, 3).map(f => `${work.piece(f.i)?.id} ${f.x - at.x} ${f.y - at.y} ${f.z - at.z} m${f.m}`)}; ${citizensOf(town).map(b => `${b.doing} ${b.phase} ${b.idle ?? ""} bei ${(b.entity.location.x - at.x).toFixed(1)} ${(b.entity.location.y - at.y).toFixed(1)} ${(b.entity.location.z - at.z).toFixed(1)} mit ${b.me.mat}`).join(" | ")}`;
      }
    }
    const ticks = system.currentTick - start;
    say(`${name}: ${done() ? "fertig" : "NICHT fertig"} nach ${ticks} Ticks, längste Pause ${longest}${longest > 300 || !done() ? ` (${where})` : ""}, angeschoben ${rescues.count}`);
    ok(done(), `${name}: nicht fertig nach ${ticks} Ticks (${where})`);
    return ticks;
  };
  const hallSite = startSite(town, { type: "custom", d: 0, plan: id, r: 1, at: [at.x, at.y, at.z] });
  await build("Halle", () => !town.sites.includes(hallSite), 2600);
  if (town.buildings.length) {
    const bad = wrongIn(dimension, town.buildings[0]);
    ok(!bad.length, `Halle: ${bad.length} Abweichungen: ${bad.slice(0, 5).join(" | ")}`);
  }
  town.buildings.length = town.sites.length = 0;
  sweep(dimension, at, 23);                                               // (Banner und Lager stehen weiter außen)

  // ---- die Königsburg: der Abschnitt mit den meisten Betten und Türen und der mit dem meisten Wasser (keiner zu groß)
  const plan = castle(), counts = plan.parts.map((part, k) => {
    const sheet = part.n > 300 && part.n < 1700 ? part.sheet() : { n: 0 };
    let beds = 0, water = 0;
    for (let i = 0; i < sheet.n; i++) beds += sheet.piece(i).mates ? 1 : 0, water += sheet.piece(i).id === "minecraft:water" ? 1 : 0;
    return { k, beds, water };
  });
  await wait(5);
  const best = what => counts.reduce((a, b) => (b[what] > a[what] ? b : a)).k;
  for (const [name, k, r] of [["bewohnt", best("beds"), 3], ["Wasser", best("water"), 2]]) {
    const { corner: [x, z] } = plan.parts[k], middle = spot({ at: [0, 0, 0], r }, [x + 8, 0, z + 8]), site = startSite(town, { type: "custom", d: 0, plan: CASTLE, r, at: [at.x - 4 - middle.x, at.y, at.z - 4 - middle.z] });
    site.part = k;
    const work = workOf(town, site), { sheet } = work;
    say(`${name}: Abschnitt ${k}, ${sheet.n} Blöcke, Betten und Türen ${counts[k].beds}, Wasser ${counts[k].water}, braucht ${plan.parts[k].need}, Fortschritt der Burg ${(work.fraction * 100).toFixed(1)} %`);
    await build(`Burg, ${name}`, () => site.part !== k, 3400);
    town.sites.length = 0;
    await wait(30);
    const bad = [];
    for (let i = 0; i < sheet.n; i++) {
      const block = dimension.getBlock(spot(site, [sheet.x[i], sheet.y[i], sheet.z[i]])), piece = sheet.piece(i);
      if (block && !stands(block, piece, r)) bad.push(`${piece.id}${JSON.stringify(piece.permutation(r).getAllStates())} ist ${block.typeId} bei ${sheet.x[i]} ${sheet.y[i]} ${sheet.z[i]}`);
    }
    say(`${name}: ${bad.length} Abweichungen ${bad.slice(0, 3).join(" | ")}`);
    ok(bad.length <= 3, `${name}: ${bad.length} Abweichungen: ${bad.slice(0, 6).join(" | ")}`);
    for (let y = at.y - 5; y < at.y + 45; y += 8) dimension.fillBlocks(new BlockVolume({ x: at.x - 27, y, z: at.z - 27 }, { x: at.x + 20, y: Math.min(at.y + 44, y + 7), z: at.z + 20 }), "minecraft:air");
    dimension.runCommand(`fill ${at.x - 27} ${at.y - 5} ${at.z - 27} ${at.x + 27} ${at.y - 1} ${at.z + 27} stone`);
  }
  endTown(town);
  forget(id);
  dimension.runCommand(`fill ${at.x - 27} ${at.y - 5} ${at.z - 27} ${at.x + 27} ${at.y - 1} ${at.z + 27} air`);
  sweep(dimension, at, 27);
  dimension.runCommand(`fill ${at.x - 16} ${at.y - 1} ${at.z - 16} ${at.x + 16} ${at.y - 1} ${at.z + 16} stone`);
  dimension.runCommand("kill @e[type=item]");
}, { seconds: 420 });
