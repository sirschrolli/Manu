// Wer im Kreativmodus alles einmal ausprobiert, soll nichts verlieren und nichts Leeres in der Hand halten: Rückfragen der Spielleiter-Knöpfe, volle Taschen,
// Stücke aus dem Kreativ-Inventar, die sonst erst jemand beschreibt, und die Geister der Wilden Jagd aus dem Ei.
import { ItemStack, ItemTypes } from "@minecraft/server";
import { openAdmin } from "../core/admin.js";
import { hand } from "../core/coins.js";
import { all } from "../core/kinds.js";
import { giveBeast } from "../companions/admin.js";
import { DISHES } from "../craft/dishes.js";
import { dishOnCard } from "../craft/kitchen.js";
import { magicOf } from "../craft/pieces.js";
import { filled } from "../craft/stamps.js";
import { allHunts } from "../events/hunt/index.js";
import { goal } from "../finds/maps.js";
import { hero } from "../hero/state.js";
import { NAMES, spent } from "../hero/tree.js";
import { isStaff } from "../magic/staff.js";
import { BLUEPRINT } from "../town/blueprint.js";
import { spawnCitizen } from "../town/citizens.js";
import { designs } from "../town/plans.js";
import { tier } from "../town/state.js";
import { BUILDINGS } from "../town/types.js";
import { builtOn, yardOf } from "../war/admin.js";
import { answers, probe } from "./lib/probe.js";
import { endTown, newTown } from "./lib/siedlung.js";

const MOD = "kingdomsatwar:";
const pockets = me => me.getComponent("minecraft:inventory").container;
const far = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);

probe("kreativ_rueckfragen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative" });
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 12.5 }, { rotation: { x: 0, y: 0 } });
  await wait(5);
  // Turnierplatz: Wo jemand gebaut hat, fragt er erst
  const yard = yardOf(me), box = { ...yard.c, y: yard.y }, there = () => dimension.getBlock(box)?.typeId;
  equal(builtOn(dimension, yard), false, "auf leerem Boden fragt niemand");
  dimension.setBlockType(box, "minecraft:chest");
  dimension.getBlock(box).getComponent("minecraft:inventory").container.addItem(new ItemStack("minecraft:diamond", 5));
  equal(builtOn(dimension, yard), true, "eine Truhe hat jemand gebaut");
  answers(me, ["kaw.war.admin.title", "kaw.war.admin.tourney", false]);
  await openAdmin(me);
  await wait(5);
  equal(there(), "minecraft:chest", "„Zurück“ lässt alles stehen");
  answers(me, ["kaw.war.admin.title", "kaw.war.admin.tourney", true]);
  await openAdmin(me);
  await wait(25);
  equal(there(), `${MOD}tilt`, "„Trotzdem bauen“ baut ihn");
  for (const horse of all(`${MOD}warhorse`)) horse.remove();
  for (const item of dimension.getEntities({ type: "minecraft:item" })) item.remove();

  // Talentbaum
  hero(me).skills = { [NAMES[0]]: 1 };
  answers(me, ["kaw.admin.tree", false]);
  await openAdmin(me);
  equal(spent(hero(me)), 1, "Talente bleiben, wenn er es sich anders überlegt");
  answers(me, ["kaw.admin.tree", true]);
  await openAdmin(me);
  equal(spent(hero(me)), 0, "… und sind fort, wenn er es will");

  // Siedlung: eine kleinere Stufe schickt Leute für immer fort
  const town = newTown(me, dimension, { x: at.x, y: at.y, z: at.z + 6 });
  for (let i = 0; i < 4; i++) spawnCitizen(town, "farmer");
  await wait(10);
  equal([tier(town), town.people.length], [1, 4], "ein Weiler mit vier Leuten");
  answers(me, ["kaw.town.admin", "kaw.town.admin.tier", "tier.camp", false]);
  await openAdmin(me);
  equal(town.people.length, 4, "alle bleiben, wenn er es sich anders überlegt");
  answers(me, ["kaw.town.admin", "kaw.town.admin.tier", "tier.camp", true]);
  await openAdmin(me);
  await wait(5);
  equal([tier(town), town.people.length, all(`${MOD}citizen`).length], [0, 3, 3], "einer geht, sein Wesen auch");
  endTown(town);
}, { seconds: 45 });

