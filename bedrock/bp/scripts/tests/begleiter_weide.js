// Probe: Hof- und Wildtiere – Rassen, Milch, Wolle, Lämmer, Sattelschwein; Scheu, Zorn, Jagd, Fischdieb, Falter, Moorschnapper. Dazu die Spielleiter-Einträge.
import { ItemStack, world } from "@minecraft/server";
import { openAdmin } from "../core/admin.js";
import { hasPose } from "../core/body.js";
import { on } from "../core/bus.js";
import { alive, health } from "../core/combat.js";
import { answers, probe } from "./lib/probe.js";
import { ownerId } from "../companions/bond.js";
import { creatureOf } from "../companions/creatures.js";
import { ridingOn } from "../companions/ride.js";
import { stateOf } from "../companions/dragon/data.js";
import { snapHorn } from "../companions/animals/goat.js";
import { DYES, lambColor, woolOf } from "../companions/animals/sheep.js";
import { findPerch } from "../companions/animals/butterfly.js";
import { carriedBy, isStealable, spy } from "../companions/animals/storm_gull.js";

const say = (...x) => console.warn("[KAW] Weide:", ...x.map(v => (typeof v === "string" ? v : JSON.stringify(v, (k, n) => (typeof n === "number" ? Math.round(n * 100) / 100 : n)))));
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z), LOOK = "kingdomsatwar:look";
const born = [], events = [];
on("bred", ({ id }) => born.push(id));
world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => entity.isValid && events.push(`${entity.typeId} ${eventId}`));

/** Handgriffe, die beide Proben brauchen. */
async function helpers({ player, dimension, at, wait }) {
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
  const spawn = async (id, x, z, { baby = false, y = 0 } = {}) => {
    const beast = dimension.spawnEntity(id, { x, y: at.y + y, z });
    if (!baby && !beast.typeId.endsWith("butterfly")) beast.triggerEvent("minecraft:ageable_grow_up");
    await wait(3);
    return beast;
  };
  const tap = async beast => {
    await act("lookAtEntity", beast.id);
    await act("interactEntity", beast.id);
    await wait(4);
  };
  const place = (x, z, yaw = 0) => me.teleport({ x, y: at.y, z }, { rotation: { x: 0, y: yaw } });
  const clear = () => dimension.getEntities({ location: at, maxDistance: 60, excludeTypes: ["minecraft:player"] }).forEach(e => e.remove());
  const near = (type, r = 12) => dimension.getEntities({ location: at, maxDistance: r, type });
  const drops = () => near("minecraft:item", 24).map(e => e.getComponent("minecraft:item").itemStack.typeId);
  return { me, act, bag, hold, until, spawn, tap, place, clear, near, drops };
}

