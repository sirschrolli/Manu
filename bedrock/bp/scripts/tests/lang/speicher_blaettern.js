// Wer das Buch nicht zumacht, sondern immer weiterblättert: Was hält jedes Fenster hinter ihm fest, und ist alles frei, wenn er es schließt? Läuft nur, wenn man
// die Probe nennt.
// braucht: @minecraft/debug-utilities 1.0.0-beta
import { openHub } from "../../core/hub.js";
import { decides } from "../../core/menu.js";
import { probe } from "../lib/probe.js";
import { plain, plus, state } from "../lib/speicher.js";

probe("Speicher beim Blättern", async ({ ok, player, wait }) => {
  const { me } = await player({ name: "Blätterin", mode: "Creative" }), seen = new Map();
  let left = 0, before, most, open = 0;
  decides(me, ({ title, buttons, fields }) => {
    if (left-- <= 0) return undefined;
    if (before && left % 25 === 0) {
      const now = state();                                            // (mitten in der Kette: Alle Fenster davor warten noch)
      if (now.used > most.used) [most, open] = [now, 400 - left];
    }
    if (fields) return fields.map(f => (f.type === "text" ? "" : f.type === "toggle" ? false : f.type === "slider" ? f.min : 0));
    if (!buttons) return true;
    const name = plain(title), keys = buttons.map(b => `${name}|${plain(b.text)}`), rank = keys.map((key, i) => (buttons[i].run && !/gui\.close/.test(key) ? (seen.get(key) ?? 0) + Math.random() * 0.9 : 1e9)), best = rank.indexOf(Math.min(...rank));
    if (best < 0 || rank[best] >= 1e9) return undefined;
    seen.set(keys[best], (seen.get(keys[best]) ?? 0) + 1);
    return Promise.resolve(best);                                      // (wie ein Spieler erst nach dem Zeigen: Sonst riefe jedes Fenster das nächste noch im selben Atemzug, bis der Stapel voll ist)
  });
  // einmal vorweg, damit alles Einmalige schon da ist
  left = 300;
  await Promise.race([openHub(me), wait(400)]);
  await wait(20);
  before = most = state();
  for (let round = 0; round < 6; round++) {
    left = 400;
    await Promise.race([openHub(me), wait(400)]);
    const at = 400 - Math.max(0, left);
    left = 0;
    await wait(20);
    console.warn(`[KAW] FENSTERSPEICHER Blättern ${round + 1} (${at} Fenster): zu ${plus(before, state())}; am höchsten nach ${open} Fenstern ${plus(before, most)}`);
  }
  ok(true, "");
}, { seconds: 200 });
