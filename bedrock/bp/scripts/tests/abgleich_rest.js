// Abgleich mit Java, der Rest: Kleidung aus der Werkbank und dem Kessel, die Glocke am Draht, der Käfig des Steinhüters.
import { BlockPermutation, Dimension, ItemStack, system, world } from "@minecraft/server";
import { allBosses, summonBoss } from "../boss/core/index.js";
import { emit } from "../core/bus.js";
import { rgb } from "../craft/dyes.js";
import { dyed, moved, settle, soaked } from "../craft/tailor.js";
import { GHOST, ROLES, wired } from "../events/ghosts.js";
import { clock, rewind } from "./lib/ereignisse.js";
import { stage, steel } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

/** Schreibt mit, was in der Welt erklingt: [Klang, Stimmlage]. `count` zählt einen Laut in einer Stimmlage; `stop()` lässt alles, wie es war. */
function listen() {
  const heard = [], before = Object.getOwnPropertyDescriptor(Dimension.prototype, "playSound");
  Object.defineProperty(Dimension.prototype, "playSound", { ...before, value(id, at, options) {
    heard.push([id, options?.pitch ?? 1]);
    return before.value.call(this, id, at, options);
  } });
  return { heard, count: (name, pitch) => heard.filter(([id, p]) => id.endsWith(name) && Math.abs(p - pitch) < 0.005).length, stop: () => Object.defineProperty(Dimension.prototype, "playSound", before) };
}

probe("Abgleich: Käfig des Steinhüters", async ({ ok, equal, player, dimension, wait }) => {
  const { at, clean } = await stage(dimension, { x: 900, y: 200, z: 900, size: 30 });
  const { me } = await player({ at: { x: at.x + 7, y: 200, z: at.z } }), body = steel(me), ear = listen();
  body.heal();
  try {
    const keeper = summonBoss("kingdomsatwar:stone_keeper", dimension, at, { home: at, awaken: true });
    for (let i = 0; i < 60 && !keeper.fighting; i++) body.heal(), await wait(5);
    keeper.idle = 1e6;
    keeper.fury?.hold(1e6);
    ear.heard.length = 0;
    ok(keeper.force("cage", me), "der Käfig lässt sich nicht auslösen");
    for (let i = 0; i < 20; i++) body.heal(), await wait(1);
    equal(ear.count("stone_keeper.smash", 1.3), 1, "ein dumpfer Schlag, wenn die Kristalle hervorbrechen");
  } finally {
    ear.stop();
    for (const one of allBosses()) if (one.valid) one.leave();
    await system.waitTicks(10);
    clean();
  }
}, { seconds: 60 });

probe("Abgleich: Kleidung färben", async ({ ok, equal, player, wait }) => {
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container, lore = stack => JSON.stringify(stack?.getRawLore() ?? []);
  const shown = stack => {
    const { red, green, blue } = stack?.getComponent("minecraft:dyeable")?.color ?? {};
    return [red, green, blue].map(n => Math.round((n ?? -1) * 100));
  }, tone = color => Object.values(rgb(color)).map(n => Math.round(n * 100));
  const mine = name => {
    const stack = new ItemStack("kingdomsatwar:cloak");
    stack.nameTag = name;
    return stack;
  }, red = () => new ItemStack("kingdomsatwar:cloak_red"), seen = slot => [bag.getItem(slot)?.typeId, bag.getItem(slot)?.nameTag, shown(bag.getItem(slot))];
  // Aus der Werkbank kommt das Zwischenstück; im Gepäck wird daraus das gefärbte Stück mit allem, was das hineingelegte an sich hatte.
  // Hier lagen zwei Umhänge darin, und Berts kam zurück: Gefärbt ist Annas
  moved(me, mine("Annas Umhang"), undefined);
  moved(me, mine("Berts Umhang"), undefined);
  moved(me, undefined, mine("Berts Umhang"));
  dyed(me, red());
  await wait(3);
  bag.setItem(3, red());
  settle(me);
  equal(seen(3), ["kingdomsatwar:cloak", "Annas Umhang", tone("red")], "roter Umhang");
  const cloak = bag.getItem(3);
  ok(lore(cloak).includes("kaw.color.red"), `Zeile: ${lore(cloak)}`);
  // Aus dem Rezeptbuch geht alles in einem Zug, und das Ergebnis kann vor der Zutat gemeldet werden
  bag.setItem(4, red());
  dyed(me, red());
  moved(me, mine("Claras Umhang"), undefined);
  await wait(3);
  equal(seen(4), ["kingdomsatwar:cloak", "Claras Umhang", tone("red")], "in einem Zug gefärbt");
  // Ein gefundenes Zwischenstück hat nichts an sich, auch wenn eben noch jemand färbte
  bag.setItem(5, red());
  settle(me);
  equal(seen(5), ["kingdomsatwar:cloak", undefined, tone("red")], "ein gefundenes Zwischenstück");
  for (const base of ["hood", "tabard"]) {
    bag.setItem(6, new ItemStack(`kingdomsatwar:${base}_light_blue`));
    settle(me);
    equal([bag.getItem(6)?.typeId, shown(bag.getItem(6))], [`kingdomsatwar:${base}`, tone("light_blue")], base);
  }
  // Im Kessel färbt das Spiel: Die Zeile zieht nach, und nach dem Auswaschen ist sie fort
  cloak.getComponent("minecraft:dyeable").color = rgb("green");
  const green = soaked(cloak);
  ok(green && lore(green).includes("kaw.color.green") && !lore(green).includes("kaw.color.red"), `Kessel: ${lore(green ?? cloak)}`);
  equal(green && soaked(green), undefined, "nichts mehr zu ändern");
  // Und ganz ohne Zutun: Kommt es ins Gepäck, meldet es das Spiel
  bag.clearAll();
  me.runCommand("give @s kingdomsatwar:hood_black");
  await wait(4);
  const [given] = Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).filter(stack => stack?.typeId.startsWith("kingdomsatwar:hood"));
  equal([given?.typeId, shown(given)], ["kingdomsatwar:hood", tone("black")], "aus einem Zwischenstück, das ins Gepäck kommt");
}, { seconds: 30 });

