// Die gezeichneten Fenster des Helden: der Baum (jeder Weg, jeder Zustand), Lernen mit einem Klick, wählen mit dem Finger, zurück zu den Listen.
import { pretendDevice } from "../core/device.js";
import { openHub } from "../core/hub.js";
import { decides, watchWindows } from "../core/menu.js";
import { ItemStack } from "@minecraft/server";
import { ARMS, NODES } from "../data/hero.js";
import { FIRST_NODE, ORDER } from "../data/tree_order.js";
import { set, setting } from "../hero/settings.js";
import { hero } from "../hero/state.js";
import { worn } from "../hero/worn.js";
import { showWorn } from "../hero/worn_view.js";
import { BAG_CELLS, FIRST_BAG, PIECES, RIMS, SINGLE } from "../data/worn_places.js";
import { IN_BRANCH, NAMES, points, spent } from "../hero/tree.js";
import { face, showTree } from "../hero/tree_view.js";
import { give as giveCoins } from "../core/coins.js";
import { open, scene } from "./lib/augen.js";
import { bag, count, teach } from "./lib/hero.js";
import { answers, probe } from "./lib/probe.js";

const PC = "KeyboardAndMouse", place = name => FIRST_NODE + Object.values(ORDER).find(list => list.includes(name)).indexOf(name);

