// Was Spieler in ihrer Welt hinterlassen, bevor eine neue Fassung kommt: Diese Datei läuft IN der alten Fassung (tools/umzug.sh legt sie hinein), füllt die
// Welt mit allem, was man in Wochen sammelt, und schreibt am Ende auf, was da ist. Danach startet dieselbe Welt mit der neuen Fassung, und
// bp/scripts/tests/lang/umzug.js sieht nach, ob etwas fehlt.
//
// Ein simulierter Spieler wird vom Server nicht gespeichert (ein echter schon). Darum kommen seine Eigenschaften in die Welt und sein Gepäck in Fässer; beim
// Umzug bekommt er beides zurück, bevor das Addon ihn zum ersten Mal sieht (tests/lib/nachlass.js).
import { BlockPermutation, EnchantmentType, ItemStack, ItemTypes, system, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { write } from "../core/store.js";
import { answers } from "../core/menu.js";
import { gameTime } from "../core/clock.js";
import { ACCESSORIES } from "../data/accessories.js";
import { NODES } from "../data/hero.js";
import { set as setHero } from "../hero/settings.js";
import { choose, known as knownAbilities } from "../hero/abilities.js";
import { finish, openPack } from "../hero/backpack.js";
import { learn } from "../hero/learn.js";
import { setXp } from "../hero/level.js";
import { hero, levelOf, total } from "../hero/state.js";
import { equip, worn } from "../hero/worn.js";
import { set as setSound } from "../ambience/settings.js";
import { summonBoss } from "../boss/core/index.js";
import { giveBeast, giveDragon } from "../companions/admin.js";
import { companionsOf } from "../companions/bond.js";
import { command } from "../companions/dragon/index.js";
import { rememberEgg } from "../companions/dragon/egg.js";
import { flightsOf } from "../companions/pigeon/ledger.js";
import { send } from "../companions/pigeon/window.js";
import { stateOf } from "../companions/dragon/data.js";
import { enchant } from "../craft/enchant.js";
import { inscribe } from "../craft/runes.js";
import { start as startDungeon } from "../dungeon/admin.js";
import { allDungeons } from "../dungeon/record.js";
import { THEMES } from "../dungeon/theme.js";
import { turn } from "../events/vampire/blood.js";
import { chart, goal, isMap, KINDS } from "../finds/maps.js";
import { BAG, contents, deposit } from "../fishing/bag.js";
import { logOf, record } from "../fishing/log.js";
import { ROWS } from "../fishing/species.js";
import { catalogue } from "../progress/catalogue.js";
import { grant } from "../progress/engine.js";
import { done } from "../progress/store.js";
import { revealPlaces, setChapter } from "../story/admin.js";
import { CHAINS, log as chainLog, start as startChain } from "../story/chains.js";
import { giveChronicle } from "../story/chronicle.js";
import { accept, invite, partyOf } from "../story/group.js";
import { log as questLog, refresh, take as takeQuest } from "../story/quests.js";
import { skipStart } from "../story/start.js";
import { current } from "../story/state.js";
import { COMPASS, known as stones, rename, STONE, touch } from "../story/waystones.js";
import { giveTroops, setStanding } from "../war/admin.js";
import { startSite } from "../town/sites.js";
import { towns } from "../town/state.js";
import { halt } from "../war/army/orders.js";
import { menOf } from "../war/army/roster.js";
import { gangs, offers, take as takeBounty } from "../war/bounty/gangs.js";
import { share } from "../war/fighter.js";
import { standing } from "../war/realm/diplomacy.js";
import { greatRealms } from "../war/realm/realms.js";
import { muster } from "../war/realm/warriors.js";
import { settle } from "../world/places.js";
import { workingTown } from "./siedlung.js";

const MOD = "kingdomsatwar:", BASE = { x: 1400, y: 120, z: 1400 }, YARD = { x: 1450, y: 120, z: 1400 }, RING = { x: 1400, y: 120, z: 1660 };
const wait = ticks => system.waitTicks(ticks);
const say = text => console.warn(`[KAW] NACHLASS ${text}`);
const facts = {};
skipStart();

async function step(name, run) {
  const from = Date.now();
  try {
    const value = await run();
    if (value !== undefined) facts[name] = value;
    say(`${name}: ${JSON.stringify(value ?? "erledigt").slice(0, 260)} (${Date.now() - from} ms)`);
  } catch (error) {
    console.error(`[KAW] NACHLASS ${name}: ${error}\n${error?.stack ?? ""}`);
  }
}
const bag = player => player.getComponent("minecraft:inventory").container;
const gear = player => player.getComponent("minecraft:equippable");
const SLOTS = ["Head", "Chest", "Legs", "Feet", "Offhand"];

async function person(name, at) {
  system.sendScriptEvent("kawprobe:spawn", JSON.stringify({ name, at, mode: "Survival" }));
  for (let i = 0; i < 200; i++) {
    await wait(1);
    const found = world.getAllPlayers().find(p => p.name === name);
    if (!found) continue;
    await wait(10);
    found.teleport(at);
    found.addEffect("resistance", 1000000, { amplifier: 255, showParticles: false });
    found.addEffect("saturation", 1000000, { amplifier: 0, showParticles: false });
    return found;
  }
  throw new Error(`${name} kommt nicht`);
}
/** Lernt, was die Punkte hergeben: erst den eigenen Weg, dann den Rest. */
function study(player, first) {
  const names = Object.keys(NODES), order = [...names.filter(n => NODES[n].b.startsWith("trunk")), ...names.filter(n => NODES[n].b.startsWith(first)), ...names];
  let spent = 0;
  for (let round = 0; round < 3; round++) for (const name of order) spent += learn(player, name, 5)?.spent ?? 0;
  return spent;
}
/** Beschreibt einen Gegenstand so, dass man ihn wiedererkennt. */
const word = stack => stack && `${stack.typeId.replace(MOD, "").replace("minecraft:", "~")}*${stack.amount}${stack.nameTag ? `"${stack.nameTag}"` : ""}`;
const list = box => Array.from({ length: box.size }, (_, i) => word(box.getItem(i)) ?? "");

function barrel(dimension, at) {
  const block = dimension.getBlock(at);
  block.setPermutation(BlockPermutation.resolve("minecraft:barrel"));
  return block.getComponent("minecraft:inventory").container;
}

async function main() {
  const dimension = world.getDimension("overworld");
  emit("world_mode", { mode: "standard" });
  for (const rule of ["domobspawning false", "doweathercycle false", "dofiretick false", "mobgriefing false"]) dimension.runCommand(`gamerule ${rule}`);
  settle("overworld", Math.floor(BASE.x / 256), Math.floor(BASE.z / 256));
  settle("overworld", Math.floor(RING.x / 256), Math.floor(RING.z / 256));
  dimension.runCommand(`tickingarea add circle ${BASE.x} 0 ${BASE.z} 4 nachlass true`);
  dimension.runCommand(`tickingarea add circle ${RING.x} 0 ${RING.z} 3 nachlass_boss true`);
  for (let i = 0; i < 200; i++) {
    if ([[-48, -48], [48, 48], [-48, 48], [60, -40], [0, 0]].every(([x, z]) => dimension.getBlock({ x: BASE.x + x, y: 119, z: BASE.z + z }))) break;
    await wait(10);
  }
  dimension.runCommand(`fill ${YARD.x - 13} 119 ${YARD.z - 40} ${YARD.x + 13} 119 ${YARD.z + 40} stone`);
  const at = { x: YARD.x + 0.5, y: 120, z: YARD.z + 0.5 };
  const anna = await person("Anna", at), bert = await person("Bert", { ...at, z: at.z + 3 });
  say(`Kennungen ${anna.id} ${bert.id}`);

  await step("kapitel", () => (setChapter(anna, "dragon_3"), current(anna)?.id));
  await step("stufe", () => (setXp(anna, total(70)), setXp(bert, total(25)), [levelOf(anna), levelOf(bert)]));
  await wait(40);
  await step("talente", () => [study(anna, "spellblade"), study(bert, "hunt"), Object.keys(hero(anna).skills).length, Object.keys(hero(bert).skills).length]);
  await step("faehigkeit", () => (choose(anna, knownAbilities(anna)[1] ?? knownAbilities(anna)[0]), knownAbilities(anna)));

  // ---------------------------------------------------------------------------------------------- Rucksack und Zubehör
  await step("rucksack", async () => {
    bag(anna).setItem(0, new ItemStack(`${MOD}large_backpack`));
    const own = openPack(anna) ?? (() => { throw new Error("geht nicht auf"); })();
    await wait(10);
    const box = own.entity.getComponent("minecraft:inventory").container, goods = ["diamond", "iron_ingot", "bread", "torch", "arrow", "cooked_beef"];
    const sword = new ItemStack("minecraft:diamond_sword");
    sword.nameTag = "Morgenrot";
    sword.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType("sharpness"), level: 5 });
    box.setItem(0, sword);
    for (let i = 1; i < box.size; i++) box.setItem(i, new ItemStack(`minecraft:${goods[i % goods.length]}`, 10 + i % 50));
    await wait(5);
    const content = list(box);
    finish(own);
    await wait(10);
    return content;
  });
  await step("zubehoer", () => {
    const slot = Array.from({ length: bag(anna).size }, (_, i) => i).find(i => bag(anna).getItem(i)?.typeId.endsWith("backpack"));
    const got = [equip(anna, slot)];
    for (const name of ["swiftness_ring", "warding_ring", "ember_amulet", "heart_amulet", "quick_bracelet", "thorn_bracelet", "vitality_belt", "hood", "tabard", "cloak"]) {
      bag(anna).setItem(9, new ItemStack(MOD + name));
      got.push(equip(anna, 9));
      bag(anna).setItem(9);
    }
    return Object.fromEntries(Object.entries(worn(anna)).map(([place, frozen]) => [place, frozen.id ?? frozen.typeId ?? Object.keys(frozen).join()]));
  });

  // ---------------------------------------------------------------------------------------------- Gefährten, Soldaten, Siedlung
  await step("gefaehrten", async () => {
    const dragon = giveDragon(anna, "fire", 4);
    dragon.nameTag = "Glut";
    await wait(5);
    command(stateOf(dragon), 1, anna);
    const small = giveDragon(bert, "ice", 2);
    small.nameTag = "Reif";
    await wait(5);
    command(stateOf(small), 1, bert);
    for (const kind of ["griffin", "raven", "bloodhound", "horse"]) {
      try {
        giveBeast(anna, kind).nameTag = `Tier ${kind}`;
      } catch (error) {
        say(`${kind}: ${error}`);
      }
      await wait(4);
    }
    await wait(20);
  });
  await step("soldaten", async () => {
    giveTroops(anna, ["captain", "knight", "swordsman", "archer", "spearman", "lancer"], 2);
    giveTroops(bert, ["swordsman", "archer"], 0);
    await wait(10);
    halt(bert);
  });
  await step("siedlung", async () => void (await workingTown(anna, dimension, BASE, wait)));

  // ---------------------------------------------------------------------------------------------- Reiche, Geschichte, Aufträge
  await step("reiche", async () => {
    const all = greatRealms(), wanted = ["alliance", "war", "trade", "conquered"];
    all.forEach((realm, i) => wanted[i] && setStanding(anna, realm, wanted[i]));
    await wait(5);
    return all.map(realm => [realm.id, standing(realm, anna.id)]);
  });
  // Krieger eines verbündeten Reichs: einer von jeder Art, die es vor 2.0 gab
  await step("krieger", async () => {
    const realm = greatRealms()[0], roles = ["footman", "archer", "crossbowman", "knight", "captain", "lord"];
    const men = roles.map((role, i) => muster(dimension, role, realm, { x: YARD.x - 7.5 + i * 3, y: 120, z: YARD.z - 34.5 }));
    await wait(10);
    return men.map((f, i) => [roles[i], Math.round(share(f) * 100)]);
  });
  await step("orte", () => revealPlaces(anna));
  await step("auftraege", () => {
    const { offers: open } = refresh(anna);
    for (const quest of [...open].slice(0, 3)) takeQuest(anna, quest);
    return questLog(anna).active.map(quest => quest.id);
  });
  await step("kette", () => (CHAINS.find(chain => startChain(anna, chain)), { active: chainLog(anna).active, chapter: chainLog(anna).chapter }));
  await step("wegsteine", async () => {
    const one = dimension.getBlock({ x: YARD.x + 6, y: 120, z: YARD.z + 6 }), two = dimension.getBlock({ x: YARD.x - 6, y: 120, z: YARD.z + 6 });
    for (const block of [one, two]) block.setType(STONE);
    await wait(5);
    rename(one, "Heimat");
    gear(anna).setEquipment("Mainhand", new ItemStack(COMPASS));
    touch(anna, one);
    await wait(8);
    touch(anna, two);
    await wait(5);
    return stones(gear(anna).getEquipmentSlot("Mainhand")).list;
  });
  await step("fische", async () => {
    anna.selectedSlotIndex = 1;
    bag(anna).setItem(1, new ItemStack(BAG));
    await wait(5);
    const kinds = ROWS.split("\n").map(row => row.split(",")[0]).filter(Boolean).slice(0, 40);
    kinds.forEach((id, i) => (record(anna, id, 20 + i), deposit(anna, id, 1 + i % 3)));
    return { arten: Object.keys(logOf(anna).fish).length, gesamt: logOf(anna).total, beutel: contents(bag(anna).getItem(1)) };
  });
  await step("fortschritte", async () => {
    const all = [...catalogue().byId.keys()], some = all.filter((_, i) => i % 7 === 0).slice(0, 60);
    for (const id of some) grant(anna, id);
    await wait(5);
    return [done(anna).size, all.length];
  });
  await step("einstellungen", () => {
    for (const [name, value] of [["hearts", false], ["aura", false], ["trigger", "sneak_jump"], ["pat", false], ["plain", true]]) setHero(anna, name, value);
    for (const [name, value] of [["biomes", 30], ["battle", false], ["particles", "few"]]) setSound(anna, name, value);
  });
  await step("kopfgeld", () => {
    const board = { x: YARD.x + 3, y: 120, z: YARD.z - 6 }, offer = offers(dimension, board).find(o => o.state < 0), gang = offer && takeBounty(anna, board, offer);
    return [gang?.id, gangs().length];
  });
  await step("karten", async () => {
    let count = 0;
    for (const kind of Object.keys(KINDS)) {
      const map = await chart(kind, { from: anna.location });
      if (map) count += bag(anna).addItem(map) ? 0 : 1;
    }
    return count;
  });
  await step("gruppe", () => (invite(anna, bert), accept(bert, anna.id), partyOf(anna)?.members.map(m => m.name)));
  await step("vampir", () => void turn(bert));
  await step("chronik", () => void giveChronicle(anna));

  // ---------------------------------------------------------------------------------------------- Mitten in etwas: ein Boss, ein Dungeon, ein Ei, ein Brief
  // (Bis 1.0.4 war ein Priester sterblich und namenlos)
  await step("priester", () => dimension.spawnEntity(`${MOD}priest`, { x: YARD.x - 8.5, y: 120, z: YARD.z - 5.5 }, { initialPersistence: true }).id);
  // (Seit 2.0 haben Zombies doppelt so viel Leben, eigene Attacken, Gelenke und eine Gestalt: Die von früher bekommen alles, sobald ihre Gegend lädt)
  await step("zombies", async () => {
    const x = YARD.x, z = YARD.z + 33;
    dimension.runCommand(`fill ${x - 5} 120 ${z - 4} ${x + 5} 124 ${z + 4} stone hollow`);
    const herd = [["zombie", "minecraft:as_adult"], ["husk", "minecraft:as_adult"], ["drowned", "minecraft:as_adult"], ["zombie_villager_v2"], ["zombie_pigman", "spawn_adult"], ["zombie", "minecraft:as_baby"],
      ["zombie", "minecraft:as_adult"]].map(([id, spawnEvent], i) => {
      const mob = dimension.spawnEntity(`minecraft:${id}`, { x: x - 2.5 + i, y: 121, z: z + 0.5 }, { initialPersistence: true, ...(spawnEvent ? { spawnEvent } : {}) });
      mob.nameTag = `Rest ${i}`;
      return mob;
    });
    await wait(12);
    const life = mob => mob.getComponent("minecraft:health"), hurt = herd.at(-1);
    herd[0].runCommand("replaceitem entity @s slot.armor.head 0 iron_helmet");
    life(hurt).setCurrentValue(life(hurt).effectiveMax / 2);
    return herd.map(mob => [mob.id, life(mob).currentValue / life(mob).effectiveMax, life(mob).effectiveMax]);
  });
  await step("ei", () => {
    const egg = dimension.getBlock({ x: YARD.x + 9, y: 120, z: YARD.z - 6 });
    egg.south().setType("minecraft:lit_pumpkin");
    egg.east().setType("minecraft:lava");
    egg.setType(`${MOD}fire_dragon_egg`);
    rememberEgg(egg);
  });

  // ---------------------------------------------------------------------------------------------- Ausrüstung am Leib und in der Tasche
  await step("ausruestung", () => {
    const boots = new ItemStack(`${MOD}abyssite_boots`), sword = enchant(new ItemStack("minecraft:netherite_sword"), "lifesteal", 3), axe = inscribe(new ItemStack("minecraft:netherite_axe"), "kenaz");
    sword.nameTag = "Blutdurst";
    gear(anna).setEquipment("Head", new ItemStack(`${MOD}creator_halo`));
    gear(anna).setEquipment("Chest", new ItemStack(`${MOD}creator_wings`));
    gear(anna).setEquipment("Legs", new ItemStack(`${MOD}creator_rings`));
    gear(anna).setEquipment("Feet", enchant(boots, "windstride", 2) ?? boots);
    gear(anna).setEquipment("Offhand", new ItemStack(`${MOD}totem_creator`));
    for (const stack of [new ItemStack(`${MOD}creator_scepter`), sword, axe]) bag(anna).addItem(stack);
  });
  await wait(100);

  // ---------------------------------------------------------------------------------------------- Von jedem Ding eins: 27 je Fass
  await step("dinge", () => {
    const all = ItemTypes.getAll().map(type => type.id).filter(id => id.startsWith(MOD)).sort(), boxes = [];
    let refused = 0;
    for (let i = 0; i < all.length; i += 27) {
      const n = boxes.length, spot = { x: YARD.x - 12 + n % 24, y: 120, z: YARD.z - 38 + 2 * Math.floor(n / 24) }, box = barrel(dimension, spot);
      const names = all.slice(i, i + 27).map((id, slot) => {
        try {
          box.setItem(slot, new ItemStack(id));
          return id.slice(MOD.length);
        } catch {
          refused++;
          return "";
        }
      });
      boxes.push([spot.x, spot.y, spot.z, names]);
    }
    write(world, "kaw:nachlass_dinge", boxes);
    return [all.length, boxes.length, refused];
  });

  await step("bauplatz", async () => {
    const town = towns()[0];
    for (const [type, x, z] of [["house", 27, 27], ["tavern", -27, 27]]) startSite(town, { type, d: 0, r: 0, at: [BASE.x + x, BASE.y, BASE.z + z] });
    await wait(300);
    return town.sites.map(({ type, n }) => [type, n]);
  });
  // Mitten im Kampf ist Schluss: Bert steht noch vor dem Boss, wenn der Server anhält
  await step("boss", async () => {
    dimension.runCommand(`fill ${RING.x - 24} 119 ${RING.z - 24} ${RING.x + 24} 119 ${RING.z + 24} stone`);
    const home = { x: RING.x + 0.5, y: 120, z: RING.z + 0.5 }, boss = summonBoss(`${MOD}cyclops`, dimension, home, { home });
    bert.teleport({ x: RING.x + 6.5, y: 120, z: RING.z + 0.5 });
    await wait(160);
    return [boss.entity.id, boss.entity.typeId, boss.state];
  });
  const carl = await person("Carl", { ...at, x: at.x + 3 });
  await step("dungeon", async () => {
    const dungeon = startDungeon(carl, THEMES[0], 1);
    for (let i = 0; i < 240 && !dungeon.contains(carl); i++) await wait(10);
    if (!dungeon.contains(carl)) throw new Error("Carl kommt nicht hinein");
    const { x, y, z } = carl.location;
    // (kein Ungeheuer soll ihn durch das Tor hinausstoßen, das vier Blöcke hinter ihm steht)
    system.runInterval(() => carl.isValid && carl.dimension.getEntities({ location: carl.location, maxDistance: 40, families: ["monster"] }).forEach(mob => mob.remove()), 5);
    return { n: dungeon.index, seed: dungeon.seed, at: { x, y, z, dimension: carl.dimension.id }, built: dungeon.data.built.length };
  });
  await step("brief", async () => {
    const pigeon = giveBeast(anna, "carrier_pigeon"), compass = gear(anna).getEquipment("Mainhand");
    await wait(20);
    gear(anna).setEquipment("Mainhand", new ItemStack("minecraft:paper"));
    const flight = send(anna, pigeon, { id: bert.id, name: "Bert" }, { note: "Bis morgen am Wegstein" });
    gear(anna).setEquipment("Mainhand", compass);
    return [!!flight, flightsOf(anna).length];
  });

  // ---------------------------------------------------------------------------------------------- Gepäck in Fässer, Eigenschaften in die Welt
  await wait(40);
  const people = {};
  await step("karten", () => Object.fromEntries(Array.from({ length: bag(anna).size }, (_, i) => bag(anna).getItem(i)).filter(stack => stack && isMap(stack.typeId)).map(stack => {
    const to = goal(stack);
    return [stack.typeId.slice(MOD.length), [to.x, to.z, to.id ?? null, !!to.place?.standing]];
  })));
  say(`Carl: ${carl.dimension.id}, sein Rückweg ist ${allDungeons()[0]?.returnOf(carl) ? "gemerkt" : "FORT"}`);
  await step("gepaeck", () => {
    [anna, bert, carl].forEach((me, i) => {
      const one = barrel(dimension, { x: YARD.x - 2 + 3 * i, y: 120, z: YARD.z + 20 }), two = barrel(dimension, { x: YARD.x - 1 + 3 * i, y: 120, z: YARD.z + 20 }), box = bag(me), words = {};
      const props = Object.fromEntries(me.getDynamicPropertyIds().map(id => [id, me.getDynamicProperty(id)]));
      for (let slot = 0; slot < box.size; slot++) {
        const stack = box.getItem(slot);
        if (!stack) continue;
        words[slot] = word(stack);
        (slot < 27 ? one : two).setItem(slot % 27, stack);
        box.setItem(slot);
      }
      SLOTS.forEach((slot, n) => {
        const stack = gear(me).getEquipment(slot);
        if (!stack) return;
        words[slot] = word(stack);
        two.setItem(15 + n, stack);
        gear(me).setEquipment(slot);
      });
      people[me.name] = { id: me.id, props, words, tags: me.getTags(), barrels: [one, two].map((_, n) => ({ x: YARD.x - 2 + n + 3 * i, y: 120, z: YARD.z + 20 })) };
    });
    return Object.fromEntries(Object.entries(people).map(([name, p]) => [name, [Object.keys(p.props).length, Object.keys(p.words).length]]));
  });
  write(world, "kaw:nachlass_spieler", people);
  // (was sich von selbst ändert, gilt so, wie es am Ende ist)
  facts.gefaehrten = Object.fromEntries([["anna", anna], ["bert", bert]].map(([key, me]) => [key, companionsOf(me).map(([id, c]) => [id, c.t, c.n])]));
  facts.soldaten = [anna, bert].map(me => menOf(me.id).map(man => [man.n, man.t, man.name, man.r]));
  facts.gebaeude = towns()[0].buildings.length;
  say(`am Ende: ${JSON.stringify([facts.gefaehrten, facts.soldaten.map(men => men.length), facts.gebaeude, towns()[0].sites.map(({ type, n }) => [type, n])])}`);
  facts.zeit = gameTime();
  write(world, "kaw:nachlass_soll", facts);
  await wait(80);                                                         // was das Addon noch nicht geschrieben hat, ist nach zwei Sekunden geschrieben
  const raw = {};
  for (const id of world.getDynamicPropertyIds()) if (!id.startsWith("kaw:nachlass")) raw[id] = world.getDynamicProperty(id);
  write(world, "kaw:nachlass_welt", raw);
  say(`Welt: ${Object.keys(raw).length} Eigenschaften, ${Math.round(JSON.stringify(raw).length / 1000)} kB; Fakten: ${Object.keys(facts).join(" ")}`);
  dimension.runCommand("tickingarea remove nachlass_boss");               // (der Kampf geht erst weiter, wenn wieder jemand dort ist)
  await wait(20);
  say("ENDE");
}
world.afterEvents.worldLoad.subscribe(() => system.runTimeout(() => main().catch(error => {
  console.error(`[KAW] NACHLASS bricht ab: ${error}\n${error?.stack ?? ""}`);
  say("ENDE");
}), 40));
