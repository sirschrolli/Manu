// Die Angel hakt an allem fest, was sie im Flug trifft, und wer einholt, reißt es heran (Java: FishingHook.hookedIn, pullEntity). Dazu die Klänge, die Java hat: Fass, Räucherkammer, Beutel.
import { ItemStack } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { soundId } from "../core/sounds.js";
import { castOf, reelIn, useRod } from "../fishing/cast.js";
import { contents, takeFish } from "../fishing/bag.js";
import { find } from "../fishing/kinds.js";
import { fishStack } from "../fishing/stack.js";
import { dist } from "../core/vec.js";

/** Wie abgenutzt die Rute ist (festhalten: Mit dem Stapel verschwinden auch seine Bausteine). */
function wear(me) {
  const rod = me.getComponent("minecraft:inventory").container.getItem(0), state = rod?.getComponent("minecraft:durability");
  return state && [rod.typeId, state.damage][1];
}

probe("angelhaken", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container;
  me.selectedSlotIndex = 0;
  const fresh = () => bag.setItem(0, new ItemStack("minecraft:fishing_rod"));
  /** Wirft nach einer Stelle und wartet, bis der Haken nicht mehr fliegt. */
  const cast = async spot => {
    await act("lookAt", spot);
    useRod(me);
    for (let i = 0; i < 60 && castOf(me)?.state === "fly"; i++) await wait(1);
    return castOf(me);
  };
  const spawn = (type, dx) => dimension.spawnEntity(type, { x: at.x + dx + 0.5, y: at.y, z: at.z + 0.5 });

  // Ein Tier
  fresh();
  const cow = spawn("minecraft:cow", 5);
  await wait(3);
  let hook = await cast({ x: cow.location.x, y: cow.location.y + 1, z: cow.location.z });
  equal([hook?.state, hook?.prey?.id === cow.id], ["held", true], "hakt an der Kuh fest");
  cow.teleport({ x: at.x + 9.5, y: at.y, z: at.z + 0.5 });
  await wait(3);
  ok(hook.hook.isValid && dist(hook.hook.location, { ...cow.location, y: cow.location.y + 1.1 }) < 1, `der Haken geht mit (${JSON.stringify(hook.hook.location)}, Kuh ${JSON.stringify(cow.location)})`);
  let before = dist(cow.location, me.location);
  useRod(me);
  await wait(12);
  ok(before - dist(cow.location, me.location) > 1, `herangerissen: vorher ${before.toFixed(1)}, jetzt ${dist(cow.location, me.location).toFixed(1)}`);
  equal([wear(me), castOf(me) ?? null], [5, null], "das kostet die Rute fünf Punkte, und der Haken ist eingeholt");
  // stirbt es am Haken, fällt der herab
  fresh();
  cow.teleport({ x: at.x + 5.5, y: at.y, z: at.z + 0.5 });
  await wait(4);
  hook = await cast({ x: cow.location.x, y: cow.location.y + 1, z: cow.location.z });
  equal(hook?.state, "held", "noch einmal");
  cow.remove();
  for (let i = 0; i < 40 && castOf(me)?.state !== "rest"; i++) await wait(1);
  equal(castOf(me)?.state, "rest", "ohne Beute liegt er am Boden");
  useRod(me);
  await wait(2);
  equal(wear(me), 2, "vom Boden aufgelesen: zwei Punkte");
  await wait(10);

  // Was am Boden liegt
  fresh();
  const gold = dimension.spawnItem(new ItemStack("minecraft:gold_block", 3), { x: at.x + 5.5, y: at.y + 0.2, z: at.z + 0.5 });
  gold.clearVelocity();
  await wait(5);
  for (const above of [0.3, 0, 0.5]) {                                  // (es ist klein: notfalls noch einmal)
    hook = await cast({ x: gold.location.x, y: gold.location.y + above, z: gold.location.z });
    if (hook?.state === "held") break;
    if (hook) reelIn(hook, true);
  }
  equal([hook?.state, hook?.prey?.typeId], ["held", "minecraft:item"], `hakt am Gegenstand (${hook?.state} ${JSON.stringify(hook?.at)}, er liegt bei ${JSON.stringify(gold.isValid && gold.location)})`);
  before = dist(gold.location, me.location);
  useRod(me);
  await wait(12);
  ok(!gold.isValid || before - dist(gold.location, me.location) > 0.8, "auch er kommt heran");
  equal(wear(me), 3, "drei Punkte");

  // Ein Mitspieler: Er rutscht heran und nimmt keinen Schaden
  fresh();
  const other = (await player({ name: "Hakenfreund", at: { x: at.x + 5.5, y: at.y, z: at.z + 0.5 } })).me;
  await wait(10);
  hook = await cast({ x: other.location.x, y: other.location.y + 1.2, z: other.location.z });
  equal([hook?.state, hook?.prey?.id === other.id], ["held", true], "hakt am Mitspieler");
  before = dist(other.location, me.location);
  const hearts = other.getComponent("minecraft:health").currentValue;
  useRod(me);
  await wait(12);
  ok(before - dist(other.location, me.location) > 0.5, `Mitspieler herangezogen: ${before.toFixed(1)} auf ${dist(other.location, me.location).toFixed(1)}`);
  equal(other.getComponent("minecraft:health").currentValue, hearts, "ohne Schaden");
  other.teleport({ x: at.x - 8, y: at.y, z: at.z });

  // Ein Boot; und nie das eigene Reittier
  fresh();
  const boat = spawn("minecraft:boat", 5);
  await wait(5);
  hook = await cast({ x: boat.location.x, y: boat.location.y + 0.9, z: boat.location.z });
  equal(hook?.prey?.typeId, "minecraft:boat", "hakt am Boot");
  if (hook) reelIn(hook, true);
  boat.remove();
  const horse = dimension.spawnEntity("minecraft:horse", me.location);
  horse.getComponent("minecraft:tameable")?.tame(me);
  for (let i = 0; i < 40 && !horse.getComponent("minecraft:rideable"); i++) await wait(1);          // (gezähmt trägt es erst ein paar Ticks später)
  ok(horse.getComponent("minecraft:rideable")?.addRider(me), "sitzt auf");
  await wait(5);
  hook = await cast({ x: at.x + 9, y: at.y + 1, z: at.z + 0.5 });
  ok(hook && hook.prey?.id !== horse.id, `das eigene Pferd bleibt verschont (${hook?.state} ${hook?.prey?.typeId})`);
  if (hook) reelIn(hook, true);
  horse.remove();
  await wait(3);
}, { seconds: 90 });