probe("Held: Baumfenster", async ({ ok, equal, player, wait }) => {
  const { me } = await player();
  open();
  pretendDevice(me, PC);
  equal(NAMES.filter(name => name !== "legend" && !Object.values(ORDER).some(list => list.includes(name))), [], "jeder Knoten hat seinen Platz");
  // was in den Fenstern steht: ein Anfänger, einer mitten drin, einer mit allem – für jeden Weg (tools/fenster.py zeichnet sie nach)
  const windows = [];
  const look = window => void windows.push(window);
  decides(me, look);
  scene("Anfänger");
  await showTree(me, { arm: "combat" });
  equal([windows[0].buttons.length, windows[0].buttons.filter(b => b.icon?.includes("_x")).length], [FIRST_NODE + ORDER.combat.length, ORDER.combat.length - 1], "am Anfang ist alles verborgen außer dem ersten Knoten");
  scene("Mitte");
  const middle = {};
  Object.keys(ARMS).forEach((arm, a) => ORDER[arm].forEach((name, i) => {
    const { p: parent, n: need, m: most, l: level, tier } = NODES[name];
    if (parent && (middle[parent] ?? 0) < need || level > 260 || tier === 3 || (i * 7 + a * 3) % 11 === 0) return;
    middle[name] = (i * 5 + a) % 4 ? most : Math.max(1, Math.min(most, Math.ceil(most * ((i % 7) + 1) / 8)));
  }));
  teach(me, middle, 700);
  for (const arm of Object.keys(ARMS)) await showTree(me, { arm });
  await showTree(me, { name: "strength" });
  await showTree(me, { arm: "star" });
  scene("Alles");
  teach(me, Object.fromEntries(NAMES.map(name => [name, NODES[name].m])), 1000);
  for (const arm of Object.keys(ARMS)) await showTree(me, { arm });

  // wie lange der Server daran rechnet, und wie groß es wird
  let bytes = 0;
  decides(me, () => undefined);
  watchWindows(undefined);
  const since = Date.now();
  for (let i = 0; i < 20; i++) await showTree(me, { arm: "combat" });
  const took = (Date.now() - since) / 20;
  watchWindows((who, window) => void (bytes = JSON.stringify(window).length));
  await showTree(me, { arm: "combat" });
  open();
  ok(took < 40 && bytes < 90000, `der größte Weg: ${took.toFixed(1)} ms, ${(bytes / 1000).toFixed(0)} kB`);
  console.warn(`[KAW] MESSUNG Baumfenster: ${took.toFixed(1)} ms, ${(bytes / 1000).toFixed(0)} kB`);

  // lernen: ein Klick, ein Punkt, der Knoten bleibt gewählt; dann mehr auf einmal
  const trunk = Object.fromEntries(IN_BRANCH.trunk_combat.map(name => [name, NODES[name].m])), used = Object.values(trunk).reduce((a, b) => a + b, 0);
  teach(me, trunk, used + 13);
  const shown = [], steps = [place("strength"), 12, 13];
  decides(me, window => (shown.push(window), steps.shift()));
  await showTree(me, { arm: "combat" });
  equal([points(hero(me), "strength"), spent(hero(me)), shown.length], [13, used + 13, 4], "Klick: einer, „+5“: fünf, „Alle“: der Rest");
  ok(shown[1].buttons[place("strength")].icon.endsWith("w"), `der Knoten bleibt gewählt: ${shown[1].buttons[place("strength")].icon}`);
  equal(shown.map(window => window.buttons.slice(11, 14).filter(b => b.run).length), [0, 3, 3, 0], "Knöpfe zum Lernen nur, solange es etwas zu lernen gibt");
  // was nicht geht, wird nur gewählt
  decides(me, window => (shown.push(window), window.buttons[place("critical")].icon.endsWith("w") ? undefined : place("critical")));
  await showTree(me, { arm: "combat" });
  equal([points(hero(me), "critical"), shown.length], [0, 6], "ohne freie Punkte: nur Auskunft");
  // mit dem Finger: erst wählen, dann lernen
  teach(me, trunk, used + 3);
  pretendDevice(me, "Touch");
  let first;
  decides(me, window => void (first ??= window));
  await showTree(me, { arm: "combat" });
  ok(!first.mark, "am Handy zuerst die Listen");
  set(me, "plain", false);
  const taps = [place("strength"), 11];
  decides(me, () => taps.shift());
  await showTree(me, { arm: "combat" });
  equal([points(hero(me), "strength"), taps.length], [1, 0], "Finger: wählen, dann der Knopf");
  pretendDevice(me, PC);
  // Wege und Zurück, neu verteilen
  const titles = [];
  decides(me, window => (titles.push(JSON.stringify(window.title)), [5, 16][titles.length - 1]));
  await showTree(me, { arm: "combat" });
  ok(titles[1].includes("arm.craft") && titles[2].includes("kaw.hero.menu"), `Reiter und Zurück: ${titles}`);
  giveCoins(me, 5000);
  answers(me, [10, true]);
  await showTree(me);
  equal(spent(hero(me)), 0, "neu verteilt");
  // vom Hauptmenü mit einem Klick zum Baum, „Zurück“ führt wieder dorthin
  const path = [], way = [b => b.findIndex(x => JSON.stringify(x.text ?? "").includes("gui.kingdomsatwar.tree.title")), () => 16];
  decides(me, ({ title, buttons }) => (path.push(JSON.stringify(title)), way.shift()?.(buttons)));
  await openHub(me);
  ok(path.length === 3 && path[0].includes("kaw.hub.title") && path[1].includes("tree.title") && path[2] === path[0], `Hauptmenü, Baum, zurück: ${path}`);
  path.length = 0;
  way.push(b => b.findIndex(x => JSON.stringify(x.text ?? "").includes("accessories.title")), () => SINGLE + 5);
  await openHub(me);
  ok(path.length === 3 && path[1].includes("accessories.title") && path[2] === path[0], `Hauptmenü, Zubehör, zurück: ${path}`);
  // kennt ein Gerät die Zeichnung nicht, stellt der oberste Knopf auf die Listen um
  let after;
  decides(me, window => (after ? void (after = window) : ((after = window), 0)));
  await showTree(me, { arm: "combat" });
  ok(setting(me, "plain") && !after.mark, "der oberste Knopf: einfache Fenster");
  // auch die einfachen Listen führen vom Hauptmenü her genau einmal zurück
  for (const [key, title] of [["accessories.title", "accessories.title"], ["gui.kingdomsatwar.tree.title", "tree.title"]]) {
    const lists = [];
    decides(me, window => (lists.push(window), lists.length > 1 ? undefined : window.buttons.findIndex(x => JSON.stringify(x.text ?? "").includes(key))));
    await openHub(me);
    const backs = lists[1].buttons.filter(b => /"(gui|kaw\.hero)\.back"/.test(JSON.stringify(b.text)));
    equal([lists.length, JSON.stringify(lists[1].title).includes(title), backs.length], [2, true, 1], `Liste aus dem Hauptmenü: ${title}`);
  }
  // die alten Listen
  let plain;
  decides(me, window => void (plain = window));
  await showTree(me, { arm: "combat" });
  ok(plain && !plain.mark && plain.buttons.length < 16, `einfache Fenster: ${plain?.buttons.length} Knöpfe`);
  set(me, "plain", false);
  equal([face(hero(me), "combat_1").split("/").pop(), face(hero(me), "critical").split("/").pop()], ["rund_f0", "rund_x"], "Bilder der Zustände");
  pretendDevice(me);
  await wait(2);
}, { seconds: 90 });

