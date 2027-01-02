// Das Fassschloss (Java: Fix11SchlossGameTests). Über allem: Der Inhalt ist nie fort und nie doppelt – beim Verschließen, beim Abnehmen, neben Trichtern, unter TNT, vor Kolben, in fremder Hand und
// beim Abbau. Dazu die PIN bei jedem Öffnen, die halbe Minute nach fünf Fehlern, der Deckel und die anderen Themen, die verschlossene Fässer stehen lassen.
import { BlockPermutation, EnchantmentType, ItemStack, system, world } from "@minecraft/server";
import { set } from "../hero/settings.js";
import { breakable } from "../war/siege/impacts.js";
import { ask } from "../core/bus.js";
import { LOCKED, unlocked } from "../core/locked.js";
import { answers } from "../core/menu.js";
import { watchTexts } from "../core/text.js";
import { AJAR, BARREL, check, isAjar, LOCK, lock, lockOf, mayBreak, mined, PAUSE, TRIES, unlock, used, waits } from "../craft/barrel_lock.js";
import { enchant, tome } from "../craft/enchant.js";
import { inscribe as engrave } from "../craft/runes.js";
import { setGrade } from "../craft/smith.js";
import { finish, openPack, sessionOf } from "../hero/backpack.js";
import { inside } from "../hero/pack_store.js";
import { withSpells } from "../magic/staff.js";
import { isBuilt } from "../events/land.js";
import { containerAt } from "../town/storage.js";
import { tear } from "../town/upkeep.js";
import { erect } from "../town/work.js";
import { bounds, designs } from "../town/plans.js";
import { job } from "../core/time.js";
import { open as record } from "./lib/augen.js";
import { probe } from "./lib/probe.js";

const say = text => console.warn(`[KAW] SCHLOSS ${text}`);
const PIN = 4711, bagOf = block => block.getComponent("minecraft:inventory").container;
const near = (dimension, at, reach = 4) => dimension.getEntities({ type: "minecraft:item", location: { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 }, maxDistance: reach });
/** Fängt auf, was ab jetzt hier zu Boden fällt (`over()`: genug) – nur hier: Anderswo in der Welt fällt auch immer etwas, Seetang im Abgrund zum Beispiel. */
function falling(dimension, spot) {
  const stacks = [], own = world.afterEvents.entitySpawn.subscribe(({ entity }) => {
    if (!entity.isValid || entity.typeId !== "minecraft:item" || entity.dimension.id !== dimension.id) return;
    const { x, y, z } = entity.location;
    if (Math.hypot(x - spot.x - 0.5, y - spot.y - 0.5, z - spot.z - 0.5) < 6) stacks.push(entity.getComponent("minecraft:item").itemStack);
  });
  return { stacks, over: () => world.afterEvents.entitySpawn.unsubscribe(own) };
}
/** Alles, was ein Script an einem Stapel sehen kann. */
function print(stack) {
  if (!stack) return "";
  const part = name => stack.getComponent(`minecraft:${name}`), bag = part("inventory")?.container, dye = part("dyeable")?.color, book = part("book");
  return JSON.stringify([stack.typeId, stack.amount, stack.nameTag, stack.getRawLore(), part("enchantable")?.getEnchantments().map(e => [e.type.id, e.level]), part("durability")?.damage, stack.keepOnDeath, stack.lockMode,
    stack.getDynamicPropertyIds().sort().map(id => [id, stack.getDynamicProperty(id)]), dye && [dye.red, dye.green, dye.blue].map(v => Math.round(v * 255)), book && [book.isSigned, book.title, book.author, book.pageCount, book.rawContents],
    part("potion")?.potionEffectType.id, bag && Array.from({ length: bag.size }, (_, i) => print(bag.getItem(i)))]);
}
const all = bag => Array.from({ length: bag.size }, (_, i) => print(bag.getItem(i)));
/** Dieselben Dinge, gleich in wie viele Stapel geteilt: Fällt ein Behälter auseinander, teilt das Spiel volle Stapel wie in Java. */
function merged(stacks) {
  const out = {};
  for (const stack of stacks) {
    const parts = JSON.parse(print(stack)), [n] = parts.splice(1, 1), key = JSON.stringify(parts);
    out[key] = (out[key] ?? 0) + n;
  }
  return Object.fromEntries(Object.entries(out).sort());
}
/** Wie viele Stücke von jeder Art. */
function sums(stacks) {
  const out = {};
  for (const stack of stacks) if (stack) out[stack.typeId.replace(/^\w+:/, "")] = (out[stack.typeId.replace(/^\w+:/, "")] ?? 0) + stack.amount;
  return Object.fromEntries(Object.entries(out).sort());
}
const inBag = bag => sums(Array.from({ length: bag.size }, (_, i) => bag.getItem(i)));
const onGround = (dimension, at, reach) => sums(near(dimension, at, reach).map(entity => entity.getComponent("minecraft:item").itemStack));

