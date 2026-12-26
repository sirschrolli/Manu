// Der Takt des Bauens: Große Arbeit läuft in kleinen Schritten, und je Tick nur so viele, wie das Gerät verträgt. Kommen die Ticks pünktlich, wird es
// mehr, kommt einer zu spät, sofort weniger – so baut ein Rechner schnell und ein Handy ruckelt nicht.
//
//   await work(generator, "Bau");        // der Generator gibt nach jedem kleinen Schritt (höchstens 2 bis 3 ms) mit `yield` ab
//                                        // `yield 6`: erst in sechs Ticks weiter (Wasser muss sich setzen)
//
// Was in die Welt gesetzt wird, belastet auch die Geräte der Spieler: Jeder 16er-Würfel, in dem sich etwas ändert, wird dort neu gezeichnet. Darum steht vor
// jedem größeren Setzen `yield* turn(dimension, x, z, würfel)`; es wartet, bis alle in der Nähe wieder Luft haben.
import { system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { report } from "../core/time.js";
import { pressed } from "./load.js";

/** Millisekunden je Tick: mindestens, höchstens, höchstens in Eile (jemand wartet im Dunkeln auf seine Ankunft) */
const LEAST = 1, MOST = 8, HURRY = 22;
const crew = [];
let budget = 4, last = 0, clock, hurried = 0, dark = 0;
/** Für Proben: `watch.slow = (name, ms) => …` erfährt von jedem einzelnen Schritt, der zu lange dauert, `watch.cost` von jedem Schritt überhaupt. */
export const watch = { slow: undefined, cost: undefined };
const LONG = 12;

/** Führt einen Generator über mehrere Ticks aus und liefert, was er am Ende zurückgibt. `ease` ({ on: true }): Das kann warten – steht jemand im Dunkeln, kommt es
 *  nur dran, wenn alles andere schläft; wird es doch eilig, schaltet man `on` aus. */
export const work = (generator, name = "Bau", ease = undefined) => new Promise(done => {
  crew.push({ generator, name, done, ease, wake: 0 });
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
 *  es noch, da dürfen es vier Würfel je Tick sein */
const CLOSE = 160, SEEN = 400, SLOW = 1.5, AFAR = 4;
/** Ab wann (Tick, mit Bruchteilen) das Gerät dieses Spielers wieder Luft hat – jeder hat seins: Was bei dem einen entsteht, merkt der andere weit weg nicht */
const free = new Map();
/** Dasselbe für alles, was niemand sieht: drei Stück je Tick (das Land einer eigenen Welt, in die gleich jemand kommt: zehn) */
let unseen = 0;
world.afterEvents.playerLeave.subscribe(({ playerId }) => free.delete(playerId));
/** Wartet, bis wieder etwas gesetzt werden darf, das um x, z so viele Würfel berührt. Direkt danach setzen, dann abgeben. */
export function* turn(dimension, x, z, many = 1) {
  const own = dimension.id.startsWith("kingdomsatwar:");
  // (wer in einer eigenen Welt ankommt, wartet im Dunkeln: Da zählt nur die Zeit)
  if (own && dark) return;
  for (;;) {
    const now = system.currentTick, near = [];
    let until = unseen;
    for (const player of everyone()) {
      if (!player.isValid || player.dimension.id !== dimension.id) continue;
      const { location } = player, far = Math.max(Math.abs(location.x - x), Math.abs(location.z - z));
      if (far >= SEEN) continue;
      // (das Land der eigenen Welten entsteht im Dunst am Horizont: achtzig Würfel je Sekunde sind so viel, wie wenn sonst beim Rennen neue Chunks ankommen)
      // (steht er selbst noch im dichten Nebel, eben angekommen, lädt sein Gerät ohnehin eine neue Welt: Da darf es so viel sein wie dann auch sonst)
      near.push([player.id, own ? many / (hurried ? AFAR * (ask("sight", { player }, 144) < 60 ? 5 : 2) : AFAR) : far < CLOSE && !pressed() ? many * SLOW : many / AFAR]);
      until = Math.max(until, free.get(player.id) ?? 0);
    }
    if (now < Math.floor(until)) {
      yield Math.floor(until) - now;
      continue;
    }
    for (const [id, cost] of near) free.set(id, Math.max(free.get(id) ?? 0, now) + cost);
    if (!near.length) unseen = Math.max(unseen, now) + (own && hurried ? 0.1 : 0.34);
    return;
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
    if (job.wake > system.currentTick || (dark && job.ease?.on && crew.some(other => !other.ease?.on && other.wake <= system.currentTick))) {
      crew.push(job);
      asleep++;
      continue;
    }
    asleep = 0;
    const begun = (watch.slow || watch.cost) && Date.now();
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
    if (begun) {
      const took = Date.now() - begun;
      watch.cost?.(job.name, took);
      if (took > LONG) watch.slow?.(job.name, took);
    }
    if (Date.now() - start >= budget) return;
  }
  if (crew.length) return;
  system.clearRun(clock);
  clock = undefined;
}
