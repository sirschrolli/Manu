// Gegenprobe der Kriegskapitel mit frischen Augen (docs/abdeckung/gegenprobe_be_krieg.md): was dort gefunden und behoben wurde, bleibt behoben.
import { system, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { gameTime } from "../core/clock.js";
import { alive } from "../core/combat.js";
import { tally } from "../core/walk.js";
import { raise, dismiss } from "../war/army/men.js";
import { tows, tracksOf } from "../war/army/follow.js";
import { attack, follow } from "../war/army/orders.js";
import { menOf } from "../war/army/roster.js";
import { vantage } from "../war/blows.js";
import { steps, trace } from "../war/march.js";
import { bannersOf, castlePlace } from "../war/realm/castle.js";
import { declareWar } from "../war/realm/diplomacy.js";
import { realmOf } from "../war/realm/realms.js";
import { reset } from "../war/realm/state.js";
import { breachesOf, within } from "../war/realm/storm.js";
import { muster, vanish, warriorsOf } from "../war/realm/warriors.js";
import { bellNear } from "../war/realm/watch.js";
import { command, man, soldiersOn } from "../war/siege/crew.js";
import { engineOf } from "../war/siege/engine.js";
import { setUp } from "../war/siege/kits.js";
import { launch } from "../war/siege/shots.js";
import { SIEGE } from "../war/siege/types.js";
import { DEEP } from "../world/layers.js";
import { CELL, enter, entryAt, isSettled, PLANNED, placesNear, settle } from "../world/places.js";
import { prepareUnique, settleCell } from "../world/plan.js";
import { greatSeats } from "../world/realms.js";

const say = (...x) => console.warn(`[KAW] Gegenprobe Krieg: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v))).join(" ")}`);
const cell = v => Math.floor(v / CELL);
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const castles = (dimension, id) => placesNear(dimension, { x: 0, z: 0 }, 6000, "realm_castle", true).filter(place => place.entry.r === id);

probe("Gegenprobe Krieg: Stammburgen", async ({ ok, equal, player, dimension, wait }) => {
  const { me } = await player(), seats = greatSeats(), count = () => seats.map(seat => castles(dimension, seat.id).length);
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });      // (er fällt hier aus großer Höhe, und ein Toter hält keine Gegend geladen)
  await prepareUnique();
  equal(count(), [1, 1, 1, 1], "jede Stammburg ist genau einmal vorgemerkt");
  await prepareUnique();
  equal(count(), [1, 1, 1, 1], "auch nach dem nächsten Start");
  // So sah es in alten Welten aus: Die Burg wartet in einem Feld, das schon erledigt ist (sie entstünde nie), und ist doppelt vorgemerkt
  const seat = seats.find(s => s.id !== "eisenmark"), [home] = castles(dimension, seat.id), cx = cell(home.x), cz = cell(home.z);
  const near = [[1, 0], [-1, 0], [0, 1], [0, -1]].map(([a, b]) => [cx + a, cz + b]).find(([a, b]) => !entryAt("overworld", a, b) && !isSettled("overworld", a, b));
  enter("overworld", ...near, { k: "realm_castle", v: seat.variant, p: [near[0] * CELL + 128, 64, near[1] * CELL + 128], s: PLANNED, r: seat.id });
  settle("overworld", cx, cz);
  equal(castles(dimension, seat.id).length, 2, "zweimal vorgemerkt");
  await prepareUnique();
  const left = castles(dimension, seat.id);
  equal(left.length, 1, "geblieben ist genau eine");
  // Ist auch dieses Feld erledigt, bleibt sie vorgemerkt: Der Bauhof baut Versprochenes überall (das prüft tests/bauhof.js)
  settle("overworld", ...left[0].key.split("/")[0].split(",").map(Number));
  await prepareUnique();
  equal(castles(dimension, seat.id).length, 1, "im erledigten Feld bleibt sie vorgemerkt");
  // Eisenmark liegt in der Welt der Proben vier Blöcke vom Rand seines Feldes: Dort fand die große Burg früher keinen Platz, und das Reich fiel aus
  let place, plan;
  for (let i = 0; i < 4 && !place; i++) {
    [plan] = castles(dimension, "eisenmark");
    if (!plan) break;
    me.teleport({ x: plan.x, y: 220, z: plan.z });
    await settleCell("overworld", cell(plan.x), cell(plan.z));
    place = castlePlace(realmOf("eisenmark"));
  }
  if (!ok(!!place, "die Burg Eisenmark steht nicht")) return;
  const { box } = place;
  // (hinausragen darf sie: Dem Bauhof genügt es, wenn ihr Ursprung im Feld liegt und sie niemandem im Weg steht)
  ok(cell(place.x) === Number(place.key.split("/")[0].split(",")[0]) && cell(place.z) === Number(place.key.split("/")[0].split(",")[1]), `steht in einem anderen Feld als eingetragen: ${place.key} ${place.x},${place.z}`);
  const crossed = placesNear(dimension, place, 400).filter(p => p.id !== place.id && !DEEP.has(p.kind) && p.box.x0 <= box.x1 && p.box.x1 >= box.x0 && p.box.z0 <= box.z1 && p.box.z1 >= box.z0);
  equal(crossed.map(p => p.kind), [], "und steht in keinem anderen Bauwerk");
  // (Probenspieler laden kein Land, das tut nur ein fester Bereich: Sonst stünde die Besatzung im Ungeladenen, und niemand wäre zu zählen)
  await world.tickingAreaManager.createTickingArea("kaw_burg", { dimension, from: { x: box.x0, y: 0, z: box.z0 }, to: { x: box.x1, y: 0, z: box.z1 } });
  try {
    for (let i = 0; i < 30 && warriorsOf("eisenmark").length < 28; i++) await wait(20);
    equal(warriorsOf("eisenmark").length, 28, "die Besatzung");
  } finally {
    world.tickingAreaManager.removeTickingArea("kaw_burg");
  }
  say("Eisenmark steht bei", place.x, place.y, place.z, "Sitz", seats.find(s => s.id === "eisenmark").x, seats.find(s => s.id === "eisenmark").z);
}, { seconds: 300 });