probe("kreativ_inventar", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative" }), bag = pockets(me);
  me.selectedSlotIndex = 0;
  // leer aus dem Kreativ-Inventar: Buch und Karte schreiben sich selbst
  bag.setItem(3, new ItemStack(`${MOD}enchanted_tome`));
  bag.setItem(4, new ItemStack(`${MOD}recipe_card`));
  await wait(6);
  equal(Object.keys(magicOf(bag.getItem(3))).length, 1, "im Zauberbuch steht eine Verzauberung");
  ok(dishOnCard(bag.getItem(4)), "auf der Rezeptkarte steht ein Rezept");
  // ausgesucht aus dem Kreativ-Inventar: genau dieses Rezept, genau dieser Entwurf
  bag.setItem(5, new ItemStack(`${MOD}menu_card_goulash`));
  bag.setItem(6, new ItemStack(`${MOD}menu_plan_townhouse_3`));
  await wait(6);
  equal([dishOnCard(bag.getItem(5)), bag.getItem(6)?.typeId, bag.getItem(6)?.getDynamicProperty("kaw:type"), bag.getItem(6)?.getDynamicProperty("kaw:design")],
    ["goulash", BLUEPRINT, "townhouse", 3], "Karte und Bauplan nach Wahl");
  // jede Karte findet in der Hand ein Ziel
  for (const map of ["legend_map", "map_rumor", "map_expedition"]) {
    bag.setItem(0, new ItemStack(MOD + map));
    for (let i = 0; i < 40 && !goal(bag.getItem(0)); i++) await wait(10);
    const found = goal(bag.getItem(0));
    ok(found, `${map} führt nirgendwohin`);
    if (found) console.warn(`[KAW] ${map}: ${found.id ?? "-"} ${found.x} ${found.z} ${JSON.stringify(found.label ?? "")}`);
  }
  // volle Taschen: Für das, was der Spielleiter gibt, macht ein Stapel Platz, den man sich jederzeit neu holt – nicht der in der Hand und nicht, was eben erst kam
  // (zu seinen Füßen wäre es im Kreativmodus nach einem Tick fort)
  const holds = test => [...Array(bag.size).keys()].some(i => bag.getItem(i) && test(bag.getItem(i))), saddle = stack => stack.typeId === "minecraft:saddle";
  for (let i = 0; i < bag.size; i++) bag.setItem(i, new ItemStack("minecraft:cobblestone", 64));
  const feet = dimension.spawnItem(new ItemStack("minecraft:bow"), me.location), beast = giveBeast(me, "griffin");
  await wait(2);
  if (feet.isValid) console.warn("[KAW] kreativ_inventar: Mit vollen Taschen bleibt es im Kreativmodus jetzt doch zu den Füßen liegen (`apart` in core/coins.js wäre unnötig)");
  answers(me, ["kaw.magie.admin"]);
  await openAdmin(me);
  await wait(40);
  ok(holds(saddle), "der Sattel ist verschwunden");
  ok(holds(isStaff), "der Stab ist verschwunden");
  equal([bag.getItem(0)?.typeId, [...Array(bag.size).keys()].filter(i => bag.getItem(i)?.typeId === "minecraft:cobblestone").length], ["minecraft:cobblestone", bag.size - 2], "nur zwei Stapel wichen, der in der Hand nicht");
  beast.remove();
  // Trägt jeder Platz etwas Eigenes, muss nichts weichen: Dann liegt das Neue drei Schritte vor ihm, auch wenn dort eine Wand steht, und bleibt liegen
  const own = new ItemStack("minecraft:cobblestone", 64);
  own.nameTag = "Eigenes";
  for (const item of dimension.getEntities({ type: "minecraft:item" })) item.remove();
  for (const wall of [false, true]) {
    for (let i = 0; i < bag.size; i++) bag.setItem(i, own);
    const look = me.getViewDirection(), to = { x: Math.floor(me.location.x + Math.sign(look.x) * (Math.abs(look.x) > Math.abs(look.z) ? 2 : 0)), y: Math.floor(me.location.y), z: Math.floor(me.location.z + Math.sign(look.z) * (Math.abs(look.z) >= Math.abs(look.x) ? 2 : 0)) };
    if (wall) for (const y of [0, 1]) dimension.setBlockType({ ...to, y: to.y + y }, "minecraft:stone");
    for (let i = 0; i < 6; i++) hand(me, new ItemStack("minecraft:saddle"));
    await wait(120);
    const n = dimension.getEntities({ type: "minecraft:item", location: me.location, maxDistance: 6 }).filter(entity => saddle(entity.getComponent("minecraft:item").itemStack)).length;
    equal([n, holds(stack => stack.nameTag !== "Eigenes")], [6, false], wall ? "vor der Wand: alle sechs Sättel liegen noch da" : "alle sechs Sättel liegen noch da");
    for (const item of dimension.getEntities({ type: "minecraft:item" })) item.remove();
    if (wall) for (const y of [0, 1]) dimension.setBlockType({ ...to, y: to.y + y }, "minecraft:air");
  }
}, { seconds: 90 });

