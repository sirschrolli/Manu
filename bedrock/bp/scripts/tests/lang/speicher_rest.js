// Horcht mit (--proben speicher_rest,dauerlauf …): Nach MINUTE Minuten Spiel wird einmal aufgeräumt (tests/lib/speicher.js, tidy). Was danach noch da ist, wird wirklich gebraucht; was
// verschwindet, lag nur herum. Zwei Läufe mit verschiedener MINUTE sagen, ob etwas immer weiter wächst. Nur einmal je Lauf: Der Ballast verschiebt, wann die Maschine wieder aufräumt.
// braucht: @minecraft/debug-utilities 1.0.0-beta
import { system } from "@minecraft/server";
import { state, tidy } from "../lib/speicher.js";

const MINUTE = 17.5, show = ({ all, used, objects }) => `belegt ${all.toFixed(1)} benutzt ${used.toFixed(1)} Objekte ${objects.toFixed(0)}k`;
system.runTimeout(async () => {
  try {
    const before = state(), after = await tidy(ticks => system.waitTicks(ticks));
    console.warn(`[KAW] SPEICHER REST nach ${MINUTE} Minuten: vorher ${show(before)}; aufgeräumt${after.swept ? "" : " (nichts gemerkt)"}: ${show(after)}`);
  } catch (error) {
    console.error(`[KAW] speicher_rest: ${error}\n${error?.stack ?? ""}`);
  }
}, MINUTE * 1200);
