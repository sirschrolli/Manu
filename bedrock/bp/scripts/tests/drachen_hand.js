// Der eigene Drache mit der Hand des Spielers (Abendrunde vom 27.12.2026): benennen und anleinen, mit Fleisch in der Hand aufsitzen, absteigen, in der Luft den Sattel verlieren, zu zweit
// durchs Tor, der Freund neben dem Feind, das Ei auf dem Nest. (Schnelles Klicken beim Füttern: tests/druck.js)
import { BlockVolume, ItemStack, world } from "@minecraft/server";
import { dragon as dragonBoss } from "../boss/dragons/common.js";
import { giveBeast, giveDragon } from "../companions/admin.js";
import { bringTo, companionsOf } from "../companions/bond.js";
import { startBreath } from "../companions/dragon/breath.js";
import { FOLLOW, SIT, stateOf } from "../companions/dragon/data.js";
import { brood, tellPlace } from "../companions/dragon/egg.js";
import { command, setStage } from "../companions/dragon/index.js";
import { face } from "../companions/dragon/mind.js";
import { horn } from "../companions/dragon/war.js";
import { pretend } from "../companions/inputs.js";
import { petOf, tame } from "../companions/pets.js";
import { mountOf, mountUp, ridingOn } from "../companions/ride.js";
import { alive, health } from "../core/combat.js";
import { surrender } from "../war/bounty/captive.js";
import { withLoaded } from "../world/load.js";
import { stage as platform } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const n = v => Math.round(v * 100) / 100;
const say = (...x) => console.warn("[KAW] Hand:", ...x.map(v => (typeof v === "string" ? v : JSON.stringify(v, (k, w) => (typeof w === "number" ? n(w) : w)))));
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);

probe("Drachen: Namensschild, Leine und Futter", async ({ ok, equal, player, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container;
  const hold = stack => (me.selectedSlotIndex = 0, bag.setItem(0, stack));
  const tap = async beast => {
    await act("lookAtEntity", beast.id);
    await act("interactEntity", beast.id);
    await wait(5);
  };
  for (const stage of [1, 3, 4]) {
    const dragon = giveDragon(me, "ice", stage), state = stateOf(dragon);
    await wait(6);
    dragon.teleport({ x: 0.5, y: at.y, z: 0.5 });
    me.teleport({ x: 0.5, y: at.y, z: -2.8 });
    await wait(3);
    const tag = new ItemStack("minecraft:name_tag");
    tag.nameTag = "Fafnir";
    hold(tag);
    await wait(2);
    await tap(dragon);
    const named = dragon.nameTag;
    dragon.getComponent("minecraft:rideable")?.ejectRiders();
    hold(new ItemStack("minecraft:lead"));
    await wait(8);
    await tap(dragon);
    const leash = dragon.getComponent("minecraft:leashable");
    equal([named, !!leash?.isLeashed, state.saved.mode], ["Fafnir", true, 0], `Stufe ${stage}: Name, Leine, Befehl unverändert`);
    if (leash?.isLeashed) leash.unleash();
    dragon.remove();
  }
  // Uralt und unverletzt: Mit Fleisch in der Hand will er aufsitzen
  const elder = giveDragon(me, "fire", 5);
  await wait(6);
  elder.teleport({ x: 0.5, y: at.y, z: 0.5 });
  me.teleport({ x: 0.5, y: at.y, z: -3.5 });
  hold(new ItemStack("minecraft:cooked_beef", 8));
  await wait(8);
  await tap(elder);
  equal([ridingOn(me)?.id === elder.id, bag.getItem(0)?.amount], [true, 8], `uralt und satt (${health(elder).currentValue} Leben): aufgesessen, nichts gefressen`);
  elder.getComponent("minecraft:rideable").ejectRiders();
  await wait(6);
  health(elder).setCurrentValue(100);
  me.teleport({ x: 0.5, y: at.y, z: -3.5 });
  await wait(20);
  await tap(elder);
  ok(health(elder).currentValue > 110 && bag.getItem(0)?.amount === 7 && !ridingOn(me), `verletzt nimmt er das Fleisch nicht (${health(elder).currentValue}, noch ${bag.getItem(0)?.amount}, ${ridingOn(me) ? "aufgesessen" : "am Boden"})`);
  hold(undefined);
  elder.remove();
}, { seconds: 60 });

probe("Drachen: Absteigen", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player();
  for (const [what, make] of [["Drache 4", () => giveDragon(me, "earth", 4)], ["Drache 5", () => giveDragon(me, "earth", 5)], ["Greif", () => {
    const griffin = dimension.spawnEntity("kingdomsatwar:griffin", { x: 0.5, y: at.y, z: 6 });
    griffin.triggerEvent("minecraft:ageable_grow_up");
    tame(petOf(griffin), me, 0);
    griffin.triggerEvent("kaw:saddle_on");
    return griffin;
  }], ...["mammoth", "primeval_elk", "giant_turtle"].map(name => [name, () => giveBeast(me, name)])]) {
    const beast = make();
    await wait(12);
    if (what === "giant_turtle") beast.triggerEvent("kaw:saddle_on"), await wait(2);
    for (const yaw of [0, 40, 90, -135]) {
      beast.teleport({ x: 0.5, y: at.y, z: 0.5 }, { rotation: { x: 0, y: yaw } });
      await wait(2);
      if (!mountUp(beast, me)) {
        ok(false, `${what}: man kann nicht aufsitzen`);
        break;
      }
      await wait(12);
      beast.getComponent("minecraft:rideable").ejectRiders();
      await wait(13);
      const { x, y, z } = me.location, half = beast.getAABB().extent.x, off = Math.max(Math.abs(x - beast.location.x), Math.abs(z - beast.location.z));
      ok(off > half - 0.05 && off < half + 3 && Math.abs(y - at.y) < 1.1, `${what}, Blick ${yaw}: Er steht ${n(off)} neben der Mitte (halb so breit: ${n(half)}), ${n(y - at.y)} hoch`);
    }
    beast.remove();
    await wait(2);
  }
}, { seconds: 60 });

