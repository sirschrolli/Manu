// Der Rucksack: hinstellen, antippen, füllen, schließen, wieder öffnen – und alles, wobei Inhalt verloren gehen oder sich verdoppeln könnte: Tod,
// Ausloggen, Absturz, Wegwerfen, volle Taschen, fremde Hände, Aufwerten, Verbrennen, Amboss, /kill, ein Rucksack im Rucksack.
// (Echte Abstürze mit kill -9 prüft absturz_held.js.)
import { ItemStack, StructureSaveMode, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { abandon, finish, gather, openPack, place, sessionOf } from "../hero/backpack.js";
import { openHero } from "../hero/menu_window.js";
import { settle } from "../hero/pack_guard.js";
import { forgetPack, forgotten, ID, inside, label, packId, restart, stampOf, usedOf, versions } from "../hero/pack_store.js";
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
const lyingNear = (dimension, at, radius = 6) => items(dimension, at, radius).map(stack => `${stack.typeId.replace(/^\w+:/, "")}*${stack.amount}${stack.nameTag ?? ""}`).sort();

probe("Held: Rucksack", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const events = [], far = { x: at.x + 10.5, y: at.y, z: at.z + 0.5 }, home = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  const auf = world.afterEvents.entityContainerOpened.subscribe(({ entity, openSource }) => events.push(["auf", entity.typeId, openSource.entity?.id]));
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
  [new ItemStack("minecraft:cobblestone", 64), sword, new ItemStack("minecraft:splash_potion", 1), new ItemStack("minecraft:ender_pearl", 16)].forEach((stack, i) => inside(pack).setItem(i * 3, stack));
  const wanted = list(inside(pack));
  equal(wanted.length, 4, "gefüllt");
  // Er geht weg: Der Rucksack klappt zu
  me.teleport(far);
  await wait(8);
  const mine = () => bag(me).getItem(0), id = packId(mine());
  equal([packs(dimension).length, usedOf(mine()), stampOf(mine()), sessionOf(me)], [0, 4, versions(id).at(-1), undefined], "zu, gesichert, weggeräumt, Nummer am Gegenstand");
  ok(JSON.stringify(mine().getRawLore()).includes("backpack.slots"), "am Gegenstand steht, wie voll er ist");
  const told = JSON.stringify(mine().getRawLore());
  ok(told.includes("cobblestone") && told.includes("×64") && told.includes("Morgenlicht") && !told.includes("backpack.more"), `… und was darin liegt, wie in Java: ${told}`);
  // wieder öffnen: alles noch da, an seinem Platz
  openPack(me);
  [pack] = packs(dimension);
  equal(list(inside(pack)), wanted, "alles noch da, an seinem Platz");
  // Rucksack und Shulkerkiste gehören nicht hinein – auch nicht, wenn seine Taschen voll sind
  inside(pack).setItem(20, new ItemStack(LARGE));
  inside(pack).setItem(21, new ItemStack("minecraft:undyed_shulker_box"));
  await wait(12);
  equal(list(inside(pack)), wanted, "Rucksack und Shulkerkiste kommen zurück …");
  equal(list(bag(me)).filter(text => /large_backpack|shulker/.test(text)).length, 2, "… zu ihm");
  for (let i = 1; i < bag(me).size; i++) bag(me).setItem(i, new ItemStack("minecraft:dirt", 64));
  inside(pack).setItem(20, new ItemStack(LARGE));
  await wait(12);
  equal([list(inside(pack)), lyingNear(dimension, far, 3)], [wanted, ["large_backpack*1"]], "volle Taschen: vor seine Füße, nichts verschwindet");
  sweepUp(dimension, far);
  bag(me).clearAll();
  // (der Gegenstand war gerade fort, die Nummer trägt sich nach, sobald er wieder auftaucht)
  const back = new ItemStack(SMALL);
  back.setDynamicProperty(ID, id);
  bag(me).setItem(0, back);
  // ein anderer darf nicht hinein. (ein echter Spieler käme gar nicht erst ans Fenster; bei einem simulierten hält ihn erst die zweite Schranke auf)
  const other = await player({ at: { x: pack.location.x + 1.2, y: at.y, z: at.z + 0.5 } });
  await other.act("interactEntity", pack.id);
  await wait(2);
  equal([pack.isValid, list(bag(other.me))], [false, []], "fremde Hände: Er klappt sofort zu");
  openPack(me);
  [pack] = packs(dimension);
  equal(list(inside(pack)), wanted, "… und nichts fehlt");
  const twin = new ItemStack(SMALL);
  twin.setDynamicProperty(ID, id);
  bag(other.me).setItem(0, twin);
  equal([place(other.me, 0), packs(dimension).length], [undefined, 1], "derselbe Rucksack ist schon offen");
  bag(other.me).clearAll();
  other.me.teleport({ x: at.x - 10.5, y: at.y, z: at.z + 0.5 });
  // Wegwerfen, während er offen ist: Was danach noch hineinkommt, zählt trotzdem
  await act("drop");
  await wait(2);
  equal(mine(), undefined, "weggeworfen");
  inside(pack).setItem(26, new ItemStack("minecraft:emerald", 5));
  await wait(6);
  finish(sessionOf(me));
  await wait(22);
  let [thing] = dimension.getEntities({ type: "minecraft:item", location: far, maxDistance: 6 });
  const thrown = thing?.getComponent("minecraft:item").itemStack ?? bag(me).getItem(0);
  equal([thrown && packId(thrown), stampOf(thrown), usedOf(thrown)], [id, versions(id).at(-1), 5], "der weggeworfene Rucksack bekommt die neue Nummer");
  sweep(thing);
  bag(me).clearAll();
  bag(me).setItem(0, thrown);
  // Tod, während er offen ist: Der Gegenstand fällt, der Inhalt ist sicher
  me.teleport(home);
  await wait(5);
  openPack(me);
  [pack] = packs(dimension);
  inside(pack).setItem(25, new ItemStack("minecraft:apple", 3));
  me.kill();
  await wait(25);
  equal(packs(dimension).length, 0, "Tod mit offenem Rucksack: weggeräumt");
  [thing] = dimension.getEntities({ type: "minecraft:item", location: home, maxDistance: 6 }).filter(e => e.getComponent("minecraft:item").itemStack.typeId === SMALL);
  const fallen = thing?.getComponent("minecraft:item").itemStack;
  equal([fallen && packId(fallen), stampOf(fallen), usedOf(fallen)], [id, versions(id).at(-1), 6], "er liegt am Boden, mit der richtigen Nummer");
  // (weggefegt heißt: verbrannt – dann liegt der Inhalt da)
  sweepUp(dimension, home);
  await wait(25);
  equal(lyingNear(dimension, home), ["apple*3", "cobblestone*64", "diamond_sword*1Morgenlicht", "emerald*5", "ender_pearl*16", "splash_potion*1"], "verbrannt: Der Inhalt fällt heraus");
  equal([forgotten(id), packs(dimension).length], [true, 0], "und nichts steht herum");
  sweepUp(dimension, home);
  await act("respawn");
  // taucht so ein Gegenstand doch noch einmal auf, ist er leer: nichts kommt doppelt
  bag(me).clearAll();
  bag(me).setItem(0, fallen);
  const again = place(me, 0);
  equal([list(inside(again.entity)), packId(mine()) === id], [[], false], "ausgeschüttet ist ausgeschüttet");
  finish(again);
  bag(me).clearAll();
  world.afterEvents.entityContainerOpened.unsubscribe(auf);
  function sweep(entity) {
    if (entity?.isValid) entity.remove();
  }
}, { seconds: 60 });

