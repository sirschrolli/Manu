// Der Takt des Bauens: Große Arbeit läuft in kleinen Schritten, und je Tick nur so viele, wie das Gerät verträgt. Kommen die Ticks pünktlich, wird es
// mehr, kommt einer zu spät, sofort weniger – so baut ein Rechner schnell und ein Handy ruckelt nicht.
//
//   await work(generator, "Bau");        // der Generator gibt nach jedem kleinen Schritt (höchstens 2 bis 3 ms) mit `yield` ab
//                                        // `yield 6`: erst in sechs Ticks weiter (Wasser muss sich setzen)
//
// Was in die Welt gesetzt wird, belastet auch die Geräte der Spieler: Jeder 16er-Würfel, in dem sich etwas ändert, wird dort neu gezeichnet. Darum steht vor
// jedem größeren Setzen `yield* turn(dimension, x, z, würfel)`; es wartet, bis alle in der Nähe wieder Luft haben.
import { system } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { report } from "../core/time.js";
import { pressed } from "./load.js";

/** Millisekunden je Tick: mindestens, höchstens, höchstens in Eile (jemand wartet im Dunkeln auf seine Ankunft) */
const LEAST = 1, MOST = 8, HURRY = 22;
const crew = [];
let budget = 4, last = 0, clock, hurried = 0, dark = 0;
/** Für Proben: `watch.slow = (name, ms) => …` erfährt von jedem einzelnen Schritt, der zu lange dauert. */
export const watch = { slow: undefined };
const LONG = 12;

/** Führt einen Generator über mehrere Ticks aus und liefert, was er am Ende zurückgibt. */
export const work = (generator, name = "Bau") => new Promise(done => {
  crew.push({ generator, name, done, wake: 0 });
  clock ??= system.runInterval(tick, 1);
});

/** Wartet gerade jemand darauf? */
export const hurrying = () => hurried > 0;
/** Solange `promise` läuft, darf mehr Zeit je Tick draufgehen. `seen`: Der, für den es eilt, sieht zu (statt im Dunkeln zu warten) – dann nicht alles auf einmal. */
export async function hurry(promise, seen = false) {
  hurried++;
  if (!seen) dark++;
  try {
    return await promise;
  } finally {
    hurried--;
    if (!seen) dark--;
  }
}

/** Wie viele 16er-Würfel ein Kasten berührt */
export const cubes = (x, y, z, size) => ((x + size.x - 1 >> 4) - (x >> 4) + 1) * ((y + size.y - 1 >> 4) - (y >> 4) + 1) * ((z + size.z - 1 >> 4) - (z >> 4) + 1);
/** So nah (Blöcke) an einem Spieler kostet jeder Würfel anderthalb Ticks – dann sind es auch in der vollsten Sekunde kaum mehr als zwanzig; bis SEEN sieht er
 *  es noch, da dürfen es vier Würfel je Tick sein; und weiter weg kommt je Tick ein Stück dran */
const CLOSE = 160, SEEN = 400, SLOW = 1.5, AFAR = 4;
/** Ab diesem Tick (mit Bruchteilen) darf wieder etwas gesetzt werden */
let free = 0;
/** Wartet, bis wieder etwas gesetzt werden darf, das um x, z so viele Würfel berührt. Direkt danach setzen, dann abgeben. */
export function* turn(dimension, x, z, many = 1) {
  const own = dimension.id.startsWith("kingdomsatwar:");
  // (wer in einer eigenen Welt ankommt, wartet im Dunkeln: Da zählt nur die Zeit)
  if (own && dark) return;
  for (let now = system.currentTick; now < Math.floor(free); now = system.currentTick) yield Math.floor(free) - now;
  let far = Infinity;
  for (const player of everyone()) {
    if (!player.isValid || player.dimension.id !== dimension.id) continue;
    const { location } = player;
    far = Math.min(far, Math.max(Math.abs(location.x - x), Math.abs(location.z - z)));
  }
  // (das Land der eigenen Welten entsteht im Dunst am Horizont: achtzig Würfel je Sekunde sind so viel, wie wenn sonst beim Rennen neue Chunks ankommen)
  free = Math.max(free, system.currentTick) + (own ? many / (hurried ? AFAR * 2 : AFAR) : far < CLOSE && !pressed() ? many * SLOW : Math.max(1, far < SEEN ? many / AFAR : 0));
}

function tick() {
  const start = Date.now(), gap = start - last;
  last = start;
  // (nach einer Pause sagt der Abstand nichts)
  if (gap > 58 && gap < 1000) budget = Math.max(LEAST, budget * 0.7);
  else if (gap < 1000) budget = Math.min(hurried ? HURRY : MOST, budget + (hurried ? 1 : 0.15));
  if (!hurried && budget > MOST) budget = MOST;
  // reihum, bis der Tick voll ist oder alle schlafen
  for (let asleep = 0; crew.length && asleep < crew.length;) {
    const job = crew.shift();
    if (job.wake > system.currentTick) {
      crew.push(job);
      asleep++;
      continue;
    }
    asleep = 0;
    const begun = watch.slow && Date.now();
    try {
      const { done, value } = job.generator.next();
      if (done) job.done(value);
      else {
        job.wake = typeof value === "number" ? system.currentTick + value : 0;
        crew.push(job);
      }
    } catch (error) {
      report(job.name, error);
      job.done(undefined);
    }
    if (begun && Date.now() - begun > LONG) watch.slow(job.name, Date.now() - begun);
    if (Date.now() - start >= budget) return;
  }
  if (crew.length) return;
  system.clearRun(clock);
  clock = undefined;
}
