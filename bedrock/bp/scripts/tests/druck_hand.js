// Mit gehaltener Taste meldet das Spiel den Gegenstand in der Hand alle vier, fünf Ticks noch einmal (core/press.js, stillHeld): Der Ring wird angelegt und nicht gleich wieder
// zurückgetauscht, der Stab gibt einen Befehl und nicht fünf, der Vermessungsstab setzt eine Ecke.
import { ItemStack, world } from "@minecraft/server";
import { pieces, unequip, worn } from "../hero/worn.js";
import { probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:";

probe("druck_hand", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container;
  let told = 0;
  const count = world.afterEvents.itemUse.subscribe(({ source }) => void (source.id === me.id && told++));
  /** Drückt und hält: `n` Meldungen im Abstand von vier Ticks */
  const hold = async n => {
    told = 0;
    for (let i = 0; i < n; i++) {
      await act("use", 0);
      await wait(3);
    }
    await wait(4);
    return told;
  };
  try {
    for (const place of Object.keys(worn(me))) unequip(me, Number(place));
    bag.clearAll();
    me.selectedSlotIndex = 0;
    // zwei Halsketten: Eine trägt er schon, die andere kommt aus der Hand
    const [first, second] = ["heart_amulet", "ember_amulet"].map(id => `${MOD}${id}`);
    bag.setItem(0, new ItemStack(first));
    await hold(1);
    await wait(10);
    equal([pieces(me), bag.getItem(0)?.typeId], [[first.slice(MOD.length)], undefined], "angelegt");
    bag.setItem(0, new ItemStack(second));
    const reports = await hold(4);
    ok(reports >= 2, `das Spiel meldete die gehaltene Taste mehrfach (${reports}-mal)`);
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
    await act("useOnBlock", 0, spot, "Up");
    await wait(3);
  }
  equal(marks(), [true, false], "Vermessungsstab: gehalten setzt er nur die erste Ecke");
  await wait(10);
  await act("useOnBlock", 0, { ...spot, x: spot.x + 3 }, "Up");
  await wait(4);
  equal(marks(), [true, true], "der nächste Druck die zweite");
  bag.clearAll();
}, { seconds: 40 });
