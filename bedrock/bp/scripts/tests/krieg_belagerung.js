// Belagerung mit einem echten Spieler: aufstellen, laden, zielen, werfen; Bresche, Bolzen, Tor, Mannschaft, Turm, Wagen, Schaden und Zerlegen.
import { ItemStack } from "@minecraft/server";
import { count } from "../core/coins.js";
import { alive, health, hurt } from "../core/combat.js";
import { probe } from "./lib/probe.js";
import { pretend, press } from "../companions/inputs.js";
import { useBaton } from "../war/army/orders.js";
import { raise } from "../war/army/men.js";
import { FOLLOW, HOLD } from "../war/army/types.js";
import { path, reach, solve } from "../war/siege/aim.js";
import { command, dismiss, man, soldiersOn } from "../war/siege/crew.js";
import { dismantle, engineOf, loadFrom, muzzle, muzzleVelocity, ready, riders, setShare, share } from "../war/siege/engine.js";
import { breakable, ramHits } from "../war/siege/impacts.js";
import { setUp } from "../war/siege/kits.js";
import { inFlight } from "../war/siege/shots.js";
import { lower, open, platform, raise as lift, survey } from "../war/siege/tower.js";
import { hitch } from "../war/siege/tow.js";
import { SIEGE } from "../war/siege/types.js";

