// Fortschritte an einem echten Spieler: sehen, besiegen, einsammeln, essen, abbauen, laufen, tragen – und das Fenster dazu.
import { EquipmentSlot, ItemStack, world } from "@minecraft/server";
import { answer, emit, on } from "../core/bus.js";
import { pretendDevice } from "../core/device.js";
import { PROGRESS } from "../data/progress.js";
import { catalogue, description, find, title } from "../progress/catalogue.js";
import { gaugeAll, give, grant, progress, survey } from "../progress/engine.js";
import { hero } from "../hero/state.js";
import { almost, openProgress } from "../progress/menu.js";
import { asked } from "../progress/meters.js";
import { add, count, done, has, reset } from "../progress/store.js";
import { answers, probe } from "./lib/probe.js";

const known = id => {
  try {
    return !!new ItemStack(id);
  } catch {
    return false;
  }
};

probe("Fortschritte", async ({ ok, equal, player, dimension, at, wait }) => {
  const began = Date.now();
  const all = catalogue().all;
  const cost = Date.now() - began;
  ok(all.length >= 2307, `${all.length} Fortschritte`);
  ok(cost < 250, `Verzeichnis gebaut in ${cost} ms`);
  equal(new Set(all.map(entry => entry.mark)).size, all.length, "jedes Kennzeichen einmalig");
  equal(PROGRESS.tabs.length, 14, "vierzehn Reiter");
  ok(all.every(entry => JSON.stringify(title(entry)).length > 10 && JSON.stringify(description(entry)).length > 10), "jeder hat Name und Beschreibung");
  // jedes Ziel, das einen Gegenstand nennt, nennt einen, den es gibt
  // jede Zahl führt entweder jemand anders (dann wird sie erfragt), oder watch.js zählt sie selbst
  const OWN = /^(#|interact_with_|open_)|^(walked|sneak|swum|climb|fall|aviate|ridden|boat|minecart|jump|stone|wood|diamonds|broken|damage|hurt|blocked|mob_kills|animals_bred|deaths|nights|enchant_item|eat_cake_slice|trigger_trapped_chest|tune_noteblock|bell_ring|target_hit|play_record|pot_flower|clean_banner|sleep_in_straw_bed)$/;
  equal([...catalogue().meters.keys()].filter(name => !asked(name) && !OWN.test(name)), [], "jede Zahl hat jemanden, der sie führt");
  const missing = [...new Set(all.filter(entry => "hHwuU".includes(entry.kind)).flatMap(entry => entry.list))].filter(id => !known(id));
  equal(missing, [], "alle Gegenstände gibt es");

  const got = [];
  on("achievement", ({ player, id }) => player.name === "Sammler" && got.push(id));
  const { me, act } = await player({ name: "Sammler" });
  await wait(40);
  ok(has(me, find("bestiary/root")), "Wurzeln sind da");
  const { container } = me.getComponent("minecraft:inventory");

  // --- einsammeln: ein Gegenstand im Inventar genügt
  container.addItem(new ItemStack("kingdomsatwar:steel_sword"));
  await wait(5);
  ok(has(me, find("armoury/item_steel_sword")), "Stahlschwert besessen");
  // --- ansehen: hinter dem Rücken nicht, vor den Augen schon
  me.teleport(me.location, { rotation: { x: 0, y: 0 } });
  const cow = dimension.spawnEntity("minecraft:cow", { x: at.x + 0.5, y: at.y, z: at.z - 6 });
  await wait(50);
  ok(!has(me, find("bestiary/seen_cattle")), "hinter dem Rücken sieht man nichts");
  me.teleport(me.location, { facingLocation: cow.location });
  await wait(60);
  ok(has(me, find("bestiary/seen_cattle")), "Rind gesehen");
  // --- hinter einer Wand bleibt es verborgen
  dimension.runCommand(`fill ${at.x + 4} ${at.y} ${at.z - 8} ${at.x + 4} ${at.y + 5} ${at.z + 8} stone`);
  const pig = dimension.spawnEntity("minecraft:pig", { x: at.x + 6.5, y: at.y, z: at.z + 0.5 });
  pig.addEffect("slowness", 400, { amplifier: 250 });
  me.teleport(me.location, { facingLocation: pig.location });
  await wait(60);
  if (!ok(!has(me, find("bestiary/seen_pig")), "Wand verdeckt das Schwein")) console.warn(`[KAW] Schwein ${JSON.stringify(pig.location)} Spieler ${JSON.stringify(me.location)} Wand ${dimension.getBlock({ x: at.x + 4, y: at.y + 1, z: at.z })?.typeId}`);
  dimension.runCommand(`fill ${at.x + 4} ${at.y} ${at.z - 8} ${at.x + 4} ${at.y + 5} ${at.z + 8} air`);
  await wait(60);
  ok(has(me, find("bestiary/seen_pig")), "Schwein gesehen");
  cow.remove();
  pig.remove();

  // --- besiegen: mit bloßen Händen, dann zählen
  me.selectedSlotIndex = 5;
  me.addEffect("strength", 300, { amplifier: 4, showParticles: false });
  me.addEffect("resistance", 900, { amplifier: 4, showParticles: false });
  // das Kampfgerüst der Monster stellt ihr Leben erst nach dem Erscheinen ein – darum kurz warten, dann schwächen
  const slay = async () => {
    const zombie = dimension.spawnEntity("minecraft:zombie", { x: at.x + 0.5, y: at.y, z: at.z + 2 });
    zombie.addEffect("fire_resistance", 400);
    zombie.addEffect("slowness", 400, { amplifier: 250 });
    await wait(15);
    zombie.getComponent("minecraft:health").setCurrentValue(1);
    zombie.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 2 });
    await act("attack", zombie.id);
    await wait(10);
    if (zombie.isValid) {
      console.warn(`[KAW] Wiedergänger lebt noch: ${zombie.getComponent("minecraft:health")?.currentValue}`);
      zombie.remove();
    }
  };
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  await slay();
  ok(has(me, find("hunt/kill_zombie")), "Wiedergänger besiegt");
  ok(has(me, find("hunt/fist")), "mit bloßen Händen");
  equal(count(me, "k minecraft:zombie"), 1, "Strichliste");
  add(me, "k minecraft:zombie", 23);
  equal(progress(me, find("hunt/hunter1_zombie")), { now: 24, of: 25 }, "fast Jäger");
  ok(almost(me).some(entry => entry.id === "hunt/hunter1_zombie"), "steht bei „fast geschafft“");
  await slay();
  ok(has(me, find("hunt/hunter1_zombie")), "Jäger nach 25");

  // --- essen, abbauen
  container.setItem(5, new ItemStack("minecraft:golden_apple"));
  await act("use", 5);
  await wait(45);
  ok(has(me, find("kitchen/taste_golden_apple")), "goldener Apfel gegessen");
  dimension.setBlockType({ x: at.x + 1, y: at.y, z: at.z + 1 }, "minecraft:iron_ore");
  container.setItem(5, new ItemStack("minecraft:diamond_pickaxe"));
  await act("breakBlock", { x: at.x + 1, y: at.y, z: at.z + 1 }, "Up");
  await wait(30);
  if (!ok(has(me, find("armoury/mine_iron_ore")), "Eisenerz abgebaut")) console.warn(`[KAW] Erz ${dimension.getBlock({ x: at.x + 1, y: at.y, z: at.z + 1 })?.typeId} Spieler ${JSON.stringify(me.location)} hält ${me.getComponent("minecraft:equippable").getEquipment("Mainhand")?.typeId}`);

  // --- anziehen: der ganze Satz zählt, drei Teile nicht
  const gear = me.getComponent("minecraft:equippable");
  for (const [slot, piece] of [[EquipmentSlot.Head, "helmet"], [EquipmentSlot.Chest, "chestplate"], [EquipmentSlot.Legs, "leggings"]]) gear.setEquipment(slot, new ItemStack(`minecraft:iron_${piece}`));
  await wait(125);
  ok(!has(me, find("armoury/suit_iron")), "ohne Stiefel kein Satz");
  gear.setEquipment(EquipmentSlot.Feet, new ItemStack("minecraft:iron_boots"));
  await wait(125);
  ok(has(me, find("armoury/suit_iron")), "Eisenrüstung vollständig");

  // --- laufen, springen, betreten, melden
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 8.5 }, { rotation: { x: 0, y: 0 } });
  await wait(12);
  const before = count(me, "walked");
  await act("goto", { x: at.x + 0.5, y: at.y, z: at.z + 6.5 }, 1);
  await wait(50);
  await act("stop");
  if (!ok(count(me, "walked") - before > 3, `gelaufen: ${count(me, "walked") - before}`)) console.warn(`[KAW] Ort ${JSON.stringify(me.location)} fliegt ${me.isFlying} Boden ${me.isOnGround} schläft ${me.isSleeping} Modus ${me.getGameMode()}`);
  // --- tief fallen und überleben
  ok(!has(me, find("explorer/free_fall")), "noch nie tief gefallen");
  me.teleport({ x: at.x + 0.5, y: at.y + 95, z: at.z + 0.5 });
  for (let i = 0; i < 20 && !(me.isOnGround && me.location.y < at.y + 2); i++) await wait(10);
  await wait(50);
  if (!ok(has(me, find("explorer/free_fall")), "tief gefallen und überlebt")) console.warn(`[KAW] Sturz: ${JSON.stringify(me.location)}, Leben ${me.getComponent("minecraft:health").currentValue}`);
  emit("place_entered", { player: me, id: "crypt" });
  ok(has(me, find("adventure/crypt")), "Gruft betreten");
  emit("place_entered", { player: me, id: "apiary" });
  ok(has(me, find("explorer/place_imkerei")), "Imkerei gefunden");
  await wait(50);
  ok(done(me).size > 20, `Wurzeln und mehr: ${done(me).size}`);
  emit("feat", { player: me, id: "kingdoms/forge" });
  ok(has(me, find("kingdoms/forge")) && count(me, "#kingdoms/forge") === 1, "gemeldet und gezählt");
  for (let i = 0; i < 4; i++) emit("feat", { player: me, id: "kingdoms/forge" });
  ok(has(me, find("armoury/forged_5")), "fünf Stücke geschmiedet");
  for (const name of ["bear", "bow"]) emit("feat", { player: me, id: "adventure/all_constellations", step: name });
  equal(progress(me, find("adventure/all_constellations")), { now: 2, of: 18 }, "zwei von achtzehn Sternbildern");
  let level = 0;
  answer("meter", ({ id }) => (id === "level" && level ? level : undefined));
  level = 60;
  for (let i = 0; i < 12; i++) survey(me, i);
  ok(has(me, find("milestones/level_50")) && !has(me, find("milestones/level_100")), "Heldenstufe 50");
  level = 0;

  // --- eine ganze Gruppe: Kopf erreicht; alle Gruppen: ganzer Reiter
  const tab = catalogue().tabs.find(entry => entry.id === "hunt");
  for (const entry of tab.groups[0].entries) grant(me, entry.id, { amount: 0 });
  ok(has(me, tab.groups[0].head), `Gruppe vollständig: ${tab.groups[0].head.id}`);
  ok(!has(me, tab.complete), "der Reiter noch nicht");
  for (const group of tab.groups) for (const entry of group.entries) grant(me, entry.id, { amount: 0 });
  ok(has(me, tab.complete), "ganzer Reiter vollständig");
  equal(new Set(got).size, got.length, "nichts wird zweimal gemeldet");

  // --- die Listen (unter dem Finger), Seite für Seite; das gemalte Fenster prüft fortschritte_fenster.js
  pretendDevice(me, "Touch");
  for (const way of [["kaw.progress.almost", "kaw.story.back", 0], ["kaw.progress.last"], ["kaw.a.hunt/root", "kaw.a.hunt/undead", "kaw.story.back", "kaw.story.back"], ["kaw.a.adventure/root", "kaw.progress.next", "kaw.progress.previous"],
    ["kaw.a.armoury/root", "kaw.a.armoury/rings", "kaw.progress.next"]]) {
    answers(me, way);
    await openProgress(me);
  }
  const start = Date.now();
  for (let i = 0; i < 20; i++) gaugeAll(me);
  const full = (Date.now() - start) / 20, again = Date.now();
  for (let i = 0; i < 120; i++) survey(me, i);
  const slice = (Date.now() - again) / 120;
  ok(full < 12 && slice < 1.5, `Zahlen ablesen: ${full} ms, reihum ${slice} ms`);
  console.warn(`[KAW] Fortschritte: Verzeichnis ${cost} ms, alle Zahlen ${full} ms, reihum ${slice.toFixed(2)} ms, Stand ${done(me).size}`);
  world.getDimension("overworld").runCommand("weather clear");
  reset(me);
}, { seconds: 110 });

