// Die einfache Küche (craft/home.js; Java: Fix11KuecheGameTests): jedes Gericht einmal, Mengen, Verlust und Zugabe wie in Java, die Fenster, die kurzen Minispiele – und dass nie Zutaten
// verschwinden, ohne dass Essen dafür kommt: aufgehört, gestorben, Herd abgebaut, volle Taschen, zwei am selben Herd.
import { BlockPermutation, ItemStack } from "@minecraft/server";
import { COOK, PAGES } from "../data/windows.js";
import { HOME } from "../data/recipes_home.js";
import { answers as prepare } from "../core/menu.js";
import { countOf, give, leftover } from "../craft/bag.js";
import { chop, flip, heat, stir } from "../craft/games.js";
import { grills, lay, onFire, setGrills, turnAll } from "../craft/grill.js";
import { begin, done, look, meant, stands } from "../craft/habit.js";
import { stationOf } from "../craft/hearth.js";
import { cookHome, homeAt, homeDish, most, planHome, roast, serveHome, showAll, showHome, yieldOf } from "../craft/home.js";
import { open } from "../craft/kitchen.js";
import { play, playing, quit, session } from "../craft/play.js";
import { set } from "../hero/settings.js";
import { species, speciesOf } from "../fishing/kinds.js";
import { fishStack } from "../fishing/stack.js";
import { answers, probe } from "./lib/probe.js";
import { bot } from "./lib/bot.js";

const mc = name => `minecraft:${name}`, have = (me, id) => countOf(me, stack => stack.typeId === id);
/** Ein Fisch der Mod, so selten. */
const fishOf = rarity => Array.from({ length: 2000 }, (_, i) => i).map(species).find(fish => fish.item.startsWith("kingdomsatwar:") && fish.rarity === rarity).id;
/** Die Zutaten für `loads` Ladungen in die Taschen. */
function supply(me, d, loads = 1) {
  for (const need of d.needs) {
    if (need.fish) for (let left = need.count * loads, id = fishOf(0); left > 0; left--) give(me, fishStack(id));
    else give(me, need.items[0], need.count * loads);
  }
}
const put = (dimension, at, name) => {
  const block = dimension.getBlock(at);
  block.setType(`kingdomsatwar:${name}`);
  return block;
};

probe("Einfache Küche: jedes Gericht", async ({ ok, equal, player, dimension, at, wait }) => {
  equal(HOME.length, 81, "Gerichte wie in Java");
  equal(["minecraft:cooked_beef", "minecraft:mushroom_stew", "minecraft:baked_potato", "minecraft:bread", "minecraft:cake", "minecraft:golden_apple"].map(id => homeDish.get(id)?.station), ["stove", "stove", "oven", "oven", "oven", "board"], "wo man es sucht");
  equal([HOME.filter(d => d.item === mc("cooked_beef")).length, HOME.filter(d => d.item === mc("rabbit_stew")).length], [1, 1], "Steak und Kaninchenragout stehen einmal da");
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container, bad = [];
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  for (const [n, d] of HOME.entries()) {
    bag.clearAll();
    supply(me, d);
    if (most(me, d) !== 1) bad.push(`${d.id}: reicht für ${most(me, d)} statt 1`);
    const rest = new Map();
    for (const { stack, count } of planHome(me, d) ?? []) if (leftover(stack)) rest.set(leftover(stack), (rest.get(leftover(stack)) ?? 0) + count);
    const made = serveHome(me, dimension, at, d, 1, 60);
    if (made?.count !== d.count || have(me, d.item) !== d.count) bad.push(`${d.id}: ${JSON.stringify(made)}, im Gepäck ${have(me, d.item)} statt ${d.count}`);
    const over = countOf(me, stack => stack.typeId !== d.item && !rest.has(stack.typeId));
    if (over) bad.push(`${d.id}: ${over} Zutaten übrig`);
    for (const [id, count] of rest) if (have(me, id) !== count) bad.push(`${d.id}: ${have(me, id)} × ${id} zurück statt ${count}`);
    if (n % 6 === 5) await wait(1);
  }
  equal(bad, [], `${HOME.length} Gerichte`);
  bag.clearAll();
  supply(me, homeDish.get("minecraft:cake"));
  serveHome(me, dimension, at, homeDish.get("minecraft:cake"), 1, 60);
  equal(have(me, mc("bucket")), 3, "vom Kuchen kommen drei leere Eimer zurück");

  // Seltsame Eintöpfe wirken wie ihre Blume
  for (const [flower, effect] of [["allium", "fire_resistance"], ["oxeye_daisy", "regeneration"], ["lily_of_the_valley", "poison"]]) {
    bag.clearAll();
    for (const { typeId } of me.getEffects()) me.removeEffect(typeId);
    const d = homeDish.get(`minecraft:suspicious_stew_from_${flower}`);
    supply(me, d);
    serveHome(me, dimension, at, d, 1, 60);
    const slot = Array.from({ length: 36 }, (_, i) => i).find(i => bag.getItem(i)?.typeId === d.item);
    if (slot) bag.swapItems(slot, 0, bag);
    me.selectedSlotIndex = 0;
    await act("use", 0);
    await wait(45);
    await act("stopUse");
    ok(me.getEffect(effect), `Eintopf mit ${flower} wirkt: ${me.getEffects().map(e => e.typeId)}`);
  }
}, { seconds: 90 });

