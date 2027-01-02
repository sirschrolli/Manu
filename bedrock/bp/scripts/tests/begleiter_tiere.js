// Probe: jedes zähmbare Tier einmal mit dem richtigen Futter gewinnen, sitzen und folgen lassen, heilen – und was es Besonderes kann.
import { EquipmentSlot, ItemStack, world } from "@minecraft/server";
import { hasPose } from "../core/body.js";
import { on } from "../core/bus.js";
import { alive, health } from "../core/combat.js";
import { probe } from "./lib/probe.js";
import { companionsOf, ownerId } from "../companions/bond.js";
import { creatureOf } from "../companions/creatures.js";
import { pretend } from "../companions/inputs.js";
import { FOLLOW, SIT, modeOf, order, petOf, tame } from "../companions/pets.js";
import { keepWatch } from "../companions/beasts/owl.js";
import { scout } from "../companions/beasts/raven.js";
import { dig, rollFind } from "../companions/beasts/fox.js";
import { findSpot, hunt as searchTruffle } from "../companions/beasts/truffle_pig.js";
import { mend } from "../companions/beasts/mushroomling.js";
import { rise } from "../companions/beasts/mimic.js";
import { giveBone } from "../companions/beasts/vanilla.js";
import { revealed } from "../hero/marks.js";
import { CAMPED, poster, save, store } from "../war/bounty/gangs.js";

const say = (...x) => console.warn("[KAW] Tiere:", ...x.map(v => (typeof v === "string" ? v : JSON.stringify(v, (k, n) => (typeof n === "number" ? Math.round(n * 100) / 100 : n)))));
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const feats = [];
on("feat", ({ id }) => feats.push(id));

const KINDS = [
  ["raven", "gold_nugget", { sneak: true, health: 12, flies: true }], ["owl", "rabbit", { sneak: true, health: 16, flies: true }], ["carrier_pigeon", "wheat_seeds", { sneak: true, health: 10, flies: true }],
  ["griffin", "rabbit", { sneak: true, health: 50, flies: true, rest: "rest" }], ["fox", "chicken", { sneak: true, health: 20, id: "minecraft:fox", rest: null }], ["bloodhound", "beef", { health: 32 }],
  ["truffle_pig", "brown_mushroom", { health: 14, stands: true }], ["snow_leopard", "mutton", { health: 36, rest: "lie" }], ["ember_salamander", "magma_cream", { health: 12, rest: "bask" }],
  ["mushroomling", "red_mushroom", { health: 10, rest: "hide" }],
];

