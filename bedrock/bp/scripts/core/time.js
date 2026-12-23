// Zeit: wiederholen, verzögern, große Arbeit verteilen. Fehler halten nichts an, sondern landen mit Namen im Protokoll (jeder höchstens dreimal).
import { Block, system } from "@minecraft/server";

const seen = new Map();

/** Schreibt einen Fehler ins Protokoll. */
export function report(name, error) {
  const key = `${name}|${error}`;
  const count = (seen.get(key) ?? 0) + 1;
  seen.set(key, count);
  if (count <= 3) console.error(`[KAW] Fehler in ${name}: ${error}\n${error?.stack ?? ""}`);
}

/** Ein Ereignis an einem Block, dessen Gegend im selben Augenblick entladen wurde (jemand tippt ihn an und wird fortgetragen): Da gibt es nichts mehr zu tun. */
const gone = args => args.some(arg => {
  try {
    const block = arg instanceof Block ? arg : arg?.block ?? arg?.hitBlock ?? arg?.getBlockHit?.()?.block;      // (auch der Block, in den ein Geschoss schlug)
    return block instanceof Block && !block.typeId;        // (`isValid` bleibt wahr, wenn die Gegend noch geladen ist, aber nicht mehr tickt)
  } catch {
    return true;
  }
});

/** Nur für Proben: Wer hier etwas einträgt, erfährt, was gerade beginnt (tests/lib/spur.js). */
export const trail = { say: undefined };

/** Dieselbe Funktion, nur dass ein Fehler darin gemeldet statt geworfen wird. */
export function guard(name, fn) {
  return (...args) => {
    try {
      trail.say?.(name);
      const result = fn(...args);
      if (result instanceof Promise) result.catch(error => gone(args) || report(name, error));
      return result;
    } catch (error) {
      if (!gone(args)) report(name, error);
      return undefined;
    }
  };
}

/** Alle `ticks` Ticks; gibt die Nummer zurück, mit der `stop` es beendet. */
export const every = (ticks, fn, name = fn.name || "every") => system.runInterval(guard(name, fn), ticks);
export const later = (ticks, fn, name = fn.name || "later") => system.runTimeout(guard(name, fn), ticks);
export const soon = (fn, name = fn.name || "soon") => system.run(guard(name, fn));
export const stop = id => system.clearRun(id);
export const now = () => system.currentTick;
export const wait = ticks => system.waitTicks(ticks);

/** Lässt einen Generator laufen, so viel je Tick, wie das Spiel verträgt. */
export function job(generator, name = "job") {
  return system.runJob((function* () {
    try {
      yield* generator;
    } catch (error) {
      report(name, error);
    }
  })());
}
