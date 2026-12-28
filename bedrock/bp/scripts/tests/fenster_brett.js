// Die Fenster mit eigenem Aufbau (core/board.js): die Siedlung mit allen Reitern und der Handel, so bedient, wie es mit der Maus geht – ein Klick auf „Anheuern“ heuert an, ein Klick auf einen
// Bau nimmt seinen Plan, ein Klick auf ein Angebot ist ein Handel. Geantwortet wird mit dem Namen des Platzes. Was darin steht, schreibt „augen“ mit; tools/fenster.py malt es.
import { BlockPermutation, ItemStack, world } from "@minecraft/server";
import { pictured } from "../core/board.js";
import { give, total } from "../core/coins.js";
import { pretendDevice } from "../core/device.js";
import { showPigeon } from "../companions/pigeon/view.js";
import { decides } from "../core/menu.js";
import { write } from "../core/store.js";
import { join, t } from "../core/text.js";
import { offer, openTrade, shop } from "../core/trade.js";
import { NODES } from "../data/hero.js";
import { showTable } from "../dungeon/table.js";
import { openPath } from "../events/vampire/path.js";
import { of as vampireOf, total as essenceFor } from "../events/vampire/state.js";
import { deposit, openBag } from "../fishing/bag.js";
import { bookMenu } from "../fishing/book.js";
import { species, watersOf } from "../fishing/kinds.js";
import { record, tasted } from "../fishing/log.js";
import { chosen } from "../hero/abilities.js";
import { BOARDS } from "../data/boards.js";
import { openHero } from "../hero/menu_window.js";
import { unequip, worn } from "../hero/worn.js";
import { showWorn } from "../hero/worn_view.js";
import { openBoard } from "../story/board.js";
import { resetChains } from "../story/chains.js";
import { openGroup, partyOf, resetGroups } from "../story/group.js";
import { log, resetQuests, template } from "../story/quests.js";
import { arrive, ask as askStart, forgetRoom, resetStart, skipStart, startState } from "../story/start.js";
import { reach, resetPlayer } from "../story/state.js";
import { citizensOf, spawnCitizen } from "../town/citizens.js";
import { addReputation } from "../town/reputation.js";
import { openShop } from "../town/shop.js";
import { startSite } from "../town/sites.js";
import { addTown, removeTown, today } from "../town/state.js";
import { openTown } from "../town/windows.js";
import { dismiss, raise as muster } from "../war/army/men.js";
import { mercenariesAt, refill } from "../war/army/mercenaries.js";
import { menOf } from "../war/army/roster.js";
import { total as expNeeded } from "../war/army/veterancy.js";
import { camp, openBoard as openMercenaries, openTable } from "../war/army/windows.js";
import { openBoard as openWanted, openPoster } from "../war/bounty/board.js";
import { openLedger } from "../war/bounty/jail.js";
import { showLedger } from "../war/bounty/view.js";
import { setShare } from "../war/fighter.js";
import { standing } from "../war/realm/diplomacy.js";
import { openEnvoy } from "../war/realm/envoy.js";
import { realmOf } from "../war/realm/realms.js";
import { openBoard as openLists } from "../war/tourney/board.js";
import { open as eyes, scene } from "./lib/augen.js";
import { count, teach } from "./lib/hero.js";
import { probe } from "./lib/probe.js";
import { endTown, newTown, raise, storage } from "./lib/siedlung.js";

const PC = "KeyboardAndMouse", PAD = "Gamepad", G = "gui.kingdomsatwar.town.";
/** Öffnet ein Fenster und geht die Schritte durch (Name eines Platzes, Ja/Nein, Werte eines Formulars); gibt alle Fenster zurück, die dabei aufgingen. */
async function walk(player, open, steps = []) {
  const seen = [], rest = [...steps];
  decides(player, window => (seen.push(window), rest.shift()));
  await open();
  decides(player, () => undefined);
  if (rest.length) console.warn(`[KAW] nicht mehr gebraucht: ${JSON.stringify(rest)} – offen waren ${JSON.stringify(seen.map(({ page, title }) => page ?? title))}`);
  return seen;
}
const cell = (window, place) => window?.buttons?.find(one => one?.place === place);
const says = (window, place) => JSON.stringify(cell(window, place)?.ready ?? "");

