// Die neunzehn Verzauberungen der Mod: Kommt jede an, wo sie es in Java tut? Bücher im Kreativ-Inventar (tools/kaw/tomes.py), Zaubertisch, Truhen, Angel, Amboss,
// Schleifstein, Befehl und Verwaltungsmenü. Ob sie dann auch wirkt, misst tests/zauberwirkung.js.
import { EnchantmentType, ItemStack, ItemTypes } from "@minecraft/server";
import { summonBoss } from "../boss/core/index.js";
import { openAdmin } from "../core/admin.js";
import { ask } from "../core/bus.js";
import { countOf } from "../craft/bag.js";
import { enchant, fished, MAGIC, TOME, tome } from "../craft/enchant.js";
import { kindOf, magicOf, vanillaAll } from "../craft/pieces.js";
import { TABLE } from "../craft/table.js";
import { loot } from "../fishing/catch.js";
import { answers, probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:", ROMAN = ["", "I", "II", "III", "IV"];
/** Alle Bücher: [Kennung, Verzauberung, Stufe] */
const SHELF = Object.entries(MAGIC).flatMap(([id, { max }]) => Array.from({ length: max }, (_, i) => [`${MOD}book_${id}_${i + 1}`, id, i + 1]));
const containerOf = me => me.getComponent("minecraft:inventory").container;
/** Ein Stück, wie es vom Tisch oder aus einer Truhe von Minecraft kommt. */
const spelled = (id, name, level = 1) => {
  const stack = new ItemStack(id);
  stack.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType(name), level });
  return stack;
};
/** Steht am Stück, was darin steckt, mit seiner Stufe? */
const reads = (stack, id, level) => {
  const lines = (stack?.getRawLore() ?? []).map(line => JSON.stringify(line)), line = lines.find(text => text.includes(`enchantment.kingdomsatwar.${id}"`));
  return !!line && (MAGIC[id].max === 1 || line.includes(` ${ROMAN[level]}"`));
};
const own = stack => Object.entries(magicOf(stack));

probe("zauberbuecher_kreativ", async ({ equal, player, wait }) => {
  const { me } = await player({ mode: "Creative" }), bag = containerOf(me);
  equal([Object.keys(MAGIC).length, SHELF.length, SHELF.filter(([item]) => !ItemTypes.get(item)).map(([item]) => item)], [19, 44, []], "neunzehn Verzauberungen, vierundvierzig Bücher");
  const wrong = [], unread = [];
  for (let i = 0; i < SHELF.length; i += 20) {
    const some = SHELF.slice(i, i + 20);
    bag.clearAll();
    for (const [slot, [item]] of some.entries()) bag.setItem(slot + 9, new ItemStack(item));
    await wait(6);
    for (const [slot, [item, id, level]] of some.entries()) {
      const stack = bag.getItem(slot + 9);
      if (stack?.typeId !== TOME || JSON.stringify(magicOf(stack)) !== JSON.stringify({ [id]: level })) wrong.push(`${item}: ${stack?.typeId} ${JSON.stringify(magicOf(stack))}`);
      if (!reads(stack, id, level)) unread.push(item);
    }
  }
  equal(wrong, [], "aus jedem wird im Gepäck das richtige Zauberbuch");
  equal(unread, [], "und es steht darauf, was darin steckt");
}, { seconds: 30 });

/** Was auf dem Tisch liegt, womit das Spiel es verzaubert hat, wie viele von hundert in Java eine der Mod tragen (volle Regale, unterster Platz), und so oft in einer Truhe.
 *  (Klingen: Mit Verbrennung vertragen sich unsere nicht. Unter denen ohne sind es 33 und 29, alle zusammen 28 und 24.) */
const TRAY = [["iron_sword", "sharpness", 33, 2 / 12], ["iron_spear", "sharpness", 29, 2 / 12],["iron_axe", "efficiency", 0, 2 / 11], ["iron_chestplate", "protection", 53, 3 / 12], ["iron_boots", "protection", 35, 2 / 14],
  ["iron_helmet", "protection", 22, 2 / 13], ["iron_leggings", "protection", 0, 1 / 10], ["fishing_rod", "lure", 49, 1 / 6], ["enchanted_book", "unbreaking", 15, 1 / 6]];

