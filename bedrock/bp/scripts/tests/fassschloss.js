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
/** Alles, was ein Script an einem Stapel sehen kann. */
function print(stack) {
  if (!stack) return "";
  const inside = stack.getComponent("minecraft:inventory")?.container;
  return JSON.stringify([stack.typeId, stack.amount, stack.nameTag, stack.getRawLore(), stack.getComponent("minecraft:enchantable")?.getEnchantments().map(e => [e.type.id, e.level]), stack.getComponent("minecraft:durability")?.damage,
    stack.keepOnDeath, stack.lockMode, stack.getDynamicPropertyIds().sort().map(id => [id, stack.getDynamicProperty(id)]), inside && Array.from({ length: inside.size }, (_, i) => print(inside.getItem(i)))]);
}
const all = bag => Array.from({ length: bag.size }, (_, i) => print(bag.getItem(i)));
/** Wie viele Stücke von jeder Art. */
function sums(stacks) {
  const out = {};
  for (const stack of stacks) if (stack) out[stack.typeId.replace(/^\w+:/, "")] = (out[stack.typeId.replace(/^\w+:/, "")] ?? 0) + stack.amount;
  return Object.fromEntries(Object.entries(out).sort());
}
const inBag = bag => sums(Array.from({ length: bag.size }, (_, i) => bag.getItem(i)));
const onGround = (dimension, at, reach) => sums(near(dimension, at, reach).map(entity => entity.getComponent("minecraft:item").itemStack));

