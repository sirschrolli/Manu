// Schmiede, Runen, Verzauberungen, Flüche und Priester, Beutestempel, Schneider, Glasbläser.
import { EnchantmentType, ItemStack, world } from "@minecraft/server";
import { answers, probe } from "./lib/probe.js";
import { bot } from "./lib/bot.js";
import { playing, quit } from "../craft/play.js";
import { set as choose } from "../hero/settings.js";
import { countOf, give } from "../craft/bag.js";
import { choices, curse, liftPrice } from "../craft/curses.js";
import { enchant, joined, MAGIC, refused, tableGift, tome } from "../craft/enchant.js";
import { outfit, outfitStats, refit, spellShare, strength, strikeBonus } from "../craft/gear.js";
import { windowOf, windowStack } from "../craft/glass.js";
import { curseOf, forgeOf, isArmor, isWeapon, magicOf, materials, runeOf } from "../craft/pieces.js";
import { inscribe } from "../craft/runes.js";
import { BEST_HALF, GOOD_HALF, gradeOf, setGrade } from "../craft/smith.js";
import { redeem, stamp } from "../craft/stamps.js";
import { dishOnCard } from "../craft/kitchen.js";
import { stat } from "../core/stats.js";
import { watchTexts } from "../core/text.js";
import { ask, on } from "../core/bus.js";
import { armorOf } from "../core/attributes.js";
import { total } from "../core/coins.js";
import { BANNERS } from "../craft/dyes.js";
import { equip, placesOf, unequip } from "../hero/worn.js";
import { wears } from "../war/realm/disguise.js";
import { greatRealms } from "../war/realm/realms.js";

const lore = stack => JSON.stringify(stack.getRawLore());

