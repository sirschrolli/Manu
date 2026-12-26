// Gegenprobe des Helden: was der erste Blick übersah – die Stärke zählte bei Rundschlägen und Fähigkeiten doppelt, wer die Welt neu betrat, war geheilt, Pfeile
// der Mod kannten weder Pfeilhagel noch gesparte Pfeile, Segensglück kam im Dungeon nie an –, dazu jeder Wert des Zubehörs und jede Lage einmal gemessen.
import { BlockPermutation, EquipmentSlot, ItemStack, world } from "@minecraft/server";
import { heal } from "../core/combat.js";
import { apply, asBoss, give, level as effectLevel, luck, wording } from "../core/effects.js";
import { arrive, setStats, stat, strip } from "../core/stats.js";
import { enchant } from "../craft/enchant.js";
import { ACCESSORIES } from "../data/accessories.js";
import { FOES } from "../data/foes.js";
import { NODES } from "../data/hero.js";
import { DungeonBane } from "../dungeon/generated/bane.js";
import { DungeonTheme } from "../dungeon/theme.js";
import { strike as skill } from "../gear/lib.js";
import { land, use } from "../hero/abilities.js";
import { trample } from "../hero/jewels.js";
import { killXp } from "../hero/foes.js";
import { growOne, ripe } from "../hero/plants.js";
import { rest } from "../hero/rest.js";
import { holds } from "../hero/situations.js";
import { hero } from "../hero/state.js";
import { equip, sheetOf, unequip, worn } from "../hero/worn.js";
import { impact } from "../hero/worn_effects.js";
import { bag, blessed, count, dummy, enchanted, fill, hold, items, life, sweepUp, teach, watch } from "./lib/hero.js";
import { probe } from "./lib/probe.js";

const round = (n, d = 2) => Math.round(n * 10 ** d) / 10 ** d;
const strike = (target, by, amount = 10) => target.applyDamage(amount, { cause: "entityAttack", damagingEntity: by });
const own = name => `kingdomsatwar:${name}`;
/** Legt genau diese Teile an (alles andere kommt weg). */
function don(player, ...names) {
  for (const place of Object.keys(worn(player))) unequip(player, Number(place));
  bag(player).clearAll();
  names.forEach((name, i) => (bag(player).setItem(i, new ItemStack(own(name))), equip(player, i)));
  bag(player).clearAll();
}

