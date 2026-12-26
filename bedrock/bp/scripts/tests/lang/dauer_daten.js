// Ein Realm läuft wochenlang: Wächst dabei etwas ohne Ende? Über zehntausend Ereignisse aus allen Themen, durch dieselben Wege wie im Spiel, dazwischen gemessen,
// was die Welt speichert (Zeichen, Einträge, Bauwerke, geladene Gebiete, Wesen) und was es an Zeit kostet. Nur wenn man sie nennt: --proben dauer_daten.
import { ItemStack, system, world } from "@minecraft/server";
import { emit } from "../../core/bus.js";
import { give, total } from "../../core/coins.js";
import { shelves } from "../../core/store.js";
import { placeForAWhile } from "../../core/temporary.js";
import { placeFor } from "../../boss/core/temp.js";
import { DungeonBane } from "../../dungeon/generated/bane.js";
import { DungeonTheme } from "../../dungeon/theme.js";
import { close } from "../../dungeon/collapse.js";
import { allDungeons, create } from "../../dungeon/record.js";
import { finish, place } from "../../hero/backpack.js";
import { packId, versions } from "../../hero/pack_store.js";
import { accept, invite, leave, resetGroups } from "../../story/group.js";
import { abandon, log, resetQuests, roll, take as takeQuest, TEMPLATES } from "../../story/quests.js";
import { settleCell } from "../../world/plan.js";
import { enlist, strike } from "../../war/army/roster.js";
import { gangs, offers, pay, take } from "../../war/bounty/gangs.js";
import { answers, probe } from "../lib/probe.js";

const book = key => shelves.books.find(one => one.key === key), length = value => JSON.stringify(value ?? null).length;
const state = () => ({
  zeichen: world.getDynamicPropertyTotalByteCount(), einträge: world.getDynamicPropertyIds().length, bauwerke: world.structureManager.getWorldStructureIds().length,
  gebiete: world.tickingAreaManager.getAllTickingAreas().length, wesen: ["overworld", "nether", "the_end"].reduce((sum, id) => sum + world.getDimension(id).getEntities().length, 0),
});