// Zu jedem Zeitpunkt, denn nachgesehen wird nur alle fünf Ticks: Einer von zehn stürzte ungebremst
probe("Drachen: aus dem Sattel geworfen", async ({ equal, player, at, wait }) => {
  const { me } = await player(), hurt = [];
  const dragon = giveDragon(me, "fire", 4);
  for (let i = 0; i < 15; i++) {
    await wait(6 + i % 5);
    health(me).resetToMaxValue();
    dragon.teleport({ x: 0.5, y: at.y, z: 0.5 });
    await wait(2);
    mountUp(dragon, me);
    await wait(4);
    pretend(me, { jump: true });
    await wait(3);
    pretend(me);
    dragon.teleport({ x: 0.5, y: at.y + 10, z: 0.5 });
    await wait(2 + i % 5);
    const air = mountOf(dragon)?.air;
    dragon.getComponent("minecraft:rideable").ejectRiders();
    // (er soll nicht mit ihm herabkommen: Sonst fängt ihn sein Rücken)
    dragon.teleport({ x: 12.5, y: at.y, z: 12.5 });
    for (let k = 0; k < 160 && !(me.isOnGround && me.location.y < at.y + 2); k++) await wait(1);
    await wait(2);
    if (!air || health(me).currentValue < 20) hurt.push([i, air, n(health(me).currentValue)]);
  }
  equal(hurt, [], "fünfzehnmal abgeworfen, jedes Mal ohne Schaden (sonst: Nummer, in der Luft, Leben)");
  dragon.remove();
}, { seconds: 100 });

