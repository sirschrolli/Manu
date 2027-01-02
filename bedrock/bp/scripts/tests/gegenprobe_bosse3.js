// Gegenprobe der Hüter: was neben ihren Künsten versprochen ist. Kunos Rappe flieht gesattelt und lässt sich zureiten, an der Böe des Gladiators und am Schildwall
// des Raubritters prallen Pfeile ab, wer verschwindet, bleibt verschwunden, und Gift wirkt auf jeden außer der Schlange.
import { BlockPermutation } from "@minecraft/server";
import { flat } from "../core/vec.js";
import { definitionOf } from "../boss/core/index.js";
import { stage } from "./lib/boss.js";
import { field } from "./lib/welten.js";
import { probe } from "./lib/probe.js";

/** Der Spieler schießt einen Pfeil auf ihn; zurück kommt, was daraus wurde. */
function shoot(boss, me, speed = 2.4) {
  const from = { x: me.location.x, y: me.location.y + 1.6, z: me.location.z }, to = boss.center, d = { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z }, l = Math.hypot(d.x, d.y, d.z);
  const at = { x: from.x + d.x / l * 0.9, y: from.y + d.y / l * 0.9, z: from.z + d.z / l * 0.9 }, arrow = boss.dimension.spawnEntity("minecraft:arrow", at), flight = arrow.getComponent("minecraft:projectile");
  flight.owner = me;
  flight.shoot({ x: d.x / l * speed, y: d.y / l * speed + 0.02, z: d.z / l * speed }, { uncertainty: 0 });
  return arrow;
}
const look = arrow => {
  if (!arrow.isValid) return "fort";
  const v = arrow.getVelocity(), l = arrow.location;
  return `bei ${l.x.toFixed(1)} ${l.y.toFixed(1)} ${l.z.toFixed(1)}, Tempo ${v.x.toFixed(2)} ${v.y.toFixed(2)} ${v.z.toFixed(2)}`;
};
const arrows = (boss, r = 12) => boss.dimension.getEntities({ type: "minecraft:arrow", location: boss.center, maxDistance: r });

probe("gegenprobe_pfeile", async t => {
  const { ok, wait } = t;
  const run = async (id, z, tries) => {
    const { boss, me, body, place, at } = await field(t, `kingdomsatwar:${id}`, { x: 3000, y: 200, z, size: 26, away: 7 });
    for (const [art, from, prepare] of tries) {
      boss.endAttack?.();
      boss.place(at);
      me.teleport({ x: at.x + 7, y: at.y, z: at.z }, { facingLocation: boss.center });
      boss.turnTo(me.location, 360);
      body.heal();
      await wait(3);
      const before = boss.health.currentValue;
      if (art) {
        prepare?.(boss);
        boss.force(art, me);
        for (let i = 0; i < 40 && !(boss.attack?.name === art && boss.t >= from); i++) await wait(1);
      }
      const arrow = shoot(boss, me), seen = [];
      for (let i = 0; i < 8; i++) {
        await wait(1);
        seen.push(look(arrow));
      }
      const lost = before - boss.health.currentValue, now = arrows(boss).map(look);
      console.warn(`[KAW] ${id} ${art ?? "ruhig"}: ${lost.toFixed(1)} Leben, Pfeil ${seen.slice(2, 7).join(" | ")}; liegen ${now.join(" | ")}`);
      if (art) ok(lost < 0.01 && now.length > 0, `${id} ${art}: Der Pfeil trifft (${lost.toFixed(1)}) oder prallt nicht ab`);
      else ok(lost > 0.01, `${id}: Der Pfeil trifft ihn sonst auch nicht`);
      for (const e of arrows(boss, 30)) e.remove();
      await wait(6);
    }
    place.clean();
  };
  await Promise.all([
    run("ventor", 0, [[undefined, 0], ["gust", 8], ["cyclone", 14, boss => (boss.phase = 2)]]),
    run("robber_knight", 300, [[undefined, 0], ["wall", 12, boss => (boss.phase = 2, boss.data.foot = true)]]),
  ]);
}, { seconds: 60 });