probe("Dauer: Daten", async ({ ok, equal, player, dimension, at, wait }) => {
  resetGroups();
  const { me: anna } = await player({ name: "Anna", at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } }), { me: bert } = await player({ name: "Bert", at: { x: at.x + 3.5, y: at.y, z: at.z + 0.5 } });
  const quiet = async () => {                      // bis alles geschrieben ist
    await wait(90);
    return state();
  };
  let done = 0;
  const step = async (name, n, run, after) => {
    const from = await quiet();
    let spent = 0, worst = 0;
    for (let i = 0; i < n; i++) {
      const begin = Date.now(), made = run(i);
      if (made instanceof Promise) await made;
      const took = Date.now() - begin;
      spent += took;
      worst = Math.max(worst, took);
      if (spent % 40 > 30 || i % 25 === 24) await wait(1);
    }
    done += n;
    await after?.();
    const to = await quiet(), grown = Object.fromEntries(Object.keys(to).map(key => [key, to[key] - from[key]]));
    console.warn(`[KAW] DATEN ${name}: ${n}-mal, ${JSON.stringify(grown)}, je Mal ${(grown.zeichen / n).toFixed(1)} Zeichen, ${(spent / n).toFixed(2)} ms (längstens ${worst})`);
    return grown;
  };
  const start = await quiet();
  console.warn(`[KAW] DATEN zu Beginn: ${JSON.stringify(start)}`);

  // Was nur eine Weile steht
  const none = async (name, n, run, after) => {
    const grown = await step(name, n, run, after);
    ok(grown.zeichen < Math.max(200, n / 4) && grown.einträge <= 1 && grown.bauwerke <= 0 && grown.gebiete <= 0, `${name}: danach ist alles wieder wie vorher (${JSON.stringify(grown)})`);
  };
  const spot = i => ({ x: at.x - 12 + i % 24, y: at.y + 3 + Math.floor(i / 24) % 3, z: at.z - 12 + Math.floor(i / 72) % 24 });
  await none("Blöcke auf Zeit", 3000, i => void placeForAWhile(dimension, spot(i), "minecraft:glass", 20), () => wait(60));
  await none("Blöcke der Bosse", 1500, i => void placeFor(dimension, spot(i), "minecraft:ice", 20), () => wait(60));

  // Leute, die kommen und gehen
  await none("Soldaten geworben und gefallen", 1500, i => {
    const me = enlist({ o: anna.id, t: "swordsman", name: `Mann ${i}`, r: 0, xp: 0 });
    strike(me);
  });
  await none("Gruppen gebildet und verlassen", 400, async () => {
    answers(bert, []);
    invite(anna, bert);
    accept(bert, anna.id);
    leave(bert);
  });
  const hunts = TEMPLATES.filter(one => one.target);
  await step("Aufträge angenommen, erfüllt oder hingeworfen", 1500, i => {
    const quest = roll(hunts[i % hunts.length]);
    takeQuest(anna, quest);
    log(anna).active.forEach(own => abandon(anna, own));
  });
  ok(length(log(anna)) < 1200, `Annas Auftragsbuch bleibt klein (${length(log(anna))} Zeichen)`);
  resetQuests(anna);
  // Kopfgeld: jede Woche neue Steckbriefe an fünf Tafeln; um jede zweite Bande kümmert sich danach niemand mehr
  const time = world.getAbsoluteTime();
  await step("Kopfgeld über sechzig Wochen", 300, i => {
    if (i % 5 === 0) world.setAbsoluteTime(time + 24000 * 7 * Math.floor(i / 5));
    const board = { x: 9000 + (i % 5) * 3000, y: 70, z: 9000 };
    for (const offer of offers(dimension, board)) {
      const gang = offer.state < 0 && take(anna, board, offer);
      if (gang && gang.id % 2) pay(anna, gang);
    }
    anna.getComponent("minecraft:inventory").container.clearAll();
  });
  // (acht Wochen lang bleibt jede stehen, das sind hier fünfzehn je Woche; von den älteren nur, was bis hundert noch Platz hat)
  ok(gangs().length <= 125, `Banden im Buch nach sechzig Wochen: ${gangs().length}`);
  world.setAbsoluteTime(time);

  // Siege, Erfolge, Meldungen: Zählen darf nichts anhäufen
  await step("Siege über Ungeheuer", 2000, i => {
    if (i % 100 === 0) emit("biome_found", { player: anna, id: "minecraft:plains", count: 1 });
    emit("traded", { player: anna, trader: anna, kind: "probe", offer: {}, times: 1 });
    give(anna, 1, "probe");
    if (total(anna) > 200) anna.getComponent("minecraft:inventory").container.clearAll();
  });
  // Der Rucksack: jedes Öffnen und Schließen eine neue Fassung seines Inhalts
  const bag = anna.getComponent("minecraft:inventory").container;
  bag.clearAll();
  bag.setItem(0, new ItemStack("kingdomsatwar:backpack"));
  anna.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  await step("Rucksack geöffnet und geschlossen", 200, i => {
    const own = place(anna, 0);
    if (!own) return;
    own.entity.getComponent("minecraft:inventory").container.setItem(i % 20, new ItemStack("minecraft:dirt", 1 + i % 64));
    finish(own);
  });
  const pack = packId(bag.getItem(0));
  ok(pack, "Der Rucksack hat keine Kennung");

  // Dungeons: Jeder bleibt als Ort in der Welt – wie viel bleibt davon übrig, wenn er verschüttet ist?
  const themes = [DungeonTheme.CRYPT, DungeonTheme.FORGE, DungeonTheme.NEST, DungeonTheme.FUNGAL], before = length(book("kaw:dungeons")?.data);
  await step("Dungeons betreten und eingestürzt", 150, i => {
    const dungeon = create({ gate: null, theme: themes[i % 4], seed: i, banes: [DungeonBane.CAT_EYES], stage: i % 4 }), rooms = [...dungeon.plan.rooms()];
    for (const room of rooms) {
      dungeon.setBuilt(room);
      dungeon.setAwake(room);
    }
    dungeon.remember(anna, { d: "minecraft:overworld", x: 0, y: 64, z: 0, yaw: 0 });
    close(dungeon);
  });
  // (Anna steht noch auf der Liste derer, die heimkehren müssen: Erst wenn sie draußen ist, darf er gehen)
  ok(allDungeons().filter(one => one.buried).length === 150, `Verschüttete Dungeons mit einem, der noch heimkehren muss: ${allDungeons().filter(one => one.buried).length} von 150`);
  for (const dungeon of allDungeons()) dungeon.forget(anna);
  // Überholte Fassungen des Rucksacks bleiben drei Minuten liegen (hero/pack_store.js), verschüttete Dungeons eine halbe
  for (let i = 0; i < 100 && (versions(pack).length > 2 || allDungeons().some(one => one.buried)); i++) await wait(60);
  ok(versions(pack).length <= 2, `Fassungen des Rucksacks nach drei Minuten: ${versions(pack).length}`);
  const left = length(book("kaw:dungeons")?.data) - before;
  ok(left < 400, `Von 150 verschütteten Dungeons bleiben ${left} Zeichen im Buch (${allDungeons().length} Einträge)`);
  console.warn(`[KAW] DATEN nach dem Aufräumen: ${versions(pack).length} Fassungen des Rucksacks, ${allDungeons().length} Dungeons, ${left} Zeichen`);

  // Neues Land: Das ist das Einzige, was mit der Welt wachsen darf – je Kachel (256 × 256 Blöcke). Geplant wird in Ruhe, eine Kachel dauert Sekunden
  const CELLS = 24, land = await step("neues Land, Kacheln der Oberwelt", CELLS, i => settleCell("overworld", 40 + i % 6, 40 + Math.floor(i / 6)));
  ok(land.zeichen / CELLS < 1500, `Je Kachel ${(land.zeichen / CELLS).toFixed(0)} Zeichen`);

  // Die größten Bücher zum Schluss, und was es kostet, sie zu schreiben
  const books = shelves.books.filter(one => one.loaded).map(one => [one.key, length(one.value), one.value]).sort((a, b) => b[1] - a[1]).slice(0, 12);
  console.warn(`[KAW] DATEN größte Bücher: ${books.map(([key, n]) => `${key} ${n}`).join(", ")}`);
  const begin = Date.now();
  for (let i = 0; i < 20; i++) JSON.stringify(books[0][2]);
  console.warn(`[KAW] DATEN ${books[0][0]} zu schreiben kostet ${((Date.now() - begin) / 20).toFixed(2)} ms`);
  const end = await quiet();
  console.warn(`[KAW] DATEN am Ende nach ${done} Ereignissen: ${JSON.stringify(end)}`);
  equal(end.gebiete <= start.gebiete + 2, true, `geladene Gebiete ${start.gebiete} -> ${end.gebiete}`);
}, { seconds: 900 });
