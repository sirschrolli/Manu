// Abgleich mit dem Quelltext der Java-Mod (26.12.): Vampire im Bett und im Urmeer, „Ausgeruht“, Spiegelbilder, die Legende, drei Tränke, Rüstung über dreißig,
// wer für Talente als Boss zählt, Plünderung bei Bossbeute, Kampferfahrung für die Truppe.
import { ItemStack, world } from "@minecraft/server";
import { summonBoss } from "../boss/core/index.js";
import { looting, roll } from "../boss/core/reward.js";
import { armorOf, through } from "../core/attributes.js";
import { gameTime } from "../core/clock.js";
import { clear, give } from "../core/effects.js";
import { on } from "../core/bus.js";
import { onDamage } from "../core/damage.js";
import { setStats, stat } from "../core/stats.js";
import { guardian, TAG } from "../dungeon/tags.js";
import { sleepless } from "../events/sleep.js";
import { cure, turn, update } from "../events/vampire/blood.js";
import { inSun, isVampire, of, phase } from "../events/vampire/state.js";
import { ally } from "../gear/lib.js";
import { isMighty } from "../hero/foes.js";
import { execute } from "../hero/jewels.js";
import { learn } from "../hero/learn.js";
import { strikeDamage } from "../hero/powers.js";
import { hero } from "../hero/state.js";
import { LEGEND, points } from "../hero/tree.js";
import { gather, resetGroups } from "../story/group.js";
import { teachTroops } from "../war/admin.js";
import { raise } from "../war/army/men.js";
import { arms, threat } from "../worlds/mirror.js";
import { stage, steel } from "./lib/boss.js";
import { clock, rewind } from "./lib/ereignisse.js";
import { bag, dummy, enchanted, fill, slay, teach, watch } from "./lib/hero.js";
import { probe } from "./lib/probe.js";

const own = id => `kingdomsatwar:${id}`, round = n => Math.round(n * 100) / 100;

probe("Abgleich Held: Vampir, Ausgeruht, Spiegelbilder", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ name: "Abgleich" }), home = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  // Ein Vampir schläft in jedem Bett; im Urmeer ist immer Tag, aber keine Sonne
  turn(me);
  equal([isVampire(me), sleepless(me)], [true, undefined], "Vampir: Das Bett verbietet ihm niemand");
  cure(me);
  const sea = { dimension: { id: own("urmeer") }, isInWater: false };
  equal([phase(sea), inSun(sea), phase({ dimension: { id: own("the_void") } })], ["day", false, "none"], "Urmeer: Tag ohne Sonne");

  // Ausgeruht: ein Viertel mehr, aufgerundet (ein Creeper gibt immer fünf: sieben)
  const orbs = () => dimension.getEntities({ type: "minecraft:xp_orb" });
  const earn = async () => {
    const before = me.getTotalXp(), foe = dimension.spawnEntity("minecraft:creeper", { ...home, x: home.x + 9 });
    foe.addEffect("slowness", 200, { amplifier: 10 });
    await wait(6);
    slay(foe, me);
    await wait(30);                                                    // die Kugeln kommen erst, wenn der Körper verschwindet
    for (let i = 0; i < 40 && orbs().length; i++) {
      for (const orb of orbs()) orb.teleport(me.location);
      await wait(4);
    }
    return me.getTotalXp() - before;
  };
  clear(me, "well_rested");
  await earn();                                                        // der erste Sieg kann eine Belohnung bringen: Er zählt nicht
  const plain = await earn();
  give(me, "well_rested", 4000);
  const rested = await earn();
  clear(me, "well_rested");
  equal([plain, rested], [5, 7], "Erfahrung sonst und ausgeruht");

  // Spiegelbilder: das Gefährlichste zuerst, jedes ein anderes – ausgeschlossen ist nur, was ein stehendes führt
  bag(me).clearAll();
  [["minecraft:bread", 4], ["minecraft:iron_pickaxe", 0], ["minecraft:bow", 1], ["minecraft:diamond_sword", 2], ["minecraft:torch", 3], ["minecraft:iron_hoe", 5]].forEach(([id, slot]) => bag(me).setItem(slot, new ItemStack(id)));
  const names = (count, ranged, used = []) => arms(me, count, ranged, used).map(stack => stack.typeId.split(":")[1]);
  equal(names(6, false), ["diamond_sword", "bow", "iron_pickaxe", "iron_hoe", "torch", "bread"], "nach der Gefahr geordnet");
  equal([names(1, true), names(2, false, ["minecraft:diamond_sword"]), names(2, false)], [["bow"], ["bow", "iron_pickaxe"], ["diamond_sword", "bow"]], "Fernwaffe zuerst; was ein stehendes führt, ist vergeben; danach wieder das Schwert");
  equal([threat(new ItemStack("minecraft:bow")), threat(new ItemStack("minecraft:iron_hoe")), threat(new ItemStack("minecraft:bread"))], [16.5, 2, 1], "Zahlen wie in Java");
  me.selectedSlotIndex = 4;
  equal(names(6, false).slice(-2), ["bread", "torch"], "bei gleicher Gefahr zuerst, was er in der Hand hält");
  bag(me).clearAll();
}, { seconds: 60 });

