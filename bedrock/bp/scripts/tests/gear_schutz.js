import { world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { burns, life, round, stage } from "./lib/fight.js";
import { heard, listening } from "./lib/hear.js";
import { stat } from "../core/stats.js";
import { worn } from "../gear/armor.js";
import { markCount } from "../gear/reveal.js";
const say = (...parts) => console.warn(`[KAW] MESSUNG ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
probe("gear_schutz", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  world.setTimeOfDay(6000);
  const max = () => me.getComponent("minecraft:health").effectiveMax;
  const wear = async (set, names = ["helmet", "chestplate", "leggings", "boots"]) => {
    const slots = ["Head", "Chest", "Legs", "Feet"];
    slots.forEach((slot, i) => s.put(slot, set && names[i] ? `${set}_${names[i]}` : undefined));
    await wait(16);
  };
  const plain = async () => {
    me.removeEffect("resistance");
    me.getComponent("minecraft:health").setCurrentValue(max());
    await wait(14);
  };
  /** Ein Treffer von `from`, gemessen am Leben. */
  const hurt = async (amount, from, cause = "entityAttack") => {
    const before = life(me);
    me.applyDamage(amount, from ? { cause, damagingEntity: from } : { cause });
    await wait(3);
    return round(before - life(me));
  };
  // ---- Schilde
  for (const name of ["steel_buckler", "dragon_shield", "tower_shield", "mirror_shield"]) {
    const foe = await s.dummy(2.6), side = await s.dummy(-1.5, 2.2);
    await s.hold(name);
    await s.face(foe);
    await plain();
    await act("sneak", true);
    await wait(name === "steel_buckler" ? 2 : 14);
    const front = await hurt(6, foe), effects = foe.getEffects().map(e => e.typeId.slice(10)), z = round(foe.location.z - s.home.z);
    await wait(14);
    const flank = await hurt(4, side);
    say(name, "vorn", front, "Flanke", flank, "Angreifer", effects, "brennt", burns(foe), "steht bei", z, "Abnutzung", s.damageOf(), "Tempo", stat(me, "speed"));
    ok(front === 0, `${name}: deckt nicht (${front})`);
    ok(name === "tower_shield" ? flank === 0 : flank > 0, `${name}: Flanke ${flank}`);
    if (name === "steel_buckler") ok(effects.includes("weakness"), "Rundschild pariert nicht");
    if (name === "dragon_shield") ok(burns(foe) > 20, "Drachenschild brennt nicht");
    await s.reset();
  }
  // Spiegelschild: Jeder Pfeil kommt zurück, dorthin, wohin man schaut. (Er sinkt dabei wie jeder Pfeil: Wer auf die Mitte einer Kuh neun Blöcke weiter schaut, trifft den Boden
  // eine Handbreit vor ihr – darum geht der Blick hier geradeaus)
  const archer = await s.dummy(9);
  await s.hold("mirror_shield");
  await s.face(s.spot(9, 0, 1.6));
  await plain();
  await act("sneak", true);
  await wait(12);
  const mine = life(me), back = [];
  for (let i = 0; i < 5; i++) {
    archer.teleport(s.spot(9));                                             // (jeder Treffer stößt ihn zwei Blöcke weiter)
    const had = life(archer), arrow = dimension.spawnEntity("minecraft:arrow", s.spot(6, 0, 1.4)), flight = arrow.getComponent("minecraft:projectile"), ways = [];
    flight.owner = archer;
    flight.shoot({ x: 0, y: 0, z: -1.6 });
    for (let t = 0; t < 20; t++) {
      await wait(1);
      const seen = dimension.getEntities({ type: "minecraft:arrow", location: me.location, maxDistance: 24 })[0];
      if (seen && t % 2 === 0) ways.push([t, round(seen.location.z - s.home.z), round(seen.location.y - s.home.y), round(seen.getVelocity().z)]);
    }
    back.push(round(had - life(archer)));
    say("Spiegelschild: Schütze verlor", back.at(-1), "er steht bei", round(archer.location.z - s.home.z), "und ist", round(archer.getAABB().extent.y * 2), "hoch, Flug [Tick, z, y, Tempo]", ways);
    for (const lost of dimension.getEntities({ type: "minecraft:arrow", location: me.location, maxDistance: 24 })) lost.remove();
  }
  ok(life(me) >= mine, `Spiegelschild fängt den Pfeil nicht ab (${round(mine - life(me))})`);
  ok(back.every(lost => lost > 0), `Spiegelschild wirft nicht jeden Pfeil zurück: ${back}`);
  await s.reset();

  // ---- Sätze: Werte und Zustände
  const states = () => me.getEffects().map(e => `${e.typeId.slice(10)}${e.amplifier}`).filter(e => e !== "resistance9");
  for (const [set, want, night] of [["fire_dragon_scale", "fire_resistance0"], ["ice_dragon_scale", "speed0"], ["lightning_dragon_scale", "speed1"], ["nature_dragon_scale", "regeneration0"],
    ["earth_dragon_scale", "resistance0"], ["water_dragon_scale", "water_breathing0"], ["werewolf_pelt", "night_vision0", true], ["ember_scale", "fire_resistance0"], ["aquamarine", "water_breathing0"]]) {
    world.setTimeOfDay(night ? 18000 : 6000);
    me.removeEffect("resistance");
    await wear(set);
    ok(states().includes(want), `${set}: ${states()} ohne ${want}`);
    say(set, states(), "Härte", stat(me, "toughness"), "Stand", stat(me, "knockback"), "Tempo", stat(me, "speed"));
    await wear();
    ok(!states().includes(want), `${set}: ${want} bleibt nach dem Ausziehen`);
  }
  world.setTimeOfDay(6000);
  for (const [set, name, want] of [["moonstone", "mana", 80], ["moonstone", "mana_regen", 0.5], ["konterit", "speed", 0.16], ["emberwalker", "protection_fire", 0.8], ["starwalker", "jump", 1], ["aquamarine", "oxygen", 2.5]]) {
    await wear(set);
    ok(Math.abs(stat(me, name) - want) < 0.02, `${set}: ${name} ${stat(me, name)} statt ${want}`);
  }
  // Dämmer: geduckt fast unsichtbar
  s.put("Head", "dusk_hood");
  s.put("Chest", "dusk_cloak");
  s.put("Legs", "dusk_leggings");
  s.put("Feet", "dusk_boots");
  await act("sneak", true);
  await wait(24);
  ok(states().includes("invisibility0") && states().includes("night_vision0") && me.hasTag("kaw_hidden"), `Dämmer: ${states()}`);
  await act("sneak", false);
  await wait(24);
  ok(!states().includes("invisibility0") && !me.hasTag("kaw_hidden"), `Dämmer endet nicht: ${states()}`);

  // Zeitwächter: ein tödlicher Treffer spult zurück
  await wear("timewarden");
  await plain();
  await wait(66);
  const then = { ...me.location };
  me.teleport(s.spot(6));
  await wait(6);
  const killer = await s.dummy(8);
  me.applyDamage(500, { cause: "entityAttack", damagingEntity: killer });
  await wait(8);
  say("Zeitwächter", life(me), "zurück um", round(Math.hypot(me.location.x - then.x, me.location.z - then.z)));
  ok(life(me) >= 8 && Math.hypot(me.location.x - then.x, me.location.z - then.z) < 1, `Zeitwächter: ${life(me)} bei ${JSON.stringify(me.location)}`);
  await s.reset();

  // Leerwandler: irgendwann phast er (sechs Prozent je Teil)
  await wear("voidwalker");
  const brute = await s.dummy(2);
  await plain();
  let phased = 0;
  for (let i = 0; i < 40 && !phased; i++) {
    me.teleport(s.home);
    me.getComponent("minecraft:health").setCurrentValue(max());
    await wait(11);
    me.applyDamage(1, { cause: "entityAttack", damagingEntity: brute });
    await wait(2);
    if (Math.hypot(me.location.x - s.home.x, me.location.z - s.home.z) > 3) phased = i + 1;
  }
  say("Leerwandler phast beim Treffer", phased);
  ok(phased > 0, "Leerwandler phast nie");
  await s.reset();

  // Lauscher: geduckt ein Echo
  await wear("listener");
  await s.dummy(6);
  await s.dummy(9, 2);
  await act("sneak", true);
  await wait(16);
  ok(markCount(me) >= 2, `Lauscher: ${markCount(me)} Zeichen`);
  await s.reset();

  // Zylinder: Verschwindetrick
  s.put("Head", "mystic_top_hat");
  await wait(12);
  await plain();
  me.applyDamage(15, { cause: "magic" });
  await wait(4);
  ok(!!me.getEffect("invisibility") && !!me.getEffect("speed"), `Zylinder: ${states()} bei ${life(me)}`);
  s.put("Head");
  await s.reset();

  // Glutstiefel: Lava erstarrt
  dimension.runCommand(`fill ${at.x - 2} ${at.y - 1} ${at.z + 4} ${at.x + 3} ${at.y - 1} ${at.z + 8} lava`);
  s.put("Feet", "emberwalker_boots");
  await wait(8);
  me.teleport(s.spot(2.6));
  await wait(20);
  const crust = dimension.getBlock({ x: at.x, y: at.y - 1, z: at.z + 4 })?.typeId;
  me.teleport(s.spot(-6));
  ok(crust === "kingdomsatwar:lava_crust", `Lavakruste: ${crust}`);
  await wait(320);
  const after = dimension.getBlock({ x: at.x, y: at.y - 1, z: at.z + 4 })?.typeId;
  ok(after === "minecraft:lava", `Kruste schmilzt: ${after}`);
  dimension.runCommand(`fill ${at.x - 2} ${at.y - 1} ${at.z + 4} ${at.x + 3} ${at.y - 1} ${at.z + 8} stone`);
  s.put("Feet");
  say("angezogen", worn(me));
  await s.reset();
}, { seconds: 240 });

// Jedes Stück klingt beim Anlegen nach dem, woraus es ist (equip_sound der Java-Mod), beim Ablegen nicht
probe("Rüstung: Klang beim Anlegen", listening(async ({ equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  const clang = async (slot, name) => {
    heard.length = 0;
    s.put(slot, name);
    await wait(3);
    return heard.map(({ id }) => id).filter(id => id.startsWith("armor.equip_")).join();
  };
  await wait(10);
  for (const [slot, name, kind] of [["Chest", "steel_chestplate", "iron"], ["Chest", "steel_chestplate"], ["Chest"], ["Feet", "konterit_boots", "diamond"], ["Head", "dusk_hood", "leather"],
    ["Head", "fire_dragon_scale_helmet", "generic"], ["Chest", "star_wings", "elytra"], ["Legs", "minecraft:iron_leggings"]]) {
    equal(await clang(slot, name), kind ? `armor.equip_${kind}` : "", `${slot} ${name ?? "abgelegt"}`);
  }
  await s.reset();
}));