probe("kreativ_geister", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative" });
  const place = { x: at.x + 5.5, y: at.y, z: at.z + 5.5 }, life = me.getComponent("minecraft:health");
  // ohne Jäger: Beide bleiben an ihrem Platz, solange nur jemand im Kreativmodus da ist, und greifen im Überleben an
  for (const name of ["ghost_rider", "ghost_hound"]) {
    const ghost = dimension.spawnEntity(MOD + name, place);
    await wait(100);
    if (!ok(ghost.isValid && far(ghost.location, place) < 2.5, `${name} ist nicht mehr an seinem Platz`)) continue;
    me.setGameMode("Survival");
    life.resetToMaxValue();
    let hit = false;
    for (let i = 0; i < 60 && !hit; i++) {
      await wait(5);
      hit = life.currentValue < life.effectiveMax;
    }
    ok(hit, `${name} greift im Überleben nicht an`);
    me.setGameMode("Creative");
    ghost.remove();
  }
  await wait(5);
  // schwebt ein Jäger in der Nähe, reiten sie mit ihm – und vergehen mit ihm
  const lord = dimension.spawnEntity(`${MOD}wild_huntsman`, { x: at.x + 0.5, y: at.y + 6, z: at.z + 8.5 });
  await wait(3);
  const [rider, hound] = ["ghost_rider", "ghost_hound"].map(name => dimension.spawnEntity(MOD + name, place));
  await wait(30);
  equal(allHunts().map(hunt => [hunt.riders.length, hunt.hounds.length]), [[1, 1]], "sie schließen sich dem Jäger an");
  lord.remove();
  await wait(60);
  equal([rider.isValid, hound.isValid, allHunts().length], [false, false, 0], "ohne ihn verwehen sie");
}, { seconds: 60 });

probe("kreativ_auswahl", ({ equal }) => {
  // Jeder Bauplan und jede Rezeptkarte steht einzeln im Kreativ-Inventar (tools/kaw/auswahl.py), und jeder Stellvertreter wird zu dem, was er verspricht
  const menu = ItemTypes.getAll().map(type => type.id).filter(id => id.startsWith(`${MOD}menu_`)).sort(), sorted = list => [...list].sort();
  const cards = menu.filter(id => id.startsWith(`${MOD}menu_card_`)), plans = menu.filter(id => id.startsWith(`${MOD}menu_plan_`));
  equal(cards, sorted(DISHES.filter(d => !d.known).map(d => `${MOD}menu_card_${d.id}`)), "eine Karte je Gericht, das man erst lernt");
  equal(plans, sorted(Object.keys(BUILDINGS).flatMap(type => designs(type).map(n => `${MOD}menu_plan_${type}_${n}`))), "ein Bauplan je Entwurf");
  equal(cards.map(id => dishOnCard(filled(new ItemStack(id)))), cards.map(id => id.slice(`${MOD}menu_card_`.length)), "jede Karte trägt ihr Rezept");
  equal(plans.map(id => filled(new ItemStack(id))).map(stack => `${MOD}menu_plan_${stack.getDynamicProperty("kaw:type")}_${stack.getDynamicProperty("kaw:design")}`), plans, "jeder Bauplan trägt seinen Entwurf");
});
