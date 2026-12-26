// Gegenprobe der Kriegskapitel mit frischen Augen (docs/abdeckung/gegenprobe_be_krieg.md): was dort gefunden und behoben wurde, bleibt behoben.
import { system, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { alive } from "../core/combat.js";
import { tally } from "../core/walk.js";
import { raise, dismiss } from "../war/army/men.js";
import { attack, follow } from "../war/army/orders.js";
import { menOf } from "../war/army/roster.js";
import { vantage } from "../war/blows.js";
import { bannersOf, castlePlace } from "../war/realm/castle.js";
import { declareWar } from "../war/realm/diplomacy.js";
import { realmOf } from "../war/realm/realms.js";
import { reset } from "../war/realm/state.js";
import { breachesOf } from "../war/realm/storm.js";
import { muster, vanish, warriorsOf } from "../war/realm/warriors.js";
import { bellNear } from "../war/realm/watch.js";
import { command, man, soldiersOn } from "../war/siege/crew.js";
import { engineOf } from "../war/siege/engine.js";
import { setUp } from "../war/siege/kits.js";
import { launch } from "../war/siege/shots.js";
import { SIEGE } from "../war/siege/types.js";
import { CELL, enter, entryAt, isSettled, PLANNED, placesNear, settle } from "../world/places.js";
import { prepareUnique, settleCell } from "../world/plan.js";
import { greatSeats } from "../world/realms.js";

const say = (...x) => console.warn(`[KAW] Gegenprobe Krieg: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v))).join(" ")}`);
const cell = v => Math.floor(v / CELL);
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const castles = (dimension, id) => placesNear(dimension, { x: 0, z: 0 }, 6000, "realm_castle", true).filter(place => place.entry.r === id);

probe("Gegenprobe Krieg: Stammburgen", async ({ ok, equal, player, dimension, wait }) => {
  const { me } = await player(), seats = greatSeats(), count = () => seats.map(seat => castles(dimension, seat.id).length);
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
  equal(left.map(place => place.key), [near.join(",")], "geblieben ist die, die noch entstehen kann");
  settle("overworld", ...near);
  await prepareUnique();
  const [again] = castles(dimension, seat.id);
  ok(again && !isSettled("overworld", cell(again.x), cell(again.z)), `im erledigten Feld entstünde sie nie: ${again?.key}`);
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
  const { box } = place, x0 = cell(place.x) * CELL, z0 = cell(place.z) * CELL;
  ok(box.x0 >= x0 && box.z0 >= z0 && box.x1 < x0 + CELL && box.z1 < z0 + CELL, `ragt aus ihrem Feld: ${JSON.stringify(box)}`);
  for (let i = 0; i < 30 && warriorsOf("eisenmark").length < 28; i++) {
    me.teleport({ x: place.x, y: place.y + 60, z: place.z });
    await wait(20);
  }
  equal(warriorsOf("eisenmark").length, 28, "die Besatzung");
  say("Eisenmark steht bei", place.x, place.y, place.z, "Sitz", seats.find(s => s.id === "eisenmark").x, seats.find(s => s.id === "eisenmark").z);
}, { seconds: 200 });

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
  await wait(10);
  horse.getComponent("minecraft:rideable").addRider(me);
  await wait(10);
  back();
  await wait(60);
  say("im Sattel", { "Herr am Boden": me.isOnGround, "Pferd am Boden": horse.isOnGround, weit: far() });
  ok(far() < 12, `sie holen den Reiter nicht ein: ${far().toFixed(1)} Blöcke`);
  horse.remove();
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
  const inside = p => p.x > box.x0 + 8 && p.x < box.x1 - 8 && p.z > box.z0 + 8 && p.z < box.z1 - 8;
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  me.teleport({ x: place.x, y: place.y + 60, z: place.z });
  await world.tickingAreaManager.createTickingArea("kaw_sturm", { dimension, from: { x: place.x - 56, y: 0, z: place.z - 48 }, to: { x: place.x + 56, y: 0, z: place.z + 72 } });
  try {
    ok([...bannersOf(place)].filter(Boolean).length >= 3, "in der Burg hängt kein Reichsbanner");
    // Von den Mauern beschossen wird, wer davorsteht: Früher lagen im Vorfeld zwei von 88 Stellen frei
    const shooters = warriorsOf(realm.id, f => f.role.ranged), target = dimension.spawnEntity("minecraft:armor_stand", { x: place.x, y: place.y + 1, z: place.z + 50 });
    let spots = 0, covered = 0;
    for (let x = -30; x <= 30; x += 10) for (let z = 41; z <= 56; z += 5) {
      const p = { x: place.x + x + 0.5, y: ground(place.x + x, place.z + z), z: place.z + z + 0.5 };
      if (Math.abs(p.y - place.y) > 6) continue;                          // ein Baum
      target.teleport(p);
      spots++;
      if (shooters.some(f => Math.hypot(f.entity.location.x - p.x, f.entity.location.y - p.y, f.entity.location.z - p.z) <= 26 && vantage(f, target))) covered++;
    }
    target.remove();
    ok(covered >= spots * 0.3, `nur ${covered} von ${spots} Stellen vor der Mauer liegen unter Beschuss`);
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
    command(me, g, { at: { x: place.x + 0.5, y: place.y + 1.2, z: place.z + 33.5 } });
    const lord = warriorsOf(realm.id, f => f.role.id === "lord")[0], begin = system.currentTick, clock = Date.now(), searches = tally.searches;
    attack(me, lord.entity, men.filter(f => !f.gun));
    let shut = 0, most = 0, met = 0;
    for (let i = 0; i < 60 && !breachesOf(place).length; i++) {
      await wait(20);
      shut = Math.max(shut, men.filter(f => f.entity.isValid && inside(f.entity.location)).length);
    }
    const opened = Math.round((system.currentTick - begin) / 20);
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