probe("Hoftiere", async t => {
  const { ok, equal, dimension, at, wait } = t, { me, act, bag, hold, until, spawn, tap, place, clear, near, drops } = await helpers(t);
  const inHand = () => bag.getItem(0)?.typeId;
  // ---- Rassen: nach der Gegend, und nicht immer dieselbe
  const looks = {};
  for (const id of ["minecraft:cow", "minecraft:pig", "minecraft:sheep", "minecraft:chicken", "minecraft:goat"]) {
    const beast = await spawn(id, 4.5, 4.5), seen = new Set();
    for (let i = 0; i < 30; i++) {
      beast.triggerEvent("kaw:breed_here");
      await wait(1);
      seen.add(beast.getProperty(LOOK));
    }
    looks[id.slice(10)] = [...seen].sort();
    ok(seen.size > 1, `${id}: immer dieselbe Rasse (${[...seen]})`);
    beast.remove();
  }
  say("Rassen in", dimension.getBiome(at).id, looks);
  // ---- Milch und Suppe
  place(0.5, 0.5);
  const cow = await spawn("minecraft:cow", 0.5, 2.8);
  hold("minecraft:bucket");
  await tap(cow);
  equal(inHand(), "minecraft:milk_bucket", "Kuh melken");
  cow.setProperty(LOOK, 0);
  hold("minecraft:bowl");
  await tap(cow);
  equal(inHand(), "minecraft:bowl", "Fleckvieh gibt keine Suppe");
  cow.setProperty(LOOK, 4);
  await wait(2);
  await tap(cow);
  equal(inHand(), "minecraft:mushroom_stew", "Pilzrind füllt die Schüssel");
  cow.remove();
  // ---- Schaf: färben, scheren, nachwachsen
  const sheep = await spawn("minecraft:sheep", 0.5, 2.8);
  hold("minecraft:red_dye", 3);
  await tap(sheep);
  equal([woolOf(sheep), sheep.getComponent("minecraft:color").value, bag.getItem(0)?.amount], [14, 14, 2], "Schaf rot gefärbt");
  hold("minecraft:shears");
  await tap(sheep);
  // (Siegelsplitter eines Drachen aus einer früheren Probe erscheinen immer wieder: Kostbares lässt boss/core/keep.js nicht verlorengehen)
  const wool = drops().filter(id => !/_seal_shard$/.test(id));
  ok(sheep.hasComponent("minecraft:is_sheared") && wool.length > 0 && wool.every(id => id === "minecraft:red_wool"), `Scheren: ${wool}`);
  ok(inHand() === "minecraft:shears", "Schere weg");
  sheep.triggerEvent("kaw:grazed");
  await wait(3);
  ok(!sheep.hasComponent("minecraft:is_sheared"), "Wolle wächst nicht nach");
  // ---- Ein Lamm: gemischte Farbe, Rasse der Eltern
  equal([lambColor(DYES.indexOf("red"), DYES.indexOf("yellow")), lambColor(15, 0)], [DYES.indexOf("orange"), DYES.indexOf("gray")], "Farben mischen");
  const ram = await spawn("minecraft:sheep", 2, 2.8);
  hold("minecraft:yellow_dye");
  await tap(ram);
  for (const parent of [sheep, ram]) parent.setProperty(LOOK, 2);
  hold("minecraft:wheat", 4);
  await tap(sheep);
  await tap(ram);
  equal(bag.getItem(0)?.amount, 2, "beide Schafe fressen Weizen");
  let lamb;
  ok(await until(() => !!(lamb = near("minecraft:sheep").find(e => e.id !== sheep.id && e.id !== ram.id)), 260), "kein Lamm");
  if (lamb) {
    await wait(5);
    equal([lamb.hasComponent("minecraft:is_baby"), DYES[woolOf(lamb)]], [true, "orange"], "Lamm");
    say("Lamm: Rasse", lamb.getProperty(LOOK), "Farbe", DYES[woolOf(lamb)]);
    ok(born.includes("minecraft:sheep"), "Nachwuchs nicht angesagt");
  }
  clear();
  // ---- Schwein: Sattel, Karottenrute
  place(0.5, -10.5);
  const pig = await spawn("minecraft:pig", 0.5, -8.3);
  hold("minecraft:saddle");
  await tap(pig);
  ok(pig.hasComponent("minecraft:is_saddled") && !inHand(), "Schwein: Sattel sitzt nicht");
  hold("minecraft:carrot_on_a_stick");
  await tap(pig);
  if (ok(ridingOn(me)?.id === pig.id, "Schwein: aufsitzen")) {
    const start = { ...pig.location };
    me.setRotation({ x: 0, y: 0 });
    await wait(60);
    say("Schwein trug mich", flat(start, pig.location), "Blöcke in 60 Ticks");
    ok(flat(start, pig.location) > 3, `Schwein: trägt mich nur ${flat(start, pig.location).toFixed(1)} Blöcke weit`);
    pig.getComponent("minecraft:rideable").ejectRiders();
  }
  await wait(3);
  place(pig.location.x, pig.location.z - 2);
  hold("minecraft:shears");
  await tap(pig);
  ok(!pig.hasComponent("minecraft:is_saddled") && drops().includes("minecraft:saddle"), "Schwein: Sattel geht nicht ab");
  clear();
  // ---- Ziege: Milch, Horn
  place(0.5, 0.5);
  const goat = await spawn("minecraft:goat", 0.5, 2.8);
  hold("minecraft:bucket");
  await tap(goat);
  equal(inHand(), "minecraft:milk_bucket", "Ziege melken");
  goat.setProperty("kingdomsatwar:horns", 3);
  await wait(2);
  ok(snapHorn(goat), "Ziege: Horn bricht nicht");
  await wait(3);
  // (steht er nah genug, hat er das Horn schon aufgehoben)
  const horns = [...drops(), ...[...Array(bag.size).keys()].map(i => bag.getItem(i)?.typeId)].filter(id => id === "minecraft:goat_horn");
  ok([1, 2].includes(goat.getProperty("kingdomsatwar:horns")) && horns.length === 1, `Ziege: Horn (${goat.getProperty("kingdomsatwar:horns")}, ${horns.length})`);
  clear();
  hold();
}, { seconds: 120 });