/** Ein bunter Inhalt: volle und angebrochene Stapel, Verzaubertes, Beschädigtes, Benanntes, Sachen der Mod mit Eigenschaften, eine gefüllte Shulkerkiste, ein Bündel. */
function treasures(dimension, at) {
  const sword = new ItemStack("minecraft:diamond_sword");
  sword.nameTag = "Morgenrot";
  sword.setLore(["Zeile eins", "Zeile zwei"]);
  sword.getComponent("minecraft:durability").damage = 321;
  sword.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType("sharpness"), level: 4 });
  enchant(sword, "lifesteal", 2);
  const book = new ItemStack("minecraft:enchanted_book");
  book.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType("mending"), level: 1 });
  const box = dimension.getBlock({ x: at.x, y: at.y + 6, z: at.z });
  box.setType("minecraft:blue_shulker_box");
  bagOf(box).setItem(0, new ItemStack("minecraft:netherite_ingot", 7));
  bagOf(box).setItem(26, new ItemStack("minecraft:elytra"));
  const shulker = box.getItemStack(1, true);
  box.setType("minecraft:air");
  const bundle = new ItemStack("minecraft:bundle"), inner = bundle.getComponent("minecraft:inventory")?.container;
  inner?.addItem(new ItemStack("minecraft:emerald", 9));
  return { 0: new ItemStack("minecraft:dirt", 64), 1: new ItemStack("minecraft:ender_pearl", 16), 2: sword, 3: withSpells({ fire: 2, nature: 1 }, 777), 4: book, 5: shulker, 6: bundle, 7: tome("volley", 1), 8: new ItemStack("kingdomsatwar:gold_coin", 33),
    13: new ItemStack("minecraft:dirt", 1), 26: new ItemStack("minecraft:diamond", 5) };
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
  for (const facing of [0, 1, 2, 3, 4, 5]) {
    const goods = bagOf(place(dimension, spot, facing));
    for (const [i, stack] of Object.entries(treasures(dimension, at))) goods.setItem(Number(i), stack);
    const before = all(goods), sum = inBag(goods);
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
  // Die Shulkerkiste trägt ihren Inhalt noch: hingestellt und nachgesehen
  const shulker = bagOf(block()).getItem(5), other = { x: at.x - 4, y: at.y, z: at.z };
  bag.setItem(3, shulker);
  me.teleport({ x: at.x - 2.5, y: at.y, z: at.z + 0.5 });
  await wait(4);
  await act("useOnBlock", 3, { x: other.x, y: other.y - 1, z: other.z }, "Up");
  await wait(6);
  const box = dimension.getBlock(other);
  equal([box.typeId, box.typeId.includes("shulker") && inBag(bagOf(box))], ["minecraft:blue_shulker_box", { elytra: 1, netherite_ingot: 7 }], "die Shulkerkiste nach zwölf Umzügen");
  box.setType("minecraft:air");
}, { seconds: 90 });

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
    ok(lock(me, spotIn(dimension, spot), PIN), `${n}: ließ sich nicht verschließen`);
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
  ok(filled >= 5 && sorts >= 6, `nur ${filled} von sechs Beutefässern trugen etwas (${sorts} Sorten)`);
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
    set(off(0, -1, 0), "minecraft:rail");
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
  // Ein Befehl darf es fortnehmen – auch dann fällt der Inhalt heraus, statt zu verschwinden
  for (const [text, away] of [["setblock destroy", () => dimension.runCommand(`setblock ${spot.x} ${spot.y} ${spot.z} air destroy`)], ["setblock replace", () => dimension.runCommand(`setblock ${spot.x} ${spot.y} ${spot.z} air replace`)],
    ["Script", () => dimension.getBlock(spot).setType("minecraft:air")]]) {
    me.teleport({ x: at.x + 2.5, y: at.y, z: at.z + 2.5 });
    dimension.runCommand(`fill ${at.x - 16} ${at.y - 1} ${at.z - 16} ${at.x + 16} ${at.y - 1} ${at.z + 16} stone`);
    dimension.getBlock(spot).setType("minecraft:air");
    for (const entity of near(dimension, spot, 12)) entity.remove();
    await wait(2);
    ok(shut(me, dimension, spot, goods()), `${text}: ließ sich nicht verschließen`);
    me.teleport({ x: at.x - 14.5, y: at.y, z: at.z - 14.5 });
    away();
    await wait(4);
    const lying = onGround(dimension, spot, 6);
    say(`${text}: am Boden ${JSON.stringify(lying)}`);
    equal([lying.diamond, lying.dirt], [40, 3], `${text}: der Inhalt liegt da`);
  }
}, { seconds: 90 });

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
  for (const [mode, tool] of [["Survival", undefined], ["Survival", "minecraft:netherite_axe"], ["Creative", undefined]]) {
    said.length = 0;
    other.me.setGameMode(mode);
    other.me.getComponent("minecraft:inventory").container.setItem(0, tool && new ItemStack(tool));
    await wait(4);
    await other.act("breakBlock", spot, "Up");
    await wait(90);
    await other.act("stopBreak");
    equal([block().typeId, block().typeId === LOCKED && inBag(bagOf(block())), near(dimension, spot).length], [LOCKED, { diamond: 40, dirt: 3 }, 0], `${mode} ${tool ?? "Hand"}: steht noch, nichts fiel heraus`);
    ok(refused(other.me), `${mode} ${tool ?? "Hand"}: er erfährt nicht, warum`);
  }
  other.me.setGameMode("Survival");
  // Der Besitzer baut es ab: Inhalt, Fass und Schloss genau einmal
  const own = me.getComponent("minecraft:inventory").container, all = () => {
    const sum = inBag(own);
    for (const [id, n] of Object.entries(onGround(dimension, spot, 5))) sum[id] = (sum[id] ?? 0) + n;
    return Object.fromEntries(Object.entries(sum).sort());
  };
  own.clearAll();
  own.setItem(0, new ItemStack("minecraft:netherite_axe"));
  await wait(3);
  await act("breakBlock", spot, "Up");
  await wait(60);
  equal([block().typeId, all()], ["minecraft:air", { barrel: 1, barrel_lock: 1, diamond: 40, dirt: 3, netherite_axe: 1 }], "der Besitzer baut es ab");
  await wait(20);
  // Im Kreativmodus bleibt wie in Java nur der Inhalt
  own.clearAll();
  for (const entity of near(dimension, spot, 8)) entity.remove();
  ok(shut(me, dimension, spot, goods()), "zweites Fass");
  own.clearAll();
  me.setGameMode("Creative");
  await wait(4);
  await act("breakBlock", spot, "Up");
  await wait(20);
  const left = all();
  say(`Besitzer im Kreativmodus: ${block().typeId}, ${JSON.stringify(left)}`);
  equal([block().typeId, left.diamond, left.dirt], ["minecraft:air", 40, 3], "der Besitzer im Kreativmodus");
  me.setGameMode("Survival");
}, { seconds: 90 });

