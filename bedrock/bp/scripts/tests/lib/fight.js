// Was die Proben der Waffen und Zauber gemeinsam brauchen: Ziele, die stehen bleiben, und Messwerte vor und nach einem Schlag.
import { ItemStack } from "@minecraft/server";
import { dress } from "../../gear/armor.js";

export const round = v => Math.round(v * 10) / 10;
export const life = e => (e?.isValid ? e.getComponent("minecraft:health").currentValue : 0);
export const burns = e => (e?.isValid ? e.getComponent("minecraft:onfire")?.onFireTicksRemaining ?? 0 : 0);
/** Läuft mit festgehaltenem Zufall: `await luck(0, () => hit(cow))` – jede Chance trifft ein, mit 0.99 keine. */
export async function luck(value, fn) {
  const { random } = Math;
  Math.random = () => value;
  try {
    return await fn();
  } finally {
    Math.random = random;
  }
}
const id = name => (name.includes(":") ? name : `kingdomsatwar:${name}`);

/** Eine Bühne: der Spieler `me` steht bei `at` und schaut nach +z. */
export function stage({ me, act, dimension, at, wait }) {
  const bag = me.getComponent("minecraft:inventory").container, body = me.getComponent("minecraft:equippable"), home = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  me.selectedSlotIndex = 0;
  const self = {
    home,
    /** Ein Punkt vor dem Spieler: `ahead` nach vorn, `side` zur Seite. */
    spot: (ahead, side = 0, up = 0) => ({ x: home.x + side, y: home.y + up, z: home.z + ahead }),
    /** Ein Wesen, das hundert Leben mehr hat als sonst, nicht wegläuft und sich nicht wehrt. */
    async dummy(ahead, side = 0, type = "minecraft:cow") {
      const e = dimension.spawnEntity(type, self.spot(ahead, side));
      e.setDynamicProperty("kaw:style", JSON.stringify({ temper: null, move: null, tempo: 1 }));          // (sonst springt ein Husk den Spieler manchmal an)
      e.addEffect("slowness", 9999, { amplifier: 9, showParticles: false });
      e.addEffect("health_boost", 9999, { amplifier: 24, showParticles: false });
      // (ein Husk trägt manchmal Rüstung, dann zählte jeder Treffer weniger)
      if (type !== "minecraft:cow") for (const slot of ["head", "chest", "legs", "feet"]) e.runCommand(`replaceitem entity @s slot.armor.${slot} 0 air`);
      await wait(2);
      // (manches kommt als Junges zur Welt, nur halb so hoch: Über ein Kalb flog der Pfeil hinweg, den der Spiegelschild zurückwarf)
      if (e.hasComponent("minecraft:is_baby")) {
        e.remove();
        return self.dummy(ahead, side, type);
      }
      const h = e.getComponent("minecraft:health");
      h.setCurrentValue(h.effectiveMax);
      e.getComponent("minecraft:movement")?.setCurrentValue(0);
      return e;
    },
    async hold(name, amount = 1) {
      bag.setItem(0, new ItemStack(id(name), amount));
      await wait(3);
      dress(me);
      return bag.getItem(0);
    },
    /** Zieht etwas an oder aus; was Skripte anziehen, merkt die Ausrüstung sonst erst nach einer Sekunde. */
    put(slot, what) {
      body.setEquipment(slot, typeof what === "string" ? new ItemStack(id(what)) : what);
      dress(me);
    },
    /** Schaut auf die Mitte eines Wesens oder auf einen Punkt. */
    async face(target) {
      if (target.id) {
        const { center } = target.getAABB();
        await act("lookAt", center);
      } else await act("lookAt", target);
      await wait(4);
    },
    /** Zurück auf Anfang: Ort, Blick, Zustände, Leben. */
    async reset() {
      await act("sneak", false);
      me.teleport(home, { rotation: { x: 0, y: 0 }, keepVelocity: false });
      for (const effect of me.getEffects()) me.removeEffect(effect.typeId);
      me.extinguishFire(false);
      const h = me.getComponent("minecraft:health");
      h.setCurrentValue(h.effectiveMax);
      me.addEffect("resistance", 9999, { amplifier: 9, showParticles: false });      // die Ziele wehren sich
      for (const e of dimension.getEntities({ location: home, maxDistance: 60, excludeTypes: ["minecraft:player"] })) if (e.isValid) e.remove();
      await wait(4);
    },
    /** Abnutzung des Gegenstands in der Hand (den Stapel festhalten: Mit ihm verschwände auch sein Baustein). */
    damageOf() {
      const stack = bag.getItem(0), wear = stack?.getComponent("minecraft:durability");
      return wear ? wear.damage : -1;
    },
    cooldown: name => me.getItemCooldown(`kaw_${name}`),
    bag,
  };
  return self;
}