probe("Gegenprobe Krieg: Gefolge", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x - 14.5, y: at.y, z: at.z + 0.5 } }), men = [];
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  for (let i = 0; i < 3; i++) men.push(raise(me, "swordsman", dimension, { x: at.x + 14.5, y: at.y, z: at.z + i }));
  const far = () => Math.max(...men.map(f => flat(f.entity.location, me.location))), back = () => men.forEach((f, i) => f.entity.teleport({ x: at.x + 14.5, y: at.y, z: at.z + i }));
  follow(me, men);
  // Der Herr hat keinen Boden unter den Füßen (er schwimmt, klettert, schwebt): In Java laufen sie ihm nach, hier blieben sie stehen, sobald er 24 Blöcke voraus war
  back();
  for (let i = 0; i < 16; i++) {
    me.teleport({ x: at.x - 14.5, y: at.y + 4, z: at.z + 0.5 });
    await wait(5);
  }
  ok(!me.isOnGround && far() < 22, `sie laufen dem Schwebenden nicht nach: noch ${far().toFixed(1)} Blöcke`);
  // Er sitzt im Sattel: Wer weit zurückliegt, ist gleich wieder bei ihm
  me.teleport({ x: at.x - 14.5, y: at.y, z: at.z + 0.5 });
  const horse = dimension.spawnEntity("minecraft:horse", { x: at.x - 13.5, y: at.y, z: at.z + 0.5 });
  horse.triggerEvent("minecraft:ageable_grow_up");                                    // (jedes fünfte kommt als Fohlen zur Welt, darauf sitzt niemand)
  await wait(10);
  if (!horse.getComponent("minecraft:rideable")) horse.triggerEvent("minecraft:ageable_grow_up");      // (manchmal kommt ein Fohlen)
  await wait(5);
  horse.getComponent("minecraft:rideable").addRider(me);
  await wait(10);
  back();
  await wait(60);
  say("im Sattel", { "Herr am Boden": me.isOnGround, "Pferd am Boden": horse.isOnGround, weit: far() });
  ok(far() < 12, `sie holen den Reiter nicht ein: ${far().toFixed(1)} Blöcke`);
  horse.remove();
  // Sie schlagen sich mit einem, der nicht fällt, und der Herr zieht weiter: Dann lassen sie ab und kommen nach. Bleibt er stehen, kämpfen sie
  const strip = block => dimension.runCommand(`fill ${at.x + 17} ${at.y - 1} ${at.z - 3} ${at.x + 46} ${at.y - 1} ${at.z + 3} ${block}`);
  strip("stone");
  me.teleport({ x: at.x - 13.5, y: at.y, z: at.z + 0.5 });
  men.forEach((f, i) => f.entity.teleport({ x: at.x - 11.5, y: at.y, z: at.z - 1 + i }));
  const foe = dimension.spawnEntity("minecraft:husk", { x: at.x - 8.5, y: at.y, z: at.z + 0.5 });
  for (const effect of ["resistance", "weakness"]) foe.addEffect(effect, 20000, { amplifier: 255, showParticles: false });
  // (Er bleibt auf seinem Fleck: Sonst stoßen ihn ihre Hiebe dem Herrn hinterher, das Gefecht zieht mit, und niemand fällt zurück – oder er stürzt vom Steg)
  const pin = () => foe.isValid && foe.teleport({ x: at.x - 8.5, y: at.y, z: at.z + 0.5 });
  for (let i = 0; i < 25; i++) {
    await wait(4);
    pin();
  }
  const busy = men.filter(f => f.target?.id === foe.id).length;
  for (let x = -13.5; x < 42; x += 0.28) {
    me.teleport({ x: at.x + x, y: at.y, z: at.z + 0.5 });
    pin();
    await wait(1);
  }
  await wait(40);
  // (`letGo`: Er ließ von selbst ab – der Gegner war nicht etwa gefallen)
  const broke = men.filter(f => f.letGo).length;
  say("Gefecht und Weitermarsch", { "im Kampf": busy, "ließen ab": broke, weit: far(), "Gegner lebt": foe.isValid && alive(foe) });
  ok(busy >= 2 && broke >= 2 && far() < 14, `der Herr zieht weiter: ${busy} waren im Kampf, ${broke} ließen ab, der letzte ist ${far().toFixed(1)} Blöcke zurück`);
  if (foe.isValid) foe.remove();
  strip("air");
  for (const m of menOf(me.id)) dismiss(m);
}, { seconds: 90 });

