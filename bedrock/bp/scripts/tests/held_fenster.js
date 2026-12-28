// Die gezeichneten Fenster: der Baum (jeder Weg, jeder Zustand), Lernen mit einem Klick, wählen mit dem Finger, das Zubehör, das Hauptmenü mit seinen Kacheln,
// die Einstellungen, die Frage nach der Größe – und zurück zu den Listen.
import { pretendDevice } from "../core/device.js";
import { openHub } from "../core/hub.js";
import { clearAnswers, confirm, decides, list, watchWindows } from "../core/menu.js";
import { openOptionGroup } from "../core/options.js";
import { join, lines, t } from "../core/text.js";
import { bond, forget, openCompanions } from "../companions/bond.js";
import { ItemStack } from "@minecraft/server";
import { ACCESSORIES } from "../data/accessories.js";
import { ARMS, NODES } from "../data/hero.js";
import { FIRST_NODE, ORDER } from "../data/tree_order.js";
import { COLUMNS, FIRST_TILE, ICONS, PAGES, ROWS } from "../data/windows.js";
import { chosen } from "../hero/abilities.js";
import { forgetLook } from "../hero/look.js";
import { openAbilities, openHero } from "../hero/menu_window.js";
import { set, setting } from "../hero/settings.js";
import { hero } from "../hero/state.js";
import { unequip, worn } from "../hero/worn.js";
// (geprüft wird hier die Seite mit den Fächern, die am Handy und mit der Hand auf dem Bildschirm bleibt; das Fenster für Maus und Controller: fenster_brett_held)
import { wornPage as showWorn } from "../hero/worn_view.js";
import { BAG_CELLS, FIRST_BAG, MORE, PIECES, ROOM, SINGLE } from "../data/worn_places.js";
import { IN_BRANCH, NAMES, points, spent } from "../hero/tree.js";
import { face, showTree } from "../hero/tree_view.js";
import { give as giveCoins } from "../core/coins.js";
import { armyLimit } from "../war/army/roster.js";
import { rules, setRaids } from "../war/siege/impacts.js";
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
  equal([windows[0].buttons.length, windows[0].buttons.filter(b => b.icon?.includes("_x")).length], [FIRST_NODE + ORDER.combat.length, ORDER.combat.length - 2], "am Anfang sieht man den ersten Knoten und den gleich dahinter");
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
  ok(!first.page, "am Handy zuerst die Listen");
  set(me, "windows", "normal");
  const taps = [place("strength"), 11];
  decides(me, () => taps.shift());
  await showTree(me, { arm: "combat" });
  equal([points(hero(me), "strength"), taps.length], [1, 0], "Finger: wählen, dann der Knopf");
  pretendDevice(me, PC);
  // Wege und Zurück, neu verteilen
  const titles = [];
  decides(me, window => (titles.push(JSON.stringify(window.title)), [5, 16][titles.length - 1]));
  await showTree(me, { arm: "combat" });
  ok(titles[1].includes("arm.craft") && titles[2].includes("character.title"), `Reiter und Zurück: ${titles}`);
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
  way.push(b => b.findIndex(x => JSON.stringify(x.text ?? "").includes("accessories.title")), b => b.findIndex(x => JSON.stringify(x.text ?? "").includes("kaw.hero.back")));
  await openHub(me);
  ok(path.length === 3 && path[1].includes("accessories.title") && path[2] === path[0], `Hauptmenü, Zubehör, zurück: ${path}`);
  // kennt ein Gerät die Zeichnung nicht, stellt der oberste Knopf auf die Listen um
  let after;
  decides(me, window => (after ? void (after = window) : ((after = window), 0)));
  await showTree(me, { arm: "combat" });
  equal([setting(me, "windows"), after.page], ["plain", undefined], "der oberste Knopf: einfache Fenster");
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
  ok(plain && !plain.page && plain.buttons.length < 16, `einfache Fenster: ${plain?.buttons.length} Knöpfe`);
  set(me, "windows", "normal");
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
  const bagCells = window => window.buttons.slice(FIRST_BAG, FIRST_BAG + BAG_CELLS), names = cells => cells.filter(b => b.run).map(b => b.icon.split("/").pop());
  /** In welcher Zelle ein Teil liegt. */
  const cell = (window, name) => window.buttons.findIndex((b, i) => i >= FIRST_BAG && b.run && b.icon?.endsWith(`/${name}`));
  const [empty] = await click();
  equal(empty.buttons.length, FIRST_BAG + BAG_CELLS, "jeder Platz der Zeichnung hat einen Knopf");
  equal([empty.buttons.slice(PIECES, PIECES + 11).filter(b => !b.run && b.icon.includes("/slot/")).length, names(bagCells(empty))], [11, []], "elf leere Plätze, die nur Auskunft geben, nichts im Gepäck");
  ["strength_ring", "life_ring", "ember_amulet", "cloak", "warding_ring", "strength_ring"].forEach((name, i) => bag(me).setItem(10 + i, new ItemStack(id(name))));
  const [view] = await click();
  equal([names(ROOM.ring.map(i => bagCells(view)[i])).sort(), names(ROOM.necklace.map(i => bagCells(view)[i])), names(ROOM.cloak.map(i => bagCells(view)[i]))],
    [["life_ring", "strength_ring", "warding_ring"], ["ember_amulet"], ["cloak_icon"]], "jede Art in ihrem Fach, gleiche Ringe einmal");
  ok(JSON.stringify(view.buttons[PIECES + 3].text).includes("item.kingdomsatwar:life_ring"), "ein leerer Platz nennt, was passt");
  // ein Klick legt an, ein Klick legt ab – und alles andere bleibt, wo es war
  const ring = cell(view, "life_ring"), put = await click(ring), taken = await click(PIECES + 3);
  equal([own[3], count(me, id("life_ring"))], [undefined, 1], "angelegt und wieder abgelegt");
  ok(put[1].buttons[PIECES + 3].icon.endsWith("life_ring") && put[1].buttons[PIECES + 3].run, "der Ring sitzt am ersten Platz");
  equal([put.length, taken.length, JSON.stringify(put[1].title) === JSON.stringify(put[0].title), names(bagCells(taken[1]))], [2, 2, true, names(bagCells(view))], "nach jedem Klick dieselbe Ansicht");
  equal([cell(put[1], "ember_amulet"), cell(put[1], "cloak_icon")], [cell(view, "ember_amulet"), cell(view, "cloak_icon")], "die anderen Fächer rühren sich nicht");
  // sind beide Plätze belegt, tauscht der Klick mit dem ersten
  await click(cell(view, "life_ring"));
  await click(cell((await click())[0], "strength_ring"));
  const [both] = await click();
  ok(own[3]?.id === id("life_ring") && own[4]?.id === id("strength_ring"), `zwei Ringe: ${JSON.stringify(own)}`);
  ok(JSON.stringify(both.buttons[cell(both, "strength_ring")].text).includes("kaw.hero.worn.same"), "der zweite gleiche Ring sagt, dass er nichts brächte");
  await click(cell(both, "warding_ring"));
  equal([own[3].id, own[4].id, count(me, id("life_ring"))], [id("warding_ring"), id("strength_ring"), 1], "tauschen: keiner geht verloren");
  const [full] = await click();
  ok(JSON.stringify(full.body).includes("accessory.kingdomsatwar.stat."), "rechts die Summe der Werte");
  // mehr, als das Fach fasst
  const many = Object.keys(ACCESSORIES).filter(name => ACCESSORIES[name].slot === "ring" && !["warding_ring", "strength_ring", "life_ring"].includes(name)).slice(0, 10);
  many.forEach((name, i) => bag(me).setItem(18 + i, new ItemStack(id(name))));
  const [crowded] = await click();
  equal([names(ROOM.ring.map(i => bagCells(crowded)[i])).length, crowded.buttons[MORE + 1].text], [8, "§7+4"], "zwölf verschiedene Ringe: acht zu sehen, „+4“");
  many.forEach((_, i) => bag(me).setItem(18 + i));
  // während das Fenster offen stand, wurde das Gepäck umgeräumt: Das Teil findet sich wieder – oder es geschieht nichts
  const move = async change => {
    windows.length = 0;
    decides(me, window => (windows.push(window), windows.length > 1 ? undefined : (change(), cell(window, "ember_amulet"))));
    await showWorn(me);
  };
  await move(() => (bag(me).setItem(12), bag(me).setItem(30, new ItemStack(id("ember_amulet")))));
  equal([own[1]?.id, count(me, id("ember_amulet"))], [id("ember_amulet"), 0], "umgeräumt: trotzdem angelegt");
  unequip(me, 1);
  const before = Object.keys(own).length;
  await move(() => { for (let i = 0; i < 36; i++) if (bag(me).getItem(i)?.typeId === id("ember_amulet")) bag(me).setItem(i, new ItemStack("minecraft:dirt")); });
  equal([Object.keys(own).length, count(me, "minecraft:dirt")], [before, 1], "nicht mehr da: nichts angelegt, nichts verloren");
  decides(me, window => (windows.push(window), clicks.shift()));
  // Rucksack auf dem Rücken: Er lässt sich gleich hier öffnen, statt des Hinweises steht dort ein Knopf
  equal([!!full.buttons[SINGLE + 3]?.run, !!full.buttons[SINGLE + 4]?.text], [false, true], "ohne Rucksack ein Hinweis");
  bag(me).setItem(13, new ItemStack(id("backpack")));
  await click(FIRST_BAG + ROOM.back[0]);
  const [packed] = await click();
  equal([!!packed.buttons[SINGLE + 3]?.run, packed.buttons[SINGLE + 4]?.text], [true, undefined], "mit Rucksack ein Knopf");
  // Controller: Die Auswahl bleibt, wo er gedrückt hat; ist die Zelle leer, steht sie am Platz des Teils
  bag(me).setItem(12, new ItemStack(id("ember_amulet")));
  pretendDevice(me, "Gamepad");
  const marks = [];
  watchWindows((who, window) => marks.push(window.entries.findIndex(({ text }) => /^\{"rawtext":\[\{"text":"§[ac]§1§r/.test(JSON.stringify(text)))));
  await click(cell((await click())[0], "ember_amulet"), PIECES + 1);
  open();
  equal(marks.slice(1), [PIECES, PIECES + 1, PIECES + 1], "die Auswahl folgt dem Teil");
  pretendDevice(me, PC);
  // mit dem Finger: wählen, dann der Knopf
  bag(me).setItem(12, new ItemStack(id("ember_amulet")));
  pretendDevice(me, "Touch");
  set(me, "windows", "normal");
  await click(cell((await click())[0], "ember_amulet"), SINGLE + 2);
  equal(own[1]?.id, id("ember_amulet"), "Finger: wählen, dann anlegen");
  await click(PIECES + 1, SINGLE + 2);
  equal(own[1], undefined, "… und ablegen");
  pretendDevice(me);
  await wait(2);
}, { seconds: 60 });

probe("Held: Hauptmenü, Einstellungen, Größe der Fenster", async ({ ok, equal, player, wait }) => {
  const { me } = await player();
  open();
  pretendDevice(me, PC);
  const { settings } = hero(me), seen = [], text = b => JSON.stringify(b.text ?? "");
  let steps = [];
  /** Klickt der Reihe nach auf die Knöpfe, in deren Text das steht; gibt die Fenster zurück. */
  const click = async (start, ...keys) => {
    seen.length = 0;
    steps = keys;
    await start(me);
    return [...seen];
  };
  decides(me, window => {
    seen.push(window);
    const key = steps.shift();
    return key === undefined ? undefined : typeof key === "number" ? key : window.buttons.findIndex(b => b.run && (b.place === key || text(b).includes(key)));
  });
  // Kacheln: der Held vorn, die Bücher und die Einstellungen in der letzten Reihe, daneben das Kapitel
  scene("Hauptmenü");
  const [hub] = await click(openHub), at = key => hub.buttons.findIndex(b => b.run && text(b).includes(key));
  equal([[PAGES.hub, PAGES.hub_first].includes(hub.page), hub.buttons.length <= FIRST_TILE + COLUMNS * ROWS + 2], [true, true], "das Hauptmenü ist gezeichnet");
  equal(["kaw.hero.menu", "tree.title", "accessories.title", "kingdomsatwar:backpack"].map(at), [1, 2, 3, 4], "die erste Reihe gehört dem Helden, der Rucksack liegt blass da");
  equal(["kaw.story.menu", "kaw.quest.book", "lobby.title", "kaw.progress.title", "kaw.town.menu", "kaw.war.realms", "kaw.begleiter.menu", "kaw.war.army.tile"].map(at).filter((spot, i) => spot >= 0 && spot !== 5 + i), [], "jede Kachel hat ihren festen Platz");
  ok(at("kaw.options.title") > FIRST_TILE + COLUMNS * (ROWS - 1), `die Einstellungen liegen in der letzten Reihe: ${at("kaw.options.title")}`);
  equal([at("kaw.hero.keys.tile") > at("kaw.hub.books"), (await click(openHub, "kaw.hero.keys.tile"))[1]?.page, (await click(openHub, 4))[1]?.page], [true, PAGES.note, PAGES.note], "Tasten und der Weg zum Rucksack: je ein Brief");
  // Was dort als Griff steht, muss stimmen: Zahl der Chronik, 1 (Held), 2 (Fähigkeiten)
  me.getComponent("inventory").container.setItem(8, new ItemStack("kingdomsatwar:chronicle"));
  const page = JSON.stringify((await click(openHub, "kaw.hero.keys.tile"))[1]?.body ?? ""), marks = (await click(openHub, 1))[1], wheel = (await click(openHub, 1, "zeichen1"))[2];
  equal([page.includes("kaw.hero.keys.wheel"), page.includes("9, 1, 2"), page.includes("fish_book.title"), text(marks?.buttons.find(b => b.place === "zeichen1") ?? {}).includes("tab.abilities"),
    JSON.stringify(wheel?.buttons ?? []).includes("kaw.hero.abilities.round")], [true, true, true, true, true], "die Tastenseite nennt das Fähigkeitenrad und das Fischbuch, und 9, 1, 2 öffnet die Fähigkeiten samt Rad");
  equal(hub.buttons.filter(b => b.run && !b.icon).length, 0, "jede Kachel hat ein Bild");
  // Ein Gefährte, der gerade fort ist: zwei Zeilen Text, darum hängt sein Bild daneben
  scene("Gefährte");
  const beast = me.dimension.spawnEntity("kingdomsatwar:snow_leopard", me.location), { id: lost } = beast;
  beast.nameTag = "Räude";
  bond(beast, me, 1);
  beast.remove();
  const friend = (await click(openCompanions, "Räude"))[1];
  forget(me.id, lost);
  equal([friend?.page, friend?.picture], [PAGES.picture, "textures/kaw/item/snow_leopard_spawn_egg"], "die Seite eines Gefährten: ein Brief mit seinem Bild");
  // Einstellungen: ein Klick stellt um, dieselbe Seite steht wieder da
  scene("Einstellungen");
  const hearts = setting(me, "hearts"), pages = await click(openHub, "kaw.options.title", "kaw.options.view", "configuration.heroHearts", "kaw.hero.settings.hud", "gui.back", "gui.back");
  equal([setting(me, "hearts"), setting(me, "hud")], [!hearts, "always"], "umgeschaltet und weitergeschaltet");
  equal([pages.length, text(pages[3].buttons[2]) === text(pages[2].buttons[2]), pages[3].buttons[2].icon === pages[2].buttons[2].icon, pages[6].page], [7, true, false, PAGES.hub], "dieselbe Seite, zweimal zurück ist man im Hauptmenü");
  set(me, "hearts", hearts);
  set(me, "hud", "bar");
  for (const group of ["controls", "sound", "games", "story"]) await click(p => openOptionGroup(p, group));
  // Was für alle gilt: Ein Klick öffnet die Erklärung aus Java und die Möglichkeiten; gewählt ist es sofort so, und die Vorgabe steht dabei
  scene("Welt");
  const world = await click(openHub, "kaw.options.title", "kaw.options.world", "configuration.armyLimit", "64");
  equal([JSON.stringify(world[3]).includes("armyLimit.tooltip"), world.length, armyLimit("niemand")], [true, 5, 64], "größte Armee: erklärt und umgestellt");
  await click(p => openOptionGroup(p, "world"), "configuration.armyLimit", "kaw.options.usual");
  equal(armyLimit("niemand"), 32, "zurück auf die Vorgabe");
  const wanted = ["armyLimit", "tradesBeforePause", "tradePauseMinutes", "siegeBlockDamage", "realmRaids", "raidIntervalDays", "storyInOrder", "helpUp", "campfireCooksFood", "seasonDays"];
  equal(wanted.filter(name => !JSON.stringify(world[2].buttons).includes(`configuration.${name}`)), [], "alle Welt-Einstellungen der Java-Mod, die es hier geben kann");
  const raids = rules().raids;
  await click(p => openOptionGroup(p, "world"), "configuration.realmRaids", "kaw.options.off");
  equal(rules().raids, false, "keine Heerhaufen mehr");
  setRaids(raids);
  // die Größe: Rahmen zum Vergleich, dann gilt sie überall
  scene("Größe");
  await click(p => openOptionGroup(p, "view"), "kaw.hero.windows", "kaw.hero.windows.huge");
  equal([seen.length, seen[1].page, setting(me, "windows"), text({ text: seen[2].buttons[0].info })], [3, PAGES.size, "huge", text({ text: join("§e", t("kaw.hero.windows.huge")) })], "die Größe steht in der Zeile");
  await click(openHub);
  set(me, "windows", "big");
  await click(openHub, "kaw.options.title");
  set(me, "windows", "normal");
  // Ja oder nein, ein langer Text: das Lesefenster
  seen.length = 0;
  const asked = confirm(me, { title: t("kaw.intro.watch"), body: t("kaw.hero.windows.how"), yes: t("gui.yes"), no: t("gui.no") });
  await asked;
  await list(me, { title: "Lang", body: lines(...Array.from({ length: 12 }, () => t("kaw.options.view.body"))), entries: [{ text: t("gui.back"), run: () => 1 }, { header: "Mehr" }, { text: "Nur Text" }, { divider: true }, { text: "Noch einer", info: "§8mit zweiter Zeile", run: () => 1 }] });
  equal(seen.map(window => window.page), [PAGES.note, PAGES.read], "Ja oder nein: ein Brief; viel Text mit mehr darunter: das Lesefenster");
  // Fächer mit Bildern: blättern, ein Ding anklicken, zurück auf dieselbe Seite
  scene("Fächer");
  const picks = [], show = () => list(me, { icons: true, title: "Fächer", body: "Hundert Äpfel", entries: [
    ...Array.from({ length: 100 }, (_, i) => ({ text: `Apfel ${i}`, info: "§7rot", icon: "textures/items/apple", run: () => (picks.push(i), show()) })),
    { text: "Alle nehmen", run: () => picks.push("alle") }, { text: t("gui.back"), run: () => picks.push("zurück") }] });
  await click(show, "kaw.menu.next", "Apfel 90", "Alle nehmen");
  equal([picks, seen.map(window => window.page).filter(page => page !== PAGES.icons)], [[90, "alle"], []], "Raster: blättern, wählen, eine Aktion");
  const apples = window => window.buttons.filter(b => b.icon?.endsWith("apple")).length;
  equal(seen.slice(0, 3).map(apples), [ICONS, 100 - ICONS, 100 - ICONS], "nach der Wahl dieselbe Seite");
  // „Zurück“ steht immer im ersten Knopf, mit seinem eigenen Bild; gibt es keins, schließt er. Lange Listen blättern in der Leiste.
  scene("Leiste");
  const windows = [];
  watchWindows((_, window) => void windows.push(window));
  const rows = n => Array.from({ length: n }, (_, i) => ({ text: `Nr. ${i}`, info: "§7x", run: () => undefined })), signs = ({ entries }) => entries.slice(0, 5).map(e => [JSON.stringify(e.text).match(/§0(§.)?/)?.[1] ?? "", e.icon?.split("/").pop() ?? ""].join(":"));
  await click(() => list(me, { title: "Kurz", entries: [{ text: join("§8", t("kaw.admin.back")), icon: "textures/items/apple", run: () => 1 }, ...rows(4)] }));
  await click(() => list(me, { title: "Rücken", entries: [{ text: t("accessory.kingdomsatwar.slot.back"), run: () => 1 }, ...rows(4)] }));
  await click(() => list(me, { title: "Ende", entries: [...rows(4), { text: t("kaw.trade.bye"), run: () => 1 }] }));
  await click(() => list(me, { title: "Lang", entries: [...rows(40), { text: t("gui.back"), run: () => 1 }] }));
  watchWindows(undefined);
  equal(windows.map(signs), [["§a:zurueck", ":punkt", ":punkt", ":punkt", ":punkt"], ["§a:schluss", ":punkt", ":punkt", ":punkt", ":punkt"], ["§a:schluss", ":punkt", ":punkt", ":punkt", ":punkt"], ["§a:zurueck", "§r:", "§c:", "§d:", ":punkt"]], "die Leiste unten");
  // Rad und Karten wie in Java: feste Plätze; passt es nicht darauf, ist es eine Liste
  scene("Rad und Karten");
  teach(me, { sprint: 1, war_cry: 1 }, 60);
  watchWindows((_, window) => void windows.push(window));
  windows.length = 0;
  // mit der Maus wie in Java: das Fenster des Helden mit seinen beiden Reitern, dahinter das Rad (tests/fenster_brett.js bedient es); mit dem Finger Liste und Heldenblatt
  const ability = await click(openAbilities, "kann1", "rad");
  equal([ability.map(({ page }) => page), chosen(me)], [[PAGES.board_koennen, PAGES.board_koennen, PAGES.board_rad], "war_cry"], "Fähigkeiten: ein Klick wählt, das Rad geht auf");
  pretendDevice(me, "Touch");
  const [, more] = await click(openAbilities, "ability.war_cry");
  equal([more.page, windows.at(-1).entries.length, windows.at(-1).entries[3].icon], [PAGES.picture, 4, "textures/kaw/gui/hero/ability/war_cry"], "ihr Bild hängt neben dem Brief: der Knopf nach „Zurück“ und den beiden unten");
  const [sheet] = await click(openHero);
  equal([sheet.page, sheet.buttons.length >= 4, sheet.buttons.every(b => b.icon)], [PAGES.sheet, true, true], "das Heldenblatt: lauter Kacheln mit Bild");
  // Wer lange spielt: Die Zeile mit den Biomen trägt nur noch diese, die Tode stehen auf ihrer Kachel
  const { biomes, deaths } = hero(me);
  Object.assign(hero(me), { biomes: Array.from({ length: 45 }, (_, i) => `probe_${i}`), deaths: 27 });
  const [late] = await click(openHero), told = JSON.stringify(late.body);
  equal([/character\.biomes[^\n]*45/.test(told), told.includes("27"), late.buttons.some(b => /deaths\.tile.*27/.test(text(b)))], [true, false, true], "45 Biome, 27 Tode");
  Object.assign(hero(me), { biomes, deaths });
  pretendDevice(me, PC);
  const laid = n => list(me, { title: "Karten", body: t("kaw.mode.body"), cards: true, entries: rows(n) });
  await click(() => laid(3));
  await click(() => laid(5));
  watchWindows(undefined);
  equal(windows.slice(-2).map(({ grid, entries }) => [grid, entries.length]), [[PAGES.cards, 5], [PAGES.list, 6]], "drei Karten liegen aus, fünf sind eine Liste");
  // Listen von Minecraft: wie früher
  set(me, "windows", "plain");
  const [gray] = await click(openHub);
  equal([gray.page, gray.buttons.length <= 11], [undefined, true], "einfache Listen: das Hauptmenü als Liste");
  // Wer unsere Fenster dreimal nur schließt und nie etwas anklickt, bekommt die Listen
  const before = { ...settings };
  for (const name of ["windows", "plain", "asked"]) delete settings[name];
  forgetLook(me);
  answers(me, []);
  clearAnswers();
  Object.assign(settings, before);
  set(me, "windows", "normal");
  pretendDevice(me);
  await wait(2);
}, { seconds: 60 });