probe("Drachen: zu zweit durchs Tor", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), { me: friend } = await player({ at: { x: at.x + 6.5, y: at.y, z: at.z + 6.5 } }), nether = world.getDimension("minecraft:nether");
  const dragon = giveDragon(me, "water", 5), { id } = dragon;
  try {
    await withLoaded(nether, { x0: 384, z0: 384, x1: 416, z1: 416 }, async () => {
      const there = (await platform(nether, { x: 400, y: 60, z: 400, size: 12 })).at;
      await wait(6);
      dragon.teleport({ x: 0.5, y: at.y, z: 0.5 });
      await wait(2);
      mountUp(dragon, me);
      await wait(4);
      mountUp(dragon, friend);
      await wait(6);
      if (!ok(ridingOn(me)?.id === id && ridingOn(friend)?.id === id, "nicht beide sitzen oben")) return;
      // wie an jedem unserer Tore (worlds/arrive.js): absteigen, hinüber
      dragon.getComponent("minecraft:rideable").ejectRider(me);
      me.teleport(there, { dimension: nether });
      for (let i = 0; i < 30 && world.getEntity(id)?.dimension.id !== nether.id; i++) await wait(5);
      await wait(10);
      const now = world.getEntity(id), entry = companionsOf(me).find(([key]) => key === id)?.[1];
      say("zu zweit durchs Tor: der Drache", now?.isValid && [now.dimension.id, flat(now.location, me.location)], "der Freund", [friend.dimension.id, friend.location, health(friend).currentValue], "im Buch", entry);
      equal([now?.dimension.id, now?.isValid && flat(now.location, me.location) < 16, entry?.d], [nether.id, true, nether.id], "Er folgt nicht, solange noch der Freund oben sitzt (Welt, nah, Buch)");
      equal([friend.dimension.id, !ridingOn(friend), health(friend).currentValue], [dimension.id, true, 20], "der Freund (daheim, abgestiegen, unverletzt)");
      ok(now?.isValid && stateOf(now).saved.stage === 5, "er ist nicht mehr derselbe");
    }, "probe");
  } finally {
    me.teleport(at, { dimension });
    world.getEntity(id)?.remove();
  }
}, { seconds: 60 });

probe("Drachen: der Freund neben dem Feind", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x - 9.5, y: at.y, z: at.z - 9.5 } }), { me: friend } = await player({ at: { x: at.x + 1.5, y: at.y, z: at.z + 5.5 } });
  const pvp = world.gameRules.pvp, dragon = giveDragon(me, "fire", 5), state = stateOf(dragon);
  world.gameRules.pvp = true;
  const husk = dimension.spawnEntity("minecraft:husk", { x: 0.5, y: at.y, z: 5.5 });
  husk.addEffect("slowness", 400, { amplifier: 10 });
  husk.addEffect("weakness", 400, { amplifier: 10 });
  await wait(6);
  dragon.teleport({ x: 0.5, y: at.y, z: -4.5 }, { rotation: { x: 0, y: 0 } });
  await wait(2);
  health(friend).resetToMaxValue();
  const whole = health(husk).currentValue;
  face(state, husk);
  ok(startBreath(state, { x: 0, y: 0, z: 1 }), "er speit nicht");
  await wait(40);
  const left = husk.isValid && alive(husk) ? health(husk).currentValue : 0;
  say("Odem ohne Reiter: der Feind", whole, left, "der Freund daneben", health(friend).currentValue);
  equal([left < whole, health(friend).currentValue], [true, 20], "Der Feind brennt, der Freund daneben nicht");
  world.gameRules.pvp = pvp;
  if (husk.isValid) husk.remove();
  dragon.remove();
}, { seconds: 30 });

probe("Drachen: Tempo nach dem Ducken, Wachsen im Stall", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), dragon = giveDragon(me, "fire", 5), speed = () => n(dragon.getComponent("minecraft:flying_speed")?.value ?? -1);
  await wait(6);
  dragon.teleport({ x: 0.5, y: at.y + 40, z: -30 }, { rotation: { x: 0, y: 0 } });
  await wait(1);
  mountUp(dragon, me);
  await wait(10);
  me.setRotation({ x: 0, y: 0 });
  pretend(me, { forward: 1 });
  await act("walk", 0, 1, 1);
  await wait(50);
  const full = speed();
  pretend(me, { forward: 1, sneak: true });
  await wait(6);
  pretend(me, { forward: 1 });
  await wait(8);
  equal(speed(), full, "nach dem Ducken fliegt er langsamer weiter, solange sein Reiter geradeaus schaut");
  await act("stop");
  pretend(me);
  dragon.remove();
  // Zwei Blöcke hoher Stall: Uralt steckt sein Kopf in der Decke
  const stabled = giveDragon(me, "earth", 4), state = stateOf(stabled);
  await wait(6);
  command(state, SIT);
  const wall = new BlockVolume({ x: -5, y: at.y, z: -5 }, { x: 5, y: at.y + 5, z: 5 });
  dimension.fillBlocks(wall, "minecraft:stone");
  dimension.fillBlocks(new BlockVolume({ x: -2, y: at.y, z: -2 }, { x: 2, y: at.y + 1, z: 2 }), "minecraft:air");
  stabled.teleport({ x: 0.5, y: at.y, z: 0.5 });
  me.teleport({ x: 10.5, y: at.y, z: 10.5 });
  await wait(4);
  setStage(state, 5);
  await wait(80);
  ok(stabled.isValid && health(stabled).currentValue >= 230, `er erstickt im engen Stall (${stabled.isValid ? n(health(stabled).currentValue) : "tot"} von 230 nach vier Sekunden)`);
  stabled.remove();
  dimension.fillBlocks(wall, "minecraft:air");
}, { seconds: 40 });

