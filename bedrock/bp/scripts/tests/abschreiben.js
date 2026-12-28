// Reparatur abschreiben (Java: enchant/CopyingRecipe, Fix11GameTests): Ein Leeres verzaubertes Buch und sieben Fläschchen werden zu einem zweiten Buch mit Reparatur, das alte bleibt.
// Und niemals wird etwas Falsches verbraucht: kein Buch mit Schärfe, keines mit Reparatur und mehr, nichts, solange etwas fehlt.
import { EnchantmentType, ItemStack, world } from "@minecraft/server";
import { answers, decides } from "../core/menu.js";
import { atTable, BLANK, BOOK, copy, FLASK, FLASKS, isOriginal, show } from "../craft/copying.js";
import { enchant, firstSight } from "../craft/enchant.js";
import { vanillaAll } from "../craft/pieces.js";
import { set } from "../hero/settings.js";
import { open as record } from "./lib/augen.js";
import { probe } from "./lib/probe.js";

/** Ein Buch mit diesen Verzauberungen von Minecraft. */
function book(spells, name) {
  const stack = new ItemStack(BOOK), able = stack.getComponent("minecraft:enchantable");
  for (const [id, level] of Object.entries(spells)) able.addEnchantment({ type: new EnchantmentType(id), level });
  if (name) stack.nameTag = name;
  return stack;
}