probe("fenster_brett", async ({ ok, equal, player, dimension, at, wait }) => {
  eyes();
  world.setTimeOfDay(3000);
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 3.5 } }), bag = me.getComponent("minecraft:inventory").container;
  me.runCommand("clear @s");
  dimension.runCommand(`fill ${at.x - 30} ${at.y - 1} ${at.z - 30} ${at.x + 30} ${at.y - 1} ${at.z + 30} stone`);
  const town = newTown(me, dimension, { x: at.x, y: at.y, z: at.z }, "Weidenhain"), open = () => () => openTown(me, town);
  pretendDevice(me, "Touch");
  equal(pictured(me), false, "Mit dem Finger bleiben die Listen");
  pretendDevice(me, PC);
  ok(pictured(me), "Mit Maus kommt die Zeichnung");
  give(me, 900);

  // ---- der erste Blick: ein Lager ohne alles
  scene("Lager");
  let seen = await walk(me, open());
  equal([seen.length, seen[0]?.page.slice(-4)], [1, "§w§0"], "das Stadtfenster");
  ok(says(seen[0], "bau_leer").includes("no_projects") && says(seen[0], "rat").includes("no_builder"), `Übersicht ohne Baustelle: ${says(seen[0], "rat").slice(0, 200)}`);
  // anheuern: Reiter, Knopf – zwei Klicks; das Fenster bleibt offen und sagt, was geschah
  const purse = total(me);
  seen = await walk(me, open(), ["reiter_heuern", "heuern0"]);
  equal([town.people.map(p => p.job), purse - total(me)], [["builder"], 36], "Baumeister mit zwei Klicks");
  ok(says(seen[2], "meldung").includes("notice.hired"), `Meldung nach dem Anheuern: ${says(seen[2], "meldung")}`);
  ok(!cell(seen[2], "heuern1")?.run && says(seen[2], "tipp1").includes("hire.needs"), "Ein Bauer braucht erst ein Feld: Der Knopf ist stumpf, der Hinweis sagt es");

  // ---- eine kleine Siedlung bei der Arbeit
  scene("Weiler");
  const barrel = storage(town, dimension, { x: at.x, y: at.y, z: at.z + 2 }, [["oak_planks", 64], ["cobblestone", 64], ["iron_ingot", 5], ["bread", 40]]);
  await raise(town, { type: "house", d: 8, r: 0, at: [at.x + 14, at.y, at.z + 9] }, wait);
  await raise(town, { type: "field", d: 0, r: 0, at: [at.x - 16, at.y, at.z + 9] }, wait);
  await raise(town, { type: "smithy", d: 1, r: 0, at: [at.x + 14, at.y, at.z - 14] }, wait);
  for (const job of ["farmer", "smith", "builder"]) {
    const one = spawnCitizen(town, job);
    if (one) one.fed = today();
    await wait(2);
  }
  startSite(town, { type: "tavern", d: 1, r: 0, at: [at.x - 16, at.y, at.z - 14] });
  startSite(town, { type: "well", d: 0, r: 0, at: [at.x + 4, at.y, at.z + 14] });
  addReputation(me, 60);
  town.rule.treasury = 30;
  await wait(60);
  seen = await walk(me, open(), ["bau0_art", "bau1_vor"]);
  equal([town.sites[0].type, town.sites.some(site => site.fast)], ["well", true], "Bauweise umgestellt, die zweite Baustelle vorgezogen");
  ok(says(seen[0], "bau0").includes("tavern") && says(seen[0], "bau0_zahl").includes("%") && cell(seen[0], "bau0_balken")?.icon.includes("balken_"), "Karte der Baustelle");
  ok(["betten", "zuzug", "stimmung", "essen", "ansehen", "lager0", "lager2"].every(place => cell(seen[0], place)), "Die Übersicht ist vollständig");
  seen = await walk(me, open(), ["zuzug_tipp", "bau1_ende", true]);
  equal([town.life.settlers, town.sites.length], [false, 1], "Zuzug gestoppt, eine Baustelle aufgegeben");
  town.life.settlers = true;
  // Bewohner
  seen = await walk(me, open(), ["reiter_leute", "weg3", false, "weg3", true]);
  equal([town.people.length, seen.filter(window => window.page?.endsWith("§w§2")).length], [3, 3], "entlassen: erst gefragt, dann getan");
  ok(cell(seen[1], "wer0")?.icon.includes("brett/gesicht/builder_"), `Gesicht: ${cell(seen[1], "wer0")?.icon}`);
  // Bauen: ein Klick nimmt einen Plan
  const papers = () => count(me, "kingdomsatwar:blueprint");
  seen = await walk(me, open(), ["reiter_bauen", "nimm0", "nimm0", "seite1", "seite2"]);
  equal([papers(), seen.map(window => window.page?.slice(-4))], [2, ["§w§0", "§w§3", "§w§3", "§w§3", "§w§3", "§w§4"]], "zwei Baupläne, die Burg und die fertigen Gebäude");
  ok(says(seen[2], "meldung").includes("blueprint_taken") && says(seen[5], "was0") !== '""', "Meldung und Gebäudeliste");
  seen = await walk(me, open(), ["reiter_bauen", "lupe0"]);
  ok(seen.length === 3 && !seen[2].page?.includes("§w"), "Die Lupe zeigt die Entwürfe");
  // Herrschaft
  seen = await walk(me, open(), ["reiter_herrschaft", "steuer3_tipp", "einnehmen"]);
  equal([Object.keys({ [town.rule.tax]: 0 })[0] === "free", town.rule.treasury], [false, 0], `Steuern ${town.rule.tax}, die Kasse ist eingenommen`);
  town.crowned = true;
  seen = await walk(me, open(), ["reiter_herrschaft", "erlass0", "erlass0", "reiter_krone"]);
  ok(cell(seen[2], "erlass_name") && says(seen[3], "meldung").includes("§c§4"), `Erlass verkündet, der zweite am selben Tag abgelehnt: ${says(seen[3], "meldung")}`);
  town.rule.decree = "none";
  town.crowned = false;
  await walk(me, open(), ["reiter_krone"]);
  // Rat und Reiche
  const { me: guest } = await player({ name: "Gast", at: { x: at.x + 2.5, y: at.y, z: at.z - 4.5 } });
  await wait(5);
  seen = await walk(me, open(), ["reiter_rat", "ernennen0", "weg1", true]);
  ok(cell(seen[2], "wer1") && town.rulers.length === 0, `Mitregent ernannt und abgesetzt: ${says(seen[2], "wer1")} ${town.rulers.length}`);
  town.rulers.push({ id: guest.id, name: guest.name });
  pretendDevice(guest, PAD);
  scene("Mitregent mit Controller");
  seen = await walk(guest, () => openTown(guest, town), ["reiter_rat", "reiter_leute"]);
  ok(!cell(seen[0], "reiter_krone") && cell(seen[0], "reiter_heuern"), "Ein Mitregent sieht alles bis auf die Krone");
  await walk(guest, () => openTown(guest, town), ["reiter_rat", "abtreten", true]);
  equal(town.rulers.length, 0, "Er legt sein Amt nieder");
  scene("Fremder");
  seen = await walk(guest, () => openTown(guest, town), ["reiter_bauen"]);
  ok(!cell(seen[0], "reiter_heuern") && !cell(seen[1], "nimm0")?.run, "Ein Fremder kann hier nichts bauen");
  scene("Reiche");
  const other = addTown({ owner: "niemand", ownerName: "Gregor", name: "Burgau", dim: dimension.id, banner: [at.x + 900, at.y, at.z] });
  other.up = true;
  seen = await walk(me, open(), ["reiter_reiche"]);
  const acts = [0, 1, 2].filter(k => cell(seen[1], `tat0_${k}`));
  ok(acts.length > 0 && says(seen[1], "reich0").includes("Burgau"), `Taten gegen Burgau: ${acts.map(k => says(seen[1], `tat0_${k}`).slice(0, 90))}`);
  seen = await walk(me, open(), ["reiter_reiche", `tat0_${acts.at(-1)}_tipp`, true]);
  ok(cell(seen.at(-1), "meldung"), `Danach steht da: ${says(seen.at(-1), "meldung").slice(0, 160)}`);
  removeTown(other.id);

  // ---- Handel
  scene("Handel");
  const smith = citizensOf(town).find(body => body.me.job === "smith")?.entity;
  if (ok(smith, "kein Schmied")) {
    me.teleport({ x: smith.location.x + 1.5, y: at.y, z: smith.location.z + 1.5 });
    await wait(2);
    seen = await walk(me, () => openShop(me, smith));
    ok(seen[0]?.page.endsWith("§w§9") && cell(seen[0], "kopfbild")?.icon.includes("gesicht/smith_"), `Laden des Schmieds: ${seen[0]?.page}, ${cell(seen[0], "kopfbild")?.icon}`);
    me.runCommand("clear @s");
    give(me, 60);
    const offers = [[null, 5, ["minecraft:bread", 2], 0], [["minecraft:wheat", 10], 0, null, 6], [null, 5000, ["minecraft:diamond", 1], 0], ...Array(8).fill([null, 5, ["minecraft:apple", 1], 0])].map(offer);
    const shopping = steps => walk(me, () => openTrade(me, smith, { title: t(`profession.kingdomsatwar.smith`), offers }), steps), before = total(me);
    seen = await shopping(["tausch0", "viel0", [3], "tausch1", "tausch2", "danach", "davor"]);
    equal([count(me, "minecraft:bread"), shop(smith).n], [8, 4], "ein Klick ist ein Handel, mit dem Plus auch drei auf einmal");
    ok(before - total(me) === 4 * Math.round(before === total(me) ? 0 : (before - total(me)) / 4), `bezahlt: ${before - total(me)} Bronze`);
    ok(says(seen[4], "meldung").includes("missing_items") && says(seen[5], "meldung").includes("missing_coins"), `Absagen: ${says(seen[4], "meldung")} ${says(seen[5], "meldung")}`);
    ok(!cell(seen[0], "viel1") && says(seen[6], "blatt").includes("2 / 2") && cell(seen[6], "gibt2") && !cell(seen[6], "gibt3"), "Blättern: drei Angebote auf der zweiten Seite");
    bag.addItem(new ItemStack("minecraft:wheat", 25));
    seen = await shopping(["tausch1", "tausch1", "tausch1"]);
    equal([count(me, "minecraft:wheat"), shop(smith).n], [5, 6], "Weizen verkauft");
    give(me, 200);
    seen = await shopping(["viel0", [10]]);
    ok(cell(seen.at(-1), "zu") && !cell(seen.at(-1), "tausch0")?.run, "Nach sechzehn Geschäften ist der Laden zu");
    // mit dem Finger bleibt die Liste
    pretendDevice(me, "Touch");
    seen = await walk(me, () => openTrade(me, smith, { title: join("Schmied"), offers }));
    ok(seen.length === 1 && !seen[0].page?.includes("§w"), "Am Handy kommt weiter die Liste");
    pretendDevice(me, PC);
  }

  // ---- was es den Server kostet
  const cost = {};
  for (const tab of ["siedlung", "heuern", "leute", "bauen", "herrschaft"]) {
    decides(me, () => undefined);
    const since = Date.now();
    for (let i = 0; i < 10; i++) await walk(me, open(), tab === "siedlung" ? [] : [`reiter_${tab}`]);
    cost[tab] = Math.round((Date.now() - since) / (tab === "siedlung" ? 10 : 20) * 10) / 10;
  }
  console.warn(`[KAW] MESSUNG Fenster je Aufbau (ms): ${JSON.stringify(cost)}`);
  ok(Object.values(cost).every(ms => ms < 25), `zu teuer: ${JSON.stringify(cost)}`);
  pretendDevice(me, undefined);
  pretendDevice(guest, undefined);
  barrel.setType("minecraft:air");
  endTown(town);
}, { seconds: 240 });