probe("Gegenprobe Held: Schaden", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  const meter = watch(), home = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  const foe = dummy(dimension, "minecraft:ravager", { ...home, x: home.x + 2.5 }), near = dummy(dimension, "minecraft:vindicator", { ...home, x: home.x + 2.5, z: home.z + 1.4 });
  // (ein schmaler Nachbar: Zwei Verwüster so dicht beieinander schieben sich auseinander, und der zweite steht außer Reichweite)
  const back = () => (me.teleport(home), foe.teleport({ ...home, x: home.x + 2.5 }), near.teleport({ ...home, x: home.x + 2.5, z: home.z + 1.4 }), [foe, near].forEach(e => e.clearVelocity()), [me, foe, near].forEach(fill));
  hold(me, new ItemStack("minecraft:iron_sword"));
  await wait(4);
  /** Lernt, stellt alle auf, tut etwas und liest, was beide abbekamen. */
  const run = async (skills, act, ticks = 2) => {
    teach(me, skills);
    await wait(12);
    back();
    for (let i = 0; i < 20 && (i < 2 || !me.isOnGround); i++) await wait(1); // (Rundhieb und Schwertwind gibt es nur mit festem Stand)
    meter.clear();
    act();
    await wait(ticks);
    return [meter.of(foe)[0], meter.of(near)[0]].map(n => n && round(n));
  };
  equal(await run({ hero_might: 40, sweep: 10 }, () => strike(foe, me)), [18, 11.8], "Schwertwind: eins und sechs Zehntel des Hiebs");
  equal(await run({ hero_might: 40, sweep: 10, legend: 100 }, () => strike(foe, me)), [27, 17.7], "Schwertwind mit Legende: für jeden einmal anderthalbfach");
  equal(await run({ hero_might: 40 }, () => skill(foe, 5, me)), [5, undefined], "Fähigkeit einer Waffe: fünf bleiben fünf");
  equal(await run({ hero_might: 40, frenzy: 10, legend: 100 }, () => skill(foe, 5, me)), [7.5, undefined], "… und nur die Legende kommt dazu");
  equal(await run({ hero_might: 40, whirlwind: 1 }, () => use(me, "whirlwind")), [22.5, 22.5], "Wirbelschlag: anderthalbmal Schwert und Heldenhand");
  equal(await run({ hero_might: 40, skyfall: 1 }, () => (rest(me, "skyfall", 20), land(me))), [13.5, 13.5], "Schockwelle: sechs und die Hälfte");
  equal(await run({ hero_might: 40, trample: 1 }, () => trample(me, me, { x: 0.4, y: 0, z: 0 })), [5, undefined], "Sturmritt: fünf, und nur wer im Weg steht");
  don(me, "meteor_ring");
  equal(await run({ hero_might: 40 }, () => (me.teleport({ ...home, x: home.x + 1 }), impact(me))), [4, 4], "Meteorring: vier");
  don(me);
  hold(me, new ItemStack("minecraft:iron_sword"));
  // Was die Stärke dazugibt, muss durch die Rüstung wie der Hieb selbst (die Rüstung eines Wesens kennt nur das Spiel, die eines Spielers auch das Script)
  const { me: rival } = await player();
  rival.teleport({ ...home, x: home.x - 2.5 });
  const wear = rival.getComponent("minecraft:equippable");
  for (const [slot, piece] of Object.entries({ Head: "helmet", Chest: "chestplate", Legs: "leggings", Feet: "boots" })) wear.setEquipment(slot, new ItemStack(`minecraft:iron_${piece}`));
  const clad = async skills => {
    teach(me, skills);
    fill(rival);
    await wait(12);
    meter.clear();
    strike(rival, me);
    await wait(2);
    return meter.of(rival)[0];
  };
  const bare = await clad({}), strong = await clad({ hero_might: 40 }), arcane = await clad({ arcane_blade: 1, hero_spirit: 40 });
  ok(bare > 3 && bare < 7, `durch eine Eisenrüstung: ${bare} von zehn`);
  equal([round(strong - bare), round(arcane - bare)], [7.68, 4.5], "acht Stärke und fünf Arkane Klinge durch fünfzehn Punkte Rüstung (harte Hiebe gehen weiter hindurch)");
  // Bogenschießen: Pfeile ja, Wurfmesser nein
  teach(me, { archery: 20 });
  const shoot = async id => {
    const shot = dimension.spawnEntity(id, { ...home, y: home.y + 6 });
    shot.getComponent("minecraft:projectile").owner = me;
    fill(foe);
    await wait(12);
    meter.clear();
    foe.applyDamage(5, { damagingEntity: me, damagingProjectile: shot });
    await wait(2);
    if (shot.isValid) shot.remove();
    return meter.of(foe)[0];
  };
  equal([await shoot("minecraft:arrow"), await shoot(own("thrown_knife"))], [7.5, 5], "Bogenschießen: Pfeil und Wurfmesser");
  [foe, near].forEach(e => e.remove());
  meter.stop();
}, { seconds: 60 });

