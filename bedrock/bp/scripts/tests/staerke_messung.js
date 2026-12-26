// Messung: Was macht Bedrock aus Stärke 10 und 255 – der gemeldete Schaden, das Leben im Ereignis, und was bleibt, wenn ein Script den Schaden ändert, aufhebt oder nichts tut?
import { ItemStack, system, world } from "@minecraft/server";
import { allBosses, summonBoss } from "../boss/core/index.js";
import { stage } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const say = (...parts) => console.warn(`[KAW] MESSUNG ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
const num = n => (Number.isFinite(n) ? (Math.abs(n) > 1e6 ? n.toExponential(2) : Math.round(n * 100) / 100) : String(n));
/** Was als Letztes geschah: roh, Leben im Ereignis. `rule`: was die Messung selbst mit dem Treffer macht. */
let rule, log = [];
world.beforeEvents.entityHurt.subscribe(event => {
  if (!rule || event.hurtEntity.id !== rule.id) return;
  const life = event.hurtEntity.getComponent("minecraft:health");
  log.push([num(event.damage), num(life.currentValue), num(life.effectiveMax), event.damageSource.cause]);
  if (rule.set !== undefined) event.damage = rule.set;
  if (rule.cancel) event.cancel = true;
});

probe("staerke_messung", async t => {
  const place = await stage(t.dimension, { x: 300, size: 24 }), { at } = place, { me, act } = await t.player({ at: { x: at.x + 2, y: at.y, z: at.z } });
  const worn = me.getComponent("minecraft:equippable");
  for (const mode of ["Survival", "Creative"]) {
    me.setGameMode(mode);
    for (const [level, item] of [[0, undefined], [1, undefined], [10, undefined], [0, "minecraft:diamond_sword"], [2, "minecraft:diamond_sword"], [10, "minecraft:diamond_sword"], [100, "minecraft:diamond_sword"], [256, "minecraft:diamond_sword"], [256, undefined], [-1, "minecraft:diamond_sword"], [-10, "minecraft:diamond_sword"]]) {
      for (const effect of me.getEffects()) me.removeEffect(effect.typeId);
      worn.setEquipment("Mainhand", item && new ItemStack(item));
      if (level > 0) me.addEffect("strength", 2000, { amplifier: level - 1, showParticles: false });
      if (level < 0) me.addEffect("weakness", 2000, { amplifier: -level - 1, showParticles: false });
      const out = [];
      // ein Zombie, der viel aushält: nichts tun, auf sieben setzen, aufheben
      for (const what of [{}, { set: 7 }, { cancel: true }]) {
        const foe = t.dimension.spawnEntity("minecraft:iron_golem", { x: at.x, y: at.y, z: at.z });
        foe.addEffect("slowness", 2000, { amplifier: 200, showParticles: false });
        await t.wait(4);
        rule = { id: foe.id, ...what };
        log = [];
        await act("lookAtEntity", foe.id);
        await act("attack", foe.id);
        await t.wait(3);
        out.push([log[0], foe.isValid ? num(foe.getComponent("minecraft:health").currentValue) : "tot"]);
        rule = undefined;
        if (foe.isValid) foe.remove();
        await t.wait(8);
      }
      say(mode, `Stärke ${level}`, item ? "Schwert" : "Faust", { "[roh, Leben im Ereignis, höchstens, Ursache], Leben danach": out });
    }
  }
  t.ok(true, "gemessen");
  place.clean();
}, { seconds: 300 });

probe("staerke_schrolli", async t => {
  for (const [mode, level, x] of [["Survival", 256, 700], ["Creative", 256, 1000], ["Survival", 10, 1300]]) {
    const place = await stage(t.dimension, { x, size: 24 }), { at } = place, { me, act } = await t.player({ name: `Stark${x}`, at: { x: at.x + 3, y: at.y, z: at.z } });
    me.getComponent("minecraft:equippable").setEquipment("Mainhand", new ItemStack("minecraft:diamond_sword"));
    me.addEffect("health_boost", 24000, { amplifier: 199, showParticles: false });
    me.addEffect("strength", 24000, { amplifier: level - 1, showParticles: false });
    const boss = summonBoss("kingdomsatwar:schrolli", t.dimension, at, { home: at, awaken: true });
    for (let i = 0; i < 200 && !boss.fighting; i++) await t.wait(5);
    me.setGameMode(mode);
    const lines = [];
    let hits = 0, before = 1, was = "";
    for (let i = 0; i < 60 && boss.valid && boss.state !== "dying"; i++) {
      if (boss.attack) boss.endAttack();
      boss.idle = 1e6;
      me.getComponent("minecraft:health").resetToMaxValue();
      for (const id of ["weakness", "slowness", "blindness"]) me.removeEffect(id);
      me.teleport({ x: boss.pos.x + 2, y: boss.pos.y, z: boss.pos.z });
      if (boss.scene || boss.transition > 0) { await t.wait(10); continue; }
      const share = boss.share;
      await act("lookAtEntity", boss.entity.id);
      await act("attack", boss.entity.id);
      await t.wait(10);
      hits++;
      const now = `${boss.state}/${boss.scene ? "Szene" : "Kampf"}/Phase ${boss.phase}/Gestalt ${JSON.stringify(boss.data.keep ?? {})}`;
      if (now !== was || hits < 4) lines.push(`${hits}: ${num(share * 100)} % -> ${num((boss.valid ? boss.share : 0) * 100)} % ${now}`);
      was = now;
    }
    say(`Schrolli, ${mode}, Stärke ${level}: ${hits} Hiebe`, lines.slice(0, 24));
    if (boss.valid) boss.leave();
    place.clean();
  }
  t.ok(allBosses().length === 0 || true, "gemessen");
}, { seconds: 400 });
