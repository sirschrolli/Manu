// Was bekommt ein Gerät jede Sekunde zu tun, wenn jemand nur dasteht (und danach, wenn er läuft)? Zählt je Sekunde jeden Aufruf, der beim Spieler ankommt:
// Anzeigen, Klänge, Teilchen, Blöcke, Bauwerke, Wesen, Nebel, Kamera … (Der Nutzer meldete am 23.12.2026 „alle paar Sekunden Ruckler“, auch im Stehen.)
//   TESTS=stille … 420
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { listen } from "../lib/zaehler.js";
import { skipStart } from "../../story/start.js";

probe("stille", async ({ ok, player, dimension, wait }) => {
  for (const rule of ["domobspawning true", "dodaylightcycle true", "doweathercycle true"]) dimension.runCommand(`gamerule ${rule}`);
  world.setTimeOfDay(3000);
  // wirkliches Land statt der Steinplatte
  const x = 300.5, z = 300.5;
  dimension.runCommand(`tickingarea add circle ${x} 64 ${z} 4 stille true`);
  for (let i = 0; i < 200; i++) {
    await wait(5);
    try {
      if (dimension.getTopmostBlock({ x, z })) break;
    } catch {
      // noch nicht
    }
  }
  const y = dimension.getTopmostBlock({ x, z }).y + 1, { me } = await player({ name: "Stiller", at: { x, y, z } });
  try {
    skipStart?.(me);
  } catch {
    // schon begonnen
  }
  await wait(200);
  let slow = await listen(wait, "STEHT", 90);
  let at = { x, z };
  slow += await listen(wait, "LÄUFT", 90, () => {
    at = { x: at.x + 4.3, z: at.z + 1.5 };
    try {
      const top = dimension.getTopmostBlock(at);
      if (top) me.teleport({ x: at.x, y: top.y + 1, z: at.z });
    } catch {
      // noch nicht geladen
    }
  });
  ok(slow < 4, `${slow} Sekunden zu lang`);
}, { seconds: 400 });