probe("Gegenprobe Held: Schutz und Leben", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), meter = watch(), home = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  // Wer neu kommt, bleibt so verwundet, wie er ging
  teach(me, { vitality: 20, hero_heart: 40, legend: 100 });
  don(me, "life_ring");
  await wait(6);
  const most = me.getComponent("minecraft:health").effectiveMax;
  ok(most >= 120, `Herzen: ${most}`);
  me.getComponent("minecraft:health").setCurrentValue(30);
  strip(me);
  arrive(me);
  await wait(8);
  equal([me.getComponent("minecraft:health").effectiveMax, life(me)], [most, 30], "beim Betreten der Welt: gleiche Herzen, gleiches Leben");
  // Feuer: Jede Quelle nimmt ihren Teil, und Glut-, Kerkermeister- und Magmareif zusammen halten es ganz ab
  const burnt = async (...names) => {
    don(me, ...names);
    teach(me, {});
    fill(me);
    await wait(12);
    meter.clear();
    me.applyDamage(4, { cause: "fireTick" });
    await wait(2);
    return meter.of(me)[0] ?? 0;
  };
  equal([await burnt(), await burnt("ember_amulet"), await burnt("ember_amulet", "jailer_bracelet", "magma_bracelet")], [4, 2, 0], "Schmuck gegen Feuer");
  // Stürze: mit Leichtfuß, Fallkunst und Federamulett keiner mehr
  don(me, "feather_amulet");
  teach(me, { featherfall: 10, r_fall_1: 3, j_fall_1: 3 });
  fill(me);
  await wait(10);
  meter.clear();
  me.teleport({ ...home, y: home.y + 40 });
  for (let i = 0; i < 120 && !me.isOnGround; i++) await wait(1);
  await wait(5);
  equal(meter.of(me).filter(n => n > 0), [], "Fall aus vierzig Blöcken tut nicht weh");
  me.teleport(home);
  // Ring der Weberin: Gift wirkt nicht, nur das eines Bosses; Zweiter Atem und Licht nehmen auch die Blutung
  don(me, "weaver_ring");
  apply(me, "poison", 100);
  const plain = !!me.getEffect("poison");
  apply(me, "poison", 100, 1);                    // (das Spiel nennt die Stufe im Namen der Wirkung: „Poison II“)
  const strong = !!me.getEffect("poison");
  // Auf einem deutschen Gerät hieße der Zustand vielleicht „Vergiftung“: Dann ist er gleich darauf wieder fort
  const english = wording.id;
  await wait(2);
  wording.id = () => "vergiftung";
  apply(me, "poison", 100);
  await wait(2);
  const foreign = !!me.getEffect("poison");
  asBoss(() => apply(me, "poison", 100));
  await wait(2);
  const mighty = !!me.getEffect("poison");
  me.removeEffect("poison");
  wording.id = english;
  asBoss(() => apply(me, "poison", 100));
  equal([plain, strong, foreign, mighty, !!me.getEffect("poison")], [false, false, false, true, true], "Ring der Weberin: Nur ein Boss kann ihn vergiften");
  me.removeEffect("poison");
  don(me);
  teach(me, { immortal: 1 });
  hero(me).light = -1;
  give(me, "bleeding", 2000);
  fill(me);
  await wait(12);
  me.applyDamage(900, { cause: "contact" });
  await wait(4);
  equal([life(me) >= 10, effectLevel(me, "bleeding")], [true, 0], "Das Licht der Unsterblichkeit stillt auch die Blutung");
  for (const effect of me.getEffects()) me.removeEffect(effect.typeId);
  meter.stop();
  fill(me);
}, { seconds: 60 });