probe("Held: Zubehörfenster", async ({ ok, equal, player, wait }) => {
  const { me } = await player();
  open();
  pretendDevice(me, PC);
  const own = worn(me), id = name => `kingdomsatwar:${name}`, windows = [];
  let clicks = [];
  decides(me, window => (windows.push(window), clicks.shift()));
  /** Klickt nacheinander auf diese Plätze; gibt die Fenster zurück, die dabei aufgingen. */
  const click = async (...places) => ((windows.length = 0), (clicks = places), await showWorn(me), [...windows]);
  const shown = window => window.buttons.slice(FIRST_BAG, FIRST_BAG + BAG_CELLS).filter(b => b.run).map(b => b.icon.split("/").pop());
  const [empty] = await click();
  equal(empty.buttons.length, FIRST_BAG + BAG_CELLS, "jeder Platz der Zeichnung hat einen Knopf");
  equal([empty.buttons.slice(PIECES, PIECES + 11).filter(b => b.run && b.icon.includes("/slot/")).length, shown(empty)], [11, []], "elf leere Plätze, nichts im Gepäck");
  ["strength_ring", "life_ring", "ember_amulet", "cloak", "warding_ring"].forEach((name, i) => bag(me).setItem(10 + i, new ItemStack(id(name))));
  // ein Klick legt an, ein Klick legt ab
  const put = await click(FIRST_BAG);
  equal([own[3]?.id, count(me, id("strength_ring")), shown(put[1])], [id("strength_ring"), 0, ["life_ring", "ember_amulet", "cloak_icon", "warding_ring"]], "ein Klick legt an");
  ok(put[1].buttons[RIMS + 3].icon.endsWith("voll"), "der Platz ist belegt");
  await click(PIECES + 3);
  equal([own[3], count(me, id("strength_ring"))], [undefined, 1], "ein Klick legt ab");
  // ein leerer Platz zeigt nur, was dorthin passt – und genau dorthin kommt es
  const second = await click(PIECES + 4, FIRST_BAG);
  equal(shown(second[1]).sort(), ["life_ring", "strength_ring", "warding_ring"], "nur Ringe");
  ok(second[1].buttons[RIMS + 4].icon.endsWith("wahl"), "der Platz ist gewählt");
  const first = own[4]?.id;
  ok(first && !own[3], `auf den gewählten Platz: ${JSON.stringify(own)}`);
  // sind beide belegt, tauscht der Klick
  await click(FIRST_BAG);
  await click(FIRST_BAG);
  equal([!!own[3], !!own[4], ["strength_ring", "life_ring", "warding_ring"].reduce((sum, name) => sum + count(me, id(name)), 0)], [true, true, 1], "tauschen: keiner geht verloren");
  const [full] = await click();
  ok(JSON.stringify(full.body).includes("accessory.kingdomsatwar.stat."), "rechts die Summe der Werte");
  // während das Fenster offen stand, wurde das Gepäck umgeräumt
  windows.length = 0;
  const before = { ...own };
  decides(me, window => {
    windows.push(window);
    if (windows.length > 1) return undefined;
    for (let i = 10; i < 15; i++) bag(me).setItem(i, new ItemStack("minecraft:dirt"));
    return FIRST_BAG;
  });
  await showWorn(me);
  equal([Object.keys(own), count(me, "minecraft:dirt")], [Object.keys(before), 5], "umgeräumt: nichts angelegt, nichts verloren");
  // mit dem Finger: wählen, dann der Knopf
  bag(me).setItem(12, new ItemStack(id("ember_amulet")));
  pretendDevice(me, "Touch");
  set(me, "plain", false);
  decides(me, window => (windows.push(window), clicks.shift()));
  await click(FIRST_BAG, 25);
  equal(own[1]?.id, id("ember_amulet"), "Finger: wählen, dann anlegen");
  await click(PIECES + 1, 25);
  equal(own[1], undefined, "… und ablegen");
  pretendDevice(me);
  await wait(2);
}, { seconds: 60 });
