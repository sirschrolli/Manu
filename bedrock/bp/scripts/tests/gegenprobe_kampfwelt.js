// Tod in einer Kampfwelt, zu zweit: Wer das Licht der Unsterblichkeit trägt, behält alles, jedes Stück genau einmal – mit und ohne „keepInventory“, durch
// einen Treffer oder einen Befehl, und schon auf dem Todesbildschirm. Wer es nicht trägt, verliert alles; dem Gefährten daneben geschieht nichts.
import { EquipmentSlot, ItemStack, system, world } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { withLoaded } from "../world/load.js";
import { probe } from "./lib/probe.js";

const immortals = new Set();
answer("immortal", ({ player }) => (immortals.has(player.id) ? true : undefined));
const GEAR = { sword: "minecraft:diamond_sword", apple: "minecraft:apple", chest: "minecraft:iron_chestplate", shield: "minecraft:shield" };

probe("Gegenprobe Kampfwelt: Tod", async ({ ok, equal, player, wait }) => {
  const sphere = world.getDimension("kingdomsatwar:arcane_sphere"), home = { x: 5000, y: 100, z: 5000 };
  const a = await player({ name: "Annika" }), b = await player({ name: "Bertram" });
  immortals.add(a.me.id);
  const bagOf = me => me.getComponent("minecraft:inventory").container, wornBy = me => me.getComponent("minecraft:equippable");
  /** Alles, was jemand trägt: { Art: Anzahl } */
  const count = me => {
    const out = {}, add = stack => stack && (out[stack.typeId.slice(10)] = (out[stack.typeId.slice(10)] ?? 0) + stack.amount);
    for (let i = 0; i < bagOf(me).size; i++) add(bagOf(me).getItem(i));
    for (const slot of [EquipmentSlot.Head, EquipmentSlot.Chest, EquipmentSlot.Legs, EquipmentSlot.Feet, EquipmentSlot.Offhand]) add(wornBy(me).getEquipment(slot));
    delete out.chronicle;
    return Object.fromEntries(Object.entries(out).filter(([id]) => ["diamond_sword", "apple", "iron_chestplate", "shield"].includes(id)).sort());
  };
  const ALL = { apple: 7, diamond_sword: 1, iron_chestplate: 1, shield: 1 };
  const ground = () => sphere.getEntities({ type: "minecraft:item", location: home, maxDistance: 40 }).length;
  const dress = me => {
    bagOf(me).clearAll();
    bagOf(me).setItem(0, new ItemStack(GEAR.sword));
    bagOf(me).setItem(12, new ItemStack(GEAR.apple, 7));
    wornBy(me).setEquipment(EquipmentSlot.Chest, new ItemStack(GEAR.chest));
    wornBy(me).setEquipment(EquipmentSlot.Offhand, new ItemStack(GEAR.shield));
  };
  const life = me => me.getComponent("minecraft:health");
  await withLoaded(sphere, { x0: home.x - 20, z0: home.z - 20, x1: home.x + 20, z1: home.z + 20 }, async () => {
    sphere.runCommand(`fill ${home.x - 8} ${home.y - 1} ${home.z - 8} ${home.x + 8} ${home.y - 1} ${home.z + 8} stone`);
    /** Beide stehen gerüstet nebeneinander in der Kampfwelt. */
    const enter = async () => {
      for (const [me, dx] of [[a.me, 0], [b.me, 2]]) {
        me.teleport({ x: home.x + dx + 0.5, y: home.y, z: home.z + 0.5 }, { dimension: sphere });
      }
      for (let i = 0; i < 40 && [a.me, b.me].some(me => me.dimension.id !== sphere.id); i++) await wait(2);
      await wait(10);
      for (const me of [a.me, b.me]) {
        for (const { typeId } of me.getEffects()) me.removeEffect(typeId);
        life(me).resetToMaxValue();
        dress(me);
      }
      await wait(4);
    };
    const die = async (me, how) => {
      how(me);
      for (let i = 0; i < 40 && life(me).currentValue > 0; i++) await wait(1);
      await wait(4);
      return life(me).currentValue <= 0;
    };
    const blow = me => me.applyDamage(1000, { cause: "override" }), order = me => me.kill();
    try {
      for (const keep of [false, true]) {
        world.gameRules.keepInventory = keep;
        const text = keep ? "mit keepInventory" : "ohne keepInventory";
        for (const [how, name] of [[blow, "Treffer"], [order, "Befehl"]]) {
          await enter();
          if (!ok(await die(b.me, how), `${text}, ${name}: Bertram lebt noch`)) return;
          equal([count(b.me), count(a.me), ground()], [{}, ALL, 0], `${text}, ${name}: Bertram verliert alles, Annika daneben nichts`);
          if (!ok(await die(a.me, how), `${text}, ${name}: Annika lebt noch`)) return;
          equal([count(a.me), count(b.me), ground()], [ALL, {}, 0], `${text}, ${name}: Annika hat schon auf dem Todesbildschirm alles, genau einmal`);
          for (const { act } of [a, b]) await act("respawn");
          for (let i = 0; i < 60 && [a.me, b.me].some(me => life(me).currentValue <= 0); i++) await wait(2);
          for (let i = 0; i < 80 && [a.me, b.me].some(me => me.dimension.id !== "minecraft:overworld"); i++) await wait(2);
          await wait(30);
          equal([count(a.me), count(b.me), ground()], [ALL, {}, 0], `${text}, ${name}: … und nach dem Wiedererscheinen`);
          if (name === "Treffer") equal([bagOf(a.me).getItem(0)?.typeId, bagOf(a.me).getItem(12)?.amount, wornBy(a.me).getEquipment(EquipmentSlot.Chest)?.typeId], [GEAR.sword, 7, GEAR.chest], `${text}: jedes an seinem Platz`);
          equal([a.me.dimension.id, b.me.dimension.id], ["minecraft:overworld", "minecraft:overworld"], `${text}, ${name}: beide sind daheim`);
        }
      }
      // --- ein Totem rettet sie; danach verschenkt sie ihr Schwert und fällt durch einen Befehl: Es gibt es kein zweites Mal
      world.gameRules.keepInventory = false;
      await enter();
      wornBy(a.me).setEquipment(EquipmentSlot.Offhand, new ItemStack("minecraft:totem_of_undying"));
      await wait(2);
      a.me.applyDamage(1000, { cause: "magic" });
      await wait(10);
      if (ok(life(a.me).currentValue > 0, "das Totem rettet sie")) {
        bagOf(b.me).setItem(1, bagOf(a.me).getItem(0));
        bagOf(a.me).setItem(0, undefined);
        ok(await die(a.me, order), "gefallen");
        equal([count(a.me).diamond_sword ?? 0, count(b.me).diamond_sword, count(a.me).apple], [0, 2, 7], "das verschenkte Schwert bleibt beim Gefährten, ein zweites gibt es nicht");
        await a.act("respawn");
        await wait(30);
        equal([count(a.me).diamond_sword ?? 0, count(b.me).diamond_sword, count(a.me).apple, ground()], [0, 2, 7, 0], "… auch danach");
      }
      // --- auf dem Todesbildschirm gegangen und wiedergekommen
      await enter();
      ok(await die(a.me, blow), "gefallen");
      const { id } = a.me;
      system.sendScriptEvent("kawprobe:do", JSON.stringify({ name: "Annika", action: "leave" }));
      for (let i = 0; i < 40 && a.me.isValid; i++) await wait(2);
      await wait(20);
      const again = await player({ name: "Annika" });
      await wait(20);
      console.warn(`[KAW] Wiedergekommen: ${again.me.id === id ? "derselbe" : "ein neuer"} Spieler (${id} -> ${again.me.id}), Leben ${life(again.me).currentValue}, Gepäck ${JSON.stringify(count(again.me))}`);
      if (again.me.id === id) equal([count(again.me), ground()], [ALL, 0], "wieder da, mit allem, genau einmal");
    } finally {
      world.gameRules.keepInventory = false;
      sphere.runCommand(`fill ${home.x - 8} ${home.y - 1} ${home.z - 8} ${home.x + 8} ${home.y - 1} ${home.z + 8} air`);
    }
  }, "probe");
}, { seconds: 150 });