probe("Wildtiere", async t => {
  const { ok, equal, dimension, at, wait } = t, { me, act, bag, hold, until, spawn, tap, place, clear, drops } = await helpers(t);
  const full = () => health(me).setCurrentValue(health(me).effectiveMax);
  const block = (x, y, z, id) => dimension.setBlockType({ x, y: at.y + y, z }, id.includes(":") ? id : `minecraft:${id}`);
  // eine Weide, auf der man auch weglaufen kann (die Platte der Proben ist nur 33 Blöcke breit und einen dick)
  const meadow = id => {
    for (const [x0, z0, x1, z1] of [[-40, 17, 40, 40], [-40, -40, 40, -17], [-40, -16, -17, 16], [17, -16, 40, 16]]) dimension.runCommand(`fill ${x0} ${at.y - 6} ${z0} ${x1} ${at.y - 1} ${z1} ${id}`);
    dimension.runCommand(`fill -16 ${at.y - 6} -16 16 ${at.y - 2} 16 ${id}`);
  };
  meadow("stone");
  me.addEffect("resistance", 6000, { amplifier: 3, showParticles: false });                                   // (nur ein Fünftel – er soll es überstehen)
  let wounds = 0;
  const watch = world.afterEvents.entityHurt.subscribe(({ hurtEntity }) => void (hurtEntity.id === me.id && wounds++));
  /** Wird er innerhalb dieser Zeit verletzt? Er bleibt dabei gesund. */
  const wounded = ticks => ((wounds = 0), until(() => (full(), wounds > 0), ticks, 2));
  // ---- Hirsch: die Hindin flieht, der Hirsch stellt sich
  place(0.5, 0.5);
  const doe = await spawn("kingdomsatwar:deer", 0.5, 7.5);
  doe.setProperty("kingdomsatwar:stag", false);
  const shy = [];
  ok(await until(() => shy.push(flat(doe.location, me.location)) && shy.at(-1) > 11, 100), `Hindin flieht nicht (${shy.map(d => d.toFixed(1))})`);
  say("Hindin flieht nach", shy.length * 5, "Ticks");
  doe.remove();
  let stag;
  for (let i = 0; i < 12 && !stag; i++) {
    const deer = await spawn("kingdomsatwar:deer", 0.5, 3);
    if (deer.getProperty("kingdomsatwar:stag")) stag = deer;
    else deer.remove();
  }
  if (ok(!!stag, "kein Hirsch mit Geweih")) {
    full();
    stag.teleport({ x: 0.5, y: at.y, z: 3 });
    await act("lookAtEntity", stag.id);
    await act("attack", stag.id);
    ok(await until(() => hasPose(stag, "rage"), 40, 2), "Hirsch: stellt sich nicht");
    ok(await wounded(120), "Hirsch: stößt nicht zu");
  }
  clear();
  full();
  // ---- Gänse und Wildschweine: Wer eines schlägt, hat alle gegen sich
  for (const id of ["kingdomsatwar:goose", "kingdomsatwar:wild_boar"]) {
    me.removeTag("kaw_raider");
    place(0.5, 0.5);
    const herd = [await spawn(id, 0.5, 3), await spawn(id, 5.5, 6), await spawn(id, -5.5, 6)];
    herd[0].teleport({ x: 0.5, y: at.y, z: 3 });
    await act("lookAtEntity", herd[0].id);
    await act("attack", herd[0].id);
    ok(await until(() => (full(), herd.slice(1).every(e => hasPose(e, "rage"))), 80, 2), `${id}: die Schar hilft nicht (${herd.map(e => e.isValid && hasPose(e, "rage"))})`);
    ok(await wounded(160), `${id}: greift nicht an`);
    clear();
    await wait(4);
  }
  // ---- Bär: ohne Junges friedlich, mit Jungem nicht
  me.removeTag("kaw_raider");
  place(0.5, 0.5);
  const bear = await spawn("kingdomsatwar:bear", 0.5, 7);
  ok(!await wounded(60), "Bär: greift ohne Grund an");
  bear.teleport({ x: 0.5, y: at.y, z: 7 });
  const cub = await spawn("kingdomsatwar:bear", 2.5, 8, { baby: true });
  cub.triggerEvent("minecraft:entity_born");
  ok(await wounded(200), "Bär: beschützt sein Junges nicht");
  clear();
  await wait(4);
  full();
  // ---- Wildkatze: jagt Hühner, fasst Vertrauen
  place(14.5, 14.5);
  const cat = await spawn("kingdomsatwar:wildcat", 0.5, 0.5), hen = await spawn("minecraft:chicken", 4.5, 2.5);
  ok(await until(() => !alive(hen), 300), "Wildkatze: jagt das Huhn nicht");
  cat.teleport({ x: 0.5, y: at.y, z: 0.5 });
  place(0.5, 3);
  await act("sneak", true);
  let bites = 0;
  while (bites < 30 && !events.includes("kingdomsatwar:wildcat kaw:trust")) {
    hold("minecraft:cod", 2);
    cat.teleport({ x: 0.5, y: at.y, z: 0.8 });
    await tap(cat);
    bites++;
  }
  await act("sneak", false);
  ok(bites < 30, "Wildkatze: fasst kein Vertrauen");
  say("Wildkatze vertraut nach", bites, "Fischen");
  clear();
  // ---- Sturmmöwe klaut den Fisch aus der Hand
  place(0.5, 0.5);
  hold("minecraft:cod");
  ok(isStealable(new ItemStack("minecraft:salmon")) && !isStealable(new ItemStack("minecraft:pufferfish")) && !isStealable(new ItemStack("minecraft:apple")), "Möwe: was sie stiehlt");
  const gull = await spawn("kingdomsatwar:storm_gull", 8.5, 8.5, { y: 6 });
  ok(spy(creatureOf(gull)), "Möwe: sieht den Fisch nicht");
  ok(await until(() => !bag.getItem(0) && carriedBy(gull)?.typeId === "minecraft:cod", 240, 2), `Möwe: stiehlt nicht (${bag.getItem(0)?.typeId}, ${flat(gull.location, me.location).toFixed(1)} Blöcke fort)`);
  gull.applyDamage(1);
  await wait(3);
  const back = drops().includes("minecraft:cod") || Array.from({ length: bag.size }, (_, i) => bag.getItem(i)?.typeId).includes("minecraft:cod");      // (er fällt ihm oft gleich in den Rucksack)
  ok(back && !carriedBy(gull), `Möwe: lässt den Fisch nicht fallen (${gull.isValid ? `trägt ${carriedBy(gull)?.typeId}` : "fort"}, am Boden ${drops()})`);
  clear();
  // ---- Schmetterling: gaukelt, setzt sich, fliegt auf
  place(12.5, 12.5);
  block(3, -1, 3, "grass_block");
  block(3, 0, 3, "poppy");
  const moth = await spawn("kingdomsatwar:butterfly", 0.5, 0.5, { y: 1.5 }), fly = creatureOf(moth);
  let way = 0, last = moth.location;
  for (let i = 0; i < 12; i++) {
    await wait(5);
    way += flat(last, moth.location);
    last = moth.location;
  }
  say("Schmetterling flog", way, "Blöcke in 60 Ticks, Höhe", moth.location.y - at.y);
  ok(way > 2, `Schmetterling: fliegt nicht (${way.toFixed(2)})`);
  moth.teleport({ x: 1.5, y: at.y + 1.5, z: 1.5 });
  fly.flower = findPerch(moth);
  equal(fly.flower && [fly.flower.x, fly.flower.z], [3, 3], "Schmetterling: findet die Blume");
  ok(await until(() => hasPose(moth, "perch"), 160, 2), `Schmetterling: setzt sich nicht (${JSON.stringify(moth.location)})`);
  ok(flat(moth.location, { x: 3.5, z: 3.5 }) < 0.2, "Schmetterling: sitzt daneben");
  place(4.5, 4.5);
  ok(await until(() => !hasPose(moth, "perch"), 60, 5), "Schmetterling: lässt sich nicht stören");
  clear();
  // ---- Moorschnapper: faucht, schnappt, zieht sich zurück
  place(0.5, 0.5, 180);
  full();
  const snapper = await spawn("kingdomsatwar:mire_snapper", 0.5, 2.4);
  ok(await wounded(120), "Moorschnapper: schnappt nicht");
  place(12.5, 12.5);
  await wait(4);
  snapper.applyDamage(1, { cause: "entityAttack", damagingEntity: me });
  await wait(14);
  ok(hasPose(snapper, "withdraw"), "Moorschnapper: zieht sich nicht zurück");
  const before = health(snapper).currentValue;
  snapper.applyDamage(8, { cause: "entityAttack", damagingEntity: me });
  await wait(2);
  // Java: Gut ein Drittel kommt durch den Panzer (2,8), und davon hält seine Rüstung von zehn Punkten noch ein Drittel ab
  ok(Math.abs(before - health(snapper).currentValue - 1.84) < 0.1, `Moorschnapper: im Panzer ${before - health(snapper).currentValue} von 8 Schaden (Java 1,84)`);
  ok(await until(() => !hasPose(snapper, "withdraw"), 90), "Moorschnapper: kommt nicht heraus");
  clear();
  // ---- Flamingo: ein flaches Becken
  dimension.runCommand(`fill -6 ${at.y - 1} -6 6 ${at.y - 1} 6 sandstone`);
  dimension.runCommand(`fill -7 ${at.y} -7 7 ${at.y} 7 sandstone`);
  dimension.runCommand(`fill -6 ${at.y} -6 6 ${at.y} 6 water`);
  place(14.5, 14.5);
  const flamingo = await spawn("kingdomsatwar:flamingo", 0.5, 0.5);
  await wait(30);
  say("Flamingo im Becken", { y: flamingo.location.y - at.y, wasser: flamingo.isInWater });
  // (gerade hüpft er vielleicht: ein paar Sekunden zusehen)
  ok(await until(() => hasPose(flamingo, "wading") && flamingo.location.y - at.y < 0.35, 80), `Flamingo: watet nicht (${(flamingo.location.y - at.y).toFixed(2)})`);
  creatureOf(flamingo).does = undefined;
  place(flamingo.location.x + 1.5, flamingo.location.z);
  ok(await until(() => creatureOf(flamingo).air && hasPose(flamingo, "fly"), 60, 2), "Flamingo: fliegt nicht auf");
  clear();
  meadow("air");
  world.afterEvents.entityHurt.unsubscribe(watch);
  me.removeEffect("resistance");
  hold();
}, { seconds: 150 });

