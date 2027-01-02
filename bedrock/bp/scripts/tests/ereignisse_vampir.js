// Der Vampir-Modus: Verwandlung, Blut, Sonne, Blutpfad, Fledermaus, Sarg, der Vampir selbst.
import { BlockPermutation, ItemStack, world } from "@minecraft/server";
import { ask, emit, on } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { count, total as coins } from "../core/coins.js";
import { give } from "../core/effects.js";
import { stat } from "../core/stats.js";
import { goods } from "../core/trade.js";
import { isBat, revert, transform } from "../events/vampire/bat.js";
import { bloodDamage, cure, drainShare, feed, garlicSick, turn } from "../events/vampire/blood.js";
import { keyOf, lieDown, occupiedBy, partsOf, resting } from "../events/vampire/coffin.js";
import { behind, lay, shadowStep, VAMPIRE, wake } from "../events/vampire/mob.js";
import { canLearn, learn, openPath } from "../events/vampire/path.js";
import { bloodOf, isVampire, levelFor, of, phase, setVampireMode, total, vampireMode } from "../events/vampire/state.js";
import { wandererOffers } from "../events/vampire/trade.js";
import { closeLids, GUARD, refusal } from "../events/vampire/villages.js";
import { clock, life, listen, rewind, tap } from "./lib/ereignisse.js";
import { answers, probe } from "./lib/probe.js";

