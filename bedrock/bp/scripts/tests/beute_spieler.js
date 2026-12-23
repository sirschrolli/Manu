// Beute, die es nur gibt, wenn ein Spieler das Wesen erlegt („killed_by_player“): beim Schlag mit der Hand, beim Schaden durch ein Script (Zauber, Künste) und
// beim Pfeil – und nicht, wenn es von selbst stirbt. Risshunde lassen in 35 von 100 Fällen eine Enderperle fallen.
import { ItemStack, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";

const KIND = "kingdomsatwar:rift_hound", LOOT = "minecraft:ender_pearl", EACH = 26;

probe("Beute für Spieler", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("minecraft:netherite_sword"));
  me.selectedSlotIndex = 0;
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });       // sonst erlegen die Hunde den Jäger
  const seen = {}, note = (what, n = 1) => (seen[what] = (seen[what] ?? 0) + n);
  const sub = world.afterEvents.entityDie.subscribe(({ deadEntity, damageSource: d }) => deadEntity.isValid && deadEntity.typeId === KIND && note(`tot:${d.cause}/${d.damagingEntity?.typeId}`));
  const count = async kill => {
    let found = 0;
    for (let i = 0; i < EACH; i++) {
      const hound = dimension.spawnEntity(KIND, { x: at.x + 0.5, y: at.y, z: at.z + 2.5 });
      await wait(2);
      hound.getComponent("minecraft:health").setCurrentValue(1);
      await kill(hound);
      for (let n = 0; n < 30 && hound.isValid; n++) await wait(1);
      for (const e of dimension.getEntities({ location: at, maxDistance: 12, excludeTypes: ["minecraft:player"] })) {
        if (e.typeId === "minecraft:item") note(e.getComponent("minecraft:item")?.itemStack?.typeId);
        if (e.typeId === "minecraft:item" && e.getComponent("minecraft:item")?.itemStack?.typeId === LOOT) found++;
        if (e.isValid) e.remove();
      }
      me.getComponent("minecraft:health").resetToMaxValue();
      me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { dimension });
    }
    console.warn(`[KAW] Beute: ${JSON.stringify(seen)}`);
    for (const k of Object.keys(seen)) delete seen[k];
    return found;
  };
  const byHand = await count(async hound => {
    for (let n = 0; n < 6 && hound.isValid && hound.getComponent("minecraft:health")?.currentValue > 0; n++) {
      await act("lookAtEntity", hound.id);
      await act("attack", hound.id);
      await wait(3);
    }
  });
  ok(byHand >= 2, `von Hand erlegt: ${byHand} Perlen aus ${EACH}`);
  const byScript = await count(async hound => void hound.applyDamage(50, { cause: "entityAttack", damagingEntity: me }));
  ok(byScript >= 2, `durch Scripts erlegt: ${byScript} Perlen aus ${EACH}`);
  const byMagic = await count(async hound => void hound.applyDamage(50, { cause: "magic", damagingEntity: me }));
  ok(byMagic >= 2, `durch Zauber erlegt: ${byMagic} Perlen aus ${EACH}`);
  const alone = await count(async hound => void hound.applyDamage(50, { cause: "fall" }));
  equal(alone, 0, "von selbst gestorben");
  world.afterEvents.entityDie.unsubscribe(sub);
}, { seconds: 240 });
