// Der Rucksack in der Hand (Klage vom 27.12., 22:45: „Der Rucksack ist auch noch nicht perfekt“): In Java öffnet ihn ein Rechtsklick, hier musste man ihn erst hinstellen und dann noch
// einmal treffen. Jetzt liegt er schon bereit, solange er ihn hält: unsichtbar um seine Augen. Und er macht Platz, wenn der Klick einer Truhe, einem Wesen oder dem Rücken gilt.
import { ItemStack } from "@minecraft/server";
import { atHand, sessionOf, shut } from "../hero/backpack.js";
import { inside, packId, stampOf, usedOf, versions } from "../hero/pack_store.js";
import { unequip, worn } from "../hero/worn.js";
import { probe } from "./lib/probe.js";

const SMALL = "kingdomsatwar:backpack", LARGE = "kingdomsatwar:large_backpack";
const bagOf = player => player.getComponent("minecraft:inventory").container;
const packs = dimension => dimension.getEntities({ families: ["backpack"] });
const near = entity => entity.getProperty("kingdomsatwar:near");

probe("Rucksack in der Hand", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = bagOf(me), chest = dimension.getBlock({ x: Math.floor(at.x) + 2, y: at.y, z: Math.floor(at.z) });
  const far = () => {
    const own = sessionOf(me), eyes = me.getHeadLocation(), { x, y, z } = own.entity.location;
    return { side: Math.hypot(x - eyes.x, z - eyes.z), up: y + 0.4 - eyes.y };
  };
  atHand(true);
  try {
    if (worn(me)[0]) unequip(me, 0);
    bag.clearAll();
    bag.setItem(0, new ItemStack(SMALL));
    bag.setItem(1, new ItemStack("minecraft:stick"));
    me.selectedSlotIndex = 1;
    await act("lookAt", { x: at.x - 6, y: at.y + 1.6, z: at.z });
    await wait(20);
    equal(packs(dimension).length, 0, "nur im Gepäck: Da liegt nichts bereit");
    me.selectedSlotIndex = 0;
    await wait(3);
    equal(packs(dimension).length, 0, "eben erst dorthin geblättert: noch nichts");
    await wait(14);
    let own = sessionOf(me);
    if (!ok(own?.near && packs(dimension).length === 1 && near(own.entity), `in der Hand liegt er bereit (${packs(dimension).length})`)) return;
    let gap = far();
    ok(gap.side < 0.15 && Math.abs(gap.up) < 0.1, `genau um seine Augen: ${JSON.stringify(gap)}`);
    // Ein Klick, und er ist offen
    await act("interactEntity", own.entity.id);
    await wait(4);
    ok(sessionOf(me)?.open, "ein Klick öffnet ihn");
    inside(own.entity).setItem(4, new ItemStack("minecraft:diamond", 5));
    await wait(8);
    const id = packId(bag.getItem(0));
    equal([usedOf(bag.getItem(0)), stampOf(bag.getItem(0))], [1, versions(id).at(-1)], "was hineinkommt, ist sofort gesichert");
    // Fenster zu: Er liegt weiter bereit, und was er zuletzt noch hineintat, ist gesichert (ein Probenspieler schließt nichts selbst)
    inside(own.entity).setItem(5, new ItemStack("minecraft:emerald", 2));
    inside(own.entity).setItem(6, new ItemStack(LARGE));
    shut(own);
    equal([sessionOf(me)?.open, sessionOf(me)?.near, usedOf(bag.getItem(0))], [false, true, 2], "Fenster zu: gesichert, und er liegt weiter bereit");
    ok(bag.find(new ItemStack(LARGE)) !== undefined, "ein Rucksack im Rucksack kommt zurück");
    bag.setItem(bag.find(new ItemStack(LARGE)), undefined);
    // Er steckt ihn weg: nichts bleibt stehen, alles ist noch darin
    me.selectedSlotIndex = 1;
    await wait(6);
    equal([packs(dimension).length, sessionOf(me)], [0, undefined], "weggesteckt: fort");
    me.selectedSlotIndex = 0;
    await wait(16);
    own = sessionOf(me);
    ok(own?.near && inside(own.entity).getItem(4)?.amount === 5, "wieder in der Hand: Die Diamanten liegen darin");
    // Schaut er auf eine Truhe, gilt der Klick ihr; geduckt dem Rücken
    chest.setType("minecraft:chest");
    await act("lookAt", chest.center());
    await wait(6);
    gap = far();
    ok(gap.up > 2, `vor einer Truhe macht er Platz: ${JSON.stringify(gap)}`);
    chest.setType("minecraft:air");
    const cow = dimension.spawnEntity("minecraft:cow", { x: at.x - 2.5, y: at.y, z: at.z });
    await wait(4);
    await act("lookAtEntity", cow.id);
    await wait(6);
    gap = far();
    ok(gap.up > 2, `vor einer Kuh auch: ${JSON.stringify(gap)}`);
    cow.remove();
    await act("lookAt", { x: at.x - 6, y: at.y + 1.6, z: at.z });
    await wait(6);
    gap = far();
    ok(gap.side < 0.15 && Math.abs(gap.up) < 0.1, `danach ist er wieder da: ${JSON.stringify(gap)}`);
    // Ging der Klick ins Leere (er lief gerade), stellt „Benutzen“ ihn sichtbar hin
    await act("use", 0);
    await wait(4);
    own = sessionOf(me);
    ok(own && !own.near && !near(own.entity) && packs(dimension).length === 1, "sonst steht er sichtbar vor ihm");
    ok(Math.abs(own.entity.location.y - at.y) < 0.1 && inside(own.entity).getItem(4)?.amount === 5, "am Boden, mit allem darin");
    me.selectedSlotIndex = 1;
    me.teleport({ x: at.x + 9, y: at.y, z: at.z });
    await wait(8);
    equal(packs(dimension).length, 0, "fortgegangen: zugeklappt");
    // Der große ebenso; stirbt er, bleibt kein Wesen übrig
    bag.setItem(2, new ItemStack(LARGE));
    me.selectedSlotIndex = 2;
    await wait(16);
    ok(sessionOf(me)?.near && inside(sessionOf(me).entity).size === 54, "der große liegt auch bereit, mit 54 Plätzen");
    me.isSneaking = true;
    await wait(4);
    gap = far();
    ok(gap.up > 2, `geduckt macht er Platz: ${JSON.stringify(gap)}`);
    await act("use", 2);
    await wait(8);
    equal([worn(me)[0]?.id, packs(dimension).length], [LARGE, 0], "geduckt benutzt: auf dem Rücken, und nichts bleibt stehen");
    me.isSneaking = false;
  } finally {
    atHand(false);
    chest.setType("minecraft:air");
    if (worn(me)[0]) unequip(me, 0);
    bag.clearAll();
    for (const entity of packs(dimension)) entity.remove();
    await wait(4);
  }
}, { seconds: 60 });