// ------------------------------------------------------------------------------------------------ Held, Aufträge, Gruppe, Start
probe("fenster_brett_held", async ({ ok, equal, player }) => {
  eyes();
  const { me } = await player();
  pretendDevice(me, PC);
  scene("Neuling");
  teach(me, {}, 0);
  let seen = await walk(me, () => openHero(me));
  equal([seen[0]?.page.slice(-4), says(seen[0], "titel").includes("character.level")], ["§w§a", true], "das Fenster des Helden");
  ok(["stufe_zahl", "erfahrung", "wert0", "wert3", "fund2", "ziel", "ziel_balken", "spaeter2", "weg0", "weg7_bild", "baum", "zeichen0", "zeichen1", "zeichen2"].every(place => cell(seen[0], place)), "alles da, auch am Anfang");
  scene("Mitten drin");
  teach(me, { combat_1: 1, strength: 5, sprint: 3, war_cry: 1 }, 60);
  seen = await walk(me, () => openHero(me), ["weg0"]);
  ok(says(seen[0], "weg0_bild").includes("§c§3") && says(seen[0], "weg0").includes("arm.combat") && !seen[1]?.page?.includes("§w"), "Ein Klick auf einen Weg zeigt ihn im Baum");
  seen = await walk(me, () => openHero(me), ["zeichen1", "kann1", "rad", "kann0"]);
  equal([seen.map(window => window.page.slice(-4)), chosen(me)], [["§w§a", "§w§b", "§w§b", "§w§c"], "sprint"], "Reiter, Karte, Rad: je ein Klick");
  ok(says(seen[2], "kann1_stand").includes("ability.chosen") && says(seen[2], "kann4_stand").includes("ability.from"), "Zustände auf den Karten");
  ok(cell(seen[3], "kann1")?.icon.endsWith("rad_gewaehlt") && cell(seen[3], "kann7")?.icon.endsWith("rad_zu") && says(seen[3], "mitte").includes("war_cry.short"), "das Rad: gewählt, verschlossen, Text in der Mitte");
  scene("Alles");
  teach(me, Object.fromEntries(Object.entries(NODES).map(([name, { m }]) => [name, m])), 1000);
  seen = await walk(me, () => openHero(me), ["aura", "zeichen1"]);
  ok(cell(seen[0], "baum_kurz") && !cell(seen[0], "baum") && cell(seen[0], "aura") && !cell(seen[0], "ziel"), "Mit Krone gibt es den Knopf für die Aura, und es öffnet sich nichts mehr");
  decides(me, () => undefined);
  const since = Date.now();
  for (let i = 0; i < 20; i++) await openHero(me);
  const took = (Date.now() - since) / 20;
  console.warn(`[KAW] MESSUNG Heldenfenster: ${took.toFixed(1)} ms`);
  ok(took < 25, `zu teuer: ${took} ms`);
  // das Zubehör: ein Klick auf ein Teil im Gepäck legt es an, einer auf den Platz legt es ab; der Weg zurück führt zum Helden
  scene("Zubehör");
  const bag = me.getComponent("minecraft:inventory").container, id = name => `kingdomsatwar:${name}`, sits = () => Object.values(worn(me)).map(piece => piece.id);
  for (const spot of Object.keys(worn(me))) unequip(me, Number(spot));
  me.runCommand("clear @s");
  ["strength_ring", "life_ring", "ember_amulet", "cloak", "strength_ring"].forEach((name, i) => bag.setItem(10 + i, new ItemStack(id(name))));
  seen = await walk(me, () => showWorn(me));
  const at = name => Object.keys(BOARDS.zubehoer.at).find(place => /^teil\d+$/.test(place) && cell(seen[0], place)?.icon.endsWith(`/${name}`));
  ok(seen[0].page.endsWith("§w§v") && !cell(seen[0], "platz3").run && says(seen[0], "platz3").includes("worn.fits") && says(seen[0], "wirkungen").includes("accessories.none") && says(seen[0], `${at("strength_ring")}_zahl`).includes("2"), "elf leere Plätze, gleiche Ringe einmal");
  let more = await walk(me, () => showWorn(me), [at("life_ring"), "platz3"]);
  ok(cell(more[1], "platz3").icon.endsWith("life_ring") && says(more[1], "wirkungen").includes("accessory.kingdomsatwar.stat.") && !cell(more[2], "platz3").run && !sits().length, "angelegt und wieder abgelegt");
  more = await walk(me, () => showWorn(me), [at("ember_amulet"), "zurueck"]);
  ok(sits().includes(id("ember_amulet")) && more[2]?.page.endsWith("§w§a"), "zurück zum Helden");
  for (const spot of Object.keys(worn(me))) unequip(me, Number(spot));
  me.runCommand("clear @s");
  pretendDevice(me, undefined);
});

