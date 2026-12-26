// Der diebische Kobold flieht mit einem Schwert, und der Server hält an (Update, Neustart): Danach bekommt der Bestohlene es genau so zurück, einmal.
// (Hält den Server einmal an: „NEUSTART“. Ein simulierter Spieler wird nicht gespeichert, darum trägt die Welt seinen Vermerk hinüber.)
import { EnchantmentType, ItemStack, system, world } from "@minecraft/server";
import { visitOf } from "../../dungeon/banes.js";
import { reclaim, steal } from "../../dungeon/curses/haunts.js";
import { DungeonBane } from "../../dungeon/generated/bane.js";
import { travel } from "../../dungeon/passage.js";
import { create, forget, byIndex } from "../../dungeon/record.js";
import { DungeonTheme } from "../../dungeon/theme.js";
import { until } from "../lib/dungeon.js";
import { probe } from "../lib/probe.js";

const KEY = "kaw_probe:dieb", NOTE = "kaw:diebesgut";
probe("Diebesgut nach einem Neustart", async ({ ok, equal, player, wait }) => {
  const { me } = await player(), saved = world.getDynamicProperty(KEY), bag = me.getComponent("minecraft:inventory").container;
  const swords = () => Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).filter(stack => stack?.typeId === "minecraft:diamond_sword");
  const describe = stack => [stack.nameTag, stack.getComponent("minecraft:enchantable")?.getEnchantment("sharpness")?.level, stack.getComponent("minecraft:durability").damage, stack.getDynamicProperty("kaw:probe")];
  if (saved) {
    const { name, index } = JSON.parse(saved);
    world.setDynamicProperty(KEY, undefined);
    me.setDynamicProperty(NOTE, name);
    reclaim(me);
    await until(() => swords().length, 200);
    await wait(30);
    equal([swords().map(describe), me.getDynamicProperty(NOTE) ?? null], [[["Morgenrot", 4, 77, "eigen"]], null], "das Schwert nach dem Neustart");
    if (byIndex(index)) forget(byIndex(index));
    return;
  }
  const home = { ...me.location }, dungeon = create({ theme: DungeonTheme.CRYPT, seed: 477, banes: [DungeonBane.LIGHT_FINGERS], stage: 0 });
  await travel(me, dungeon, { d: me.dimension.id, ...home, yaw: 0 });
  const sweeper = system.runInterval(() => dungeon.dimension.getEntities({ tags: ["kaw_dungeon_mob"] }).forEach(mob => mob.remove()), 5);
  await until(() => visitOf(me), 60);
  const blade = new ItemStack("minecraft:diamond_sword");
  blade.nameTag = "Morgenrot";
  blade.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType("sharpness"), level: 4 });
  blade.getComponent("minecraft:durability").damage = 77;
  blade.setDynamicProperty("kaw:probe", "eigen");
  bag.clearAll();
  bag.setItem(15, blade);
  const thief = steal(visitOf(me)), name = me.getDynamicProperty(NOTE);
  if (!ok(thief?.isValid && name && !swords().length, `Der Kobold greift nicht zu (${name})`)) return;
  world.setDynamicProperty(KEY, JSON.stringify({ name, index: dungeon.index }));
  await wait(60);
  system.clearRun(sweeper);
  console.warn("[KAW] NEUSTART");
  await wait(600);
}, { seconds: 90 });
