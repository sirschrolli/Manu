// Die Fenster der Küche zum Ansehen: Diese Probe schreibt sie mit den echten Namen ins Protokoll, tools/fenster.py zeichnet sie von dort (jede Kochstelle mit vollen und mit leeren Taschen, alle
// einfachen Gerichte, ein paar davon aufgeschlagen, das Kochbuch, die Einstellung für das Lagerfeuer).
import { pretendDevice } from "../core/device.js";
import { HOME } from "../data/recipes_home.js";
import { answers as prepare, clearAnswers } from "../core/menu.js";
import { openOptionGroup } from "../core/options.js";
import { give, nameOf } from "../craft/bag.js";
import { homeBook, homeDish, showAll, showHome } from "../craft/home.js";
import { cookbook, open as openStation } from "../craft/kitchen.js";
import { open, scene } from "./lib/augen.js";
import { probe } from "./lib/probe.js";

const STATIONS = { stove: "kitchen_stove", oven: "bake_oven", board: "cutting_board" };
/** Was jemand nach einem Tag so dabeihat */
const BAG = { "minecraft:beef": 44, "minecraft:potato": 23, "minecraft:wheat": 40, "minecraft:cod": 7, "minecraft:brown_mushroom": 9, "minecraft:red_mushroom": 4, "minecraft:bowl": 6, "minecraft:poppy": 2,
  "minecraft:apple": 5, "minecraft:gold_ingot": 17, "minecraft:sugar": 12, "minecraft:egg": 3, "minecraft:carrot": 11 };

probe("Küche: Fenster zum Ansehen", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container, nothing = () => undefined;
  // die Namen, wie das Spiel sie nennt (gegen Mojangs texts/en_US.lang zu halten: Blumen heißen dort tile.red_flower.…)
  const things = [...new Set(HOME.flatMap(d => [d.item, d.with, ...d.needs.flatMap(need => need.items)]).filter(id => id?.startsWith("minecraft:")))];
  for (let from = 0; from < things.length; from += 25) console.warn(`[KAW] SCHLUESSEL ${JSON.stringify(Object.fromEntries(things.slice(from, from + 25).map(id => [id.slice(10), nameOf(id).translate])))}`);
  ok(things.every(id => /^(item|tile)\./.test(nameOf(id).translate)), `${things.length} Dinge von Minecraft haben einen Namen`);
  open();
  pretendDevice(me, "KeyboardAndMouse");
  const look = async show => { prepare(me, []); await show(); clearAnswers(me); await wait(1); };
  let i = 0;
  for (const [name, type] of Object.entries(STATIONS)) {
    const block = dimension.getBlock({ x: at.x + 2, y: at.y, z: at.z + 2 * i++ });
    block.setType(`kingdomsatwar:${type}`);
    for (const full of [true, false]) {
      scene(`${type} ${full ? "voll" : "leer"}`);
      bag.clearAll();
      if (full) for (const [id, count] of Object.entries(BAG)) give(me, id, count);
      await look(() => openStation(me, block));
      await look(() => showAll(me, block, name, nothing));
    }
  }
  for (const [id, count] of Object.entries(BAG)) give(me, id, count);
  const stove = dimension.getBlock({ x: at.x + 2, y: at.y, z: at.z });
  scene("Gerichte");
  await look(() => showHome(me, stove, homeDish.get("minecraft:cooked_beef"), nothing, 12));
  await look(() => showHome(me, stove, homeDish.get("minecraft:suspicious_stew_from_poppy"), nothing, 2));
  await look(() => showHome(me, undefined, homeDish.get("minecraft:golden_apple"), nothing));
  scene("Kochbuch");
  await look(() => cookbook(me));
  await look(() => homeBook(me, nothing));
  scene("Einstellung");
  await look(() => openOptionGroup(me, "games"));
  ok(bag.size > 0, "gezeichnet");
}, { seconds: 60 });