probe("Einfache Küche: Mengen", async ({ equal, player, dimension, at }) => {
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container, steak = homeDish.get("minecraft:cooked_beef");
  const fry = (d, loads, score) => {
    const before = have(me, d.item);
    serveHome(me, dimension, at, d, loads, score);
    return have(me, d.item) - before;
  };
  give(me, mc("beef"), 40);
  equal([most(me, steak), !!planHome(me, steak, 40), !!planHome(me, steak, 41)], [40, true, false], "so viele Steaks wie Fleisch");
  equal([fry(steak, 16, 60), fry(steak, 8, 95), fry(steak, 16, 0), have(me, mc("beef"))], [16, 9, 12, 0], "gut: alles, meisterhaft: eins von acht mehr, misslungen: drei von vieren");
  equal([yieldOf(steak, 1, 0), yieldOf(homeDish.get("minecraft:golden_apple"), 64, 100), yieldOf(steak, 64, 44), yieldOf(steak, 64, 45), yieldOf(steak, 7, 100)], [1, 64, 64, 64, 7], "ein einzelnes geht nie verloren, Goldenes vermehrt sich nicht");
  equal([homeDish.get("minecraft:mushroom_stew").most, homeDish.get("minecraft:cake").most, steak.most], [16, 16, 64], "höchstens auf einmal");
  bag.clearAll();
  for (const [id, n] of [["brown_mushroom", 4], ["red_mushroom", 2], ["bowl", 4]]) give(me, mc(id), n);
  equal([fry(homeDish.get("minecraft:mushroom_stew"), 3, 60), have(me, mc("bowl")), have(me, mc("brown_mushroom")) + have(me, mc("red_mushroom"))], [3, 1, 0], "drei Suppen: drei Schüsseln, gleich welche Pilze");
  // die gewöhnlichen Fische zuerst
  bag.clearAll();
  const fillet = homeDish.get("kingdomsatwar:fish_fillet_cooked"), rare = fishOf(3), plain = fishOf(0);
  give(me, fishStack(rare));
  give(me, fishStack(plain));
  equal([planHome(me, fillet).map(take => speciesOf(take.stack).id), most(me, fillet)], [[plain], 2], `der seltene Fisch (${rare}) bleibt in der Tasche, solange es ohne ihn geht`);
  equal([roast(new ItemStack("minecraft:cod"))?.id, roast(new ItemStack("minecraft:iron_ore"))], ["minecraft:cooked_cod", undefined], "Hinweis am Ofen nur bei rohem Essen");
});