probe("Vampir: Blut", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const before = world.getAbsoluteTime(), heard = listen("feat"), mode = vampireMode();
  emit("world_ready", { mode: "vampire", hardcore: false, vampire: true });
  ok(vampireMode(), "Modus der Welt");
  equal([total(5), total(10), total(15), levelFor(24), levelFor(25)], [350, 2325, 7175, 1, 2], "Blutstufen");
  await clock(18000, wait);
  // vom Vampir getötet: Er kehrt als einer von ihnen zurück
  const killer = dimension.spawnEntity(VAMPIRE, { x: at.x + 8.5, y: at.y, z: at.z + 0.5 });
  await wait(2);
  killer.addEffect("slowness", 400, { amplifier: 10, showParticles: false });
  me.applyDamage(500, { cause: "entityAttack", damagingEntity: killer });
  await wait(5);
  if (life(me).currentValue <= 0) await act("respawn");
  await wait(45);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  equal([isVampire(me), me.hasTag("kaw_vampire"), of(me).fresh, heard.includes("hero/vampire")], [true, true, false, true], "verwandelt");
  equal([ask("vampire", { player: me }), ask("no_hero_xp", { player: me }), ask("shunned", { player: me })], [true, true, true], "was andere fragen");
  killer.remove();
  // Nacht: stark; jedes Opfer gibt Blut
  await wait(22);
  ok(stat(me, "speed") > 0.119, `nachts schneller: ${stat(me, "speed")}`);
  ok((me.getEffect("night_vision")?.duration ?? 0) > 100, "sieht im Dunkeln");
  const slay = async (id, much = 1) => {
    const prey = dimension.spawnEntity(id, { x: at.x + 5.5, y: at.y, z: at.z + 5.5 });
    await wait(2);
    const had = bloodOf(me);
    prey.applyDamage(5000, { cause: "entityAttack", damagingEntity: me });
    await wait(2);
    equal(bloodOf(me) - had, much, `Blut von ${id}`);
  };
  // (wer eben gestorben ist, schlägt zwei Minuten lang um vier Punkte schwächer: hero/rules/hardness.js)
  const plain = stat(me, "attack");
  await slay("minecraft:cow");
  await slay("kingdomsatwar:villager", 2);
  equal([Math.round((stat(me, "attack") - plain) * 1000), Math.round(drainShare(me) * 100)], [Math.round(bloodDamage(3) * 1000), 6], "drei Punkte Blut");
  // Tag: schwach, und die Sonne brennt – im Schatten nicht
  const target = dimension.spawnEntity("minecraft:iron_golem", { x: at.x - 6.5, y: at.y, z: at.z - 6.5 });
  const hit = async () => {
    life(target).resetToMaxValue();
    await wait(12);
    const full = life(target).currentValue;
    target.applyDamage(8, { cause: "entityAttack", damagingEntity: me });
    await wait(1);
    return full - life(target).currentValue;
  };
  of(me).blood = [];
  await wait(21);
  const night = await hit();
  await clock(6000, wait);
  await wait(21);
  const day = await hit(), weak = stat(me, "attack");
  ok(Math.abs((night - weak) / (day - weak) - 1.25 / 0.75) < 0.02, `Tag und Nacht: ${night} zu ${day} (Schwäche ${weak})`);
  target.remove();
  life(me).resetToMaxValue();
  const hp = life(me).currentValue;
  await wait(21);
  equal([phase(me), hp - life(me).currentValue], ["day", 1], "die Sonne brennt");
  dimension.setBlockType({ x: at.x, y: at.y + 4, z: at.z }, "minecraft:stone");
  life(me).resetToMaxValue();
  await wait(22);
  equal(life(me).currentValue, life(me).effectiveMax, "Schatten schützt");
  // der Blutpfad
  feed(me, 20);
  equal([bloodOf(me), heard.includes("hero/bloodlust")], [20, true], "Blutrausch");
  feed(me, 5);
  equal([levelFor(of(me).essence), canLearn(me, "sunskin"), canLearn(me, "life_drain")], [2, true, false], "Blutstufe zwei");
  answers(me, [1, 0, undefined]);
  await openPath(me);
  equal([of(me).ranks.sunskin, heard.includes("hero/blood_skill")], [1, true], "Sonnenhaut gelernt");
  ok(learn(me, "bloodthirst") && !learn(me, "bloodthirst"), "zwei Punkte, nicht drei");
  // Knoblauch
  garlicSick(me);
  ok(me.getEffect("nausea") && me.getEffect("weakness"), "Knoblauch");
  for (const id of ["nausea", "weakness", "hunger"]) me.removeEffect(id);
  dimension.setBlockType({ x: at.x, y: at.y + 4, z: at.z }, "minecraft:air");
  // Phiole
  of(me).blood = [];
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("kingdomsatwar:blood_vial"));
  await act("use", 0);
  await wait(45);
  equal(bloodOf(me), 3, "Blutphiole");
  cure(me);
  equal([isVampire(me), stat(me, "speed")], [false, 0], "wieder ein Mensch");
  setVampireMode(mode);
  await rewind(before, wait);
}, { seconds: 40 });