probe("zauber_tisch", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = containerOf(me), spot = { x: at.x + 5, y: at.y, z: at.z + 5 };
  dimension.setBlockType(spot, "minecraft:enchanting_table");
  // fünfzehn Regale im Ring, eine Lücke
  let shelves = 0;
  for (let x = -2; x <= 2; x++) for (let z = -2; z <= 2; z++) {
    if (Math.max(Math.abs(x), Math.abs(z)) === 2 && shelves < 15 && ++shelves) dimension.setBlockType({ x: spot.x + x, y: spot.y, z: spot.z + z }, "minecraft:bookshelf");
  }
  me.teleport({ x: spot.x - 0.7, y: spot.y, z: spot.z + 0.5 });
  me.addLevels(60);
  /** Er tippt den Tisch an (nur mit etwas in der Hand meldet das Spiel den Probenspieler); das Fenster selbst kann er nicht bedienen. */
  const visit = async () => {
    bag.setItem(0, new ItemStack("minecraft:stick"));
    await act("useOnBlock", 0, spot, "Up");
    await wait(4);
  };
  /** So viele Stücke kommen verzaubert vom Tisch ins Gepäck: wie viele tragen danach eine der Mod, und welche? */
  const batch = async (item, name, rounds) => {
    const found = {}, unread = [];
    let gifts = 0;
    for (let round = 0; round < rounds; round++) {
      for (let slot = 9; slot < 36; slot++) bag.setItem(slot, undefined);
      await wait(1);
      for (let slot = 9; slot < 36; slot++) bag.setItem(slot, spelled(`minecraft:${item}`, name, 1));
      await wait(4);
      for (let slot = 0; slot < 36; slot++) {
        const stack = bag.getItem(slot);
        if (slot >= 9 && item === "enchanted_book" && stack?.typeId === "minecraft:enchanted_book" && own(stack).length) unread.push("ein Buch von Minecraft trägt unsere");
        for (const [id, level] of own(stack)) {
          gifts++;
          found[id] = (found[id] ?? 0) + 1;
          if (!reads(stack, id, level)) unread.push(`${item} ${id}`);
        }
        if (stack?.typeId === TOME) bag.setItem(slot, undefined);
      }
    }
    return { share: Math.round(gifts / rounds / 27 * 100), found, unread };
  };
  await visit();
  const seen = new Set();
  for (const [item, name, java] of TRAY) {
    const { share, found, unread } = await batch(item, name, 8);
    Object.keys(found).forEach(id => seen.add(id));
    console.warn(`[KAW] TISCH ${item}: ${share} % (Java ${java} %) ${JSON.stringify(found)}`);
    ok(Math.abs(share - java) <= (java ? 12 : 0), `Tisch, ${item}: ${share} % tragen eine der Mod, in Java ${java} %`);
    equal(unread, [], `${item}: die Zeile steht daran`);
    equal(Object.keys(found).filter(id => !TABLE[id] || item !== "enchanted_book" && !MAGIC[id].on.includes(kindOf(new ItemStack(`minecraft:${item}`)))), [], `${item}: nur, was der Tisch kennt und was passt`);
  }
  equal([...seen].sort(), Object.keys(TABLE).sort(), "alle sieben kommen vom Tisch");
  // der oberste Platz ohne Regale gibt kaum etwas, und wer weggeht, hat nichts mehr vom Tisch
  for (let x = -2; x <= 2; x++) for (let z = -2; z <= 2; z++) if (x || z) dimension.setBlockType({ x: spot.x + x, y: spot.y, z: spot.z + z }, "minecraft:air");
  await wait(20);                                                      // so lange braucht ein simulierter Spieler, bis er denselben Block wieder antippt
  await visit();
  me.addLevels(-1);
  const { share } = await batch("iron_helmet", "protection", 3);
  ok(share <= 1, `ohne Regale gibt es kaum ein Eulenauge: ${share} %`);
  // Schleifstein: Unsere geht mit ab, und der Tisch kann wieder etwas dazulegen. Was einer vor dieser Fassung abschliff, behält sie
  const cleaned = async () => {
    bag.setItem(12, undefined);
    await wait(2);
    const worn = enchant(spelled("minecraft:iron_chestplate", "protection", 2), "vitality", 2);
    worn.setDynamicProperty("kaw:seen", true);
    worn.getComponent("minecraft:enchantable").removeAllEnchantments();
    bag.setItem(12, worn);
    await wait(4);
    return [magicOf(bag.getItem(12)), bag.getItem(12).getDynamicProperty("kaw:seen") ?? null, reads(bag.getItem(12), "vitality", 2)];
  };
  equal(await cleaned(), [{ vitality: 2 }, null, true], "anderswo behält das Stück unsere");
  dimension.setBlockType(spot, "minecraft:grindstone");
  await wait(2);
  await visit();
  equal(await cleaned(), [{}, null, false], "vom Schleifstein kommt das Stück blank zurück");
  // Gekauftes bleibt, wie es ist; Selbstverzaubertes ohne eine von Minecraft auch
  const bought = ask("trade_goods", { id: "minecraft:iron_chestplate", amount: 1, more: { e: { protection: 2 } } }), plain = enchant(new ItemStack("minecraft:iron_sword"), "lifesteal", 2);
  bag.clearAll();
  await wait(2);
  for (let slot = 9; slot < 35; slot++) bag.setItem(slot, bought);
  bag.setItem(35, plain);
  await wait(4);
  equal([countOf(me, stack => kindOf(stack) === "chest" && own(stack).length), magicOf(bag.getItem(35))], [0, { lifesteal: 2 }], "Gekauftes und Selbstverzaubertes bleibt, wie es ist");
}, { seconds: 120 });

