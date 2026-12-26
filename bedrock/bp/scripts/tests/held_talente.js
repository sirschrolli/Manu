// Der Talentbaum: Lernen im Fenster, Werte, Lagen, Kronen, Kleinode, Fähigkeiten und das Licht der Unsterblichkeit.
import { EquipmentSlot, ItemStack, world } from "@minecraft/server";
import { ask, on } from "../core/bus.js";
import { give as giveCoins, total as money } from "../core/coins.js";
import { apply, level as effectLevel } from "../core/effects.js";
import { mana, maxMana, setMana } from "../core/mana.js";
import { setStats, stat } from "../core/stats.js";
import { choose, use, waiting } from "../hero/abilities.js";
import { starsOf, trample } from "../hero/jewels.js";
import { setXp } from "../hero/level.js";
import { revealed } from "../hero/marks.js";
import { openHero } from "../hero/menu_window.js";
import { set } from "../hero/settings.js";
import { hero, total } from "../hero/state.js";
import { openTree } from "../hero/tree_window.js";
import { IN_BRANCH, points, spent, unspent } from "../hero/tree.js";
import { NODES } from "../data/hero.js";
import { blessed, dummy, enchanted, fill, hold, life, slay, teach, watch } from "./lib/hero.js";
import { answers, probe } from "./lib/probe.js";

const round = (n, d = 2) => Math.round(n * 10 ** d) / 10 ** d;
const strike = (target, by, amount = 10) => target.applyDamage(amount, { cause: "entityAttack", damagingEntity: by });

probe("Held: Baum", async ({ ok, equal, player, wait }) => {
  const { me } = await player();
  // der Stamm des Wegs ist schon gegangen, erst dahinter zeigt sich der Krieger
  const trunk = Object.fromEntries(IN_BRANCH.trunk_combat.map(name => [name, NODES[name].m])), used = Object.values(trunk).reduce((a, b) => a + b, 0);
  teach(me, trunk, 40);
  const base = stat(me, "attack"), learned = [];
  on("talent_learned", ({ player: who, id, points: n }) => who.id === me.id && learned.push([id, n]));
  // mit den einfachen Fenstern (das gezeichnete prüft held_fenster.js): Held > Talentbaum > Kampf > Krieger > Stärke > fünf Punkte; dann ist er noch im
  // Knoten: einen dazu, dann alles
  set(me, "windows", "plain");
  answers(me, ["gui.kingdomsatwar.tree.title", "hero.kingdomsatwar.arm.combat", "hero.kingdomsatwar.branch.warrior", "hero.kingdomsatwar.skill.strength\"", "\"5\"", "kaw.hero.tree.learn_one", "kaw.hero.tree.learn_all"]);
  await openHero(me);
  equal(points(hero(me), "strength"), 20, "Stärke im Fenster gelernt");
  equal(learned, [["strength", 5], ["strength", 6], ["strength", 20]], "Meldungen beim Lernen");
  equal([spent(hero(me)), unspent(hero(me))], [used + 20, 20 - used], "Punkte verteilt und frei");
  equal(round(stat(me, "attack") - base), 6, "20 Punkte Stärke");
  // eine Fähigkeit über den Vorschlag ganz oben
  answers(me, [0, "kaw.hero.tree.learn_one"]);
  await openTree(me);
  const extra = spent(hero(me)) - used - 20;
  equal([extra, learned.length], [1, 4], "Vorschlag gelernt");
  // zurücksetzen kostet drei Bronze je Punkt
  answers(me, ["gui.kingdomsatwar.character.reset", true]);
  await openTree(me);
  equal(spent(hero(me)), used + 21, "ohne Münzen kein Neuverteilen");
  giveCoins(me, 100);
  answers(me, ["gui.kingdomsatwar.character.reset", true]);
  await openTree(me);
  equal([spent(hero(me)), money(me), stat(me, "attack")], [0, 100 - 3 * (used + 21), 0], "alles zurück für drei Bronze je Punkt");
  // sinkt die Stufe, gibt es die Punkte kostenlos zurück
  teach(me, { strength: 20 }, 30);
  setXp(me, total(10));
  equal([spent(hero(me)), stat(me, "attack")], [0, 0], "Stufe gesunken: Punkte zurück");
  await wait(2);
  ok(!me.getEffect("health_boost"), "keine Reste");
});