probe("Tiere zähmen", async ({ ok, equal, player, dimension, at, wait }) => {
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
  const sneak = async value => {
    me.isSneaking = value;
    await wait(2);
  };
  // ---- Gewinnen: mit dem richtigen Futter, Scheue nur geduckt
  const herd = [];
  for (const [n, [name, food, want]] of KINDS.entries()) {
    const id = want.id ?? `kingdomsatwar:${name}`, rest = want.rest === undefined ? "sit" : want.rest, spot = { x: 0.5, y: at.y, z: 2.3 };
    me.teleport({ x: 0.5, y: at.y, z: 0.5 });
    await sneak(!!want.sneak);
    const beast = dimension.spawnEntity(id, spot);
    beast.triggerEvent("minecraft:ageable_grow_up");
    await wait(3);
    const state = petOf(beast), wild = health(beast).effectiveMax, tap = async () => {
      await act("lookAtEntity", beast.id);
      await act("interactEntity", beast.id);
      await wait(3);
    };
    if (name === "raven" || name === "fox") {                                // aufrecht scheut er
      await sneak(false);
      hold(food, 5);
      await tap();
      ok(bag.getItem(0)?.amount === 5 && ownerId(beast) === undefined, `${name}: scheut nicht vor dem, der aufrecht steht`);
      if (want.flies) ok(state.air && hasPose(beast, "fly"), `${name}: fliegt nicht auf`);
      await sneak(true);
      await wait(3);
      if (state.air) {
        beast.teleport(spot);
        state.airBudget = 0;
        state.spot = spot;
        ok(await until(() => !state.air, 120), `${name}: landet nicht`);
      }
    }
    let bites = 0;
    for (; bites < 60 && ownerId(beast) === undefined; bites++) {
      if (!bag.getItem(0) || bag.getItem(0).amount < 2) hold(food, 60);
      if (state.air || flat(beast.location, me.location) > 3) beast.teleport(spot);
      await tap();
      await wait(1);
    }
    if (!ok(ownerId(beast) === me.id, `${name}: nach ${bites} Bissen noch wild`)) {
      beast.remove();
      continue;
    }
    await wait(3);
    equal(health(beast).effectiveMax, want.health, `${name}: Leben gezähmt (wild ${wild})`);
    ok(health(beast).currentValue >= want.health - 0.1, `${name}: nicht bei vollem Leben ${health(beast).currentValue}`);
    ok(companionsOf(me).some(([key]) => key === beast.id) && beast.hasComponent("minecraft:is_tamed"), `${name}: fehlt im Buch der Gefährten oder ist nicht „zahm“`);
    equal(modeOf(beast), want.stands ? FOLLOW : SIT, `${name}: nach dem Zähmen`);
    if (rest && !want.stands) ok(hasPose(beast, rest), `${name}: Haltung ${rest}`);
    await sneak(false);
    health(beast).setCurrentValue(want.health - 5);                          // verletzt: Futter heilt
    hold(food, 7);
    await tap();
    ok(health(beast).currentValue > want.health - 5 && bag.getItem(0)?.amount === 6, `${name}: Futter heilt nicht (${health(beast).currentValue}, ${bag.getItem(0)?.amount})`);
    hold();
    await wait(4);
    const before = modeOf(beast);
    await tap();
    equal(modeOf(beast), before === SIT ? FOLLOW : SIT, `${name}: Antippen schaltet um`);
    // Am Handy ist ein Tipp ein Schlag – beim eigenen Tier gilt er als Antippen
    const unhurt = health(beast).currentValue;
    pretend(me, { touch: true });
    await wait(6);
    await act("attack", beast.id);
    await wait(4);
    pretend(me);
    equal([modeOf(beast), health(beast).currentValue], [before, unhurt], `${name}: ein Tipp am Handy`);
    order(state, SIT);
    beast.teleport({ x: -14.5 + n * 3, y: at.y, z: -12.5 });
    herd.push({ name, beast, state });
    say(name, `zahm nach ${bites} Bissen, Leben ${wild} -> ${want.health}`);
  }
  // ---- Alle zugleich: sitzen bleiben, dann mitkommen
  await wait(10);
  for (const one of herd) one.sat = { ...one.beast.location };
  me.teleport({ x: 0.5, y: at.y, z: 12.5 });
  await wait(40);
  for (const { name, beast, sat } of herd) ok(beast.isValid && flat(sat, beast.location) < 0.8, `${name}: bleibt nicht sitzen (${beast.isValid ? flat(sat, beast.location).toFixed(2) : "weg"})`);
  for (const { state } of herd) order(state, FOLLOW);
  const here = ({ beast, state }) => beast.isValid && flat(me.location, beast.location) < 10.5 && !state.air;             // (näher als zehn Blöcke gilt als „bei ihm“)
  await until(() => herd.every(here), 260);
  for (const one of herd) ok(here(one), `${one.name}: folgt nicht (${one.beast.isValid ? flat(me.location, one.beast.location).toFixed(1) : "weg"}${one.state.air ? ", in der Luft" : ""})`);
  for (const { beast } of herd) if (beast.isValid) beast.remove();
}, { seconds: 90 });