// Ein einziger Zombie brachte einen Schlüpfling auf „Schwer“ in acht Sekunden um: Verletzt weicht er jetzt aus, und gefüttert kämpft er wieder
probe("Drachen: Schlüpfling gegen Zombie", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), out = [], before = world.getDifficulty();
  world.setDifficulty("Hard");
  dimension.runCommand("time set midnight");
  let last;
  for (const stage of [1, 1, 1, 2, 2]) {
    if (last?.isValid) last.remove();
    me.teleport({ x: 0.5, y: at.y, z: 0.5 });
    const dragon = (last = giveDragon(me, "nature", stage)), state = stateOf(dragon);
    await wait(6);
    dragon.teleport({ x: 2.5, y: at.y, z: 0.5 });
    const enemy = dimension.spawnEntity("minecraft:zombie", { x: 0.5, y: at.y, z: 9.5 });
    let ticks = 0, shy = 0;
    for (; ticks < 300 && alive(dragon) && alive(enemy); ticks += 5) {
      await wait(5);
      health(me).resetToMaxValue();
      if (state.lage === "shy" && !shy) shy = ticks;
    }
    out.push([stage, ticks, alive(dragon) ? n(health(dragon).currentValue) : 0, shy, alive(enemy) ? n(health(enemy).currentValue) : 0]);
    if (enemy.isValid) enemy.remove();
    await wait(2);
  }
  say("Schlüpfling gegen Zombie auf Schwer (Stufe, Ticks, Leben am Ende, scheu ab, Leben des Zombies)", out);
  equal(out.filter(([, , life]) => life <= 0).length, 0, `gestorben: ${JSON.stringify(out)}`);
  // Gefüttert ist er wieder der Alte
  const state = stateOf(last), bag = me.getComponent("minecraft:inventory").container;
  health(last).setCurrentValue(10);
  await wait(24);
  equal(state.lage, "shy", "schwer verletzt hält er sich zurück");
  me.selectedSlotIndex = 0;
  bag.setItem(0, new ItemStack("kingdomsatwar:dragon_food", 8));
  for (let i = 0; i < 6 && state.lage === "shy"; i++) {
    me.teleport({ x: last.location.x, y: at.y, z: last.location.z - 2 });
    await wait(3);
    await act("lookAtEntity", last.id);
    await act("interactEntity", last.id);
    await wait(14);
  }
  equal([state.lage, state.saved.mode], ["follow", FOLLOW], `satt folgt und kämpft er wieder (${n(health(last).currentValue)} Leben, noch ${bag.getItem(0)?.amount} Stück)`);
  bag.setItem(0, undefined);
  last.remove();
  world.setDifficulty(before);
  dimension.runCommand("time set noon");
  ok(true, "");
}, { seconds: 140 });

