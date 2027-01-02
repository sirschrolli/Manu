// Probe: ein Drachenleben – Ei, Schlüpfen, Wachsen, Befehle, Panzer, Reiten, 100 Blöcke Flug, Odem, Landen, Absteigen, Kampf, Horn, Rufen.
import { BlockVolume, InputPermissionCategory, ItemStack, world } from "@minecraft/server";
import { answer, ask, on } from "../core/bus.js";
import { alive, health } from "../core/combat.js";
import { answers, probe } from "./lib/probe.js";
import { giveDragon } from "../companions/admin.js";
import { call, companionsOf, note, openCompanions, ownerId } from "../companions/bond.js";
import { pretend } from "../companions/inputs.js";
import { command, growthShare } from "../companions/dragon/index.js";
import { FOLLOW, ROAM, SIT, flies, stateOf } from "../companions/dragon/data.js";
import { advance, canIncubate, rememberEgg } from "../companions/dragon/egg.js";
import { warDragons } from "../companions/dragon/war.js";
import { mountOf } from "../companions/ride.js";

const say = (...x) => console.warn("[KAW] Drache:", ...x.map(v => (typeof v === "string" ? v : JSON.stringify(v, (k, n) => (typeof n === "number" ? Math.round(n * 100) / 100 : n)))));
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);

const news = [];
for (const name of ["tamed", "rode", "dragon_hatched", "dragon_grew"]) on(name, data => news.push([name, data.player?.id]));

