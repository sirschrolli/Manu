// Die Fenster der Werkbänke wie in Java (craft/glass_board.js, rune_board.js, tailor_board.js), so bedient, wie es mit der Maus geht: Sachen aus dem Gepäck einlegen, wählen, das fertige Stück
// nehmen. Geantwortet wird mit dem Namen des Platzes. Was darin steht, schreibt „augen“ mit; tools/fenster.py malt es.
import { ItemStack } from "@minecraft/server";
import { pretendDevice } from "../core/device.js";
import { decides } from "../core/menu.js";
import { BANNERS } from "../craft/dyes.js";
import { windowOf } from "../craft/glass.js";
import { crestNumber } from "../craft/tailor.js";
import { open, scene } from "./lib/augen.js";
import { probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:", FREE = 8;
const cell = (window, place) => window?.buttons?.find(one => one?.place === place), says = (window, place) => JSON.stringify(cell(window, place)?.ready ?? "");

probe("fenster_werkbaenke", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container;
  const count = id => Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).reduce((n, stack) => n + (stack?.typeId === id ? stack.amount : 0), 0);
  const find = id => Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).find(stack => stack?.typeId === id);
  /** Tippt den Tisch an und geht die Schritte durch; gibt alle Fenster zurück, die dabei aufgingen. */
  const use = async (id, things, steps) => {
    const spot = { x: at.x + 2, y: at.y, z: at.z }, seen = [], rest = [...steps];
    dimension.getBlock(spot).setType(MOD + id);
    bag.clearAll();
    things.forEach(([what, n], i) => bag.setItem(i, new ItemStack(what, n)));
    me.selectedSlotIndex = FREE;
    await wait(2);
    decides(me, window => (seen.push(window), rest.shift()));
    await act("lookAt", { x: spot.x + 0.5, y: spot.y + 0.5, z: spot.z + 0.5 });
    await act("interactBlock", spot, "West");
    await wait(10 + 2 * steps.length);
    decides(me, () => undefined);
    equal(rest, [], `${id}: alle Schritte gegangen (${seen.length} Fenster)`);
    return seen;
  };
  me.runCommand("gamemode survival @s");
  pretendDevice(me, "KeyboardAndMouse");
  open();

  // ---- Glasbläsertisch: Scheiben, Blau, Rot, die Lilie, nehmen
  scene("Glasbläsertisch");
  let seen = await use("glass_bench", [["minecraft:glass_pane", 10], ["minecraft:blue_dye", 3], ["minecraft:red_dye", 2], ["minecraft:stone", 5]], ["tasche0_tipp", "tasche0_tipp", "tasche1_tipp", "muster_lily", "ergebnis_tipp"]);
  equal(seen[0]?.page?.slice(-4), "§d§0", "das gemalte Fenster");
  ok(!cell(seen[0], "scheibe") && cell(seen[0], "tasche2") && !cell(seen[0], "tasche3"), "erst ist alles leer, im Gepäck liegen Scheiben und Farbstoffe, aber kein Stein");
  ok(cell(seen[3], "muster_rose")?.icon.endsWith("glas/rose_grund_blue") && cell(seen[3], "muster_rose_motiv")?.icon.endsWith("glas/rose_motiv_red"), "jedes Muster in den Farben, die bereitliegen");
  ok(!cell(seen[3], "ergebnis") && says(seen[4], "ergebnis").includes("4") && says(seen[4], "ergebnis_tipp").includes("stained_window.lily"), `erst mit einem Muster liegt etwas da: ${says(seen[4], "ergebnis_tipp")}`);
  const pane = find(`${MOD}window_lily`);
  equal([pane?.amount, windowOf(pane), count("minecraft:glass_pane"), count("minecraft:blue_dye"), count("minecraft:red_dye")], [4, { pattern: "lily", ground: "blue", figure: "red" }, 6, 2, 1], "vier blaue Lilien mit rotem Motiv");
  ok(says(seen[5], "meldung").includes("kaw.glass.done") && cell(seen[5], "ergebnis"), "das Fenster sagt es und bleibt bereit für die nächsten");

  // ---- Runenschmiede
  scene("Runenschmiede");
  me.addLevels(10 - me.level);
  seen = await use("rune_forge", [["minecraft:iron_sword", 1], ["minecraft:iron_chestplate", 1], [`${MOD}kenaz_rune_stone`, 2]], ["tasche0_tipp", "tasche0_tipp", "ergebnis_tipp", "tasche1_tipp"]);
  equal(seen[0]?.page?.slice(-4), "§d§1", "das gemalte Fenster");
  ok(says(seen[0], "hinweis").includes("rune_forge.hint") && !cell(seen[0], "rune"), "ohne Stein steht da, wie es geht");
  ok(cell(seen[1], "rune")?.icon.endsWith("runen/kenaz") && says(seen[1], "name").includes("kenaz.meaning") && says(seen[1], "wirkung").includes("kenaz.effect"), "der Stein erklärt seine Rune");
  ok(cell(seen[2], "pfeil") && says(seen[2], "kosten").includes("rune_forge.cost") && cell(seen[2], "ergebnis_tipp")?.run, "mit einem Schwert dazu glüht der Pfeil, und es kostet Stufen");
  equal([find("minecraft:iron_sword")?.getDynamicProperty("kaw:rune"), me.level, count(`${MOD}kenaz_rune_stone`)], ["kenaz", 5, 1], "eingesetzt: Schwert, Stufen, Stein");
  ok(cell(seen[4], "kreuz") && says(seen[4], "kosten").includes("weapon_only") && !cell(seen[4], "ergebnis_tipp"), `in einen Harnisch gehört sie nicht: ${says(seen[4], "kosten")}`);

  // ---- Schneidertisch: Wappenrock, blaues Banner, silberner Löwe mit Bord; danach der Umhang mit einem Farbstoff
  scene("Schneidertisch");
  const banner = () => me.runCommand(`give @s banner 1 ${BANNERS.indexOf("blue")}`);
  let given = false;
  const steps = ["tasche0_tipp", "tasche1_tipp", "wappen_lion", "farbe_silver", "mitbord", "ergebnis_tipp"];
  bag.clearAll();
  const spot = { x: at.x + 2, y: at.y, z: at.z };
  dimension.getBlock(spot).setType(`${MOD}tailor_table`);
  bag.setItem(0, new ItemStack(`${MOD}tabard`));
  bag.setItem(1, new ItemStack(`${MOD}cloak`));
  bag.setItem(2, new ItemStack("minecraft:red_dye", 2));
  given = banner().successCount > 0;
  me.selectedSlotIndex = FREE;
  await wait(3);
  const go = async way => {
    const windows = [], rest = [...way];
    decides(me, window => (windows.push(window), rest.shift()));
    await act("lookAt", { x: spot.x + 0.5, y: spot.y + 0.5, z: spot.z + 0.5 });
    await act("interactBlock", spot, "West");
    await wait(10 + 2 * way.length);
    decides(me, () => undefined);
    equal(rest, [], `Schneidertisch: alle Schritte gegangen (${windows.length} Fenster)`);
    return windows;
  };
  seen = await go(steps);
  equal([given, seen[0]?.page?.slice(-4)], [true, "§d§2"], "das gemalte Fenster");
  ok(says(seen[0], "wappenhinweis").includes("kaw.wappen.hint") && !cell(seen[0], "wappen_lion"), "ohne Banner steht da, wie es geht");
  ok(cell(seen[2], "wappen_lion")?.run && cell(seen[2], "tuch")?.icon.endsWith("tuch/blue") && !cell(seen[2], "zeichen"), "mit Banner stehen die Zeichen zur Wahl, das Tuch ist blau");
  ok(cell(seen[5], "zeichen")?.icon.endsWith("tuch/lion_silver") && cell(seen[5], "bord")?.icon.endsWith("tuch/border_silver"), `auf dem Tuch der silberne Löwe mit Bord: ${cell(seen[5], "zeichen")?.icon}`);
  const tabard = find(`${MOD}tabard`);
  equal([tabard?.getDynamicProperty("kaw:color"), tabard?.getDynamicProperty("kaw:crest"), count("minecraft:banner"), count("minecraft:red_dye")], ["blue", crestNumber("lion", 1, true), 1, 2], "der Wappenrock trägt ihn, Banner und Farbstoff bleiben");
  scene("Schneidertisch mit Farbstoff");
  // im Gepäck: Wappenrock, Umhang, Banner, Farbstoff
  seen = await go(["tasche1_tipp", "tasche2_tipp", "ergebnis_tipp"]);
  ok(says(seen[2], "wappenhinweis").includes("hint.dye"), "ein Farbstoff gibt nur die Farbe");
  equal([find(`${MOD}cloak`)?.getDynamicProperty("kaw:color"), find(`${MOD}cloak`)?.getDynamicProperty("kaw:crest"), count("minecraft:red_dye")], ["red", undefined, 1], "der Umhang ist rot, es kostete einen Farbstoff");

  // ---- mit den Fingern bleiben die Listen
  pretendDevice(me, "Touch");
  seen = await go([]);
  ok(seen[0] && !seen[0].page, "mit dem Finger kommt die Liste");
  pretendDevice(me, undefined);
});