const FULL = ["cobblestone", "stone", "dirt", "sand", "oak_log", "birch_log", "iron_ingot", "gold_ingot", "diamond", "emerald", "redstone", "coal", "string"];
/** Siebenundzwanzig heikle Dinge für alle Plätze: verzaubert, beschädigt, benannt, beschrieben, gefärbt, bemalt, mit eigenen Eigenschaften, in sich gefüllt – der Rest sind volle Stapel. */
function treasures({ me, dimension, at }) {
  const out = [], above = dimension.getBlock({ x: at.x, y: at.y + 6, z: at.z }), hand = me.getComponent("minecraft:inventory").container;
  const sword = new ItemStack("minecraft:diamond_sword");
  sword.nameTag = "Morgenrot";
  sword.setLore(["Zeile eins", "Zeile zwei"]);
  sword.getComponent("minecraft:durability").damage = 321;
  sword.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType("sharpness"), level: 4 });
  enchant(sword, "lifesteal", 2);
  out.push(engrave(setGrade(sword, 3), "kenaz"));                             // Schmiedegüte und Rune der Mod
  const spells = new ItemStack("minecraft:enchanted_book");
  spells.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType("mending"), level: 1 });
  spells.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType("unbreaking"), level: 3 });
  const written = new ItemStack("minecraft:writable_book"), pages = written.getComponent("minecraft:book");
  pages.setContents(["Erste Seite", "Zweite Seite\nmit Umbruch"]);
  pages.signBook("Tagebuch", "Schrolli");
  // (die Farbe von Minecrafts Lederrüstung kann ein Script weder setzen noch lesen; unser Mantel hat eine, die man sieht)
  const jacket = new ItemStack("kingdomsatwar:cloak");
  jacket.getComponent("minecraft:dyeable").color = { red: 0.2, green: 0.4, blue: 0.8 };
  // Eine Shulkerkiste, voll bis zum Rand
  above.setType("minecraft:blue_shulker_box");
  for (let i = 0; i < 27; i++) bagOf(above).setItem(i, i === 13 ? sword.clone() : new ItemStack(`minecraft:${FULL[i % FULL.length]}`, i + 1));
  const shulker = above.getItemStack(1, true), chest = all(bagOf(above));
  // Ein Banner mit Muster
  world.structureManager.place("kaw:town/standing_banner_0_8_0", dimension, above.location, { includeEntities: false });
  const banner = above.getItemStack(1, true);
  above.setType("minecraft:barrel");
  dimension.runCommand(`replaceitem block ${above.x} ${above.y} ${above.z} slot.container 0 potion 1 22`);
  const potion = bagOf(above).getItem(0);
  bagOf(above).clearAll();
  above.setType("minecraft:air");
  const bundle = new ItemStack("minecraft:bundle");
  bundle.getComponent("minecraft:inventory").container.addItem(new ItemStack("minecraft:emerald", 9));
  bundle.getComponent("minecraft:inventory").container.addItem(new ItemStack("minecraft:gold_nugget", 5));
  // Ein gefüllter Rucksack: hinstellen, füllen, zuklappen
  hand.clearAll();
  me.selectedSlotIndex = 0;
  hand.setItem(0, new ItemStack("kingdomsatwar:backpack"));
  openPack(me);
  inside(sessionOf(me).entity).setItem(4, new ItemStack("minecraft:netherite_ingot", 11));
  finish(sessionOf(me));
  const pack = hand.getItem(0);
  hand.clearAll();
  out.push(spells, written, jacket, shulker, banner, potion, bundle, pack, withSpells({ fire: 2, nature: 1 }, 777), tome("volley", 1), new ItemStack("kingdomsatwar:gold_coin", 33), new ItemStack("minecraft:ender_pearl", 16), new ItemStack("minecraft:elytra"));
  out.push(...FULL.map(id => new ItemStack(`minecraft:${id}`, 64)));
  return { goods: out, banner, chest };
}
function place(dimension, spot, facing = 1) {
  dimension.setBlockPermutation(spot, BlockPermutation.resolve(BARREL, { facing_direction: facing }));
  return dimension.getBlock(spot);
}
const spotIn = (dimension, spot) => ({ world: dimension.id, ...spot });
/** Stellt ein Fass hin, legt etwas hinein und verschließt es für `me`. */
function shut(me, dimension, spot, goods, facing = 1) {
  const bag = bagOf(place(dimension, spot, facing)), hand = me.getComponent("minecraft:inventory").container;
  for (const [i, stack] of Object.entries(goods)) bag.setItem(Number(i), stack);
  hand.setItem(0, new ItemStack(LOCK));
  return lock(me, spotIn(dimension, spot), PIN);
}

probe("schloss_umzug", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container, spot = { x: at.x + 2, y: at.y, z: at.z + 2 }, here = spotIn(dimension, spot), block = () => dimension.getBlock(spot);
  equal([TRIES, PAUSE], [5, 600], "Zahlen wie in Java");
  const { goods: things, banner, chest } = treasures({ me, dimension, at });
  equal([things.length, things.filter(Boolean).length], [27, 27], "heikle Dinge für alle Plätze");
  ok(!banner.isStackableWith(new ItemStack("minecraft:banner")) && banner.isStackableWith(banner.clone()), "das Banner trägt kein Muster");
  let before, sum;
  for (const facing of [0, 1, 2, 3, 4, 5]) {
    const goods = bagOf(place(dimension, spot, facing));
    things.forEach((stack, i) => goods.setItem(i, stack));
    [before, sum] = [all(goods), inBag(goods)];
    equal(before, things.map(print), `${facing}: so liegt es im Fass`);
    bag.setItem(0, new ItemStack(LOCK, 2));
    me.selectedSlotIndex = 0;
    ok(lock(me, here, PIN), `${facing}: ließ sich nicht verschließen`);
    // (alles im selben Augenblick)
    equal([block().typeId, block().permutation.getState("kaw:facing"), lockOf(block())], [LOCKED, facing, { owner: me.id, pin: PIN }], `${facing}: verschlossen`);
    equal(all(bagOf(block())), before, `${facing}: Inhalt beim Verschließen`);
    equal([bag.getItem(0)?.amount, near(dimension, spot).length], [1, 0], `${facing}: ein Schloss verbraucht, nichts herausgefallen`);
    await wait(3);
    equal(all(bagOf(block())), before, `${facing}: Inhalt drei Ticks später`);
    ok(!lock(me, here, 1), `${facing}: zweimal verschlossen`);
    unlock(block());
    equal([block().typeId, block().permutation.getState("facing_direction")], [BARREL, facing], `${facing}: wieder Minecrafts Fass`);
    equal(all(bagOf(block())), before, `${facing}: Inhalt beim Abnehmen`);
    await wait(3);
    equal([all(bagOf(block())), inBag(bagOf(block())), near(dimension, spot).length], [before, sum, 0], `${facing}: drei Ticks später`);
  }
  // Zum dreizehnten Mal verschlossen, und der Besitzer baut es ab: Jedes Stück liegt genau einmal da, dazu Fass und Schloss
  bag.clearAll();
  bag.setItem(0, new ItemStack(LOCK));
  ok(lock(me, here, PIN), "ließ sich nicht noch einmal verschließen");
  equal(all(bagOf(block())), before, "vor dem Abbau");
  const { stacks: caught, over } = falling(dimension, spot);
  bag.setItem(0, new ItemStack("minecraft:netherite_axe"));
  // (weit genug weg, dass er nichts davon aufhebt, und nah genug, um es zu erreichen)
  me.teleport({ x: spot.x - 2.5, y: at.y, z: spot.z - 2.5 });
  await wait(4);
  await act("breakBlock", spot, "North");
  for (let i = 0; i < 20 && block().typeId === LOCKED; i++) await wait(3);
  await wait(4);
  over();
  equal([block().typeId, merged(caught)], ["minecraft:air", merged([...things, new ItemStack(BARREL), new ItemStack(LOCK)])], "nach dem Abbau durch den Besitzer: jedes Stück genau einmal");
  ok(caught.find(stack => stack.typeId === "minecraft:banner")?.isStackableWith(banner), "das Muster des Banners ist fort");
  // Was ein Script an einem Stapel nicht sieht, zeigt sich erst beim Hinstellen: der Inhalt der Shulkerkiste und des Rucksacks. Dafür hebt er alles auf
  bag.clearAll();
  me.teleport({ x: spot.x + 0.5, y: spot.y, z: spot.z + 0.5 });
  await wait(30);
  for (let i = 0; i < 8 && near(dimension, spot, 6).length; i++) {          // (mancher Stapel springt weiter weg)
    me.teleport(near(dimension, spot, 6)[0].location);
    await wait(12);
  }
  const slotOf = id => Array.from({ length: bag.size }, (_, i) => i).find(i => bag.getItem(i)?.typeId === id), other = { x: at.x - 4, y: at.y, z: at.z };
  equal([slotOf("minecraft:blue_shulker_box") !== undefined, slotOf("kingdomsatwar:backpack") !== undefined, near(dimension, spot, 6).length], [true, true, 0], "aufgehoben");
  openPack(me);
  equal(sessionOf(me) && inBag(inside(sessionOf(me).entity)), { netherite_ingot: 11 }, "der Rucksack ist gefüllt wie zuvor");
  if (sessionOf(me)) finish(sessionOf(me));
  const [from, was] = [slotOf("minecraft:blue_shulker_box"), bag.getItem(3)];
  bag.setItem(3, bag.getItem(from));
  bag.setItem(from, was);
  me.teleport({ x: at.x - 2.5, y: at.y, z: at.z + 0.5 });
  await wait(4);
  await act("useOnBlock", 3, { x: other.x, y: other.y - 1, z: other.z }, "Up");
  await wait(6);
  const box = dimension.getBlock(other);
  equal([box.typeId, box.typeId.includes("shulker") && all(bagOf(box))], ["minecraft:blue_shulker_box", chest], "die Shulkerkiste nach dreizehn Umzügen und dem Abbau: voll wie zuvor");
  ok(chest[13].includes("Morgenrot") && chest.every(Boolean), "Gegenprobe: Sie war voll, ein Schwert darin");
  box.setType("minecraft:air");
}, { seconds: 90 });