probe("Gegenprobe Krieg: Heerbann, Ross und Verwaiste", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x - 10.5, y: at.y, z: at.z + 0.5 } });
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  // Aufgebotene Bauern stellen sich einem Gegner von selbst (ein Merkfeld hieß doppelt, und sie sahen zu)
  const farmer = raise(me, "spearman", dimension, { x: at.x - 8, y: at.y, z: at.z }, { more: { lv: gameTime() + 24000 } }), foe = dimension.spawnEntity("minecraft:husk", { x: at.x - 3, y: at.y, z: at.z });
  for (const effect of ["resistance", "weakness"]) foe.addEffect(effect, 20000, { amplifier: 255, showParticles: false });
  let fought = false;
  for (let i = 0; i < 20 && !fought; i++) {
    await wait(5);
    fought = farmer.target?.id === foe.id;
  }
  ok(fought, "der Heerbann greift niemanden an");
  foe.remove();
  dismiss(farmer.me);
  // Wer entlassen wird, lässt ein Pferd zurück, das sich wieder reiten lässt
  const rider = raise(me, "lancer", dimension, { x: at.x + 8, y: at.y, z: at.z });
  rider.me.sw = true;
  for (let i = 0; i < 20 && !rider.mount?.isValid; i++) await wait(5);
  const horse = rider.mount;
  if (ok(!!horse?.isValid, "der Lanzenreiter bekam kein Ross")) {
    const ridden = horse.hasComponent("minecraft:can_power_jump");
    dismiss(rider.me);
    await wait(5);
    equal([ridden, horse.isValid && horse.hasComponent("minecraft:can_power_jump"), horse.isValid && horse.getDynamicProperty("kaw:rider") === undefined], [false, true, true], "Ross: erst geritten, dann frei");
    if (horse.isValid) horse.remove();
  }
  // Ein Heerhaufen ist vorbei, seine Leute lagen im Ungeladenen: Sie ziehen ab. Eine Turmwache bleibt
  const realm = realmOf("dornfels"), post = [at.x, at.y, at.z], lost = [0, 1, 2].map(i => muster(dimension, "footman", realm, { x: at.x + i * 2, y: at.y, z: at.z + 8 }, { raid: "raid987654", goal: post }));
  const guard = muster(dimension, "footman", realm, { x: at.x, y: at.y, z: at.z - 10 }, { raid: "patrol", goal: post });
  await wait(60);
  equal([lost.filter(f => f.entity.isValid).length, guard.entity.isValid], [0, true], "verwaiste Krieger, Turmwache");
  if (guard.entity.isValid) vanish(guard);
  for (const m of menOf(me.id)) dismiss(m);
}, { seconds: 60 });

