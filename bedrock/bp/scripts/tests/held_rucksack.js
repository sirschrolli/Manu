// Der Rucksack: hinstellen, antippen, füllen, schließen, wieder öffnen – und alles, wobei Inhalt verloren gehen oder sich verdoppeln könnte: Tod,
// Ausloggen, Absturz, fremde Hände, Aufwerten, Verbrennen, ein Rucksack im Rucksack.
import { ItemStack, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { abandon, finish, gather, openPack, place, sessionOf } from "../hero/backpack.js";
import { openHero } from "../hero/menu_window.js";
import { inside, known, label, packId, usedOf } from "../hero/pack_store.js";
import { equip, worn } from "../hero/worn.js";
import { wearing } from "../items/outfit.js";
import { bag, enchanted, items, sweepUp } from "./lib/hero.js";
import { answers, probe } from "./lib/probe.js";

const SMALL = "kingdomsatwar:backpack", LARGE = "kingdomsatwar:large_backpack";
/** Was in einem Behälter liegt, kurz und vergleichbar. */
const list = container => {
  const out = [];
  for (let i = 0; i < container.size; i++) {
    const stack = container.getItem(i);
    if (stack && stack.typeId !== "kingdomsatwar:chronicle") out.push(`${i}:${stack.typeId.replace(/^\w+:/, "")}*${stack.amount}${stack.nameTag ? `"${stack.nameTag}"` : ""}${stack.getComponent("minecraft:enchantable")?.getEnchantments().map(e => `+${e.type.id}${e.level}`).join("") ?? ""}${stack.getDynamicProperty("kaw:probe") ?? ""}`);
  }
  return out;
};
const packs = dimension => dimension.getEntities({ families: ["backpack"] });
const saved = () => world.structureManager.getWorldStructureIds().filter(id => id.startsWith("kaw:pack_"));

probe("Held: Rucksack", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const before = saved().length, events = [];
  const auf = world.afterEvents.entityContainerOpened.subscribe(({ entity, openSource }) => events.push(["auf", entity.typeId, openSource.entity?.id]));
  const zu = world.afterEvents.entityContainerClosed.subscribe(({ entity }) => events.push(["zu", entity.isValid ? entity.typeId : "weg"]));
  // Benutzen stellt ihn hin, Antippen öffnet das Fenster des Spiels
  bag(me).setItem(0, new ItemStack(SMALL));
  me.selectedSlotIndex = 0;
  await act("use", 0);
  await wait(3);
  let [pack] = packs(dimension);
  ok(pack && inside(pack).size === 27, `hingestellt: ${packs(dimension).length}`);
  ok(Math.hypot(pack.location.x - me.location.x, pack.location.z - me.location.z) < 2.5 && Math.abs(pack.location.y - at.y) < 0.1, `steht vor ihm am Boden: ${JSON.stringify(pack.location)}`);
  await act("interactEntity", pack.id);
  await wait(5);
  equal(events, [["auf", "kingdomsatwar:open_backpack", me.id]], "Fenster offen");
  // füllen, auch mit Besonderem
  const sword = enchanted("minecraft:diamond_sword", "sharpness", 4);
  sword.nameTag = "Morgenlicht";
  sword.setDynamicProperty("kaw:probe", 7);
  const things = [new ItemStack("minecraft:cobblestone", 64), sword, new ItemStack("minecraft:splash_potion", 1), new ItemStack("minecraft:ender_pearl", 16)];
  things.forEach((stack, i) => inside(pack).setItem(i * 3, stack));
  const wanted = list(inside(pack));
  equal(wanted.length, 4, "gefüllt");
  // Er geht weg: Der Rucksack klappt zu
  me.teleport({ x: at.x + 10.5, y: at.y, z: at.z + 0.5 });
  await wait(15);
  const id = packId(bag(me).getItem(0));
  equal([packs(dimension).length, usedOf(id), saved().length - before, sessionOf(me)], [0, 4, 1, undefined], "zu, gesichert, weggeräumt");
  ok(JSON.stringify(bag(me).getItem(0).getRawLore()).includes("backpack.slots"), "am Gegenstand steht, wie voll er ist");
  // wieder öffnen: alles noch da, an seinem Platz
  openPack(me);
  [pack] = packs(dimension);
  equal(list(inside(pack)), wanted, "alles noch da, an seinem Platz");
  // Rucksack und Shulkerkiste gehören nicht hinein
  await act("interactEntity", pack.id);
  await wait(3);
  inside(pack).setItem(20, new ItemStack(LARGE));
  inside(pack).setItem(21, new ItemStack("minecraft:undyed_shulker_box"));
  await wait(12);
  equal(list(inside(pack)), wanted, "Rucksack und Shulkerkiste kommen zurück …");
  equal(list(bag(me)).filter(text => /large_backpack|shulker/.test(text)).length, 2, "… zu ihm");
  // ein anderer darf nicht hinein
  const other = await player({ at: { x: pack.location.x + 1.2, y: at.y, z: at.z + 0.5 } });
  // (ein echter Spieler käme gar nicht erst ans Fenster; bei einem simulierten hält ihn erst die zweite Schranke auf)
  await other.act("interactEntity", pack.id);
  await wait(2);
  equal([pack.isValid, usedOf(id), list(bag(other.me))], [false, 4, []], "fremde Hände: Er klappt sofort zu");
  openPack(me);
  [pack] = packs(dimension);
  bag(other.me).setItem(0, (() => { const twin = new ItemStack(SMALL); label(twin, id); return twin; })());
  equal([place(other.me, 0), packs(dimension).length], [undefined, 1], "derselbe Rucksack ist schon offen");
  bag(other.me).clearAll();
  other.me.teleport({ x: at.x - 10.5, y: at.y, z: at.z + 0.5 });
  // Tod, während er offen ist: Der Gegenstand fällt, der Inhalt ist sicher
  inside(pack).setItem(26, new ItemStack("minecraft:emerald", 5));
  bag(me).setItem(5, undefined);
  me.kill();
  await wait(8);
  equal([packs(dimension).length, usedOf(id)], [0, 5], "Tod mit offenem Rucksack: gesichert");
  const lying = items(dimension, { x: at.x + 10.5, y: at.y, z: at.z + 0.5 }, 5).find(stack => stack.typeId === SMALL);
  equal(lying && packId(lying), id, "der Rucksack liegt am Boden");
  sweepUp(dimension, { x: at.x + 10.5, y: at.y, z: at.z + 0.5 });
  await wait(25);
  // (weggefegt heißt: verbrannt – dann liegt der Inhalt da)
  const spilled = items(dimension, { x: at.x + 10.5, y: at.y, z: at.z + 0.5 }, 6).map(stack => `${stack.typeId.replace(/^\w+:/, "")}*${stack.amount}${stack.nameTag ?? ""}`).sort();
  equal(spilled, ["cobblestone*64", "diamond_sword*1Morgenlicht", "emerald*5", "ender_pearl*16", "splash_potion*1"], "verbrannt: Der Inhalt fällt heraus");
  equal([known(id), saved().length - before, packs(dimension).length], [false, 0, 0], "und nichts bleibt zurück");
  sweepUp(dimension, { x: at.x + 10.5, y: at.y, z: at.z + 0.5 });
  await act("respawn");
  world.afterEvents.entityContainerOpened.unsubscribe(auf);
  world.afterEvents.entityContainerClosed.unsubscribe(zu);
}, { seconds: 60 });