probe("Held: Werte", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  const meter = watch(), equip = me.getComponent("minecraft:equippable");
  const spot = { x: at.x + 2.5, y: at.y, z: at.z + 0.5 };
  // Leben: 40 Punkte Lebenskraft, 40 Heldenherz, 200 Legende -> (20 + 40 + 40) · 2
  teach(me, { vitality: 20, vitality_mastery: 20, hero_heart: 40, legend: 200 });
  await wait(4);
  ok(me.getComponent("minecraft:health").effectiveMax >= 196, `Leben: ${me.getComponent("minecraft:health").effectiveMax}`);
  // Rüstung: 10 getragene und 16 aus dem Baum, wie in Java gerechnet
  equip.setEquipment(EquipmentSlot.Chest, new ItemStack("minecraft:netherite_chestplate"));
  equip.setEquipment(EquipmentSlot.Head, new ItemStack("minecraft:iron_helmet"));
  const zombie = dummy(dimension, "minecraft:zombie", spot);
  teach(me, {});
  await wait(12);
  me.applyDamage(10, { cause: "contact" });
  await wait(12);
  teach(me, { toughness: 20, toughness_mastery: 20, hero_hide: 28 });
  await wait(4);
  me.applyDamage(10, { cause: "contact" });
  await wait(3);
  // getragen 10 und 3: 10 · (1 − (10 − 40/11)/25) = 7,45; dazu 16 Rüstung, 5 + 7 Härte: 26 und 15 -> (26 − 40/23)/25 begrenzt auf 20/25
  equal(meter.of(me), [7.45, 2], "Rüstung und Härte");
  equip.setEquipment(EquipmentSlot.Chest, undefined);
  equip.setEquipment(EquipmentSlot.Head, undefined);
  // Schaden: Heldenhand 40 · 0,2, Kampfrausch 20 %, Legende 100 Punkte 50 %
  meter.clear();
  teach(me, { hero_might: 40, frenzy: 10, legend: 100 });
  const golem = dummy(dimension, "minecraft:iron_golem", { ...spot, z: spot.z + 3 });
  await wait(3);
  strike(golem, me);
  await wait(12);
  equal(meter.of(golem), [round((10 + 8) * 1.2 * 1.5)], "Schaden je Hieb");
  // Fallen: sicherer Fall und Federfall
  meter.clear();
  fill(me);
  teach(me, { leap: 10, featherfall: 10 });
  me.teleport({ x: at.x + 0.5, y: at.y + 10, z: at.z + 0.5 });
  await wait(32);
  equal(meter.of(me), [3], "Fall aus zehn Blöcken: (7 − 2) · 1,5 (Härte) · 0,5, abgerundet");
  // Rückstoß
  const start = { ...me.location };
  teach(me, { steadfast: 10 });
  strike(me, zombie, 1);
  await wait(20);
  const pushed = Math.hypot(me.location.x - start.x, me.location.z - start.z);
  ok(pushed < 1.7, `Rückstoß mit 40 % Standfestigkeit: ${round(pushed)} (ohne: etwa 2,1)`);
  // Feuer
  teach(me, { fireproof: 10 });
  me.setOnFire(10, true);
  await wait(8);
  const fire = me.getComponent("minecraft:onfire")?.onFireTicksRemaining ?? 0;
  ok(fire > 0 && fire <= 40, `brennt kürzer: ${fire} Ticks statt 200`);
  me.extinguishFire(false);
  // Mana
  teach(me, { arcana: 20, hero_spirit: 10 });
  equal([maxMana(me), round(stat(me, "mana_regen"))], [100 + 160 + 100, 0.8 + 0.25], "Mana und Erholung");
  // Abbautempo mit Werkzeug
  teach(me, { mining: 20, toolcraft: 6 });
  hold(me, new ItemStack("minecraft:iron_pickaxe"));
  await wait(8);
  // 6 Geschick auf Tempo 6 verdoppelt, 40 % Bergbau: 1,4 · 2 = 2,8 -> 180 % mehr, neun Stufen Eile
  equal(me.getEffect("haste")?.amplifier, 8, "Eile mit der Spitzhacke");
  hold(me, undefined);
  await wait(8);
  equal(me.getEffect("haste"), undefined, "ohne Werkzeug keine Eile");
  equal(ask("weapon_damage", { player: me, stack: enchanted("minecraft:iron_sword", "sharpness", 4) }, 0), 12, "Schaden eines Schwerts mit Schärfe IV");
  // Heilung
  teach(me, { healing_power: 10 });
  me.getComponent("minecraft:health").setCurrentValue(5);
  me.addEffect("instant_health", 1);
  await wait(3);
  equal(round(life(me), 1), 10.2, "Soforttrank heilt 30 % mehr");
  golem.remove();
  zombie.remove();
  meter.stop();
});

