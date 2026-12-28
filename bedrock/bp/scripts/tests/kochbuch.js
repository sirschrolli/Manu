// Das Kochbuch (craft/cookbook.js) mit der Maus bedient: Liste, Lesezeichen, Menge, Fisch, Kochen und danach zurück ins Buch. Was darin steht, schreibt „augen“ mit; tools/fenster.py malt es.
import { pretendDevice } from "../core/device.js";
import { clearAnswers, decides } from "../core/menu.js";
import { countOf, give, stock } from "../craft/bag.js";
import { openBook } from "../craft/cookbook.js";
import { DISHES, dish } from "../craft/dishes.js";
import { homeDish } from "../craft/home.js";
import { cookbook, forgetRecipes, learn, open as openStation } from "../craft/kitchen.js";
import { click, playing, session } from "../craft/play.js";
import { species } from "../fishing/kinds.js";
import { fishStack } from "../fishing/stack.js";
import { open, scene } from "./lib/augen.js";
import { bot } from "./lib/bot.js";
import { probe } from "./lib/probe.js";

const mc = name => `minecraft:${name}`, STATIONS = { stove: "kitchen_stove", oven: "bake_oven", board: "cutting_board" };
/** Was jemand nach einem Tag so dabeihat */
const BAG = { beef: 44, potato: 23, wheat: 40, cod: 7, brown_mushroom: 9, red_mushroom: 4, bowl: 6, poppy: 3, apple: 5, gold_ingot: 17, sugar: 12, egg: 3, carrot: 11 };
const cell = (window, place) => window?.buttons?.find(one => one?.place === place);
const says = (window, place) => JSON.stringify(cell(window, place)?.ready ?? "");
const live = (window, place) => !!cell(window, place)?.run;

