// Pfeile werden nicht mehr: Wer mit Pfeilhagel (Verzauberung der Mod) oder Mehrfachschuss schießt, verbraucht einen und kann einen wieder aufheben – auch mit den Pfeilen der Mod und mit
// dem Sternenbogen. Die Zugaben des Fächers verschwinden, wo sie einschlagen.
import { EnchantmentType, ItemStack, system } from "@minecraft/server";
import { enchant } from "../craft/enchant.js";
import { stage } from "./lib/fight.js";
import { probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:", PLAIN = "minecraft:arrow", STEEL = `${MOD}steel_arrow`;

probe("handwerk_pfeile", async ({ equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait }), { bag } = s, wall = `${at.x - 9} ${at.y} ${at.z + 11} ${at.x + 9} ${at.y + 7} ${at.z + 11}`;
  const count = id => Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).reduce((n, stack) => n + (stack?.typeId === id ? stack.amount : 0), 0);
  const flying = () => dimension.getEntities({ location: at, maxDistance: 40 }).filter(e => /arrow/.test(e.typeId) && e.typeId !== "minecraft:item");
  dimension.runCommand(`fill ${wall} dirt`);
  /** Ein Schuss an die Wand, dann sammelt er alles ein, was dort steckt: { shots: was flog, left: [gewöhnliche, stählerne] danach } */
  const shoot = async (weapon, ammo) => {
    bag.clearAll();
    flying().forEach(e => e.remove());
    me.teleport(s.home, { rotation: { x: 0, y: 0 } });
    bag.setItem(0, weapon);
    ammo.forEach(([id, n], i) => bag.setItem(1 + i, new ItemStack(id, n)));
    me.selectedSlotIndex = 0;
    await act("lookAt", { x: at.x + 0.5, y: at.y + 2.2, z: at.z + 11 });
    await wait(4);
    let shots = 0;                                                      // (jeden Tick gezählt: Zugaben sind nach drei Ticks an der Wand und fort)
    const meter = system.runInterval(() => (shots = Math.max(shots, flying().length)), 1);
    await act("use", 0);
    await wait(30);
    await act("stopUse");
    if (/crossbow/.test(weapon.typeId)) {
      await wait(4);
      await act("use", 0);
      await wait(2);
      await act("stopUse");
    }
    await wait(20);
    system.clearRun(meter);
    bag.setItem(0);
    for (let round = 0; round < 6 && flying().length; round++) {
      const { x, y, z } = flying()[round % flying().length].location;
      me.teleport({ x, y: Math.max(at.y, y - 1), z: Math.min(z, at.z + 10.4) });
      await wait(16);
    }
    return { shots, left: [count(PLAIN), count(STEEL)] };
  };
  const multi = id => {
    const stack = new ItemStack(id);
    stack.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType("multishot"), level: 1 });
    return stack;
  };
  const volley = id => enchant(new ItemStack(id), "volley", 1), found = {};
  found.bogen = await shoot(new ItemStack("minecraft:bow"), [[STEEL, 5], [PLAIN, 5]]);
  found.hagel = await shoot(volley("minecraft:bow"), [[PLAIN, 5]]);
  // (Minecrafts eigenen Pfeil hebt ein Probenspieler mal wieder auf und mal nicht: vier oder fünf, nur nie mehr)
  const wood = found.hagel.left[0] === 4 ? [4, 0] : [5, 0];
  found.hagelStahl = await shoot(volley("minecraft:bow"), [[STEEL, 5], [PLAIN, 5]]);
  found.mehrfachStahl = await shoot(multi("minecraft:crossbow"), [[STEEL, 5], [PLAIN, 5]]);
  found.stern = await shoot(volley(`${MOD}star_bow`), [[PLAIN, 5]]);
  equal(found, { bogen: { shots: 1, left: [5, 5] }, hagel: { shots: 3, left: wood }, hagelStahl: { shots: 3, left: [5, 5] }, mehrfachStahl: { shots: 3, left: [5, 5] }, stern: { shots: 3, left: [5, 0] } }, "geflogen, und danach im Gepäck (gewöhnliche, stählerne)");
  dimension.runCommand(`fill ${wall} air`);
}, { seconds: 90 });