probe("fenster_brett_auftraege", async ({ ok, equal, player, dimension, at, wait }) => {
  eyes();
  const { me } = await player();
  pretendDevice(me, PC);
  resetQuests(me);
  resetChains(me);
  const herald = dimension.spawnEntity("kingdomsatwar:guild_herald", { x: at.x + 0.5, y: at.y, z: at.z + 3 });
  await wait(10);
  scene("Auftragstafel");
  let seen = await walk(me, () => openBoard(me, herald), ["annehmen0", "annehmen0", "aufgeben0"]);
  equal([seen[0].page.slice(-4), log(me).active.length, log(me).offers.length], ["§w§d", 2, 1], "zwei angenommen, je ein Klick");
  ok(cell(seen[0], "kopfbild")?.icon.includes("dorf_herald_") && ["angebot2", "angebot2_ziel", "angebot2_lohn", "angebot2_sterne", "neue"].every(place => cell(seen[0], place)), "Die Tafel ist vollständig");
  ok(cell(seen[3], "wirklich0") && !cell(seen[3], "aufgeben0"), "Aufgeben fragt mit einem Ausrufezeichen nach");
  seen = await walk(me, () => openBoard(me, herald), ["aufgeben0", "wirklich0"]);
  equal(log(me).active.length, 1, "aufgegeben");
  const [quest] = log(me).active;
  quest.progress = quest.amount;
  if (!template(quest).target) {
    let rest = quest.amount;
    for (; rest > 0; rest -= 64) me.getComponent("minecraft:inventory").container.addItem(new ItemStack(template(quest).item, Math.min(rest, new ItemStack(template(quest).item).maxAmount)));
  }
  seen = await walk(me, () => openBoard(me, herald), ["abgeben0"]);
  ok(log(me).done === 1 && !log(me).active.length, `abgegeben: ${template(quest).id}, ${says(seen[0], "meiner0_zahl")}`);
  scene("Questreihen");
  seen = await walk(me, () => openBoard(me, herald), ["reiter_reihen", "reihe2_tipp", "reihe0_tipp"]);
  equal(seen.map(window => window.page.slice(-4)), ["§w§d", "§w§e", "§w§e", "§w§e"], "zweiter Reiter");
  ok(says(seen[2], "rechts").includes("masters") && !cell(seen[2], "beginnen")?.run && cell(seen[3], "beginnen")?.run, "Die Meister erst ab Stufe 80, die Karawane gleich");
  scene("Auftragsbuch");
  seen = await walk(me, () => openBoard(me));
  ok(says(seen[0], "keine_angebote").includes("kaw.quest.where") && !cell(seen[0], "angebot0"), "Im Buch gibt es keine Angebote");
  herald.remove();
  resetQuests(me);
  pretendDevice(me, undefined);
});