probe("Gegenprobe Krieg: In der Spur", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 11.5 } }), men = [];
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  const block = (x0, z0, x1, z1, high, type) => dimension.runCommand(`fill ${at.x + x0} ${at.y} ${at.z + z0} ${at.x + x1} ${at.y + high} ${at.z + z1} ${type}`);
  // (Schritt für Schritt gesetzt, in der Geschwindigkeit eines gehenden Spielers: Von selbst sucht der Probenspieler nur kurze Wege)
  const here = { x: at.x + 0.5, z: at.z - 11.5 }, walk = async (x, z) => {
    const goal = { x: at.x + x + 0.5, z: at.z + z + 0.5 };
    for (let left; (left = Math.hypot(goal.x - here.x, goal.z - here.z)) > 0.05;) {
      const step = Math.min(0.22, left);
      here.x += (goal.x - here.x) / left * step;
      here.z += (goal.z - here.z) / left * step;
      let y = at.y + 6;
      while (y > at.y && dimension.getBlock({ x: here.x, y: y - 1, z: here.z })?.isAir) y--;
      me.teleport({ x: here.x, y, z: here.z });
      await wait(1);
    }
  };
  const start = () => ({ searches: tally.searches, tows: tows.n, ...steps }), since = a => Object.fromEntries(Object.entries(start()).map(([k, v]) => [k, v - a[k]]));
  const far = () => men.map(f => (f.entity.isValid ? Math.round(flat(f.entity.location, me.location) * 10) / 10 : 99));
  for (let i = 0; i < 8; i++) men.push(raise(me, i % 2 ? "swordsman" : "archer", dimension, { x: at.x - 3 + (i % 4) * 2, y: at.y, z: at.z - 14.5 + Math.floor(i / 4) }));
  // Drei Mauern, die Lücke abwechselnd rechts und links: Geradeaus geht es nie, aber der Herr ist ja vorausgegangen
  for (const [z, x] of [[-7, 14], [-2, -15], [3, 14]]) {
    block(-16, z, 16, z, 3, "stone_bricks");
    block(x, z, x + 1, z, 3, "air");
  }
  follow(me, men);
  await wait(20);
  // (wer trotzdem sucht oder zurückbleibt, steht im Protokoll)
  const where = p => [p.x - at.x, p.y - at.y, p.z - at.z].map(v => Math.round(v * 10) / 10), tellWay = (f, what) => men.includes(f) && say("sucht", f.me.t, what, where(f.entity.location), "Herr", where(me.location), "Spur", tracksOf(me)?.marks.length);
  Object.assign(trace, { path: tellWay, lost: f => tellWay(f, "ohne Weg") });
  const late = () => men.filter(f => f.entity.isValid && flat(f.entity.location, me.location) > 9).forEach(f => say("zurück", f.me.t, where(f.entity.location), f.move ? { weg: !!f.move.path, spur: !!f.move.mark, ruht: f.move.rest, verloren: f.move.lost, seitlich: f.move.felt } : "steht"));
  let before = start();
  for (const [x, z] of [[14, -9], [14, -5], [-14, -5], [-14, 0], [14, 0], [14, 6], [0, 11]]) await walk(x, z);
  await wait(60);
  let made = since(before);
  late();
  say("Irrweg", { ...made, "weit weg": far(), Spur: tracksOf(me)?.n });
  ok(Math.max(...far()) < 10, `Irrweg: zurückgeblieben ${far()}`);
  ok(made.searches <= 4 && made.tows === 0, `Irrweg: ${made.searches} Suchen, ${made.tows} nachgeholt`);
  // Ein steiler Hang, jeder Schritt eine Stufe: den gehen sie einfach hinauf
  men.forEach((f, i) => f.entity.teleport({ x: at.x - 3 + (i % 4) * 2, y: at.y, z: at.z + 13 + Math.floor(i / 4) }));
  block(-16, -7, 16, 3, 3, "air");
  for (let i = 0; i < 5; i++) block(-16, -6 + i, 16, 6 - i, i, "grass_block");
  before = start();
  await walk(0, -10);
  await wait(60);
  made = since(before);
  late();
  say("Hang", { ...made, "weit weg": far() });
  ok(Math.max(...far()) < 10, `Hang: zurückgeblieben ${far()}`);
  ok(made.searches <= 4 && made.tows === 0, `Hang: ${made.searches} Suchen, ${made.tows} nachgeholt`);
  // Einer ist eingemauert, zehn Blöcke neben seinem Herrn: Früher blieb er dort für immer stehen
  block(-16, -6, 16, 6, 5, "air");
  block(-1, -1, 1, 1, 3, "stone_bricks");
  block(0, 0, 0, 0, 3, "air");
  const [one] = men;
  one.entity.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  await wait(40);
  const shut = flat(one.entity.location, me.location);
  for (let i = 0; i < 20 && flat(one.entity.location, me.location) > 6; i++) await wait(20);
  ok(shut > 8 && flat(one.entity.location, me.location) <= 6, `eingemauert: erst ${shut.toFixed(1)}, dann ${flat(one.entity.location, me.location).toFixed(1)} Blöcke vom Herrn`);
  Object.assign(trace, { path: undefined, lost: undefined });
  for (const m of menOf(me.id)) dismiss(m);
  block(-1, -1, 1, 1, 3, "air");
}, { seconds: 150 });

