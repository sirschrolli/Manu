// Stärke und Schwäche wie in Java (core/window.js), Javas Schlagkraft an Bossen (boss/core/swing.js) und das Leben vor einem ungeheuren Treffer (core/damage.js), ganz: Mit /effect strength 255
// fiel jede Gestalt von Schrolli auf einen Schlag, denn Bedrock nimmt je Stufe mal 1,3 (10^30). Jeder Boss mit wirklichen Hieben ohne Stärke, mit Stärke 10 und 256, Schrolli auch im
// Kreativmodus: so viele Schläge wie in Java. (Den kurzen Teil prüft ../staerke.js in jedem Lauf.)
import { ItemStack } from "@minecraft/server";
import { allBosses, summonBoss } from "../../boss/core/index.js";
import { on } from "../../core/bus.js";
import { realmOf } from "../../war/realm/realms.js";
import { muster } from "../../war/realm/warriors.js";
import { stage } from "../lib/boss.js";
import { probe } from "../lib/probe.js";
import { OWN, SWORD, brew, byScript, lanes, lastBlow, lastScale, matrix, rhythm, round, say, schrolliDue, schrolliForms, wield } from "../lib/staerke.js";

const BLADES = [[undefined, 0, 1], ["minecraft:diamond_sword", 0, SWORD], ["minecraft:diamond_sword", 5, SWORD + 6]];

probe("staerke_hiebe_alle", async t => {
  const { ok, player, dimension, wait } = t, place = await stage(dimension, { x: 300, size: 24 }), { at } = place, { me, act } = await player({ at: { x: at.x + 2, y: at.y, z: at.z } });
  await matrix(t, { me, act }, at, ["Survival", "Creative"], BLADES, [0, 1, 2, 10, 256, -1, -2, -10]);
  await byScript(t, { me }, at, [-1, 2, 10, 256]);
  // … auch gegen einen Spieler in Rüstung: Schwert mit Stärke II trifft wie in Java mit 14, davon kommt durch Eisen etwas mehr als ein Drittel
  const { me: foe } = await player({ name: "Gegner", at: { x: at.x + 1, y: at.y, z: at.z + 2 } }), body = foe.getComponent("minecraft:health");
  me.setGameMode("Survival");
  brew(me, 2);
  wield(me, "minecraft:diamond_sword");
  for (const [slot, piece] of [["Head", "helmet"], ["Chest", "chestplate"], ["Legs", "leggings"], ["Feet", "boots"]]) foe.getComponent("minecraft:equippable").setEquipment(slot, new ItemStack(`minecraft:iron_${piece}`));
  await wait(110);
  const before = body.currentValue;
  await act("lookAtEntity", foe.id);
  await act("attack", foe.id);
  await wait(3);
  const lost = round(before - body.currentValue), due = round(14 * (1 - Math.max(3, 15 - 4 * 14 / 8) / 25));
  ok(Math.abs(lost - due) < 0.05, `Spieler in Eisen, Stärke II: ${lost} statt ${due}`);
  // Im Flug (Kreativmodus) ist kein Hieb ein Sprungschlag, auch nicht beim Sinken
  me.setGameMode("Creative");
  brew(me, 0);
  await act("fly", true);
  me.teleport({ x: at.x + 2, y: at.y + 4, z: at.z });
  const golem = dimension.spawnEntity("minecraft:iron_golem", { x: at.x, y: at.y + 2, z: at.z });
  await wait(6);
  await act("lookAtEntity", golem.id);
  await act("attack", golem.id);
  await wait(3);
  say("im Flug", lastBlow(golem.id)?.amount, "fliegt", me.isFlying);
  ok(Math.abs((lastBlow(golem.id)?.amount ?? 0) - SWORD) < 0.02, `Hieb im Flug: ${lastBlow(golem.id)?.amount} statt ${SWORD}`);
  await act("fly", false);
  place.clean();
}, { seconds: 240 });

probe("staerke_bosse", async t => t.equal(await lanes(t, "Survival", 1000), [], "alle Bosse im Überleben"), { seconds: 900 });