probe("fenster_brett_gruppe", async ({ ok, equal, player, at, wait }) => {
  eyes();
  resetGroups();
  const { me: anna } = await player({ name: "Alina" }), { me: bert } = await player({ name: "Bruno", at: { x: at.x + 3.5, y: at.y, z: at.z + 0.5 } });
  await wait(5);
  pretendDevice(anna, PC);
  pretendDevice(bert, PAD);
  scene("Gruppe");
  decides(bert, () => undefined);
  let seen = await walk(anna, () => openGroup(anna), ["holen0"]);
  ok(seen[0].page.endsWith("§w§h") && cell(seen[1], "wartet0") && says(seen[1], "meldung") !== '""', `eingeladen: ${says(seen[1], "meldung")}`);
  await wait(6);
  seen = await walk(bert, () => openGroup(bert), ["ja0"]);
  equal([partyOf(anna)?.members.length, !!cell(seen[0], "einladung0")], [2, true], "angenommen");
  seen = await walk(anna, () => openGroup(anna), ["wer1_tipp", "anfuehrer"]);
  equal([partyOf(anna).leader === bert.id, !!cell(seen[1], "zurueck_liste"), !!cell(seen[0], "leben1")], [true, true, true], "Mitglied angeklickt und zum Anführer gemacht");
  await walk(anna, () => openGroup(anna), ["verlassen", true]);
  equal(partyOf(anna), undefined, "verlassen");
  resetGroups();
  for (const who of [anna, bert]) pretendDevice(who, undefined);
});