// Er gräbt dreißig Blöcke unter seinem Drachen: Der wartet oben, statt jede halbe Sekunde abzuheben und wieder aufzusetzen
probe("Drachen: der Herr im Stollen", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), dragon = giveDragon(me, "nature", 5), state = stateOf(dragon), deep = { x: 0.5, y: at.y - 30, z: 0.5 };
  await wait(6);
  dragon.teleport({ x: 3.5, y: at.y, z: 3.5 });
  dimension.setBlockType({ x: 0, y: deep.y - 1, z: 0 }, "minecraft:stone");
  me.teleport(deep);
  await wait(60);
  let last = state.lage, turns = 0, far = 0;
  for (let i = 0; i < 200; i++) {
    await wait(1);
    if (state.lage !== last) turns++;
    last = state.lage;
    far = Math.max(far, flat(dragon.location, deep));
  }
  say("Herr im Stollen: Er hob in zehn Sekunden ab oder landete", turns, "mal, Höhe über der Platte", dragon.location.y - at.y, "weiteste Entfernung", far, state.lage);
  ok(turns <= 2 && dragon.location.y > at.y - 2 && far < 24, `der Drache hüpft: ${turns} Wechsel, ${n(dragon.location.y - at.y)} über der Platte, ${n(far)} weit fort`);
  // Kommt sein Herr wieder herauf, ist er bei ihm
  me.teleport({ x: -10.5, y: at.y, z: -10.5 });
  for (let i = 0; i < 200 && flat(me.location, dragon.location) > 14; i += 5) await wait(5);
  ok(flat(me.location, dragon.location) <= 14, `danach folgt er nicht mehr (${n(flat(me.location, dragon.location))} Blöcke, ${state.lage})`);
  dimension.setBlockType({ x: 0, y: deep.y - 1, z: 0 }, "minecraft:air");
  dragon.remove();
}, { seconds: 50 });

// In einer Höhle im Nether ist neun Blöcke über seinem Herrn Fels: Der Drache setzte sich aufs Dach der Welt und wartete dort
probe("Drachen: im Nether nicht aufs Dach", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), nether = world.getDimension("minecraft:nether"), { id } = giveDragon(me, "fire", 4);
  try {
    await withLoaded(nether, { x0: 384, z0: 384, x1: 416, z1: 416 }, async () => {
      const low = (await platform(nether, { x: 400, y: 36, z: 400, size: 12 })).at;
      nether.fillBlocks(new BlockVolume({ x: 387, y: 84, z: 387 }, { x: 413, y: 110, z: 413 }), "minecraft:netherrack");
      nether.fillBlocks(new BlockVolume({ x: 391, y: 90, z: 391 }, { x: 409, y: 94, z: 409 }), "minecraft:air");
      me.teleport(low, { dimension: nether });
      await wait(6);
      if (!ok(await bringTo(me, id), "er kommt nicht in den Nether")) return;
      await wait(10);
      me.teleport({ x: 400.5, y: 90, z: 400.5 });
      const near = () => world.getEntity(id)?.isValid && Math.abs(world.getEntity(id).location.y - 90) < 6;
      for (let i = 0; i < 200 && !near(); i += 5) await wait(5);
      const dragon = world.getEntity(id);
      say("Nether: sein Herr steht auf 90, der Drache auf", dragon?.location.y ?? "fort", "Lage", dragon && stateOf(dragon).lage);
      ok(near(), `er sitzt auf ${n(dragon?.location.y ?? -1)} statt neben seinem Herrn auf 90`);
      nether.fillBlocks(new BlockVolume({ x: 387, y: 84, z: 387 }, { x: 413, y: 110, z: 413 }), "minecraft:netherrack");
    }, "probe");
  } finally {
    me.teleport(at, { dimension });
    world.getEntity(id)?.remove();
  }
}, { seconds: 60 });

