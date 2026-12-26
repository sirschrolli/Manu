// Regeln der Welt: Härte, Tod und Wiederkehr, Todeszähler, Pfeile, Tränke, Art der Welt – dazu Kristalle und Streicheln.
import { Difficulty, ItemStack, world } from "@minecraft/server";
import { openAdmin } from "../core/admin.js";
import { ask, emit, on } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { maxMana } from "../core/mana.js";
import { windowOpen } from "../core/menu.js";
import { stat } from "../core/stats.js";
import { CRYSTAL } from "../data/hero.js";
import { setCrystals } from "../hero/crystals.js";
import { openHero } from "../hero/menu_window.js";
import { pat } from "../hero/pat.js";
import { grown, rests } from "../hero/rules/breeding.js";
import { enforce, weakened } from "../hero/rules/hardness.js";
import { begin, forgetMode } from "../hero/rules/modes.js";
import { hero } from "../hero/state.js";
import { ask as askStart, resetStart, skipStart, startState, waits } from "../story/start.js";
import { bag, dummy, fill, life, teach, watch } from "./lib/hero.js";
import { answers, probe } from "./lib/probe.js";

probe("Held: Regeln", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const meter = watch(), home = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  // Schwierigkeit und Koordinaten lassen sich nicht umstellen, der Schlaf schon
  world.setDifficulty(Difficulty.Easy);
  world.gameRules.showCoordinates = true;
  world.gameRules.playersSleepingPercentage = 30;
  enforce();
  equal([world.getDifficulty(), world.gameRules.showCoordinates, world.gameRules.playersSleepingPercentage], ["Hard", false, 30], "schwer, ohne Koordinaten; der Schlaf bleibt, wie man ihn stellt");
  world.gameRules.playersSleepingPercentage = 50;
  equal(stat(me, "natural_heal"), -0.5, "natürliche Heilung halbiert");
  // Stürze
  me.applyDamage(4, { cause: "fall" });
  await wait(2);
  equal(meter.of(me), [6], "Stürze tun anderthalbmal so weh");
  fill(me);
  // Tränke: getrunken (in held_handwerk) und geworfen
  bag(me).clearAll();
  me.runCommand("give @s splash_potion 1 14");
  me.selectedSlotIndex = 0;
  await wait(3);
  for (let i = 0; i < bag(me).size; i++) if (bag(me).getItem(i)?.typeId === "minecraft:splash_potion") bag(me).swapItems(0, i, bag(me));
  await act("lookAt", { x: me.location.x, y: at.y - 1, z: me.location.z + 0.3 });
  await act("use", 0);
  await wait(15);
  const speed = me.getEffect("speed")?.duration ?? 0;
  ok(speed > 900 && speed <= 1800, `Wurftrank: ${speed} Ticks statt 3600`);
  me.removeEffect("speed");
  // Pfeile: Jeder zweite zersplittert
  for (let i = 0; i < 40; i++) {
    const arrow = dimension.spawnEntity("minecraft:arrow", { x: at.x - 8 + (i % 8) * 1.2, y: at.y + 1.5, z: at.z - 9 + Math.floor(i / 8) });
    const flight = arrow.getComponent("minecraft:projectile");
    flight.owner = me;
    flight.shoot({ x: 0, y: -1.2, z: 0 });
  }
  await wait(30);
  const arrows = dimension.getEntities({ type: "minecraft:arrow", location: at, maxDistance: 24 });
  ok(arrows.length >= 10 && arrows.length <= 30, `jeder zweite Pfeil zersplittert: ${arrows.length} von 40 übrig`);
  arrows.forEach(e => e.remove());
  // Tod: Zähler, Meldung, Schwäche, volle Herzen
  const died = [];
  on("player_died", ({ player: who, count }) => who.id === me.id && died.push(count));
  setCrystals(me, "heart", 21);
  await wait(3);
  equal(me.getComponent("minecraft:health").effectiveMax, 40, "einundzwanzig Herzkristalle");
  me.kill();
  await wait(5);
  equal([died, hero(me).deaths], [[1], 1], "der erste Tod");
  await act("respawn");
  await wait(20);
  ok(weakened(me) && stat(me, "attack") === -4, "nach der Wiederkehr geschwächt");
  equal([life(me), me.getComponent("minecraft:health").effectiveMax], [40, 40], "mit allen Herzen, und mit vollen");
  equal(me.getEffects().filter(e => /weakness/.test(e.typeId)).length, 0, "ohne sichtbare Wirkung");
  equal(world.scoreboard.getObjective("kaw_deaths")?.getScore(me), 1, "Anzeigetafel für die Spielerliste");
  me.teleport(home);
  const cow = dummy(dimension, "minecraft:cow", { x: at.x + 2, y: at.y, z: at.z + 0.5 });
  const blow = async () => {
    fill(cow);
    cow.teleport({ x: at.x + 2, y: at.y, z: at.z + 0.5 });
    await wait(12);
    meter.clear();
    cow.applyDamage(7, { cause: "entityAttack", damagingEntity: me });
    await wait(2);
    return meter.of(cow)[0];
  };
  equal(await blow(), 3, "ein Hieb mit sieben trifft wie drei");
  hero(me).weak = gameTime() - 1;
  await wait(45);
  equal([weakened(me), await blow()], [false, 7], "nach zwei Minuten ist es vorbei");
  cow.remove();
  answers(me, ["kaw.hero.deaths"]);
  await openHero(me);
  setCrystals(me, "heart", 0);
  meter.stop();
}, { seconds: 60 });

