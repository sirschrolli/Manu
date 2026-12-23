// Mehrere kleine Bosse zugleich auf dem Prüfstand: jeder auf seinem eigenen Platz mit seinem eigenen Spieler (Bedrock erlaubt zehn feste Gebiete). Weit
// auseinander: `clean()` räumt sonst den Nachbarn mit ab. Und hoch in der Luft: Jede Probenwelt ist eine andere, unten steht womöglich ein Berg.
import { BODIES } from "../../data/bosses.js";
import { trial } from "./boss.js";

/** `list`: { kurzname: { spots, maybe, … } } – Felder wie bei `trial`. */
export const trials = (t, list, { z = 400, x = 400 } = {}) => Promise.all(Object.entries(list).map(async ([name, options], i) => {
  // versetzt anfangen: Acht Spieler in einem Augenblick mag der Server nicht
  await t.wait(i * 12);
  return trial(t, `kingdomsatwar:${name}`, {
    x: x + i * 130, y: 230, z, size: 26, linger: 20, ...options, spots: { hieb: BODIES[name].width * 0.5 + 1, ...options.spots },
    // zwischen den Künsten schlägt er sonst weiter zu, und der Hieb zählte für die Kunst davor
    prepare(boss, me, art) {
      boss.data.next = art === "hieb" ? 0 : 1e9;
      options.prepare?.(boss, me, art);
    },
  });
}));
