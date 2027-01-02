// Geht im Lager der Siedlung etwas verloren? Eine Truhe, die eben noch da war (gesprengt, entladen); was ein Spieler Besonderes in die Truhe einer Werkstatt gelegt hat, wenn sie abends ins
// Lager geleert wird; was ein Bürger bei sich trägt, der aus der Ferne entlassen wird; eine große Truhe, die auf einem Bauplatz steht.
import { EnchantmentTypes, ItemStack, world } from "@minecraft/server";
import { bodyOfPerson, dismiss, spawnCitizen } from "../town/citizens.js";
import { designs, planOf } from "../town/plans.js";
import { awake, today } from "../town/state.js";
import { chests, containerAt, houseChest, storeAll, stirred } from "../town/storage.js";
import { tear } from "../town/upkeep.js";
import { withLoaded } from "../world/load.js";
import { probe } from "./lib/probe.js";
import { endTown, newTown, raise, storage } from "./lib/siedlung.js";

const stacksIn = box => (box ? [...Array(box.size).keys()].map(i => box.getItem(i)).filter(Boolean) : []);
const sum = (stacks, id) => stacks.filter(s => s.typeId === id).reduce((n, s) => n + s.amount, 0);

probe("siedlung_verlust", async ({ ok, equal, player, dimension, at, wait }) => {
  world.setTimeOfDay(1000);
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 9, z: at.z + 0.5 } }), town = newTown(me, dimension, { x: at.x, y: at.y, z: at.z });
  const near = { x: at.x + 3, y: at.y, z: at.z }, other = { x: at.x - 3, y: at.y, z: at.z }, held = () => chests(town, true).flatMap(c => stacksIn(containerAt(dimension, c.at)));
  const lying = () => dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 40 }).map(e => e.getComponent("minecraft:item").itemStack);

  // Eine Truhe des Lagers ist eben gesprengt worden: Die Siedlung weiß es noch nicht
  storage(town, dimension, near, []);
  storage(town, dimension, other, []);
  dimension.setBlockType(near, "minecraft:air");
  const left = storeAll(town, [["minecraft:wheat", 30]], near);
  equal(sum(held(), "minecraft:wheat") + left.reduce((n, [, many]) => n + many, 0), 30, "Weizen ins Lager, dessen nächste Truhe eben gesprengt wurde");

  // Eine große Truhe mitten auf dem Bauplatz: Räumt ihn der Baumeister, kommt der Inhalt ins Lager
  storage(town, dimension, near, []);
  storage(town, dimension, { ...near, z: near.z + 2 }, []);
  const twin = [0, 1].map(k => ({ x: at.x + 10 + k, y: at.y, z: at.z - 8 }));
  for (const { x, y, z } of twin) dimension.runCommand(`setblock ${x} ${y} ${z} chest ["minecraft:cardinal_direction"="north"]`);
  await wait(10);
  const large = containerAt(dimension, twin[0]), { size } = large;
  equal(size, 54, "Fächer der großen Truhe");
  for (let i = 0; i < size; i++) large.setItem(i, new ItemStack("minecraft:brick", 10));
  const site = { type: "house", at: [at.x + 10, at.y, at.z - 8], r: 0, d: designs("house")[0], kind: "build", n: 0 };
  for (const spot of twin) {
    const block = dimension.getBlock(spot);
    tear(town, site, block, { id: block.typeId, material: -1 });
    await wait(2);
  }
  await wait(10);
  equal(sum([...held(), ...lying()], "minecraft:brick"), size * 10, "Ziegel aus der großen Truhe auf dem Bauplatz");
  for (const c of chests(town, true)) containerAt(dimension, c.at).clearAll();
  stirred(town);
  dimension.runCommand("kill @e[type=item]");

  // Abends leert der Bauer die Truhe des Feldes ins Lager: Ein verzaubertes Erbstück bleibt, was es ist
  const d = designs("field").find(n => planOf({ type: "field", d: n }).chest), field = await raise(town, { type: "field", d, r: 0, at: [at.x - 9, at.y, at.z + 9] }, wait), chest = field && houseChest(town, field);
  if (!ok(chest, `Kein Feld mit Truhe (Entwurf ${d})`)) return;
  const heirloom = new ItemStack("minecraft:diamond_pickaxe"), book = new ItemStack("minecraft:enchanted_book");
  heirloom.nameTag = "Erbstück";
  heirloom.getComponent("minecraft:enchantable").addEnchantment({ type: EnchantmentTypes.get("efficiency"), level: 4 });
  heirloom.getComponent("minecraft:durability").damage = 100;
  heirloom.setDynamicProperty("kaw:probe", 7);
  book.getComponent("minecraft:enchantable").addEnchantment({ type: EnchantmentTypes.get("mending"), level: 1 });
  const box = containerAt(dimension, chest);
  box.clearAll();
  box.addItem(new ItemStack("minecraft:wheat", 20));
  box.addItem(heirloom);
  box.addItem(book);
  const farmer = spawnCitizen(town, "farmer");
  farmer.fed = today();
  world.setTimeOfDay(8150);
  for (let i = 0; i < 60 && farmer.delivered !== today(); i++) await wait(10);
  await wait(10);
  const all = [...held(), ...stacksIn(containerAt(dimension, chest)), ...lying()], found = all.find(s => s.typeId === "minecraft:diamond_pickaxe"), tome = all.find(s => s.typeId === "minecraft:enchanted_book");
  ok(farmer.delivered === today() && sum(held(), "minecraft:wheat") >= 20, `Er bringt nichts ins Lager: ${bodyOfPerson(farmer)?.doing}, ${JSON.stringify(farmer.bag)}`);
  equal([found?.nameTag, found?.getComponent("minecraft:enchantable")?.getEnchantments().length, found?.getComponent("minecraft:durability")?.damage, found?.getDynamicProperty("kaw:probe"), tome?.getComponent("minecraft:enchantable")?.getEnchantments().length],
    ["Erbstück", 1, 100, 7, 1], "Spitzhacke und Buch aus der Truhe des Feldes (Name, Verzauberungen, Schaden, eigener Eintrag, Verzauberung des Buchs)");
  endTown(town);
  dimension.runCommand("kill @e[type=item]");

  // Aus der Ferne entlassen: Was er trägt, liegt im Lager, sobald wieder jemand dort ist
  const x = at.x + 1600, z = at.z + 1600, y = 150, land = { x0: x - 8, z0: z - 8, x1: x + 8, z1: z + 8 };
  let away, who;
  await withLoaded(dimension, land, async () => {
    dimension.runCommand(`fill ${x - 6} ${y - 1} ${z - 6} ${x + 6} ${y - 1} ${z + 6} stone`);
    away = newTown(me, dimension, { x, y, z }, "Weitweg");
    storage(away, dimension, { x: x + 2, y, z }, []);
    who = spawnCitizen(away, "builder");
    who.mat = [100, 50, 10];
    who.bag = { "minecraft:wheat": 20 };
    await wait(10);
  }, "probe");
  await wait(60);
  ok(!awake(away), "Das Land der fernen Siedlung ist noch geladen");
  dismiss(away, who);
  await withLoaded(dimension, land, async () => {
    await wait(240);
    const goods = [...stacksIn(containerAt(dimension, { x: x + 2, y, z })), ...dimension.getEntities({ type: "minecraft:item", location: { x, y, z }, maxDistance: 20 }).map(e => e.getComponent("minecraft:item").itemStack)];
    equal(["wheat", "oak_planks", "cobblestone", "iron_ingot"].map(id => sum(goods, `minecraft:${id}`)), [20, 100, 50, 10], "Was der aus der Ferne Entlassene bei sich trug");
    equal(dimension.getEntities({ type: "kingdomsatwar:citizen", location: { x, y, z }, maxDistance: 20 }).length, 0, "Entlassene, die noch da sind");
    endTown(away);
    dimension.runCommand(`fill ${x - 6} ${y - 1} ${z - 6} ${x + 6} ${y + 3} ${z + 6} air`);
    for (const one of dimension.getEntities({ type: "minecraft:item", location: { x, y, z }, maxDistance: 20 })) one.remove();
  }, "probe");
}, { seconds: 110 });