probe("Vampir: Gestalt", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const before = world.getAbsoluteTime(), heard = listen("feat");
  turn(me);
  await clock(18000, wait);
  ok(!transform(me), "ohne Blut keine Fledermaus");
  feed(me, 3);
  ok(transform(me), "verwandelt sich nicht");
  await wait(20);
  const bat = me.getComponent("minecraft:riding")?.entityRidingOn;
  equal([isBat(me), bat?.typeId, bloodOf(me), heard.includes("hero/bat")], [true, "kingdomsatwar:vampire_bat", 2, true], "Fledermaus");
  ok(me.getHeadLocation().y - bat.location.y < 1, `der Kopf ist ${(me.getHeadLocation().y - bat.location.y).toFixed(2)} über der Fledermaus`);
  // wehrlos, und das Fliegen kostet Blut
  const cow = dimension.spawnEntity("minecraft:cow", { x: at.x + 1.5, y: at.y, z: at.z + 1.5 });
  await wait(2);
  await act("attack", cow.id);
  await wait(3);
  equal(life(cow).currentValue, life(cow).effectiveMax, "eine Fledermaus schlägt nicht");
  of(me).bat.drain = gameTime();
  await wait(8);
  equal(bloodOf(me), 1, "nächster Tropfen");
  // ein Treffer zählt doppelt und holt sie zurück
  life(me).resetToMaxValue();
  me.applyDamage(2, { cause: "magic" });
  await wait(6);
  equal([life(me).effectiveMax - life(me).currentValue, isBat(me), dimension.getEntities({ type: "kingdomsatwar:vampire_bat" }).length], [4, false, 0], "Treffer");
  ok(!transform(me), "die Gestalt sammelt sich noch");
  await wait(42);
  ok(transform(me), "zweites Mal");
  await wait(20);
  await clock(6000, wait);
  await wait(12);
  ok(!isBat(me), "die Sonne zwingt ihn zurück");
  revert(me, "gone");
  // der Sarg: Am Tag schläft er, dann bricht die Nacht herein
  const spot = { x: at.x + 3, y: at.y, z: at.z + 3 };
  me.teleport({ x: at.x + 2.5, y: at.y, z: at.z + 1.5 });
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("kingdomsatwar:coffin"));
  await act("useOnBlock", 0, { ...spot, y: at.y - 1 }, "Up");
  await wait(4);
  const half = dimension.getBlock(spot);
  if (!ok(half.typeId === "kingdomsatwar:coffin", `Sarg gesetzt: ${half.typeId}`)) return;
  const parts = partsOf(half);
  equal([dimension.getBlock(parts.head)?.typeId, dimension.getBlock(parts.foot)?.typeId], ["kingdomsatwar:coffin", "kingdomsatwar:coffin"], "Kopf- und Fußteil");
  ok(lieDown(me, half), "legt sich nicht hinein");
  equal(dimension.getBlock(parts.head).permutation.getState("kaw:occupied"), true, "der Deckel schließt sich");
  for (let i = 0; i < 14 && resting(me); i++) await wait(10);
  equal([resting(me), Math.floor(world.getTimeOfDay() / 100), heard.includes("hero/coffin"), dimension.getBlock(parts.head).permutation.getState("kaw:occupied")], [false, 130, true, false], "die Nacht bricht herein");
  ok(!lieDown(me, dimension.getBlock(spot)), "nachts keine Ruhe");
  // ein Vampir schläft darin, bis man auf den Sarg schlägt
  const guest = dimension.spawnEntity(VAMPIRE, { x: at.x + 6.5, y: at.y, z: at.z + 6.5 });
  guest.nameTag = "Vlad";
  await wait(6);
  ok(life(guest).effectiveMax >= 66, `doppeltes Leben: ${life(guest).effectiveMax}`);
  life(guest).setCurrentValue(life(guest).effectiveMax / 2);
  const key = `${parts.head.x},${parts.head.y},${parts.head.z}`;
  lay(guest, { coffin: key });
  equal([guest.isValid, occupiedBy.get(key)], [false, "Vlad"], "der Vampir schläft");
  const woken = wake(key, me);
  await wait(3);
  equal([woken?.nameTag, occupiedBy.has(key)], ["Vlad", false], "geweckt");
  await wait(6);
  const share = woken?.isValid ? life(woken).currentValue / life(woken).effectiveMax : 0;
  ok(share > 0.4 && share < 0.65, `er ist noch so verwundet wie zuvor (${share.toFixed(2)} seines Lebens)`);
  woken?.remove();
  cure(me);
  await rewind(before, wait);
}, { seconds: 45 });

