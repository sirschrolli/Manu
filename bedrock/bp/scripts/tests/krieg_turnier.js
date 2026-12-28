// Turnier mit einem echten Reiter: Schranken setzen, sich an der Tafel melden, zu Pferd mit eingelegter Lanze gegen drei Ritter anreiten – und gewinnen.
// Dazu Stechpuppe, Reiterhieb, Rangliste, Aufgeben und Abbruch.
import { BlockPermutation, ItemStack, system, world } from "@minecraft/server";
import { on } from "../core/bus.js";
import { give, total } from "../core/coins.js";
import { alive, health } from "../core/combat.js";
import { answers, probe } from "./lib/probe.js";
import { couched, speedOf } from "../war/knight/couch.js";
import { forceOf, plant, rate } from "../war/knight/quintain.js";
import { rideFactor } from "../war/knight/riding.js";
import { saddleUp } from "../war/army/steed.js";
import { lacking, points, tests, uTurn } from "../war/tourney/joust.js";
import { LANE, along, at as spot, count, find, obstruction, out, stand } from "../war/tourney/lists.js";
import { bout, expected, forgetDay, playerEntry, rankOf, riderOf, sorted, store } from "../war/tourney/ranking.js";
import { FEE, PRIZE, enlist, refusal, running } from "../war/tourney/tournament.js";

const say = (...x) => console.warn(`[KAW] Turnier: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v, (k, n) => (typeof n === "number" ? Math.round(n * 100) / 100 : n)))).join(" ")}`);
const feats = [];
/** Dasselbe wie `act`, nur ohne zu warten: Im Galopp zählt jeder Tick. */
const quick = (me, action, ...args) => system.sendScriptEvent("kawprobe:do", JSON.stringify({ name: me.name, action, args }));
on("feat", ({ id }) => feats.push(id));

