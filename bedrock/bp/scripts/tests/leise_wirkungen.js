// Wirkungen, die nicht von uns kommen (Befehl, Trank), werden beim Spieler gegen dieselben ohne Kringel getauscht (core/quiet.js): Stufe und Dauer bleiben, und es dreht sich nicht im Kreis.
import { world } from "@minecraft/server";
import { probe } from "./lib/probe.js";

probe("Leise Wirkungen", async ({ ok, equal, player, dimension, wait }) => {
  const { me } = await player({ name: "Leise" }), seen = [];
  const count = world.afterEvents.effectAdd.subscribe(({ entity, effect }) => entity?.id === me.id && seen.push(effect.typeId.replace("minecraft:", "")));
  try {
    me.runCommand("effect @s strength 100 2");
    me.runCommand("effect @s fire_resistance 60 0");
    await wait(4);
    const strong = me.getEffect("strength"), cool = me.getEffect("fire_resistance");
    equal([strong?.amplifier, cool?.amplifier], [2, 0], "Stufen");
    ok(Math.abs((strong?.duration ?? 0) - 2000) < 12 && Math.abs((cool?.duration ?? 0) - 1200) < 12, `Dauer: ${strong?.duration}, ${cool?.duration}`);
    ok(seen.filter(id => id === "strength").length <= 2, `dreht sich im Kreis: ${seen}`);
    // ohne Ende
    me.runCommand("effect @s speed infinite 1");
    await wait(4);
    ok((me.getEffect("speed")?.duration ?? 0) > 1e6 || me.getEffect("speed")?.duration === -1, `ohne Ende: ${me.getEffect("speed")?.duration}`);
    // unsere eigenen bleiben, wie sie gegeben wurden, und eine stärkere löst eine schwächere ab
    me.addEffect("haste", 300, { amplifier: 1 });
    me.runCommand("effect @s haste 30 3");
    await wait(4);
    equal(me.getEffect("haste")?.amplifier, 3, "die stärkere gilt");
    // goldene Herzen gibt es genau einmal
    me.runCommand("effect @s absorption 60 1");
    await wait(4);
    equal(me.getEffect("absorption")?.amplifier, 1, "Absorption bleibt");
    // Extraherzen rührt niemand an
    me.runCommand("effect @s health_boost 60 1");
    await wait(4);
    const health = me.getComponent("minecraft:health");
    health.setCurrentValue(health.effectiveMax);
    await wait(10);
    ok(health.currentValue > 20, `Extraherzen: ${health.currentValue}`);
    // Weg ist weg
    me.runCommand("effect @s clear");
    await wait(4);
    equal(["strength", "speed", "haste", "fire_resistance"].filter(id => me.getEffect(id)), [], "abgelegt bleibt abgelegt");
    // ein Monster behält seine Teilchen und seine Wirkung
    const cow = dimension.spawnEntity("minecraft:cow", me.location);
    cow.runCommand("effect @s slowness 30 1");
    await wait(4);
    equal(cow.getEffect("slowness")?.amplifier, 1, "Tiere bleiben unberührt");
    cow.remove();
  } finally {
    world.afterEvents.effectAdd.unsubscribe(count);
  }
}, { seconds: 40 });