probe("Vampir: Jagd", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const before = world.getAbsoluteTime();
  await clock(18000, wait);
  const vampire = dimension.spawnEntity(VAMPIRE, { x: at.x + 9.5, y: at.y, z: at.z + 0.5 });
  await wait(3);
  ok(behind(me), "kein Platz hinter ihm");
  life(vampire).setCurrentValue(10);
  life(me).resetToMaxValue();
  ok(shadowStep(vampire, me), "kein Schattenschritt");
  await wait(18);
  const far = Math.hypot(vampire.location.x - me.location.x, vampire.location.z - me.location.z);
  ok(far < 3.5, `steht ${far.toFixed(1)} Blöcke entfernt`);
  ok(life(me).currentValue < life(me).effectiveMax && life(vampire).currentValue > 10, `Biss: ${life(me).currentValue}, er hat ${life(vampire).currentValue}`);
  // Er lässt seinesgleichen in Ruhe
  turn(me);
  life(me).resetToMaxValue();
  await wait(20);
  life(me).resetToMaxValue();
  const hp = life(me).currentValue;
  await wait(50);
  equal(life(me).currentValue, hp, "greift einen Vampir an");
  // Handel
  equal([wandererOffers(3)[0].get, wandererOffers(3)[0].pay], [["kingdomsatwar:blood_vial", 1], 32], "Angebot");
  equal([0, 1, 2].map(seed => goods(wandererOffers(seed)[2].get).localizationKey), ["%potion.invisibility.name", "%potion.damageBoost.name", "%potion.heal.name"], "Tränke");
  // (32 mal Härte; wie viele auf einmal, fragt das Fenster nur, wenn das Geld für mehr reicht)
  me.getComponent("minecraft:inventory").container.addItem(new ItemStack("kingdomsatwar:silver_coin", 6));
  answers(me, [0, "kaw.trade.bye"]);
  vampire.teleport({ x: at.x + 2.5, y: at.y, z: at.z + 0.5 });
  await wait(2);
  await tap(act, vampire);
  await wait(5);
  equal([count(me, "kingdomsatwar:blood_vial"), coins(me)], [1, 6], "Blutphiole gekauft");
  vampire.remove();
  cure(me);
  await rewind(before, wait);
}, { seconds: 25 });

