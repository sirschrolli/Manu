// Der Takt des Bauens: Große Arbeit läuft in kleinen Schritten, und je Tick nur so viele, wie das Gerät verträgt. Kommen die Ticks pünktlich, wird es
// mehr, kommt einer zu spät, sofort weniger – so baut ein Rechner schnell und ein Handy ruckelt nicht.
//
//   await work(generator, "Bau");        // der Generator gibt nach jedem kleinen Schritt (höchstens 2 bis 3 ms) mit `yield` ab
//                                        // `yield 6`: erst in sechs Ticks weiter (Wasser muss sich setzen)
import { system } from "@minecraft/server";
import { report } from "../core/time.js";

/** Millisekunden je Tick: mindestens, höchstens, höchstens in Eile (jemand wartet im Dunkeln auf seine Ankunft) */
const LEAST = 1, MOST = 8, HURRY = 22;
const crew = [];
let budget = 4, last = 0, clock, hurried = 0;

/** Führt einen Generator über mehrere Ticks aus und liefert, was er am Ende zurückgibt. */
export const work = (generator, name = "Bau") => new Promise(done => {
  crew.push({ generator, name, done, wake: 0 });
  clock ??= system.runInterval(tick, 1);
});

/** Wartet gerade jemand darauf? */
export const hurrying = () => hurried > 0;
/** Solange `promise` läuft, darf mehr Zeit je Tick draufgehen. */
export async function hurry(promise) {
  hurried++;
  try {
    return await promise;
  } finally {
    hurried--;
  }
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
    if (Date.now() - start >= budget) return;
  }
  if (crew.length) return;
  system.clearRun(clock);
  clock = undefined;
}