/** Ein Turnierplatz nach Süden: Boden, Schranken, Tafel. */
async function yard(dimension, at, wait, long = 20) {
  const from = at.z - Math.floor(long / 2);
  for (const z of [-40, -20, 0, 20]) dimension.runCommand(`fill ${at.x - 7} ${at.y - 1} ${at.z + z} ${at.x + 7} ${at.y - 1} ${at.z + z + 19} grass_block`);
  for (const z of [-40, -20, 0, 20]) dimension.runCommand(`fill ${at.x - 7} ${at.y} ${at.z + z} ${at.x + 7} ${at.y + 6} ${at.z + z + 19} air`);
  await wait(5);
  const tilt = BlockPermutation.resolve("kingdomsatwar:tilt", { "kaw:axis": "z" });
  for (let i = 0; i < long; i++) dimension.setBlockPermutation({ x: at.x, y: at.y, z: from + i }, tilt);
  const board = { x: at.x + 4, y: at.y, z: at.z };
  dimension.setBlockType(board, "kingdomsatwar:tourney_board");
  return { board, from };
}
probe("Turnier: Regeln", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x + 6.5, y: at.y, z: at.z + 0.5 } });
  const { board, from } = await yard(dimension, at, wait), l = find(dimension, board);
  equal(l, { axis: "z", from, to: from + 19, across: at.x, y: at.y }, "Schranken");
  equal([count(l), obstruction(dimension, l)], [20, undefined], "freie Bahn");
  dimension.setBlockType({ x: at.x + 2, y: at.y + 1, z: at.z - 6 }, "stone");
  const where = p => p && [p.x - at.x, p.y - at.y, p.z - at.z];
  equal(where(obstruction(dimension, l)), [2, 1, -6], "ein Block in der Bahn");
  const no = JSON.stringify(refusal(dimension, board, me)?.text ?? "");
  ok(no.includes("tourney.kingdomsatwar.refused.blocked") && [at.x + 2, at.y + 1, at.z - 6].every(n => no.includes(String(n))), `die Absage nennt die Stelle: ${no}`);
  dimension.setBlockType({ x: at.x + 2, y: at.y + 1, z: at.z - 6 }, "air");
  dimension.setBlockType({ x: at.x - 1, y: at.y - 1, z: at.z + 3 }, "air");
  equal(where(obstruction(dimension, l)), [-1, -1, 3], "ein Loch in der Bahn");
  dimension.setBlockType({ x: at.x - 1, y: at.y - 1, z: at.z + 3 }, "stone");
  equal([points(3, true), points(5, false), points(9, false), points(9, true)], [0, 1, 2, 3], "Punkte");
  const turn = uTurn(l, 1, 1, false), last = turn[turn.length - 1];
  ok(Math.abs(last[0] - stand(l, 1)) < 1e-6 && Math.abs(last[1] + LANE) < 1e-6, `Wende endet bei ${last}`);
  // Rangliste
  refusal(dimension, board, me);
  give(me, 40);
  equal(refusal(dimension, board, me), undefined, "darf sich melden");
  const all = sorted();
  ok(all.length >= 8 && all.every(([, e], i) => !i || all[i - 1][1].m >= e.m), `Rangliste ${all.length}`);
  say("Rangliste", all.map(([id, e]) => `${id} ${e.n} ${e.m}`));
  const a = { m: 1000, b: 0, w: 0 }, b = { m: 1200, b: 0, w: 0 };
  bout(a, b);
  equal([a.m - 1000, 1200 - b.m, a.w, b.b], [24, 24, 1, 1], "Ruhm nach einem Sieg über einen Stärkeren");
  ok(Math.abs(expected(1000, 1000) - 0.5) < 1e-9, "gleich stark");
  equal([rideFactor(3), Math.round(rideFactor(13) * 100), rideFactor(20)], [1, 150, 1.5], "Reiterhieb");
  equal([rate(forceOf(6)), rate(forceOf(8)), rate(forceOf(11)), rate(forceOf(14))], [0, 2, 3, 3], "Wertung der Stechpuppe");
  // Fenster: melden und aufgeben
  const purse = total(me);
  answers(me, ["gui.kingdomsatwar.tourney.join"]);
  const { openBoard } = await import("../war/tourney/board.js");
  await openBoard(me, dimension, board);
  const now = running(dimension, board);
  ok(!!now && now.opponents.length === 3 && new Set(now.opponents).size === 3, `gemeldet: ${JSON.stringify(now?.opponents)}`);
  equal(purse - total(me), FEE, "Startgeld");
  equal(refusal(dimension, board, me)?.text?.translate, "tourney.kingdomsatwar.refused.riding", "reitet schon");
  const fame = riderOf(me.id).m;
  await wait(30);
  ok(dimension.getEntities({ type: "kingdomsatwar:tourney_knight" }).length === 1, "kein Ritter in den Schranken");
  answers(me, ["gui.kingdomsatwar.tourney.leave"]);
  await openBoard(me, dimension, board);
  await wait(3);
  ok(!running(dimension, board) && riderOf(me.id).m < fame, "aufgegeben zählt als verloren");
  equal(dimension.getEntities({ type: "kingdomsatwar:tourney_knight" }).length + dimension.getEntities({ type: "kingdomsatwar:warhorse" }).length, 0, "Ritter und Ross sind fort");
  equal(refusal(dimension, board, me)?.text?.translate, "tourney.kingdomsatwar.refused.today", "heute schon geritten");
  // Tafel fort: ohne Wertung aus
  forgetDay(me);
  enlist(dimension, board, me);
  await wait(10);
  dimension.runCommand(`setblock ${board.x} ${board.y} ${board.z} air destroy`);
  await wait(25);
  ok(!running(dimension, board), "die Tafel ist fort, das Turnier läuft weiter");
}, { seconds: 90 });

