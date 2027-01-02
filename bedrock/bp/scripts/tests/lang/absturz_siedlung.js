// Baut der Baumeister weiter – nach Abmelden, Neustart und Absturz? Eine kleine Siedlung mit zwei Baustellen; der Server hält einmal ordentlich an und
// stirbt einmal mitten im Bau (kill -9, tools/bds.sh). Danach müssen dieselben Leute da sein (keiner doppelt), derselbe Bau weitergehen, und der zweite
// darf erst beginnen, wenn der erste steht. Läuft nur, wenn man sie nennt: --proben absturz_siedlung
import { StructureSaveMode, system, world } from "@minecraft/server";
import { newTown, storage } from "../lib/siedlung.js";
import { probe } from "../lib/probe.js";
import { CITIZEN, citizensOf, spawnCitizen } from "../../town/citizens.js";
import { absent } from "../../town/tick.js";
import { startSite } from "../../town/sites.js";
import { signed } from "../../town/signs.js";
import { today, towns } from "../../town/state.js";
import { stock } from "../../town/storage.js";
import { lack, workOf } from "../../town/work.js";

// In welcher Runde wir sind, darf den Absturz nicht vergessen – das kann nur ein Bauwerk (es steht sofort auf der Platte).
const ROUND = "kaw:siedlung_runde_", BAD = "kaw:siedlung_schlecht_", STEPS = "kaw:siedlung_stand_";
const markers = start => world.structureManager.getWorldStructureIds().filter(name => name.startsWith(start));
const note = name => world.structureManager.get(name) ?? world.structureManager.createEmpty(name, { x: 1, y: 1, z: 1 }, StructureSaveMode.World);
const say = text => console.warn(`[KAW] ${text}`);