probe("fenster_brett_heer", async ({ ok, equal, player, dimension, at, wait }) => {
  eyes();
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container, table = { x: at.x + 2, y: at.y, z: at.z + 2 }, sign = { x: at.x - 4, y: at.y, z: at.z + 4 };
  const clear = () => {
    for (const one of menOf(me.id)) dismiss(one);
  };
  clear();
  pretendDevice(me, PC);
  dimension.setBlockType(table, "kingdomsatwar:recruitment_table");
  scene("Feldherrentisch ohne Heer");
  let seen = await walk(me, () => openTable(me, table));
  ok(seen[0].page.endsWith("§w§i") && says(seen[0], "niemand").includes("no_soldiers") && cell(seen[0], "wachsen_text") && !cell(seen[0], "heilen_tipp").run, "niemand im Lager");
  muster(me, "swordsman", dimension, { x: at.x - 3, y: at.y, z: at.z });
  muster(me, "archer", dimension, { x: at.x - 5, y: at.y, z: at.z });
  await wait(20);
  const [first] = camp(me, table);
  setShare(first, 0.4);
  first.me.x = expNeeded(3);
  give(me, 900);
  for (const [id, n] of [["minecraft:iron_ingot", 16], ["kingdomsatwar:steel_ingot", 8], ["minecraft:cooked_beef", 32]]) bag.addItem(new ItemStack(id, n));
  // heilen, befördern, Ausbildung wählen und ausbilden: Das Fenster bleibt dabei offen und sagt, was geschah
  scene("Feldherrentisch");
  seen = await walk(me, () => openTable(me, table), ["heilen_tipp", "befoerdern", "danach_art", "davor_art", "ausbilden"]);
  equal([says(seen[1], "meldung").includes("result.healed"), says(seen[2], "meldung").includes("result.trained"), says(seen[5], "meldung").includes("result.promoted")], [true, true, true], "geheilt, befördert, ausgebildet");
  equal([cell(seen[0], "mann0").icon.includes("gesicht/soldat_swordsman_"), says(seen[0], "neue_art").includes("knight"), says(seen[3], "neue_art").includes("spearman"), camp(me, table).some(f => f.me.t === "knight" && f.me.r === 1)], [true, true, true, true],
    `aus dem Schwertkämpfer wird, was gewählt war: ${camp(me, table).map(f => `${f.me.t} ${f.me.r}`).join(", ")}`);
  for (const f of camp(me, table)) f.me.ra = 1;
  seen = await walk(me, () => openTable(me, table), ["proviant_tipp", "mann1_tipp"]);
  // (ohne Siedlung gibt es keine Garnison: Der Knopf ist stumpf und sagt, warum)
  ok(says(seen[1], "meldung").includes("result.supplied") && cell(seen[2], "mann1").ready.rawtext[0].text.includes("§3") && !cell(seen[2], "zug_tipp").run && says(seen[2], "zug_tipp").includes("return.no_town"), "Proviant, der zweite gewählt, Heimkehr nur mit Siedlung");
  clear();
  // die Söldnertafel: der erste steht schon im Rahmen, ein Klick heuert ihn an
  me.teleport({ x: sign.x + 0.5, y: at.y, z: sign.z - 2.5 });
  dimension.setBlockPermutation(sign, BlockPermutation.resolve("kingdomsatwar:mercenary_board", { "minecraft:cardinal_direction": "north" }));
  refill(dimension, sign);
  await wait(10);
  give(me, 4000);
  scene("Söldnertafel");
  const all = mercenariesAt(dimension, sign).length;
  seen = await walk(me, () => openMercenaries(me, sign), ["anheuern"]);
  await wait(5);
  ok(seen[0].page.endsWith("§w§j") && cell(seen[0], "figur").icon.includes("figur/") && says(seen[1], "meldung").includes("result.hired"), `angeheuert: ${says(seen[1], "meldung")}`);
  equal([menOf(me.id).length, mercenariesAt(dimension, sign).length], [1, all - 1], "einer weniger an der Tafel, einer mehr im Heer");
  for (const f of mercenariesAt(dimension, sign)) f.entity.remove();
  scene("Söldnertafel leer");
  seen = await walk(me, () => openMercenaries(me, sign));
  ok(cell(seen[0], "schild") && says(seen[0], "hinweis0").includes("mercenaries.none"), "heute niemand mehr");
  clear();
  pretendDevice(me, undefined);
}, { seconds: 60 });

probe("fenster_brett_fische", async ({ ok, equal, player }) => {
  eyes();
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container;
  me.runCommand("clear @s");
  pretendDevice(me, PC);
  scene("Fischbuch");
  let seen = await walk(me, () => bookMenu(me), ["band1", "wasser1", "fisch3", "gewaesser_zu"]);
  equal(seen.map(window => window.page.slice(-4)), ["§w§k", "§w§k", "§w§l", "§w§l", "§w§k"], "Lesezeichen, Gewässer, Art, zurück");
  ok(says(seen[0], "kapitel").includes("chapter.rivers") && says(seen[1], "kapitel").includes("chapter.sea") && !cell(seen[1], "band1").run && says(seen[0], "wasser0").includes("everywhere"), "das Kapitel wechselt mit einem Klick");
  ok(says(seen[2], "fisch0").includes("? ? ?") && cell(seen[2], "fisch0").icon.includes("fish_shadow") && !cell(seen[3], "fisch3").run && cell(seen[3], "bild").icon === cell(seen[3], "fisch3").icon, "rechts steht die angeklickte Art, noch als Schatten");
  // eine gefangene Art steht mit Namen, Rekord und Wirkung da, und aufgeschlagen wird ihr Kapitel
  const [, [, fish]] = watersOf("caves"), known = species(fish[1]);
  record(me, known.id, 77);
  tasted(me, known.id);
  seen = await walk(me, () => bookMenu(me), ["wasser1"]);
  ok(says(seen[0], "kapitel").includes("chapter.caves") && says(seen[1], "rekord").includes("77") && (says(seen[1], "name") + says(seen[1], "langer_name")).includes(known.id) && !says(seen[1], "wirkung").includes("unknown"), `die gefangene Art: ${says(seen[1], "rekord")}`);
  scene("Fischbuch Urmeer");
  const sea = watersOf("sea").findIndex(([, all]) => all.length > 60);
  if (sea > 0) {
    seen = await walk(me, () => bookMenu(me), ["band1", `wasser${sea}`, "danach"]);
    ok(cell(seen[2], "danach").run && cell(seen[3], "davor").run && says(seen[2], "fisch0") !== says(seen[3], "fisch0"), "über sechzig Arten: blättern");
  }
  // der Beutel: ein Klick nimmt einen Stapel heraus, der kleine Knopf stellt auf einen einzelnen um
  scene("Fischbeutel");
  bag.addItem(new ItemStack("kingdomsatwar:fish_bag"));
  deposit(me, known.id, 5);
  deposit(me, "cod", 12);
  seen = await walk(me, () => openBag(me), ["menge0_tipp", "fisch0", "menge1_tipp", "fisch0", "buch"]);
  ok(seen[0].page.endsWith("§w§m") && says(seen[0], "fuellung").includes("17") && says(seen[2], "fuellung").includes("16") && !says(seen[4], "fuellung").includes("16") && seen[5].page.endsWith("§w§k"), `der Beutel: ${seen.map(window => says(window, "fuellung")).join(" ")}`);
  seen = await walk(me, () => openBag(me), ["alles"]);
  ok(says(seen[1], "leer").includes("empty") && cell(seen[1], "einpacken"), "alles entnommen, einpacken geht wieder");
  me.runCommand("clear @s");
  pretendDevice(me, undefined);
});