probe("Drachen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container;
  const hold = (id, n = 1) => {
    me.selectedSlotIndex = 0;
    bag.setItem(0, id ? new ItemStack(id, n) : undefined);
  };
  const until = async (test, ticks, step = 5) => {
    for (let i = 0; i < ticks; i += step) {
      if (test()) return true;
      await wait(step);
    }
    return !!test();
  };
  // ---- Ei: nur am richtigen Ort
  const spot = { x: 3, y: at.y, z: 3 };
  dimension.setBlockType(spot, "kingdomsatwar:fire_dragon_egg");
  const block = dimension.getBlock(spot);
  rememberEgg(block);
  ok(!canIncubate(block), "Feuerei brütet ohne Wärme");
  dimension.setBlockType({ x: 4, y: at.y, z: 3 }, "minecraft:magma");
  ok(canIncubate(block), "Feuerei brütet neben Magma nicht");
  for (let i = 0; i < 4; i++) advance(dimension.getBlock(spot));
  await wait(6);
  dimension.setBlockType({ x: 4, y: at.y, z: 3 }, "minecraft:air");
  const dragon = dimension.getEntities({ location: spot, maxDistance: 4, type: "kingdomsatwar:fire_dragon" })[0];
  if (!ok(!!dragon, "Drache geschlüpft")) return;
  const state = stateOf(dragon);
  equal(ownerId(dragon), me.id, "gehört dem Zeugen");
  equal(ask("owner", { entity: dragon }), me.id, "der Bus kennt den Herrn");
  ok(["tamed", "dragon_hatched"].every(name => news.some(([n, id]) => n === name && id === me.id)), `Schlüpfen und Zähmen angesagt (${news.map(n => n[0])})`);
  equal(dragon.getComponent("minecraft:health").effectiveMax, 16, "Leben des Schlüpflings");
  ok(Math.abs(dragon.getAABB().extent.x - 0.308) < 0.02, `Größe des Schlüpflings ${dragon.getAABB().extent.x}`);
  ok(companionsOf(me).some(([id]) => id === dragon.id), "steht im Buch der Gefährten");
  // ---- Füttern
  dragon.getComponent("minecraft:health").setCurrentValue(5);
  hold("kingdomsatwar:dragon_food", 10);
  me.teleport({ x: dragon.location.x, y: at.y, z: dragon.location.z - 2 });
  await wait(3);
  await act("lookAtEntity", dragon.id);
  await act("interactEntity", dragon.id);
  await wait(4);
  equal(bag.getItem(0)?.amount, 9, "Futter verbraucht");
  equal(dragon.getComponent("minecraft:health").currentValue, 9, "Futter heilt ein Viertel");
  ok(state.saved.growth >= 3000, `Futter lässt wachsen ${state.saved.growth}`);
  // ---- Befehle (klein: einfach antippen)
  hold();
  await wait(2);
  equal(state.saved.mode, FOLLOW, "folgt");
  await act("interactEntity", dragon.id);
  await wait(3);
  equal([state.saved.mode, dragon.getProperty("kingdomsatwar:mode")], [SIT, 1], "sitzt nach dem Antippen");
  const sat = { ...dragon.location };
  me.teleport({ x: -12, y: at.y, z: -12 });
  await wait(60);
  ok(flat(sat, dragon.location) < 0.6, `sitzt still (${flat(sat, dragon.location).toFixed(2)})`);
  command(state, FOLLOW);
  ok(await until(() => flat(me.location, dragon.location) < 7, 160), `folgt zu Fuß (${flat(me.location, dragon.location).toFixed(1)})`);
  // ---- Wachsen: ein Tick vor jeder Stufe
  const sizes = [];
  for (const [ticks, stage] of [[24000, 2], [36000, 3], [48000, 4]]) {
    state.saved.growth = ticks - 1;
    ok(await until(() => state.saved.stage === stage, 40, 2), `Stufe ${stage}`);
    await wait(4);
    sizes.push([Math.round(dragon.getAABB().extent.y * 20) / 10, dragon.getComponent("minecraft:health").currentValue]);
  }
  equal(sizes, [[1, 36], [1.5, 70], [2.1, 140]], "Größe und Leben der Stufen");
  equal(Math.floor(growthShare(state) * 100), 0, "wächst weiter");
  // ---- Panzer
  hold("kingdomsatwar:steel_dragon_armor");
  me.teleport({ x: dragon.location.x, y: at.y, z: dragon.location.z - 3 });
  await wait(3);
  await act("lookAtEntity", dragon.id);
  await act("interactEntity", dragon.id);
  await wait(4);
  equal([dragon.getProperty("kingdomsatwar:armor"), bag.getItem(0)?.typeId], [1, undefined], "Panzer angelegt");
  const before = dragon.getComponent("minecraft:health").currentValue;
  dragon.applyDamage(10, { cause: "entityAttack" });
  await wait(2);
  const lost = before - dragon.getComponent("minecraft:health").currentValue;
  ok(Math.abs(lost - 10 * (1 - (19 - 10 / 2.25) / 25)) < 0.15, `Panzer schützt: ${lost} von 10`);
  // ---- Am Handy ist ein Tipp ein Schlag: Beim eigenen Drachen gilt er als Antippen
  const unhurt = health(dragon).currentValue;
  dragon.teleport({ x: 0.5, y: at.y, z: -12 }, { rotation: { x: 0, y: 0 } });
  me.teleport({ x: 0.5, y: at.y, z: -15 });
  pretend(me, { touch: true });
  await wait(12);
  await act("attack", dragon.id);
  ok(await until(() => mountOf(dragon), 20, 2), "am Handy sitzt man mit einem Tipp nicht auf");
  equal(me.getDynamicProperty("kaw:camera_tip"), true, "Tipp für den Blick von hinten");
  equal(health(dragon).currentValue, unhurt, "ein Tipp verletzt den eigenen Drachen");
  dragon.getComponent("minecraft:rideable").ejectRiders();
  await wait(12);
  hold("minecraft:iron_sword");
  await act("attack", dragon.id);
  await wait(4);
  equal([health(dragon).currentValue, !!mountOf(dragon)], [unhurt, false], "auch mit dem Schwert in der Hand geschieht ihm nichts");
  hold();
  pretend(me);
  await wait(4);
  // ---- Aufsitzen, abheben, fliegen
  dragon.teleport({ x: 0.5, y: at.y, z: -12 }, { rotation: { x: 0, y: 0 } });
  me.teleport({ x: 0.5, y: at.y, z: -15 });
  await wait(4);
  await act("interactEntity", dragon.id);
  await wait(4);
  if (!ok(me.getComponent("minecraft:riding")?.entityRidingOn.id === dragon.id, "aufgesessen")) return;
  equal(state.lage, "ridden", "Lage am Boden");
  ok(await until(() => news.some(([n, id]) => n === "rode" && id === me.id), 24, 2), "Aufsitzen angesagt");
  me.setRotation({ x: 0, y: 0 });
  await act("walk", 0, 1, 1);
  await wait(10);
  say("Galopp", dragon.getVelocity(), "Sitz", { y: me.location.y - dragon.location.y, z: me.location.z - dragon.location.z });
  pretend(me, { jump: true });
  await wait(3);
  equal([state.lage, dragon.getProperty("kingdomsatwar:flying")], ["ridden_air", true], "hebt ab");
  ok(!me.inputPermissions.isPermissionCategoryEnabled(InputPermissionCategory.Dismount), "in der Luft kein Absteigen aus Versehen");
  pretend(me, { forward: 1 });
  const start = { ...dragon.location };
  let ticks = 0, top = 0;
  for (; ticks < 260 && flat(start, dragon.location) < 100; ticks++) {
    me.setRotation({ x: ticks < 50 ? -18 : 0, y: 0 });
    await wait(1);
    top = Math.max(top, Math.hypot(...Object.values(dragon.getVelocity())));
  }
  say("100 Blöcke in Ticks", ticks, "schnellster Tick", top, "Höhe", dragon.location.y - start.y);
  ok(flat(start, dragon.location) >= 100, `100 Blöcke geflogen (${flat(start, dragon.location).toFixed(0)})`);
  ok(me.getComponent("minecraft:riding"), "sitzt nach 100 Blöcken noch im Sattel");
  // ---- Odem im Sattel: ein Schwein neun Blöcke voraus (zurück über der Platte)
  await act("stop");
  pretend(me, {});
  dragon.teleport({ x: 0.5, y: at.y + 1.2, z: -10 }, { rotation: { x: 0, y: 0 } });
  await wait(12);
  dimension.runCommand(`fill -1 ${at.y + 1} -2 1 ${at.y + 1} 0 stone`);
  const pig = dimension.spawnEntity("minecraft:pig", { x: 0.5, y: at.y + 2, z: -1 });
  me.setRotation({ x: 0, y: 0 });
  await wait(3);
  await act("attack");
  await wait(3);
  ok(state.breath > 0 && dragon.getProperty("kingdomsatwar:breath"), `Odem durch einen Schlag in die Luft (${state.lage})`);
  await wait(22);
  ok(!alive(pig) || pig.getComponent("minecraft:health").currentValue < 8, `Odem trifft (${alive(pig) ? pig.getComponent("minecraft:health").currentValue : "tot"})`);
  if (pig.isValid) pig.remove();
  // ---- Am Handy: ohne Schlagen, allein durch den Blick auf einen Feind
  ok(await until(() => !state.breath && !state.cooldown, 200), "der Odem ist wieder bereit");
  dragon.teleport({ x: 0.5, y: at.y + 1.2, z: -10 }, { rotation: { x: 0, y: 0 } });
  const husk = dimension.spawnEntity("minecraft:husk", { x: 0.5, y: at.y + 2, z: -1 });
  husk.addEffect("slowness", 400, { amplifier: 10 });                        // (er soll stehen bleiben: Hinter der Mauer sähe ihn niemand)
  await wait(20);
  ok(!state.breath, "am Bildschirm mit Knöpfen speit er nicht von selbst");
  pretend(me, { touch: true });
  const lookAt = () => { const from = me.getHeadLocation(), to = husk.isValid ? husk.getHeadLocation() : from; me.setRotation({ x: -Math.atan2(to.y - from.y, Math.hypot(to.x - from.x, to.z - from.z)) * 57.3, y: -Math.atan2(to.x - from.x, to.z - from.z) * 57.3 }); };
  const spat = await until(() => (lookAt(), state.breath > 0), 40, 2);
  ok(spat, `am Handy speit er, sobald der Reiter einen Feind ansieht (${state.lage}, Pause ${state.cooldown}, Feind ${husk.isValid ? JSON.stringify(husk.location) : "fort"}, Auge ${JSON.stringify(me.getHeadLocation())}, Blick ${JSON.stringify(me.getViewDirection())}, sieht ${me.getEntitiesFromViewDirection({ maxDistance: 24 }).map(({ entity }) => entity.typeId)})`);
  pretend(me, {});
  await wait(10);
  if (husk.isValid) husk.remove();
  dimension.runCommand(`fill -1 ${at.y + 1} -2 1 ${at.y + 1} 0 air`);
  // ---- Sinken und landen (zurück über der Platte)
  dragon.teleport({ x: 0.5, y: at.y + 10, z: 0.5 });
  await wait(2);
  pretend(me, { sneak: true });
  const landed = await until(() => state.lage === "ridden", 120, 2);
  ok(me.inputPermissions.isPermissionCategoryEnabled(InputPermissionCategory.Dismount), "am Boden kann man absteigen");
  ok(landed, `sinkt und landet (${state.lage}, Höhe ${(dragon.location.y - at.y).toFixed(1)})`);
  pretend(me);
  await wait(3);
  // ---- Absteigen in der Luft: sanft
  pretend(me, { jump: true });
  await wait(3);
  pretend(me);
  dragon.teleport({ x: 0.5, y: at.y + 11, z: 0.5 });
  await wait(2);
  dragon.getComponent("minecraft:rideable").ejectRiders();
  await wait(8);
  ok(!mountOf(dragon) && !!me.getEffect("slow_falling"), "fällt sanft");
  ok(await until(() => me.isOnGround, 200), "Reiter wieder am Boden");
  await wait(3);
  equal(me.getComponent("minecraft:health").currentValue, 20, "ohne Schaden");
  ok(await until(() => !flies(state), 300, 5), `Drache landet neben seinem Herrn (${state.lage}, ${flat(me.location, dragon.location).toFixed(1)} Blöcke)`);
  say("gelandet neben dem Herrn", flat(me.location, dragon.location), dragon.location);
  // ---- Kampf: ein Zombie greift an
  const zombie = dimension.spawnEntity("minecraft:zombie", { x: me.location.x + 5, y: at.y, z: me.location.z });
  zombie.addEffect("fire_resistance", 2000);
  ok(await until(() => !alive(zombie), 300), "Drache besiegt den Zombie");
  // ---- Horn: Angriff auf ein Ziel in der Ferne
  const far = dimension.spawnEntity("minecraft:husk", { x: 13, y: at.y, z: 13 });
  await wait(2);
  equal(warDragons(dimension, me.id, me.location).length, 1, "ein kampffähiger Drache");
  command(state, SIT);
  await wait(2);
  hold("kingdomsatwar:dragon_horn");
  await wait(2);
  me.teleport({ x: -10, y: at.y, z: -10 }, { facingLocation: { x: 13, y: at.y + 1, z: 13 } });
  await wait(2);
  await act("use", 0);
  await wait(4);
  ok(state.order?.target === far.id && flies(state), `Horn: Angriff (${JSON.stringify(state.order?.target)}, ${state.lage})`);
  let high = 0;
  const hit = await until(() => {
    high = Math.max(high, dragon.location.y - at.y);
    return !alive(far);
  }, 500, 2);
  ok(hit, "Sturzflug mit Odem besiegt das Ziel");
  say("Kriegsflug: Höhe", high);
  await until(() => !state.order, 100);
  hold();
  // ---- Rufen aus dem Menü
  command(state, ROAM);
  dragon.teleport({ x: 30, y: at.y + 5, z: 30 });
  await wait(3);
  answers(me, [0, "kaw.begleiter.call"]);
  await openCompanions(me);
  await wait(5);
  ok(flat(me.location, dragon.location) < 9 && state.saved.mode === FOLLOW, `Rufen (${flat(me.location, dragon.location).toFixed(1)})`);
  ok(world.getEntity(dragon.id)?.isValid, "der Drache ist noch da");
  // ---- Schuppenrüstung: voller Satz wirkt, ein Teil weniger nicht
  const worn = me.getComponent("minecraft:equippable");
  for (const [slot, part] of [["Head", "helmet"], ["Chest", "chestplate"], ["Legs", "leggings"], ["Feet", "boots"]]) worn.setEquipment(slot, new ItemStack(`kingdomsatwar:lightning_dragon_scale_${part}`));
  await wait(22);
  equal(me.getEffect("speed")?.amplifier, 1, "Blitzschuppen: große Schnelligkeit");
  worn.setEquipment("Feet", undefined);
  await wait(22);
  ok(!me.getEffect("speed"), "ohne Stiefel endet die Kraft");
  for (const slot of ["Head", "Chest", "Legs"]) worn.setEquipment(slot, undefined);
  // ---- Kompass: Pfeil und Ziel (die Lage der Nester nennt hier die Probe)
  const place = { x: at.x + 500, y: 70, z: at.z };
  answer("locate", ({ id }) => (id === "nature_dragon_lair" ? place : undefined));
  hold("kingdomsatwar:dragon_compass");
  await act("use", 0);
  await wait(12);
  equal(bag.getItem(0)?.getDynamicProperty("kaw:nest"), "nature", "der Kompass sucht das Nest");
  hold();
}, { seconds: 150 });

