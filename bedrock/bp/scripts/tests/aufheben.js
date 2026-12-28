// Was als Bauwerk aufgehoben ist (Rucksäcke, Taubenpost, Diebesgut: core/vault.js), kommt in jeder Welt wieder heraus – auch wenn eben der letzte Spieler daraus
// fortging und wiederkommt: Dann gibt das Spiel das Land dort gerade frei, und `structureManager.place` stellt kein Wesen mehr hin, ohne Fehler.
import { EnchantmentType, ItemStack, world } from "@minecraft/server";
import { every, stop } from "../core/time.js";
import { lock, unlock } from "../core/vault.js";
import { cool } from "../dungeon/passage.js";
import { finish, openPack } from "../hero/backpack.js";
import { inside } from "../hero/pack_store.js";
import { probe } from "./lib/probe.js";
import { away } from "./lib/wieder.js";

const CARRIER = "kingdomsatwar:open_backpack", WORLDS = ["minecraft:overworld", "kingdomsatwar:dungeon_crypt", "kingdomsatwar:fae_realm", "minecraft:nether", "minecraft:the_end"];
probe("Aufgehobenes nach dem Wiederkommen", async ({ equal, player, dimension: over, wait }) => {
  let { me } = await player(), silent = 0;
  const home = { ...me.location }, words = [];
  // (wer in einer Dungeonwelt steht, aber in keinem Dungeon, den bringt der Schlund heim – hier soll er bleiben)
  const stay = every(5, () => me.isValid && cool(me), "Probe: bleibt hier");
  for (const id of WORLDS) {
    const dimension = world.getDimension(id), at = { x: 4008.5, y: 101, z: 4008.5 }, area = `aufheben_${id.split(":")[1]}`, name = `kaw:probe_${id.split(":")[1]}`;
    await world.tickingAreaManager.createTickingArea(area, { dimension, from: { x: 4000, y: 0, z: 4000 }, to: { x: 4015, y: 0, z: 4015 } });
    dimension.runCommand("fill 4000 100 4000 4015 100 4015 stone");
    dimension.runCommand("fill 4000 101 4000 4015 105 4015 air");
    me.teleport(at, { dimension });
    await wait(10);
    const count = () => dimension.getEntities({ location: at, maxDistance: 12, type: CARRIER }).length, blade = new ItemStack("minecraft:diamond_sword");
    blade.nameTag = "Morgenrot";
    blade.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType("sharpness"), level: 4 });
    const carrier = dimension.spawnEntity(CARRIER, { ...at, x: at.x - 3 });
    inside(carrier).setItem(0, blade);
    lock(name, carrier);
    carrier.remove();
    // ein echter Rucksack: gefüllt, zugeklappt …
    const bag = () => me.getComponent("minecraft:inventory").container;
    bag().clearAll();
    bag().setItem(3, new ItemStack("kingdomsatwar:backpack"));
    const own = openPack(me);
    await wait(6);
    if (own?.entity) inside(own.entity).setItem(0, new ItemStack("minecraft:emerald", 11));
    await wait(3);
    if (own) finish(own);
    await wait(6);
    // … und sein Besitzer verlässt die Welt und kommt wieder
    me = await away(me, () => wait(20));
    await wait(20);
    world.structureManager.place(name, dimension, { x: 4006, y: 101, z: 4006 }, { includeBlocks: false, includeEntities: true });
    if (!count()) silent++, words.push(id.split(":")[1]);
    dimension.getEntities({ location: at, maxDistance: 12, type: CARRIER }).forEach(e => e.remove());
    const back = unlock(name, dimension, me.location, found => found.typeId === CARRIER), sword = back && inside(back).getItem(0);
    equal([sword?.nameTag, sword?.getComponent("minecraft:enchantable")?.getEnchantment("sharpness")?.level, count()], ["Morgenrot", 4, 1], `${id}: aufgehoben und wieder da, einmal`);
    back?.remove();
    const again = openPack(me);
    await wait(6);
    equal(again?.entity?.isValid ? inside(again.entity).getItem(0)?.amount : "geht nicht auf", 11, `${id}: der Rucksack nach dem Wiederkommen`);
    if (again) finish(again);
    await wait(6);
    equal(count(), 0, `${id}: Nichts bleibt stehen`);
    world.structureManager.delete(name);
    me.teleport(home, { dimension: over });
    await wait(20);
    world.tickingAreaManager.removeTickingArea(area);
  }
  stop(stay);
  console.warn(`[KAW] Aufgehobenes: In ${silent} von ${WORLDS.length} Welten stellte „place“ nach dem Wiederkommen nichts mehr hin (${words.join(", ") || "–"})`);
}, { seconds: 120 });