probe("ausruestung", async ({ ok, equal, player, dimension, at, wait }) => {
  // Rechnen
  equal([3, 4, 6, 8, 10].map(gradeOf), [0, 1, 2, 3, 4], "Güte aus Schlägen");
  ok([GOOD_HALF, BEST_HALF].every(half => half.length === 5 && half.every((w, i) => !i || w < 0.9 * half[i - 1])), "Zone und goldene Mitte werden mit jedem Schlag sichtbar schmaler");
  const s = id => new ItemStack(id), feats = [];
  on("feat", ({ id }) => feats.push(id.replace(/^\w+\//, "")));
  equal([spellShare(0), Math.round(spellShare(16) * 1000), Math.round(spellShare(16, 0) * 1000)], [0, 267, -1778], "Schutzzauber wirken 1,15-mal so stark, unter toter Magie gar nicht");
  equal(outfitStats([curse(inscribe(setGrade(s("minecraft:iron_helmet"), 3), "berkano"), "binding"), enchant(inscribe(s("minecraft:iron_boots"), "laguz"), "leaping", 2)], undefined).values,
    { armor: 4.5, toughness: 2, oxygen: 1, swim: 0.15, jump: 0.8, safe_fall: 2, ench_leaping: 2 }, "was Güte, Fluch, Runen und Verzauberungen geben");
  equal(outfitStats([], setGrade(s("minecraft:iron_pickaxe"), 4)).values, { efficiency: 6 }, "legendäre Spitzhacke");
  equal([isWeapon(s("minecraft:iron_sword")), isWeapon(s("minecraft:iron_pickaxe")), isArmor(s("kingdomsatwar:steel_helmet")), isArmor(s("minecraft:elytra"))], [true, false, true, false], "Arten");
  equal([materials(s("minecraft:iron_axe")), materials(s("kingdomsatwar:steel_sword")), materials(s("minecraft:stick")) ?? null], [["minecraft:iron_ingot"], ["kingdomsatwar:steel_ingot"], null], "Material");
  equal([joined(1, 1, 3), joined(0, 2, 3), joined(3, 3, 3)], [2, 2, 3], "Stufen zusammenlegen");
  equal([refused(s("minecraft:iron_sword"), "volley", 1) ?? null, refused(enchant(s("minecraft:iron_sword"), "venom", 1), "frostbite", 1) ?? null, refused(s("minecraft:bow"), "volley", 1) ?? null], ["kind", "exclusive", null], "was worauf passt");
  equal(choices(s("minecraft:iron_sword")), ["blood", "hunger", "restless", "darkness"], "Flüche einer Waffe");
  equal([liftPrice(s("minecraft:iron_sword")), liftPrice(s("minecraft:diamond_sword")), liftPrice(s("minecraft:netherite_axe"))], [81, 162, 243], "Preis des Priesters");
  let gifts = 0;
  for (let i = 0; i < 2000; i++) if (tableGift("chest", 9, { seat: 2, shelves: 15 }, { protection: 3 })) gifts++;
  ok(gifts > 930 && gifts < 1170, `Zaubertisch, Brustplatte, volle Regale: ${gifts} von 2000 (Java 1050)`);

  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container, worn = me.getComponent("minecraft:equippable");
  const FREE = 7;                                                      // eine leere Hand: Auf dem letzten Platz liegt die Chronik
  const tap = async (block, slot) => {
    me.selectedSlotIndex = slot;
    await act("lookAt", block.center());
    await act("interactBlock", block.location, "West");
    await wait(4);
  };
  const place = (dx, id) => {
    const block = dimension.getBlock({ x: at.x + dx, y: at.y, z: at.z });
    block.setType(id);
    return block;
  };

  // Schmiede
  const anvil = place(2, "kingdomsatwar:smithing_anvil");
  bag.setItem(0, s("minecraft:iron_sword"));
  give(me, "minecraft:iron_ingot", 2);
  await tap(anvil, 0);
  const pace = await bot(me, wait);
  await wait(4);
  const sword = bag.getItem(0);
  ok(forgeOf(sword) >= 2, `geschmiedet: Güte ${forgeOf(sword)}`);
  equal(countOf(me, x => x.typeId === "minecraft:iron_ingot"), 1, "ein Barren verbraucht");
  ok(lore(sword).includes("tooltip.kingdomsatwar.forge_quality"), "Güte steht am Schwert");
  // einfache Anzeige: dasselbe Spiel als Textzeile (auf Platz 1 liegt der letzte Barren)
  choose(me, "games", "line");
  bag.setItem(3, s("minecraft:iron_sword"));
  await wait(20);                                                      // so lange braucht ein simulierter Spieler, bis er denselben Block wieder antippt
  await tap(anvil, 3);
  ok(playing(me), "der Amboss fängt wieder an");
  const asText = await bot(me, wait) ?? 0;
  choose(me, "games", "picture");
  await wait(4);
  ok(forgeOf(bag.getItem(3)) >= 2, `auch als Textzeile: Güte ${forgeOf(bag.getItem(3))}`);
  ok(pace < 2.5 && asText > 7, `Nachrichten je Sekunde: als Bild ${pace.toFixed(1)}, als Textzeile ${asText.toFixed(1)}`);
  console.warn(`[KAW] SPIEL Schmieden: ${pace.toFixed(2)} Nachrichten je Sekunde als Bild, ${asText.toFixed(2)} als Textzeile`);
  // aufgehört: Das Material liegt gleich im Feuer und ist fort (Java 1.1.2); ohne Material fängt er gar nicht an
  const iron = () => countOf(me, x => x.typeId === "minecraft:iron_ingot"), told = [];
  watchTexts((who, kind, text) => who.id === me.id && told.push(JSON.stringify(text)));
  bag.setItem(3, s("minecraft:iron_sword"));
  give(me, "minecraft:iron_ingot", 1);
  await wait(20);
  await tap(anvil, 3);
  equal([playing(me), iron()], [true, 0], "Der Barren liegt nicht gleich im Feuer");
  await wait(20);
  quit(me);
  await wait(4);
  equal([playing(me), iron(), forgeOf(bag.getItem(3)) ?? 0], [false, 0, 0], "Aufgehört: Barren zurück oder Stück geschmiedet");
  ok(told.some(text => text.includes("smithing_anvil.wasted")), "Niemand sagt ihm, dass das Material verloren ist");
  await wait(20);
  await tap(anvil, 3);
  ok(!playing(me) && told.some(text => text.includes("smithing_anvil.material")), "Ohne Material geht es trotzdem los");
  watchTexts(undefined);
  bag.setItem(3, undefined);
  give(me, "minecraft:iron_ingot", 1);

  // Schaden: derselbe Hieb mit und ohne (an einem Kamel: Es hält still und schlägt nicht zurück)
  const camel = dimension.spawnEntity("minecraft:camel", { x: at.x - 2, y: at.y, z: at.z });
  let last = 0;
  const watch = world.afterEvents.entityHurt.subscribe(e => e.hurtEntity.id === camel.id && (last = e.damage));
  const hit = async stack => {
    bag.setItem(0, stack);
    me.selectedSlotIndex = 0;
    me.teleport({ x: at.x - 0.2, y: at.y, z: at.z + 0.5 }, { facingLocation: camel.location });
    camel.getComponent("minecraft:health").resetToMaxValue();
    camel.addEffect("slowness", 200, { amplifier: 10 });
    await wait(14);
    last = 0;
    await act("attack", camel.id);
    await wait(3);
    return last;
  };
  const plain = await hit(s("minecraft:iron_sword"));
  const strong = await hit(inscribe(setGrade(s("minecraft:iron_sword"), 4), "thurisaz"));
  ok(plain > 0 && Math.abs(strong - plain - 4) < 0.6, `legendär mit Thurisaz: ${plain} -> ${strong}`);
  equal(strikeBonus(curse(s("minecraft:iron_sword"), "hunger"), camel), 3, "verflucht: +3");
  // Verzauberungen von Minecraft: Schärfe gibt das Spiel selbst (1,25 je Stufe), auf dem Bannhammer (14 Schaden) wirkt sie doppelt: 4,25 × 2
  const spelled = (id, name, n) => {
    const stack = s(id);
    stack.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType(name), level: n });
    return stack;
  };
  const husk = dimension.spawnEntity("minecraft:husk", { x: at.x - 4, y: at.y, z: at.z });
  equal([strength(s("kingdomsatwar:bannhammer")), strength(s("minecraft:trident")), strikeBonus(spelled("minecraft:diamond_sword", "sharpness", 5), camel), strikeBonus(spelled("kingdomsatwar:bannhammer", "sharpness", 5), camel),
    strikeBonus(spelled("minecraft:diamond_sword", "smite", 4), husk), strikeBonus(spelled("kingdomsatwar:bannhammer", "smite", 4), husk), strikeBonus(spelled("kingdomsatwar:creator_scepter", "sharpness", 1), camel) > 2], [2, 1, 0, 2.5, 2, 14, true], "Schärfe und Bann auf starken Waffen");
  husk.remove();
  await hit(inscribe(s("minecraft:iron_sword"), "isa"));
  ok(camel.getEffect("slowness"), "Isa bremst");
  const health = me.getComponent("minecraft:health");
  health.setCurrentValue(20);
  await hit(curse(s("minecraft:iron_sword"), "blood"));
  ok(health.currentValue <= 19.5, `Blutzoll: ${health.currentValue}`);
  world.afterEvents.entityHurt.unsubscribe(watch);
  camel.remove();
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });

  // Rüstung: Werte
  worn.setEquipment("Chest", enchant(inscribe(setGrade(s("minecraft:iron_chestplate"), 4), "uruz"), "vitality", 2));
  worn.setEquipment("Feet", inscribe(enchant(s("minecraft:iron_boots"), "windstride", 2), "ehwaz"));
  refit(me);                                                           // was ein Script anlegt, meldet das Spiel nicht
  await wait(2);
  equal([stat(me, "health"), Math.round(stat(me, "speed") * 100), stat(me, "ench_vitality")], [5, 16, 2], "Lebenskraft, Uruz, Windschritt, Ehwaz");
  equal([armorOf(me).worn, armorOf(me).armor, armorOf(me).toughness, stat(me, "knockback"), !!outfit(me)], [8, 10, 1.5, 0.1, true], "legendärer Harnisch: zwei Punkte Rüstung, anderthalb Härte, fester Stand");
  worn.setEquipment("Chest", undefined);
  worn.setEquipment("Feet", enchant(s("minecraft:iron_boots"), "trap_sense", 2));
  worn.setEquipment("Legs", s("kingdomsatwar:dungeon_warden_leggings"));
  refit(me);
  await wait(21);                                                      // (was ein Script anlegt, sieht gear/armor.js erst bei seinem Blick je Sekunde)
  equal(ask("trap_factor", { player: me }, 1), 0.25, "Fallengespür und ein Teil der Wächterrüstung: ein Viertel kommt an");
  worn.setEquipment("Legs", undefined);
  worn.setEquipment("Feet", undefined);
  bag.clearAll();

  // Runenschmiede
  const forge = place(3, "kingdomsatwar:rune_forge");
  bag.setItem(0, s("minecraft:iron_axe"));
  give(me, "kingdomsatwar:kenaz_rune_stone", 2);
  me.addLevels(9);
  answers(me, ["kenaz", "iron_axe"]);
  await tap(forge, FREE);
  await wait(4);
  equal([runeOf(bag.getItem(0)), me.level, countOf(me, x => x.typeId === "kingdomsatwar:kenaz_rune_stone")], ["kenaz", 4, 1], "Kenaz eingesetzt, fünf Stufen");

  // Buch am Amboss
  bag.setItem(1, tome("lifesteal", 2));
  me.addLevels(20);
  const before = me.level;
  answers(me, ["iron_axe"]);
  await tap(anvil, 1);
  await wait(4);
  equal([magicOf(bag.getItem(0)), bag.getItem(1) ?? null], [{ lifesteal: 2 }, null], "Lebensraub aufgetragen");
  ok(me.level < before, `kostet ${before - me.level} Stufen`);
  ok(runeOf(bag.getItem(0)) === "kenaz" && lore(bag.getItem(0)).includes("enchantment.kingdomsatwar.lifesteal"), "Rune bleibt, Zeile steht daran");
  bag.clearAll();

  // Beutestempel
  equal(dishOnCard(redeem(Object.assign(s("kingdomsatwar:recipe_card"), {})) ?? s("minecraft:stick")) ?? null, null, "ohne Stempel nichts");
  const stamped = (id, text) => {
    const stack = s(id);
    stack.setLore([stamp(text)]);
    return stack;
  };
  bag.addItem(stamped("kingdomsatwar:recipe_card", "card:nether"));
  bag.addItem(stamped("kingdomsatwar:enchanted_tome", "ench:realm"));
  bag.addItem(stamped("minecraft:diamond_sword", "curse"));
  await wait(6);
  ok(dishOnCard(bag.getItem(0)), "Karte hat ein Rezept");
  ok(Object.keys(magicOf(bag.getItem(1))).every(id => ["lifesteal", "armor_breaker", "volley", "windstride"].includes(id)) && Object.keys(magicOf(bag.getItem(1))).length === 1, `Buch: ${bag.getItem(1)?.getDynamicProperty("kaw:ench")}`);
  ok(curseOf(bag.getItem(2)), "Schwert verflucht");

  // Priester
  const priest = dimension.spawnEntity("kingdomsatwar:priest", { x: at.x + 0.5, y: at.y, z: at.z + 2.5 });
  bag.setItem(3, new ItemStack("kingdomsatwar:gold_coin", 3));
  bag.swapItems(2, 0, bag);
  me.selectedSlotIndex = 0;
  await wait(5);
  await act("lookAtEntity", priest.id);
  await act("interactEntity", priest.id);
  await wait(6);
  equal([curseOf(bag.getItem(0))?.lifted, total(me)], [true, 81], "geläutert für zwei Gold (Diamant)");
  priest.remove();
  bag.clearAll();

  // Schneider
  const table = place(4, "kingdomsatwar:tailor_table");
  bag.setItem(0, s("kingdomsatwar:hood"));
  bag.setItem(1, s("minecraft:red_dye"));
  answers(me, ["hood", "kaw.color.red"]);
  await tap(table, FREE);
  await wait(4);
  const hood = bag.getItem(0);
  ok(hood?.getComponent("minecraft:dyeable")?.color?.red > 0.6 && lore(hood).includes("kaw.color.red") && !bag.getItem(1), `rote Kapuze ${JSON.stringify(hood?.getComponent("minecraft:dyeable")?.color ?? null)}`);
  await act("chat", "x");
  me.runCommand("give @s banner 1 4");
  await wait(3);
  answers(me, ["hood", "kaw.color.blue"]);
  await tap(table, FREE);
  await wait(4);
  ok(lore(bag.getItem(0)).includes("kaw.color.blue") && countOf(me, x => x.typeId === "minecraft:banner") === 1, "Banner als Vorlage");
  bag.clearAll();
  const realm = greatRealms()[0];
  bag.setItem(0, s("kingdomsatwar:tabard"));
  bag.setItem(1, s(`minecraft:${realm.dye}_dye`));
  answers(me, ["tabard", `color.${realm.dye}`]);
  await tap(table, FREE);
  await wait(4);
  // bloß gefärbt täuscht er niemanden, nach dem Banner des Reichs schon
  const dyed = lore(bag.getItem(0)), [rack] = placesOf("tabard");
  equip(me, 0);
  equal([wears(me, realm), dyed.includes("garment.disguise")], [false, false], `Wappenrock in der Farbe von ${realm.id}`);
  unequip(me, rack);
  await wait(2);
  me.runCommand(`give @s banner 1 ${BANNERS.indexOf(realm.dye)}`);
  await wait(3);
  answers(me, ["tabard", `color.${realm.dye}`]);
  await tap(table, FREE);
  await wait(4);
  const at0 = Array.from({ length: bag.size }, (_, i) => i).find(i => bag.getItem(i)?.typeId === "kingdomsatwar:tabard"), tabard = bag.getItem(at0);
  equip(me, at0);
  equal([wears(me, realm), lore(tabard).includes("garment.disguise")], [true, true], `Wappenrock nach dem Banner von ${realm.id}`);
  unequip(me, rack);
  bag.clearAll();

  // Glas
  const bench = place(5, "kingdomsatwar:glass_bench");
  give(me, "minecraft:glass_pane", 6);
  give(me, "minecraft:green_dye", 1);
  give(me, "minecraft:white_dye", 1);
  answers(me, ["window.dragon", "color.green", "color.white"]);
  await tap(bench, FREE);
  await wait(4);
  equal([countOf(me, x => x.typeId === "kingdomsatwar:window_dragon"), countOf(me, x => x.typeId === "minecraft:glass_pane"), countOf(me, x => /_dye$/.test(x.typeId))], [4, 2, 0], "vier Drachenfenster");
  equal(windowOf(windowStack("sun", "red", "black")), { pattern: "sun", ground: "red", figure: "black" }, "Farben stehen am Fenster");
  const slot = Array.from({ length: 36 }, (_, i) => i).find(i => bag.getItem(i)?.typeId === "kingdomsatwar:window_dragon");
  bag.swapItems(slot, 0, bag);
  me.selectedSlotIndex = 0;
  await act("lookAt", { x: at.x + 0.5, y: at.y - 0.1, z: at.z - 1.5 });
  await act("useOnBlock", 0, { x: at.x, y: at.y - 1, z: at.z - 2 }, "Up");
  await wait(5);
  const window = dimension.getBlock({ x: at.x, y: at.y, z: at.z - 2 });
  equal([window.typeId, ...["pattern", "ground", "figure", "axis"].map(name => window.permutation.getState(`kaw:${name}`))], ["kingdomsatwar:stained_window", "dragon", "green", "white", "x"], "gesetzt in seinen Farben");
  await act("breakBlock", window.location, "Up");
  await wait(20);
  const drop = [...dimension.getEntities({ type: "minecraft:item" })].map(e => e.getComponent("minecraft:item").itemStack), left = countOf(me, x => x.typeId === "kingdomsatwar:window_dragon");
  ok(left === 4 || drop.some(x => windowOf(x)?.figure === "white"), `Fenster kommt zurück (${left}, ${drop.map(x => x.typeId)})`);
  ok(MAGIC.volley.max === 1, "Pfeilhagel hat eine Stufe");
  equal(ask("enchantments", { item: enchant(s("minecraft:bow"), "volley", 1) }), ["volley"], "Antwort für die Fortschritte");
  const wanted = ["forge", "runes", "cursed_item", "curse_lifted", "tailor", "coat_of_arms", "glassblower"], lacking = wanted.filter(id => !feats.includes(id));
  equal(lacking, [], `gemeldete Erfolge (${[...new Set(feats)]})`);
}, { seconds: 110 });