probe("Gegenprobe Krieg: Verschossene Pfeile", async ({ equal, ok, player, dimension, at, wait }) => {
  // Was Krieger verschießen, liegt nicht minutenlang herum: Jeder Pfeil ist ein Wesen
  const { me } = await player(), archer = raise(me, "archer", dimension, { x: at.x + 6.5, y: at.y, z: at.z + 0.5 }), arrows = () => dimension.getEntities({ type: "minecraft:arrow", location: at, maxDistance: 24 });
  const loose = (owner, x, z) => {
    const arrow = dimension.spawnEntity("minecraft:arrow", { x: at.x + x, y: at.y + 3, z: at.z + z }), flight = arrow.getComponent("minecraft:projectile");
    flight.owner = owner;
    flight.shoot({ x: 0, y: -1, z: 0 });
    return arrow;
  };
  for (const old of arrows()) old.remove();
  const own = Array.from({ length: 12 }, (_, i) => loose(me, -8.5 + i, 7.5).id);      // (jeder zweite zersplittert ohnehin, siehe hero/rules/hardness.js)
  for (let i = 0; i < 40; i++) loose(archer.entity, -10 + (i % 10) * 1.5, -10 + Math.floor(i / 10) * 1.5);
  await wait(30);
  const spent = () => arrows().filter(a => !own.includes(a.id)).length, kept = () => arrows().length - spent(), left = kept();
  ok(spent() <= 32 && spent() > 20, `gleich nach dem Einschlag stecken ${spent()}`);
  await wait(170);
  equal([spent(), kept()], [0, left], "verschossene Pfeile sind fort, die des Spielers bleiben");
  for (const last of arrows()) last.remove();
  for (const m of menOf(me.id)) dismiss(m);
});