probe("Drachen: Gefangene und die Leine zum Herrn", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x - 9.5, y: at.y, z: at.z - 13.5 } }), dragon = giveDragon(me, "fire", 4), state = stateOf(dragon);
  await wait(6);
  dragon.teleport({ x: -13.5, y: at.y, z: -8.5 });
  // Er hat die Waffen gestreckt: Der Drache lässt ihn in Ruhe
  const bandit = dimension.spawnEntity("kingdomsatwar:bandit", { x: -5.5, y: at.y, z: -11.5 }, { initialPersistence: true });
  await wait(2);
  surrender(bandit, me);
  state.foe = undefined;
  const whole = health(bandit).currentValue;
  await wait(100);
  equal([state.foe?.typeId, bandit.isValid && alive(bandit) && health(bandit).currentValue >= whole], [undefined, true], "der Drache fällt über einen Gefangenen her (sein Gegner, der Räuber unverletzt)");
  if (bandit.isValid) bandit.remove();
  // Ein Gegner, dem er nichts anhaben kann: Geht sein Herr weiter, kommt er nach
  const husk = dimension.spawnEntity("minecraft:husk", { x: -12.5, y: at.y, z: -12.5 });
  husk.addEffect("resistance", 2000, { amplifier: 10 });
  husk.addEffect("fire_resistance", 2000);
  husk.addEffect("slowness", 2000, { amplifier: 10 });
  for (let i = 0; i < 100 && !state.foe; i += 5) await wait(5);
  ok(state.foe?.id === husk.id, "er stellt sich keinem Zombie neben seinem Herrn");
  dimension.setBlockType({ x: 28, y: at.y - 1, z: 28 }, "minecraft:stone");
  me.teleport({ x: 28.5, y: at.y, z: 28.5 });
  for (let i = 0; i < 240 && flat(me.location, dragon.location) > 24; i += 5) await wait(5);
  ok(flat(me.location, dragon.location) <= 24 && !state.foe, `er bleibt an seinem Gegner hängen (${n(flat(me.location, dragon.location))} Blöcke fort, ${state.lage}, ${state.foe?.typeId ?? "kein Gegner"})`);
  dimension.setBlockType({ x: 28, y: at.y - 1, z: 28 }, "minecraft:air");
  husk.remove();
  dragon.remove();
}, { seconds: 50 });

probe("Drachen: an der Leine", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), dragon = giveDragon(me, "ice", 4), state = stateOf(dragon);
  await wait(6);
  const post = dimension.spawnEntity("minecraft:cow", { x: 10.5, y: at.y, z: 10.5 });
  post.addEffect("slowness", 2000, { amplifier: 10 });
  dragon.teleport({ x: 8.5, y: at.y, z: 8.5 });
  await wait(2);
  dragon.getComponent("minecraft:leashable").leashTo(post);
  me.teleport({ x: -13.5, y: at.y, z: -13.5 });
  let flew = 0;
  for (let i = 0; i < 100; i += 5) {
    await wait(5);
    if (state.lage === "flying") flew++;
  }
  const held = dragon.getComponent("minecraft:leashable").isLeashed;
  ok(held && !flew, `angebunden, und sein Herr geht fort: Er reißt sich los (${held ? "angeleint" : "los"}, ${flew} von 20 Mal in der Luft gesehen)`);
  if (held) dragon.getComponent("minecraft:leashable").unleash();
  post.remove();
  dragon.remove();
}, { seconds: 30 });