probe("fenster_brett_hof", async ({ ok, equal, player, dimension, at, wait }) => {
  eyes();
  const { me } = await player(), beside = (x, z = 2) => ({ x: at.x + x, y: at.y, z: at.z + z });
  me.runCommand("clear @s");
  pretendDevice(me, PC);
  give(me, 6000);
  // ---- der Gesandte: ein Klick auf den Knopf schließt den Vertrag, und das Fenster sagt, was er antwortet
  scene("Gesandter");
  const realm = realmOf("eisenmark"), envoy = dimension.spawnEntity("kingdomsatwar:realm_envoy", { x: at.x + 2.5, y: at.y, z: at.z + 2.5 });
  write(envoy, "kaw:envoy", { r: realm.id });
  await wait(4);
  let seen = await walk(me, () => openEnvoy(me, envoy), ["tun0_tipp"]);
  ok(seen[0].page.endsWith("§w§n") && cell(seen[0], "figur").icon.endsWith("figur/gesandter_0") && says(seen[0], "angebot0").includes("offer.trade") && says(seen[0], "tun0").includes("do.trade"), `Angebote: ${says(seen[0], "angebot0")}`);
  ok(standing(realm, me.id) === "trade" && cell(seen[1], "meldung") && says(seen[1], "lage").includes("standing.trade") && says(seen[1], "angebot0").includes("offer.alliance"), `danach: ${standing(realm, me.id)}, ${says(seen[1], "meldung")}`);
  envoy.remove();
  // ---- die Turniertafel ohne Schranken
  scene("Turniertafel");
  dimension.setBlockType(beside(-3), "kingdomsatwar:tourney_board");
  seen = await walk(me, () => openLists(me, dimension, beside(-3)), ["tun_tipp"]);
  ok(seen[0].page.endsWith("§w§o") && says(seen[0], "stand").includes("no_lists") && cell(seen[0], "ritter0")?.icon.includes("gui/arms/") && cell(seen[0], "ruhm11") && seen.length === 2 && cell(seen[1], "meldung"), `die Rangliste und warum es nicht geht: ${JSON.stringify([seen[0].page.slice(-4), says(seen[0], "stand").includes("no_lists"), cell(seen[0], "ritter0")?.icon, !!cell(seen[0], "ruhm11"), seen.length])} ${says(seen[1], "meldung")}`);
  dimension.setBlockType(beside(-3), "air");
  // ---- die Steckbrieftafel und der Steckbrief in der Hand
  if (dimension.id === "minecraft:overworld") {
    scene("Steckbriefe");
    seen = await walk(me, () => openWanted(me, dimension, beside(3)), ["nehmen0"]);
    const bag = me.getComponent("minecraft:inventory").container, slot = Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).find(stack => stack?.typeId === "kingdomsatwar:wanted_poster");
    ok(seen[0].page.endsWith("§w§p") && cell(seen[0], "brief2") && !cell(seen[1], "nehmen0") && says(seen[1], "stempel0").includes("stamp.taken") && slot, "einen Steckbrief genommen, die Tafel stempelt ihn ab");
    seen = await walk(me, () => openPoster(me, slot));
    ok(seen[0].page.endsWith("§w§q") && says(seen[0], "ort").includes("wanted.coords") && says(seen[0], "stand").includes("state.waiting"), "der Steckbrief in der Hand");
  }
  // ---- das Kerkerbuch: ohne Gefangene die Kerkerordnung, sonst zwei Knöpfe je Mann
  const freed = [], man = (i, more) => ({ name: `Räuber ${i}`, face: "bandit_1", since: "seit heute", chief: !i, ransom: i ? undefined : 30, bounty: 12, free: () => freed.push(`frei ${i}`), judge: () => freed.push(`Richter ${i}`), ...more });
  scene("Kerkerbuch");
  seen = await walk(me, () => openLedger(me, dimension, beside(5)));
  ok(seen[0].page.endsWith("§w§r") && says(seen[0], "leer").includes("jail.empty") && says(seen[0], "regeln").includes("rules.captain"), "niemand sitzt ein");
  await walk(me, () => showLedger(me, [0, 1, 2, 3].map(i => man(i))), ["gericht3"]);
  await walk(me, () => showLedger(me, [0, 1].map(i => man(i))), ["frei0"]);
  equal(freed, ["Richter 3", "frei 0"], "ausliefern und Lösegeld mit einem Klick");
  // ---- Manuels Spieltisch: Die höchste Stufe fragt noch einmal nach
  scene("Spieltisch");
  const effects = stage => [["§4", `Stufe ${stage}`]], pick = async steps => {
    let chosen;
    const all = await walk(me, async () => void (chosen = await showTable(me, { chosen: 0, theme: "crypt", effects, max: 3 })), steps);
    return [chosen, all.length, says(all.at(-1), "hinweis").includes("confirm")];
  };
  equal([await pick(["karte2_tipp"]), await pick(["karte3_tipp", "karte3_tipp"]), await pick(["karte3_tipp", "karte1_tipp"])], [[2, 1, false], [3, 2, true], [1, 2, true]], "Stufe gewählt");
  // ---- der Blutpfad
  scene("Blutpfad");
  const own = vampireOf(me), before = { vampire: own.vampire, essence: own.essence, ranks: own.ranks };
  Object.assign(own, { vampire: true, essence: essenceFor(6), ranks: {} });
  seen = await walk(me, () => openPath(me), ["plus0", "kraft2"]);
  ok(seen[0].page.endsWith("§w§t") && own.ranks.bloodthirst === 1 && own.ranks.night_hunter === 1 && !cell(seen[0], "plus4") && !cell(seen[0], "kraft4").run && cell(seen[2], "name0").ready.rawtext[0].text.includes("§1"), `Punkte vergeben: ${JSON.stringify(own.ranks)}`);
  Object.assign(own, before);
  // ---- der Brief der Taube
  scene("Brieftaube");
  let to;
  seen = await walk(me, () => showPigeon(me, new ItemStack("minecraft:paper"), Array.from({ length: 11 }, (_, i) => ({ id: `p${i}`, name: `Freund ${i}`, far: i ? 100 * i : undefined })), () => "20 s", who => void (to = who.name)), ["danach", "wer2"]);
  equal([to, says(seen[0], "wer0_weg").includes("elsewhere"), !!cell(seen[1], "davor").run], ["Freund 10", true, true], "Empfänger auf dem zweiten Blatt");
  me.runCommand("clear @s");
  pretendDevice(me, undefined);
}, { seconds: 60 });

