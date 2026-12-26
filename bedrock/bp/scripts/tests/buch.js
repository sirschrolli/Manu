// Die Chronik ist unverlierbar (nicht wegwerfen, nicht doppelt, kommt von selbst wieder), und den Spielleiter gibt es nur im Kreativmodus.
import { GameMode, ItemLockMode, ItemStack } from "@minecraft/server";
import { leads, mayAdmin } from "../core/admin.js";
import { BOOK, welcome } from "../story/chronicle.js";
import { skipStart } from "../story/start.js";
import { probe } from "./lib/probe.js";

probe("Chronik behalten", async ({ ok, equal, player, dimension, wait }) => {
  const { me, act } = await player({ name: "Leser" }), bag = me.getComponent("minecraft:inventory").container;
  const books = () => Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).filter(stack => stack?.typeId === BOOK);
  try {
    skipStart?.(me);
  } catch {
    // schon begonnen
  }
  await wait(30);
  welcome(me);
  await wait(5);
  equal(books().map(b => [b.lockMode, b.keepOnDeath]), [[ItemLockMode.inventory, true]], "eine Chronik, gebunden");
  // wegwerfen
  const slot = Array.from({ length: 9 }, (_, i) => i).find(i => bag.getItem(i)?.typeId === BOOK);
  me.selectedSlotIndex = slot ?? 0;
  await act("drop");
  await wait(10);
  equal([books().length, dimension.getEntities({ type: "minecraft:item", location: me.location, maxDistance: 8 }).filter(e => e.getComponent("minecraft:item")?.itemStack.typeId === BOOK).length], [1, 0], "lässt sich nicht wegwerfen");
  // eine zweite, ungebundene (aus einer älteren Fassung) verschwindet, die erste bleibt
  bag.setItem(20, new ItemStack(BOOK));
  await wait(110);
  equal(books().map(b => b.lockMode), [ItemLockMode.inventory], "nie doppelt");
  bag.clearAll();
  bag.setItem(3, new ItemStack(BOOK));
  await wait(110);
  equal([bag.getItem(3)?.lockMode, books().length], [ItemLockMode.inventory, 1], "alte Bücher werden gebunden");
  bag.clearAll();
  await wait(110);
  equal(books().length, 1, "fehlt sie, kommt sie von selbst wieder");
  // Spielleiter
  me.setGameMode(GameMode.Survival);
  equal(mayAdmin(me), false, "kein Spielleiter beim Überleben");
  me.setGameMode(GameMode.Creative);
  equal([mayAdmin(me), typeof leads(me)], [true, "boolean"], "Spielleiter im Kreativmodus");
  me.setGameMode(GameMode.Survival);
  ok(true, "");
}, { seconds: 60 });