probe("schloss_zu_zweit", async ({ ok, equal, player, dimension, at, wait }) => {
  // Zwei zugleich am selben Fass: Einer tippt noch, während der andere das Schloss abnimmt oder schneller ist
  const { me } = await player(), { me: friend, act: does } = await player(), spot = { x: at.x + 2, y: at.y, z: at.z + 2 }, block = () => dimension.getBlock(spot), mine = me.getComponent("minecraft:inventory").container, theirs = friend.getComponent("minecraft:inventory").container;
  const home = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, later = (ticks, value) => wait(ticks).then(() => value), click = who => used({ player: who, block: block(), itemStack: who.getComponent("minecraft:inventory").container.getItem(0), isFirstEvent: true, cancel: false });
  const locks = () => (inBag(mine).barrel_lock ?? 0) + (inBag(theirs).barrel_lock ?? 0), rest = () => [inBag(bagOf(block())), near(dimension, spot).length];
  for (const who of [me, friend]) {
    who.teleport(home);
    set(who, "windows", "normal");
  }
  await wait(2);
  const [ZERO, OPEN, OFF, PINS] = [10, 12, 13, [3, 6, 0, 0]];                     // (4711 auf den Tasten)
  ok(shut(me, dimension, spot, { 3: new ItemStack("minecraft:diamond", 40) }), "ließ sich nicht verschließen");
  mine.clearAll();
  // Der Freund hat zwei Ziffern getippt, da nimmt der Besitzer das Schloss ab
  answers(friend, [ZERO, ZERO, later(30, ZERO), ZERO]);
  answers(me, [...PINS, OFF]);
  click(friend);
  await wait(6);
  click(me);
  await wait(50);
  equal([block().typeId, locks(), rest(), waits(friend)], [BARREL, 1, [{ diamond: 40 }, 0], 0], "abgenommen, während der andere tippt");
  // Beide wissen die PIN und stehen vor „Schloss abnehmen“: Es gibt nur ein Schloss
  ok(shut(me, dimension, spot, { 3: new ItemStack("minecraft:diamond", 40) }), "noch einmal");
  mine.clearAll();
  theirs.clearAll();
  answers(me, [...PINS, later(20, OFF)]);
  answers(friend, [...PINS, later(20, OFF)]);
  click(me);
  click(friend);
  await wait(50);
  equal([block().typeId, locks(), rest()], [BARREL, 1, [{ diamond: 40 }, 0]], "beide nehmen es zugleich ab");
  // Der eine steht noch vor „Schloss abnehmen“, da hängt dort schon ein neues Schloss mit anderer PIN: Die alte gilt dafür nicht
  ok(shut(me, dimension, spot, { 3: new ItemStack("minecraft:diamond", 40) }), "zum dritten Mal");
  theirs.clearAll();
  answers(friend, [...PINS, later(30, OFF)]);
  click(friend);
  await wait(10);
  unlock(block());
  mine.setItem(0, new ItemStack(LOCK));
  ok(lock(me, spotIn(dimension, spot), 1), "das neue Schloss");
  await wait(40);
  equal([block().typeId, lockOf(block())?.pin, locks(), rest()], [LOCKED, 1, 0, [{ diamond: 40 }, 0]], "die alte PIN nimmt kein neues Schloss ab");
  // Zwei wollen dasselbe Fass verschließen: Der Schnellere, und nur sein Schloss ist verbraucht
  place(dimension, spot);
  await wait(2);
  for (const entity of near(dimension, spot, 12)) entity.remove();
  bagOf(block()).setItem(3, new ItemStack("minecraft:diamond", 40));
  for (const bag of [mine, theirs]) bag.setItem(0, new ItemStack(LOCK));
  answers(me, [...PINS, 11]);
  answers(friend, [ZERO, ZERO, ZERO, ZERO, 11]);
  click(me);
  click(friend);
  await wait(30);
  equal([block().typeId, lockOf(block())?.owner === me.id, lockOf(block())?.pin, locks(), rest()], [LOCKED, true, PIN, 1, [{ diamond: 40 }, 0]], "zwei verschließen zugleich");
  // Der Freund schaut in ein offenes Fass: Solange lässt es sich nicht verschließen – sonst behielte er das verschlossene vor sich offen
  unlock(block());
  mine.setItem(0, new ItemStack(LOCK));
  theirs.clearAll();
  const doors = [], up = world.afterEvents.blockContainerOpened.subscribe(({ block: b }) => doors.push(`auf ${b.typeId}`)), down = world.afterEvents.blockContainerClosed.subscribe(({ block: b }) => doors.push(`zu ${b.typeId}`));
  await wait(2);
  await does("interactBlock", spot, "North");
  await wait(6);
  const lid = () => block().permutation.getState(block().typeId === LOCKED ? "kaw:open" : "open_bit"), tries = () => [lock(me, spotIn(dimension, spot), PIN), block().typeId, inBag(mine).barrel_lock ?? 0];
  say(`Zuschauer an Minecrafts Fass: ${JSON.stringify(doors)}, Deckel ${lid()}`);
  // (macht der Probenspieler Minecrafts Fass gar nicht auf, öffnen wir ihm den Deckel, wie es das Spiel täte)
  if (!lid() && !doors.length) block().setPermutation(block().permutation.withState("open_bit", true));
  answers(me, [...PINS, 11]);
  click(me);
  await wait(20);
  equal(tries(), [false, BARREL, 1], "solange jemand hineinschaut, wartet das Schloss");
  await does("leave");
  await wait(5);
  equal([tries(), inBag(bagOf(block()))], [[true, LOCKED, 0], { diamond: 40 }], "danach geht es");
  // Ein Gast, der die PIN kennt, schaut hinein, und der Besitzer nimmt das Schloss ab: Das Spiel schließt dem Gast das Fenster (der Block ist ein anderer), und das Fass ist gleich wieder frei
  const { me: guest, act: guests } = await player({ at: { x: at.x + 3.5, y: at.y, z: at.z + 0.5 } });
  check(guest, block(), PIN);
  doors.length = 0;
  await guests("interactBlock", spot, "North");
  await wait(6);
  const seen = [doors[0], lid()];
  unlock(block());
  mine.setItem(0, new ItemStack(LOCK));
  await wait(2);
  say(`aufgeschlossen, während ein Gast hineinschaut: ${JSON.stringify(doors)}`);
  equal([seen, doors.slice(1).map(text => text.split(" ")[0]), tries()], [[`auf ${LOCKED}`, true], ["zu"], [true, LOCKED, 0]], "aufgeschlossen, während der Gast hineinschaut: Sein Fenster schließt sich, das Fass ist wieder frei");
  await guests("leave");
  await wait(5);
  equal([lockOf(block())?.pin, lid(), inBag(bagOf(block())), near(dimension, spot).length], [PIN, false, { diamond: 40 }, 0], "der Gast ist fort");
  world.afterEvents.blockContainerOpened.unsubscribe(up);
  world.afterEvents.blockContainerClosed.unsubscribe(down);
  block().setType("minecraft:air");
  for (const entity of near(dimension, spot, 12)) entity.remove();
}, { seconds: 60 });

