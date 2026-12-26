// Der Talentbaum abseits des Kampfs: Abbauen, Fällen, Ernten, Wachstum, Essen, Tränke, Erfahrungskugeln, Bretter, Zwillinge.
import { BlockPermutation, ItemStack, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { ripen } from "../hero/rules/breeding.js";
import { hero } from "../hero/state.js";
import { grow } from "../hero/nature.js";
import { bag, blessed, enchanted, fill, hold, items, life, sweepUp, teach } from "./lib/hero.js";
import { probe } from "./lib/probe.js";

const round = (n, d = 2) => Math.round(n * 10 ** d) / 10 ** d;
const amount = (stacks, id) => stacks.filter(s => s.typeId === id).reduce((n, s) => n + s.amount, 0);

probe("Held: Abbauen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const set = (x, y, z, id, states) => dimension.setBlockPermutation({ x: at.x + x, y: at.y + y, z: at.z + z }, BlockPermutation.resolve(id, states));
  const type = (x, y, z) => dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + z }).typeId;
  /** Baut den Block vor ihm ab, wie ein Spieler. */
  const dig = async (x, y, z, stack) => {
    const spot = { x: at.x + x, y: at.y + y, z: at.z + z };
    hold(me, stack);
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { facingLocation: { x: spot.x + 0.5, y: spot.y + 0.5, z: spot.z + 0.5 } });
    await wait(5);
    await act("breakBlock", spot);
    for (let i = 0; i < 100 && dimension.getBlock(spot).typeId !== "minecraft:air"; i++) await wait(1);
    await wait(12);
  };
  const lying = () => {
    const stacks = items(dimension, at, 14);
    sweepUp(dimension, at);
    // was er schon aufgehoben hat, zählt mit (nur das Werkzeug nicht)
    for (let i = 0; i < bag(me).size; i++) {
      const stack = bag(me).getItem(i);
      if (stack && !stack.hasTag("minecraft:is_tool")) stacks.push(stack);
    }
    bag(me).clearAll();
    return stacks;
  };
  // Erzader: sechs Kohle hängen zusammen
  for (const [x, y, z] of [[1, 0, 2], [1, 1, 2], [2, 1, 3], [2, 0, 3], [3, 0, 4], [3, 1, 4]]) set(x, y, z, "minecraft:coal_ore");
  teach(me, { ore_vein: 1 }, 400);
  const before = hero(me).xp;
  await dig(1, 0, 2, new ItemStack("minecraft:iron_pickaxe"));
  equal([type(1, 1, 2), type(3, 1, 4)], ["minecraft:air", "minecraft:air"], "Erzader nimmt alle mit");
  equal(hero(me).xp - before, 6, "Heldenerfahrung für jedes Erz");
  equal(amount(lying(), "minecraft:coal"), 6, "sechs Kohle");
  // Meisterschaft: mitunter ein zweites Erz (hier mit 80 Punkten 30 %, bei sechzehn Erzen so gut wie sicher eines)
  for (let i = 0; i < 16; i++) set(1 + (i % 4), Math.floor(i / 4), 2, "minecraft:coal_ore");
  teach(me, { ore_vein: 1, mining: 20, mining_mastery: 20, mining_grand: 40 });
  await dig(1, 0, 2, new ItemStack("minecraft:iron_pickaxe"));
  const coal = amount(lying(), "minecraft:coal");
  ok(coal > 16 && coal < 32, `mehr Kohle als Erze: ${coal} aus 16`);
  // Behutsamkeit: Erzblöcke, keine Erfahrung
  for (let i = 0; i < 4; i++) set(1 + i, 0, 2, "minecraft:coal_ore");
  const still = hero(me).xp;
  await dig(1, 0, 2, enchanted("minecraft:diamond_pickaxe", "silk_touch", 1));
  equal([amount(lying(), "minecraft:coal_ore"), hero(me).xp - still], [4, 0], "Behutsamkeit: vier Erzblöcke, keine Erfahrung");
  // Baumfäller, Förster und Neues Grün: ein gewachsener Baum
  set(1, -1, 2, "minecraft:grass_block");
  for (let y = 0; y < 5; y++) set(1, y, 2, "minecraft:oak_log");
  for (const [x, z] of [[0, 2], [2, 2], [1, 3]]) set(x, 4, z, "minecraft:oak_leaves", { persistent_bit: false });
  teach(me, { timber: 1, regrowth: 1, forester: 10 });
  await dig(1, 0, 2, new ItemStack("minecraft:iron_axe"));
  equal([1, 2, 3, 4].map(y => type(1, y, 2)), Array(4).fill("minecraft:air"), "Baumfäller fällt den ganzen Baum");
  await wait(15);
  equal(type(1, 0, 2), "minecraft:oak_sapling", "Neues Grün: am Fuß keimt ein Setzling");
  ok(amount(lying(), "minecraft:oak_log") >= 5, "fünf Stämme");
  set(1, 0, 2, "minecraft:air");
  // ein Haus (gesetztes Laub) bleibt stehen
  for (let y = 0; y < 3; y++) set(1, y, 2, "minecraft:oak_log");
  set(2, 2, 2, "minecraft:oak_leaves", { persistent_bit: true });
  for (const [x, z] of [[0, 2], [2, 2], [1, 3]]) if (x !== 2) set(x, 4, z, "minecraft:air");
  set(2, 4, 2, "minecraft:air");
  await dig(1, 0, 2, new ItemStack("minecraft:iron_axe"));
  equal(type(1, 1, 2), "minecraft:oak_log", "ein Haus bleibt stehen");
  for (let y = 0; y < 5; y++) for (let x = 0; x < 3; x++) for (let z = 2; z < 4; z++) set(x, y, z, "minecraft:air");
  lying();
  // Felsbrecher: drei mal drei
  for (let x = 0; x < 3; x++) for (let y = 0; y < 3; y++) set(x, y, 2, "minecraft:stone");
  set(0, 2, 2, "minecraft:obsidian");
  teach(me, { rock_breaker: 1 });
  await dig(1, 1, 2, new ItemStack("minecraft:diamond_pickaxe"));
  equal([type(0, 0, 2), type(2, 2, 2), type(0, 2, 2)], ["minecraft:air", "minecraft:air", "minecraft:obsidian"], "Felsbrecher: drei mal drei, Obsidian bleibt");
  equal(amount(lying(), "minecraft:cobblestone"), 8, "acht Bruchsteine");
  set(0, 2, 2, "minecraft:air");
  // geduckt nur der eine
  for (let x = 0; x < 3; x++) set(x, 0, 2, "minecraft:stone");
  await act("sneak", true);
  await dig(1, 0, 2, new ItemStack("minecraft:diamond_pickaxe"));
  await act("sneak", false);
  equal(type(0, 0, 2), "minecraft:stone", "geduckt nur der eine Block");
  for (let x = 0; x < 3; x++) set(x, 0, 2, "minecraft:air");
  // Große Ernte, Mehrernte, Goldene Ernte
  for (let x = 0; x < 3; x++) for (let z = 2; z < 5; z++) {
    set(x, -1, z, "minecraft:farmland", { moisturized_amount: 7 });
    set(x, 0, z, "minecraft:wheat", { growth: 7 });
  }
  set(2, 0, 4, "minecraft:wheat", { growth: 2 });
  teach(me, { harvest: 1, farming: 20, farming_mastery: 20, golden_harvest: 1 });
  blessed(me);
  await dig(1, 0, 3, new ItemStack("minecraft:iron_hoe"));
  blessed(me, false);
  await wait(10);
  const field = [];
  for (let x = 0; x < 3; x++) for (let z = 2; z < 5; z++) field.push(dimension.getBlock({ x: at.x + x, y: at.y, z: at.z + z }).permutation);
  const sown = field.filter(p => p.type.id === "minecraft:wheat" && p.getState("growth") < 3).length;
  ok(sown >= 7, `Große Ernte sät neu: ${sown} von 9 Feldern jung`);
  const crop = lying();
  ok(amount(crop, "minecraft:wheat") >= 10, `mehr Weizen als acht Halme: ${amount(crop, "minecraft:wheat")}`);
  ok(amount(crop, "minecraft:gold_nugget") >= 2, "Goldene Ernte: Goldklumpen");
  // Wachstum
  let grown = 0;
  for (let i = 0; i < 100; i++) grown += grow(me, 5);
  ok(grown > 0, `Pflanzen wachsen neben dem Druiden: ${grown}`);
  sweepUp(dimension, at);
}, { seconds: 80 });

