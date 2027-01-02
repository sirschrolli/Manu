// Verschlossene Fässer, und der Server hält an oder stürzt ab (hält ihn einmal an, „NEUSTART“, und tötet ihn einmal, „ABSTURZ“; allein laufen lassen). Danach muss alles noch da sein, genau
// einmal: der Inhalt, der Besitzer, die PIN – auch in Fässern, die jemand in den letzten Augenblicken davor verschlossen oder aufgeschlossen hat.
import { ItemStack, world } from "@minecraft/server";
import { LOCKED } from "../../core/locked.js";
import { answers } from "../../core/menu.js";
import { BARREL, check, LOCK, lock, lockOf, mayBreak, unlock, used } from "../../craft/barrel_lock.js";
import { set } from "../../hero/settings.js";
import { probe } from "../lib/probe.js";

const KEY = "kaw_probe:schloss", PIN = 815, MANY = 40, say = text => console.warn(`[KAW] SCHLOSS ${text}`);
const bagOf = block => block.getComponent("minecraft:inventory").container;
const sums = bag => {
  const out = {};
  for (let i = 0; i < bag.size; i++) {
    const stack = bag.getItem(i);
    if (stack) out[stack.typeId.slice(10)] = (out[stack.typeId.slice(10)] ?? 0) + stack.amount;
  }
  return out;
};

probe("Fassschloss: Neustart und Absturz", async ({ ok, equal: same, player, dimension, at, wait }) => {
  // (der Server stirbt, ehe die Zusammenfassung kommt: Darum steht jedes Ergebnis gleich im Protokoll)
  const equal = (is, wanted, text) => say(`${same(is, wanted, text) ? "GUT" : "SCHLECHT"} ${text}: ${JSON.stringify(is)}`);
  // (neben der Steinplatte: Die räumt jede Probe leer, auch nach dem Neustart)
  const base = { x: at.x + 22, y: at.y, z: at.z + 22 }, spot = i => ({ x: base.x + i % 8, y: base.y, z: base.z + 2 * Math.floor(i / 8) }), block = i => dimension.getBlock(spot(i));
  for (let i = 0; i < 100 && !dimension.isChunkLoaded(base); i++) await wait(5);
  const saved = JSON.parse(world.getDynamicProperty(KEY) ?? "null");
  // (ein echter Spieler behält seine Kennung, ein simulierter bekommt nach jedem Start eine neue: Darum merkt sich die Probe alle, die hier Schlösser angebracht haben)
  const { me } = await player(), owners = saved?.owners ?? [];
  const lying = () => {
    const out = {};
    for (const entity of dimension.getEntities({ type: "minecraft:item", location: base, maxDistance: 40 })) {
      const { typeId, amount } = entity.getComponent("minecraft:item").itemStack;
      out[typeId.slice(10)] = (out[typeId.slice(10)] ?? 0) + amount;
    }
    return out;
  };
  const whole = text => {
    const states = Array.from({ length: MANY }, (_, i) => {
      const b = block(i), own = lockOf(b), { diamond = 0, dirt = 0 } = [LOCKED, BARREL].includes(b.typeId) ? sums(bagOf(b)) : {};
      return `${b.typeId === LOCKED ? owners.includes(own?.owner) && own.pin === PIN + i ? "zu" : `zu, aber ${JSON.stringify(own)}` : b.typeId === BARREL ? "offen" : b.typeId}${diamond === i + 1 && dirt === 64 ? "" : ` ${diamond}/${i + 1} Diamanten, ${dirt} Erde`}`;
    }), count = {};
    for (const state of states) count[state] = (count[state] ?? 0) + 1;
    say(`${text}: ${JSON.stringify(count)}, am Boden ${JSON.stringify(lying())}`);
    equal(Object.keys(count).filter(state => !["zu", "offen"].includes(state)), [], `${text}: jedes Fass mit genau seinem Inhalt`);
    equal(lying(), {}, `${text}: am Boden liegt nichts`);
    return count;
  };

  if (!saved) {
    dimension.runCommand(`fill ${base.x - 2} ${base.y - 1} ${base.z - 2} ${base.x + 10} ${base.y - 1} ${base.z + 12} stone`);
    dimension.runCommand(`fill ${base.x - 2} ${base.y} ${base.z - 2} ${base.x + 10} ${base.y + 3} ${base.z + 12} air`);
    me.teleport({ x: base.x + 4, y: base.y + 1, z: base.z + 5 });
    await wait(5);
    for (let i = 0; i < MANY; i++) {
      block(i).setType(BARREL);
      bagOf(block(i)).setItem(0, new ItemStack("minecraft:diamond", i + 1));
      bagOf(block(i)).setItem(26, new ItemStack("minecraft:dirt", 64));
      me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack(LOCK));
      if (i % 4 !== 3) ok(lock(me, { world: dimension.id, ...spot(i) }, PIN + i), `Fass ${i} ließ sich nicht verschließen`);
    }
    world.setDynamicProperty(KEY, JSON.stringify({ owners: [me.id], phase: 1 }));
    await wait(40);
    console.warn("[KAW] NEUSTART");
    await wait(600);
    return;
  }
  if (saved.phase === 1) {
    equal(whole("nach dem Neustart"), { zu: 30, offen: 10 }, "nach dem Neustart");
    equal([mayBreak({ id: owners[0], getGameMode: () => "Survival" }, lockOf(block(0))), mayBreak(me, lockOf(block(0)))], [true, false], "abbauen darf es auch nach dem Neustart nur, wer es verschlossen hat");
    me.teleport({ x: base.x + 0.5, y: base.y + 1, z: base.z + 0.5 });
    await wait(2);
    equal([check(me, block(0), 1), check(me, block(0), PIN)], [4, "right"], "die PIN gilt noch");
    // Das Fenster geht auf wie zuvor, und das Schloss lässt sich abnehmen (am Fass daneben, 0816: Das erste ist für ihn schon aufgeschlossen, sein nächster Klick öffnete es)
    set(me, "windows", "normal");
    answers(me, [10, 7, 0, 5, 13]);
    used({ player: me, block: block(1), isFirstEvent: true, cancel: false });
    await wait(30);
    equal([block(1).typeId, sums(bagOf(block(1)))], [BARREL, { diamond: 2, dirt: 64 }], "abgenommen nach dem Neustart");
    world.setDynamicProperty(KEY, JSON.stringify({ owners: [...owners, me.id], phase: 2 }));
    await wait(200);
    // Bis zum letzten Augenblick wird auf- und zugeschlossen, dann ist der Strom weg
    let turns = 0;
    const hand = me.getComponent("minecraft:inventory").container;
    me.teleport({ x: base.x + 4, y: base.y + 1, z: base.z + 5 });
    for (let tick = 0; tick < 1000; tick++) {                               // (so lange, dass die Welt mittendrin gesichert wird)
      const i = tick * 7 % MANY;
      if (block(i).typeId === LOCKED) unlock(block(i));
      else {
        hand.setItem(0, new ItemStack(LOCK));
        lock(me, { world: dimension.id, ...spot(i) }, PIN + i);
      }
      turns++;
      await wait(1);
    }
    say(`${turns}-mal auf- und zugeschlossen`);
    console.warn("[KAW] ABSTURZ");
    await wait(600);
    return;
  }
  whole("nach dem Absturz");
  world.setDynamicProperty(KEY, undefined);
}, { seconds: 120 });