probe("zauber_beute", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = containerOf(me), spot = { x: at.x + 2, y: at.y, z: at.z };
  dimension.setBlockType(spot, "minecraft:chest");
  const visit = async () => {
    bag.setItem(0, new ItemStack("minecraft:stick"));
    await act("useOnBlock", 0, spot, "Up");
    await wait(4);
  };
  await visit();
  // viele gleiche Stücke, frisch aus der Truhe
  const seen = new Set();
  for (const [item, name, , java] of TRAY) {
    let gifts = 0;
    const strange = [];
    for (let round = 0; round < 8; round++) {
      for (let slot = 9; slot < 36; slot++) bag.setItem(slot, undefined);
      await wait(1);
      for (let slot = 9; slot < 36; slot++) bag.setItem(slot, spelled(`minecraft:${item}`, name));
      await wait(4);
      for (let slot = 9; slot < 36; slot++) {
        const stack = bag.getItem(slot);
        for (const [id, level] of own(stack)) {
          gifts++;
          seen.add(id);
          if (!reads(stack, id, level) || item === "enchanted_book" && stack.typeId !== TOME) strange.push(`${stack.typeId} ${id} ${level}`);
        }
      }
    }
    const share = gifts / 216;
    console.warn(`[KAW] TRUHE ${item}: ${Math.round(share * 100)} % (Java ${Math.round(java * 100)} %)`);
    ok(Math.abs(share - java) < 0.1, `Truhe, ${item}: ${Math.round(share * 100)} % tragen eine der Mod, in Java ${Math.round(java * 100)} %`);
    equal(strange, [], `${item} aus der Truhe: lesbar`);
  }
  equal([...seen].sort(), [...Object.keys(TABLE), "weight_curse"].sort(), "alle acht kommen aus Truhen");
  // eine echte Truhe: Endstadt, vierzigmal gefüllt, Stück für Stück herausgenommen
  const chest = dimension.getBlock(spot).getComponent("minecraft:inventory").container;
  let pieces = 0, ours = 0;
  for (let i = 0; i < 40; i++) {
    chest.clearAll();
    for (let slot = 9; slot < 36; slot++) bag.setItem(slot, undefined);
    dimension.runCommand(`loot insert ${spot.x} ${spot.y} ${spot.z} loot "chests/end_city_treasure"`);
    let slot = 9;
    for (let from = 0; from < chest.size && slot < 36; from++) {
      if (chest.getItem(from)?.maxAmount === 1) chest.moveItem(from, slot++, bag);
    }
    await wait(3);
    for (let to = 9; to < slot; to++) {
      const stack = bag.getItem(to);
      if (Object.keys(vanillaAll(stack)).length) pieces++;
      if (own(stack).length) ours++;
    }
  }
  chest.clearAll();
  console.warn(`[KAW] ENDSTADT: ${pieces} verzauberte Stücke, ${ours} davon mit einer der Mod`);
  ok(pieces > 40 && ours >= 2 && ours < pieces / 2, `aus echten Truhen: ${ours} von ${pieces} verzauberten Stücken`);
  // Angel
  const count = { rods: 0, angler: 0, books: 0, tomes: 0 }, strange = [];
  for (let i = 0; i < 2400; i++) {
    for (const stack of loot("gameplay/fishing/treasure").flatMap(found => fished(found))) {
      if (stack.typeId === TOME) count.tomes++;
      else if (stack.typeId === "minecraft:enchanted_book") count.books++;
      else if (kindOf(stack) === "fishing_rod" && Object.keys(vanillaAll(stack)).length) count.rods++, count.angler += magicOf(stack).angler ? 1 : 0;
      for (const [id, level] of own(stack)) if (!reads(stack, id, level) || !TABLE[id]) strange.push(id);
    }
    if (i % 40 === 0) await wait(1);
  }
  console.warn(`[KAW] ANGEL ${JSON.stringify(count)}`);
  ok(count.rods > 150 && Math.abs(count.angler / count.rods - 0.38) < 0.13, `Ruten von der Angel: ${count.angler} von ${count.rods} mit Drillmeister (Java 38 %)`);
  ok(count.books > 150 && Math.abs(count.tomes / count.books - 0.23) < 0.11, `Bücher von der Angel: ${count.tomes} unserer auf ${count.books} (Java 23 %)`);
  equal(strange, [], "Geangeltes ist lesbar");
}, { seconds: 150 });