probe("Held: Kampf", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  const meter = watch(), spot = { x: at.x + 2.5, y: at.y, z: at.z + 0.5 };
  const foe = dummy(dimension, "minecraft:ravager", spot);
  await wait(3);
  const hit = async (skills, amount = 10, before) => {
    teach(me, skills);
    fill(foe);
    before?.();
    await wait(12);
    meter.clear();
    strike(foe, me, amount);
    await wait(1);
    return meter.of(foe)[0];
  };
  world.setTimeOfDay(6000);
  equal(await hit({}), 10, "ohne alles");
  equal(await hit({ executioner: 5 }, 10, () => foe.getComponent("minecraft:health").setCurrentValue(30)), 12, "Vollstrecker unter einem Drittel");
  equal(await hit({ berserker: 20 }, 10, () => me.getComponent("minecraft:health").setCurrentValue(8)), 13, "Berserker unter der Hälfte");
  fill(me);
  equal(await hit({ arcane_blade: 1, hero_spirit: 40 }), 15, "Arkane Klinge: ein Hundertstel von 500 Mana");
  // Lagen: jeder Knoten einzeln gäbe viel zu viele Proben – hier Tag, Nacht, geduckt, hinten, Brand, erster Hieb
  const when = async (name, before, after) => {
    const id = Object.keys(NODES).find(key => NODES[key].when === name);
    const value = await hit({ [id]: NODES[id].m }, 10, before);
    after?.();
    return value;
  };
  equal(await when("day"), 11.5, "Lage Tag");
  world.setTimeOfDay(18000);
  equal(await when("day"), 10, "Lage Tag gilt nachts nicht");
  equal(await when("night"), 11.5, "Lage Nacht");
  equal(await when("first_strike"), 12.5, "erster Hieb");
  equal(await when("full_health"), 11.5, "volle Gesundheit");
  equal(await when("burning", () => foe.setOnFire(20, true), () => foe.extinguishFire(false)), 12, "Brennende");
  equal(await when("afflicted"), 12, "Geschwächte");
  // Kronen und Kleinode, mit gelingendem Zufall
  blessed(me);
  equal(await hit({ critical: 10 }), 15, "Wuchtschlag");
  equal(await hit({ lucky_strike: 1 }), 30, "Glückstreffer");
  equal(await hit({ anvil_blow: 1 }), 15, "Ambossschlag");
  ok(foe.getEffect("weakness")?.amplifier >= 1, "Ambossschlag betäubt");
  await hit({ flame_blade: 1 });
  ok(foe.getComponent("minecraft:onfire"), "Flammenklinge setzt in Brand");
  equal(await hit({ flame_blade: 1 }), 11.5, "Flammenklinge trifft Brennende härter");
  foe.extinguishFire(false);
  await hit({ blood_trail: 1 });
  equal(effectLevel(foe, "bleeding"), 1, "Blutspur lässt bluten");
  await hit({ execution: 1 }, 10, () => foe.getComponent("minecraft:health").setCurrentValue(20));
  ok(!foe.isValid || life(foe) <= 0, `Hinrichtung fällt, wer unter 15 % sänke: ${foe.isValid && life(foe)}, Treffer ${JSON.stringify(meter.of(foe))}`);
  // Kettenblitz und Sternschnuppe
  const three = [0, 1.5, 3].map(z => dummy(dimension, "minecraft:zombie", { x: at.x + 4.5, y: at.y, z: at.z + z }));
  teach(me, { chain_lightning: 1 });
  await wait(12);
  meter.clear();
  strike(three[0], me, 2);
  await wait(3);
  ok(meter.of(three[1]).length === 1 && meter.of(three[2]).length === 1, `Kettenblitz springt über: ${JSON.stringify([meter.of(three[1]), meter.of(three[2])])}`);
  teach(me, { shooting_star: 1 });
  three.forEach(fill);
  await wait(12);
  meter.clear();
  strike(three[0], me, 2);
  await wait(18);
  ok(meter.of(three[0]).length === 2, `Sternschnuppe schlägt ein: ${JSON.stringify(meter.of(three[0]))}`);
  // Runenmal: der fünfte Hieb zerbirst, zwölf Ticks später
  teach(me, { rune_mark: 1 });
  for (let i = 0; i < 5; i++) {
    three[0].teleport({ x: at.x + 4.5, y: at.y, z: at.z + 0.5 });           // jeder Hieb schiebt ihn zwei Blöcke fort
    await wait(12);
    three.forEach(fill);
    meter.clear();
    strike(three[0], me, 1);
  }
  await wait(15);
  equal(meter.of(three[0]).slice(1), [8], `Runenmal zerbirst nach dem fünften Hieb: ${JSON.stringify(meter.of(three[0]))}`);
  // Fährtenleser
  teach(me, { hunt_track: 5 });
  await wait(11);
  strike(three[0], me, 1);
  await wait(2);
  ok(revealed(me, three[0]), "Fährtenleser zeigt Getroffene");
  // Beute und Heilung beim Sieg
  teach(me, { bloodlust: 5, hunting_fever: 1, treasure_hunter: 10 });
  me.getComponent("minecraft:health").setCurrentValue(8);
  slay(three[2], me);
  await wait(3);
  equal(life(me), 13, "Blutrausch heilt fünf");
  equal(me.getEffect("speed")?.amplifier, 0, "Jagdfieber macht schneller");
  ok(dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 12 }).some(e => /_coin$/.test(e.getComponent("minecraft:item").itemStack.typeId)), "Schatzsucher findet eine Münze");
  await wait(12);
  meter.clear();
  strike(three[1], me, 10);
  await wait(1);
  const hot = meter.of(three[1])[0];
  teach(me, {});
  fill(three[1]);
  await wait(12);
  meter.clear();
  strike(three[1], me, 10);
  await wait(1);
  equal(round(hot / meter.of(three[1])[0]), 1.1, "Jagdfieber: 10 % stärker");
  three.forEach(e => e.isValid && e.remove());
  dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 16 }).forEach(e => e.remove());
  // Gefährten: Rudelstärke, Treue, Unzertrennlich
  const wolf = dimension.spawnEntity("minecraft:wolf", { x: at.x - 2.5, y: at.y, z: at.z + 0.5 }), prey = dummy(dimension, "minecraft:ravager", { x: at.x - 5.5, y: at.y, z: at.z + 0.5 });
  wolf.getComponent("minecraft:tameable").tame(me);
  teach(me, { pack_damage: 10, pack_armor: 10, pack_leader: 1, inseparable: 1 });
  await wait(3);
  meter.clear();
  strike(prey, wolf, 10);
  strike(wolf, prey, 10);
  await wait(2);
  equal(round(meter.of(prey)[0] / 10), 1.55, "Rudel trifft 55 % härter (ohne Schwere des Spiels)");
  ok(meter.of(wolf)[0] < 10, `Treue Gefährten nehmen weniger: ${meter.of(wolf)[0]}`);
  await wait(11);
  strike(wolf, prey, 5000);
  await wait(3);
  ok(wolf.isValid && life(wolf) >= 4 && life(wolf) <= 6, `Unzertrennlich: ${wolf.isValid && life(wolf)}`);
  wolf.remove();
  prey.remove();
  meter.stop();
  blessed(me, false);
}, { seconds: 75 });