probe("Spielleiter: Drachen und Tiere", async t => {
  const { ok, equal, dimension, at, wait } = t, { me, near, clear, bag, until } = await helpers(t);
  answers(me, ["kaw.begleiter.admin.dragon", "ice_dragon", "dragon.kingdomsatwar.stage.4"]);
  await openAdmin(me);
  await wait(6);
  const [dragon] = near("kingdomsatwar:ice_dragon", 30);
  if (ok(!!dragon, "kein Drache")) equal([ownerId(dragon) === me.id, stateOf(dragon).saved.stage], [true, 4], "zahmer Eisdrache");
  answers(me, ["kaw.begleiter.admin.beasts", "mammoth"]);
  await openAdmin(me);
  const mammoths = () => near("kingdomsatwar:mammoth", 30);
  ok(await until(() => mammoths().some(e => e.hasComponent("minecraft:is_tamed") && ownerId(e) === me.id), 40, 2), `kein zahmes Mammut (${mammoths().map(e => `${e.hasComponent("minecraft:is_tamed") ? "zahm" : "wild"}, ${ownerId(e) === me.id ? "meins" : ownerId(e)}`)})`);
  ok([...Array(bag.size).keys()].some(i => bag.getItem(i)?.typeId === "minecraft:saddle"), "kein Sattel dabei");
  answers(me, ["kaw.begleiter.admin.beasts", "raven"]);
  await openAdmin(me);
  ok(await until(() => near("kingdomsatwar:raven", 30).some(e => ownerId(e) === me.id), 40, 2), "kein zahmer Rabe");
  clear();
}, { seconds: 40 });
