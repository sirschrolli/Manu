// Der Priester in der Dorfkapelle (Java: curse/PriestEntity, curse/Curses.visit): Er heißt „Priester Anselm“ oder „Priesterin Hilda“, spricht ruhig und tief,
// niemand kann ihm etwas anhaben, er kehrt an seinen Platz zurück – und in einem Dorf, das seinen vor Fassung 1.0.5 verloren hat, steht bald wieder einer.
import { Dimension, ItemStack, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { total } from "../core/coins.js";
import { curse } from "../craft/curses.js";
import { curseOf } from "../craft/pieces.js";
import { TITLES } from "../data/town_goods.js";
import { place, titleOf } from "../town/keepers.js";
import { probe } from "./lib/probe.js";

const PRIEST = "kingdomsatwar:priest";
const heard = [];
/** Hört mit, was erklingt – nur solange die Probe läuft. */
const listening = run => async test => {
  const { playSound } = Dimension.prototype;
  Dimension.prototype.playSound = function (id, at, options) {
    heard.push({ id, at, ...options });
    return playSound.call(this, id, at, options);
  };
  try {
    await run(test);
  } finally {
    Dimension.prototype.playSound = playSound;
  }
};
const voice = (woman, sort) => heard.filter(h => h.id === `kaw.entity.human_${woman ? "female" : "male"}.${sort}`);

probe("Priester", listening(async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container, life = e => e.getComponent("minecraft:health").currentValue;
  const stand = { x: at.x + 0.5, y: at.y, z: at.z + 3.5 };
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  ok(TITLES.priest?.flat().every(Boolean), `seine Titel: ${JSON.stringify(TITLES.priest)}`);
  for (const look of [0, 2]) {
    const priest = dimension.spawnEntity(PRIEST, stand), woman = look === 2;
    await wait(5);
    place(priest, { variant: look, home: { x: at.x, y: at.y, z: at.z + 3 }, yaw: 180, name: woman ? "Hilda" : "Anselm" });
    const names = TITLES.priest[woman ? 1 : 0].map(title => title.replace("%s", woman ? "Hilda" : "Anselm"));
    ok(priest.nameTag.startsWith("§6") && names.includes(titleOf(priest)), `golden über ihm: „${priest.nameTag}“, einer von ${names}`);

    // Grüßen, spüren, ablehnen, lösen
    const talk = async stack => {
      bag.clearAll();
      if (stack) bag.setItem(0, stack);
      me.selectedSlotIndex = 0;
      heard.length = 0;
      await act("lookAtEntity", priest.id);
      await act("interactEntity", priest.id);
      await wait(6);
    };
    await talk();
    equal([voice(woman, "ambient").length, voice(woman, "no").length], [1, 0], `${titleOf(priest)} brummt zum Gruß`);
    const [greeting] = voice(woman, "ambient");
    ok(greeting && greeting.volume === 0.6 && greeting.pitch >= (woman ? 0.95 : 0.9) && greeting.pitch <= (woman ? 1.01 : 0.96), `leise und tief: ${JSON.stringify(greeting)}`);
    const sword = curse(new ItemStack("minecraft:iron_sword"), "hunger");
    await talk(sword);
    equal([voice(woman, "no").length, curseOf(bag.getItem(0))?.lifted ?? false], [1, false], "ohne Münzen schüttelt er den Kopf");
    bag.setItem(3, new ItemStack("kingdomsatwar:gold_coin", 2));
    heard.length = 0;
    await act("interactEntity", priest.id);
    await wait(6);
    equal([curseOf(bag.getItem(0))?.lifted, total(me)], [true, 81], "für ein Gold löst er den Fluch");
    ok(["block.bell.hit", "particle.soul_escape", "chime.amethyst_block"].every(id => heard.some(h => h.id === id)), `Glocke, Seele und Kristall: ${heard.map(h => h.id)}`);

    // Unverwundbar: Schläge, Feuer, Explosion; nur ein Schöpfer kann ihm etwas anhaben
    heard.length = 0;
    priest.applyDamage(50, { cause: "entityAttack", damagingEntity: me });
    await wait(4);
    equal([life(priest), voice(woman, "no").length], [20, 1], "wer ihn schlägt, hört nur sein „hm-hm“");
    for (const cause of ["fire", "entityExplosion", "fall", "drowning"]) priest.applyDamage(50, { cause });
    await wait(4);
    ok(priest.isValid && life(priest) === 20, "auch Feuer, Explosion, Sturz und Wasser lassen ihn stehen");

    // Fortgeschoben kehrt er um
    priest.teleport({ x: stand.x + 5, y: stand.y, z: stand.z });
    const off = () => Math.hypot(priest.location.x - stand.x, priest.location.z - stand.z);
    for (let i = 0; i < 30 && off() > 1.3; i++) await wait(20);
    ok(off() <= 1.3, `er ist wieder an seinem Platz (${off().toFixed(1)} Blöcke daneben)`);
    me.setGameMode("Creative");
    priest.applyDamage(50, { cause: "entityAttack", damagingEntity: me });
    await wait(4);
    ok(!priest.isValid || life(priest) < 20, "ein Schöpfer kann ihn fortschaffen");
    me.setGameMode("Survival");
    if (priest.isValid) priest.remove();
    await wait(25);
  }
  bag.clearAll();

  // Ein Dorf ohne Priester (vor 1.0.5 gestorben) bekommt wieder einen, aber nie zwei
  const priests = () => dimension.getEntities({ type: PRIEST, location: at, maxDistance: 40 });
  for (const old of priests()) old.remove();
  const village = { id: "overworld/900,900", kind: "village_timber", ...at, entry: { s: 3 }, data: {}, turn: 0, dimension, people: () => [
    { id: PRIEST, ...stand, occasion: "bewohner", details: { home: { x: at.x, y: at.y, z: at.z + 3 }, variant: 1, yaw: 90 }, high: false }] };
  const enter = place => emit("place_entered", { player: me, id: "village_probe", first: false, place });   // (der Name hält den Gildenherold fern)
  enter(village);
  enter(village);
  for (let i = 0; i < 20 && !priests().length; i++) await wait(20);
  await wait(200);
  equal(priests().length, 1, "wer das Dorf betritt, trifft wieder einen Priester an");
  ok(priests()[0]?.nameTag.startsWith("§6"), `auch er hat einen Namen: ${priests()[0]?.nameTag}`);
  enter(village);
  await wait(200);
  equal(priests().length, 1, "beim nächsten Besuch kommt kein zweiter");
  priests().forEach(old => old.remove());
  enter({ ...village, data: { priest: false } });
  await wait(200);
  equal(priests().length, 0, "hat ihn ein Schöpfer fortgeschafft, bleibt er fort");
}), { seconds: 180 });