probe("gegenprobe_rappe", async t => {
  const { ok, wait, dimension } = t, { boss, me, body, place, at } = await field(t, "kingdomsatwar:robber_knight", { x: 3000, y: 200, z: 600, size: 34, away: 6 });
  body.heal();
  boss.health.setCurrentValue(boss.health.effectiveMax * 0.45);
  const find = () => dimension.getEntities({ type: "kingdomsatwar:warhorse", location: at, maxDistance: 50 })[0];
  for (let i = 0; i < 60 && !find(); i++) await wait(2);
  const horse = find();
  if (ok(horse, "kein Rappe flieht")) {
    await wait(4);
    const from = { ...horse.location };
    ok(horse.hasComponent("minecraft:is_saddled") && !horse.hasComponent("minecraft:is_tamed"), "Rappe: nicht gesattelt oder schon zahm");
    await wait(30);
    ok(flat(horse.location, from) > 6, `Rappe: flieht nur ${flat(horse.location, from).toFixed(1)} weit`);
    const wild = horse.getComponent("minecraft:tamemount");
    if (ok(wild, "Rappe: lässt sich nicht zureiten")) {
      wild.tameToPlayer(true, me);
      await wait(6);
      ok(horse.hasComponent("minecraft:is_tamed") && horse.hasComponent("minecraft:is_saddled"), "Rappe: zugeritten, aber nicht zahm oder ohne Sattel");
    }
    horse.kill();
    await wait(30);
    ok(dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 50 }).some(e => e.getComponent("minecraft:item")?.itemStack.typeId === "minecraft:saddle"), "Rappe: Der Sattel bleibt nicht liegen");
  }
  place.clean();
}, { seconds: 40 });

probe("gegenprobe_verschwinden", async t => {
  const { ok, wait } = t, hidden = boss => !!boss.entity.getEffect("invisibility");
  const run = async (id, z, size, body) => {
    const f = await field(t, `kingdomsatwar:${id}`, { x: 3300, y: 200, z, size, away: 9 });
    await body(f);
    f.place.clean();
  };
  await Promise.all([
    // Quetzara: nach der Häutung sieben Sekunden getarnt (oder bis sie zubeißt)
    run("quetzara", 0, 26, async ({ boss, me, body, at }) => {
      boss.health.setCurrentValue(boss.health.effectiveMax * 0.45);
      for (let i = 0; i < 80 && !boss.data.camo; i++) await wait(1);
      let shown = 0, seen = 0;
      for (let i = 0; i < 110 && boss.data.camo; i++) {
        me.teleport({ x: at.x + 20, y: at.y + 9, z: at.z });
        body.heal();
        await wait(1);
        if (!boss.data.camo) break;
        seen++;
        if (!hidden(boss)) shown++;
      }
      ok(seen > 40 && shown < 3, `Quetzara: von ${seen} Ticks Tarnung ist ihr Kopf ${shown} zu sehen`);
      boss.entity.addEffect("poison", 200, { amplifier: 1 });
      await wait(24);
      ok(!boss.entity.getEffect("poison"), "Quetzara: Gift wirkt auf sie");
    }),
    run("sordin", 300, 26, async ({ boss, me }) => {
      boss.force("silence", me);
      let shown = 0, seen = 0;
      for (let i = 0; i < 70; i++) {
        await wait(1);
        if (boss.attack?.name !== "silence" || boss.t < 14 || boss.t > 42) continue;
        seen++;
        if (!hidden(boss)) shown++;
      }
      ok(seen > 20 && !shown, `Sordin: von ${seen} Ticks Stille ist er ${shown} zu sehen`);
      ok(!hidden(boss), "Sordin: bleibt verschwunden");
    }),
    // der Steinhüter leidet unter Gift und Langsamkeit wie in Java; schweben lässt ihn nichts
    run("stone_keeper", 600, 26, async ({ boss, body }) => {
      body.heal();
      const before = boss.health.currentValue;
      for (const [effect, ticks] of [["poison", 160], ["slowness", 160], ["levitation", 160], ["invisibility", 160]]) boss.entity.addEffect(effect, ticks, { amplifier: 1 });
      await wait(64);
      const left = boss.entity.getEffects().map(e => e.typeId.replace("minecraft:", ""));
      ok(left.includes("poison") && left.includes("slowness") && !left.includes("levitation") && !left.includes("invisibility"), `Steinhüter: an ihm haftet ${left.join(", ")}`);
      ok(boss.health.currentValue < before, "Steinhüter: Gift schadet ihm nicht");
    }),
  ]);
}, { seconds: 60 });

