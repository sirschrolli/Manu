// Gegenprobe zur einfachen Küche mit den Augen eines Anglers: Das ganze Gepäck ist voll Fisch, jeder anders, und er geht an den Herd. Wie lange steht der Server dabei still?
// Und: zweimal schnell auf „Kochen“ gedrückt, Zutaten in der zweiten Hand, zwei am selben Herd zur selben Zeit.
import { HOME } from "../data/recipes_home.js";
import { countOf, give, stock } from "../craft/bag.js";
import { cookHome, homeDish, homeRows, most, planHome, serveHome, showAll, showHome } from "../craft/home.js";
import { open } from "../craft/kitchen.js";
import { hands, playing, quit } from "../craft/play.js";
import { species, speciesOf } from "../fishing/kinds.js";
import { fishStack } from "../fishing/stack.js";
import { answers, probe } from "./lib/probe.js";

const mc = name => `minecraft:${name}`, have = (me, id) => countOf(me, stack => stack.typeId === id);
const put = (dimension, at, name) => {
  const block = dimension.getBlock(at);
  block.setType(`kingdomsatwar:${name}`);
  return block;
};
/** Wie lange dauert das (Millisekunden, das Mittel aus `n` Malen)? */
const cost = (run, n = 5) => {
  const start = Date.now();
  for (let i = 0; i < n; i++) run();
  return (Date.now() - start) / n;
};

probe("Prüfer: Angler am Herd", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container, fillet = homeDish.get("kingdomsatwar:fish_fillet_cooked");
  const stove = put(dimension, { x: at.x + 2, y: at.y, z: at.z }, "kitchen_stove"), far = Array.from({ length: 8000 }, (_, i) => i);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  const kinds = [];
  for (const i of far) {
    const fish = species(i);
    if (fish.item.startsWith("kingdomsatwar:") && i % 97 === 0 && kinds.length < 36) kinds.push(fish);
  }
  bag.clearAll();
  const empty = [cost(() => most(me, fillet)), cost(() => homeRows(me, stove, () => undefined))];
  kinds.forEach((fish, i) => bag.setItem(i, fishStack(fish.id, 2)));
  equal([stock(me).length, most(me, fillet)], [36, 64], "36 verschiedene Fische, je zwei");
  const one = cost(() => planHome(me, fillet, 1)), all = cost(() => planHome(me, fillet, 64)), search = cost(() => most(me, fillet)), rows = cost(() => homeRows(me, stove, () => undefined));
  console.warn(`[KAW] MESSUNG Herd: leeres Gepäck ${empty.map(n => n.toFixed(1)).join(" / ")} ms (Filet, alle Zeilen); 36 Fische: eine Ladung ${one.toFixed(1)}, 64 Ladungen ${all.toFixed(1)}, Suche ${search.toFixed(1)}, alle Zeilen des Herds ${rows.toFixed(1)} ms`);
  ok(rows < 40, `der Herd geht auf, ohne dass der Server stockt: ${rows.toFixed(1)} ms`);
  // (bis zur Behebung waren es 600 Millisekunden, und das Fenster des Gerichts und die Liste aller Gerichte rechneten jedes Mal neu)
  const shown = [() => open(me, stove), () => showAll(me, stove, "stove", () => undefined), () => showHome(me, stove, fillet, () => undefined)].map(show => cost(() => (answers(me, []), void show()), 3));
  console.warn(`[KAW] MESSUNG Herd: mit 36 Fischen im Gepäck: der Herd ${shown[0].toFixed(1)}, alle Gerichte ${shown[1].toFixed(1)}, das Filet ${shown[2].toFixed(1)} ms`);
  ok(shown.every(ms => ms < 60), `kein Fenster lässt den Server stocken: ${shown.map(ms => ms.toFixed(1))}`);
  // die gewöhnlichsten gehen zuerst
  const taken = planHome(me, fillet, 20).map(take => speciesOf(take.stack).rarity), left = stock(me).map(({ stack }) => speciesOf(stack).rarity).sort((a, b) => a - b);
  equal(taken, left.slice(0, taken.length), "die gewöhnlichsten zuerst");
  const before = countOf(me, stack => !!speciesOf(stack));
  serveHome(me, dimension, at, fillet, 20, 60);
  equal([before - countOf(me, stack => !!speciesOf(stack)), have(me, fillet.item)], [20, 20], "zwanzig Fische fort, zwanzig Filets da");
  // ein gemischtes Gepäck, wie nach einer Reise
  bag.clearAll();
  for (const [i, id] of ["beef", "porkchop", "chicken", "wheat", "sugar", "egg", "apple", "bowl", "brown_mushroom", "red_mushroom", "potato", "carrot", "beetroot", "cod", "salmon", "milk_bucket", "cocoa_beans", "pumpkin", "gold_ingot", "gold_nugget", "kelp",
    "mutton", "rabbit", "poppy", "dandelion", "stick", "bread", "cooked_beef", "baked_potato", "honey_bottle", "glass_bottle", "sweet_berries", "iron_ore", "cobblestone", "torch", "dirt"].entries()) {
    bag.setItem(i, undefined);
    give(me, mc(id), id === "milk_bucket" ? 1 : 32);
  }
  const mixed = cost(() => homeRows(me, stove, () => undefined));
  console.warn(`[KAW] MESSUNG Herd: gemischtes Gepäck ${mixed.toFixed(1)} ms, ${HOME.length} Gerichte einmal durchgerechnet ${cost(() => HOME.forEach(d => most(me, d))).toFixed(1)} ms`);
  ok(mixed < 60, `mit gemischtem Gepäck: ${mixed.toFixed(1)} ms`);
  await wait(1);
}, { seconds: 60 });