probe("Gaben der Begleiter", async ({ ok, equal, player, dimension, at, wait }) => {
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
  const mine = async (id, spot, mode = FOLLOW) => {
    const beast = dimension.spawnEntity(id, spot);
    beast.triggerEvent("minecraft:ageable_grow_up");
    await wait(2);
    tame(petOf(beast), me, mode);
    await wait(2);
    return { beast, state: petOf(beast) };
  };
  const count = id => {
    let n = 0;
    for (let i = 0; i < bag.size; i++) if (bag.getItem(i)?.typeId === id) n += bag.getItem(i).amount;
    return n;
  };
  const block = (x, y, z, id) => dimension.setBlockType({ x, y: at.y + y, z }, `minecraft:${id}`);
  me.teleport({ x: 0.5, y: at.y, z: 0.5 });
  // ---- Rabe und Eule
  const raven = await mine("kingdomsatwar:raven", { x: 2.5, y: at.y, z: 0.5 });
  const zombie = dimension.spawnEntity("minecraft:husk", { x: 10.5, y: at.y, z: 0.5 });          // (ein Zombie verbrennt bei Tag)
  await wait(2);
  equal(scout(raven.state, me), 1, "Rabe: zeigt den Zombie");
  await wait(1);
  ok(revealed(me, zombie), "Rabe: kein Leuchtzeichen");
  const owl = await mine("kingdomsatwar:owl", { x: 2.5, y: at.y, z: 2.5 });
  ok(keepWatch(owl.state, me, true) && (me.getEffect("night_vision")?.duration ?? 0) > 380, "Eule: keine Nachtsicht");
  // beide helfen: wen ihr Herr schlägt, den fliegen sie an
  zombie.teleport({ x: 0.5, y: at.y, z: 3 });
  const full = health(zombie).currentValue;
  await act("lookAtEntity", zombie.id);
  await act("attack", zombie.id);
  ok(await until(() => raven.state.foe?.id === zombie.id && owl.state.foe?.id === zombie.id, 20, 2), `Vögel: helfen nicht im Kampf (${[raven, owl].map(b => `${b.state.foe?.typeId} ${b.beast.getProperty("kingdomsatwar:mode")} ${b.state.air}`)}, Leben ${health(zombie).currentValue} von ${full}, ${JSON.stringify(zombie.location)})`);
  const life = health(zombie).currentValue;
  zombie.addEffect("slowness", 400, { amplifier: 6 });
  me.teleport({ x: -8.5, y: at.y, z: 0.5 });
  await until(() => !alive(zombie) || health(zombie).currentValue <= life - 5, 120);
  ok(!alive(zombie) || health(zombie).currentValue <= life - 5, `Vögel: hacken nicht (${alive(zombie) ? health(zombie).currentValue : 0} von ${life})`);
  for (const e of [zombie, raven.beast, owl.beast]) if (e.isValid) e.remove();
  // ---- Fuchs: gräbt etwas aus und bringt es
  for (let x = -4; x <= 4; x++) for (let z = -4; z <= 4; z++) block(x, -1, z, "grass_block");
  me.teleport({ x: 3.5, y: at.y, z: 0.5 });
  const fox = await mine("minecraft:fox", { x: -2.5, y: at.y, z: 0.5 });
  bag.clearAll();
  const items = () => dimension.getEntities({ location: at, maxDistance: 20, type: "minecraft:item" });
  dig(fox.state);
  ok(await until(() => items().length > 0 || [...Array(9).keys()].some(i => bag.getItem(i)), 200), "Fuchs: bringt nichts");
  say("Fund des Fuchses", bag.getItem(0)?.typeId ?? items()[0]?.getComponent("minecraft:item").itemStack.typeId);
  ok(rollFind().startsWith("minecraft:"), "Fuchs: Fundliste");
  fox.beast.remove();
  // ---- Trüffelschwein: am Fuß eines Baums
  for (let y = 0; y < 4; y++) block(-2, y, 2, "oak_log");
  block(-2, 4, 2, "oak_leaves");
  const pig = await mine("kingdomsatwar:truffle_pig", { x: 1.5, y: at.y, z: 0.5 });
  ok(!!findSpot(pig.beast), "Trüffelschwein: findet keinen Platz am Baum");
  searchTruffle(pig.state);
  const truffles = () => count("kingdomsatwar:truffle") + items().filter(e => e.getComponent("minecraft:item").itemStack.typeId === "kingdomsatwar:truffle").length;
  ok(await until(() => truffles() > 0, 260), "Trüffelschwein: keine Trüffel");
  ok(feats.includes("adventure/truffle_find"), "Trüffelschwein: Fortschritt fehlt");
  ok([[-3, 2], [-1, 2], [-2, 1], [-2, 3]].some(([x, z]) => dimension.getBlock({ x, y: at.y - 1, z }).typeId === "minecraft:dirt_with_roots"), "Trüffelschwein: keine Wurzelerde");
  pig.beast.remove();
  for (let y = 0; y < 5; y++) block(-2, y, 2, "air");
  // ---- Pilzling: heilt seinen verwundeten Herrn
  const mush = await mine("kingdomsatwar:mushroomling", { x: 3.5, y: at.y, z: 2.5 });
  health(me).setCurrentValue(7);
  ok(mend(mush.state, me) && !!me.getEffect("regeneration"), "Pilzling: heilt nicht");
  health(me).setCurrentValue(20);
  mush.beast.remove();
  // ---- Bluthund: vom Steckbrief zum Lager
  const hound = await mine("kingdomsatwar:bloodhound", { x: -13.5, y: at.y, z: -11.5 });
  me.teleport({ x: -13.5, y: at.y, z: -13.5 });
  // (eine Bande, deren Lager schon steht; als ihr Hauptmann gilt solange der Hund, sonst stellt das Heer ihr bald einen neuen hin)
  const gang = { id: 9001, s: CAMPED, first: "Rolf", epithet: 0, face: 0, x: 14, y: at.y, z: 14, reward: 1, loot: 0, captain: hound.beast.id };
  store.data.gangs[gang.id] = gang;
  bag.setItem(me.selectedSlotIndex, poster(gang));
  await wait(4);
  await act("lookAtEntity", hound.beast.id);
  await act("interactEntity", hound.beast.id);
  await wait(3);
  ok(hasPose(hound.beast, "trail") && feats.includes("adventure/bloodhound_trail"), "Bluthund: nimmt die Fährte nicht auf");
  let far = 0;
  for (let i = 0; i < 60 && hasPose(hound.beast, "trail"); i++) {
    await wait(5);
    far = Math.max(far, flat(hound.beast.location, { x: -13.5, z: -11.5 }));
    if (flat(me.location, hound.beast.location) > 9) me.teleport({ x: hound.beast.location.x - 3, y: at.y, z: hound.beast.location.z - 3 });
  }
  ok(feats.includes("adventure/bloodhound_camp"), `Bluthund: findet das Lager nicht (lief ${far.toFixed(1)} Blöcke)`);
  say("Bluthund lief", far);
  delete store.data.gangs[gang.id];
  save();
  hound.beast.remove();
  hold();
  // ---- Wolf: zehn bis zwanzig Knochen (seit Java 1.1), dann steht er im Buch der Gefährten
  const wolf = dimension.spawnEntity("minecraft:wolf", { x: -11.5, y: at.y, z: -13.5 });
  wolf.triggerEvent("minecraft:ageable_grow_up");
  wolf.addEffect("slowness", 600, { amplifier: 10 });
  await wait(3);
  me.teleport({ x: -13.5, y: at.y, z: -13.5 });
  hold("minecraft:bone", 26);
  let bones = 0;
  // (ein simulierter Spieler tippt nur auf dem Weg des Spiels: Dort zähmt schon jeder dritte Knochen)
  for (; bones < 24 && !wolf.hasComponent("minecraft:is_tamed"); bones++) {
    giveBone(wolf, me);
    await wait(3);
  }
  ok(wolf.hasComponent("minecraft:is_tamed") && bones >= 10 && bones <= 20 && count("minecraft:bone") === 26 - bones, `Wolf: nach ${bones} Knochen ${wolf.hasComponent("minecraft:is_tamed") ? "zahm" : "wild"}, übrig ${count("minecraft:bone")}`);
  ok(ownerId(wolf) === me.id && companionsOf(me).some(([key]) => key === wolf.id), "Wolf: steht nicht bei den Gefährten");
  wolf.remove();
  hold();
  // ---- Schneeleopard: beschleicht eine Ziege und springt; Glutsalamander: brennender Biss
  me.teleport({ x: 14.5, y: at.y, z: -14.5 });
  const leopard = dimension.spawnEntity("kingdomsatwar:snow_leopard", { x: -12.5, y: at.y, z: 0.5 });
  leopard.triggerEvent("minecraft:ageable_grow_up");
  const goat = dimension.spawnEntity("minecraft:goat", { x: -1.5, y: at.y, z: 0.5 });
  goat.triggerEvent("minecraft:ageable_grow_up");
  await wait(2);
  leopard.setDynamicProperty("kaw:hungry_at", 0);
  let crept = false, leapt = false;
  for (let i = 0; i < 160 && alive(goat); i++) {
    await wait(1);
    crept ||= hasPose(leopard, "stalk");
    leapt ||= leopard.getVelocity().y > 0.3;
  }
  ok(crept && leapt && !alive(goat), `Schneeleopard: geschlichen ${crept}, gesprungen ${leapt}, Ziege ${alive(goat) ? health(goat).currentValue : "tot"}`);
  leopard.remove();
  if (goat.isValid) goat.remove();
  me.teleport({ x: 0.5, y: at.y, z: 0.5 });
  const ember = await mine("kingdomsatwar:ember_salamander", { x: 2.5, y: at.y, z: 0.5 });
  const husk = dimension.spawnEntity("minecraft:husk", { x: 0.5, y: at.y, z: 3 });
  await wait(2);
  await act("lookAtEntity", husk.id);
  await act("attack", husk.id);
  ok(await until(() => !!husk.getComponent("minecraft:onfire"), 100), "Glutsalamander: sein Biss brennt nicht");
  ember.beast.remove();
  husk.remove();
  // ---- Mimik
  const mimic = dimension.spawnEntity("kingdomsatwar:mimic", { x: 0.7, y: at.y, z: 3.3 });
  await wait(4);
  equal([mimic.getProperty("kingdomsatwar:awake"), mimic.location.x, mimic.location.z, Math.abs(mimic.getRotation().y) % 90], [0, 0.5, 3.5, 0], "Mimik: steht nicht wie eine Truhe");
  me.teleport({ x: 0.5, y: at.y, z: 2.1 });
  health(me).setCurrentValue(20);
  ok(await until(() => mimic.getProperty("kingdomsatwar:awake") === 1 && health(me).currentValue < 20, 80), "Mimik: beißt nicht, wer neben ihr steht");
  const biter = petOf(mimic);
  hold("minecraft:gold_ingot", 60);
  for (let i = 0; i < 40 && ownerId(mimic) === undefined; i++) {
    health(me).setCurrentValue(20);
    me.teleport({ x: mimic.location.x, y: at.y, z: mimic.location.z - 1.6 });
    await act("lookAtEntity", mimic.id);
    await act("interactEntity", mimic.id);
    await wait(4);
  }
  ok(ownerId(mimic) === me.id && feats.includes("adventure/mimic_tame"), "Mimik: wird nicht zahm");
  await wait(3);
  equal(mimic.getComponent("minecraft:inventory")?.container?.size, 27, "Mimik: Platz in ihrem Bauch");
  mimic.getComponent("minecraft:inventory")?.container?.addItem(new ItemStack("minecraft:diamond", 3));
  order(biter, SIT);
  await wait(3);
  equal(mimic.getProperty("kingdomsatwar:awake"), 0, "Mimik: wartet nicht als Truhe");
  bag.clearAll();
  mimic.kill();
  await wait(25);
  const left = items().filter(e => e.getComponent("minecraft:item").itemStack.typeId === "minecraft:diamond").reduce((n, e) => n + e.getComponent("minecraft:item").itemStack.amount, 0) + count("minecraft:diamond");
  equal(left, 3, "Mimik: gibt ihren Inhalt nicht heraus");
  const cursed = rise(dimension, { x: 5, y: at.y, z: 5 }, { loot: "loot_tables/chests/simple_dungeon.json", victim: me });
  await wait(2);
  ok(cursed.getProperty("kingdomsatwar:awake") === 1, "Mimik: die verfluchte Truhe schläft");
  for (const e of items()) e.remove();
  cursed.kill();
  await wait(25);
  ok(items().length > 0, "Mimik: keine Beute aus der verfluchten Truhe");
}, { seconds: 90 });

