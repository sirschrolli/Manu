// Die Bauzeichnungen: im Stadtfenster durch die Entwürfe blättern und einen nehmen, am Rahmen in der Welt weiterblättern, ein Haus und eine Baustelle mit Bild;
// in den einfachen Listen hat jeder Entwurf seine Zeichnung als Symbol.
import { ItemStack } from "@minecraft/server";
import { give } from "../core/coins.js";
import { clearAnswers, decides } from "../core/menu.js";
import { BUILDINGS, BUILDING_IDS } from "../town/types.js";
import { PAGES } from "../data/windows.js";
import { set } from "../hero/settings.js";
import { viewOf } from "../town/blueprint.js";
import { designs, drawingOf, sketchOf } from "../town/plans.js";
import { startSite } from "../town/sites.js";
import { openTown } from "../town/windows.js";
import { endTown, newTown, storage } from "./lib/siedlung.js";
import { probe } from "./lib/probe.js";

const G = "gui.kingdomsatwar.town.", ART = "textures/kaw/gui/bau/";

probe("Siedlung: Bauzeichnungen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 2.5, y: at.y, z: at.z - 9.5 } }), bag = me.getComponent("minecraft:inventory").container;
  me.runCommand("clear @s");
  const town = newTown(me, dimension, { x: at.x - 10, y: at.y, z: at.z - 14 }, "Zeichenprobe");
  storage(town, dimension, { x: at.x - 8, y: at.y, z: at.z - 14 }, [["oak_planks", 64], ["cobblestone", 64]]);
  give(me, 300);
  /** Öffnet und tippt der Reihe nach an; gibt die Fenster zurück, die dabei zu sehen waren. */
  const click = async (open, ...keys) => {
    const seen = [];
    decides(me, window => (seen.push(window), keys.shift()));
    await open();
    clearAnswers();
    return seen;
  };
  const words = window => JSON.stringify([window.body, window.notes, window.buttons.map(b => b.text)]);
  ok(BUILDING_IDS.every(type => designs(type).every(d => drawingOf({ type, d }) === `${ART}${type}_${d}` && sketchOf({ type, d }) === `${ART}klein/${type}_${d}`)), "jeder Entwurf hat eine Zeichnung");
  equal([drawingOf({ type: "house", d: 4, plan: "u1" }), sketchOf({ type: "house", d: 999 })], [undefined, undefined], "eigene Pläne haben keine");

  // gezeichnet: ein Entwurf nach dem anderen
  set(me, "windows", "normal");
  const all = designs("house"), home = () => openTown(me, town);
  const seen = await click(home, `${G}tab.build`, "building.kingdomsatwar.house", "kaw.menu.next", "kaw.menu.next", "kaw.menu.previous", "kaw.town.build.take");
  equal(seen.slice(2).map(w => [w.page, w.picture]), [0, 1, 2, 1].map(i => [PAGES.plan, `${ART}house_${all[i]}`]), "blättern: vor, vor, zurück");
  ok(seen.slice(2).every((w, i) => words(w).includes(`house.design.${all[[0, 1, 2, 1][i]]}"`)), "darunter steht, wie er heißt");
  let slot = -1;
  for (let i = 0; i < bag.size; i++) if (bag.getItem(i)?.typeId === "kingdomsatwar:blueprint") slot = i;
  if (!ok(slot >= 0, "kein Bauplan im Inventar")) return endTown(town);
  equal([bag.getItem(slot).getDynamicProperty("kaw:type"), bag.getItem(slot).getDynamicProperty("kaw:design")], ["house", all[1]], "genommen wird, was zu sehen war");
  const shut = BUILDING_IDS.find(type => BUILDINGS[type].tier > 0 && !BUILDINGS[type].page), closed = (await click(home, `${G}tab.build`, `building.kingdomsatwar.${shut}`)).at(-1);
  equal([closed.page, closed.picture, words(closed).includes("kaw.town.build.take"), words(closed).includes(`${G}build.needs_tier`)], [PAGES.plan, `${ART}${shut}_${designs(shut)[0]}`, false, true], "was die Siedlung noch nicht bauen kann, sieht man schon");

  // am Rahmen in der Welt
  const paper = bag.getItem(slot);
  bag.setItem(slot, undefined);
  bag.setItem(0, paper);
  me.selectedSlotIndex = 0;
  me.teleport({ x: at.x + 2.5, y: at.y, z: at.z - 9.5 }, { rotation: { x: 25, y: 0 } });
  for (let i = 0; i < 40 && !viewOf(me); i++) await wait(1);
  const asked = [], steps = ["kaw.menu.next", "kaw.menu.next", undefined];
  decides(me, window => (asked.push(window), steps.shift()));
  await act("use", 0);
  await wait(20);
  clearAnswers();
  equal(asked.map(w => [w.page, w.picture]), [1, 2, 3].map(i => [PAGES.plan, `${ART}house_${all[i]}`]), "am Bauplan weiterblättern");
  equal([viewOf(me)?.b.d, bag.getItem(0)?.getDynamicProperty("kaw:design"), viewOf(me)?.pinned], [all[3], all[3], true], "Rahmen und Papier gehen mit");
  ok(!words(asked[0]).includes("kaw.town.plan.design"), "kein zweiter Weg zum selben Ziel");

  // eine Baustelle und ein fertiges Haus
  const site = startSite(town, { type: "well", at: [at.x + 14, at.y, at.z + 14], r: 0, d: designs("well")[1] });
  equal((await click(home, `${G}projects`, "building.kingdomsatwar.well")).at(-1).picture, `${ART}well_${designs("well")[1]}`, "Baustelle mit Bild");
  town.sites.splice(town.sites.indexOf(site), 1);
  town.buildings.push({ type: "smithy", at: [at.x + 14, at.y, at.z + 14], r: 0, d: designs("smithy")[0] });
  equal((await click(home, `${G}build.page.buildings`, "building.kingdomsatwar.smithy")).at(-1).picture, `${ART}smithy_${designs("smithy")[0]}`, "ein Haus der Siedlung mit Bild");
  town.buildings.pop();

  // einfache Listen: alle Entwürfe, jeder mit seiner Zeichnung
  set(me, "windows", "plain");
  const plain = (await click(home, `${G}tab.build`, "building.kingdomsatwar.house")).at(-1);
  equal(plain.buttons.map(b => b.icon).filter(icon => icon?.startsWith(ART)), all.map(d => `${ART}klein/house_${d}`), "am Handy die Zeichnung als Symbol");
  set(me, "windows", undefined);
  bag.setItem(0, undefined);
  dimension.getBlock({ x: at.x - 8, y: at.y, z: at.z - 14 }).setType("minecraft:air");
  endTown(town);
}, { seconds: 60 });