probe("staerke_takt", async t => {
  const place = await stage(t.dimension, { x: 700, size: 24 }), { at } = place, { me, act } = await t.player({ at: { x: at.x + 3, y: at.y, z: at.z } });
  me.addEffect("health_boost", 24000, { amplifier: 199, showParticles: false });
  await rhythm(t, { me, act }, at, [["minecraft:diamond_sword", 7, 8, 12.5], ["minecraft:diamond_axe", 9, 7, 20], ["kingdomsatwar:creator_scepter", 22, 23, 12.5]], [10, 12, 15, 25]);
  // … auch am Wilden Jäger und am Herrscher eines Reichs, die nicht über das Bossgerüst laufen – aber nicht an gewöhnlichen Gegnern
  wield(me, "minecraft:diamond_sword");
  const shares = {};
  for (const [name, spawn, due] of [
    ["Jäger", () => t.dimension.spawnEntity(`${OWN}wild_huntsman`, { x: at.x, y: at.y, z: at.z }), 7 / 8],
    ["Herrscher", () => muster(t.dimension, "lord", realmOf("eisenmark"), { x: at.x, y: at.y, z: at.z })?.entity, 7 / 8],
    ["Eisengolem", () => t.dimension.spawnEntity("minecraft:iron_golem", at), 1],
  ]) {
    const foe = spawn();
    if (!t.ok(foe?.isValid, `${name} erscheint nicht`)) continue;
    foe.addEffect("slowness", 2000, { amplifier: 200, showParticles: false });
    await t.wait(20);
    for (let i = 0; i < 5 && !(name in shares) && foe.isValid; i++) {
      brew(me, 0);
      me.getComponent("minecraft:health").resetToMaxValue();
      me.teleport({ x: foe.location.x + 1.8, y: foe.location.y, z: foe.location.z }, { facingLocation: foe.getHeadLocation() });
      await act("lookAtEntity", foe.id);
      await act("attack", foe.id);
      await t.wait(14);
      const scale = lastScale(foe.id);
      if (scale) shares[name] = round(scale.after / scale.before, 3);
    }
    say(`${name}: ${shares[name]}, ich ${me.getComponent("minecraft:health").currentValue}, er ${foe.isValid && foe.getComponent("minecraft:health").currentValue}`, lastBlow(foe.id));
    t.equal(shares[name], round(due, 3), `${name}: Anteil eines vollen Hiebs`);
    if (foe.isValid) foe.remove();
  }
  place.clean();
}, { seconds: 120 });

const fallen = [];
on("boss_defeated", ({ id }) => fallen.push(id));
probe("staerke_schrolli", async t => {
  const due = schrolliDue();
  await Promise.all([["Survival", 256, 3200], ["Creative", 256, 3500]].map(async ([mode, level, x]) => {
    const forms = await schrolliForms(t, mode, level, x);
    say(`Schrolli, ${mode}, Stärke ${level}: Schläge je Gestalt`, forms, `(Java ${due})`);
    // (auf einen Schlag genau, denn einer kann an der Parade abprallen. Wer im Kreativmodus zuschlägt, ist wie in Java kein Gegner: Er erholt sich dabei, hält also noch länger aus,
    // und geht nach einer Minute ohne Gegner)
    if (mode === "Survival") t.ok(forms.length === 3 && forms.every(n => Math.abs(n - due) <= 1), `Schrolli, ${mode}, Stärke ${level}: ${forms} Schläge je Gestalt statt ${due}`);
    else t.ok(forms[0] >= due - 1 && forms.length > 1, `Schrolli, ${mode}, Stärke ${level}: ${forms} Schläge je Gestalt, mindestens ${due}`);
  }));
  // /kill fällt ihn wie in Java sofort und ganz, ohne Verwandlung
  const place = await stage(t.dimension, { x: 3800, size: 24 }), { at } = place;
  await t.player({ name: "Zeuge", at: { x: at.x + 4, y: at.y, z: at.z } });
  for (const name of ["schrolli", "anni_troll", "fire_mage", "nature_dragon_boss"]) {
    const boss = summonBoss(OWN + name, t.dimension, at, { home: at, awaken: true });
    for (let i = 0; i < 200 && !boss.fighting; i++) await t.wait(5);
    fallen.length = 0;
    boss.entity.runCommand("kill @s");
    let ticks = 0;
    for (; ticks < 600 && (boss.valid || allBosses().includes(boss)); ticks += 5) await t.wait(5);
    say(`/kill ${name}: fort nach ${ticks} Ticks, Zustand ${boss.state}, Sieg gemeldet ${fallen.length}`);
    t.ok(!boss.valid && !allBosses().includes(boss), `/kill ${name}: steht noch (${boss.state})`);
    if (boss.valid) boss.leave();
  }
  place.clean();
}, { seconds: 600 });
