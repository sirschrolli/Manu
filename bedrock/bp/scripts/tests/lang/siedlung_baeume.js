// Finden die Holzfäller ihre Bäume? Dieselbe Siedlung wie in town_day: Zehnmal wachsen zwölf Eichen irgendwo zwischen den Häusern, und nachgezählt wird, welche davon eine der beiden Hütten
// überhaupt fällen darf (höchstens 24 Blöcke weit, auf niemandes Grund – so auch in Java) und welche der Holzfäller wirklich findet. Danach gehen zwei an die Arbeit.
import { BlockVolume, world } from "@minecraft/server";
import { job } from "../../core/time.js";
import { bodyOfPerson, spawnCitizen } from "../../town/citizens.js";
import { findTree, grow } from "../../town/jobs/lumberjack.js";
import { bounds, inside } from "../../town/plans.js";
import { startSite } from "../../town/sites.js";
import { houseAt, today } from "../../town/state.js";
import { containerAt, countItem, houseChest } from "../../town/storage.js";
import { probe } from "../lib/probe.js";
import { endTown, newTown, raise, storage } from "../lib/siedlung.js";

const HOUSES = [["field", 0], ["field", 1], ["field", 3], ["lumber_hut", 1], ["townhouse", 0], ["mine", 1], ["mine", 1], ["townhouse", 1], ["smithy", 1], ["market", 1], ["tavern", 1], ["lumber_hut", 3], ["glassworks", 1], ["townhouse", 0]];
const RANGE = 24, LOG = "minecraft:oak_log", say = text => console.warn(`[KAW] HOLZ ${text}`), key = p => `${p.x},${p.z}`;

probe("siedlung_baeume", async ({ equal, ok, player, dimension, at, wait }) => {
  world.setTimeOfDay(1000);
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 12, z: at.z + 0.5 } });
  await wait(100);
  for (let y = at.y - 6; y < at.y; y++) dimension.runCommand(`fill ${at.x - 40} ${y} ${at.z - 40} ${at.x + 40} ${y} ${at.z + 40} ${y === at.y - 1 ? "grass_block" : "stone"}`);
  const town = newTown(me, dimension, { x: at.x, y: at.y, z: at.z }, "Holzhausen");
  storage(town, dimension, { x: at.x, y: at.y, z: at.z + 2 }, [["bread", 64], ["bread", 64]]);
  storage(town, dimension, { x: at.x + 1, y: at.y, z: at.z + 2 }, []);
  const place = [-27, -9, 9, 27];
  for (let i = 0; i < HOUSES.length; i++) await raise(town, { type: HOUSES[i][0], d: HOUSES[i][1], r: i % 4, at: [at.x + place[i % 4], at.y, at.z + place[Math.floor(i / 4)]] }, wait);
  const huts = town.buildings.filter(b => b.type === "lumber_hut"), mine = (hut, p) => Math.max(Math.abs(p.x - hut.at[0]), Math.abs(p.z - hut.at[2])) <= RANGE && (!houseAt(town, p, 1) || inside(bounds(hut), p, 1));
  const plant = () => {
    const trees = [];
    for (let i = 0; i < 40 && trees.length < 12; i++) {
      const p = { x: at.x + Math.round(Math.random() * 70 - 35), y: at.y, z: at.z + Math.round(Math.random() * 70 - 35) };
      if (!town.buildings.some(b => Math.hypot(b.at[0] - p.x, b.at[2] - p.z) < 8) && Math.hypot(p.x - at.x, p.z - at.z) > 6 && grow(dimension, p, "minecraft:oak_sapling")) trees.push(p);
    }
    return trees;
  };
  const stems = () => [-40, -10, 20].flatMap(z => [...dimension.getBlocks(new BlockVolume({ x: at.x - 40, y: at.y, z: at.z + z }, { x: at.x + 40, y: at.y + 12, z: at.z + z + 29 }), { includeTypes: [LOG] }, true).getBlockLocationIterator()]);
  const built = new Set(stems().map(p => `${p.x},${p.y},${p.z}`)), find = hut => new Promise(resolve => job((function* () { resolve(yield* findTree(town, hut)); })(), "Probe"));
  const fell = logs => logs.forEach(p => dimension.setBlockType(p, "minecraft:air"));

  // Zehnmal zwölf Bäume: welche dürfte er fällen, welche findet er?
  const missed = [], counts = [];
  for (let round = 0; round < 10; round++) {
    const trees = plant();
    for (const hut of huts) {
      const due = trees.filter(p => mine(hut, p)), got = new Set(), felled = [];
      for (let k = 0; k < 14; k++) {
        const tree = await find(hut);
        if (!tree) break;
        got.add(key(tree.base));
        felled.push(...tree.logs);
        fell(tree.logs);
      }
      counts.push(due.length);
      for (const p of due) if (!got.has(key(p))) missed.push(`Hütte ${hut.at} Baum ${key(p)} auf ${dimension.getBlock({ ...p, y: p.y - 1 })?.typeId}`);
      for (const p of felled) dimension.setBlockType(p, LOG);
    }
    fell(stems().filter(p => !built.has(`${p.x},${p.y},${p.z}`)));
    for (let y = at.y; y < at.y + 12; y += 4) dimension.runCommand(`fill ${at.x - 40} ${y} ${at.z - 40} ${at.x + 40} ${y + 3} ${at.z + 40} air replace oak_leaves`);
    await wait(2);
  }
  say(`fällbar je Hütte (von zwölf Bäumen): ${counts.join(" ")}; nicht gefunden: ${missed.length}`);
  equal(missed.slice(0, 5), [], "Bäume, die er fällen dürfte und nicht findet");

  // Und jetzt wirklich: zwei Holzfäller, zwölf Bäume
  const trees = plant();
  startSite(town, { type: "house", d: 8, r: 0, at: [at.x + 9, at.y, at.z + 27] });
  const men = ["lumberjack", "lumberjack"].map(id => spawnCitizen(town, id));
  for (const who of men) who.fed = today();
  const due = trees.filter(p => huts.some(hut => mine(hut, p))), logs = () => stems().filter(p => !built.has(`${p.x},${p.y},${p.z}`)).length, before = logs();
  say(`zwölf Bäume, fällbar ${due.length} (${due.map(key).join(" ")}), ${before} Stämme`);
  for (let t = 0; t < 2400; t += 200) {
    await wait(200);
    const chests = huts.map(hut => containerAt(dimension, houseChest(town, hut))).reduce((n, box) => n + [...Array(box.size).keys()].reduce((m, i) => m + (box.getItem(i)?.amount ?? 0), 0), 0);
    say(`${t + 200}: ${men.map(who => { const body = bodyOfPerson(who), p = body?.entity.location; return `${body?.doing}${body?.idle ? ` (${body.idle})` : ""} bei ${p?.x.toFixed(0)},${p?.y.toFixed(0)},${p?.z.toFixed(0)} trägt ${JSON.stringify(who.bag ?? {})}`; }).join(" | ")}; Lager ${countItem(town, LOG)}, Truhen ${chests}, stehen ${logs()}`);
  }
  ok(due.length < 2 || men.some(who => (who.bag?.[LOG] ?? 0) > 0) || countItem(town, LOG) > 0, "Zwei Holzfäller haben nichts gefällt");
  endTown(town);
}, { seconds: 400 });
