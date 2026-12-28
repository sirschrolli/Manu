// Sieht und hört man, was die Leute tun? Jeder Block stiebt und klingt nach sich selbst, das Gerüst geht Lage für Lage, beim Fest steigen Funken, wer ankommt, grüßt,
// wer geht, lässt eine kleine Wolke zurück, und über dem Hungrigen steht ein Brot – auch über dem Baumeister, der trotzdem weiterarbeitet.
import { BlockVolume, Dimension, system, world } from "@minecraft/server";
import { job } from "../core/time.js";
import { probe } from "./lib/probe.js";
import { heard, listening } from "./lib/hear.js";
import { endTown, newTown, raise, storage } from "./lib/siedlung.js";
import { build } from "../town/catchup.js";
import { bodyOfPerson, dismiss, recover, spawnCitizen } from "../town/citizens.js";
import { cropsOf, withAge } from "../town/jobs/farmer.js";
import { bounds } from "../town/plans.js";
import { signed } from "../town/signs.js";
import { startSite } from "../town/sites.js";
import { today } from "../town/state.js";
import { toneOf } from "../town/strokes.js";
import { workOf } from "../town/work.js";

/** Was seit dem letzten Leeren an Teilchen kam: { id, at } */
const seen = [];
const watching = run => async test => {
  const { spawnParticle } = Dimension.prototype;
  Dimension.prototype.spawnParticle = function (id, at, ...rest) {
    seen.push({ id, at: { ...at } });
    return spawnParticle.call(this, id, at, ...rest);
  };
  try {
    await run(test);
  } finally {
    Dimension.prototype.spawnParticle = spawnParticle;
  }
};
const near = (list, at, r = 3) => list.filter(one => one.at && Math.hypot(one.at.x - at.x, one.at.y - at.y, one.at.z - at.z) < r);
const kinds = list => JSON.stringify([...list.reduce((all, { id }) => all.set(id, (all.get(id) ?? 0) + 1), new Map())]);
const SCAFFOLD = "kingdomsatwar:builder_scaffold";