probe("Einfache Küche: am Herd", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container, steak = homeDish.get("minecraft:cooked_beef");
  const spot = { x: at.x + 2, y: at.y, z: at.z }, stove = put(dimension, spot, "kitchen_stove"), oven = put(dimension, { ...spot, z: at.z + 2 }, "bake_oven");
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  equal([stationOf(stove), stationOf(oven)], ["stove", "oven"], "Kochstellen");
  const meat = () => [have(me, mc("beef")), have(me, mc("cooked_beef"))];
  const raw = n => (bag.clearAll(), give(me, mc("beef"), n));

  // Fenster: Herd → Steak → alles → Kochen!
  raw(20);
  answers(me, ["cooked_beef", "home.all", "kitchen.kingdomsatwar.cook"]);
  await open(me, stove);
  await wait(4);
  ok(playing(me), "nach „Kochen!“ läuft das Minispiel");
  await bot(me, wait);
  await wait(3);
  ok(meat()[0] === 0 && meat()[1] >= 15 && meat()[1] <= 22, `alles gebraten: ${meat()}`);
  // Schritte und Regler; beim zweiten Mal geht es von selbst los
  raw(40);
  answers(me, ["cooked_beef", "+10", "+1", COOK.less, COOK.number, [23], "kitchen.kingdomsatwar.cook"]);
  await open(me, stove);
  await wait(4);
  const s = session(me);
  ok(s && !s.running, "erst steht die Anleitung da");
  await wait(38);                                                      // (so lange wie in Java)
  ok(s?.running, "wer das Spiel kennt, für den beginnt es von selbst");
  await bot(me, wait);
  await wait(3);
  ok(meat()[0] === 17, `mit dem Regler 23 Stück: ${meat()}`);
  // dasselbe in Mojangs Listen
  set(me, "windows", "plain");
  raw(9);
  answers(me, ["cooked_beef", "home.all"]);
  await open(me, stove);
  await wait(4);
  await bot(me, wait);
  await wait(3);
  equal(meat()[0], 0, "einfache Fenster: „Kochen! alles“");
  set(me, "windows", "normal");

  // Es kostet nichts: falscher Herd, aufgehört, Fleisch fort, Herd abgebaut
  raw(10);
  equal([await cookHome(me, oven, steak, 5), playing(me)], [undefined, false], "kein Steak im Backofen");
  void cookHome(me, stove, steak, 10);
  await wait(4);
  quit(me);
  await wait(2);
  equal(meat(), [10, 0], "aufhören kostet nichts");
  let done;
  void cookHome(me, stove, steak, 10).then(result => (done = [result]));
  await wait(4);
  bag.clearAll();
  await bot(me, wait);
  await wait(3);
  equal([done, meat()], [[undefined], [0, 0]].map((v, i) => (i ? v : [null])), "Fleisch inzwischen fort: nichts gekocht, nichts geschenkt");
  raw(10);
  void cookHome(me, stove, steak, 10);
  await wait(4);
  stove.setType("minecraft:air");
  await wait(14);
  equal([playing(me), ...meat()], [false, 10, 0], "Herd abgebaut: Das Fleisch bleibt");
  put(dimension, spot, "kitchen_stove");

  // volle Taschen: Was keinen Platz hat, liegt da
  bag.clearAll();
  for (let i = 0; i < bag.size; i++) bag.setItem(i, new ItemStack("minecraft:cobblestone", 64));
  bag.setItem(5, new ItemStack("minecraft:beef", 64));
  serveHome(me, dimension, spot, steak, 64, 100);
  const dropped = dimension.getEntities({ type: "minecraft:item", location: me.location, maxDistance: 6 }).map(e => e.getComponent("minecraft:item").itemStack).filter(stack => stack.typeId === mc("cooked_beef")).reduce((sum, stack) => sum + stack.amount, 0);
  equal([have(me, mc("beef")), have(me, mc("cooked_beef")) + dropped, dropped], [0, 72, 8], "72 Steaks aus 64, acht davon vor den Füßen");
}, { seconds: 110 });

probe("Einfache Küche: zu zweit und im Tod", async ({ ok, equal, player, dimension, at, wait }) => {
  const steak = homeDish.get("minecraft:cooked_beef"), spot = { x: at.x + 2, y: at.y, z: at.z }, stove = put(dimension, spot, "kitchen_stove");
  const one = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } }), two = await player({ at: { x: at.x + 2.5, y: at.y, z: at.z + 2.5 } });
  give(one.me, mc("beef"), 12);
  give(two.me, mc("beef"), 30);
  void cookHome(one.me, stove, steak, 12);
  void cookHome(two.me, stove, steak, 8);
  await wait(4);
  ok(playing(one.me) && playing(two.me), "zwei kochen am selben Herd");
  await Promise.all([bot(one.me, wait), bot(two.me, wait)]);
  await wait(3);
  equal([have(one.me, mc("beef")), have(two.me, mc("beef"))], [0, 22], "jeder zahlt nur seins");
  ok(have(one.me, mc("cooked_beef")) >= 9 && have(two.me, mc("cooked_beef")) >= 6, `jeder bekommt seins: ${have(one.me, mc("cooked_beef"))}, ${have(two.me, mc("cooked_beef"))}`);
  // stirbt einer beim Kochen, liegt sein Fleisch bei ihm, roh und vollzählig
  const { me } = two;
  me.getComponent("minecraft:inventory").container.clearAll();
  give(me, mc("beef"), 20);
  let done;
  void cookHome(me, stove, steak, 20).then(result => (done = [result ?? null]));
  await wait(4);
  me.kill();
  await wait(10);
  const lies = id => dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 16 }).map(e => e.getComponent("minecraft:item").itemStack).filter(stack => stack.typeId === mc(id)).reduce((sum, stack) => sum + stack.amount, 0);
  equal([done, lies("beef") + (me.isValid ? have(me, mc("beef")) : 0) + have(one.me, mc("beef")), playing(me)], [[null], 20, false], "im Tod kocht nichts, und nichts fehlt");
}, { seconds: 80 });