/** Was es nur als Schatz gibt: Truhen und Besiegte, und was in den Büchern stecken kann, die dort liegen. */
const HOARDS = [
  [["chests/realm/treasury", "chests/realm/armory", "entities/realm_lord"], ["armor_breaker", "lifesteal", "volley", "windstride"]],
  [["chests/mage_tower_sanctum", "chests/mage_tower_library", "entities/ice_mage"], ["frostbite", "lifesteal", "windstride"]],
  [["chests/shadow_citadel", "entities/fire_dragon_boss"], ["dragonscale", "dragonslayer"]],
  [["chests/site/dungeon_vault/3", "chests/site/dungeon_secret/6", "chests/site/dungeon_treasure/6"], ["grave_rest", "guardian_bane", "mirror_strike", "trap_sense"]],
];

probe("zauber_schaetze", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), bag = containerOf(me), spot = { x: at.x + 2, y: at.y, z: at.z };
  dimension.setBlockType(spot, "minecraft:chest");
  const chest = dimension.getBlock(spot).getComponent("minecraft:inventory").container, bare = [], strange = [], seen = new Set();
  for (const [tables, ids] of HOARDS) {
    const met = new Set();
    // (fehlt am Ende noch eine, kommt die letzte Truhe höchstens dreimal wieder dran: Eine seltene bleibt unter dreißig Büchern schon einmal aus)
    for (let n = 0; n < tables.length + 3 && (n < tables.length || ids.some(id => !met.has(id))); n++) {
      const table = tables[Math.min(n, tables.length - 1)];
      // so oft gefüllt, bis dreißig Bücher daraus kamen (höchstens vierhundertmal; die Grabesruhe ist selten)
      let books = 0, fills = 0;
      bag.clearAll();
      while (books < 30 && fills++ < 400) {
        chest.clearAll();
        dimension.runCommand(`loot insert ${spot.x} ${spot.y} ${spot.z} loot "${table}"`);
        for (let slot = 0; slot < chest.size; slot++) if (chest.getItem(slot)?.typeId === TOME) chest.moveItem(slot, books++, bag);
        if (fills % 10 === 0) await wait(1);
      }
      await wait(4);
      for (let slot = 0; slot < Math.min(books, bag.size); slot++) {
        const stack = bag.getItem(slot);
        if (own(stack).length !== 1) strange.push(`${table}: ${own(stack).length} Verzauberungen`);
        for (const [id, level] of own(stack)) {
          met.add(id);
          seen.add(id);
          if (!ids.includes(id) || level < 1 || level > MAGIC[id].max || !reads(stack, id, level)) strange.push(`${table}: ${id} ${level}`);
        }
      }
      console.warn(`[KAW] SCHATZ ${table}: ${books} Bücher aus ${fills} Truhen`);
      if (!books) bare.push(table);
    }
    equal([...met].sort(), ids, `${tables[0]}: jede dieser Verzauberungen kommt vor`);
  }
  chest.clearAll();
  equal([bare, strange], [[], []], "in jeder dieser Truhen liegt manchmal ein Buch, und es ist lesbar");
  equal(Object.keys(MAGIC).filter(id => !TABLE[id] && id !== "weight_curse" && !seen.has(id)), [], "was es weder am Tisch noch in gewöhnlichen Truhen gibt, liegt in den Schätzen");
  // ein Drache fällt: Sein Buch liegt am Boden, und wer es aufhebt, liest, was darin steckt
  bag.clearAll();
  me.addEffect("resistance", 6000, { amplifier: 255, showParticles: false });
  const boss = summonBoss("kingdomsatwar:fire_dragon_boss", dimension, { ...at, x: at.x + 12 });
  for (let i = 0; i < 400 && !boss.fighting; i++) await wait(1);
  boss.idle = 1e6;                                                     // (er greift nicht mehr an)
  await wait(45);
  boss.collapse(me);
  for (let i = 0; i < 600 && boss.valid; i++) await wait(1);
  await wait(10);
  const tomes = () => Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).filter(stack => stack?.typeId === TOME);
  for (let i = 0; i < 20 && !tomes().length; i++) {
    for (const item of dimension.getEntities({ type: "minecraft:item" })) if (item.getComponent("minecraft:item")?.itemStack.typeId === TOME) item.teleport(me.location);
    await wait(6);
  }
  const [prize] = tomes(), [[id, level] = []] = prize ? own(prize) : [[]];
  console.warn(`[KAW] DRACHE: ${tomes().length} Buch, ${id} ${level}`);
  ok(["dragonslayer", "dragonscale"].includes(id) && reads(prize, id, level), `Pyrrhon hinterlässt ein Buch: ${id} ${level}`);
}, { seconds: 150 });

