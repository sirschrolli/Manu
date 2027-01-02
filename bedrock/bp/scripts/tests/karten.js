// Keine Truhe und kein Händler gibt eine Karte zu einem Bauwerk von Minecraft her, das es hier nicht gibt. Sie führte ins Leere, und nach einem Herrenhaus sucht das
// Spiel so lange, dass der Server steht: in 1.0.4 gemessen 16 bis 21 Sekunden, wenn jemand die geheime Truhe einer Köhlerei öffnete, und 10 bis 16, sobald ein
// Dorfbewohner von Minecraft Kartograf wurde. Darum gelten eigene Tabellen auch unter Minecrafts Namen (tools/kaw/strewn.py), und hier füllt das Spiel einmal jede
// Truhentabelle des Addons; gemessen wird, wie lange es dafür höchstens braucht.
import { BlockVolume, ItemStack, StructureSaveMode, system, world } from "@minecraft/server";
import { lookKeys } from "../core/body.js";
import { noteOn } from "../craft/stamps.js";
import { opened } from "../craft/treasure.js";
import { CHESTS } from "../data/names.js";
import { CRAFTS, VILLAGER } from "../town/villagers.js";
import { probe } from "./lib/probe.js";

const short = id => id.replace(/^\w+:/, ""), OLD = /^minecraft:(?:filled_map|map|compass)$/;
/** So lange (Millisekunden) darf eine Truhe höchstens brauchen, und so lange darf das Spiel höchstens stillstehen. */
const SLOW = 250, STILL = 1500;
let last = Date.now(), gap = 0;
system.runInterval(() => {
  const now = Date.now();
  gap = Math.max(gap, now - last);
  last = now;
}, 1);
/** Tabellen, die in Minecraft Karten verteilen, und die Truhen von uns, die sich dort bedienten -> wie oft eine Schatzkarte darin liegt */
const CHARTED = {
  "chests/abandoned_camp_common_chest": 0, "chests/abandoned_camp_secret_chest": 0, "chests/underwater_ruin_big": 0.43, "chests/underwater_ruin_small": 0.42, "chests/shipwreck": 1,
  "chests/site/charcoal_camp": 0, "chests/site/charcoal_camp_secret": 0, "chests/site/clam_big": 0.43, "chests/site/clam_small": 0.42,
};

probe("karten_truhen", async ({ ok, equal, dimension, wait }) => {
  void dimension;
  const tables = world.getLootTableManager(), n = 400;
  for (const [path, share] of Object.entries(CHARTED)) {
    const table = tables.getLootTable(path), seen = {};
    let empty = 0;
    await wait(2);
    gap = 0;
    for (let i = 0; i < n; i++) {
      const found = tables.generateLootFromTable(table) ?? [];
      if (!found.length) empty++;
      for (const { typeId } of found) seen[typeId] = (seen[typeId] ?? 0) + 1;
      if (i % 20 === 19) await wait(1);
    }
    await wait(1);
    const charts = (seen["kingdomsatwar:map_treasure"] ?? 0) / n;
    equal([Object.keys(seen).filter(id => OLD.test(id)), empty], [[], 0], `${path}: keine Karte von Minecraft, kein alter Kompass, keine leer`);
    ok(gap < STILL, `${path}: längste Pause ${gap} ms`);
    ok(share === 1 ? charts === 1 : Math.abs(charts - share) < 0.1, `${path}: Schatzkarte in ${charts} statt ${share}`);
    console.warn(`[KAW] KARTEN ${path}: ${gap} ms, ${Object.entries(seen).sort((a, b) => b[1] - a[1]).slice(0, 14).map(([id, k]) => `${short(id)} ${k}`).join(", ")}`);
  }
}, { seconds: 90 });