probe("fenster_brett_start", async ({ ok, equal, player, at, wait }) => {
  eyes();
  resetGroups();
  resetStart();
  const { me: anna } = await player({ name: "Anton" }), { me: bert } = await player({ name: "Berta", at: { x: at.x + 9.5, y: at.y, z: at.z + 0.5 } });
  skipStart(false);
  const until = async check => {
    for (let i = 0; i < 40 && !check(); i++) await wait(5);
    return check();
  };
  try {
    for (const who of [anna, bert]) {
      resetPlayer(who);
      reach(who, "intro_seen");
      pretendDevice(who, PC);
    }
    scene("Allein oder gemeinsam?");
    const seen = { anna: [], bert: [] }, steps = { anna: ["gemeinsam"], bert: [] };
    decides(anna, window => (seen.anna.push(window), steps.anna.shift()));
    decides(bert, window => (seen.bert.push(window), steps.bert.shift()));
    askStart(anna);
    ok(await until(() => startState().room), "gemeinsam: Der Warteraum ist offen");
    equal(seen.anna[0]?.page.slice(-4), "§w§f", "die Frage mit den zwei Bildkarten");
    scene("Warteraum");
    arrive(bert);
    ok(await until(() => startState().room?.players.length === 2 && seen.bert.some(window => window.page?.endsWith("§w§g"))), "Berta sitzt mit am Feuer");
    ok(await until(() => seen.anna.some(window => cell(window, "name1") && cell(window, "starten"))), "beide stehen im Bild, der Gastgeber hat den Startknopf");
    steps.bert.push("bereit");
    ok(await until(() => startState().room?.players[1]?.[1]), "bereit mit einem Klick");
    steps.anna.push("starten");
    ok(await until(() => !startState().room), "gestartet");
    const last = seen.anna.filter(window => window.page?.endsWith("§w§g")).at(-1);
    ok(cell(last, "ich0") && cell(last, "platz1")?.icon.includes("brett/figur_1") && says(last, "stand1").includes("is_ready") && says(last, "gesagt").includes("joined"), "Figuren, Zustand und wer dazukam");
  } finally {
    skipStart();
    forgetRoom();
    resetStart();
    resetGroups();
    for (const who of [anna, bert]) {
      pretendDevice(who, undefined);
      decides(who, () => undefined);
    }
  }
}, { seconds: 120 });
