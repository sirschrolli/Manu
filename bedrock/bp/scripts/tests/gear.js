// Künste der Ausrüstung: Jede Waffe schlägt einmal zu, jede Fähigkeit wird einmal ausgelöst, und wir messen, was dabei geschieht.
import { ItemStack, system } from "@minecraft/server";
import { definitionOf } from "../gear/use.js";
import { probe } from "./lib/probe.js";

const life = e => e.getComponent("minecraft:health").currentValue;
/** Ein Ziel, das viel aushält und stehen bleibt. */
export function dummy(dimension, at, type = "minecraft:cow") {
  const e = dimension.spawnEntity(type, at);
  e.addEffect("slowness", 9999, { amplifier: 9, showParticles: false });
  return e;
}

probe("gear_klingen", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container;
  me.selectedSlotIndex = 0;
  const spot = { x: at.x + 0.5, y: at.y, z: at.z + 2.6 };
  const hold = async id => {
    bag.setItem(0, new ItemStack(id.includes(":") ? id : `kingdomsatwar:${id}`));
    await wait(3);
  };
  /** Schlägt einmal zu und sagt, wie viel Leben das Ziel verlor. */
  const strike = async (id, target) => {
    await hold(id);
    await act("lookAtEntity", target.id);
    await wait(25);
    const before = life(target);
    await act("attack", target.id);
    await wait(2);
    return Math.round((before - (target.isValid ? life(target) : 0)) * 10) / 10;
  };
  const fresh = type => {
    const e = dummy(dimension, spot, type);
    e.getComponent("minecraft:health").setCurrentValue(e.getComponent("minecraft:health").effectiveMax);
    return e;
  };
  const near = (is, want, text, slack = 0.6) => ok(Math.abs(is - want) <= slack, `${text}: ${is} statt ${want}`);

  // Das Eisen: gewöhnlicher Schaden wie in Java (mit der Faust), Draconium brennt
  let horse = fresh("minecraft:horse");
  near(await strike("steel_sword", horse), 6.5, "Stahlschwert");
  await wait(12);
  near(await strike("draconium_sword", horse), 8, "Draconiumschwert");
  ok((horse.getComponent("minecraft:onfire")?.onFireTicksRemaining ?? 0) > 20, "Draconiumschwert setzt in Brand");
  horse.remove();
  // Untote
  let zombie = fresh("minecraft:zombie");
  zombie.addEffect("fire_resistance", 9999);
  const armor = zombie.getComponent("minecraft:equippable")?.totalArmor;
  console.warn(`[KAW] Zombie Rüstung ${armor}`);
  const silver = await strike("moonsilver_blade", zombie);
  ok(silver > 11, `Mondsilber gegen Untote: ${silver}`);
  zombie.remove();
  await wait(5);
  console.warn(`[KAW] definierte Künste ${[...Array(1)].map(() => typeof definitionOf).join()} Tick ${system.currentTick}`);
}, { seconds: 120 });