/** Worauf jede hier am Amboss kommt. */
const PIECE = { dragonslayer: "iron_sword", frostbite: "iron_axe", lifesteal: "iron_spear", armor_breaker: "diamond_axe", volley: "bow", dragonscale: "iron_leggings", windstride: "iron_boots", weight_curse: "iron_helmet",
  thunderstrike: "diamond_sword", venom: "golden_axe", steadfast: "iron_chestplate", vitality: "diamond_chestplate", owl_eye: "diamond_helmet", leaping: "diamond_boots", angler: "fishing_rod", trap_sense: "golden_boots",
  mirror_strike: "golden_sword", grave_rest: "shield", guardian_bane: "trident" };

probe("zauber_amboss", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = containerOf(me), spot = { x: at.x + 2, y: at.y, z: at.z };
  dimension.setBlockType(spot, "minecraft:anvil");
  me.addLevels(500);
  /** Buch in die Hand, das andere daneben, Amboss antippen, Stück wählen. Gibt zurück, was dann daran ist und was es kostete. */
  const apply = async (book, stack, choice) => {
    bag.clearAll();
    bag.setItem(0, book);
    bag.setItem(4, stack);
    me.selectedSlotIndex = 0;
    await wait(20);                                                    // so lange braucht ein simulierter Spieler, bis er denselben Block wieder antippt
    const before = me.level;
    answers(me, [choice]);
    await act("useOnBlock", 0, spot, "Up");
    await wait(6);
    return { after: bag.getItem(4), hand: bag.getItem(0), cost: before - me.level };
  };
  equal(Object.keys(PIECE).sort(), Object.keys(MAGIC).sort(), "ein Stück für jede");
  const wrong = [], costs = [];
  for (const [id, item] of Object.entries(PIECE)) {
    const { max } = MAGIC[id], { after, hand, cost } = await apply(tome(id, max), new ItemStack(`minecraft:${item}`), "item.");
    costs.push(`${id} ${cost}`);
    if (JSON.stringify(magicOf(after)) !== JSON.stringify({ [id]: max }) || !reads(after, id, max) || hand || cost < 1) wrong.push(`${id} auf ${item}: ${JSON.stringify(magicOf(after))}, lesbar ${reads(after, id, max)}, Buch ${hand ? "noch da" : "fort"}, ${cost} Stufen`);
  }
  console.warn(`[KAW] AMBOSS ${costs.join(", ")}`);
  equal(wrong, [], "jede lässt sich am Amboss auftragen, steht dann daran und kostet Stufen und das Buch");
  // zwei gleiche Bücher werden eins der nächsten Stufe
  const twin = await apply(tome("lifesteal", 2), tome("lifesteal", 2), "enchanted_tome");
  equal([twin.after?.typeId, magicOf(twin.after), twin.hand ?? null], [TOME, { lifesteal: 3 }, null], "Lebensraub II und II gibt III");
  // was sich nicht verträgt, kommt nicht zusammen
  const sharp = spelled("minecraft:iron_sword", "sharpness", 3);
  sharp.setDynamicProperty("kaw:seen", true);                          // (sonst gälte es als Fund, und mit etwas Glück läge schon eine der Mod darauf)
  const barred = await apply(tome("dragonslayer", 3), sharp, "iron_sword");
  equal([magicOf(barred.after), magicOf(barred.hand), barred.cost], [{}, { dragonslayer: 3 }, 0], "Drachentöter und Schärfe vertragen sich nicht, das Buch bleibt");
  // gleiche Stufe auf dem Stück: die nächste
  const next = await apply(tome("dragonslayer", 2), enchant(new ItemStack("minecraft:iron_sword"), "dragonslayer", 2), "iron_sword");
  equal(magicOf(next.after), { dragonslayer: 3 }, "zu Drachentöter II am Schwert gibt ein Buch II Stufe III");
  ok(next.cost > 0, `das kostet ${next.cost} Stufen`);
}, { seconds: 60 });