const PLAIN = "minecraft:villager_v2", MAPPER = 6, jobOf = mob => mob.getComponent("minecraft:variant")?.value ?? 0;
probe("karten_haendler", async ({ ok, equal, player, dimension, at, wait }) => {
  // Kartografen von Minecraft: Sobald einer den Beruf hat, würfelt das Spiel alles aus, was er je verkauft – in 1.0.4 stand es dabei still. Davor schützt allein sein
  // eigener Handel (tools/kaw/strewn.py), nicht die Verwandlung in einen von uns (town/infection.js): Die kommt zwei Ticks zu spät, und in alten Welten kommt sie nie.
  const { me, act } = await player({ mode: "Creative" });
  const spot = { x: at.x + 3.5, y: at.y, z: at.z + 0.5 }, cell = { x: Math.floor(spot.x), y: Math.floor(spot.y), z: Math.floor(spot.z) }, ALT = "probe:alter_dorfbewohner";
  const near = type => dimension.getEntities({ type, location: spot, maxDistance: 10 }), causes = [];
  const watch = world.afterEvents.entitySpawn.subscribe(({ entity, cause }) => entity.isValid && entity.typeId === PLAIN && causes.push(`${cause} ${jobOf(entity)}`));
  // Wer schon in einer alten Welt wohnt: Er kommt aus dem Speicher (hier aus einer Vorlage), bleibt, wer er ist, und ergreift irgendwann den Beruf
  const gustav = dimension.spawnEntity(PLAIN, spot, { spawnEvent: "minecraft:become_unskilled" });
  gustav.nameTag = "Alter Gustav";
  world.structureManager.delete(ALT);
  world.structureManager.createFromWorld(ALT, dimension, cell, { ...cell, y: cell.y + 2 }, { includeBlocks: false, includeEntities: true, saveMode: StructureSaveMode.Memory });
  gustav.remove();
  await wait(4);
  causes.length = 0;
  const stayed = [], still = [];
  for (let i = 0; i < 4; i++) {
    world.structureManager.place(ALT, dimension, cell);
    await wait(12);
    const [old] = near(PLAIN);
    if (!old) break;
    gap = 0;
    old.triggerEvent("minecraft:become_cartographer");
    await wait(10);
    stayed.push([old.isValid && old.nameTag, old.isValid && jobOf(old), near(VILLAGER).length]);
    still.push(gap);
    if (old.isValid) old.remove();
    await wait(2);
  }
  console.warn(`[KAW] KARTEN alte Kartografen: ${still.join(", ")} ms`);
  equal([stayed, causes], [Array.from({ length: 4 }, () => ["Alter Gustav", MAPPER, 0]), []], "wer schon in der Welt war, erscheint nicht neu, bleibt Minecrafts Dorfbewohner und wird Kartograf");
  ok(still.length && Math.max(...still) < STILL, `dabei steht das Spiel höchstens ${Math.max(0, ...still)} ms still`);
  // Wer neu erscheint: Der Beruf steht im selben Augenblick fest, zwei Ticks später tritt einer von uns an seine Stelle
  const hatched = [], pauses = [], craftOf = folk => lookKeys(folk)[0]?.split("/")[0];
  for (let i = 0; i < 3; i++) {
    gap = 0;
    const plain = dimension.spawnEntity(PLAIN, spot, { spawnEvent: "minecraft:become_cartographer" }), early = jobOf(plain);
    await wait(10);
    const [own] = near(VILLAGER);
    hatched.push([early, plain.isValid, own && craftOf(own)]);
    pauses.push(gap);
    for (const mob of [plain, ...near(VILLAGER)]) if (mob.isValid) mob.remove();
    await wait(2);
  }
  equal(hatched, Array.from({ length: 3 }, () => [MAPPER, false, "cartographer"]), "erst Minecrafts Kartograf, dann unserer");
  // Und wirklich mit dem Ei in der Hand, zwanzigmal: Den Beruf würfelt das Spiel
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("minecraft:villager_spawn_egg", 20));
  me.selectedSlotIndex = 0;
  await act("lookAt", { x: spot.x, y: at.y, z: spot.z });
  causes.length = gap = 0;
  for (let i = 0; i < 60 && causes.length < 20; i++) {          // (vom Probenspieler nimmt das Spiel nur jedes zweite Ei an)
    await act("useOnBlock", 0, { ...cell, y: cell.y - 1 }, "Up");
    await wait(3);
  }
  await wait(6);
  world.afterEvents.entitySpawn.unsubscribe(watch);
  pauses.push(gap);
  const jobs = causes.map(text => Number(text.split(" ")[1])), names = Object.keys(CRAFTS), folk = near(VILLAGER);
  console.warn(`[KAW] KARTEN Dorfbewohner aus dem Ei: ${causes.join(", ")}; Pausen ${pauses.join(", ")} ms`);
  equal([causes.length, near(PLAIN).length], [20, 0], "zwanzig schlüpfen, und keiner bleibt Minecrafts");
  equal(folk.map(craftOf).sort(), jobs.map(job => names[job < 14 ? job : 0]).sort(), `jeder behält den Beruf, den er schon hatte (${jobs.filter(Boolean).length} von ${jobs.length} hatten einen)`);
  ok(Math.max(...pauses) < STILL, `dabei steht das Spiel höchstens ${Math.max(...pauses)} ms still`);
  for (const mob of folk) mob.remove();
}, { seconds: 60 });

probe("truhen_alle", async ({ ok, equal, player, dimension, at, wait }) => {
  // Jede Truhentabelle einmal so, wie das Spiel eine Truhe füllt, samt dem ersten Griff (dann wird ausgewürfelt, was sie sich borgt)
  const { me } = await player(), spot = { x: at.x + 3, y: at.y, z: at.z + 3 }, times = [], foreign = [], notes = [];
  let empty = 0, still = 0;
  for (const [i, path] of CHESTS.entries()) {
    dimension.setBlockType(spot, "minecraft:chest");
    const block = dimension.getBlock(spot), { container } = block.getComponent("minecraft:inventory"), from = Date.now();
    dimension.runCommand(`loot insert ${spot.x} ${spot.y} ${spot.z} loot "${path}"`);
    const drawn = Date.now();
    opened(me, block, true);
    times.push([Date.now() - from, drawn - from, path]);
    const inside = Array.from({ length: container.size }, (_, slot) => container.getItem(slot)).filter(Boolean);
    if (!inside.length) empty++;
    if (inside.some(stack => OLD.test(stack.typeId))) foreign.push(path);
    if (inside.some(noteOn)) notes.push(path);
    container.clearAll();
    dimension.setBlockType(spot, "minecraft:air");
    if (i % 8 === 7) {
      gap = 0;
      await wait(1);
      still = Math.max(still, gap);
    }
  }
  times.sort((a, b) => b[0] - a[0]);
  equal([foreign, notes], [[], []], "nirgends eine Karte von Minecraft, ein alter Kompass oder ein Zettel");
  ok(times[0][0] < SLOW && still < STILL, `längste Zeit je Truhe ${times[0][0]} ms (${times[0][2]}), längste Pause ${still} ms`);
  console.warn(`[KAW] KARTEN ${times.length} Truhentabellen gefüllt, ${empty} leer; am längsten: ${times.slice(0, 8).map(([all, first, path]) => `${path} ${all} ms (Spiel ${first})`).join(", ")}; im Mittel ${(times.reduce((n, t) => n + t[0], 0) / times.length).toFixed(2)} ms; längste Pause ${still} ms`);
  for (const e of dimension.getEntities({ type: "minecraft:item", location: spot, maxDistance: 8 })) e.remove();
  dimension.fillBlocks(new BlockVolume(spot, spot), "minecraft:air");
}, { seconds: 120 });
