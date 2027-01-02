// Mit gehaltener Taste meldet das Spiel den Gegenstand in der Hand alle vier, fünf Ticks noch einmal (core/press.js, stillHeld): Der Ring wird angelegt und nicht gleich wieder
// zurückgetauscht, der Stab gibt einen Befehl und nicht fünf, der Vermessungsstab setzt eine Ecke.
import { ItemStack, system, world } from "@minecraft/server";
import { tapBlock } from "../gear/use.js";
import { pieces, unequip, worn } from "../hero/worn.js";
import { probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:", say = text => console.warn(`[KAW] Gehalten: ${text}`);

probe("druck_hand", async ({ equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container;
  let told = [];
  const count = world.afterEvents.itemUse.subscribe(({ source }) => void (source.id === me.id && told.push(system.currentTick)));
  /** Drückt und hält: `n` Versuche, einer je Tick oder zwei (`useItemInSlot` eines Probenspielers kennt eine eigene Pause, es kommt also nur ein Teil an). Gibt zurück, wie viele davon
   *  neue Drücke sind: solche, denen acht Ticks lang keiner vorausging */
  const hold = async n => {
    told = [];
    for (let i = 0; i < n; i++) {
      await act("use", 0);
      await wait(1);
    }
    await wait(12);
    return told.filter((tick, i) => !i || tick - told[i - 1] > 8).length;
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
    let turned = 0;
    for (const n of [16, 1]) {
      const fresh = await hold(n), worn = (turned += fresh) % 2 ? [second, first] : [first, second];
      say(`${n} Versuche, ${told.length} kamen an, davon neu gedrückt: ${fresh}`);
      equal([pieces(me), bag.getItem(0)?.typeId], [[worn[0].slice(MOD.length)], worn[1]], `getauscht wird einmal je Druck (${told.map(tick => tick - told[0])})`);
    }
  } finally {
    world.afterEvents.itemUse.unsubscribe(count);
    for (const place of Object.keys(worn(me))) unequip(me, Number(place));
    bag.clearAll();
  }
  // Der Vermessungsstab: derselbe Block zweimal dicht hintereinander ist eine Ecke (`tapBlock`: Auch auf Blöcke tippt ein Probenspieler höchstens alle zehn Ticks)
  bag.setItem(0, new ItemStack(`${MOD}surveyors_rod`));
  const marks = () => ["kaw:first", "kaw:second"].map(key => !!bag.getItem(0)?.getDynamicProperty(key));
  const spot = { x: Math.floor(at.x) + 1, y: at.y - 1, z: Math.floor(at.z) }, tap = where => tapBlock(me, bag.getItem(0), dimension.getBlock(where), "Up");
  for (let i = 0; i < 3; i++) {
    tap(spot);
    await wait(5);
  }
  equal(marks(), [true, false], "Vermessungsstab: gehalten setzt er nur die erste Ecke");
  await wait(10);
  tap({ ...spot, x: spot.x + 3 });
  await wait(4);
  equal(marks(), [true, true], "der nächste Druck die zweite");
  bag.clearAll();
}, { seconds: 40 });
