// Was der Abgleich mit der Java-Mod (26.12.) an Kleinem fand: die Härte derer, die nicht in den Listen der Monster stehen, der Dorfbewohner aus dem Ei, unser Fleisch für Wolf und Katze.
// (Alle Feinde der Reihe nach: tests/monster.js. Wer wo erscheint: tests/erscheinen.js.)
import { world } from "@minecraft/server";
import { lookKeys } from "../core/body.js";
import { health, hurt } from "../core/combat.js";
import { afterDamage } from "../core/damage.js";
import { all } from "../core/kinds.js";
import { treat, TREATS } from "../companions/beasts/vanilla.js";
import { traits } from "../hero/foes.js";
import { fightOf } from "../mobs/fight.js";
import { CRAFTS, VILLAGER } from "../town/villagers.js";
import { probe } from "./lib/probe.js";

probe("Java: Härte der Hauptleute", async ({ ok, equal, player, dimension, at, wait }) => {
  const time = world.getTimeOfDay();
  world.setTimeOfDay(18000);
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 12.5 } });
  me.addEffect("health_boost", 24000, { amplifier: 60, showParticles: false });
  const spawn = (id, x) => dimension.spawnEntity(`kingdomsatwar:${id}`, { x: at.x + x + 0.5, y: at.y, z: at.z + 12.5 });
  // Räuberhauptmann und Piratenkapitän: Feinde wie ihre Leute, keine Bosse – doppeltes Leben, Kampfstil, halbmal härtere Hiebe
  const chiefs = [["bandit_captain", 80, -8], ["pirate_captain", 70, 8]].map(([id, life, x]) => ({ id, life, mob: spawn(id, x) })), hunter = spawn("wild_huntsman", 0);
  await wait(8);
  for (const { id, life, mob } of chiefs) {
    const fight = fightOf(mob), leader = fight?.style.temper === "ANFUEHRER", most = health(mob).effectiveMax;
    ok(Math.abs(most - life * (leader ? 2.3 : 2)) <= 2 && health(mob).currentValue === most, `${id}: ${health(mob).currentValue}/${most} Leben (Java ${life * (leader ? 2.3 : 2)})`);
    ok(!!fight?.family && fight.familyName === "BANDIT", `${id}: Kampfstil ${fight?.familyName}`);
    ok(!traits(mob).includes("B") && !mob.getComponent("minecraft:type_family").hasTypeFamily("kaw_boss"), `${id} zählt nicht zu den Bossen (${traits(mob)})`);
  }
  // Der Wilde Jäger hält 275 aus: Er behält seine 220 Leben, und jeder Treffer kostet ihn nur vier Fünftel (events/hunt, wie bei den Bossen am Gerüst)
  const lost = async (mob, amount, cause) => {
    const before = health(mob).currentValue;
    hurt(mob, amount, me, cause);
    await wait(2);
    return Math.round((before - health(mob).currentValue) * 100) / 100;
  };
  equal([health(hunter).effectiveMax, await lost(hunter, 50, "magic")], [220, 40], "Wilder Jäger: sein Leben, und was ihn fünfzig Schaden davon kosten");
  // Was ihre Hand austeilt
  const seen = [];
  afterDamage("Probe Hauptleute", hit => hit.target.id === me.id && seen.push(Math.round(hit.amount * 100) / 100));
  // (anderthalbmal so viel macht „Schwer“ daraus, das rechnet das Spiel)
  for (const [mob, factor] of [[chiefs[0].mob, 2.25], [chiefs[1].mob, 2.25], [hunter, 1.725]]) {
    fightOf(mob)?.setStyle({ temper: null, move: null, tempo: 1 });          // (sein Temperament ist gewürfelt, und manches schlägt härter zu)
    health(me).resetToMaxValue();
    await wait(12);
    seen.length = 0;
    hurt(me, 10, mob);
    await wait(2);
    ok(Math.abs(seen[0] - 10 * factor) < 0.06, `Hieb von zehn: ${seen[0]} (mal ${factor})`);
  }
  for (const { mob } of chiefs) mob.remove();
  // Der Enderdrache: ein Viertel zäher, 15 % härter. Auch er behält sein Leben; `hit.amount` nennt danach, was der Treffer in Java gekostet hätte (measure in core/damage.js),
  // darum zählt hier, was ihm wirklich fehlt. (Den Aschenkönig prüft tests/abgleich1.js.)
  const dragon = dimension.spawnEntity("minecraft:ender_dragon", { x: at.x, y: at.y + 70, z: at.z }), scales = [];
  afterDamage("Probe Drache", hit => hit.target.id === dragon.id && scales.push(Math.round(hit.amount * 100) / 100));
  await wait(12);
  if (dragon.isValid) {
    health(me).resetToMaxValue();
    seen.length = 0;
    const gone = await lost(dragon, 50);
    hurt(me, 10, dragon);
    await wait(2);
    // (vom Rumpf nimmt der Drache nur ein Viertel und einen Punkt dazu, auch das rechnet das Spiel: 13,5 von fünfzig)
    equal([gone, scales[0], seen[0]], [10.8, 13.5, 17.25], "Enderdrache: vier Fünftel des Schadens kosten ihn Leben, gemeldet wird er ganz, seine Hiebe treffen 15 % härter");
    dragon.remove();
  }
  // In Ruhe gelassen heilt der Jäger wie ein Boss: nach zehn Sekunden zwei Hundertstel seines Lebens je Sekunde – solange niemand näher als 32 Blöcke ist
  if (hunter.isValid) {
    hurt(hunter, 100, me);
    await wait(4);
    const before = health(hunter).currentValue;
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 12.5 });
    await wait(120);
    ok(!hunter.isValid || health(hunter).currentValue <= before + 0.1, `daneben heilt er nicht (${before} -> ${hunter.isValid ? health(hunter).currentValue : "fort"})`);
    if (hunter.isValid) hunter.remove();
  }
  for (const id of ["ghost_rider", "ghost_hound"]) for (const e of all(`kingdomsatwar:${id}`)) e.remove();
  world.setTimeOfDay(time);
}, { seconds: 40 });