probe("schloss_beute", async ({ ok, equal, player, dimension, at, wait }) => {
  // Ein Beutefass eines Bauwerks, das noch niemand geöffnet hat: Das Script sieht es leer, die Beute darf trotzdem nicht verschwinden
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container;
  let filled = 0, sorts = 0;
  for (let n = 0; n < 6; n++) {
    world.structureManager.place(`kaw:feature/vale_arbor_${n % 3}`, dimension, { x: at.x - 6, y: at.y, z: at.z - 6 });
    await wait(2);
    let found;
    for (let x = -8; x <= 12 && !found; x++) for (let z = -8; z <= 12 && !found; z++) for (let y = 0; y <= 8 && !found; y++) {
      const block = dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + z });
      if (block?.typeId === BARREL) found = block;
    }
    if (!ok(found, `${n}: kein Fass in der Laube`)) return;
    const spot = found.location, seen = bagOf(found).size - bagOf(found).emptySlotsCount, facing = found.permutation.getState("facing_direction");
    me.teleport({ x: spot.x + 0.5, y: spot.y + 1.5, z: spot.z + 0.5 });
    bag.setItem(0, new ItemStack(LOCK));
    await wait(2);
    // (die letzten beiden in einer Welt, in der abgebaute Blöcke nichts fallen lassen)
    world.gameRules.doTileDrops = n < 4;
    ok(lock(me, spotIn(dimension, spot), PIN), `${n}: ließ sich nicht verschließen`);
    equal(world.gameRules.doTileDrops, n < 4, `${n}: die Spielregel danach`);
    world.gameRules.doTileDrops = true;
    const now = inBag(bagOf(dimension.getBlock(spot)));
    if (Object.keys(now).length) filled++;
    sorts += Object.keys(now).length;
    say(`Beute ${n}: vorher sichtbar ${seen}, danach ${JSON.stringify(now)}`);
    equal([now.barrel, dimension.getBlock(spot).permutation.getState("kaw:facing")], [undefined, facing], `${n}: das Fass selbst liegt nicht darin, Richtung`);
    await wait(2);
    equal(near(dimension, spot, 3).length, 0, `${n}: am Boden liegt nichts`);
    dimension.runCommand(`fill ${at.x - 10} ${at.y} ${at.z - 10} ${at.x + 14} ${at.y + 11} ${at.z + 14} air`);
    for (const entity of near(dimension, at, 24)) entity.remove();
  }
  ok(filled === 6 && sorts >= 6, `nur ${filled} von sechs Beutefässern trugen etwas (${sorts} Sorten)`);
}, { seconds: 60 });

probe("schloss_trichter", async ({ ok, equal, player, dimension, at, wait }) => {
  // Links ein verschlossenes, rechts zum Vergleich ein gewöhnliches Fass, beide mit denselben Trichtern, Lore und Spender
  const { me } = await player(), rows = [], set = (spot, id, states) => dimension.setBlockPermutation(spot, BlockPermutation.resolve(id, states));
  for (const [name, x] of [["verschlossen", at.x - 7], ["offen", at.x + 7]]) {
    const spot = { x, y: at.y + 2, z: at.z + 4 }, off = (dx, dy, dz) => ({ x: spot.x + dx, y: spot.y + dy, z: spot.z + dz });
    me.teleport({ x: x + 0.5, y: at.y, z: at.z + 1.5 });
    await wait(2);
    const goods = { 0: new ItemStack("minecraft:diamond", 40), 5: new ItemStack("minecraft:gold_ingot", 20) };
    if (name === "verschlossen") ok(shut(me, dimension, spot, goods), "ließ sich nicht verschließen");
    else for (const [i, stack] of Object.entries(goods)) bagOf(place(dimension, spot)).setItem(Number(i), stack);
    set(off(0, 1, 0), "minecraft:hopper", { facing_direction: 0 });
    set(off(1, 0, 0), "minecraft:hopper", { facing_direction: 4 });
    set(off(0, 0, 1), "minecraft:dropper", { facing_direction: 2 });
    for (const [dx, dy, dz] of [[0, 1, 0], [1, 0, 0], [0, 0, 1]]) bagOf(dimension.getBlock(off(dx, dy, dz))).setItem(0, new ItemStack("minecraft:cobblestone", 10));
    set(off(0, -1, 0), "minecraft:hopper", { facing_direction: 0 });
    rows.push({ name, spot, off, bag: bagOf(dimension.getBlock(spot)), start: inBag(bagOf(dimension.getBlock(spot))) });
  }
  for (let i = 0; i < 6; i++) {
    for (const { off } of rows) set(off(0, 0, 2), i % 2 ? "minecraft:air" : "minecraft:redstone_block");
    await wait(20);
  }
  const state = ({ spot, off }) => [inBag(bagOf(dimension.getBlock(spot))), inBag(bagOf(dimension.getBlock(off(0, 1, 0)))), inBag(bagOf(dimension.getBlock(off(1, 0, 0)))), inBag(bagOf(dimension.getBlock(off(0, -1, 0))))];
  const [shutOne, openOne] = rows.map(state);
  say(`Trichter: verschlossen ${JSON.stringify(shutOne)} – offen ${JSON.stringify(openOne)}`);
  equal(shutOne, [{ diamond: 40, gold_ingot: 20 }, { cobblestone: 10 }, { cobblestone: 10 }, {}], "Trichter oben, daneben, darunter und Spender am verschlossenen Fass");
  ok((openOne[0].cobblestone ?? 0) > 5 && Object.keys(openOne[3]).length, "Gegenprobe: Am offenen Fass bewegt sich etwas");
  // Dieselben mit einer Trichterlore darunter und einer darüber
  for (const { off } of rows) {
    for (const spot of [off(0, 1, 0), off(1, 0, 0), off(0, 0, 1), off(0, 0, 2)]) set(spot, "minecraft:air");
    set(off(0, -1, 0), "minecraft:air");
    set(off(0, -2, 0), "minecraft:stone");
    set(off(0, -1, 0), "minecraft:rail");
    for (const entity of near(dimension, off(0, 0, 0), 6)) entity.remove();       // (sonst saugt die Lore auf, was aus den Trichtern fiel)
  }
  const carts = rows.map(({ off }) => dimension.spawnEntity("minecraft:hopper_minecart", { x: off(0, 0, 0).x + 0.5, y: off(0, -1, 0).y + 0.1, z: off(0, 0, 0).z + 0.5 }));
  await wait(100);
  const loads = carts.map(cart => (cart.isValid ? inBag(cart.getComponent("minecraft:inventory").container) : "fort"));
  say(`Trichterlore darunter: verschlossen ${JSON.stringify(loads[0])} – offen ${JSON.stringify(loads[1])}`);
  equal([loads[0], inBag(bagOf(dimension.getBlock(rows[0].spot)))], [{}, { diamond: 40, gold_ingot: 20 }], "Trichterlore unter dem verschlossenen Fass");
  for (const cart of carts) if (cart.isValid) cart.remove();
  for (const { off } of rows) for (let y = -2; y <= 1; y++) set(off(0, y, 0), "minecraft:air");
}, { seconds: 60 });

