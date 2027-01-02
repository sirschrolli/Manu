// Schreibt Sekunde für Sekunde mit, was beim Spieler ankommt (lib/ankunft.js), und am Ende eine Summe mit allem – auch dem, was nicht in die Zeilen passte – und
// jedem Klang mit seiner Sekunde. tools/last.py rechnet daraus, was in einer Minute zusammenkommt und wie viele Klänge das Gerät dabei neu auspackt.
//
//   const slow = await listen(wait, "STEHT", 90, s => …);     Proben: lang/stille.js, last_dorf.js, last_kampf.js
import { arrivals, listed } from "./ankunft.js";

/** Der Prüfserver hält das Protokoll sonst für keinen Text (eigene Zeichen, halbe Zeichen am Ende). */
const plain = text => text.replace(/[^ -~äöüÄÖÜß§]/g, "?");

/** Zählt `seconds` Sekunden lang; `each(s)` läuft zu Beginn jeder. Gibt zurück, wie viele davon länger als 1,1 s dauerten. */
export async function listen(wait, label, seconds, each) {
  const load = arrivals(), sum = new Map(), sounds = [];
  let last = Date.now(), slow = 0;
  for (let s = 0; s < seconds; s++) {
    load.take();
    each?.(s);
    await wait(20);
    const took = Date.now() - last, counts = load.take();
    last = Date.now();
    if (took > 1100) slow++;
    for (const [id, n] of counts) {
      sum.set(id, (sum.get(id) ?? 0) + n);
      if (/\.playSound /.test(id)) sounds.push(`${s}:${id.replace(/^.*playSound /, "")}${n > 1 ? `*${n}` : ""}`);
    }
    console.warn(`[KAW] ${label} ${String(s).padStart(3)} ${took > 1100 ? `(${took} ms) ` : ""}${plain(listed(counts))}`);
  }
  load.stop();
  // in kurzen Zeilen: Sehr lange schreibt der Server nicht heil ins Protokoll
  const rows = [...sum].sort((a, b) => b[1] - a[1]);
  for (let i = 0; i < rows.length; i += 20) console.warn(`[KAW] SUMME ${label} ${seconds} ${plain(JSON.stringify(Object.fromEntries(rows.slice(i, i + 20))))}`);
  for (let i = 0; i < sounds.length; i += 24) console.warn(`[KAW] KLÄNGE ${label} ${seconds} ${plain(sounds.slice(i, i + 24).join(" "))}`);
  return slow;
}