probe("Turnier: gewinnen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 3.5, y: at.y, z: at.z - 14 } });
  const { board } = await yard(dimension, at, wait), l = find(dimension, board), bag = me.getComponent("minecraft:inventory").container;
  bag.setItem(0, new ItemStack("kingdomsatwar:knight_lance"));
  give(me, 40);
  me.selectedSlotIndex = 0;
  me.getComponent("minecraft:equippable").setEquipment("Offhand", new ItemStack("kingdomsatwar:steel_buckler"));
  const horse = saddleUp(dimension, spot(l, stand(l, 0), LANE), { yaw: 0, armor: 2 });
  horse.triggerEvent("kaw:free");
  await wait(5);
  forgetDay(me);
  const before = total(me);
  const answer = enlist(dimension, board, me);
  if (!ok(answer.good, `melden: ${JSON.stringify(answer.text)}`)) return;
  const t = running(dimension, board);
  await wait(3);
  equal(lacking(l, me, 0), "mount", "noch zu Fuß");
  horse.getComponent("minecraft:rideable").addRider(me);
  await wait(3);
  equal(lacking(l, me, 0), undefined, "bereit am nördlichen Ende");
  // ein Gang ohne Sturz (dann muss er wenden), danach hebt ihn jeder Meisterstoß aus dem Sattel – sonst hinge die Probe am Würfel
  Object.assign(tests, { unhorse: false, firm: true });
  let passes = 0, rounds = 0, phase = "", top = 0, trace = [];
  const close = () => dimension.getEntities({ type: "kingdomsatwar:tourney_knight" })[0];
  for (let i = 0; i < 4000 && running(dimension, board); i++) {
    if (t.phase !== phase) {
      if (t.phase === "charge") {
        passes++;
        tests.unhorse = passes > 1;
        top = 0;
        trace = [];
        await act("use", 0);                                               // Lanze einlegen
      }
      if (phase === "charge") {
        say(`Runde ${t.round + 1} Gang ${passes}`, { ich: t.pp, er: t.pk, Stand: [t.sp, t.sk], Tempo: top, "er fiel": !!t.fallen, "ich fiel": !!t.thrown, Bahn: trace.slice(0, 4) });
        await act("stopUse");
      }
      if (t.phase === "result") rounds++;
      phase = t.phase;
    }
    const mount = me.getComponent("minecraft:riding")?.entityRidingOn, foe = close();
    if (!mount && t.phase !== "charge") {
      // aus dem Sattel gehoben: wieder aufsitzen
      horse.teleport(spot(l, stand(l, 1 - t.end), -t.side * LANE));
      horse.getComponent("minecraft:rideable").addRider(me);
      await wait(2);
      continue;
    }
    if (t.phase === "charge" && mount && foe) {
      const dir = -out(1 - t.end), a = along(l, mount.location), goal = spot(l, a + dir * Math.min(1, 0.12 + t.timer * 0.07), -t.side * LANE), v = mount.getVelocity(), rest = (stand(l, t.end) - a) * dir;
      const go = rest > 0.6 ? 1 : 0;
      mount.applyImpulse({ x: goal.x - mount.location.x - v.x, y: 0, z: (goal.z - mount.location.z) * go - v.z });
      mount.setRotation({ x: 0, y: dir > 0 ? 0 : 180 });
      const p = foe.location;
      if (!t.crossed) quick(me, "lookAt", { x: p.x, y: p.y + 1.25, z: p.z - dir * 0.2 });
      top = Math.max(top, speedOf(me));
      if (trace.length < 40 && t.timer % 8 === 0) trace.push([t.timer, speedOf(me), couched(me)]);
    } else if (["ready", "turn", "switch", "enter"].includes(t.phase) && mount) {
      // ans andere Ende, auf die andere Seite als der Ritter
      const end = 1 - t.end, goal = spot(l, stand(l, end), -t.side * LANE);
      if (Math.hypot(goal.x - mount.location.x, goal.z - mount.location.z) > 0.8) mount.teleport(goal, { rotation: { x: 0, y: end ? 180 : 0 } });
    }
    await wait(1);
  }
  say("Ende", { Gänge: passes, Runden: rounds, gewonnen: t.won, Ruhm: riderOf(me.id)?.m, Rang: rankOf(me.id), Münzen: total(me) - before, Fortschritte: [...new Set(feats)] });
  Object.assign(tests, { unhorse: undefined, firm: false });
  ok(passes >= 4, `nur ${passes} Gänge`);
  ok(feats.includes("kingdoms/unhorse"), "keiner fiel aus dem Sattel");
  ok(rounds === 3 && t.won, `nach ${rounds} Runden ausgeschieden`);
  equal(total(me) - before, PRIZE - FEE, "Preisgeld");
  equal(playerEntry(me).t, 1, "Turniersieg in der Rangliste");
  ok(["kingdoms/joust", "kingdoms/tourney"].every(id => feats.includes(id)), `Fortschritte ${feats}`);
  equal(Object.keys(store.data.running).length, 0, "Turnier zu Ende");
  equal(dimension.getEntities({ type: "kingdomsatwar:tourney_knight" }).length, 0, "der letzte Ritter ist fort");
  ok(alive(me), "die stumpfen Lanzen haben mich umgebracht");
  horse.remove();
}, { seconds: 330 });

