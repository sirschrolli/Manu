// Das Zubehör: anlegen, tauschen, ablegen, Werte, Sonderwirkungen, Tod – und was andere Themen darüber erfragen.
import { ItemStack, ItemTypes, world } from "@minecraft/server";
import { answer, ask, on } from "../core/bus.js";
import { stat } from "../core/stats.js";
import { ACCESSORIES } from "../data/accessories.js";
import { set } from "../hero/settings.js";
import { freeze, thaw } from "../hero/freeze.js";
import { openHero } from "../hero/menu_window.js";
import { hero, levelFor } from "../hero/state.js";
import { earned } from "../hero/tree.js";
import { equip, jewelsWorn, pieces, sheetOf, unequip, worn } from "../hero/worn.js";
import { impact, mirrorAlly, rebirth, starShield, stopTime } from "../hero/worn_effects.js";
import { openAdmin } from "../core/admin.js";
import { wearing } from "../items/outfit.js";
import { bag, blessed, count, dummy, fill, items, life, sweepUp, watch } from "./lib/hero.js";
import { answers, probe } from "./lib/probe.js";

const own = name => `kingdomsatwar:${name}`;
const put = (player, slot, name) => bag(player).setItem(slot, new ItemStack(own(name)));
/** Legt genau diese Teile an (alles andere kommt weg). */
function don(player, ...names) {
  for (const place of Object.keys(worn(player))) unequip(player, Number(place));
  bag(player).clearAll();
  names.forEach((name, i) => (put(player, i, name), equip(player, i)));
  bag(player).clearAll();
}

