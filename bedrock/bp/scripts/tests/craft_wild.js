// Fallenstellen, Lagerfeuer und Sagen.
import { world } from "@minecraft/server";
import { answer, on } from "../core/bus.js";
import { answers, probe } from "./lib/probe.js";
import { countOf, give } from "../craft/bag.js";
import { biomeOf, realmOf } from "../craft/biomes.js";
import { arrive, camp, legendsOf, level, night, packUp, spot, tellSaga, wind } from "../craft/campfire.js";
import { foxFor, hareFor, loot, quiet, spring } from "../craft/traps.js";
import { openHub } from "../core/hub.js";

probe("wildnis", async ({ ok, equal, player, dimension, at, wait }) => {
  equal(["minecraft:snowy_plains", "minecraft:desert", "minecraft:plains"].map(hareFor), ["snow_hare", "desert_hare", "field_hare"], "Hasen nach Biom");
  equal([foxFor("minecraft:snowy_taiga", () => 0.5), foxFor("minecraft:snowy_taiga", () => 0.9), foxFor("minecraft:desert"), foxFor("minecraft:taiga", () => 0.05), foxFor("minecraft:forest", () => 0.05)], ["arctic_fox", "red_fox", "desert_fox", "silver_fox", "red_fox"], "Füchse nach Biom");
  equal(loot("field_hare", 2, 10, () => 0), [["minecraft:rabbit", 2], ["minecraft:rabbit_hide", 1], ["minecraft:rabbit_foot", 1]], "Beute");
  equal(realmOf(dimension), "overworld", "Welt");
  const feats = new Set();
  on("feat", ({ id }) => feats.add(id));
  ok(/^minecraft:/.test(biomeOf(dimension, at)), `Biom ${biomeOf(dimension, at)}`);
  const nights = Array.from({ length: 3000 }, (_, i) => night("-4294967295", i)).filter(Boolean).length;
  ok(nights > 850 && nights < 1150, `jede dritte Nacht: ${nights} von 3000`);
  equal([wind({ x: 0, z: 0 }, { x: 0, z: -9 }), wind({ x: 0, z: 0 }, { x: 9, z: 0 }), wind({ x: 0, z: 0 }, { x: -9, z: 9 })], [0, 2, 5], "Himmelsrichtung");

  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container;
  const FREE = 7;                                                      // eine leere Hand: Auf dem letzten Platz liegt die Chronik
  const tap = async (block, slot) => {
    me.selectedSlotIndex = slot;
    await act("lookAt", block.center());
    await act("interactBlock", block.location, "Up");
    await wait(4);
  };
  // Schlinge
  dimension.runCommand(`fill 1 119 -3 6 119 3 grass_block`);
  const snare = dimension.getBlock({ x: 2, y: 120, z: 0 });
  snare.setType("kingdomsatwar:snare");
  await wait(2);
  ok(!quiet(snare), "zu nah am Spieler");
  spring(snare, "field_hare");
  await tap(snare, FREE);
  equal([countOf(me, s => s.typeId === "minecraft:rabbit"), countOf(me, s => s.typeId === "minecraft:rabbit_hide")], [1, 1], "Hase aus der Schlinge");
  // ein echter Hase läuft hinein
  if (snare.typeId !== "kingdomsatwar:snare") snare.setType("kingdomsatwar:snare");
  for (let i = 0; i < 12 && snare.permutation.getState("kaw:prey") === "none"; i++) {       // Junge schlüpfen hindurch, und mancher hüpft gleich davon
    const hare = dimension.spawnEntity("minecraft:rabbit", { x: 2.5, y: 120.05, z: 0.5 });
    hare.addEffect("slowness", 40, { amplifier: 9, showParticles: false });
    await wait(8);
    if (hare.isValid) hare.remove();
  }
  ok(snare.permutation.getState("kaw:prey") !== "none", "ein Hase läuft in die Schlinge");
  // Kastenfalle
  const trap = dimension.getBlock({ x: 4, y: 120, z: 0 });
  trap.setType("kingdomsatwar:animal_trap");
  give(me, "minecraft:sweet_berries", 2);
  const slot = Array.from({ length: 36 }, (_, i) => i).find(i => bag.getItem(i)?.typeId === "minecraft:sweet_berries");
  await tap(trap, slot);
  equal([trap.permutation.getState("kaw:bait"), bag.getItem(slot)?.amount], ["berries", 1], "Köder liegt drin");
  spring(trap, "silver_fox");
  await tap(trap, FREE);
  equal([countOf(me, s => s.typeId === "kingdomsatwar:silver_fox_pelt"), trap.permutation.getState("kaw:prey"), trap.permutation.getState("kaw:bait")], [1, "none", "none"], "Silberfuchspelz");
  spring(trap, "red_fox");
  await act("sneak", true);
  await tap(trap, FREE);
  await act("sneak", false);
  ok(dimension.getEntities({ type: "minecraft:fox" }).length === 1, "geduckt: freigelassen");
  dimension.getEntities({ type: "minecraft:fox" }).forEach(e => e.remove());
  spring(trap, "red_fox");
  trap.setType("minecraft:air");
  await wait(2);
  ok(dimension.getEntities({ type: "minecraft:fox" }).length === 1, "abgebaut: Er springt davon");
  dimension.getEntities({ type: "minecraft:fox" }).forEach(e => e.remove());

  // Lager
  dimension.runCommand("fill -16 119 -16 16 119 16 grass_block");
  ok(level(dimension, { x: -8, y: 120, z: -8 }) && !level(dimension, { x: 2, y: 120, z: 0 }), "ebener Platz");
  const place = spot(dimension, { x: 0, y: 120, z: 0 });
  console.warn(`[KAW] Lagerplatz ${JSON.stringify(place ?? null)}`);
  world.setTimeOfDay(14000);
  const wanderer = camp(dimension, { x: -8, y: 120, z: -8 });
  await wait(25);
  equal([wanderer.getProperty("kingdomsatwar:rest"), !!wanderer.nameTag], [2, true], "er sitzt und hat einen Namen");
  equal([[0, 0], [-1, 2], [-2, 0]].map(([dx, dz]) => dimension.getBlock({ x: -8 + dx, y: 120, z: -8 + dz }).typeId), ["minecraft:campfire", "minecraft:stripped_spruce_log", "minecraft:brown_carpet"], "Feuer, Stämme, Decke");
  let telling = true;                                 // (nur solange diese Probe läuft: Sonst fände jede spätere hier alles, etwa das Gezeitenhorn den Krakenschlund)
  answer("locate", ({ id, from, dimension: where }) => (telling && from && where === "minecraft:overworld" && /^[a-z_]+$/.test(id) ? { x: 600, y: 64, z: -800, dimension: where } : undefined));
  me.teleport({ x: -6.5, y: 120, z: -9.5 });
  await act("lookAtEntity", wanderer.id);
  await act("interactEntity", wanderer.id);
  await wait(5);
  const saga = legendsOf(me)[0];
  ok(saga && saga.x === 600 && saga.z === -800 && !saga.found, `Sage: ${JSON.stringify(saga ?? null)}`);
  equal(countOf(me, s => s.typeId === "kingdomsatwar:legend_map"), 1, "der Ort steht auf einer Sagenkarte");
  await wait(8);
  await act("interactEntity", wanderer.id);
  await wait(4);
  equal(legendsOf(me).length, 1, "nur eine Sage je Wanderer");
  answers(me, ["kaw.hub.books", "kaw.saga.menu", "place.kingdomsatwar"]);
  await openHub(me);
  await tellSaga(me, "Probe", me.location);
  equal(legendsOf(me).length, 2, "die nächste von einem anderen Ort");
  const target = legendsOf(me)[0];
  Object.assign(target, { x: Math.round(me.location.x) + 5, z: Math.round(me.location.z) });
  arrive(me);
  ok(target.found, "Ort gefunden");
  // aufgeschreckt springt er auf, danach sitzt er wieder am Feuer
  wanderer.applyDamage(1, { cause: "entityAttack", damagingEntity: me });
  await wait(4);
  equal(wanderer.getProperty("kingdomsatwar:rest"), 0, "erschrocken steht er auf");
  await wait(185);
  equal([wanderer.getProperty("kingdomsatwar:rest"), Math.hypot(wanderer.location.x + 7.5, wanderer.location.z + 9.1) < 0.9], [2, true], "und setzt sich wieder an seinen Platz");
  telling = false;
  packUp(wanderer);
  equal(dimension.getBlock({ x: -8, y: 120, z: -8 }).typeId, "minecraft:air", "zusammengepackt");
  world.setTimeOfDay(1000);
  equal(["adventure/trapper", "adventure/silver_fox", "adventure/campfire_tale", "adventure/legend_true"].filter(id => !feats.has(id)), [], "gemeldete Erfolge");
}, { seconds: 80 });