probe("Gegenprobe Krieg: Sturmglocke", async ({ equal, dimension, at }) => {
  const bell = { x: at.x + 4, y: at.y, z: at.z - 2 };
  dimension.setBlockType(bell, "minecraft:bell");
  const found = bellNear(dimension, { x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  equal(found && { x: found.x, y: found.y, z: found.z }, bell, "die Glocke bei der Wache");
  equal(bellNear(dimension, { x: at.x - 9.5, y: at.y, z: at.z + 0.5 }), undefined, "eine Glocke weit weg läutet nicht");
  dimension.setBlockType(bell, "minecraft:air");
});

probe("Gegenprobe Krieg: Ballistenbolzen", async ({ ok, dimension, at, wait }) => {
  // Er fiel zweieinhalbmal so schnell wie in Java (Schwerkraft der Steinkugeln)
  const from = { x: at.x + 0.5, y: at.y + 9, z: at.z - 15 }, own = launch(dimension, { type: SIEGE.ballista, side: {} }, from, { x: 0, y: 0, z: SIEGE.ballista.max });
  await wait(7);
  const p = own.entity.isValid ? own.entity.location : from, far = p.z - from.z, sunk = from.y - 0.3 - p.y, ticks = far / SIEGE.ballista.max;
  say("Bolzen", { weit: far, gesunken: sunk });
  ok(far > 15 && sunk < 0.013 * ticks * (ticks + 1) + 0.05, `auf ${far.toFixed(1)} Blöcken um ${sunk.toFixed(2)} gesunken`);
  if (own.entity.isValid) own.entity.remove();
});

probe("Gegenprobe Krieg: Stadtmauer", async ({ ok, player, dimension, at, wait }) => {
  // Ein Heerhaufen vor einer geschlossenen Mauer: Früher setzte ihn das Script nach zehn Sekunden einfach dahinter
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z + 14.5 }, mode: "Creative" }), realm = realmOf("dornfels");
  dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z} ${at.x + 16} ${at.y + 4} ${at.z} stone_bricks`);
  const men = [-6, 0, 6].map(x => muster(dimension, "footman", realm, { x: at.x + x + 0.5, y: at.y, z: at.z - 6 }, { raid: "probe", goal: [at.x, at.y, at.z + 12] }));
  const over = () => men.filter(f => f.entity.isValid && f.entity.location.z > at.z + 1).length;
  await wait(560);
  ok(over() === 0, `${over()} stehen hinter der geschlossenen Mauer`);
  // Ein Tor an der Seite finden sie
  dimension.runCommand(`fill ${at.x + 10} ${at.y} ${at.z} ${at.x + 11} ${at.y + 2} ${at.z} air`);
  for (let i = 0; i < 45 && over() < 2; i++) await wait(20);
  ok(over() >= 2, `nur ${over()} von 3 finden das Tor: ${men.map(f => (f.entity.isValid ? [f.entity.location.x - at.x, f.entity.location.z - at.z].map(Math.round) : "fort")).join(" | ")}`);
  for (const f of men) vanish(f);
  dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z} ${at.x + 16} ${at.y + 4} ${at.z} air`);
}, { seconds: 110 });