probe("Held: Rucksack in Not", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const put = (who, stack, slot = 0) => (bag(who).setItem(slot, stack), place(who, slot));
  const stack = who => bag(who).getItem(0);
  // Absturz, solange er offen ist: Das Wesen steht noch in der Welt. Alles darin ist längst gesichert, also ist es nur noch ein Schatten
  let own = put(me, new ItemStack(SMALL));
  const { id } = own;
  inside(own.entity).setItem(0, new ItemStack("minecraft:diamond", 3));
  finish(own);
  own = place(me, 0);
  inside(own.entity).setItem(1, new ItemStack("minecraft:gold_ingot", 9));
  await wait(6);
  const ghost = abandon(me);
  restart();
  gather();
  await wait(2);
  own = place(me, 0);
  equal([ghost.isValid, list(inside(own.entity))], [false, ["0:diamond*3", "1:gold_ingot*9"]], "nach einem Absturz: das vergessene Wesen ist fort, der Inhalt da");
  // Nach einem Absturz ist sein Gepäck älter als der Rucksack: Dann muss die Fassung gelten, die zu diesem Gepäck gehört
  const old = stack(me);
  inside(own.entity).setItem(0, undefined);                       // drei Diamanten heraus …
  finish(own);
  const young = stack(me);
  restart();
  bag(me).setItem(0, old);                                         // … aber das Gepäck von vorhin weiß davon nichts
  own = place(me, 0);
  equal(list(inside(own.entity)), ["0:diamond*3", "1:gold_ingot*9"], "älteres Gepäck: Es gilt die ältere Fassung, nichts geht verloren");
  finish(own);
  ok(stampOf(young) > stampOf(old) && !versions(id).includes(stampOf(young)), "die überholte Fassung ist gelöscht");
  // und derselbe Absturz andersherum: Er hatte etwas hineingelegt
  own = place(me, 0);
  const without = stack(me);
  inside(own.entity).setItem(5, new ItemStack("minecraft:netherite_ingot", 1));
  finish(own);
  restart();
  bag(me).setItem(0, without);
  own = place(me, 0);
  equal(list(inside(own.entity)), ["0:diamond*3", "1:gold_ingot*9"], "… und nichts verdoppelt sich");
  // Ausloggen, während er offen ist
  inside(own.entity).setItem(2, new ItemStack("minecraft:iron_ingot", 12));
  await wait(6);
  const last = stack(me);
  await act("leave");
  await wait(20);
  equal(packs(dimension).length, 0, "Ausloggen mit offenem Rucksack: weggeräumt");
  // aufgewertet: derselbe Inhalt, doppelt so viel Platz
  const { me: heir } = await player();
  const large = new ItemStack(LARGE);
  for (const key of last.getDynamicPropertyIds()) large.setDynamicProperty(key, last.getDynamicProperty(key));
  own = put(heir, large);
  equal([own.entity.typeId, inside(own.entity).size, list(inside(own.entity))], ["kingdomsatwar:open_large_backpack", 54, ["0:diamond*3", "1:gold_ingot*9", "2:iron_ingot*12"]], "groß geworden: Der Inhalt bleibt");
  inside(own.entity).setItem(53, new ItemStack("minecraft:apple", 2));
  finish(own);
  equal(usedOf(stack(heir)), 4, "auch der letzte Platz zählt");
  // Schmiedetisch ohne Kennung (falls das Spiel sie nicht mitnimmt): Der große bekommt die des kleinen
  const before = stack(heir);
  bag(heir).setItem(0, new ItemStack(LARGE));
  settle({ player: heir, had: new Map([[id, stampOf(before)]]) });
  equal([packId(stack(heir)), stampOf(stack(heir))], [id, stampOf(before)], "Schmiedetisch: Er behält sein Fach");
  // Amboss: Aus zweien wird einer, der Inhalt des anderen fällt vor die Füße
  const spare = put(heir, new ItemStack(SMALL), 1);
  inside(spare.entity).setItem(0, new ItemStack("minecraft:redstone", 11));
  finish(spare);
  const eaten = bag(heir).getItem(1);
  bag(heir).setItem(1, undefined);
  settle({ player: heir, had: new Map([[id, stampOf(before)], [packId(eaten), stampOf(eaten)]]) });
  await wait(1);
  equal(lyingNear(dimension, heir.location, 3).concat(list(bag(heir)).filter(text => text.includes("redstone"))).map(text => text.replace(/^\d+:/, "")), ["redstone*11"], "Amboss: Der Inhalt des zweiten liegt da");
  sweepUp(dimension, at);
  // auf dem Rücken: aus dem Fenster des Helden; solange er vor ihm steht, hängt er nicht am Rücken
  equip(heir, 0);
  equal(wearing(heir).pack, 2, "am Rücken zu sehen");
  answers(heir, ["backpack"]);
  await openHero(heir);
  own = sessionOf(heir);
  equal([own && list(inside(own.entity)).length, wearing(heir).pack], [4, 0], "vom Rücken genommen und offen");
  inside(own.entity).clearAll();
  finish(own);
  equal([worn(heir)[0].own["kaw:pack_used"], worn(heir)[0].own["kaw:pack_version"], wearing(heir).pack], [undefined, versions(id).at(-1), 2], "leer und wieder am Rücken, mit der neuen Nummer");
  own = openPack(heir);
  equal(list(inside(own.entity)), [], "leer bleibt leer");
  // jemand räumt mit /kill auf: Der Inhalt fällt einmal, nicht zweimal
  inside(own.entity).setItem(0, new ItemStack("minecraft:stick", 7));
  await wait(6);
  dimension.runCommand("kill @e[family=backpack]");
  await wait(4);
  own = openPack(heir);
  equal([lyingNear(dimension, heir.location, 5).concat(list(bag(heir)).filter(text => text.includes("stick"))).map(text => text.replace(/^\d+:/, "")), list(inside(own.entity))], [["stick*7"], []], "/kill: nichts verloren, nichts doppelt");
  // niemand tippt ihn an: Er packt sich nach zwanzig Sekunden selbst ein (hier nachgestellt)
  own.since -= 1000;
  await wait(12);
  equal(packs(dimension).length, 0, "wartet nicht ewig");
  // in einer Kampfwelt verloren: samt Inhalt
  own = openPack(heir);
  const doomed = own.id;
  inside(own.entity).setItem(0, new ItemStack("minecraft:stick"));
  finish(own);
  const lost = new ItemStack(LARGE);
  lost.setDynamicProperty(ID, doomed);
  emit("pack_lost", { stack: lost });
  ok(forgotten(doomed), "verloren heißt verloren");
  for (const one of [id, doomed]) forgetPack(one);
  sweepUp(dimension, at);
  ok(packs(dimension).length === 0, "nichts steht herum");
}, { seconds: 60 });

