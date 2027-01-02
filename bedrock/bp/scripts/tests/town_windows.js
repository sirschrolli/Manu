// Was der Spieler antippt: Fenster der Siedlung, Bauplan nehmen, Rahmen festhalten, drehen, verschieben, bauen.
import { ItemStack, world } from "@minecraft/server";
import { answers, probe } from "./lib/probe.js";
import { clearAnswers, decides } from "../core/menu.js";
import { give, total } from "../core/coins.js";
import { citizensOf } from "../town/citizens.js";
import { viewOf } from "../town/blueprint.js";
import { bounds, designs } from "../town/plans.js";
import { mayFound } from "../town/founding.js";
import { ownTown, removeTown, towns } from "../town/state.js";
import { points } from "../town/reputation.js";
import { advice } from "../town/advice.js";

const G = "gui.kingdomsatwar.town.";

probe("town_windows", async ({ ok, equal, player, dimension, at, wait }) => {
  world.setTimeOfDay(13000);
  const { me, act } = await player({ at: { x: at.x - 9.5, y: at.y, z: at.z - 11.5 } });
  me.runCommand("clear @s");
  const bag = me.getComponent("minecraft:inventory").container, banner = { x: at.x - 10, y: at.y, z: at.z - 14 };
  bag.setItem(0, new ItemStack("kingdomsatwar:town_banner"));
  for (let go = 0; go < 3 && !ownTown(me.id); go++) {                     // (gleich nach dem Beitreten hört der Server einen Klick manchmal noch nicht)
    await act("useOnBlock", 0, { ...banner, y: at.y - 1 }, "Up");
    for (let i = 0; i < 10 && !ownTown(me.id); i++) await wait(4);
  }
  const town = ownTown(me.id);
  if (!ok(town, `keine Siedlung: dort steht ${dimension.getBlock(banner)?.typeId}, Antwort ${mayFound(me, dimension, banner).result}, in der Hand ${bag.getItem(0)?.typeId}, sonst ${towns().map(one => `${one.name} ${one.banner}`)}`)) return;
  dimension.getBlock({ x: banner.x + 2, y: at.y, z: banner.z }).setType("minecraft:barrel");
  give(me, 300);
  const tap = async list => {
    answers(me, list);
    await act("interactBlock", banner, "South");
    await wait(20);
  };
  ok(JSON.stringify(advice(town)).includes("no_builder"), "Der Rat empfiehlt keinen Baumeister");
  // anheuern über das Fenster am Banner
  const purse = total(me);
  await tap([`${G}tab.hire`, "profession.kingdomsatwar.builder", `${G}hire"`]);
  equal(town.people.map(p => p.job), ["builder"], "angeheuert");
  equal(purse - total(me), 36, "Lohn des Baumeisters");
  equal(points(me), 5, "Ansehen fürs Anheuern");
  await tap([`${G}tab.hire`, "profession.kingdomsatwar.farmer", "kaw.town.back"]);                     // (ohne Feld steht auf seiner Seite kein „Anheuern“)
  equal(town.people.length, 1, "Ein Bauer ohne Feld kam trotzdem");
  await tap([`${G}tab.residents`, "builder", "kaw.town.back"]);
  // Steuern
  await tap([`${G}tab.reign`, `${G}reign.taxes`, "reign.kingdomsatwar.tax.fair"]);
  equal(town.rule.tax, "fair", "Steuern");
  // umbenennen
  await tap(["kaw.town.settings", `${G}rename`, ["Probenstadt"]]);
  equal(town.name, "Probenstadt", "Name");
  // Bauplan nehmen: Bauen -> Haus -> bis zum fünften Entwurf (Nummer 8) blättern
  await tap([`${G}tab.build`, `building.kingdomsatwar.house`, ...Array(designs("house").indexOf(8)).fill("kaw.menu.next"), "kaw.town.build.take"]);
  let slot = -1;
  for (let i = 0; i < bag.size; i++) if (bag.getItem(i)?.typeId === "kingdomsatwar:blueprint") slot = i;
  if (!ok(slot >= 0, "kein Bauplan im Inventar")) return;
  const paper = bag.getItem(slot);
  equal([paper.getDynamicProperty("kaw:type"), paper.getDynamicProperty("kaw:design")], ["house", 8], "Bauplan");
  const told = JSON.stringify(paper.getRawLore());
  ok(["blueprint.design", "blueprint.price", "blueprint.size", "blueprint.beds", "blueprint.materials", "blueprint.turn"].every(key => told.includes(`item.kingdomsatwar.${key}`)), `Am Bauplan steht zu wenig: ${told}`);
  // die Fenster sagen, was in Java unter der Maus steht
  const pages = [];
  decides(me, window => {
    pages.push(JSON.stringify([window.title, window.body]));
    const next = window.buttons.findIndex(({ text }) => JSON.stringify(text).includes("kaw.town.next"));
    return next < 0 ? undefined : next;
  });
  await act("interactBlock", banner, "South");
  await wait(20);
  clearAnswers();
  ok(pages.length > 1 && ["tier.next", "tier.next.radius", "tier.next.builds", "tier.next.how"].every(key => pages[1].includes(`${G}${key}"`)), `Was die nächste Stufe bringt: ${pages[1]}`);
  const old = bag.getItem(0);                                           // (dort lagen Münzen)
  bag.setItem(slot, undefined), bag.setItem(0, paper);
  if (old && slot) bag.addItem(old);
  me.selectedSlotIndex = 0;
  // Blick nach Süden: Der Rahmen beginnt vor den Füßen
  me.teleport({ x: at.x + 2.5, y: at.y, z: at.z - 9.5 }, { rotation: { x: 25, y: 0 } });
  await wait(20);
  const free = viewOf(me);
  if (!ok(free, "Kein Rahmen zu sehen")) return;
  const inFront = b => {
    const box = bounds(b), p = me.location;
    return p.z + 0.3 <= box.z0;
  };
  ok(inFront(free.b), `Der Rahmen steht nicht vor dem Spieler: ${JSON.stringify(bounds(free.b))} bei ${me.location.z}`);
  equal(free.b.r, 0, "Drehung: Die Tür zeigt nach Norden, zum Spieler");
  // ducken und antippen dreht
  await act("sneak", true);
  await wait(3);
  await act("use", 0);
  await wait(10);
  equal(bag.getItem(0).getDynamicProperty("kaw:turn"), 1, "gedreht");
  await act("sneak", false);
  await wait(10);
  // antippen: Rahmen bleibt stehen, Fenster fragt; erst drehen, dann verschieben, dann bauen
  answers(me, ["kaw.town.plan.rotate"]);
  await act("use", 0);
  await wait(15);
  const view = viewOf(me), first = JSON.stringify(view.b);
  ok(view.pinned, "Der Rahmen ist nicht festgehalten");
  me.teleport({ x: at.x + 2.5, y: at.y, z: at.z - 9.5 }, { rotation: { x: 40, y: 80 } });
  await wait(15);
  equal(JSON.stringify(viewOf(me).b), first, "Der festgehaltene Rahmen wandert mit");
  me.teleport({ x: at.x + 2.5, y: at.y, z: at.z - 9.5 }, { rotation: { x: 25, y: 0 } });
  await wait(5);
  const before = view.b.at;
  answers(me, ["kaw.town.plan.move", [2, 3, 0]]);
  await act("use", 0);
  await wait(15);
  equal([viewOf(me).b.at[0] - before[0], viewOf(me).b.at[2] - before[2]], [-2, 3], "verschoben (rechts ist Westen, wenn man nach Süden schaut)");
  const money = total(me);
  equal(viewOf(me).result, "placed", `Hier passt es (${JSON.stringify(bounds(viewOf(me).b))})`);
  answers(me, ["kaw.town.plan.build"]);
  await act("use", 0);
  await wait(15);
  equal(town.sites.map(s => [s.type, s.d]), [["house", 8]], "Baustelle");
  equal(money - total(me), 54, "Preis");
  ok(!bag.getItem(0), "Der Bauplan ist nicht verbraucht");
  // vorziehen, aufgeben: volles Geld zurück
  await tap([`${G}projects`, "building.kingdomsatwar.house", `${G}cancel`, true]);
  equal(town.sites.length, 0, "aufgegeben");
  equal(total(me), money, "Geld zurück");
  // entlassen
  await tap([`${G}tab.residents`, "builder", `${G}dismiss`, true]);
  equal(town.people.length, 0, "entlassen");
  await wait(5);
  equal(citizensOf(town).length, 0, "Der Entlassene steht noch da");
  removeTown(town.id);
}, { seconds: 60 });
