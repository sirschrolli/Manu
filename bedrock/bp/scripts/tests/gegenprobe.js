// Gegenprobe: Aussagen aus der großen README, die beim Nachsehen fremder Kapitel gefehlt hatten oder falsch waren (docs/abdeckung/gegenprobe_*.md).
import { EnchantmentType, ItemStack, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { afterDamage } from "../core/damage.js";
import { countOf } from "../craft/bag.js";
import { curse } from "../craft/curses.js";
import { edgeLines, odds, TOME } from "../craft/enchant.js";
import { magicOf } from "../craft/pieces.js";
import { sleepless } from "../events/sleep.js";
import { forms } from "../events/vampire/bat.js";
import { ability } from "../gear/lib.js";
import { change } from "../items/coins.js";
import { pinch } from "../mobs/beasts/kobold.js";
import { probe } from "./lib/probe.js";

const spelled = (id, name, level) => {
  const stack = new ItemStack(id);
  stack.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType(name), level });
  return stack;
};
const near = (is, wanted, slack = 0.15) => Math.abs(is - wanted) <= slack;

probe("gegenprobe handwerk", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const worn = me.getComponent("minecraft:equippable"), health = me.getComponent("minecraft:health");
  // Der Kobold zwickt durch jede Rüstung genau ein halbes Herz
  const kobold = dimension.spawnEntity("kingdomsatwar:kobold", { x: at.x + 6, y: at.y, z: at.z });
  for (const [slot, name] of [["Head", "helmet"], ["Chest", "chestplate"], ["Legs", "leggings"], ["Feet", "boots"]]) worn.setEquipment(slot, new ItemStack(`minecraft:diamond_${name}`));
  worn.setEquipment("Offhand", new ItemStack("minecraft:shield"));
  await wait(12);
  const before = health.currentValue;
  pinch(kobold, me);
  ok(near(before - health.currentValue, 1, 0.01), `ein halbes Herz: ${before - health.currentValue}`);
  kobold.remove();
  for (const slot of ["Head", "Chest", "Legs", "Feet", "Offhand"]) worn.setEquipment(slot, undefined);

  // Schärfe V auf dem Bannhammer (14 Schaden): einmal 4,25 mal zwei
  const camel = dimension.spawnEntity("minecraft:camel", { x: at.x + 0.5, y: at.y, z: at.z + 2.2 });
  camel.addEffect("slowness", 4000, { amplifier: 10, showParticles: false });
  let last;
  afterDamage("Probe Schärfe", hit => void (hit.target.id === camel.id && (last = hit.amount)));
  me.setRotation({ x: 10, y: 0 });
  const hit = async stack => {
    worn.setEquipment("Mainhand", stack);
    await wait(40);
    camel.getComponent("minecraft:health").resetToMaxValue();
    last = undefined;
    await act("attack", camel.id);
    await wait(3);
    return last;
  };
  const plain = await hit(new ItemStack("kingdomsatwar:bannhammer")), sharp = await hit(spelled("kingdomsatwar:bannhammer", "sharpness", 5));
  ok(plain > 0 && near(sharp - plain, 8.5, 0.6), `Schärfe V auf dem Bannhammer: ${plain} -> ${sharp}`);
  worn.setEquipment("Mainhand", undefined);

  // Fähigkeiten: mit Schärfe V 61 Prozent härter, mit Bann V gegen Untote gut das Dreifache
  const husk = dimension.spawnEntity("minecraft:husk", { x: at.x - 6, y: at.y, z: at.z });
  equal([ability(spelled("kingdomsatwar:creator_scepter", "sharpness", 5), camel, 7), ability(spelled("kingdomsatwar:creator_scepter", "smite", 5), husk, 7), ability(spelled("kingdomsatwar:creator_scepter", "smite", 5), camel, 7)],
    [11.25, 22, 7], "Fähigkeiten mit Schärfe V und Bann V");
  husk.remove();
  camel.remove();

  // … und die Beschreibung sagt es
  const said = stack => edgeLines(stack).map(line => JSON.stringify(line)).join(" ");
  const lines = said(spelled("kingdomsatwar:bannhammer", "sharpness", 5));
  ok(/enchant\.sharpness.*"8".*kaw\.decimal.*"5".*enchant\.ability.*61/.test(lines), `Zeilen am Bannhammer: ${lines}`);          // (8,5 – das Komma setzt jede Sprache selbst)
  equal([edgeLines(spelled("kingdomsatwar:steel_sword", "sharpness", 5)).length, edgeLines(spelled("minecraft:diamond_sword", "sharpness", 5)).length, edgeLines(spelled("minecraft:enchanted_book", "protection", 1)).length,
    edgeLines(spelled("minecraft:enchanted_book", "mending", 1)).length], [1, 0, 1, 0], "Zeilen an Waffen und Büchern");
  // Das Buch vom Schreiber ist eins, das sich auftragen lässt
  const book = ask("trade_goods", { id: "minecraft:enchanted_book", amount: 1, more: { e: { vitality: 2 } } });
  equal([book?.typeId, magicOf(book)], [TOME, { vitality: 2 }], "Buch mit Lebenskraft II vom Schreiber");

  // Fluch der Schwere: nur auf Rüstung, die eben aus einer Truhe kommt – nie auf der vom Amboss
  const bag = me.getComponent("minecraft:inventory").container, spot = { x: at.x, y: at.y, z: at.z + 2 }, usual = odds.heavy, cursed = [];
  odds.heavy = 1;
  for (const block of ["minecraft:anvil", "minecraft:chest"]) {
    dimension.setBlockType(spot, block);
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    await wait(5);
    bag.setItem(0, new ItemStack("minecraft:stick"));
    await act("useOnBlock", 0, spot, "Up");
    bag.setItem(12, spelled("minecraft:diamond_leggings", "unbreaking", 1));     // für Beinschutz hat der Zaubertisch nichts von der Mod
    await wait(4);
    cursed.push(magicOf(bag.getItem(12)).weight_curse ?? 0);
    bag.setItem(12);
  }
  odds.heavy = usual;
  dimension.setBlockType(spot, "minecraft:air");
  equal(cursed, [0, 1], "Fluch der Schwere: Amboss nie, Truhe manchmal");

  // Münzen: benutzen macht aus neun Bronze ein Silber, geduckt aus einem Silber neun Bronze
  const purse = () => ["bronze", "silver"].map(name => countOf(me, s => s.typeId === `kingdomsatwar:${name}_coin`));
  worn.setEquipment("Mainhand", new ItemStack("kingdomsatwar:bronze_coin", 8));
  equal([change(me, false), purse()], [false, [8, 0]], "acht Bronzemünzen reichen nicht");
  bag.clearAll();
  bag.setItem(0, new ItemStack("kingdomsatwar:bronze_coin", 20));
  await wait(10);
  await act("use", 0);
  equal(purse(), [11, 1], "zwanzig Bronze: elf und eine Silbermünze");
  bag.clearAll();
  bag.setItem(0, new ItemStack("kingdomsatwar:silver_coin", 1));
  equal([change(me, true), purse()], [true, [9, 0]], "eine Silbermünze in neun Bronze");
}, { seconds: 60 });