probe("Gegenprobe Held: Pfeile", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), meter = watch();
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 12 }, { rotation: { x: -8, y: 0 } });
  dimension.runCommand(`fill ${at.x - 8} ${at.y} ${at.z + 15} ${at.x + 8} ${at.y + 9} ${at.z + 15} stone`);
  const flying = () => dimension.getEntities({ location: me.location, maxDistance: 60 }).filter(e => /arrow/.test(e.typeId) && e.getComponent("minecraft:projectile")?.owner?.id === me.id);
  /** Ein voller Schuss: welche Pfeile gleich danach fliegen, und was im Gepäck übrig ist. */
  const shoot = async (bow, ammo) => {
    flying().forEach(e => e.remove());
    bag(me).clearAll();
    bag(me).setItem(0, bow);
    ammo.forEach(([id, n], i) => bag(me).setItem(i + 1, new ItemStack(id, n)));
    me.selectedSlotIndex = 0;
    await wait(4);
    await act("use", 0);
    await wait(28);
    await act("stopUse");
    let most = [];
    for (let i = 0; i < 6; i++) {
      const now = flying();
      if (now.length > most.length) most = now;
      await wait(1);
    }
    const kinds = most.filter(e => e.isValid).map(e => e.typeId.split(":")[1]).sort();
    await wait(30);
    return { kinds, left: ammo.map(([id]) => count(me, id)), lying: flying().length, arrows: most };
  };
  blessed(me);
  teach(me, { hail: 1, archery: 20, archery_mastery: 20 });
  const plain = await shoot(new ItemStack("minecraft:bow"), [["minecraft:arrow", 10]]);
  equal([plain.kinds, plain.left, plain.lying], [["arrow", "arrow", "arrow"], [10], 0], "Pfeilhagel und gesparter Pfeil: drei fliegen, zehn bleiben, keiner liegt zum Aufheben");
  const steel = await shoot(new ItemStack("minecraft:bow"), [[own("steel_arrow"), 5], ["minecraft:arrow", 1]]);
  equal([steel.kinds, steel.left], [["arrow", "arrow", "steel_arrow_shot"], [5, 1]], "mit Stahlpfeilen: einer aus Stahl, zwei gewöhnliche dazu, und der Stahlpfeil kommt zurück");
  const volley = await shoot(enchant(new ItemStack("minecraft:bow"), "volley", 1), [["minecraft:arrow", 10]]);
  equal([volley.kinds.length, volley.left], [5, [10]], "mit der Verzauberung Pfeilhagel: fünf, und nur einer kommt zurück");
  blessed(me, false);
  teach(me, { hail: 1 });
  const free = await shoot(new ItemStack("minecraft:bow"), [["minecraft:arrow", 10]]);
  equal([free.kinds.length, free.left], [3, [9]], "ohne Meisterschaft kostet der Schuss einen Pfeil");
  // Stärke V des Bogens steckt auch in den beiden dazu
  const power = async bow => {
    const foe = dummy(dimension, "minecraft:ravager", { x: at.x + 6.5, y: at.y, z: at.z - 11.5 }), { arrows } = await (async () => {
      const shot = shoot(bow, [["minecraft:arrow", 5]]);
      await wait(41);
      const extra = flying().find(e => e.hasTag("kaw_spare"));
      meter.clear();
      if (extra) foe.applyDamage(4, { damagingEntity: me, damagingProjectile: extra });
      return shot;
    })();
    ok(arrows.length === 3, `drei Pfeile: ${arrows.length}`);
    const [amount] = meter.of(foe);
    foe.remove();
    return amount;
  };
  // (dazu legt die Mod 0,15 Grundschaden je Stufe, mal dem Tempo des Pfeils und voll gespannt bis zur Hälfte mehr: 0,75 mal knapp drei)
  const bare = await power(new ItemStack("minecraft:bow")), strong = await power(enchanted("minecraft:bow", "power", 5));
  ok(bare === 4 && strong > 11.2 && strong < 13.4, `Stärke V: auch der Fächer trifft zweieinhalbmal so hart, und der Zuschlag der Mod kommt dazu (${bare}, ${strong})`);
  dimension.runCommand(`fill ${at.x - 8} ${at.y} ${at.z + 15} ${at.x + 8} ${at.y + 9} ${at.z + 15} air`);
  flying().forEach(e => e.remove());
  bag(me).clearAll();
  meter.stop();
}, { seconds: 75 });

