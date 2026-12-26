// Der Puls des Servers: Kommen die Ticks pünktlich, oder hinkt er hinterher? Wer Land laden oder etwas Großes bauen will, das warten kann, fragt vorher.
//
//   calm()        // true: In den letzten Sekunden kam er gut mit
//   strain()      // 0 = pünktlich, 0.2 = ein Fünftel zu langsam (gemittelt über fünf Sekunden)
import { system } from "@minecraft/server";

/** So viele Ticks weit reicht das Gedächtnis; ab wann (ms) ein Tick zu spät ist */
const WINDOW = 100, LATE = 62;
const gaps = new Array(WINDOW).fill(50);
let last = 0, at = 0, sum = 50 * WINDOW, late = 0;

system.runInterval(() => {
  const now = Date.now(), gap = last ? Math.min(2000, now - last) : 50, old = gaps[at];
  last = now;
  sum += gap - old;
  late += (gap > LATE) - (old > LATE);
  gaps[at] = gap;
  at = (at + 1) % WINDOW;
}, 1);

export const strain = () => Math.max(0, sum / WINDOW / 50 - 1);
/** Der Anteil der Ticks, die einzeln zu spät kamen (danach holt der Server wieder auf) */
export const stutter = () => late / WINDOW;
export const calm = () => strain() < 0.05 && stutter() < 0.2;