/** Was der Bannpfeil jedes Hüters außer Schaden und Flugbann bringt (SkyBoltEntity in Java): Wirkungen mit Stufe, und ob er den Getroffenen zu ihm reißt. */
const BOLTS = {
  stone_keeper: ["slowness 2, mining_fatigue 1", false], sea_witch: ["slowness 1", false], soul_shepherd: ["wither 0", false], star_weaver: ["", true], hour_warden: ["slowness 3, mining_fatigue 1", true],
  robber_knight: ["slowness 1, mining_fatigue 0", true], ignara: ["", true], phasmor: ["slowness 2", true], sordin: ["nausea 0", true], ventor: ["nausea 0, slowness 0", true], quetzara: ["poison 1, slowness 1", true],
};
probe("gegenprobe_bannpfeil", async t => {
  const { ok, wait } = t, { me } = await t.player({ at: { x: 3000.5, y: 220, z: 900.5 } });
  t.dimension.runCommand("setblock 3000 219 900 stone");
  for (const [name, [effects, pulls]] of Object.entries(BOLTS)) {
    for (const { typeId } of me.getEffects()) me.removeEffect(typeId);
    let pulled = false;
    definitionOf(`kingdomsatwar:${name}`).sky.rider(me, { center: { x: 3020, y: 200, z: 900 }, fling: () => (pulled = true), dimension: t.dimension });
    const left = me.getEffects().map(e => `${e.typeId.replace("minecraft:", "")} ${e.amplifier}`), want = effects ? effects.split(", ") : [];
    ok(want.every(e => left.includes(e)) && pulled === pulls, `${name}: ${left.join(", ") || "nichts"}${pulled ? " und ein Ruck" : ""} statt ${effects || "nichts"}${pulls ? " und ein Ruck" : ""}`);
    me.extinguishFire(false);
    await wait(2);
  }
  for (const { typeId } of me.getEffects()) me.removeEffect(typeId);
  t.dimension.runCommand("setblock 3000 219 900 air");
}, { seconds: 20 });

// Was über den Block hinausragt: Das Tuch steht genau einmal auf dem Rabenbanner, zerrissen nach Kunos Fall, und geht mit dem Block – auch wenn ihn niemand abbaut
probe("gegenprobe_zierrat", async t => {
  const { ok, wait, dimension } = t, at = { x: 3000, y: 220, z: 960 }, flags = () => dimension.getEntities({ type: "kingdomsatwar:raven_flag", location: at, maxDistance: 6 });
  const place = await stage(dimension, { ...at, size: 14 });
  await t.player({ at: { x: 3006.5, y: 220, z: 960.5 } });
  const put = (name, states) => dimension.setBlockPermutation(at, BlockPermutation.resolve(`kingdomsatwar:${name}`, states));
  const state = () => flags().map(e => `${e.getProperty("kingdomsatwar:stage")} ${Math.round(e.getRotation().y)}`).join(", ");
  put("raven_banner", { "kaw:phase": "fallen", "minecraft:cardinal_direction": "west" });
  await wait(50);
  ok(state() === "1 90", `Banner des Gefallenen: Tuch ${state() || "fehlt"} statt „1 90“`);
  put("raven_banner", { "kaw:phase": "guarded", "minecraft:cardinal_direction": "west" });
  await wait(25);
  ok(state() === "0 90", `Banner des Wachenden: Tuch ${state() || "fehlt"} statt „0 90“`);
  dimension.runCommand("setblock 3000 220 960 air");
  await wait(8);
  ok(!state(), `Banner fort: Tuch steht noch (${state()})`);
  const trophies = ["world_eater", "crypt_king", "rune_warden", "troll_father", "ghost_captain", "sand_pharaoh", "spider_queen", "mycelium_mother", "clockmaker"];
  for (const name of trophies) for (const way of ["north", "south", "west", "east"]) put(`${name}_trophy`, { "minecraft:cardinal_direction": way });
  await wait(2);
  ok(dimension.getBlock(at)?.typeId === "kingdomsatwar:clockmaker_trophy", "Die Trophäen stehen nicht");
  put("raven_banner", { "kaw:phase": "fallen" });
  await wait(25);
  ok(flags().length === 1, `Banner neu gesetzt: ${flags().length} Tücher`);
  dimension.getBlock(at).setType("minecraft:air");
  await wait(8);
  place.clean();
  ok(!flags().length, "beim Aufräumen bleibt ein Tuch stehen");
}, { seconds: 40 });