probe("fischverkauf", async ({ ok, equal, player }) => {
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container, rare = ["pike", "sturgeon", "catfish"].map(find);
  const rarity = rare[0].rarity, same = rare.filter(fish => fish.rarity === rarity).map(fish => fish.id), [many, one] = same;
  ok(!!one, `zwei Arten derselben Seltenheit: ${same}`);
  const stack = new ItemStack("kingdomsatwar:fish_bag");
  stack.setDynamicProperty("kaw:bag", JSON.stringify({ level: 0, fish: { [one]: 1, [many]: 5 } }));
  bag.setItem(3, stack);
  bag.setItem(4, fishStack(many, 2));
  ok(takeFish(me, rarity, 3), "drei verkauft");
  equal([contents(bag.getItem(3)).fish, bag.getItem(4)?.typeId], [{ [one]: 1, [many]: 4 }, undefined], "erst die losen, dann die häufigste Art: Das Einzelstück bleibt im Beutel");
  ok(takeFish(me, rarity, 5) && !Object.keys(contents(bag.getItem(3)).fish).length, "zuletzt alle");
});

probe("deckel", ({ equal }) => {
  // (Ein Probenspieler öffnet kein Fach: Hier zählt, dass die Kennungen stimmen, die Deckel, Flaschen, Fallen und Beutel spielen)
  const names = { "block.wooden_trapdoor.open": "open.wooden_trapdoor", CROP_PLANTED: "block.sweet_berry_bush.place", BUCKET_FILL_LAVA: "bucket.fill_lava", BUCKET_EMPTY_LAVA: "bucket.empty_lava", LAVA_POP: "liquid.lavapop",
    CHORUS_FRUIT_TELEPORT: "mob.endermen.portal", AMETHYST_BLOCK_RESONATE: "resonate.amethyst_block", BUBBLE_COLUMN_UPWARDS_INSIDE: "bubble.upinside" };
  for (const same of ["block.barrel.open", "block.barrel.close", "bottle.fill", "bottle.empty", "bundle.insert", "bundle.insert_fail", "bundle.remove_one", "bundle.drop_contents", "close.iron_trapdoor"]) names[same] = same;
  equal(Object.keys(names).map(soundId), Object.values(names), "Klänge");
});