probe("Held: Abwehr", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const meter = watch(), spot = { x: at.x + 2.5, y: at.y, z: at.z + 0.5 };
  const foe = dummy(dimension, "minecraft:zombie", { ...spot, x: at.x + 3.5 });
  await wait(3);
  const taken = async (skills, amount = 4, cause = "contact", before) => {
    teach(me, skills);
    me.addEffect("instant_health", 1, { amplifier: 5 });
    before?.();
    await wait(12);
    fill(me);
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });                // jeder Treffer schiebt ihn (und den Gegner) zwei Blöcke fort
    foe.teleport({ x: at.x + 3.5, y: at.y, z: at.z + 0.5 });
    await wait(1);
    meter.clear();
    me.applyDamage(amount, cause === "entityAttack" ? { cause, damagingEntity: foe } : { cause });
    await wait(1);
    return meter.of(me)[0];
  };
  world.setTimeOfDay(18000);
  equal(await taken({ spell_ward: 5 }, 10, "magic"), 8, "Zauberschutz 20 %");
  equal((await taken({ lightning_rod: 5 }, 10, "lightning")) ?? 0, 0, "Blitzableiter hält den Blitz ganz ab");
  equal(await taken({ rune_guard: 5 }, 10, "contact", () => setMana(me, 100)), 8.5, "Runenwacht 15 %");
  equal(await taken({ mana_shield: 10 }, 10, "contact", () => setMana(me, 100)), 8, "Manaschild nimmt ein Fünftel");
  ok(mana(me) < 95, `… und kostet Mana: ${round(mana(me))}`);
  equal(await taken({ unshaken: 1 }, 10), 5, "Unerschütterlich halbiert, was über ein Viertel geht");
  blessed(me);
  const plain = await taken({}, 4, "entityAttack");
  ok(plain > 0, `gewöhnlicher Treffer: ${plain}`);
  meter.clear();
  strike(foe, me, 4);
  await wait(12);
  const usual = meter.of(foe)[0];
  equal(await taken({ shadow_dance: 1 }, 4, "entityAttack"), undefined, "Schattentanz weicht aus");
  // Gegenschlag
  meter.clear();
  strike(foe, me, 4);
  await wait(1);
  ok(meter.of(foe)[0] / usual > 1.35, `Gegenschlag trifft anderthalbfach: ${meter.of(foe)[0]} statt sonst ${usual}`);
  // Dornen, Pfeffer, Wurzeln, Sterne
  await taken({ thorn_armor: 1 }, 4, "entityAttack");
  ok(meter.of(foe).length === 1, `Dornenpanzer: ${JSON.stringify(meter.of(foe))}`);
  await taken({ pepper_cloud: 1 }, 1, "entityAttack", () => me.getComponent("minecraft:player.hunger").setCurrentValue(20));
  await wait(2);
  ok(foe.getEffect("blindness"), "Pfefferwolke blendet");
  foe.removeEffect("blindness");
  await taken({ root_grasp: 1 }, 1, "entityAttack");
  await wait(2);
  ok(foe.getEffect("slowness"), "Wurzelgriff hält fest");
  fill(foe);
  teach(me, { star_wreath: 1 });
  await wait(8);
  equal(starsOf(me), 3, "drei Sterne kreisen");
  meter.clear();
  me.applyDamage(1, { cause: "entityAttack", damagingEntity: foe });
  await wait(6);
  ok(meter.of(foe)[0] === 8 && starsOf(me) === 2, `Sternenkranz: ${JSON.stringify(meter.of(foe))}, noch ${starsOf(me)}`);
  // Spiegelbann
  teach(me, { spell_mirror: 1 });
  await wait(12);
  meter.clear();
  const bolt = dimension.spawnEntity("minecraft:arrow", { x: me.location.x + 1.6, y: me.location.y + 1.4, z: me.location.z });
  const flight = bolt.getComponent("minecraft:projectile");
  flight.owner = foe;
  flight.shoot({ x: -1.6, y: 0, z: 0 });
  await wait(12);
  equal(meter.seen.filter(hit => hit.id === me.id && hit.cause === "projectile").length, 0, "Spiegelbann: Der Pfeil trifft ihn nicht");
  dimension.getEntities({ type: "minecraft:arrow", location: at, maxDistance: 24 }).forEach(e => e.remove());
  blessed(me, false);
  // Seelenquell
  teach(me, { soul_well: 1, hero_spirit: 40 });
  setMana(me, 500);
  await wait(12);
  me.getComponent("minecraft:health").setCurrentValue(6);
  me.applyDamage(2, { cause: "contact" });
  await wait(3);
  equal(life(me), 10, "Seelenquell hebt auf die Hälfte");
  // Letztes Gefecht und Licht der Unsterblichkeit
  teach(me, { last_stand: 1, immortal: 3 });
  choose(me, "last_stand");
  ok(use(me), "Letztes Gefecht eingesetzt");
  await wait(12);
  me.applyDamage(500, { cause: "contact" });
  await wait(2);
  equal(round(life(me), 1), 1, "Letztes Gefecht: ein halbes Herz bleibt");
  await wait(170);
  ok(me.getEffect("weakness") && me.getEffect("slowness"), "danach erschöpft");
  me.applyDamage(500, { cause: "contact" });
  await wait(4);
  ok(life(me) >= 10 && me.getEffect("regeneration"), `Licht der Unsterblichkeit: ${life(me)}`);
  ok(hero(me).light >= 0, "das Licht ruht nun");
  await wait(25);
  me.applyDamage(500, { cause: "contact" });
  await wait(5);
  ok(life(me) <= 0, "beim zweiten Mal hilft es nicht");
  await act("respawn");
  await wait(10);
  foe.remove();
  meter.stop();
}, { seconds: 75 });