probe("Gegenprobe Held: Feld und Erfahrung", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const set = (x, y, z, id, states) => dimension.setBlockPermutation({ x: at.x + x, y: at.y + y, z: at.z + z }, BlockPermutation.resolve(id, states));
  const block = (x, y, z) => dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + z });
  // Heldenerfahrung: Schleime nach ihrer Größe, der Enderdrache wie ein Boss
  const slimes = ["large", "medium", "small"].map(size => dimension.spawnEntity("minecraft:slime", { x: at.x + 6, y: at.y, z: at.z + 6 }, { spawnEvent: `spawn_${size}` }));
  await wait(2);
  equal(slimes.map(killXp), [16, 4, 1], "Schleime: groß, mittel, klein");
  slimes.forEach(e => e.remove());
  equal(FOES["minecraft:ender_dragon"], ["EB", 250], "Enderdrache");
  // Segensglück: Ein Dungeon, den er öffnet, hat öfter einen Segen
  const drawn = blessing => Array.from({ length: 60 }, (_, i) => DungeonBane.roll$4(7919 * i + 13, false, DungeonTheme.CRYPT, blessing)).filter(bane => !bane.curse()).length;
  teach(me, { blessed: 10 });
  equal(stat(me, "blessing"), 0.2, "Segensglück: zwanzig Prozent");
  ok(drawn(0) < 25 && drawn(1) === 60 && drawn(stat(me, "blessing")) > drawn(0), `Segen aus sechzig: ohne ${drawn(0)}, mit Segensglück ${drawn(stat(me, "blessing"))}, immer ${drawn(1)}`);
  // Ackerbau mit einem Feld der Mod: Gesät wird mit dem Samen, nicht mit der Frucht
  set(1, -1, 2, "minecraft:farmland", { moisturized_amount: 7 });
  set(1, 0, 2, own("tomatoes"), { "kaw:age": 7 });
  teach(me, { farming: 20, farming_mastery: 20, farming_grand: 40 });
  ok(ripe(block(1, 0, 2).permutation), "reife Tomaten");
  sweepUp(dimension, at);
  hold(me, new ItemStack("minecraft:iron_hoe"));
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { facingLocation: { x: at.x + 1.5, y: at.y + 0.5, z: at.z + 2.5 } });
  await wait(5);
  await act("breakBlock", { x: at.x + 1, y: at.y, z: at.z + 2 });
  await wait(12);
  const crop = items(dimension, at, 14), fruit = crop.filter(s => s.typeId === own("tomato")).reduce((n, s) => n + s.amount, 0) + count(me, own("tomato"));
  equal([block(1, 0, 2).typeId, block(1, 0, 2).permutation.getState("kaw:age"), fruit], [own("tomatoes"), 0, 2], "Tomaten: neu gesät, zwei Früchte bleiben");
  // Sträucher pflückt man, sie sind kein Feld; Asche und Lavakruste sind keine Pflanzen
  set(3, 0, 3, own("strawberry_bush"), { "kaw:age": 3 });
  equal(ripe(block(3, 0, 3).permutation), false, "ein Erdbeerstrauch wird nicht geerntet");
  set(3, 0, 3, own("strawberry_bush"), { "kaw:age": 1 });
  equal([growOne(block(3, 0, 3)), block(3, 0, 3).permutation.getState("kaw:age")], [true, 2], "… aber er wächst");
  const still = ["fresh_ash", "lava_crust"].map(name => {
    set(3, 0, 3, own(name), { "kaw:age": 1 });
    return growOne(block(3, 0, 3));
  });
  equal(still, [false, false], "Asche und Kruste wachsen nicht");
  for (const [x, y, z] of [[1, 0, 2], [3, 0, 3]]) set(x, y, z, "minecraft:air");
  set(1, -1, 2, "minecraft:stone");
  sweepUp(dimension, at);
  // Ewiger Trank gilt auch für die Tränke der Mod, und Trauben sind eine Mahlzeit
  blessed(me);
  const consume = async stack => {
    hold(me, stack);
    await wait(3);
    await act("use", me.selectedSlotIndex);
    await wait(42);
    await act("stopUse");
    await wait(3);
  };
  teach(me, { eternal_draught: 1, gourmet: 5 });
  await consume(new ItemStack(own("potion_stone_skin")));
  equal([bag(me).getItem(me.selectedSlotIndex)?.typeId, effectLevel(me, "stone_skin")], [own("potion_stone_skin"), 1], "Ewiger Trank: Die Flasche bleibt voll");
  blessed(me, false);
  me.getComponent("minecraft:health").setCurrentValue(10);
  me.getComponent("minecraft:player.hunger").setCurrentValue(10);
  me.getComponent("minecraft:player.saturation").setCurrentValue(0);
  await consume(new ItemStack(own("grapes"), 2));
  ok(life(me) >= 12.4, `Feinschmecker mit Trauben: ${life(me)}`);
  bag(me).clearAll();
  fill(me);
}, { seconds: 60 });