probe("Held: Tisch und Stall", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const hunger = me.getComponent("minecraft:player.hunger"), full = me.getComponent("minecraft:player.saturation");
  const consume = async stack => {
    hold(me, stack);
    await wait(3);
    await act("use", me.selectedSlotIndex);
    await wait(42);
    await act("stopUse");
    await wait(2);
  };
  // Kochkunst, Feinschmecker, Festmahl
  teach(me, { cooking: 10, gourmet: 5, feast: 1 });
  me.getComponent("minecraft:health").setCurrentValue(10);
  hunger.setCurrentValue(12);
  full.setCurrentValue(0);
  await consume(new ItemStack("minecraft:bread", 2));
  // Brot: 5 Nahrung, 6 Sättigung; mit zehn Punkten die Hälfte dazu
  ok(full.currentValue > 7.5 && full.currentValue <= 9.01, `Kochkunst: ${round(full.currentValue)} Sättigung statt 6`);
  ok(life(me) >= 12.5, `Feinschmecker heilt: ${life(me)}`);
  ok(me.getEffects().some(e => e.duration > 1100), `Festmahl stärkt: ${JSON.stringify(me.getEffects().map(e => e.typeId))}`);
  for (const effect of me.getEffects()) me.removeEffect(effect.typeId);
  // Trankkunde: anderthalbmal so lange wie bei Minecraft (die Härte der Welt halbiert nur, was andere trinken)
  teach(me, { potion_time: 10 });
  bag(me).clearAll();
  me.runCommand("give @s potion 1 14");
  await wait(3);
  let potion;
  for (let i = 0; i < bag(me).size; i++) potion ??= bag(me).getItem(i)?.typeId === "minecraft:potion" ? bag(me).getItem(i) : undefined;
  bag(me).clearAll();
  await consume(potion);
  const lasting = me.getEffect("speed")?.duration ?? 0;
  ok(lasting > 5300 && lasting <= 5400, `Trankkunde: ${lasting} statt 1800 Ticks`);
  // Belesenheit und Weisheit der Alten
  teach(me, { orb_bonus: 10, ancient_wisdom: 1 });
  await wait(6);
  const xp = me.getTotalXp();
  dimension.spawnXp(me.location, 20);
  for (let i = 0; i < 100 && me.getTotalXp() === xp; i++) await wait(1);            // bis er die Kugeln hat …
  await wait(25);                                                                       // … und alle, die noch unterwegs sind
  ok(me.getTotalXp() - xp >= 48 && me.getTotalXp() - xp <= 52, `Erfahrungskugeln: ${me.getTotalXp() - xp} aus 20`);
  // Was keine Kugel war, vermehrt sich nicht: Wer im Dungeon fiel, bekommt am Schrein genau seine Erfahrung zurück
  const whole = me.getTotalXp();
  me.resetLevel();
  await wait(25);
  me.addExperience(whole);
  emit("xp_given", { player: me, amount: whole });
  await wait(25);
  ok(me.getTotalXp() === whole, `Zurückgegebene Erfahrung: ${me.getTotalXp()} statt ${whole}`);
  // Selbstheilung
  teach(me, { mending_flesh: 5 });
  hunger.setCurrentValue(10);
  me.getComponent("minecraft:health").setCurrentValue(10);
  await wait(105);
  ok(life(me) >= 11 && life(me) <= 12, `Selbstheilung: ${round(life(me))}`);
  // Kind des Meeres
  dimension.runCommand(`fill ${at.x + 4} ${at.y} ${at.z + 4} ${at.x + 6} ${at.y + 3} ${at.z + 6} water`);
  teach(me, { sea_child: 1 });
  me.teleport({ x: at.x + 5.5, y: at.y, z: at.z + 5.5 });
  await wait(30);
  ok(me.getEffect("water_breathing") && me.getEffect("night_vision"), "Kind des Meeres atmet und sieht unter Wasser");
  ok(me.getComponent("minecraft:underwater_movement").currentValue > 0.04, `… und schwimmt: ${round(me.getComponent("minecraft:underwater_movement").currentValue, 3)}`);
  dimension.runCommand(`fill ${at.x + 3} ${at.y} ${at.z + 3} ${at.x + 7} ${at.y + 3} ${at.z + 7} air`);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  for (let i = 0; i < 12 && me.isInWater; i++) await wait(10);              // wer stillsteht, gilt noch eine Weile als nass
  await wait(30);
  equal(round(me.getComponent("minecraft:underwater_movement").currentValue, 3), 0.02, "an Land wieder wie immer");
  // Zwillinge
  teach(me, { herd_blessing: 1 });
  const [a, b] = [0.5, 1.9].map(z => dimension.spawnEntity("minecraft:cow", { x: at.x + 2.5, y: at.y, z: at.z + z }));
  for (const cow of [a, b]) if (cow.getComponent("minecraft:is_baby")) cow.triggerEvent("minecraft:ageable_grow_up");          // jede zwanzigste kommt als Kalb
  hold(me, new ItemStack("minecraft:wheat", 6));
  await wait(5);
  await act("interactEntity", a.id);
  await wait(5);
  await act("interactEntity", b.id);
  for (let i = 0; i < 60 && dimension.getEntities({ type: "minecraft:cow", location: at, maxDistance: 16 }).length < 4; i++) await wait(10);
  const herd = dimension.getEntities({ type: "minecraft:cow", location: at, maxDistance: 16 });
  equal([herd.length, herd.filter(c => c.getComponent("minecraft:is_baby")).length], [4, 2], "Fruchtbare Herde: Zwillinge");
  ripen(gameTime() + 11900);
  await wait(3);
  equal(herd.filter(c => c.getComponent("minecraft:is_baby")).length, 2, "nach gut neun Minuten sind sie noch klein");
  ripen(gameTime() + 12100);
  await wait(3);
  equal(herd.filter(c => c.getComponent("minecraft:is_baby")).length, 0, "nach zehn Minuten groß");
  herd.forEach(c => c.remove());
  sweepUp(dimension, at);
  fill(me);
}, { seconds: 75 });
