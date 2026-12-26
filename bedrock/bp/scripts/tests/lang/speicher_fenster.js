// Welches Fenster lässt etwas im Speicher zurück? (--proben speicher_fenster … 900) Der Affe geht jeden Knopf des Hauptmenüs für sich durch, danach das Menü der Spielleiter,
// und das zweimal. Nach jedem Knopf wird aufgeräumt; was dann noch mehr ist als davor, hält jemand fest. In der ersten Runde sind das Verzeichnisse, die einmal entstehen; was
// auch in der zweiten dazukommt, wächst immer weiter. Läuft nur, wenn man die Probe nennt.
// braucht: @minecraft/debug-utilities 1.0.0-beta
import { openAdmin } from "../../core/admin.js";
import { openHub } from "../../core/hub.js";
import { decides } from "../../core/menu.js";
import { probe } from "../lib/probe.js";
import { plain, plus, tidy } from "../lib/speicher.js";

const WORDS = ["", "Test", "12", "Burg Süßholz", "1e9"], DEEP = 12, ROUNDS = 10, pick = list => list[Math.floor(Math.random() * list.length)];

probe("Speicher je Fenster", async ({ ok, player, wait }) => {
  const { me } = await player({ name: "Zählerin", mode: "Creative" }), seen = new Map();
  let first, depth = 0, windows = 0;
  decides(me, ({ title, buttons, fields }) => {
    windows++;
    if (first !== undefined) {
      const choice = first;
      first = undefined;
      return typeof choice === "function" ? choice(buttons) : choice;
    }
    if (++depth > DEEP) return undefined;
    if (fields) return fields.map(f => (f.type === "text" ? pick(WORDS) : f.type === "toggle" ? Math.random() < 0.5 : f.type === "slider" ? f.min : Math.floor(Math.random() * f.options.length)));
    if (!buttons) return Math.random() < 0.75;
    const name = plain(title), keys = buttons.map(b => `${name}|${plain(b.text)}`), rank = keys.map((key, i) => (buttons[i].run ? (seen.get(key) ?? 0) + Math.random() * 0.9 : 1e9)), best = rank.indexOf(Math.min(...rank));
    if (best < 0 || rank[best] >= 1e9) return undefined;
    seen.set(keys[best], (seen.get(keys[best]) ?? 0) + 1);
    return best;
  });
  const line = ({ all, used, objects, swept }) => `${all.toFixed(1)} MB belegt, ${used.toFixed(1)} benutzt, ${objects.toFixed(0)}k Objekte${swept ? "" : " (nicht aufgeräumt)"}`;
  const start = await tidy(wait), rows = [];
  console.warn(`[KAW] FENSTERSPEICHER Anfang: ${line(start)}`);
  let last = start;
  for (const lap of [1, 2]) {
    for (const [where, open] of [["Hauptmenü", openHub], ["Spielleiter", openAdmin]]) {
      let names = [];
      first = buttons => void (names = buttons.map(b => (b.run ? plain(b.text) : undefined)));
      await Promise.race([open(me), wait(100)]);
      for (const [i, name] of names.entries()) {
        if (name === undefined) continue;
        windows = 0;
        for (let n = 0; n < ROUNDS && me.isValid; n++) {
          depth = 0;
          first = i;
          await Promise.race([open(me), wait(100)]);
          await wait(1);
        }
        await wait(20);
        const now = await tidy(wait);
        rows.push([now.all - last.all, `Runde ${lap}, ${where} › ${name}: ${plus(last, now)}${now.swept ? "" : " (nicht aufgeräumt)"} (${windows} Fenster)`]);
        if (Math.abs(now.all - last.all) > 0.3) console.warn(`[KAW] FENSTERSPEICHER ${rows.at(-1)[1]}`);
        last = now;
        if (!me.isValid) return ok(false, `fort nach ${name}`);
      }
      console.warn(`[KAW] FENSTERSPEICHER nach Runde ${lap}, ${where}: ${line(last)}`);
    }
  }
  console.warn(`[KAW] FENSTERSPEICHER Ende: ${plus(start, last)}; am meisten: ${rows.sort((a, b) => b[0] - a[0]).slice(0, 8).map(([, text]) => text).join(" | ")}`);
  ok(rows.length > 10, `nur ${rows.length} Knöpfe`);
}, { seconds: 840 });
