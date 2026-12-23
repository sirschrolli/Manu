// Würfe auf alles: Jede Wurfwaffe trifft jedes Wesen einmal aus der Nähe.
import { EntityTypes, ItemStack } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { record } from "../lib/spur.js";

const NOT = /^minecraft:(player|item|xp_orb|agent|npc|painting|tripod_camera|leash_knot|lightning_bolt|falling_block|ender_dragon|evocation_fang)$/;
const HANDS = 6;

probe("wurf_alle", async ({ ok, player, at, dimension, wait }) => {
  record();
  const kinds = EntityTypes.getAll().map(t => t.id).filter(id => !NOT.test(id)).sort();
  let thrown = 0;
  const throwers = Array.from({ length: HANDS }, async (_, hand) => {
    const home = { x: at.x + 0.5 + hand * 40, y: at.y, z: at.z + 0.5 };
    dimension.runCommand(`tickingarea add circle ${home.x} ${home.y} ${home.z} 2 wurf${hand}`);
    await wait(60);
    dimension.runCommand(`fill ${home.x - 9} ${home.y - 1} ${home.z - 9} ${home.x + 9} ${home.y - 1} ${home.z + 9} stone`);
    let { me, act } = await player({ name: `Wurf${hand}`, at: home });
    let bag = me.getComponent("minecraft:inventory").container;
    for (let i = hand; i < kinds.length; i += HANDS) {
      const kind = kinds[i];
      me.teleport(home);
      me.getComponent("minecraft:health").resetToMaxValue();
      let foe;
      try {
        foe = dimension.spawnEntity(kind, { x: home.x, y: home.y, z: home.z + 2.5 });
      } catch {
        continue;
      }
      await wait(2);
      for (const [weapon, charge] of [["throwing_axe", 1], ["frost_spear", 15], ["javelin", 15], ["throwing_knife", 1], ["bola", 1]]) {
        if (!foe.isValid || !me.isValid) break;
        console.warn(`[KAW] WURF ${hand} ${weapon} auf ${kind}`);
        bag.setItem(1, new ItemStack(`kingdomsatwar:${weapon}`));
        me.selectedSlotIndex = 1;
        await act("lookAtEntity", foe.id);
        await act("use", 1);
        await wait(charge);
        await act("stopUse");
        await wait(5);
        thrown++;
      }
      if (!foe.isValid) await wait(40);
      else foe.remove();
      // Starb er oder zog ihn ein Kampf in eine andere Welt, kommt er neu: Ein Probenspieler, der anderswo wieder aufsteht, reißt beim Werfen den Server mit
      if (!me.isValid || me.dimension.id !== dimension.id || !(me.getComponent("minecraft:health")?.currentValue > 0)) {
        await act("leave");
        await wait(60);
        ({ me, act } = await player({ name: `Wurf${hand}`, at: home }));
        bag = me.getComponent("minecraft:inventory").container;
      }
    }
  });
  await Promise.all(throwers);
  ok(thrown > 400, `${thrown} Würfe`);
}, { seconds: 1100 });