probe("schloss_gewalt", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), spot = { x: at.x + 6, y: at.y + 1, z: at.z + 6 }, off = (dx, dy, dz) => ({ x: spot.x + dx, y: spot.y + dy, z: spot.z + dz }), goods = () => ({ 0: new ItemStack("minecraft:diamond", 40), 26: new ItemStack("minecraft:dirt", 3) });
  const whole = text => equal([dimension.getBlock(spot).typeId, dimension.getBlock(spot).typeId === LOCKED && inBag(bagOf(dimension.getBlock(spot))), lockOf(dimension.getBlock(spot))?.pin], [LOCKED, { diamond: 40, dirt: 3 }, PIN], text);
  me.teleport({ x: at.x + 2.5, y: at.y, z: at.z + 2.5 });
  await wait(2);
  ok(shut(me, dimension, spot, goods()), "ließ sich nicht verschließen");
  me.teleport({ x: at.x - 14.5, y: at.y, z: at.z - 14.5 });
  // Feuer ringsum
  for (const p of [off(1, 0, 0), off(0, 1, 0), off(0, -1, 0)]) dimension.setBlockType(p, "minecraft:netherrack");
  dimension.setBlockType(off(0, 1, 0), "minecraft:fire");
  dimension.runCommand(`fill ${spot.x + 1} ${spot.y} ${spot.z} ${spot.x + 1} ${spot.y} ${spot.z} fire`);
  await wait(60);
  whole("im Feuer");
  // Kolben: schieben und ziehen
  for (const p of [off(1, 0, 0), off(0, 1, 0)]) dimension.setBlockType(p, "minecraft:air");
  for (const kind of ["piston", "sticky_piston"]) {
    dimension.setBlockPermutation(off(1, 0, 0), BlockPermutation.resolve(`minecraft:${kind}`, { facing_direction: 5 }));
    dimension.setBlockType(off(2, 0, 0), "minecraft:redstone_block");
    await wait(12);
    dimension.setBlockType(off(2, 0, 0), "minecraft:air");
    await wait(12);
    whole(kind);
    dimension.setBlockType(off(1, 0, 0), "minecraft:air");
  }
  // Explosionen: TNT daneben und viel stärkere von allen Seiten – ein gewöhnliches Fass daneben überlebt das nicht
  const twin = off(-2, 0, 0);
  place(dimension, twin);
  const tnt = dimension.spawnEntity("minecraft:tnt", { x: spot.x + 1.5, y: spot.y, z: spot.z + 0.5 });
  await wait(100);
  if (tnt.isValid) tnt.remove();
  whole("TNT daneben");
  for (const [dx, dy, dz] of [[1, 0, 0], [0, 1, 0], [-1, 0, 0]]) {
    dimension.createExplosion({ x: spot.x + dx + 0.5, y: spot.y + dy + 0.5, z: spot.z + dz + 0.5 }, 10, { breaksBlocks: true, causesFire: true, allowUnderwater: true });
    await wait(4);
  }
  whole("drei Explosionen der Stärke zehn");
  ok(dimension.getBlock(twin).typeId !== BARREL, "Gegenprobe: Das gewöhnliche Fass daneben steht noch");
  // Wer durch Blöcke bricht: der Wither
  const wither = dimension.spawnEntity("minecraft:wither", { x: spot.x + 0.5, y: spot.y + 1.2, z: spot.z + 0.5 });
  await wait(260);
  say(`Wither: ${dimension.getBlock(spot).typeId}`);
  whole("Wither");
  if (wither.isValid) wither.remove();
  for (const entity of dimension.getEntities({ location: spot, maxDistance: 60, excludeTypes: ["minecraft:player"] })) entity.remove();
  // Befehle und Scripts dürfen es fortnehmen: Was geschieht dann mit dem Inhalt? Dasselbe wie bei Minecrafts Fass (das zeigt der Vergleich)
  for (const [text, away] of [["setblock destroy", () => dimension.runCommand(`setblock ${spot.x} ${spot.y} ${spot.z} air destroy`)], ["setblock replace", () => dimension.runCommand(`setblock ${spot.x} ${spot.y} ${spot.z} air replace`)],
    ["Script", () => dimension.getBlock(spot).setType("minecraft:air")], ["fill", () => dimension.runCommand(`fill ${spot.x} ${spot.y} ${spot.z} ${spot.x} ${spot.y} ${spot.z} air`)],
    ["Bauwerk", () => world.structureManager.place("kaw:town/standing_banner_0_8_0", dimension, spot, { includeEntities: false })]]) {
    const found = [];
    for (const kind of [LOCKED, BARREL]) {
      me.teleport({ x: at.x + 2.5, y: at.y, z: at.z + 2.5 });
      dimension.runCommand(`fill ${at.x - 16} ${at.y - 1} ${at.z - 16} ${at.x + 16} ${at.y - 1} ${at.z + 16} stone`);
      dimension.getBlock(spot).setType("minecraft:air");
      for (const entity of near(dimension, spot, 12)) entity.remove();
      await wait(2);
      if (kind === LOCKED) ok(shut(me, dimension, spot, goods()), `${text}: ließ sich nicht verschließen`);
      else for (const [i, stack] of Object.entries(goods())) bagOf(place(dimension, spot)).setItem(Number(i), stack);
      me.teleport({ x: at.x - 14.5, y: at.y, z: at.z - 14.5 });
      away();
      await wait(4);
      const { diamond = 0, dirt = 0 } = onGround(dimension, spot, 6);
      found.push(diamond + dirt);
    }
    say(`${text}: am Boden ${found[0]}, bei Minecrafts Fass ${found[1]}`);
    ok(found[0] >= found[1], `${text}: Aus dem verschlossenen Fass fielen ${found[0]} Stücke, aus Minecrafts ${found[1]}`);
  }
}, { seconds: 120 });