probe("Abgleich Held: Legende, Tränke, Rüstung, Bosse", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ name: "Abgleich" }), home = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, meter = watch();
  // Die Legende wird gefeiert
  const feats = [];
  on("feat", ({ player: who, id }) => who.id === me.id && feats.push(id));
  teach(me, {}, 900);
  hero(me).gift = 1000;
  const legend = learn(me, LEGEND);
  await wait(5);
  equal([legend.spent, points(hero(me), LEGEND), feats.includes("hero/legend")], [1, 1, true], `der erste Punkt in der Legende ${JSON.stringify(legend)}`);
  delete hero(me).gift;
  teach(me, {}, 1);

  // Drei Tränke geben genau Javas Werte – und nichts von Minecraft daneben
  const drink = (id, ...names) => {
    clear(me);
    const bare = names.map(name => stat(me, name));
    give(me, id, 400);
    const found = names.map((name, i) => round(stat(me, name) - bare[i])), extra = me.getEffects().map(effect => effect.typeId.replace("minecraft:", "")).filter(name => /resistance|speed|jump|conduit|breath/.test(name));
    clear(me);
    return [found, extra];
  };
  equal(drink("stone_skin", "armor", "toughness", "knockback", "speed"), [[4, 2, 0.25, -0.08], []], "Steinhaut");
  equal(drink("star_stride", "speed", "step", "safe_fall"), [[0.12, 0.5, 3], []], "Sternenschritt");
  equal(drink("deep_breath", "oxygen", "submerged", "swim"), [[2, 0.8, 0.54], []], "Tiefenatem");

  // Rüstung zählt bis sechzig: Gegen einen harten Hieb helfen vierzig Punkte mehr als dreißig (dort hörte es auf)
  const foe = dummy(dimension, "minecraft:cow", { ...home, x: home.x + 2.5 });
  setStats(me, "abgleich", { armor: 45, health: 60 });
  const some = armorOf(me);
  setStats(me, "abgleich", { armor: 90 });
  equal([some.armor - some.worn, armorOf(me).armor], [45, 60], "bis sechzig Punkte");
  const struck = async armor => {
    setStats(me, "abgleich", { armor, health: 60 });
    await wait(12);
    fill(me);
    meter.clear();
    me.applyDamage(30, { cause: "entityAttack", damagingEntity: foe });
    await wait(2);
    return meter.of(me)[0];
  };
  const open_ = await struck(0), guarded = await struck(40);            // (auf „Schwer“ schlägt er anderthalbmal so hart)
  ok(Math.abs(guarded - open_ * through(open_, 40, 0)) < 0.05 && guarded < open_ * through(open_, 30, 0) - 1, `ein harter Hieb: ${open_}, mit vierzig Rüstung ${guarded}`);
  setStats(me, "abgleich");
  meter.stop();
  foe.remove();

  // Wer ist für Talente ein Boss? Drachen, Erzmagier, König – nicht Hüter, Weltenbosse, Mini-Bosse und auch kein Witherskelett
  const kind = (id, ...families) => ({ typeId: id, hasTag: () => false, getComponent: name => (name === "minecraft:type_family" ? { hasTypeFamily: family => families.includes(family) } : undefined) });
  const mighty = ["fire_dragon_boss", "ice_mage", "shattered_king", "realm_lord"].map(id => kind(own(id), "kaw_boss", "monster")).concat(kind("minecraft:wither", "wither"), kind("minecraft:ender_dragon", "dragon"));
  const others = ["minotaur", "anni_troll", "kraken", "world_eater", "gorrak"].map(id => kind(own(id), "kaw_boss", "monster")).concat(kind("minecraft:wither_skeleton", "wither", "monster"));
  equal([mighty.map(isMighty), others.map(isMighty)], [mighty.map(() => true), others.map(() => false)], "die Mächtigen und die anderen");
  const keeper = { ...kind(own("gorrak"), "kaw_boss"), hasTag: tag => tag === TAG.boss };
  equal([guardian(mighty[2]), guardian(mighty[0]), guardian(others[0]), guardian(keeper)], [true, false, false, true], "Wächterbann: König und Dungeonwächter");

  // Hinrichtung: fällt Gewöhnliche sofort; ein Boss fällt nur über sein Gerüst, nie einfach so
  teach(me, { execution: 1 });
  const husk = dummy(dimension, "minecraft:husk", { ...home, x: home.x + 2.5 }), most = husk.getComponent("minecraft:health").effectiveMax;
  const blow = (target, more = {}) => {
    const hit = { target, melee: true, health: most, amount: most * 0.9, ...more };
    execute(me, hit);
    return hit.amount > hit.health;
  };
  let fallen = 0;
  const giant = dimension.spawnEntity(own("minotaur"), { ...home, x: home.x + 8 }), full = giant.getComponent("minecraft:health").effectiveMax;
  equal([blow(husk), blow(giant, { health: full, amount: full * 0.9 }), blow(giant, { health: full, amount: full * 0.9, fell: () => fallen++ }), fallen, blow(giant, { health: full, amount: full * 0.5, fell: () => fallen++ }), fallen], [true, false, false, 1, false, 1],
    "Hinrichtung");
  await wait(3);
  giant.remove();
  husk.remove();
  teach(me, {}, 1);

  // Plünderung holt auch aus Bossen mehr heraus: im Mittel anderthalb Münzen, mit III dazu im Mittel anderthalb
  const coins = level => Array.from({ length: 300 }, () => roll("entities/fire_mage", level).filter(s => s.typeId === own("gold_coin")).reduce((sum, s) => sum + s.amount, 0)).reduce((a, b) => a + b, 0) / 300;
  const bare = coins(), looted = coins(3);
  ok(Math.abs(bare - 1.5) < 0.2 && Math.abs(looted - bare - 1.5) < 0.35, `Plünderung: ${round(bare)} -> ${round(looted)}`);
  // … und Seltenes öfter: der Armreif des Kerkermeisters 35 %, mit III 50 %, nie zwei
  const cuffs = level => {
    const found = Array.from({ length: 900 }, () => roll("entities/gorrak", level).filter(s => s.typeId === own("jailer_bracelet")).length);
    return [found.reduce((a, b) => a + b, 0) / 900, Math.max(...found)];
  };
  const [rare, one] = cuffs(), [often, still] = cuffs(3);
  ok(Math.abs(rare - 0.35) < 0.06 && Math.abs(often - 0.5) < 0.06 && one === 1 && still === 1, `Armreif: ${round(rare)} -> ${round(often)}, höchstens ${one} und ${still}`);
  // … auch wo null gewürfelt wurde: Annis Diamant 0 bis 1, mit III im Mittel zwei
  const gems = level => Array.from({ length: 600 }, () => roll("entities/anni_troll", level).filter(s => s.typeId === "minecraft:diamond").reduce((sum, s) => sum + s.amount, 0)).reduce((a, b) => a + b, 0) / 600;
  const few = gems(), more = gems(3);
  ok(Math.abs(few - 0.5) < 0.1 && Math.abs(more - 2) < 0.2, `Diamanten: ${round(few)} -> ${round(more)}`);
  bag(me).setItem(0, enchanted("minecraft:diamond_sword", "looting", 3));
  me.selectedSlotIndex = 0;
  await wait(2);
  const armed = looting(me);
  bag(me).clearAll();
  await wait(2);
  equal([armed, looting(me)], [3, 0], "die Plünderung der Waffe in seiner Hand");

  // Kampferfahrung für die Truppe (Spielleiter)
  const men = ["swordsman", "archer"].map((type, i) => raise(me, type, dimension, { x: at.x + 3 + i * 2, y: at.y, z: at.z + 4 }));
  await wait(5);
  const before = men.map(f => f.me.x);
  equal([teachTroops(me, 500), men.map((f, i) => f.me.x - before[i])], [2, [500, 500]], "jeder Soldat in der Nähe lernt");
  men.forEach(f => f.entity.isValid && f.entity.remove());
}, { seconds: 60 });