probe("Gegenprobe Held: Zubehör", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), meter = watch(), home = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  const motion = () => round(me.getComponent("minecraft:movement").currentValue, 3);
  const foe = dummy(dimension, "minecraft:ravager", { ...home, x: home.x + 3.5 });
  const place = () => (me.teleport(home), foe.teleport({ ...home, x: home.x + 3.5 }), fill(foe));
  // Tempo, Schleichen, Abbauen, Glück
  don(me, "swiftness_ring");
  await wait(8);
  equal(motion(), 0.11, "Ring der Schnelligkeit: zehn Prozent");
  don(me, "hunter_bracelet");
  await act("sneak", true);
  await wait(8);
  equal(motion(), 0.135, "Jägerreif: beim Schleichen fünf und dreißig");
  await act("sneak", false);
  don(me, "miner_ring");
  await wait(3);
  equal(me.getEffect("haste")?.amplifier, 1, "Bergmannsring: schneller abbauen");
  don(me, "hewer_ring");
  hold(me, new ItemStack("minecraft:iron_pickaxe"));
  await wait(8);
  ok(me.getEffect("haste")?.amplifier >= 1, `Hauerring mit der Spitzhacke: ${me.getEffect("haste")?.amplifier}`);
  hold(me, undefined);
  don(me, "fortune_ring", "merchant_belt");
  equal(luck(me), 2.5, "Glück zählt zusammen");
  // Nahkampf: Lebensraub, Stoß, Dornen
  const hit = async (...names) => {
    don(me, ...names);
    await wait(12);
    place();
    me.getComponent("minecraft:health").setCurrentValue(10);
    await wait(1);
    const from = foe.location.x;
    foe.removeEffect("slowness");
    foe.getComponent("minecraft:movement")?.setCurrentValue(0);          // (er soll nur fliegen, nicht auch noch auf den Spieler zulaufen)
    strike(foe, me);
    await wait(12);
    return { healed: round(life(me) - 10), flown: foe.location.x - from };
  };
  const plain = await hit(), drained = await hit("vampire_ring"), pushed = await hit("force_bracelet");
  equal([plain.healed, drained.healed], [0, 1], "Ring des Vampirs: ein Zehntel des Hiebs");
  ok(pushed.flown > plain.flown + 0.25, `Reif der Wucht stößt weiter: ${round(pushed.flown)} statt ${round(plain.flown)}`);
  foe.addEffect("slowness", 20000, { amplifier: 20, showParticles: false });
  const spikes = async (...names) => {
    don(me, ...names);
    await wait(12);
    place();
    fill(me);
    await wait(1);
    meter.clear();
    strike(me, calm, 4);
    await wait(2);
    return [meter.seen.find(hit => hit.id === me.id && hit.cause === "entityAttack")?.amount, meter.of(calm)[0]];          // (nur der Hieb, nicht etwa ein Sturz davor)
  };
  // (eine Kuh: Der Verwüster schlägt auch von selbst zu, und der eine Punkt dafür läge noch im Fenster des nächsten Treffers)
  const calm = dummy(dimension, "minecraft:cow", { ...home, x: home.x - 2.5 });
  const [took, gave] = await spikes("thorn_bracelet");
  calm.remove();
  ok(gave >= 1 && Math.abs(gave - Math.max(1, took * 0.25)) < 0.02, `Dornenreif: ${gave} für ${took}`);
  // Magnet und lange Hand: was fünf und was gut zwei Blöcke entfernt liegt
  const drawn = async (away, ...names) => {
    don(me, ...names);
    foe.teleport({ ...home, x: home.x - 12 });
    me.teleport(home);
    await wait(4);
    const item = dimension.spawnItem(new ItemStack("minecraft:stick"), { ...home, x: home.x + away });
    item.clearVelocity();
    await wait(25);
    const got = !item.isValid || item.location.x - me.location.x < away - 0.6;
    if (item.isValid) item.remove();
    return got;
  };
  equal([await drawn(5), await drawn(5, "magnet_bracelet"), await drawn(2.3), await drawn(2.3, "reach_ring")], [false, true, false, true], "Magnetreif und Ring der Reichweite heben auf");
  // Heilung und Wasser
  don(me, "elder_amulet");
  me.getComponent("minecraft:player.hunger").setCurrentValue(10);
  await wait(8);
  me.getComponent("minecraft:health").setCurrentValue(8);
  await wait(160);          // (es heilt im festen Takt: genau so lange, dann schlägt er einmal)
  equal(life(me), 10, "Ältestenamulett: ein Herz in acht Sekunden");
  dimension.runCommand(`fill ${at.x + 4} ${at.y} ${at.z + 4} ${at.x + 6} ${at.y + 3} ${at.z + 6} water`);
  don(me, "sea_witch_bracelet", "coral_ring");
  hold(me, new ItemStack("minecraft:iron_pickaxe"));
  me.teleport({ x: at.x + 5.5, y: at.y, z: at.z + 5.5 });
  await wait(14);
  ok(me.getEffect("water_breathing") && me.getEffect("haste")?.amplifier >= 10, `unter Wasser: ${me.getEffects().map(e => `${e.typeId}${e.amplifier}`)}`);
  ok(me.getComponent("minecraft:underwater_movement").currentValue > 0.05, "… und schneller");
  dimension.runCommand(`fill ${at.x + 3} ${at.y} ${at.z + 3} ${at.x + 7} ${at.y + 3} ${at.z + 7} air`);
  me.teleport(home);
  hold(me, undefined);
  // Zäher Boden
  don(me, "strider_belt");
  dimension.setBlockType({ x: at.x, y: at.y - 1, z: at.z }, "minecraft:soul_sand");
  await wait(30);
  ok(stat(me, "speed") > 0.5, `Schreitergürtel auf Seelensand: ${stat(me, "speed")}`);
  dimension.setBlockType({ x: at.x, y: at.y - 1, z: at.z }, "minecraft:stone");
  await wait(12);
  // Sprung: auch kleine Werte heben höher
  const height = async (...names) => {
    don(me, ...names);
    me.teleport(home);
    await wait(8);
    let top = 0;
    await act("jump");
    for (let i = 0; i < 16; i++) {
      top = Math.max(top, me.location.y - home.y);
      await wait(1);
    }
    return top;
  };
  const low = await height(), light = await height("phasit_bracelet", "hover_belt"), high = await height("leaper_belt");
  ok(low > 1 && light > low + 0.08, `Phasitreif und Schwebegürtel: ${round(light)} statt ${round(low)} Blöcke hoch`);
  ok(high > low + 0.4, `Springergürtel: ${round(high)}`);
  don(me, "pixie_belt");
  equal(me.getEffect("jump_boost")?.amplifier, 0, "Wichtelgürtel: eine ganze Stufe");
  // Explosionen werfen weniger weit
  const blown = async (...names) => {
    don(me, ...names);
    me.teleport(home);
    fill(me);
    me.addEffect("resistance", 200, { amplifier: 3 });
    await wait(10);
    dimension.createExplosion({ ...home, x: home.x - 2 }, 2, { breaksBlocks: false });
    await wait(15);
    return me.location.x - home.x;
  };
  const far = await blown(), firm = await blown("ghast_amulet");
  ok(far > 0.5 && firm < far * 0.8, `Ghastträne: ${round(firm)} statt ${round(far)} Blöcke weit`);
  don(me);
  // jedes der 107 Teile gibt genau das, was in Java daransteht (Vorzeichen: positiv ist hier immer gut)
  const GOOD = { fire_damage: -1, burning_time: -1, fall_damage: -1, gravity: -1 };
  const wrong = Object.entries(ACCESSORIES).filter(([name, { stats }]) => {
    const sheet = sheetOf([name]);
    return Object.entries(stats).some(([id, value]) => value * (GOOD[id] ?? 1) > 0 !== Object.values(sheetOf([name])).some(v => v > 0) && Object.keys(stats).length === 1) || !Object.keys(sheet).length;
  }).map(([name]) => name);
  equal(wrong, [], "Vorzeichen der Werte");
  foe.remove();
  for (const effect of me.getEffects()) me.removeEffect(effect.typeId);
  sweepUp(dimension, at);
  meter.stop();
}, { seconds: 90 });