probe("schloss_angebaut", async ({ ok, equal, player, dimension, at, wait }) => {
  // Was am Fass hängt, bleibt hängen: ein Rahmen und ein Schild (so beschriften viele ihre Fässer), eine Fackel darauf, eine Laterne darunter
  const { me } = await player(), spot = { x: at.x + 2, y: at.y + 2, z: at.z + 2 }, off = (dx, dy, dz) => ({ x: spot.x + dx, y: spot.y + dy, z: spot.z + dz });
  const hung = [[off(0, 0, -1), "minecraft:frame", { facing_direction: 2 }], [off(1, 0, 0), "minecraft:wall_sign", { facing_direction: 5 }], [off(0, 1, 0), "minecraft:torch", { torch_facing_direction: "top" }], [off(0, -1, 0), "minecraft:lantern", { hanging: true }]];
  const ids = () => hung.map(([p]) => dimension.getBlock(p).typeId.replace("minecraft:", ""));
  place(dimension, spot);
  await wait(2);
  for (const [p, id, states] of hung) dimension.setBlockPermutation(p, BlockPermutation.resolve(id, states));
  await wait(10);
  const before = ids(), there = [];
  equal(before, ["frame", "wall_sign", "torch", "lantern"], "Gegenprobe: An Minecrafts Fass hält alles");
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack(LOCK));
  await wait(2);
  ok(lock(me, spotIn(dimension, spot), PIN), "ließ sich nicht verschließen");
  await wait(20);
  there.push(ids());
  // Der Deckel geht auf und zu, und nebenan ändert sich etwas
  const block = dimension.getBlock(spot);
  for (const open of [true, false]) {
    block.setPermutation(block.permutation.withState("kaw:open", open));
    await wait(10);
  }
  dimension.setBlockType(off(0, 0, 1), "minecraft:stone");
  await wait(20);
  there.push(ids());
  unlock(dimension.getBlock(spot));
  await wait(20);
  there.push(ids());
  say(`angebaut: ${JSON.stringify(there)}`);
  equal(there, [before, before, before], "verschlossen, geöffnet, aufgeschlossen");
  for (const [p] of hung) dimension.setBlockType(p, "minecraft:air");
}, { seconds: 40 });

probe("schloss_abbau", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), other = await player({ at: { x: at.x + 4.5, y: at.y, z: at.z + 2.5 } }), spot = { x: at.x + 3, y: at.y, z: at.z + 3 }, block = () => dimension.getBlock(spot), said = [];
  watchTexts((who, kind, text) => said.push([who.id, JSON.stringify(text)]));
  const refused = who => said.some(([id, text]) => id === who.id && text.includes("lock.kingdomsatwar.not_yours"));
  me.teleport({ x: at.x + 1.5, y: at.y, z: at.z + 1.5 });
  await wait(2);
  const goods = () => ({ 0: new ItemStack("minecraft:diamond", 40), 26: new ItemStack("minecraft:dirt", 3) }), event = who => ({ player: who, block: block(), cancel: false });
  ok(shut(me, dimension, spot, goods()), "ließ sich nicht verschließen");
  equal([mayBreak(me, lockOf(block())), mayBreak(other.me, lockOf(block()))], [true, false], "wer darf");
  const theirs = event(other.me), mine = event(me);
  mined(theirs);
  mined(mine);
  equal([theirs.cancel, mine.cancel], [true, false], "Abbau: der Fremde, der Besitzer");
  // Der Fremde schlägt wirklich zu: von Hand, mit der Axt, im Kreativmodus
  const tries = [], tried = world.beforeEvents.playerBreakBlock.subscribe(({ player: who, block: b, cancel }) => void tries.push([who.id === other.me.id ? "fremd" : "eigen", b.typeId, cancel]));
  for (const [mode, tool] of [["Survival", undefined], ["Survival", "minecraft:netherite_axe"], ["Creative", undefined]]) {
    said.length = tries.length = 0;
    other.me.setGameMode(mode);
    other.me.getComponent("minecraft:inventory").container.setItem(0, tool && new ItemStack(tool));
    await wait(45);
    await other.act("breakBlock", spot, "Up");
    await wait(90);
    await other.act("stopBreak");
    say(`${mode} ${tool ?? "Hand"}: Abbau gemeldet ${JSON.stringify(tries)}, Meldung ${refused(other.me)}`);
    equal([block().typeId, block().typeId === LOCKED && inBag(bagOf(block())), near(dimension, spot).length], [LOCKED, { diamond: 40, dirt: 3 }, 0], `${mode} ${tool ?? "Hand"}: steht noch, nichts fiel heraus`);
    ok(refused(other.me) || !tries.length, `${mode} ${tool ?? "Hand"}: er erfährt nicht, warum`);
  }
  world.beforeEvents.playerBreakBlock.unsubscribe(tried);
  other.me.setGameMode("Survival");
  other.me.teleport({ x: at.x - 14.5, y: at.y, z: at.z - 14.5 });
  // Der Besitzer baut es ab: Inhalt, Fass und Schloss genau einmal. Im Kreativmodus bleibt wie in Java nur der Inhalt. (Zum Vergleich: Minecrafts Fass)
  const own = me.getComponent("minecraft:inventory").container;
  for (const [mode, kind, wanted] of [["Survival", LOCKED, { barrel: 1, barrel_lock: 1, diamond: 40, dirt: 3 }], ["Creative", LOCKED, { diamond: 40, dirt: 3 }], ["Creative", BARREL, undefined]]) {
    me.setGameMode("Survival");
    me.teleport({ x: spot.x - 2.5, y: at.y, z: spot.z - 2.5 });
    if (kind === LOCKED) ok(shut(me, dimension, spot, goods()), `${mode}: ließ sich nicht verschließen`);
    else for (const [i, stack] of Object.entries(goods())) bagOf(place(dimension, spot)).setItem(Number(i), stack);
    own.clearAll();
    own.setItem(0, new ItemStack("minecraft:netherite_axe"));
    for (const entity of near(dimension, spot, 8)) entity.remove();
    me.setGameMode(mode);
    await wait(4);
    const { stacks: caught, over } = falling(dimension, spot);
    await act("breakBlock", spot, "North");
    for (let i = 0; i < 30 && block().typeId === kind; i++) await wait(3);
    await wait(4);
    over();
    say(`${mode}, ${kind}: ${block().typeId}, herausgefallen ${JSON.stringify(sums(caught))}`);
    if (wanted) equal([block().typeId, sums(caught)], ["minecraft:air", wanted], `der Besitzer baut es ab (${mode})`);
    block().setType("minecraft:air");
  }
  me.setGameMode("Survival");
}, { seconds: 90 });

