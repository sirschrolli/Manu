// Mit gehaltener Taste meldet das Spiel den Gegenstand in der Hand alle vier, fünf Ticks noch einmal (core/press.js, stillHeld): Der Ring wird angelegt und nicht gleich wieder
// zurückgetauscht, der Stab gibt einen Befehl und nicht fünf, der Vermessungsstab setzt eine Ecke.
import { ItemStack, system, world } from "@minecraft/server";
import { pieces, unequip, worn } from "../hero/worn.js";
import { probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:", say = text => console.warn(`[KAW] Gehalten: ${text}`);

probe("druck_hand", async ({ equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container;
  let told = 0;
  const count = world.afterEvents.itemUse.subscribe(({ source }) => void (source.id === me.id && told++));
  /** Drückt und hält: `n` Meldungen im Abstand von fünf Ticks (`useItemInSlot` eines Probenspielers kennt eine eigene Pause, darum meldet er es nicht jedes Mal) */
  const hold = async n => {
    told = 0;
    for (let i = 0; i < n; i++) {
      const at = system.currentTick;
      await act("use", 0);
      while (system.currentTick - at < 5) await wait(1);
    }
    await wait(4);
    return told;
  };
  try {
    for (const place of Object.keys(worn(me))) unequip(me, Number(place));
    bag.clearAll();
    me.selectedSlotIndex = 0;
    // zwei Gürtel, und nur einer hat Platz: Einen trägt er schon, der andere kommt aus der Hand
    const [first, second] = ["power_belt", "leaper_belt"].map(id => `${MOD}${id}`);
    bag.setItem(0, new ItemStack(first));
    await hold(1);
    await wait(10);
    equal([pieces(me), bag.getItem(0)?.typeId], [[first.slice(MOD.length)], undefined], "angelegt");
    bag.setItem(0, new ItemStack(second));
    const reports = await hold(4);
    say(`die gehaltene Taste kam ${reports}-mal an`);
    equal([pieces(me), bag.getItem(0)?.typeId], [[second.slice(MOD.length)], first], "einmal getauscht, nicht hin und her");
    await wait(10);
    await hold(1);
    equal([pieces(me), bag.getItem(0)?.typeId], [[first.slice(MOD.length)], second], "der nächste Druck tauscht wieder");
  } finally {
    world.afterEvents.itemUse.unsubscribe(count);
    for (const place of Object.keys(worn(me))) unequip(me, Number(place));
    bag.clearAll();
  }
  // Der Vermessungsstab: derselbe Block zweimal dicht hintereinander ist eine Ecke
  bag.setItem(0, new ItemStack(`${MOD}surveyors_rod`));
  const marks = () => ["kaw:first", "kaw:second"].map(key => !!bag.getItem(0)?.getDynamicProperty(key));
  const spot = { x: Math.floor(at.x) + 1, y: at.y - 1, z: Math.floor(at.z) };
  for (let i = 0; i < 3; i++) {
    const at = system.currentTick;
    await act("useOnBlock", 0, spot, "Up");
    while (system.currentTick - at < 5) await wait(1);
  }
  equal(marks(), [true, false], "Vermessungsstab: gehalten setzt er nur die erste Ecke");
  await wait(10);
  await act("useOnBlock", 0, { ...spot, x: spot.x + 3 }, "Up");
  await wait(4);
  equal(marks(), [true, true], "der nächste Druck die zweite");
  bag.clearAll();
}, { seconds: 40 });
