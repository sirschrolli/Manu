// Die Buch-Taste: Zahl von fern und vom Nachbarplatz, Durchscrollen, geduckt, Buch anderswo oder im Rucksack, abgeschaltet, andere Geräte.
import { ItemStack, system } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { pretendDevice } from "../core/device.js";
import { decides, windowOpen } from "../core/menu.js";
import { refreshAll, waiting } from "../hero/abilities.js";
import { keysText } from "../hero/book_key.js";
import { BOOK, bookKey, set, setting } from "../hero/settings.js";
import { hero } from "../hero/state.js";
import { bag, teach } from "./lib/hero.js";
import { probe } from "./lib/probe.js";

const PC = "KeyboardAndMouse", bats = new Set();
answer("bat", ({ player }) => bats.has(player.id) || undefined);

probe("Held: Buch-Taste", async ({ ok, equal, player, wait }) => {
  const { me } = await player();
  const { container } = me.getComponent("minecraft:inventory"), opened = [];
  decides(me, window => void opened.push(system.currentTick, JSON.stringify(window.title)));
  const clear = () => {
    for (let i = 0; i < container.size; i++) if (container.getItem(i)?.typeId === BOOK) container.setItem(i);
  };
  const put = slot => (clear(), container.setItem(slot, new ItemStack(BOOK)));
  /** Drückt nacheinander diese Plätze (je mit Abstand in Ticks) und wartet dann ab. Gibt zurück: [Fenster aufgegangen, auf welchem Platz die Hand ist]. */
  const press = async (start, steps, rest = 10) => {
    me.selectedSlotIndex = start;
    await wait(9);                                                                    // vorher Ruhe
    opened.length = 0;
    for (const [slot, gap = 0] of steps) {
      me.selectedSlotIndex = slot;
      if (gap) await wait(gap);
    }
    await wait(rest);
    return [opened.length / 2, me.selectedSlotIndex];
  };
  pretendDevice(me, PC);
  put(8);
  equal(await press(3, [[8]]), [1, 3], "Zahl von fern: Menü, und die Hand ist zurück");
  ok(String(opened[1]).includes("kaw.hub.title"), `es ist das Hauptmenü: ${opened[1]}`);
  equal(await press(3, [[8]], 4), [1, 3], "… und zwar gleich (zwei Ticks wartet es auf ein Ducken)");
  equal(await press(7, [[8]], 3), [0, 8], "vom Nachbarplatz: erst einmal nichts");
  equal(await press(7, [[8]]), [1, 7], "… aber gleich darauf");
  equal(await press(0, [[8]]), [1, 0], "auch 1 und 9 sind Nachbarn");
  equal(await press(6, [[8]]), [1, 6], "zwei Plätze weiter: ebenso");
  equal(await press(7, [[8, 2], [0]]), [0, 0], "nur darüber hinweggescrollt");
  equal(await press(6, [[7, 2], [8, 2], [0, 2], [1]]), [0, 1], "schnell durchgescrollt");
  equal(await press(0, [[8, 1], [7, 1], [6]]), [0, 6], "… und andersherum");
  equal(await press(6, [[7, 2], [8]]), [0, 8], "zum Buch gescrollt und geblieben: Es liegt in der Hand");
  equal(await press(1, [[3, 2], [8]]), [1, 3], "zwei Zahlen schnell nacheinander");

  // Im Fenster drücken die Zahlen Knöpfe, und dahinter wechseln sie trotzdem den Platz: Die Hand bleibt, wo sie war, und die Taste tut danach noch etwas
  let late = 0, close;
  decides(me, () => (late++, new Promise(done => (close = done))));
  equal([(await press(3, [[8]]))[1], late, windowOpen(me)], [3, 1, true], "das Menü steht offen");
  me.selectedSlotIndex = 8;
  await wait(4);
  equal([me.selectedSlotIndex, late, windowOpen(me)], [3, 1, true], "noch einmal die 9: Das Fenster bleibt, das Buch kommt nicht in die Hand");
  me.selectedSlotIndex = 5;
  await wait(4);
  equal([me.selectedSlotIndex, windowOpen(me)], [3, true], "auch mit der 6 hält er danach nichts anderes");
  close();
  await wait(4);
  me.selectedSlotIndex = 5;
  await wait(4);
  equal([me.selectedSlotIndex, windowOpen(me)], [5, false], "ist es zu, wechseln die Zahlen wieder den Platz");
  equal([(await press(3, [[8]]))[1], late], [3, 2], "und die 9 öffnet es wieder");
  close();
  decides(me, window => void opened.push(system.currentTick, JSON.stringify(window.title)));

  // Umschalt
  teach(me, { sprint: 1 }, 60);
  refreshAll(me);
  me.isSneaking = true;
  equal([...await press(3, [[8]]), waiting(me, "sprint") > 0], [0, 3, true], "mit Umschalt: die Fähigkeit, kein Menü");
  refreshAll(me);
  equal([...await press(0, [[8]], 5), waiting(me, "sprint") > 0], [0, 0, true], "… auch vom ersten Platz");
  refreshAll(me);
  equal([...await press(7, [[8, 1], [0]]), waiting(me, "sprint") > 0], [0, 0, false], "… nicht beim Scrollen");
  // Beide auf einen Schlag gedrückt und gleich wieder losgelassen: Die Zahl kommt einen Tick vor dem Ducken an – von fern wie vom Nachbarplatz
  for (const [start, where] of [[3, "von fern"], [7, "vom Nachbarplatz"]]) {
    me.isSneaking = false;
    refreshAll(me);
    me.selectedSlotIndex = start;
    await wait(9);
    opened.length = 0;
    me.selectedSlotIndex = 8;
    await wait(1);
    me.isSneaking = true;
    await wait(2);
    me.isSneaking = false;
    await wait(10);
    equal([opened.length / 2, me.selectedSlotIndex, waiting(me, "sprint") > 0], [0, start, true], `Umschalt und Zahl auf einen Schlag, ${where}: die Fähigkeit, kein Menü`);
  }
  refreshAll(me);
  me.isSneaking = true;
  set(me, "trigger", "sneak_jump");
  equal([...await press(3, [[8]]), waiting(me, "sprint") > 0], [1, 3, false], "wer anders auslöst, bekommt auch geduckt das Menü");
  me.isSneaking = false;

  // woanders, gar nicht, abgeschaltet
  delete hero(me).settings.press;
  put(1);
  equal([bookKey(me), ...await press(6, [[1]])], [2, 1, 6], "das Buch auf der 2");
  equal(await press(6, [[8]]), [0, 8], "dann ist die 9 wieder ein gewöhnlicher Platz");
  put(20);
  equal([bookKey(me), JSON.stringify(keysText(me)).includes("keys.nowhere")], [undefined, true], "im Rucksack: keine Taste, aber ein Hinweis");
  put(8);
  ok(JSON.stringify(keysText(me)).includes('"9"'), `der Hinweis nennt die Zahl: ${JSON.stringify(keysText(me))}`);
  set(me, "book_key", false);
  equal(await press(3, [[8]]), [0, 8], "abgeschaltet: Er hält das Buch");
  me.isSneaking = true;
  refreshAll(me);
  equal([...await press(3, [[8]]), waiting(me, "sprint") > 0], [0, 3, true], "abgeschaltet gilt nur für das Menü");
  me.isSneaking = false;
  set(me, "book_key", true);
  bats.add(me.id);
  equal(await press(3, [[8]]), [0, 8], "nicht als Fledermaus");
  bats.delete(me.id);
  for (const mode of ["Touch", "Gamepad"]) {
    pretendDevice(me, mode);
    equal([...await press(3, [[8]]), setting(me, "trigger")], [0, 8, "sneak2"], `${mode}: alles wie bisher`);
  }

  // was gespeichert ist, gilt weiter
  pretendDevice(me, PC);
  const { settings } = hero(me), seen = [];
  for (const old of [undefined, "sneak2", "sneak_jump", "menu"]) {
    delete settings.press;
    settings.trigger = old;
    seen.push(setting(me, "trigger"));
  }
  equal(seen, ["book", "book", "sneak_jump", "menu"], "alte Einstellungen");
  settings.trigger = undefined;
  set(me, "trigger", "book");
  equal(settings.press, undefined, "nichts umgestellt, nichts festgeschrieben");
  set(me, "trigger", "sneak2");
  equal(setting(me, "trigger"), "sneak2", "wer am PC zweimal ducken will, behält es");
  pretendDevice(me);
}, { seconds: 90 });