probe("siedlung_handwerk", watching(listening(async ({ ok, equal, player, dimension, at, wait }) => {
  world.setTimeOfDay(1500);
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 9, z: at.z + 0.5 } });
  const town = newTown(me, dimension, { x: at.x - 12, y: at.y, z: at.z });
  storage(town, dimension, { x: at.x - 12, y: at.y, z: at.z + 2 }, [...Array(8).fill(["oak_log", 64]), ...Array(12).fill(["cobblestone", 64]), ["iron_ingot", 60], ["bread", 32]]);
  // jeder Block hat seinen Klang
  equal(["minecraft:oak_planks", "minecraft:white_wool", "minecraft:cobblestone", "minecraft:glass", "minecraft:grass_block", "minecraft:lantern"].map(id => toneOf(id, 1)),
    ["dig.wood", "dig.cloth", "dig.stone", "random.glass", "dig.grass", "block.lantern.break"], "Klänge der Blöcke");

  // ankommen: grüne Funken und ein „Ja“
  const builder = spawnCitizen(town, "builder");
  builder.fed = today() + 5;
  let p = bodyOfPerson(builder)?.entity.location ?? { x: at.x - 12, y: at.y, z: at.z };
  await wait(2);
  ok(near(seen, { ...p, y: p.y + 1 }).some(one => one.id === "kingdomsatwar:happy_villager"), `Beim Ankommen keine grünen Funken: ${kinds(seen)}`);
  ok(heard.some(h => /human_(fe)?male\.yes$/.test(h.id)), `Beim Ankommen kein Gruß: ${kinds(heard)}`);

  // bauen: Splitter und Klänge; das Meiste stellt das Nachholen hin, damit er bald aufs Gerüst muss
  const site = startSite(town, { type: "house", d: 8, r: 0, at: [at.x + 3, at.y, at.z] }), work = workOf(town, site), box = bounds(site);
  const room = new BlockVolume({ x: box.x0 - 6, y: box.y0, z: box.z0 - 6 }, { x: box.x1 + 6, y: box.y1 + 6, z: box.z1 + 6 });
  const scaffold = () => [...dimension.getBlocks(room, { includeTypes: [SCAFFOLD] }, true).getBlockLocationIterator()].length;
  const open = () => work.total - site.n - work.done.size;
  seen.length = heard.length = 0;
  for (let i = 0; i < 300 && !near(seen, { x: at.x + 3, y: at.y, z: at.z }, 16).some(one => one.id === "kingdomsatwar:block"); i++) await wait(2);
  const splinters = near(seen, { x: at.x + 3, y: at.y, z: at.z }, 16).filter(one => one.id === "kingdomsatwar:block").length, tones = new Set(heard.filter(h => h.volume === 0.7).map(h => h.id));
  ok(splinters > 0 && [...tones].some(id => /^(place|dig)\./.test(id)), `Beim Bauen stiebt oder klingt nichts: ${kinds(seen)} ${[...tones]}`);
  job(build(town, Math.max(0, Math.floor(open() * 0.75))));
  let most = 0;
  for (let i = 0; i < 600 && most < 3 && town.sites.includes(site); i++) await wait(2), i % 5 || (most = Math.max(most, scaffold()));
  ok(most >= 3, `Er brauchte kein Gerüst (${most} Lagen, noch ${open()} Schritte)`);
  ok(heard.some(h => h.id === "block.scaffolding.place"), `Das Gerüst klingt nicht nach Gerüst: ${kinds(heard)}`);
  job(build(town, Math.max(0, open() - 8)));
  // das Gerüst kommt Lage für Lage wieder weg
  const levels = [];
  seen.length = heard.length = 0;
  for (let i = 0; i < 1500 && town.sites.includes(site); i++) {
    await wait(1);
    if (!work.finished) continue;
    const now = scaffold();
    if (now !== levels.at(-1)) levels.push(now);
  }
  console.warn(`[KAW] Gerüst nach dem letzten Block: ${levels.join(" → ")}`);
  ok(!town.sites.includes(site), `Das Haus wird nicht fertig (noch ${open()} Schritte, ${bodyOfPerson(builder)?.phase})`);
  equal(scaffold(), 0, "Gerüst, das stehen bleibt");
  ok(levels[0] > 0 && heard.some(h => h.id === "block.scaffolding.break"), `Das Gerüst verschwindet lautlos: ${levels} ${kinds(heard)}`);
  ok(levels[0] <= 10 || levels.length > 2, `Das Gerüst verschwindet auf einen Schlag: ${levels}`);
  // fertig: Glocke, grüne Funken, Feuerwerksfunken
  for (const id of ["kingdomsatwar:firework", "kingdomsatwar:happy_villager"]) ok(seen.some(one => one.id === id), `Zum Fest fehlt ${id}: ${kinds(seen)}`);
  ok(heard.some(h => h.id === "block.bell.hit"), "Zum Fest läutet keine Glocke");

  // ernten: Es stiebt von der Pflanze
  const field = await raise(town, { type: "field", d: 0, r: 0, at: [at.x - 9, at.y, at.z + 12] }, wait), farmer = spawnCitizen(town, "farmer");
  farmer.fed = today() + 5;
  for (const c of cropsOf(field)) {
    const block = dimension.getBlock(c);
    if (block.typeId === c.piece.id) block.setPermutation(withAge(block.permutation, 7));
  }
  seen.length = heard.length = 0;
  for (let i = 0; i < 300 && !Object.keys(farmer.bag ?? {}).length; i++) await wait(2);
  p = bodyOfPerson(farmer).entity.location;
  ok(near(seen, p, 5).some(one => one.id === "kingdomsatwar:block") && heard.some(h => h.id === "dig.grass" && h.pitch === 0.8), `Die Ernte stiebt nicht: ${kinds(near(seen, p, 5))} ${kinds(heard)}`);

  // wer verletzt ist, kommt am Tag langsam zu Kräften – solange er satt ist und ihn zehn Sekunden lang nichts getroffen hat
  const own = bodyOfPerson(farmer), life = own.entity.getComponent("minecraft:health"), gain = change => {
    life.setCurrentValue(10);
    change();
    recover(town);
    const now = life.currentValue;
    own.struck = undefined;
    farmer.hungry = false;
    return now;
  };
  equal([gain(() => undefined), gain(() => (own.struck = system.currentTick)), gain(() => (farmer.hungry = true))], [10.25, 10, 10], "Erholung: satt, eben getroffen, hungrig");
  life.resetToMaxValue();

  // Hunger zeigt auch, wer weiterarbeitet
  farmer.hungry = builder.hungry = true;
  farmer.fed = builder.fed = today() - 1;
  dimension.getBlock({ x: at.x - 12, y: at.y, z: at.z + 2 }).getComponent("minecraft:inventory").container.clearAll();
  const chest = [farmer, builder].map(one => `woe ${bodyOfPerson(one).id}`);
  for (let i = 0; i < 200 && !chest.every(signed); i++) await wait(2);
  ok(chest.every(signed), `Über Bauer und Baumeister steht kein Brot: ${chest.map(signed)}`);

  // gehen: eine kleine helle Wolke
  p = bodyOfPerson(farmer).entity.location;
  seen.length = 0;
  dismiss(town, farmer);
  await wait(2);
  ok(near(seen, { ...p, y: p.y + 1 }).some(one => one.id === "kingdomsatwar:poof"), `Beim Abschied keine Wolke: ${kinds(seen)}`);
  endTown(town);
  // (Haus und Feld fort, der Boden wieder eben: Die nächste Probe baut an derselben Stelle)
  for (const [y0, y1, id] of [[0, 14, "air"], [-1, -1, "stone"]]) dimension.runCommand(`fill ${at.x - 20} ${at.y + y0} ${at.z - 8} ${at.x + 12} ${at.y + y1} ${at.z + 24} ${id}`);
  dimension.runCommand("kill @e[type=item]");
})), { seconds: 200 });