probe("gegenprobe magie", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  const worn = me.getComponent("minecraft:equippable"), seen = [];
  world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => void (entity.typeId === "minecraft:enderman" && seen.push(eventId)));
  // Leerwandler: Wer den ganzen Satz trägt, den dürfen sie ansehen – ohne ihn bleibt der Enderman zornig
  const tries = [];
  for (const dressed of [false, true]) {
    for (const [slot, name] of [["Head", "helmet"], ["Chest", "chestplate"], ["Legs", "leggings"], ["Feet", "boots"]]) worn.setEquipment(slot, dressed ? new ItemStack(`kingdomsatwar:voidwalker_${name}`) : undefined);
    await wait(110);                                                      // so lange dauert es höchstens, bis ein Script eine neue Rüstung bemerkt
    const other = dimension.spawnEntity("minecraft:enderman", { x: at.x + 0.5, y: at.y, z: at.z + 6.5 }, { initialPersistence: true });
    await wait(2);
    const head = other.getHeadLocation(), eye = me.getHeadLocation(), d = { x: head.x - eye.x, y: head.y - eye.y, z: head.z - eye.z };
    me.setRotation({ x: -Math.atan2(d.y, Math.hypot(d.x, d.z)) * 180 / Math.PI, y: -Math.atan2(d.x, d.z) * 180 / Math.PI });
    await wait(2);
    seen.length = 0;
    if (other.isValid) other.triggerEvent("minecraft:become_angry");
    await wait(4);
    tries.push(seen.includes("minecraft:on_calm"));
    if (other.isValid) other.remove();
  }
  equal(tries, [false, true], "Endermen: nackt zornig, im ganzen Satz gleich wieder ruhig");
  for (const slot of ["Head", "Chest", "Legs", "Feet"]) worn.setEquipment(slot, undefined);
}, { seconds: 40 });

probe("gegenprobe ereignisse", async ({ ok, equal, player, wait }) => {
  const { me } = await player();
  // Ruhelos gilt im Bett wie im Zelt; beide fragen an derselben Stelle
  const bag = me.getComponent("minecraft:inventory").container;
  ok(!sleepless(me), "ohne Fluch schläft er");
  bag.setItem(9, curse(new ItemStack("minecraft:iron_sword"), "restless"));
  await wait(2);
  ok(JSON.stringify(ask("no_sleep", { player: me }) ?? "").includes("curse.restless"), "Ruhelos: auch im Zelt kein Schlaf");
  bag.setItem(9);
  // Eine Fledermaus hat keine Heldenfähigkeiten
  equal([ask("no_ability", { player: me }, false), (forms.set(me.id, {}), ask("no_ability", { player: me }, false))], [false, true], "Fledermaus: keine Heldenfähigkeiten");
  forms.delete(me.id);
}, { seconds: 30 });