probe("Held: Fähigkeiten", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const all = { sprint: 1, war_cry: 1, iron_skin: 5, second_wind: 1, whirlwind: 1, eagle_eye: 1, skyfall: 1 };
  const meter = watch();
  teach(me, all);
  const foe = dummy(dimension, "minecraft:ravager", { x: at.x + 2.5, y: at.y, z: at.z + 0.5 });
  await wait(3);
  choose(me, "sprint");
  // zweimal ducken löst aus (am PC muss man es wählen, dort ist es die Buch-Taste: held_tasten.js)
  set(me, "trigger", "sneak2");
  await act("sneak", true);
  await act("sneak", false);
  await act("sneak", true);
  await wait(2);
  await act("sneak", false);
  equal(me.getEffect("speed")?.amplifier, 1, "Sturmlauf mit zweimal Ducken");
  ok(waiting(me, "sprint") > 850, `Sturmlauf ruht: ${waiting(me, "sprint")}`);
  equal(use(me, "sprint"), false, "ruht noch");
  use(me, "war_cry");
  await wait(1);
  ok(foe.getEffect("weakness"), "Kampfschrei schwächt");
  use(me, "iron_skin");
  equal(me.getEffect("resistance")?.amplifier, 1, "Eiserne Haut");
  ok(waiting(me, "iron_skin") <= 90 * 20 * 0.6, `fünf Punkte: ruht kürzer (${waiting(me, "iron_skin")})`);
  me.removeEffect("resistance");
  me.getComponent("minecraft:health").setCurrentValue(4);
  apply(me, "poison", 200, 0);
  use(me, "second_wind");
  await wait(1);
  ok(life(me) >= 9.5 && !me.getEffect("poison"), `Zweiter Atem: ${life(me)}`);
  hold(me, new ItemStack("minecraft:iron_sword"));
  await wait(12);
  foe.teleport({ x: me.location.x + 2.5, y: at.y, z: me.location.z });
  await wait(1);
  meter.clear();
  use(me, "whirlwind");
  await wait(3);
  equal(meter.of(foe), [10.5], "Wirbelschlag: anderthalbfacher Schaden des Eisenschwerts");
  ok(foe.location.x - me.location.x > 3, `… und schleudert fort: ${round(foe.location.x - me.location.x)}`);
  use(me, "eagle_eye");
  ok(revealed(me, foe), "Adlerblick zeigt Feinde");
  // Himmelssturz: hoch, landen, Schockwelle, kein Fallschaden
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { rotation: { x: 0, y: 180 } });
  foe.teleport({ x: at.x + 3.5, y: at.y, z: at.z + 0.5 });
  fill(me);
  await wait(12);
  meter.clear();
  use(me, "skyfall");
  await wait(6);
  ok(me.location.y > at.y + 1.5, `Himmelssturz hebt ab: ${round(me.location.y - at.y)}`);
  me.teleport({ x: foe.location.x + 1.5, y: at.y + 6, z: foe.location.z });
  await wait(30);
  equal(meter.of(me).filter(n => n > 0), [], "kein Fallschaden");
  equal(meter.of(foe), [9.5], "Schockwelle: 6 und der halbe Waffenschaden");
  // Sturmritt
  teach(me, { trample: 1 });
  const horse = dimension.spawnEntity("minecraft:horse", { x: foe.location.x - 1.2, y: at.y, z: foe.location.z });
  await wait(12);
  meter.clear();
  equal(trample(me, horse, { x: 0.4, y: 0, z: 0 }), 1, "Sturmritt rennt um");
  await wait(1);
  equal(meter.of(foe), [5], "Sturmritt tut fünf Schaden");
  setStats(me, "probe");
  horse.remove();
  foe.remove();
  meter.stop();
});
