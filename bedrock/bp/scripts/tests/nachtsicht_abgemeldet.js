// Heiligenschein, Eulenauge und Wolfspelz schenken Nachtsicht nur, solange es dunkel ist (core/dark.js: am hellen Tag zöge sie Himmel und Dunst auf volle Helligkeit). Sie steht für zehn Stunden da und
// wird im Hellen wieder genommen – auch wenn man im Dunkeln die Welt verlässt und am Tag wiederkommt (Nachprüfung vom 27.12.2026: Dass sie von uns ist, wusste nur das Script).
import { world } from "@minecraft/server";
import { setStats } from "../core/stats.js";
import { probe } from "./lib/probe.js";
import { away } from "./lib/wieder.js";

const SEES = "night_vision", left = player => player.getEffect(SEES)?.duration ?? 0;

probe("Nachtsicht: im Dunkeln abgemeldet", async ({ ok, equal, player, wait }) => {
  const before = world.getTimeOfDay();
  try {
    for (const [name, worn] of [["trägt es noch", { night_vision: 1 }], ["hat es abgelegt", undefined]]) {
      const { me } = await player();
      world.setTimeOfDay(18000);
      await wait(5);
      setStats(me, "probe", { night_vision: 1 });
      for (let i = 0; i < 30 && !left(me); i++) await wait(5);
      if (!ok(left(me) > 72000, `${name}: im Dunkeln sieht er (${left(me)})`)) return;
      let gone;
      const back = await away(me, async was => {
        gone = was.effects.find(({ typeId }) => typeId.endsWith(SEES))?.duration;
        world.setTimeOfDay(6000);
        await wait(200);                                      // (bis es auch für das Spiel hell ist)
      });
      if (left(back) <= 72000 && gone > 72000) back.addEffect(SEES, gone, { showParticles: false });           // (das Spiel brächte sie von selbst mit)
      const came = left(back), light = back.dimension.getSkyLightLevel(back.getHeadLocation());
      if (worn) setStats(back, "probe", worn);
      const steps = [];
      for (let i = 0; i < 6; i++) await wait(20), steps.push(left(back));
      console.warn(`[KAW] NACHTSICHT ${name}: beim Gehen ${gone}, beim Kommen ${came}, Licht ${light}, danach ${steps}`);
      ok(came > 72000, `${name}: Er kam ohne sie wieder (${came})`);
      equal(left(back), 0, `${name}: am hellen Tag bleibt sie`);
      // … und ein Trank, den er selbst getrunken hat, bleibt
      back.addEffect(SEES, 3600);
      await wait(60);
      ok(left(back) > 3000, `${name}: der Trank ist fort (${left(back)})`);
      back.removeEffect(SEES);
    }
  } finally {
    world.setTimeOfDay(before);
  }
}, { seconds: 90 });