probe("Prüfer: zweimal gedrückt", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), { me: friend } = await player({ name: "Freund" });
  const bag = me.getComponent("minecraft:inventory").container, steak = homeDish.get("minecraft:cooked_beef"), spot = { x: at.x + 2, y: at.y, z: at.z }, stove = put(dimension, spot, "kitchen_stove");
  for (const p of [me, friend]) p.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  bag.clearAll();
  friend.getComponent("minecraft:inventory").container.clearAll();
  // ein Teil liegt in der zweiten Hand
  give(me, mc("beef"), 10);
  give(friend, mc("beef"), 5);
  const results = [];
  const first = cookHome(me, stove, steak, 8).then(done => results.push(["erster", done?.count]));
  await wait(3);
  const second = cookHome(me, stove, steak, 8).then(done => results.push(["zweiter", done?.count]));
  const third = cookHome(friend, stove, steak, 5).then(done => results.push(["Freund", done?.count]));
  ok(playing(me) && playing(friend), "beide spielen");
  for (let i = 0; i < 260 && results.length < 3; i++) {
    for (const p of [me, friend]) if (playing(p)) hands(p, { tap: i % 11 === 0 });
    await wait(1);
  }
  for (const p of [me, friend]) quit(p);
  await Promise.all([first, second, third]);
  const count = p => [have(p, mc("beef")), have(p, mc("cooked_beef"))];
  const [raw, done] = count(me), [rawF, doneF] = count(friend);
  console.warn(`[KAW] MESSUNG Herd: ${JSON.stringify(results)}, ich ${raw} roh ${done} gar, der Freund ${rawF} roh ${doneF} gar`);
  equal(results.find(([who]) => who === "erster")[1] ?? "nichts", "nichts", "der erste Druck ist abgelöst und kostet nichts");
  ok(raw === 2 && done >= 6 && done <= 9 || raw === 10 && done === 0, `einmal gekocht oder gar nicht: ${raw} roh, ${done} gar`);
  ok(rawF === 0 && doneF >= 4 && doneF <= 5 || rawF === 5 && doneF === 0, `der Freund: ${rawF} roh, ${doneF} gar`);
}, { seconds: 60 });
