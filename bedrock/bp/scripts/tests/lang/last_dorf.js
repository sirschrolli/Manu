// Was bekommt ein Gerät zu tun, wenn jemand mitten in einem Dorf mit vielen Leuten steht, und danach, wenn er hindurchläuft? (Gegenstück zu stille.js)
//   TESTS=last_dorf … 420
import { world } from "@minecraft/server";
import { everyBody } from "../../core/mind.js";
import { skipStart } from "../../story/start.js";
import { VILLAGER } from "../../town/villagers.js";
import { visit } from "../lib/dorf.js";
import { probe } from "../lib/probe.js";
import { listen } from "../lib/zaehler.js";

probe("last_dorf", async ({ ok, player, dimension, wait }) => {
  const { me } = await player({ name: "Dorfgast", mode: "Creative" });
  skipStart();
  world.setAbsoluteTime(24000 * 30 + 1500);
  let slow = 0, folk = 0;
  const stand = (x, z) => {
    try {
      const top = dimension.getTopmostBlock({ x, z });
      if (top) me.teleport({ x, y: top.y + 1, z });
    } catch {
      // noch nicht geladen
    }
  };
  const found = await visit("village_timber", me, wait, async place => {
    stand(place.x + 0.5, place.z + 0.5);
    await wait(200);
    folk = everyBody(VILLAGER).filter(({ entity: { location: p } }) => Math.hypot(p.x - place.x, p.z - place.z) < 64).length;
    console.warn(`[KAW] Dorf bei ${place.x} ${place.z}: ${folk} Leute in der Nähe`);
    slow = await listen(wait, "DORF", 90);
    // eine Runde um den Platz, vier Blöcke je Sekunde
    slow += await listen(wait, "DORFGANG", 60, s => stand(place.x + 0.5 + 24 * Math.sin(s / 6), place.z + 0.5 + 24 * Math.cos(s / 6)));
  });
  ok(found, "kein Dorf gefunden");
  ok(folk >= 6, `nur ${folk} Leute`);
  ok(slow < 6, `${slow} Sekunden zu lang`);
}, { seconds: 400 });