probe("schloss_pin", async ({ ok, equal, player, dimension, at, wait }) => {
  record();
  const { me, act } = await player(), spot = { x: at.x + 2, y: at.y, z: at.z + 2 }, block = () => dimension.getBlock(spot), bag = me.getComponent("minecraft:inventory").container, said = [], doors = [];
  watchTexts((who, kind, text) => who.id === me.id && said.push(JSON.stringify(text)));
  const told = key => said.some(text => text.includes(key)), hears = [world.afterEvents.blockContainerOpened, world.afterEvents.blockContainerClosed];
  const up = hears[0].subscribe(({ block: b, openSource: { entity } }) => entity?.id === me.id && doors.push(`auf ${b.typeId}`)), down = hears[1].subscribe(({ block: b, closeSource: { entity } }) => entity?.id === me.id && doors.push(`zu ${b.typeId}`));
  /** Er klickt auf das Fass (ein Probenspieler meldet das nie): Sagt das Script, dass es den Klick für sich nimmt? */
  const click = async (stack, ticks = 12) => {
    const event = { player: me, block: block(), itemStack: stack, isFirstEvent: true, cancel: false };
    used(event);
    await wait(ticks);
    return event.cancel;
  };
  const BACK = 9, ZERO = 10, ENTER = 11, OPEN = 12, OFF = 13;
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  await act("lookAt", { x: spot.x + 0.5, y: spot.y + 0.5, z: spot.z + 0.5 });
  bagOf(place(dimension, spot)).setItem(4, new ItemStack("minecraft:diamond", 12));
  equal(await click(undefined), false, "ein Fass ohne Schloss öffnet sich wie immer");
  bag.setItem(0, new ItemStack(LOCK, 3));
  for (const windows of ["normal", "plain"]) {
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
    equal([doors, block().permutation.getState("kaw:open"), isAjar(me, block())], [[`auf ${LOCKED}`], true, false], `${windows}: offen, der Deckel auch, und das Fenster bleibt`);
    me.closeScreen?.();
    me.teleport({ x: at.x + 12.5, y: at.y, z: at.z - 12.5 });
    await wait(25);
    say(`${windows}: weggegangen ${JSON.stringify(doors)}, Deckel ${block().permutation.getState("kaw:open")}`);
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    await wait(5);
    equal(await click(), true, `${windows}: Das nächste Öffnen fragt wieder`);
    // Ohne PIN hinein (das Script hat den Klick nie gesehen): Das Fenster schließt sich, nichts geschieht dem Inhalt
    doors.length = 0;
    await act("interactBlock", spot, "North");
    await wait(10);
    say(`${windows}: ohne PIN ${JSON.stringify(doors)}`);
    equal([doors.at(-1)?.startsWith("zu"), block().typeId, lockOf(block())?.pin, inBag(bagOf(block())), near(dimension, spot).length], [true, LOCKED, 4709, { diamond: 12 }, 0], `${windows}: ohne PIN fällt der Deckel zu`);
    // Abnehmen
    answers(me, windows === "plain" ? [["4709"], 1] : [3, 6, ZERO, 8, OFF]);
    equal([await click(undefined, 30), block().typeId, inBag(bagOf(block())), inBag(bag).barrel_lock], [true, BARREL, { diamond: 12 }, 3], `${windows}: Schloss abgenommen`);
    ok(told("lock.kingdomsatwar.removed"), `${windows}: keine Meldung beim Abnehmen`);
    said.length = 0;
  }
  hears[0].unsubscribe(up);
  hears[1].unsubscribe(down);
}, { seconds: 90 });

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