probe("Held: Zubehör", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const names = Object.keys(ACCESSORIES);
  equal(names.filter(name => !ItemTypes.get(own(name))), [], "jedes Teil gibt es als Gegenstand");
  equal(names.filter(name => Object.keys(ACCESSORIES[name].stats).length && !Object.keys(sheetOf([name])).length), [], "jeder Wert bedeutet etwas");

  // aus der Hand anlegen: benutzen
  put(me, 0, "strength_ring");
  me.selectedSlotIndex = 0;
  await act("use", 0);
  await wait(3);
  equal([pieces(me), bag(me).getItem(0)?.typeId], [["strength_ring"], undefined], "in der Hand benutzt: angelegt");
  equal(stat(me, "attack"), 1.5, "Ring der Stärke");
  // zwei gleiche wirken einmal; ein dritter Ring tauscht mit dem ersten
  put(me, 0, "strength_ring");
  equip(me, 0);
  equal([Object.keys(worn(me)).length, stat(me, "attack"), jewelsWorn(me)], [2, 1.5, 2], "zwei gleiche Ringe wirken nur einmal");
  put(me, 0, "life_ring");
  equip(me, 0);
  equal([worn(me)[3].id, worn(me)[4].id, bag(me).getItem(0)?.typeId], [own("life_ring"), own("strength_ring"), own("strength_ring")], "der dritte tauscht mit dem ersten");
  await wait(3);
  equal(me.getComponent("minecraft:health").effectiveMax, 24, "Ring des Lebens: zwei Herzen mehr");
  bag(me).clearAll();
  // alles auf einmal: sieben Schmuckstücke und die Kleidung
  don(me, "swiftness_ring", "warding_ring", "ember_amulet", "heart_amulet", "quick_bracelet", "thorn_bracelet", "vitality_belt", "hood", "tabard", "cloak", "backpack");
  equal([Object.keys(worn(me)).length, jewelsWorn(me)], [11, 7], "elf Plätze");
  equal([stat(me, "speed"), stat(me, "armor"), stat(me, "protection_fire"), stat(me, "melee"), stat(me, "thorns"), stat(me, "health"), stat(me, "revive")], [0.1, 2, 0.5, 0.1, 0.25, 6, 1], "Werte zusammen");
  equal(wearing(me), { hood: 1, tabard: 1, cloak: 1, pack: 1 }, "Kleidung und Rucksack sind zu sehen");
  equal(ask("worn", { player: me }, []).length, 7, "andere Themen erfahren den Schmuck");
  equal([ask("meter", { player: me, id: "jewels_worn" }), ask("meter", { player: me, id: "branch/warrior" }), ask("meter", { player: me, id: "branches" })], [7, 0, 0], "Zahlen für die Fortschritte");
  // ein Fluch lässt allen Schmuck schweigen
  let cursed = true;
  answer("jewels_silent", ({ player: who }) => (cursed && who.id === me.id ? true : undefined));
  await wait(45);
  equal([stat(me, "armor"), ask("worn", { player: me }, [])], [0, []], "Fluch: Der Schmuck schweigt");
  cursed = false;
  await wait(45);
  equal(stat(me, "armor"), 2, "Fluch vorbei: Er spricht wieder");
  // ablegen: Name, Beschreibung und Farbe bleiben
  don(me);
  equal([Object.keys(worn(me)).length, stat(me, "health"), wearing(me)], [0, 0, { hood: 0, tabard: 0, cloak: 0, pack: 0 }], "alles abgelegt");
  const cloak = new ItemStack(own("cloak"));
  cloak.nameTag = "Mantel";
  cloak.setLore(["§7eine Zeile"]);
  cloak.setDynamicProperty("kaw:probe", 7);
  cloak.getComponent("minecraft:dyeable").color = { red: 0.2, green: 0.4, blue: 0.8 };
  bag(me).setItem(2, cloak);
  equip(me, 2);
  unequip(me, 10);
  const again = bag(me).getItem(0) ?? bag(me).getItem(2);
  equal([again?.nameTag, again?.getDynamicProperty("kaw:probe"), again?.getRawLore().length, Math.round((again?.getComponent("minecraft:dyeable").color?.blue ?? 0) * 10)], ["Mantel", 7, 1, 8], "der Umhang kommt genauso zurück");
  equal(JSON.stringify(freeze(thaw(freeze(cloak)))), JSON.stringify(freeze(cloak)), "aufheben und wiederherstellen");
  bag(me).clearAll();

  // Die einfachen Fenster (das gezeichnete: held_fenster.js): Held > Zubehör > aus dem Gepäck > Teil > anlegen; dann antippen und ablegen
  set(me, "windows", "plain");
  put(me, 5, "moon_amulet");
  answers(me, ["gui.kingdomsatwar.accessories.title", "kaw.hero.worn.from_bag", "item.kingdomsatwar:moon_amulet", "kaw.hero.worn.wear"]);
  await openHero(me);
  equal([pieces(me), stat(me, "night_vision")], [["moon_amulet"], 1], "im Fenster angelegt");
  answers(me, ["gui.kingdomsatwar.accessories.title", "item.kingdomsatwar:moon_amulet", "kaw.hero.worn.take_off"]);
  await openHero(me);
  equal([pieces(me), count(me, own("moon_amulet"))], [[], 1], "im Fenster abgelegt");
  // Spielleiter: Punkte schenken, Baum leeren, ein Teil geben
  me.setGameMode("Creative");
  answers(me, ["kaw.admin.points", [50]]);
  await openAdmin(me);
  equal(earned(hero(me)) - levelFor(hero(me).xp), 50, "Spielleiter schenkt Punkte");
  answers(me, ["kaw.admin.worn", "accessory.kingdomsatwar.slot.belt", "item.kingdomsatwar:power_belt", "kaw.admin.worn.give"]);
  await openAdmin(me);
  equal(count(me, own("power_belt")), 1, "Spielleiter gibt Zubehör");
  answers(me, ["kaw.admin.points", [0]]);
  await openAdmin(me);
  me.setGameMode("Survival");
  bag(me).clearAll();

  // Tod: Es fällt mit dem Inventar – außer, die Welt behält alles
  don(me, "strength_ring", "backpack");
  world.gameRules.keepInventory = true;
  me.kill();
  await wait(5);
  await act("respawn");
  await wait(20);
  equal(Object.keys(worn(me)).length, 2, "keepInventory: Er behält es");
  world.gameRules.keepInventory = false;
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  await wait(5);
  me.kill();
  await wait(10);
  const lying = items(dimension, at, 6).map(stack => stack.typeId).sort();
  equal([Object.keys(worn(me)).length, lying], [0, [own("backpack"), own("strength_ring")]], "Tod: Alles fällt zu Boden");
  sweepUp(dimension, at);
  await act("respawn");
}, { seconds: 60 });

