// Keine Truhe und kein Händler gibt eine Karte zu einem Bauwerk von Minecraft her, das es hier nicht gibt. Sie führte ins Leere, und nach einem Herrenhaus sucht das
// Spiel so lange, dass der Server steht: in 1.0.4 gemessen 16 bis 21 Sekunden, wenn jemand die geheime Truhe einer Köhlerei öffnete, und 10 bis 16, sobald ein
// Dorfbewohner von Minecraft Kartograf wurde. Darum gelten eigene Tabellen auch unter Minecrafts Namen (tools/kaw/strewn.py), und hier füllt das Spiel einmal jede
// Truhentabelle des Addons; gemessen wird, wie lange es dafür höchstens braucht.
import { BlockVolume, system, world } from "@minecraft/server";
import { noteOn } from "../craft/stamps.js";
import { opened } from "../craft/treasure.js";
import { CHESTS } from "../data/names.js";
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

probe("karten_haendler", async ({ ok, player, dimension, at, wait }) => {
  // Minecrafts Kartograf (in alten Dörfern, aus dem Ei): Er führt unsere Karten, und niemand wartet, während er nachsieht, was er hat
  const { me, act } = await player();
  let worst = 0;
  for (let i = 0; i < 6; i++) {
    gap = 0;
    const seller = dimension.spawnEntity("minecraft:villager_v2", { x: at.x + 2.5, y: at.y, z: at.z + 0.5 });
    await wait(3);
    seller.triggerEvent("minecraft:become_cartographer");
    await wait(8);
    const chosen = gap;
    gap = 0;
    await act("lookAtEntity", seller.id);
    await act("interactEntity", seller.id);
    await wait(6);
    worst = Math.max(worst, chosen, gap);
    console.warn(`[KAW] KARTEN Kartograf ${i + 1}: Beruf ${chosen} ms, Handel ${gap} ms`);
    if (seller.isValid) seller.remove();
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    await wait(3);
  }
  ok(worst < STILL, `längste Pause ${worst} ms`);
}, { seconds: 200 });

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