// Ein Drache sitzt weit fort in nicht geladenem Land, sein Herr ist im Nether: Gerufen kommt er trotzdem.
probe("Drachen: Wiederfinden", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player();
  const areas = world.tickingAreaManager, nether = world.getDimension("minecraft:nether");
  const load = (name, dim, x, y, z) => areas.createTickingArea(name, { dimension: dim, from: { x: x - 16, y, z: z - 16 }, to: { x: x + 16, y, z: z + 16 } });
  const dragon = giveDragon(me, "earth", 4), { id } = dragon, far = { x: 700.5, y: 120, z: 700.5 };
  try {
    await wait(4);
    await load("kaw_probe_fern", dimension, far.x, far.y, far.z);
    command(stateOf(dragon), SIT);
    dragon.teleport(far);
    await wait(4);
    const floor = dimension.getTopmostBlock({ x: 700, z: 700 });
    if (floor) dragon.teleport({ x: far.x, y: floor.y + 1, z: far.z });
    await wait(4);
    note(world.getEntity(id));
    areas.removeTickingArea("kaw_probe_fern");
    for (let i = 0; i < 60 && world.getEntity(id)?.isValid; i++) await wait(5);
    ok(!world.getEntity(id)?.isValid, "das Land des Drachen ist noch geladen");
    await load("kaw_probe_nether", nether, 0, 64, 0);
    nether.fillBlocks?.(new BlockVolume({ x: -8, y: 70, z: -8 }, { x: 8, y: 80, z: 8 }), "minecraft:air");
    nether.runCommand("fill -8 69 -8 8 69 8 obsidian");
    me.teleport({ x: 0.5, y: 70, z: 0.5 }, { dimension: nether });
    await wait(10);
    const came = await call(me, id), found = world.getEntity(id);
    ok(came && found?.isValid && found.dimension.id === me.dimension.id && flat(found.location, me.location) < 14, `kommt nicht (${came}, ${found?.isValid ? `${found.dimension.id} ${JSON.stringify(found.location)}` : "fort"}, ich ${me.dimension.id})`);
    await wait(10);
    const again = world.getEntity(id);
    ok(again?.isValid && ownerId(again) === me.id && stateOf(again)?.saved.stage === 4, "ist nicht mehr mein ausgewachsener Drache");
    again?.remove();
  } finally {
    for (const name of ["kaw_probe_fern", "kaw_probe_nether"]) if (areas.hasTickingArea(name)) areas.removeTickingArea(name);
    me.teleport(at, { dimension });
    world.getEntity(id)?.remove();
  }
}, { seconds: 70 });