// Der Lohn: Heldenerfahrung wie in Java – 25, 60 oder 150 in den älteren Reitern; nichts für die große Sammlung und für das, was ein Thema selbst verleiht
probe("Fortschritte: Lohn", async ({ equal, player, wait }) => {
  const { me } = await player({ name: "Lohn" }), { all } = catalogue();
  await wait(40);
  reset(me);
  const worth = id => {
    const before = hero(me).xp;
    return give(me, find(id)) ? hero(me).xp - before : `${id}: nicht verliehen`;
  };
  const boss = frame => all.find(entry => entry.tab === "bosses" && entry.kind === "k" && entry.frame === frame).id;
  equal([boss(""), boss("g"), boss("c"), "kingdoms/forge", "hunt/kill_bogged", "armoury/item_steel_axe"].map(worth), [25, 60, 150, 0, 0, 0], "Erfahrung für einen Fortschritt");
  equal([worth(boss("")), hero(me).xp], [`${boss("")}: nicht verliehen`, 235], "keiner zweimal");
  reset(me);
});

probe("Auf Stroh gebettet", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), time = world.getTimeOfDay();
  const foot = { x: Math.floor(at.x) + 2, y: Math.floor(at.y), z: Math.floor(at.z) + 2 };
  dimension.runCommand(`setblock ${foot.x} ${foot.y} ${foot.z} straw_bed ["minecraft:cardinal_direction"="south","head_piece_bit"=false]`);
  dimension.runCommand(`setblock ${foot.x} ${foot.y} ${foot.z + 1} straw_bed ["minecraft:cardinal_direction"="south","head_piece_bit"=true]`);
  const before = [count(me, "nights"), count(me, "sleep_in_straw_bed")];
  world.setTimeOfDay(15000);
  me.teleport({ x: foot.x - 0.7, y: at.y, z: foot.z + 0.5 });
  await wait(20);
  await act("interactBlock", foot, "Up");
  for (let i = 0; i < 12 && !me.isSleeping; i++) await wait(5);
  if (ok(me.isSleeping, `liegt nicht im Bett: ${dimension.getBlock(foot)?.typeId}`)) {
    await wait(45);
    equal([count(me, "nights") - before[0], count(me, "sleep_in_straw_bed") - before[1]], [1, 1], `eine Nacht, und auf Stroh (er liegt bei ${JSON.stringify(me.location)}, das Bett bei ${JSON.stringify(foot)})`);
  }
  me.teleport(at);
  world.setTimeOfDay(time);
  dimension.runCommand(`fill ${foot.x} ${foot.y} ${foot.z} ${foot.x} ${foot.y} ${foot.z + 1} air`);
}, { seconds: 40 });