probe("Held: Art der Welt", async ({ ok, equal, player, wait }) => {
  const { me, act } = await player();
  const told = [];
  on("world_ready", facts => told.push(facts.mode));
  equal(ask("world_mode"), { mode: "standard", hardcore: false, vampire: false }, "Standard");
  // Ein Spielleiter stellt sie im Fenster um: erst doch nicht, dann Vampir
  me.setGameMode("Creative");
  answers(me, ["kaw.admin.mode", "kaw.mode.hardcore", false, "kaw.mode.vampire", true]);
  await openAdmin(me);
  equal([told, ask("world_mode").vampire, ask("vampire_mode")], [["vampire"], true, true], "Vampir gewählt, die Ereignisse wissen es");
  emit("world_mode", { mode: "hardcore" });
  equal([told, ask("vampire_mode") ?? false], [["vampire", "hardcore"], false], "Hardcore");
  // nur ein Leben
  me.setGameMode("Survival");
  await wait(2);
  me.kill();
  await wait(5);
  await act("respawn");
  await wait(10);
  equal(me.getGameMode(), "Spectator", "Hardcore: Er sieht nur noch zu");
  emit("world_mode", { mode: "standard" });
  ok(ask("world_mode").mode === "standard", "wieder Standard");
  // Wer als Erster in eine neue Welt kommt, wird gefragt – vor allem anderen; wer immer nur zumacht, bekommt eine gewöhnliche Welt
  forgetMode();
  equal(ask("world_mode"), undefined, "noch nicht gewählt");
  answers(me, ["kaw.mode.vampire", false, "kaw.mode.hardcore", true]);
  const first = begin(me);
  ok(windowOpen(me), "die anderen Fenster warten");
  await first;
  equal([ask("world_mode").mode, windowOpen(me)], ["hardcore", false], "beim zweiten Mal ja gesagt");
  // … und erst danach kommt „allein oder gemeinsam?“, auch wenn beide im selben Augenblick anfangen und er sich Zeit lässt
  forgetMode();
  resetStart();
  skipStart(false);
  answers(me, []);
  askStart(me);
  await wait(4);
  await begin(me);
  equal(ask("world_mode")?.mode, "standard", "viermal zugemacht: Standard");
  await wait(12);
  equal([waits(me), startState().stage, startState().question], [true, 1, me.id], "danach steht die Frage nach den Mitspielern");
  skipStart();
  resetStart();
  await act("leave");
  await wait(5);
}, { seconds: 40 });