probe("schloss_pin", async ({ ok, equal, player, dimension, at, wait }) => {
  record();
  // (für jede Art Fenster ein neuer Spieler: Ein Probenspieler schließt einen Behälter nie wieder, ein zweites Mal ginge ihm keiner auf)
  const spot = { x: at.x + 2, y: at.y, z: at.z + 2 }, block = () => dimension.getBlock(spot), said = [], doors = [];
  let me, act, bag;
  watchTexts((who, kind, text) => who.id === me?.id && said.push(JSON.stringify(text)));
  const told = key => said.some(text => text.includes(key)), hears = [world.afterEvents.blockContainerOpened, world.afterEvents.blockContainerClosed];
  let visitor;
  const note = (what, who) => void doors.push(`${who?.id === me.id ? "Ich" : who?.id === visitor ? "Gast" : `jemand (${who?.typeId})`} ${what}`);
  const up = hears[0].subscribe(({ openSource }) => note("auf", openSource.entity)), down = hears[1].subscribe(({ closeSource }) => note("zu", closeSource.entity));
  /** Er klickt auf das Fass (ein Probenspieler meldet das nie): Sagt das Script, dass es den Klick für sich nimmt? */
  const click = async (stack, ticks = 12) => {
    const event = { player: me, block: block(), itemStack: stack, isFirstEvent: true, cancel: false };
    used(event);
    await wait(ticks);
    return event.cancel;
  };
  const BACK = 9, ZERO = 10, ENTER = 11, OPEN = 12, OFF = 13;
  bagOf(place(dimension, spot)).setItem(4, new ItemStack("minecraft:diamond", 12));
  for (const windows of ["normal", "plain"]) {
    ({ me, act } = await player());
    bag = me.getComponent("minecraft:inventory").container;
    said.length = 0;
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    await act("lookAt", { x: spot.x + 0.5, y: spot.y + 0.5, z: spot.z + 0.5 });
    equal(await click(undefined), false, `${windows}: ein Fass ohne Schloss öffnet sich wie immer`);
    bag.setItem(0, new ItemStack(LOCK, 3));
    set(me, "windows", windows);
    // Wählen: 4, 7, 7 – zurück –, 0, 9, bestätigen (in den einfachen Fenstern erst Unsinn, dann vier Ziffern)
    answers(me, windows === "plain" ? [["12a"], ["4709"]] : [3, 6, 6, BACK, ZERO, 8, ENTER]);
    equal([await click(bag.getItem(0), 30), block().typeId, lockOf(block())?.pin], [true, LOCKED, 4709], `${windows}: verschlossen`);
    ok(told("lock.kingdomsatwar.locked"), `${windows}: keine Meldung beim Verschließen`);
    equal(bag.getItem(0)?.amount, 2, `${windows}: ein Schloss verbraucht`);
    // Schließt er das Fenster, bleibt alles, wie es ist
    answers(me, windows === "plain" ? [undefined] : [3, 6, undefined]);
    equal([await click(), isAjar(me, block())], [true, false], `${windows}: Fenster geschlossen`);
    // Einmal falsch, dann richtig, dann „Öffnen“: Der nächste Klick öffnet, und nur der
    answers(me, windows === "plain" ? [["0001"], ["4709"], 0] : [ZERO, ZERO, ZERO, 0, 3, 6, ZERO, 8, OPEN]);
    equal([await click(undefined, 30), isAjar(me, block()), waits(me)], [true, true, 0], `${windows}: richtige PIN`);
    ok(told("kaw.lock.ajar"), `${windows}: kein Hinweis, dass es offen ist`);
    equal(await click(), false, `${windows}: Der Klick danach geht durch`);
    doors.length = 0;
    await act("interactBlock", spot, "North");
    await wait(10);
    say(`${windows}: Tür ${JSON.stringify(doors)}, Zustand ${block().typeId} ${block().typeId === LOCKED ? block().permutation.getState("kaw:open") : ""}, offen für ihn ${isAjar(me, block())}`);
    equal([doors, block().permutation.getState("kaw:open"), isAjar(me, block())], [["Ich auf"], true, false], `${windows}: offen, der Deckel auch, und das Fenster bleibt`);
    answers(me, [undefined]);
    equal(await click(), true, `${windows}: Das nächste Öffnen fragt wieder`);
    // Ein anderer kommt ohne PIN hinein (das Script hat den Klick nie gesehen): Sein Fenster schließt sich, nichts geschieht dem Inhalt
    const guest = await player({ at: { x: at.x + 3.5, y: at.y, z: at.z + 0.5 } });
    visitor = guest.me.id;
    doors.length = 0;
    await guest.act("interactBlock", spot, "North");
    await wait(10);
    say(`${windows}: Gast ohne PIN ${JSON.stringify(doors)}, Deckel ${block().permutation.getState("kaw:open")}`);
    equal([doors.filter(text => text.startsWith("Gast")), block().typeId, block().permutation.getState("kaw:open"), lockOf(block())?.pin, inBag(bagOf(block())), near(dimension, spot).length],
      [["Gast auf", "Gast zu"], LOCKED, false, 4709, { diamond: 12 }, 0], `${windows}: ohne PIN fällt der Deckel zu`);
    // Mit der PIN bleibt es offen – auch, wenn er die Welt verlässt, solange der erste noch hineinschaut (dass der Deckel nach dem Letzten zufällt, prüft schloss_deckel)
    equal(check(guest.me, block(), 4709), "right", `${windows}: der Gast weiß die PIN`);
    doors.length = 0;
    await guest.act("interactBlock", spot, "North");
    await wait(10);
    const opened = [doors.filter(text => text.startsWith("Gast")), block().permutation.getState("kaw:open")];
    await guest.act("leave");
    await wait(10);
    equal([opened, block().permutation.getState("kaw:open"), inBag(bagOf(block()))], [[["Gast auf"], true], true, { diamond: 12 }], `${windows}: der Gast geht, der erste schaut noch hinein`);
    // Abnehmen
    answers(me, windows === "plain" ? [["4709"], 1] : [3, 6, ZERO, 8, OFF]);
    equal([await click(undefined, 30), block().typeId, inBag(bagOf(block())), inBag(bag).barrel_lock], [true, BARREL, { diamond: 12 }, 3], `${windows}: Schloss abgenommen`);
    ok(told("lock.kingdomsatwar.removed"), `${windows}: keine Meldung beim Abnehmen`);
    await act("leave");
    await wait(5);
  }
  hears[0].unsubscribe(up);
  hears[1].unsubscribe(down);
}, { seconds: 90 });

