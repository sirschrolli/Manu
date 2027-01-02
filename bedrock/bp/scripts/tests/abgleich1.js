// Abgleich mit Javas Quelltext, erster Prüfer: Kristalle heben jedes Wesen, der Bannhammer reißt auch einen Boss zurück, Mini-Bosse geben einem Rückstoß nach, Blut und Stab
// kennen Javas Fragen nach dem Boss, der Bogen rechnet mit dem Tempo des Pfeils, das Mystik-Deck lässt sich verzaubern, Mantarochen und der Sturz im Abgrund, das Leben des
// Aschenkönigs.
import { EnchantmentType, ItemStack, world } from "@minecraft/server";
import { summonBoss } from "../boss/core/index.js";
import { health, hurt } from "../core/combat.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { level } from "../core/effects.js";
import { stat } from "../core/stats.js";
import { flight } from "../core/window.js";
import { TAG } from "../dungeon/tags.js";
import { bloodFor, cure, turn } from "../events/vampire/blood.js";
import { bloodOf } from "../events/vampire/state.js";
import { stopTime } from "../hero/worn_effects.js";
import { staffXp, withSpells } from "../magic/staff.js";
import { travel } from "../worlds/arrive.js";
import { stage as arena, steel } from "./lib/boss.js";
import { life, stage } from "./lib/fight.js";
import { enchanted } from "./lib/hero.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:", round = v => Math.round(v * 100) / 100;
const say = (...parts) => console.warn(`[KAW] ABGLEICH ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);

probe("abgleich1_kristalle", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  const block = (x, y, z, id) => dimension.setBlockType({ x: at.x + x, y: at.y + y, z: at.z + z }, id);
  const spot = (x, y, z) => ({ x: at.x + x + 0.5, y: at.y + y, z: at.z + z + 0.5 });
  block(6, 0, 0, `${OWN}lift_crystal`);
  block(-7, 0, 0, `${OWN}float_crystal`);
  await wait(45);                                                            // (welche Blöcke um ihn stehen, sieht das Addon einmal je Sekunde nach)
  /** Hält ein Tier in der Luft, bis der Kristall es erfasst hat (höchstens zwei Sekunden), und lässt es dann los. */
  const drop = async (id, place, effect) => {
    const e = dimension.spawnEntity(id, place);
    let ticks = 0;
    for (; ticks < 40 && !(effect && e.getEffect(effect)); ticks++) e.teleport(place), await wait(1);
    e.clearVelocity();
    return { e, ticks, had: life(e) };
  };
  const risen = await drop("minecraft:pig", spot(7, 1.2, 0), "levitation"), from = risen.e.location.y;
  await wait(40);
  const up = risen.e.location.y - from;
  say("Hubkristall: Schwein nach zwei Sekunden", round(up), "erfasst nach", risen.ticks);
  ok(up > 2, `Hubkristall hebt ein Schwein (${round(up)})`);
  risen.e.remove();
  /** Wie hoch es vierzehn Ticks nach dem Loslassen noch ist. */
  const height = async sheep => (await wait(14), sheep.e.location.y - at.y);
  const plain = await drop("minecraft:sheep", spot(0, 6, 12)), hard = await height(plain);
  const light = await drop("minecraft:sheep", spot(-7, 6, 1), "slow_falling"), soft = await height(light);
  await wait(60);
  say("Schwebekristall: Höhe nach 14 Ticks", round(soft), "ohne ihn", round(hard), "Leben", life(light.e), "ohne ihn", life(plain.e), "von", plain.had);
  ok(soft > 3 && hard < 1.5, `Schwebekristall: sinkt sacht (${round(soft)}, sonst ${round(hard)})`);
  equal(life(light.e), light.had, "Schwebekristall: kein Fallschaden");
  ok(life(plain.e) < plain.had, "ohne Kristall schadet der Sturz");
  for (const { e } of [light, plain]) if (e.isValid) e.remove();
  block(6, 0, 0, "minecraft:air");
  block(-7, 0, 0, "minecraft:air");
  await wait(2);
  me.removeEffect("levitation");
}, { seconds: 60 });

probe("abgleich1_boss_stoss", async ({ ok, equal, player, dimension, wait }) => {
  const place = await arena(dimension, { x: 300, size: 24 }), { at } = place;
  const { me, act } = await player({ at: { x: at.x, y: at.y, z: at.z - 3 } }), body = steel(me);
  const bag = me.getComponent("minecraft:inventory").container;
  me.selectedSlotIndex = 0;
  /** Ein Boss, der benommen vor dem Spieler steht. */
  const target = async name => {
    const boss = summonBoss(OWN + name, dimension, at, { home: at, awaken: false, target: me });
    boss.awaken();
    boss.begin();
    boss.setMode("ground");
    boss.place(at, 180);
    boss.dazed = 400;
    await wait(24);
    return boss;
  };
  const settled = {};
  for (const [name, give] of [["brood_mother", 0.4], ["gorrak", 0.2], ["cyclops", 0.1], ["rune_warden", undefined], ["fire_mage", undefined]]) {
    const boss = await target(name);
    equal(boss.body.yields, give, `${name}: gibt nach`);
    if (name !== "fire_mage") {
      bag.setItem(0, new ItemStack("minecraft:iron_sword"));
      me.teleport({ x: at.x, y: at.y, z: at.z - 2.5 - boss.body.width / 2 });
      await wait(6);
      const before = { ...boss.pos };
      let top = 0;
      await act("attack", boss.entity.id);
      for (let i = 0; i < 16; i++) top = Math.max(top, boss.entity.location.y - before.y), await wait(1);
      settled[name] = [round(boss.entity.location.z - before.z), round(top)];
    }
    boss.leave();
    body.heal();
    await wait(4);
  }
  say("Rückstoß [weit, hoch]", settled);
  ok(settled.brood_mother[0] > 0.25 && settled.brood_mother[0] < 1.4, `Brutmutter weicht zurück (${settled.brood_mother})`);
  ok(settled.gorrak[0] > 0.05 && settled.gorrak[0] < settled.brood_mother[0], `Gorrak weicht weniger (${settled.gorrak})`);
  ok(Math.abs(settled.rune_warden[0]) < 0.05, `der Runenwächter steht fest (${settled.rune_warden})`);

  // Bannhammer: Der dritte Treffer reißt ihn dorthin zurück, wo er vor einer Sekunde stand
  const boss = await target("gorrak");
  bag.setItem(0, new ItemStack(`${OWN}bannhammer`));
  me.teleport({ x: at.x, y: at.y, z: at.z - 3 });
  await wait(30);
  me.setDynamicProperty("kaw:n_bannhammer", 2);
  const stood = { ...boss.pos }, aside = { x: stood.x + 3, y: stood.y, z: stood.z };
  boss.place(aside, 180);
  await wait(1);
  await act("attack", boss.entity.id);
  await wait(2);
  const off = [flat(boss.entity.location, stood), flat(boss.entity.location, aside)].map(round);
  say("Bannhammer am Boss: weg vom alten, vom neuen Platz", off);
  ok(off[0] < 1.2 && off[1] > 1.8, `Bannhammer reißt den Boss zurück (${off})`);
  boss.leave();
  bag.setItem(0, undefined);
  await wait(4);
  place.clean();
}, { seconds: 90 });

let told = [];
afterDamage("Probe Aschenkönig", hit => void (hit.target.typeId === "minecraft:wither" && told.push(round(hit.amount))));

probe("abgleich1_aschenkoenig", async ({ ok, player, dimension, wait }) => {
  const place = await arena(dimension, { x: 300, size: 24 }), { at } = place, { gameRules } = world, griefing = gameRules.mobGriefing;
  const { me } = await player({ at: { x: at.x + 10, y: at.y, z: at.z } }), body = steel(me);
  gameRules.mobGriefing = false;                                             // (sonst sprengt er den Platz)
  const king = dimension.spawnEntity("minecraft:wither", { x: at.x, y: at.y + 2, z: at.z }), own = health(king);
  let ticks = 0;                                                             // (er lädt sich erst auf, so lange prallt alles ab)
  for (; ticks < 600 && own.currentValue < own.effectiveMax; ticks += 10) await wait(10), body.heal();
  await wait(20);
  const points = () => own.currentValue / own.effectiveMax * 375, losses = {};
  for (const [name, amount, by, cause] of [["Zauber", 20, me, "magic"], ["Hieb", 20, me, "entityAttack"], ["schwacher Hieb", 5, me, "entityAttack"], ["niemand", 20, undefined, "magic"]]) {
    king.teleport({ x: at.x, y: at.y + 6, z: at.z });
    const before = points();
    hurt(king, amount, by, cause);
    losses[name] = round(before - points());
    await wait(14);
    body.heal();
  }
  const from = points();
  for (let i = 0; i < 20; i++) await wait(10), body.heal();
  const healed = round(points() - from);
  say("Aschenkönig: Leben", own.effectiveMax, "geladen nach", ticks, "nimmt von Javas 375 Punkten", losses, "gemeldet", told, "heilt in zehn Sekunden", healed);
  ok(Math.abs(losses.Zauber - 20) < 0.7 && Math.abs(losses.niemand - 20) < 0.7, `Aschenkönig hält 375 Punkte aus (${JSON.stringify(losses)})`);
  ok(Math.abs(told[0] - 20) < 0.1, `… und die anderen Themen hören Javas Punkte (${told})`);
  ok(healed > 8 && healed < 12, `Aschenkönig heilt jede Sekunde einen Punkt, auch im Kampf (${healed})`);
  king.remove();
  gameRules.mobGriefing = griefing;
  body.heal();
  place.clean();
}, { seconds: 60 });

probe("abgleich1_blut_stab_uhr", async ({ ok, equal, player, dimension, wait }) => {
  const stub = id => ({ typeId: id.includes(":") ? id : OWN + id, getComponent: () => undefined });
  const FIVE = ["fire_dragon_boss", "ice_mage", "gorrak", "wild_huntsman", "shattered_king", "realm_lord", "minecraft:wither", "minecraft:ender_dragon"];
  const ONE = ["kraken", "ignara", "phasmor", "schrolli", "robber_captain", "minecraft:warden", "minecraft:elder_guardian", "minecraft:cow"];
  equal([FIVE, ONE].map(list => list.map(id => bloodFor(stub(id)))), [FIVE.map(() => 5), ONE.map(() => 1)], "Blutpunkte je Opfer");
  const place = await arena(dimension, { x: 300, size: 24 }), { at } = place;
  const { me } = await player({ at: { x: at.x, y: at.y, z: at.z - 6 } }), body = steel(me), bag = me.getComponent("minecraft:inventory").container;
  me.selectedSlotIndex = 0;
  /** Fällt einen Boss mit einem Treffer dieser Art und wartet, bis er fort ist. */
  const fell = async (name, cause) => {
    const boss = summonBoss(OWN + name, dimension, at, { home: at, awaken: false, target: me });
    boss.awaken();
    boss.begin();
    // (zwischen zwei Phasen prallt alles ab: so lange schlagen, bis er fällt)
    for (let i = 0; i < 60 && boss.state === "fight"; i++) {
      boss.dazed = 40;
      if (!boss.transition) boss.health.setCurrentValue(2), hurt(boss.entity, 5000, me, cause);
      await wait(10);
    }
    for (let i = 0; i < 400 && !boss.gone; i++) await wait(1);
    ok(boss.gone, `${name}: fällt nicht (${boss.state})`);
    await wait(4);
    body.heal();
  };
  // Stab: fünf je Treffer und zwanzig für den Tod, auch bei Bossen (sie fallen erst später); nichts für Sprengstoff
  const gains = [];
  for (const [name, cause] of [["ice_mage", "magic"], ["gorrak", "magic"], ["ice_mage", "entityExplosion"]]) {
    bag.setItem(0, withSpells({ fire: 1 }, 0));
    const before = staffXp(bag.getItem(0));
    await fell(name, cause);
    gains.push(staffXp(bag.getItem(0)) - before);
  }
  say("Meisterschaft des Stabs", gains);
  ok(gains[0] >= 25 && gains[1] >= 25 && gains.every(n => n % 5 === 0) && gains[2] === 0, `Stab: Erzmagier, Mini-Boss, Erzmagier mit Sprengstoff: ${gains}`);
  bag.setItem(0, undefined);
  // Vampir: Auch ein Boss gibt Blut
  turn(me);
  const dry = bloodOf(me);
  await fell("gorrak", "entityAttack");
  const drunk = bloodOf(me) - dry;
  say("Blut von Gorrak", drunk);
  equal(drunk, 5, "Vampir: fünf Punkte von einem Mini-Boss");
  cure(me);
  // Taschenuhr: Nur Wächter und Endgegner der Dungeons werden bloß langsam
  const husks = [0, 1].map(i => dimension.spawnEntity("minecraft:husk", { x: at.x - 1 + 2 * i, y: at.y, z: at.z - 4 }));
  await wait(2);
  husks[1].addTag(TAG.boss);                                                 // (wer so heißt und in keinem Dungeon steht, verschwindet im nächsten Augenblick)
  stopTime(me);
  equal(husks.map(e => e.getEffect("slowness")?.amplifier), [4, 1], "Taschenuhr: Husk, Wächter eines Dungeons");
  husks.forEach(e => e.isValid && e.remove());
  place.clean();
}, { seconds: 150 });

let shots;
onDamage("Probe Bogen: vorher", 14.9, hit => shots && hit.projectile && shots.push({ was: hit.amount, ...flight(hit.projectile.id) }));
onDamage("Probe Bogen: nachher", 15.1, hit => shots && hit.projectile && shots.length && (shots.at(-1).is = hit.amount));

probe("abgleich1_bogen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  const shoot = async (stack, ticks, far = 8) => {
    const cow = await s.dummy(far);
    s.bag.setItem(0, stack);
    s.bag.setItem(1, new ItemStack("minecraft:arrow", 16));
    await wait(4);
    await s.face(cow);
    shots = [];
    await act("use", 0);
    await wait(ticks);
    await act("stopUse");
    await wait(12);
    const [hit] = shots, had = life(cow);
    shots = undefined;
    cow.remove();
    return hit && { was: round(hit.was), more: round(hit.is - hit.was), now: round(hit.now), full: hit.full, left: round(had) };
  };
  const strong = await shoot(enchanted("minecraft:bow", "power", 5), 24), weak = await shoot(enchanted("minecraft:bow", "power", 5), 10, 4), none = await shoot(new ItemStack("minecraft:bow"), 24);
  say("Bogen mit Stärke V voll, halb gespannt, ohne", strong, weak, none);
  ok(strong?.full && strong.more >= 0.75 * strong.now - 0.02 && strong.more <= 1.125 * strong.now + 0.02, `Stärke V voll gespannt: ${JSON.stringify(strong)}`);
  ok(weak && !weak.full && Math.abs(weak.more - 0.75 * weak.now) < 0.03, `Stärke V halb gespannt: ${JSON.stringify(weak)}`);
  equal(none?.more, 0, "ohne Stärke kein Zuschlag");
  // Die eigenen Bögen: Beim Reifbogen fliegt Minecrafts Pfeil (Stärke wirkt), beim Sternenbogen ein eigener (sie wirkt in Java nicht)
  const rime = [await shoot(enchanted(`${OWN}rime_bow`, "power", 5), 24), await shoot(new ItemStack(`${OWN}rime_bow`), 24)];
  const star = [await shoot(enchanted(`${OWN}star_bow`, "power", 5), 24), await shoot(new ItemStack(`${OWN}star_bow`), 24)];
  say("Reifbogen mit Stärke V, ohne", ...rime.map(r => r ?? "nichts"));
  say("Sternenbogen mit Stärke V, ohne", ...star.map(r => r ?? "nichts"));
  // Mystik-Deck: Haltbarkeit und Reparatur, aber keine Schärfe
  const deck = new ItemStack(`${OWN}mystic_deck`).getComponent("minecraft:enchantable");
  const takes = id => !!deck?.canAddEnchantment({ type: new EnchantmentType(id), level: 1 });
  equal(["unbreaking", "mending", "sharpness"].map(takes), [true, true, false], "Mystik-Deck: Haltbarkeit, Reparatur, Schärfe");
  await s.reset();
}, { seconds: 120 });

probe("abgleich1_krone", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  s.put("Head", "shattered_crown");
  await wait(10);
  /** Bremst die Krone irgendwann, bis er wieder steht? */
  const braked = async () => {
    let slow = false;
    for (let i = 0; i < 60 && (i < 6 || !me.isOnGround); i++) slow ||= !!me.getEffect("slow_falling"), await wait(1);
    return slow;
  };
  const hops = [], drops = [], full = life(me);
  for (let i = 0; i < 6; i++) await act("jump"), hops.push(await braked()), await wait(3);
  for (const high of [5, 5, 6, 9, 14]) {
    me.teleport({ ...s.home, y: s.home.y + high });
    drops.push([high, await braked(), (await wait(3), full - life(me))]);
  }
  say("Splitterkrone bremst: sechs Sprünge", hops, "Stürze [Blöcke, gebremst, Schaden]", drops);
  ok(!hops.includes(true) && drops.every(([, slow, lost]) => slow && lost <= 0), `Splitterkrone: bremst jeden Sturz, aber keinen Sprung (${JSON.stringify(drops)})`);
  s.put("Head", undefined);
  await s.reset();
}, { seconds: 60 });

const falls = [];
afterDamage("Probe Sturz", hit => void (hit.cause === "void" && hit.target.typeId === "minecraft:player" && falls.push(round(hit.amount))));

probe("abgleich1_wasser_abgrund", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), body = steel(me);
  dimension.runCommand(`fill ${at.x - 4} ${at.y} ${at.z - 4} ${at.x + 4} ${at.y + 5} ${at.z + 4} glass hollow`);
  dimension.runCommand(`fill ${at.x - 3} ${at.y + 1} ${at.z - 3} ${at.x + 3} ${at.y + 4} ${at.z + 3} water`);
  const spot = { x: at.x + 0.5, y: at.y + 2, z: at.z + 0.5 };
  me.teleport(spot);
  await wait(4);
  const calm = stat(me, "swim"), manta = dimension.spawnEntity(`${OWN}manta_ray`, { x: spot.x + 1.5, y: spot.y, z: spot.z });
  for (let i = 0; i < 60 && !level(me, "dolphins_grace"); i++) me.teleport(spot), await wait(1);
  say("Mantarochen: Gunst des Delfins", level(me, "dolphins_grace"), "Schwimmen", round(stat(me, "swim") - calm));
  equal([level(me, "dolphins_grace"), round(stat(me, "swim") - calm)], [1, 1], "neben einem Mantarochen: Gunst des Delfins");
  manta.remove();
  dimension.runCommand(`fill ${at.x - 4} ${at.y} ${at.z - 4} ${at.x + 4} ${at.y + 5} ${at.z + 4} air`);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  await wait(70);
  equal(level(me, "dolphins_grace"), 0, "… und bald darauf nicht mehr");
  // Der Abgrund speit ihn aus: zehn Schaden und sieben Sekunden Übelkeit
  await travel(me, "abyss");
  await wait(20);
  const abyss = world.getDimension(`${OWN}the_abyss`);
  equal(me.dimension.id, abyss.id, "im Abgrund");
  body.heal();
  falls.length = 0;
  const { x, z } = me.location;
  me.teleport({ x, y: -60, z }, { dimension: abyss });
  let dizzy = 0;
  for (let i = 0; i < 400 && !dizzy; i++) await wait(1), dizzy = me.getEffect("nausea")?.duration ?? 0;
  await wait(4);
  say("Sturz im Abgrund: Übelkeit", dizzy, "Schaden", falls);
  ok(dizzy > 125 && dizzy <= 140, `Übelkeit ${dizzy} von 140`);
  equal(falls[0], 10, "Schaden");
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { dimension });
  await wait(10);
}, { seconds: 240 });