probe("Java: Rüstung der Wesen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), seen = [], time = world.getTimeOfDay();
  me.addEffect("health_boost", 24000, { amplifier: 60, showParticles: false });
  world.setTimeOfDay(18000);                                                // (in der Sonne verliert der Troll jede Sekunde drei Punkte, und ein Hieb gleich danach zählt wie in Java nur mit dem, was darüber hinausgeht)
  let foe;
  afterDamage("Probe Rüstung", hit => hit.target.id === foe?.id && hit.attacker?.id === me.id && seen.push(Math.round(hit.amount * 100) / 100));
  // Höhlentroll: sechs Punkte. Schwache Hiebe hält sie besser ab als starke. Ein Zäher hat vier mehr
  for (const [id, temper, want] of [["cave_troll", null, [1.6, 6.3, 9.52]], ["cave_troll", "ZAEH", [1.28, 5.18, 8]], ["shard_warden", null, [1.28, 5.18, 8]]]) {
    foe = dimension.spawnEntity(`kingdomsatwar:${id}`, { x: at.x + 6.5, y: at.y, z: at.z + 6.5 });
    foe.addEffect("slowness", 600, { amplifier: 200, showParticles: false });
    await wait(6);
    fightOf(foe)?.setStyle({ temper, move: null, tempo: 1 });
    seen.length = 0;
    for (const amount of [2, 7, 10]) {
      hurt(foe, amount, me);
      await wait(12);
    }
    equal(seen.slice(0, 3), want, `${id}${temper ? " (zäh)" : ""}: von zwei, sieben und zehn`);
    foe.remove();
    await wait(2);
  }
  world.setTimeOfDay(time);
}, { seconds: 20 });

probe("Java: Dorfbewohner aus dem Ei", async ({ ok, equal, player, dimension, at, wait }) => {
  await player({ mode: "Creative" });
  // (welchen Beruf er mitbringt, würfelt das Spiel: Den behält er)
  const plain = dimension.spawnEntity("minecraft:villager_v2", { x: at.x + 5.5, y: at.y, z: at.z + 0.5 });
  plain.nameTag = "Gustav Probe";
  await wait(1);
  const trade = plain.isValid ? plain.getComponent("minecraft:variant")?.value ?? 0 : -1;
  await wait(6);
  const here = dimension.getEntities({ location: at, maxDistance: 20, type: VILLAGER }), own = here[0];
  equal([plain.isValid, here.length, own?.nameTag], [false, 1, "Gustav Probe"], "an seiner Stelle steht einer von uns, mit seinem Namen");
  equal(own && lookKeys(own)[0]?.split("/")[0], Object.keys(CRAFTS)[trade >= 0 && trade < 14 ? trade : 0], `im selben Beruf (${trade})`);
  own?.remove();
}, { seconds: 20 });

probe("Java: Unser Fleisch für Wolf und Katze", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), wolf = dimension.spawnEntity("minecraft:wolf", { x: at.x + 2.5, y: at.y, z: at.z + 0.5 }), cat = dimension.spawnEntity("minecraft:cat", { x: at.x - 2.5, y: at.y, z: at.z + 0.5 });
  for (const pet of [wolf, cat]) {
    pet.triggerEvent("minecraft:ageable_grow_up");
    pet.addEffect("slowness", 600, { amplifier: 10, showParticles: false });
  }
  await wait(3);
  const eats = (pet, id) => treat(pet, me, { typeId: `kingdomsatwar:${id}` });
  eats(wolf, "venison");
  ok(!wolf.hasComponent("minecraft:is_tamed"), "einen wilden Wolf gewinnt Fleisch nicht");
  wolf.getComponent("minecraft:tameable").tame(me);
  await wait(3);
  const life = health(wolf);
  life.setCurrentValue(life.effectiveMax);
  life.setCurrentValue(Math.max(1, life.effectiveMax - 20));
  const from = life.currentValue;
  eats(wolf, "venison");
  equal(Math.round(life.currentValue - from), 6, "Wildbret heilt den Wolf um sechs");
  eats(wolf, "cooked_venison");
  ok(life.currentValue === life.effectiveMax, "gebraten um sechzehn, höchstens ganz");
  let tries = 0;
  for (; tries < 60 && !cat.hasComponent("minecraft:is_tamed"); tries++) {
    eats(cat, "fish_fillet_cooked");
    await wait(1);
  }
  ok(cat.hasComponent("minecraft:is_tamed"), `eine Katze gewinnt man mit gegrilltem Fischfilet (nach ${tries})`);
  ok(Object.values(TREATS).flatMap(Object.keys).every(id => id.startsWith("kingdomsatwar:")), "Minecrafts Futter bleibt Sache des Spiels");
  for (const pet of [wolf, cat]) pet.remove();
}, { seconds: 20 });