probe("Held: Kristalle und Streicheln", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  bag(me).clearAll();
  me.selectedSlotIndex = 0;
  const before = maxMana(me);
  bag(me).setItem(0, new ItemStack("kingdomsatwar:mana_crystal", 2));
  await act("use", 0);
  await wait(4);
  equal([hero(me).crystals.mana, maxMana(me) - before, bag(me).getItem(0)?.amount], [1, 10, 1], "Manakristall: zehn Mana mehr, einer verbraucht");
  setCrystals(me, "mana", CRYSTAL.MAX);
  await act("use", 0);
  await wait(4);
  equal([hero(me).crystals.mana, bag(me).getItem(0)?.amount], [50, 1], "mehr als fünfzig gehen nicht, der Kristall bleibt");
  bag(me).setItem(0, new ItemStack("kingdomsatwar:heart_crystal"));
  await act("use", 0);
  await wait(6);
  equal([hero(me).crystals.heart, stat(me, "health"), bag(me).getItem(0)?.typeId], [1, 1, undefined], "Herzkristall: ein halbes Herz");
  equal(ask("meter", { player: me, id: "hearts" }), 1, "zählt für die Fortschritte");
  // Streicheln: geduckt, mit leerer Hand
  const wolf = dimension.spawnEntity("minecraft:wolf", { x: at.x + 2, y: at.y, z: at.z + 0.5 });
  wolf.setDynamicProperty("kaw:owner", me.id);
  wolf.addEffect("slowness", 2000, { amplifier: 20, showParticles: false });
  await wait(2);
  wolf.getComponent("minecraft:health").setCurrentValue(4);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  const strike = () => wolf.applyDamage(1, { cause: "entityAttack", damagingEntity: me });
  await act("sneak", true);
  await wait(2);
  strike();
  await wait(3);
  equal(life(wolf), 3, "ohne den Knoten ist es ein Schlag");
  wolf.getComponent("minecraft:health").setCurrentValue(4);
  teach(me, { pat: 1 });
  await wait(12);
  strike();
  await wait(3);
  equal(life(wolf), 5, "gelernt: Er streichelt, und sein Wolf bekommt ein halbes Herz");
  strike();
  await wait(12);
  equal(life(wolf), 5, "… aber höchstens alle drei Sekunden");
  await act("sneak", false);
  await wait(2);
  strike();
  await wait(2);
  equal(life(wolf), 4, "aufrecht ist es wieder ein Schlag");
  ok(!pat(me, me), "sich selbst streichelt niemand");
  wolf.remove();
  setCrystals(me, "mana", 0);
  setCrystals(me, "heart", 0);
}, { seconds: 40 });

probe("Held: Zucht", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  // Zwei Hasen, zwei Möhren: Bald ist ein Junges da, und die Eltern wollen zehn Minuten lang nicht mehr
  const hares = [1.5, 2.5].map(z => dimension.spawnEntity("minecraft:rabbit", { x: at.x + 0.5, y: at.y, z: at.z + z }));
  await wait(2);
  for (const hare of hares) if (hare.hasComponent("minecraft:is_baby")) hare.triggerEvent("grow_up");
  await wait(3);
  bag(me).setItem(0, new ItemStack("minecraft:carrot", 8));
  me.selectedSlotIndex = 0;
  const child = () => dimension.getEntities({ type: "minecraft:rabbit", location: at, maxDistance: 24 }).find(e => e.hasComponent("minecraft:is_baby") && !hares.some(hare => hare.id === e.id));
  for (let i = 0; i < 12 && !child(); i++) {
    if (i % 6 === 0) for (const hare of hares) {
      me.teleport({ x: hare.location.x, y: at.y, z: hare.location.z - 1 }, { facingLocation: hare.location });
      await act("interactEntity", hare.id);
    }
    await wait(20);
  }
  const young = child(), carrot = new ItemStack("minecraft:carrot");
  equal([!!young, young?.getDynamicProperty("kaw:childhood"), hares.map(hare => rests(hare, carrot)), rests(hares[0], new ItemStack("minecraft:bone"))], [true, 0, [true, true], false], "Ein Junges, und die Eltern ruhen");
  hares[0].applyDamage(1);
  await wait(3);
  ok(!rests(hares[0], carrot), "verletzt darf man es füttern");
  // kurz bevor es erwachsen wäre, beginnt seine Kindheit von vorn – einmal
  const heard = [], listen = world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => entity.id === young?.id && heard.push(eventId), { entityTypes: ["minecraft:rabbit"] });
  grown(23000);
  equal([young?.getDynamicProperty("kaw:childhood"), heard.length], [23000, 0], "fast erwachsen");
  grown(600);
  await wait(2);
  equal([young?.getDynamicProperty("kaw:childhood"), heard, young?.hasComponent("minecraft:is_baby")], [undefined, ["minecraft:entity_born"], true], "noch einmal von vorn");
  world.afterEvents.dataDrivenEntityTrigger.unsubscribe(listen);
  for (const hare of dimension.getEntities({ type: "minecraft:rabbit", location: at, maxDistance: 32 })) hare.remove();
  bag(me).clearAll();
}, { seconds: 40 });