probe("schloss_deckel", async ({ ok, equal, player, dimension, at, wait }) => {
  // Zwei schauen hinein, einer geht, der andere geht: Erst dann fällt der Deckel zu
  const { me } = await player(), first = await player({ at: { x: at.x + 3.5, y: at.y, z: at.z + 0.5 } }), second = await player({ at: { x: at.x + 1.5, y: at.y, z: at.z + 0.5 } });
  const spot = { x: at.x + 2, y: at.y, z: at.z + 2 }, lids = [], lid = () => lids.push(dimension.getBlock(spot).permutation.getState("kaw:open"));
  ok(shut(me, dimension, spot, { 0: new ItemStack("minecraft:diamond", 40) }), "ließ sich nicht verschließen");
  lid();
  for (const guest of [first, second]) {
    equal(check(guest.me, dimension.getBlock(spot), PIN), "right", "die PIN");
    await guest.act("interactBlock", spot, "North");
    await wait(6);
    lid();
  }
  for (const guest of [first, second]) {
    await guest.act("leave");
    await wait(6);
    lid();
  }
  equal([lids, inBag(bagOf(dimension.getBlock(spot)))], [[false, true, true, true, false], { diamond: 40 }], "der Deckel: zu, zwei schauen hinein, einer geht, beide sind fort");
}, { seconds: 30 });

probe("schloss_fehler", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), { me: friend } = await player(), spot = { x: at.x + 2, y: at.y, z: at.z + 2 }, own = { x: at.x + 2, y: at.y, z: at.z - 2 }, block = p => dimension.getBlock(p);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  friend.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  await wait(2);
  ok(shut(me, dimension, spot, { 0: new ItemStack("minecraft:diamond", 1) }), "ließ sich nicht verschließen");
  friend.getComponent("minecraft:inventory").container.setItem(0, new ItemStack(LOCK));
  place(dimension, own);
  ok(lock(friend, spotIn(dimension, own), 2), "das eigene Fass des Fremden");
  equal([1, 2, 3, 4].map(pin => check(friend, block(spot), pin)), [4, 3, 2, 1], "vier falsche");
  equal([check(friend, block(own), 2), check(friend, block(spot), 9)], ["right", "wait"], "sein eigenes Fass dazwischen hilft ihm nicht");
  equal([check(friend, block(spot), PIN), check(friend, block(own), 2), waits(friend) > 25], ["wait", "wait", true], "in der Pause nützt auch die richtige nichts");
  equal(check(me, block(spot), PIN), "right", "die Pause gilt nur dem, der falsch lag");
  ok(isAjar(me, block(spot)) && !isAjar(friend, block(spot)), "offen nur für den, der sie wusste");
  await wait(PAUSE + 2);
  equal([waits(friend), check(friend, block(spot), PIN), isAjar(me, block(spot))], [0, "right", false], `nach einer halben Minute; und nach ${AJAR / 20} Sekunden ist es für den anderen wieder zu`);
  equal([1, 2].map(pin => check(friend, block(spot), pin)).concat(check(friend, block(spot), PIN), check(friend, block(spot), 1)), [4, 3, "right", 4], "die richtige PIN macht die Fehler an diesem Fass gut");
}, { seconds: 60 });

probe("schloss_andere", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), spot = { x: at.x + 2, y: at.y, z: at.z + 2 }, block = () => dimension.getBlock(spot);
  ok(shut(me, dimension, spot, { 0: new ItemStack("minecraft:diamond", 40) }, 3), "ließ sich nicht verschließen");
  equal(containerAt(dimension, spot), undefined, "für Lager, Bürger und Plünderer ist es kein Behälter");
  equal([tear({}, { at: [0, 0, 0] }, block(), { id: LOCKED, material: 0 }), block().typeId, inBag(bagOf(block()))], [-1, LOCKED, { diamond: 40 }], "der Baumeister reißt es nicht ab");
  equal([breakable(block(), 1e9), breakable(place(dimension, { ...spot, x: spot.x + 2 }), 1e9)], [false, true], "Belagerung: verschlossen, offen");
  equal([isBuilt(LOCKED), ask("may_break", { player: me, block: block() }, true)], [true, false], "gilt als gebaut; keine Kraft nimmt es mit");
  equal([unlocked(block().permutation).type.id, unlocked(block().permutation).getState("facing_direction")], [BARREL, 3], "auf Bauplänen und Abbildern steht ein gewöhnliches Fass");
  // Mitten im Bauplatz: Der Bau entsteht ringsum, das Fass bleibt
  dimension.getBlock(spot).setType("minecraft:air");
  for (const entity of near(dimension, spot, 8)) entity.remove();
  const b = { type: "inn", d: designs("inn")[0], r: 0, at: [at.x, at.y, at.z] }, area = bounds(b), kept = [];
  for (const [x, y, z] of [[at.x, at.y, at.z], [area.x0 + 2, at.y + 1, area.z0 + 2], [area.x1 - 2, at.y, area.z1 - 2], [at.x + 1, at.y - 1, at.z + 1]]) {
    const p = { x, y, z };
    me.teleport({ x: x + 0.5, y: y + 1.5, z: z + 0.5 });
    ok(shut(me, dimension, p, { 0: new ItemStack("minecraft:diamond", 40) }), `Fass bei ${JSON.stringify(p)}`);
    kept.push(p);
  }
  me.teleport({ x: at.x + 0.5, y: at.y + 14, z: at.z + 0.5 });
  let built;
  await new Promise(resolve => job((function* () {
    built = yield* erect(dimension, b);
    resolve();
  })(), "Bau um ein Fass"));
  await wait(5);
  equal([built, kept.map(p => [dimension.getBlock(p).typeId, dimension.getBlock(p).typeId === LOCKED && inBag(bagOf(dimension.getBlock(p))).diamond])], [true, kept.map(() => [LOCKED, 40])], "ein Haus entsteht um vier verschlossene Fässer");
  dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 17} ${at.z + 16} air`);
  for (const entity of near(dimension, at, 40)) entity.remove();
}, { seconds: 60 });