probe("Abgleich: Glocke am Draht", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), before = world.getAbsoluteTime(), ear = listen();
  // (so weit weg, dass keiner von selbst zu erzählen beginnt)
  const spots = ROLES.map((_, i) => ({ id: GHOST, x: at.x - 10 + Math.cos(i * 1.257) * 2.5, y: at.y, z: at.z + Math.sin(i * 1.257) * 2.5 }));
  const ghosts = spots.map(({ id, ...spot }) => {
    const entity = dimension.spawnEntity(id, spot);
    emit("person_placed", { entity, place: { kind: "ghost_village", people: () => spots }, occasion: "bewohner", details: {} });
    return entity;
  });
  // Hebel, fünf Blöcke Draht, Glocke. Dass der Pfarrer um Geduld bittet (niemand kennt hier alle Geschichten), verrät seine Stimmlage: So tief spricht sonst keiner
  const LEVER = 1, BELL = 7, p = dx => ({ x: Math.floor(at.x) + dx, y: at.y, z: Math.floor(at.z) - 3 }), block = dx => dimension.getBlock(p(dx));
  const bit = () => block(BELL)?.permutation.getState("toggle_bit"), pleas = () => ear.count("village_ghost.ambient", 0.9);
  try {
    await clock(18000, wait);
    block(LEVER).setPermutation(BlockPermutation.resolve("minecraft:lever", { lever_direction: "up_east_west" }));
    for (let dx = LEVER + 1; dx < BELL; dx++) block(dx).setType("minecraft:redstone_wire");
    block(BELL).setType("minecraft:bell");
    await wait(20);
    const bits = [bit()], heard = [];
    for (let i = 0; i < 5; i++) {
      ear.heard.length = 0;
      await act("interactBlock", p(LEVER), "Up");
      await wait(15 + i % 2);
      bits.push(bit());
      heard.push(pleas());
    }
    equal(heard, [1, 0, 1, 0, 1], `so oft hören sie die Glocke, wenn der Hebel an, aus, an, aus, an ist (gekippt: ${bits})`);
    // Der Strom ist an: Ein anderer Hebel in der Nähe läutet sie nicht noch einmal
    ear.heard.length = 0;
    const start = Date.now();
    wired({ block: block(LEVER), dimension });
    const ms = Date.now() - start;
    await wait(26);
    equal(pleas(), 0, "eine Glocke, die niemand läutet");
    ok(ms <= 10, `der Blick auf die Glocken ringsum dauert ${ms} ms`);
    console.warn(`[KAW] MESSUNG Glocke: gekippt ${bits}, gehört ${heard}, Suche ${ms} ms`);
  } finally {
    ear.stop();
    for (let dx = LEVER; dx <= BELL; dx++) block(dx)?.setType("minecraft:air");
    for (const ghost of ghosts) if (ghost.isValid) ghost.remove();
    await rewind(before, wait);
    if (me.isValid) me.runCommand("clear @s");
  }
}, { seconds: 40 });