probe("Held: Wirkung des Schmucks", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  const meter = watch(), foe = dummy(dimension, "minecraft:zombie", { x: at.x + 3.5, y: at.y, z: at.z + 0.5 });
  world.setTimeOfDay(18000);
  const home = () => (me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }), foe.teleport({ x: at.x + 3.5, y: at.y, z: at.z + 0.5 }));
  const taken = async (names, amount = 4, by = foe) => {
    don(me, ...names);
    await wait(12);
    fill(me);
    fill(foe);
    home();
    await wait(1);
    meter.clear();
    me.applyDamage(amount, { cause: "entityAttack", damagingEntity: by });
    await wait(2);
    return meter.of(me)[0];
  };
  const plain = await taken([]), warded = await taken(["deathwatch_ring"]);
  // (der Ring gibt noch einen Punkt Rüstung dazu)
  ok(warded / plain > 0.6 && warded / plain < 0.67, `Ring der Totenwache: ${warded} statt ${plain}`);
  await taken(["forge_heart"]);
  ok(foe.getComponent("minecraft:onfire"), "Essenherz: Der Angreifer brennt");
  foe.extinguishFire(false);
  foe.removeEffect("slowness");
  await taken(["frost_heart"]);
  ok(foe.getEffect("slowness"), "Frostherz: Der Angreifer erstarrt");
  foe.removeEffect("slowness");
  await taken(["pocket_watch"]);
  ok(foe.getEffect("slowness")?.amplifier === 4, `Taschenuhr: ${foe.getEffect("slowness")?.amplifier}`);
  ok(!stopTime(me), "… und muss danach aufgezogen werden");
  // unter zwei und unter vier Herzen
  don(me, "scarab_amulet", "meteor_amulet");
  await wait(12);
  me.getComponent("minecraft:health").setCurrentValue(5);
  me.applyDamage(2, { cause: "contact" });
  await wait(2);
  ok(me.getEffect("regeneration") && me.getEffect("absorption"), "Skarabäus und Sternenschild");
  ok(!rebirth(me) && !starShield(me), "… beide ruhen danach");
  for (const id of ["regeneration", "absorption"]) me.removeEffect(id);
  me.addEffect("blindness", 100);
  ok(!me.getEffect("blindness"), "Skarabäus: keine Blindheit");
  don(me, "weaver_ring");
  me.addEffect("poison", 100);
  ok(!me.getEffect("poison"), "Ring der Weberin: kein Gift");
  // Meteorring: aus fünf Blöcken neben den Feind
  dimension.runCommand(`fill ${Math.floor(at.x) - 1} ${Math.floor(at.y)} ${Math.floor(at.z) - 1} ${Math.floor(at.x) + 2} ${Math.floor(at.y) + 9} ${Math.floor(at.z) + 1} air`);     // (ein Baum fing ihn sonst auf)
  don(me, "meteor_ring");
  fill(foe);
  fill(me);
  foe.teleport({ x: at.x + 2, y: at.y, z: at.z + 0.5 });
  meter.clear();
  me.teleport({ x: at.x + 0.5, y: at.y + 6, z: at.z + 0.5 });
  for (let i = 0; i < 40 && !meter.of(foe).length; i++) await wait(1);
  ok(meter.of(foe)[0] > 2, `Meteorring: ${JSON.stringify(meter.of(foe))}`);
  // Spiegelbild: steht neben ihm, trägt seine Waffe und schlägt den Feind
  don(me, "mirror_ring");
  bag(me).setItem(0, new ItemStack("minecraft:diamond_sword"));
  me.selectedSlotIndex = 0;
  home();
  foe.addEffect("resistance", 400, { amplifier: 3 });
  await wait(12);
  fill(foe);
  meter.clear();
  blessed(me);
  const image = mirrorAlly(me);
  ok(image?.isValid && image.nameTag === [...me.name].reverse().join(""), `Spiegelbild: ${image?.nameTag}`);
  image?.applyDamage(5, { cause: "entityAttack", damagingEntity: me });
  equal(image && life(image), 40, "sein Spieler kann ihm nichts tun");
  for (let i = 0; i < 100 && !meter.of(foe).length; i++) await wait(1);
  ok(meter.of(foe).length > 0, `Das Spiegelbild kämpft: ${JSON.stringify(meter.of(foe))}`);
  ok(mirrorAlly(me) === undefined, "… und kommt nicht gleich noch einmal");
  image?.remove();
  blessed(me, false);
  equal(typeof impact, "function", "Meteorring");
  foe.remove();
  don(me);
  meter.stop();
}, { seconds: 60 });