const say = (...x) => console.warn(`[KAW] Belagerung: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v, (k, n) => (typeof n === "number" ? Math.round(n * 100) / 100 : n)))).join(" ")}`);
const far = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const empty = (dimension, at) => dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 14} ${at.z + 16} air`);

probe("Belagerung: Regeln", async ({ ok, equal, dimension, at }) => {
  const { catapult, trebuchet } = SIEGE;
  ok(reach(catapult, catapult.min) < 20 && reach(catapult, catapult.max) > 60, `Katapult ${reach(catapult, catapult.min).toFixed(1)} bis ${reach(catapult, catapult.max).toFixed(1)}`);
  ok(reach(trebuchet, trebuchet.max) > 110, `Tribok bis ${reach(trebuchet, trebuchet.max).toFixed(1)}`);
  const from = { x: 0, y: 2, z: 0 }, power = solve(catapult, from, { x: 0, y: 0, z: 40 });
  ok(Math.abs(reach(catapult, power, -2) - 40) < 0.2, `Ziel in 40 Blöcken: ${reach(catapult, power, -2)}`);
  const block = id => {
    dimension.setBlockType({ x: at.x, y: at.y + 2, z: at.z }, id);
    return dimension.getBlock({ x: at.x, y: at.y + 2, z: at.z });
  };
  equal(["fence_gate", "iron_bars", "oak_planks", "stone_bricks", "cobblestone_wall", "iron_trapdoor", "glass"].map(id => ramHits(block(id))), [2, 3, 3, 0, 4, 3, 1], "Stöße des Rammbocks");
  equal(["cobblestone", "obsidian", "end_stone", "bedrock"].map(id => [breakable(block(id), 6), breakable(block(id), 9)]), [[true, true], [false, false], [false, true], [false, false]], "was ein Stein zerschlägt");
  block("air");
});

probe("Belagerung: Katapult", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 13 } });
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  me.setRotation({ x: 0, y: 0 });
  // mit dem Bausatz aufstellen
  me.getComponent("minecraft:equippable").setEquipment("Mainhand", new ItemStack("kingdomsatwar:catapult"));
  await act("useOnBlock", me.selectedSlotIndex, { x: at.x, y: at.y - 1, z: at.z - 10 }, "Up");
  await wait(5);
  let entity = dimension.getEntities({ type: "kingdomsatwar:catapult" })[0];
  ok(!!entity, "der Bausatz stellt nichts auf");
  entity ??= setUp(dimension, { x: at.x + 0.5, y: at.y, z: at.z - 9.5 }, SIEGE.catapult, { owner: me.id });
  await wait(5);
  const g = engineOf(entity);
  if (!ok(!!g, "kein Gerät")) return;
  equal(Math.round(health(entity).effectiveMax), 120, "Leben");
  // laden
  me.getComponent("minecraft:inventory").container.addItem(new ItemStack("kingdomsatwar:siege_stone", 16));
  equal([loadFrom(g, me, 5), g.own.a, count(me, "kingdomsatwar:siege_stone")], [5, 5, 11], "laden");
  // bedienen: aufsteigen, zielen, springen
  entity.getComponent("minecraft:rideable").addRider(me);
  await wait(5);
  ok(riders(g)[0]?.id === me.id, "nicht an der Waffe");
  say("Schütze steht", { x: me.location.x - entity.location.x, y: me.location.y - entity.location.y, z: me.location.z - entity.location.z });
  ok(Math.abs(me.location.y - entity.location.y) < 0.12, `steht ${me.location.y - entity.location.y} über dem Boden`);
  // eine Mauer als Ziel (die Platte ist zu klein für einen Wurf: flachster Wurf, Mauer davor)
  dimension.runCommand(`fill ${at.x - 4} ${at.y} ${at.z + 12} ${at.x + 4} ${at.y + 9} ${at.z + 13} cobblestone`);
  const zombie = dimension.spawnEntity("minecraft:husk", { x: at.x + 0.5, y: at.y, z: at.z + 10.8 });
  zombie.addEffect("slowness", 2000, { amplifier: 9 });
  me.setRotation({ x: 0, y: 0 });
  await act("lookAt", { x: at.x + 0.5, y: at.y + 1.5, z: at.z + 9 });
  await wait(20);
  equal(ready(g), true, "bereit");
  const p0 = muzzle(g), plan = path(p0, muzzleVelocity(g), 40);
  press(me, "jump");
  await wait(5);
  const stone = dimension.getEntities({ type: "kingdomsatwar:siege_projectile" })[0];
  ok(!!stone && inFlight() === 1, "kein Stein in der Luft");
  const track = [];
  for (let i = 0; i < 14 && stone?.isValid; i++) {
    track.push([stone.location.y + 0.3, stone.location.z]);
    await wait(1);
  }
  const off = Math.min(...plan.slice(0, 6).map(q => (track[0] ? Math.hypot(q.y - track[0][0], q.z - track[0][1]) : 9)));
  say("Bahn", track.slice(0, 8), "gerechnet", plan.slice(0, 9).map(q => [q.y, q.z]));
  ok(off < 0.35, `Bahn weicht ab: ${off}`);
  await wait(30);
  let gone = 0;
  for (let x = -4; x <= 4; x++) for (let y = 0; y <= 9; y++) for (const z of [12, 13]) if (dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + z }).isAir) gone++;
  ok(gone >= 3, `Bresche: ${gone} Blöcke`);
  ok(!alive(zombie) || health(zombie).currentValue < health(zombie).effectiveMax - 3, `der Zombie davor ist unverletzt: ${alive(zombie) ? health(zombie).currentValue : 0}`);
  say("Bresche", gone, "Zombie", alive(zombie) ? health(zombie).currentValue : "tot");
  if (zombie.isValid) zombie.remove();
  equal(g.own.a, 4, "ein Stein verbraucht");
  // am Handy löst auch der Kommandostab aus
  for (let i = 0; i < 12 && !ready(g); i++) await wait(10);
  pretend(me, { touch: true });
  useBaton(me);
  await wait(12);
  pretend(me);
  equal(g.own.a, 3, "der Stab löst am Handy nicht aus");
  // fahren
  const z0 = entity.location.z;
  pretend(me, { forward: 1 });
  await wait(40);
  pretend(me);
  await wait(6);
  ok(entity.location.z - z0 > 1.2 && entity.location.z - z0 < 3, `gefahren: ${(entity.location.z - z0).toFixed(2)}`);
  // drehen
  me.setRotation({ x: 0, y: 90 });
  await act("lookAt", { x: at.x - 20, y: at.y + 1, z: entity.location.z });
  await wait(70);
  ok(Math.abs(g.yaw - me.getRotation().y) < 6 && Math.abs(g.yaw - 90) < 12, `gedreht: ${g.yaw}, Blick ${me.getRotation().y}`);
  // Schaden, ausbessern, zerlegen
  entity.getComponent("minecraft:rideable").ejectRiders();
  entity.applyDamage(60, { cause: "entityAttack" });
  await wait(3);
  ok(share(g) > 0.38 && share(g) < 0.52, `Zustand ${share(g)}`);
  me.teleport({ x: entity.location.x + 2, y: at.y, z: entity.location.z });
  await wait(3);
  equal(dismantle(g, me), true, "zerlegen");
  await wait(3);
  equal([entity.isValid, count(me, "kingdomsatwar:catapult"), count(me, "kingdomsatwar:siege_stone")], [false, 1, 14], "Bausatz und Steine zurück");
  empty(dimension, at);
}, { seconds: 90 });

probe("Belagerung: Mannschaft", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x + 6.5, y: at.y, z: at.z - 12 } });
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  // Balliste mit Mannschaft gegen Zombies
  const ballista = setUp(dimension, { x: at.x + 0.5, y: at.y, z: at.z - 12.5 }, SIEGE.ballista, { owner: me.id });
  const men = ["swordsman", "engineer"].map((type, i) => raise(me, type, dimension, { x: at.x + 3 + i * 2, y: at.y, z: at.z - 9 }));
  await wait(20);
  const g = engineOf(ballista);
  me.getComponent("minecraft:inventory").container.addItem(new ItemStack("kingdomsatwar:ballista_bolt", 16));
  loadFrom(g, me, 10);
  man(me, g);
  for (let i = 0; i < 20 && !soldiersOn(g).length; i++) await wait(10);
  equal(soldiersOn(g).map(f => f.me.t), ["engineer"], "der Belagerungsknecht bedient sie");
  const f = soldiersOn(g)[0];
  if (f) say("Soldat steht", { y: f.entity.location.y - ballista.location.y, rest: f.entity.getProperty("kingdomsatwar:rest"), hands: f.entity.getProperty("kingdomsatwar:hands") });
  const foes = [0, 1.6, 3.2].map(z => dimension.spawnEntity("minecraft:husk", { x: at.x + 0.5, y: at.y, z: at.z + 6 + z }));
  for (const foe of foes) foe.addEffect("slowness", 2000, { amplifier: 9 });
  await wait(200);
  const lost = foes.map(foe => (alive(foe) ? health(foe).effectiveMax - health(foe).currentValue : 99));
  ok(lost[0] >= 22 && lost[1] > 5, `Bolzen treffen nicht oder schlagen nicht durch: ${lost}`);
  ok(g.own.a < 10, "nicht geschossen");
  say("Bolzen", { Schaden: lost, Vorrat: g.own.a });
  for (const foe of foes) if (foe.isValid) foe.remove();
  dismiss(me, g);
  await wait(10);
  equal([soldiersOn(g).length, men[1].me.m, men[1].entity.getProperty("kingdomsatwar:rest")], [0, FOLLOW, 0], "Mannschaft abgezogen");
  // eine beschädigte Waffe bessert der Belagerungsknecht mit dem Hammer aus: alle zehn Ticks ein Schlag, drei Hundertstel in zwei Sekunden
  setShare(g, 0.5);
  for (let i = 0; i < 30 && share(g) < 0.502; i++) await wait(10);
  const before = share(g);
  await wait(80);
  const gained = share(g) - before;
  say("ausgebessert", { von: before, um: gained });
  ok(gained > 0.035 && gained < 0.08, `der Knecht bessert nicht richtig aus: ${gained.toFixed(3)} in vier Sekunden`);
  ballista.remove();
  // der Rammbock bricht ein Tor
  const ramEntity = setUp(dimension, { x: at.x - 5.5, y: at.y, z: at.z - 8.5 }, SIEGE.battering_ram, { owner: me.id });
  dimension.runCommand(`fill ${at.x - 9} ${at.y} ${at.z + 2} ${at.x - 2} ${at.y + 4} ${at.z + 2} stone_bricks`);
  dimension.runCommand(`fill ${at.x - 7} ${at.y} ${at.z + 2} ${at.x - 5} ${at.y + 2} ${at.z + 2} oak_planks`);
  await wait(10);
  const r = engineOf(ramEntity);
  man(me, r);
  for (let i = 0; i < 20 && !soldiersOn(r).length; i++) await wait(10);
  command(me, r, { at: { x: at.x - 5.5, y: at.y + 1.6, z: at.z + 2 } });
  for (let i = 0; i < 40 && !dimension.getBlock({ x: at.x - 6, y: at.y + 1, z: at.z + 2 }).isAir; i++) await wait(10);
  const hole = [-7, -6, -5].flatMap(x => [0, 1, 2].map(y => dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + 2 }))).filter(b => b.isAir).length;
  ok(hole >= 3, `Tor: ${hole} von 9 offen, Rammbock bei z ${(ramEntity.location.z - at.z).toFixed(1)}`);
  dismiss(me, r);
  ramEntity.remove();
  empty(dimension, at);
  for (const one of men) if (one.entity.isValid) one.entity.remove();
}, { seconds: 100 });

probe("Belagerung: Der Rammbock findet herum", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x + 13.5, y: at.y, z: at.z - 14 } }), fill = (a, b, block) => dimension.runCommand(`fill ${[a, b].flatMap(p => [at.x + p[0], at.y + p[1], at.z + p[2]].map(Math.floor)).join(" ")} ${block}`);
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  empty(dimension, at);
  // Er steht in einer Tasche: vor ihm eine Mauer, links und rechts auch. Dahinter ein Hang aus drei Stufen, oben ein Tor aus Zäunen zwischen zwei Pfeilern
  fill([-14, -1, -16], [14, -1, 16], "stone");
  fill([-5, 0, -4], [5, 3, -4], "stone_bricks");
  fill([-5, 0, -9], [-5, 3, -4], "stone_bricks");
  fill([5, 0, -9], [5, 3, -4], "stone_bricks");
  for (const [z, high] of [[3, 0], [5, 1], [7, 2]]) fill([-14, high, z], [14, high, 16], "dirt");
  fill([-9, 3, 14], [9, 7, 14], "stone_bricks");
  fill([-1, 3, 14], [1, 5, 14], "oak_fence");
  const ram = setUp(dimension, { x: at.x + 0.5, y: at.y, z: at.z - 7.5 }, SIEGE.battering_ram, { owner: me.id }), man1 = raise(me, "engineer", dimension, { x: at.x + 2.5, y: at.y, z: at.z - 11.5 });
  await wait(20);
  const r = engineOf(ram), gate = () => [-1, 0, 1].flatMap(x => [3, 4, 5].map(y => dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + 14 }))).filter(b => b.isAir).length, course = [];
  man(me, r);
  for (let i = 0; i < 20 && !soldiersOn(r).length; i++) await wait(10);
  command(me, r, { at: { x: at.x + 0.5, y: at.y + 4.6, z: at.z + 14.5 } });
  let ticks = 0;
  for (; ticks < 1200 && gate() < 3 && ram.isValid; ticks += 10) {
    await wait(10);
    if (ticks % 40 === 0 && ram.isValid) course.push(`${(ram.location.x - at.x).toFixed(1)}/${(ram.location.y - at.y).toFixed(1)}/${(ram.location.z - at.z).toFixed(1)}`);
  }
  say("Weg um die Tasche", `${ticks / 20} s`, course.join(" "));
  ok(gate() >= 3, `nach ${ticks / 20} s ist das Tor noch zu (${course.slice(-3).join(" ")})`);
  dismiss(me, r);
  if (ram.isValid) ram.remove();
  if (man1.entity.isValid) man1.entity.remove();
  empty(dimension, at);
}, { seconds: 90 });

// Mit der Axt zerhackt man ein Gerät doppelt so schnell – auch mit der Labrys, und auch ein Soldat, der eine führt (SiegeWeaponEntity.hurtServer)
probe("Belagerung: Axt", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x + 6.5, y: at.y, z: at.z - 12 } }), hand = me.getComponent("minecraft:equippable");
  const engine = setUp(dimension, { x: at.x + 0.5, y: at.y, z: at.z - 6.5 }, SIEGE.trebuchet, {});
  const men = ["swordsman", "engineer"].map((type, i) => raise(me, type, dimension, { x: at.x + 6 + i * 2, y: at.y, z: at.z - 9 }));
  await wait(20);
  const cost = async (by, held) => {
    if (held !== undefined) hand.setEquipment("Mainhand", held ? new ItemStack(held) : undefined);
    await wait(14);
    const before = health(engine).currentValue;
    hurt(engine, 6, by);
    return before - health(engine).currentValue;
  };
  const fist = await cost(me, ""), axe = await cost(me, "minecraft:iron_axe"), labrys = await cost(me, "kingdomsatwar:labrys"), thrown = await cost(me, "kingdomsatwar:throwing_axe");
  const [sword, engineer] = [await cost(men[0].entity), await cost(men[1].entity)];
  say("Axt", { fist, axe, labrys, thrown, sword, engineer });
  ok(fist > 0 && sword > 0, `kein Schaden (${fist}, ${sword})`);
  equal([axe / fist, labrys / fist, thrown / fist, engineer / sword].map(v => Math.round(v * 10) / 10), [2, 2, 1, 2], "Axt, Labrys, Wurfaxt, Belagerungsknecht");
  engine.remove();
  for (const one of men) if (one.entity.isValid) one.entity.remove();
}, { seconds: 60 });

probe("Belagerung: Turm und Wagen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x + 8.5, y: at.y, z: at.z - 12 } });
  // eine Mauer mit Wehrgang: Krone auf 9 Blöcken, davor Zinnen
  dimension.runCommand(`fill ${at.x - 8} ${at.y} ${at.z + 4} ${at.x + 8} ${at.y + 8} ${at.z + 8} stone_bricks`);
  dimension.runCommand(`fill ${at.x - 8} ${at.y + 9} ${at.z + 4} ${at.x + 8} ${at.y + 9} ${at.z + 4} stone_bricks`);
  const tower = setUp(dimension, { x: at.x + 0.5, y: at.y, z: at.z - 4.5 }, SIEGE.siege_tower, { owner: me.id });
  const men = Array.from({ length: 5 }, (_, i) => raise(me, "swordsman", dimension, { x: at.x + 3 + i, y: at.y, z: at.z - 8 }));
  await wait(15);
  const g = engineOf(tower);
  equal([platform(g), tower.getComponent("minecraft:rideable").seatCount], [10, 9], "Plattform und Plätze");
  equal(survey(g).problem, "no_wall", "noch keine Mauer in Reichweite");
  man(me, g);
  for (let i = 0; i < 30 && soldiersOn(g).length < 5; i++) await wait(10);
  equal(soldiersOn(g).length, 5, "an Bord");
  say("oben", soldiersOn(g).map(f => [f.entity.location.y - tower.location.y, f.entity.location.x - tower.location.x, f.entity.location.z - tower.location.z]));
  command(me, g, { at: { x: at.x + 0.5, y: at.y + 9, z: at.z + 4 } });
  for (let i = 0; i < 60 && !open(g); i++) await wait(10);
  ok(open(g), `Brücke liegt nicht auf: ${JSON.stringify(survey(g))} bei z ${(tower.location.z - at.z).toFixed(1)}`);
  say("Brücke", { Winkel: g.bridge, drüben: g.landing });
  for (let i = 0; i < 20 && soldiersOn(g).length > 1; i++) await wait(10);
  await wait(10);
  const up = men.filter(f => f.entity.isValid && f.entity.location.y > at.y + 8.5 && f.entity.location.z > at.z + 3.5);
  ok(up.length >= 4, `auf der Mauer: ${up.length}, Höhen ${men.map(f => (f.entity.location.y - at.y).toFixed(1))}`);
  equal(up.every(f => f.me.m === HOLD), true, "halten dort Stellung");
  lift(g);
  await wait(70);
  equal(g.bridge, 0, "Brücke wieder oben");
  equal(lower(g, me), true, "und noch einmal hinab");
  dismiss(me, g);
  await wait(5);
  tower.remove();
  for (const f of men) if (f.entity.isValid) f.entity.remove();
  empty(dimension, at);
  // der Planwagen hinter dem Pferd
  const wagon = setUp(dimension, { x: at.x - 8.5, y: at.y, z: at.z - 8.5 }, SIEGE.wagon, { owner: me.id }), horse = dimension.spawnEntity("minecraft:horse", { x: at.x - 8.5, y: at.y, z: at.z - 3.5 });
  horse.triggerEvent("minecraft:ageable_grow_up");
  await wait(10);
  const w = engineOf(wagon), hold = wagon.getComponent("minecraft:inventory")?.container;
  equal(hold?.size, 54, "Laderaum");
  hold?.addItem(new ItemStack("minecraft:cobblestone", 64));
  await wait(25);
  equal(wagon.getProperty("kingdomsatwar:cargo"), 1, "Ladung zu sehen");
  equal(hitch(w, me, horse), true, "vorgespannt");
  const from = { ...wagon.location };
  for (let i = 0; i < 30; i++) {
    horse.teleport({ x: horse.location.x, y: at.y, z: horse.location.z + 0.3 });
    await wait(2);
  }
  await wait(20);
  say("Wagen", { gerollt: far(from, wagon.location), Abstand: far(wagon.location, horse.location), Winkel: w.yaw });
  ok(far(from, wagon.location) > 5, `der Wagen rollt nicht: ${far(from, wagon.location).toFixed(1)}`);
  ok(far(wagon.location, horse.location) < 5.5, `Seil zu lang: ${far(wagon.location, horse.location).toFixed(1)}`);
  dismantle(w, me);
  await wait(3);
  ok(dimension.getEntities({ type: "minecraft:item" }).some(e => e.getComponent("minecraft:item").itemStack.typeId === "minecraft:cobblestone"), "die Ladung ist fort");
  horse.remove();
}, { seconds: 120 });