probe("Ritter: Stechpuppe und Reiterhieb", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 13.5 } }), bag = me.getComponent("minecraft:inventory").container;
  // aufstellen
  bag.setItem(0, new ItemStack("kingdomsatwar:quintain"));
  me.selectedSlotIndex = 0;
  me.setRotation({ x: 0, y: 0 });
  await act("useOnBlock", 0, { x: at.x, y: at.y - 1, z: at.z - 10 }, "Up");
  await wait(3);
  let puppet = dimension.getEntities({ type: "kingdomsatwar:quintain" })[0];
  ok(!!puppet && !bag.getItem(0), "die Stechpuppe steht nicht");
  puppet ??= plant(dimension, { x: at.x + 0.5, y: at.y, z: at.z - 9.5 }, 180);
  // zu Fuß zugeschlagen: der Sandsack kommt herum
  bag.setItem(0, new ItemStack("minecraft:iron_sword"));
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 11.4 });
  await wait(12);
  const life = health(me).currentValue, seen = [];
  const a = world.afterEvents.entityHitEntity.subscribe(e => seen.push(["trifft", e.hitEntity?.typeId, e.damagingEntity?.typeId])), b = world.beforeEvents.entityHurt.subscribe(e => seen.push(["Schaden", e.hurtEntity.typeId, e.damage, e.damageSource.cause]));
  await act("lookAtEntity", puppet.id);
  await act("attack", puppet.id);
  await wait(20);
  world.afterEvents.entityHitEntity.unsubscribe(a);
  world.beforeEvents.entityHurt.unsubscribe(b);
  say("Hieb gegen die Puppe", seen, { ich: me.location, Puppe: puppet.location });
  equal(puppet.getProperty("kingdomsatwar:strikes"), 1, "ein Stoß gezählt");
  ok(health(me).currentValue < life, "der Sandsack trifft nicht");
  // im Galopp mit eingelegter Lanze
  const horse = saddleUp(dimension, { x: at.x + 0.5, y: at.y, z: at.z - 14 }, { yaw: 0, armor: 2 });
  horse.triggerEvent("kaw:free");
  puppet.teleport({ x: at.x - 1.2, y: at.y, z: at.z + 4.5 }, { rotation: { x: 0, y: 180 } });
  bag.setItem(0, new ItemStack("kingdomsatwar:knight_lance"));
  horse.getComponent("minecraft:rideable").addRider(me);
  await wait(3);
  await act("use", 0);
  await wait(12);
  say("eingelegt", { seit: couched(me) });
  ok(couched(me) >= 11, `Lanze nicht eingelegt: ${couched(me)}`);
  let hits = 0;
  for (let i = 0; i < 60 && horse.location.z < at.z + 9; i++) {
    const v = horse.getVelocity();
    horse.applyImpulse({ x: at.x + 0.5 - horse.location.x - v.x, y: 0, z: Math.min(0.6, 0.1 + i * 0.05) - v.z });
    quick(me, "lookAt", { x: puppet.location.x, y: puppet.location.y + 1.9, z: puppet.location.z });
    await wait(1);
    hits = puppet.getProperty("kingdomsatwar:strikes");
  }
  say("Lanzenstoß", { Stöße: hits, Schwung: puppet.getProperty("kingdomsatwar:impulse"), Fortschritte: feats.filter(id => id.includes("thrust")) });
  ok(hits >= 2, "die eingelegte Lanze trifft die Stechpuppe nicht");
  ok(Math.abs(puppet.getProperty("kingdomsatwar:impulse")) > 23, `der Stoß im Galopp zählt als zu langsam: ${puppet.getProperty("kingdomsatwar:impulse")}`);
  await act("stopUse");
  // Reiterhieb: ein Schwert aus dem Galopp trifft härter
  bag.setItem(0, new ItemStack("minecraft:iron_sword"));
  const foe = dimension.spawnEntity("minecraft:iron_golem", { x: at.x + 2.2, y: at.y, z: at.z + 6.5 });
  for (const e of [me, horse]) e.addEffect("resistance", 4000, { amplifier: 255, showParticles: false });
  foe.addEffect("slowness", 4000, { amplifier: 9 });
  await wait(12);
  const swing = async fast => {
    horse.teleport({ x: at.x + 0.5, y: at.y, z: fast ? at.z - 12 : at.z + 5.5 }, { rotation: { x: 0, y: 0 } });
    await wait(14);
    const was = health(foe).currentValue;
    for (let i = 0; fast && horse.location.z < at.z + 4.6 && i < 50; i++) {
      const v = horse.getVelocity();
      horse.applyImpulse({ x: at.x + 0.5 - horse.location.x - v.x, y: 0, z: Math.min(0.65, 0.1 + i * 0.05) - v.z });
      await wait(1);
    }
    if (fast) foe.teleport({ x: horse.location.x + 1.8, y: at.y, z: horse.location.z + 2.6 });
    say("Hieb", fast ? "im Galopp" : "stehend", { Tempo: speedOf(me), weit: Math.hypot(foe.location.x - me.location.x, foe.location.z - me.location.z) });
    quick(me, "lookAtEntity", foe.id);
    quick(me, "attack", foe.id);
    await wait(3);
    return was - health(foe).currentValue;
  };
  const still = await swing(false), ridden = await swing(true);
  say("Hieb", { stehend: still, geritten: ridden });
  ok(still > 0 && ridden > still * 1.2, `Reiterhieb: ${ridden} statt mehr als ${still}`);
  foe.remove();
  // im Wasserkessel geht die Farbe wieder heraus, Name und Abnutzung bleiben
  const pot = { x: at.x + 5, y: at.y, z: at.z - 12 }, dyed = new ItemStack("kingdomsatwar:knight_lance_red");
  dyed.nameTag = "Sturmbrecher";
  dyed.getComponent("minecraft:durability").damage = 100;
  horse.getComponent("minecraft:rideable").ejectRiders();
  me.teleport({ x: pot.x + 0.5, y: at.y, z: pot.z - 1.5 }, { facingLocation: { x: pot.x + 0.5, y: at.y + 0.5, z: pot.z + 0.5 } });
  dimension.setBlockPermutation(pot, BlockPermutation.resolve("minecraft:cauldron", { cauldron_liquid: "water", fill_level: 6 }));
  for (const item of [dyed, new ItemStack("kingdomsatwar:steel_barding_blue")]) {
    bag.setItem(0, item);
    await wait(4);
    await act("useOnBlock", 0, pot, "North");
    await wait(4);
    if (item === dyed && bag.getItem(0)?.typeId === item.typeId) {          // (die Lanze legt man ein: dabei schaut man auf den Kessel)
      await act("lookAt", { x: pot.x + 0.5, y: at.y + 0.6, z: pot.z + 0.5 });
      await act("use", 0);
      await wait(4);
      await act("stopUse");
    }
    const clean = bag.getItem(0);
    equal([clean?.typeId, clean?.nameTag ?? "", clean?.getComponent("minecraft:durability")?.damage ?? 0], item === dyed ? ["kingdomsatwar:knight_lance", "Sturmbrecher", 100] : ["kingdomsatwar:steel_barding", "", 0], "ausgewaschen");
  }
  equal(dimension.getBlock(pot).permutation.getState("fill_level"), 2, "Wasser verbraucht");
  // schleichend umgeworfen
  horse.getComponent("minecraft:rideable").ejectRiders();
  await wait(3);
  horse.remove();
  me.teleport({ x: puppet.location.x, y: at.y, z: puppet.location.z - 2 });
  await wait(12);
  await act("sneak", true);
  await act("attack", puppet.id);
  await wait(4);
  ok(!puppet.isValid && dimension.getEntities({ type: "minecraft:item" }).some(e => e.getComponent("minecraft:item").itemStack.typeId === "kingdomsatwar:quintain"), "schleichend umgeworfen liegt sie nicht da");
  await act("sneak", false);
}, { seconds: 100 });