probe("zauber_befehl", async ({ ok, equal, player, wait }) => {
  const { me } = await player(), bag = containerOf(me);
  me.selectedSlotIndex = 0;
  const say = async (text, stack) => {
    bag.clearAll();
    if (stack) bag.setItem(0, new ItemStack(stack));
    await wait(2);
    let done;
    try {
      done = me.runCommand(text).successCount;
    } catch (error) {
      done = `${error}`;
    }
    await wait(4);
    return done;
  };
  for (const [text, stack, wanted, note] of [["dragonslayer 3", "minecraft:iron_sword", { dragonslayer: 3 }, "Stufe III"], ["dragonslayer", "minecraft:iron_sword", { dragonslayer: 3 }, "ohne Stufe: die höchste"], ["volley 1", "minecraft:bow", { volley: 1 }, "Bogen"]]) {
    const done = await say(`kingdomsatwar:verzaubern ${text}`, stack);
    equal(magicOf(bag.getItem(0)), wanted, `Befehl ${text} (${note}, ${done})`);
  }
  await say("kingdomsatwar:verzaubern owl_eye 1", "minecraft:iron_sword");
  equal([magicOf(bag.getItem(0)), countOf(me, stack => stack.typeId === TOME && !!magicOf(stack).owl_eye)], [{}, 1], "passt es nicht auf das Stück, gibt es das Buch");
  await say("kingdomsatwar:verzaubern dragonslayer 9", "minecraft:iron_sword");
  equal([magicOf(bag.getItem(0)), countOf(me, stack => stack.typeId === TOME)], [{}, 0], "eine Stufe, die es nicht gibt, bewirkt nichts");
  // dasselbe im Verwaltungsmenü
  bag.clearAll();
  bag.setItem(0, new ItemStack("minecraft:iron_sword"));
  await wait(2);
  answers(me, ["kaw.craft.admin.magic", "enchantment.kingdomsatwar.lifesteal", " II\""]);
  await openAdmin(me);
  await wait(4);
  equal(magicOf(bag.getItem(0)), { lifesteal: 2 }, "Verwaltungsmenü: Lebensraub II");
  answers(me, ["kaw.craft.admin.magic", "kaw.craft.admin.magic.all"]);
  await openAdmin(me);
  await wait(4);
  const all = magicOf(bag.getItem(0));
  equal(all, { lifesteal: 3, dragonslayer: 3, frostbite: 2, mirror_strike: 3, grave_rest: 1 }, "… und alles, was passt und sich verträgt");
  ok(Object.entries(all).every(([id, level]) => reads(bag.getItem(0), id, level)), "alle fünf stehen am Schwert");
}, { seconds: 30 });