probe("Abgleich Held: Blut, wahrer Schaden, Freunde", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player({ name: "Abgleich" }), home = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, meter = watch(), time = world.getAbsoluteTime();
  const life = me.getComponent("minecraft:health"), foe = dummy(dimension, "minecraft:iron_golem", { ...home, x: home.x + 2 });
  await clock(18000, wait);                                            // nachts: keine Sonne, Faust und Waffe ein Viertel stärker
  teach(me, {}, 1);
  turn(me);
  of(me).blood = Array(20).fill(gameTime() + 20000);
  update(me);
  // Zwanzig Punkte Blut stillen zwei Fünftel jedes Schadens als Leben – mit Hieb, Zauber und Geschoss, weit über ein Herz
  const thirst = async (amount, source) => {
    fill(foe);
    await wait(14);
    life.setCurrentValue(4);
    meter.clear();
    foe.applyDamage(amount, source);
    await wait(2);
    const dealt = meter.of(foe).reduce((a, b) => a + b, 0);
    return [dealt > 10, round((life.currentValue - 4) / dealt)];
  };
  const blow = await thirst(20, { cause: "entityAttack", damagingEntity: me }), spell = await thirst(30, { cause: "magic", damagingEntity: me });
  const arrow = dimension.spawnEntity("minecraft:arrow", { ...home, x: home.x + 6, y: home.y + 3 }), shot = await thirst(30, { damagingProjectile: arrow, damagingEntity: me });
  equal([blow, spell, shot], [[true, 0.4], [true, 0.4], [true, 0.4]], "Lebensraub mit Hieb, Zauber, Pfeil");

  // Der wahre Schaden in den Werten: genau das richtet sein Hieb aus – nachts als Vampir, danach als Mensch mit leerer Hand
  const strike = async () => {
    fill(foe);
    await wait(14);
    foe.teleport({ ...home, x: home.x + 2 });
    await wait(1);
    meter.clear();
    const told = round(strikeDamage(me));
    await act("attack", foe.id);
    await wait(2);
    return [told, round(meter.of(foe)[0])];
  };
  bag(me).setItem(0, new ItemStack("minecraft:iron_sword"));
  me.selectedSlotIndex = 0;
  await wait(2);
  const [asVampire, dealt] = await strike();
  cure(me);
  bag(me).clearAll();
  await wait(2);
  const [asHuman, fist] = await strike();
  ok(asVampire > 14 && Math.abs(asVampire - dealt) < 0.05 && asHuman < 3 && Math.abs(asHuman - fist) < 0.05, `wahrer Schaden: Vampir ${asVampire} (trifft ${dealt}), leere Hand ${asHuman} (trifft ${fist})`);
  meter.stop();
  await rewind(time, wait);

  // Das Gefolge der Freunde gehört dazu, solange sie eine Gruppe sind – und die eigenen Tiere immer
  const { me: friend } = await player({ name: "Freundin", at: { ...home, z: home.z + 3 } });
  const wolf = master => {
    const pet = dimension.spawnEntity("minecraft:wolf", { ...home, z: home.z + 5 });
    if (master) pet.getComponent("minecraft:tameable")?.tame(master);
    return pet;
  };
  const pets = [wolf(me), wolf(friend), wolf()];
  await wait(4);
  const sides = () => [friend, ...pets].map(one => ally(me, one));
  resetGroups();
  const before = sides();
  gather(me, [friend]);
  equal([before, sides()], [[false, true, false, false], [true, true, true, false]], "Freundin, eigener, ihr, wilder Wolf – ohne und mit Gruppe");
  resetGroups();
  pets.forEach(pet => pet.remove());
}, { seconds: 60 });