probe("Einfache Küche: kurze Minispiele", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), block = put(dimension, { x: at.x + 2, y: at.y, z: at.z }, "kitchen_stove");
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  const dishOf = { stir: "minecraft:mushroom_stew", heat: "minecraft:bread", flip: "minecraft:cooked_beef", chop: "kingdomsatwar:sushi_from_cod" };
  for (const [name, game] of Object.entries({ stir, heat, flip, chop })) {
    let score, seen = "", ticks = 0;
    play(me, game({ dish: homeDish.get(dishOf[name]), quick: true }), { at: block.location, block }).then(result => (score = result ?? -1));
    await wait(1);
    seen = session(me).game.picture({ t: 0, now: Date.now() });
    const from = session(me), pace = await bot(me, wait);
    ticks = from.me.t;
    await wait(2);
    ok(score >= 60, `${name} kurz: ${score} Punkte`);
    ok(ticks >= 25 && ticks <= 150, `${name} kurz: ${ticks} Ticks`);
    ok(pace < 9, `${name} kurz: ${pace.toFixed(1)} Nachrichten je Sekunde`);
    ok(seen.includes("Q1_"), `${name}: Das Bild weiß, dass es kurz ist (${seen})`);
    console.warn(`[KAW] KURZ ${name}: ${ticks} Ticks, ${score} Punkte, ${pace.toFixed(1)} Nachrichten je Sekunde`);
  }
}, { seconds: 80 });

// Die Einstellung „Lagerfeuer gart Essen“ (craft/grill.js): von Haus aus aus; an gart es vier Stücke in dreißig Sekunden, und nichts geht dabei verloren
probe("Einfache Küche: Lagerfeuer", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container, spot = { x: at.x + 2, y: at.y, z: at.z }, block = dimension.getBlock(spot), steak = homeDish.get("minecraft:cooked_beef");
  const burns = on => block.setPermutation(BlockPermutation.resolve("minecraft:campfire", { extinguished: !on }));
  const floor = () => dimension.getEntities({ type: "minecraft:item", location: spot, maxDistance: 5 }).map(e => (item => [item.typeId, item.amount])(e.getComponent("minecraft:item").itemStack));
  const count = id => floor().reduce((sum, [name, n]) => sum + (name === mc(id) ? n : 0), 0) + have(me, mc(id));
  const turns = async n => { for (let i = 0; i < n; i++) turnAll(); await wait(2); };
  equal(grills(), false, "von Haus aus gart das Lagerfeuer nichts");
  equal(HOME.filter(d => d.fire).length, 14, "so viele Gerichte gart es, wenn man es lässt");
  me.teleport({ x: at.x - 1.5, y: at.y, z: at.z + 0.5 });
  burns(true);
  setGrills(true);
  bag.clearAll();
  give(me, mc("beef"), 6);
  me.selectedSlotIndex = 0;
  equal([1, 2, 3, 4, 5].map(() => lay(me, block, steak)), [true, true, true, true, false], "vier Plätze");
  equal([have(me, mc("beef")), onFire(block).length], [2, 4], "vier liegen auf dem Feuer");
  await turns(10);
  equal([onFire(block).length, count("cooked_beef")], [4, 0], "nach zehn Sekunden ist noch nichts gar");
  burns(false);
  await turns(40);
  equal([onFire(block).length, count("cooked_beef")], [4, 0], "ist das Feuer aus, wartet es");
  burns(true);
  await turns(21);
  equal([onFire(block).length, count("cooked_beef")], [0, 4], "gar");
  lay(me, block, steak);
  block.setType("minecraft:air");
  await turns(1);
  equal([onFire(block).length, count("beef")], [0, 2], "wer das Lagerfeuer abbaut, bekommt das Rohe wieder");
  // … und einen geangelten Fisch als das, was er war
  const kind = fishOf(3), kinds = () => dimension.getEntities({ type: "minecraft:item", location: spot, maxDistance: 5 }).map(e => speciesOf(e.getComponent("minecraft:item").itemStack)?.id).filter(Boolean);
  burns(true);
  bag.clearAll();
  give(me, fishStack(kind));
  equal([lay(me, block, roast(fishStack(kind))), onFire(block).length], [true, 1], "auch ein geangelter Fisch kommt aufs Feuer");
  block.setType("minecraft:air");
  await turns(1);
  equal([onFire(block).length, ...kinds(), ...[bag.getItem(0)].map(stack => speciesOf(stack)?.id).filter(Boolean)], [0, kind], "der Fisch kommt als dieselbe Art zurück");
  setGrills(false);
  for (const item of dimension.getEntities({ type: "minecraft:item" })) item.remove();
}, { seconds: 60 });