probe("Held: Rucksack in Not", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const before = saved().length;
  const fresh = (player, id, type = SMALL, slot = 0) => {
    const stack = new ItemStack(type);
    if (id) label(stack, id);
    bag(player).setItem(slot, stack);
    return place(player, slot);
  };
  // Absturz, solange er offen ist: Das Wesen steht noch in der Welt und ist neuer als das Gesicherte
  let own = fresh(me);
  const { id } = own;
  inside(own.entity).setItem(0, new ItemStack("minecraft:diamond", 3));
  finish(own);
  own = place(me, 0);
  inside(own.entity).setItem(1, new ItemStack("minecraft:gold_ingot", 9));
  let ghost = abandon(me);
  gather();
  await wait(2);
  equal([ghost.isValid, usedOf(id)], [false, 2], "nach einem Absturz: Das vergessene Wesen wird eingesammelt");
  own = place(me, 0);
  equal(list(inside(own.entity)), ["0:diamond*3", "1:gold_ingot*9"], "… mit seinem neuesten Inhalt");
  // … und umgekehrt: Er hat den Rucksack schon wieder offen, da taucht das alte Wesen auf. Es darf nichts verdoppeln
  ghost = abandon(me);
  own = place(me, 0);
  inside(own.entity).setItem(0, undefined);
  gather();
  await wait(2);
  equal([ghost.isValid, own.entity.isValid, list(inside(own.entity))], [false, true, ["1:gold_ingot*9"]], "ein altes Wesen verschwindet, ohne etwas zu verdoppeln");
  finish(own);
  own = place(me, 0);
  equal(list(inside(own.entity)), ["1:gold_ingot*9"], "herausgenommen bleibt herausgenommen");
  // Ausloggen, während er offen ist
  inside(own.entity).setItem(2, new ItemStack("minecraft:iron_ingot", 12));
  await act("leave");
  await wait(20);
  equal([packs(dimension).length, usedOf(id)], [0, 2], "Ausloggen mit offenem Rucksack: gesichert");
  // aufgewertet: derselbe Inhalt, doppelt so viel Platz
  const { me: heir } = await player();
  own = fresh(heir, id, LARGE);
  equal([own.entity.typeId, inside(own.entity).size, list(inside(own.entity))], ["kingdomsatwar:open_large_backpack", 54, ["1:gold_ingot*9", "2:iron_ingot*12"]], "groß geworden: Der Inhalt bleibt");
  inside(own.entity).setItem(53, new ItemStack("minecraft:apple", 2));
  finish(own);
  equal(usedOf(id), 3, "auch der letzte Platz zählt");
  // auf dem Rücken: aus dem Fenster des Helden; solange er vor ihm steht, hängt er nicht am Rücken
  equip(heir, 0);
  equal(wearing(heir).pack, 2, "am Rücken zu sehen");
  answers(heir, ["kaw.hero.backpack.open"]);
  await openHero(heir);
  own = sessionOf(heir);
  equal([own && list(inside(own.entity)).length, wearing(heir).pack], [3, 0], "vom Rücken genommen und offen");
  // alles heraus: leer, nichts bleibt gespeichert
  inside(own.entity).clearAll();
  finish(own);
  equal([usedOf(id), saved().length - before, wearing(heir).pack, worn(heir)[0].id], [0, 0, 2, LARGE], "leer und wieder am Rücken");
  // niemand tippt ihn an: Er packt sich nach zwanzig Sekunden selbst ein (hier nachgestellt)
  own = openPack(heir);
  own.since -= 1000;
  await wait(12);
  equal(packs(dimension).length, 0, "wartet nicht ewig");
  // in einer Kampfwelt verloren: samt Inhalt
  own = openPack(heir);
  inside(own.entity).setItem(0, new ItemStack("minecraft:stick"));
  finish(own);
  const lost = new ItemStack(LARGE);
  label(lost, id);
  emit("pack_lost", { stack: lost });
  equal([known(id), saved().length - before], [false, 0], "verloren heißt verloren");
  ok(dimension.getEntities({ families: ["backpack"] }).length === 0, "nichts steht herum");
}, { seconds: 60 });