probe("Siedlung: Neustart und Absturz", async ({ ok, player, dimension, at, wait }) => {
  const phase = markers(ROUND).length, base = { x: at.x + 34, y: at.y, z: at.z };
  const { me } = await player({ mode: "Creative", at: { x: at.x + 26.5, y: at.y + 10, z: at.z + 0.5 } });
  for (let i = 0; i < 100 && !dimension.isChunkLoaded({ x: base.x + 10, y: base.y, z: base.z }); i++) await wait(5);
  await wait(40);
  const check = (good, text) => {
    say(`BEFUND ${good ? "gut" : "SCHLECHT"} (Runde ${phase}): ${text}`);
    if (!good) note(`${BAD}${phase}_${Math.floor(Math.random() * 1e6)}`);
  };
  const state = town => `${town.sites.map(s => `${s.type}/${s.d} ${s.n}+${workOf(town, s).done.size}`)}, fertig ${town.buildings.map(b => `${b.type}/${b.d}`)}, Lager ${stock(town)}`;
  const progress = town => (town.sites[0] ? town.sites[0].n + workOf(town, town.sites[0]).done.size : 1e6);
  // (fehlt am ersten Haus der Stein, bauen sie derweil am zweiten: Beim Nachholen zählt, was sie zusammen geschafft haben)
  const whole = town => town.buildings.length * 754 + town.sites.reduce((sum, site) => sum + site.n + workOf(town, site).done.size, 0);

  if (!phase) {
    world.setAbsoluteTime(24000 * 3 + 1000);
    for (let y = base.y - 5; y < base.y; y++) dimension.runCommand(`fill ${base.x - 16} ${y} ${base.z - 12} ${base.x + 13} ${y} ${base.z + 34} ${y === base.y - 1 ? "grass_block" : "stone"}`);
    const town = newTown(me, dimension, { x: base.x - 12, y: base.y, z: base.z }, "Neustadt");
    storage(town, dimension, { x: base.x - 12, y: base.y, z: base.z + 2 }, [...Array(9).fill(["oak_planks", 64]), ...Array(3).fill(["cobblestone", 64]), ["iron_ingot", 6]]);
    for (const job of ["builder", "builder", "farmer"]) spawnCitizen(town, job).fed = today() + 3;
    startSite(town, { type: "house", d: 8, r: 0, at: [base.x, base.y, base.z] });
    startSite(town, { type: "house", d: 3, r: 2, at: [base.x, base.y, base.z + 22] });
    await wait(420);
    check(progress(town) > 20, `gebaut: ${state(town)}`);
    note(`${STEPS}${progress(town)}`);
    note(`${ROUND}0`);
    await wait(60);
    say("NEUSTART");
    return wait(400);
  }
  // die Siedlung ist noch da, mit denselben Leuten
  const town = towns()[0];
  if (!town) return void check(false, "Die Siedlung ist fort");
  for (let i = 0; i < 40 && citizensOf(town).length < 3; i++) await wait(5);
  await wait(20);
  const bodies = dimension.getEntities({ type: CITIZEN }).length;
  check(town.people.length === 3 && citizensOf(town).length === 3 && bodies === 3, `${town.people.length} Leute, ${citizensOf(town).length} mit Kopf, ${bodies} Wesen`);
  const saved = Math.max(...markers(STEPS).map(name => Number(name.slice(STEPS.length)))), start = progress(town);
  const order = () => !(town.sites.length === 2 && (town.sites[1].n > 0 || town.sites[1].cleared));
  check(phase === 1 ? start >= saved - 5 : start > 0 && order(), `Baustand ${start} (vor dem Ende ${saved}): ${state(town)}`);
  for (const p of town.people) p.fed = today() + 3;
  if (phase === 1) {
    await wait(400);
    check(progress(town) > start + 15 && order(), `baut weiter: von ${start} auf ${progress(town)}`);
    // Abgemeldet: sechstausend Ticks vergehen, ohne dass die Siedlung läuft – beim Zurückkommen wird nachgeholt
    const before = whole(town), clock = world.getAbsoluteTime();
    world.setAbsoluteTime(clock - clock % 24000 + 24000 + 500);
    for (const p of town.people) p.fed = today() + 3;
    town.active = world.getAbsoluteTime();
    await wait(40);
    world.setAbsoluteTime(world.getAbsoluteTime() + 3000);
    absent(town);                                  // (sonst gälte es als Sprung der Uhr, wie wenn jemand schläft: tick.js)
    await wait(160);
    const caught = whole(town) - before;
    check(caught > 150, `nachgeholt: ${caught} Schritte (von ${before}): ${state(town)}`);
    note(`${STEPS}${progress(town)}`);
    note(`${ROUND}1`);
    await wait(60);
    say("ABSTURZ");
    return wait(400);
  }
  // nach dem Absturz: der erste Bau wird fertig, erst dann der zweite angefangen
  let good = true;
  const begun = system.currentTick;
  while (!town.buildings.some(b => b.d === 8) && system.currentTick - begun < 4000) {
    await wait(10);
    world.setTimeOfDay(3000);
    good &&= order();
  }
  check(town.buildings.some(b => b.d === 8) && good, `erst der eine Bau, dann der andere (${system.currentTick - begun} Ticks): ${state(town)}`);
  // für den zweiten fehlt es: Er sagt, was
  storage(town, dimension, { x: base.x - 12, y: base.y, z: base.z + 2 }, []);
  const second = town.sites[0];
  for (const box = dimension.getBlock({ x: base.x - 12, y: base.y, z: base.z + 2 }).getComponent("minecraft:inventory").container; box.emptySlotsCount < box.size;) box.clearAll();
  for (const p of town.people) delete p.mat;
  for (let i = 0; i < 80 && !signed(`lack ${town.id}`); i++) await wait(10);
  check(second?.wait !== undefined && signed(`lack ${town.id}`), `wartet auf Baustoff ${second?.wait}, es fehlt ${second && lack(town, second)}`);
  ok(!markers(BAD).length, `${markers(BAD).length} Befunde schlecht (oben im Protokoll)`);
  for (const body of citizensOf(town)) body.entity.remove();
}, { seconds: 420 });
