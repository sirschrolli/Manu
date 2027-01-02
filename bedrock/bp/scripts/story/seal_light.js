// Das Licht zum Siegelbruch (wie `SealBreakRenderer` in Java): sechs Lichtsäulen in den Farben der Elemente, Strahlen von jedem Monolithen zur Mitte, darüber eine Kugel aus
// Licht, aus der immer mehr Strahlen brechen; dann der Blitz, die Welle über den Boden und die Säule der Schatten. Jedes Licht ist ein Teilchen, das selbst weiß, wie es wächst
// und verlischt (intro/light.js): Es wird nur einmal geschickt, der Server hat danach nichts mehr damit zu tun.
import { add, lerp, mul, sub } from "../core/vec.js";
import * as L from "./intro/light.js";

/** Wann es geschieht (Ticks seit Beginn, wie in Java): Die Strahlen beginnen, brechen hervor, das Siegel zerspringt, alles ist vorbei. */
const BEAMS = 80, RAYS = 140, SHATTER = 220, OVER = 340;
const PALE = 0xe4d4ff, GOLDEN = Math.PI * (3 - Math.sqrt(5));
const up = (place, y) => add(place, { x: 0, y, z: 0 });
/** Der `i`-te von `all` Strahlen, gleichmäßig nach allen Seiten verteilt. */
function away(i, all) {
  const y = 1 - 2 * (i + 0.5) / all, r = Math.sqrt(1 - y * y);
  return { x: Math.cos(i * GOLDEN) * r, y, z: Math.sin(i * GOLDEN) * r };
}

/** `heart`: die Mitte über dem Siegel, `gate`: die Mitte des Tors, `tops`: [Element, Oberkante seines Monolithen]. `now(n)`: Ist es jetzt so weit?, `each(n)`: alle n Ticks. */
export function shine(players, { heart, gate, tops }, t, { now, each }) {
  const until = tick => (tick - t) / 20;
  if (now(0)) for (const [element, top] of tops) L.pillar(players, top, until(RAYS), 72, 2.4, L.COLORS[element], { rise: 2.6, sink: 1.5, alpha: 0.95 });
  if (t < 120 && each(20)) for (const [element, top] of tops) L.rising(players, L.TRAILS[element], top, 0.8, { n: 8, up: 3, height: 1, size: 0.5, seconds: 1.3 });

  // Von jedem Monolithen läuft ein Licht zur Mitte, und hinter ihm steht der Strahl; er wird zweimal kräftiger
  if (now(BEAMS)) {
    for (const [element, top] of tops) L.glow(players, top, 1.5, 1.8, L.COLORS[element], { way: sub(heart, top), sink: 0.2 });
    L.glow(players, heart, until(SHATTER), 1.3, 0xd9bfff, { to: 8.8, alpha: 0.7, rise: 0.4 });
    L.glow(players, heart, until(SHATTER), 0.6, L.WHITE, { to: 4, rise: 0.4 });
  }
  for (const part of [0, 1, 2]) if (now(BEAMS + 10 * part)) for (const [element, top] of tops) L.beam(players, lerp(top, heart, part / 3), lerp(top, heart, (part + 1) / 3), L.COLORS[element], 0.6, until(SHATTER + 6), 0.9);
  for (const [tick, width] of [[130, 0.9], [176, 1.3]]) if (now(tick)) for (const [element, top] of tops) L.beam(players, top, heart, L.COLORS[element], width, until(SHATTER + 6), 0.7);

  // Aus der Kugel brechen Strahlen, immer mehr und immer längere, und Funken fallen auf das Siegel
  if (t > RAYS && t < SHATTER - 4 && each(6)) {
    const n = Math.floor((t - RAYS) / 6);
    for (let i = 0; i < 3; i++) L.beam(players, heart, add(heart, mul(away((n * 3 + i) * 7 % 39, 39), 2 + n * 0.35 + Math.random() * 3)), PALE, 0.5, until(SHATTER), 0.6);
  }
  if (t >= 130 && t < SHATTER && each(8)) L.glow(players, heart, 0.7, 0.9, L.WHITE, { to: 0.4, way: { x: (Math.random() - 0.5) * 3, y: gate.y - heart.y, z: (Math.random() - 0.5) * 3 } });

  // Es zerspringt
  if (now(SHATTER)) {
    const middle = up(gate, 4);
    L.glow(players, middle, 0.9, 6, 0xfff2ff, { to: 24, rise: 0.01, sink: 0.9 });
    L.bolt(players, gate, 40);
    for (let i = 0; i < 36; i++) {
      const dir = away(i, 36), len = 5 + Math.random() * 14;
      L.emit(players, "intro_beam", add(middle, mul(dir, len / 2)), i % 3 ? PALE : L.VIOLET, { life: 2.5, len, width: 1.1, alpha: 0.85, rise: 0.02, sink: 2.3 }, dir);
    }
    L.wave(players, gate, 1, 70, 2.5, 0xd9b3ff);
    L.burst(players, "star", up(gate, 1), { n: 70, radius: 1.5, speed: 13, size: 0.6, seconds: 1.7, lift: -2, drag: 0.8 });
    L.column(players, gate, until(OVER), { height: 66, width: 5, grow: 3, sink: 1.5 });
  }
  if (t > SHATTER && t < OVER - 20 && each(10)) L.burst(players, "shadow", up(gate, 0.6), { n: 9, radius: 2.4, speed: 1.4, size: 1.1, seconds: 1.5, lift: 1.4 });
}

/** Ein Splitter sitzt: Vom Deckstein seines Monolithen schießt sein Licht in den Himmel, vom Sockel zieht ein Strahl zur Mitte. */
export function kindle(players, element, top, socket, middle) {
  L.pillar(players, top, 3.2, 40, 1.8, L.COLORS[element], { rise: 0.8, sink: 1.6 });
  L.beam(players, socket, middle, L.COLORS[element], 0.6, 1.6, 0.9);
  L.glow(players, socket, 1.4, 1.5, L.COLORS[element], { way: sub(middle, socket), sink: 0.4 });
}