probe("abschreiben", async ({ ok, equal, player, dimension, at, wait }) => {
  record();
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container, PRESS = 10;
  const all = () => {
    const out = [];
    for (let i = 0; i < bag.size; i++) {
      const stack = bag.getItem(i);
      if (!stack || stack.typeId === "kingdomsatwar:chronicle") continue;      // (die Chronik bekommt jeder Neue)
      out.push([stack.typeId.replace(/^\w+:/, ""), stack.amount, ...(stack.typeId === BOOK ? [vanillaAll(stack), stack.nameTag ?? ""] : [])]);
    }
    return out.map(entry => JSON.stringify(entry)).sort();
  };
  const give = async (...stacks) => {
    bag.clearAll();
    stacks.forEach((stack, i) => bag.setItem(i, stack));
    await wait(25);                                                         // (so lange, dass sich auch die Verzauberungen der Mod gemeldet hätten)
  };
  const lying = () => dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 12 }).length;
  equal([FLASKS, new ItemStack(BLANK).maxAmount], [7, 16], "Zahlen wie in Java");
  const mended = () => {
    const stack = book({ mending: 1 }, "Omas Buch");
    stack.setDynamicProperty("kaw:seen", true);
    return stack;
  };
  equal([isOriginal(mended()), isOriginal(book({ mending: 1, unbreaking: 3 })), isOriginal(book({ sharpness: 5 })), isOriginal(enchant(mended(), "volley", 1)), isOriginal(undefined), isOriginal(new ItemStack(BOOK))],
    [true, false, false, false, false, false], "was als Vorlage zählt");

  for (const windows of ["normal", "plain"]) {
    set(me, "windows", windows);
    const press = windows === "normal" ? PRESS : 0;
    // Alles da: Das Leere Buch in der Hand benutzen, dann der Knopf
    await give(new ItemStack(BLANK, 2), mended(), new ItemStack(FLASK, 5), new ItemStack(FLASK, 4), new ItemStack(BOOK));
    answers(me, [press]);
    await act("use", 0);
    await wait(8);
    await act("stopUse");
    equal(all(), [new ItemStack(BLANK, 1), new ItemStack(FLASK, 2)].map(s => JSON.stringify([s.typeId.replace(/^\w+:/, ""), s.amount])).concat(
      [["enchanted_book", 1, { mending: 1 }, "Omas Buch"], ["enchanted_book", 1, { mending: 1 }, ""], ["enchanted_book", 1, {}, ""]].map(e => JSON.stringify(e))).sort(), `${windows}: abgeschrieben, die Vorlage bleibt`);
    // Niemand verwandelt das neue Buch später in eines der Mod
    for (let i = 0; i < bag.size; i++) {
      const stack = bag.getItem(i);
      if (stack?.typeId === BOOK) firstSight(me, bag.getSlot(i), stack);
    }
    await wait(30);
    equal(all().filter(text => text.includes('"mending":1')).length, 2, `${windows}: beide Bücher tragen Reparatur, auch später`);
    // Fehlt etwas oder ist es das falsche Buch, gibt es keinen Knopf, und nichts wird genommen – auch nicht, wenn jemand es ohne Fenster versucht
    for (const [name, ...stacks] of [
      ["sechs Fläschchen", new ItemStack(BLANK), mended(), new ItemStack(FLASK, 6)],
      ["ohne Vorlage", new ItemStack(BLANK), new ItemStack(FLASK, 20)],
      ["Schärfe", new ItemStack(BLANK), book({ sharpness: 5 }), new ItemStack(FLASK, 20)],
      ["Reparatur und Haltbarkeit", new ItemStack(BLANK), book({ mending: 1, unbreaking: 3 }), new ItemStack(FLASK, 20)],
    ]) {
      for (const stack of stacks) if (stack.typeId === BOOK) stack.setDynamicProperty("kaw:seen", true);
      await give(...stacks);
      const before = all();
      let buttons;
      decides(me, window => void (buttons = window.buttons.filter(button => button.run).length));
      await show(me);
      equal([buttons ?? 0, copy(me), all(), lying()], [0, false, before, 0], `${windows}, ${name}: kein Knopf, nichts genommen`);
    }
  }
  set(me, "windows", "normal");
  // Zwischen Fenster und Knopf verschwindet die Vorlage: Dann geschieht nichts
  await give(new ItemStack(BLANK), mended(), new ItemStack(FLASK, 7));
  decides(me, () => {
    bag.setItem(1);
    return PRESS;
  });
  await show(me);
  equal(all(), [["blank_enchanted_book", 1], ["experience_bottle", 7]].map(e => JSON.stringify(e)), "die Vorlage ging inzwischen fort");
  // Volles Gepäck: Das neue Buch liegt dann vor ihm
  await give(new ItemStack(BLANK, 2), mended(), new ItemStack(FLASK, 8));
  for (let i = 3; i < bag.size; i++) bag.setItem(i, new ItemStack("minecraft:cobblestone", 64));
  ok(copy(me), "mit vollem Gepäck ging es nicht");
  await wait(3);
  const books = all().filter(text => text.includes("enchanted_book") && text.includes("mending")).length, ground = dimension.getEntities({ type: "minecraft:item", location: me.location, maxDistance: 12 })
    .filter(entity => isOriginal(entity.getComponent("minecraft:item").itemStack)).length;
  equal(books + ground, 2, "volles Gepäck: zwei Bücher, eines davon am Boden");
  for (const entity of dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 20 })) entity.remove();
  // An der Werkbank: mit dem Leeren Buch in der Hand geht unser Fenster auf, mit allem anderen ihres
  const bench = dimension.getBlock({ x: at.x + 2, y: at.y, z: at.z });
  bench.setType("minecraft:crafting_table");
  await give(new ItemStack(BLANK), mended(), new ItemStack(FLASK, 7));
  const click = stack => {
    const event = { player: me, block: bench, itemStack: stack, isFirstEvent: true, cancel: false };
    atTable(event);
    return event.cancel;
  };
  answers(me, [PRESS]);
  equal([click(new ItemStack("minecraft:stick")), click(undefined), click(bag.getItem(0))], [false, false, true], "wessen Klick an der Werkbank uns gilt");
  await wait(6);
  equal(all().filter(text => text.includes("mending")).length, 2, "an der Werkbank abgeschrieben");
  // Rezepte: Das Leere Buch und das Schloss kommen aus der Werkbank (acht Goldmünzen um ein Buch; Kette, Eisen, Redstone)
  for (const id of ["blank_enchanted_book", "barrel_lock"]) ok(new ItemStack(`kingdomsatwar:${id}`).amount === 1, `${id} gibt es nicht`);
  bench.setType("minecraft:air");
  world.getDimension("overworld").runCommand(`tp @a ${at.x} ${at.y} ${at.z}`);
}, { seconds: 90 });