probe("Held: Rucksack im Gedränge", async ({ equal, player, dimension, at, wait }) => {
  const { me } = await player();
  bag(me).setItem(0, new ItemStack(SMALL));
  let own = place(me, 0);
  const { id } = own, spot = { ...own.entity.location }, away = { x: spot.x, y: at.y, z: spot.z + 4 };
  me.teleport(away);
  const crowd = () => [dimension.getEntities({ type: "minecraft:chicken", location: spot, maxDistance: 20 }).length, items(dimension, spot, 20).filter(stack => stack.typeId === "minecraft:stick").length];
  // Ein Huhn steht mitten in ihm und ein Stock liegt darin, während er sichert: Beide gehören nicht zu seinem Inhalt
  const hen = dimension.spawnEntity("minecraft:chicken", spot), stick = dimension.spawnItem(new ItemStack("minecraft:stick"), spot);
  stick.clearVelocity();
  inside(own.entity).setItem(0, new ItemStack("minecraft:bone", 5));
  await wait(5);
  finish(own);
  equal([versions(id).length > 0, crowd()], [true, [1, 1]], "gesichert, Huhn und Stock gibt es einmal");
  me.teleport({ x: spot.x, y: at.y, z: spot.z - 1.6 }, { rotation: { x: 0, y: 0 } });
  own = place(me, 0);
  me.teleport(away);
  equal([crowd(), list(inside(own.entity))], [[1, 1], ["0:bone*5"]], "wieder offen: Huhn und Stock gibt es immer noch einmal");
  // und wenn doch einmal etwas in ein Bauwerk geriet (in einer älteren Fassung der Mod), kommt es nicht mit heraus
  const name = `kaw:pack_${id}_${versions(id).at(-1)}`, here = own.entity.location, corner = { x: Math.floor(here.x), y: Math.floor(here.y), z: Math.floor(here.z) };
  world.structureManager.delete(name);
  hen.teleport(here);
  stick.teleport(here);
  world.structureManager.createFromWorld(name, dimension, corner, corner, { includeBlocks: false, includeEntities: true, saveMode: StructureSaveMode.World });
  finish(own);
  me.teleport({ x: spot.x, y: at.y, z: spot.z - 1.6 }, { rotation: { x: 0, y: 0 } });
  own = place(me, 0);
  equal([crowd(), list(inside(own.entity))], [[1, 1], ["0:bone*5"]], "auch aus einem alten Bauwerk kommt nur der Rucksack");
  finish(own);
  bag(me).clearAll();
  hen.remove();
  sweepUp(dimension, at);
}, { seconds: 30 });