// Am Handy ist ein Tipp ein Schlag: Auf Leute ohne Waffe in der Hand gilt er als Ansprechen, mit dem Schwert bleibt er ein Schlag.
probe("Handy: Leute antippen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container, spoken = [];
  const listen = world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => void (/^kaw:(talk|touch|tap)$/.test(eventId) && entity.isValid && spoken.push(entity.id)));
  const people = [];
  me.selectedSlotIndex = 0;
  try {
    for (const [i, kind] of ["citizen", "priest", "traveler"].entries()) {
      const one = dimension.spawnEntity(`kingdomsatwar:${kind}`, { x: at.x + 2.5, y: at.y, z: at.z + i * 4 - 4 });
      people.push(one);
      one.addEffect("slowness", 600, { amplifier: 10 });
      await wait(3);
      me.teleport({ x: at.x + 0.5, y: at.y, z: one.location.z });
      bag.setItem(0, undefined);
      pretend(me, { touch: true });
      await wait(14);                                                        // (gleich nach dem Versetzen schlägt ein simulierter Spieler ins Leere)
      const life = health(one).currentValue;
      await act("attack", one.id);
      await wait(4);
      equal([spoken.filter(id => id === one.id).length, health(one).currentValue], [1, life], `${kind}: ein Tipp spricht an und verletzt nicht`);
      await wait(8);
      bag.setItem(0, new ItemStack("minecraft:iron_sword"));
      await act("attack", one.id);
      await wait(4);
      ok(!one.isValid || health(one).currentValue < life || spoken.filter(id => id === one.id).length === 1, `${kind}: mit dem Schwert ist es kein Ansprechen`);
      pretend(me);
      await wait(4);
      await act("attack", one.id);
      await wait(2);
    }
  } finally {
    world.afterEvents.dataDrivenEntityTrigger.unsubscribe(listen);
    pretend(me);
    bag.setItem(0, undefined);
    for (const one of people) if (one.isValid) one.remove();
  }
}, { seconds: 30 });