probe("Gegenprobe Held: jede Lage", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), home = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  const seen = new Set();
  const lie = (name, hit, wanted, text = name) => (seen.add(name), equal(holds(name, hit), wanted, `Lage ${text}`));
  const here = (target, more = {}) => ({ attacker: me, target, melee: true, health: 20, ...more });
  world.setTimeOfDay(6000);
  const kinds = { undead: "zombie", arthropod: "spider", illager: "pillager", beast: "cow", aquatic: "guardian" };
  const beings = Object.fromEntries(Object.entries(kinds).map(([name, id], i) => [name, dummy(dimension, `minecraft:${id}`, { x: at.x - 9 + i * 4, y: at.y, z: at.z + 9.5 })]));
  await wait(2);
  for (const name of Object.keys(kinds)) for (const other of Object.keys(kinds)) lie(name, here(beings[other]), name === other, `${name} gegen ${kinds[other]}`);
  const { beast: cow } = beings;
  // Zeit und Himmel
  lie("day", here(cow), true);
  lie("night", here(cow), false);
  world.setTimeOfDay(18000);
  lie("night", here(cow), true);
  lie("day", here(cow), false);
  lie("full_moon", here(cow), world.getMoonPhase() === 0);
  lie("rain", here(cow), false);
  lie("underground", here(cow), false);
  // von hinten: die Kuh schaut nach +z
  cow.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 4.5 }, { rotation: { x: 0, y: 0 } });
  await wait(2);
  lie("behind", here(cow), true);
  cow.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 4.5 }, { rotation: { x: 0, y: 180 } });
  await wait(2);
  lie("behind", here(cow), false, "von vorn");
  // Leben, Übermacht, Feuer, Leiden
  lie("first_strike", here(cow, { health: 999 }), true);
  lie("first_strike", here(cow, { health: 1 }), false);
  fill(me);
  lie("full_health", here(cow), true);
  lie("outnumbered", here(cow), false);
  for (let i = 0; i < 3; i++) dummy(dimension, "minecraft:zombie", { x: at.x + 3.5, y: at.y, z: at.z - 1.5 + i });
  await wait(2);
  lie("outnumbered", here(cow), true);
  lie("burning", here(cow), false);
  cow.removeEffect("fire_resistance");
  cow.setOnFire(5, true);
  await wait(2);
  lie("burning", here(cow), true);
  lie("afflicted", here(cow), true);
  // was er selbst tut
  await act("sneak", true);
  lie("sneaking", here(cow), true);
  await act("sneak", false);
  await wait(2);
  lie("sneaking", here(cow), false);
  lie("airborne", here(cow), false);
  me.teleport({ ...home, y: home.y + 6 });
  await wait(6);
  lie("airborne", here(cow), true);
  lie("airborne", here(cow, { melee: false }), false, "airborne mit einem Pfeil");
  await wait(20);
  me.getComponent("minecraft:player.hunger").setCurrentValue(20);
  lie("full_food", here(cow), true);
  me.getComponent("minecraft:player.hunger").setCurrentValue(15);
  lie("full_food", here(cow), false);
  lie("shield", here(cow), false);
  for (const shield of ["minecraft:shield", "kingdomsatwar:steel_buckler"]) {
    me.getComponent("minecraft:equippable").setEquipment(EquipmentSlot.Offhand, new ItemStack(shield));
    lie("shield", here(cow), true, shield);
  }
  me.getComponent("minecraft:equippable").setEquipment(EquipmentSlot.Offhand, undefined);
  setStats(me, "probe", { mana: 50 });
  await wait(2);
  heal(me, 1);
  lie("in_water", here(cow), false);
  const fake = (id, tags = []) => ({ attacker: { dimension: { id: `minecraft:${id}`, getBiome: () => ({ getTags: () => tags }) }, location: home }, target: cow });
  lie("nether", fake("nether"), true);
  lie("nether", fake("overworld"), false);
  lie("foreign", fake("the_end"), true);
  lie("foreign", fake("nether"), false);
  lie("forest", fake("overworld", ["forest", "animal"]), true);
  lie("forest", fake("overworld", ["plains"]), false);
  const shot = { typeId: "minecraft:arrow" }, far = { location: { ...home, x: home.x + 25 } }, near = { location: { ...home, x: home.x + 10 } };
  lie("far_shot", { attacker: me, target: far, projectile: shot }, true);
  lie("far_shot", { attacker: me, target: near, projectile: shot }, false);
  lie("far_shot", { attacker: me, target: far, melee: true }, false, "far_shot mit dem Schwert");
  const { setMana, maxMana } = await import("../core/mana.js");
  setMana(me, maxMana(me));
  lie("full_mana", here(cow), true);
  setMana(me, 10);
  lie("full_mana", here(cow), false);
  // im Sattel
  const horse = dimension.spawnEntity("minecraft:horse", { ...home, x: home.x - 2 });
  horse.triggerEvent("minecraft:ageable_grow_up");                                    // jedes fünfte kommt als Fohlen zur Welt, darauf sitzt niemand
  await wait(2);
  lie("mounted", here(cow), false);
  horse.getComponent("minecraft:tameable")?.tame(me);
  await wait(4);
  horse.getComponent("minecraft:rideable")?.addRider(me);
  await wait(4);
  lie("mounted", here(cow), true);
  setStats(me, "probe");
  const all = [...new Set(Object.values(NODES).map(node => node.when).filter(Boolean))];
  equal(all.filter(name => !seen.has(name)), [], "jede der 27 Lagen geprüft");
  equal(all.length, 27, "27 Lagen");
}, { seconds: 60 });
