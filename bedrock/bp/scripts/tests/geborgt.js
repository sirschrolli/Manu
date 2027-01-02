// Truhen wie in Java: Was sich unsere Bauwerke aus Minecrafts Truhen borgen, ist ausgedünnt, das Herz des Meeres liegt immer im Gezeitenschrein, Karten führen
// zu unseren Bauwerken, und was schon einmal offen war, rührt niemand mehr an. Die Sollwerte (Stück je Truhe) sind mit Javas Tabellen und Regeln nachgewürfelt
// (LeanLootModifier, je 40.000 Truhen).
import { BlockVolume, ItemStack, world } from "@minecraft/server";
import { count as held } from "../core/coins.js";
import { finds, lean, needed, valuable } from "../craft/borrowed.js";
import { chestLoot, noteOn, stamp } from "../craft/stamps.js";
import { opened, spilled, untouched } from "../craft/treasure.js";
import { JEWELS } from "../data/loot.js";
import { goal, KINDS } from "../finds/maps.js";
import { probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:", short = id => id.replace(/^\w+:/, "");
/** Welche unserer Truhen sich etwas borgt, und woher (Köhlereien und Muscheln nicht mehr: tools/kaw/strewn.py) */
const NOTES = {
  ash_forge: "nether_bridge", ash_forge_hoard: "nether_bridge", bandit_camp: "pillager_outpost", brood_grotto: "abandoned_mineshaft", caravanserai_treasure: "desert_pyramid", cathedral: "ancient_city",
  cathedral_reliquary: "ancient_city", crypt: "simple_dungeon", ember_gate: "ruined_portal", frost_grotto: "igloo_chest", robber_castle: "woodland_mansion", robber_castle_hoard: "woodland_mansion", sea_dragon_cargo: "shipwrecksupply",
  sea_dragon_hoard: "shipwrecktreasure", serpent_temple: "jungle_temple", starwatch: "end_city_treasure", tide_shrine: "buriedtreasure", trap_temple: "desert_pyramid", trial_arena: "trial_chambers/supply",
  hortfeste_treasure: "bastion_treasure", hortfeste_other: "bastion_other", hortfeste_bridge: "bastion_bridge", hortfeste_hoglin_stable: "bastion_hoglin_stable",
};
/** Stück je Truhe in Java */
const SOLL = {
  "chests/site/tide_shrine": { heart_of_the_sea: 1, emerald: 0.64, gold_ingot: 0.84, diamond: 0.2, iron_ingot: 3.07, gemstone: 0.4, bronze_coin: 0.83 },
  "chests/site/starwatch": { diamond: 0.167, gold_ingot: 0.51, iron_ingot: 0.82, bronze_coin: 0.985 },
  "chests/site/hortfeste_treasure": { netherite_upgrade_smithing_template: 1, netherite_ingot: 0.12, gold_ingot: 0.39, diamond: 0.089 },
  "chests/simple_dungeon": { bone: 1.02, string: 1.04, name_tag: 0.153, golden_apple: 0.06, gold_ingot: 0.044, bread: 0.22 },
  "chests/site/charcoal_camp": { map_charcoal_camp: 0.549, charcoal: 1.27 },
  "chests/site/charcoal_camp_secret": { diamond: 0.12, potion: 0.88, map_silent_cathedral: 0.078, map_trial_arena: 0.078, map_aqueduct: 0.078, map_robber_castle: 0.078, map_clam_field: 0.078 },
  "chests/site/clam_big": { map_treasure: 0.433, coal: 1.26, wheat: 1.26 },
};
const REAL = { overworld: "minecraft:overworld", nether: "minecraft:nether", end: "minecraft:the_end" };

probe("truhen_mengen", async ({ ok, equal, wait }) => {
  const tables = world.getLootTableManager(), dimension = world.getDimension(REAL.overworld), wrong = [];
  for (const [ours, theirs] of Object.entries(NOTES)) {
    const table = tables.getLootTable(`chests/site/${ours}`), notes = (table && tables.generateLootFromTable(table) || []).map(noteOn).filter(Boolean);
    if (notes.length !== 1 || notes[0] !== `chests/${theirs}` || !tables.getLootTable(notes[0])) wrong.push(`${ours}: ${notes}`);
  }
  equal(wrong, [], `${Object.keys(NOTES).length} Truhen borgen sich ihre Beute`);
  for (const [path, soll] of Object.entries(SOLL)) {
    const n = 500, sum = {}, square = {};
    let empty = 0, foreign = 0;
    for (let i = 0; i < n; i++) {
      const one = {}, all = chestLoot(path, dimension);
      if (!all.length) empty++;
      for (const stack of all) {
        if (/^minecraft:(?:filled_map|compass)$/.test(stack.typeId)) foreign++;
        one[short(stack.typeId)] = (one[short(stack.typeId)] ?? 0) + stack.amount;
      }
      for (const [id, k] of Object.entries(one)) sum[id] = (sum[id] ?? 0) + k, square[id] = (square[id] ?? 0) + k * k;
      if (i % 25 === 24) await wait(1);
    }
    equal([empty, foreign], [0, 0], `${path}: keine leer, keine Karte von Minecraft, kein alter Kompass`);
    const said = [];
    for (const [id, want] of Object.entries(soll)) {
      const mean = (sum[id] ?? 0) / n, spread = Math.sqrt(Math.max(0, (square[id] ?? 0) / n - mean * mean) / n);
      said.push(`${id} ${mean.toFixed(3)} (Java ${want})`);
      ok(want === 1 ? mean === 1 : Math.abs(mean - want) < 4 * spread + 0.03, `${path}: ${id} ${mean.toFixed(3)} statt ${want}`);
    }
    console.warn(`[KAW] TRUHE ${path}: ${said.join(", ")}`);
  }
}, { seconds: 120 });

probe("truhen_regeln", async ({ ok, equal }) => {
  // Was kostbar ist und was niemand nimmt (LeanLootModifier.valuable, needed)
  const s = (id, n = 1) => new ItemStack(id.includes(":") ? id : `minecraft:${id}`, n);
  equal(["diamond", "emerald", "gold_ingot", "netherite_scrap", "experience_bottle", "iron_sword", "leather_boots", "shears", "music_disc_13", "echo_shard", "golden_apple", "heavy_core"].filter(id => !valuable(s(id))), [], "kostbar");
  equal(["iron_ingot", "gold_nugget", "name_tag", "end_crystal", "saddle", "iron_horse_armor", "bread", "obsidian", "book"].filter(id => valuable(s(id))), [], "gewöhnlich");
  equal(["heart_of_the_sea", "netherite_upgrade_smithing_template", "trial_key", "ominous_trial_key"].filter(id => !needed(s(id))), [], "bleibt immer");
  // Ausdünnen: ein Zufall knapp über und unter der Schwelle, mit und ohne Glück
  const left = (id, n, roll, power) => lean([s(id, n)], power, () => roll)[0]?.amount ?? 0;
  equal([left("iron_ingot", 5, 0.44), left("iron_ingot", 5, 0.46), left("diamond", 2, 0.69), left("diamond", 2, 0.71), left("bread", 1, 0.46)], [0, 3, 0, 1, 1], "45 und 70 Prozent weg, die Hälfte bleibt, eins bleibt eins");
  equal([left("iron_ingot", 8, 0.23, 8), left("diamond", 1, 0.36, 8), left("diamond", 1, 0.34, 8)], [6, 1, 0], "acht Glück: halb so karg");
  // Funde der Welt: drei Prozent Schmuck, zwölf Prozent Rezeptkarte, und zwar von hier
  for (const [realm, id] of Object.entries(REAL)) {
    const dimension = world.getDimension(id), got = Array.from({ length: 1500 }, () => finds(dimension)).flat(), jewels = got.filter(stack => stack.typeId !== `${MOD}recipe_card`);
    ok(jewels.length > 18 && jewels.length < 80 && got.length - jewels.length > 130 && got.length - jewels.length < 240, `${realm}: ${jewels.length} Schmuckstücke (45), ${got.length - jewels.length} Rezeptkarten (186) in 1500 Truhen`);
    equal(jewels.filter(stack => !JEWELS[realm].includes(stack.typeId)).length, 0, `${realm}: Schmuck nur von hier`);
  }
}, { seconds: 60 });

probe("truhen_oeffnen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container, corner = { x: at.x + 4, y: at.y, z: at.z + 4 }, far = { x: corner.x + 31, y: corner.y + 40, z: corner.z + 31 };
  const boxAt = p => dimension.getBlock(p).getComponent("minecraft:inventory").container, inside = p => Array.from({ length: boxAt(p).size }, (_, i) => boxAt(p).getItem(i)).filter(Boolean);
  const picture = p => inside(p).map(stack => `${short(stack.typeId)} ${stack.amount}`).sort().join(", ");
  /** Setzt den Gezeitenschrein hin und nennt seine Truhe, noch nie geöffnet. */
  const shrine = async () => {
    world.structureManager.place("kaw:site/tide_shrine/0_0", dimension, corner);
    await wait(2);
    const [spot] = dimension.getBlocks(new BlockVolume(corner, far), { includeTypes: ["minecraft:chest"] }, true).getBlockLocationIterator();
    for (const [dx, dy] of [[1, 0], [1, 1], [0, 1]]) dimension.getBlock({ x: spot.x + dx, y: spot.y + dy, z: spot.z }).setType("minecraft:air");
    me.teleport({ x: spot.x + 1.5, y: spot.y, z: spot.z + 0.5 });
    await wait(5);
    return spot;
  };
  const tap = async spot => {
    await act("lookAt", { x: spot.x + 0.5, y: spot.y + 0.5, z: spot.z + 0.5 });
    await act("interactBlock", spot, "East");
    await wait(1);
  };
  // Der erste Griff. (Das Antippen eines simulierten Spielers meldet das Spiel nicht: Wir rufen selbst, was sonst daran hängt.)
  const spot = await shrine(), chest = dimension.getBlock(spot), fresh = untouched(chest);
  ok(fresh, "vor dem ersten Öffnen leer");
  await tap(spot);
  equal(inside(spot).filter(noteOn).length, 1, `das Spiel legt den Zettel hinein: ${picture(spot)}`);
  opened(me, chest, fresh);
  equal([inside(spot).filter(noteOn).length, inside(spot).filter(stack => stack.typeId === "minecraft:heart_of_the_sea").length], [0, 1], `das Herz des Meeres liegt darin: ${picture(spot)}`);
  // … und nur der erste: Beim zweiten Mal ist sie nicht mehr leer, und ausgeräumt bleibt sie leer
  const before = picture(spot);
  equal([opened(me, chest, untouched(chest)), picture(spot) === before], [undefined, true], "beim zweiten Öffnen geschieht nichts");
  for (let i = 0; i < boxAt(spot).size; i++) boxAt(spot).setItem(i);
  opened(me, chest, untouched(chest));
  equal(picture(spot), "", "ausgeräumt bleibt sie leer");
  // Eine Truhe aus einer früheren Fassung, schon geöffnet: Was darin liegt, bleibt genau so
  for (const [i, id] of ["minecraft:diamond", "minecraft:gold_ingot", "minecraft:compass", "minecraft:netherite_ingot"].entries()) boxAt(spot).setItem(i, new ItemStack(id, 3));
  const old = picture(spot);
  opened(me, chest, untouched(chest));
  equal(picture(spot), old, "schon geöffnete Truhen bleiben, wie sie sind");

  // Aufgebrochen, ohne sie zu öffnen: Am Boden liegt die Beute, kein Zettel
  const lying = () => dimension.getEntities({ type: "minecraft:item", location: spot, maxDistance: 6 }), again = await shrine();
  dimension.fillBlocks(new BlockVolume({ x: again.x + 1, y: again.y, z: again.z }, { x: again.x + 5, y: again.y + 1, z: again.z }), "minecraft:air");
  dimension.setBlockType({ x: again.x + 4, y: again.y - 1, z: again.z }, "minecraft:stone");
  me.teleport({ x: again.x + 4.5, y: again.y, z: again.z + 0.5 });          // (weit genug weg, um nichts aufzuheben)
  bag.setItem(0, new ItemStack("minecraft:netherite_axe"));
  me.selectedSlotIndex = 0;
  await wait(10);
  for (const e of lying()) e.remove();
  await act("lookAt", { x: again.x + 0.5, y: again.y + 0.5, z: again.z + 0.5 });
  await act("breakBlock", again, "East");
  for (let i = 0; i < 60 && dimension.getBlock(again).typeId === "minecraft:chest"; i++) await wait(1);
  await wait(2);
  spilled(dimension, again);
  await wait(1);
  const ground = lying().map(e => e.getComponent("minecraft:item").itemStack);
  equal([ground.filter(noteOn).length, ground.filter(stack => stack.typeId === "minecraft:heart_of_the_sea").length], [0, 1], `aufgebrochen: ${ground.map(stack => short(stack.typeId))}`);
  for (const e of lying()) e.remove();

  // Ein Trichter hat den Zettel geholt: Wer ihn aufnimmt, hat, was darin war
  bag.clearAll();
  const note = new ItemStack(`${MOD}recipe_card`);
  note.setLore([stamp("loot:chests/buriedtreasure")]);
  bag.setItem(5, note);
  await wait(4);
  equal([Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).filter(noteOn).length, held(me, "minecraft:heart_of_the_sea")], [0, 1], "im Gepäck wird der Zettel zu seiner Beute");

  // Ein Verlies: Das Spiel füllt die Truhe selbst und ungekürzt. (Ein bemooster Boden verrät es, auch wenn der Spawner schon zerschlagen ist.)
  for (const [from, to] of [[0, 20], [21, 40]]) dimension.fillBlocks(new BlockVolume({ ...corner, y: corner.y + from }, { ...far, y: corner.y + to }), "minecraft:air", { ignoreChunkBoundErrors: true });
  const cell = { x: at.x - 6, y: at.y, z: at.z - 6 };
  dimension.fillBlocks(new BlockVolume({ x: cell.x - 3, y: cell.y - 1, z: cell.z - 3 }, { x: cell.x + 3, y: cell.y - 1, z: cell.z + 3 }), "minecraft:mossy_cobblestone");
  let raw = 0, kept = 0;
  for (let i = 0; i < 40; i++) {
    dimension.setBlockType(cell, "minecraft:air");
    dimension.setBlockType(cell, "minecraft:chest");
    const empty = untouched(dimension.getBlock(cell));
    dimension.runCommand(`loot insert ${cell.x} ${cell.y} ${cell.z} loot "chests/simple_dungeon"`);
    raw += inside(cell).reduce((n, stack) => n + stack.amount, 0);
    opened(me, dimension.getBlock(cell), empty);
    kept += inside(cell).reduce((n, stack) => n + stack.amount, 0);
    if (i % 10 === 9) await wait(1);
  }
  ok(kept > 40 && kept < raw * 0.6, `Verliese: ${raw / 40} Stück je Truhe, übrig ${kept / 40} (Java rund 7)`);
  // ohne bemoosten Boden ist es kein Verlies: Eine Truhe eines Bauwerks ohne Zettel bleibt, wie ihre Tabelle sie füllt
  dimension.fillBlocks(new BlockVolume({ x: cell.x - 5, y: cell.y - 1, z: cell.z - 5 }, { x: cell.x + 5, y: cell.y - 1, z: cell.z + 5 }), "minecraft:stone");
  dimension.setBlockType(cell, "minecraft:air");
  dimension.setBlockType(cell, "minecraft:chest");
  boxAt(cell).setItem(3, new ItemStack("minecraft:bone", 7));
  opened(me, dimension.getBlock(cell), true);
  equal(picture(cell), "bone 7", "anderswo dünnt niemand nach");
  dimension.setBlockType(cell, "minecraft:air");
}, { seconds: 90 });

probe("truhen_karten", async ({ ok, player, wait }) => {
  // Jede Karte aus einer Truhe findet ihr Bauwerk, sobald man sie in die Hand nimmt
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container;
  me.selectedSlotIndex = 0;
  for (const kind of ["treasure", "charcoal_camp", "aqueduct", "clam_field", "trial_arena", "caravanserai", "robber_castle", "serpent_temple", "silent_cathedral"]) {
    bag.setItem(0, new ItemStack(MOD + KINDS[kind].item));
    let ticks = 0;
    for (; ticks < 600 && !goal(bag.getItem(0)); ticks += 10) await wait(10);
    const to = goal(bag.getItem(0));
    ok(to && (to.place?.kind ?? KINDS[kind].sites[0]) === KINDS[kind].sites[0], `${kind}: ${to ? `${to.place?.kind} ` : "führt nirgendwohin"}`);
    if (to) console.warn(`[KAW] Karte ${kind}: ${to.id ?? "-"} in ${Math.round(Math.hypot(to.x - me.location.x, to.z - me.location.z))} Blöcken nach ${ticks / 20} s`);
  }
}, { seconds: 200 });
