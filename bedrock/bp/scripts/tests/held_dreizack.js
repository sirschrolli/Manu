// Spiegelbann und die Waffe des Freundes (Nachprüfung vom 27.12.2026): Was einer wirft und wieder aufheben will – einen verzauberten Dreizack, einen Wurfspeer –, darf nicht verschwinden, wenn
// er aus Versehen den Freund trifft und an dessen Spiegelbann gerät. (Zurück flöge ein neues Geschoss, dem Name und Verzauberung fehlen.)
import { ItemStack } from "@minecraft/server";
import { bag, blessed, enchanted, fill, items, sweepUp, teach } from "./lib/hero.js";
import { probe } from "./lib/probe.js";

const THROWN = ["minecraft:thrown_trident", "kingdomsatwar:thrown_javelin"];

probe("Zu zweit: Dreizack am Spiegelbann", async ({ equal, player, dimension, at, wait }) => {
  const { me } = await player(), { me: friend, act } = await player({ name: "Werfer", at: { x: at.x + 0.5, y: at.y, z: at.z - 6.5 } });
  teach(me, { spell_mirror: 1 });
  blessed(me);                                                                // (jetzt gelingt der Spiegelbann jedes Mal)
  const kinds = { "minecraft:trident": enchanted("minecraft:trident", "impaling", 3), "kingdomsatwar:javelin": new ItemStack("kingdomsatwar:javelin") };
  const back = {};
  try {
    for (const [id, stack] of Object.entries(kinds)) {
      stack.nameTag = "Erbstück";
      friend.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 6.5 });
      me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
      fill(me);
      fill(friend);
      bag(friend).clearAll();
      bag(friend).setItem(0, stack);
      friend.selectedSlotIndex = 0;
      await wait(12);
      await act("lookAtEntity", me.id);
      await wait(2);
      await act("use", 0);
      await wait(24);
      await act("stopUse");
      await wait(2);
      const thrown = !bag(friend).getItem(0);
      await wait(40);
      // Er holt sich, was da liegt oder steckt
      for (let i = 0; i < 3; i++) {
        for (const type of THROWN) for (const shot of dimension.getEntities({ type, location: at, maxDistance: 30 })) {
          if (!shot.isValid) continue;
          friend.teleport(shot.location);
          await wait(15);
        }
      }
      const found = [...Array(bag(friend).size).keys()].map(i => bag(friend).getItem(i)).concat(items(dimension, at, 24)).find(piece => piece?.typeId === id);
      back[id] = [thrown, found?.nameTag, found?.getComponent("minecraft:enchantable")?.getEnchantments().map(({ type, level }) => `${type.id.replace("minecraft:", "")} ${level}`).join()];
      for (const type of THROWN) for (const shot of dimension.getEntities({ type, location: at, maxDistance: 30 })) shot.remove();
      sweepUp(dimension, at);
    }
    console.warn("[KAW] Dreizack am Spiegelbann (geworfen, Name, Verzauberung):", JSON.stringify(back));
    equal(back["minecraft:trident"], [true, "Erbstück", "impaling 3"], "der Dreizack des Freundes");
    equal(back["kingdomsatwar:javelin"].slice(0, 2), [true, "Erbstück"], "der Wurfspeer des Freundes");
  } finally {
    blessed(me, false);
    sweepUp(dimension, at);
  }
}, { seconds: 40 });