probe("Rucksack: hingestellt und angetippt", async ({ ok, player, dimension, at, wait }) => {
  // (ein eigener Spieler: Ein Probenspieler schließt sein Fenster nicht, er öffnet also nur einmal eines)
  const { me, act } = await player(), bag = bagOf(me);
  atHand(true);
  try {
    bag.clearAll();
    bag.setItem(0, new ItemStack(SMALL));
    me.selectedSlotIndex = 0;
    await act("lookAt", { x: at.x - 6, y: at.y + 1.6, z: at.z });
    await wait(16);
    ok(sessionOf(me)?.near, "liegt bereit");
    await act("use", 0);
    await wait(4);
    const own = sessionOf(me);
    ok(own && !own.near, "steht vor ihm");
    await act("interactEntity", own.entity.id);
    await wait(5);
    ok(sessionOf(me)?.open, "ein Klick öffnet auch den");
    me.teleport({ x: at.x + 9, y: at.y, z: at.z });
    await wait(3);
    ok(sessionOf(me)?.entity.id !== own.entity.id && !own.entity.isValid, "fortgegangen: zugeklappt");
  } finally {
    atHand(false);
    bag.clearAll();
    for (const entity of packs(dimension)) entity.remove();
    await wait(4);
  }
}, { seconds: 40 });