probe("Gegenprobe Krieg: Sturm auf die Burg", async ({ ok, player, dimension, wait }) => {
  const realm = realmOf("eisenmark"), place = castlePlace(realm);
  if (!ok(!!place, "keine Burg")) return;
  const { me } = await player(), { box } = place, ground = (x, z) => (dimension.getTopmostBlock({ x: Math.floor(x), z: Math.floor(z) })?.y ?? place.y - 1) + 1;
  const inside = p => within(place, p);
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  me.teleport({ x: place.x, y: place.y + 60, z: place.z });
  await world.tickingAreaManager.createTickingArea("kaw_sturm", { dimension, from: { x: place.x - 56, y: 0, z: place.z - 48 }, to: { x: place.x + 56, y: 0, z: place.z + 72 } });
  try {
    for (let i = 0; i < 30 && warriorsOf(realm.id).length < 28; i++) await wait(20);
    ok([...bannersOf(place)].filter(Boolean).length >= 3, "in der Burg hängt kein Reichsbanner");
    // Von den Mauern beschossen wird, wer davorsteht: Früher lagen im Vorfeld zwei von 88 Stellen frei
    const shooters = warriorsOf(realm.id, f => f.role.ranged), target = dimension.spawnEntity("minecraft:armor_stand", { x: place.x, y: place.y + 1, z: place.z + 50 });
    let spots = 0, covered = 0;
    for (const x of [-6, -3, 0, 3, 6]) for (let z = 41; z <= 56; z += 5) {      // (das Vorfeld; daneben steht je nach Welt Wald)
      const p = { x: place.x + x + 0.5, y: ground(place.x + x, place.z + z), z: place.z + z + 0.5 };
      if (Math.abs(p.y - place.y) > 6) continue;                          // ein Baum
      target.teleport(p);
      spots++;
      if (shooters.some(f => Math.hypot(f.entity.location.x - p.x, f.entity.location.y - p.y, f.entity.location.z - p.z) <= 26 && vantage(f, target))) covered++;
    }
    target.remove();
    say("unter Beschuss", covered, "von", spots, "Stellen im Vorfeld, Besatzung", warriorsOf(realm.id).length, "davon Schützen", shooters.length);
    ok(covered >= spots * 0.3, `nur ${covered} von ${spots} Stellen im Vorfeld liegen unter Beschuss`);
    // Das Heer vor dem Tor, ein Rammbock mit Mannschaft, der Befehl: Greift den Herrscher an
    const front = { x: place.x + 6, z: box.z1 + 16 }, kinds = ["engineer", "shieldbearer", "swordsman", "spearman", "man_at_arms", "archer", "knight", "crossbowman", "captain", "knight"], men = [];
    me.teleport({ x: front.x + 0.5, y: ground(front.x, front.z), z: front.z + 0.5 });
    await wait(10);
    declareWar(realm, me.id);
    for (let i = 0; i < 20; i++) {
      const x = place.x - 9 + (i % 10) * 2, z = front.z + 3 + Math.floor(i / 10) * 2;
      men.push(raise(me, i === 10 ? "swordsman" : kinds[i % 10], dimension, { x, y: ground(x, z), z }, { rank: 2 }));
    }
    follow(me, men);
    const ram = setUp(dimension, { x: place.x + 0.5, y: ground(place.x, place.z + 48), z: place.z + 48.5 }, SIEGE.battering_ram, { yaw: 180, owner: me.id });
    await wait(20);
    const g = engineOf(ram);
    man(me, g);
    for (let i = 0; i < 20 && !soldiersOn(g).length; i++) await wait(20);
    ok(soldiersOn(g).length === 1, "niemand bedient den Rammbock");
    await wait(Math.floor(Math.random() * 20));                            // (er soll aus jedem Takt heraus ankommen)
    command(me, g, { at: { x: place.x + 0.5, y: place.y + 1.2, z: place.z + 33.5 } });
    const lord = warriorsOf(realm.id, f => f.role.id === "lord")[0], begin = system.currentTick, clock = Date.now(), searches = tally.searches;
    attack(me, lord.entity, men.filter(f => !f.gun));
    let shut = 0, most = 0, met = 0;
    const course = [];
    for (let i = 0; i < 60 && !breachesOf(place).length; i++) {
      await wait(20);
      if (ram.isValid && i % 3 === 0) {
        const p = ram.location, yaw = g.yaw * Math.PI / 180, before = [2, 3].map(d => dimension.getBlock({ x: p.x - Math.sin(yaw) * d, y: p.y + 1.1, z: p.z + Math.cos(yaw) * d })?.typeId.split(":")[1]);
        course.push(`${i}: ${(p.x - place.x).toFixed(1)}/${(p.y - place.y).toFixed(1)}/${(p.z - place.z).toFixed(1)} ${Math.round(g.yaw)}° ${g.barrier || "frei"} ${g.detour ? "Umweg" : ""} ${before}`);
      }
      if (!breachesOf(place).length) {
        const early = men.filter(f => f.entity.isValid && inside(f.entity.location));
        if (early.length > shut) say(`nach ${i} s drinnen, und das Tor ist zu:`, early.map(f => `${f.me.t} ${["x", "y", "z"].map(k => (f.entity.location[k] - place[k]).toFixed(1)).join("/")} Leben ${Math.round(f.entity.getComponent("minecraft:health")?.currentValue ?? 0)} ${f.entity.isOnGround ? "am Boden" : "in der Luft"}`));
        shut = Math.max(shut, early.length);
      }
    }
    const opened = Math.round((system.currentTick - begin) / 20);
    say("Weg des Rammbocks", course.join(" | "));
    if (!breachesOf(place).length && ram.isValid) {
      const near = {};
      for (const e of dimension.getEntities({ location: ram.location, maxDistance: 7 })) near[e.typeId.replace("kingdomsatwar:", "")] = (near[e.typeId.replace("kingdomsatwar:", "")] ?? 0) + 1;
      say("der Rammbock steckt bei", ["x", "y", "z"].map(k => (ram.location[k] - place[k]).toFixed(1)), "Mannschaft", soldiersOn(g).length, "um ihn herum", near);
    }
    ok(breachesOf(place).length === 1, `nach ${opened} s ist das Tor noch zu, der Rammbock steht bei ${Math.round((ram.isValid ? ram.location.z : 0) - place.z)}`);
    ok(shut === 0, `${shut} sind durch das geschlossene Tor gekommen`);
    for (let i = 0; i < 40; i++) {
      await wait(20);
      most = Math.max(most, men.filter(f => f.entity.isValid && alive(f.entity) && inside(f.entity.location)).length);
      met = Math.max(met, warriorsOf(realm.id, f => f.role.walks && f.target).length);
    }
    const rate = (system.currentTick - begin) / (Date.now() - clock) * 1000;
    say("Tor offen nach", opened, "s, in der Burg", most, "Verteidiger im Kampf", met, "es leben", men.filter(f => f.entity.isValid && alive(f.entity)).length, "gegen", warriorsOf(realm.id).length, "Suchen", tally.searches - searches, "Ticks je Sekunde", Math.round(rate * 10) / 10);
    ok(most >= 5, `nur ${most} stürmen durch das offene Tor`);
    ok(met >= 3, `nur ${met} stellen sich ihnen entgegen`);
    ok(rate > 19, `${rate.toFixed(1)} Ticks je Sekunde`);
    if (ram.isValid) ram.remove();
  } finally {
    for (const m of menOf(me.id)) dismiss(m);
    reset(realm.id);
    world.tickingAreaManager.removeTickingArea("kaw_sturm");
  }
}, { seconds: 240 });