probe("Abgleich Held: Hinrichtung an einem Mini-Boss", async ({ ok, equal, player, dimension, wait }) => {
  const { at } = await stage(dimension, { x: 700, size: 24 }), { me } = await player({ name: "Abgleich", at: { x: at.x + 6, y: at.y, z: at.z } }), body = steel(me);
  body.heal();
  const boss = summonBoss(own("minotaur"), dimension, at, { home: at });
  for (let i = 0; i < 60 && !boss.fighting; i++) await wait(5);
  boss.idle = 1e6;
  let fell, won, drops;
  onDamage("Abgleich: Gerüst", 212, hit => hit.target.id === boss.entity.id && (fell = !!hit.fell));
  on("boss_defeated", ({ id }) => id === boss.id && (won = true));
  on("enemy_killed", event => event.id === boss.id && (drops = event.drops));
  const strike = async share => {
    body.heal();
    boss.health.setCurrentValue(boss.health.effectiveMax * share);
    await wait(14);
    boss.entity.applyDamage(3, { cause: "entityAttack", damagingEntity: me });
    await wait(4);
    return boss.state;
  };
  teach(me, { execution: 1 });
  equal([boss.fighting, await strike(0.5)], [true, "fight"], "bei halbem Leben steht er");
  const end = await strike(0.08);
  // Wer sein Gerüst nicht kennt (`hit.fell`), lässt ihn stehen; sonst spielt er seinen Tod aus und gibt seine Beute
  for (let i = 0; i < 80 && end === "dying" && !won; i++) await wait(5);
  equal([end, !!won, Array.isArray(drops)], fell === false ? ["fight", false, false] : ["dying", true, true], `Hinrichtung (Gerüst ${fell})`);
  ok(me.isValid, "der Held steht noch");
  teach(me, {}, 1);
}, { seconds: 120 });