probe("Drachen: Horn", async ({ equal, player, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container;
  const dragon = giveDragon(me, "earth", 4), state = stateOf(dragon);
  await wait(6);
  dragon.teleport({ x: 12.5, y: at.y, z: 12.5 });
  command(state, SIT);
  me.selectedSlotIndex = 0;
  bag.setItem(0, new ItemStack("kingdomsatwar:dragon_horn"));
  me.teleport({ x: -12.5, y: at.y, z: -12.5 }, { rotation: { x: -80, y: 0 } });
  await wait(4);
  await act("use", 0);
  for (let i = 0; i < 200 && flat(me.location, dragon.location) > 14; i += 5) await wait(5);
  const entry = companionsOf(me).find(([key]) => key === dragon.id)?.[1];
  equal([flat(me.location, dragon.location) <= 14, state.saved.mode, entry?.m], [true, FOLLOW, FOLLOW], `„kehrt zu dir zurück“: Er kommt auch, wenn er saß (${n(flat(me.location, dragon.location))} Blöcke, ${state.lage})`);
  // Ein langer Druck ist ein Befehl: Er zeigt auf den Boden, hält fest und hebt dabei den Kopf
  dragon.teleport({ x: 12.5, y: at.y, z: 12.5 });
  me.teleport({ x: -12.5, y: at.y, z: -12.5 }, { facingLocation: { x: 6.5, y: at.y, z: 6.5 } });
  await wait(40);
  await act("use", 0);
  await wait(2);
  const told = !!state.order?.at;
  for (let i = 0; i < 14; i++) {
    me.setRotation({ x: -80, y: 0 });
    await act("use", 0);
    await wait(2);
  }
  equal([told, !!state.order?.at], [true, true], "beim Festhalten des Horns widerruft er seinen eigenen Befehl (Luftangriff befohlen, danach noch gültig)");
  await wait(20);
  await act("use", 0);
  await wait(4);
  equal(!!state.order, false, "neu gedrückt ruft er ihn zurück");
  dragon.remove();
  // Zu jung: ein eigener Satz (fehlte der Text, stünde es im Protokoll)
  const young = giveDragon(me, "earth", 1);
  await wait(34);
  equal(horn(me), "none", "ein Schlüpfling zieht nicht in den Krieg");
  bag.setItem(0, undefined);
  young.remove();
}, { seconds: 60 });

// Vor einem Netherportal steigt man ab, und bis man drüben ist, vergeht mehr als die zehn Sekunden von früher. Wer ihn aber sitzen ließ, will ihn hierbehalten.
for (const [mode, name, comes] of [[FOLLOW, "folgt", true], [SIT, "sitzt", false]]) {
  probe(`Drachen: zu Fuß durchs Portal, er ${name}`, async ({ ok, equal, player, dimension, at, wait }) => {
    const { me } = await player(), nether = world.getDimension("minecraft:nether"), dragon = giveDragon(me, "nature", 4), { id } = dragon;
    try {
      await withLoaded(nether, { x0: 384, z0: 384, x1: 416, z1: 416 }, async () => {
        const there = (await platform(nether, { x: 400, y: 60, z: 400, size: 12 })).at;
        dragon.teleport({ x: 0.5, y: at.y, z: 0.5 });
        await wait(2);
        mountUp(dragon, me);
        await wait(8);
        if (!ok(mountOf(dragon), "er sitzt nicht auf")) return;
        dragon.getComponent("minecraft:rideable").ejectRiders();
        await wait(10);
        command(stateOf(dragon), mode);
        await wait(290);
        me.teleport(there, { dimension: nether });
        await wait(90);
        equal(world.getEntity(id)?.dimension.id === nether.id, comes, "fünfzehn Sekunden nach dem Absteigen: Er ist mit drüben");
      }, "probe");
    } finally {
      me.teleport(at, { dimension });
      world.getEntity(id)?.remove();
    }
  }, { seconds: 60 });
}

probe("Drachen: das Ei auf dem Nest", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), found = {};
  const young = () => dimension.getEntities({ location: at, maxDistance: 20, type: "kingdomsatwar:fire_dragon" });
  for (const x of [-3, 4]) dimension.setBlockType({ x: x + 1, y: at.y - 1, z: 5 }, "minecraft:magma");
  // Nach dem Sieg legt es der Boss hin
  const nest = dimension.getBlock({ x: -3, y: at.y, z: 5 });
  dragonBoss("fire", { attacks: {} }).death.end({ arena: { x: -3, y: at.y, z: 5 }, dimension, sound() {} }, []);
  await wait(2);
  found.nest = nest.typeId;
  for (let i = 0; i < 6 && young().length < 1; i++) {
    brood(1e6);
    await wait(3);
  }
  equal([found.nest, young().length], ["kingdomsatwar:fire_dragon_egg", 1], "es liegt dort, und daraus schlüpft er");
  // Eines aus einer älteren Welt, das niemand kennt: Sobald er es anfasst und liest, es gefalle ihm hier, stimmt es auch
  const old = dimension.getBlock({ x: 4, y: at.y, z: 5 });
  old.setType("kingdomsatwar:fire_dragon_egg");
  brood(1e6);
  const alone = old.permutation.getState("kaw:hatch");
  tellPlace(me, old);
  brood(1e6);
  ok(old.permutation.getState("kaw:hatch") > alone, `angetippt brütet es nicht (${alone} → ${old.permutation.getState("kaw:hatch")})`);
  old.setType("minecraft:air");
  for (const e of young()) {
    ok(alive(e) && stateOf(e).saved.owner === me.id, "der Schlüpfling gehört nicht ihm");
    e.remove();
  }
  for (const x of [-3, 4]) dimension.setBlockType({ x: x + 1, y: at.y - 1, z: 5 }, "minecraft:stone");
}, { seconds: 30 });
