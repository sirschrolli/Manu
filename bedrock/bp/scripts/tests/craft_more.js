// Was im Handwerk von allein geschieht oder nebenbei: Stille an der Falle, das Lager des Wanderers in der Nacht, Zaubertisch, Pfeilhagel, Weisheit
// (Ansuz), Festmahl, Fischbeutel und Fischbuch als Fenster, der Fischer eröffnet den Wettbewerb.
import { EnchantmentType, ItemStack, world } from "@minecraft/server";
import { look } from "../core/body.js";
import { emit } from "../core/bus.js";
import { apply, clear } from "../core/effects.js";
import { all } from "../core/kinds.js";
import { countOf, give } from "../craft/bag.js";
import { night, packUp } from "../craft/campfire.js";
import { enchant } from "../craft/enchant.js";
import { inscribe } from "../craft/runes.js";
import { quiet } from "../craft/traps.js";
import { addXp, xpOfBoss } from "../craft/wisdom.js";
import { bagOf, BAG, deposit } from "../fishing/bag.js";
import { contests, force } from "../fishing/contest.js";
import { record } from "../fishing/log.js";
import { answers, probe } from "./lib/probe.js";

probe("Handwerk: nebenbei", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container, FREE = 7;
  const tap = async (block, slot) => {
    me.selectedSlotIndex = slot;
    await act("lookAt", block.center());
    await act("interactBlock", block.location, "Up");
    await wait(4);
  };

  // Stille an der Schlinge: weit weg vom Spieler, freier Himmel, keine Fackel
  me.teleport({ x: at.x + 13.5, y: at.y, z: at.z + 13.5 });
  const snare = dimension.getBlock({ x: at.x - 13, y: at.y, z: at.z - 13 });
  snare.below().setType("minecraft:grass_block");
  snare.setType("kingdomsatwar:snare");
  await wait(5);
  ok(quiet(snare), `still genug (Licht ${snare.getLightLevel()}, Himmel ${snare.getSkyLightLevel()})`);
  snare.north().setType("minecraft:lantern");
  await wait(5);
  ok(!quiet(snare), "eine Laterne vertreibt alles");
  snare.north().setType("minecraft:air");
  snare.setType("minecraft:air");

  // Festmahl
  const feast = dimension.getBlock({ x: at.x + 12, y: at.y, z: at.z + 14 });
  feast.setType("kingdomsatwar:feast");
  const hunger = me.getComponent("minecraft:player.hunger");
  hunger.setCurrentValue(6);
  await tap(feast, FREE);
  equal([hunger.currentValue, feast.permutation.getState("kaw:servings_eaten")], [12, 1], "ein Teller vom Festmahl");
  feast.setType("minecraft:air");

  // Zaubertisch: doppelt so viel Lapislazuli
  const table = dimension.getBlock({ x: at.x + 12, y: at.y, z: at.z + 14 });
  table.setType("minecraft:enchanting_table");
  give(me, "minecraft:lapis_lazuli", 8);
  me.addLevels(30);
  bag.setItem(6, new ItemStack("minecraft:stick"));
  await act("useOnBlock", 6, table.location, "Up");                    // nur mit etwas in der Hand meldet das Spiel den simulierten Spieler
  await wait(3);
  me.addLevels(-3);                                                    // so viel nimmt das Spiel für die dritte Zeile
  const sword = new ItemStack("minecraft:iron_sword");
  sword.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType("sharpness"), level: 3 });
  bag.setItem(5, sword);
  await wait(5);
  const seen = bag.getItem(5);
  equal([seen.getDynamicProperty("kaw:seen"), countOf(me, s => s.typeId === "minecraft:lapis_lazuli")], [true, 5], "der zweite Teil Lapislazuli geht aus dem Inventar");
  table.setType("minecraft:air");
  bag.clearAll();

  // Pfeilhagel: drei Pfeile auf einen Schuss, nicht mehr
  bag.setItem(0, enchant(new ItemStack("minecraft:bow"), "volley", 1));
  bag.setItem(1, new ItemStack("minecraft:arrow", 16));
  me.selectedSlotIndex = 0;
  await act("lookAt", { x: at.x - 10, y: at.y + 14, z: at.z - 10 });
  await act("use", 0);
  await wait(26);
  await act("stopUse");
  await wait(3);
  const arrows = dimension.getEntities({ type: "minecraft:arrow" }).length;
  equal([arrows, bag.getItem(1)?.amount], [3, 15], "drei Pfeile, einer verbraucht");
  await wait(20);
  dimension.getEntities({ type: "minecraft:arrow" }).forEach(e => e.remove());

  // Ansuz: anderthalbmal so viel Erfahrung. Ein Creeper gibt immer genau fünf – Zombies mehr, wenn sie Rüstung tragen oder Kinder sind
  const collect = async () => {
    for (let i = 0; i < 40 && dimension.getEntities({ type: "minecraft:xp_orb" }).length; i++) {
      for (const orb of dimension.getEntities({ type: "minecraft:xp_orb" })) orb.teleport(me.location);
      await wait(4);
    }
  };
  const wisdom = async stack => {
    bag.setItem(0, stack);
    const foe = dimension.spawnEntity("minecraft:creeper", { x: at.x + 13.5, y: at.y, z: at.z + 12.3 }), before = me.getTotalXp();
    foe.addEffect("slowness", 200, { amplifier: 10 });
    await wait(6);
    foe.applyDamage(100, { cause: "entityAttack", damagingEntity: me });
    await wait(30);                                                    // die Kugeln kommen erst, wenn der Körper verschwindet
    await collect();
    return me.getTotalXp() - before;
  };
  await wisdom(new ItemStack("minecraft:iron_sword"));                  // der erste Sieg kann eine Belohnung bringen: Er zählt nicht
  equal([await wisdom(new ItemStack("minecraft:iron_sword")), await wisdom(inscribe(new ItemStack("minecraft:iron_sword"), "ansuz"))], [5, 8], "Erfahrung ohne und mit Ansuz");
  const before = me.getTotalXp();
  addXp(me, xpOfBoss("kingdomsatwar:asteria"), dimension, me.location);
  await collect();
  equal(me.getTotalXp() - before, 250, "Ansuz bei einem Boss: die Hälfte von 500 dazu");
  // Mehrere Zuschläge rechnen aufeinander, nicht nebeneinander: 20 × 1,5 = 30, × 1,25 = 38 (aufgerundet)
  const orbs = [], floor = { spawnXp: (_, amount) => orbs.push(amount) };
  addXp(me, 20, floor, me.location);
  apply(me, "well_rested", 400);
  addXp(me, 20, floor, me.location);
  clear(me, "well_rested");
  equal(orbs, [10, 18], "zu zwanzig dazu: mit Ansuz, mit Ansuz und ausgeruht");
  bag.clearAll();

  // Beutel und Buch als Fenster
  bag.setItem(0, new ItemStack(BAG));
  deposit(me, "pike", 3);
  record(me, "pike", 80);
  answers(me, ["fish.kingdomsatwar.pike", "kaw.bag.one", "kaw.bag.stack"]);
  me.selectedSlotIndex = 0;
  await act("use", 0);
  await wait(5);
  equal([bagOf(me).total, countOf(me, s => /pike$/.test(s.typeId))], [0, 3], "Hechte aus dem Beutel genommen, erst einen, dann den Rest");
  answers(me, ["kaw.bag.stow"]);
  await act("stopUse");
  await wait(6);
  await act("use", 0);
  await wait(5);
  equal([bagOf(me).total, countOf(me, s => /pike$/.test(s.typeId))], [3, 0], "und wieder hineingelegt");
  answers(me, ["fish_bag.book", "chapter.rivers", "book.everywhere", "fish.kingdomsatwar.pike"]);
  await act("stopUse");
  await wait(6);
  await act("use", 0);
  await wait(5);
  bag.clearAll();

  // Der Fischer eröffnet den Wettbewerb, ein Fang am Wasser zählt
  force(true);
  world.setTimeOfDay(2000);
  const fisher = dimension.spawnEntity("kingdomsatwar:villager", { x: at.x + 9.5, y: at.y, z: at.z + 9.5 });
  look(fisher, "fisher/1");
  for (let i = 0; i < 24 && !contests().length; i++) await wait(5);
  equal(contests().length, 1, "Wettbewerb im Dorf");
  emit("fish_caught", { player: me, id: "pike", rarity: 1, length: 110, at: me.location, dimension });
  ok(contests()[0]?.anglers[me.name]?.[1] === 110, "der Fang zählt");
  contests().length = 0;
  force(false);
  fisher.remove();

  // In etwa jeder dritten Nacht: ein Lager in der Ferne
  dimension.runCommand("fill -16 119 -16 16 119 16 grass_block");
  let day = world.getDay() + 1;
  while (!night(me.id, day)) day++;
  world.setAbsoluteTime(day * 24000 + 14000);
  for (let i = 0; i < 46 && !all("kingdomsatwar:wanderer").length; i++) await wait(5);
  const [wanderer] = all("kingdomsatwar:wanderer");
  ok(wanderer && Math.hypot(wanderer.location.x - me.location.x, wanderer.location.z - me.location.z) > 12, "ein Wanderer hat sein Lager aufgeschlagen");
  if (wanderer) packUp(wanderer);
  // Einer ohne Lager (aus dem Ei): Auch er erzählt, und danach steht er einfach da (sein Merkzettel kennt keinen Platz am Feuer)
  const lone = dimension.spawnEntity("kingdomsatwar:wanderer", { x: me.location.x + 1.5, y: me.location.y, z: me.location.z });
  await wait(5);
  await act("interactEntity", lone.id);
  await wait(50);
  ok(JSON.parse(lone.getDynamicProperty("kaw:camp") ?? "{}").told?.includes(me.id), `ein Wanderer ohne Lager erzählt: ${lone.getDynamicProperty("kaw:camp")}`);
  lone.remove();
  world.setTimeOfDay(1000);
}, { seconds: 80 });