probe("Kochbuch", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } }), bag = me.getComponent("minecraft:inventory").container, blocks = {};
  let i = 0;
  for (const [name, type] of Object.entries(STATIONS)) (blocks[name] = dimension.getBlock({ x: at.x + 2, y: at.y, z: at.z + 2 * i++ })).setType(`kingdomsatwar:${type}`);
  const fill = () => (bag.clearAll(), Object.entries(BAG).forEach(([id, count]) => give(me, mc(id), count)));
  /** Öffnet das Buch und drückt der Reihe nach diese Plätze; gibt alle Fenster zurück. */
  const walk = async (show, steps = []) => {
    const seen = [], rest = [...steps];
    decides(me, window => (seen.push(window), rest.shift()));
    await show();
    decides(me, () => undefined);
    equal(rest, [], "alles gedrückt");
    return seen;
  };
  open();
  pretendDevice(me, "KeyboardAndMouse");
  forgetRecipes();
  fill();

  // Der erste Blick an jeder Kochstelle: ein Fenster, die einfache Küche oben, gewählt ist etwas, das jetzt gleich geht
  for (const [name, block] of Object.entries(blocks)) {
    scene(`${name} voll`);
    const [window, more] = await walk(() => openStation(me, block));
    equal([window?.page?.slice(-4), more, says(window, "gericht0").includes("kitchen.kingdomsatwar.home"), live(window, "kochen")], ["§e§0", undefined, true, true], `${name}: ein Fenster, es kann losgehen`);
  }
  // … und mit leeren Taschen: alles steht da, nichts lässt sich kochen
  bag.clearAll();
  scene("leer");
  const [empty] = await walk(() => openStation(me, blocks.stove));
  ok(!live(empty, "kochen") && says(empty, "kochen").includes("missing") && says(empty, "zutat0_tipp").includes("have"), "leere Taschen: „Es fehlen Zutaten“");

  // Liste und Lesezeichen
  fill();
  scene("Blättern");
  let seen = await walk(() => openBook(me, blocks.stove, { dish: homeDish.get(mc("cooked_beef")) }), ["gericht6", "marke1", "gericht3", "runter", "hoch"]);
  const picked = window => Array.from({ length: 33 }, (_, n) => n).filter(n => /§c§[367]/.test(says(window, `gericht${n}`)));
  equal([seen.length, picked(seen[1])], [6, [6]], "ein Klick wählt ein Gericht, die Liste bleibt stehen");
  ok(says(seen[2], "gericht0").includes("world.overworld"), "das Lesezeichen springt zur Oberwelt");
  equal([picked(seen[3]), says(seen[3], "gericht3").includes("§c§7"), live(seen[3], "kochen"), says(seen[3], "fehlt").includes("recipe_missing")], [[3], true, false, true], "ein Gericht ohne Rezept: Schloss, kein Kochen");
  ok(!says(seen[4], "gericht0").includes("world.overworld") && says(seen[5], "gericht0").includes("world.overworld"), "hinunter und wieder hinauf");

  // Menge
  scene("Menge");
  seen = await walk(() => openBook(me, blocks.stove, { dish: homeDish.get(mc("cooked_beef")) }), ["mehr10", "mehr", "alles", "weniger"]);
  const amount = window => says(window, "zahl_wort").replace(/§./g, "").match(/\d+/)?.[0];
  equal(seen.map(amount), ["1", "11", "12", "44", "43"], "die Menge");
  equal([live(seen[0], "weniger"), live(seen[3], "mehr"), live(seen[3], "alles")], [false, false, false], "am Ende geht es nicht weiter");

  // Kochen, und der Klick auf das fertige Gericht führt zurück ins Buch
  scene("Kochen");
  await walk(() => openBook(me, blocks.stove, { dish: homeDish.get(mc("cooked_beef")), amount: 12 }), ["kochen"]);
  await wait(3);
  if (!ok(playing(me), "das Minispiel läuft")) return;
  await bot(me, wait, { show: true });
  await wait(2);
  equal([countOf(me, one => one.typeId === mc("beef")), !!session(me)?.game.shown], [32, true], "zwölf gebraten, das fertige Gericht steht da");
  const back = [];
  decides(me, window => void back.push(window));
  await wait(24);
  click(me);
  await wait(6);
  equal([back.length, picked(back[0]).length, amount(back[0])], [1, 1, "12"], "ein Klick, und das Buch liegt wieder da");
  decides(me, () => undefined);

  // Welcher Fisch hineinkommt
  scene("Fisch");
  const soup = dish.get("river_fish_soup"), kinds = [];
  for (let n = 0; n < 4000 && kinds.length < 3; n++) {
    const fish = species(n);
    if (fish.item?.startsWith("kingdomsatwar:") && fish.biome === undefined && !kinds.some(one => one.rarity === fish.rarity)) kinds.push(fish);
  }
  learn(soup.id);
  for (const need of soup.needs) if (!need.fish) give(me, need.items[0], need.count);
  for (const fish of kinds) give(me, fishStack(fish.id));
  const [first] = await walk(() => openBook(me, blocks.stove, { dish: soup }));
  if (live(first, "fisch0_rechts")) {
    seen = await walk(() => openBook(me, blocks.stove, { dish: soup }), ["fisch0_rechts", "fisch0_links"]);
    ok(says(seen[0], "zutat0") !== says(seen[1], "zutat0") && says(seen[0], "zutat0") === says(seen[2], "zutat0"), `die Pfeile wechseln den Fisch: ${says(seen[1], "zutat0")}`);
  } else console.warn(`[KAW] KOCHBUCH nur ein passender Fisch: ${kinds.map(({ id }) => id)}`);
  ok(live(first, "kochen") || !says(first, "zutat0_tipp").includes("haken"), "mit Rezept und Zutaten geht es los");

  // Das Kochbuch unterwegs: zum Nachschlagen, ohne Knopf
  scene("Kochbuch");
  const [hub] = await walk(() => cookbook(me));
  equal([live(hub, "kochen"), says(hub, "kochen"), says(hub, "wo").includes("station")], [false, '""', true], "unterwegs steht da, wo man es kocht");
  // jedes Gericht einmal aufgeschlagen
  const broken = [];
  for (const [n, d] of [...homeDish.values(), ...DISHES].entries()) {
    try {
      await walk(() => openBook(me, blocks[d.station], { dish: d }));
    } catch (error) {
      broken.push(`${d.id}: ${error}`);
    }
    if (n % 12 === 11) await wait(1);
  }
  equal(broken, [], "jedes Gericht lässt sich aufschlagen");

  // Wie lange der Server dafür rechnet, wenn das ganze Gepäck voll verschiedener Fische ist
  bag.clearAll();
  for (let n = 0, slot = 0; n < 8000 && slot < 36; n += 97) if (species(n).item?.startsWith("kingdomsatwar:")) bag.setItem(slot++, fishStack(species(n).id, 2));
  const time = async show => {
    const start = Date.now();
    for (let n = 0; n < 4; n++) decides(me, () => undefined), void show();
    return (Date.now() - start) / 4;
  };
  const ms = [await time(() => openBook(me, blocks.stove)), await time(() => openBook(me, undefined))];
  console.warn(`[KAW] KOCHBUCH mit ${stock(me).length} Fischarten im Gepäck: Herd ${ms[0].toFixed(1)} ms, überall ${ms[1].toFixed(1)} ms`);
  ok(ms.every(one => one < 45), `kein Fenster lässt den Server stocken: ${ms.map(one => one.toFixed(1))}`);
  pretendDevice(me);
  clearAnswers();
  forgetRecipes();
}, { seconds: 110 });