// Wer Essen noch an der Werkbank oder im Ofen machen will (craft/habit.js), erfährt danach, wo es jetzt entsteht – und wer nur sortiert oder einen Heuballen presst, erfährt nichts
probe("Einfache Küche: alte Gewohnheit", async ({ equal, player, dimension, at, wait }) => {
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container, stack = (id, n = 1) => new ItemStack(mc(id), n);
  const meal = grid => meant(Object.entries(grid).map(([id, count]) => ({ stack: stack(id), count })))?.id.slice(10);
  equal([{ wheat: 3 }, { wheat: 2 }, { wheat: 2, cocoa_beans: 1 }, { gold_ingot: 8, apple: 1 }, { gold_ingot: 8 }, { wheat: 3, stick: 1 }, { red_mushroom: 1, brown_mushroom: 1, bowl: 1 },
    { red_mushroom: 1, brown_mushroom: 1, bowl: 1, poppy: 1 }].map(meal), ["bread", undefined, "cookie", "golden_apple", undefined, undefined, "mushroom_stew", "suspicious_stew_from_poppy"], "was jemand meint");
  const bench = dimension.getBlock({ x: at.x + 2, y: at.y, z: at.z }), oven = dimension.getBlock({ x: at.x + 2, y: at.y, z: at.z + 2 });
  bench.setType("minecraft:crafting_table");
  oven.setType("minecraft:furnace");
  /** Stellt sich davor, bewegt den Weizen im Gepäck wie angegeben ([Anzahl, Ticks danach]) und geht wieder. */
  const stand = async (block, ...steps) => {
    bag.clearAll();
    bag.setItem(0, stack("wheat", 10));
    begin(me, block);
    for (const [count, ticks, more] of steps) {
      bag.setItem(0, count ? stack("wheat", count) : undefined);
      if (more) bag.setItem(1, stack(more));
      look(stands(me));
      await wait(ticks);
    }
    return done(stands(me))?.id;
  };
  equal(await stand(bench, [7, 30], [10, 1]), "minecraft:bread", "drei Weizen im Gitter, eine Weile gewartet, geschlossen");
  equal(await stand(bench, [7, 15], [7, 15, "stick"], [10, 1]), "minecraft:bread", "nebenbei flog ihm ein Stock zu");
  equal(await stand(bench, [7, 4], [10, 1]), undefined, "nur sortiert");
  equal(await stand(bench, [1, 30], [1, 1, "hay_block"]), undefined, "daraus wurde ein Heuballen");
  equal(await stand(bench, [9, 30], [10, 1]), undefined, "ein Weizen ist noch kein Brot");
  equal(await stand(oven), undefined, "leerer Ofen");
  oven.getComponent("minecraft:inventory").container.setItem(0, stack("beef", 4));
  equal(await stand(oven), "minecraft:cooked_beef", "rohes Fleisch im Ofen");
  equal(stands(me), undefined, "danach ist es vergessen");
}, { seconds: 40 });

probe("Einfache Küche: jedes Fenster", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container, broken = [];
  const blocks = { stove: "kitchen_stove", oven: "bake_oven", board: "cutting_board" };
  let i = 0;
  for (const [name, type] of Object.entries(blocks)) {
    const block = put(dimension, { x: at.x + 2, y: at.y, z: at.z + 2 * i++ }, type);
    for (const [n, d] of homeAt(name).entries()) {
      try {
        bag.clearAll();
        // (die Hälfte mit allem Nötigen für drei, die andere mit leeren Taschen)
        if (n % 2 === 0) supply(me, d, 3);
        prepare(me, []);
        await showHome(me, block, d, () => undefined, 3);
      } catch (error) {
        broken.push(`${d.id}: ${error}`);
      }
      if (n % 8 === 7) await wait(1);
    }
    bag.clearAll();
    give(me, mc("beef"), 5);
    give(me, mc("wheat"), 30);
    prepare(me, []);
    await showAll(me, block, name, () => undefined);
    await open(me, block);
  }
  equal(broken, [], "jedes Gericht aufgeschlagen");
  ok(PAGES.cook && COOK.count > COOK.shut, "die Plätze des Fensters");
}, { seconds: 60 });