// (Dass die Absage das Antippen aufhält, lässt sich nicht nachstellen: Simulierte Spieler lösen `playerInteractWithEntity` nicht aus.)
probe("Vampir: Dörfer", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  const before = world.getAbsoluteTime(), mode = vampireMode(), alarms = [];
  on("village_alarm", alarm => alarms.push(alarm.vampires ? "Vampirdorf" : "Dorf"));
  setVampireMode(true);
  await clock(18000, wait);
  me.addEffect("resistance", 1200, { amplifier: 3 });
  // aufgestellt wie von den Bauwerken
  const folk = (id, dx, dz, village, occasion) => {
    const entity = dimension.spawnEntity(id, { x: at.x + dx + 0.5, y: at.y, z: at.z + dz + 0.5 });
    emit("person_placed", { entity, place: { kind: village, dimension }, occasion, details: {} });
    return entity;
  };
  const baker = folk("kingdomsatwar:villager", 5, 0, "village_timber", "beruf:baker"), guardian = folk("kingdomsatwar:swordsman", 9, 4, "village_timber", "wache");
  await wait(30);
  equal([alarms, guardian.hasTag(GUARD), baker.hasTag("kaw_vampire"), refusal(baker, me)], [[], true, false, undefined], "ein Mensch im Dorf");
  const priest = dimension.spawnEntity("kingdomsatwar:priest", { x: at.x + 2.5, y: at.y, z: at.z + 0.5 });
  await wait(3);
  equal(refusal(priest, me), undefined, "der Priester spricht mit ihm");
  turn(me);
  life(me).resetToMaxValue();
  for (let i = 0; i < 12 && !alarms.length; i++) await wait(5);
  equal([alarms[0], refusal(baker, me)], ["Dorf", "message.kingdomsatwar.villager.vampire"], "ein Vampir im Dorf");
  ok(life(guardian).currentValue > life(guardian).effectiveMax - 0.1, `der Stups tut der Wache weh: ${life(guardian).currentValue}`);
  equal(refusal(priest, me), "message.kingdomsatwar.priest.vampire", "mit einem Vampir spricht er nicht");
  priest.remove();
  const hurtBy = async who => {
    life(me).resetToMaxValue();
    const full = life(me).currentValue;
    for (let i = 0; i < 24 && life(me).currentValue >= full; i++) await wait(5);
    return ok(life(me).currentValue < full, `${who} greift nicht an`);
  };
  await hurtBy("die Wache");
  guardian.remove();
  baker.remove();
  // der Eisengolem des Dorfs
  const farmer = folk("kingdomsatwar:villager", 5, 0, "village_clay", "beruf:farmer"), golem = dimension.spawnEntity("minecraft:iron_golem", { x: at.x - 7.5, y: at.y, z: at.z + 0.5 });
  await wait(30);
  await hurtBy("der Eisengolem");
  golem.remove();
  farmer.remove();
  // im Vampirdorf ist es umgekehrt
  alarms.length = 0;
  const count = folk("kingdomsatwar:villager", 4, 0, "village_vampire", "beruf:mason");
  await wait(30);
  equal([alarms, count.hasTag("kaw_vampire"), count.getProperty("kingdomsatwar:vampire"), refusal(count, me)], [[], true, 1, undefined], "ein Vampir im Vampirdorf");
  cure(me);
  for (let i = 0; i < 12 && !alarms.length; i++) await wait(5);
  equal([alarms[0], refusal(count, me)], ["Vampirdorf", "message.kingdomsatwar.villager.human"], "ein Mensch im Vampirdorf");
  // am Tag schließt sich über ihm der Deckel seines Sargs
  const spot = { x: at.x - 6, y: at.y, z: at.z - 6 };
  dimension.setBlockPermutation(spot, BlockPermutation.resolve("kingdomsatwar:coffin", { "minecraft:cardinal_direction": "north", "minecraft:multi_block_part": 0 }));
  await wait(2);
  const parts = partsOf(dimension.getBlock(spot)), shut = () => dimension.getBlock(spot)?.permutation.getState("kaw:occupied");
  if (dimension.getBlock(parts.head)?.typeId !== "kingdomsatwar:coffin") dimension.setBlockPermutation(parts.head, BlockPermutation.resolve("kingdomsatwar:coffin", { "minecraft:cardinal_direction": "north", "minecraft:multi_block_part": 1 }));
  count.nameTag = "Mircea";
  count.addEffect("slowness", 600, { amplifier: 10, showParticles: false });
  count.teleport({ x: spot.x + 0.5, y: spot.y + 0.2, z: spot.z + 0.5 });
  closeLids();
  equal([shut(), occupiedBy.get(keyOf(parts.head))], [true, "Mircea"], "der Deckel schließt sich");
  count.teleport({ x: at.x + 4.5, y: at.y, z: at.z + 0.5 });
  closeLids();
  equal([shut(), occupiedBy.size], [false, 0], "und öffnet sich wieder");
  setVampireMode(mode);
  await rewind(before, wait);
}, { seconds: 45 });

// Vampire meiden, wer nach Knoblauch riecht. Das Merkmal dafür hat nur er: ohne Knoblauch zu keiner Sekunde, mit ihm ohne Unterbrechung, und sie erfahren es einmal.
probe("Vampir: Knoblauch", async ({ equal, player, wait }) => {
  const { me } = await player(), smells = [], told = [];
  on("garlic", ({ player }) => player.id === me.id && told.push(1));
  for (let i = 0; i < 4; i++, await wait(20)) smells.push(me.hasTag("kaw_garlic"));
  give(me, "garlic_breath", 90);
  await wait(21);
  for (let i = 0; i < 3; i++, await wait(20)) smells.push(me.hasTag("kaw_garlic"));
  await wait(50);
  equal([smells, told.length, me.hasTag("kaw_garlic")], [[false, false, false, false, true, true, true], 1, false], "Knoblauchgeruch");
}, { seconds: 20 });
